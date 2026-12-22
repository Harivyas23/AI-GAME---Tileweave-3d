package com.example.zip3d

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.PopOrange
import com.example.ui.theme.PopPink
import com.example.ui.theme.PopViolet
import com.example.ui.theme.SignalEmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lively animated rainbow-aurora backdrop with drifting pastel/neon glow orbs
 * and gentle twinkling confetti sparks.
 */
@Composable
fun AnimatedAuroraBackdrop(
    accentColor: Color = PopViolet,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "aurora")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "auroraPhase"
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Reverse),
        label = "twinkle"
    )
    val sparkles = remember {
        val rng = Random(4242)
        List(22) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                2.5f + rng.nextFloat() * 4.5f
            )
        }
    }
    val sparkleColors = remember {
        listOf(SignalEmber, GlacierCyan, PopPink, MeadowSage, Color.White)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1D1545), Color(0xFF17113A), PineObsidian)
                )
            )
    ) {
        val w = size.width
        val h = size.height

        // 4 lazily drifting glowing aurora orbs
        val orb1 = Offset(w * (0.22f + 0.14f * cos(t)), h * (0.18f + 0.08f * sin(t)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(PopPink.copy(alpha = 0.34f), Color.Transparent),
                center = orb1,
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = orb1
        )

        val orb2 = Offset(w * (0.80f + 0.12f * sin(t * 1.1f)), h * (0.28f + 0.10f * cos(t)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(GlacierCyan.copy(alpha = 0.28f), Color.Transparent),
                center = orb2,
                radius = w * 0.56f
            ),
            radius = w * 0.56f,
            center = orb2
        )

        val orb3 = Offset(w * (0.28f + 0.16f * sin(t * 0.8f + 1.5f)), h * (0.82f + 0.07f * cos(t)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                center = orb3,
                radius = w * 0.65f
            ),
            radius = w * 0.65f,
            center = orb3
        )

        val orb4 = Offset(w * (0.76f + 0.10f * cos(t * 0.9f)), h * (0.76f + 0.09f * sin(t)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(SignalEmber.copy(alpha = 0.22f), Color.Transparent),
                center = orb4,
                radius = w * 0.50f
            ),
            radius = w * 0.50f,
            center = orb4
        )

        // Twinkling starlight dots floating gently upward
        sparkles.forEachIndexed { i, (sx, sy, rad) ->
            val drift = (t / (2f * PI.toFloat()) + i * 0.13f) % 1f
            val y = ((sy - drift * 0.28f) + 1f) % 1f
            val alpha = 0.18f + 0.38f * kotlin.math.abs(sin(twinkle * PI.toFloat() + i * 0.9f))
            drawCircle(
                color = sparkleColors[i % sparkleColors.size].copy(alpha = alpha),
                radius = rad * density * 0.5f,
                center = Offset(sx * w, y * h)
            )
        }
    }
}

private class ConfettiPiece(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var rot: Float,
    var vRot: Float,
    val w: Float,
    val h: Float,
    val color: Color
)

/**
 * Joyful tumbling rainbow confetti burst played when a puzzle is solved!
 */
@Composable
fun ConfettiBurstOverlay(
    trigger: Int,
    modifier: Modifier = Modifier
) {
    val palette = remember {
        listOf(SignalEmber, PopPink, GlacierCyan, MeadowSage, PopViolet, PopOrange, Color.White)
    }
    var frameTick by remember { mutableLongStateOf(0L) }
    val pieces = remember { mutableListOf<ConfettiPiece>() }

    LaunchedEffect(trigger) {
        if (trigger <= 0) return@LaunchedEffect
        val rng = Random(trigger * 997 + 17)
        pieces.clear()
        repeat(82) {
            pieces.add(
                ConfettiPiece(
                    x = 0.2f + rng.nextFloat() * 0.6f,
                    y = 0.32f + rng.nextFloat() * 0.16f,
                    vx = (rng.nextFloat() - 0.5f) * 1.15f,
                    vy = -0.55f - rng.nextFloat() * 0.72f,
                    rot = rng.nextFloat() * 360f,
                    vRot = (rng.nextFloat() - 0.5f) * 520f,
                    w = 8f + rng.nextFloat() * 9f,
                    h = 14f + rng.nextFloat() * 10f,
                    color = palette[rng.nextInt(palette.size)]
                )
            )
        }
        val startNanos = System.nanoTime()
        var lastNanos = startNanos
        while ((System.nanoTime() - startNanos) < 3_600_000_000L) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastNanos = now
            for (p in pieces) {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vy += 1.45f * dt
                p.vx *= 0.992f
                p.rot += p.vRot * dt
            }
            frameTick = now
        }
        pieces.clear()
        frameTick++
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameTick to redraw smoothly each animation frame
        if (frameTick == -1L || pieces.isEmpty()) return@Canvas
        for (p in pieces) {
            val px = p.x * size.width
            val py = p.y * size.height
            if (py > size.height + 40f) continue
            rotate(degrees = p.rot, pivot = Offset(px, py)) {
                drawRect(
                    color = p.color,
                    topLeft = Offset(px - p.w * 0.5f, py - p.h * 0.5f),
                    size = Size(p.w, p.h)
                )
            }
        }
    }
}
