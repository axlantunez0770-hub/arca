package com.example.arcana.data

/**
 * Biblioteca oficial de 32 espacios:
 * - 23 habilidades implementadas con sus reglas exactas y asignaciones de color conocidas.
 * - 9 espacios reservados vacíos (no se inventan habilidades para rellenarlos).
 */
object SkillLibrary {

    const val TOTAL_SLOTS = 32
    const val REQUIRED_MATCH_SKILLS = 16
    const val IMPLEMENTED_COUNT = 23
    const val RESERVED_COUNT = TOTAL_SLOTS - IMPLEMENTED_COUNT

    fun officialSlots(): List<SkillSlot> = listOf(
        SkillSlot(
            slotNumber = 1,
            skillId = SkillId.VINCULO_DE_SANGRE,
            name = "Vínculo de Sangre",
            description = "El activador elige a otro jugador para vincularlo. Durante 10 turnos secuenciales del vinculado, cada vez que el activador robe cartas, el vinculado roba la misma cantidad. Solo funciona del activador hacia el vinculado.",
            effectSummary = "Espejo de robo unidireccional (10 turnos sec.)",
            restrictions = "No funciona en sentido inverso. Bloqueado por Domo en el objetivo.",
            durationLabel = "10 turnos sec.",
            confirmedColor = null,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "blood_bond"
        ),
        SkillSlot(
            slotNumber = 2,
            skillId = SkillId.BUSQUEDA_COLORIDA,
            name = "Búsqueda Colorida",
            description = "El activador nombra un color y selecciona a un jugador. El objetivo busca una carta de ese color en el mazo y la juega directamente sin condiciones. Si no existe en el mazo, roba una carta de otro jugador que tenga cartas.",
            effectSummary = "Buscar color y jugar; si no hay, robar de otro jugador",
            restrictions = "Procedimiento inmediato. Respeta inventario de 112 cartas.",
            durationLabel = "Inmediata",
            confirmedColor = CardColor.ROJO,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.COLOR, SkillProcedureNeed.TARGET),
            symbolKey = "color_search"
        ),
        SkillSlot(
            slotNumber = 3,
            skillId = SkillId.ROTACION_DE_MAZOS,
            name = "Rotación de Mazos",
            description = "Todos los jugadores intercambian sus manos con su vecino correspondiente según la dirección elegida por el activador. Intercambio simultáneo sin perder ni duplicar cartas.",
            effectSummary = "Intercambio simultáneo de manos",
            restrictions = "No se pierden ni duplican cartas.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.DIRECTION),
            symbolKey = "rotation"
        ),
        SkillSlot(
            slotNumber = 4,
            skillId = SkillId.DIVIDE_Y_VENCERAS,
            name = "Divide y Vencerás",
            description = "El activador devuelve al fondo del mazo la mitad de las cartas de su mano, escogidas por él. Si tiene una cantidad impar, conserva la mitad mayor.",
            effectSummary = "Devolver mitad inferior al fondo del mazo",
            restrictions = "Las cartas vuelven al fondo del mazo, no se descartan.",
            durationLabel = "Inmediata",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.BENEFICIO,
            needs = listOf(SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "divide"
        ),
        SkillSlot(
            slotNumber = 5,
            skillId = SkillId.OJO_DE_SENU,
            name = "Ojo de Senu",
            description = "El activador elige a un jugador y observa su mano en privado. Puede robar un máximo de 2 cartas; por cada carta robada debe entregar una de sus propias cartas.",
            effectSummary = "Ver mano privada y cambiar hasta 2 cartas",
            restrictions = "Intercambio 1 a 1 estricto. Mantiene privacidad.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.TARGET, SkillProcedureNeed.CARD_TRANSFER),
            symbolKey = "eye"
        ),
        SkillSlot(
            slotNumber = 6,
            skillId = SkillId.BAJO_CERO,
            name = "Bajo Cero",
            description = "El jugador afectado pierde su turno cada vez que le corresponda jugar durante un número de turnos igual al total de jugadores más uno (N + 1). El contador solo disminuye cuando efectivamente pierde un turno. En partidas de 2 jugadores, el rival no puede ganar mientras siga activo.",
            effectSummary = "Congela N + 1 turnos efectivos",
            restrictions = "No confundir con Mala Fortuna. Solo descuenta si pierde el turno.",
            durationLabel = "N + 1 turnos sec.",
            confirmedColor = CardColor.ROJO,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "frost"
        ),
        SkillSlot(
            slotNumber = 7,
            skillId = SkillId.MALA_SELECCION,
            name = "Mala Selección",
            description = "El activador escoge en secreto uno de los 4 colores. Los demás eligen una carta de color (las cartas negras +2 están estrictamente prohibidas) y revelan simultáneamente. Quienes coincidan se salvan; quienes no coincidan o no tengan color válido roban 4 cartas.",
            effectSummary = "Color secreto (sin negras +2); fallo = robar 4",
            restrictions = "Cartas negras +2 prohibidas. Elección privada y revelación simultánea.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.COLOR, SkillProcedureNeed.SIMULTANEOUS),
            symbolKey = "bad_pick"
        ),
        SkillSlot(
            slotNumber = 8,
            skillId = SkillId.COLOR_PROHIBIDO,
            name = "Color Prohibido",
            description = "Carta negra de +2. El activador nombra un color. Durante 10 turnos unitarios nadie puede jugar cartas de ese color. Si ningún jugador tiene opciones válidas, la partida termina.",
            effectSummary = "Carta negra +2 · Bloquea un color (10 turnos unit.)",
            restrictions = "Carta negra de +2 (no es cambio de color). Aplicado por el motor de reglas.",
            durationLabel = "10 turnos unit.",
            confirmedColor = CardColor.NEGRO,
            hasColorChange = false,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.COLOR),
            symbolKey = "banned_color"
        ),
        SkillSlot(
            slotNumber = 9,
            skillId = SkillId.MEZCLA_IMPERFECTA,
            name = "Mezcla Imperfecta",
            description = "Todos entregan todas sus cartas, se mezclan juntas y se reparten lo más equitativo posible. Si hay sobrantes, el activador decide quién recibe menos cartas.",
            effectSummary = "Reunir, mezclar y redistribuir manos",
            restrictions = "No se descartan cartas ni cambia el inventario.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "shuffle"
        ),
        SkillSlot(
            slotNumber = 10,
            skillId = SkillId.DALTONISMO_GLOBAL,
            name = "Daltonismo Global",
            description = "Durante 10 turnos unitarios, todos pueden lanzar cartas sin importar su color. El contador inicia en el siguiente jugador; el turno del activador no cuenta.",
            effectSummary = "Ignora color al jugar (10 turnos unit.)",
            restrictions = "El turno del activador no descuenta.",
            durationLabel = "10 turnos unit.",
            confirmedColor = CardColor.AMARILLO,
            category = EffectCategory.NEUTRAL,
            needs = emptyList(),
            symbolKey = "prism"
        ),
        SkillSlot(
            slotNumber = 11,
            skillId = SkillId.MALDICION_DEL_MENDIGO,
            name = "Maldición del Mendigo",
            description = "Durante 7 turnos secuenciales del afectado, este no puede robar normalmente del mazo; debe pedir cartas a otros jugadores. Si recibe un +2, roba directo del mazo.",
            effectSummary = "Sin robo normal; pide cartas (7 turnos sec.)",
            restrictions = "Los castigos +2 siguen robando del mazo.",
            durationLabel = "7 turnos sec.",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "beggar"
        ),
        SkillSlot(
            slotNumber = 12,
            skillId = SkillId.RULETA_RUSA,
            name = "Ruleta Rusa",
            description = "Tambor de 8 cámaras: 1 bala oculta y 7 vacías. El activador elige quién inicia. Dispararse vacío NO pasa el turno; disparar a otro vacío continúa. Al salir la bala, el alcanzado roba 6 cartas y termina.",
            effectSummary = "8 cámaras; impacto = 6 cartas",
            restrictions = "La bala permanece oculta hasta el disparo.",
            durationLabel = "Procedimiento",
            confirmedColor = CardColor.AZUL,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.ROULETTE),
            symbolKey = "roulette"
        ),
        SkillSlot(
            slotNumber = 13,
            skillId = SkillId.EL_ULTIMO,
            name = "El Último",
            description = "Carrera por el grito de ¡UNO!: todos compiten por pulsar el botón central. El último en reaccionar roba 5 cartas (contra bots se mide con reflejos reales).",
            effectSummary = "Último en pulsar ¡UNO! roba 5 cartas",
            restrictions = "Respeta la exención cuando el jugador está protegido.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.MANUAL_CONFIRMATION, SkillProcedureNeed.TARGET),
            symbolKey = "last_shout"
        ),
        SkillSlot(
            slotNumber = 14,
            skillId = SkillId.QUIEN_DA_MAS,
            name = "Quién da Más",
            description = "Todos eligen en secreto 3 cartas numéricas y revelan a la vez. Se suman sus valores (el activador resta 1). Quien tenga la suma más alta recibe todas las cartas jugadas. Si empatan, recuperan sus cartas.",
            effectSummary = "Subasta de 3 numéricas; mayor suma carga todo",
            restrictions = "Selección privada hasta que todos terminen.",
            durationLabel = "Inmediata",
            confirmedColor = CardColor.AMARILLO,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.SIMULTANEOUS, SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "scales"
        ),
        SkillSlot(
            slotNumber = 15,
            skillId = SkillId.LA_ULTIMA_MENTIRA,
            name = "La Última Mentira",
            description = "El activador elige un color y un objetivo. El objetivo roba 1 carta real del mazo central (que queda en su mano) y afirma si coincide con el color. El activador juzga por instinto si dice la verdad o miente: si acierta, el objetivo roba 8; si falla, el activador roba 2.",
            effectSummary = "Robo real de 1 carta; acierto +8 / fallo +2",
            restrictions = "Sin espiar manos ni mazo. El castigo de 8 no se reduce al límite de 4.",
            durationLabel = "Inmediata",
            confirmedColor = CardColor.AZUL,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.TARGET, SkillProcedureNeed.COLOR, SkillProcedureNeed.TRUTH_OR_LIE),
            symbolKey = "mask"
        ),
        SkillSlot(
            slotNumber = 16,
            skillId = SkillId.JUICIO_FINAL,
            name = "Juicio Final",
            description = "Carta negra con cambio de color. Dos jugadores deciden en secreto si delatan: ninguno (+1 ambos), uno solo (+4 al traicionado), ambos (+6 ambos). Con 2 jugadores, el rival recibe automáticamente 4 cartas.",
            effectSummary = "Dilema secreto (+1 / +4 / +6) + cambio de color",
            restrictions = "Decisiones ocultas hasta revelar ambos.",
            durationLabel = "Inmediata",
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
            description = "Protege exclusivamente al jugador que la activa durante 6 turnos secuenciales. Bloquea ataques, castigos y efectos negativos, pero permite beneficios y efectos positivos.",
            effectSummary = "Escudo propio contra negativos (6 turnos sec.)",
            restrictions = "Se aplica solo al activador. Nunca bloquea beneficios.",
            durationLabel = "6 turnos sec.",
            confirmedColor = null,
            category = EffectCategory.BENEFICIO,
            needs = emptyList(),
            symbolKey = "dome"
        ),
        SkillSlot(
            slotNumber = 18,
            skillId = SkillId.GOLPE_EN_CADENA,
            name = "Golpe en Cadena",
            description = "El activador elige dirección. El primero acepta 3 cartas o pasa (+2 cada pase: 3, 5, 7, 9...). Todos los que pasaron y el último que acepta reciben la cantidad final.",
            effectSummary = "Cadena acumulativa (+2 por pase, sin tope de 4)",
            restrictions = "Sin cadenas infinitas ni límite normal de robo.",
            durationLabel = "Procedimiento",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.DIRECTION, SkillProcedureNeed.PENALTY_RESOLUTION),
            symbolKey = "chain"
        ),
        SkillSlot(
            slotNumber = 19,
            skillId = SkillId.EL_MAS_AMADO,
            name = "El Más Amado",
            description = "Votación secreta. El jugador con más votos recibe 3 cartas por cada participante directamente del mazo central. Nadie pierde cartas de su mano. Si exactamente 2 empatan, se dividen entre ambos. Empate de 3 o más queda pendiente de decisión explícita.",
            effectSummary = "Votación secreta; más votado recibe 3×jugadores del mazo",
            restrictions = "Triple empate no inventa regla automática.",
            durationLabel = "Inmediata",
            confirmedColor = null,
            category = EffectCategory.ATAQUE,
            needs = listOf(SkillProcedureNeed.VOTING, SkillProcedureNeed.SIMULTANEOUS),
            symbolKey = "crown"
        ),
        SkillSlot(
            slotNumber = 20,
            skillId = SkillId.MALA_FORTUNA,
            name = "Mala Fortuna",
            description = "Durante 5 turnos secuenciales del afectado, los efectos +2 y la pérdida de turno recaen exclusivamente sobre el jugador elegido. No congela directamente y es independiente de Bajo Cero. Respeta el Domo Impenetrable.",
            effectSummary = "Redirige +2 y Pierde Turno (5 turnos sec.)",
            restrictions = "Contador independiente de Bajo Cero. Bloqueado por Domo.",
            durationLabel = "5 turnos sec.",
            confirmedColor = null,
            category = EffectCategory.NEGATIVO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "jinx"
        ),
        SkillSlot(
            slotNumber = 21,
            skillId = SkillId.CADENAS_PERPETUAS,
            name = "Cadenas Perpetuas",
            description = "El activador elige a un rival y el sistema encadena automáticamente 3 de sus cartas al azar (o menos si tiene menos de 3). Esas cartas quedan boca abajo y bloqueadas: no se pueden jugar, seleccionar, descartar ni intercambiar durante 5 turnos secuenciales del afectado.",
            effectSummary = "Bloquea 3 cartas al azar (5 turnos sec.)",
            restrictions = "Selección automática aleatoria. Los turnos saltados no descuentan.",
            durationLabel = "5 turnos sec.",
            confirmedColor = null,
            category = EffectCategory.CASTIGO,
            needs = listOf(SkillProcedureNeed.TARGET),
            symbolKey = "chains"
        ),
        SkillSlot(
            slotNumber = 22,
            skillId = SkillId.EQUILIBRIO_PERFECTO,
            name = "Equilibrio Perfecto",
            description = "Todos los jugadores deben igualar la cantidad de cartas del jugador con menos cartas en mano. Quienes tengan exceso eligen cuáles devolver al fondo del mazo central (nunca se descartan ni destruyen).",
            effectSummary = "Todos igualan la menor mano (al fondo del mazo)",
            restrictions = "Conserva el inventario exacto de 112 cartas. Respeta cartas encadenadas.",
            durationLabel = "Inmediata",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.NEUTRAL,
            needs = listOf(SkillProcedureNeed.SIMULTANEOUS, SkillProcedureNeed.CARD_SELECTION),
            symbolKey = "balance"
        ),
        SkillSlot(
            slotNumber = 23,
            skillId = SkillId.EPIDEMIA,
            name = "Epidemia",
            description = "Durante 10 turnos unitarios, el portador que la activó es inmune. Cada vez que cualquier otro jugador lance Pierde Turno o un castigo +2, el mismo efecto se propaga también a todos los demás jugadores (sin afectar al lanzador ni al portador).",
            effectSummary = "Propaga Pierde Turno y +2 (10 turnos unit.)",
            restrictions = "Portador inmune. Sin bucles infinitos ni doble castigo.",
            durationLabel = "10 turnos unit.",
            confirmedColor = CardColor.VERDE,
            category = EffectCategory.NEGATIVO,
            needs = emptyList(),
            symbolKey = "epidemic"
        )
    ) + (24..TOTAL_SLOTS).map { slot ->
        SkillSlot(
            slotNumber = slot,
            skillId = null,
            name = "Espacio Reservado $slot",
            description = "Espacio vacío reservado para futuras habilidades oficiales.",
            effectSummary = "Sin definir",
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

    /**
     * Devuelve la posición consecutiva visible (1..16) de una habilidad dentro de la selección actual,
     * o 0 si no forma parte de ella. Nunca modifica los identificadores internos (slotNumber / SkillId).
     */
    fun displayPosition(selectedSlots: List<Int>, slotNumber: Int): Int {
        val idx = selectedSlots.indexOf(slotNumber)
        return if (idx >= 0) idx + 1 else 0
    }

    /**
     * Devuelve la lista ordenada de habilidades seleccionadas emparejadas con su numeración consecutiva 1..N.
     */
    fun numberedSelection(selectedSlots: List<Int>, skills: List<SkillSlot>): List<Pair<Int, SkillSlot>> {
        val byNum = skills.associateBy { it.slotNumber }
        return selectedSlots.mapNotNull { slot -> byNum[slot] }.mapIndexed { index, skill ->
            (index + 1) to skill
        }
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
        SkillId.DALTONISMO_GLOBAL -> null // Inmediata sin procedimiento
        SkillId.MALDICION_DEL_MENDIGO -> PendingProcedureType.MALDICION_DEL_MENDIGO
        SkillId.RULETA_RUSA -> PendingProcedureType.RULETA_RUSA
        SkillId.EL_ULTIMO -> PendingProcedureType.EL_ULTIMO
        SkillId.QUIEN_DA_MAS -> PendingProcedureType.QUIEN_DA_MAS
        SkillId.LA_ULTIMA_MENTIRA -> PendingProcedureType.LA_ULTIMA_MENTIRA
        SkillId.JUICIO_FINAL -> PendingProcedureType.JUICIO_FINAL
        SkillId.DOMO_IMPENETRABLE -> null // Se aplica exclusivamente al activador
        SkillId.GOLPE_EN_CADENA -> PendingProcedureType.GOLPE_EN_CADENA
        SkillId.EL_MAS_AMADO -> PendingProcedureType.EL_MAS_AMADO
        SkillId.MALA_FORTUNA -> PendingProcedureType.MALA_FORTUNA
        SkillId.CADENAS_PERPETUAS -> PendingProcedureType.CADENAS_PERPETUAS
        SkillId.EQUILIBRIO_PERFECTO -> PendingProcedureType.EQUILIBRIO_PERFECTO
        SkillId.EPIDEMIA -> null // Inmediata sin procedimiento
    }
}
