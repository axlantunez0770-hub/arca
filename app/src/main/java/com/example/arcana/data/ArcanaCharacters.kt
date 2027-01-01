package com.example.arcana.data

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/**
 * Las 7 dimensiones del universo de ARCANA.
 * Cada dimensión agrupa 4 entidades distintas conectadas entre sí por la misma historia antigua.
 */
enum class CharacterDimension(
    val label: String,
    val fullTitle: String,
    val subtitle: String,
    val sigilSymbol: String,
    val accentHex: Long,
    val deepHex: Long,
    val loreSummary: String
) {
    TIERRA(
        label = "Terrícolas",
        fullTitle = "Los Terrícolas",
        subtitle = "Raíz, forja y piedra viva",
        sigilSymbol = "🌿",
        accentHex = 0xFF38D476,
        deepHex = 0xFF0C3B22,
        loreSummary = "Los habitantes nativos del plano donde cayó la primera carta de basalto; forjan la mesa y sostienen la tregua entre dimensiones."
    ),
    INFRAMUNDO(
        label = "Inframundo",
        fullTitle = "Los del Inframundo",
        subtitle = "Ceniza, hueso y juramentos",
        sigilSymbol = "🔥",
        accentHex = 0xFFFF5468,
        deepHex = 0xFF4A0D18,
        loreSummary = "Habitantes de la grieta ardiente que aún cobran deudas pactadas antes de que existiera el sol."
    ),
    ESPECTRALES(
        label = "Espectrales",
        fullTitle = "Los Espectrales",
        subtitle = "Niebla, memoria y eco",
        sigilSymbol = "👁",
        accentHex = 0xFF8BB8FF,
        deepHex = 0xFF16254A,
        loreSummary = "Presencias suspendidas entre dos mesas que recuerdan cada jugada que alguien intentó olvidar."
    ),
    CELESTIALES(
        label = "Celestiales",
        fullTitle = "Los Celestiales",
        subtitle = "Cénit, bronce y astrolabio",
        sigilSymbol = "✦",
        accentHex = 0xFFF6D46B,
        deepHex = 0xFF3A2B0D,
        loreSummary = "Vigías del domo dorado encargados de medir cuándo se tuerce el equilibrio de las siete esferas."
    ),
    GALACTICOS(
        label = "Galácticos",
        fullTitle = "Los Galácticos",
        subtitle = "Vacío, prisma y marea estelar",
        sigilSymbol = "◈",
        accentHex = 0xFF60B6FF,
        deepHex = 0xFF0F274F,
        loreSummary = "Viajeros de constelaciones rotas que cartografían el eco de la Gran Baraja en el espacio profundo."
    ),
    MUTANTES(
        label = "Mutantes",
        fullTitle = "Los Mutantes",
        subtitle = "Espora, hielo y sangre alterada",
        sigilSymbol = "☣",
        accentHex = 0xFFB8F04A,
        deepHex = 0xFF253B0C,
        loreSummary = "Sobrevivientes de la Fractura Cromática cuyo cuerpo aprendió a respirar energía cruda."
    ),
    CYBER(
        label = "Cyber",
        fullTitle = "Los Cyber",
        subtitle = "Silicio, pulso y archivo",
        sigilSymbol = "⬡",
        accentHex = 0xFF00E5C4,
        deepHex = 0xFF063834,
        loreSummary = "Constructos de la ciudad subterránea nacidos para replicar la magia prohibida mediante lógica pura."
    );

    val badgeHex: Long get() = accentHex
    val accent: Color get() = Color(accentHex)
    val deep: Color get() = Color(deepHex)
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
 * Identidad completa de una de las 28 entidades del Códice de ARCANA.
 * Conserva intactos los 21 IDs originales para total compatibilidad con partidas guardadas y Online.
 */
data class ArcanaCharacter(
    val id: String,
    val defaultName: String,
    val title: String,
    val dimension: CharacterDimension,
    val description: String,
    val loreHistory: String,
    val curiousFact: String,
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
     * Exactamente 28 entidades originales (4 por cada una de las 7 dimensiones).
     * Los 21 IDs históricos se preservan sin alteraciones.
     */
    val ALL: List<ArcanaCharacter> = listOf(
        // ==================== CELESTIALES (0, 1, 17, 23) ====================
        ArcanaCharacter(
            id = "hechicero_astral",
            defaultName = "Valen",
            title = "Cartógrafo del Firmamento",
            dimension = CharacterDimension.CELESTIALES,
            description = "Archimago de túnica celeste rodeado de runas orbitales.",
            loreHistory = "Tras la Fractura de la Gran Baraja, Valen trazó los meridianos que unieron el Cénit Dorado con los túneles Cyber de Zed-7 y el taller de Los Terrícolas. Fue el primero en descubrir que el sentido de los turnos sigue el giro de las siete constelaciones.",
            curiousFact = "En las mesas donde se encadena una Reversa, las runas de sus mangas invierten el orden de lectura; así es como la brújula central cambia de rumbo.",
            glowColor = 0xFF3E9BFF, deepColor = 0xFF0E3470, rimColor = 0xFF9ED4FF,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 0
        ),
        ArcanaCharacter(
            id = "bruja_violeta",
            defaultName = "Morgana",
            title = "Tejedora del Crepúsculo",
            dimension = CharacterDimension.CELESTIALES,
            description = "Hechicera del crepúsculo con sombrero cónico y orbe amatista.",
            loreHistory = "Custodia la frontera entre el brillo Celestial y la bruma Espectral junto a Sable. Dicen que prestó un fragmento de su orbe para forjar el espejo que sostiene la Última Mentira: un juicio que solo pregunta si la carta coincidía o no.",
            curiousFact = "Cuando se desata Última Mentira, el orbe de Morgana no revela el color real de la carta: solo responde si coincide con el color prometido.",
            glowColor = 0xFFA855F7, deepColor = 0xFF3B1266, rimColor = 0xFFE2BEFF,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 1
        ),
        ArcanaCharacter(
            id = "valquiria_obsidiana",
            defaultName = "Astrid",
            title = "Alabardera del Cénit Negro",
            dimension = CharacterDimension.CELESTIALES,
            description = "Guerrera alada con armadura de obsidiana y lanza fulminante.",
            loreHistory = "Descendió al Inframundo cuando se rompió el Primer Sello para rescatar la espada juramentada de Roderic. Sus alas guardan ceniza viva del Osario, y jura que solo levantará el Domo Impenetrable si la mesa corre peligro de extinción.",
            curiousFact = "Su lanza inspira la regla del Domo Impenetrable: mientras el escudo resista, ningún castigo de robo directo puede atravesar al protegido.",
            glowColor = 0xFFFF4F81, deepColor = 0xFF4F0E26, rimColor = 0xFFFFA8C3,
            idleStyle = CharacterIdleStyle.SWORD_SWAY, renderIndex = 17
        ),
        ArcanaCharacter(
            id = "serafin_astrolabio",
            defaultName = "Aurelia",
            title = "Serafín del Astrolabio",
            dimension = CharacterDimension.CELESTIALES,
            description = "Entidad radiante de aros concéntricos dorados y núcleo geométrico.",
            loreHistory = "No nació de carne ni sombra: fue calibrada para vigilar que las siete dimensiones respeten las mismas leyes en cada mesa, tanto en las salas de Los Terrícolas como en los duelos a distancia. Solo desciende cuando AX-4 y Soren detectan una ruptura del ciclo.",
            curiousFact = "Sus anillos dorados marcan el compás de los turnos: una habilidad con contador descuenta exactamente al ritmo del giro de la mesa.",
            glowColor = 0xFFF6D46B, deepColor = 0xFF3A2B0D, rimColor = 0xFFFFF3BE,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 23
        ),

        // ==================== LOS TERRÍCOLAS (2, 5, 7, 18) ====================
        ArcanaCharacter(
            id = "driade_silvestre",
            defaultName = "Sylva",
            title = "Guardiana de la Raíz Viva",
            dimension = CharacterDimension.TIERRA,
            description = "Espíritu del bosque ancestral coronado de hojas luminosas.",
            loreHistory = "Nacida entre Los Terrícolas antes de la primera Fractura Cromática, Sylva sostuvo con sus raíces el altar donde cayó la Carta Cero. Protege el bosque junto a Rowan y vigila a Freya desde que las esporas de los Mutantes llegaron al valle.",
            curiousFact = "Los antiguos Terrícolas aprendieron de ella el respeto a los combos numéricos: encadenar el mismo número ahorra turnos sin despertar la ira del bosque.",
            glowColor = 0xFF37D66E, deepColor = 0xFF0E4F27, rimColor = 0xFF9CF7BE,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 2
        ),
        ArcanaCharacter(
            id = "explorador_verde",
            defaultName = "Rowan",
            title = "Rastreador del Umbral Verde",
            dimension = CharacterDimension.TIERRA,
            description = "Cazador certero con arco de fresno y capa de musgo.",
            loreHistory = "El único entre Los Terrícolas que ha pisado las siete grietas y vuelto con vida. En las cumbres heladas compartió fuego con Nova y le regaló una flecha rúnica que ahora señala el rumbo cuando las cartas cambian de mano.",
            curiousFact = "Cuando se activa la Maldición del Mendigo, solo se puede quitar cartas dejando al menos una en la mano de cada víctima; Rowan fue quien juró esa ley.",
            glowColor = 0xFF2BC964, deepColor = 0xFF0B4622, rimColor = 0xFF92F2B6,
            idleStyle = CharacterIdleStyle.CLOAK_BILLOW, renderIndex = 5
        ),
        ArcanaCharacter(
            id = "herrero_forja",
            defaultName = "Thrain",
            title = "Forjador de la Vena Ardiente",
            dimension = CharacterDimension.TIERRA,
            description = "Maestro enano de barba trenzada y martillo incandescente.",
            loreHistory = "El artesano legendario de Los Terrícolas que templó el dorso dorado de la Gran Baraja y dio vida al coloso Baston. Aún carga una deuda de hierro con Malakor por haber usado fuego del Inframundo en su primera fragua.",
            curiousFact = "La marca del +2 en las cartas de castigo nació en su yunque: dos golpes secos sobre la misma pieza para recordarte proteger el final de la partida.",
            glowColor = 0xFFF5B72B, deepColor = 0xFF6B3E07, rimColor = 0xFFFFE294,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 7
        ),
        ArcanaCharacter(
            id = "golem_runico",
            defaultName = "Baston",
            title = "Coloso de Basalto Sellado",
            dimension = CharacterDimension.TIERRA,
            description = "Coloso de basalto tallado unido por vetas de lava turquesa.",
            loreHistory = "Erigido por Thrain con los cálculos de Xylar para servir como mesa viviente durante el Concilio de las Siete Esferas. Cuando sus vetas turquesas brillan, advierte que alguien está a punto de encadenar un cambio de color decisivo.",
            curiousFact = "Recuerda la regla del cierre limpio: nadie puede proclamarse vencedor usando como última carta un +2 negro de cambio de color.",
            glowColor = 0xFF2DD4BF, deepColor = 0xFF0E3833, rimColor = 0xFF9AF5EA,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 18
        ),

        // ==================== INFRAMUNDO (3, 14, 15, 21) ====================
        ArcanaCharacter(
            id = "caballero_carmesi",
            defaultName = "Roderic",
            title = "Juramentado de la Ceniza",
            dimension = CharacterDimension.INFRAMUNDO,
            description = "Paladín acorazado con yelmo emplumado y mandoble carmesí.",
            loreHistory = "Fue el primer defensor Celestial en bajar al Osario para contener la grieta de Malakor. Perdió su nombre en las brasas, pero su juramento salvó al bastión de Los Terrícolas cuando las siete puertas se abrieron a la vez.",
            curiousFact = "Juega con temple frente a la Ruleta Rusa: el tambor solo avanza al ritmo de cada turno y nadie puede saltarse el disparo que le corresponde.",
            glowColor = 0xFFEF3B52, deepColor = 0xFF6B101D, rimColor = 0xFFFF9AA8,
            idleStyle = CharacterIdleStyle.SWORD_SWAY, renderIndex = 3
        ),
        ArcanaCharacter(
            id = "espantapajaros_hueco",
            defaultName = "Bram",
            title = "Centinela del Huerto Seco",
            dimension = CharacterDimension.INFRAMUNDO,
            description = "Ente de arpillera con ojos de brasa y sonrisa cosida.",
            loreHistory = "Guarda el sendero calcinado entre la fragua de Thrain y el territorio de Sylva. Fue testigo de la noche en que Mirel rompió sus grilletes y asegura que el viento repite el nombre de quien se arriesga demasiado.",
            curiousFact = "Su sonrisa recuerda la ironía del Pierde Turno: un solo sello dorado en el momento justo detiene incluso a la mano más peligrosa.",
            glowColor = 0xFFFF6B35, deepColor = 0xFF3D1708, rimColor = 0xFFFFB596,
            idleStyle = CharacterIdleStyle.EERIE_FLICKER, renderIndex = 14
        ),
        ArcanaCharacter(
            id = "medico_peste",
            defaultName = "Corvus",
            title = "Boticario de la Niebla Roja",
            dimension = CharacterDimension.INFRAMUNDO,
            description = "Figura lúgubre con máscara de pico de marfil y linterna verde.",
            loreHistory = "Recolecta muestras de la fiebre cromática junto a Vespera para entender por qué las cartas prohibidas corrompen el color de la mesa. Su linterna verde ilumina los efectos activos que pesan sobre cada asiento.",
            curiousFact = "En las mesas afectadas por Epidemia, el contagio obliga a vigilar los efectos bajo el retrato de cada jugador antes de tirar.",
            glowColor = 0xFF8BE28B, deepColor = 0xFF172E1B, rimColor = 0xFFC9F5C9,
            idleStyle = CharacterIdleStyle.EERIE_FLICKER, renderIndex = 15
        ),
        ArcanaCharacter(
            id = "soberano_osario",
            defaultName = "Malakor",
            title = "Soberano del Osario",
            dimension = CharacterDimension.INFRAMUNDO,
            description = "Monarca de corona ósea y costillar ardiente que levita sobre magma.",
            loreHistory = "Redactor de los contratos de sangre del Inframundo y rival eterno de Thrain. Cuando dos rivales quedan ligados bajo su mirada, nadie en la mesa puede ignorar el precio de una sola carta robada.",
            curiousFact = "Malakor perfeccionó el Vínculo de Sangre: lo que golpea en forma de robo a uno de los enlazados arrastra eco directo hacia el otro.",
            glowColor = 0xFFFF5468, deepColor = 0xFF420A16, rimColor = 0xFFFFC1CB,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 21
        ),

        // ==================== ESPECTRALES (4, 16, 19, 22) ====================
        ArcanaCharacter(
            id = "sombra_nocturna",
            defaultName = "Vex",
            title = "Murmullo del Velo Roto",
            dimension = CharacterDimension.ESPECTRALES,
            description = "Asesino encapuchado que emerge de la niebla abisal.",
            loreHistory = "Cruza los muros de datos de K-09 como si fueran humo sobre el fieltro. Robó la llave de la galería de Morgana la noche de la Fractura, y desde entonces recorre las mesas en silencio esperando el instante exacto de un robo múltiple.",
            curiousFact = "Un buen jugador aprende de Vex a reservar la cadena para después de que el rival robe: cada carta encadenada acelera el vaciado de la mano.",
            glowColor = 0xFF9E4BFF, deepColor = 0xFF2B0E5C, rimColor = 0xFFD4ACFF,
            idleStyle = CharacterIdleStyle.CLOAK_BILLOW, renderIndex = 4
        ),
        ArcanaCharacter(
            id = "espectro_roto",
            defaultName = "Mirel",
            title = "Condenada de las Cadenas",
            dimension = CharacterDimension.ESPECTRALES,
            description = "Aparición translúcida con cadenas rotas y corona espectral.",
            loreHistory = "Antigua carcelera del Osario que eligió atar su propio nombre a las Cadenas Perpetuas para impedir que un espectro escapara hacia Los Terrícolas. Su corona brilla cuando un jugador queda atado frente al descarte.",
            curiousFact = "Bajo Cadenas Perpetuas, el eslabón permanece visible junto al retrato del afectado hasta que el contador de turnos llega a cero.",
            glowColor = 0xFF89B4FF, deepColor = 0xFF192647, rimColor = 0xFFD9E6FF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 16
        ),
        ArcanaCharacter(
            id = "kitsune_carmesi",
            defaultName = "Hana",
            title = "Zorra de las Llamas Fatuas",
            dimension = CharacterDimension.ESPECTRALES,
            description = "Espíritu zorro de máscaras blancas y llamas fatuas danzantes.",
            loreHistory = "Guía a los viajeros perdidos entre el bosque de Los Terrícolas y la niebla Espectral. Fue la única capaz de mirar a los tres ojos de N’thak sin perder la memoria y regresó con el secreto del trueque de almas.",
            curiousFact = "Sus llamas recuerdan la regla del Regalo Envenenado: cambiar o entregar cartas en el turno correcto puede darle la vuelta entera a una derrota.",
            glowColor = 0xFFFF5E7E, deepColor = 0xFF521122, rimColor = 0xFFFFBAC8,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 19
        ),
        ArcanaCharacter(
            id = "farol_animas",
            defaultName = "Sable",
            title = "Farol de las Ánimas Errantes",
            dimension = CharacterDimension.ESPECTRALES,
            description = "Linterna de hierro encantada con flama azul y mirada doble flotante.",
            loreHistory = "Un farol sin dueño que vigila la frontera junto a Morgana. Su llama azul se enciende con los ecos de las partidas inconclusas y ilumina las cartas nuevas que llegan tras invocar el Ojo de Senú.",
            curiousFact = "Con el Ojo de Senú, las cartas originales se retiran temporalmente antes de que lleguen las nuevas: cada movimiento ocurre a la vista de toda la mesa.",
            glowColor = 0xFF7AD7FF, deepColor = 0xFF10243E, rimColor = 0xFFD6F4FF,
            idleStyle = CharacterIdleStyle.EERIE_FLICKER, renderIndex = 22
        ),

        // ==================== GALÁCTICOS (9, 11, 20, 24) ====================
        ArcanaCharacter(
            id = "corsario_orbital",
            defaultName = "Nova",
            title = "Corsaria de la Deriva Azul",
            dimension = CharacterDimension.GALACTICOS,
            description = "Piloto estelar con casco presurizado y propulsor dorsal.",
            loreHistory = "Navega los corredores entre los prismas de Veyra y las montañas de Los Terrícolas donde conoció a Rowan. Retransmitió la señal de auxilio que despertó la séptima carpeta prohibida en el archivo de AX-4.",
            curiousFact = "El conteo del mazo central se mantiene sincronizado incluso en partidas Online para que siempre sepas cuántas cartas quedan antes de que se rebaraje el descarte.",
            glowColor = 0xFF60A5FA, deepColor = 0xFF102A5C, rimColor = 0xFFC2DCFF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 9
        ),
        ArcanaCharacter(
            id = "xeno_lumina",
            defaultName = "Xylar",
            title = "Cronista de Bioluz",
            dimension = CharacterDimension.GALACTICOS,
            description = "Sabio extraterrestre de cráneo alargado y antenas bioluminiscentes.",
            loreHistory = "Analizó las vetas vivas de Baston y probó que la piedra de Los Terrícolas vibra en la misma frecuencia que los océanos estelares. Colabora con K-09 para documentar cómo reaccionan las habilidades combinadas.",
            curiousFact = "Según las notas de Xylar, el orden en que sueltas una cadena importa: el efecto y el color final que manda en la mesa los decide la última carta jugada.",
            glowColor = 0xFF7CF24B, deepColor = 0xFF1B450C, rimColor = 0xFFC6FFA8,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 11
        ),
        ArcanaCharacter(
            id = "oraculo_eclipse",
            defaultName = "Soren",
            title = "Vidente del Eclipse Vivo",
            dimension = CharacterDimension.GALACTICOS,
            description = "Vidente enmascarado con aureola de eclipse y manto estelar.",
            loreHistory = "Vigila la órbita oscura donde se selló por primera vez el Color Prohibido. Solo consulta sus eclipses junto a Aurelia cuando alguien se atreve a romper su propia prohibición en plena partida.",
            curiousFact = "Regla de Color Prohibido: quien invocó el veto SÍ puede jugar cartas de ese color, pero si lo hace la prohibición se rompe al instante para toda la mesa.",
            glowColor = 0xFFF5D76E, deepColor = 0xFF241B3B, rimColor = 0xFFFFF2B8,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 20
        ),
        ArcanaCharacter(
            id = "navegante_cristal",
            defaultName = "Veyra",
            title = "Navegante del Prisma Errante",
            dimension = CharacterDimension.GALACTICOS,
            description = "Entidad cristalina flotante de facetas luminosas y halo estelar.",
            loreHistory = "Una mente geométrica que se alimenta de luz refractada y viaja en silencio tras la estela de Nova. Transformó el código de Zed-7 en destellos cromáticos visibles en las cartas especiales de cuatro colores.",
            curiousFact = "Cuando ves una carta arcoíris en mano, puedes combinarla según las reglas de color activo o usar su poder para redefinir el curso del turno.",
            glowColor = 0xFF7DD3FC, deepColor = 0xFF0E294D, rimColor = 0xFFE0F7FF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 24
        ),

        // ==================== MUTANTES (6, 12, 13, 25) ====================
        ArcanaCharacter(
            id = "maga_glacial",
            defaultName = "Freya",
            title = "Quimera de Escarcha Viva",
            dimension = CharacterDimension.MUTANTES,
            description = "Invocadora de escarcha eterna con cristales flotantes.",
            loreHistory = "Sobrevivió a la Fractura Cromática fundiéndose con un glaciar mineral al norte de Los Terrícolas. Sylva desconfía de sus cristales, pero Freya jura que su escarcha solo congela a quienes abusan de la ventaja.",
            curiousFact = "El estado Bajo Cero detiene al objetivo afectado; su emblema se muestra bajo su cuadro de jugador para que toda la mesa calcule el próximo movimiento.",
            glowColor = 0xFF38BDF8, deepColor = 0xFF0C486E, rimColor = 0xFFA4E7FF,
            idleStyle = CharacterIdleStyle.FLOATING_DRIFT, renderIndex = 6
        ),
        ArcanaCharacter(
            id = "cefalopodo_vacio",
            defaultName = "N’thak",
            title = "Oráculo del Abismo Púrpura",
            dimension = CharacterDimension.MUTANTES,
            description = "Emisario abisal con tentáculos ondulantes y tres ojos dorados.",
            loreHistory = "Nacido en las fosas donde la presión torció el color de los naipes. Solo Hana entendió el lenguaje de sus tres ojos: uno observa la secuencia pasada, otro el conteo visible y otro la suerte del azar.",
            curiousFact = "Aunque N’thak vigile la mesa, nadie ve las cartas ocultas de un rival hasta que se juegan o una habilidad autoriza inspeccionarlas.",
            glowColor = 0xFFC04BFF, deepColor = 0xFF330C4F, rimColor = 0xFFE9ADFF,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 12
        ),
        ArcanaCharacter(
            id = "quimera_solar",
            defaultName = "Kaelor",
            title = "Fiera de Doble Corona",
            dimension = CharacterDimension.MUTANTES,
            description = "Híbrido dracónico-felino con cuernos curvos y melena ardiente.",
            loreHistory = "Despertó en la misma tormenta mutante que transformó a Freya, pero absorbido por brasas solares. Se niega a obedecer a Malakor y prefiere las mesas donde la suerte gira con ferocidad.",
            curiousFact = "Cuando cae Mala Fortuna sobre la mesa, un castigo o bloqueo pensado para el siguiente asiento puede desviarse según la regla activa.",
            glowColor = 0xFFFF9F1C, deepColor = 0xFF5C2F03, rimColor = 0xFFFFD89B,
            idleStyle = CharacterIdleStyle.FLAME_CROWN, renderIndex = 13
        ),
        ArcanaCharacter(
            id = "hidra_coral",
            defaultName = "Vespera",
            title = "Coral de Tres Miradas",
            dimension = CharacterDimension.MUTANTES,
            description = "Criatura bio-orgánica tripartita de frondas luminosas y núcleos vivos.",
            loreHistory = "Crece en las grutas húmedas que conectan a Los Terrícolas con el laboratorio subterráneo de Corvus. Sus tres núcleos botánicos reparten toxinas y nutrientes con simetría perfecta.",
            curiousFact = "Vespera simboliza Divide y Vencerás: reducir una mano masiva en el momento exacto evita que el rival remate con una sola cadena.",
            glowColor = 0xFFB8F04A, deepColor = 0xFF213809, rimColor = 0xFFE8FFAE,
            idleStyle = CharacterIdleStyle.ORGANIC_BREATHE, renderIndex = 25
        ),

        // ==================== CYBER (8, 10, 26, 27) ====================
        ArcanaCharacter(
            id = "centinela_neon",
            defaultName = "K-09",
            title = "Centinela del Pulso Cero",
            dimension = CharacterDimension.CYBER,
            description = "Androide táctico de blindaje blanco y visor cian pulsante.",
            loreHistory = "Construido para proteger el puente digital entre salas locales y salas Online frente a infiltraciones Espectrales como Vex. Aunque aún no atrapa al asesino de la niebla, Xylar valora su precisión impecable.",
            curiousFact = "K-09 vigila el recuento de cartas de cada asiento: cuando el indicador se tiñe de carmesí, ese jugador está a dos cartas o menos de la victoria.",
            glowColor = 0xFF00E5C4, deepColor = 0xFF063D38, rimColor = 0xFF8FFFEA,
            idleStyle = CharacterIdleStyle.VISOR_PULSE, renderIndex = 8
        ),
        ArcanaCharacter(
            id = "ciborg_cromado",
            defaultName = "Zed-7",
            title = "Relojero de Silicio",
            dimension = CharacterDimension.CYBER,
            description = "Entidad cibernética de núcleo expuesto y lente infrarroja.",
            loreHistory = "Colaboró en secreto con Valen para traducir las runas Celestiales en código estable y sincronizar las salas a distancia. El experimento le costó medio rostro, pero le permitió afinar el pulso exacto de cada animación.",
            curiousFact = "Al ajustar la barra de Calidad Gráfica entre Baja y Ultra, Zed-7 conserva las geometrías en caché para mantener fluidez incluso en teléfonos modestos.",
            glowColor = 0xFFFF7A2F, deepColor = 0xFF4D1E05, rimColor = 0xFFFFC19A,
            idleStyle = CharacterIdleStyle.VISOR_PULSE, renderIndex = 10
        ),
        ArcanaCharacter(
            id = "nucleo_sintetico",
            defaultName = "AX-4",
            title = "Núcleo del Archivo Silente",
            dimension = CharacterDimension.CYBER,
            description = "Octaedro mecánico suspendido entre anillos hexagonales luminosos.",
            loreHistory = "El archivo central que conserva la memoria viva de ARCANA desde la primera mesa de Los Terrícolas. Cuando Nova retransmitió la señal desde el borde estelar, AX-4 abrió el códice completo de las siete dimensiones.",
            curiousFact = "Cada habilidad oficial del catálogo tiene reglas compartidas idénticas entre En Casa y Online para que la estrategia jamás cambie de modo.",
            glowColor = 0xFF2BF2E6, deepColor = 0xFF073136, rimColor = 0xFFBAFFF9,
            idleStyle = CharacterIdleStyle.RUNE_ORBIT, renderIndex = 26
        ),
        ArcanaCharacter(
            id = "aracno_pulso",
            defaultName = "Nyx-12",
            title = "Tejedora de Circuitos",
            dimension = CharacterDimension.CYBER,
            description = "Dron arácnido simétrico con ojos ópticos y extremidades de neón.",
            loreHistory = "Reconstruyó en silicio los sellos del Osario que Malakor ocultaba bajo lava. Sus seis extremidades trazan el mismo patrón dorado de doce puntas que hoy decora el reverso oficial de cada carta.",
            curiousFact = "Los emblemas del reverso son completamente simétricos: ninguna carta del mazo revela su orientación ni su valor antes de voltearse.",
            glowColor = 0xFF53E8FF, deepColor = 0xFF092A3D, rimColor = 0xFFC9F8FF,
            idleStyle = CharacterIdleStyle.VISOR_PULSE, renderIndex = 27
        )
    )

    private val byIdMap: Map<String, ArcanaCharacter> = ALL.associateBy { it.id }

    fun byId(id: String?): ArcanaCharacter? = if (id.isNullOrBlank()) null else byIdMap[id]

    fun byDimension(dimension: CharacterDimension): List<ArcanaCharacter> =
        ALL.filter { it.dimension == dimension }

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
        val holderIdx = players.indexOfFirst { it.id != targetPlayerId && resolveCharacterId(it, players) == requested.id }

        if (holderIdx >= 0) {
            val holder = players[holderIdx]
            if (holder.type == PlayerType.HUMAN) {
                return CharacterSelectionResult.OccupiedByHuman(requested, holder.name)
            }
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
