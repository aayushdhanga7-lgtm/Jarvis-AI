package com.jarvis.assistant.ui.orb

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dreamy mood-adaptive animated ambient backdrop rendered behind Anu's 3D orb.
 * Smoothly shifts soft aurora mesh colors and drifts cute floating mood motes
 * (pastel hearts, twinkling stars, calm bokeh bubbles, sleepy Zzz) across the screen.
 */
@Composable
fun MoodBackdrop(
    mood: OrbMood,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    useSleekDarkPalette: Boolean = false,
    isVoiceActive: Boolean = false,
    audioLevel: Float = 0f
) {
    val primary by animateColorAsState(
        targetValue = mood.primaryColor,
        animationSpec = tween(durationMillis = 750),
        label = "bg_primary"
    )
    val secondary by animateColorAsState(
        targetValue = mood.secondaryColor,
        animationSpec = tween(durationMillis = 750),
        label = "bg_secondary"
    )
    val accent by animateColorAsState(
        targetValue = mood.accentColor,
        animationSpec = tween(durationMillis = 750),
        label = "bg_accent"
    )

    val motion = rememberInfiniteTransition(label = "bg_drift")
    val drift by motion.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bg_drift_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val maxDim = size.maxDimension

        if (useSleekDarkPalette && isDark) {
            // Pitch-black OLED background matching the reference design
            drawRect(color = Color(0xFF020105))

            // Very restrained deep indigo/violet aura behind the central wave orb
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2E1065).copy(alpha = 0.22f + audioLevel * 0.12f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.48f),
                    radius = maxDim * 0.42f
                ),
                radius = maxDim * 0.42f,
                center = Offset(w * 0.5f, h * 0.48f)
            )

            // Reference voice screen bottom aurora glow when Anu is actively listening/speaking
            if (isVoiceActive) {
                val glowStrength = (0.34f + audioLevel * 0.30f).coerceIn(0.28f, 0.68f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE11D48).copy(alpha = glowStrength * 0.85f),
                            Color(0xFFA21CAF).copy(alpha = glowStrength * 0.60f),
                            Color(0xFF4C1D95).copy(alpha = glowStrength * 0.28f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.94f),
                        radius = maxDim * 0.52f
                    ),
                    radius = maxDim * 0.52f,
                    center = Offset(w * 0.5f, h * 0.94f)
                )
            }
            return@Canvas
        }

        // Soft top-left & bottom-right dreamy aurora glow clouds
        val baseAlpha = if (isDark) 0.24f else 0.28f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = baseAlpha),
                    Color.Transparent
                ),
                center = Offset(
                    w * (0.22f + sin(drift) * 0.08f),
                    h * (0.24f + cos(drift * 0.8f) * 0.06f)
                ),
                radius = maxDim * 0.56f
            ),
            radius = maxDim * 0.56f,
            center = Offset(
                w * (0.22f + sin(drift) * 0.08f),
                h * (0.24f + cos(drift * 0.8f) * 0.06f)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondary.copy(alpha = baseAlpha * 0.95f),
                    Color.Transparent
                ),
                center = Offset(
                    w * (0.78f + cos(drift * 0.9f) * 0.07f),
                    h * (0.64f + sin(drift) * 0.06f)
                ),
                radius = maxDim * 0.60f
            ),
            radius = maxDim * 0.60f,
            center = Offset(
                w * (0.78f + cos(drift * 0.9f) * 0.07f),
                h * (0.64f + sin(drift) * 0.06f)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = if (isDark) 0.11f else 0.20f),
                    Color.Transparent
                ),
                center = Offset(w * 0.5f, h * 0.44f),
                radius = maxDim * 0.44f
            ),
            radius = maxDim * 0.44f,
            center = Offset(w * 0.5f, h * 0.44f)
        )

        // Cute gentle drifting floating bokeh / stars / hearts across the backdrop
        val moteAlphaBase = if (isDark) 0.36f else 0.42f
        val seeds = listOf(
            floatArrayOf(0.14f, 0.18f, 10f, 0.0f),
            floatArrayOf(0.84f, 0.22f, 13f, 1.1f),
            floatArrayOf(0.18f, 0.62f, 11f, 2.2f),
            floatArrayOf(0.86f, 0.56f, 9f, 3.0f),
            floatArrayOf(0.32f, 0.78f, 12f, 3.9f),
            floatArrayOf(0.68f, 0.14f, 8f, 4.7f),
            floatArrayOf(0.74f, 0.74f, 11f, 5.4f),
            floatArrayOf(0.28f, 0.34f, 9f, 1.8f),
            floatArrayOf(0.62f, 0.30f, 10f, 2.7f),
            floatArrayOf(0.50f, 0.84f, 8f, 0.6f)
        )

        seeds.forEachIndexed { idx, s ->
            val t = ((drift / (2f * PI.toFloat())) + idx * 0.1f) % 1f
            val x = w * s[0] + sin(drift * 1.4f + s[3]) * 18f
            val y = h * s[1] + cos(drift * 1.1f + s[3]) * 24f
            val twinkle = (sin(drift * 3f + s[3]) * 0.45f + 0.55f)
            val color = when (idx % 3) {
                0 -> primary
                1 -> secondary
                else -> accent
            }.copy(alpha = (moteAlphaBase * twinkle * (0.65f + (1f - t) * 0.35f)).coerceIn(0.08f, 0.55f))
            val r = s[2]

            when {
                mood == OrbMood.CARING && idx % 2 == 0 -> {
                    val hp = Path().apply {
                        moveTo(x, y + r * 0.75f)
                        cubicTo(x - r * 1.2f, y + r * 0.05f, x - r * 0.95f, y - r * 0.85f, x, y - r * 0.15f)
                        cubicTo(x + r * 0.95f, y - r * 0.85f, x + r * 1.2f, y + r * 0.05f, x, y + r * 0.75f)
                        close()
                    }
                    drawPath(hp, color = Color(0xFFFF6CA0).copy(alpha = color.alpha))
                }
                (mood == OrbMood.EXCITED || mood == OrbMood.HAPPY) && idx % 2 == 0 -> {
                    val inner = r * 0.28f
                    val sp = Path().apply {
                        moveTo(x, y - r)
                        lineTo(x + inner, y - inner)
                        lineTo(x + r, y)
                        lineTo(x + inner, y + inner)
                        lineTo(x, y + r)
                        lineTo(x - inner, y + inner)
                        lineTo(x - r, y)
                        lineTo(x - inner, y - inner)
                        close()
                    }
                    drawPath(sp, color = color)
                }
                mood == OrbMood.SLEEPY && idx % 3 == 0 -> {
                    val zp = Path().apply {
                        moveTo(x - r * 0.65f, y - r * 0.65f)
                        lineTo(x + r * 0.65f, y - r * 0.65f)
                        lineTo(x - r * 0.65f, y + r * 0.65f)
                        lineTo(x + r * 0.65f, y + r * 0.65f)
                    }
                    drawPath(zp, color = color, style = Stroke(width = 2f, cap = StrokeCap.Round))
                }
                else -> {
                    drawCircle(color = color.copy(alpha = color.alpha * 0.5f), radius = r * 0.85f, center = Offset(x, y))
                    drawCircle(color = color, radius = r * 0.85f, center = Offset(x, y), style = Stroke(width = 1.2f))
                }
            }
        }
    }
}
