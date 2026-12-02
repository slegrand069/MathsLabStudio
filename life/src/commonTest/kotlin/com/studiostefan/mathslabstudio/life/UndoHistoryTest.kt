package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.edit.UndoHistory
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UndoHistoryTest {
    @Test fun inverseDiffRestoresAddedAndRemovedCellsExactly() {
        val before = LiveCells.of(listOf(CellCoordinate(3, -2), CellCoordinate(9, 8)))
        val after = LiveCells.of(listOf(CellCoordinate(3, -2), CellCoordinate(0, 0)))
        val history = UndoHistory()
        assertTrue(history.record(before, after, editedBefore = true))
        val undone = history.undo(after)
        assertEquals(before, undone?.cells)
        assertTrue(undone?.editedSinceInitial == true)
    }

    @Test fun keepsAtMostTwentyActionsAndRejectsAnUnstorableAction() {
        val history = UndoHistory(maxActions = 20, maxBytes = 10_000)
        var current = LiveCells.Empty
        repeat(21) { index ->
            val next = LiveCells.of(listOf(CellCoordinate(index, 0)))
            assertTrue(history.record(current, next, false)); current = next
        }
        assertEquals(20, history.size)
        val constrained = UndoHistory(maxActions = 20, maxBytes = 200)
        assertFalse(constrained.record(LiveCells.Empty, LiveCells.fromPacked(LongArray(100) { it.toLong() }), false))
        repeat(20) {
            val result = history.undo(current)
            assertTrue(result != null)
            current = result!!.cells
        }
    }

    @Test fun emptyHistoryHasNoUndo() {
        assertNull(UndoHistory().undo(LiveCells.Empty))
    }
}
