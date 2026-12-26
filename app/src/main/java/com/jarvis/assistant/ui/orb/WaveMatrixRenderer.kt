package com.jarvis.assistant.ui.orb

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Organized, aligned UV dot node for the sculpted 3D silk halftone wave sphere.
 * Keeping rows strictly aligned (never staggered) makes parallel rows bend together
 * like real woven luminous silk strands over sweeping 3D hills and canyons.
 */
internal class WaveDotNode(
    val phi: Float,
    val theta: Float,
    val sinPhi: Float,
    val cosPhi: Float,
    val cosTheta: Float,
    val sinTheta: Float,
    val ringIdx: Int,
    val colIdx: Int,
    val shell: Int
)

private const val PRIMARY_RINGS = 58
private const val PRIMARY_COLS = 84
private const val MAX_WAVE_NODES = (PRIMARY_RINGS - 1) * PRIMARY_COLS

/**
 * Builds one ultra-crisp, perfectly aligned parametric UV grid (~4,788 nodes) so
 * parallel rows compress along steep wave walls and fan across smooth crests —
 * recreating the unmistakable moiré silk halftone sculpture from the reference.
 */
internal fun generateWaveMatrixNodes(): List<WaveDotNode> {
    val list = ArrayList<WaveDotNode>(MAX_WAVE_NODES)
    for (r in 1 until PRIMARY_RINGS) {
        // Cosine-biased spacing avoids pole pinching and keeps sleek parallel density everywhere
        val u = r.toFloat() / PRIMARY_RINGS.toFloat()
        val phi = (0.09f + u * 0.82f) * PI.toFloat()
        val sinP = sin(phi)
        val cosP = cos(phi)
        for (c in 0 until PRIMARY_COLS) {
            val theta = (c.toFloat() / PRIMARY_COLS.toFloat()) * (2.0 * PI).toFloat()
            list.add(
                WaveDotNode(
                    phi = phi,
                    theta = theta,
                    sinPhi = sinP,
                    cosPhi = cosP,
                    cosTheta = cos(theta),
                    sinTheta = sin(theta),
                    ringIdx = r - 1,
                    colIdx = c,
                    shell = 0
                )
            )
        }
    }
    return list
}

// Reference screenshot exact plasma lighting palette
private val DeepVelvet = Color(0xFF06030C)
private val RimCobalt = Color(0xFF3B82F6)
private val RimIndigo = Color(0xFF6366F1)
private val RimViolet = Color(0xFF9333EA)
private val RimMagenta = Color(0xFFE040FB)
private val RimHotPink = Color(0xFFFF2E93)
private val RimCoral = Color(0xFFFF6A3D)
private val RimAmber = Color(0xFFFFB703)
private val RimGoldHot = Color(0xFFFFF0A6)

internal class WaveMatrixBuffers(nodeCount: Int) {
    val sx = FloatArray(nodeCount)
    val sy = FloatArray(nodeCount)
    val zDepth = FloatArray(nodeCount)
    val shade = FloatArray(nodeCount)
    val colorR = FloatArray(nodeCount)
    val colorG = FloatArray(nodeCount)
    val colorB = FloatArray(nodeCount)
    val dotSize = FloatArray(nodeCount)
    val visible = BooleanArray(nodeCount)
    val glowEdge = BooleanArray(nodeCount)
    val ringContourX = FloatArray(PRIMARY_COLS + 1)
    val ringContourY = FloatArray(PRIMARY_COLS + 1)
}

/**
 * Evaluates the smooth, sculptural 3D displacement field.
 * Uses only broad, low-frequency harmonic swells so ridges look like flowing folded liquid silk
 * (not jagged static noise!).
 */
private fun waveDisplacement(
    ux: Float,
    uy: Float,
    uz: Float,
    t: Float,
    amp: Float
): Float {
    // Broad diagonal twisted silk lobes
    val s1 = sin(ux * 2.55f + uy * 2.15f + uz * 1.45f + t * 0.72f)
    val s2 = cos(ux * 1.95f - uy * 2.65f + uz * 2.25f - t * 0.56f)
    // Secondary sweeping pleats that bend the parallel dot ribbons gracefully
    val s3 = sin((ux * 3.8f - uz * 3.1f) + s2 * 1.15f + t * 0.90f)
    val s4 = cos((uy * 3.4f + ux * 1.8f) + s1 * 0.95f - t * 0.65f)
    // Smooth domain-warped sculpting
    return (0.145f * s1 + 0.125f * s2 + 0.068f * s3 + 0.052f * s4) * amp
}

