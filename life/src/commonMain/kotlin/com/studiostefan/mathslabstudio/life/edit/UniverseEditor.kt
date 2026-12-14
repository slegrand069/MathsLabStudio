package com.studiostefan.mathslabstudio.life.edit

import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.engine.LongHashSet
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.CellCoordinates
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class EditTool { Toggle, Pencil, Eraser, Segment, Rectangle, Circle }

/** Stateless, bounded editing algorithms shared by UI and tests. */
object UniverseEditor {
    fun insertPattern(source: LiveCells, pattern: LiveCells, center: WorldPoint, populationLimit: Int): LiveCells {
        if (pattern.isEmpty) return source
        require(pattern.size <= populationLimit) { "Cette insertion dépasserait la limite de population" }

        var minX = Int.MAX_VALUE
        var minY = Int.MAX_VALUE
        var maxX = Int.MIN_VALUE
        var maxY = Int.MIN_VALUE
        pattern.forEach { x, y ->
            minX = minOf(minX, x)
            minY = minOf(minY, y)
            maxX = maxOf(maxX, x)
            maxY = maxOf(maxY, y)
        }
        // Coordinates mark the top-left corner of each cell, so include the far cell's width.
        val dx = (center.x - (minX.toDouble() + maxX + 1.0) / 2.0).roundToLong()
        val dy = (center.y - (minY.toDouble() + maxY + 1.0) / 2.0).roundToLong()
        require(dx in (Int.MIN_VALUE.toLong() - minX)..(Int.MAX_VALUE.toLong() - maxX) &&
            dy in (Int.MIN_VALUE.toLong() - minY)..(Int.MAX_VALUE.toLong() - maxY)) { "Coordonnée hors limites" }

        val cells = LongHashSet((source.size + pattern.size).coerceAtMost(populationLimit))
        source.forEachPacked(cells::add)
        pattern.forEach { x, y ->
            cells.add(CellCoordinates.pack((x + dx).toInt(), (y + dy).toInt()))
            require(cells.size <= populationLimit) { "Cette insertion dépasserait la limite de population" }
        }
        return if (cells.size == source.size) source else LiveCells.fromUniquePacked(cells.toLongArray())
    }

    fun apply(
        source: LiveCells,
        tool: EditTool,
        start: CellCoordinate,
        end: CellCoordinate = start,
        radius: Int = 1,
        populationLimit: Int,
    ): LiveCells {
        require(radius in 1..64)
        require(populationLimit >= 0)
        val cells = HashSet<Long>(source.size + 64)
        source.copyPackedCells().forEach(cells::add)
        fun add(x: Int, y: Int) {
            cells.add(CellCoordinates.pack(x, y))
            require(cells.size <= populationLimit) { "Cette intervention dépasserait la limite de population" }
        }
        fun brush(cx: Int, cy: Int, alive: Boolean) {
            val r2 = radius.toLong() * radius
            for (dy in -radius..radius) for (dx in -radius..radius) {
                if (dx.toLong() * dx + dy.toLong() * dy <= r2) {
                    val x = cx.toLong() + dx; val y = cy.toLong() + dy
                    require(x in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() && y in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Coordonnée hors limites" }
                    val packed = CellCoordinates.pack(x.toInt(), y.toInt())
                    if (alive) add(x.toInt(), y.toInt()) else cells.remove(packed)
                }
            }
        }
        fun line(x0: Int, y0: Int, x1: Int, y1: Int, visit: (Int, Int) -> Unit) {
            val dxLong = abs(x1.toLong() - x0)
            val dyLong = abs(y1.toLong() - y0)
            require(max(dxLong, dyLong) <= MAX_RASTER_LENGTH) { "Forme trop grande" }
            val dx = dxLong.toInt(); val dy = dyLong.toInt()
            var x = x0; var y = y0
            val sx = if (x0 < x1) 1 else -1; val sy = if (y0 < y1) 1 else -1
            var error = dx - dy
            while (true) {
                visit(x, y)
                if (x == x1 && y == y1) break
                val twice = error.toLong() * 2
                if (twice > -dy) { error -= dy; x += sx }
                if (twice < dx) { error += dx; y += sy }
            }
        }
        when (tool) {
            EditTool.Toggle -> {
                val key = CellCoordinates.pack(start.x, start.y)
                if (!cells.remove(key)) add(start.x, start.y)
            }
            EditTool.Pencil, EditTool.Eraser -> line(start.x, start.y, end.x, end.y) { x, y -> brush(x, y, tool == EditTool.Pencil) }
            EditTool.Segment -> line(start.x, start.y, end.x, end.y) { x, y -> add(x, y) }
            EditTool.Rectangle -> {
                val left = minOf(start.x, end.x); val right = maxOf(start.x, end.x)
                val top = minOf(start.y, end.y); val bottom = maxOf(start.y, end.y)
                line(left, top, right, top, ::add); line(right, top, right, bottom, ::add)
                line(right, bottom, left, bottom, ::add); line(left, bottom, left, top, ::add)
            }
            EditTool.Circle -> {
                val dx = (end.x.toLong() - start.x).toDouble(); val dy = (end.y.toLong() - start.y).toDouble()
                val exactRadius = kotlin.math.sqrt(dx * dx + dy * dy)
                require(exactRadius <= MAX_RASTER_LENGTH) { "Cercle trop grand" }
                val radiusValue = exactRadius.roundToInt()
                var x = radiusValue; var y = 0; var decision = 1 - x
                while (x >= y) {
                    val points = arrayOf(
                        start.x.toLong() + x to start.y.toLong() + y, start.x.toLong() + y to start.y.toLong() + x,
                        start.x.toLong() - y to start.y.toLong() + x, start.x.toLong() - x to start.y.toLong() + y,
                        start.x.toLong() - x to start.y.toLong() - y, start.x.toLong() - y to start.y.toLong() - x,
                        start.x.toLong() + y to start.y.toLong() - x, start.x.toLong() + x to start.y.toLong() - y,
                    )
                    points.forEach { (px, py) ->
                        require(px in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() && py in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) { "Coordonnée hors limites" }
                        add(px.toInt(), py.toInt())
                    }
                    y++
                    if (decision <= 0) decision += 2 * y + 1 else { x--; decision += 2 * (y - x) + 1 }
                }
            }
        }
        return LiveCells.fromPacked(cells.toLongArray())
    }

    private const val MAX_RASTER_LENGTH = 2_000_000
}
