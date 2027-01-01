package com.example.arcana.story

import com.example.R
import com.example.arcana.data.CharacterDimension

/**
 * Catálogo ligero de capítulos + carga diferida del contenido narrativo.
 * Los diálogos y viñetas SOLO se construyen cuando el lector abre un capítulo concreto.
 */
object StoryChapterCatalog {

    val SUMMARIES: List<StoryChapterSummary> = listOf(
        StoryChapterSummary(
            id = "ch_01",
            number = 1,
            codeLabel = "CAP. 01",
            title = "La Carta que No Debía Existir",
            arc = StoryArc.ARCO_I,
            synopsis = "Tres aldeanos desaparecen sin huellas en el Valle de Basalto. Sobre la mesa antigua aparece algo negro que aún respira.",
            estimatedMinutes = 4,
            sceneCount = 5,
            coverRes = R.drawable.img_story_ch1_cover_1798728442217,
            participatingCharacterIds = listOf("driade_silvestre", "explorador_verde", "herrero_forja", "golem_runico", "farol_animas"),
            primaryDimension = CharacterDimension.TIERRA,
            isReleased = true,
            requiresChapterId = null,
            moodLabel = "Misterio · Suspenso"
        ),
        StoryChapterSummary(
            id = "ch_02",
            number = 2,
            codeLabel = "CAP. 02",
            title = "Ecos Bajo la Ceniza",
            arc = StoryArc.ARCO_I,
            synopsis = "En el puente del Osario cae una carta escrita por un muerto. Una sombra conocida irrumpe antes de que la tinta se seque.",
            estimatedMinutes = 5,
            sceneCount = 5,
            coverRes = R.drawable.img_story_ch2_cover_1798728442777,
            participatingCharacterIds = listOf("caballero_carmesi", "sombra_nocturna", "espectro_roto", "soberano_osario", "espantapajaros_hueco", "medico_peste"),
            primaryDimension = CharacterDimension.INFRAMUNDO,
            isReleased = true,
            requiresChapterId = "ch_01",
            moodLabel = "Tensión · Duelo"
        ),
        StoryChapterSummary(
            id = "ch_03",
            number = 3,
            codeLabel = "CAP. 03",
            title = "El Silencio del Cénit",
            arc = StoryArc.ARCO_I,
            synopsis = "Los mapas celestes dejan de coincidir con las estrellas. Bajo un eclipse fuera de fecha, hielo y brasa chocan sin tregua.",
            estimatedMinutes = 5,
            sceneCount = 5,
            coverRes = R.drawable.img_story_ch3_cover_1798728443843,
            participatingCharacterIds = listOf("hechicero_astral", "bruja_violeta", "valquiria_obsidiana", "serafin_astrolabio", "oraculo_eclipse", "corsario_orbital", "maga_glacial", "quimera_solar"),
            primaryDimension = CharacterDimension.CELESTIALES,
            isReleased = true,
            requiresChapterId = "ch_02",
            moodLabel = "Acción · Presagio"
        ),
        StoryChapterSummary(
            id = "ch_04",
            number = 4,
            codeLabel = "CAP. 04",
            title = "Archivo Siete",
            arc = StoryArc.ARCO_I,
            synopsis = "Bajo la ciudad de silicio, un registro imposible se abre solo. La anomalía no vino del exterior.",
            estimatedMinutes = 5,
            sceneCount = 5,
            coverRes = R.drawable.img_story_ch4_cover_1798728445262,
            participatingCharacterIds = listOf("centinela_neon", "ciborg_cromado", "nucleo_sintetico", "aracno_pulso", "xeno_lumina", "cefalopodo_vacio", "hidra_coral", "kitsune_carmesi", "navegante_cristal"),
            primaryDimension = CharacterDimension.CYBER,
            isReleased = true,
            requiresChapterId = "ch_03",
            moodLabel = "Ciencia Ficción · Revelación"
        ),
        // Adelantos sellados del Arco II (sin revelar trama futura)
        StoryChapterSummary(
            id = "ch_05",
            number = 5,
            codeLabel = "CAP. 05",
            title = "El Juramento Quebrado",
            arc = StoryArc.ARCO_II,
            synopsis = "Sellado. Continúa en la próxima crónica.",
            estimatedMinutes = 5,
            sceneCount = 0,
            coverRes = null,
            participatingCharacterIds = emptyList(),
            primaryDimension = CharacterDimension.ESPECTRALES,
            isReleased = false,
            requiresChapterId = "ch_04",
            moodLabel = "Próximamente"
        ),
        StoryChapterSummary(
            id = "ch_06",
            number = 6,
            codeLabel = "CAP. 06",
            title = "La Puerta Sin Color",
            arc = StoryArc.ARCO_II,
            synopsis = "Sellado. Continúa en la próxima crónica.",
            estimatedMinutes = 6,
            sceneCount = 0,
            coverRes = null,
            participatingCharacterIds = emptyList(),
            primaryDimension = CharacterDimension.GALACTICOS,
            isReleased = false,
            requiresChapterId = "ch_05",
            moodLabel = "Próximamente"
        )
    )

