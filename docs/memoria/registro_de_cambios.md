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


---

## Corrección de Títulos Duplicados, Fluidez de Cartas y Ruleta Rusa 3D (2026-12-28)

### 1. Eliminación de títulos duplicados de habilidades
- **Causas raíz encontradas y corregidas**:
  1. `ArcanaTableView.kt`: `TableEventTitleOverlay` mostraba `TableEventTitles.forSkill(...)` en paralelo con `SkillPresentationOverlay` (y durante `RuletaRusaCinematicOverlay`). Ahora `SkillPresentationOverlay` y `RuletaRusaCinematicOverlay` son los dueños exclusivos de su título mientras están activos.
  2. `ArcanaTableView.kt` (`TopMagicEffectsPanel`): filtradas las notificaciones instantáneas cuyo `skillId` coincide con la presentación central activa para no repetir el nombre arriba y al centro.
  3. `ProcedureOverlay.kt`: eliminada la línea redundante `"NOMBRE: ${skillMeta.name}"` dentro de las instrucciones desplegables (el encabezado del modal ya muestra el título).
  4. `OnlineProcedureDialog.kt`: cambiado `includeName = true` a `includeName = false` en `SkillPlainGuideBlock`.
  5. `SkillPreviewOverlay.kt`: la barra superior muestra `"SIMULACIÓN DE HABILIDAD"` cuando el centro ya presenta el nombre de la habilidad y suprime `eventTitle` duplicado cuando hay `presentation`.
  6. `ArcanaSkillShowcase.kt` (`GenericSkillCinematicOverlay`): limpia prefijos redundantes si `headlineText` comienza con el propio nombre de la habilidad.

### 2. Fluidez y rendimiento de cartas
- **Causas raíz encontradas y corregidas**:
  1. **Doble resorte en conflicto**: `ArcanaSemicircleHandFan` y `ArcanaCardView` animaban ambos la elevación vertical con resortes distintos (`-20dp` + `-18dp`). Se añadió `externalLiftHandled: Boolean = false` a `ArcanaCardView` para que el abanico sea el único dueño del movimiento, y la elevación interna de `ArcanaCardView` pasó a GPU `graphicsLayer { translationY = ... }`.
  2. **Claves ausentes**: añadidas claves estables `key(card.id)` y `key(lCard.id)` en `ArcanaHandFan.kt` para evitar saltos o asignaciones cruzadas de estado al jugar o robar cartas.
  3. **Layout thrash en GPU**: reemplazados `animateDpAsState` + `.offset(...)` en `ArcanaHandFan.kt` por `animateFloatAsState` con amortiguamiento crítico (`dampingRatio = 0.88f`) en `graphicsLayer`, más entrada suave al montar cartas robadas.
  4. **Vuelos de cartas (`ArcanaTableEffects.kt`)**: movida la lectura de `progress.value` dentro de `graphicsLayer` (cero recomposición por fotograma) con interpolación cúbica `FastOutSlowInEasing`, rotación de salida/aterrizaje natural y fundido suave para humanos y bots.

### 3. Rediseño cinematográfico 3D de Ruleta Rusa
- Nuevo módulo `RuletaRusaRevolver3D.kt`:
  - `RevolverCylinderStage`: tambor metálico 3D estriado con 8 recámaras idénticamente selladas (sin revelar jamás la bala), ribetes de latón, sombreado direccional y brillos sobre madera oscura.
  - `Revolver3DSideProfile`: revólver lateral 3D en perspectiva con empuñadura de nogal, medallón, armazón de acero pavonado, martillo articulado (`hammerPull`), tambor giratorio, fogonazo radial y columna de humo estilizada (no gráfica).
  - `RouletteSpotlightActorStage`: escenario individual por participante con acercamiento de cámara, foco dramático, entrada del revólver 3D, pausa de silencio, alivio o impacto.
- Audio sincronizado y deduplicado (`ArcanaSkillAudio.kt`, `ArcanaViewModel.kt`, `RuletaRusaCinematicOverlay.kt`): eliminada la llamada duplicada a `ROULETTE_SPIN` en el ViewModel; añadidos `playRouletteHammerCock`, `playRouletteTriggerClick` y `playRouletteTurnShift` con deduplicación por `shot.id`.


## Actualización — Rediseño de presentación de habilidades y nueva dirección cinematográfica de Ruleta Rusa (2026-12-28)
- **Presentación general de habilidades**:
  - `SkillPresentationBuilder.kt`: eliminados los `headlineText` que repetían el título (`ROTACIÓN DE MAZOS`, `DOMO IMPENETRABLE`, `CONGELAMIENTO`, `GOLPE EN CADENA`); ahora muestran descripciones breves de participante y consecuencia.
  - `ArcanaTableTitles.kt`: incorporado `cleanSubtitle(title, subtitle)` para evitar cualquier repetición de título en subtítulo, ajuste automático de fuente según longitud, supresión de `VisualEventType.ROULETTE_SHOT` (propiedad exclusiva de `RuletaRusaCinematicOverlay`).
  - `ArcanaSkillShowcase.kt` y `ArcanaSkillShowcasesExtra.kt`: títulos autoescalados, subtítulos escalonados vía `graphicsLayer` y salidas limpias sin interferencia.
- **Ruleta Rusa integrada en la mesa 3D**:
  - Retirada la ruleta de balas/casquillos (`RevolverCylinderStage`) y cualquier flecha indicadora tanto de la partida real (`RuletaRusaCinematicOverlay.kt`) como de la previsualización (`SkillPreviewOverlay.kt`).
  - `RuletaRusaRevolver3D.kt`: nuevo `TableRevolver3D` metálico con volumen, apertura real de tambor, inserción estilizada de carga única sin revelar la recámara, giro con inercia natural, reflejo especular controlado, sombra de contacto dinámica, martillo articulado, fogonazo y humo no gráfico; nuevo `RouletteAuraParticipant` con aura roja y partículas controladas respetando las skins auténticas (`characterId`) de humanos y bots; nuevo `RouletteTurnPickupStage` con transición de toma del revólver y reacciones de alivio/impacto.
  - `ArcanaSkillAudio.kt`: añadidos sonidos mecánicos deduplicados `playRouletteDrumOpen`, `playRouletteDrumClose` y `playRoulettePickup`.
  - `ArcanaTableView.kt`: zoom suave de cámara GPU (`1.06f`) sobre la mesa real mientras Ruleta Rusa está activa.
  - `RuletaRusaCinematicOverlay.kt`: escenario semitransparente que deja visible la mesa real, secuencia de 4 fases de preparación y síntesis visual deduplicada para paridad en modo Online cuando el servidor avanza la cámara o `revealReady`.


---

## Corrección del orden de efectos, Epidemia, sistema de audio y bloqueos de turno (2026-12-28)

