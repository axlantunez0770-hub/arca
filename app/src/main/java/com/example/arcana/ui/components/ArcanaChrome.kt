package com.example.arcana.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.arcana.data.*
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ArcanaBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF281D18), Color(0xFF141010), Color(0xFF090708)),
                    radius = 1280f
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.28f)
            val r = minOf(size.width, size.height) * 0.50f
            // Warm torchlight stone chamber ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x28C48A3B), Color.Transparent),
                    center = center,
                    radius = r * 1.1f
                ),
                radius = r * 1.1f,
                center = center
            )
            drawCircle(
                color = AntiqueGold.copy(alpha = 0.065f),
                radius = r,
                center = center,
                style = Stroke(width = 1.4f)
            )
            drawCircle(
                color = AntiqueGoldDim.copy(alpha = 0.08f),
                radius = r * 0.78f,
                center = center,
                style = Stroke(width = 1f)
            )
        }
        content()
    }
}

@Composable
fun ArcanaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    muted: Boolean = false,
    onToggleMute: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = AntiqueGoldBright
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = AntiqueGoldBright,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedAsh,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }
        actions()
        if (onToggleMute != null) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("audio_toggle")
            ) {
                Icon(
                    imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.desc_audio_toggle),
                    tint = if (muted) MutedAsh else AntiqueGold
                )
            }
        }
    }
}

