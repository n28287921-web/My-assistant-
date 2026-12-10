package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.JarvisLanguage
import com.example.data.model.ToolCategory
import com.example.ui.PendingActionConfirmation
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonTeal
import com.example.voice.VoiceListeningMode
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnimatedJarvisOrb(
    listeningMode: VoiceListeningMode,
    isSpeaking: Boolean,
    isThinking: Boolean,
    onTapOrb: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "jarvis_orb")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (isThinking || listeningMode != VoiceListeningMode.IDLE) 2800 else 9000,
                easing = LinearEasing
            )
        ),
        label = "orb_rotation"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    val ringColor = when {
        listeningMode == VoiceListeningMode.ACTIVE_COMMAND -> NeonTeal
        listeningMode == VoiceListeningMode.WAKE_WORD_WATCH -> CyanGlow
        isSpeaking -> ElectricCyan
        isThinking -> AmberAlert
        else -> ElectricCyan
    }

    Box(
        modifier = modifier
            .size(148.dp)
            .clip(CircleShape)
            .clickable(onClick = onTapOrb)
            .testTag("jarvis_voice_orb"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f) * 0.78f * pulse

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ringColor.copy(alpha = 0.28f),
                        DeepCobalt.copy(alpha = 0.14f),
                        DeepSpaceNavy.copy(alpha = 0f)
                    ),
                    center = center,
                    radius = size.minDimension / 2f
                ),
                center = center,
                radius = size.minDimension / 2f
            )

            drawCircle(
                color = ringColor.copy(alpha = 0.75f),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )

            drawArc(
                color = CyanGlow,
                startAngle = rotation,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius * 0.84f, center.y - baseRadius * 0.84f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 1.68f, baseRadius * 1.68f),
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )

            drawArc(
                color = DeepCobalt,
                startAngle = -rotation * 1.4f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius * 0.68f, center.y - baseRadius * 0.68f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 1.36f, baseRadius * 1.36f),
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting holographic nodes
            for (i in 0 until 4) {
                val angleRad = Math.toRadians((rotation + i * 90.0))
                val nodeX = center.x + (baseRadius * cos(angleRad)).toFloat()
                val nodeY = center.y + (baseRadius * sin(angleRad)).toFloat()
                drawCircle(
                    color = ringColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.5.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    isSpeaking -> Icons.Rounded.VolumeUp
                    listeningMode != VoiceListeningMode.IDLE -> Icons.Rounded.GraphicEq
                    else -> Icons.Rounded.Mic
                },
                contentDescription = "Activate JARVIS voice input",
                tint = ringColor,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
fun LanguagePillSelector(
    selected: JarvisLanguage,
    onSelect: (JarvisLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        JarvisLanguage.entries.forEach { lang ->
            val active = lang == selected
            val shortLabel = when (lang) {
                JarvisLanguage.BILINGUAL -> "HI+EN"
                JarvisLanguage.HI -> "हिन्दी"
                JarvisLanguage.EN -> "ENG"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (active) ElectricCyan else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable { onSelect(lang) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("lang_pill_${lang.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) DeepSpaceNavy else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ConfirmationActionDialog(
    pending: PendingActionConfirmation,
    onConfirm: (editedTarget: String, editedMessage: String) -> Unit,
    onCancel: () -> Unit
) {
    var targetField by remember(pending) { mutableStateOf(pending.targetValue) }
    var messageField by remember(pending) { mutableStateOf(pending.messageBody) }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        icon = {
            Icon(
                imageVector = when (pending.category) {
                    ToolCategory.CALL -> Icons.Rounded.Call
                    ToolCategory.WHATSAPP -> Icons.Rounded.Send
                    else -> Icons.Rounded.Shield
                },
                contentDescription = "Action confirmation",
                tint = ElectricCyan
            )
        },
        title = {
            Text(
                text = "Confirm ${pending.toolName}",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "JARVIS requires your explicit confirmation before running this sensitive Android action.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = targetField,
                    onValueChange = { targetField = it },
                    label = {
                        Text(
                            when (pending.category) {
                                ToolCategory.CALL -> "Phone number"
                                ToolCategory.WHATSAPP -> "Recipient / Phone (optional)"
                                else -> "Target / Payload"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_target_input")
                )

                if (pending.category == ToolCategory.WHATSAPP) {
                    OutlinedTextField(
                        value = messageField,
                        onValueChange = { messageField = it },
                        label = { Text("Drafted WhatsApp Message") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("confirm_message_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(targetField, messageField) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = DeepSpaceNavy
                ),
                modifier = Modifier.testTag("confirm_action_button")
            ) {
                Text("Confirm & Execute", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_action_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SectionHeaderCard(
    title: String,
    subtitle: String,
    badge: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = CyanGlow
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.width(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