### Diagnóstico y causas raíz reales
1. **Epidemia**:
   - En `applySkipWithMalaFortuna`, cuando Mala Fortuna redirigía un `Pierde Turno` a un jugador protegido por `DOMO_IMPENETRABLE`, `primaryVictimId` quedaba en `null` y retrocedía erróneamente a `immediateSkipped.id`.
   - `EpidemiaChainOverlay` reconstruía el orden en Compose en lugar de consumir una lista única autoritativa emitida por el motor.
   - `lastEpidemiaChain` no se persistía ni proyectaba en `OnlineRoomSnapshot` / `FirestoreOnlineRepository` / `firestore.rules`.
2. **Distribución secuencial de castigos en dos niveles**:
   - `ArcanaViewModel.handleStateTransitions` iteraba `next.players` (orden fijo de asientos `0..n-1`) en vez del orden real de entrega del motor.
   - `MALA_SELECCION`, `JUICIO_FINAL` y el empate doble de `EL_MAS_AMADO` no reordenaban destinatarios según el orden y dirección reales de la mesa.
3. **Sistema de audio**:
   - `ArcanaAudio` ejecutaba `MediaPlayer.prepare()` en el hilo principal para 3 MP3 grandes (`sfx_card_shuffle`, `sfx_skill_activate`, `sfx_roulette_bang`) y `seekTo`/`start` también en Main.
   - `SoundPool` estaba limitado a 4 canales (`setMaxStreams(4)`), provocando cortes en ráfagas.
   - Faltaban señales diferenciadas para `CANCEL`, `TURN_PASS`, `DEFEAT`, `SHIELD_BLOCK`, `UI_TAP` y ambiente continuo vinculado a `musicVolume`.
4. **Bloqueos / demora en transición humano → bot**:
   - `scheduleBotIfNeeded()` aplicaba doble espera bloqueante (`awaitBotReady(true)` antes de `thinkMs` + `delayRespectingPause(thinkMs)` + `awaitBotReady(true)` otra vez).
   - `persistEnCasa()` serializaba `EnCasaGameState` + 12 copias del `undoStack` con Moshi sobre `Dispatchers.Main`.
   - `state.history` crecía sin cota en partidas largas.

### Cambios aplicados
- `ArcanaModels.kt`: `orderedStepIds` + `authoritativeSteps()` en `EpidemiaChainEvent`; `DrawDeliveryOrder` + `lastDrawDeliveries` en `EnCasaGameState` (compatibles hacia atrás).
- `ArcanaGameEngine.kt`: `orderPlayerIdsByTurn`, `buildEpidemiaStepIds`, `appendHistoryBounded` (tope 180 entradas), registro de `DrawDeliveryOrder` (tope 24) en `drawCardsForPlayer`, corrección del `primaryVictimId` en `applySkipWithMalaFortuna` cuando `mfTargetId` tiene Domo, y orden real por turno/dirección en `MALA_SELECCION`, `JUICIO_FINAL` y empate doble de `EL_MAS_AMADO`.
- `ArcanaSkillShowcasesExtra.kt`: `EpidemiaChainOverlay` consume exclusivamente `chain.authoritativeSteps()`.
- `OnlineModels.kt`, `FirestoreOnlineRepository.kt`, `OnlineViewModel.kt`, `firestore.rules`: sincronización y validación de `lastEpidemiaChain` en salas online + despliegue de reglas con `deploy_firebase`, más señal `TURN_PASS`.
- `ArcanaDatabase.kt` y `ArcanaViewModel.kt`: serialización/escritura en `Dispatchers.IO` con guardado conflado sin bloqueo del hilo UI, `undoStack` acotado (8 en memoria / 6 en disco), cola de dibujo secuencial estricta basada en `lastDrawDeliveries`, y pensamiento concurrente del bot durante la transición sin acortar animaciones (la ejecución sigue estrictamente bloqueada por `awaitBotReady(true)`).
- `ArcanaAudio.kt` y `ArcanaSkillAudio.kt`: `SoundPool` ampliado a 10 canales, precarga y reproducción de `MediaPlayer` en `Dispatchers.IO`, `ArcanaAudioPolicy` pura, variación orgánica de tono, nuevas señales de fantasía oscura (`CANCEL`, `TURN_PASS`, `DEFEAT`, `SHIELD_BLOCK`, `UI_TAP`) y dron ambiental opcional en bucle controlado por `musicVolume`.


## Implementación de la habilidad #24: Sacrificio
- **Fecha**: 2026-12-28
- **Biblioteca y modelos**:
  - `SkillId.SACRIFICIO(24)`, `PendingProcedureType.SACRIFICIO` y `PendingProcedure.sacrificedTurns` (`ArcanaModels.kt`).
  - `SkillLibrary.IMPLEMENTED_COUNT` elevado de `23` a `24` (`RESERVED_COUNT = 8`, espacios reservados `25..32`) con la descripción oficial exacta y guía clara de turnos sacrificados (`SkillLibrary.kt`).
- **Motor y reglas (`ArcanaGameEngine.kt`)**:
  - `initiateSkillProcedure` inicializa `pendingPlayerIds` en orden real de mesa (`orderPlayerIdsByTurn`) empezando tras el activador.
  - `resolveSacrificio(state, sacrificedTurns)` valida `1..3`, idempotencia y `step == 0`, calcula `2 / 4 / 6` cartas por rival y entrega **secuencialmente todas las cartas de cada rival antes de pasar al siguiente** reutilizando `drawCardsForPlayer` (con `lastDrawDeliveries`, sin encadenamientos circulares).
  - El `Domo Impenetrable` de cada rival bloquea únicamente su propio robo sin cancelar a los demás.
  - El coste propio del activador se suma a `pendingForcedSkips` (`"Sacrificio"`), **no cuenta el turno de activación**, se consume **uno a uno** en sus próximos turnos normales y **NO queda bloqueado por el propio Domo del activador**.
  - Registra esperadas frente a robadas por rival (`actual/expected`, `(Domo)`, `(mazo agotado)`) en `revealSummary` e `history`, y gestiona correctamente el agotamiento del mazo sin dejar modales huérfanos.
- **Bot IA (`ArcanaBotEngine.kt`)**:
  - Evaluación de `Sacrificio` considerando amenazas rivales, tamaño de mano, turnos pendientes y Domos activos, con fallback seguro anti-bloqueo.
- **Visuales, audio y vista previa**:
  - Tema carmesí/oro (`SkillThemes.kt`), emblema de reloj de arena y daga ritual (`ArcanaSkillEmblem.kt`), título de mesa (`ArcanaTableTitles.kt`), arquetipo y animación `SACRIFICE_PACT` (`SkillAnimationRegistry.kt`, `ArcanaSkillShowcasesExtra.kt`), escenario de 10 pasos (`SkillPreviewEngine.kt`) y firma sonora oscura (`ArcanaAudio.kt`, `ArcanaSkillAudio.kt`).
