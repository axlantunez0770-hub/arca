# ARCANA — Pruebas y Validaciones

- **Versión:** `2.4.0` | **Última actualización:** `2026-12-27`

## 1. Suites Automatizadas (JVM — `app/src/test/java/com/example/`)
- `ArcanaEngineTest.kt` — Cobertura principal de motor, reglas y las 23 habilidades (actualizado `bajoCeroDurationIsExactFourOwnTurns`).
- `ArcanaPhase1IntegrityTest.kt` — Validación de mazo (112 cartas, rechazo de duplicados), integridad de inventario y privacidad de procedimientos online.
- `ArcanaPaceAndPrivacyTest.kt` — Orden monótono de `TRANQUILO`/`NORMAL`/`RAPIDO`, extensiones de Modo Aprendizaje, filtrado de historial público, compatibilidad Moshi hacia atrás, privacidad alternada multi-humano (robo oficial de 4 cartas) y simulación de 8 bots.
- `ArcanaBotLifecycleAndRouletteTest.kt` — Máquina de estados `BotTurnLifecycleController` (salir mientras piensa, regreso inmediato, regreso tras pausa, pausa intencional vs navegación vs suspensión, cancelación durante ejecución, recuperación tras error, anti-duplicación por token) e invariantes de Ruleta Rusa (activador excluido, 8 recámaras, orden oficial, impacto = +6, bot y humano consistentes).
- `ArcanaSkillPreviewAndTextsTest.kt` — Cobertura de las 23 habilidades en `SkillPreviewEngine` (exactamente 10 fases cronológicas, aislamiento total frente a partidas reales, respeto a `GamePaceMode`, estado pendiente honesto para slots 24–32, cero revelación de bala antes del disparo) y validación del estándar `SkillPlainGuide` (sin jerga técnica prohibida, campos obligatorios presentes y preservación de cantidades clave, incluyendo `4 turnos propios` para Bajo Cero).
- `ArcanaGeneralUpdateTest.kt` — Cobertura de Bajo Cero exacto de 4 turnos propios (3p y 5p, solo descuenta en turno propio perdido, descongelación al 4.º turno con evento `recentlyExpired`, regla 2 jugadores), selección aleatoria/manual de 16 habilidades (sin duplicados, tope estricto 16, `undo` exacto, `autocomplete`, `removeAccepted`), Solo Herramienta (2 y 8 jugadores, sorteo inicial único, `DOMO_IMPENETRABLE` inmediato, `EL_MAS_AMADO = N * 3`, `JUICIO_FINAL` 2p y 3p+, bloqueo de reservados/pendientes), título corregido de `Rotación de Mazos`, 8 colores distintos en `TavernSeatThemes` y compatibilidad/persistencia Moshi de perfil de cuenta y estrellas favoritas en `GameSettings`.
- `ArcanaRestorationTest.kt` — Cobertura de `PlayerTraitEngine` (rasgos deterministas, sin duplicados y exclusión de jugadores inactivos), propagación real ordenada de `Epidemia` (`+2` y `Pierde Turno` con exclusión de lanzador/portador/objetivo primario y bloqueo por `DOMO_IMPENETRABLE`), catálogo completo de las 23 habilidades en `SkillAnimationRegistry`, filtros/agrupación/limpieza de `ArcanaHistoryFormatter` y compatibilidad Moshi hacia atrás para `HistoryEntry` y `EnCasaGameState`.

## 2. Comandos de Verificación
```bash
./gradlew :app:testDebugUnitTest
```
Último resultado: **123/123 pruebas JVM aprobadas (0 fallos)** y `compile_applet` exitoso.

## 3. Nota de Entorno
- El entorno de ejecución en la nube no dispone de ADB, emulador Android interactivo ni repositorio `.git` / historial de GitHub; por ello las pruebas automatizadas se ejecutan en JVM (`testDebugUnitTest`) y cualquier restauración se realiza sobre el código fuente presente. Las pruebas de sensación audiovisual, háptica y muerte de proceso por el SO se mantienen registradas en `problemas_pendientes.md`.


