package com.jarvis.assistant.ui.orb

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Fluid liquid-glass 3D AI companion orb with:
 * - True 360° front/back rotation (drag or spin button!)
 * - 8 unmistakably distinct, adorable emoji-style animated faces on the FRONT
 * - Super cute 3D BACK side featuring a glowing silk ribbon bow, gently fluttering
 *   mini fairy wings, iridescent pearl spine dots, and a tiny glowing heart charm
 * - Cute twin cat/bunny ear-tufts & mood-matched floating particles (hearts, stars, Zzz, bubbles)
 */
internal fun DrawScope.drawAuraCompanionOrb(
    cx: Float,
    cy: Float,
    baseRadius: Float,
    phase: Float,
    fastPulse: Float,
    audioLevel: Float,
    state: OrbVisualState,
    mood: OrbMood,
    yawRad: Float,
    pitchRad: Float,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    points: List<CorePoint>,
    compact: Boolean = false
) {
    val speed = when (state) {
        OrbVisualState.STANDBY -> if (mood == OrbMood.SLEEPY) 0.55f else 1.0f
        OrbVisualState.WAKE_ARMED -> 1.25f
        OrbVisualState.LISTENING -> 2.0f
        OrbVisualState.THINKING -> 2.6f
        OrbVisualState.SPEAKING -> if (mood == OrbMood.EXCITED) 2.9f else 2.3f
        OrbVisualState.RECONNECTING -> 2.4f
        OrbVisualState.ERROR -> 0.45f
    }

    val breathe = when (state) {
        OrbVisualState.STANDBY -> 1f + sin(fastPulse * 0.9f) * 0.032f
        OrbVisualState.WAKE_ARMED -> 1f + sin(fastPulse * 1.1f) * 0.042f
        OrbVisualState.LISTENING -> 1f + audioLevel * 0.14f + sin(fastPulse * 1.5f) * 0.035f
        OrbVisualState.THINKING -> 0.96f + sin(fastPulse * 2.2f) * 0.042f
        OrbVisualState.SPEAKING -> 1f + audioLevel * 0.17f + sin(fastPulse * 2.1f) * 0.042f
        OrbVisualState.RECONNECTING -> 0.93f + sin(fastPulse * 2.6f) * 0.05f
        OrbVisualState.ERROR -> 0.90f
    }

    val floatY = if (compact) 0f else sin(fastPulse * 0.85f) * baseRadius * 0.046f
    val center = Offset(cx, cy + floatY)
    val mainR = baseRadius * 0.84f * breathe

    val cosYaw = cos(yawRad)
    val sinYaw = sin(yawRad)
    val isBackFacing = cosYaw < 0f
    val backVisibility = (-cosYaw).coerceIn(0f, 1f)
    val frontVisibility = cosYaw.coerceIn(0f, 1f)

    // 0. Soft ambient aurora halo behind the liquid-glass companion
    if (!compact) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.34f + audioLevel * 0.14f),
                    secondaryColor.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = center,
                radius = mainR * 1.72f
            ),
            radius = mainR * 1.72f,
            center = center
        )
    }

    // 0B. Cute tiny fluttering fairy wings (peek softly from front, fully adorable from back!)
    if (!compact) {
        val wingAlpha = (0.38f + backVisibility * 0.56f).coerceIn(0.35f, 0.94f)
        val wingFlap = sin(fastPulse * (if (mood == OrbMood.EXCITED) 4.2f else 2.2f)) * 9f
        drawCuteWings(
            center = center,
            mainR = mainR,
            flapDeg = wingFlap,
            alpha = wingAlpha,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            accentColor = accentColor,
            backProminent = isBackFacing
        )
    }

    // 1. Expressive mood-colored audio ripples when Listening / Speaking / Wake Armed
    if (!compact && (state == OrbVisualState.LISTENING || state == OrbVisualState.SPEAKING || state == OrbVisualState.WAKE_ARMED)) {
        val ripplePhase = (fastPulse / (2f * PI.toFloat()))
        for (ring in 0..1) {
            val t = (ripplePhase + ring * 0.5f) % 1f
            val rr = mainR * (1.08f + t * (0.32f + audioLevel * 0.22f))
            val alpha = ((1f - t) * (0.28f + audioLevel * 0.22f)).coerceIn(0f, 0.42f)
            drawCircle(
                color = (if (ring == 0) primaryColor else secondaryColor).copy(alpha = alpha),
                radius = rr,
                center = center,
                style = Stroke(width = 1.6f + (1f - t) * 1.4f)
            )
        }
    }

    // 1B. Cute twin aurora ear-tufts perched softly on top crown (gives unmistakable adorable silhouette!)
    drawCuteEarTufts(
        center = center,
        mainR = mainR,
        fastPulse = fastPulse,
        mood = mood,
        primaryColor = primaryColor,
        secondaryColor = secondaryColor,
        accentColor = accentColor,
        isBack = isBackFacing,
        compact = compact
    )

    // 2. Smooth 3D liquid-organic outer shell blob
    val wobbleAmp = when (state) {
        OrbVisualState.STANDBY -> if (mood == OrbMood.EXCITED) 0.056f else 0.036f
        OrbVisualState.WAKE_ARMED -> 0.048f
        OrbVisualState.LISTENING -> 0.062f + audioLevel * 0.09f
        OrbVisualState.THINKING -> 0.078f
        OrbVisualState.SPEAKING -> 0.068f + audioLevel * 0.105f
        OrbVisualState.RECONNECTING -> 0.055f
        OrbVisualState.ERROR -> 0.02f
    }

    val outerPath = buildLiquidBlobPath(
        cx = center.x,
        cy = center.y,
        baseR = mainR,
        time = fastPulse * speed,
        wobble = wobbleAmp,
        seed = 0f
    )

    // Back ambient gradient foundation
    drawPath(
        path = outerPath,
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.88f),
                primaryColor.copy(alpha = 0.70f),
                secondaryColor.copy(alpha = 0.54f)
            ),
            center = Offset(center.x - mainR * 0.22f, center.y - mainR * 0.26f),
            radius = mainR * 1.45f
        )
    )

    // 3. Swirling inner silk-liquid aurora cloud lobes
    val lobeCount = if (compact) 2 else 3
    for (l in 0 until lobeCount) {
        val angle = phase * (if (l % 2 == 0) 1.55f else -1.85f) + l * 2.1f
        val offsetMag = mainR * (0.16f + audioLevel * 0.10f)
        val lx = center.x + cos(angle) * offsetMag
        val ly = center.y + sin(angle * 1.25f) * offsetMag
        val lobeColor = when (l) {
            0 -> primaryColor
            1 -> secondaryColor
            else -> accentColor
        }
        val lobePath = buildLiquidBlobPath(
            cx = lx,
            cy = ly,
            baseR = mainR * (0.78f - l * 0.08f),
            time = fastPulse * speed * (1.0f + l * 0.22f),
            wobble = wobbleAmp * 1.25f,
            seed = l * 1.9f + 0.7f
        )
        drawPath(
            path = lobePath,
            brush = Brush.radialGradient(
                colors = listOf(
                    lobeColor.copy(alpha = (0.60f - l * 0.08f).coerceAtLeast(0.28f)),
                    secondaryColor.copy(alpha = 0.18f),
                    Color.Transparent
                ),
                center = Offset(lx - mainR * 0.12f, ly - mainR * 0.14f),
                radius = mainR * 0.94f
            )
        )
    }

    // 4. Sculpted glossy liquid-glass body
    drawPath(
        path = outerPath,
        brush = Brush.radialGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.80f),
                primaryColor.copy(alpha = 0.58f),
                secondaryColor.copy(alpha = 0.65f)
            ),
            center = Offset(center.x - mainR * 0.28f, center.y - mainR * 0.30f),
            radius = mainR * 1.38f
        )
    )

    // Satin iridescent rim highlight
    drawPath(
        path = outerPath,
        brush = Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.94f),
                primaryColor.copy(alpha = 0.78f),
                secondaryColor.copy(alpha = 0.88f)
            ),
            start = Offset(center.x - mainR, center.y - mainR),
            end = Offset(center.x + mainR, center.y + mainR)
        ),
        style = Stroke(width = if (compact) 1.6f else 2.6f)
    )

    // Specular glass highlight droplet at top-left
    val sheenOffset = Offset(center.x - mainR * 0.31f, center.y - mainR * 0.34f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.74f),
                accentColor.copy(alpha = 0.26f),
                Color.Transparent
            ),
            center = sheenOffset,
            radius = mainR * 0.42f
        ),
        radius = mainR * 0.42f,
        center = sheenOffset
    )

    // 5. Delicate orbiting 700 Fibonacci stardust particles tinted to mood colors
    if (!compact) {
        val rotY = phase * 0.85f + yawRad * 0.85f
        val rotX = sin(phase * 0.6f) * 0.20f + pitchRad * 0.6f
        val cosY = cos(rotY)
        val sinY = sin(rotY)
        val cosX = cos(rotX)
        val sinX = sin(rotX)
        val dustBaseR = mainR * 1.24f
        val dotBase = (baseRadius * 0.0112f).coerceIn(1.2f, 2.5f)

        for (i in points.indices) {
            val p = points[i]
            val swirl = sin(p.lat * 4f + fastPulse * 1.8f) * (0.025f + audioLevel * 0.08f)
            val r = 1f + swirl
            val x1 = p.x * r * cosY + p.z * r * sinY
            val z1 = -p.x * r * sinY + p.z * r * cosY
            val y2 = p.y * r * cosX - z1 * sinX
            val z2 = p.y * r * sinX + z1 * cosX

            val persp = 3.2f / (3.2f - z2)
            val sx = center.x + x1 * dustBaseR * persp
            val sy = center.y + y2 * dustBaseR * persp
            val depth = ((z2 + 1.2f) / 2.4f).coerceIn(0f, 1f)
            val isAccentNode = i % 7 == 0
            val alpha = if (isAccentNode) {
                (0.32f + depth * 0.56f).coerceIn(0.24f, 0.86f)
            } else {
                (0.07f + depth * 0.20f).coerceIn(0.05f, 0.28f)
            }
            val dotColor = when {
                i % 14 == 0 -> accentColor
                depth > 0.52f -> primaryColor
                else -> secondaryColor
            }
            val rPx = if (isAccentNode) dotBase * (0.68f + depth * 0.78f) else dotBase * 0.50f
            drawCircle(
                color = dotColor.copy(alpha = alpha),
                radius = rPx,
                center = Offset(sx, sy)
            )
        }
    }

    // 6. High-contrast ink color adapting smoothly to orb luminance
    val inkColor = if (primaryColor.luminance() > 0.26f || accentColor.luminance() > 0.45f) {
        Color(0xFF171226)
    } else {
        Color.White
    }

    // 7. TRUE 3D FRONT (Mood Emoji Face) vs CUTE 3D BACK (Silk Bow + Pearl Spine + Heart Charm)
    if (!isBackFacing && frontVisibility > 0.06f) {
        val faceOffsetX = sinYaw * mainR * 0.56f
        val faceOffsetY = (sin(pitchRad) * mainR * 0.28f).coerceIn(-mainR * 0.22f, mainR * 0.22f)
        val faceCenter = Offset(center.x + faceOffsetX, center.y + faceOffsetY - mainR * 0.02f)
        val horizScale = (0.36f + frontVisibility * 0.64f).coerceIn(0.36f, 1f)

        withTransform({
            scale(scaleX = horizScale, scaleY = 1f, pivot = faceCenter)
        }) {
            drawMoodEmojiFace(
                faceCenter = faceCenter,
                sphereR = mainR,
                fastPulse = fastPulse,
                audioLevel = audioLevel,
                state = state,
                mood = mood,
                eyeColor = inkColor,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                accentColor = accentColor,
                alphaMult = (frontVisibility * 1.4f).coerceIn(0f, 1f),
                compact = compact
            )
        }
    } else if (isBackFacing && backVisibility > 0.06f) {
        val backOffsetX = -sinYaw * mainR * 0.50f
        val backOffsetY = (sin(pitchRad) * mainR * 0.22f).coerceIn(-mainR * 0.18f, mainR * 0.18f)
        val backCenter = Offset(center.x + backOffsetX, center.y + backOffsetY)
        val horizScale = (0.36f + backVisibility * 0.64f).coerceIn(0.36f, 1f)

        withTransform({
            scale(scaleX = horizScale, scaleY = 1f, pivot = backCenter)
        }) {
            drawCuteOrbBack(
                backCenter = backCenter,
                sphereR = mainR,
                fastPulse = fastPulse,
                primaryColor = primaryColor,
                secondaryColor = secondaryColor,
                accentColor = accentColor,
                inkColor = inkColor,
                alphaMult = (backVisibility * 1.4f).coerceIn(0f, 1f),
                compact = compact
            )
        }
    }

    // 8. Cute Mood-Specific Floating Decor Particles around Anu!
    if (!compact) {
        drawMoodFloatingDecor(
            center = center,
            mainR = mainR,
            fastPulse = fastPulse,
            mood = mood,
            state = state,
            audioLevel = audioLevel,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            accentColor = accentColor
        )
    }
}

