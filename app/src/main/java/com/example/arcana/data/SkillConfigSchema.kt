package com.example.arcana.data

/**
 * Tipos de parámetros configurables en [SkillOverride].
 * Cada campo mapea directamente a una propiedad anulable (null = regla oficial).
 */
enum class SkillParamKey {
    DURATION_TURNS,
    PENALTY_CARDS,
    SECONDARY_PENALTY_CARDS,
    TERTIARY_PENALTY_CARDS,
    MAX_TARGETS,
    CHAMBER_COUNT,
    BULLET_COUNT,
    ALLOW_REVERSE_EFFECT,
    ALLOW_OPTION_TOGGLE
}

sealed interface SkillConfigField {
    val key: SkillParamKey
    val label: String
    val helper: String

    data class IntField(
        override val key: SkillParamKey,
        override val label: String,
        override val helper: String,
        val defaultValue: Int,
        val minValue: Int,
        val maxValue: Int,
        val unitSuffix: String = ""
    ) : SkillConfigField

    data class BoolField(
        override val key: SkillParamKey,
        override val label: String,
        override val helper: String,
        val defaultValue: Boolean
    ) : SkillConfigField
}

/**
 * Esquema detallado de configuración para las 24 habilidades implementadas de ARCANA.
 * Todas las opciones son opcionales: cuando no se personalizan, se aplican exactamente las reglas oficiales.
 */
object SkillConfigSchema {

