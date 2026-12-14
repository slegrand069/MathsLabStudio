package com.studiostefan.mathslabstudio.life.camera

import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Double precision camera, with world-relative arithmetic performed before pixel conversion. */
data class WorldPoint(val x: Double, val y: Double)
data class ScreenPoint(val x: Double, val y: Double)
data class Viewport(val width: Double, val height: Double)

data class Camera(val centerX: Double = 0.0, val centerY: Double = 0.0, val pixelsPerCell: Double = 16.0) {
    init { require(centerX.isFinite() && centerY.isFinite() && pixelsPerCell.isFinite() && pixelsPerCell > 0) }
    fun worldToScreen(point: WorldPoint, viewport: Viewport): ScreenPoint = ScreenPoint(
        ((point.x - centerX) * pixelsPerCell + viewport.width / 2.0),
        ((point.y - centerY) * pixelsPerCell + viewport.height / 2.0),
    )
    fun screenToWorld(point: ScreenPoint, viewport: Viewport): WorldPoint = WorldPoint(
        (point.x - viewport.width / 2.0) / pixelsPerCell + centerX,
        (point.y - viewport.height / 2.0) / pixelsPerCell + centerY,
    )
    fun screenToCell(point: ScreenPoint, viewport: Viewport): CellCoordinate? {
        val world = screenToWorld(point, viewport)
        // A cell occupies [x, x + 1) × [y, y + 1), including below one pixel per cell.
        val x = floor(world.x)
        val y = floor(world.y)
        val coordinates = Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()
        if (x !in coordinates || y !in coordinates) return null
        return CellCoordinate(x.toInt(), y.toInt())
    }
    fun panPixels(dx: Double, dy: Double) = copy(centerX = centerX - dx / pixelsPerCell, centerY = centerY - dy / pixelsPerCell)
    fun zoomAt(factor: Double, anchor: ScreenPoint, viewport: Viewport): Camera {
        require(factor.isFinite() && factor > 0)
        val fixedWorld = screenToWorld(anchor, viewport)
        val zoom = (pixelsPerCell * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val next = copy(pixelsPerCell = zoom)
        val after = next.screenToWorld(anchor, viewport)
        return next.copy(centerX = centerX + fixedWorld.x - after.x, centerY = centerY + fixedWorld.y - after.y)
    }
    fun centerOnOrigin() = copy(centerX = 0.0, centerY = 0.0)
    fun fit(cells: LiveCells, viewport: Viewport, margin: Double = 0.85): Camera? {
        if (cells.isEmpty || viewport.width <= 0 || viewport.height <= 0) return null
        var minX = Int.MAX_VALUE; var minY = Int.MAX_VALUE; var maxX = Int.MIN_VALUE; var maxY = Int.MIN_VALUE
        cells.forEach { x, y -> minX = min(minX, x); minY = min(minY, y); maxX = max(maxX, x); maxY = max(maxY, y) }
        val width = (maxX.toLong() - minX.toLong() + 1).toDouble()
        val height = (maxY.toLong() - minY.toLong() + 1).toDouble()
        return Camera((minX.toDouble() + maxX.toDouble()) / 2.0, (minY.toDouble() + maxY.toDouble()) / 2.0,
            min(viewport.width / width, viewport.height / height).times(margin).coerceIn(MIN_ZOOM, MAX_ZOOM))
    }
    fun visibleCellBounds(viewport: Viewport, marginCells: Int = 1): CellBounds {
        val a = screenToWorld(ScreenPoint(0.0, 0.0), viewport)
        val b = screenToWorld(ScreenPoint(viewport.width, viewport.height), viewport)
        return CellBounds(floor(min(a.x, b.x)).toLong() - marginCells, floor(min(a.y, b.y)).toLong() - marginCells,
            floor(max(a.x, b.x)).toLong() + marginCells, floor(max(a.y, b.y)).toLong() + marginCells)
    }
    companion object { const val MIN_ZOOM = 0.125; const val MAX_ZOOM = 128.0 }
}
data class CellBounds(val minX: Long, val minY: Long, val maxX: Long, val maxY: Long) {
    fun contains(x: Int, y: Int) = x.toLong() in minX..maxX && y.toLong() in minY..maxY
}
