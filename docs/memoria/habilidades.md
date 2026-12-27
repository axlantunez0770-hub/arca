# ARCANA — Biblioteca Oficial de Habilidades (32 Posiciones)

- **Versión:** `2.4.0` | **Última actualización:** `2026-12-27`
- **Fuente única:** `app/src/main/java/com/example/arcana/data/SkillLibrary.kt`
- **Resumen:** **23 habilidades implementadas** (posiciones 1–23) + **9 espacios reservados vacíos** (posiciones 24–32). No inventar ni duplicar habilidades.

---

## Posiciones Implementadas (1–23)

| Slot | ID (`SkillId`) | Nombre | Categoría | Duración | Procedimiento / Estado | Color conf. |
|---:|---|---|---|---|---|---|
| 1 | `VINCULO_DE_SANGRE` | Vínculo de Sangre | NEGATIVO | 10 turnos sec. | `VINCULO_DE_SANGRE` · Implementada | — |
| 2 | `BUSQUEDA_COLORIDA` | Búsqueda Colorida | NEUTRAL | Inmediata | `BUSQUEDA_COLORIDA` · Implementada (anim. carta a carta) | Rojo |
| 3 | `ROTACION_DE_MAZOS` | Rotación de Mazos | NEUTRAL | Inmediata | `ROTACION_DE_MAZOS` · Implementada (rotación continua) | — |
| 4 | `DIVIDE_Y_VENCERAS` | Divide y Vencerás | BENEFICIO | Inmediata | `DIVIDE_Y_VENCERAS` · Implementada (`DivideYVencerasOverlay`) | Verde |
| 5 | `OJO_DE_SENU` | Ojo de Senu | ATAQUE | Inmediata | `OJO_DE_SENU` · Implementada (vuelo de Senu `ArcanaSenuEagle`) | — |
| 6 | `BAJO_CERO` | Bajo Cero | CASTIGO | 4 turnos propios | `BAJO_CERO` · Implementada | Rojo |
| 7 | `MALA_SELECCION` | Mala Selección | ATAQUE | Inmediata | `MALA_SELECCION` · Implementada (sin negras +2) | — |
| 8 | `COLOR_PROHIBIDO` | Color Prohibido | NEGATIVO | 10 turnos unit. | `COLOR_PROHIBIDO` · Implementada (negra +2 sin cambio de color) | Negro |
| 9 | `MEZCLA_IMPERFECTA` | Mezcla Imperfecta | NEUTRAL | Inmediata | `MEZCLA_IMPERFECTA` · Implementada (`MezclaImperfectaOverlay`) | — |
| 10 | `DALTONISMO_GLOBAL` | Daltonismo Global | NEUTRAL | 10 turnos unit. | Inmediata sin procedimiento · Implementada (`ArcanaDaltonismoPattern`) | Amarillo |
| 11 | `MALDICION_DEL_MENDIGO` | Maldición del Mendigo | CASTIGO | 7 turnos sec. | `MALDICION_DEL_MENDIGO` · Implementada | — |
| 12 | `RULETA_RUSA` | Ruleta Rusa | ATAQUE | Procedimiento | `RULETA_RUSA` · Implementada (**rediseño cinemático 6 fases**) | Azul |
| 13 | `EL_ULTIMO` | El Último | CASTIGO | Inmediata | `EL_ULTIMO` · Implementada (carrera ¡UNO! en vivo) | — |
| 14 | `QUIEN_DA_MAS` | Quién da Más | ATAQUE | Inmediata | `QUIEN_DA_MAS` · Implementada (subasta secreta 3 num.) | Amarillo |
| 15 | `LA_ULTIMA_MENTIRA` | La Última Mentira | ATAQUE | Inmediata | `LA_ULTIMA_MENTIRA` · Implementada (robo real +8/+2) | Azul |
| 16 | `JUICIO_FINAL` | Juicio Final | CASTIGO | Inmediata | `JUICIO_FINAL` · Implementada (negra + cambio color) | Negro |
| 17 | `DOMO_IMPENETRABLE` | Domo Impenetrable | BENEFICIO | 6 turnos sec. | Inmediata al activador · Implementada | — |
| 18 | `GOLPE_EN_CADENA` | Golpe en Cadena | CASTIGO | Procedimiento | `GOLPE_EN_CADENA` · Implementada (+2 por pase sin tope 4) | — |
| 19 | `EL_MAS_AMADO` | El Más Amado | ATAQUE | Inmediata | `EL_MAS_AMADO` · Implementada (triple empate queda explícito) | — |
| 20 | `MALA_FORTUNA` | Mala Fortuna | NEGATIVO | 5 turnos sec. | `MALA_FORTUNA` · Implementada (redirige +2 y Pierde Turno) | — |
| 21 | `CADENAS_PERPETUAS` | Cadenas Perpetuas | CASTIGO | 5 turnos sec. | `CADENAS_PERPETUAS` · Implementada (3 cartas azar bloqueadas) | — |
| 22 | `EQUILIBRIO_PERFECTO` | Equilibrio Perfecto | NEUTRAL | Inmediata | `EQUILIBRIO_PERFECTO` · Implementada (fondo del mazo) | Verde |
| 23 | `EPIDEMIA` | Epidemia | NEGATIVO | 10 turnos unit. | Inmediata sin procedimiento · Implementada (portador inmune) | Verde |

