const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_alice";
const GUEST_UID = "guest_bob";
const INTRUDER_UID = "intruder_eve";
const ROOM_CODE = "48291";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function makeRoomPayload(overrides = {}) {
  const ts = pastDate(10000);
  return {
    roomCode: ROOM_CODE,
    hostUid: HOST_UID,
    status: "WAITING",
    maxPlayers: 8,
    memberUids: [HOST_UID],
    players: [
      {
        id: HOST_UID,
        uid: HOST_UID,
        name: "Alice",
        isBot: false,
        difficulty: "MEDIO",
        connected: true,
        handCount: 0,
        avatarColorIndex: 0,
        lastSeenMs: Date.now() - 1000,
      },
    ],
    activeColor: "ROJO",
    direction: "CLOCKWISE",
    currentPlayerIndex: 0,
    turnNumber: 1,
    drawsThisTurn: 0,
    hasPlayedCardThisTurn: false,
    hasDrawnThisTurn: false,
    discardTop: [],
    drawPileCount: 0,
    selectedSkillSlots: [],
    activeEffects: [],
    version: 0,
    manualEndTurnMode: false,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write rooms, hands, or profiles", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("onlineRooms").doc(ROOM_CODE).get());
  await assertFails(unauth.collection("onlineRooms").doc(ROOM_CODE).set(makeRoomPayload()));
  await assertFails(unauth.collection("users").doc(HOST_UID).get());
});