/**
 * Renders the sculpted 3D iridescent silk-ribbon halftone wave sphere with:
 * - True finite-difference 3D surface normals (real curved fold lighting!)
 * - Opaque deep velvety black inner core silhouette so front ribbons pop with razor clarity
 * - Soft blurred luminous neon fold wash underneath the sharp dots
 * - ~4,800 strictly aligned meridian dots with additive [BlendMode.Plus] photon glow
 * - Warm gold/orange upper-left & bottom-right rims, electric magenta/violet side pleats,
 *   and cool cobalt/indigo inner valleys — faithfully matching the reference visual
 */
internal fun DrawScope.drawWaveMatrixOrb(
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
    moodPrimary: Color,
    moodSecondary: Color,
    moodAccent: Color,
    nodes: List<WaveDotNode>,
    buffers: WaveMatrixBuffers,
    compact: Boolean
) {
    val speed = when (state) {
        OrbVisualState.STANDBY -> 1.0f
        OrbVisualState.WAKE_ARMED -> 1.2f
        OrbVisualState.LISTENING -> 1.65f
        OrbVisualState.THINKING -> 2.35f
        OrbVisualState.SPEAKING -> 2.0f
        OrbVisualState.RECONNECTING -> 2.2f
        OrbVisualState.ERROR -> 0.35f
    }

    val morphTime = phase * 3.2f * speed
    val rotY = phase * 0.85f * speed + yawRad
    val rotX = 0.28f + sin(phase * 1.2f) * 0.20f + pitchRad
    val rotZ = -0.18f + sin(phase * 0.7f) * 0.12f

    val cosY = cos(rotY)
    val sinY = sin(rotY)
    val cosX = cos(rotX)
    val sinX = sin(rotX)
    val cosZ = cos(rotZ)
    val sinZ = sin(rotZ)

    val breathing = when (state) {
        OrbVisualState.STANDBY -> 1.0f + sin(fastPulse * 0.85f) * 0.02f
        OrbVisualState.WAKE_ARMED -> 1.01f + sin(fastPulse * 1.25f) * 0.028f
        OrbVisualState.LISTENING -> 1.02f + audioLevel * 0.10f + sin(fastPulse * 1.6f) * 0.02f
        OrbVisualState.THINKING -> 0.98f + sin(fastPulse * 2.2f) * 0.032f
        OrbVisualState.SPEAKING -> 1.03f + audioLevel * 0.13f + sin(fastPulse * 2.1f) * 0.026f
        OrbVisualState.RECONNECTING -> 0.96f + sin(fastPulse * 2.6f) * 0.036f
        OrbVisualState.ERROR -> 0.90f
    }

    val waveAmp = when (state) {
        OrbVisualState.STANDBY -> 1.04f
        OrbVisualState.WAKE_ARMED -> 1.14f
        OrbVisualState.LISTENING -> 1.18f + audioLevel * 0.55f
        OrbVisualState.THINKING -> 1.32f
        OrbVisualState.SPEAKING -> 1.24f + audioLevel * 0.68f
        OrbVisualState.RECONNECTING -> 1.24f
        OrbVisualState.ERROR -> 0.50f
    }

    val moodTintWeight = when (mood) {
        OrbMood.CALM -> 0.0f
        OrbMood.LISTENING -> 0.12f
        OrbMood.THINKING -> 0.18f
        OrbMood.HAPPY -> 0.16f
        OrbMood.CARING -> 0.24f
        OrbMood.EXCITED -> 0.24f
        OrbMood.FOCUS -> 0.28f
        OrbMood.SLEEPY -> 0.28f
    }
    val quietDim = if (mood == OrbMood.SLEEPY) 0.68f else 1.0f

    // 1. Subtle moody violet-to-coral ambient halo strictly hugging the sphere
    if (!compact) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RimViolet.copy(alpha = 0.22f + audioLevel * 0.14f),
                    RimHotPink.copy(alpha = 0.09f + audioLevel * 0.08f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = baseRadius * 1.48f
            ),
            radius = baseRadius * 1.48f,
            center = Offset(cx, cy)
        )
        // Diagonal subtle warm-amber rim glow matching top-left & bottom-right highlights
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RimCoral.copy(alpha = 0.16f + audioLevel * 0.09f),
                    Color.Transparent
                ),
                center = Offset(cx - baseRadius * 0.38f, cy - baseRadius * 0.42f),
                radius = baseRadius * 0.92f
            ),
            radius = baseRadius * 0.92f,
            center = Offset(cx - baseRadius * 0.38f, cy - baseRadius * 0.42f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    RimAmber.copy(alpha = 0.14f + audioLevel * 0.09f),
                    Color.Transparent
                ),
                center = Offset(cx + baseRadius * 0.34f, cy + baseRadius * 0.48f),
                radius = baseRadius * 0.85f
            ),
            radius = baseRadius * 0.85f,
            center = Offset(cx + baseRadius * 0.34f, cy + baseRadius * 0.48f)
        )
    }

    // 2. Compute true 3D surface position + finite-difference surface normal for every aligned dot
    val cameraDist = 3.25f
    val eps = 0.045f
    val baseDotPx = if (compact) {
        (baseRadius * 0.021f).coerceIn(0.65f, 1.35f)
    } else {
        (baseRadius * 0.0112f).coerceIn(0.95f, 2.05f)
    }
    val ringStep = if (compact) 3 else 1
    val colStep = if (compact) 3 else 1
    val count = nodes.size

    // Also keep a smooth deep opaque velvet black silhouette core to occlude noisy center bleed
    val coreScale = baseRadius * 0.80f * breathing
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF020105),
                Color(0xFF05020C),
                Color(0xFF140729).copy(alpha = 0.65f),
                Color.Transparent
            ),
            center = Offset(cx, cy),
            radius = coreScale * 1.18f
        ),
        radius = coreScale * 1.18f,
        center = Offset(cx, cy)
    )

    var i = 0
    while (i < count) {
        val n = nodes[i]
        if (n.ringIdx % ringStep != 0 || n.colIdx % colStep != 0) {
            buffers.visible[i] = false
            i++
            continue
        }

        val ux = n.sinPhi * n.cosTheta
        val uy = n.cosPhi
        val uz = n.sinPhi * n.sinTheta

        val dCenter = waveDisplacement(ux, uy, uz, morphTime, waveAmp)
        val r = (0.86f + dCenter) * breathing

        val px = ux * r
        val py = uy * r
        val pz = uz * r

        // Fast 3D numerical gradient of the scalar displacement field -> sculptural true surface normal!
        val dx = waveDisplacement(ux + eps, uy, uz, morphTime, waveAmp) - dCenter
        val dy = waveDisplacement(ux, uy + eps, uz, morphTime, waveAmp) - dCenter
        val dz = waveDisplacement(ux, uy, uz + eps, morphTime, waveAmp) - dCenter
        val gradScale = 0.92f / eps
        var nx = ux - dx * gradScale
        var ny = uy - dy * gradScale
        var nz = uz - dz * gradScale
        val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        nx /= nLen
        ny /= nLen
        nz /= nLen

        // Rotate position (Y -> X -> Z)
        val x1 = px * cosY + pz * sinY
        val z1 = -px * sinY + pz * cosY
        val y2 = py * cosX - z1 * sinX
        val z2 = py * sinX + z1 * cosX
        val x3 = x1 * cosZ - y2 * sinZ
        val y3 = x1 * sinZ + y2 * cosZ

        // Rotate true normal with the exact same matrix
        val nx1 = nx * cosY + nz * sinY
        val nz1 = -nx * sinY + nz * cosY
        val ny2 = ny * cosX - nz1 * sinX
        val nz2 = ny * sinX + nz1 * cosX
        val nx3 = nx1 * cosZ - ny2 * sinZ
        val ny3 = nx1 * sinZ + ny2 * cosZ

        // Screen-space projection
        val persp = cameraDist / (cameraDist - z2)
        val screenX = cx + x3 * baseRadius * persp
        val screenY = cy + y3 * baseRadius * persp

        buffers.sx[i] = screenX
        buffers.sy[i] = screenY
        buffers.zDepth[i] = z2

        // Back-face culling with soft grazing silhouette wrap so ruffled back lips remain visible
        if (z2 < -0.52f && nz2 < -0.35f) {
            buffers.visible[i] = false
            i++
            continue
        }

        // True Fresnel rim factor (sharp blazing ridges, deep velvety black front-facing center!)
        val viewDot = abs(nz2).coerceIn(0f, 1f)
        val fresnel = (1f - viewDot).pow(1.65f)
        val silhouette = ((x3 * x3 + y3 * y3) * 0.62f).pow(1.55f).coerceIn(0f, 1.25f)

        // Four directional sculptural studio lights matching the exact screenshot color positions:
        // 1. Warm Gold-Amber / Coral rim from UPPER-LEFT
        val l1 = (nx3 * -0.72f + ny3 * -0.64f + nz2 * 0.24f).coerceAtLeast(0f).pow(1.8f)
        // 2. Fiery Sunset Orange-Amber rim from LOWER-RIGHT
        val l2 = (nx3 * 0.56f + ny3 * 0.78f + nz2 * 0.20f).coerceAtLeast(0f).pow(1.9f)
        // 3. Electric Violet-Magenta sheen from RIGHT & UPPER-RIGHT
        val l3 = (nx3 * 0.86f + ny3 * -0.34f + nz2 * 0.30f).coerceAtLeast(0f).pow(1.7f)
        // 4. Cool Royal Cobalt / Indigo bounce from LEFT-MID & INNER folds
        val l4 = (nx3 * -0.68f + ny3 * 0.42f + nz2 * 0.36f).coerceAtLeast(0f).pow(1.5f)

        // Sharp ridge crest highlight directly from wave elevation
        val crest = ((dCenter / waveAmp.coerceAtLeast(0.4f)) + 0.14f).coerceIn(0f, 0.55f) * 1.95f
        val energy = (
            fresnel * 0.68f +
                silhouette * 0.40f +
                (l1 + l2) * 0.56f +
                (l3 + l4) * 0.46f +
                crest * 0.32f
            ).coerceIn(0f, 1.55f) * quietDim

        // Discard ultra-dim center-front flat dots so the hollow velvety void reads just like the screenshot
        if (energy < 0.15f) {
            buffers.visible[i] = false
            i++
            continue
        }

        // Compose exact iridescent multi-light plasma RGB
        val warmMix = ((l1 + l2) * 1.25f).coerceIn(0f, 1f)
        val magentaMix = (l3 * 1.25f).coerceIn(0f, 1f)
        val coolMix = (l4 * 1.0f).coerceIn(0f, 1f)
        val hotTip = ((energy - 0.88f) * 1.15f).coerceIn(0f, 1f)

        // Screen-angle band bias so warm orange/gold sweeps top-left & bottom-right while magenta/violet hugs sides
        val angle = atan2(y3, x3)
        val bandWarm = (sin(angle * 2f + 0.9f) * 0.5f + 0.5f).pow(1.6f)

        var col = lerp(DeepVelvet, RimIndigo, (0.28f + coolMix * 0.72f).coerceIn(0f, 1f))
        col = lerp(col, RimCobalt, (coolMix * 0.58f * (1f - warmMix)).coerceIn(0f, 0.75f))
        col = lerp(col, RimViolet, (0.35f + fresnel * 0.45f).coerceIn(0f, 0.85f))
        col = lerp(col, RimMagenta, (magentaMix * 0.92f).coerceIn(0f, 0.96f))
        col = lerp(col, RimHotPink, (warmMix * 0.45f + magentaMix * 0.35f).coerceIn(0f, 0.85f))
        col = lerp(col, RimCoral, (warmMix * 0.82f + bandWarm * fresnel * 0.65f).coerceIn(0f, 0.95f))
        col = lerp(col, RimAmber, (warmMix * bandWarm * 0.95f).coerceIn(0f, 0.92f))
        col = lerp(col, RimGoldHot, (hotTip * warmMix * 0.85f).coerceIn(0f, 0.82f))

        if (moodTintWeight > 0f) {
            val targetMoodCol = when {
                warmMix > 0.55f -> moodAccent
                magentaMix > 0.45f -> moodPrimary
                else -> moodSecondary
            }
            col = lerp(col, targetMoodCol, moodTintWeight)
        }

        // Depth fade keeps front folds razor sharp and rear folds softly recessed
        val depthAlphaBoost = ((z2 + 0.85f) / 1.75f).coerceIn(0.28f, 1.0f)

        buffers.visible[i] = true
        buffers.shade[i] = (energy * depthAlphaBoost).coerceIn(0.08f, 1.0f)
        buffers.colorR[i] = col.red
        buffers.colorG[i] = col.green
        buffers.colorB[i] = col.blue
        buffers.glowEdge[i] = energy > 0.74f && z2 > -0.18f
        buffers.dotSize[i] = baseDotPx * (0.48f + (energy * 0.54f).coerceAtMost(0.95f)) * (0.72f + depthAlphaBoost * 0.36f)
        i++
    }

    // 3. Soft translucent flowing silk guide lines underneath dots (creates unmistakable woven 3D ribbon continuity!)
    if (!compact) {
        val ribbonPath = Path()
        val ringCount = PRIMARY_RINGS - 1
        for (r in 0 until ringCount step 2) {
            val rowStart = r * PRIMARY_COLS
            var penDown = false
            var rSum = 0f
            var gSum = 0f
            var bSum = 0f
            var aSum = 0f
            var samples = 0

            ribbonPath.reset()
            for (c in 0 until PRIMARY_COLS step 2) {
                val idx = rowStart + c
                if (buffers.visible[idx] && buffers.zDepth[idx] > -0.20f && buffers.shade[idx] > 0.34f) {
                    val x = buffers.sx[idx]
                    val y = buffers.sy[idx]
                    if (!penDown) {
                        ribbonPath.moveTo(x, y)
                        penDown = true
                    } else {
                        ribbonPath.lineTo(x, y)
                    }
                    rSum += buffers.colorR[idx]
                    gSum += buffers.colorG[idx]
                    bSum += buffers.colorB[idx]
                    aSum += buffers.shade[idx]
                    samples++
                } else {
                    penDown = false
                }
            }
            if (samples > 4) {
                val avgA = (aSum / samples * 0.24f).coerceIn(0.04f, 0.20f)
                drawPath(
                    path = ribbonPath,
                    color = Color(
                        red = (rSum / samples).coerceIn(0f, 1f),
                        green = (gSum / samples).coerceIn(0f, 1f),
                        blue = (bSum / samples).coerceIn(0f, 1f),
                        alpha = avgA
                    ),
                    style = Stroke(width = 1.6f, cap = StrokeCap.Round),
                    blendMode = BlendMode.Plus
                )
            }
        }
    }

    // 4. Soft additive photon-bloom pass under the brightest sculpted ridge crests
    if (!compact) {
        i = 0
        while (i < count) {
            if (buffers.visible[i] && buffers.glowEdge[i] && (i and 1) == 0) {
                val s = buffers.shade[i]
                drawCircle(
                    color = Color(
                        red = buffers.colorR[i],
                        green = buffers.colorG[i],
                        blue = buffers.colorB[i],
                        alpha = (s * 0.20f).coerceIn(0.03f, 0.20f)
                    ),
                    radius = buffers.dotSize[i] * 3.1f,
                    center = Offset(buffers.sx[i], buffers.sy[i]),
                    blendMode = BlendMode.Plus
                )
            }
            i++
        }
    }

    // 5. Razor-sharp aligned dot-matrix silk sculpture with additive light accumulation!
    i = 0
    while (i < count) {
        if (buffers.visible[i]) {
            val s = buffers.shade[i]
            drawCircle(
                color = Color(
                    red = buffers.colorR[i],
                    green = buffers.colorG[i],
                    blue = buffers.colorB[i],
                    alpha = (0.20f + s * 0.80f).coerceIn(0.16f, 0.98f)
                ),
                radius = buffers.dotSize[i],
                center = Offset(buffers.sx[i], buffers.sy[i]),
                blendMode = BlendMode.Plus
            )
        }
        i++
    }

    // 6. Delicate layered flowing voice-wave silk ribbons below the orb when Listening / Speaking
    if (!compact && (state == OrbVisualState.LISTENING || state == OrbVisualState.SPEAKING)) {
        drawVoiceWaveRibbons(
            cx = cx,
            cy = cy + baseRadius * 1.18f,
            halfWidth = baseRadius * 1.12f,
            phase = fastPulse * 2.4f,
            amplitude = baseRadius * (0.055f + audioLevel * 0.17f),
            primary = if (moodTintWeight > 0.1f) moodPrimary else RimMagenta,
            secondary = if (moodTintWeight > 0.1f) moodSecondary else RimViolet,
            accent = if (moodTintWeight > 0.1f) moodAccent else RimCoral
        )
    }
}

