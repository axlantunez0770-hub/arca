package com.example.arcana.data

import androidx.compose.ui.graphics.Color
import com.squareup.moshi.JsonClass
import kotlin.random.Random

/**
 * Categoría temática de cada personaje original de ARCANA.
 */
enum class CharacterCategory(val label: String, val badgeHex: Long) {
    FANTASIA_MEDIEVAL("Fantasía", 0xFF3E9BFF),
    CABALLERO("Guerrero", 0xFFEF3B52),
    ARCANO("Arcano", 0xFFA855F7),
    SOBRENATURAL("Sobrenatural", 0xFF2BC964),
    CIENCIA_FICCION("Sci-Fi", 0xFF38BDF8),
    ANDROIDE("Androide", 0xFF00E5C4),
    ALIENIGENA("Alienígena", 0xFF7CF24B),
    TERROR("Terror", 0xFFFF5578),
    OSCURIDAD("Oscuridad", 0xFF9E4BFF),
    HIBRIDO("Híbrido", 0xFFF5B72B)
}

/**
 * Arquetipo de animación en reposo (idle) asignado a cada personaje.
 */
enum class CharacterIdleStyle {
    SWORD_SWAY,
    RUNE_ORBIT,
    VISOR_PULSE,
    ORGANIC_BREATHE,
    EERIE_FLICKER,
    FLOATING_DRIFT,
    FLAME_CROWN,
    CLOAK_BILLOW
}

/**
 * Identidad completa de uno de los 21 personajes originales de ARCANA.
 * El nombre del personaje ([defaultName]) es independiente del nombre personalizado del participante.
 */
data class ArcanaCharacter(
    val id: String,
    val defaultName: String,
    val category: CharacterCategory,
    val description: String,
    val glowColor: Long,
    val deepColor: Long,
    val rimColor: Long,
    val idleStyle: CharacterIdleStyle,
    val renderIndex: Int
) {
    val glow: Color get() = Color(glowColor)
    val deep: Color get() = Color(deepColor)
    val rim: Color get() = Color(rimColor)
}

/**
 * Resultado de validar y aplicar una selección de personaje en un grupo de jugadores.
 */
sealed class CharacterSelectionResult {
    data class Applied(
        val updatedPlayers: List<Player>,
        val reassignedBotName: String? = null,
        val assignedCharacter: ArcanaCharacter
    ) : CharacterSelectionResult()

    data class OccupiedByHuman(
        val character: ArcanaCharacter,
        val holderName: String
    ) : CharacterSelectionResult()
}

object ArcanaCharacters {

