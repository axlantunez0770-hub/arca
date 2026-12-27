# ARCANA — Registro de Decisiones y Cambios

- **Versión:** `2.4.0` | **Última actualización:** `2026-12-27`

---

## [CHG-2026-12-27-10] CAMBIOS CONFIRMADOS — Restauración de Animaciones, Identidad de Jugadores, Epidemia en Cadena e Historial Rediseñado
- **Componente:** `PlayerTraitEngine.kt`, `SkillAnimationRegistry.kt`, `ArcanaHistoryFormatter.kt`, `ArcanaHistoryDialog.kt`, `ArcanaSkillShowcasesExtra.kt`, `ArcanaSkillShowcase.kt`, `ArcanaSkillAudio.kt`, `ArcanaGameEngine.kt`, `ArcanaModels.kt`, `ArcanaTavernAvatars.kt`, `ArcanaTableView.kt`, `EnCasaGameScreen.kt`, `LocalPrivacyOverlay.kt`, `ArcanaRestorationTest.kt`.
- **Nota de historial:** Este entorno en la nube no contiene carpeta `.git` ni historial de GitHub; por tanto, las mejoras y restauraciones se reconstruyeron fielmente a partir del código existente y las reglas oficiales (no se inventó recuperación de commits inexistentes).
- **Nuevas decisiones implementadas:**
  - **Búsqueda Colorida limpia:** Se eliminaron variables residuales y la carta coincidente ahora despega desde el borde exterior de la lupa (`lensR * 1.18f`), manteniendo el centro del cristal completamente limpio en todo momento.
  - **Identidad y característica por partida (`PlayerTraitEngine`):** Calcula rasgos deterministas a partir de `MatchPlayerStats` reales (`El Acaparador`, `El Estratega`, `El Superviviente`, `El Temerario`, `El Castigado`, `El Intercambiador`, `El Congelado`, `El Intocable`), evita duplicados cuando hay alternativas válidas, omite jugadores sin actividad suficiente y nunca altera el perfil de cuenta ni las estrellas favoritas. Se muestra con insignia discreta (`PlayerTraitBadge`) en la esquina del retrato y en el resumen final de victoria.
  - **Epidemia en cadena real (`orderedEpidemiaVictims` + `EpidemiaChainEvent`):** Tanto `+2` como `Pierde Turno` se propagan ahora siguiendo estrictamente la dirección real de la mesa, excluyendo lanzador, portador inmune y objetivo primario, registrando bloqueos reales por `DOMO_IMPENETRABLE` (`blockedVictimIds`) y disparando la animación paso a paso `EpidemiaChainOverlay` con audio sincronizado (`playEpidemiaPulse`, `playEpidemiaChainHit`, `playEpidemiaBlocked`).
  - **Eliminación del foquito automático:** Se retiró `LearningHintBanner` (`Icons.Rounded.Lightbulb`) de `EnCasaGameScreen` y `LocalPrivacyOverlay`, conservando únicamente `ManualContinueBar` cuando la continuación automática está desactivada.
  - **Historial rediseñado (`ArcanaHistoryFormatter` + `ArcanaHistoryDialog`):** Cronológico con filtros (`Todo`, `Habilidades`, `Castigos`, `Estados`, `Cartas`), orden ascendente/descendente, iconos y colores por tipo, `Actor → Afectado(s)`, etiquetas de resultado/consecuencia, agrupación de repeticiones (`×N`) y limpieza de textos vagos como `"efecto aplicado"`.
  - **Registro central de animaciones (`SkillAnimationRegistry`) y `DedicatedSkillArchetypeOverlay`:** Las 23 habilidades implementadas quedan catalogadas con inicio, participantes, escena principal, efectos secundarios, audio, duración, transición, cierre, actualización de HUD y política de reproducción.
  - **Bajo Cero — secuencia cinematográfica de 12 pasos:** Enfoque al activador → enfoque al objetivo → encuadre dual → carga de esfera de hielo giratoria con partículas → **lanzamiento de bola de hielo real con estela glacial** → impacto directo, destello y retroceso → escarcha y cristales sobre el objetivo → sello visible `"CONGELADO · 4 TURNOS PROPIOS"` → regreso suave a la mesa, con audio sincronizado (`playBajoCeroCharge`, `playBajoCeroLaunch`, `playBajoCeroFreeze`).