private fun DrawScope.drawVoiceWaveRibbons(
    cx: Float,
    cy: Float,
    halfWidth: Float,
    phase: Float,
    amplitude: Float,
    primary: Color,
    secondary: Color,
    accent: Color
) {
    val ribbons = 7
    val segments = 54
    for (r in 0 until ribbons) {
        val ratio = r.toFloat() / (ribbons - 1).toFloat()
        val path = Path()
        for (s in 0..segments) {
            val u = s.toFloat() / segments.toFloat()
            val x = cx - halfWidth + u * (halfWidth * 2f)
            val env = sin(u * PI.toFloat()).pow(1.45f)
            val yWave = sin(u * (2.0 * PI * (1.7 + ratio * 0.72)).toFloat() - phase + r * 0.42f) *
                amplitude * (0.50f + 0.60f * cos(r * 0.65f + phase * 0.35f)) * env
            val y = cy + yWave
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val color = lerp(lerp(secondary, primary, ratio), accent, (ratio - 0.45f).coerceAtLeast(0f))
        drawPath(
            path = path,
            color = color.copy(alpha = (0.16f + (1f - abs(ratio - 0.5f) * 2f) * 0.34f).coerceIn(0.10f, 0.52f)),
            style = Stroke(width = (1.25f - ratio * 0.3f).coerceAtLeast(0.75f), cap = StrokeCap.Round),
            blendMode = BlendMode.Plus
        )
    }
}
