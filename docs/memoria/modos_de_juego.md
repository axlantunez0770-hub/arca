# ARCANA — Modos de Juego

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`

Los tres modos comparten el mismo catálogo (`SkillLibrary`), identidad visual y reglas oficiales, manteniendo estados y permisos independientes.

## 1. En Casa (`EnCasaGameScreen.kt` + `ArcanaViewModel.kt`)
- **Motor:** `ArcanaGameEngine` + `ArcanaBotEngine` + `ArcanaPaceController` + `BotTurnLifecycleController`.
- **Persistencia:** Room (`ArcanaDatabase` / `ArcanaRepository`) con pila de Undo (hasta 12 pasos).
- **Privacidad local:** `LocalPrivacyVeilScreen` oculta la mesa completa entre turnos humanos cuando `localPrivacyModeEnabled = true` y exige confirmar identidad.
- **Pausa:** Detiene bots, audio, animaciones y temporizadores. Diferencia `INTENTIONAL_PAUSE`, `NAVIGATION_AWAY` y `APP_SUSPENDED`.
- **Ritmo y aprendizaje:** Respeta `GamePaceMode` (`Tranquilo`, `Normal`, `Rápido`), `learningModeEnabled`, `autoPauseBetweenTurns` y `autoContinueAfterEvent`.

## 2. Solo Herramienta (`SoloToolScreen.kt` + `ToolMatchEngine.kt`)
- **Función:** Asistente para partidas físicas en mesa.
- **Reglas clave:** Respeta exactamente los jugadores configurados sin añadir ni eliminar participantes; renumera visualmente las habilidades 1–16 conservando IDs internos originales.
- **Interfaz:** Prioriza participantes/orden, jugador activo, botón grande **«TERMINÉ MI TURNO»**, modo manual/automático y finalizar partida.
- **Persistencia:** Guardado local en Room independiente del modo En Casa.

## 3. Online (`OnlineModeScreen.kt` + `OnlineViewModel.kt` + `FirestoreOnlineRepository.kt`)
- **Backend:** Firebase Auth (Google Sign-In / Credential Manager) + Firestore en tiempo real (`gen-lang-client-0019086725`, DB `ai-studio-android-arca-2356502d-fd9d-4164-809d-f020074a553d`).
- **Autoridad:** El host/servidor ejecuta `ArcanaGameEngine` y valida todas las acciones (`OnlineActionType`). Los clientes **nunca** reciben manos ajenas ni `bulletChamber`.
- **Pausa online:** Estrictamente individual/local (nunca pausa la sala global para los demás jugadores).
- **Bots online:** Usan `ArcanaPaceController.botThinkDelayMs(...)` con límites seguros para multijugador (`600..2600 ms`).
- **Ruleta Rusa online:** `OnlineProcedureDialog.kt` reutiliza `RuletaRusaCinematicOverlay` en modo solo-lectura sobre `OnlineProcedurePublic`.