## Validación 2026-12-27 — `ArcanaEpidemiaAndReactionsTest` y Reglas Firestore (aditivo)

> Política de protección de memoria: registros anteriores conservados sin modificaciones.

- **Suite JVM**: `./gradlew :app:testDebugUnitTest` — **132/132 pruebas exitosas** (`BUILD SUCCESSFUL`).
- **Nuevos casos validados (`app/src/test/java/com/example/ArcanaEpidemiaAndReactionsTest.kt`)**:
  1. Epidemia disparada por `+2`: inicia en `primaryVictimId`, propaga en orden exacto, excluye lanzador y portador, aplica `+2` exacto.
  2. Epidemia disparada por `Pierde Turno`: encola saltos con motivo `"Epidemia"`, espera al turno propio de cada víctima y los consume uno a uno dejando registro en historial.
  3. Exclusión estricta de `casterId`.
  4. Exclusión estricta de `ownerId`.
  5. Bloqueo por Domo único y múltiple (incluyendo rebote en Domo del objetivo primario tanto en `+2` como en `Pierde Turno`).
  6. Cambios de dirección (`CLOCKWISE` / `COUNTER_CLOCKWISE`).
  7. Persistencia de saltos pendientes tras cambio de sentido preservando origen (`"Epidemia"` vs `"Mala Fortuna"`).
  8. Límites de 2 jugadores (mínimo) y 8 jugadores (máximo).
  9. Exactamente 5 reacciones y verificación de enfriamiento/baja frecuencia en `BotReactionPolicy` (< 25% en transiciones neutras).
  10. `ArcanaBotEngine.performBotTurnSteps`: todos los pasos `DRAW` preceden estrictamente a `PLAY`.
- **Compilación Android**: `compile_applet` — **Build succeeded**.
- **Despliegue de reglas**: `deploy_firebase` — **Firestore rules deploy completed** (`isValidReaction` + Acción E en `onlineRooms/{roomCode}`).
- **Limitaciones honestas del entorno**: sin ADB/emulador físico ni repositorio `.git` en el contenedor; no se afirman benchmarks de FPS en dispositivo real ni recuperación de commits históricos.


---

## Validación: Manos en Semicírculo y «La Última Mentira» (2026-12-27)

- **Suite JVM (`./gradlew :app:testDebugUnitTest --console=plain`)**: **12 archivos, 143 pruebas aprobadas, 0 fallos, 0 errores, 0 omitidas** (anteriormente 132).
- **Prueba actualizada**: `ArcanaEngineTest.laUltimaMentiraDoesNotDrawFromDeckAndWaitsForSecretHandSelection` (reemplaza la verificación previa de robo desde el mazo central conforme a la especificación confirmada de selección secreta en mano).
- **Nueva suite `ArcanaMentiraAndHandFanTest.kt` (11 pruebas)**:
  1. Pedir rojo y elegir azul → declarar azul (verdad) y aceptar → desafiado `+8`.
  2. Pedir rojo y elegir azul → declarar azul (verdad) y acusar mal → retador `+2`.
  3. Pedir rojo y elegir azul → declarar rojo (mentira) y acusar bien → desafiado `+8`.
  4. Pedir rojo y elegir azul → declarar rojo (mentira) y aceptar engaño → retador `+2`.
  5. Pedir rojo y elegir rojo → verdad vs mentira resueltas siempre desde la carta real.
  6. Objetivo con 1 carta desbloqueada y 1 bloqueada (rechaza la bloqueada y acepta la libre).
  7. Objetivo con 0 cartas desbloqueadas (avance seguro a decisión del retador).
  8. Retador y objetivo controlados por bots completando las 4 transiciones sin filtrar información privada.
  9. Privacidad en `statusMessage`, `actionLog`, `lastEffectBanner` y proyección pública Online (`OnlineProcedurePublic.fromEngine` / `toMap` / `fromMap`) antes y después de `revealReady`.
  10. Geometría semicircular `computeArcCardPlacements` en `360dp`, `768dp` y `1280dp` para manos de 1, 3, 5, 7, 10 y 14 cartas (centro vertical, simetría, inclinación progresiva, radio válido).
  11. Abanicos rivales válidos para mesas de 2 a 8 jugadores sin solicitud de scroll.