- **Estado:** Implementado y verificado (**123/123 pruebas JVM aprobadas** y `compile_applet` exitoso).

## [CHG-2026-12-27-09] CAMBIOS CONFIRMADOS — Pulido Visual, Rotación de Mazos, Dado Completo y Perfil Persistente con Favoritos
- **Componente:** `SkillPresentationBuilder.kt`, `ArcanaTableTitles.kt`, `ArcanaTableCinematics.kt`, `ArcanaSkillShowcase.kt`, `ArcanaTavernAvatars.kt`, `ArcanaTableView.kt`, `ArcanaChrome.kt`, `ArcanaCharacterArt.kt`, `ArcanaModels.kt`, `ArcanaViewModel.kt`, `OnlineViewModel.kt`, `FirestoreOnlineRepository.kt`, `SetupAndSkillScreens.kt`, `EnCasaGameScreen.kt`, `CharacterPickerDialog.kt`, `SettingsScreen.kt`, `ArcanaGeneralUpdateTest.kt`.
- **Nuevas decisiones implementadas:**
  - **Búsqueda Colorida:** Se eliminó la carta que aparecía dentro del centro de la lupa; ahora el lente muestra únicamente cristal tintado translúcido con reflejo especular.
  - **Color Prohibido:** Rediseñada la animación con foco cálido radiante, anillo expansivo dorado, partículas y sello luminoso `"SELLADO"` en lugar del tono tétrico grisáceo.
  - **Rotación de Mazos:** Corregido el título erróneo `"MEZCLA PERFECTA"` por `"ROTACIÓN DE MAZOS"` en `SkillPresentationBuilder`, `ArcanaTableTitles` y comentarios de cinemática/mesa.
  - **Visibilidad del jugador superior:** Barra de efectos activos en filas horizontales desplazables (sin apilarse hacia abajo), margen superior seguro (`topSafeSeatY`) para asientos rivales y desplazamiento hacia el centro/abajo de `TableEventTitleOverlay`.
  - **Colores únicos y retratos mejorados:** `TavernSeatThemes` reemplazado por 8 tonos de alto contraste claramente distintos; los 21 personajes incorporan pedestal de doble capa, halo de hombros, cresta trasera y motas de luz.
  - **Dado completo en configuración:** El botón de dado en `SetupAndSkillScreens` ahora usa `randomizeSetupCharacter(...)` para cambiar **nombre y personaje** a la vez.
  - **Perfil de cuenta persistente y estrellas favoritas (`★`):** `GameSettings` añade `accountDisplayName`, `accountCharacterId` y `favoriteCharacterIds` (compatibles con JSON heredado vía Moshi). El perfil se coloca siempre primero en `En Casa` (editable por partida) y por defecto en `Online`, se gestiona en `Ajustes → Cuenta` y tanto el perfil como las estrellas favoritas se conservan aunque se actualice la app o se restablezcan velocidades/audio.
- **Estado:** Implementado y verificado (115/115 pruebas JVM aprobadas).

