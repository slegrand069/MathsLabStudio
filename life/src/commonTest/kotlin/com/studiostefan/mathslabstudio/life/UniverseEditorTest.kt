package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.edit.EditTool
import com.studiostefan.mathslabstudio.life.edit.UniverseEditor
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class UniverseEditorTest {
    @Test fun insertsTheBoundingBoxAroundTheViewCenterAndPreservesExistingCells() {
        val pattern = LiveCells.of(listOf(CellCoordinate(80, 15), CellCoordinate(82, 15), CellCoordinate(82, 16)))
        val overlap = CellCoordinate(-101, -51)
        val inPatternHole = CellCoordinate(-100, -51)
        val outside = CellCoordinate(500, 300)
        val initial = LiveCells.of(listOf(overlap, inPatternHole, outside))
        val center = WorldPoint(-99.5, -50.0)
        val first = UniverseEditor.insertPattern(initial, pattern, center, populationLimit = 5)
        assertEquals(LiveCells.of(listOf(overlap, inPatternHole, outside, CellCoordinate(-99, -51), CellCoordinate(-99, -50))), first)
        assertEquals(first, UniverseEditor.insertPattern(first, pattern, center, populationLimit = 5))

        val second = UniverseEditor.insertPattern(first, pattern, WorldPoint(10.49, 20.5), populationLimit = 8)
        assertEquals(8, second.size)
        first.forEach { x, y -> assertTrue(second.contains(x, y)) }
        assertTrue(second.contains(9, 20))
        assertTrue(second.contains(11, 21))
    }

    @Test fun rejectsInsertionBeyondPopulationOrCoordinateLimits() {
        val pattern = LiveCells.of(listOf(CellCoordinate(-10, -5), CellCoordinate(-9, -5)))
        val initial = LiveCells.of(listOf(CellCoordinate(0, 0)))
        assertFailsWith<IllegalArgumentException> {
            UniverseEditor.insertPattern(initial, pattern, WorldPoint(10.0, 10.0), populationLimit = 2)
        }
        assertFailsWith<IllegalArgumentException> {
            UniverseEditor.insertPattern(initial, pattern, WorldPoint(Int.MAX_VALUE + 1.0, 0.0), populationLimit = 3)
        }
    }

    @Test fun toggleAndBrushRespectCellSetsAndRadius() {
        val one = UniverseEditor.apply(LiveCells.Empty, EditTool.Toggle, CellCoordinate(-2, 4), populationLimit = 10)
        assertTrue(one.contains(-2, 4))
        assertTrue(UniverseEditor.apply(one, EditTool.Toggle, CellCoordinate(-2, 4), populationLimit = 10).isEmpty)
        val brush = UniverseEditor.apply(LiveCells.Empty, EditTool.Pencil, CellCoordinate(0, 0), radius = 2, populationLimit = 30)
        assertEquals(13, brush.size)
        val erased = UniverseEditor.apply(brush, EditTool.Eraser, CellCoordinate(0, 0), radius = 1, populationLimit = 30)
        assertEquals(8, erased.size)
    }

    @Test fun pencilInterpolatesFastPointerMovesWithoutGaps() {
        val result = UniverseEditor.apply(LiveCells.Empty, EditTool.Pencil, CellCoordinate(-4, 2), CellCoordinate(4, 2), populationLimit = 100)
        assertTrue(result.size >= 9)
        for (x in -4..4) assertTrue(result.contains(x, 2))
    }

    @Test fun geometricShapesAreOutlineOnlyAndUseMidpointCircle() {
        val segment = UniverseEditor.apply(LiveCells.Empty, EditTool.Segment, CellCoordinate(0, 0), CellCoordinate(4, 2), populationLimit = 20)
        assertEquals(5, segment.size)
        val rectangle = UniverseEditor.apply(LiveCells.Empty, EditTool.Rectangle, CellCoordinate(0, 0), CellCoordinate(3, 2), populationLimit = 20)
        assertEquals(10, rectangle.size)
        assertFalse(rectangle.contains(1, 1))
        val circle = UniverseEditor.apply(LiveCells.Empty, EditTool.Circle, CellCoordinate(0, 0), CellCoordinate(3, 0), populationLimit = 40)
        assertTrue(circle.contains(0, -3)); assertTrue(circle.contains(0, 3))
        assertFalse(circle.contains(0, 0))
    }

    @Test fun populationLimitAndCoordinateOverflowRejectWholeIntervention() {
        assertFailsWith<IllegalArgumentException> {
            UniverseEditor.apply(LiveCells.Empty, EditTool.Segment, CellCoordinate(0, 0), CellCoordinate(5, 0), populationLimit = 4)
        }
        assertFailsWith<IllegalArgumentException> {
            UniverseEditor.apply(LiveCells.Empty, EditTool.Pencil, CellCoordinate(Int.MAX_VALUE, 0), radius = 2, populationLimit = 20)
        }
    }
}
