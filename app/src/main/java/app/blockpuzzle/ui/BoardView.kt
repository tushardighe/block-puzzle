package app.blockpuzzle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.blockpuzzle.R
import app.blockpuzzle.domain.Board
import app.blockpuzzle.domain.Game

/**
 * Where the squares are, for drawing and for finding the tapped one (PRD 5.2): a 6 border and a
 * 6 padding around 8 x 8 squares with gaps of 4. [side] and [px] (one mockup pixel) are real pixels.
 */
private class BoardGeometry(side: Float, px: Float) {
    private val inset = 12f * px
    private val gap = 4f * px
    val cell = (side - 2 * inset - (Board.SIZE - 1) * gap) / Board.SIZE

    fun topLeft(index: Int) = Offset(
        inset + (index % Board.SIZE) * (cell + gap),
        inset + (index / Board.SIZE) * (cell + gap),
    )

    /** The square under a tap; a tap on a gap or the frame goes to the nearest square. */
    fun cellAt(point: Offset): Int {
        fun along(v: Float) = ((v - inset + gap / 2) / (cell + gap)).toInt().coerceIn(0, Board.SIZE - 1)
        return along(point.y) * Board.SIZE + along(point.x)
    }
}

/**
 * The board. Every block is the same dark colour. A preview that fits, and a line about to clear
 * ([flash]), is yellow with a dark ring; a preview that does not fit is a dashed frame. Each state
 * has its own shape, so none depends on colour.
 */
@Composable
fun BoardView(game: Game, flash: Long, onCell: (Int) -> Unit, modifier: Modifier = Modifier) {
    val s = LocalScale.current
    val tap by rememberUpdatedState(onCell)
    val label = stringResource(R.string.board)

    Canvas(
        modifier
            .semantics { contentDescription = label }
            .pointerInput(s) {
                detectTapGestures { tap(BoardGeometry(size.width.toFloat(), s.dp(1).toPx()).cellAt(it)) }
            },
    ) {
        val px = s.dp(1).toPx()
        val geometry = BoardGeometry(size.width, px)
        val cell = Size(geometry.cell, geometry.cell)
        val corner = CornerRadius(8f * px)

        drawRoundRect(Palette.Ink, cornerRadius = CornerRadius(22f * px))
        drawRoundRect(
            Palette.SoftLine,
            topLeft = Offset(6f * px, 6f * px),
            size = Size(size.width - 12f * px, size.height - 12f * px),
            cornerRadius = CornerRadius(16f * px),
        )

        val preview = game.previewMask
        val fits = game.previewFits
        val ring = Stroke(6f * px)
        val dashes = Stroke(5f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f * px, 8f * px)))

        for (i in 0 until Board.CELLS) {
            val at = geometry.topLeft(i)
            val filled = Board.filled(game.board, i)
            val previewed = Board.filled(preview, i)
            if (Board.filled(flash, i) || (previewed && fits)) {
                drawRoundRect(Palette.Strong, at, cell, corner)
                val inset = 3f * px
                drawRoundRect(
                    Palette.Ink,
                    at + Offset(inset, inset),
                    Size(cell.width - 2 * inset, cell.height - 2 * inset),
                    CornerRadius(5f * px),
                    style = ring,
                )
            } else {
                drawRoundRect(if (filled) Palette.Ink else Palette.White, at, cell, corner)
                if (previewed) {
                    // A 5 px dashed frame inset 9 px: dark on an empty square, white on a filled one.
                    val inset = 11.5f * px
                    drawRoundRect(
                        if (filled) Palette.White else Palette.Ink,
                        at + Offset(inset, inset),
                        Size(cell.width - 2 * inset, cell.height - 2 * inset),
                        CornerRadius(2f * px),
                        style = dashes,
                    )
                }
            }
        }
    }
}