## [CHG-2026-12-26-08] CAMBIOS CONFIRMADOS — Actualización General: Bajo Cero (4 turnos propios), HUD Local, Sorteo Inicial y Reparación de Solo Herramienta
- **Componente:** `ArcanaGameEngine.kt`, `SkillLibrary.kt`, `SkillPreviewEngine.kt`, `ArcanaSkillAudio.kt`, `SkillSelectorEngine.kt`, `ToolMatchEngine.kt`, `ArcanaViewModel.kt`, `OnlineViewModel.kt`, `ArcanaChrome.kt`, `SetupAndSkillScreens.kt`, `SoloToolScreen.kt`, `ArcanaTableView.kt`, `ArcanaGeneralUpdateTest.kt`.
- **Nuevas decisiones implementadas:**
  - **Bajo Cero = exactamente 4 turnos propios** (`BAJO_CERO_TURNS = 4`) en En Casa, Solo Herramienta, guías y demostración; ya no depende de `N + 1`. Solo descuenta cuando el jugador congelado pierde efectivamente su turno propio por Bajo Cero. Se añadió audio cristalino de descongelación (`playBajoCeroThaw`) y animación de grietas/esquirlas de hielo (`BajoCeroThawBurstOverlay`) en el asiento afectado.
  - **HUD local completo en la mesa (`ArcanaTableView.kt`):** Muestra franja explícita de efectos activos con contadores de turnos propios restantes junto al nombre, contador de cartas, avatar y turno activo.
  - **Atmósfera dinámica de la mesa:** Tinte radial temporal sutil según efectos activos (escarcha Bajo Cero, sombreado de suspenso en Ruleta Rusa, escudo Domo, aura carmesí Vínculo, neblina Epidemia/Mala Fortuna) que desaparece al terminar el efecto.
  - **Sorteo aleatorio inicial una sola vez por partida nueva** en En Casa, Online (autoritativo del host) y Solo Herramienta; nunca se repite al pausar/reanudar/navegar.
  - **Reparación de Solo Herramienta:** Participantes bloqueados a los 2–8 elegidos (sin agregar en mitad de partida), botón grande `TERMINÉ MI TURNO` (`72.dp`), `DOMO_IMPENETRABLE` inmediato sobre el activador, `EL_MAS_AMADO = size * 3`, `JUICIO_FINAL` exacto 2p/3p+, y exclusión de espacios reservados/pendientes.
  - **Limpieza de animaciones de selección:** El sorteo aleatorio muestra únicamente animación + posición (`01/16`) + nombre sin descripción; la selección manual elimina `SkillThematicAnimation` superpuesta en la carta, añade `AUTOCOMPLETAR RESTANTES` y permite quitar/sustituir plazas en `Selected16Dialog`.
  - **Corrección de `SkillSelectorEngine.undo()`:** Restaura el `previousIndex` exacto incluso tras auto-inclusión, garantiza unicidad y tope estricto de 16 plazas.
- **Documentación PWA:** Se creó `docs/memoria/multiplataforma_pwa.md` con el plan realista y honesto de migración/despliegue en Firebase Spark (no desplegado aún porque este entorno es solo Android nativo).
- **Estado:** Implementado y cubierto con pruebas JVM.

## [CHG-2026-12-26-06] CAMBIOS CONFIRMADOS — Previsualización Interactiva Aislada de Habilidades (`▶`)
- **Componente:** `SkillPreviewEngine.kt`, `SkillPreviewOverlay.kt`, `RuletaRusaCinematicOverlay.kt`, `SetupAndSkillScreens.kt`, `ArcanaChrome.kt`, `SoloToolScreen.kt`, `SettingsScreen.kt`.
- **Nueva decisión:** Botón discreto de reproducción (`▶`, área táctil >= 48.dp) en cada habilidad (Biblioteca, Catálogo, detalle `VER DEMO`, Solo Herramienta y Configuración) que abre una simulación temporal aislada de 10 pasos usando `ArcanaTableView`, `ArcanaGameEngine`, `RevolverCylinderStage`, `SkillPresentationOverlay` y `ArcanaSkillAudio` reales. Incluye Reproducir / Pausar / Reanudar / Reiniciar / Anterior / Siguiente / Salir, respeta `GamePaceMode` y muestra estado pendiente honesto para los espacios 24–32.
- **Estado:** Implementado.
- **Motivo:** Permitir ver una representación fiel, ordenada y sin efectos secundarios de cada habilidad antes o fuera de la partida.

## [CHG-2026-12-26-07] CAMBIOS CONFIRMADOS — Simplificación y Estandarización de Textos de Habilidades
- **Componente:** `SkillLibrary.kt`, `ArcanaChrome.kt`, `SetupAndSkillScreens.kt`, `ProcedureOverlay.kt`, `OnlineProcedureDialog.kt`.
- **Nueva decisión:** Fuente única `SkillPlainGuide` y componente `SkillPlainGuideBlock` con formato `NOMBRE`, `¿QUÉ HACE?`, `¿CÓMO SE USA?`, `¿QUÉ PASA DESPUÉS?` e `IMPORTANTE`. Redacción cotidiana y directa para las 23 habilidades implementadas y los 9 espacios reservados sin modificar ninguna regla, cantidad ni excepción.
- **Estado:** Implementado.
- **Motivo:** Garantizar que cualquier jugador entienda cada habilidad a la primera lectura y con un único texto oficial en toda la app.

