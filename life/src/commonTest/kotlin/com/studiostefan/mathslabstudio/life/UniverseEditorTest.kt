package com.studiostefan.mathslabstudio.life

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
