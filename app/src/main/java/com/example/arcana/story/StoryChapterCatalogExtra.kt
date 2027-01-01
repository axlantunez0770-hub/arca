package com.example.arcana.story

import com.example.R
import com.example.arcana.data.CharacterDimension

/**
 * Capítulos 03 y 04 de Arco I (mantenidos en archivo separado para respetar modularidad <500 líneas).
 * Carga diferida invocada únicamente desde [StoryChapterCatalog.loadChapterContent].
 */
internal object StoryChapterCatalogExtra {

    fun buildChapterThree(): StoryChapterContent = StoryChapterContent(
        summary = StoryChapterCatalog.SUMMARIES.first { it.id == "ch_03" },
        openingQuote = "«El cielo jamás miente. Por eso fue lo primero que alguien decidió reescribir.»",
        endingHook = "Los aros volvieron a girar… pero durante tres segundos, hubo ocho.",
        nextChapterId = "ch_04",
        unlocksContinuityIds = listOf("cont_ch3_eclipse", "cont_ch3_voice"),
        scenes = listOf(
            StoryScene(
                id = "c3_s1",
                index = 0,
                label = "I · EL ECLIPSE",
                location = "Observatorio Fracturado · Celestiales",
                mood = StoryMood.MYSTERY,
                layout = SceneLayoutType.PANORAMIC_ESTABLISH,
                triggerSound = StorySfxCue.WIND_ASH,
                panels = listOf(
                    StoryPanel(
                        id = "c3_s1_p1",
                        focus = PanelFocus.LANDSCAPE_RUINS,
                        imageRes = R.drawable.img_story_ch3_cover_1798728443843,
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.CELESTIALES,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(text = "No era un eclipse anunciado. El sol se detuvo como un corazón en duda.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s1_p2",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "hechicero_astral",
                        secondaryCharacterId = "bruja_violeta",
                        mood = StoryMood.TENSION,
                        accentDimension = CharacterDimension.CELESTIALES,
                        weightHeightDp = 185,
                        speeches = listOf(
                            StorySpeech(speakerId = "hechicero_astral", text = "Falta una constelación."),
                            StorySpeech(speakerId = "bruja_violeta", text = "Peor. Alguien borró tu nombre del primer decreto… y dejó tu firma.", alignEnd = true)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c3_s2",
                index = 1,
                label = "II · LA VOZ",
                location = "Órbita Baja · Galácticos",
                mood = StoryMood.DREAD,
                layout = SceneLayoutType.VERTICAL_SEQUENCE,
                triggerSound = StorySfxCue.SIGNAL_GLITCH,
                panels = listOf(
                    StoryPanel(
                        id = "c3_s2_p1",
                        focus = PanelFocus.SIGNAL_SCREEN,
                        characterId = "corsario_orbital",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.GALACTICOS,
                        weightHeightDp = 180,
                        speeches = listOf(
                            StorySpeech(text = "REGISTRO INTERCEPTADO · ORIGEN: DESCONOCIDO · +06:00 H", style = SpeechStyle.DOCUMENT),
                            StorySpeech(speakerId = "corsario_orbital", text = "«Si escuchas esto, ya es tarde para volver a la nave.»", style = SpeechStyle.WHISPER),
                            StorySpeech(speakerId = "corsario_orbital", text = "…Esa soy yo.", style = SpeechStyle.EMPHASIS)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s2_p2",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "valquiria_obsidiana",
                        secondaryCharacterId = "oraculo_eclipse",
                        mood = StoryMood.TENSION,
                        weightHeightDp = 165,
                        speeches = listOf(
                            StorySpeech(speakerId = "valquiria_obsidiana", text = "¿Fue el Inframundo?"),
                            StorySpeech(speakerId = "oraculo_eclipse", text = "No. La puerta no se fuerza desde abajo.", style = SpeechStyle.WHISPER, alignEnd = true)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c3_s3",
                index = 2,
                label = "III · HIELO Y BRASA",
                location = "Cresta del Observatorio",
                mood = StoryMood.COMBAT,
                layout = SceneLayoutType.DUAL_CLASH,
                triggerSound = StorySfxCue.ULTIMATE_SWELL,
                panels = listOf(
                    StoryPanel(
                        id = "c3_s3_p1",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "maga_glacial",
                        secondaryCharacterId = "quimera_solar",
                        mood = StoryMood.COMBAT,
                        stageTag = "FASE I · IMPULSO",
                        weightHeightDp = 190,
                        speeches = listOf(
                            StorySpeech(speakerId = "quimera_solar", text = "¡Te dije que te alejaras del norte!"),
                            StorySpeech(speakerId = "maga_glacial", text = "Y yo te dije que el fuego no calienta lo que ya murió.", alignEnd = true)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s3_p2",
                        focus = PanelFocus.COMBAT_IMPACT,
                        characterId = "maga_glacial",
                        secondaryCharacterId = "quimera_solar",
                        mood = StoryMood.COMBAT,
                        stageTag = "FASE II · LANZA DE CERO PURO",
                        sfxLabel = "KSSSHH",
                        weightHeightDp = 215,
                        speeches = listOf(
                            StorySpeech(text = "La escarcha selló la mitad del suelo. Kaelor rugió: sus cuernos partieron la lanza antes de congelarse.", style = SpeechStyle.NARRATOR),
                            StorySpeech(speakerId = "quimera_solar", text = "…¿Tienes una placa metálica en la bota?", style = SpeechStyle.WHISPER)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s3_p3",
                        focus = PanelFocus.SILENT_FRAME,
                        mood = StoryMood.SILENCE,
                        stageTag = "FASE III · RUPTURA",
                        weightHeightDp = 110,
                        speeches = listOf(
                            StorySpeech(text = "Ambos se detuvieron al mismo tiempo. El cielo acababa de agrietarse sin ruido.", style = SpeechStyle.NARRATOR)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c3_s4",
                index = 3,
                label = "IV · EL ASTROLABIO",
                location = "Cúpula del Cénit",
                mood = StoryMood.REVELATION,
                layout = SceneLayoutType.ASYMMETRIC_TRIO,
                triggerSound = StorySfxCue.CRACK_SEAL,
                panels = listOf(
                    StoryPanel(
                        id = "c3_s4_p1",
                        focus = PanelFocus.CHARACTER_BUST,
                        characterId = "serafin_astrolabio",
                        mood = StoryMood.REVELATION,
                        accentDimension = CharacterDimension.CELESTIALES,
                        weightHeightDp = 220,
                        speeches = listOf(
                            StorySpeech(speakerId = "serafin_astrolabio", text = "Tres segundos de desincronía."),
                            StorySpeech(speakerId = "serafin_astrolabio", text = "Suficiente para que alguien entre.", style = SpeechStyle.WHISPER)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s4_p2",
                        focus = PanelFocus.CRACKING_SEAL,
                        mood = StoryMood.DREAD,
                        weightHeightDp = 105,
                        speeches = listOf(
                            StorySpeech(text = "Registro bloqueado: ANILLO 08 — INEXISTENTE.", style = SpeechStyle.DOCUMENT)
                        )
                    ),
                    StoryPanel(
                        id = "c3_s4_p3",
                        focus = PanelFocus.EYES_CLOSEUP,
                        characterId = "oraculo_eclipse",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 120,
                        speeches = listOf(
                            StorySpeech(speakerId = "oraculo_eclipse", text = "Vi una mano conocida tocando el sello.", style = SpeechStyle.THOUGHT)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c3_s5",
                index = 4,
                label = "V · TREGUA FRÍA",
                location = "Ruinas del Observatorio",
                mood = StoryMood.AFTERMATH,
                layout = SceneLayoutType.SILENT_PACING,
                triggerSound = StorySfxCue.PAGE_TURN,
                panels = listOf(
                    StoryPanel(
                        id = "c3_s5_p1",
                        focus = PanelFocus.ASH_FALL,
                        characterId = "maga_glacial",
                        secondaryCharacterId = "quimera_solar",
                        mood = StoryMood.AFTERMATH,
                        weightHeightDp = 180,
                        speeches = listOf(
                            StorySpeech(speakerId = "quimera_solar", text = "No hemos terminado."),
                            StorySpeech(speakerId = "maga_glacial", text = "No. Pero la placa que encontré… venía del subsuelo Cyber.", alignEnd = true)
                        )
                    )
                )
            )
        )
    )

    fun buildChapterFour(): StoryChapterContent = StoryChapterContent(
        summary = StoryChapterCatalog.SUMMARIES.first { it.id == "ch_04" },
        openingQuote = "«El archivo jamás olvida. Por eso alguien tuvo que arrancarle la séptima página.»",
        endingHook = "Fin del Arco I · Las siete dimensiones ya no están separadas. La pregunta ya no es quién vendrá… sino quién siempre estuvo aquí.",
        nextChapterId = null,
        unlocksContinuityIds = listOf("cont_ch4_archive", "cont_ch4_seal"),
        scenes = listOf(
            StoryScene(
                id = "c4_s1",
                index = 0,
                label = "I · LA CATEDRAL",
                location = "Catedral del Archivo · Cyber",
                mood = StoryMood.MYSTERY,
                layout = SceneLayoutType.PANORAMIC_ESTABLISH,
                triggerSound = StorySfxCue.SIGNAL_GLITCH,
                panels = listOf(
                    StoryPanel(
                        id = "c4_s1_p1",
                        focus = PanelFocus.LANDSCAPE_RUINS,
                        imageRes = R.drawable.img_story_ch4_cover_1798728445262,
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.CYBER,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(text = "Debajo de cada pantalla había piedra húmeda. Debajo de cada algoritmo, un ritual viejo.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c4_s1_p2",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "centinela_neon",
                        secondaryCharacterId = "ciborg_cromado",
                        mood = StoryMood.TENSION,
                        accentDimension = CharacterDimension.CYBER,
                        weightHeightDp = 185,
                        speeches = listOf(
                            StorySpeech(speakerId = "centinela_neon", text = "Doce por ciento de mi memoria fue reescrito."),
                            StorySpeech(speakerId = "ciborg_cromado", text = "¿Por quién?", alignEnd = true),
                            StorySpeech(speakerId = "centinela_neon", text = "Por nadie externo. La clave salió de esta sala.", style = SpeechStyle.WHISPER)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c4_s2",
                index = 1,
                label = "II · CONVERGENCIA",
                location = "Sala de Muestras",
                mood = StoryMood.MYSTERY,
                layout = SceneLayoutType.VERTICAL_SEQUENCE,
                triggerSound = StorySfxCue.WIND_ASH,
                panels = listOf(
                    StoryPanel(
                        id = "c4_s2_p1",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "xeno_lumina",
                        secondaryCharacterId = "hidra_coral",
                        mood = StoryMood.MYSTERY,
                        accentDimension = CharacterDimension.GALACTICOS,
                        weightHeightDp = 175,
                        speeches = listOf(
                            StorySpeech(speakerId = "xeno_lumina", text = "La piedra de los Terrícolas y las esporas mutantes cantan la misma nota."),
                            StorySpeech(speakerId = "hidra_coral", text = "Tres núcleos. Un solo crecimiento.", alignEnd = true)
                        )
                    ),
                    StoryPanel(
                        id = "c4_s2_p2",
                        focus = PanelFocus.DUAL_STANDOFF,
                        characterId = "kitsune_carmesi",
                        secondaryCharacterId = "cefalopodo_vacio",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 175,
                        speeches = listOf(
                            StorySpeech(speakerId = "kitsune_carmesi", text = "Tu tercer ojo sigue cerrado."),
                            StorySpeech(speakerId = "cefalopodo_vacio", text = "Si lo abro aquí… nos devolverá la mirada.", style = SpeechStyle.WHISPER, alignEnd = true)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c4_s3",
                index = 2,
                label = "III · EL PLANO",
                location = "Bóvedas Inferiores",
                mood = StoryMood.REVELATION,
                layout = SceneLayoutType.ASYMMETRIC_TRIO,
                triggerSound = StorySfxCue.CRACK_SEAL,
                panels = listOf(
                    StoryPanel(
                        id = "c4_s3_p1",
                        focus = PanelFocus.CHARACTER_BUST,
                        characterId = "aracno_pulso",
                        mood = StoryMood.REVELATION,
                        accentDimension = CharacterDimension.CYBER,
                        weightHeightDp = 215,
                        speeches = listOf(
                            StorySpeech(speakerId = "aracno_pulso", text = "Geometría completada."),
                            StorySpeech(speakerId = "aracno_pulso", text = "El sello del Osario… es el reverso de la baraja.", style = SpeechStyle.EMPHASIS)
                        )
                    ),
                    StoryPanel(
                        id = "c4_s3_p2",
                        focus = PanelFocus.SIGNAL_SCREEN,
                        characterId = "navegante_cristal",
                        mood = StoryMood.MYSTERY,
                        weightHeightDp = 110,
                        speeches = listOf(
                            StorySpeech(text = "Sus facetas proyectaron un cielo que no pertenecía a ninguna era.", style = SpeechStyle.NARRATOR)
                        )
                    ),
                    StoryPanel(
                        id = "c4_s3_p3",
                        focus = PanelFocus.EYES_CLOSEUP,
                        characterId = "ciborg_cromado",
                        mood = StoryMood.DREAD,
                        weightHeightDp = 115,
                        speeches = listOf(
                            StorySpeech(speakerId = "ciborg_cromado", text = "Valen… ¿qué construimos aquel año?", style = SpeechStyle.THOUGHT)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c4_s4",
                index = 3,
                label = "IV · CARPETA 07",
                location = "Núcleo Central",
                mood = StoryMood.REVELATION,
                layout = SceneLayoutType.FULL_BLEED_SPLASH,
                triggerSound = StorySfxCue.ULTIMATE_SWELL,
                panels = listOf(
                    StoryPanel(
                        id = "c4_s4_p1",
                        focus = PanelFocus.CRACKING_SEAL,
                        characterId = "nucleo_sintetico",
                        imageRes = R.drawable.img_story_ch4_cover_1798728445262,
                        mood = StoryMood.REVELATION,
                        accentDimension = CharacterDimension.CYBER,
                        weightHeightDp = 310,
                        speeches = listOf(
                            StorySpeech(text = "ENTRADA ORIGINAL · CORREGIDA 0 VECES", style = SpeechStyle.DOCUMENT),
                            StorySpeech(speakerId = "nucleo_sintetico", text = "«Antes de la Fractura no existían siete dimensiones.»"),
                            StorySpeech(speakerId = "nucleo_sintetico", text = "«Solo había una mesa. Y alguien rompió la primera carta para esconderla.»", style = SpeechStyle.EMPHASIS)
                        )
                    )
                )
            ),
            StoryScene(
                id = "c4_s5",
                index = 4,
                label = "V · SILENCIO",
                location = "???",
                mood = StoryMood.SILENCE,
                layout = SceneLayoutType.SILENT_PACING,
                triggerSound = StorySfxCue.HEARTBEAT_LOW,
                panels = listOf(
                    StoryPanel(
                        id = "c4_s5_p1",
                        focus = PanelFocus.BLACK_CARD_ART,
                        imageRes = R.drawable.img_story_black_card_1798728445174,
                        imageCropZoom = 1.24f,
                        mood = StoryMood.DREAD,
                        weightHeightDp = 240,
                        speeches = listOf(
                            StorySpeech(text = "Al otro lado de la fractura, el ojo se abrió por completo.", style = SpeechStyle.NARRATOR),
                            StorySpeech(text = "«Ahora me toca a mí jugar.»", style = SpeechStyle.WHISPER)
                        )
                    )
                )
            )
        )
    )
}