    fun summaryById(id: String): StoryChapterSummary? = SUMMARIES.firstOrNull { it.id == id }

    /** Carga diferida: instancia únicamente las escenas del capítulo solicitado. */
    fun loadChapterContent(chapterId: String): StoryChapterContent? = when (chapterId) {
        "ch_01" -> buildChapterOne()
        "ch_02" -> buildChapterTwo()
        "ch_03" -> buildChapterThree()
        "ch_04" -> buildChapterFour()
        else -> null
    }

    private fun buildChapterOne(): StoryChapterContent = StoryChapterContent(
        summary = SUMMARIES.first { it.id == "ch_01" },
        openingQuote = "«Al principio no hubo gritos. Solo un silencio demasiado pesado para el bosque.»",
        endingHook = "Al otro lado de la grieta, una cadena volvió a moverse sin viento.",
        nextChapterId = "ch_02",
        unlocksContinuityIds = listOf("cont_ch1_card", "cont_ch1_forge"),
        scenes = listOf(
            StoryScene(
                id = "c1_s1",
                index = 0,
                label = "I · EL VALLE",
                location = "Valle de Basalto · Los Terrícolas",
                mood = StoryMood.SILENCE,
                layout = SceneLayoutType.PANORAMIC_ESTABLISH,
                triggerSound = StorySfxCue.WIND_ASH,
                panels = listOf(
                    StoryPanel(
                        id = "c1_s1_p1",
                        focus = PanelFocus.LANDSCAPE_RUINS,
                        imageRes = R.drawable.img_story_ch1_cover_1798728442217,
                        mood = StoryMood.SILENCE,
                        accentDimension = CharacterDimension.TIERRA,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(text = "Hubo un tiempo en que las siete dimensiones conocían la quietud.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c1_s1_p2",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "driade_silvestre",
                        secondaryCharacterId = "explorador_verde",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.TIERRA,
                        weightHeightDp = 200,
                        speeches = listOf(
                            StorySpeech(speakerId = "explorador_verde", text = "Tres casas vacías. Las velas seguían calientes."),
                            StorySpeech(speakerId = "driade_silvestre", text = "¿Y las huellas?", alignEnd = true),
                            StorySpeech(speakerId = "explorador_verde", text = "Ninguna. Ni siquiera hacia adentro.", style = SpeechStyle.WHISPER)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c1_s2",
                index = 1,
                label = "II · LA PIEZA",
                location = "Altar Central · Terrícolas",
                mood = StoryMood.DREAD,
                layout = SceneLayoutType.FULL_BLEED_SPLASH,
                triggerSound = StorySfxCue.HEARTBEAT_LOW,
                panels = listOf(
                    StoryPanel(
                        id = "c1_s2_p1",
                        focus = PanelFocus.BLACK_CARD_ART,
                        imageRes = R.drawable.img_story_black_card_1798728445174,
                        imageCropZoom = 1.24f,
                        mood = StoryMood.DREAD,
                        accentDimension = CharacterDimension.TIERRA,
                        weightHeightDp = 360,
                        sfxLabel = "…TAC.",
                        speeches = listOf(
                            StorySpeech(text = "Hasta que apareció algo que ni siquiera debía existir.", style = SpeechStyle.NARRATOR),
                            StorySpeech(speakerId = "explorador_verde", text = "No tiene color. No tiene número.", style = SpeechStyle.WHISPER),
                            StorySpeech(text = "NO DEBISTE DESPERTARLO.", style = SpeechStyle.EMPHASIS)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c1_s3",
                index = 2,
                label = "III · LA GRIETA",
                location = "Altar Central",
                mood = StoryMood.TENSION,
                layout = SceneLayoutType.ASYMMETRIC_TRIO,
                triggerSound = StorySfxCue.CRACK_SEAL,
                panels = listOf(
                    StoryPanel(
                        id = "c1_s3_p1",
                        focus = PanelFocus.EYES_CLOSEUP,
                        characterId = "driade_silvestre",
                        mood = StoryMood.TENSION,
                        accentDimension = CharacterDimension.TIERRA,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(speakerId = "driade_silvestre", text = "…¿Quién abrió la puerta?", style = SpeechStyle.WHISPER)
                        )
                    ),
                    StoryPanel(
                        id = "c1_s3_p2",
                        focus = PanelFocus.CRACKING_SEAL,
                        characterId = "golem_runico",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 120,
                        sfxLabel = "CRACK",
                        speeches = listOf(
                            StorySpeech(text = "Dos vetas del coloso se apagaron a la vez.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c1_s3_p3",
                        focus = PanelFocus.HAND_SEAL,
                        characterId = "driade_silvestre",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 120,
                        speeches = listOf(
                            StorySpeech(text = "La tinta le quemó la palma. Pronunció su nombre.", style = SpeechStyle.DOCUMENT)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c1_s4",
                index = 3,
                label = "IV · EL HIERRO",
                location = "Fragua Subterránea",
                mood = StoryMood.MYSTERY,
                layout = SceneLayoutType.VERTICAL_SEQUENCE,
                triggerSound = StorySfxCue.IMPACT_HEAVY,
                panels = listOf(
                    StoryPanel(
                        id = "c1_s4_p1",
                        focus = PanelFocus.WEAPON_DETAIL,
                        characterId = "herrero_forja",
                        mood = StoryMood.TENSION,
                        accentDimension = CharacterDimension.TIERRA,
                        weightHeightDp = 185,
                        speeches = listOf(
                            StorySpeech(speakerId = "herrero_forja", text = "Si vienes a pedir una espada nueva, te equivocas de hora."),
                            StorySpeech(speakerId = "explorador_verde", text = "Mira el borde. Solo dime si es tuyo.", alignEnd = true)
                        )
                    ),
                    StoryPanel(
                        id = "c1_s4_p2",
                        focus = PanelFocus.CHARACTER_BUST,
                        characterId = "herrero_forja",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 175,
                        speeches = listOf(
                            StorySpeech(text = "El martillo dejó de moverse. El taller quedó mudo.", style = SpeechStyle.NARRATOR),
                            StorySpeech(speakerId = "herrero_forja", text = "…Es mi marca.", style = SpeechStyle.WHISPER),
                            StorySpeech(speakerId = "herrero_forja", text = "Pero yo nunca fundí esto.", style = SpeechStyle.EMPHASIS)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c1_s5",
                index = 4,
                label = "V · PRESENCIA",
                location = "Umbral del Crepúsculo",
                mood = StoryMood.SILENCE,
                layout = SceneLayoutType.SILENT_PACING,
                triggerSound = StorySfxCue.PAGE_TURN,
                panels = listOf(
                    StoryPanel(
                        id = "c1_s5_p1",
                        focus = PanelFocus.SHADOW_SILHOUETTE,
                        characterId = "farol_animas",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.ESPECTRALES,
                        weightHeightDp = 200,
                        speeches = listOf(
                            StorySpeech(text = "Lejos del valle, una llama que llevaba siglos inmóvil… parpadeó.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c1_s5_p2",
                        focus = PanelFocus.SILENT_FRAME,
                        mood = StoryMood.SILENCE,
                        weightHeightDp = 110,
                        speeches = listOf(
                            StorySpeech(text = "Dentro del cristal había una mano desconocida tocando el vidrio desde el otro lado.", style = SpeechStyle.THOUGHT)
                        )
                    )
                )
            )
        )
    )

    private fun buildChapterTwo(): StoryChapterContent = StoryChapterContent(
        summary = SUMMARIES.first { it.id == "ch_02" },
        openingQuote = "«El fuego del Inframundo no quema la carne primero. Borra los nombres.»",
        endingHook = "El pergamino perdido no tenía nada escrito… hasta que alguien en la superficie recordó.",
        nextChapterId = "ch_03",
        unlocksContinuityIds = listOf("cont_ch2_letter", "cont_ch2_chains"),
        scenes = listOf(
            StoryScene(
                id = "c2_s1",
                index = 0,
                label = "I · EL PUENTE",
                location = "Puente de Cadenas · Inframundo",
                mood = StoryMood.DREAD,
                layout = SceneLayoutType.PANORAMIC_ESTABLISH,
                triggerSound = StorySfxCue.CHAIN_RATTLE,
                panels = listOf(
                    StoryPanel(
                        id = "c2_s1_p1",
                        focus = PanelFocus.LANDSCAPE_RUINS,
                        imageRes = R.drawable.img_story_ch2_cover_1798728442777,
                        mood = StoryMood.DREAD,
                        accentDimension = CharacterDimension.INFRAMUNDO,
                        weightHeightDp = 230,
                        speeches = listOf(
                            StorySpeech(text = "En el Inframundo, la ceniza cae hacia arriba cuando se rompe un juramento.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c2_s1_p2",
                        focus = PanelFocus.CHARACTER_BUST,
                        characterId = "caballero_carmesi",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.INFRAMUNDO,
                        weightHeightDp = 190,
                        speeches = listOf(
                            StorySpeech(text = "«Hermano. No bajes al tercer anillo. Ya no estoy solo.»", style = SpeechStyle.DOCUMENT),
                            StorySpeech(speakerId = "caballero_carmesi", text = "Murió hace doce inviernos.", style = SpeechStyle.WHISPER)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c2_s2",
                index = 1,
                label = "II · EL TESTIGO",
                location = "Sendero Calcinado",
                mood = StoryMood.MYSTERY,
                layout = SceneLayoutType.VERTICAL_SEQUENCE,
                triggerSound = StorySfxCue.WIND_ASH,
                panels = listOf(
                    StoryPanel(
                        id = "c2_s2_p1",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "espantapajaros_hueco",
                        secondaryCharacterId = "medico_peste",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.INFRAMUNDO,
                        weightHeightDp = 195,
                        speeches = listOf(
                            StorySpeech(speakerId = "espantapajaros_hueco", text = "Trece pasos. Siempre trece."),
                            StorySpeech(speakerId = "medico_peste", text = "Deja de contar muertos y mira este frasco.", alignEnd = true),
                            StorySpeech(speakerId = "medico_peste", text = "La tinta reacciona al miedo… como si tuviera pulso.", style = SpeechStyle.WHISPER, alignEnd = true)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c2_s3",
                index = 2,
                label = "III · CHOQUE",
                location = "Puente de Cadenas",
                mood = StoryMood.COMBAT,
                layout = SceneLayoutType.DUAL_CLASH,
                triggerSound = StorySfxCue.IMPACT_HEAVY,
                panels = listOf(
                    StoryPanel(
                        id = "c2_s3_p1",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "caballero_carmesi",
                        secondaryCharacterId = "sombra_nocturna",
                        mood = StoryMood.COMBAT,
                        stageTag = "FASE I · LECTURA",
                        weightHeightDp = 195,
                        speeches = listOf(
                            StorySpeech(speakerId = "sombra_nocturna", text = "Bonita armadura. Pesada para correr."),
                            StorySpeech(speakerId = "caballero_carmesi", text = "No corro.", alignEnd = true)
                        )
                    ),
                    StoryPanel(
                        id = "c2_s3_p2",
                        focus = PanelFocus.COMBAT_IMPACT,
                        characterId = "caballero_carmesi",
                        secondaryCharacterId = "sombra_nocturna",
                        mood = StoryMood.COMBAT,
                        stageTag = "FASE II · TAJO DE JURAMENTO",
                        sfxLabel = "KRAANG",
                        weightHeightDp = 215,
                        speeches = listOf(
                            StorySpeech(text = "El fuego oscuro cruzó la piedra. Vex no sangró: se deshizo en humo frío.", style = SpeechStyle.NARRATOR),
                            StorySpeech(speakerId = "sombra_nocturna", text = "Tranquilo. Solo vine a comprobar si tú también recibiste la llave.", style = SpeechStyle.WHISPER)
                        )
                    ),
                    StoryPanel(
                        id = "c2_s3_p3",
                        focus = PanelFocus.EYES_CLOSEUP,
                        characterId = "caballero_carmesi",
                        mood = StoryMood.TENSION,
                        stageTag = "FASE III · INTERRUPCIÓN",
                        weightHeightDp = 145,
                        speeches = listOf(
                            StorySpeech(text = "Una esquirla negra le atravesó el hombro. No salió sangre. Solo ceniza helada.", style = SpeechStyle.NARRATOR)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c2_s4",
                index = 3,
                label = "IV · LAS CADENAS",
                location = "Celdas de Bruma",
                mood = StoryMood.DREAD,
                layout = SceneLayoutType.ASYMMETRIC_TRIO,
                triggerSound = StorySfxCue.CHAIN_RATTLE,
                panels = listOf(
                    StoryPanel(
                        id = "c2_s4_p1",
                        focus = PanelFocus.CHAINS_DETAIL,
                        characterId = "espectro_roto",
                        mood = StoryMood.DREAD,
                        accentDimension = CharacterDimension.ESPECTRALES,
                        weightHeightDp = 225,
                        speeches = listOf(
                            StorySpeech(speakerId = "espectro_roto", text = "Todos creen que yo las rompí."),
                            StorySpeech(speakerId = "espectro_roto", text = "Me las cortaron desde afuera.", style = SpeechStyle.WHISPER)
                        )
                    ),
                    StoryPanel(
                        id = "c2_s4_p2",
                        focus = PanelFocus.SILENT_FRAME,
                        mood = StoryMood.SILENCE,
                        weightHeightDp = 105,
                        speeches = listOf(
                            StorySpeech(text = "Dos eslabones de su corona seguían fundidos.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c2_s4_p3",
                        focus = PanelFocus.CHARACTER_BUST,
                        characterId = "soberano_osario",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 135,
                        speeches = listOf(
                            StorySpeech(speakerId = "soberano_osario", text = "Que busquen el pergamino en blanco. Nadie sale del Osario.", style = SpeechStyle.EMPHASIS)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c2_s5",
                index = 4,
                label = "V · CENIZA",
                location = "Salón del Osario",
                mood = StoryMood.AFTERMATH,
                layout = SceneLayoutType.SILENT_PACING,
                triggerSound = StorySfxCue.HEARTBEAT_LOW,
                panels = listOf(
                    StoryPanel(
                        id = "c2_s5_p1",
                        focus = PanelFocus.BLACK_CARD_ART,
                        imageRes = R.drawable.img_story_black_card_1798728445174,
                        imageCropZoom = 1.24f,
                        mood = StoryMood.SILENCE,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(text = "Sobre el trono vacío, una marca de herrero apareció grabada en el hueso.", style = SpeechStyle.NARRATOR)
                        )
                    )
                )
            )
        )
    )

    private fun buildChapterThree(): StoryChapterContent = StoryChapterCatalogExtra.buildChapterThree()
    private fun buildChapterFour(): StoryChapterContent = StoryChapterCatalogExtra.buildChapterFour()
}