## [CHG-2026-12-26-01] CAMBIOS CONFIRMADOS — Sistema de Memoria Permanente
- **Componente:** `docs/memoria/*.md` (11 documentos).
- **Estado:** Implementado y verificado contra el código real.
- **Motivo:** Garantizar continuidad técnica, reglas oficiales y antiduplicación entre sesiones de IA y desarrolladores.

## [CHG-2026-12-26-02] CAMBIOS CONFIRMADOS — Corrección del Bloqueo de Bots
- **Componente:** `BotTurnLifecycle.kt`, `ArcanaViewModel.kt`, `EnCasaGameScreen.kt`.
- **Versión anterior:** Bandera `botJobActive` sin `Job` rastreado, sin token único y confundiendo pausa intencional con salida/suspensión de pantalla.
- **Nueva decisión:** Máquina de estados `BotTurnLifecycleState` + `MatchPauseReason` (`INTENTIONAL_PAUSE`, `NAVIGATION_AWAY`, `APP_SUSPENDED`) + `botJob: Job?` + token único por turno/procedimiento + limpieza garantizada en `finally`.
- **Estado:** Implementado y cubierto con pruebas unitarias JVM.
- **Motivo:** Evitar que salir o suspender mientras un bot piensa congele permanentemente el turno o duplique acciones.

## [CHG-2026-12-26-03] CAMBIOS CONFIRMADOS — Rediseño Cinematográfico de Ruleta Rusa
- **Componente:** `RuletaRusaCinematicOverlay.kt`, `ArcanaSkillAudio.kt`, `ProcedureOverlay.kt`, `OnlineProcedureDialog.kt`, `ArcanaViewModel.kt`.
- **Versión anterior:** Diálogo básico con barra de botones y diálogo genérico `"BOT PENSANDO"` en turnos de bot.
- **Nueva decisión:** Secuencia cinematográfica de 6 fases compartida por humanos y bots (carga de tambor de 8 recámaras sin revelar bala, selección progresiva, foco al jugador inicial, turno con cañón orientado y suspenso, resultado vacío/impacto no gráfico, cierre).
- **Estado:** Implementado, compilado y verificado en lógica de estado.
- **Motivo:** Mejorar inmersión medieval oscura manteniendo intactas las reglas oficiales y la autoridad del servidor en Online.

## [CHG-2026-12-26-04] CAMBIOS CONFIRMADOS — Control de Velocidad, Aprendizaje y Privacidad Local
- **Componente:** `ArcanaModels.kt`, `ArcanaPaceController.kt`, `LocalPrivacyOverlay.kt`, `ArcanaPauseOverlay.kt`, `EnCasaGameScreen.kt`, `SettingsScreen.kt`, `OnlineViewModel.kt`.
- **Versión anterior:** Clamping forzado de bots `.coerceIn(180L, 580L)` y velo parcial sobre la mesa renderizada.
- **Nueva decisión:** Modos `Tranquilo` (predeterminado), `Normal` y `Rápido`; `LocalPrivacyVeilScreen` a pantalla completa sin cartas renderizadas detrás; `LearningHintBanner`, `ManualContinueBar` e historial público filtrado.
- **Estado:** Implementado y verificado (93/93 pruebas previas aprobadas).
- **Motivo:** Hacer comprensible el ritmo de partida para principiantes y garantizar privacidad real al compartir dispositivo.

## [CHG-2026-12-26-05] CAMBIOS CONFIRMADOS — Rebuild Separado (`ARCANA Remix`)
- **Componente:** `app/build.gradle.kts`, `strings.xml`, `metadata.json`, `google-services.json`.
- **Nueva decisión:** `applicationId = com.aistudio.arcanaremix.qmtzbx`, `versionCode = 4`, `versionName = 2.0-remix`, ícono adaptativo propio y registro en Firebase `gen-lang-client-0019086725`.
- **Estado:** Implementado y compilado.
- **Motivo:** Permitir instalación paralela sin conflicto con la versión anterior.