- **Modos Casa, Online y Solo Herramienta**:
  - `ArcanaViewModel.resolveSacrificio`, `ProcedureOverlay` (selector claro de 1/2/3 próximos turnos, `testTag` y áreas ≥ 48 dp, aviso explícito si el activador tiene Domo).
  - `OnlineActionType.RESOLVE_SACRIFICIO`, `OnlineProcedurePublic.sacrificedTurns`, validación en host (`OnlineViewModel.kt`), selector en `OnlineProcedureDialog.kt` y reglas actualizadas/desplegadas en `firestore.rules` (incluyendo `lastEpidemiaChain` en `create` y `update Action D`).
  - `ToolMatchEngine.kt` y `SoloToolScreen.kt` con selector de 1/2/3 turnos y resumen preciso (`turnos sacrificados` en lugar de `+cartas` genérico).


## Actualización UX: Gráfica Quién Da Más, Mano Escalera, Reversa 3D, Háptica Dirigida, Aviso 4 s y Modo Privacidad

- **Quién Da Más (`QuienDaMasResultsChart.kt`, `ProcedureOverlay.kt`, `OnlineProcedureDialog.kt`, `ArcanaViewModel.kt`)**:
  - Gráfica vertical animada con avatares reales (`TavernMiniAvatar`), puntajes exactos del motor (`quienDaMasScores`, menor gana, mayor recibe el bote salvo Domo/empate), insignia de corona para el ganador, bote (`+$potCount`) para quien paga, soporte para 2–8 jugadores con desplazamiento horizontal cuando hay > 5.
  - Retención mínima obligatoria de **3,0 s** (`QUIEN_DA_MAS_REVEAL_MIN_MS = 3000L`): bloquea el botón `CONTINUAR` (`REVELANDO…`) y retiene a los bots hasta cumplir el mínimo.
- **Mano en escalera (`ArcanaHandFan.kt`)**:
  - Manos de hasta 10 cartas (12 en pantalla ancha) conservan el arco semicircular centrado sin scroll forzado.
  - Manos mayores pasan a modo escalera continuo carta por carta (`computeStairCardPlacement`), con arrastre horizontal (`Animatable` + resorte con velocidad), profundidad/escala/opacidad progresivas y botones `‹`/`›` de `48.dp` (`hand_stair_prev` / `hand_stair_next`) más indicador de ventana visible.
  - Corregido error D8 `$$$$$NON_LOCAL_RETURN$$$$$` reemplazando retornos etiquetados dentro de lambdas inline (`key`, `BoxWithConstraints`, `forEachIndexed`) por bloques `if/else` estructurados.
- **Reversa (`ArcanaTableView.kt`)**:
  - Giro 3D visual completo de la mesa (`rotationZ = ±360°`, `rotationX` de inclinación y pullback de cámara) mediante `graphicsLayer` GPU, deduplicado por clave de evento (`evt_<id>` o respaldo por cambio de dirección en Online), suavizado con `reducedMotion` (±10°), sin alterar asientos, manos ni estado lógico.
- **Vibración háptica dirigida (`ArcanaHaptics.kt`, `ArcanaAudio.kt`, `ArcanaModels.kt`, `SettingsScreen.kt`, `ArcanaViewModel.kt`, `OnlineModeScreen.kt`)**:
  - Patrones breves diferenciados (`CARD_DRAW`, `PENALTY`, `FREEZE`, `TURN_SKIPPED`, `NEGATIVE_SKILL`, `TURN_REMINDER`), deduplicador acotado (`HapticEventDeduplicator`), comprobación de hardware (`hasVibrator()`), ajuste `eventHapticsEnabled` en Configuración (`settings_event_haptics_switch`).
  - Solo vibra para el jugador humano local afectado (nunca por bots, otros jugadores locales ni jugadores remotos Online).
- **Aviso de turno 4 s (`ArcanaHaptics.kt`, `EnCasaGameScreen.kt`, `OnlineModeScreen.kt`)**:
  - `ArcanaHapticPolicy.canStartTurnReminder` + `TURN_REMINDER_DELAY_MS = 4000L`, limitado a una sola vez por turno, cancelado por interacción o fin de turno y pausado durante pausa o animaciones bloqueantes.
- **Modo Privacidad local (`LocalPrivacyOverlay.kt`, `ArcanaViewModel.kt`, `EnCasaGameScreen.kt`)**:
  - Banner explícito `"ES TU TURNO · TOMA EL TELÉFONO"`, avatar ampliado (`86.dp`), resumen público con `"Siguiente en turno"` en dirección real, y botón explícito `"Ocultar mis cartas y pasar teléfono"` (`en_casa_hide_hand`) en la barra superior que invoca `viewModel.hideCurrentHand()` para volver a bloquear la mano.
- **Nota de entorno**: no existe repositorio `.git` en el contenedor.


## Corrección de bloqueo en Reversa y bloqueo de bot al inicio de partida

- **Reversa (`ArcanaTableView.kt`, `ArcanaViewModel.kt`)**:
  - Causa raíz: `LaunchedEffect` se reiniciaba/cancelaba a mitad del giro (`920 ms`) cuando expiraba `activeVisualEvent` (`800 ms` en humano) o cambiaba `discardPile.size`, omitiendo `snapTo(0f)` y dejando la mesa inclinada/girada.
  - Solución: ejecución en `Job` propio (`reverseSpinScope`), deduplicación por `reverseEventId` y firma de cambio de dirección, cierre garantizado en `finally` con `withContext(NonCancellable) { reverseSpinAnim.snapTo(0f) }`, limpieza en `DisposableEffect`, helper puro `computeReversaSpinTransform` que devuelve reposo exacto (`0°, 0°, 1f`), y duración de `REVERSE_DIR` humano alineada a `1020 ms`.
- **Bot atascado "pensando…" al inicio (`ArcanaViewModel.kt`)**:
  - `launchEnCasaGame()` ahora invoca `cancelBotJobAndResetUi(MatchPauseReason.NONE)`, `botTurnLifecycle.resetForNewMatch()`, limpia `quienDaMasRevealShownAtMs` y restablece todas las banderas de pausa, animaciones y pensamiento antes de repartir.
  - `skipDealingAnimation()`, `resumeFromForeground()` y `resumeFromNavigationReturn()` recuperan automáticamente si `phase == DEALING` sin `dealingJob` activo y limpian cualquier `pauseReason` residual.
  - `awaitBotReady()` añade salvaguarda de 10 s para liberar banderas `BLOCKING` huérfanas (si su `Job` ya terminó) sin romper pausas intencionales ni confirmaciones manuales.
  - `scheduleBotIfNeeded()` verifica `botJob?.isActive == true` sin condición de carrera y acota su limpieza `finally` al `Job` propietario.