- **Compilación (`compile_applet`)**: exitosa.
- **Despliegue de reglas Firestore (`deploy_firebase`)**: completado con `SUBMIT_MENTIRA_SELECT_CARD` y `SUBMIT_MENTIRA_DECLARE_COLOR`.
- **Limitación del entorno**: no hay emulador Android ni ADB en este contenedor; la verificación fue mediante compilación Gradle y pruebas unitarias JVM.


---

## Validación: Títulos Únicos, Fluidez de Cartas y Ruleta Rusa 3D (2026-12-28)

- **Suite JVM (`./gradlew :app:testDebugUnitTest --console=plain`)**: **13 archivos, 147 pruebas aprobadas, 0 fallos, 0 errores, 0 omitidas** (anteriormente 143).
- **Nueva suite `ArcanaUiPolishAndRouletteSyncTest.kt` (4 pruebas)**:
  1. Verifica que las 23 entradas de `TableEventTitles.forSkill` tengan títulos no vacíos y subtítulos sin repetir el título.
  2. Verifica Ruleta Rusa en mesas de **2, 4, 6 y 8 jugadores**: activador excluido, 8 recámaras, orden exacto, impacto único de `+6` cartas y rechazo de doble disparo tras `revealReady`.
  3. Verifica ciclos repetidos de robo, jugada, descarte y cambio de turno en mesas de **2, 4, 6 y 8 jugadores** conservando el inventario exacto de 112 cartas.
  4. Verifica distribución semicircular de abanicos en `360dp`, `412dp`, `768dp` y `1280dp` para 2, 4, 6 y 8 jugadores.
- **Compilación (`compile_applet`)**: exitosa.
- **Limitación del entorno**: no hay emulador Android ni ADB en este contenedor; la verificación fue mediante compilación Gradle y pruebas unitarias JVM.


---

## Validación: Epidemia, reparto secuencial, audio y transición humano → bot (2026-12-28)

### Ejecutado realmente en este entorno
- **`deploy_firebase`**: `Firestore rules deploy completed` (se añadió validación opcional `lastEpidemiaChain` en `onlineRooms`).
- **`compile_applet`**: `Build succeeded - the applet is compiled`.
- **`./gradlew :app:testDebugUnitTest --console=plain`**: `BUILD SUCCESSFUL` (155 pruebas unitarias ejecutadas y aprobadas, incluyendo 7 nuevas pruebas en `ArcanaEpidemiaDrawOrderAndStallTest.kt`).
  - Epidemia con 2, 4 y 8 jugadores, horario/antihorario, rebote por Domo, exclusión de lanzador y portador, y serialización `epidemiaChainToMap`/`epidemiaChainFromMap`.
  - Corrección `Pierde Turno` + `Mala Fortuna` + `Domo` verificando `primaryVictimId == p3` y `orderedStepIds == [p3, p4, p1]`.
  - Reparto secuencial en dos niveles en `Mala Selección` y empate doble de `El Más Amado` siguiendo orden/dirección real de la mesa.
  - Política de audio independiente (`musicVolume` vs `sfxVolume`), silencio y enfriamientos para `CANCEL`, `TURN_PASS`, `DEFEAT`, `SHIELD_BLOCK` y `UI_TAP`.
  - Simulación humano → bot de hasta 120 pasos verificando inventario de 112 cartas y límites de `history` y `lastDrawDeliveries`.

### No verificable en este entorno (limitaciones honestas)
- No existe repositorio `.git` en el contenedor (no se pudo consultar historial Git ni crear punto de restauración en Git).
- No hay emulador Android ni ADB en este contenedor: no se ejecutaron pruebas instrumentadas, escucha real de audio en altavoces/auriculares, perfilado real de FPS/latencia en dispositivo ni sincronización online simultánea entre varios clientes físicos.


