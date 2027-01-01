package com.example.arcana

import com.example.arcana.data.*
import com.example.arcana.engine.ArcanaGameEngine
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ArcanaUpdatePackageTest {

    @Test
    fun charactersCatalogHasExactly28UniqueEntriesAcross7Dimensions() {
        val all = ArcanaCharacters.ALL
        assertEquals("Catalog must contain exactly 28 characters", 28, all.size)
        assertEquals("Catalog must cover exactly 7 dimensions", 7, CharacterDimension.entries.size)
        CharacterDimension.entries.forEach { dim ->
            assertEquals("Dimension ${dim.name} must have 4 characters", 4, ArcanaCharacters.byDimension(dim).size)
        }
        assertEquals("All character IDs must be unique", 28, all.map { it.id }.toSet().size)
        assertEquals("All default names must be unique", 28, all.map { it.defaultName }.toSet().size)
        assertEquals("All render indices must cover 0..27 uniquely", (0..27).toSet(), all.map { it.renderIndex }.toSet())
        all.forEach { ch ->
            assertTrue("Title required for ${ch.id}", ch.title.isNotBlank())
            assertTrue("Description required for ${ch.id}", ch.description.isNotBlank())
            assertTrue("Lore history required for ${ch.id}", ch.loreHistory.isNotBlank())
            assertTrue("Curious fact required for ${ch.id}", ch.curiousFact.isNotBlank())
        }
    }

    @Test
    fun humanSelectingBotsCharacterReassignsBotWithoutDuplicates() {
        val human = Player(id = "h1", name = "Alex", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[0].id)
        val bot = Player(id = "b1", name = "Bot", type = PlayerType.BOT, characterId = ArcanaCharacters.ALL[3].id)
        val result = ArcanaCharacters.selectCharacter(
            players = listOf(human, bot),
            targetPlayerId = "h1",
            requestedCharacterId = ArcanaCharacters.ALL[3].id,
            random = Random(42)
        )
        assertTrue(result is CharacterSelectionResult.Applied)
        val applied = result as CharacterSelectionResult.Applied
        val hAfter = applied.updatedPlayers.first { it.id == "h1" }
        val bAfter = applied.updatedPlayers.first { it.id == "b1" }
        assertEquals(ArcanaCharacters.ALL[3].id, hAfter.characterId)
        assertNotEquals("Bot must be reassigned a different character", hAfter.characterId, bAfter.characterId)
        assertEquals("Participant custom name must stay decoupled", "Alex", hAfter.name)
    }

    @Test
    fun humanSelectingAnotherHumansCharacterIsBlocked() {
        val h1 = Player(id = "h1", name = "Alex", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[0].id)
        val h2 = Player(id = "h2", name = "Elena", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[5].id)
        val result = ArcanaCharacters.selectCharacter(
            players = listOf(h1, h2),
            targetPlayerId = "h1",
            requestedCharacterId = ArcanaCharacters.ALL[5].id
        )
        assertTrue(result is CharacterSelectionResult.OccupiedByHuman)
        val blocked = result as CharacterSelectionResult.OccupiedByHuman
        assertEquals("Elena", blocked.holderName)
    }

    @Test
    fun randomizeExcludesOtherHumansAndEnsuresUniqueness() {
        val h1 = Player(id = "h1", name = "Uno", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[0].id)
        val h2 = Player(id = "h2", name = "Dos", type = PlayerType.HUMAN, characterId = ArcanaCharacters.ALL[1].id)
        val b1 = Player(id = "b1", name = "Tres", type = PlayerType.BOT, characterId = ArcanaCharacters.ALL[2].id)
        val list = listOf(h1, h2, b1)
        val rng = Random(99)
        repeat(30) {
            val res = ArcanaCharacters.randomizeForPlayer(list, targetPlayerId = "h1", random = rng)
            assertNotEquals("Cannot pick another human's character", h2.characterId, res.assignedCharacter.id)
            val ids = res.updatedPlayers.mapNotNull { it.characterId }.toSet()
            assertEquals("Roster must remain strictly unique", 3, ids.size)
        }
    }

    @Test
    fun ensureUniqueRosterDeduplicatesConflicts() {
        val dupId = ArcanaCharacters.ALL[2].id
        val roster = (0 until 8).map { i ->
            Player(id = "p$i", name = "P$i", characterId = dupId)
        }
        val fixed = ArcanaCharacters.ensureUniqueRoster(roster)
        assertEquals(8, fixed.mapNotNull { it.characterId }.toSet().size)
    }

    @Test
    fun turnReminderVibrationDefaultsToEnabled() {
        val settings = GameSettings()
        assertTrue(settings.turnReminderVibrationEnabled)
    }

    @Test
    fun deckRotationWorksCleanlyFor2And8PlayersBothDirections() {
        listOf(2, 8).forEach { count ->
            val players = (0 until count).map { i ->
                Player(id = "p$i", name = "J$i", characterId = ArcanaCharacters.ALL[i].id)
            }
            val start = ArcanaGameEngine.startNewGame(
                playersInput = players,
                selectedSkillSlots = (1..16).toList(),
                startingPlayerIndex = 0,
                direction = TurnDirection.CLOCKWISE,
                random = Random(123 + count)
            )
            listOf(TurnDirection.CLOCKWISE, TurnDirection.COUNTER_CLOCKWISE).forEach { dir ->
                val proc = PendingProcedure(
                    id = "rot_test_${count}_${dir.name}",
                    type = PendingProcedureType.ROTACION_DE_MAZOS,
                    skillName = "Rotación de Mazos",
                    activatorPlayerId = "p0",
                    currentResponderId = "p0",
                    statusMessage = "Elige dirección"
                )
                val paused = start.copy(phase = GamePhase.PROCEDURE_PAUSED, pendingProcedure = proc)
                val after = ArcanaGameEngine.resolveRotacionDeMazos(paused, dir)
                val beforeIds = start.players.map { it.hand.map { c -> c.id } }
                val afterIds = after.players.map { it.hand.map { c -> c.id } }
                val step = if (dir == TurnDirection.CLOCKWISE) 1 else -1
                for (i in 0 until count) {
                    val destIdx = (i + step + count) % count
                    assertEquals(
                        "Hand from seat $i should move to $destIdx ($count players, $dir)",
                        beforeIds[i],
                        afterIds[destIdx]
                    )
                }
            }
        }
    }
}