## 2026-12-29 — Skins reales en hechizos, 4 jugadores predeterminados, Ruleta Rusa bots, IA justa y configuración detallada de 24 habilidades
- **Skins reales en presentaciones y efectos**: Se añadieron `activatorCharacterId`/`targetCharacterId` opcionales en `SkillPresentationState`, `InstantSkillNotification` y `ColorSearchAnimState`, propagados desde `ArcanaViewModel`, `SkillPresentationBuilder` y `SkillPreviewEngine`. Se pasó `characterId` real en todas las llamadas a `TavernMiniAvatar` dentro de `ArcanaSkillShowcase`, `ArcanaSkillShowcasesExtra`, `ArcanaChrome`, `ArcanaTableEffects`, `ProcedureOverlay` y `OnlineProcedureDialog`.
- **4 jugadores predeterminados (1 humano + 3 bots Experto) y vestidor local temporal**: `ArcanaUiState.setupPlayers` ahora inicia con 1 humano y 3 bots `BotDifficulty.EXPERTO`; `ArcanaViewModel.initialSetupPlayers` asigna skins únicas variadas a los 3 bots en cada inicio manteniendo la skin de cuenta en el asiento 0. Se añadió aviso explícito en el vestidor de En Casa (`SetupAndSkillScreens` y `EnCasaGameScreen`) indicando que el cambio es temporal y no altera Online ni la skin de cuenta.
- **Ruleta Rusa con auto-disparo de bots sin botón**: Se ocultó el botón de disparo para bots en `ProcedureOverlay` y `OnlineProcedureDialog`, se reforzó el aviso visual de auto-disparo en `RuletaRusaCinematicOverlay` y `fireRoulette`, y se protegió `scheduleBotIfNeeded` / `finally` para que `botTurnLifecycle` no quede bloqueado ni muestre "Bot pensando".
- **IA de bots más inteligente y justa (`ArcanaBotEngine`)**: Se evitó atacar jugadores con Domo en todas las dificultades y en `chooseCardsToPlay` (`unprotectedCount == 0`), se priorizó `DOMO_IMPENETRABLE` cuando corresponde y se evitó desperdiciar `EQUILIBRIO_PERFECTO`, se corrigió el sesgo de asiento 0 en `JUICIO_FINAL` y `MEZCLA_IMPERFECTA`, se añadió evaluación de dirección en `ROTACION_DE_MAZOS`, selección inteligente en `MALA_SELECCION`/`COLOR_PROHIBIDO`, y adaptación de `SACRIFICIO` a `SkillOverride`.
- **Configuración detallada de las 24 habilidades**: Se extendió `SkillOverride` de forma retrocompatible, se creó `SkillConfigSchema.kt` cubriendo las 24 habilidades implementadas, se conectaron las reglas reales en `ArcanaGameEngine.kt` conservando intactas las reglas oficiales por defecto, y se rediseñó `SkillEditDialog` en `SettingsScreen.kt` con controles desplazables específicos por habilidad (`48.dp`, `testTag`s y botón `Oficial`).


## 2026-12-29 — Maldición del Mendigo multidestino, HUD boca abajo, animaciones de bots (Ojo de Senu / Mendigo / Mala Selección) y centro despejado
- **Reglas de Maldición del Mendigo (`ArcanaGameEngine.kt`, `ArcanaBotEngine.kt`)**:
  - `beggarEligibleDonors` ahora exige `hand.size > 1` con al menos 1 carta desbloqueada: ningún donante puede quedar en 0 cartas.
  - Se añadió `maxBeggarStealFromDonor`, `beggarCanStillAct` y `beggarReceiveCards(state, donorPlayerId, cardIds)` (delegando `beggarReceiveCard` para compatibilidad Online). El límite de 4 aplica a `drawsThisTurn` (permitiendo repartir hasta 4 robos entre distintos jugadores), no al tamaño total de la mano.
  - `passOrEndTurn` mantiene bloqueado pasar turno antes de 4 robos salvo cuando literalmente no quedan donantes elegibles ni cartas en el mazo (`beggarCanStillAct == false`).
  - `ArcanaBotEngine.performBotTurnSteps` bajo Mendigo ahora roba en bucle hasta 4 cartas repartidas entre distintos donantes (`hand.size > 1`), emitiendo `donorId` y `amount` en cada `BotTurnStep` para animar cada vuelo.
- **HUD de robo boca abajo y al revés (`BeggarStealOverlay.kt`, `EnCasaGameScreen.kt`)**:
  - Se reemplazó el `AlertDialog` por `BeggarStealOverlay` en dos pasos: selector de donante con avatares reales y mano centrada boca abajo/al revés (`ArcanaCardBack` rotada 180°), deslizable horizontalmente (`LazyRow`), con cartas bloqueadas deshabilitadas, contador de selección y botón `ROBAR (X)` que cierra el HUD para mostrar el vuelo real hacia el jugador.
- **Animaciones de bots y vuelos reales (`ArcanaModels.kt`, `ArcanaTableEffects.kt`, `ArcanaViewModel.kt`)**:
  - Nuevo `VisualEventType.CARD_STEAL`: `MultiCardFlightOverlay` origina el vuelo en el asiento real del donante (`actorId`) hacia el receptor (`targetId`).
  - `triggerOjoExchangeAnimation` extraído y compartido entre humanos y bots en `scheduleBotIfNeeded()` con pausa real y sonido; además los bots ya no se saltan `DIVIDE_Y_VENCERAS`, `MALA_SELECCION` ni `OJO_DE_SENU`, y esperan `awaitBotReady(waitForBlockingAnim = true)` tras cada procedimiento.
- **Centro de la mesa despejado (`ArcanaTableView.kt`)**:
  - `isBotThinking` se oculta durante animaciones y procedimientos activos.
  - `TableEventTitleOverlay` se movió a la parte superior (`TopCenter`, `padding(top = 86.dp)`) y se suprime durante vuelos de cartas, `OjoDeSenuExchangeOverlay` y `ColorSearchSequenceOverlay`.


## 2026-12-29 — Reversa fluida sin rotar la pantalla y exención del lanzador en Color Prohibido
- **Reversa (`ArcanaTableView.kt`, `ArcanaTableCinematics.kt`)**:
  - Se eliminó la rotación 3D de toda la pantalla (`rotationZ`, `rotationX`, `scale`, `cameraDistance`) y el job `reverseSpinJob` del contenedor raíz `arcana_table_root`. `computeReversaSpinTransform` ahora devuelve siempre `ReversaSpinTransform.REST`.
  - Se rediseñó `ReversaTableOverlay` con una ilusión fluida de cambio de sentido sobre la mesa: dos estelas orbitales luminosas con puntas de flecha recorriendo la elipse de la mesa (frenando y acelerando hacia el nuevo sentido), doble onda de choque central, volteo 2D horizontal sedoso del emblema central y chispas tangenciales.
- **Color Prohibido (`ArcanaGameEngine.kt`, `ArcanaTableView.kt`, `ArcanaBotEngine.kt`, `SkillLibrary.kt`)**:
  - Se añadieron `bannedColorEffect` y `bannedColorForPlayer(state, playerId)` para eximir al portador que lanzó `COLOR_PROHIBIDO` (`sourcePlayerId`).
  - Se actualizó `canPlayCard`, `canChainCards`, `hasAnyLegalPlay`, normalización de `playCards`, `ArcanaBotEngine.bestColorInHand` y el abanico de mano en `ArcanaTableView` para que quien prohibió el color pueda jugar y encadenar cartas de ese color (ej. `3 Rojo + 3 Verde`), mientras los rivales siguen bloqueados.
  - Se actualizó la descripción en `SkillLibrary.kt` para reflejar la regla.