## Validación: Habilidad #24 Sacrificio
- **Fecha**: 2026-12-28
- **Suite nueva**: `ArcanaSacrificioTest.kt` (biblioteca en espacio 24 y texto oficial; 1/2/3 turnos → 2/4/6 cartas en orden estricto `lastDrawDeliveries`; 2 y 8 jugadores en sentido horario/antihorario; Domo individual rival vs coste propio inmune al Domo; consumo 1 a 1 de saltos sin contar turno de activación; idempotencia y rechazo de valores fuera de `1..3`; Bot IA; round-trip de `OnlineProcedurePublic` + `RESOLVE_SACRIFICIO`; Solo Herramienta).
- **Suites actualizadas de 23/9 a 24/8**: `ArcanaRestorationTest.kt`, `ArcanaEngineTest.kt`, `ArcanaSkillPreviewAndTextsTest.kt`.
- **Resultados verificados**:
  - `deploy_firebase`: reglas de Firestore desplegadas correctamente.
  - `compile_applet`: compilación correcta (APK debug).
  - `./gradlew :app:testDebugUnitTest --console=plain`: `BUILD SUCCESSFUL` (163/163 pruebas unitarias aprobadas tras corregir la aserción 8 reservados, el velo de paso en pruebas de saltos humanos y el texto resumen de Sacrificio en `ToolMatchEngine`).
- **Límites del entorno**: sin repositorio `.git` ni emulador Android/ADB para pruebas en vivo o multicliente real; validación ejecutada mediante compilación Gradle y pruebas locales JVM.


## Validación: Gráfica Quién Da Más, Mano Escalera, Reversa, Háptica, Aviso 4 s y Modo Privacidad

- **Compilación (`compile_applet`)**: `BUILD SUCCESSFUL` tras eliminar retornos no locales en lambdas inline de `ArcanaHandFan.kt`.
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: **173/173** aprobadas (`failures=0`, `errors=0`, `skipped=0`), incluyendo **10/10** nuevas en `ArcanaUxPolishAndPrivacyTest.kt`:
  - `QUIEN_DA_MAS_REVEAL_MIN_MS == 3000L`, puntajes exactos, ganador/perdedor/bote, empates, Domo en partidas de 2 y 8 jugadores.
  - Arco semicircular centrado para manos ≤ 10 y desplazamiento continuo en escalera para 18 cartas preservando orden, escala y alfa.
  - Reversa invierte la dirección lógica exactamente una vez sin mutar asientos ni manos de otros jugadores.
  - Política háptica dirigida (solo humano local afectado, respeta ajuste/hardware/velo de privacidad, sin bots ni remotos) y deduplicador acotado con patrones breves distintos.
  - Aviso de turno exacto a 4000 ms bloqueado en pausa, animaciones bloqueantes, turnos ajenos o repetición.
  - Ciclo revelar/re-bloquear mano en Modo Privacidad para 2, 4 y 8 jugadores humanos.
- **Límites del entorno no verificables aquí**: sin `.git` en el contenedor, sin emulador Android ni ADB para probar vibración física real, fluidez visual en pantalla, partidas Online con múltiples dispositivos reales ni ejecución en PC.


## Validación: Giro Reversa sin atasco y bot inicial sin bloqueo

- `compile_applet`: `BUILD SUCCESSFUL`.
- `./gradlew :app:testDebugUnitTest --console=plain`: **175/175** pruebas aprobadas (`failures=0`, `errors=0`, `skipped=0`), incluyendo 2 nuevas pruebas en `ArcanaUxPolishAndPrivacyTest.kt` (`reversaSpinTransformAlwaysReturnsExactRestAndRespectsDirectionAndReducedMotion` y `botLifecycleResetsCleanlyForNewMatchSoStartingBotNeverStalls`).
- Límites de entorno: sin `.git` ni emulador/ADB en este contenedor; pendiente verificación física de vibración, fluidez visual en Android/PC y partidas Online con varios dispositivos reales.


