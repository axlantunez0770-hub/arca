# ARCANA — Reglas Oficiales Confirmadas

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`
- **Fuente:** `DeckFactory.kt`, `ArcanaGameEngine.kt`, `SkillLibrary.kt`

> **Restricción absoluta:** Ninguna IA puede modificar estas reglas por iniciativa propia.

## 1. Preparación y Composición del Mazo
- **Inventario exacto:** **112 cartas únicas** (verificado en tiempo de ejecución con `DeckFactory.verifyInventory`).
- **Habilidades por partida:** Exactamente **16 habilidades únicas** seleccionadas de las posiciones implementadas (sin duplicados).
- **Participantes:** No se permiten IDs de jugador duplicados (`startNewGame` valida y rechaza duplicados).
- **Cartas iniciales por jugador:** Definidas por `DeckFactory.CARDS_PER_PLAYER`.
- **Dirección inicial:** Horaria (`CLOCKWISE`) o Antihoraria (`COUNTER_CLOCKWISE`).

## 2. Turnos, Juego de Cartas y Encadenamiento
- Se juega sobre el color activo (`activeColor`) o coincidencia de número/símbolo, salvo efectos activos que lo alteren (`Daltonismo Global`, `Color Prohibido`).
- **Reversa (`REVERSE`):** Invierte el sentido de giro en la mesa.
- **Pierde Turno (`SKIP`):** Salta al siguiente jugador; puede ser redirigido por `Mala Fortuna` y propagado por `Epidemia`.
- **+2 Negro con cambio de color (`isBlackColorChangePlusTwo`):** Hace robar 2 cartas y cambia el color activo. **NO puede usarse para ganar como última carta** (si un jugador queda con 0 cartas tras jugarla, roba 1 carta de penalización automáticamente).

## 3. Robo de Cartas y Fin de Turno
- **Límite de robo normal por turno:** `DeckFactory.MAX_NORMAL_DRAW = 4` cartas.
- **Condición para pasar turno manualmente:** El jugador debe haber jugado al menos una carta válida **o** haber robado las **4 cartas** del turno (`canEndTurn`).
- **Maldición del Mendigo:** Impide robar normalmente del mazo si hay rivales con cartas; obliga a pedir 1 carta (límite de mano 4 para pedir). Los castigos `+2` siguen robando del mazo.
- **Penalizaciones mayores** (ej. Ruleta Rusa `+6`, La Última Mentira `+8`, Golpe en Cadena acumulativo, El Último `+5`) **no** se recortan al límite de robo normal.

## 4. Reciclaje del Mazo y Desempates
- El descarte se recicla en el mazo hasta **2 veces** (`deckRecycleCount`).
- Si tras el 2.º reciclaje el mazo vuelve a quedar en `0`, la partida finaliza por **menor suma numérica** (controlado en `ArcanaGameEngine.kt`).

## 5. Victoria y Bloqueos
- **Guardia de victoria:** Nunca se declara ganador mientras haya un procedimiento activo (`pendingProcedure != null` o `phase == PROCEDURE_PAUSED`).
- **Bajo Cero en 2 jugadores:** El rival no puede ganar mientras el congelamiento siga activo.
- **Cadenas Perpetuas:** Las cartas encadenadas quedan boca abajo y bloqueadas; no se pueden jugar, seleccionar, descartar ni intercambiar.

## 6. Ruleta Rusa (Reglas Confirmadas)
- Tambor de **8 recámaras**: **7 vacías** y **1 bala oculta** al azar.
- El **activador queda estrictamente excluido** de participar o recibir el disparo.
- Los participantes seleccionados se ordenan según el **sentido oficial de la mesa** a partir del jugador inicial elegido.
- **Recámara vacía:** Avanza al siguiente participante del grupo en orden oficial y suma 1 cámara.
- **Impacto (bala):** El participante alcanzado **roba 6 cartas** (`EffectCategory.CASTIGO`) y el procedimiento pasa a resultado final (`revealReady = true`).
- **Privacidad:** `bulletChamber` permanece oculto al jugador y **nunca** se envía a clientes en Online (`bulletChamber = -1` en vista cliente).

## 7. Privacidad Local y Reglas de Información
- En partidas con varios humanos en un mismo dispositivo (`localPrivacyModeEnabled = true`), el cambio de turno humano pasa por `AWAITING_PASS_DEVICE` ocultando la mano hasta que el participante confirme su identidad.
- El historial público filtra estrictamente entradas de categorías `SECRETO` o `PRIVADO`.


---

### Clarificación Confirmada — «La Última Mentira» (2026-12-27)
- **Diferencia con versión previa**: anteriormente se implementó como robo de 1 carta del mazo central con afirmación `SÍ / NO`. La regla confirmada exige que el objetivo elija **en secreto 1 carta desbloqueada de su propia mano**, declare libremente un color (verdad o mentira) y el retador decida **Aceptar** o **Acusar de mentira**.
- **Consecuencias oficiales sin cambios**: si el retador acierta (acepta una verdad o acusa una mentira), el objetivo roba **+8**; si el retador falla (acepta una mentira o acusa una verdad), el retador roba **+2**.
- **Caso límite**: si el objetivo no tiene cartas desbloqueadas disponibles, la fase de selección y declaración se omite de forma segura hacia la decisión del retador.