    /**
     * Exactamente 21 personajes originales y totalmente distintos entre sí.
     */
    val ALL: List<ArcanaCharacter> = listOf(
        // 0..7 — Fantasía medieval, guerreros, arcanos y sobrenaturales
        ArcanaCharacter(
            id = "hechicero_astral",
            defaultName = "Valen",
            category = CharacterCategory.ARCANO,
            description = "Archimago de túnica celeste rodeado de runas orbitales.",
            glowColor = 0xFF3E9BFF, deepColor = 0xFF0E3470, rimColor = 0xFF9ED4FF,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 0
        ),
        ArcanaCharacter(
            id = "bruja_violeta",
            defaultName = "Morgana",
            category = CharacterCategory.ARCANO,
            description = "Hechicera del crepúsculo con sombrero cónico y orbe amatista.",
            glowColor = 0xFFA855F7, deepColor = 0xFF3B1266, rimColor = 0xFFE2BEFF,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 1
        ),
        ArcanaCharacter(
            id = "driade_silvestre",
            defaultName = "Sylva",
            category = CharacterCategory.SOBRENATURAL,
            description = "Espíritu del bosque ancestral coronado de hojas luminosas.",
            glowColor = 0xFF37D66E, deepColor = 0xFF0E4F27, rimColor = 0xFF9CF7BE,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 2
        ),
        ArcanaCharacter(
            id = "caballero_carmesi",
            defaultName = "Roderic",
            category = CharacterCategory.CABALLERO,
            description = "Paladín acorazado con yelmo emplumado y mandoble carmesí.",
            glowColor = 0xFFEF3B52, deepColor = 0xFF6B101D, rimColor = 0xFFFF9AA8,
            idleStyle = CharacterIdleStyle.SWORD_SWAY, renderIndex = 3
        ),
        ArcanaCharacter(
            id = "sombra_nocturna",
            defaultName = "Vex",
            category = CharacterCategory.OSCURIDAD,
            description = "Asesino encapuchado que emerge de la niebla abisal.",
            glowColor = 0xFF9E4BFF, deepColor = 0xFF2B0E5C, rimColor = 0xFFD4ACFF,
            idleStyle = CharacterIdleStyle.CLOAK_BILLOW, renderIndex = 4
        ),
        ArcanaCharacter(
            id = "explorador_verde",
            defaultName = "Rowan",
            category = CharacterCategory.FANTASIA_MEDIEVAL,
            description = "Cazador certero con arco de fresno y capa de musgo.",
            glowColor = 0xFF2BC964, deepColor = 0xFF0B4622, rimColor = 0xFF92F2B6,
            idleStyle = CharacterIdleStyle.CLOAK_BILLOW, renderIndex = 5
        ),
        ArcanaCharacter(
            id = "maga_glacial",
            defaultName = "Freya",
            category = CharacterCategory.FANTASIA_MEDIEVAL,
            description = "Invocadora de escarcha eterna con cristales flotantes.",
            glowColor = 0xFF38BDF8, deepColor = 0xFF0C486E, rimColor = 0xFFA4E7FF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 6
        ),
        ArcanaCharacter(
            id = "herrero_forja",
            defaultName = "Thrain",
            category = CharacterCategory.CABALLERO,
            description = "Maestro enano de barba trenzada y martillo incandescente.",
            glowColor = 0xFFF5B72B, deepColor = 0xFF6B3E07, rimColor = 0xFFFFE294,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 7
        ),
        // 8..10 — Ciencia ficción, androides y tecnología
        ArcanaCharacter(
            id = "centinela_neon",
            defaultName = "K-09",
            category = CharacterCategory.ANDROIDE,
            description = "Androide táctico de blindaje blanco y visor cian pulsante.",
            glowColor = 0xFF00E5C4, deepColor = 0xFF063D38, rimColor = 0xFF8FFFEA,
            idleStyle = CharacterIdleStyle.VISOR_PULSE, renderIndex = 8
        ),
        ArcanaCharacter(
            id = "corsario_orbital",
            defaultName = "Nova",
            category = CharacterCategory.CIENCIA_FICCION,
            description = "Piloto estelar con casco presurizado y propulsor dorsal.",
            glowColor = 0xFF60A5FA, deepColor = 0xFF102A5C, rimColor = 0xFFC2DCFF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 9
        ),
        ArcanaCharacter(
            id = "ciborg_cromado",
            defaultName = "Zed-7",
            category = CharacterCategory.ANDROIDE,
            description = "Entidad cibernética de núcleo expuesto y lente infrarroja.",
            glowColor = 0xFFFF7A2F, deepColor = 0xFF4D1E05, rimColor = 0xFFFFC19A,
            idleStyle = CharacterIdleStyle.VISOR_PULSE, renderIndex = 10
        ),
        // 11..13 — Alienígenas e híbridos cósmicos
        ArcanaCharacter(
            id = "xeno_lumina",
            defaultName = "Xylar",
            category = CharacterCategory.ALIENIGENA,
            description = "Sabio extraterrestre de cráneo alargado y antenas bioluminiscentes.",
            glowColor = 0xFF7CF24B, deepColor = 0xFF1B450C, rimColor = 0xFFC6FFA8,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 11
        ),
        ArcanaCharacter(
            id = "cefalopodo_vacio",
            defaultName = "N’thak",
            category = CharacterCategory.ALIENIGENA,
            description = "Emisario abisal con tentáculos ondulantes y tres ojos dorados.",
            glowColor = 0xFFC04BFF, deepColor = 0xFF330C4F, rimColor = 0xFFE9ADFF,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 12
        ),
        ArcanaCharacter(
            id = "quimera_solar",
            defaultName = "Kaelor",
            category = CharacterCategory.HIBRIDO,
            description = "Híbrido dracónico-felino con cuernos curvos y melena ardiente.",
            glowColor = 0xFFFF9F1C, deepColor = 0xFF5C2F03, rimColor = 0xFFFFD89B,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 13
        ),
        // 14..16 — Terror y horror sobrenatural
        ArcanaCharacter(
            id = "espantapajaros_hueco",
            defaultName = "Bram",
            category = CharacterCategory.TERROR,
            description = "Ente de arpillera con ojos de brasa y sonrisa cosida.",
            glowColor = 0xFFFF6B35, deepColor = 0xFF3D1708, rimColor = 0xFFFFB596,
            idleStyle = CharacterIdleStyle.EERIE_FLICKER, renderIndex = 14
        ),
        ArcanaCharacter(
            id = "medico_peste",
            defaultName = "Corvus",
            category = CharacterCategory.TERROR,
            description = "Figura lúgubre con máscara de pico de marfil y linterna verde.",
            glowColor = 0xFF8BE28B, deepColor = 0xFF172E1B, rimColor = 0xFFC9F5C9,
            idleStyle = CharacterIdleStyle.EERIE_FLICKER, renderIndex = 15
        ),
        ArcanaCharacter(
            id = "espectro_roto",
            defaultName = "Mirel",
            category = CharacterCategory.OSCURIDAD,
            description = "Aparición translúcida con cadenas rotas y corona espectral.",
            glowColor = 0xFF89B4FF, deepColor = 0xFF192647, rimColor = 0xFFD9E6FF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 16
        ),
        // 17..20 — Oscuridad, híbridos, sobrenaturales y caballero mítico
        ArcanaCharacter(
            id = "valquiria_obsidiana",
            defaultName = "Astrid",
            category = CharacterCategory.CABALLERO,
            description = "Guerrera alada con armadura de obsidiana y lanza fulminante.",
            glowColor = 0xFFFF4F81, deepColor = 0xFF4F0E26, rimColor = 0xFFFFA8C3,
            idleStyle = CharacterIdleStyle.SWORD_SWAY, renderIndex = 17
        ),
        ArcanaCharacter(
            id = "golem_runico",
            defaultName = "Baston",
            category = CharacterCategory.HIBRIDO,
            description = "Coloso de basalto tallado unido por vetas de lava turquesa.",
            glowColor = 0xFF2DD4BF, deepColor = 0xFF0E3833, rimColor = 0xFF9AF5EA,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 18
        ),
        ArcanaCharacter(
            id = "kitsune_carmesi",
            defaultName = "Hana",
            category = CharacterCategory.SOBRENATURAL,
            description = "Espíritu zorro de máscaras blancas y llamas fatuas danzantes.",
            glowColor = 0xFFFF5E7E, deepColor = 0xFF521122, rimColor = 0xFFFFBAC8,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 19
        ),
        ArcanaCharacter(
            id = "oraculo_eclipse",
            defaultName = "Soren",
            category = CharacterCategory.OSCURIDAD,
            description = "Vidente enmascarado con aureola de eclipse y manto estelar.",
            glowColor = 0xFFF5D76E, deepColor = 0xFF241B3B, rimColor = 0xFFFFF2B8,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 20
        )
    )

