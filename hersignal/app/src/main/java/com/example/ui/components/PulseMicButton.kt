package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TealDark
import com.example.ui.theme.TealPrimary

@Composable
fun PulseMicButton(
    isListening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    rmsDb: Float = 0f
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")

    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.55f else 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1200 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale_1"
    )

    val pulseAlpha1 by infiniteTransition.animateFloat(
        initialValue = if (isListening) 0.5f else 0.35f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1200 else 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha_1"
    )

    val pulseScale2 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.8f else 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1600 else 3200, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale_2"
    )

    val pulseAlpha2 by infiniteTransition.animateFloat(
        initialValue = if (isListening) 0.35f else 0.2f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isListening) 1600 else 3200, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha_2"
    )

    // Voice modulation dynamically scales with SpeechRecognizer RMS audio level
    val dynamicAudioScale = if (isListening) 1f + (rmsDb * 0.35f) else 1f

    Box(
        modifier = modifier.size(160.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer slow outward ripple pulse 2
        Box(
            modifier = Modifier
                .size(96.dp)
                .scale(pulseScale2 * dynamicAudioScale)
                .background(
                    color = TealPrimary.copy(alpha = pulseAlpha2),
                    shape = CircleShape
                )
        )

        // Outer slow outward ripple pulse 1
        Box(
            modifier = Modifier
                .size(96.dp)
                .scale(pulseScale1 * dynamicAudioScale)
                .background(
                    color = TealPrimary.copy(alpha = pulseAlpha1),
                    shape = CircleShape
                )
        )

        // Center mic button
        Box(
            modifier = Modifier
                .size(96.dp)
                .testTag("ambient_voice_mic_button")
                .clip(CircleShape)
                .background(if (isListening) TealDark else TealPrimary)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = if (isListening) "Stop voice recording" else "Tap to record symptom voice note",
                tint = Color.White,
                modifier = Modifier.size(42.dp)
            )
        }
    }
}
