package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ArcanaCharacters
import com.example.arcana.data.CharacterDimension
import com.example.ui.theme.*

private data class ComicPanel(
    val panelNumber: String,
    val title: String,
    val narration: String,
    val speakerId: String,
    val dialogue: String,
    val secondaryCharacterId: String? = null,
    val secondaryQuote: String? = null,
    val backdropTop: Color,
    val backdropBottom: Color,
    val accent: Color,
    val gameplayTip: String
)

private data class ComicChapter(
    val index: Int,
    val badge: String,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val panels: List<ComicPanel>
)

private val ARCANA_COMIC_CHAPTERS: List<ComicChapter> = listOf(
    ComicChapter(
        index = 0,
        badge = "CAP. I",
        title = "Los Terrícolas y la Carta Cero",
        subtitle = "Donde nació la primera mesa de basalto",
        accent = CharacterDimension.TIERRA.accent,
        panels = listOf(
            ComicPanel(
                panelNumber = "VIÑETA 1",
                title = "El impacto en el valle antiguo",
                narration = "Antes de las siete grietas, el mundo de Los Terrícolas dormía en calma. Una noche cayó del cielo un naipe de basalto dorado que aún latía.",
                speakerId = "driade_silvestre",
                dialogue = "«¡Mis raíces sostienen su pulso! Si el orden se rompe, los colores escaparán del tablero.»",
                secondaryCharacterId = "explorador_verde",
                secondaryQuote = "«Veo seis grietas más abriéndose más allá del horizonte.»",
                backdropTop = Color(0xFF0C2E1B),
                backdropBottom = Color(0xFF080E0B),
                accent = Color(0xFF38D476),
                gameplayTip = "El núcleo de ARCANA premia los combos limpios: encadena cartas del mismo número para ahorrar turnos."
            ),
            ComicPanel(
                panelNumber = "VIÑETA 2",
                title = "La fragua del reverso eterno",
                narration = "Thrain fundió hierro volcánico con luz estelar para grabar el emblema simétrico de doce puntas en el dorso de cada carta, y levantó a Baston como mesa viviente.",
                speakerId = "herrero_forja",
                dialogue = "«Ningún ojo leerá el valor desde atrás. Y nadie ganará jamás con un +2 negro de cambio de color como última carta.»",
                secondaryCharacterId = "golem_runico",
                secondaryQuote = "«Sellado en piedra.»",
                backdropTop = Color(0xFF422106),
                backdropBottom = Color(0xFF120804),
                accent = Color(0xFFF5B72B),
                gameplayTip = "Regla oficial: el reverso es idéntico en ambos sentidos y no puedes ganar rematando con +2 negro de color."
            )
        )
    ),
    ComicChapter(
        index = 1,
        badge = "CAP. II",
        title = "La Fractura Cromática",
        subtitle = "Celestiales, Inframundo y el Primer Sello",
        accent = Color(0xFFFF5468),
        panels = listOf(
            ComicPanel(
                panelNumber = "VIÑETA 3",
                title = "El mapa de las constelaciones",
                narration = "Desde el Cénit Dorado, Valen y Morgana notaron que el turno no era una línea recta sino una rueda celeste capaz de invertirse con una sola runa.",
                speakerId = "hechicero_astral",
                dialogue = "«Cuando la mesa invierte su pulso con Reversa, mis estrellas giran en sentido opuesto.»",
                secondaryCharacterId = "bruja_violeta",
                secondaryQuote = "«Y mi espejo de Última Mentira solo dirá si la carta coincidió con lo prometido.»",
                backdropTop = Color(0xFF1A2552),
                backdropBottom = Color(0xFF12091E),
                accent = Color(0xFF60A5FA),
                gameplayTip = "Última Mentira respeta el secreto de la mano: solo confirma si la carta coincidió con el color pedido."
            ),
            ComicPanel(
                panelNumber = "VIÑETA 4",
                title = "El pacto del Osario",
                narration = "En el Inframundo, Malakor redactó las penas de sangre y cadenas mientras Roderic y Astrid juraban contener la brecha con el Domo Impenetrable.",
                speakerId = "soberano_osario",
                dialogue = "«Si dos almas caen bajo el Vínculo de Sangre, el peso de cada robo será compartido.»",
                secondaryCharacterId = "caballero_carmesi",
                secondaryQuote = "«Entonces templaré mi escudo antes de que gire el tambor.»",
                backdropTop = Color(0xFF4F0B1A),
                backdropBottom = Color(0xFF100408),
                accent = Color(0xFFFF5468),
                gameplayTip = "Vínculo de Sangre enlaza a dos jugadores y Domo Impenetrable frena castigos de robo directo."
            ),
            ComicPanel(
                panelNumber = "VIÑETA 5",
                title = "Las Cadenas Perpetuas",
                narration = "Mirel selló las puertas del abismo atándose a sí misma, mientras Corvus encendía su linterna verde para marcar los efectos activos en cada asiento.",
                speakerId = "espectro_roto",
                dialogue = "«Mira bajo tu retrato: mientras queden eslabones en mi contador, tu condena sigue viva.»",
                secondaryCharacterId = "medico_peste",
                secondaryQuote = "«La Epidemia tampoco perdona a quien ignora los iconos.»",
                backdropTop = Color(0xFF13243B),
                backdropBottom = Color(0xFF0A0914),
                accent = Color(0xFF8BB8FF),
                gameplayTip = "Ahora tu propio cuadro de jugador muestra tu personaje, letra J, cartas y efectos activos debajo."
            )
        )
    ),
    ComicChapter(
        index = 2,
        badge = "CAP. III",
        title = "Ecos, Hielo y el Eclipse",
        subtitle = "Cuando el Color Prohibido cayó sobre la mesa",
        accent = Color(0xFFF6D46B),
        panels = listOf(
            ComicPanel(
                panelNumber = "VIÑETA 6",
                title = "La invocación de Senú",
                narration = "Entre la niebla Espectral, Sable y Hana guiaron al espíritu que retira las cartas de un jugador para traer otras nuevas a la vista de todos.",
                speakerId = "farol_animas",
                dialogue = "«Nada desaparece en secreto: cada carta parte y regresa envuelta en energía.»",
                secondaryCharacterId = "kitsune_carmesi",
                secondaryQuote = "«Y un buen Regalo Envenenado puede voltear toda la partida.»",
                backdropTop = Color(0xFF0E2B44),
                backdropBottom = Color(0xFF090814),
                accent = Color(0xFF7AD7FF),
                gameplayTip = "Los efectos de habilidades se muestran paso a paso tanto cuando juegas tú como cuando actúan los bots."
            ),
            ComicPanel(
                panelNumber = "VIÑETA 7",
                title = "La ley del eclipse",
                narration = "Cuando el sol dorado y la sombra galáctica se cruzaron, Soren grabó la norma suprema del Color Prohibido bajo la mirada de Freya y Kaelor.",
                speakerId = "oraculo_eclipse",
                dialogue = "«Quien invoca el veto puede aún jugar ese color... pero al hacerlo, rompe la regla al instante para toda la mesa.»",
                secondaryCharacterId = "maga_glacial",
                secondaryQuote = "«Igual de implacable que mi escarcha Bajo Cero.»",
                backdropTop = Color(0xFF281945),
                backdropBottom = Color(0xFF0A0812),
                accent = Color(0xFFF5D76E),
                gameplayTip = "Color Prohibido permite al lanzador jugar ese color y así romper su propia prohibición para todos."
            )
        )
    ),
    ComicChapter(
        index = 3,
        badge = "CAP. IV",
        title = "El Archivo Eterno",
        subtitle = "Una sola regla para En Casa y Online",
        accent = Color(0xFF00E5C4),
        panels = listOf(
            ComicPanel(
                panelNumber = "VIÑETA 8",
                title = "La señal desde las estrellas",
                narration = "Nova trajo desde la deriva azul el eco de miles de salas distantes. AX-4 y Aurelia unificaron la memoria del juego en un solo archivo vivo.",
                speakerId = "corsario_orbital",
                dialogue = "«El mazo central ya nunca pierde la cuenta, ni en la mesa local ni en los duelos Online.»",
                secondaryCharacterId = "nucleo_sintetico",
                secondaryQuote = "«Paridad confirmada: mismas reglas, mismas cartas, mismas animaciones.»",
                backdropTop = Color(0xFF0B2E3F),
                backdropBottom = Color(0xFF060B12),
                accent = Color(0xFF2BF2E6),
                gameplayTip = "Todo lo que ves en En Casa —reverso, cuadro propio, reglas y calidad gráfica— se comparte con Online."
            ),
            ComicPanel(
                panelNumber = "VIÑETA 9",
                title = "El pulso perfecto",
                narration = "Zed-7, K-09 y Nyx-12 optimizaron las runas en caché para que cualquier teléfono disfrute desde Baja hasta Ultra sin perder fluidez.",
                speakerId = "centinela_neon",
                dialogue = "«Cuando un jugador baja a dos cartas o menos, su contador arde en carmesí.»",
                secondaryCharacterId = "ciborg_cromado",
                secondaryQuote = "«Ajusta tu calidad gráfica cuando quieras y prepárate para la siguiente mano.»",
                backdropTop = Color(0xFF083430),
                backdropBottom = Color(0xFF06090F),
                accent = Color(0xFF00E5C4),
                gameplayTip = "La barra de Calidad Gráfica en Ritmo escala partículas, brillos y sombras sin sacrificar velocidad."
            )
        )
    )
)

