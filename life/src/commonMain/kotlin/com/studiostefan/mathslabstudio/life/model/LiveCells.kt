package com.studiostefan.mathslabstudio.life.model

import com.studiostefan.mathslabstudio.life.engine.LongHashSet

/** Immutable, sorted set of packed live-cell coordinates. */
class LiveCells private constructor(private val packedCells: LongArray) {
    val size: Int get() = packedCells.size
    val isEmpty: Boolean get() = packedCells.isEmpty()

    fun contains(x: Int, y: Int): Boolean = containsPacked(CellCoordinates.pack(x, y))

    fun containsPacked(packed: Long): Boolean = packedCells.binarySearch(packed) >= 0

    fun copyPackedCells(): LongArray = packedCells.copyOf()

    fun forEach(action: (x: Int, y: Int) -> Unit) {
        packedCells.forEach { action(CellCoordinates.x(it), CellCoordinates.y(it)) }
    }

    internal fun forEachPacked(action: (Long) -> Unit) = packedCells.forEach(action)

    override fun equals(other: Any?): Boolean = other is LiveCells && packedCells.contentEquals(other.packedCells)
    override fun hashCode(): Int = packedCells.contentHashCode()
    override fun toString(): String = "LiveCells(size=$size)"

    companion object {
        val Empty = LiveCells(LongArray(0))

        fun of(coordinates: Iterable<CellCoordinate>): LiveCells {
            val unique = LongHashSet()
            coordinates.forEach { unique.add(CellCoordinates.pack(it.x, it.y)) }
            return fromPacked(unique.toLongArray())
        }

        fun fromPacked(packed: LongArray): LiveCells {
            if (packed.isEmpty()) return Empty
            val unique = LongHashSet(packed.size)
            packed.forEach(unique::add)
            val cells = unique.toLongArray()
            cells.sort()
            return LiveCells(cells)
        }

        internal fun fromUniquePacked(packed: LongArray): LiveCells {
            if (packed.isEmpty()) return Empty
            packed.sort()
            return LiveCells(packed)
        }
    }
}

data class CellCoordinate(val x: Int, val y: Int)