---

## Notas Clave por Habilidad (Interacciones y Excepciones)

- **Domo Impenetrable (17):** Bloquea exclusivamente categorías `NEGATIVO`, `ATAQUE` y `CASTIGO` (`isBlockedByDome()`). Nunca bloquea beneficios.
- **Vínculo de Sangre (1):** Solo unidireccional (activador → vinculado).
- **Bajo Cero (6) vs Mala Fortuna (20):** Contadores independientes. Bajo Cero dura exactamente **4 turnos propios**, solo descuenta al perder efectivamente el turno y utiliza la secuencia de 12 pasos con esfera cargada y bola de hielo real (`BajoCeroFreezeOverlay` + `playBajoCeroCharge/Launch/Freeze`); Mala Fortuna redirige `+2` y Pierde Turno.
- **Color Prohibido (8):** Carta negra de `+2`, **NO** es cambio de color (`hasColorChange = false`).
- **Juicio Final (16):** Carta negra **CON** cambio de color (`hasColorChange = true`).
- **Ruleta Rusa (12):** Activador excluido. Tambor de 8 recámaras (7 vacías + 1 bala oculta). Usa `RuletaRusaCinematicOverlay` de forma idéntica para humanos y bots. Impacto = `+6` cartas.
- **Cadenas Perpetuas (21):** Los turnos saltados no descuentan. Las cartas bloqueadas se conservan ante `Mezcla Imperfecta` y `Equilibrio Perfecto`.
- **Epidemia (23):** Propaga `+2` y Pierde Turno en orden real de mesa (`orderedEpidemiaVictims`), excluyendo lanzador, portador inmune y objetivo primario; registra bloqueos por `DOMO_IMPENETRABLE` en `EpidemiaChainEvent` y reproduce `EpidemiaChainOverlay` paso a paso; evita bucles infinitos (`epidemiaPropagated = true`).

## Espacios Reservados (24–32)

- Slots **24, 25, 26, 27, 28, 29, 30, 31 y 32**: `isReserved = true`, `enabled = false`, `skillId = null`.
- Estado: **PENDIENTES / VACÍOS**. No deben rellenarse con habilidades inventadas. Al pulsar el botón `▶` de vista previa se muestra su estado pendiente honesto sin fingir una demostración funcional.

---

## Norma Oficial de Redacción Sencilla (Fuente Única)

- **Fuente única:** `SkillPlainGuide` y `SkillLibrary.plainGuideFor(...)` en `app/src/main/java/com/example/arcana/data/SkillLibrary.kt`, renderizado con el componente compartido `SkillPlainGuideBlock` en `ArcanaChrome.kt`.
- **Formato estándar obligatorio:**
  1. `NOMBRE`: nombre oficial de la habilidad.
  2. `¿QUÉ HACE?`: efecto principal en frases cortas.
  3. `¿CÓMO SE USA?`: qué debe hacer el jugador directamente.
  4. `¿QUÉ PASA DESPUÉS?`: resultado y quién continúa (si aplica).
  5. `IMPORTANTE`: únicamente excepciones, límites o condiciones especiales.
