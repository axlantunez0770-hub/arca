# ARCANA — Animaciones, Sonido y Ritmo

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`

## 1. Controlador Central de Ritmo (`ArcanaPaceController.kt`)
- **Modos (`GamePaceMode`):**
  - `TRANQUILO` (**predeterminado**, recomendado para principiantes y partidas familiares).
  - `NORMAL` (equilibrado).
  - `RAPIDO` (menor espera, nunca por debajo de pisos legibles).
- **Funciones centralizadas:**
  - `scaledDuration(baseMs, settings, minMs, maxMs)` — Aplica `animationSpeedMultiplier` y `reducedMotion`.
  - `botThinkDelayMs` / `botPostActionPauseMs` — Sincronizan bots con eventos.
  - `eventHudDurationMs` — Tiempo visible de avisos públicos (`+1800 ms` en Modo Aprendizaje).
  - `turnTransferDurationMs` — Transición entre turnos.
  - `describePublicEvent` / `isImportantEvent` — Mensajes claros (quién, qué, a quién, resultado) sin datos privados.

## 2. Inventario de Animaciones Existentes
- **Reparto inicial:** `ArcanaDealingCeremony` (respetando `dealCardMs`).
- **Juego / robo / castigos:** `MultiCardFlightOverlay` y `ArcanaTableEffects.kt`.
- **Cambio de turno:** `TurnTransferState` (estado bloqueante para evitar jugadas simultáneas).
- **Mezcla Imperfecta:** `MezclaImperfectaOverlay.kt` (reunir, barajar y redistribuir boca abajo).
- **Divide y Vencerás:** `DivideYVencerasOverlay.kt`.
- **Ojo de Senu:** `ArcanaSenuEagle.kt` (vuelo del águila y cambio privado 1 a 1).
- **Daltonismo Global:** `ArcanaDaltonismoPattern.kt`.
- **Presentación de habilidades:** `ArcanaSkillShowcase.kt` y `ArcanaTableTitles.kt`.
- **Ruleta Rusa (rediseño 6 fases):** `RuletaRusaCinematicOverlay.kt`:
  1. `LOAD_CYLINDER` — Tambor metálico de 8 recámaras (7 vacías + 1 bala oculta idéntica visualmente), clics individuales y giro.
  2. `SELECT_PARTICIPANTS` — Activador excluido + iluminación progresiva de avatares sobre mesa de madera oscura.
  3. `CHOOSE_STARTER` — Foco dorado al jugador inicial oficial, dirección y siguiente participante.
  4. `PARTICIPANT_TURN` — Sin `"BOT PENSANDO"`. Foco en personaje (humano o bot igual), cañón apuntando al asiento, pausa de suspenso y gatillo.
  5. `RESULT` — Vacía: clic seco y alivio; Impacto: estruendo breve, destello no gráfico y vibración de cámara.
  6. `CLOSING` — Resultado oficial (`+6 cartas`) y retorno fluido a la mesa.

## 3. Audio (`ArcanaAudio.kt` + `ArcanaSkillAudio.kt`)
- **Volúmenes independientes:** maestro, SFX y música, más interruptor de silencio y `animationsEnabled` independiente del audio.
- **Recursos clave de Ruleta Rusa:** `R.raw.sfx_roulette_click`, `R.raw.sfx_roulette_spin`, `R.raw.sfx_roulette_bang`.
- **Síntesis procedural en `ArcanaSkillAudio.kt`:** `playRouletteTick`, `playRouletteLock`, `playRouletteCylinderLoad`, `playRouletteChamberSpin`, `playRouletteSuspenseBeat`, `playRouletteDryRelief`.
- **Sincronización:** La animación **nunca** decide el resultado; únicamente reproduce el estado ya calculado por `ArcanaGameEngine.fireRoulette` (local) o el servidor/host (online).


### Actualización aditiva 2026-12-27 — Epidemia, Reacciones, Bots y Rotación de Mazos
- **`EpidemiaChainOverlay`**: hilo verde desde `primaryVictimId`, arcos de rebote cian sobre `blockedVictimIds`, diferenciación visual `+2` vs `Pierde Turno` y tira inferior con **todos** los participantes involucrados en orden (excluyendo lanzador y portador).
- **Reacciones (`PlayerReactionBubbleOverlay` / `ReactionTriggerButton`)**: 5 stickers vectoriales animados, no bloqueantes, máx. 1 por asiento y expiración de `2.4 s`.
- **Secuencia de turno de Bots**: los pasos `DRAW` se animan por completo antes de iniciar cualquier animación `PLAY`.
- **Optimización en `DeckRotationChainOverlay`**: `cardBackBrush`, `cardCorner` y `Stroke` cacheados fuera del bucle `Canvas` por cuadro.


---

### Actualización Visual y Sonora: Cartas GPU y Ruleta Rusa 3D (2026-12-28)
- **Abanico y vuelos en GPU**: `ArcanaSemicircleHandFan` usa `key(card.id)`, resortes amortiguados (`dampingRatio = 0.88f`) en `graphicsLayer` y `externalLiftHandled = true` en `ArcanaCardView` para eliminar rebotes dobles. `MultiCardFlightOverlay` y `TableVisualEventOverlay` leen `progress.value` solo en `graphicsLayer` con `FastOutSlowInEasing`.
- **Ruleta Rusa 3D**: tambor estriado + revólver lateral 3D con martillo articulado, fogonazo y humo estilizado, cámara individual por participante (`RouletteSpotlightActorStage`) y pistas deduplicadas de amartillado (`playRouletteHammerCock`), clic en seco (`playRouletteTriggerClick`) y transición de turno (`playRouletteTurnShift`).
