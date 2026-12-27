# ARCANA — Inteligencia Artificial y Bots

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`

## 1. Dificultades (`ArcanaBotEngine.kt`)
- **`FACIL`:** Decisiones simples/aleatorias con mayor margen de error.
- **`MEDIO`:** Evalúa color predominante, cartas útiles y objetivos coherentes.
- **`EXPERTO`:** Prioriza amenazas reales (menor mano), evita gastar recursos sobre `Domo Impenetrable` cuando aplica y optimiza procedimientos (`Ruleta Rusa`, `Búsqueda Colorida`, etc.).

## 2. Restricciones de Información (Obligatorias)
- Los bots **no** conocen la posición de la bala en Ruleta Rusa (`bulletChamber`).
- Los bots **no** inspeccionan cartas futuras del mazo ni manos privadas ajenas fuera de las reglas oficiales (ej. `Ojo de Senu`).
- En `Ruleta Rusa`, las decisiones del bot se presentan mediante el mismo `RuletaRusaCinematicOverlay` que las de humanos (sin mostrar `"BOT PENSANDO"` ni pensamientos internos).

## 3. Ritmo y Pausas (`ArcanaPaceController.kt`)
- `botThinkDelayMs(difficulty, settings)`: respeta `GamePaceMode`, suma `+450 ms` en Modo Aprendizaje y mantiene un piso legible (`>= 450 ms`).
- `botPostActionPauseMs(settings, isImportantEvent)`: pausa tras ejecutar una acción (`+550 ms` extra en Modo Aprendizaje para eventos importantes).
- En `En Casa`, el bot espera a que terminen animaciones bloqueantes (`AnimationPlaybackState.BLOCKING`), pausa intencional y espera manual (`awaitingManualContinue`).

## 4. Ciclo de Vida Anti-Bloqueo (`BotTurnLifecycle.kt`)
Estados explícitos:
- `IDLE` — Sin tarea de bot activa.
- `THINKING` — Esperando pausa de pensamiento con token único.
- `PAUSED` — Detenido por pausa intencional, navegación fuera o suspensión de app.
- `RESUMING` — Recuperando control tras salir/volver o reanudar.
- `EXECUTING` — Ejecutando exactamente una acción autoritativa.
- `COMPLETED` — Token marcado en `lastCompletedToken` (impide doble ejecución).
- `CANCELLED` — Corrutina cancelada limpiamente o liberada tras error.

Motivos de pausa (`MatchPauseReason`):
- `INTENTIONAL_PAUSE` — Prioridad máxima; solo se libera cuando el usuario pulsa **CONTINUAR**.
- `NAVIGATION_AWAY` — Al salir a Home u otra pantalla; cancela `botJob` sin dejar `isBotThinking = true` y se reanuda al volver (`resumeFromNavigationReturn` / `resumeSavedEnCasa`).
- `APP_SUSPENDED` — `ON_PAUSE`/`ON_STOP`; se libera limpiamente y continúa automáticamente en `ON_RESUME` si no había pausa intencional.

Guardias de seguridad:
- **Token único:** `matchId|T{turnNumber}|{phase}|P{playerId}|D{draws}|S{discardSize}|PR...`.
- **Cancela `botJob` y `rouletteShotJob`** al salir/pausar; `finally` siempre limpia `botJobActive`, `botJob`, `isBotThinking` y `thinkingBotName`.
- **Recuperación tras error:** `releaseOnError()` impide bloqueos permanentes si ocurre una excepción.
