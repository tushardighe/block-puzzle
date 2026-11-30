package app.blockpuzzle.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private const val SINGLE = 0
private const val TWO_ACROSS = 1
private const val THREE_ACROSS = 3
private const val SQUARE = 5
private const val LONG_CORNER = 8
private const val T = 9

private fun cell(row: Int, col: Int) = row * 8 + col

private fun boardOf(vararg cells: Int): Long = cells.fold(0L) { b, c -> b or (1L shl c) }

private fun game(board: Long = 0L, vararg pieces: Int, level: Level = Level.Gentle) =
    Game(level = level, pieces = pieces.toList(), board = board)

class GameTest {

    private val random = Random(7)

    // ---- Fitting ----

    @Test
    fun `a piece fits only inside the board and on empty squares`() {
        assertTrue(Board.fits(0L, SQUARE, 6, 6))
        assertFalse(Board.fits(0L, SQUARE, 7, 6))
        assertFalse(Board.fits(0L, SQUARE, 6, 7))
        assertFalse(Board.fits(0L, THREE_ACROSS, 0, 6))
        assertFalse(Board.fits(boardOf(cell(1, 1)), SQUARE, 0, 0))
        assertTrue(Board.fits(boardOf(cell(1, 1)), LONG_CORNER, 0, 0))
        assertFalse(Board.fits(boardOf(cell(2, 1)), LONG_CORNER, 0, 0))
        // The T leaves its two lower corners free.
        assertTrue(Board.fits(boardOf(cell(1, 0), cell(1, 2)), T, 0, 0))
    }

