package com.example.arcana.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.arcana.data.ArcanaCard
import com.example.arcana.data.CardColor
import com.example.ui.theme.*

@Composable
private fun MentiraStepIndicator(currentStep: Int) {
    val labels = listOf("Reto", "Carta", "Declara", "Veredicto")
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { idx, label ->
            val active = idx == currentStep.coerceIn(0, 3)
            val done = idx < currentStep
            val accent = when {
                done -> ArcaneShield
                active -> AntiqueGoldBright
                else -> MutedAsh.copy(alpha = 0.4f)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent)
                )
                Text(
                    text = label,
                    color = if (active || done) ParchmentText else MutedAsh,
                    fontSize = 9.5.sp,
                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MentiraColorBadge(label: String, color: CardColor?, modifier: Modifier = Modifier) {
    val tint = color?.toComposeColor() ?: MutedAsh
    Surface(
        color = tint.copy(alpha = 0.22f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, tint.copy(alpha = 0.85f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(tint)
                    .border(0.8.dp, Color.White.copy(alpha = 0.65f), CircleShape)
            )
            Column {
                Text(label, color = MutedAsh, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    color?.label ?: "—",
                    color = ParchmentText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/**
 * Panel compartido de 7 fases para «La Última Mentira» (En Casa y Online).
 * Garantiza privacidad total de la carta elegida hasta el paso de revelación.
 */
@Composable
fun UltimaMentiraProcedureBody(
    step: Int,
    requestedColor: CardColor?,
    declaredColor: CardColor?,
    claimedHasRequested: Boolean? = null,
    targetName: String,
    activatorName: String,
    otherPlayers: List<Pair<String, String>>, // id to name
    privateTargetHand: List<ArcanaCard>,
    privateSelectedCard: ArcanaCard?,
    onPlayWheelAudio: ((CardColor) -> Unit)? = null,
    onSetupChallenge: (targetId: String, requestedColor: CardColor) -> Unit,
    onSelectSecretCard: (cardId: String) -> Unit,
    onDeclareColor: (declaredColor: CardColor) -> Unit,
    onDeclareClaim: ((claimedHasRequested: Boolean) -> Unit)? = null,
    onDecision: (acceptsDeclaration: Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MentiraStepIndicator(currentStep = step)

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "ultima_mentira_step"
        ) { phaseStep ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (phaseStep) {
                    // Fases 1 y 2: Elegir participante y color solicitado
                    0 -> {
                        var chosenColor by remember { mutableStateOf(CardColor.ROJO) }
                        var chosenTargetId by remember { mutableStateOf<String?>(otherPlayers.firstOrNull()?.first) }

                        Text(
                            "1 · Color que vas a solicitar",
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        ColorSearchWheel(
                            selectedColor = chosenColor,
                            onSelectColor = { color ->
                                chosenColor = color
                                onPlayWheelAudio?.invoke(color)
                            },
                            wheelSize = 172.dp
                        )
                        Text(
                            "2 · Participante a desafiar",
                            color = AntiqueGoldBright,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            otherPlayers.forEach { (id, name) ->
                                val selected = chosenTargetId == id
                                Surface(
                                    color = if (selected) AntiqueGold.copy(alpha = 0.22f) else ObsidianSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) AntiqueGoldBright else ObsidianCardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { chosenTargetId = id }
                                        .testTag("mentira_target_$id")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(name, color = ParchmentText, fontWeight = FontWeight.SemiBold)
                                        if (selected) {
                                            Text("ELEGIDO", color = AntiqueGoldBright, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = { chosenTargetId?.let { onSetupChallenge(it, chosenColor) } },
                            enabled = chosenTargetId != null,
                            colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mentira_setup_confirm")
                        ) {
                            Text("PEDIR CARTA ${chosenColor.label.uppercase()}", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Fase 3: Selección secreta de 1 carta de la mano propia
                    1 -> {
                        var selectedId by remember(privateTargetHand) { mutableStateOf<String?>(null) }
                        Surface(
                            color = ArcaneViolet.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ArcaneViolet.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = AntiqueGoldBright, modifier = Modifier.size(16.dp))
                                Text(
                                    "Selección privada de $targetName · Nadie más ve la carta.",
                                    color = ParchmentText,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                        MentiraColorBadge(
                            label = "$activatorName te pidió",
                            color = requestedColor
                        )
                        if (privateTargetHand.isEmpty()) {
                            Text(
                                "No tienes cartas desbloqueadas disponibles.",
                                color = MutedAsh,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                privateTargetHand.forEach { card ->
                                    val isSel = card.id == selectedId
                                    ArcanaCardView(
                                        card = card,
                                        width = 66.dp,
                                        height = 98.dp,
                                        selected = isSel,
                                        playable = true,
                                        modifier = Modifier
                                            .testTag("mentira_pick_card_${card.id}"),
                                        onClick = { selectedId = card.id },
                                        onLongClick = {}
                                    )
                                }
                            }
                            Button(
                                onClick = { selectedId?.let { onSelectSecretCard(it) } },
                                enabled = selectedId != null,
                                colors = ButtonDefaults.buttonColors(containerColor = AntiqueGold, contentColor = ObsidianNight),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("mentira_confirm_card")
                            ) {
                                Text("ELEGIR EN SECRETO", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Fase 4: Declaración binaria (verdad o mentira sin nombrar otro color)
                    2 -> {
                        var peekMyCard by remember { mutableStateOf(false) }
                        val submitClaim: (Boolean) -> Unit = { hasRequested ->
                            if (onDeclareClaim != null) {
                                onDeclareClaim(hasRequested)
                            } else {
                                val req = requestedColor ?: CardColor.ROJO
                                val fallback = if (hasRequested) req else CardColor.PLAYABLE_COLORS.first { it != req }
                                onDeclareColor(fallback)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MentiraColorBadge(label = "Te pidieron", color = requestedColor)
                        }

                        // Keep the picked card sealed by default to prevent shoulder-surfing
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (peekMyCard && privateSelectedCard != null) {
                                ArcanaCardView(
                                    card = privateSelectedCard,
                                    width = 68.dp,
                                    height = 100.dp,
                                    selected = false,
                                    playable = true,
                                    onClick = { peekMyCard = false },
                                    onLongClick = {}
                                )
                            } else {
                                ArcanaCardBack(width = 68.dp, height = 100.dp)
                            }
                            if (privateSelectedCard != null) {
                                TextButton(
                                    onClick = { peekMyCard = !peekMyCard },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("mentira_peek_own_card")
                                ) {
                                    Icon(
                                        if (peekMyCard) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = AntiqueGoldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (peekMyCard) "Ocultar mi carta" else "Ver mi carta elegida",
                                        color = AntiqueGoldBright,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }

                        Text(
                            "Responde (puedes decir la verdad o mentir):",
                            color = ParchmentText,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { submitClaim(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArcaneShield,
                                    contentColor = ObsidianNight
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("mentira_claim_yes")
                            ) {
                                Text(
                                    "SÍ, SAQUÉ LA QUE ME PEDISTE",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Button(
                                onClick = { submitClaim(false) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ObsidianSurface,
                                    contentColor = ParchmentText
                                ),
                                border = BorderStroke(1.5.dp, AntiqueGoldBright),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("mentira_claim_no")
                            ) {
                                Text(
                                    "NO, SAQUÉ OTRA",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Fase 5: Decisión del retador (Aceptar o Acusar de mentira) — CERO pistas de color
                    else -> {
                        val claimedMatches = claimedHasRequested ?: (declaredColor != null && declaredColor == requestedColor)
                        val claimText = if (claimedMatches) "Sí, saqué la que me pediste" else "No, saqué otra"
                        val claimTint = if (claimedMatches) ArcaneShield else AntiqueGoldBright

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MentiraColorBadge(label = "Pedido", color = requestedColor, modifier = Modifier.weight(0.46f))
                            Surface(
                                color = claimTint.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.2.dp, claimTint.copy(alpha = 0.85f)),
                                modifier = Modifier.weight(0.54f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("$targetName dijo", color = MutedAsh, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        if (claimedMatches) "Sí, la pedida" else "No, otra",
                                        color = ParchmentText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Always sealed face-down card with zero color/identity clues!
                        Box(
                            modifier = Modifier.padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ArcanaCardBack(width = 76.dp, height = 112.dp)
                        }
                        Text(
                            "«$claimText»\n¿Aceptas su palabra o acusas de mentira?",
                            color = ParchmentText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onDecision(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneShield, contentColor = ObsidianNight),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("mentira_accept_button")
                            ) {
                                Text("ACEPTAR", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onDecision(false) },
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneCrimson, contentColor = ParchmentText),
                                modifier = Modifier.weight(1f).height(50.dp).testTag("mentira_accuse_button")
                            ) {
                                Text("ACUSAR", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fase 6/7: Revelación animada en 3D de la carta real seleccionada con comparación triple.
 */
@Composable
fun UltimaMentiraRevealCard(
    revealedCard: ArcanaCard?,
    requestedColor: CardColor?,
    declaredColor: CardColor?,
    claimedHasRequested: Boolean? = null
) {
    val flip = remember(revealedCard?.id) { Animatable(180f) }
    LaunchedEffect(revealedCard?.id) {
        flip.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 620, easing = FastOutSlowInEasing)
        )
    }
    val actualColor = revealedCard?.let { it.color ?: CardColor.NEGRO }
    val showBinaryClaim = claimedHasRequested != null || declaredColor == null
    val binaryClaimTint = if (claimedHasRequested == true) ArcaneShield else AntiqueGoldBright
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                rotationY = flip.value
                cameraDistance = 12f * density
            }
        ) {
            if (flip.value > 90f || revealedCard == null) {
                ArcanaCardBack(width = 80.dp, height = 118.dp)
            } else {
                ArcanaCardView(
                    card = revealedCard,
                    width = 80.dp,
                    height = 118.dp,
                    selected = true,
                    playable = true,
                    onClick = {},
                    onLongClick = {}
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MentiraColorBadge(label = "Pedido", color = requestedColor, modifier = Modifier.weight(1f))
            if (showBinaryClaim) {
                Surface(
                    color = binaryClaimTint.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, binaryClaimTint.copy(alpha = 0.85f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text("Dijo", color = MutedAsh, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (claimedHasRequested == true) "Sí, la pedida" else "No, otra",
                            color = ParchmentText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            } else {
                MentiraColorBadge(label = "Declarado", color = declaredColor, modifier = Modifier.weight(1f))
            }
            MentiraColorBadge(label = "Real", color = actualColor, modifier = Modifier.weight(1f))
        }
    }
}

private fun CardColor.toComposeColor(): Color = when (this) {
    CardColor.ROJO -> Color(0xFFE5394D)
    CardColor.AZUL -> Color(0xFF3E84F7)
    CardColor.VERDE -> Color(0xFF2EA96C)
    CardColor.AMARILLO -> Color(0xFFF2C138)
    CardColor.NEGRO -> Color(0xFF8C7AA8)
}
