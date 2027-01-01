
## Regla Permanente: Paridad Obligatoria Local → Online
- **Instrucción explícita del usuario (obligatoria en TODOS los cambios futuros):** Absolutamente **todo** lo que se implemente, corrija, rediseñe o mejore en el modo **Local («En Casa»)** debe implementarse y verificarse también en el modo **Online** (animaciones, cartas, reverso, reglas de habilidades, HUD, cuadrito de jugador propio, contador del mazo, calidad gráfica, personajes, sonidos y correcciones).
- Nunca dar por terminada una mejora local sin comprobar y aplicar su equivalente exacto en `OnlineModeScreen.kt`, `OnlineViewModel.kt`, `OnlineModels.kt`, `OnlineProcedureDialog.kt` y `FirestoreOnlineRepository.kt` según corresponda.