## 2026-12-29 — Validación: skins reales, 4 jugadores, Ruleta Rusa bots, IA justa y configuración de 24 habilidades
- **Compilación (`compile_applet`)**: Exitosa (tras corregir `proc.currentResponderId` en `OnlineProcedureDialog.kt` y agregar imports `rememberScrollState`/`verticalScroll` en `SettingsScreen.kt`).
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **17 suites, 184 pruebas, 0 fallos, 0 errores, 0 omitidas**.
  - Nueva suite `ArcanaBotsAndSkillConfigTest`: verifica 4 jugadores predeterminados (1 humano + 3 bots `EXPERTO`), cobertura de `SkillConfigSchema` para las 24 habilidades, round-trip Moshi + compatibilidad con JSON legado de `SkillOverride`, efecto real de `VINCULO_DE_SANGRE` inverso, `JUICIO_FINAL`, `SACRIFICIO`, `CADENAS_PERPETUAS` y `RULETA_RUSA` personalizados, IA evitando Domo y sesgo de asiento 0 en `JUICIO_FINAL`, `VINCULO_DE_SANGRE` fácil y `RULETA_RUSA` pasos 0 y 1.
- **Límites del entorno**: No hay emulador Android ni ADB ni repositorio `.git` en el contenedor; la verificación visual/interactiva en pantalla queda pendiente para el emulador en streaming.


## 2026-12-29 — Validación de Maldición del Mendigo, animaciones de bots y centro despejado
- Pruebas añadidas en `app/src/test/java/com/example/ArcanaBeggarAndBotAnimationsTest.kt` (4 pruebas) y actualizadas en `app/src/test/java/com/example/ArcanaEngineTest.kt` (regla explícita de donante `>= 1` carta y límite de 4 robos/turno).
- `compile_applet`: **Build succeeded**.
- `./gradlew :app:testDebugUnitTest --console=plain`: **BUILD SUCCESSFUL** (`suites=18 tests=188 failures=0 errors=0 skipped=0`).
- Limitaciones honestas del entorno: no hay repositorio `.git` ni emulador/ADB conectado para pruebas visuales en tiempo de ejecución desde el contenedor.


## 2026-12-29 — Validación de Reversa sin rotación de pantalla y Color Prohibido para el portador
- Se actualizó `ArcanaUxPolishAndPrivacyTest.kt` (`reversaSpinTransformNeverRotatesTheScreenInAnyProgressOrDirection`).
- Se añadió `colorProhibidoCasterCanPlayAndChainForbiddenColorWhileRivalsAreBlocked` en `ArcanaBeggarAndBotAnimationsTest.kt`.
- `compile_applet`: **Build succeeded**.
- `./gradlew :app:testDebugUnitTest --console=plain`: **BUILD SUCCESSFUL** (`suites=18 tests=189 failures=0 errors=0 skipped=0`).

### Validación — La Última Mentira, Cadenas Perpetuas, Divide y Vencerás y Pierde Turno
- **Compilación**: `compile_applet` → `Build succeeded - the applet is compiled`.
- **Pruebas unitarias**: `./gradlew :app:testDebugUnitTest --console=plain` → `BUILD SUCCESSFUL` (`suites=19 tests=194 failures=0 errors=0 skipped=0`).
- **Cobertura agregada/actualizada**:
  - `ArcanaMentiraChainsAndDivideTest.kt` (5 pruebas): declaración binaria sin filtrar color, detección exacta de verdad/mentira en «No, saqué otra» y «Sí, saqué la que me pediste», ausencia de HUD final bloqueante en `DIVIDE_Y_VENCERAS` y atribución real lanzador→objetivo en `CADENAS_PERPETUAS`.
  - Ajustados `ArcanaEngineTest.kt` (`DIVIDE_Y_VENCERAS` sin evento final bloqueante) y `ArcanaMentiraAndHandFanTest.kt` (bot declara `claimedHasColor` binario).
