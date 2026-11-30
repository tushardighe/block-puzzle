package app.blockpuzzle.domain

import kotlin.random.Random

/** One of the ten pieces (PRD 5.3), as the (row, column) of each block. Never rotated or flipped. */
class Shape(val blocks: List<Pair<Int, Int>>) {
    val rows: Int = blocks.maxOf { it.first } + 1
    val cols: Int = blocks.maxOf { it.second } + 1
    private val mask: Long = blocks.fold(0L) { m, (r, c) -> m or (1L shl (r * Board.SIZE + c)) }

    /** The squares the piece covers with its top-left block at ([row], [col]); it must be inside the board. */
    fun maskAt(row: Int, col: Int): Long = mask shl (row * Board.SIZE + col)

    companion object {
        val ALL: List<Shape> = listOf(
            Shape(listOf(0 to 0)), // Single
            Shape(listOf(0 to 0, 0 to 1)), // Two across
            Shape(listOf(0 to 0, 1 to 0)), // Two down
            Shape(listOf(0 to 0, 0 to 1, 0 to 2)), // Three across
            Shape(listOf(0 to 0, 1 to 0, 2 to 0)), // Three down
            Shape(listOf(0 to 0, 0 to 1, 1 to 0, 1 to 1)), // Square
            Shape(listOf(0 to 0, 1 to 0, 1 to 1)), // Small corner
            Shape(listOf(0 to 0, 0 to 1, 1 to 1)), // Small corner, other way
            Shape(listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1)), // Long corner
            Shape(listOf(0 to 0, 0 to 1, 0 to 2, 1 to 1)), // T
        )
    }
}

/**
 * The 8 x 8 board is one Long: bit `row * 8 + column` is set when that square is filled.
 * Shapes are named by their index in [Shape.ALL].
 */
object Board {
    const val SIZE = 8
    const val CELLS = SIZE * SIZE

    private const val ROW = 0xFFL
    private const val COLUMN = 0x0101010101010101L

    fun filled(board: Long, cell: Int): Boolean = (board ushr cell) and 1L != 0L

    fun count(board: Long): Int = board.countOneBits()

    fun fits(board: Long, shape: Int, row: Int, col: Int): Boolean {
        val s = Shape.ALL[shape]
        if (row < 0 || col < 0 || row + s.rows > SIZE || col + s.cols > SIZE) return false
        return (board and s.maskAt(row, col)) == 0L
    }

    fun fitsAnywhere(board: Long, shape: Int): Boolean =
        (0 until CELLS).any { fits(board, shape, it / SIZE, it % SIZE) }

    /** Every square that lies in a full row or a full column. */
    fun fullLines(board: Long): Long {
        var lines = 0L
        for (k in 0 until SIZE) {
            val row = ROW shl (k * SIZE)
            val column = COLUMN shl k
            if (board and row == row) lines = lines or row
            if (board and column == column) lines = lines or column
        }
        return lines
    }

    /** How many rows and columns are full. */
    fun lineCount(board: Long): Int = (0 until SIZE).sumOf { k ->
        val row = ROW shl (k * SIZE)
        val column = COLUMN shl k
        (if (board and row == row) 1 else 0) + (if (board and column == column) 1 else 0)
    }

    /** How many sides of the squares in [piece] lie against a filled square of [board] or an edge. */
    fun contacts(board: Long, piece: Long): Int {
        var total = 0
        for (cell in 0 until CELLS) {
            if (!filled(piece, cell)) continue
            val row = cell / SIZE
            val col = cell % SIZE
            if (row == 0 || filled(board, cell - SIZE)) total++
            if (row == SIZE - 1 || filled(board, cell + SIZE)) total++
            if (col == 0 || filled(board, cell - 1)) total++
            if (col == SIZE - 1 || filled(board, cell + 1)) total++
        }
        return total
    }
}

/** Chooses each new set of three pieces (PRD 5.3 and 6). */
object Dealer {
    const val SET = 3
    private const val SMALL_BLOCKS = 3

    /** At gentle, only pieces of up to three blocks once more than 60 percent of the board is filled. */
    fun pool(board: Long, level: Level): List<Int> {
        val small = level == Level.Gentle && Board.count(board) * 100 > Board.CELLS * 60
        return Shape.ALL.indices.filter { !small || Shape.ALL[it].blocks.size <= SMALL_BLOCKS }
    }

    /**
     * Three pieces, at least one of which fits [board] as it stands. The single block is in every
     * pool and fits any board with an empty square, so that is always possible.
     */
    fun deal(board: Long, level: Level, random: Random): List<Int> {
        val pool = pool(board, level)
        val set = MutableList(SET) { pool.random(random) }
        if (set.none { Board.fitsAnywhere(board, it) }) {
            val fitting = pool.filter { Board.fitsAnywhere(board, it) }
            if (fitting.isNotEmpty()) set[random.nextInt(SET)] = fitting.random(random)
        }
        return set
    }
}