## [OBS-001] ELEMENTOS OBSOLETOS (No recuperar)
- Clamping `.coerceIn(180L, 580L)` en `scheduleBotIfNeeded()` → sustituido por `ArcanaPaceController.botThinkDelayMs`.
- Presets `Rápido / Normal / Cinemático` en `SettingsScreen.kt` → sustituidos por `GamePaceMode` (`Tranquilo`, `Normal`, `Rápido`).
- Velo parcial de privacidad dentro de `ArcanaTableView` para `En Casa` → sustituido por `LocalPrivacyVeilScreen`.
- Diálogo `"BOT PENSANDO"` durante Ruleta Rusa → sustituido por `RuletaRusaCinematicOverlay`.
- `botJobActive` suelto sin `Job` ni token único → sustituido por `BotTurnLifecycleController` + `botJob: Job?`.

## [PROP-001] PROPUESTAS (No aprobadas aún)
- Definir habilidades oficiales para los espacios reservados 24–32 (requiere aprobación explícita del propietario).


## 2026-12-27 — Corrección de Epidemia, Sistema de Reacciones, Secuencia de Bots y Optimización Visual (aditivo)

> Política de protección de memoria: esta entrada es estrictamente aditiva; todo el historial previo permanece intacto.

- **Epidemia (`ArcanaGameEngine.kt` / `ArcanaSkillShowcasesExtra.kt`)**:
  - El hilo verde de `EpidemiaChainOverlay` ahora inicia estrictamente en `primaryVictimId` (nunca en `casterId` ni `ownerId`).
  - Se corrigió el rebote de `Domo Impenetrable` cuando el afectado primario de un `+2` o `Pierde Turno` tiene Domo: registra el rebote cian en `blockedVictimIds` y continúa propagando al resto de participantes válidos en el orden y dirección reales de la mesa.
  - Se añadió `pendingSkipReasons: Map<String, String>` a `EnCasaGameState` para distinguir con exactitud los saltos pendientes por `"Epidemia"` vs `"Mala Fortuna"` al consumirse en el turno propio de cada jugador.
  - La tira de mini-avatares inferior de `EpidemiaChainOverlay` muestra a todos los participantes involucrados en orden (sin tope de 2) y excluye visualmente a lanzador y portador.
- **Stickers de rasgos (`ArcanaTableView.kt`)**:
  - Retirados de las esquinas en vivo de `TavernPlayerSeat` y del HUD local durante la partida; permanecen exclusivamente en el resumen final de victoria.
- **Sistema de Reacciones (`ArcanaReactions.kt`, `ArcanaReactionUi.kt`, `ArcanaViewModel.kt`, `OnlineViewModel.kt`, `OnlineModels.kt`, `FirestoreOnlineRepository.kt`, `firestore.rules`)**:
  - Exactamente 5 reacciones vectoriales de fantasía oscura: `Alegría`, `Risa`, `Sorpresa`, `Enojo`, `Tristeza`.
  - Botón discreto de `48.dp` (`ReactionTriggerButton`) ubicado junto al HUD del jugador local (sin sobrecargar la barra superior ni tapar asientos). Panel flotante `Popup` con desplazamiento dependiente de densidad (`-62.dp`) hacia arriba.
  - Burbujas no bloqueantes junto al avatar correspondiente (`PlayerReactionBubbleOverlay`), máx. 1 por asiento, con expiración automática tras `2400 ms`.
  - Política de Bots (`BotReactionPolicy`): baja frecuencia, enfriamiento global de `9000 ms`, coherente con eventos públicos, sin filtrar cartas privadas ni retrasar turnos.
  - Sincronización Online mediante campo validado `lastReaction` en `onlineRooms/{roomCode}` (regla Acción E en `firestore.rules`, desplegada con `deploy_firebase`).
- **Secuencia de Animación de Bots (`ArcanaBotEngine.kt`, `ArcanaViewModel.kt`)**:
  - Se incorporó `BotStepKind` y `performBotTurnSteps(state)` para ejecutar los pasos del bot en orden cronológico estricto (`DRAW` → espera de llegada → `PLAY` o `PASS`).
- **Títulos y Rendimiento Visual (`ArcanaTableTitles.kt`, `ArcanaChrome.kt`, `ArcanaTableCinematics.kt`)**:
  - Límites de ancho, escala adaptativa, `maxLines = 2`/`1` y `TextOverflow.Ellipsis` para evitar recortes y solapamientos.
  - En `DeckRotationChainOverlay`, se almacenaron en `remember` los objetos `Brush`, `CornerRadius` y `Stroke` fuera del bucle por cuadro dentro de `Canvas`.


