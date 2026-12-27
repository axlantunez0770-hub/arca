# ARCANA — Memoria Maestra del Proyecto

- **Versión de documentación:** `2.1.0`
- **Última actualización:** `2026-12-26`
- **Identidad de la app instalada:** `ARCANA Remix` (`applicationId = com.aistudio.arcanaremix.qmtzbx`, `namespace = com.example`, `versionCode = 4`, `versionName = 2.0-remix`)
- **Estado de la memoria:** Permanente y perteneciente al repositorio. No depende de ninguna sesión de IA ni proveedor externo.

---

## 1. Índice de Documentos

1. `memoria_maestra.md` — Este índice, jerarquía de autoridad y protocolo obligatorio para toda IA o desarrollador.
2. `arquitectura.md` — Stack tecnológico, árbol real de archivos, responsabilidades y dependencias.
3. `reglas_oficiales.md` — Reglas confirmadas del juego (mazo de 112 cartas, turnos, robos, reciclajes, victoria).
4. `habilidades.md` — Catálogo oficial de las 32 posiciones (23 implementadas + 9 espacios reservados).
5. `interfaz_y_diseno.md` — Estética medieval oscura, mesa física, privacidad local, accesibilidad y elementos eliminados.
6. `modos_de_juego.md` — Solo Herramienta, En Casa y Online (motor compartido, estados separados).
7. `bots_e_ia.md` — Dificultades, información limitada, ritmo y ciclo de vida anti-bloqueo (`BotTurnLifecycleController`).
8. `animaciones_y_sonido.md` — Inventario de animaciones, `ArcanaPaceController`, `ArcanaAudio`/`ArcanaSkillAudio` y Ruleta Rusa cinematográfica.
9. `registro_de_cambios.md` — Historial clasificado (`REGLAS CONFIRMADAS`, `CAMBIOS CONFIRMADOS`, `PROPUESTAS`, `PENDIENTES`, `PROBLEMAS CONOCIDOS`, `ELEMENTOS OBSOLETOS`).
10. `problemas_pendientes.md` — Errores conocidos, limitaciones técnicas y verificaciones manuales pendientes.
11. `pruebas_y_validaciones.md` — Suites JVM existentes, casos cubiertos y criterios de aceptación.

---

## 2. Jerarquía de Autoridad (Obligatoria)

En caso de contradicción, aplicar este orden estricto:

1. Decisiones explícitamente confirmadas por el propietario del proyecto.
2. Últimas modificaciones aprobadas y documentadas en `registro_de_cambios.md`.
3. Reglas oficiales consolidadas en `reglas_oficiales.md`.
4. Código funcional actualmente verificado con pruebas (`./gradlew :app:testDebugUnitTest`).
5. Documentación técnica anterior.
6. Propuestas o sugerencias de IA (nunca se aplican silenciosamente como reglas oficiales).

Si el código contradice una regla confirmada, registrar el conflicto como `PENDIENTE DE CONFIRMACIÓN` o `PROBLEMA CONOCIDO` antes de modificarlo de forma controlada.

---

## 3. Protocolo Obligatorio para Cualquier IA

**Antes de editar:**
1. Consultar `memoria_maestra.md` y el documento del área afectada.
2. Verificar las reglas confirmadas y los elementos obsoletos.
3. Buscar el componente existente en el código real (nunca inventar rutas).
4. Comprobar si la función, habilidad, animación o identificador ya existe.
5. Identificar posibles impactos cruzados (ej. una habilidad afecta reglas, UI, bots, audio, privacidad y tests).

**Durante la edición:**
- Priorizar correcciones localizadas sobre el sistema existente; no reconstruir lo que ya funciona.
- Reutilizar `ArcanaGameEngine`, `ArcanaPaceController`, `BotTurnLifecycleController`, `TavernMiniAvatar` y `ArcanaSkillAudio`.
- No duplicar motores de turnos, habilidades ni pantallas de transición.
- No alterar reglas oficiales ni revelar cartas privadas / bala de Ruleta Rusa.

**Después de la edición:**
1. Ejecutar pruebas reales (`./gradlew :app:testDebugUnitTest`) y compilación (`compile_applet`).
2. Nunca marcar un cambio como funcional si no fue probado o compilado.
3. Actualizar todas las secciones de `docs/memoria/` afectadas.
4. Registrar el cambio en `registro_de_cambios.md` con identificador único, fecha, categoría y motivo.

---

## 4. Sistema Antiduplicación

- No crear un segundo motor de partidas por modo de juego.
- No crear un segundo motor de aleatorización para Ruleta Rusa ni para habilidades.
- No crear habilidades nuevas en los espacios 24–32 sin aprobación explícita.
- No añadir controles de velocidad paralelos fuera de `GameSettings` + `ArcanaPaceController`.
- Cuando una implementación sea sustituida, marcarla en `ELEMENTOS OBSOLETOS` dentro de `registro_de_cambios.md` indicando su sustituta.

---

## 5. Instrucción Permanente

> No estás comenzando un proyecto nuevo. ARCANA ya tiene arquitectura, reglas, identidad visual, persistencia y modo online funcionales. Tu tarea es continuar y mejorar el proyecto respetando la memoria acumulada, sin reinterpretar reglas ni duplicar sistemas.