### Ajuste de La Última Mentira, Cadenas Perpetuas, Divide y Vencerás y Pierde Turno
- **La Última Mentira**: Se reemplazó la declaración de color específico por respuesta binaria («Sí, saqué la que me pediste» / «No, saqué otra») en el motor (`submitMentiraClaim`, `resolveLaUltimaMentira`), la IA de bots (`ArcanaBotEngine`) y la interfaz compartida de En Casa y Online (`ArcanaUltimaMentiraUi`, `ProcedureOverlay`, `OnlineProcedureDialog`). Se corrigió la evaluación de veracidad cuando se responde «No, saqué otra» para no inventar un color falso ni juzgar mal la declaración.
- **Cadenas Perpetuas**: Se creó `CadenasPerpetuasSeatOverlay` en `ArcanaTableCinematics.kt` con dos cadenas forjadas de hierro y oro disparándose desde el asiento del lanzador hasta el jugador afectado, cerrando en grilletes cruzados, candado biselado con chispas y etiqueta compacta sobre el asiento. Se vinculó `actorId` en `ArcanaViewModel` al emitir `VisualEventType.CHAINS_LOCKED` (humanos y bots).
- **Divide y Vencerás**: Se eliminó el HUD final redundante de descarte/cenizas tras resolver la habilidad tanto en En Casa (`ArcanaViewModel`) como en Online (`SkillPresentationBuilder`).
- **Pierde Turno**: Se mejoró `PierdeTurnoSeatOverlay` y `drawSkipSymbol3D` con sello de carga cardinal en origen, lanza carmesí-dorada con chispas en trayectoria recta, destello de impacto, doble onda de choque, asentamiento seco con micro-vibración y bisel dorado en el símbolo `Ø`.

## 2026-12-29 — Rediseño visual de Ojo de Senú y reconstrucción de Divide y Vencerás (Arena de Polvo)
- **Ojo de Senú (`OjoDeSenuCinematic.kt`)**: reemplaza el antiguo `OjoDeSenuExchangeOverlay` (eliminado de `ArcanaTableView.kt`) por una cinemática anime continua de 5 fases reutilizando `SenuEagleSprite` y `ArcanaCardBack` (siempre boca abajo, duración base `3200ms`, sin límite superior artificial de 2 cartas en `exchangeCount` y sin alterar las reglas de `ArcanaGameEngine.resolveOjoDeSenuExchange`):
  1. Invocación mágica con sello rúnico, energía y destello.
  2. Aproximación y extracción escalonada de cartas boca abajo con estela y partículas.
  3. Retirada hacia un portal arcano lateral portando las cartas.
  4. Regreso desde un portal opuesto dorado con las cartas nuevas agrupadas.
  5. Entrega escalonada en la mano del activador y despedida con plumas doradas.
- **Divide y Vencerás (`DivideYVencerasArena.kt`)**: eliminados el antiguo HUD modal `DivideYVencerasOverlay.kt` y `DivideYVencerasShowcaseOverlay` de `ArcanaSkillShowcase.kt`. Reconstruido desde cero sobre la mesa:
  - `DivideDustArenaFloor`: Arena de Polvo integrada debajo de los mazos centrales en `ArcanaTableView.kt`, visible para todos los jugadores.
  - `DivideYVencerasArenaOverlay`: sincronizada mediante `Animatable` único compartido (`externalProgress`) con el suelo; fase `SELECTING` con conteo boca abajo en vivo y fase `DISINTEGRATING` con erosión diagonal tipo chasquido hacia el vórtice de la arena y audio `playGenericSkillPresentation(SkillId.DIVIDE_Y_VENCERAS)`.
  - `DivideYVencerasSelectorContent` en `ProcedureOverlay.kt`: selector compacto accesible (`48.dp`, `testTag("divide_confirm_button")`) sincronizando el conteo en vivo.
  - Sincronización Online (`SharedPresentationEvent.amount` + `OnlineViewModel.activeDivideArena` deduplicado por `ev.id` y limpiado en `detachRoom()`).
  - Interacción bloqueada durante `DivideArenaPhase.DISINTEGRATING` en `EnCasaGameScreen.kt` y `OnlineModeScreen.kt`, e indicador de bot/título central suprimidos mientras la arena está activa.
  - Registro `SkillAnimationRegistry.kt` actualizado para apuntar a `DivideYVencerasArenaOverlay` (2900ms, `BLOCKING`) y `OjoDeSenuCinematicOverlay` (3200ms).


## 2026-12-30 — Rediseño integral visual, sonoro y Códice de 7 Dimensiones (sin cambios de reglas)

- **Color Prohibido (reconstrucción total)**: Eliminada la presentación anterior (`ColorProhibidoShowcaseOverlay`). Nueva invocación cinematográfica de 5 fases integrada en la mesa (`ColorProhibidoCinematicOverlay`), sello persistente incrustado bajo los mazos centrales (`ColorProhibidoTableSealFloor`) y suite sonora dedicada de 10 cues sincronizados con deduplicación por `eventKey`.
- **Reversa y Pierde Turno**: `ReversaTableOverlay` reconstruido (3 fases con giro del emblema y cintas orbitales sin rotar la pantalla, preservando sus audios de habilidad originales). `PierdeTurnoSeatOverlay` reconstruido (4 fases con medallón flotante sobre el objetivo e intensidad visual por `pendingForcedSkips`).
- **Rediseño de cartas (`ArcanaCardView.kt`)**: Filigranas únicas por color, doble marco biselado, medallón central hundido, reverso procedural simétrico (`ArcanaCardBack`) y aura `isBannedForViewer` respetando la inmunidad del lanzador (`ArcanaHandFan.kt`). Eliminado el cubo rojo flotante (`0xE69E192D`) de las cartas `+2`, sustituido por un emblema grabado integrado en el marco.
- **Foley general físico (`ArcanaTableFoley.kt`)**: Nuevo sintetizador PCM para sonidos generales de cartas/mesa (barajar tipo riffle, repartir, robar, colocar, descartar, intercambiar, juntar, seleccionar, confirmar y toque UI). Todos los sonidos de habilidades (`ArcanaSkillAudio`), Reversa, Domo, Ruleta, Penalización y Victoria permanecen intactos.
- **Bloqueo de edición de personaje durante partidas iniciadas**: Eliminado el selector en vivo en `EnCasaGameScreen.kt`, agregados bloqueos duros en `ArcanaViewModel.kt` (`selectLiveCharacter` / `randomizeLiveCharacter`) y en la transacción de `FirestoreOnlineRepository.kt` (`room.status == OnlineRoomStatus.WAITING`).
- **Universo de 7 Dimensiones y Códice de Entidades**: Sustituida `CharacterCategory` por `CharacterDimension` (7 dimensiones: Tierra, Inframundo, Espectrales, Celestiales, Galácticos, Mutantes, Cyber). Preservados los 21 IDs originales y ampliado el catálogo a 28 entidades equilibradas (4 por dimensión) con título, historia interconectada, detalle curioso y arte procedural dedicado (`ArcanaCharacterArtExtra.kt`, índices `21..27`, incluyendo siluetas no humanoides). Rediseñado `CharacterPickerDialog.kt` como Códice con filtros por dimensión y ficha de lore.


