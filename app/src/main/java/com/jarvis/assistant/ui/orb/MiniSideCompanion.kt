package com.jarvis.assistant.ui.orb

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Edge-snapping floating mini Anu companion bubble.
 * Stays docked neatly on the LEFT or RIGHT edge of the phone screen while using
 * Code / Prompts / History / Settings / Control — or when minimized from Home.
 * Adapts rim color & tiny mood emoji badge live to Anu's mood!
 */
@Composable
fun MiniSideCompanion(
    orbState: OrbVisualState,
    audioLevel: Float,
    modelStyle: OrbModelStyle,
    mood: OrbMood = OrbMood.CALM,
    onTapExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val bubbleSize = 70.dp
    val edgeMargin = 12.dp
    val rimColor by animateColorAsState(
        targetValue = mood.primaryColor,
        animationSpec = tween(durationMillis = 600),
        label = "mini_rim_mood"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val bubblePx = with(density) { bubbleSize.toPx() }
        val marginPx = with(density) { edgeMargin.toPx() }
        val maxX = (constraints.maxWidth - bubblePx - marginPx).coerceAtLeast(marginPx)
        val maxY = (constraints.maxHeight - bubblePx - with(density) { 108.dp.toPx() })
            .coerceAtLeast(with(density) { 92.dp.toPx() })

        val offsetX = remember { Animatable(maxX) }
        val offsetY = remember { Animatable(maxY * 0.62f) }
        var snappedRight by remember { mutableStateOf(true) }

        val targetEdgeX = if (snappedRight) maxX else marginPx

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = offsetX.value.roundToInt(),
                        y = offsetY.value.roundToInt()
                    )
                }
                .pointerInput(maxX, maxY) {
                    detectDragGestures(
                        onDragEnd = {
                            val midX = constraints.maxWidth * 0.5f
                            val centerNow = offsetX.value + bubblePx * 0.5f
                            snappedRight = centerNow >= midX
                            val snapX = if (snappedRight) maxX else marginPx
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = snapX,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(targetEdgeX)
                            }
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch {
                            offsetX.snapTo((offsetX.value + dragAmount.x).coerceIn(marginPx, maxX))
                            offsetY.snapTo(
                                (offsetY.value + dragAmount.y).coerceIn(
                                    with(density) { 78.dp.toPx() },
                                    maxY
                                )
                            )
                        }
                    }
                }
                .testTag("mini_side_companion")
        ) {
            Surface(
                onClick = onTapExpand,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                border = BorderStroke(1.8.dp, rimColor.copy(alpha = 0.80f)),
                shadowElevation = 8.dp,
                modifier = Modifier.size(bubbleSize)
            ) {
                FibonacciOrb(
                    state = orbState,
                    audioLevel = audioLevel,
                    particleColor = MaterialTheme.colorScheme.onBackground,
                    mutedParticleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modelStyle = modelStyle,
                    mood = mood,
                    compact = true,
                    onClick = onTapExpand,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            }

            // Cute mood emoji badge pinned cleanly to the bottom-right rim of the docked bubble
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, rimColor.copy(alpha = 0.85f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = mood.emoji,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
