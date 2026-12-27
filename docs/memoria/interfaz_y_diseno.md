# ARCANA — Interfaz y Diseño Visual

- **Versión:** `2.1.0` | **Última actualización:** `2026-12-26`

## 1. Identidad Visual Confirmada
- **Estética:** Medieval oscura, adulta, de fantasía y magia arcana (sin neón ni futurismo).
- **Materiales y paleta (`ui/theme/Color.kt`):** Obsidiana oscura (`ObsidianNight`, `ObsidianSurface`, `ObsidianElevated`), bordes de piedra/metal (`ObsidianCardBorder`), oro antiguo (`AntiqueGold`, `AntiqueGoldBright`), pergamino (`ParchmentText`), ceniza (`MutedAsh`), carmesí (`ArcaneCrimson`), ámbar (`ArcaneAmber`) y escudo (`ArcaneShield`).
- **Mesa física:** `ArcanaTableView.kt` con mesa redonda oscura, iluminación ambiental cálida, avatares con pedestal (`ArcanaTavernAvatars.kt`), indicadores claros de dirección (`ArcanaDirectionArrows.kt`) y cartas físicas (`ArcanaCardView.kt`).
- **Edición Remix:** Ícono adaptativo propio en zafiro/turquesa/oro (`#051B29`) e insignia `EDICIÓN II · v2.0` en `HomeScreen.kt`.

## 2. Accesibilidad y Ergonomía
- Objetivos táctiles mínimos de **48.dp** en todos los botones, chips e iconos interactivos.
- `contentDescription` en iconos/imágenes informativos y `testTag` en `snake_case` en controles primarios.
- Soporte `reducedMotion` y desactivación independiente de `animationsEnabled` sin apagar el audio.
- Recordatorio táctil suave tras 4 s de inactividad en turno humano local (respetando ajustes y pausa).
- `LocalPrivacyVeilScreen` **reemplaza** por completo `ArcanaTableView` en `AWAITING_PASS_DEVICE` (cero cartas privadas en el árbol de Compose durante la entrega).
- `LearningHintBanner` y `ManualContinueBar` muestran avisos compactos sin tapar cartas ni personajes.

## 3. Elementos Eliminados / Prohibidos (NO reintroducir)
- Presets antiguos `Rápido / Normal / Cinemático` en `SettingsScreen.kt` (reemplazados por `GamePaceMode`: **Tranquilo ★**, **Normal**, **Rápido**).
- Diálogo genérico `"BOT PENSANDO"` durante **Ruleta Rusa** (sustituido por `RuletaRusaCinematicOverlay`).
- Velo de privacidad parcial superpuesto sobre las cartas renderizadas en `EnCasaGameScreen.kt` (sustituido por pantalla completa `LocalPrivacyVeilScreen`).
- Recorte forzado de pausa de bots `.coerceIn(180L, 580L)` (sustituido por `ArcanaPaceController.botThinkDelayMs`).
- Estética futurista, colores neón o violencia gráfica.


---

### Diseño de Mesa: Abanicos Semicirculares (2–8 Jugadores) y UI de «La Última Mentira» (2026-12-27)
- **Mano inferior (`ArcanaSemicircleHandFan`)**: arco semicircular real (`computeArcCardPlacements`) con carta central vertical, laterales inclinadas hacia el interior, elevación animada de selección y scroll horizontal solo como respaldo en pantallas angostas con manos muy grandes.
- **Manos rivales (`OpponentCardFan`)**: comparten `computeArcCardPlacements(..., isOpponent = true)` con `Alignment.TopCenter` y rotación corregida `atan2(dy, dx) + 90f` para que el arco curvo mire hacia el centro de la mesa y la base de cada carta hacia su propietario en mesas de 2 a 8 jugadores.
- **Interfaz de «La Última Mentira» (`ArcanaUltimaMentiraUi.kt`)**: compartida entre En Casa (`ProcedureOverlay.kt`) y Online (`OnlineProcedureDialog.kt`), con indicador de fases, protección visual por dorso sellado y botón opcional para que solo el objetivo verifique su propia elección, más revelación con animación 3D `rotationY`.
