package com.example.arcana.data

/**
 * Guía oficial en lenguaje sencillo (única fuente de verdad para todas las pantallas).
 * Formato estándar:
 * - NOMBRE: nombre oficial de la habilidad.
 * - ¿QUÉ HACE?: explicación breve del efecto principal.
 * - ¿CÓMO SE USA?: pasos claros que debe hacer el jugador.
 * - ¿QUÉ PASA DESPUÉS?: resultado y quién continúa (si aplica).
 * - IMPORTANTE: solo excepciones, límites o condiciones especiales.
 */
data class SkillPlainGuide(
    val name: String,
    val whatItDoes: String,
    val howToUse: String,
    val whatHappensNext: String = "",
    val important: String = ""
)

/**
 * Biblioteca oficial de 32 espacios:
 * - 24 habilidades implementadas con sus reglas exactas y asignaciones de color conocidas.
 * - 8 espacios reservados vacíos (no se inventan habilidades para rellenarlos).
 */
object SkillLibrary {

    const val TOTAL_SLOTS = 32
    const val REQUIRED_MATCH_SKILLS = 16
    const val IMPLEMENTED_COUNT = 24
    const val RESERVED_COUNT = TOTAL_SLOTS - IMPLEMENTED_COUNT

    private val officialGuides: Map<SkillId, SkillPlainGuide> = mapOf(
        SkillId.VINCULO_DE_SANGRE to SkillPlainGuide(
            name = "Vínculo de Sangre",
            whatItDoes = "Durante 10 turnos de un jugador elegido, cada vez que tú robes cartas, él también roba la misma cantidad.",
            howToUse = "Elige a otro jugador de la mesa para conectarlo contigo.",
            whatHappensNext = "El efecto dura 10 turnos de ese jugador y el turno sigue normal.",
            important = "Solo va de ti hacia él, nunca al revés. El Domo Impenetrable lo bloquea."
        ),
        SkillId.BUSQUEDA_COLORIDA to SkillPlainGuide(
            name = "Búsqueda Colorida",
            whatItDoes = "El jugador que elijas busca en el mazo una carta del color que pidas y la juega al instante.",
            howToUse = "Elige uno de los 4 colores y señala a un jugador de la mesa.",
            whatHappensNext = "Si encuentra una carta de ese color en el mazo, la juega sin importar el turno. Si no hay ninguna, toma 1 carta al azar de otro jugador que tenga cartas.",
            important = "Mantiene el total exacto de 112 cartas en la partida."
        ),
        SkillId.ROTACION_DE_MAZOS to SkillPlainGuide(
            name = "Rotación de Mazos",
            whatItDoes = "Todos pasan su mano completa al jugador de al lado al mismo tiempo.",
            howToUse = "Elige si las manos giran en sentido horario o antihorario.",
            whatHappensNext = "Todos reciben una mano nueva al instante y la partida continúa con el siguiente jugador.",
            important = "Nadie conserva sus cartas anteriores y no se pierde ni duplica ninguna carta."
        ),
        SkillId.DIVIDE_Y_VENCERAS to SkillPlainGuide(
            name = "Divide y Vencerás",
            whatItDoes = "Devuelves al fondo del mazo la mitad de tus cartas.",
            howToUse = "Elige qué cartas de tu mano quieres devolver al fondo del mazo.",
            whatHappensNext = "Si tienes un número impar de cartas, te quedas con la mitad más grande. Después continúa el siguiente jugador.",
            important = "Las cartas vuelven al fondo del mazo, no se descartan."
        ),
        SkillId.OJO_DE_SENU to SkillPlainGuide(
            name = "Ojo de Senu",
            whatItDoes = "Miras en secreto las cartas de otro jugador y puedes cambiar hasta 2 cartas con él.",
            howToUse = "Elige a un jugador. Mira su mano en privado. Si quieres, toma hasta 2 cartas suyas y dale 1 tuya por cada una que tomes.",
            whatHappensNext = "Cuando termines el cambio, su mano vuelve a ocultarse y la partida continúa.",
            important = "Es un cambio 1 por 1: no puedes llevarte cartas sin entregar la misma cantidad."
        ),
        SkillId.BAJO_CERO to SkillPlainGuide(
            name = "Bajo Cero",
            whatItDoes = "Congela a un jugador para que pierda sus próximos 4 turnos propios.",
            howToUse = "Elige a un jugador de la mesa para congelarlo.",
            whatHappensNext = "Cuando llega su turno, lo pierde automático y el contador baja en 1. Al llegar a 0 se descongela y juega normal en su siguiente turno.",
            important = "Ya no depende de cuántos jueguen. Los turnos de otros o un salto normal no bajan el contador. En partidas de 2 jugadores, el rival no puede ganar mientras siga congelado."
        ),
        SkillId.MALA_SELECCION to SkillPlainGuide(
            name = "Mala Selección",
            whatItDoes = "Eliges un color en secreto. Los demás intentan adivinarlo con una carta de su mano.",
            howToUse = "Escoge 1 de los 4 colores sin mostrarlo. Cada otro jugador elige en secreto una carta de color de su mano y todos la muestran al mismo tiempo.",
            whatHappensNext = "Quienes acierten tu color se salvan. Quienes fallen o no tengan una carta válida roban 4 cartas.",
            important = "No puedes usar cartas negras +2 para responder."
        ),
        SkillId.COLOR_PROHIBIDO to SkillPlainGuide(
            name = "Color Prohibido",
            whatItDoes = "Bloquea un color durante los próximos 10 turnos de la mesa y luego cambias el color activo.",
            howToUse = "Juega esta carta negra +2 y elige el color prohibido. Después elige el color que seguirá la partida entre los otros 3 colores.",
            whatHappensNext = "Durante 10 turnos de la mesa los demás jugadores no pueden jugar cartas del color prohibido.",
            important = "En el cambio de color no puedes elegir el color que acabas de prohibir. Quien la jugó sí puede usar y encadenar cartas de ese color (rompiendo la regla). Si ningún jugador tiene una carta válida, la partida termina."
        ),
        SkillId.MEZCLA_IMPERFECTA to SkillPlainGuide(
            name = "Mezcla Imperfecta",
            whatItDoes = "Todos entregan sus cartas, se mezclan juntas y se vuelven a repartir lo más parejo posible.",
            howToUse = "Si el total no se puede dividir exacto, elige quién recibirá menos cartas.",
            whatHappensNext = "Todos reciben su nueva mano al instante y continúa el siguiente turno.",
            important = "Nadie conserva sus cartas sueltas, salvo las que estén encadenadas. No se descarta ninguna carta."
        ),
        SkillId.DALTONISMO_GLOBAL to SkillPlainGuide(
            name = "Daltonismo Global",
            whatItDoes = "Durante los próximos 10 turnos de la mesa, todos pueden jugar cartas sin importar el color.",
            howToUse = "Juega la carta. No tienes que elegir nada más.",
            whatHappensNext = "El efecto empieza con el siguiente jugador y dura 10 turnos de la mesa.",
            important = "Tu propio turno no cuenta para los 10 turnos."
        ),
        SkillId.MALDICION_DEL_MENDIGO to SkillPlainGuide(
            name = "Maldición del Mendigo",
            whatItDoes = "Impide que un jugador robe cartas del mazo durante sus próximos 7 turnos.",
            howToUse = "Elige a un jugador para ponerle la maldición.",
            whatHappensNext = "Durante 7 turnos suyos, cuando necesite robar normal debe pedir cartas a otros jugadores en lugar de sacar del mazo.",
            important = "Si recibe un castigo +2, sí roba directo del mazo."
        ),
        SkillId.RULETA_RUSA to SkillPlainGuide(
            name = "Ruleta Rusa",
            whatItDoes = "Un revólver con 6 espacios (1 bala oculta y 5 vacíos) pone a prueba a los demás jugadores.",
            howToUse = "Tú no participas. Elige quién empieza. En cada turno, ese jugador decide si dispararse a sí mismo o a otro participante.",
            whatHappensNext = "Si sale vacío y se disparó a sí mismo, vuelve a disparar (no pasa el turno). Si dispara a otro y sale vacío, sigue la ronda. Cuando sale la bala, el alcanzado roba 8 cartas y termina la ruleta.",
            important = "Nadie puede ver dónde está la bala hasta el disparo."
        ),
        SkillId.EL_ULTIMO to SkillPlainGuide(
            name = "El Último",
            whatItDoes = "Todos compiten por tocar el botón central de ¡UNO! lo más rápido posible.",
            howToUse = "Cuando aparezca el botón central, tócalo antes que los demás.",
            whatHappensNext = "El último jugador en reaccionar roba 5 cartas y continúa la partida.",
            important = "Contra bots se mide con reflejos reales. Si un jugador está protegido, no recibe el castigo."
        ),
        SkillId.QUIEN_DA_MAS to SkillPlainGuide(
            name = "Quién da Más",
            whatItDoes = "Todos juegan 3 cartas con número en secreto; quien sume más se lleva todas.",
            howToUse = "Cada jugador elige en secreto 3 cartas numéricas de su mano. Cuando todos terminen, se muestran al mismo tiempo.",
            whatHappensNext = "Se suman los números de cada uno (a ti te restan 1 punto). Quien tenga la suma más alta se queda con todas las cartas jugadas.",
            important = "Si hay empate en el primer lugar, cada jugador recupera sus propias cartas."
        ),
        SkillId.LA_ULTIMA_MENTIRA to SkillPlainGuide(
            name = "La Última Mentira",
            whatItDoes = "Pones a prueba a otro jugador para ver si te dice la verdad o te miente.",
            howToUse = "Elige un color y a un jugador. Ese jugador roba 1 carta real del mazo (se queda en su mano) y dice si es o no de ese color. Después tú eliges si dice la verdad o miente.",
            whatHappensNext = "Si aciertas, ese jugador roba 10 cartas. Si fallas, tú robas 2 cartas.",
            important = "Nadie puede espiar manos ni el mazo. El castigo de 10 cartas no se baja al límite de 4."
        ),
        SkillId.JUICIO_FINAL to SkillPlainGuide(
            name = "Juicio Final",
            whatItDoes = "Dos jugadores deciden en secreto si se traicionan o guardan silencio.",
            howToUse = "Juega esta carta negra +2, elige a 2 jugadores y el nuevo color activo. Cada uno elige en secreto si delata o no al otro.",
            whatHappensNext = "Si ninguno delata, ambos roban 1 carta. Si solo uno delata, el traicionado roba 4. Si ambos delatan, los dos roban 6.",
            important = "En partidas de 2 jugadores, el rival roba 4 cartas automáticamente."
        ),
        SkillId.DOMO_IMPENETRABLE to SkillPlainGuide(
            name = "Domo Impenetrable",
            whatItDoes = "Te protege con un escudo durante tus próximos 6 turnos.",
            howToUse = "Juega la carta. El escudo se activa solo sobre ti.",
            whatHappensNext = "Durante 6 turnos tuyos bloquea ataques, castigos y efectos malos.",
            important = "Solo te protege a ti. Nunca bloquea beneficios ni efectos buenos."
        ),
        SkillId.GOLPE_EN_CADENA to SkillPlainGuide(
            name = "Golpe en Cadena",
            whatItDoes = "Lanza un castigo que crece cada vez que alguien lo pasa al siguiente jugador.",
            howToUse = "Elige la dirección. El primer jugador decide si acepta 3 cartas o lo pasa al siguiente.",
            whatHappensNext = "Cada vez que alguien lo pasa, el castigo sube 2 cartas (3, 5, 7, 9…). Cuando alguien acepta, todos los que pasaron y el que aceptó roban esa cantidad final.",
            important = "Este castigo no tiene el límite normal de 4 cartas y no puede repetirse para siempre."
        ),
        SkillId.EL_MAS_AMADO to SkillPlainGuide(
            name = "El Más Amado",
            whatItDoes = "Todos votan en secreto; el jugador con más votos roba muchas cartas del mazo.",
            howToUse = "Cada jugador vota en secreto por un participante. Cuando todos voten, se muestran los resultados.",
            whatHappensNext = "El más votado roba 3 cartas por cada jugador en la partida, directo del mazo. Si empatan exactamente 2 jugadores, se reparten esas cartas entre ambos.",
            important = "Nadie pierde cartas de su mano. Si empatan 3 o más jugadores, la regla sigue pendiente de confirmar y no se inventa una automática."
        ),
        SkillId.MALA_FORTUNA to SkillPlainGuide(
            name = "Mala Fortuna",
            whatItDoes = "Hace que los próximos castigos +2 y «Pierde Turno» caigan siempre sobre un mismo jugador.",
            howToUse = "Elige al jugador que recibirá la mala suerte.",
            whatHappensNext = "Durante sus próximos 5 turnos, cada +2 o «Pierde Turno» va directo hacia él.",
            important = "No congela por sí sola y no se mezcla con Bajo Cero. El Domo Impenetrable la bloquea."
        ),
        SkillId.CADENAS_PERPETUAS to SkillPlainGuide(
            name = "Cadenas Perpetuas",
            whatItDoes = "Bloquea hasta 3 cartas al azar de un rival durante sus próximos 5 turnos.",
            howToUse = "Elige a un rival. El juego escoge y bloquea 3 de sus cartas al azar boca abajo (o todas si tiene menos de 3).",
            whatHappensNext = "Durante 5 turnos suyos no puede jugar, elegir, descartar ni cambiar esas cartas.",
            important = "Las cartas se eligen al azar automáticamente. Si el jugador pierde un turno, ese turno no cuenta."
        ),
        SkillId.EQUILIBRIO_PERFECTO to SkillPlainGuide(
            name = "Equilibrio Perfecto",
            whatItDoes = "Todos bajan su mano hasta tener la misma cantidad de cartas que quien tiene menos.",
            howToUse = "Si tienes más cartas que la mano más pequeña, elige cuáles devolver al fondo del mazo.",
            whatHappensNext = "Cuando todos igualen esa cantidad, la partida continúa normal.",
            important = "Las cartas vuelven al fondo del mazo (se mantienen las 112 cartas). No puedes devolver cartas encadenadas."
        ),
        SkillId.EPIDEMIA to SkillPlainGuide(
            name = "Epidemia",
            whatItDoes = "Durante 10 turnos de la mesa, cualquier «Pierde Turno» o castigo +2 se contagia a casi todos.",
            howToUse = "Juega la carta. No tienes que elegir a nadie.",
            whatHappensNext = "Cada vez que otro jugador lanza un «Pierde Turno» o un +2, ese mismo efecto cae también sobre todos los demás jugadores.",
            important = "Tú eres inmune mientras dure y quien lanzó la carta tampoco se afecta. No genera cadenas infinitas ni castigos dobles."
        ),
        SkillId.SACRIFICIO to SkillPlainGuide(
            name = "Sacrificio",
            whatItDoes = "Entrega parte de tus próximos turnos para condenar a tus rivales. Por cada turno que sacrifiques, todos los demás jugadores deberán robar dos cartas.",
            howToUse = "Elige cuántos turnos deseas sacrificar (1 turno = 2 cartas, 2 turnos = 4 cartas, 3 turnos = 6 cartas por rival).",
            whatHappensNext = "Cada rival elegible recibe todas sus cartas en orden de mesa antes de pasar al siguiente, y tú acumulas esos turnos perdidos para consumirlos uno a uno desde tu siguiente oportunidad normal.",
            important = "El turno en el que activas Sacrificio no cuenta como sacrificado. Domo no protege al activador de su propio coste, pero sí protege individualmente a cada rival del robo de cartas."
        )
    )