    private val byIdMap: Map<String, ArcanaCharacter> = ALL.associateBy { it.id }

    fun byId(id: String?): ArcanaCharacter? = if (id.isNullOrBlank()) null else byIdMap[id]

    /**
     * Devuelve el personaje asignado al jugador, o un respaldo determinista según índice de asiento
     * para mantener compatibilidad total con partidas guardadas o salas antiguas.
     */
    fun resolve(characterId: String?, fallbackIndex: Int = 0): ArcanaCharacter {
        byId(characterId)?.let { return it }
        val mod = ((fallbackIndex % ALL.size) + ALL.size) % ALL.size
        return ALL[mod]
    }

    /**
     * Garantiza que todos los jugadores de una lista tengan un personaje único y válido.
     */
    fun ensureUniqueRoster(players: List<Player>): List<Player> {
        val used = mutableSetOf<String>()
        return players.mapIndexed { idx, player ->
            val current = byId(player.characterId)
            val chosen = if (current != null && current.id !in used) {
                current
            } else {
                val preferred = resolve(null, idx)
                if (preferred.id !in used) preferred
                else ALL.firstOrNull { it.id !in used } ?: preferred
            }
            used.add(chosen.id)
            if (player.characterId == chosen.id) player else player.copy(characterId = chosen.id)
        }
    }

