package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.camera.CellBounds
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y

/** Only occupied 32×32 blocks are indexed. Zero is the owner of an unattributed active cell. */
internal class SparseLangtonGrid {
    private val blocks = HashMap<Long, MutableMap<Long, Long>>()
    var size = 0
        private set
    val blockCount: Int get() = blocks.size

    operator fun get(cell: Long): Long? = blocks[block(cell)]?.get(cell)

    fun set(cell: Long, owner: Long) {
        if (blocks.getOrPut(block(cell)) { HashMap(4) }.put(cell, owner) == null) size++
    }

    fun remove(cell: Long): Long? {
        val key = block(cell)
        val block = blocks[key] ?: return null
        val previous = block.remove(cell) ?: return null
        size--
        if (block.isEmpty()) blocks.remove(key)
        return previous
    }

    fun forEach(visit: (Long, Long) -> Unit) {
        for (block in blocks.values) for ((cell, owner) in block) visit(cell, owner)
    }

    fun visible(bounds: CellBounds, visit: (Long, Long) -> Unit) {
        val left = bounds.minX.coerceAtLeast(Int.MIN_VALUE.toLong())
        val top = bounds.minY.coerceAtLeast(Int.MIN_VALUE.toLong())
        val right = bounds.maxX.coerceAtMost(Int.MAX_VALUE.toLong())
        val bottom = bounds.maxY.coerceAtMost(Int.MAX_VALUE.toLong())
        if (left > right || top > bottom) return
        val minX = left.toInt() shr SHIFT
        val minY = top.toInt() shr SHIFT
        val maxX = right.toInt() shr SHIFT
        val maxY = bottom.toInt() shr SHIFT
        val area = (maxX.toLong() - minX + 1) * (maxY.toLong() - minY + 1)
        if (area <= blocks.size.toLong()) {
            for (by in minY..maxY) for (bx in minX..maxX) {
                blocks[pack(bx, by)]?.let { visitBlock(it, bounds, visit) }
            }
        } else {
            for ((key, block) in blocks) {
                if (x(key) in minX..maxX && y(key) in minY..maxY) visitBlock(block, bounds, visit)
            }
        }
    }

    private fun visitBlock(block: Map<Long, Long>, bounds: CellBounds, visit: (Long, Long) -> Unit) {
        for ((cell, owner) in block) if (bounds.contains(x(cell), y(cell))) visit(cell, owner)
    }

    private fun block(cell: Long) = pack(x(cell) shr SHIFT, y(cell) shr SHIFT)

    private companion object { const val SHIFT = 5 }
}
