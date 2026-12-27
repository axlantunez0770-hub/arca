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
