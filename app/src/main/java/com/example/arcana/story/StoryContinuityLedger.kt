package com.example.arcana.story

/**
 * Cronología interna y registro de pistas del Modo Historia.
 * Se revela progresivamente conforme el lector completa capítulos, garantizando continuidad
 * estricta y cero adelantos de misterios aún sellados.
 */
object StoryContinuityLedger {

    val ALL_ENTRIES: List<ContinuityEntry> = listOf(
        ContinuityEntry(
            id = "cont_ch1_card",
            chapterUnlocked = 1,
            dateLabel = "Día 01 · Valle de Basalto",
            category = "ANOMALÍA",
            title = "Aparición de la Carta Negra",
            summary = "Sylva y Rowan hallaron una carta sin color ni número sobre el Altar Central. Al agrietarse, dejó entrever un ojo pálido en su interior.",
            relatedCharacterIds = listOf("driade_silvestre", "explorador_verde", "golem_runico"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch1_forge",
            chapterUnlocked = 1,
            dateLabel = "Día 01 · Fragua Subterránea",
            category = "PISTA",
            title = "La marca impossible",
            summary = "Thrain identificó su propia marca de herrero grabada en el borde de la carta negra, aunque jura no haber forjado ese metal.",
            relatedCharacterIds = listOf("herrero_forja"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch2_letter",
            chapterUnlocked = 2,
            dateLabel = "Día 02 · Puente de Cadenas",
            category = "MISTERIO",
            title = "Carta de un muerto",
            summary = "Roderic recibió un sobre sellado con la caligrafía de un hermano caído antes de la brecha. Su hombro quedó marcado tras chocar con Vex.",
            relatedCharacterIds = listOf("caballero_carmesi", "sombra_nocturna"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch2_chains",
            chapterUnlocked = 2,
            dateLabel = "Día 02 · Celdas de Bruma",
            category = "CONSECUENCIA",
            title = "Eslabones fundidos",
            summary = "Mirel confirmó que ella no rompió sus cadenas. Malakor perdió un pergamino en blanco que nadie vio entrar ni salir del Osario.",
            relatedCharacterIds = listOf("espectro_roto", "soberano_osario", "espantapajaros_hueco", "medico_peste"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch3_eclipse",
            chapterUnlocked = 3,
            dateLabel = "Día 03 · Observatorio Fracturado",
            category = "CHOQUE",
            title = "Tregua bajo el eclipse",
            summary = "El combate entre Freya y Kaelor se interrumpió cuando los aros de Aurelia perdieron sincronía durante tres segundos y el cielo se partió.",
            relatedCharacterIds = listOf("maga_glacial", "quimera_solar", "serafin_astrolabio", "oraculo_eclipse"),
            isUnresolvedClue = false
        ),
        ContinuityEntry(
            id = "cont_ch3_voice",
            chapterUnlocked = 3,
            dateLabel = "Día 03 · Órbita Baja",
            category = "ANOMALÍA",
            title = "Transmisión del futuro",
            summary = "Nova captó una advertencia grabada con su propia voz seis horas antes de pronunciarla. Valen halló su firma en un decreto anterior a su nacimiento.",
            relatedCharacterIds = listOf("corsario_orbital", "hechicero_astral", "bruja_violeta", "valquiria_obsidiana"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch4_archive",
            chapterUnlocked = 4,
            dateLabel = "Día 04 · Catedral del Archivo",
            category = "REVELACIÓN PARCIAL",
            title = "La Carpeta Siete",
            summary = "AX-4, K-09 y Zed-7 confirmaron que las anomalías no son accidentales: alguien alteró el registro desde el interior, y su entrada más vieja menciona un solo mundo.",
            relatedCharacterIds = listOf("nucleo_sintetico", "centinela_neon", "ciborg_cromado", "aracno_pulso"),
            isUnresolvedClue = true
        ),
        ContinuityEntry(
            id = "cont_ch4_seal",
            chapterUnlocked = 4,
            dateLabel = "Día 04 · Frontera Cruzada",
            category = "CONEXIÓN",
            title = "Un mismo plano oculto",
            summary = "Xylar, N’thak, Vespera, Hana y Veyra confirmaron que el sello del Osario y la geometría de las cartas antiguas forman un único diagrama.",
            relatedCharacterIds = listOf("xeno_lumina", "cefalopodo_vacio", "hidra_coral", "kitsune_carmesi", "navegante_cristal"),
            isUnresolvedClue = true
        )
    )

    fun unlockedEntries(completedChapterIds: Set<String>): List<ContinuityEntry> {
        val maxUnlocked = completedChapterIds
            .mapNotNull { id -> id.removePrefix("ch_").toIntOrNull() }
            .maxOrNull() ?: 0
        return ALL_ENTRIES.filter { it.chapterUnlocked <= maxUnlocked }
    }
}