- **Límites del entorno**: No hay repositorio `.git` ni emulador/ADB disponible en el entorno; la validación visual/táctil y de audio en ejecución requiere prueba en el emulador en streaming o dispositivo.

## 2026-12-29 — Validación: Ojo de Senú (5 fases) y Divide y Vencerás (Arena de Polvo)
- **Compilación (`compile_applet`)**: `Build succeeded - the applet is compiled`.
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **19 suites, 194 pruebas, 0 fallos, 0 errores, 0 omitidas**.
- **Pruebas actualizadas**:
  - `ArcanaEngineTest.kt`: ahora verifica que `SkillPresentationBuilder.buildSharedEvent` emita el evento compartido de Arena de Polvo (`SkillId.DIVIDE_Y_VENCERAS`, `amount == 2`, `activatorId == "p2"`).
  - `ArcanaMentiraChainsAndDivideTest.kt`: `divideYVencerasEmitsSharedDustArenaEventAfterCompletion` confirma el evento compartido con `amount == 2`, `pendingProcedure == null` y `phase == GamePhase.PLAYING`.
- **Búsqueda de referencias antiguas**: sin referencias en `app/src/main/java` a `OjoDeSenuExchangeOverlay`, `DivideYVencerasProcedureContent` ni `DivideYVencerasShowcaseOverlay` (solo queda una mención informativa en un mensaje de aserción de `ArcanaBeggarAndBotAnimationsTest.kt`).
- **Limitaciones del entorno**: sin repositorio `.git` ni emulador Android/ADB para captura visual o prueba E2E en dispositivo real.


## 2026-12-30 — Validación del rediseño visual, foley general y Códice (28 entidades / 7 dimensiones)

- Compilación `compile_applet`: **BUILD SUCCESSFUL** tras actualizar `SettingsScreen.kt` de `category` a `dimension`.
- Suite de pruebas unitarias `./gradlew :app:testDebugUnitTest --console=plain`: **19 suites, 194 pruebas, 0 fallos, 0 errores, 0 omitidas**.
- Prueba `ArcanaUpdatePackageTest.charactersCatalogHasExactly28UniqueEntriesAcross7Dimensions` actualizada y aprobada (28 IDs/nombres únicos, 7 dimensiones × 4 entidades, índices `0..27`, título/descripción/historia/detalle curioso completos).
- Comprobación por `grep`: cero referencias residuales a `ColorProhibidoShowcaseOverlay` o al cubo rojo `+2` (`0xE69E192D`).
- Limitaciones del entorno: sin repositorio `.git`, sin emulador Android ni ADB disponibles; la validación visual/acústica en tiempo de ejecución queda pendiente para prueba manual en el emulador en streaming.


## 2026-12-30 — Validación corrección Ruleta Rusa (turno humano)

- `compile_applet`: **BUILD SUCCESSFUL**.
- `./gradlew :app:testDebugUnitTest --console=plain`: **19 suites, 195 pruebas, 0 fallos, 0 errores, 0 omitidas**.
- Nueva prueba de regresión `ArcanaBotLifecycleAndRouletteTest.botActivatedRouletteHandsTurnCleanlyToHumanAndHandlesMissingShooterId` aprobada.

## Restauración de sonidos reales de cartas
- `grep`: 0 referencias restantes a `ArcanaTableFoley` o `tableFoley` en `app/src`.
- `compile_applet`: BUILD SUCCESSFUL.
- `./gradlew :app:testDebugUnitTest --console=plain`: TOTAL suites=19 tests=195 failures=0 errors=0 skipped=0.
- Pendiente de validación manual auditiva en dispositivo/emulador (sin emulador ni ADB en este entorno).