    /**
     * Aplica las reglas obligatorias de unicidad al seleccionar un personaje:
     * - Si el personaje pertenece a otro HUMANO → bloquea y devuelve [CharacterSelectionResult.OccupiedByHuman].
     * - Si el personaje pertenece a un BOT → asigna al solicitante y reasigna automáticamente al bot otro libre.
     * - Si está libre → asigna directamente.
     */
    fun selectCharacter(
        players: List<Player>,
        targetPlayerId: String,
        requestedCharacterId: String,
        applyDefaultName: Boolean = false,
        random: Random = Random.Default
    ): CharacterSelectionResult {
        val requested = byId(requestedCharacterId) ?: ALL.first()
        val requesterIdx = players.indexOfFirst { it.id == targetPlayerId }
        if (requesterIdx < 0) {
            return CharacterSelectionResult.Applied(players, assignedCharacter = requested)
        }
        val requester = players[requesterIdx]
        val holderIdx = players.indexOfFirst { it.id != targetPlayerId && resolveCharacterId(it, players) == requested.id }

        if (holderIdx >= 0) {
            val holder = players[holderIdx]
            if (holder.type == PlayerType.HUMAN) {
                return CharacterSelectionResult.OccupiedByHuman(requested, holder.name)
            }
            // Holder is a BOT: swap/reassign bot to another available character not held by anyone else.
            val occupiedAfter = players
                .filterIndexed { i, _ -> i != holderIdx && i != requesterIdx }
                .map { resolveCharacterId(it, players) }
                .toSet() + requested.id
            val freePool = ALL.filter { it.id !in occupiedAfter }
            val botReplacement = freePool.randomOrNull(random)
                ?: ALL.first { it.id != requested.id }
            val updated = players.mapIndexed { i, p ->
                when (i) {
                    requesterIdx -> p.copy(
                        characterId = requested.id,
                        name = if (applyDefaultName) requested.defaultName else p.name
                    )
                    holderIdx -> p.copy(characterId = botReplacement.id)
                    else -> p
                }
            }
            return CharacterSelectionResult.Applied(
                updatedPlayers = updated,
                reassignedBotName = holder.name,
                assignedCharacter = requested
            )
        }

        val updated = players.mapIndexed { i, p ->
            if (i == requesterIdx) p.copy(
                characterId = requested.id,
                name = if (applyDefaultName) requested.defaultName else p.name
            ) else p
        }
        return CharacterSelectionResult.Applied(
            updatedPlayers = updated,
            assignedCharacter = requested
        )
    }

    /**
     * Elige aleatoriamente un personaje disponible excluyendo los ocupados por otros humanos.
     * Si cae en uno ocupado por un bot, lo reasigna automáticamente.
     */
    fun randomizeForPlayer(
        players: List<Player>,
        targetPlayerId: String,
        assignDefaultName: Boolean = true,
        random: Random = Random.Default
    ): CharacterSelectionResult.Applied {
        val requesterIdx = players.indexOfFirst { it.id == targetPlayerId }
        val humanOccupied = players
            .filter { it.id != targetPlayerId && it.type == PlayerType.HUMAN }
            .map { resolveCharacterId(it, players) }
            .toSet()
        val currentId = players.getOrNull(requesterIdx)?.let { resolveCharacterId(it, players) }
        val preferredPool = ALL.filter { it.id !in humanOccupied && it.id != currentId }
        val fallbackPool = ALL.filter { it.id !in humanOccupied }.ifEmpty { ALL }
        val chosen = (preferredPool.ifEmpty { fallbackPool }).random(random)
        val result = selectCharacter(
            players = players,
            targetPlayerId = targetPlayerId,
            requestedCharacterId = chosen.id,
            applyDefaultName = assignDefaultName,
            random = random
        )
        return if (result is CharacterSelectionResult.Applied) result
        else CharacterSelectionResult.Applied(players, assignedCharacter = chosen)
    }

    /**
     * Elige el primer personaje no ocupado dentro de una lista de IDs existentes.
     */
    fun firstAvailableId(occupiedIds: Collection<String>, random: Random = Random.Default): String {
        val set = occupiedIds.toSet()
        val free = ALL.filter { it.id !in set }
        return if (free.isNotEmpty()) free.random(random).id else ALL.random(random).id
    }

    private fun resolveCharacterId(player: Player, list: List<Player>): String {
        val idx = list.indexOfFirst { it.id == player.id }.coerceAtLeast(0)
        return resolve(player.characterId, idx).id
    }
}