## 2026-12-30 — Corrección de turno y botón de disparo en Ruleta Rusa

- **Causa raíz corregida (`RuletaRusaCinematicOverlay.kt`)**:
  - La animación de preparación de 4 fases ahora se cancela automáticamente al cambiar `proc.step` a `1`, impidiendo que sobrescribiera `introPhase` de vuelta a `SELECT_PARTICIPANTS` (`"Esperando selección de participantes…"` sin botón) cuando un bot u otro jugador avanzaba la ronda durante la intro.
  - Se corrigió el bloqueo permanente en `READY_STARTER` cuando la pantalla montaba en `step == 1 && currentChamber == 0`.
  - Se Blindó `effectivePhase` para que en `step == 1 && !revealReady` nunca vuelva a fases de preparación o selección, mostrando siempre el botón **APRETAR GATILLO** al jugador humano activo.
  - Se unificó la resolución del tirador (`rouletteShooterId ?: currentResponderId`) y se usa el número real de cámaras configurado en vez de `8` fijo.
- **Consistencia En Casa y Online**: `ProcedureOverlay.kt`, `OnlineProcedureDialog.kt` y `ArcanaViewModel.fireRoulette` ahora resuelven de forma segura el tirador activo cuando `rouletteShooterId` llega vacío o desfasado.

## Restauración de sonidos reales de cartas (eliminación de foley PCM sintetizado)
- Se eliminó `ArcanaTableFoley.kt` y se retiró todo su enrutamiento en `ArcanaAudio.kt` (propiedad `tableFoley`, llamadas en `play()` y `release()`).
- Se restauró la reproducción directa de los archivos de audio reales originales en `app/src/main/res/raw/` (`sfx_card_shuffle.mp3`, `sfx_card_deal.ogg`, `sfx_card_draw.ogg`, `sfx_card_play.ogg`, `sfx_card_table.ogg`, `sfx_card_discard.ogg`, `sfx_card_swap.ogg`, `sfx_select.ogg`, `sfx_confirm.ogg`, `sfx_complete.ogg`) con variación sutil de tono en `SoundPool` y vibración háptica intacta.
- Se restauró `ArcanaSfx.UI_TAP` a `skillAudio.playUiTapCue()` sin alterar ninguno de los sonidos de habilidades en `ArcanaSkillAudio`.
- Se documentaron bancos externos reales con licencia CC0 encontrados en línea (Kenney Casino Audio, Freesound.org filtrado a CC0, OpenGameArt.org CC0 y Signature Sounds Playing Card FX Sample Pack) como opción para reemplazar los `.ogg`/`.mp3` de `res/raw/` cuando se desee variedad adicional.

## 2026-12-30 — Paridad Local/Online, Calidad Gráfica, Reverso, Cuadro Propio, Códice y Historieta
- **Color Prohibido (romper propia regla)**: `ArcanaGameEngine.playCards` ahora elimina inmediatamente el efecto `COLOR_PROHIBIDO` cuando el propio lanzador juega/encadena una carta de ese color, registra `REGLA ROTA` en el historial, emite `ExpiredEffectEvent` y conserva el aviso en `lastEffectBanner` incluso al romperlo con `Reversa` (incluyendo partidas de 2 jugadores) o `Pierde Turno`. Compartido con Online mediante el mismo motor.
- **Instrucción permanente**: Registrada en `docs/memoria/instrucciones_permanentes.md` la regla obligatoria de aplicar todo cambio local también al modo Online.
- **Contador del mazo Online**: `OnlineModeScreen` ahora pasa `drawPileCountOverride = room.drawPileCount` a `ArcanaTableView` y el rebote anima sobre `shownDrawPileCount`.
- **Reverso elaborado**: `ArcanaCardBack` rediseñado con estética de grimorio oscuro simétrico (estrella de 12 puntas, bordes dorados dobles, lunas crecientes, astrolabio, ojo arcano y constelaciones en Ultra), cacheado en `drawWithCache` y compartido entre Local y Online.
- **Calidad Gráfica (`BAJA`, `MEDIA`, `ALTA`, `ULTRA`)**: `GraphicsQuality` + `LocalGraphicsQuality` + `GraphicsQualitySelectorCard` integrados en `SettingsScreen` (pestaña `Ritmo`), escalando sombras, filigrana de cartas, ladrillos/brillos de la posada y brasas ambientales en ambos modos.
- **Botón `RECHAZAR` sin salto de línea**: Ajustado padding y `maxLines = 1, softWrap = false` en `SetupAndSkillScreens.kt`.
- **Cuadro propio del jugador (`self_player_seat_box`)**: Nuevo cuadro estilo oponente con retrato, nombre, insignia `J`, conteo de cartas y efectos activos debajo sin estorbar la mano, compartido en Local y Online.
- **Renombre `ARCANA`**: Eliminado «Remix» de `metadata.json`, `strings.xml`, `settings.gradle.kts` y `HomeScreen.kt`.
- **Los Terrícolas + Universo reescrito + Curiosidades ligadas al juego**: Dimensión `TIERRA` renombrada a «Terrícolas / Los Terrícolas» y actualizadas las 28 historias y curiosidades (sin spoilers). Guardias `if (charH <= 0f) return` añadidas en el arte procedural.
- **Selector de personajes a pantalla completa (`CharacterPickerDialog`)**: Rediseñado con 3 pestañas sin solapamientos (`Galería`, `Historia`, `Filtrar`).
- **Historieta de ARCANA (`ArcanaLoreComicTab`)**: Nueva pestaña `Historia` en Configuración con 4 capítulos, 9 viñetas ilustradas con retratos reales, narración, globos de diálogo y reglas ligadas al juego.

