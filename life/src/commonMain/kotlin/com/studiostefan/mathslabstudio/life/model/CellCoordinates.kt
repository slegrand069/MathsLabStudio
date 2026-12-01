package com.studiostefan.mathslabstudio.life.model

/** Packs the signed x coordinate in the high word and signed y in the low word. */
object CellCoordinates {
    fun pack(x: Int, y: Int): Long = (x.toLong() shl 32) or (y.toLong() and 0xffff_ffffL)

    fun x(packed: Long): Int = (packed shr 32).toInt()

    fun y(packed: Long): Int = packed.toInt()

    fun neighbor(packed: Long, dx: Int, dy: Int): Long {
        require(dx in -1..1 && dy in -1..1 && (dx != 0 || dy != 0))
        val neighborX = x(packed).toLong() + dx
        val neighborY = y(packed).toLong() + dy
        if (neighborX !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() ||
            neighborY !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()
        ) {
            throw CoordinateOverflowException(x(packed), y(packed), dx, dy)
        }
        return pack(neighborX.toInt(), neighborY.toInt())
    }
}

class CoordinateOverflowException(x: Int, y: Int, dx: Int, dy: Int) :
    IllegalArgumentException("Voisin hors limites Int pour ($x,$y) avec déplacement ($dx,$dy)")