private fun DrawScope.drawCuteEarTufts(
    center: Offset,
    mainR: Float,
    fastPulse: Float,
    mood: OrbMood,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    isBack: Boolean,
    compact: Boolean
) {
    val earWiggle = sin(fastPulse * if (mood == OrbMood.EXCITED) 3.4f else 1.4f) * if (mood == OrbMood.SLEEPY) 2f else 5f
    val earBaseOffset = mainR * 0.54f
    val earBaseY = center.y - mainR * 0.72f
    val earW = mainR * 0.24f
    val earH = mainR * if (mood == OrbMood.LISTENING) 0.38f else 0.31f

    listOf(-1f, 1f).forEach { side ->
        val pivot = Offset(center.x + side * earBaseOffset, earBaseY)
        rotate(degrees = side * (22f + earWiggle), pivot = pivot) {
            val outerEar = Path().apply {
                moveTo(pivot.x - earW * 0.52f, pivot.y + earH * 0.16f)
                quadraticTo(pivot.x, pivot.y - earH * 1.1f, pivot.x + earW * 0.52f, pivot.y + earH * 0.16f)
                close()
            }
            drawPath(
                path = outerEar,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.92f), primaryColor.copy(alpha = 0.85f)),
                    startY = pivot.y - earH,
                    endY = pivot.y + earH * 0.2f
                )
            )
            drawPath(
                path = outerEar,
                color = secondaryColor.copy(alpha = 0.65f),
                style = Stroke(width = if (compact) 1.2f else 2f)
            )
            // Soft pink inner ear pad visible from front (muted from back)
            if (!isBack) {
                val innerEar = Path().apply {
                    moveTo(pivot.x - earW * 0.26f, pivot.y + earH * 0.08f)
                    quadraticTo(pivot.x, pivot.y - earH * 0.68f, pivot.x + earW * 0.26f, pivot.y + earH * 0.08f)
                    close()
                }
                drawPath(
                    path = innerEar,
                    color = Color(0xFFFFA6C9).copy(alpha = 0.68f)
                )
            }
        }
    }
}