## 2026-12-31 — Reconstrucción total del Modo Historia (estética manga oscura y novela gráfica)
- **Módulo aislado (`com.example.arcana.story`)**: Reemplaza `ArcanaLoreComicTab()` en `SettingsScreen.kt` por `StoryModeHub()` sin modificar `ArcanaCharacters.kt`, reglas del juego, partidas locales ni modo Online.
- **Identidad visual madura y desaturada**: Nueva paleta `StoryPalette` (tinta profunda, papel ceniza, acentos apagados por dimensión, cero colores neón) y 5 ilustraciones oscuras generadas en `res/drawable/` (`img_story_*`) cargadas de forma diferida con Coil 2 (`AsyncImage`).
- **Formato manga y lector inmersivo (`StoryReaderScreen`)**: 4 capítulos liberados del Arco I (5 escenas cada uno) + adelantos sellados del Arco II y arcos III–V reservados. Composiciones variadas (`FULL_BLEED_SPLASH`, `PANORAMIC_ESTABLISH`, `VERTICAL_SEQUENCE`, `ASYMMETRIC_TRIO`, `DUAL_CLASH`, `SILENT_PACING`), revelación progresiva de diálogos, barras ocultables y gancho final para desbloquear el siguiente capítulo.
- **Expedientes de combate (28 entidades) y continuidad progresiva**: `StoryCharacterProfiles` documenta poder principal, secundaria, técnica insignia, definitiva, debilidad, estilo, personalidad, motivación, vínculos, ubicación, estado y nota confidencial de las 28 entidades existentes. `StoryContinuityLedger` desbloquea 8 registros de pistas según capítulos completados, sin adelantar misterios futuros.
- **Audio independiente y optimización (`StoryAudioEngine` / `StoryProgressRepository`)**: Motor de audio independiente en hilos daemon (drones oscuros, silencios dramáticos y efectos sutiles) liberado por `DisposableEffect` al salir; controles propios (silencio, atmósfera, música, efectos). Progreso persistido en `SharedPreferences` separadas (`arcana_story_progress_prefs`).

## 2026-12-31 — Corrección Ruleta Rusa (bucle infinito y nuevos valores), La Última Mentira (+10) y cambio de color en cartas negras (Local y Online)
- **Ruleta Rusa (causa raíz y solución)**: `initiateSkillProcedure` sorteaba `bulletChamber` con `random.nextInt(8)` fijo mientras `fireRoulette` limitaba `currentChamber` a `chamberCount - 1`; al editar las recámaras de 8 a 6, balas en posición `6` o `7` quedaban inalcanzables y el arma disparaba infinitamente. Ahora el motor normaliza siempre `bulletChamber` y `currentChamber` contra `chamberCount` mediante `effectiveBulletChamber` / `isRouletteHit` y fuerza disparo en la última recámara (`clampedCurrent >= chamberCount - 1`), eliminando el bucle infinito incluso si se editan reglas a mitad de partida.
- **Nuevos valores oficiales**: Ruleta Rusa pasa a **6 casillas** y **8 cartas** de castigo (antes 8 / 6); La Última Mentira pasa a **10 cartas** de castigo (antes 8). Actualizados `SkillConfigSchema`, `SkillLibrary`, `ArcanaGameEngine`, `ToolMatchEngine`, `SoloToolScreen`, `RuletaRusaCinematicOverlay`, `ProcedureOverlay`, `OnlineProcedureDialog`, `SkillPreviewEngine`, `SkillAnimationRegistry` y `SkillPreviewOverlay`.
- **Cambio de color en cartas negras y regla especial de Color Prohibido**: `DeckFactory` marca `hasColorChange = true` en todas las cartas especiales negras (`CardColor.NEGRO`) y `false` en las de color. `ArcanaGameEngine` guarda `pendingColorWheelForActivatorId` al jugar una carta especial negra para abrir `CHOOSE_COLOR_WHEEL` después de resolver su efecto. `resolveColorProhibido` abre **siempre (100%)** el cambio de color con `excludedColorOverride = color`, impidiendo elegir el color prohibido (solo los otros 3 colores jugables) tanto para humanos como para bots (`ArcanaBotEngine`).
- **Paridad Local → Online**: `OnlineModels.kt` serializa `excludedColorOverride` y `pendingColorWheelForActivatorId`; `OnlineProcedureDialog.kt` bloquea `excludedColorOverride ?: room.activeColor` en la rueda de color y usa el valor oficial de 6 casillas.

## 2026-12-31 — Paridad total Local → Online en mesa, animaciones, audio y reglas
- **Skins reales en presentaciones Online (`OnlineViewModel.kt`)**: `projectedPlayers` ahora conserva `characterId = seat.characterId.ifBlank { null }`, corrigiendo la ausencia de skins reales en todas las cinemáticas de habilidades Online.
- **Animaciones y eventos completos en mesa Online (`OnlineViewModel.kt`, `OnlineModeScreen.kt`)**:
  - `Ojo de Senú` reproduce la cinemática anime de 5 fases (`OjoDeSenuCinematicOverlay`) en lugar de la presentación genérica.
  - `Rotación de Mazos`, `Cadenas Perpetuas` (con `playChainsLockSequence`), `Reversa`, `Pierde Turno`, `Reciclaje de Mazo`, robos/castigos (`CARD_DRAWN`/`PENALTY_PLUS_TWO`), robos de Mendigo (`CARD_STEAL`) y cartas jugadas (`CARD_PLAYED`) ahora emiten sus eventos visuales, vuelos y audios sincronizados.
  - `ArcanaTableView` en Online recibe `activeVisualEvent`, `activeCardFlights`, `activeOjoExchange`, `activeNotification`, `hudMessageMs`, `isBotThinking`, `thinkingBotName`, `muted`/`onToggleMute`, `animationsEnabled`, `reducedMotion` e inspección táctil de efectos activos (`onEffectClick`).
- **Ruleta Rusa con disparo y audio sincronizados (`OnlineViewModel.kt`, `OnlineProcedureDialog.kt`, `OnlineModeScreen.kt`)**: Ahora sintetiza `RouletteShotPresentation` al avanzar la cámara o revelar impacto, reproduce `ROULETTE_BANG`/`ROULETTE_CLICK` y pasa `gameSettings`, `skillAudio` y `activeShot` a `RuletaRusaCinematicOverlay`. Los botones `REGISTER_UNO_RESPONSE`, `FIRE_ROULETTE` y `ACK_PROCEDURE_REVEAL` omiten el bloqueo de animaciones de transición.
- **Maldición del Mendigo boca abajo sin filtrar cartas (`OnlineModeScreen.kt`, `OnlineViewModel.kt`)**: `onDrawCard` abre `BeggarStealOverlay` con manos rivales estrictamente opacas (`"opaque_*"`) y candados proporcionales a `room.lockedCards`; el host resuelve `BEGGAR_TRANSFER` multi-carta de forma segura mediante `ArcanaGameEngine.beggarReceiveCards`.
- **Serialización completa y pantalla de victoria (`OnlineModels.kt`, `OnlineModeScreen.kt`)**: Persistidos `sacrificedTurns`, `pendingSkipReasons` y `lastEpidemiaChain` en `procedureToMap`/`procedureFromMap` y `engineStateToMap`/`engineStateFromMap`. Pantalla `FINISHED` pulida con foco dorado, partículas opcionales, medalla animada y ranking con avatares reales (`TavernMiniAvatar`).
- **Reglas Firestore verificadas**: las 39 acciones de `OnlineActionType` coinciden 1:1 con `isValidActionType` en `firestore.rules` (sin necesidad de redesplegar reglas).