---

## Rediseño de Mesa en Semicírculo y Corrección de «La Última Mentira» (2026-12-27)

### 1. Manos en Semicírculo (2–8 jugadores, móvil y pantalla ancha)
- Se creó `ArcanaHandFan.kt` con la función geométrica pura `computeArcCardPlacements` y el componente `ArcanaSemicircleHandFan` para la mano inferior del jugador:
  - Distribución real sobre un arco semicircular con el centro vertical (`0°`), cartas exteriores inclinadas progresivamente hacia el interior y borde inferior orientado hacia el jugador.
  - Elevación, enderezamiento y escala animados para la carta seleccionada, badges de cadena numérica (`+n`) y dorsos bloqueados integrados en el mismo arco.
  - Desplazamiento horizontal solo como respaldo en pantallas estrechas cuando el mínimo de toque excede el ancho disponible.
- Se actualizó `OpponentCardFan` (`ArcanaTavernAvatars.kt`) para reutilizar `computeArcCardPlacements(..., isOpponent = true)` con `Alignment.TopCenter`.
- Se corrigió la orientación radial en `ArcanaTableView.kt`: `rotDeg = atan2(dy, dx) + 90f` (antes `- 90f`, que invertía los abanicos rivales apuntando hacia su dueño en vez del centro de la mesa). Se ajustaron dinámicamente radios, anchos de abanico y márgenes seguros para 2, 3, 4, 5, 6, 7 y 8 jugadores.

### 2. Corrección de «La Última Mentira» (`LA_ULTIMA_MENTIRA`) — Flujo de 7 Fases
- **Diferencia respecto a la implementación previa (conservada en historial)**: anteriormente `submitMentiraSetup` robaba 1 carta del mazo central (`drawPile`) hacia la mano del desafiado y pedía responder `SÍ / NO` respecto al color solicitado. Con la especificación confirmada, el retado **no roba del mazo**: selecciona en secreto **1 carta desbloqueada de su propia mano**, declara libremente cualquier color (verdad o mentira) y el retador decide **Aceptar** o **Acusar de mentira**. Se mantienen intactas las consecuencias oficiales (`+8` al desafiado si el retador acierta, `+2` al retador si falla).
- Nuevas acciones y protección de privacidad:
  - Motor: `submitMentiraSelectCard(state, cardId)` y `submitMentiraDeclareColor(state, declaredColor)` en `ArcanaGameEngine.kt`; `claimedColor: CardColor? = null` retrocompatible en `PendingProcedure`; `submitMentiraClaim` mantenido como adaptador compatible.
  - Caso límite de `0` cartas desbloqueadas gestionado sin bloqueo (avanza directamente al paso 3 para decisión del retador).
  - Bots (`ArcanaBotEngine.kt`): completan pasos 0, 1, 2 y 3 usando únicamente información pública (no inspeccionan cartas privadas ni `drawnMentiraCardId`).
  - Online (`OnlineModels.kt`, `OnlineViewModel.kt`, `firestore.rules`): agregadas las acciones `SUBMIT_MENTIRA_SELECT_CARD` y `SUBMIT_MENTIRA_DECLARE_COLOR` (desplegadas en Firestore). `drawnMentiraCardId` nunca se publica en `onlineRooms/{roomCode}`; `revealedMentiraCard` solo se incluye cuando `revealReady == true`.
  - Interfaz compartida (`ArcanaUltimaMentiraUi.kt`, `ProcedureOverlay.kt`, `OnlineProcedureDialog.kt`): indicador `Reto → Carta → Declara → Veredicto`, dorso sellado por defecto con botón opcional para que solo el objetivo revise su elección local, y carta de revelación con giro 3D (`rotationY`).
- **Nota arquitectónica honesta (Online)**: al usar arquitectura autoritativa del anfitrión sin Cloud Functions, `engineState` reside en el dispositivo del anfitrión; los documentos públicos de sala, la UI del retador, registros e historial permanecen libres de filtraciones hasta la revelación.