    fun plainGuideFor(slot: SkillSlot, overrides: Map<Int, SkillOverride> = emptyMap()): SkillPlainGuide {
        if (slot.isReserved || slot.skillId == null) {
            return SkillPlainGuide(
                name = slot.name,
                whatItDoes = "Este espacio está vacío y reservado para una futura habilidad.",
                howToUse = "No se puede usar todavía porque aún no está definida.",
                whatHappensNext = "",
                important = "No se inventa una regla ni una demostración para espacios pendientes."
            )
        }
        val base = officialGuides.getValue(slot.skillId)
        val ov = overrides[slot.slotNumber]
        return if (ov?.description?.isNotBlank() == true) {
            base.copy(whatItDoes = ov.description.trim())
        } else {
            base
        }
    }

    fun formatPlainGuide(guide: SkillPlainGuide): String = buildString {
        appendLine("NOMBRE: ${guide.name}")
        appendLine("¿QUÉ HACE? ${guide.whatItDoes}")
        appendLine("¿CÓMO SE USA? ${guide.howToUse}")
        if (guide.whatHappensNext.isNotBlank()) {
            appendLine("¿QUÉ PASA DESPUÉS? ${guide.whatHappensNext}")
        }
        if (guide.important.isNotBlank()) {
            append("IMPORTANTE: ${guide.important}")
        }
    }.trim()

