# ARCANA — Arquitectura Técnica

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`

## 1. Tecnologías Verificadas (`app/build.gradle.kts`)

- **Lenguaje / Build:** Kotlin, Gradle Kotlin DSL, KSP (`google.devtools.ksp`), AGP.
- **SDK:** `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`, Java `11`.
- **UI:** Jetpack Compose + Material 3 (`androidx.compose.bom`), `material-icons-extended`, Coil (`coil-compose`).
- **Estado y Asincronía:** `ViewModel` / `AndroidViewModel`, `MutableStateFlow`, Kotlin Coroutines (`kotlinx-coroutines-android`, `kotlinx-coroutines-core`).
- **Persistencia local:** Room (`androidx.room.runtime`, `androidx.room.ktx`, `room-compiler` KSP) + `SharedPreferences` vía Moshi (`GameSettingsRepository`).
- **Serialización / Red:** Moshi (`moshi-kotlin`, `moshi-kotlin-codegen` KSP), Retrofit, OkHttp.
- **Backend / Multijugador:** Firebase BoM (`firebase-firestore`, `firebase-auth`), Credential Manager + Google Sign-In (`androidx.credentials`, `googleid`).
- **Pruebas:** JUnit 4, `kotlinx-coroutines-test`, Robolectric, Compose UI Test.
- **Configuración de proyecto:** `applicationId = "com.aistudio.arcanaremix.qmtzbx"`, `namespace = "com.example"`, `versionCode = 4`, `versionName = "2.0-remix"`.
- **Nota:** `secrets` plugin usa `.env` / `.env.example`. No se modifica `debug.keystore` ni `signingConfigs`.

---

## 2. Mapa Real de Archivos (`app/src/main/java/com/example/`)

### Entrada y Tema
- `MainActivity.kt` — Activity principal Edge-to-Edge y enrutamiento de destinos `AppDestination`.
- `ui/theme/{Color.kt, Theme.kt, Type.kt}` — Paleta medieval oscura, tipografía y formas M3.

### Control Central
- `arcana/ArcanaViewModel.kt` — Orquestador de estado local (`ArcanaUiState`), navegación (`navigateTo`/`goBack`), pausa intencional vs navegación vs suspensión, corrutinas de bots, animaciones bloqueantes, `fireRoulette` y persistencia.

### Datos (`arcana/data/`)
- `ArcanaModels.kt` — Modelos centrales: `ArcanaCard`, `CardColor`, `CardKind`, `EffectCategory`, `SkillId`, `PendingProcedure`, `EnCasaGameState`, `HistoryEntry`, `GamePaceMode`, `GameSettings`, `VisualEvent`, `TurnTransferState`, `MezclaImperfectaAnimState`.
- `DeckFactory.kt` — Generación oficial del mazo de 112 cartas y verificación de inventario (`verifyInventory`).
- `SkillLibrary.kt` — Catálogo de las 32 posiciones oficiales (23 implementadas + 9 reservadas), `SkillPlainGuide` (fuente única en lenguaje sencillo) y helpers `bySlot`, `byId`, `plainGuideFor`, `isCounterBased`, `durationModeFor`, `procedureTypeFor`.
- `ArcanaCharacters.kt` — Identidad visual de los 21 personajes (`defaultName`, categoría, colores, estilo de idle).
- `ArcanaDatabase.kt` — Base de datos Room y `ArcanaRepository` (guardado/carga de partidas `En Casa` y `Solo Herramienta` con pila Undo).
- `GameSettingsRepository.kt` — Persistencia Moshi de `GameSettings` (compatible hacia atrás con JSON antiguos).
- `OnlineMatchRepository.kt` — Interfaz y tipos base para estado de disponibilidad online.

### Motor de Reglas e IA (`arcana/engine/`)
- `ArcanaGameEngine.kt` — Motor autoritativo único para reglas de partida, jugadas encadenadas, robos, reciclaje del mazo, contadores de efectos, todos los procedimientos de las 23 habilidades, Ruleta Rusa (`configureRoulette`, `setRouletteStarter`, `fireRoulette`) y victoria.
- `ArcanaBotEngine.kt` — Decisiones tácticas de bots por dificultad (`FACIL`, `MEDIO`, `EXPERTO`) para turnos y procedimientos.
- `BotTurnLifecycle.kt` — Máquina de estados determinista (`IDLE`, `THINKING`, `PAUSED`, `RESUMING`, `EXECUTING`, `COMPLETED`, `CANCELLED`), motivos de pausa (`INTENTIONAL_PAUSE`, `NAVIGATION_AWAY`, `APP_SUSPENDED`) y token único anti-duplicación.
- `ArcanaPaceController.kt` — Fuente única de verdad para escalado de animaciones, pausas de bots, duración de avisos, descripciones públicas seguras, pistas de Modo Aprendizaje y filtrado de historial público.
- `SkillPreviewEngine.kt` — Simulación temporal aislada de 10 pasos para cada habilidad implementada (y estado honesto pendiente para los espacios 24–32), ejecutando el motor real sobre copias locales sin tocar el estado global.
- `SkillPresentationBuilder.kt` — Construcción de presentaciones cinemáticas para habilidades.
- `SkillSelectorEngine.kt` — Selección aleatoria o manual deslizable de 16 habilidades.
- `ToolMatchEngine.kt` — Motor ligero de asistencia física para el modo `Solo Herramienta`.

### Audio (`arcana/audio/`)
- `ArcanaAudio.kt` — `SoundPool` y `MediaPlayer` para SFX (`PLAY_CARD`, `DRAW`, `REVERSE`, `ROULETTE_CLICK`, `ROULETTE_SPIN`, `ROULETTE_BANG`, etc.) y vibración.
- `ArcanaSkillAudio.kt` — Síntesis procedural de audio por habilidad y señales metálicas de Ruleta Rusa (`playRouletteCylinderLoad`, `playRouletteChamberSpin`, `playRouletteSuspenseBeat`, `playRouletteDryRelief`).

### Multijugador Online (`arcana/online/`)
- `OnlineModels.kt` — Modelos públicos/privados (`OnlineRoomSnapshot`, `OnlineProcedurePublic`, `OnlineActionType`). Nunca expone `bulletChamber` ni manos privadas a otros clientes.
- `FirestoreOnlineRepository.kt` — Sincronización en tiempo real con Firestore, salas de 5 dígitos y persistencia de estado.
- `OnlineAuthHelper.kt` — Autenticación mediante Google Sign-In / Credential Manager.
- `OnlineViewModel.kt` — Coordinación host-autoritativa, cola de acciones, temporizador de bots usando `ArcanaPaceController`.
- `OnlineProcedureDialog.kt` — Procedimientos online; reutiliza `RuletaRusaCinematicOverlay` en modo solo-lectura sobre el estado del servidor y `SkillPlainGuideBlock` para instrucciones unificadas.

### UI (`arcana/ui/screens/` y `arcana/ui/components/`)
- Pantallas: `HomeScreen.kt`, `SetupAndSkillScreens.kt`, `EnCasaGameScreen.kt`, `OnlineModeScreen.kt`, `SoloToolScreen.kt`, `SettingsScreen.kt`.
- Componentes clave:
  - `ArcanaTableView.kt` — Mesa redonda compartida entre En Casa, Online y la simulación aislada de habilidades.
  - `SkillPreviewOverlay.kt` — Demostración interactiva aislada de 10 pasos con controles Reproducir/Pausar/Reanudar/Reiniciar/Anterior/Siguiente/Salir.
  - `LocalPrivacyOverlay.kt` — `LocalPrivacyVeilScreen` (reemplaza la mesa durante el cambio de mano), `LearningHintBanner`, `ManualContinueBar`.
  - `ArcanaPauseOverlay.kt` — Pausa medieval oscura con controles rápidos opcionales (ritmo, aprendizaje, animaciones).
  - `ProcedureOverlay.kt` — Procedimientos de las 23 habilidades en En Casa (delega `RULETA_RUSA` a `RuletaRusaCinematicOverlay` y usa `SkillPlainGuideBlock`).
  - `RuletaRusaCinematicOverlay.kt` — Experiencia cinematográfica de 6 fases compartida por En Casa (humanos y bots) y Online; expone `RevolverCylinderStage` (`internal`) para su reutilización real en la vista previa.
  - Otros componentes visuales: `ArcanaCardView.kt`, `ArcanaCharacterArt.kt`, `ArcanaChrome.kt` (incluye `SkillPlainGuideBlock` y `SkillDetailDialog` con botón `VER DEMO`), `ArcanaColorWheels.kt`, `ArcanaDaltonismoPattern.kt`, `ArcanaDirectionArrows.kt`, `ArcanaPrismColorSelector.kt`, `ArcanaSenuEagle.kt`, `ArcanaSkillEmblem.kt`, `ArcanaSkillShowcase.kt`, `ArcanaTableCinematics.kt`, `ArcanaTableEffects.kt`, `ArcanaTableTitles.kt`, `ArcanaTavernAvatars.kt`, `ArcanaTavernScene.kt`, `CharacterPickerDialog.kt`, `DivideYVencerasOverlay.kt`, `MezclaImperfectaOverlay.kt`, `SkillThemes.kt`.

---

## 3. Flujo de Dependencias

`UI (Screens/Components)` → `ArcanaViewModel` / `OnlineViewModel` → `ArcanaGameEngine` + `ArcanaBotEngine` + `ArcanaPaceController` + `BotTurnLifecycleController` → `DeckFactory` / `SkillLibrary` / `ArcanaModels`.

- La UI **nunca** calcula resultados de habilidades ni de Ruleta Rusa.
- En Online, **el host/servidor** es la autoridad única de estado; los clientes solo envían `OnlineActionType`.