@Composable
fun DirectionArrowsIndicator(
    direction: TurnDirection,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "dir_arrows")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = if (direction == TurnDirection.CLOCKWISE) 360f else -360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "dir_angle"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xBB161120))
            .border(1.dp, AntiqueGold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            rotate(angle) {
                val r = size.minDimension * 0.40f
                drawCircle(
                    color = AntiqueGold.copy(alpha = 0.35f),
                    radius = r,
                    style = Stroke(width = 2f)
                )
                val arrowAngle = if (direction == TurnDirection.CLOCKWISE) 0.0 else PI
                val x = center.x + r * cos(arrowAngle).toFloat()
                val y = center.y + r * sin(arrowAngle).toFloat()
                val path = Path().apply {
                    moveTo(x, y - 4f)
                    lineTo(x + if (direction == TurnDirection.CLOCKWISE) 6f else -6f, y)
                    lineTo(x, y + 4f)
                    close()
                }
                drawPath(path, AntiqueGoldBright)
            }
        }
        Icon(
            imageVector = if (direction == TurnDirection.CLOCKWISE) Icons.AutoMirrored.Rounded.RotateRight else Icons.AutoMirrored.Rounded.RotateLeft,
            contentDescription = direction.label,
            tint = AntiqueGoldBright,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun ColorWheelSelector(
    onSelectColor: (CardColor) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp
) {
    // Regla visual permanente de ARCANA: siempre usar el selector circular de 4 colores.
    ColorSearchWheel(
        selectedColor = null,
        onSelectColor = onSelectColor,
        modifier = modifier,
        wheelSize = size
    )
}

/**
 * Notificación superior compacta de 3 segundos para habilidades instantáneas.
 * Identifica icono, activador y jugador afectado sin descripciones largas y sin quedarse fija.
 */
@Composable
fun InstantSkillNotificationBanner(
    notif: InstantSkillNotification,
    modifier: Modifier = Modifier
) {
    val theme = skillVisualTheme(notif.skillId)
    val accent = notif.colorParam?.let { cardColorAccent(it) } ?: theme.primary

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xF0170F22),
        border = androidx.compose.foundation.BorderStroke(1.3.dp, accent.copy(alpha = 0.92f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ArcanaSkillEmblem(
                skillId = notif.skillId,
                size = 26.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = notif.skillName.ifBlank { SkillLibrary.byId(notif.skillId)?.name ?: notif.skillId.name },
                    color = accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.3.sp,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TavernMiniAvatar(
                        relSeatIndex = notif.activatorRelSeatIndex,
                        size = 18.dp,
                        characterId = notif.activatorCharacterId
                    )
                    Text(
                        text = notif.activatorName.take(10),
                        color = ParchmentText,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    if (notif.targetRelSeatIndex != null && notif.targetName != null && notif.targetId != notif.activatorId) {
                        Text(
                            text = "→",
                            color = accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        TavernMiniAvatar(
                            relSeatIndex = notif.targetRelSeatIndex,
                            size = 18.dp,
                            characterId = notif.targetCharacterId
                        )
                        Text(
                            text = notif.targetName.take(10),
                            color = AntiqueGoldBright,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                    if (notif.colorParam != null) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(cardColorPair(notif.colorParam).first)
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Panel superior exclusivo de magia ARCANA:
 * - No muestra mensajes genéricos (cartas jugadas, turnos perdidos rutinarios, reciclajes).
 * - Separa y coordina limpiamente:
 *   (a) Notificaciones instantáneas de habilidades (múltiples simultáneas, auto-desaparición).
 *   (b) Efectos persistentes activos con ícono, jugadores involucrados y contador vivo de turnos.
 * - Utiliza FlowRow adaptable para evitar superposiciones en móvil, tablet y escritorio.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopMagicEffectsPanel(
    instantNotifications: List<InstantSkillNotification>,
    activeEffects: List<ActiveEffect>,
    players: List<Player>,
    anchorPlayerId: String? = null,
    onEffectClick: ((ActiveEffect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (instantNotifications.isEmpty() && activeEffects.isEmpty()) return
    val anchorIdx = remember(players, anchorPlayerId) {
        anchorPlayerId?.let { id -> players.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: 0
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (instantNotifications.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                instantNotifications.forEach { notif ->
                    InstantSkillNotificationBanner(
                        notif = notif,
                        modifier = Modifier.testTag("instant_skill_${notif.skillId.name.lowercase()}")
                    )
                }
            }
        }
        if (activeEffects.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                activeEffects.forEach { eff ->
                    ActiveEffectMagicChip(
                        eff = eff,
                        players = players,
                        anchorIdx = anchorIdx,
                        onEffectClick = onEffectClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveEffectMagicChip(
    eff: ActiveEffect,
    players: List<Player>,
    anchorIdx: Int,
    onEffectClick: ((ActiveEffect) -> Unit)?
) {
    val (skillId, tint) = when (eff.type) {
        ActiveEffectType.VINCULO_DE_SANGRE -> SkillId.VINCULO_DE_SANGRE to ArcaneCrimson
        ActiveEffectType.BAJO_CERO -> SkillId.BAJO_CERO to ArcaneFrost
        ActiveEffectType.COLOR_PROHIBIDO -> SkillId.COLOR_PROHIBIDO to cardColorAccent(eff.colorParam)
        ActiveEffectType.DALTONISMO_GLOBAL -> SkillId.DALTONISMO_GLOBAL to AntiqueGoldBright
        ActiveEffectType.MALDICION_DEL_MENDIGO -> SkillId.MALDICION_DEL_MENDIGO to ArcaneAmber
        ActiveEffectType.DOMO_IMPENETRABLE -> SkillId.DOMO_IMPENETRABLE to ArcaneShield
        ActiveEffectType.MALA_FORTUNA -> SkillId.MALA_FORTUNA to Color(0xFF9C5EC4)
        ActiveEffectType.CADENAS_PERPETUAS -> SkillId.CADENAS_PERPETUAS to Color(0xFFB5A996)
        ActiveEffectType.EPIDEMIA -> SkillId.EPIDEMIA to Color(0xFFC47A2B)
    }
    val urgent = eff.remainingTurns <= 2
    val modeBadge = if (eff.durationMode == DurationMode.SEQUENTIAL) "SEC." else "UNIT."
    val sourceIdx = players.indexOfFirst { it.id == eff.sourcePlayerId }
    val targetIdx = players.indexOfFirst { it.id == eff.targetPlayerId }
    val sourcePlayer = players.getOrNull(sourceIdx)
    val targetPlayer = players.getOrNull(targetIdx)
    val n = players.size.coerceAtLeast(1)
    val sourceRel = if (sourceIdx >= 0) (sourceIdx - anchorIdx + n) % n else 0
    val targetRel = if (targetIdx >= 0) (targetIdx - anchorIdx + n) % n else 0

    val chipBaseModifier = Modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(13.dp))
        .background(
            Brush.horizontalGradient(
                listOf(
                    tint.copy(alpha = if (urgent) 0.34f else 0.24f),
                    ObsidianElevated.copy(alpha = 0.94f)
                )
            )
        )
        .border(
            width = if (urgent) 1.7.dp else 1.2.dp,
            color = tint.copy(alpha = if (urgent) 1f else 0.85f),
            shape = RoundedCornerShape(13.dp)
        )
        .testTag("active_effect_${eff.type.name.lowercase()}")
    val chipModifier = if (onEffectClick != null) {
        chipBaseModifier.clickable { onEffectClick(eff) }.padding(horizontal = 7.dp, vertical = 4.dp)
    } else {
        chipBaseModifier.padding(horizontal = 7.dp, vertical = 4.dp)
    }

    Row(
        modifier = chipModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        ArcanaSkillEmblem(skillId = skillId, size = 24.dp)
        when {
            eff.type == ActiveEffectType.VINCULO_DE_SANGRE && sourcePlayer != null && targetPlayer != null -> {
                TavernMiniAvatar(relSeatIndex = sourceRel, size = 19.dp, characterId = sourcePlayer.characterId)
                Text(sourcePlayer.name.take(7), color = ParchmentText, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("→", color = ArcaneCrimson, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                TavernMiniAvatar(relSeatIndex = targetRel, size = 19.dp, characterId = targetPlayer.characterId)
                Text(targetPlayer.name.take(7), color = Color(0xFFFFD0D8), fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            eff.type == ActiveEffectType.COLOR_PROHIBIDO && eff.colorParam != null -> {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(cardColorPair(eff.colorParam).first)
                        .border(1.dp, Color.White, CircleShape)
                )
                Text(eff.colorParam.label, color = ParchmentText, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            eff.type == ActiveEffectType.DALTONISMO_GLOBAL -> {
                Canvas(modifier = Modifier.size(14.dp).clip(CircleShape).border(1.dp, AntiqueGoldBright, CircleShape)) {
                    drawImage(
                        image = ArcanaDaltonismoPattern.bitmap,
                        dstOffset = androidx.compose.ui.unit.IntOffset.Zero,
                        dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
                    )
                }
                Text("Daltonismo", color = AntiqueGoldBright, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            targetPlayer != null -> {
                TavernMiniAvatar(relSeatIndex = targetRel, size = 19.dp, characterId = targetPlayer.characterId)
                Text(targetPlayer.name.take(9), color = ParchmentText, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            sourcePlayer != null -> {
                TavernMiniAvatar(relSeatIndex = sourceRel, size = 19.dp, characterId = sourcePlayer.characterId)
                Text(sourcePlayer.name.take(9), color = ParchmentText, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            else -> {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            }
        }

        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(tint)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${eff.remainingTurns}T",
                color = ObsidianNight,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 9.sp
            )
            Text(
                text = modeBadge,
                color = ObsidianNight.copy(alpha = 0.85f),
                fontSize = 5.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 6.sp
            )
        }
    }
}

@Composable
fun EffectStatusChips(
    effects: List<ActiveEffect>,
    players: List<Player>,
    anchorPlayerId: String? = null,
    onEffectClick: ((ActiveEffect) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (effects.isEmpty()) return
    val anchorIdx = remember(players, anchorPlayerId) {
        anchorPlayerId?.let { id -> players.indexOfFirst { it.id == id } }?.takeIf { it >= 0 } ?: 0
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        effects.forEach { eff ->
            val (skillId, _, tint) = when (eff.type) {
                ActiveEffectType.VINCULO_DE_SANGRE -> Triple(SkillId.VINCULO_DE_SANGRE, "blood_bond", ArcaneCrimson)
                ActiveEffectType.BAJO_CERO -> Triple(SkillId.BAJO_CERO, "frost", ArcaneFrost)
                ActiveEffectType.COLOR_PROHIBIDO -> Triple(SkillId.COLOR_PROHIBIDO, "banned_color", cardColorAccent(eff.colorParam))
                ActiveEffectType.DALTONISMO_GLOBAL -> Triple(SkillId.DALTONISMO_GLOBAL, "prism", AntiqueGoldBright)
                ActiveEffectType.MALDICION_DEL_MENDIGO -> Triple(SkillId.MALDICION_DEL_MENDIGO, "beggar", ArcaneAmber)
                ActiveEffectType.DOMO_IMPENETRABLE -> Triple(SkillId.DOMO_IMPENETRABLE, "dome", ArcaneShield)
                ActiveEffectType.MALA_FORTUNA -> Triple(SkillId.MALA_FORTUNA, "jinx", Color(0xFF9C5EC4))
                ActiveEffectType.CADENAS_PERPETUAS -> Triple(SkillId.CADENAS_PERPETUAS, "chains", Color(0xFFB5A996))
                ActiveEffectType.EPIDEMIA -> Triple(SkillId.EPIDEMIA, "epidemic", Color(0xFFC47A2B))
            }
            val urgent = eff.remainingTurns <= 2
            val modeBadge = if (eff.durationMode == DurationMode.SEQUENTIAL) "SEC." else "UNIT."
            val sourceIdx = players.indexOfFirst { it.id == eff.sourcePlayerId }
            val targetIdx = players.indexOfFirst { it.id == eff.targetPlayerId }
            val sourcePlayer = players.getOrNull(sourceIdx)
            val targetPlayer = players.getOrNull(targetIdx)
            val n = players.size.coerceAtLeast(1)
            val sourceRel = if (sourceIdx >= 0) (sourceIdx - anchorIdx + n) % n else 0
            val targetRel = if (targetIdx >= 0) (targetIdx - anchorIdx + n) % n else 0

            val chipBaseModifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            tint.copy(alpha = if (urgent) 0.34f else 0.24f),
                            ObsidianElevated.copy(alpha = 0.94f)
                        )
                    )
                )
                .border(
                    width = if (urgent) 1.8.dp else 1.2.dp,
                    color = tint.copy(alpha = if (urgent) 1f else 0.85f),
                    shape = RoundedCornerShape(14.dp)
                )
            val chipModifier = if (onEffectClick != null) {
                chipBaseModifier.clickable { onEffectClick(eff) }.padding(horizontal = 7.dp, vertical = 5.dp)
            } else {
                chipBaseModifier.padding(horizontal = 7.dp, vertical = 5.dp)
            }

            Row(
                modifier = chipModifier,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Unified dark-fantasy skill emblem (matches library, manual, randomizer & table!)
                ArcanaSkillEmblem(
                    skillId = skillId,
                    size = 28.dp
                )

                when {
                    // Vínculo de Sangre: purely visual [icon] [activator avatar + name] → [target avatar + name]
                    eff.type == ActiveEffectType.VINCULO_DE_SANGRE && sourcePlayer != null && targetPlayer != null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            TavernMiniAvatar(relSeatIndex = sourceRel, size = 22.dp, characterId = sourcePlayer.characterId)
                            Text(
                                text = sourcePlayer.name.take(8),
                                color = ParchmentText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "→",
                            color = ArcaneCrimson,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            TavernMiniAvatar(relSeatIndex = targetRel, size = 22.dp, characterId = targetPlayer.characterId)
                            Text(
                                text = targetPlayer.name.take(8),
                                color = Color(0xFFFFD0D8),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }

                    // Color Prohibido: color swatch + label
                    eff.type == ActiveEffectType.COLOR_PROHIBIDO && eff.colorParam != null -> {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(cardColorPair(eff.colorParam).first)
                                .border(1.dp, Color.White, CircleShape)
                        )
                        Text(
                            text = eff.colorParam.label,
                            color = ParchmentText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    // Targeted single-player effect: avatar + name
                    targetPlayer != null -> {
                        TavernMiniAvatar(relSeatIndex = targetRel, size = 22.dp, characterId = targetPlayer.characterId)
                        Text(
                            text = targetPlayer.name.take(10),
                            color = ParchmentText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    // Global / caster-originated effect
                    sourcePlayer != null -> {
                        TavernMiniAvatar(relSeatIndex = sourceRel, size = 22.dp, characterId = sourcePlayer.characterId)
                        Text(
                            text = sourcePlayer.name.take(10),
                            color = ParchmentText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    else -> {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                    }
                }

                // Compact duration counter badge
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(tint)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${eff.remainingTurns}T",
                        color = ObsidianNight,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 9.5.sp
                    )
                    Text(
                        text = modeBadge,
                        color = ObsidianNight.copy(alpha = 0.85f),
                        fontSize = 6.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 6.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SkillDetailDialog(
    skill: SkillSlot,
    isFromSpecialDeckCard: Boolean = false,
    specialDeckIndex: Int? = null,
    onPreview: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val theme = skillVisualTheme(skill.skillId)
    val accent = if (skill.isReserved) MutedAsh else theme.primary

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(theme.secondary.copy(alpha = 0.55f), ObsidianNight, Color(0xFF060409)),
                        radius = 1100f
                    )
                )
        ) {
            // Atmospheric background animation matching THIS exact skill
            if (!skill.isReserved) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp)
                        .size(280.dp)
                ) {
                    SkillThematicAnimation(skillId = skill.skillId)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header with close button only (never activates!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            text = if (isFromSpecialDeckCard) {
                                "CARTA ESPECIAL #${specialDeckIndex ?: skill.slotNumber} · +2"
                            } else {
                                "BIBLIOTECA DE HABILIDADES · #${skill.slotNumber.toString().padStart(2, '0')}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = AntiqueGoldBright,
                            letterSpacing = 1.2.sp
                        )
                        Text(
                            text = theme.motifLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("skill_detail_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar detalle", tint = AntiqueGoldBright)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .align(Alignment.CenterHorizontally)
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Spacer(Modifier.height(12.dp))
                    // Central glowing 3D skill emblem (tap to pulse visual preview — never executes gameplay!)
                    var previewPulse by remember(skill.slotNumber) { mutableIntStateOf(0) }
                    LaunchedEffect(skill.slotNumber) { previewPulse = 1 }
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(CircleShape)
                            .clickable { previewPulse++ }
                            .testTag("skill_detail_emblem_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (skill.skillId != null) {
                            ArcanaSkillEmblem(
                                skillId = skill.skillId,
                                size = 112.dp,
                                pulseTrigger = previewPulse
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(104.dp)
                                    .clip(CircleShape)
                                    .background(theme.secondary.copy(alpha = 0.65f))
                                    .border(2.5.dp, accent, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = skillIconFor(skill.symbolKey),
                                    contentDescription = skill.name,
                                    tint = AntiqueGoldBright,
                                    modifier = Modifier.size(52.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = skill.name.uppercase(),
                        style = MaterialTheme.typography.displaySmall,
                        color = AntiqueGoldBright,
                        textAlign = TextAlign.Center
                    )

                    // Identity Pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InfoBadgePill(skill.category.label, accent)
                        InfoBadgePill(skill.durationLabel, AntiqueGold)
                        InfoBadgePill(skill.confirmedColor?.label ?: "Especial", cardColorAccent(skill.confirmedColor))
                    }

                    if (isFromSpecialDeckCard) {
                        Surface(
                            color = ArcaneCrimson.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ArcaneCrimson.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ArcaneCrimson)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("+2", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                }
                                Text(
                                    text = "Carta especial del mazo. Muestra el símbolo +2 y conserva el efecto oficial de su habilidad vinculada.",
                                    color = ParchmentText,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    DetailSectionCard(title = "GUÍA OFICIAL", accent = accent) {
                        SkillPlainGuideBlock(skill = skill, compact = false)
                    }

                    if (skill.hasColorChange || specialDeckIndex == 16) {
                        DetailSectionCard(title = "CAMBIO DE COLOR", accent = AntiqueGoldBright) {
                            Text(
                                "Carta especial negra con rueda de 4 colores: te deja elegir el nuevo color activo cuando termina su efecto.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AntiqueGoldBright
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                // Footer actions
                Surface(
                    color = ObsidianElevated.copy(alpha = 0.94f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            text = "Solo lectura · Esta vista nunca activa la habilidad en tu partida.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedAsh,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (onPreview != null) {
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onPreview()
                                    },
                                    border = androidx.compose.foundation.BorderStroke(1.2.dp, ArcaneShield),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("skill_detail_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Ver demostración",
                                        tint = ArcaneShield,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("VER DEMO", color = ArcaneShield, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("skill_detail_close_button")
                            ) {
                                Text("CERRAR", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Bloque único reutilizable para mostrar cualquier habilidad en el formato estándar sencillo:
 * NOMBRE, ¿QUÉ HACE?, ¿CÓMO SE USA?, ¿QUÉ PASA DESPUÉS? e IMPORTANTE (solo si existe).
 */
@Composable
fun SkillPlainGuideBlock(
    skill: SkillSlot,
    overrides: Map<Int, SkillOverride> = emptyMap(),
    compact: Boolean = false,
    includeName: Boolean = false,
    modifier: Modifier = Modifier
) {
    val guide = remember(skill, overrides) { SkillLibrary.plainGuideFor(skill, overrides) }
    val labelSize = if (compact) 10.sp else 11.sp
    val bodySize = if (compact) 12.sp else 13.5.sp
    val lineHeight = if (compact) 16.sp else 19.sp
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        if (includeName) {
            GuideFieldLine(
                label = "NOMBRE",
                text = guide.name,
                labelColor = AntiqueGoldBright,
                labelSize = labelSize,
                bodySize = bodySize,
                lineHeight = lineHeight
            )
        }
        GuideFieldLine(
            label = "¿QUÉ HACE?",
            text = guide.whatItDoes,
            labelColor = AntiqueGoldBright,
            labelSize = labelSize,
            bodySize = bodySize,
            lineHeight = lineHeight
        )
        GuideFieldLine(
            label = "¿CÓMO SE USA?",
            text = guide.howToUse,
            labelColor = ArcaneShield,
            labelSize = labelSize,
            bodySize = bodySize,
            lineHeight = lineHeight
        )
        if (guide.whatHappensNext.isNotBlank()) {
            GuideFieldLine(
                label = "¿QUÉ PASA DESPUÉS?",
                text = guide.whatHappensNext,
                labelColor = ParchmentText,
                labelSize = labelSize,
                bodySize = bodySize,
                lineHeight = lineHeight
            )
        }
        if (guide.important.isNotBlank()) {
            GuideFieldLine(
                label = "IMPORTANTE",
                text = guide.important,
                labelColor = ArcaneCrimson,
                labelSize = labelSize,
                bodySize = bodySize,
                lineHeight = lineHeight
            )
        }
    }
}

@Composable
private fun GuideFieldLine(
    label: String,
    text: String,
    labelColor: Color,
    labelSize: androidx.compose.ui.unit.TextUnit,
    bodySize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            text = label,
            color = labelColor,
            fontSize = labelSize,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
        Text(
            text = text,
            color = ParchmentText,
            fontSize = bodySize,
            lineHeight = lineHeight
        )
    }
}

@Composable
private fun InfoBadgePill(label: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DetailSectionCard(
    title: String,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = ObsidianElevated.copy(alpha = 0.88f),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            content()
        }
    }
}

@Composable
fun AudioSettingsDialog(
    settings: AudioSettings,
    onSfxChange: (Float) -> Unit,
    onMusicChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        titleContentColor = AntiqueGoldBright,
        icon = {
            Icon(
                imageVector = if (settings.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = AntiqueGoldBright
            )
        },
        title = { Text("AUDIO DE ARCANA", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Silenciar todo", color = ParchmentText, fontWeight = FontWeight.SemiBold)
                    Switch(checked = settings.muted, onCheckedChange = { onToggleMute() })
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Efectos de cartas y magia", color = ParchmentText, fontSize = 13.sp)
                        Text("${(settings.sfxVolume * 100).toInt()}%", color = AntiqueGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = settings.sfxVolume,
                        onValueChange = onSfxChange,
                        enabled = !settings.muted,
                        colors = SliderDefaults.colors(thumbColor = AntiqueGoldBright, activeTrackColor = AntiqueGold)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ambiente / Música", color = ParchmentText, fontSize = 13.sp)
                        Text("${(settings.musicVolume * 100).toInt()}%", color = ArcaneShield, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = settings.musicVolume,
                        onValueChange = onMusicChange,
                        enabled = !settings.muted,
                        colors = SliderDefaults.colors(thumbColor = ArcaneShield, activeTrackColor = ArcaneShield)
                    )
                }
                Text(
                    "21 efectos reales CC0 integrados localmente en la aplicación.",
                    color = MutedAsh,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("LISTO", color = AntiqueGoldBright, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun Selected16Dialog(
    skills: List<SkillSlot>,
    selectedSlots: List<Int>,
    title: String = "MIS 16 HABILIDADES",
    onInspectSkill: ((SkillSlot) -> Unit)? = null,
    onRemoveSlot: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val selected = selectedSlots.mapNotNull { num -> skills.find { it.slotNumber == num } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianElevated,
        title = {
            Text(
                "$title (${selected.size}/16)",
                style = MaterialTheme.typography.titleLarge,
                color = AntiqueGoldBright
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected.isEmpty()) {
                    Text("Aún no hay habilidades seleccionadas.", color = MutedAsh, fontSize = 12.sp)
                } else if (onInspectSkill != null) {
                    Text(
                        "Toca cualquier habilidad para ver su descripción y reglas.",
                        color = MutedAsh,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                selected.forEachIndexed { idx, s ->
                    val theme = skillVisualTheme(s.skillId)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianSurface)
                            .border(1.dp, theme.primary.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .then(
                                if (onInspectSkill != null) {
                                    Modifier.clickable { onInspectSkill(s) }
                                } else Modifier
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("selected_skill_row_${s.slotNumber}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${(idx + 1).toString().padStart(2, '0')}",
                            color = AntiqueGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        if (s.skillId != null) {
                            ArcanaSkillEmblem(skillId = s.skillId, size = 28.dp)
                        } else {
                            Icon(
                                imageVector = skillIconFor(s.symbolKey),
                                contentDescription = null,
                                tint = theme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, color = ParchmentText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(
                                text = s.confirmedColor?.label ?: if (s.durationLabel.isNotBlank()) s.durationLabel else "Especial Arcano",
                                color = MutedAsh,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        if (onRemoveSlot != null) {
                            IconButton(
                                onClick = { onRemoveSlot(s.slotNumber) },
                                modifier = Modifier.testTag("remove_selected_slot_${s.slotNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Quitar ${s.name}",
                                    tint = ArcaneCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else if (onInspectSkill != null) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Ver ${s.name}",
                                tint = ArcaneShield,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("LISTO", color = AntiqueGoldBright) }
        }
    )
}