    private fun compactDescription(skillId: SkillId): String {
        val g = officialGuides.getValue(skillId)
        return buildString {
            append(g.whatItDoes)
            if (g.howToUse.isNotBlank()) append(" ").append(g.howToUse)
        }
    }

    fun officialSlots(): List<SkillSlot> = listOf(
        SkillSlot(
            slotNumber = 1,
            skillId = SkillId.VINCULO_DE_SANGRE,
            name = "Vínculo de Sangre",
            description = compactDescription(SkillId.VINCULO_DE_SANGRE),
            effectSummary = "Cuando tú robas, el vinculado también roba (10 turnos suyos)",
            restrictions = officialGuides.getValue(SkillId.VINCULO_DE_SANGRE).important,
            durationLabel = "10 turnos suyos",
            confirmedColor = null,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "blood_bond"
        ),
        SkillSlot(
            slotNumber = 2,
            skillId = SkillId.BUSQUEDA_COLORIDA,
            name = "Búsqueda Colorida",
            description = compactDescription(SkillId.BUSQUEDA_COLORIDA),
            effectSummary = "Busca un color y juega; si no hay, quita 1 carta a otro",
            restrictions = officialGuides.getValue(SkillId.BUSQUEDA_COLORIDA).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.ROJO,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.COLOR, SkillProcedureNeed.TARGET),
            symbolKey = "color_search"
        ),
        SkillSlot(
            slotNumber = 3,
            skillId = SkillId.ROTACION_DE_MAZOS,
            name = "Rotación de Mazos",
            description = compactDescription(SkillId.ROTACION_DE_MAZOS),
            effectSummary = "Todos pasan su mano al jugador de al lado a la vez",
            restrictions = officialGuides.getValue(SkillId.ROTACION_DE_MAZOS).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.DIRECTION),
            symbolKey = "rotation"
        ),
        SkillSlot(
            slotNumber = 4,
            skillId = SkillId.DIVIDE_Y_VENCERAS,
            name = "Divide y Vencerás",
            description = compactDescription(SkillId.DIVIDE_Y_VENCERAS),
            effectSummary = "Devuelves la mitad de tus cartas al fondo del mazo",
            restrictions = officialGuides.getValue(SkillId.DIVIDE_Y_VENCERAS).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.BENEFICIO,
            needs = listOf(SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "divide"
        ),
        SkillSlot(
            slotNumber = 5,
            skillId = SkillId.OJO_DE_SENU,
            name = "Ojo de Senu",
            description = compactDescription(SkillId.OJO_DE_SENU),
            effectSummary = "Miras una mano en privado y cambias hasta 2 cartas",
            restrictions = officialGuides.getValue(SkillId.OJO_DE_SENU).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.TARGET, SkillProcedureNeed.CARD_TRANSFER),
            symbolKey = "eye"
        ),
        SkillSlot(
            slotNumber = 6,
            skillId = SkillId.BAJO_CERO,
            name = "Bajo Cero",
            description = compactDescription(SkillId.BAJO_CERO),
            effectSummary = "Un jugador pierde 4 turnos propios",
            restrictions = officialGuides.getValue(SkillId.BAJO_CERO).important,
            durationLabel = "4 turnos propios",
            confirmedColor = CardColor.ROJO,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "frost"
        ),
        SkillSlot(
            slotNumber = 7,
            skillId = SkillId.MALA_SELECCION,
            name = "Mala Selección",
            description = compactDescription(SkillId.MALA_SELECCION),
            effectSummary = "Adivinan tu color secreto; si fallan roban 4 cartas",
            restrictions = officialGuides.getValue(SkillId.MALA_SELECCION).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.COLOR, SkillProcedureNeed.SIMULTANEOUS),
            symbolKey = "bad_pick"
        ),
        SkillSlot(
            slotNumber = 8,
            skillId = SkillId.COLOR_PROHIBIDO,
            name = "Color Prohibido",
            description = compactDescription(SkillId.COLOR_PROHIBIDO),
            effectSummary = "Carta negra +2 · Prohíbe color (10 turnos) y cambia color",
            restrictions = officialGuides.getValue(SkillId.COLOR_PROHIBIDO).important,
            durationLabel = "10 turnos mesa",
            confirmedColor = CardColor.NEGRO,
            hasColorChange = true,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.COLOR),
            symbolKey = "banned_color"
        ),
        SkillSlot(
            slotNumber = 9,
            skillId = SkillId.MEZCLA_IMPERFECTA,
            name = "Mezcla Imperfecta",
            description = compactDescription(SkillId.MEZCLA_IMPERFECTA),
            effectSummary = "Junta todas las manos, mezcla y reparte parejo",
            restrictions = officialGuides.getValue(SkillId.MEZCLA_IMPERFECTA).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "shuffle"
        ),
        SkillSlot(
            slotNumber = 10,
            skillId = SkillId.DALTONISMO_GLOBAL,
            name = "Daltonismo Global",
            description = compactDescription(SkillId.DALTONISMO_GLOBAL),
            effectSummary = "Todos juegan sin importar el color (10 turnos mesa)",
            restrictions = officialGuides.getValue(SkillId.DALTONISMO_GLOBAL).important,
            durationLabel = "10 turnos mesa",
            confirmedColor = CardColor.AMARILLO,
            category = EffectCategory.NEUTRAL,
            needs = emptyList(),
            symbolKey = "prism"
        ),
        SkillSlot(
            slotNumber = 11,
            skillId = SkillId.MALDICION_DEL_MENDIGO,
            name = "Maldición del Mendigo",
            description = compactDescription(SkillId.MALDICION_DEL_MENDIGO),
            effectSummary = "No roba del mazo; pide cartas (7 turnos suyos)",
            restrictions = officialGuides.getValue(SkillId.MALDICION_DEL_MENDIGO).important,
            durationLabel = "7 turnos suyos",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "beggar"
        ),
        SkillSlot(
            slotNumber = 12,
            skillId = SkillId.RULETA_RUSA,
            name = "Ruleta Rusa",
            description = compactDescription(SkillId.RULETA_RUSA),
            effectSummary = "6 espacios y 1 bala oculta; si sale, roba 8 cartas",
            restrictions = officialGuides.getValue(SkillId.RULETA_RUSA).important,
            durationLabel = "Por turnos",
            confirmedColor = CardColor.AZUL,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.ROULETTE),
            symbolKey = "roulette"
        ),
        SkillSlot(
            slotNumber = 13,
            skillId = SkillId.EL_ULTIMO,
            name = "El Último",
            description = compactDescription(SkillId.EL_ULTIMO),
            effectSummary = "El último en tocar ¡UNO! roba 5 cartas",
            restrictions = officialGuides.getValue(SkillId.EL_ULTIMO).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.MANUAL_CONFIRMATION, SkillProcedureNeed.TARGET),
            symbolKey = "last_shout"
        ),
        SkillSlot(
            slotNumber = 14,
            skillId = SkillId.QUIEN_DA_MAS,
            name = "Quién da Más",
            description = compactDescription(SkillId.QUIEN_DA_MAS),
            effectSummary = "Juegan 3 números; quien suma más se lleva todo",
            restrictions = officialGuides.getValue(SkillId.QUIEN_DA_MAS).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.AMARILLO,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.SIMULTANEOUS, SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "scales"
        ),
        SkillSlot(
            slotNumber = 15,
            skillId = SkillId.LA_ULTIMA_MENTIRA,
            name = "La Última Mentira",
            description = compactDescription(SkillId.LA_ULTIMA_MENTIRA),
            effectSummary = "Verdad o mentira: si aciertas roba 10; si fallas robas 2",
            restrictions = officialGuides.getValue(SkillId.LA_ULTIMA_MENTIRA).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.AZUL,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.TARGET, SkillProcedureNeed.COLOR, SkillProcedureNeed.TRUTH_OR_LIE),
            symbolKey = "mask"
        ),
        SkillSlot(
            slotNumber = 16,
            skillId = SkillId.JUICIO_FINAL,
            name = "Juicio Final",
            description = compactDescription(SkillId.JUICIO_FINAL),
            effectSummary = "Delatar o callar (+1 / +4 / +6) y cambio de color",
            restrictions = officialGuides.getValue(SkillId.JUICIO_FINAL).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.NEGRO,
            hasColorChange = true,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.BETRAYAL, SkillProcedureNeed.COLOR),
            symbolKey = "judgment"
        ),
        SkillSlot(
            slotNumber = 17,
            skillId = SkillId.DOMO_IMPENETRABLE,
            name = "Domo Impenetrable",
            description = compactDescription(SkillId.DOMO_IMPENETRABLE),
            effectSummary = "Escudo propio contra ataques y castigos (6 turnos suyos)",
            restrictions = officialGuides.getValue(SkillId.DOMO_IMPENETRABLE).important,
            durationLabel = "6 turnos suyos",
            confirmedColor = null,
            category = EffectCategory.BENEFICIO,
            needs = emptyList(),
            symbolKey = "dome"
        ),
        SkillSlot(
            slotNumber = 18,
            skillId = SkillId.GOLPE_EN_CADENA,
            name = "Golpe en Cadena",
            description = compactDescription(SkillId.GOLPE_EN_CADENA),
            effectSummary = "Cada pase suma 2 cartas (3, 5, 7, 9…) sin tope de 4",
            restrictions = officialGuides.getValue(SkillId.GOLPE_EN_CADENA).important,
            durationLabel = "Por turnos",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.DIRECTION, SkillProcedureNeed.PENALTY_RESOLUTION),
            symbolKey = "chain"
        ),
        SkillSlot(
            slotNumber = 19,
            skillId = SkillId.EL_MAS_AMADO,
            name = "El Más Amado",
            description = compactDescription(SkillId.EL_MAS_AMADO),
            effectSummary = "El más votado roba 3 cartas por cada jugador",
            restrictions = officialGuides.getValue(SkillId.EL_MAS_AMADO).important,
            durationLabel = "Al instante",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.VOTING, SkillProcedureNeed.SIMULTANEOUS),
            symbolKey = "crown"
        ),
        SkillSlot(
            slotNumber = 20,
            skillId = SkillId.MALA_FORTUNA,
            name = "Mala Fortuna",
            description = compactDescription(SkillId.MALA_FORTUNA),
            effectSummary = "Manda los +2 y «Pierde Turno» a ese jugador (5 turnos)",
            restrictions = officialGuides.getValue(SkillId.MALA_FORTUNA).important,
            durationLabel = "5 turnos suyos",
            confirmedColor = null,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "jinx"
        ),
        SkillSlot(
            slotNumber = 21,
            skillId = SkillId.CADENAS_PERPETUAS,
            name = "Cadenas Perpetuas",
            description = compactDescription(SkillId.CADENAS_PERPETUAS),
            effectSummary = "Bloquea 3 cartas al azar (5 turnos suyos)",
            restrictions = officialGuides.getValue(SkillId.CADENAS_PERPETUAS).important,
            durationLabel = "5 turnos suyos",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "chains"
        ),
        SkillSlot(
            slotNumber = 22,
            skillId = SkillId.EQUILIBRIO_PERFECTO,
            name = "Equilibrio Perfecto",
            description = compactDescription(SkillId.EQUILIBRIO_PERFECTO),
            effectSummary = "Todos bajan su mano al tamaño de la más pequeña",
            restrictions = officialGuides.getValue(SkillId.EQUILIBRIO_PERFECTO).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.SIMULTANEOUS, SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "balance"
        ),
        SkillSlot(
            slotNumber = 23,
            skillId = SkillId.EPIDEMIA,
            name = "Epidemia",
            description = compactDescription(SkillId.EPIDEMIA),
            effectSummary = "Contagia +2 y «Pierde Turno» a los demás (10 turnos mesa)",
            restrictions = officialGuides.getValue(SkillId.EPIDEMIA).important,
            durationLabel = "10 turnos mesa",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.NEGATIVO,
            needs = emptyList(),
            symbolKey = "epidemic"
        ),
        SkillSlot(
            slotNumber = 24,
            skillId = SkillId.SACRIFICIO,
            name = "Sacrificio",
            description = compactDescription(SkillId.SACRIFICIO),
            effectSummary = "Sacrificas 1, 2 o 3 turnos; cada rival roba 2, 4 o 6 cartas",
            restrictions = officialGuides.getValue(SkillId.SACRIFICIO).important,
            durationLabel = "Al instante",
            confirmedColor = CardColor.ROJO,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.PENALTY_RESOLUTION),
            symbolKey = "sacrifice"
        )
    ) + (25..TOTAL_SLOTS).map { slot ->
        SkillSlot(
            slotNumber = slot,
            skillId = null,
            name = "Espacio Reservado $slot",
            description = "Este espacio está vacío y reservado para una futura habilidad.",
            effectSummary = "Pendiente de definir",
            durationLabel = "—",
            isReserved = true,
            enabled = false,
            symbolKey = "empty"
        )
    }

    fun bySlot(slotNumber: Int, overrides: Map<Int, SkillOverride> = emptyMap()): SkillSlot? =
        officialSlots().firstOrNull { it.slotNumber == slotNumber }?.let { slot ->
            val ov = overrides[slot.slotNumber] ?: return@let slot
            slot.copy(
                description = ov.description?.takeIf { it.isNotBlank() } ?: slot.description,
                effectSummary = ov.effectSummary?.takeIf { it.isNotBlank() } ?: slot.effectSummary,
                durationLabel = ov.customDurationTurns?.takeIf { it > 0 }?.let { "$it turnos" } ?: slot.durationLabel
            )
        }

    fun byId(skillId: SkillId, overrides: Map<Int, SkillOverride> = emptyMap()): SkillSlot {
        val base = officialSlots().first { it.skillId == skillId }
        val ov = overrides[base.slotNumber] ?: return base
        return base.copy(
            description = ov.description?.takeIf { it.isNotBlank() } ?: base.description,
            effectSummary = ov.effectSummary?.takeIf { it.isNotBlank() } ?: base.effectSummary,
            durationLabel = ov.customDurationTurns?.takeIf { it > 0 }?.let { "$it turnos" } ?: base.durationLabel
        )
    }

    fun isCounterBased(skillId: SkillId): Boolean = when (skillId) {
        SkillId.VINCULO_DE_SANGRE,
        SkillId.BAJO_CERO,
        SkillId.COLOR_PROHIBIDO,
        SkillId.DALTONISMO_GLOBAL,
        SkillId.MALDICION_DEL_MENDIGO,
        SkillId.DOMO_IMPENETRABLE,
        SkillId.MALA_FORTUNA,
        SkillId.CADENAS_PERPETUAS,
        SkillId.EPIDEMIA -> true
        else -> false
    }

    fun durationModeFor(skillId: SkillId): DurationMode? = when (skillId) {
        SkillId.VINCULO_DE_SANGRE,
        SkillId.BAJO_CERO,
        SkillId.MALDICION_DEL_MENDIGO,
        SkillId.DOMO_IMPENETRABLE,
        SkillId.MALA_FORTUNA,
        SkillId.CADENAS_PERPETUAS -> DurationMode.SEQUENTIAL
        SkillId.COLOR_PROHIBIDO,
        SkillId.DALTONISMO_GLOBAL,
        SkillId.EPIDEMIA -> DurationMode.UNITARY
        else -> null
    }

    fun procedureTypeFor(skillId: SkillId): PendingProcedureType? = when (skillId) {
        SkillId.VINCULO_DE_SANGRE -> PendingProcedureType.VINCULO_DE_SANGRE
        SkillId.BUSQUEDA_COLORIDA -> PendingProcedureType.BUSQUEDA_COLORIDA
        SkillId.ROTACION_DE_MAZOS -> PendingProcedureType.ROTACION_DE_MAZOS
        SkillId.DIVIDE_Y_VENCERAS -> PendingProcedureType.DIVIDE_Y_VENCERAS
        SkillId.OJO_DE_SENU -> PendingProcedureType.OJO_DE_SENU
        SkillId.BAJO_CERO -> PendingProcedureType.BAJO_CERO
        SkillId.MALA_SELECCION -> PendingProcedureType.MALA_SELECCION
        SkillId.COLOR_PROHIBIDO -> PendingProcedureType.COLOR_PROHIBIDO
        SkillId.MEZCLA_IMPERFECTA -> PendingProcedureType.MEZCLA_IMPERFECTA
        SkillId.DALTONISMO_GLOBAL -> null // Al instante sin panel extra
        SkillId.MALDICION_DEL_MENDIGO -> PendingProcedureType.MALDICION_DEL_MENDIGO
        SkillId.RULETA_RUSA -> PendingProcedureType.RULETA_RUSA
        SkillId.EL_ULTIMO -> PendingProcedureType.EL_ULTIMO
        SkillId.QUIEN_DA_MAS -> PendingProcedureType.QUIEN_DA_MAS
        SkillId.LA_ULTIMA_MENTIRA -> PendingProcedureType.LA_ULTIMA_MENTIRA
        SkillId.JUICIO_FINAL -> PendingProcedureType.JUICIO_FINAL
        SkillId.DOMO_IMPENETRABLE -> null // Se aplica solo al activador
        SkillId.GOLPE_EN_CADENA -> PendingProcedureType.GOLPE_EN_CADENA
        SkillId.EL_MAS_AMADO -> PendingProcedureType.EL_MAS_AMADO
        SkillId.MALA_FORTUNA -> PendingProcedureType.MALA_FORTUNA
        SkillId.CADENAS_PERPETUAS -> PendingProcedureType.CADENAS_PERPETUAS
        SkillId.EQUILIBRIO_PERFECTO -> PendingProcedureType.EQUILIBRIO_PERFECTO
        SkillId.EPIDEMIA -> null // Al instante sin panel extra
        SkillId.SACRIFICIO -> PendingProcedureType.SACRIFICIO
    }
}
