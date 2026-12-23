package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.CelebrationGoldText
import com.example.ui.theme.PartnerACoral
import com.example.ui.theme.PartnerBTeal
import com.example.ui.theme.VictoryGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val x0: Float,
    val y0: Float,
    val vx: Float,
    val vy: Float,
    val sizeW: Float,
    val sizeH: Float,
    val color: Color,
    val initialRotation: Float,
    val rotationSpeed: Float,
    val flutterPhase: Float,
    val flutterFreq: Float,
    val isCircle: Boolean
)

/**
 * Smooth 60fps celebratory Canvas confetti burst with fluttering ribbons & dots.
 * Change [burstKey] to replay the burst animation.
 */
@Composable
fun ConfettiOverlay(
    burstKey: Int,
    modifier: Modifier = Modifier
) {
    val palette = remember {
        listOf(
            VictoryGold,
            CelebrationGoldText,
            PartnerACoral,
            PartnerBTeal,
            Color(0xFFFAF7F2),
            Color(0xFFFF8F75),
            Color(0xFF56D6CB)
        )
    }

    val particles = remember(burstKey) {
        val rng = Random(burstKey * 1337L + 42L)
        List(110) { idx ->
            val fromCenter = idx < 65
            val angle = if (fromCenter) {
                rng.nextFloat() * PI.toFloat() * 1.15f - PI.toFloat() * 1.075f
            } else {
                rng.nextFloat() * PI.toFloat() * 0.7f - PI.toFloat() * 0.85f
            }
            val speed = if (fromCenter) {
                0.28f + rng.nextFloat() * 0.68f
            } else {
                0.15f + rng.nextFloat() * 0.45f
            }
            ConfettiParticle(
                x0 = if (fromCenter) 0.5f + (rng.nextFloat() - 0.5f) * 0.25f else rng.nextFloat(),
                y0 = if (fromCenter) 0.30f + (rng.nextFloat() - 0.5f) * 0.08f else -0.06f - rng.nextFloat() * 0.45f,
                vx = if (fromCenter) cos(angle) * speed * 0.9f else (rng.nextFloat() - 0.5f) * 0.16f,
                vy = if (fromCenter) sin(angle) * speed * 1.05f else 0.12f + rng.nextFloat() * 0.18f,
                sizeW = 8f + rng.nextFloat() * 10f,
                sizeH = 4f + rng.nextFloat() * 6f,
                color = palette[rng.nextInt(palette.size)],
                initialRotation = rng.nextFloat() * 360f,
                rotationSpeed = (rng.nextFloat() - 0.5f) * 420f,
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                flutterFreq = 2.0f + rng.nextFloat() * 3.5f,
                isCircle = rng.nextFloat() < 0.22f
            )
        }
    }

    var startNanos by remember(burstKey) { mutableLongStateOf(0L) }
    var elapsedSec by remember(burstKey) { mutableLongStateOf(0L) }
    val timeSecState = remember(burstKey) { androidx.compose.runtime.mutableFloatStateOf(0f) }

    LaunchedEffect(burstKey) {
        startNanos = 0L
        while (timeSecState.floatValue < 7.5f) {
            withFrameNanos { frameNanos ->
                if (startNanos == 0L) startNanos = frameNanos
                val sec = (frameNanos - startNanos) / 1_000_000_000f
                timeSecState.floatValue = sec
            }
        }
        elapsedSec = 1L
    }

    // Gentle ambient shimmer loop so the screen stays softly alive after the main burst
    val shimmerTransition = rememberInfiniteTransition(label = "confetti_shimmer")
    val ambientDrift by shimmerTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing)
        ),
        label = "ambient_drift"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = timeSecState.floatValue
        val gravity = 0.42f
        val drag = 0.88f

        for (p in particles) {
            val effT = t.coerceAtLeast(0f)
            val xNorm = p.x0 + p.vx * (effT / (1f + drag * effT * 0.65f)) +
                sin(effT * p.flutterFreq + p.flutterPhase) * 0.025f
            val yNorm = p.y0 + p.vy * effT + 0.5f * gravity * effT * effT

            if (yNorm > 1.15f) continue

            val fadeOut = when {
                effT > 5.0f -> (1f - (effT - 5.0f) / 2.2f).coerceIn(0f, 1f)
                else -> 1f
            }
            if (fadeOut <= 0.01f) continue

            val cx = xNorm * size.width
            val cy = yNorm * size.height
            val scaleX = 0.35f + 0.65f * kotlin.math.abs(cos(effT * p.flutterFreq + p.flutterPhase))
            val angle = p.initialRotation + p.rotationSpeed * effT

            rotate(degrees = angle, pivot = Offset(cx, cy)) {
                if (p.isCircle) {
                    drawCircle(
                        color = p.color.copy(alpha = 0.92f * fadeOut),
                        radius = p.sizeH * 0.9f,
                        center = Offset(cx, cy)
                    )
                } else {
                    drawRect(
                        color = p.color.copy(alpha = 0.95f * fadeOut),
                        topLeft = Offset(cx - (p.sizeW * scaleX) / 2f, cy - p.sizeH / 2f),
                        size = Size(p.sizeW * scaleX, p.sizeH)
                    )
                }
            }
        }

        // Subtle drifting celebration sparkles so the modal remains festive
        if (elapsedSec >= 0L) {
            for (i in 0..14) {
                val sx = ((i * 73 + 17) % 100) / 100f * size.width
                val sy = (((i * 29) / 100f + ambientDrift * 0.35f) % 1f) * size.height * 0.65f
                val pulse = 0.2f + 0.45f * kotlin.math.abs(sin((ambientDrift * 2f * PI + i).toFloat()))
                drawCircle(
                    color = palette[i % palette.size].copy(alpha = pulse * 0.5f),
                    radius = if (i % 3 == 0) 4.5f else 3f,
                    center = Offset(sx, sy)
                )
            }
        }
    }
}