/**
 * Lector interactivo de la historieta oficial de ARCANA (integrado en Configuración).
 * Muestra viñetas ilustradas con los personajes reales del Códice, globos de diálogo,
 * narración y notas conectadas a reglas reales del juego.
 */
@Composable
fun ArcanaLoreComicTab(
    modifier: Modifier = Modifier
) {
    var selectedChapterIndex by remember { mutableIntStateOf(0) }
    val chapter = ARCANA_COMIC_CHAPTERS[selectedChapterIndex]

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.2.dp, AntiqueGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(AntiqueGold.copy(alpha = 0.18f))
                            .border(1.dp, AntiqueGoldBright.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = null,
                            tint = AntiqueGoldBright,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "HISTORIETA DE ARCANA",
                            color = AntiqueGoldBright,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = "Las crónicas ilustradas de las 7 dimensiones y cómo nacieron las reglas de la mesa.",
                            color = MutedAsh,
                            fontSize = 11.5.sp,
                            lineHeight = 15.5.sp
                        )
                    }
                }
            }
        }

        // Chapter Selector Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ARCANA_COMIC_CHAPTERS.forEach { ch ->
                    val isSelected = ch.index == selectedChapterIndex
                    Surface(
                        color = if (isSelected) ch.accent.copy(alpha = 0.24f) else ObsidianSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            if (isSelected) 1.6.dp else 1.dp,
                            if (isSelected) ch.accent else ObsidianCardBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedChapterIndex = ch.index }
                            .testTag("comic_chapter_${ch.index}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = ch.badge,
                                color = if (isSelected) ch.accent else AntiqueGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            Text(
                                text = ch.title.substringBefore(" y ").take(16),
                                color = if (isSelected) ParchmentText else MutedAsh,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Chapter Title Banner + Panels
        item {
            AnimatedContent(
                targetState = chapter,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "comic_chapter_swap"
            ) { activeChapter ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${activeChapter.badge} · ${activeChapter.title.uppercase()}",
                            color = activeChapter.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = activeChapter.subtitle,
                            color = ParchmentText.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic
                        )
                    }

                    activeChapter.panels.forEach { panel ->
                        ComicVignetteCard(panel = panel)
                    }
                }
            }
        }

        // Chapter Navigation Footer
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        selectedChapterIndex = (selectedChapterIndex - 1 + ARCANA_COMIC_CHAPTERS.size) % ARCANA_COMIC_CHAPTERS.size
                    },
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("comic_prev_chapter")
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = AntiqueGoldBright)
                    Spacer(Modifier.width(4.dp))
                    Text("Anterior", color = AntiqueGoldBright, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = {
                        selectedChapterIndex = (selectedChapterIndex + 1) % ARCANA_COMIC_CHAPTERS.size
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AntiqueGold,
                        contentColor = ObsidianNight
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("comic_next_chapter")
                ) {
                    Text("Siguiente", fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun ComicVignetteCard(panel: ComicPanel) {
    val primaryChar = remember(panel.speakerId) { ArcanaCharacters.resolve(panel.speakerId, 0) }
    val secondaryChar = remember(panel.secondaryCharacterId) {
        panel.secondaryCharacterId?.let { ArcanaCharacters.resolve(it, 1) }
    }

    // Thick comic ink frame
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A0610),
        border = BorderStroke(2.2.dp, panel.accent.copy(alpha = 0.85f)),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Narration header ribbon (classic comic yellow/parchment caption bar adapted to dark fantasy)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF23180A), Color(0xFF33230E), Color(0xFF23180A))
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = panel.panelNumber,
                            color = AntiqueGoldBright,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.1.sp
                        )
                        Text(
                            text = panel.title,
                            color = ParchmentText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = panel.narration,
                        color = Color(0xFFF6E7C8),
                        fontSize = 12.sp,
                        lineHeight = 16.5.sp
                    )
                }
            }

            // Illustrated Scene Box with dual characters + atmospheric lines
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .background(
                        Brush.verticalGradient(listOf(panel.backdropTop, panel.backdropBottom))
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Comic speed-lines & subtle arcane circle in background
                    val center = Offset(w * 0.5f, h * 0.48f)
                    drawCircle(
                        color = panel.accent.copy(alpha = 0.14f),
                        radius = h * 0.55f,
                        center = center
                    )
                    drawCircle(
                        color = panel.accent.copy(alpha = 0.30f),
                        radius = h * 0.44f,
                        center = center,
                        style = Stroke(width = 1.6f)
                    )
                    for (i in 0 until 12) {
                        val angle = i * (Math.PI / 6.0)
                        val r0 = h * 0.46f
                        val r1 = maxOf(w, h) * 0.68f
                        drawLine(
                            color = panel.accent.copy(alpha = 0.12f),
                            start = Offset(
                                center.x + kotlin.math.cos(angle).toFloat() * r0,
                                center.y + kotlin.math.sin(angle).toFloat() * r0
                            ),
                            end = Offset(
                                center.x + kotlin.math.cos(angle).toFloat() * r1,
                                center.y + kotlin.math.sin(angle).toFloat() * r1
                            ),
                            strokeWidth = 1.4f
                        )
                    }

                    // Primary speaker portrait on left
                    drawArcanaCharacter(
                        character = primaryChar,
                        cx = if (secondaryChar != null) w * 0.27f else w * 0.5f,
                        baseY = h * 0.96f,
                        charH = h * 0.80f,
                        idlePhase = 0.18f
                    )

                    // Secondary character portrait on right
                    if (secondaryChar != null) {
                        drawArcanaCharacter(
                            character = secondaryChar,
                            cx = w * 0.74f,
                            baseY = h * 0.96f,
                            charH = h * 0.74f,
                            idlePhase = 0.58f,
                            faceDirection = -1f
                        )
                    }
                }

                // Subtle speaker badges pinned at bottom corners
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color(0xCC0D0814),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, primaryChar.dimension.accent.copy(alpha = 0.75f))
                    ) {
                        Text(
                            text = "${primaryChar.defaultName} · ${primaryChar.dimension.label}",
                            color = primaryChar.dimension.accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (secondaryChar != null) {
                        Surface(
                            color = Color(0xCC0D0814),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, secondaryChar.dimension.accent.copy(alpha = 0.75f))
                        ) {
                            Text(
                                text = "${secondaryChar.defaultName} · ${secondaryChar.dimension.label}",
                                color = secondaryChar.dimension.accent,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Speech Bubbles Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF130D1C))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = Color(0xFFF6EFE0),
                    shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp),
                    border = BorderStroke(1.2.dp, primaryChar.dimension.accent),
                    modifier = Modifier.fillMaxWidth(0.94f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                        Text(
                            text = primaryChar.defaultName.uppercase(),
                            color = Color(0xFF3E2610),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = panel.dialogue,
                            color = Color(0xFF19110A),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp
                        )
                    }
                }

                if (secondaryChar != null && !panel.secondaryQuote.isNullOrBlank()) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Surface(
                            color = Color(0xFFE7EFFA),
                            shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp),
                            border = BorderStroke(1.2.dp, secondaryChar.dimension.accent),
                            modifier = Modifier.fillMaxWidth(0.90f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                                Text(
                                    text = secondaryChar.defaultName.uppercase(),
                                    color = Color(0xFF122B4A),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = panel.secondaryQuote,
                                    color = Color(0xFF0E1B2E),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 15.5.sp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Connected rule note
                Surface(
                    color = panel.accent.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(0.8.dp, panel.accent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "✦ Regla viva: ${panel.gameplayTip}",
                        color = panel.accent.copy(alpha = 0.95f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 14.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
