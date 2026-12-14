package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CameraEditingTest {
    private val viewport = Viewport(801.0, 615.0)

    @Test fun mapsShiftedNegativeCoordinatesAtEveryZoom() {
        val target = WorldPoint(-1_500_002.25, 2_000_004.75)
        for (zoom in listOf(Camera.MIN_ZOOM, 16.0, Camera.MAX_ZOOM)) {
            val camera = Camera(pixelsPerCell = zoom).panPixels(1_500_000 * zoom, -2_000_000 * zoom)
            val touch = camera.worldToScreen(target, viewport)
            assertEquals(CellCoordinate(-1_500_003, 2_000_004), camera.screenToCell(touch, viewport))
        }
    }

    @Test fun resolvesTwoPointsWithinTheSamePixelByTheirGridCoordinates() {
        val camera = Camera(-10.0, -20.0, Camera.MIN_ZOOM)
        assertEquals(CellCoordinate(-13, -20), camera.screenToCell(ScreenPoint(400.2, 307.5), viewport))
        assertEquals(CellCoordinate(-8, -20), camera.screenToCell(ScreenPoint(400.8, 307.5), viewport))
    }

    @Test fun acceptsEdgeCellsAndRejectsPositionsOutsideTheGrid() {
        val center = ScreenPoint(400.5, 307.5)
        val camera = Camera(Int.MAX_VALUE + 0.5, Int.MIN_VALUE.toDouble())
        assertEquals(CellCoordinate(Int.MAX_VALUE, Int.MIN_VALUE), camera.screenToCell(center, viewport))
        assertNull(camera.screenToCell(center.copy(x = center.x + 8.0), viewport))
        assertNull(camera.screenToCell(center.copy(y = center.y - 0.25), viewport))
    }
}