## 2026-12-30 — Validación Paridad, Calidad Gráfica, Códice e Historieta
- **Compilación (`compile_applet`)**: `BUILD SUCCESSFUL` (después de corregir `ExpiredEffectEvent`, `HistoryEventKind.EFFECT_ENDED` e import `GraphicsQuality`).
- **Pruebas unitarias nuevas (`ArcanaParityAndLoreTest.kt`)**:
  - `colorProhibidoCasterCanChainBannedColorAndBreaksRuleForTable`
  - `colorProhibidoBreaksWithReverseCardAndPreservesBannerNotice` (detectó y permitió corregir la sobrescritura de `lastEffectBanner` en Reversa de 2 jugadores)
  - `graphicsQualityTiersAndDefaultsAreCoherent`
  - `losTerricolasAndCharacterLoreAreCompleteWithoutDuplicateIds`
  - `onlineRoomSnapshotPreservesDrawPileCount`
- **Resultado `./gradlew :app:testDebugUnitTest --console=plain`**: `BUILD SUCCESSFUL` (verificado por XML en este cierre).
- **Límite honesto**: Sin emulador Android ni ADB en este entorno; la verificación visual/táctil y la sincronización en vivo contra Firebase Firestore deben comprobarse en dispositivo o emulador.

## 2026-12-31 — Validación de Reconstrucción del Modo Historia
- **`compile_applet`**: `Build succeeded - the applet is compiled`.
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **21 suites, 205 tests, 0 failures, 0 errors, 0 skipped**.
  - Nueva suite `StoryModeTest` (5 pruebas): expedientes completos para las 28 entidades existentes, carga diferida de los 4 capítulos con IDs únicos y `characterId` válidos (y capítulos `ch_05`/`ch_06` sellados sin filtrar contenido), bloqueo secuencial de progreso, revelación progresiva de `StoryContinuityLedger` y reducción cromática de `StoryPalette.desaturateForManga`.
- **Verificación visual/sonora en dispositivo**: No disponible en este entorno (sin emulador ni ADB); requiere prueba en dispositivo/emulador para revisar encuadres, contraste y mezcla de audio ambiental.

## 2026-12-31 — Validación de Ruleta Rusa (6/8), La Última Mentira (10) y cambio de color en cartas negras / Color Prohibido
- **Compilación (`compile_applet`)**: `Build succeeded - the applet is compiled`.
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **22 suites, 210 tests, 0 failures, 0 errors, 0 skipped**.
  - Nueva suite `ArcanaRulesUpdateTest.kt` (5 pruebas): valores por defecto `6/8` en Ruleta Rusa, protección contra bucle infinito al reducir casillas (incluso con `bulletChamber` obsoleto > `chamberCount`), castigo de `10 cartas` en La Última Mentira, `hasColorChange = true` exclusivo en cartas negras con rueda posterior al efecto y exclusión obligatoria del color prohibido (humano y bots), y round-trip de serialización Online (`excludedColorOverride` y `pendingColorWheelForActivatorId`).
  - Suites actualizadas a los nuevos valores/reglas oficiales: `ArcanaEngineTest`, `ArcanaBotLifecycleAndRouletteTest`, `ArcanaMentiraAndHandFanTest`, `ArcanaMentiraChainsAndDivideTest`, `ArcanaUiPolishAndRouletteSyncTest` y `ArcanaSkillPreviewAndTextsTest`.
- **Límite del entorno**: Sin emulador Android ni ADB en este contenedor; la verificación visual/táctil de las ruedas de color y del tambor de 6 recámaras en Local y Online requiere prueba en emulador o dispositivo real.

## 2026-12-31 — Validación de Paridad Total Local → Online
- **Verificación de `firestore.rules`**: 39/39 entradas de `OnlineActionType` coinciden 1:1 con `isValidActionType(t)` (0 faltantes, 0 sobrantes).
- **Compilación (`compile_applet`)**: `Build succeeded - the applet is compiled` (tras sustituir `DRAW_CARD` por `ArcanaSfx.DRAW` y `displayShort` por `shortLabel()` en `OnlineViewModel.kt`).
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **22 suites, 211 tests, 0 failures, 0 errors, 0 skipped**.
  - Nueva prueba en `ArcanaRulesUpdateTest.kt`: `onlineSerializationPreservesSacrificeSkipReasonsAndEpidemiaChain`.