- **Reglas de estilo:** lenguaje cotidiano, números claros, verbos simples (*roba, entrega, elige, cambia, descarta, juega, espera*), cero jerga técnica (*resolución, activación condicional, procesamiento, ejecución, secuencial, unitario*), sin alterar reglas ni omitir excepciones.
- **Duda abierta registrada (sin inventar regla):** en **El Más Amado (#19)**, un empate de 3 o más jugadores permanece pendiente de confirmación explícita.
- **Consistencia:** aplicado en Biblioteca, Catálogo, diálogo de detalle (`SkillDetailDialog`), paneles de ayuda en partida (`ProcedureOverlay`, `OnlineProcedureDialog`), `Solo Herramienta`, `Configuración` y la previsualización interactiva (`SkillPreviewOverlay`).

---

## Previsualización Interactiva Aislada (`▶`)

- **Motor:** `app/src/main/java/com/example/arcana/engine/SkillPreviewEngine.kt`.
- **UI:** `app/src/main/java/com/example/arcana/ui/components/SkillPreviewOverlay.kt`.
- **Secuencia cronológica real (10 pasos):** `HUD inicial` → `Turno activo` → `Condición` → `Panel especial` → `Activación` → `Desarrollo` → `Participantes afectados` → `Cambios en mesa` → `Resultado final` → `Cierre y regreso`.
- **Aislamiento total:** usa jugadores ficticios (*Sofía, Mateo, Valentina, Diego*), semilla fija, mazo de 112 cartas y llamadas al motor real `ArcanaGameEngine` sobre una copia local. No modifica partidas guardadas, manos reales, mazo real, estadísticas ni salas online.
- **Controles:** Reproducir / Pausar / Reanudar / Reiniciar / Anterior / Siguiente / Salir, respetando `GamePaceMode` y `animationSpeedFactor`.

---

## Registro Central de Animaciones (`SkillAnimationRegistry`)

- **Fuente única:** `app/src/main/java/com/example/arcana/engine/SkillAnimationRegistry.kt`.
- **Cobertura:** Las **23 habilidades implementadas** (`SkillId.entries`) poseen especificación propia de fase inicial, regla de participantes, escena principal, efectos secundarios, sonido, duración recomendada, transición, fase final, actualización de HUD y política de reproducción (`BLOCKING` / `DECORATIVE`), enrutadas vía `SkillPresentationOverlay` y `DedicatedSkillArchetypeOverlay`.



### Actualización aditiva 2026-12-27 — Excepciones exactas de Epidemia
- Inicio obligatorio de propagación en `primaryVictimId` (nunca en lanzador ni portador).
- Lanzador y portador inmune siempre excluidos del recorrido y de las penalizaciones.
- Si el objetivo primario está protegido por `Domo Impenetrable`, el impacto primario se bloquea mostrando rebote cian y Epidemia continúa propagando en el orden real de la mesa (`+2` y `Pierde Turno`).
- Los saltos propagados por Epidemia almacenan el origen `"Epidemia"` en `pendingSkipReasons` para diferenciarse de `"Mala Fortuna"` al consumirse en el turno propio de cada jugador.


---

### Actualización Confirmada — «La Última Mentira» (2026-12-27)
- **Nota histórica**: La versión previa robaba 1 carta del mazo central y usaba respuesta binaria (`SÍ / NO`). Esta entrada registra el cambio confirmado sin borrar la documentación histórica anterior.
- **Flujo vigente de 7 fases**:
  1. Activador elige al participante objetivo.
  2. Activador solicita un color jugable (`ROJO`, `AZUL`, `VERDE`, `AMARILLO`).
  3. El objetivo elige en secreto **1 carta desbloqueada de su propia mano** (`submitMentiraSelectCard`; guardada privadamente en `drawnMentiraCardId`). No se roba del mazo central.
  4. El objetivo declara libremente un color (`claimedColor`, cualquiera de los 5 colores: verdad o mentira).
  5. El activador elige **Aceptar** (`true`) o **Acusar de mentira** (`false`) sin pistas ni filtraciones.
  6. Revelación y resolución comparando color solicitado, color real de la carta seleccionada y color declarado. **Penalizaciones oficiales conservadas**: acierto del activador → objetivo roba `+8`; fallo del activador → activador roba `+2`.
  7. Presentación visual teatral (`Reto` → `Carta` → `Declara` → `Veredicto` → giro 3D `Revelación`).
- **Privacidad**: en En Casa, bots, historial y Online (`onlineRooms/{roomCode}`), la carta real permanece oculta hasta `revealReady == true`.
