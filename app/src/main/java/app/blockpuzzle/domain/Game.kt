package app.blockpuzzle.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** What the headline shows: the game's name, or one of the short messages of PRD 5. */
@Serializable
enum class Headline { Title, TapBoard, TapAgain, NoFit, ChooseFirst, Cleared, Help }

/** The game as it was before one placement, for Undo. */
@Serializable
data class Snapshot(val board: Long, val pieces: List<Int>, val lines: Int)

/**
 * The whole saved state of the game in progress (PRD 11). Immutable: every action returns the new
 * game, or the same instance when the action does nothing.
 *
 * [board] is a [Board] bit mask. [pieces] holds the three offered shapes, [NONE] for a used slot.
 * [selected] is the slot of the piece she picked and [anchor] the square under the top-left block
 * of its preview; both are [NONE] when there is none.
 */
@Serializable
data class Game(
    val level: Level,
    val pieces: List<Int>,
    val board: Long = 0L,
    val selected: Int = NONE,
    val anchor: Int = NONE,
    val lines: Int = 0,
    val history: List<Snapshot> = emptyList(),
    val headline: Headline = Headline.Title,
    /** Lines cleared by the last placement, for the [Headline.Cleared] message. */
    val cleared: Int = 0,
) {
    /** The shape of the selected piece, or [NONE]. */
    val selectedShape: Int get() = if (selected in pieces.indices) pieces[selected] else NONE

    /** The squares of the preview, 0 when there is none. */
    val previewMask: Long
        get() {
            val shape = selectedShape
            if (shape < 0 || anchor < 0) return 0L
            return Shape.ALL[shape].maskAt(anchor / Board.SIZE, anchor % Board.SIZE)
        }

    val previewFits: Boolean get() = previewMask != 0L && (board and previewMask) == 0L

    /** None of the pieces left fits anywhere (PRD 5.9). */
    val finished: Boolean get() = pieces.none { it >= 0 && Board.fitsAnywhere(board, it) }

    /** First tap: she picks a piece. Picking another one drops the preview. */
    fun tapPiece(slot: Int): Game {
        if (slot !in pieces.indices || pieces[slot] < 0) return this
        return copy(selected = slot, anchor = NONE, headline = Headline.TapBoard)
    }

    /**
     * A tap on a square (PRD 5.4). On a preview that fits it places the piece; anywhere else it
     * moves the preview there, shifted inward if the piece would hang over an edge. A piece is
     * never placed by the tap that first shows it.
     */
    fun tapCell(cell: Int, random: Random): Game {
        if (cell !in 0 until Board.CELLS) return this
        val shape = selectedShape
        if (shape < 0) return copy(headline = Headline.ChooseFirst)
        if (previewFits && Board.filled(previewMask, cell)) return place(random)
        val s = Shape.ALL[shape]
        val row = minOf(cell / Board.SIZE, Board.SIZE - s.rows)
        val col = minOf(cell % Board.SIZE, Board.SIZE - s.cols)
        return copy(
            anchor = row * Board.SIZE + col,
            headline = if (Board.fits(board, shape, row, col)) Headline.TapAgain else Headline.NoFit,
        )
    }

    /** Puts the previewed piece down, clears every full row and column, and deals when all three are used. */
    private fun place(random: Random): Game {
        val placed = board or previewMask
        val count = Board.lineCount(placed)
        val after = placed and Board.fullLines(placed).inv()
        var left = pieces.toMutableList().also { it[selected] = NONE }.toList()
        if (left.all { it < 0 }) left = Dealer.deal(after, level, random)
        return copy(
            board = after,
            pieces = left,
            selected = NONE,
            anchor = NONE,
            lines = lines + count,
            history = history + Snapshot(board, pieces, lines),
            headline = if (count > 0) Headline.Cleared else Headline.Title,
            cleared = count,
        )
    }

    /** Takes back her last placement, with the lines it cleared and the pieces it dealt (PRD 5.7). */
    fun undo(): Game {
        val last = history.lastOrNull() ?: return this
        return copy(
            board = last.board,
            pieces = last.pieces,
            lines = last.lines,
            history = history.dropLast(1),
            selected = NONE,
            anchor = NONE,
            headline = Headline.Title,
            cleared = 0,
        )
    }

    /**
     * Selects a piece and previews it where it fits; she still makes the placing tap (PRD 5.6).
     * The selected piece is used when it fits somewhere, otherwise any piece. The spot is one that
     * clears the most lines, and otherwise the one lying against the most filled squares and edges.
     */
    fun help(): Game {
        val own = selectedShape
        val slots = if (own >= 0 && Board.fitsAnywhere(board, own)) listOf(selected)
        else pieces.indices.filter { pieces[it] >= 0 }
        var bestSlot = NONE
        var bestCell = NONE
        var bestScore = -1
        for (slot in slots) {
            val shape = pieces[slot]
            for (cell in 0 until Board.CELLS) {
                val row = cell / Board.SIZE
                val col = cell % Board.SIZE
                if (!Board.fits(board, shape, row, col)) continue
                val mask = Shape.ALL[shape].maskAt(row, col)
                val score = Board.lineCount(board or mask) * 1000 + Board.contacts(board, mask)
                if (score > bestScore) {
                    bestScore = score
                    bestSlot = slot
                    bestCell = cell
                }
            }
        }
        if (bestSlot < 0) return this
        return copy(selected = bestSlot, anchor = bestCell, headline = Headline.Help)
    }

    companion object {
        const val NONE = -1

        fun start(level: Level, random: Random): Game = Game(level = level, pieces = Dealer.deal(0L, level, random))
    }
}

/** Saves and restores a [Game] as JSON. A save that is damaged in any way reads as null. */
object GameCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(game: Game): String = json.encodeToString(Game.serializer(), game)

    fun decode(text: String): Game? = try {
        json.decodeFromString(Game.serializer(), text).takeIf(::valid)
    } catch (_: Exception) {
        null
    }

    private fun validPieces(pieces: List<Int>): Boolean =
        pieces.size == Dealer.SET && pieces.all { it == Game.NONE || it in Shape.ALL.indices } && pieces.any { it >= 0 }

    private fun valid(game: Game): Boolean {
        if (!validPieces(game.pieces) || game.lines < 0 || game.cleared < 0) return false
        if (game.selected != Game.NONE && game.selectedShape < 0) return false
        if (game.anchor != Game.NONE) {
            val shape = game.selectedShape
            if (shape < 0 || game.anchor !in 0 until Board.CELLS) return false
            val s = Shape.ALL[shape]
            if (game.anchor / Board.SIZE + s.rows > Board.SIZE || game.anchor % Board.SIZE + s.cols > Board.SIZE) return false
        }
        return game.history.all { validPieces(it.pieces) && it.lines >= 0 }
    }
}