- **Límite del entorno**: Sin emulador Android ni ADB en este contenedor; la verificación visual, de audio y de sincronización multi-dispositivo en vivo requiere prueba en emulador o dispositivos reales.

## 2026-12-31 — Validación de Paridad de Animaciones, HUD, Habilidades e Inspección (Online ↔ Local)
- **`compile_applet`**: `Build succeeded - the applet is compiled`.
- **Pruebas unitarias (`./gradlew :app:testDebugUnitTest --console=plain`)**: `BUILD SUCCESSFUL` — **23 suites, 216 tests, 0 failures, 0 errors, 0 skipped**.
  - Nueva suite `app/src/test/java/com/example/arcana/OnlineParityTest.kt` (5 pruebas): eventos compartidos para efectos activos (9), resoluciones de procedimientos (11) e intros decorativos (8) excluyendo `MEZCLA_IMPERFECTA`, `RULETA_RUSA` y `EL_ULTIMO`; propagación de `lastActionEventId`, `recentlyExpired` e `history` sin filtrar cartas rivales en `OnlineRoomSnapshot.toProjectedGameState`; y bandera `CardDrawStep.faceDownOnly`.
- **Límite del entorno**: Sin emulador Android ni ADB en este contenedor; las animaciones en vivo, háptica de pulsación larga y sincronización entre múltiples dispositivos reales quedan pendientes de verificación manual en emulador o dispositivo.

---

## Validación 2026-12-31 — Optimización Extrema, Bots Unificados, `EL_ULTIMO` y Sync Incremental
- **Suite JVM (`./gradlew :app:testDebugUnitTest --console=plain`)**: **24 suites, 220 pruebas aprobadas, 0 fallos, 0 errores, 0 omitidas**.
- **Nueva suite `OptimizationAndParityBenchmarkTest.kt` (4 pruebas)**:
  1. `botTimingPolicyIsUnifiedAndBalancedAcrossModesAndDifficulties`: verifica rangos equilibrados unificados en todos los `GamePaceMode` y `BotDifficulty`, orden pausa robo >= jugada y `QUIEN_DA_MAS_REVEAL_MIN_MS = 3000ms`.
  2. `unoRaceClockSharesStartDeadlineAndRespectsFairFloors`: verifica pisos justos en 100 muestras por dificultad (`620/780/960ms`) y solapamiento de plazos desde el inicio común (`startMs`) sin apilar retrasos entre bots.
  3. `incrementalPrivateHandDiffSkipsUnchangedPlayersAndBots`: verifica `2` escrituras al iniciar partida (`forceWriteAll`), `0` escrituras cuando no cambia ninguna mano (UNO/dirección/turno), `1` escritura cuando solo cambia 1 humano, exclusión total de bots y detección exacta de intercambios (`OJO_DE_SENU`) con igual número de cartas.
  4. `eightPlayerLongMatchStressPreserves112CardInventoryAndMeasuresBotSpeed`: partida completa de 8 bots hasta `FINISHED`.
     - **Métrica real JVM medida**: `BENCHMARK_8P_BOTS steps=134 checks112=53 avgMs=1.368 maxMs=41.444 recycles=4 historySize=160 finalPhase=FINISHED`.
     - Detectó y corrigió un desborde real de `history` (`181 > 180`) en `ArcanaGameEngine.passOrEndTurn`.
- **Limitaciones honestas del entorno**: sin ADB, emulador Android interactivo ni perfilador GPU; las mediciones reales reportadas corresponden exclusivamente a JVM local (tiempos de decisión, conservación de 112 cartas, límites de historial y diff de escrituras). FPS, consumo de GPU/RAM real y latencia de red multi-dispositivo deben validarse en dispositivos físicos Android/PC.