private fun DrawScope.drawCuteWings(
    center: Offset,
    mainR: Float,
    flapDeg: Float,
    alpha: Float,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    backProminent: Boolean
) {
    val scale = if (backProminent) 1.16f else 0.92f
    listOf(-1f, 1f).forEach { side ->
        val root = Offset(center.x + side * mainR * 0.82f, center.y + mainR * 0.06f)
        rotate(degrees = side * (16f + flapDeg), pivot = root) {
            val wing = Path().apply {
                moveTo(root.x, root.y - mainR * 0.06f)
                cubicTo(
                    root.x + side * mainR * 0.42f * scale, root.y - mainR * 0.56f * scale,
                    root.x + side * mainR * 0.72f * scale, root.y - mainR * 0.14f * scale,
                    root.x + side * mainR * 0.46f * scale, root.y + mainR * 0.12f * scale
                )
                cubicTo(
                    root.x + side * mainR * 0.52f * scale, root.y + mainR * 0.36f * scale,
                    root.x + side * mainR * 0.20f * scale, root.y + mainR * 0.38f * scale,
                    root.x, root.y + mainR * 0.16f * scale
                )
                close()
            }
            drawPath(
                path = wing,
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha * 0.88f),
                        accentColor.copy(alpha = alpha * 0.66f),
                        primaryColor.copy(alpha = alpha * 0.36f)
                    ),
                    center = Offset(root.x + side * mainR * 0.25f, root.y - mainR * 0.08f),
                    radius = mainR * 0.68f * scale
                )
            )
            drawPath(
                path = wing,
                color = secondaryColor.copy(alpha = alpha * 0.55f),
                style = Stroke(width = 1.6f)
            )
        }
    }
}

/**
 * Super cute back design shown when Anu is rotated around 180° (drag or spin pill):
 * Silk glowing ribbon bow + swaying tails + tiny iridescent pearl spine + heart charm.
 */