    @Test
    fun `the ten shapes are the ones in the requirements`() {
        assertEquals(10, Shape.ALL.size)
        assertEquals(listOf(1, 2, 2, 3, 3, 4, 3, 3, 4, 4), Shape.ALL.map { it.blocks.size })
        assertEquals(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1), Shape.ALL[LONG_CORNER].blocks)
    }

    // ---- Two-tap placement ----

    @Test
    fun `nothing is placed by a single tap on the board`() {
        val picked = game(0L, SQUARE, SINGLE, SINGLE).tapPiece(0)
        assertEquals(Headline.TapBoard, picked.headline)
        val shown = picked.tapCell(cell(2, 2), random)
        assertEquals(0L, shown.board)
        assertEquals(cell(2, 2), shown.anchor)
        assertTrue(shown.previewFits)
        assertEquals(Headline.TapAgain, shown.headline)

        // Any square of the preview places it.
        val placed = shown.tapCell(cell(3, 3), random)
        assertEquals(boardOf(cell(2, 2), cell(2, 3), cell(3, 2), cell(3, 3)), placed.board)
        assertEquals(listOf(Game.NONE, SINGLE, SINGLE), placed.pieces)
        assertEquals(Game.NONE, placed.selected)
        assertEquals(Headline.Title, placed.headline)
    }

    @Test
    fun `tapping elsewhere moves the preview instead of placing`() {
        val shown = game(0L, SQUARE, SINGLE, SINGLE).tapPiece(0).tapCell(cell(2, 2), random)
        val moved = shown.tapCell(cell(5, 5), random)
        assertEquals(0L, moved.board)
        assertEquals(cell(5, 5), moved.anchor)
    }

    @Test
    fun `a preview is shifted inward at the edges`() {
        val shown = game(0L, SQUARE, THREE_ACROSS, SINGLE).tapPiece(0).tapCell(cell(7, 7), random)
        assertEquals(cell(6, 6), shown.anchor)
        val wide = shown.tapPiece(1).tapCell(cell(0, 7), random)
        assertEquals(cell(0, 5), wide.anchor)
    }

    @Test
    fun `a preview that does not fit says so and never places`() {
        val board = boardOf(cell(3, 3))
        val shown = game(board, SQUARE, SINGLE, SINGLE).tapPiece(0).tapCell(cell(2, 2), random)
        assertFalse(shown.previewFits)
        assertEquals(Headline.NoFit, shown.headline)
        for (tapped in listOf(cell(2, 2), cell(2, 3), cell(3, 2), cell(3, 3))) {
            val after = shown.tapCell(tapped, random)
            assertEquals(board, after.board)
            assertTrue(after.history.isEmpty())
        }
    }

    @Test
    fun `tapping the board with no piece selected asks for a piece`() {
        val start = game(0L, SQUARE, SINGLE, SINGLE)
        val after = start.tapCell(cell(4, 4), random)
        assertEquals(Headline.ChooseFirst, after.headline)
        assertEquals(0L, after.board)
        assertEquals(Game.NONE, after.anchor)
    }

    @Test
    fun `tapping another piece selects it and removes the preview`() {
        val shown = game(0L, SQUARE, SINGLE, SINGLE).tapPiece(0).tapCell(cell(2, 2), random)
        val other = shown.tapPiece(1)
        assertEquals(1, other.selected)
        assertEquals(Game.NONE, other.anchor)
        assertEquals(0L, other.previewMask)
        // A used slot is not a piece.
        val used = game(0L, Game.NONE, SINGLE, SINGLE)
        assertSame(used, used.tapPiece(0))
    }

    // ---- Clearing ----

    @Test
    fun `a row and a column completed by one piece both clear`() {
        // Row 0 and column 0 are full except for their shared corner; one stray block stays.
        var board = boardOf(cell(5, 5))
        for (k in 1 until 8) board = board or boardOf(cell(0, k), cell(k, 0))
        val start = game(board, SINGLE, SQUARE, SQUARE).copy(lines = 3)
        val placed = start.tapPiece(0).tapCell(0, random).tapCell(0, random)
        assertEquals(boardOf(cell(5, 5)), placed.board)
        assertEquals(5, placed.lines)
        assertEquals(2, placed.cleared)
        assertEquals(Headline.Cleared, placed.headline)
    }

    @Test
    fun `full lines are found as squares and as a count`() {
        var board = 0L
        for (k in 0 until 8) board = board or boardOf(cell(2, k), cell(k, 6))
        assertEquals(2, Board.lineCount(board))
        assertEquals(board, Board.fullLines(board))
        assertEquals(0, Board.lineCount(board and boardOf(cell(2, 6)).inv()))
        assertEquals(15, Board.count(board))
    }

    // ---- Undo ----

    @Test
    fun `undo restores the cleared squares, the piece and the lines count`() {
        var board = 0L
        for (k in 1 until 8) board = board or boardOf(cell(0, k))
        val start = game(board, SINGLE, SQUARE, T).copy(lines = 4)
        val placed = start.tapPiece(0).tapCell(0, random).tapCell(0, random)
        assertEquals(0L, placed.board)
        assertEquals(5, placed.lines)

        val undone = placed.undo()
        assertEquals(start, undone)
        assertSame(undone, undone.undo())
    }

    @Test
    fun `undo takes back a deal and goes back to the start of the game`() {
        val start = game(0L, SINGLE, Game.NONE, Game.NONE)
        val placed = start.tapPiece(0).tapCell(0, random).tapCell(0, random)
        assertEquals(3, placed.pieces.count { it >= 0 })
        assertEquals(start, placed.undo())

        var game = Game.start(Level.Gentle, random)
        val first = game
        repeat(12) {
            val helped = game.help()
            game = helped.tapCell(helped.anchor, random)
        }
        assertEquals(12, game.history.size)
        repeat(12) { game = game.undo() }
        assertEquals(first, game)
    }

    // ---- Help me ----

    @Test
    fun `help shows a preview that fits and does not place the piece`() {
        val start = game(boardOf(cell(0, 0), cell(4, 4)), SQUARE, T, LONG_CORNER)
        val helped = start.help()
        assertEquals(start.board, helped.board)
        assertTrue(helped.history.isEmpty())
        assertTrue(helped.previewFits)
        assertEquals(Headline.Help, helped.headline)
        // Her own tap on it places it.
        val placed = helped.tapCell(helped.anchor, random)
        assertEquals(1, placed.history.size)
    }

    @Test
    fun `help prefers a placement that clears a line`() {
        var board = 0L
        for (k in 0 until 6) board = board or boardOf(cell(4, k))
        // The T cannot complete row 4; the two across can.
        val helped = game(board, T, TWO_ACROSS, SINGLE).help()
        assertEquals(1, helped.selected)
        assertEquals(cell(4, 6), helped.anchor)
    }

    @Test
    fun `help keeps the selected piece when it has a spot`() {
        var board = 0L
        for (k in 0 until 6) board = board or boardOf(cell(4, k))
        val helped = game(board, SQUARE, TWO_ACROSS, SINGLE).tapPiece(0).help()
        assertEquals(0, helped.selected)
        assertTrue(helped.previewFits)
    }

    @Test
    fun `help leaves a selected piece that fits nowhere for one that does`() {
        // Every other square is filled: only the single block fits.
        var board = 0L
        for (i in 0 until 64) if ((i / 8 + i % 8) % 2 == 0) board = board or boardOf(i)
        val helped = game(board, SQUARE, SINGLE, T).tapPiece(0).help()
        assertEquals(1, helped.selected)
        assertTrue(helped.previewFits)
    }

    @Test
    fun `help on an empty board starts in a corner`() {
        val helped = game(0L, SQUARE, T, SINGLE).help()
        assertEquals(0, helped.anchor)
    }

    // ---- Finishing ----

    @Test
    fun `the game is finished when no piece left fits`() {
        var board = 0L
        for (i in 0 until 64) if ((i / 8 + i % 8) % 2 == 0) board = board or boardOf(i)
        assertTrue(game(board, SQUARE, Game.NONE, T).finished)
        assertFalse(game(board, SQUARE, SINGLE, T).finished)
        val stuck = game(board, SQUARE, Game.NONE, T)
        assertSame(stuck, stuck.help())
    }

    @Test
    fun `placing the last piece that fits finishes the game and undo reopens it`() {
        var board = 0L
        for (i in 0 until 64) if ((i / 8 + i % 8) % 2 == 0) board = board or boardOf(i)
        val start = game(board, SQUARE, SINGLE, Game.NONE)
        val placed = start.tapPiece(1).tapCell(1, random).tapCell(1, random)
        assertTrue(placed.finished)
        assertFalse(placed.undo().finished)
    }

    // ---- Dealing ----

    @Test
    fun `every dealt set contains a piece that fits, over many games at each level`() {
        for (level in Level.entries) {
            val random = Random(level.ordinal + 11L)
            var deals = 0
            var finished = 0
            while (deals < 400) {
                var game = Game.start(level, random)
                deals++
                assertFalse(game.finished)
                while (!game.finished && game.history.size < 400) {
                    // Play badly on purpose, at random spots, so the board fills up.
                    val slot = game.pieces.indices.filter { game.pieces[it] >= 0 && Board.fitsAnywhere(game.board, game.pieces[it]) }.random(random)
                    val shape = game.pieces[slot]
                    val spot = (0 until 64).filter { Board.fits(game.board, shape, it / 8, it % 8) }.random(random)
                    val lastOfSet = game.pieces.count { it >= 0 } == 1
                    val next = game.tapPiece(slot).tapCell(spot, random).tapCell(spot, random)
                    assertEquals(game.history.size + 1, next.history.size)
                    if (lastOfSet) {
                        deals++
                        assertEquals(3, next.pieces.count { it >= 0 })
                        assertTrue("a dealt set must fit: $next", next.pieces.any { Board.fitsAnywhere(next.board, it) })
                        if (level == Level.Gentle && Board.count(next.board) * 100 > 64 * 60) {
                            assertTrue(next.pieces.all { Shape.ALL[it].blocks.size <= 3 })
                        }
                    }
                    game = next
                }
                if (game.finished) finished++
            }
            assertTrue("random play should sometimes run out of room", finished > 0)
        }
    }

    @Test
    fun `a deal fits even the most crowded boards`() {
        val random = Random(3)
        for (level in Level.entries) {
            repeat(300) {
                // One to six empty squares, anywhere.
                var board = -1L
                repeat(random.nextInt(1, 7)) { board = board and (1L shl random.nextInt(64)).inv() }
                val set = Dealer.deal(board, level, random)
                assertEquals(3, set.size)
                assertTrue(set.any { Board.fitsAnywhere(board, it) })
            }
        }
    }

    @Test
    fun `gentle deals small pieces only once the board is more than 60 percent full`() {
        val random = Random(5)
        val under = (1L shl 38) - 1 // 38 of 64 squares: 59 percent
        val over = (1L shl 39) - 1 // 39 of 64 squares: 61 percent
        assertEquals(10, Dealer.pool(under, Level.Gentle).size)
        assertTrue(Dealer.pool(over, Level.Gentle).all { Shape.ALL[it].blocks.size <= 3 })
        assertEquals(10, Dealer.pool(over, Level.Standard).size)
        repeat(200) {
            assertTrue(Dealer.deal(over, Level.Gentle, random).all { Shape.ALL[it].blocks.size <= 3 })
        }
        val large = (0 until 200).flatMap { Dealer.deal(over, Level.Standard, random) }
        assertTrue(large.any { Shape.ALL[it].blocks.size == 4 })
    }

    // ---- Saved state ----

    @Test
    fun `a game is saved and restored exactly, with its preview and history`() {
        var game = Game.start(Level.Standard, random)
        repeat(5) {
            val helped = game.help()
            game = helped.tapCell(helped.anchor, random)
        }
        game = game.help()
        assertTrue(game.anchor >= 0)
        assertEquals(game, GameCodec.decode(GameCodec.encode(game)))
    }

    @Test
    fun `a damaged save reads as nothing`() {
        assertNull(GameCodec.decode(""))
        assertNull(GameCodec.decode("{"))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[1,2]}"""))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[1,2,42]}"""))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[-1,-1,-1]}"""))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[1,2,3],"selected":5}"""))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[-1,2,3],"selected":0}"""))
        // A square piece cannot be previewed in the last column.
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[5,2,3],"selected":0,"anchor":7}"""))
        assertNull(GameCodec.decode("""{"level":"Gentle","pieces":[1,2,3],"anchor":3}"""))
        assertNull(GameCodec.decode("""{"level":"Easy","pieces":[1,2,3]}"""))
        assertNotNull(GameCodec.decode("""{"level":"Gentle","pieces":[5,2,-1],"selected":0,"anchor":6,"extra":true}"""))
    }
}
