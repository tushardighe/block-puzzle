package app.blockpuzzle.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A tappable box that shrinks to 97 percent while pressed: the only press feedback in the app. */
@Composable
fun Pressable(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(80), label = "press")
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Text at [style]'s size, or the largest smaller size that fits the space in [maxLines] lines, so a
 * longer translation never clips.
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    align: Alignment = Alignment.Center,
) {
    BoxWithConstraints(modifier, contentAlignment = align) {
        val measurer = rememberTextMeasurer()
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val fitted = remember(text, style, maxLines, width, height) {
            val ratio = style.lineHeight.value / style.fontSize.value
            var size = style.fontSize.value
            var candidate = style
            repeat(14) {
                candidate = style.copy(fontSize = size.sp, lineHeight = (size * ratio).sp)
                val result = measurer.measure(text, candidate, maxLines = maxLines, constraints = Constraints(maxWidth = width))
                if (!result.hasVisualOverflow && result.size.height <= height) return@remember candidate
                size *= 0.93f
            }
            candidate
        }
        BasicText(text, style = fitted, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
    }
}

/** Undo, Help me, New game and the card buttons. [border] of zero means no border. */
@Composable
fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Color = Palette.White,
    textColor: Color = Palette.Ink,
    border: Dp = LocalScale.current.dp(4),
    fontPx: Int = 30,
    radiusPx: Int = 28,
) {
    val s = LocalScale.current
    val shape = RoundedCornerShape(s.dp(radiusPx))
    Pressable(onClick, modifier) {
        Box(
            Modifier
                .matchParentSize()
                .background(fill, shape)
                .then(if (border > Dp.Hairline) Modifier.border(border, Palette.Ink, shape) else Modifier),
        )
        FitText(
            label,
            s.text(fontPx, color = textColor).copy(textAlign = TextAlign.Center),
            Modifier.matchParentSize().padding(horizontal = s.dp(10), vertical = s.dp(8)),
        )
    }
}

/** The flower of PRD 9, drawn on its 24-unit square scaled to [side]. */
fun DrawScope.drawFlower(topLeft: Offset, side: Float) {
    val unit = side / 24f
    for ((x, y) in PETALS) {
        drawCircle(Palette.Petal, radius = 4f * unit, center = topLeft + Offset(x * unit, y * unit))
    }
    drawCircle(Palette.Strong, radius = 2.6f * unit, center = topLeft + Offset(12f * unit, 12f * unit))
}

private val PETALS = listOf(12f to 6.5f, 17.2f to 10.3f, 15.2f to 16.4f, 8.8f to 16.4f, 6.8f to 10.3f)

@Composable
fun Flower(side: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(side)) { drawFlower(Offset.Zero, size.minDimension) }
}

/**
 * The headline flower. A short tap does nothing. Holding it for 2 seconds calls [onHeld]; a thin
 * ring fills around it from the half-second mark, and letting go early cancels (PRD 7).
 */
@Composable
fun HoldFlower(side: Dp, onHeld: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val held by rememberUpdatedState(onHeld)
    Canvas(
        modifier
            .size(side)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val ring = scope.launch {
                        delay(RING_AFTER_MILLIS)
                        progress.animateTo(1f, tween((HOLD_MILLIS - RING_AFTER_MILLIS).toInt(), easing = LinearEasing))
                    }
                    var released = false
                    withTimeoutOrNull(HOLD_MILLIS) {
                        waitForUpOrCancellation()
                        released = true
                    }
                    ring.cancel()
                    scope.launch { progress.snapTo(0f) }
                    if (!released) held()
                }
            },
    ) {
        drawFlower(Offset.Zero, size.minDimension)
        if (progress.value > 0f) {
            val stroke = s.dp(5).toPx()
            drawArc(
                color = Palette.Ink,
                startAngle = -90f,
                sweepAngle = 360f * progress.value,
                useCenter = false,
                topLeft = Offset(stroke / 2, stroke / 2),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
    }
}

private const val HOLD_MILLIS = 2000L
private const val RING_AFTER_MILLIS = 500L