private fun DrawScope.drawCuteOrbBack(
    backCenter: Offset,
    sphereR: Float,
    fastPulse: Float,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    inkColor: Color,
    alphaMult: Float,
    compact: Boolean
) {
    val sway = sin(fastPulse * 1.8f) * 6f
    val bowCenter = Offset(backCenter.x, backCenter.y - sphereR * 0.08f)
    val bowLoopW = sphereR * 0.34f
    val bowLoopH = sphereR * 0.24f

    // Swaying ribbon tails
    if (!compact) {
        listOf(-1f, 1f).forEach { side ->
            rotate(degrees = side * 14f + sway * 0.5f, pivot = bowCenter) {
                val tail = Path().apply {
                    moveTo(bowCenter.x + side * sphereR * 0.04f, bowCenter.y + sphereR * 0.04f)
                    quadraticTo(
                        bowCenter.x + side * sphereR * 0.22f,
                        bowCenter.y + sphereR * 0.30f,
                        bowCenter.x + side * sphereR * 0.14f,
                        bowCenter.y + sphereR * 0.44f
                    )
                    lineTo(bowCenter.x + side * sphereR * 0.05f, bowCenter.y + sphereR * 0.37f)
                    lineTo(bowCenter.x + side * sphereR * 0.01f, bowCenter.y + sphereR * 0.44f)
                    quadraticTo(
                        bowCenter.x + side * sphereR * 0.06f,
                        bowCenter.y + sphereR * 0.22f,
                        bowCenter.x,
                        bowCenter.y + sphereR * 0.04f
                    )
                    close()
                }
                drawPath(
                    path = tail,
                    color = Color(0xFFFF85B3).copy(alpha = 0.85f * alphaMult)
                )
            }
        }
    }

    // Left & right puffy silk ribbon bow loops
    listOf(-1f, 1f).forEach { side ->
        rotate(degrees = side * (-12f + sway * 0.4f), pivot = bowCenter) {
            val loopPath = Path().apply {
                moveTo(bowCenter.x, bowCenter.y)
                cubicTo(
                    bowCenter.x + side * bowLoopW * 0.8f, bowCenter.y - bowLoopH * 1.1f,
                    bowCenter.x + side * bowLoopW * 1.2f, bowCenter.y - bowLoopH * 0.2f,
                    bowCenter.x + side * bowLoopW * 1.0f, bowCenter.y + bowLoopH * 0.45f
                )
                cubicTo(
                    bowCenter.x + side * bowLoopW * 0.72f, bowCenter.y + bowLoopH * 0.95f,
                    bowCenter.x + side * bowLoopW * 0.2f, bowCenter.y + bowLoopH * 0.3f,
                    bowCenter.x, bowCenter.y
                )
                close()
            }
            drawPath(
                path = loopPath,
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFC1DC).copy(alpha = 0.96f * alphaMult),
                        Color(0xFFFF75A0).copy(alpha = 0.92f * alphaMult),
                        secondaryColor.copy(alpha = 0.78f * alphaMult)
                    ),
                    center = Offset(bowCenter.x + side * bowLoopW * 0.45f, bowCenter.y - bowLoopH * 0.1f),
                    radius = bowLoopW * 1.1f
                )
            )
            drawPath(
                path = loopPath,
                color = Color.White.copy(alpha = 0.55f * alphaMult),
                style = Stroke(width = if (compact) 1.2f else 2f)
            )
        }
    }

    // Cute pearl knot center of the bow
    val knotR = sphereR * 0.095f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.98f * alphaMult), accentColor.copy(alpha = 0.9f * alphaMult)),
            center = Offset(bowCenter.x - knotR * 0.3f, bowCenter.y - knotR * 0.3f),
            radius = knotR * 1.4f
        ),
        radius = knotR,
        center = bowCenter
    )
    drawCircle(
        color = primaryColor.copy(alpha = 0.55f * alphaMult),
        radius = knotR,
        center = bowCenter,
        style = Stroke(width = 1.6f)
    )

    // Tiny glowing heart charm tucked gently below the bow + pearl spine dots
    if (!compact) {
        val charmCenter = Offset(backCenter.x, backCenter.y + sphereR * 0.30f)
        val heartPulse = 1f + sin(fastPulse * 3.0f) * 0.10f
        drawHeart(
            center = charmCenter,
            size = sphereR * 0.13f * heartPulse,
            color = Color(0xFFFF5C97).copy(alpha = 0.90f * alphaMult)
        )
        drawHeart(
            center = charmCenter,
            size = sphereR * 0.055f * heartPulse,
            color = Color.White.copy(alpha = 0.72f * alphaMult)
        )

        // Delicate pearl shimmer dots along bottom curve
        listOf(-0.24f, -0.12f, 0.12f, 0.24f).forEach { dx ->
            val py = backCenter.y + sphereR * (0.48f - abs(dx) * 0.22f)
            drawCircle(
                color = Color.White.copy(alpha = 0.62f * alphaMult),
                radius = sphereR * 0.025f,
                center = Offset(backCenter.x + sphereR * dx, py)
            )
        }
    } else {
        drawHeart(
            center = Offset(backCenter.x, backCenter.y + sphereR * 0.24f),
            size = sphereR * 0.15f,
            color = inkColor.copy(alpha = 0.35f * alphaMult)
        )
    }
}

/**
 * 8 unmistakably distinct, expressive emoji-style animated faces rendered directly inside Anu's 3D orb!
 */
