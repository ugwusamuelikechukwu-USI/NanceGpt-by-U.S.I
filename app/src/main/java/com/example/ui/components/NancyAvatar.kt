package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AvatarCatalog
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.EmeraldConnected
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MetallicGold
import kotlinx.coroutines.delay

@Composable
fun NancyAvatarView(
    avatarId: String,
    privateAvatarUri: String?,
    speaking: Boolean,
    listening: Boolean,
    audioLevel: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    showStatusLabel: Boolean = false,
) {
    val profile = AvatarCatalog.resolve(avatarId)
    val model: Any = if (avatarId == AvatarCatalog.PRIVATE_UPLOAD_ID && !privateAvatarUri.isNullOrBlank()) {
        privateAvatarUri
    } else {
        profile.portraitRes
    }
    val previewPainter = if (LocalInspectionMode.current) painterResource(profile.portraitRes) else null

    val infinite = rememberInfiniteTransition(label = "nancy_life")
    val breathScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.028f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath_scale",
    )
    val subtleTilt by infinite.animateFloat(
        initialValue = -0.8f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "head_tilt",
    )
    val ringPulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (speaking || listening) 650 else 2800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ring_pulse",
    )

    // Natural subtle blink dimming pulse (local fallback indicator)
    var blinkActive by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3800)
            blinkActive = true
            delay(110)
            blinkActive = false
            if ((System.currentTimeMillis() % 4L) == 0L) {
                delay(180)
                blinkActive = true
                delay(100)
                blinkActive = false
            }
        }
    }

    val ringColors = when {
        listening -> listOf(EmeraldConnected, ElectricBlue, EmeraldConnected)
        speaking -> listOf(MetallicGold, ElectricBlue, MetallicGold)
        else -> listOf(MetallicGold.copy(alpha = 0.65f), ElectricBlue.copy(alpha = 0.45f), MetallicGold.copy(alpha = 0.65f))
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val baseRadius = this.size.minDimension / 2f
                val activeBoost = if (speaking || listening) audioLevel.coerceIn(0f, 1f) * 6.dp.toPx() else 0f
                drawCircle(
                    brush = Brush.sweepGradient(ringColors),
                    radius = (baseRadius - 3.dp.toPx()).coerceAtLeast(1f),
                    alpha = if (speaking || listening) 0.55f + (0.45f * ringPulse) else 0.55f,
                    style = Stroke(width = if (speaking || listening) 3.dp.toPx() else 2.dp.toPx()),
                )
                if (speaking || listening) {
                    drawCircle(
                        color = if (listening) EmeraldConnected else ElectricBlue,
                        radius = (baseRadius - 1.dp.toPx() + activeBoost * 0.25f).coerceAtLeast(1f),
                        alpha = 0.14f + 0.18f * audioLevel,
                        style = Stroke(width = 6.dp.toPx()),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(size - 10.dp)
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
                    .graphicsLayer {
                        val speakZoom = if (speaking) audioLevel * 0.018f else 0f
                        scaleX = breathScale + speakZoom
                        scaleY = breathScale + speakZoom
                        rotationZ = if (speaking) subtleTilt * 1.4f else subtleTilt * 0.5f
                    },
            ) {
                AsyncImage(
                    model = model,
                    contentDescription = "${profile.name} photorealistic avatar",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (blinkActive) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.12f)),
                    )
                }
            }
        }

        if (showStatusLabel) {
            Spacer(modifier = Modifier.height(8.dp))
            when {
                listening -> StatusPill("LISTENING", EmeraldConnected, EmeraldContainer)
                speaking -> StatusPill("SPEAKING · LOCAL TTS", MetallicGold, GoldContainer)
                else -> StatusPill("READY · LOCAL FALLBACK", ElectricBlue, BlueContainer)
            }
            Text(
                text = "Neural lip-sync awaits external endpoint",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