    fun fieldsFor(skillId: SkillId): List<SkillConfigField> = when (skillId) {
        SkillId.VINCULO_DE_SANGRE -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos de duración",
                helper = "Turnos propios del jugador vinculado (oficial: 10).",
                defaultValue = 10, minValue = 1, maxValue = 30, unitSuffix = "turnos"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Cantidad de vinculados",
                helper = "Máximo de rivales que puedes enlazar (oficial: 1).",
                defaultValue = 1, minValue = 1, maxValue = 4, unitSuffix = "jug."
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_REVERSE_EFFECT,
                label = "Permitir vínculo al revés",
                helper = "Si está activo, cuando el vinculado robe tú también robas la misma cantidad.",
                defaultValue = false
            )
        )

        SkillId.BUSQUEDA_COLORIDA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Cartas tomadas si no hay color",
                helper = "Cartas al azar tomadas de otro jugador si el mazo no tiene ese color (oficial: 1).",
                defaultValue = 1, minValue = 1, maxValue = 4, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Robar del mazo si falla",
                helper = "Si no hay ese color, roba del mazo en lugar de quitar carta a un rival.",
                defaultValue = false
            )
        )

        SkillId.ROTACION_DE_MAZOS -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Saltos de rotación",
                helper = "Cuántos asientos avanzan las manos al girar (oficial: 1).",
                defaultValue = 1, minValue = 1, maxValue = 3, unitSuffix = "asientos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_REVERSE_EFFECT,
                label = "Permitir elegir dirección",
                helper = "Si está desactivado, siempre gira en sentido horario.",
                defaultValue = true
            )
        )

        SkillId.DIVIDE_Y_VENCERAS -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Fracción devuelta (divisor)",
                helper = "2 = mitad, 3 = tercio, 4 = cuarto de la mano al fondo del mazo (oficial: 2).",
                defaultValue = 2, minValue = 2, maxValue = 4, unitSuffix = "div."
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Redondear devolución hacia arriba",
                helper = "En manos impares, devuelve 1 carta extra en vez de conservarla.",
                defaultValue = false
            )
        )

        SkillId.OJO_DE_SENU -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Máx. cartas intercambiables",
                helper = "Límite del cambio 1↔1 con la mano rival (oficial: 2).",
                defaultValue = 2, minValue = 1, maxValue = 5, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Permitir solo espiar (0↔0)",
                helper = "Permite mirar la mano rival sin obligación de intercambiar.",
                defaultValue = true
            )
        )

        SkillId.BAJO_CERO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos congelados",
                helper = "Turnos propios que pierde el objetivo (oficial: 4).",
                defaultValue = 4, minValue = 1, maxValue = 15, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Acumular sobre congelamiento",
                helper = "Si el objetivo ya está congelado, suma turnos en vez de reemplazarlos.",
                defaultValue = true
            )
        )

        SkillId.MALA_SELECCION -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Castigo por fallar",
                helper = "Cartas que roba quien falle o no tenga carta válida (oficial: 4).",
                defaultValue = 4, minValue = 1, maxValue = 10, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Permitir cartas negras (+2)",
                helper = "Autoriza responder con cartas negras especiales.",
                defaultValue = false
            )
        )

        SkillId.COLOR_PROHIBIDO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos de prohibición",
                helper = "Turnos de la mesa en que nadie usa ese color (oficial: 10).",
                defaultValue = 10, minValue = 1, maxValue = 30, unitSuffix = "turnos"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Castigo al activar (+X)",
                helper = "Cartas que impone esta carta negra al siguiente rival (oficial: 2).",
                defaultValue = 2, minValue = 0, maxValue = 6, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Inmunidad para el activador",
                helper = "Si está activo, quien lanzó Color Prohibido sí puede jugar ese color.",
                defaultValue = false
            )
        )

        SkillId.MEZCLA_IMPERFECTA -> listOf(
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_REVERSE_EFFECT,
                label = "Reparto automático al sobrar",
                helper = "Si sobran cartas, se asignan automáticamente en orden en vez de elegir.",
                defaultValue = false
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Incluir cartas encadenadas",
                helper = "Mezcla también las cartas bloqueadas por Cadenas Perpetuas.",
                defaultValue = false
            )
        )

        SkillId.DALTONISMO_GLOBAL -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos de duración",
                helper = "Turnos de la mesa jugando sin importar el color (oficial: 10).",
                defaultValue = 10, minValue = 1, maxValue = 30, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Contar turno del activador",
                helper = "Si está activo, el turno actual también descuenta del contador.",
                defaultValue = false
            )
        )

        SkillId.MALDICION_DEL_MENDIGO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos maldito",
                helper = "Turnos propios sin poder robar normalmente del mazo (oficial: 7).",
                defaultValue = 7, minValue = 1, maxValue = 25, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Bloquear también castigos +2",
                helper = "Si está activo, el maldito tampoco roba del mazo por +2.",
                defaultValue = false
            )
        )

        SkillId.RULETA_RUSA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.CHAMBER_COUNT,
                label = "Recámaras del tambor",
                helper = "Espacios totales del cilindro (oficial: 6).",
                defaultValue = 6, minValue = 4, maxValue = 12, unitSuffix = "espacios"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.BULLET_COUNT,
                label = "Balas ocultas",
                helper = "Cantidad de balas reales cargadas en el tambor (oficial: 1).",
                defaultValue = 1, minValue = 1, maxValue = 3, unitSuffix = "balas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Castigo por impacto",
                helper = "Cartas que roba quien reciba la bala (oficial: 8).",
                defaultValue = 8, minValue = 1, maxValue = 12, unitSuffix = "cartas"
            )
        )

        SkillId.EL_ULTIMO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Castigo al último",
                helper = "Cartas que roba el último jugador en tocar ¡UNO! (oficial: 5).",
                defaultValue = 5, minValue = 1, maxValue = 12, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Incluir al activador",
                helper = "El jugador que lanzó El Último también debe competir.",
                defaultValue = false
            )
        )

        SkillId.QUIEN_DA_MAS -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Cuota de cartas numéricas",
                helper = "Cuántas cartas numéricas aporta cada jugador (oficial: 3).",
                defaultValue = 3, minValue = 1, maxValue = 5, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Resta al activador",
                helper = "Puntos que se descuentan al activador al sumar (oficial: 1).",
                defaultValue = 1, minValue = 0, maxValue = 5, unitSuffix = "pts"
            )
        )

        SkillId.LA_ULTIMA_MENTIRA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Cartas al rival si aciertas",
                helper = "Castigo cuando el retador descubre la verdad o mentira (oficial: 10).",
                defaultValue = 10, minValue = 1, maxValue = 15, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.SECONDARY_PENALTY_CARDS,
                label = "Cartas que robas si fallas",
                helper = "Castigo para el retador cuando se equivoca (oficial: 2).",
                defaultValue = 2, minValue = 1, maxValue = 10, unitSuffix = "cartas"
            )
        )

        SkillId.JUICIO_FINAL -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Silencio mutuo (ambos roban)",
                helper = "Cartas para cada uno si ninguno delata (oficial: 1).",
                defaultValue = 1, minValue = 0, maxValue = 6, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.SECONDARY_PENALTY_CARDS,
                label = "Traición simple (traicionado roba)",
                helper = "Cartas para quien calló mientras el otro delató (oficial: 4).",
                defaultValue = 4, minValue = 1, maxValue = 12, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.TERTIARY_PENALTY_CARDS,
                label = "Traición mutua (ambos roban)",
                helper = "Cartas para cada uno si los dos delatan (oficial: 6).",
                defaultValue = 6, minValue = 1, maxValue = 15, unitSuffix = "cartas"
            )
        )

        SkillId.DOMO_IMPENETRABLE -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos de escudo",
                helper = "Turnos propios protegido contra ataques y castigos (oficial: 6).",
                defaultValue = 6, minValue = 1, maxValue = 20, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_REVERSE_EFFECT,
                label = "Reflejar efecto al atacante",
                helper = "Cuando el Domo bloquea un ataque dirigido, lo devuelve al lanzador.",
                defaultValue = false
            )
        )

        SkillId.GOLPE_EN_CADENA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Castigo inicial",
                helper = "Cartas con las que inicia la cadena (oficial: 3).",
                defaultValue = 3, minValue = 1, maxValue = 8, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.SECONDARY_PENALTY_CARDS,
                label = "Aumento por cada pase",
                helper = "Cartas extra que se suman cada vez que alguien pasa (oficial: 2).",
                defaultValue = 2, minValue = 1, maxValue = 6, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Solo castigar al que acepta",
                helper = "Exime del robo final a quienes pasaron la cadena.",
                defaultValue = false
            )
        )

        SkillId.EL_MAS_AMADO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Cartas por cada jugador",
                helper = "Multiplicador de cartas para el más votado (oficial: 3).",
                defaultValue = 3, minValue = 1, maxValue = 8, unitSuffix = "x jug."
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Permitir autovoto",
                helper = "Permite que los participantes se voten a sí mismos.",
                defaultValue = false
            )
        )

        SkillId.MALA_FORTUNA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos con mala suerte",
                helper = "Turnos propios recibiendo +2 y Pierde Turno (oficial: 5).",
                defaultValue = 5, minValue = 1, maxValue = 20, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Redirigir también habilidades",
                helper = "Además de +2 y saltos, intenta desviar efectos negativos.",
                defaultValue = false
            )
        )

        SkillId.CADENAS_PERPETUAS -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos encadenado",
                helper = "Turnos propios que permanecen bloqueadas (oficial: 5).",
                defaultValue = 5, minValue = 1, maxValue = 20, unitSuffix = "turnos"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Cartas bloqueadas al azar",
                helper = "Cantidad máxima de cartas encadenadas (oficial: 3).",
                defaultValue = 3, minValue = 1, maxValue = 6, unitSuffix = "cartas"
            )
        )

        SkillId.EQUILIBRIO_PERFECTO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Margen extra sobre el mínimo",
                helper = "Cuántas cartas extra puede conservar cada uno sobre la mano menor (oficial: 0).",
                defaultValue = 0, minValue = 0, maxValue = 4, unitSuffix = "cartas"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_OPTION_TOGGLE,
                label = "Permitir devolver encadenadas",
                helper = "Autoriza regresar al mazo cartas bloqueadas por Cadenas.",
                defaultValue = false
            )
        )

        SkillId.EPIDEMIA -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.DURATION_TURNS,
                label = "Turnos de epidemia",
                helper = "Turnos de la mesa propagando +2 y Pierde Turno (oficial: 10).",
                defaultValue = 10, minValue = 1, maxValue = 30, unitSuffix = "turnos"
            ),
            SkillConfigField.BoolField(
                key = SkillParamKey.ALLOW_REVERSE_EFFECT,
                label = "Contagiar también al portador",
                helper = "Si está activo, quien lanzó Epidemia deja de ser inmune.",
                defaultValue = false
            )
        )

        SkillId.SACRIFICIO -> listOf(
            SkillConfigField.IntField(
                key = SkillParamKey.PENALTY_CARDS,
                label = "Cartas por rival / turno",
                helper = "Cartas que roba cada rival por cada turno sacrificado (oficial: 2).",
                defaultValue = 2, minValue = 1, maxValue = 5, unitSuffix = "cartas"
            ),
            SkillConfigField.IntField(
                key = SkillParamKey.MAX_TARGETS,
                label = "Máx. turnos sacrificables",
                helper = "Opciones disponibles al activar Sacrificio (oficial: 3).",
                defaultValue = 3, minValue = 1, maxValue = 5, unitSuffix = "turnos"
            )
        )
    }

    fun readInt(override: SkillOverride?, field: SkillConfigField.IntField): Int = when (field.key) {
        SkillParamKey.DURATION_TURNS -> override?.customDurationTurns
        SkillParamKey.PENALTY_CARDS -> override?.penaltyCards
        SkillParamKey.SECONDARY_PENALTY_CARDS -> override?.secondaryPenaltyCards
        SkillParamKey.TERTIARY_PENALTY_CARDS -> override?.tertiaryPenaltyCards
        SkillParamKey.MAX_TARGETS -> override?.maxTargets
        SkillParamKey.CHAMBER_COUNT -> override?.chamberCount
        SkillParamKey.BULLET_COUNT -> override?.bulletCount
        else -> null
    }?.coerceIn(field.minValue, field.maxValue) ?: field.defaultValue

    fun readBool(override: SkillOverride?, field: SkillConfigField.BoolField): Boolean = when (field.key) {
        SkillParamKey.ALLOW_REVERSE_EFFECT -> override?.allowReverseEffect
        SkillParamKey.ALLOW_OPTION_TOGGLE -> override?.allowOptionToggle
        else -> null
    } ?: field.defaultValue

    fun applyInt(override: SkillOverride, key: SkillParamKey, value: Int?): SkillOverride = when (key) {
        SkillParamKey.DURATION_TURNS -> override.copy(customDurationTurns = value)
        SkillParamKey.PENALTY_CARDS -> override.copy(penaltyCards = value)
        SkillParamKey.SECONDARY_PENALTY_CARDS -> override.copy(secondaryPenaltyCards = value)
        SkillParamKey.TERTIARY_PENALTY_CARDS -> override.copy(tertiaryPenaltyCards = value)
        SkillParamKey.MAX_TARGETS -> override.copy(maxTargets = value)
        SkillParamKey.CHAMBER_COUNT -> override.copy(chamberCount = value)
        SkillParamKey.BULLET_COUNT -> override.copy(bulletCount = value)
        else -> override
    }

    fun applyBool(override: SkillOverride, key: SkillParamKey, value: Boolean?): SkillOverride = when (key) {
        SkillParamKey.ALLOW_REVERSE_EFFECT -> override.copy(allowReverseEffect = value)
        SkillParamKey.ALLOW_OPTION_TOGGLE -> override.copy(allowOptionToggle = value)
        else -> override
    }

    fun isEmpty(ov: SkillOverride): Boolean =
        ov.description.isNullOrBlank() &&
            ov.effectSummary.isNullOrBlank() &&
            ov.customDurationTurns == null &&
            ov.introMs == null &&
            ov.penaltyCards == null &&
            ov.secondaryPenaltyCards == null &&
            ov.tertiaryPenaltyCards == null &&
            ov.maxTargets == null &&
            ov.chamberCount == null &&
            ov.bulletCount == null &&
            ov.allowReverseEffect == null &&
            ov.allowOptionToggle == null

    /**
     * Genera un resumen compacto de las reglas personalizadas activas para la tarjeta en Ajustes.
     */
    fun summarizeOverride(skillId: SkillId, ov: SkillOverride?): String? {
        if (ov == null) return null
        val parts = mutableListOf<String>()
        fieldsFor(skillId).forEach { field ->
            when (field) {
                is SkillConfigField.IntField -> {
                    val v = when (field.key) {
                        SkillParamKey.DURATION_TURNS -> ov.customDurationTurns
                        SkillParamKey.PENALTY_CARDS -> ov.penaltyCards
                        SkillParamKey.SECONDARY_PENALTY_CARDS -> ov.secondaryPenaltyCards
                        SkillParamKey.TERTIARY_PENALTY_CARDS -> ov.tertiaryPenaltyCards
                        SkillParamKey.MAX_TARGETS -> ov.maxTargets
                        SkillParamKey.CHAMBER_COUNT -> ov.chamberCount
                        SkillParamKey.BULLET_COUNT -> ov.bulletCount
                        else -> null
                    }
                    if (v != null && v != field.defaultValue) {
                        parts += "${field.label.take(18)}: $v ${field.unitSuffix}".trim()
                    }
                }
                is SkillConfigField.BoolField -> {
                    val b = when (field.key) {
                        SkillParamKey.ALLOW_REVERSE_EFFECT -> ov.allowReverseEffect
                        SkillParamKey.ALLOW_OPTION_TOGGLE -> ov.allowOptionToggle
                        else -> null
                    }
                    if (b != null && b != field.defaultValue) {
                        parts += "${field.label}: ${if (b) "Sí" else "No"}"
                    }
                }
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }
}