## 2026-12-31 — Paridad Completa de Animaciones, HUD, Habilidades e Inspección Online ↔ Local
- **Causa raíz resuelta:**
  1. `OnlineViewModel.handleOnlineTableTransitions` no enviaba `card = nextTop` ni `actorName = activeSeat.name` en `VisualEventType.CARD_PLAYED`, provocando que el vuelo de cartas jugadas fuera invisible en Online.
  2. `SkillPresentationBuilder.buildSharedEvent` solo emitía eventos para 9 de las 24 habilidades. Se amplió para cubrir las 22 habilidades con overlay compartido (efectos activos, resoluciones e intros decorativos sin interferir con `MEZCLA_IMPERFECTA`, `RULETA_RUSA` ni `EL_ULTIMO`).
  3. Online carecía de cola secuencial de robo (`CardDrawStep`), notificaciones instantáneas (`TopMagicEffectsPanel`), `topBarActions` (botón de habilidades en partida, historial público y pausa), `lastActionEventId`, `recentlyExpired` y ejecución paso a paso de bots (`performBotTurnSteps`).
  4. `ArcanaTableView` aceptaba `activeNotification` sin renderizarlo y las píldoras de estado bajo `self_player_seat_box` no eran pulsables.
- **Cambios aplicados:**
  - `SkillPresentationBuilder.kt`: cobertura de `DALTONISMO_GLOBAL`, `MALDICION_DEL_MENDIGO`, `MALA_FORTUNA`, `CADENAS_PERPETUAS`, `EPIDEMIA`, `SACRIFICIO`, `MALA_SELECCION`, `EL_ULTIMO`, `QUIEN_DA_MAS`, `LA_ULTIMA_MENTIRA`, `JUICIO_FINAL`, `EL_MAS_AMADO` y `EQUILIBRIO_PERFECTO`.
  - `ArcanaModels.kt` & `ArcanaTableEffects.kt`: añadido `CardDrawStep.faceDownOnly` (por defecto `false`) para que los robos Online sin carta privada aún recibida vuelen boca abajo sin exponer valores falsos.
  - `ArcanaChrome.kt`: `Selected16Dialog` admite `title` y `onInspectSkill` para tocar cualquier habilidad y abrir `SkillDetailDialog`.
  - `ArcanaCardView.kt`: vibración háptica `LongPress` al mantener presionada una carta.
  - `ArcanaTableView.kt`: píldoras de efectos propios pulsables (`onEffectClick`) y renderizado limpio de `activeNotification`.
  - `OnlineModels.kt`: `toProjectedGameState` ahora propaga `lastActionEventId`, `recentlyExpired` y `history` (observado localmente sin filtrar cartas rivales).
  - `OnlineViewModel.kt`: vuelo optimista local en `PLAY_CARDS` con deduplicación, `CARD_PLAYED` con `card = nextTop`, cola secuencial `activeCardDraw`, `activeInstantNotifications`, `publicHistory`, `recentlyExpired`, `lastActionEventId` y bots con `ArcanaBotEngine.performBotTurnSteps`.
  - `OnlineModeScreen.kt` & `EnCasaGameScreen.kt`: añadidos `topBarActions` en Online (Habilidades en partida, Historial público, Menú/Pausa), botón **Habilidades en partida** espejado en Local (`EnCasaGameScreen.kt`), y paso de `gameSettings.skillOverrides` al inspeccionar cartas y en `OnlineProcedureDialog.kt`.
  - `OnlineParityTest.kt`: 5 pruebas unitarias de cobertura para eventos de las 22 habilidades, intros/exclusiones, proyección segura Online y `CardDrawStep.faceDownOnly`.

---

## [CHG-2026-12-31-OPT] Optimización de Rendimiento, Sincronización Online Incremental, Bots Unificados y Carrera ¡UNO! (`EL_ULTIMO`)
- **Componentes:** `GameSettingsRepository.kt`, `ArcanaPaceController.kt`, `ArcanaBotEngine.kt`, `ArcanaCardView.kt`, `ArcanaHandFan.kt`, `ArcanaGameEngine.kt`, `ArcanaViewModel.kt`, `FirestoreOnlineRepository.kt`, `OnlineViewModel.kt`, `OptimizationAndParityBenchmarkTest.kt`.
- **Optimización y memoria:**
  - `GameSettingsRepository`: caché `@Volatile` en memoria (actualizada en `save`/`reset`) para eliminar lecturas de disco y deserialización Moshi en rutas calientes de juego/animaciones.
  - `ArcanaCardView`: `ArcanaCardShape` compartido a nivel de archivo y omisión de `animateFloatAsState` de `liftPx` cuando `externalLiftHandled = true`.
  - `ArcanaHandFan`: `selectedSet` y `lockTurnsByCardId` recordados en O(1), `densityPx` precalculado y sombras GPU escaladas según `LocalGraphicsQuality` (`BAJA` desactiva blur innecesario).
  - `ArcanaGameEngine`: tope estricto `MAX_HISTORY_ENTRIES = 180` y `recentlyExpired.takeLast(8)` aplicado también en expiraciones, saltos forzados, Bajo Cero y cierre de `passOrEndTurn`.
  - Limpieza explícita de `quienDaMasRevealShownAtMs`, `activeUnoRaceClock` y caché de firmas de manos privadas al salir/reiniciar partida.
- **Unificación de bots y `EL_ULTIMO` (En Casa ↔ Online):**
  - `ArcanaPaceController` ahora centraliza los intervalos equilibrados compartidos (`BOT_THINK_MIN_MS = 720L..2150L`, `botRouletteSuspenseMs`, `botStepPauseMs`, `ojoScoutBeatMs`, `botPostActionPauseMs`, `QUIEN_DA_MAS_REVEAL_MIN_MS = 3000L`).
  - `UnoRaceClock`: reloj compartido de carrera ¡UNO! usado idénticamente en **En Casa** y **Online** para evaluar plazos desde el inicio común sin apilar retrasos secuenciales por bot.
  - `ArcanaBotEngine.evaluateUnoReactionDelayMs`: calibrado a ventana justa equilibrada (`EXPERTO 760–1080/piso 620`, `MEDIO 980–1340/piso 780`, `FACIL 1240–1620/piso 960`).
  - `OnlineViewModel`: eliminada la doble espera previa (`awaitBlockingPresentation()` antes de pensar), igualado el respeto de 3 s en `QUIEN_DA_MAS`, el beat de `OJO_DE_SENU`, el SFX exacto de carta/habilidad (sin `SELECT` duplicado en `PLAY_CARDS`) y el drenaje correcto de `pendingInstantNotifs`.
- **Sincronización Firestore incremental:**
  - `FirestoreOnlineRepository.commitEngineState` calcula `handSignature` por jugador y **solo escribe `privateHands/{uid}` para los humanos cuya mano cambió realmente** (`forceWriteAllHands = true` al iniciar partida), evitando reescrituras redundantes en taps de UNO, cambios de dirección, turnos y efectos.
- **Sin pérdida de funciones:** se conservan las 23 habilidades, sonidos, animaciones, calidad gráfica (`BAJA`/`MEDIA`/`ALTA`/`ULTRA`), privacidad de manos privadas y reglas de Firestore existentes.