private fun DrawScope.drawMoodEmojiFace(
    faceCenter: Offset,
    sphereR: Float,
    fastPulse: Float,
    audioLevel: Float,
    state: OrbVisualState,
    mood: OrbMood,
    eyeColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    alphaMult: Float,
    compact: Boolean
) {
    val blinkCycle = (fastPulse / (2f * PI.toFloat()))
    val isBlinking = state != OrbVisualState.SPEAKING &&
        mood != OrbMood.SLEEPY &&
        mood != OrbMood.CALM &&
        mood != OrbMood.CARING &&
        mood != OrbMood.EXCITED &&
        blinkCycle > 0.88f && blinkCycle < 0.96f

    val idleLookX = sin(fastPulse * 0.45f) * sphereR * 0.032f
    val idleLookY = cos(fastPulse * 0.38f) * sphereR * 0.020f
    val fc = Offset(faceCenter.x + idleLookX, faceCenter.y + idleLookY)

    val eyeSpacing = sphereR * 0.27f
    val eyeStroke = max(2.8f, sphereR * 0.052f)
    val tiltDeg = when {
        mood == OrbMood.THINKING || state == OrbVisualState.THINKING -> -8f + sin(fastPulse * 1.4f) * 5f
        mood == OrbMood.EXCITED -> sin(fastPulse * 2.5f) * 5.5f
        mood == OrbMood.LISTENING || state == OrbVisualState.LISTENING -> sin(fastPulse * 0.9f) * 5.5f
        mood == OrbMood.CARING -> sin(fastPulse * 1.2f) * 4f
        else -> sin(fastPulse * 0.55f) * 2.5f
    }

    val effectiveMood = when {
        state == OrbVisualState.ERROR -> OrbMood.SLEEPY
        state == OrbVisualState.SPEAKING && mood == OrbMood.CALM -> OrbMood.HAPPY
        else -> mood
    }

    rotate(degrees = tiltDeg, pivot = fc) {
        // Warm rosy cute blush cheeks for most happy/warm moods
        if (effectiveMood in listOf(OrbMood.HAPPY, OrbMood.CARING, OrbMood.EXCITED, OrbMood.CALM, OrbMood.LISTENING)) {
            val cheekR = sphereR * if (effectiveMood == OrbMood.CARING) 0.115f else 0.092f
            val cheekY = fc.y + sphereR * 0.12f
            val blushAlpha = when (effectiveMood) {
                OrbMood.CARING -> 0.52f
                OrbMood.EXCITED, OrbMood.HAPPY -> 0.40f
                else -> 0.24f
            } * alphaMult
            listOf(-eyeSpacing * 1.28f, eyeSpacing * 1.28f).forEach { dx ->
                drawOval(
                    color = Color(0xFFFF6CA0).copy(alpha = blushAlpha),
                    topLeft = Offset(fc.x + dx - cheekR, cheekY - cheekR * 0.54f),
                    size = Size(cheekR * 2f, cheekR * 1.08f)
                )
            }
        }

        // Render unmistakably distinct eyes for each of the 8 moods
        when (effectiveMood) {
            OrbMood.CARING -> {
                // Beating pink heart eyes (🥰)
                val heartScale = 1f + sin(fastPulse * 3.2f) * 0.11f
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    drawHeart(
                        center = Offset(fc.x + dx, fc.y - sphereR * 0.01f),
                        size = sphereR * 0.165f * heartScale,
                        color = Color(0xFFFF3D81).copy(alpha = 0.94f * alphaMult)
                    )
                    if (!compact) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.72f * alphaMult),
                            radius = sphereR * 0.025f,
                            center = Offset(fc.x + dx - sphereR * 0.045f, fc.y - sphereR * 0.06f)
                        )
                    }
                }
            }

            OrbMood.EXCITED -> {
                // Sparkling 4-point star eyes (✨🤩)
                val starScale = 1f + sin(fastPulse * 4.0f) * 0.12f
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    rotate(degrees = sin(fastPulse * 2.5f + dx) * 14f, pivot = Offset(fc.x + dx, fc.y)) {
                        drawFourPointStar(
                            center = Offset(fc.x + dx, fc.y),
                            radius = sphereR * 0.16f * starScale,
                            color = Color(0xFFFFB703).copy(alpha = 0.98f * alphaMult)
                        )
                        drawFourPointStar(
                            center = Offset(fc.x + dx, fc.y),
                            radius = sphereR * 0.07f * starScale,
                            color = Color.White.copy(alpha = 0.92f * alphaMult)
                        )
                    }
                }
            }

            OrbMood.HAPPY -> {
                // Joyful curved smiling eyes (^ ^)
                val arcW = sphereR * 0.21f
                val arcH = sphereR * (0.13f + audioLevel * 0.05f)
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    val ex = fc.x + dx
                    val ey = fc.y + arcH * 0.30f
                    val arc = Path().apply {
                        moveTo(ex - arcW * 0.5f, ey)
                        quadraticTo(ex, ey - arcH * 1.15f, ex + arcW * 0.5f, ey)
                    }
                    drawPath(
                        path = arc,
                        color = eyeColor.copy(alpha = 0.92f * alphaMult),
                        style = Stroke(width = eyeStroke, cap = StrokeCap.Round)
                    )
                }
            }

            OrbMood.CALM -> {
                // Peaceful softly closed zen downward arcs (︶ ︶ / 😌)
                val arcW = sphereR * 0.20f
                val arcH = sphereR * 0.095f
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    val ex = fc.x + dx
                    val ey = fc.y - arcH * 0.1f
                    val arc = Path().apply {
                        moveTo(ex - arcW * 0.5f, ey)
                        quadraticTo(ex, ey + arcH * 1.1f, ex + arcW * 0.5f, ey)
                    }
                    drawPath(
                        path = arc,
                        color = eyeColor.copy(alpha = 0.86f * alphaMult),
                        style = Stroke(width = eyeStroke * 0.92f, cap = StrokeCap.Round)
                    )
                }
            }

            OrbMood.SLEEPY -> {
                // Drowsy peaceful flat half-closed eyes (─ ─ / 😴)
                val lineW = sphereR * 0.19f
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    val ex = fc.x + dx
                    val ey = fc.y + sphereR * 0.02f
                    val droop = Path().apply {
                        moveTo(ex - lineW * 0.5f, ey - sphereR * 0.015f)
                        quadraticTo(ex, ey + sphereR * 0.035f, ex + lineW * 0.5f, ey - sphereR * 0.015f)
                    }
                    drawPath(
                        path = droop,
                        color = eyeColor.copy(alpha = 0.78f * alphaMult),
                        style = Stroke(width = eyeStroke * 0.85f, cap = StrokeCap.Round)
                    )
                }
            }

            OrbMood.THINKING -> {
                // Curious side-glancing eyes + asymmetrical raised eyebrow (🤔)
                val eyeR = sphereR * 0.095f
                val glanceX = sin(fastPulse * 0.9f) * sphereR * 0.04f + sphereR * 0.035f
                val glanceY = -sphereR * 0.045f
                listOf(-eyeSpacing, eyeSpacing).forEachIndexed { idx, dx ->
                    val ex = fc.x + dx
                    val ey = fc.y
                    if (!isBlinking) {
                        drawCircle(
                            color = eyeColor.copy(alpha = 0.90f * alphaMult),
                            radius = eyeR,
                            center = Offset(ex + glanceX, ey + glanceY)
                        )
                        if (!compact) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.88f * alphaMult),
                                radius = eyeR * 0.30f,
                                center = Offset(ex + glanceX - eyeR * 0.28f, ey + glanceY - eyeR * 0.28f)
                            )
                        }
                    } else {
                        drawLine(
                            color = eyeColor.copy(alpha = 0.88f * alphaMult),
                            start = Offset(ex - eyeR, ey),
                            end = Offset(ex + eyeR, ey),
                            strokeWidth = eyeStroke * 0.8f,
                            cap = StrokeCap.Round
                        )
                    }
                    // Asymmetric eyebrow: left tilted down, right raised curiously!
                    val browY = if (idx == 0) ey - sphereR * 0.16f else ey - sphereR * 0.22f
                    val browPath = Path().apply {
                        if (idx == 0) {
                            moveTo(ex - eyeR * 0.9f, browY - sphereR * 0.02f)
                            quadraticTo(ex, browY + sphereR * 0.02f, ex + eyeR * 0.9f, browY + sphereR * 0.03f)
                        } else {
                            moveTo(ex - eyeR * 0.9f, browY + sphereR * 0.02f)
                            quadraticTo(ex, browY - sphereR * 0.05f, ex + eyeR * 0.9f, browY + sphereR * 0.01f)
                        }
                    }
                    drawPath(
                        path = browPath,
                        color = eyeColor.copy(alpha = 0.78f * alphaMult),
                        style = Stroke(width = max(2f, sphereR * 0.032f), cap = StrokeCap.Round)
                    )
                }
            }

            OrbMood.FOCUS -> {
                // Cool cute translucent coding visor / glasses + crisp focused eyes (💻😎)
                val eyeW = sphereR * 0.115f
                val eyeH = sphereR * (if (isBlinking) 0.04f else 0.135f)
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    drawRoundRect(
                        color = eyeColor.copy(alpha = 0.92f * alphaMult),
                        topLeft = Offset(fc.x + dx - eyeW * 0.5f, fc.y - eyeH * 0.5f),
                        size = Size(eyeW, eyeH),
                        cornerRadius = CornerRadius(eyeW * 0.45f, eyeW * 0.45f)
                    )
                }
                if (!compact) {
                    val lensW = sphereR * 0.30f
                    val lensH = sphereR * 0.20f
                    listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.18f * alphaMult),
                            topLeft = Offset(fc.x + dx - lensW * 0.5f, fc.y - lensH * 0.5f),
                            size = Size(lensW, lensH),
                            cornerRadius = CornerRadius(sphereR * 0.06f, sphereR * 0.06f)
                        )
                        drawRoundRect(
                            color = eyeColor.copy(alpha = 0.72f * alphaMult),
                            topLeft = Offset(fc.x + dx - lensW * 0.5f, fc.y - lensH * 0.5f),
                            size = Size(lensW, lensH),
                            cornerRadius = CornerRadius(sphereR * 0.06f, sphereR * 0.06f),
                            style = Stroke(width = max(2f, sphereR * 0.028f))
                        )
                    }
                    // Tiny glasses bridge
                    drawLine(
                        color = eyeColor.copy(alpha = 0.76f * alphaMult),
                        start = Offset(fc.x - eyeSpacing + lensW * 0.5f, fc.y - sphereR * 0.02f),
                        end = Offset(fc.x + eyeSpacing - lensW * 0.5f, fc.y - sphereR * 0.02f),
                        strokeWidth = max(2f, sphereR * 0.028f),
                        cap = StrokeCap.Round
                    )
                }
            }

            OrbMood.LISTENING -> {
                // Big curious glossy wide eyes with double sparkles (👂)
                val eyeW = sphereR * 0.135f
                val eyeH = sphereR * (if (isBlinking) 0.04f else 0.23f + audioLevel * 0.06f)
                listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                    val topLeft = Offset(fc.x + dx - eyeW * 0.5f, fc.y - eyeH * 0.5f)
                    drawRoundRect(
                        color = eyeColor.copy(alpha = 0.92f * alphaMult),
                        topLeft = topLeft,
                        size = Size(eyeW, eyeH),
                        cornerRadius = CornerRadius(eyeW * 0.5f, eyeW * 0.5f)
                    )
                    if (!compact && !isBlinking) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.92f * alphaMult),
                            radius = eyeW * 0.26f,
                            center = Offset(topLeft.x + eyeW * 0.34f, topLeft.y + eyeH * 0.26f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.72f * alphaMult),
                            radius = eyeW * 0.13f,
                            center = Offset(topLeft.x + eyeW * 0.66f, topLeft.y + eyeH * 0.68f)
                        )
                    }
                    // Tiny gentle curious raised eyebrows
                    if (!compact) {
                        drawArc(
                            color = eyeColor.copy(alpha = 0.58f * alphaMult),
                            startAngle = 205f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = Offset(fc.x + dx - eyeW * 0.95f, fc.y - eyeH * 0.95f),
                            size = Size(eyeW * 1.9f, eyeW * 0.9f),
                            style = Stroke(width = max(1.8f, sphereR * 0.025f), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Distinct cute mouth matching EVERY mood!
        if (!compact) {
            val mouthY = fc.y + sphereR * 0.18f
            val mouthStroke = max(2.2f, sphereR * 0.032f)
            when (effectiveMood) {
                OrbMood.EXCITED -> {
                    // Big cheerful open "D" laugh mouth!
                    val mw = sphereR * (0.20f + audioLevel * 0.08f)
                    val mh = sphereR * (0.14f + audioLevel * 0.06f)
                    val mouth = Path().apply {
                        moveTo(fc.x - mw * 0.5f, mouthY - mh * 0.18f)
                        lineTo(fc.x + mw * 0.5f, mouthY - mh * 0.18f)
                        quadraticTo(fc.x + mw * 0.45f, mouthY + mh * 0.9f, fc.x, mouthY + mh * 0.9f)
                        quadraticTo(fc.x - mw * 0.45f, mouthY + mh * 0.9f, fc.x - mw * 0.5f, mouthY - mh * 0.18f)
                        close()
                    }
                    drawPath(path = mouth, color = eyeColor.copy(alpha = 0.85f * alphaMult))
                    // Cute pink tongue peek inside!
                    drawOval(
                        color = Color(0xFFFF6B9D).copy(alpha = 0.88f * alphaMult),
                        topLeft = Offset(fc.x - mw * 0.25f, mouthY + mh * 0.26f),
                        size = Size(mw * 0.50f, mh * 0.48f)
                    )
                }

                OrbMood.CARING -> {
                    // Super sweet shy double-curve cat smile (`w` / `‿‿`)
                    val mw = sphereR * 0.17f
                    val mh = sphereR * 0.055f
                    val catSmile = Path().apply {
                        moveTo(fc.x - mw * 0.5f, mouthY)
                        quadraticTo(fc.x - mw * 0.25f, mouthY + mh * 1.4f, fc.x, mouthY + mh * 0.2f)
                        quadraticTo(fc.x + mw * 0.25f, mouthY + mh * 1.4f, fc.x + mw * 0.5f, mouthY)
                    }
                    drawPath(
                        path = catSmile,
                        color = eyeColor.copy(alpha = 0.80f * alphaMult),
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                    )
                }

                OrbMood.LISTENING -> {
                    // Adorable small curious "o" mouth pulsing slightly with voice!
                    val oR = sphereR * (0.044f + audioLevel * 0.042f)
                    drawCircle(
                        color = eyeColor.copy(alpha = 0.78f * alphaMult),
                        radius = oR,
                        center = Offset(fc.x, mouthY + sphereR * 0.01f),
                        style = Stroke(width = mouthStroke)
                    )
                }

                OrbMood.SLEEPY -> {
                    // Gentle tiny peaceful breathing "o"
                    val zBreath = 1f + sin(fastPulse * 1.1f) * 0.22f
                    drawCircle(
                        color = eyeColor.copy(alpha = 0.62f * alphaMult),
                        radius = sphereR * 0.036f * zBreath,
                        center = Offset(fc.x, mouthY + sphereR * 0.02f),
                        style = Stroke(width = mouthStroke * 0.85f)
                    )
                }

                OrbMood.THINKING -> {
                    // Cute tilted thoughtful little line/smirk
                    drawLine(
                        color = eyeColor.copy(alpha = 0.78f * alphaMult),
                        start = Offset(fc.x - sphereR * 0.07f, mouthY + sphereR * 0.02f),
                        end = Offset(fc.x + sphereR * 0.08f, mouthY - sphereR * 0.02f),
                        strokeWidth = mouthStroke,
                        cap = StrokeCap.Round
                    )
                }

                OrbMood.FOCUS -> {
                    // Calm confident subtle smirk
                    val mw = sphereR * 0.14f
                    val smirk = Path().apply {
                        moveTo(fc.x - mw * 0.4f, mouthY + sphereR * 0.01f)
                        quadraticTo(fc.x + mw * 0.1f, mouthY + sphereR * 0.045f, fc.x + mw * 0.52f, mouthY - sphereR * 0.02f)
                    }
                    drawPath(
                        path = smirk,
                        color = eyeColor.copy(alpha = 0.80f * alphaMult),
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                    )
                }

                OrbMood.HAPPY, OrbMood.CALM -> {
                    val mw = sphereR * (if (effectiveMood == OrbMood.HAPPY) 0.19f else 0.14f) +
                        if (state == OrbVisualState.SPEAKING) audioLevel * sphereR * 0.10f else 0f
                    val depth = sphereR * (if (effectiveMood == OrbMood.HAPPY) 0.092f else 0.055f) +
                        if (state == OrbVisualState.SPEAKING) audioLevel * sphereR * 0.06f else 0f
                    val smile = Path().apply {
                        moveTo(fc.x - mw * 0.5f, mouthY)
                        quadraticTo(fc.x, mouthY + depth, fc.x + mw * 0.5f, mouthY)
                    }
                    drawPath(
                        path = smile,
                        color = eyeColor.copy(alpha = 0.82f * alphaMult),
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawMoodFloatingDecor(
    center: Offset,
    mainR: Float,
    fastPulse: Float,
    mood: OrbMood,
    state: OrbVisualState,
    audioLevel: Float,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color
) {
    val cycle = (fastPulse / (2f * PI.toFloat()))
    when (mood) {
        OrbMood.CARING -> {
            // Rising mini cute floating hearts around Anu
            for (i in 0..3) {
                val t = (cycle + i * 0.25f) % 1f
                val angle = -2.3f + i * 1.45f
                val hx = center.x + cos(angle) * mainR * (1.10f + sin(fastPulse + i) * 0.08f)
                val hy = center.y + mainR * 0.25f - t * mainR * 1.35f
                val alpha = (sin(t * PI.toFloat()) * 0.88f).coerceIn(0f, 0.9f)
                drawHeart(
                    center = Offset(hx, hy),
                    size = mainR * (0.065f + (i % 2) * 0.025f),
                    color = (if (i % 2 == 0) Color(0xFFFF5C97) else primaryColor).copy(alpha = alpha)
                )
            }
        }

        OrbMood.EXCITED, OrbMood.HAPPY -> {
            val count = if (mood == OrbMood.EXCITED) 5 else 3
            for (s in 0 until count) {
                val a = fastPulse * 0.35f + s * (2f * PI.toFloat() / count)
                val dist = mainR * (1.22f + sin(fastPulse * 2f + s) * 0.08f)
                val spCenter = Offset(center.x + cos(a) * dist, center.y + sin(a) * dist * 0.82f)
                val spSize = mainR * (0.055f + (sin(fastPulse * 3.5f + s * 1.7f) * 0.5f + 0.5f) * 0.038f)
                drawFourPointStar(
                    center = spCenter,
                    radius = spSize,
                    color = (if (s % 2 == 0) accentColor else primaryColor).copy(alpha = 0.90f)
                )
            }
        }

        OrbMood.THINKING -> {
            // 3 cute ascending thought bubbles on the top-right
            listOf(
                Triple(0.86f, -0.78f, 0.045f),
                Triple(1.02f, -0.96f, 0.068f),
                Triple(1.22f, -1.14f, 0.092f)
            ).forEachIndexed { idx, (dx, dy, rFrac) ->
                val bob = sin(fastPulse * 2.2f + idx * 0.9f) * mainR * 0.035f
                drawCircle(
                    color = accentColor.copy(alpha = 0.65f + idx * 0.1f),
                    radius = mainR * rFrac,
                    center = Offset(center.x + mainR * dx, center.y + mainR * dy + bob)
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.7f),
                    radius = mainR * rFrac,
                    center = Offset(center.x + mainR * dx, center.y + mainR * dy + bob),
                    style = Stroke(width = 1.4f)
                )
            }
        }

        OrbMood.SLEEPY -> {
            // Cute floating "Z" symbols drifting up diagonally!
            for (i in 0..2) {
                val t = (cycle + i * 0.33f) % 1f
                val zx = center.x + mainR * (0.58f + t * 0.58f)
                val zy = center.y - mainR * (0.52f + t * 0.62f)
                val zSize = mainR * (0.065f + t * 0.045f)
                val alpha = (sin(t * PI.toFloat()) * 0.85f).coerceIn(0f, 0.85f)
                val zPath = Path().apply {
                    moveTo(zx - zSize, zy - zSize)
                    lineTo(zx + zSize, zy - zSize)
                    lineTo(zx - zSize, zy + zSize)
                    lineTo(zx + zSize, zy + zSize)
                }
                drawPath(
                    path = zPath,
                    color = accentColor.copy(alpha = alpha),
                    style = Stroke(width = max(2f, zSize * 0.34f), cap = StrokeCap.Round)
                )
            }
        }

        OrbMood.CALM -> {
            // Peaceful floating translucent zen bubbles
            for (i in 0..3) {
                val t = (cycle + i * 0.25f) % 1f
                val bx = center.x + cos(i * 1.9f + fastPulse * 0.4f) * mainR * 1.24f
                val by = center.y + mainR * 0.65f - t * mainR * 1.55f
                val alpha = (sin(t * PI.toFloat()) * 0.55f).coerceIn(0f, 0.55f)
                val br = mainR * (0.042f + (i % 2) * 0.025f)
                drawCircle(
                    color = accentColor.copy(alpha = alpha * 0.45f),
                    radius = br,
                    center = Offset(bx, by)
                )
                drawCircle(
                    color = primaryColor.copy(alpha = alpha),
                    radius = br,
                    center = Offset(bx, by),
                    style = Stroke(width = 1.3f)
                )
            }
        }

        OrbMood.LISTENING -> {
            // Cute pulsing sound arcs flanking left & right
            val amp = 1f + audioLevel * 0.35f
            listOf(-1f, 1f).forEach { side ->
                for (arcIdx in 0..1) {
                    val rr = mainR * (1.14f + arcIdx * 0.14f) * amp
                    val startA = if (side < 0) 152f else -28f
                    drawArc(
                        color = (if (arcIdx == 0) primaryColor else secondaryColor)
                            .copy(alpha = (0.58f - arcIdx * 0.20f) + audioLevel * 0.25f),
                        startAngle = startA,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(center.x - rr, center.y - rr),
                        size = Size(rr * 2f, rr * 2f),
                        style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                    )
                }
            }
        }

        OrbMood.FOCUS -> {
            // Crisp orbiting diamond nodes
            for (i in 0..3) {
                val a = fastPulse * 0.55f + i * (PI.toFloat() * 0.5f)
                val rx = center.x + cos(a) * mainR * 1.24f
                val ry = center.y + sin(a) * mainR * 0.45f
                drawFourPointStar(
                    center = Offset(rx, ry),
                    radius = mainR * 0.05f,
                    color = (if (i % 2 == 0) primaryColor else secondaryColor).copy(alpha = 0.85f)
                )
            }
        }
    }
    // Gentle unused warning guard for state reactivity
    if (state == OrbVisualState.SPEAKING) {
        drawCircle(
            color = accentColor.copy(alpha = 0.14f + audioLevel * 0.16f),
            radius = mainR * (1.02f + audioLevel * 0.06f),
            center = center,
            style = Stroke(width = 1.4f)
        )
    }
}

private fun DrawScope.drawHeart(center: Offset, size: Float, color: Color) {
    val path = Path().apply {
        val topY = center.y - size * 0.35f
        moveTo(center.x, center.y + size * 0.88f)
        cubicTo(
            center.x - size * 1.25f, center.y + size * 0.08f,
            center.x - size * 1.05f, topY - size * 0.55f,
            center.x, topY + size * 0.18f
        )
        cubicTo(
            center.x + size * 1.05f, topY - size * 0.55f,
            center.x + size * 1.25f, center.y + size * 0.08f,
            center.x, center.y + size * 0.88f
        )
        close()
    }
    drawPath(path = path, color = color)
}

private fun DrawScope.drawFourPointStar(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.30f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}

private fun buildLiquidBlobPath(
    cx: Float,
    cy: Float,
    baseR: Float,
    time: Float,
    wobble: Float,
    seed: Float
): Path {
    val segments = 36
    val pts = Array(segments) { idx ->
        val angle = (idx.toFloat() / segments.toFloat()) * (2f * PI.toFloat())
        val wave1 = sin(angle * 3f + time * 1.6f + seed) * 0.55f
        val wave2 = cos(angle * 5f - time * 1.25f + seed * 1.3f) * 0.30f
        val wave3 = sin(angle * 2f - time * 0.9f + seed * 0.6f) * 0.15f
        val r = baseR * (1f + wobble * (wave1 + wave2 + wave3))
        Offset(cx + cos(angle) * r, cy + sin(angle) * r)
    }

    val path = Path()
    val firstMid = midpoint(pts[segments - 1], pts[0])
    path.moveTo(firstMid.x, firstMid.y)
    for (i in 0 until segments) {
        val curr = pts[i]
        val next = pts[(i + 1) % segments]
        val mid = midpoint(curr, next)
        path.quadraticTo(curr.x, curr.y, mid.x, mid.y)
    }
    path.close()
    return path
}

private fun midpoint(a: Offset, b: Offset): Offset = Offset((a.x + b.x) * 0.5f, (a.y + b.y) * 0.5f)