test("User profile: owner CRUD succeeds, cross-user denied, shadow field denied", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();
  const ts = pastDate(8000);

  await assertSucceeds(
    alice.collection("users").doc(HOST_UID).set({
      userId: HOST_UID,
      displayName: "Alice",
      avatarColorIndex: 2,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("users").doc(HOST_UID).update({
      displayName: "Alice Arcana",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(bob.collection("users").doc(HOST_UID).get());
  await assertFails(
    alice.collection("users").doc("other_uid").set({
      userId: HOST_UID,
      displayName: "Ghost",
      avatarColorIndex: 1,
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Room creation: enforces exact 5-digit code, host identity, valid timestamps, no ghost fields", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();

  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).set(makeRoomPayload())
  );

  // Invalid 4-digit room code
  await assertFails(
    alice.collection("onlineRooms").doc("1234").set(makeRoomPayload({ roomCode: "1234" }))
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("onlineRooms").doc("55555").set(
      makeRoomPayload({ roomCode: "55555", createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Ghost field rejected
  await assertFails(
    alice.collection("onlineRooms").doc("66666").set(
      makeRoomPayload({ roomCode: "66666", secretHands: {} })
    )
  );
});

test("Join, filtered list query, and unfiltered list rejection", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();

  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).set(makeRoomPayload())
  );

  // Unfiltered list must fail
  await assertFails(bob.collection("onlineRooms").get());

  // Bob joins waiting room
  await assertSucceeds(
    bob.collection("onlineRooms").doc(ROOM_CODE).update({
      memberUids: [HOST_UID, GUEST_UID],
      players: [
        {
          id: HOST_UID,
          uid: HOST_UID,
          name: "Alice",
          isBot: false,
          difficulty: "MEDIO",
          connected: true,
          handCount: 0,
          avatarColorIndex: 0,
          lastSeenMs: Date.now() - 1000,
        },
        {
          id: GUEST_UID,
          uid: GUEST_UID,
          name: "Bob",
          isBot: false,
          difficulty: "MEDIO",
          connected: true,
          handCount: 0,
          avatarColorIndex: 1,
          lastSeenMs: Date.now() - 1000,
        },
      ],
      version: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Filtered member query succeeds (reconnection query)
  await assertSucceeds(
    bob.collection("onlineRooms").where("memberUids", "array-contains", GUEST_UID).get()
  );
});

test("Private hands: strictly owner-only read; non-host cannot write", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();
  const eve = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("onlineRooms").doc(ROOM_CODE).set(
      makeRoomPayload({ memberUids: [HOST_UID, GUEST_UID], status: "PLAYING" })
    );
  });

  // Host deals private hand to Bob
  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("privateHands").doc(GUEST_UID).set({
      ownerUid: GUEST_UID,
      roomCode: ROOM_CODE,
      hostUid: HOST_UID,
      cards: [{ id: "C001", kind: "NUMERIC", color: "ROJO", number: 5 }],
      updatedAt: pastDate(1000),
    })
  );

  // Bob CAN read his own hand
  await assertSucceeds(
    bob.collection("onlineRooms").doc(ROOM_CODE).collection("privateHands").doc(GUEST_UID).get()
  );

  // Host and intruder CANNOT read Bob's private hand!
  await assertFails(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("privateHands").doc(GUEST_UID).get()
  );
  await assertFails(
    eve.collection("onlineRooms").doc(ROOM_CODE).collection("privateHands").doc(GUEST_UID).get()
  );

  // Bob CANNOT overwrite his own hand to cheat
  await assertFails(
    bob.collection("onlineRooms").doc(ROOM_CODE).collection("privateHands").doc(GUEST_UID).update({
      cards: [],
      updatedAt: pastDate(500),
    })
  );
});

test("Actions: member creates PENDING action, host lists & processes, non-member denied", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();
  const eve = testEnv.authenticatedContext(INTRUDER_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("onlineRooms").doc(ROOM_CODE).set(
      makeRoomPayload({ memberUids: [HOST_UID, GUEST_UID], status: "PLAYING" })
    );
  });

  const ts = pastDate(2000);
  await assertSucceeds(
    bob.collection("onlineRooms").doc(ROOM_CODE).collection("actions").doc("act_1").set({
      actorUid: GUEST_UID,
      hostUid: HOST_UID,
      actionType: "PLAY_CARDS",
      clientNonce: "nonce_bob_1",
      status: "PENDING",
      cardIds: ["C001"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-member cannot submit actions
  await assertFails(
    eve.collection("onlineRooms").doc(ROOM_CODE).collection("actions").doc("act_eve").set({
      actorUid: INTRUDER_UID,
      hostUid: HOST_UID,
      actionType: "END_TURN",
      clientNonce: "nonce_eve_1",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Host queries pending actions with hostUid filter
  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("actions")
      .where("hostUid", "==", HOST_UID).get()
  );

  // Host marks processed
  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("actions").doc("act_1").update({
      status: "PROCESSED",
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot mark his own action processed
  await assertFails(
    bob.collection("onlineRooms").doc(ROOM_CODE).collection("actions").doc("act_1").update({
      status: "PROCESSED",
      updatedAt: pastDate(200),
    })
  );
});

test("Terminal state locking: FINISHED room cannot be modified by host", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("onlineRooms").doc(ROOM_CODE).set(
      makeRoomPayload({ status: "FINISHED", winnerId: HOST_UID })
    );
  });

  await assertFails(
    alice.collection("onlineRooms").doc(ROOM_CODE).update({
      status: "PLAYING",
      updatedAt: pastDate(500),
    })
  );
});

test("EngineState: strictly host-only read and write", async () => {
  const alice = testEnv.authenticatedContext(HOST_UID).firestore();
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("onlineRooms").doc(ROOM_CODE).set(
      makeRoomPayload({ memberUids: [HOST_UID, GUEST_UID], status: "PLAYING" })
    );
  });

  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("engineState").doc("current").set({
      hostUid: HOST_UID,
      roomCode: ROOM_CODE,
      version: 1,
      stateData: { turnNumber: 1 },
      updatedAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    alice.collection("onlineRooms").doc(ROOM_CODE).collection("engineState").doc("current").get()
  );

  await assertFails(
    bob.collection("onlineRooms").doc(ROOM_CODE).collection("engineState").doc("current").get()
  );
});

test("Presence heartbeat and join reject seat count tampering", async () => {
  const bob = testEnv.authenticatedContext(GUEST_UID).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("onlineRooms").doc(ROOM_CODE).set(
      makeRoomPayload({
        memberUids: [HOST_UID, GUEST_UID],
        players: [
          {
            id: HOST_UID,
            uid: HOST_UID,
            name: "Alice",
            isBot: false,
            difficulty: "MEDIO",
            connected: true,
            handCount: 0,
            avatarColorIndex: 0,
            lastSeenMs: Date.now() - 1000,
          },
          {
            id: GUEST_UID,
            uid: GUEST_UID,
            name: "Bob",
            isBot: false,
            difficulty: "MEDIO",
            connected: true,
            handCount: 0,
            avatarColorIndex: 1,
            lastSeenMs: Date.now() - 1000,
          },
        ],
      })
    );
  });

  // Member cannot inject an extra seat via presence update
  await assertFails(
    bob.collection("onlineRooms").doc(ROOM_CODE).update({
      players: [
        {
          id: HOST_UID, uid: HOST_UID, name: "Alice", isBot: false,
          difficulty: "MEDIO", connected: true, handCount: 0, avatarColorIndex: 0, lastSeenMs: Date.now() - 500,
        },
        {
          id: GUEST_UID, uid: GUEST_UID, name: "Bob", isBot: false,
          difficulty: "MEDIO", connected: true, handCount: 0, avatarColorIndex: 1, lastSeenMs: Date.now() - 500,
        },
        {
          id: "ghost_bot", uid: "ghost_bot", name: "Ghost", isBot: true,
          difficulty: "EXPERTO", connected: true, handCount: 0, avatarColorIndex: 2, lastSeenMs: Date.now() - 500,
        },
      ],
      updatedAt: pastDate(500),
    })
  );

  // Member cannot delete a seat via presence update
  await assertFails(
    bob.collection("onlineRooms").doc(ROOM_CODE).update({
      players: [
        {
          id: GUEST_UID, uid: GUEST_UID, name: "Bob", isBot: false,
          difficulty: "MEDIO", connected: true, handCount: 0, avatarColorIndex: 1, lastSeenMs: Date.now() - 500,
        },
      ],
      updatedAt: pastDate(500),
    })
  );

  // Valid presence update keeping exact seat count succeeds
  await assertSucceeds(
    bob.collection("onlineRooms").doc(ROOM_CODE).update({
      players: [
        {
          id: HOST_UID, uid: HOST_UID, name: "Alice", isBot: false,
          difficulty: "MEDIO", connected: true, handCount: 0, avatarColorIndex: 0, lastSeenMs: Date.now() - 500,
        },
        {
          id: GUEST_UID, uid: GUEST_UID, name: "Bob", isBot: false,
          difficulty: "MEDIO", connected: false, handCount: 0, avatarColorIndex: 1, lastSeenMs: Date.now() - 500,
        },
      ],
      updatedAt: pastDate(500),
    })
  );
});

