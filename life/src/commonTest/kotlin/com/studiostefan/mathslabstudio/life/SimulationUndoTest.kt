package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SimulationUndoTest {
    @Test fun undoAtGenerationZeroRestoresInitialPopulation() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val initial = LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0)))
        val controller = SimulationController(initial = initial, scope = scope)
        try {
            controller.intervene(LiveCells.of(listOf(CellCoordinate(2, 2)))); yield()
            assertEquals(1, controller.state.value.undoCount)
            controller.undo(); yield()
            assertEquals(initial, controller.state.value.cells)
            assertEquals(initial, controller.state.value.initial)
            assertEquals(0, controller.state.value.undoCount)
        } finally { controller.close() }
    }

    @Test fun postGenerationUndoPreservesGenerationInitialAndInterventionMarker() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val block = LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0), CellCoordinate(0, 1), CellCoordinate(1, 1)))
        val controller = SimulationController(initial = block, scope = scope)
        try {
            controller.step()
            while (controller.state.value.generation < 1L) delay(1)
            assertEquals(1L, controller.state.value.generation)
            val edited = LiveCells.of(block + CellCoordinate(8, 8))
            controller.intervene(edited)
            while (controller.state.value.cells != edited) delay(1)
            assertTrue(controller.state.value.editedSinceInitial)
            controller.undo()
            while (controller.state.value.undoCount != 0) delay(1)
            assertEquals(1L, controller.state.value.generation)
            assertEquals(block, controller.state.value.initial)
            assertEquals(block, controller.state.value.cells)
            assertFalse(controller.state.value.editedSinceInitial)
        } finally { controller.close() }
    }

    @Test fun clearCurrentAtLaterGenerationIsUndoableWithoutReplacingInitial() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val block = LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0), CellCoordinate(0, 1), CellCoordinate(1, 1)))
        val controller = SimulationController(initial = block, scope = scope)
        try {
            controller.step()
            while (controller.state.value.generation < 1L) delay(1)
            controller.clearCurrent()
            while (!controller.state.value.cells.isEmpty) delay(1)
            assertTrue(controller.state.value.cells.isEmpty)
            assertEquals(1L, controller.state.value.generation)
            assertEquals(block, controller.state.value.initial)
            controller.undo(); yield()
            assertEquals(block, controller.state.value.cells)
            assertEquals(1L, controller.state.value.generation)
        } finally { controller.close() }
    }

    private operator fun LiveCells.plus(cell: CellCoordinate): List<CellCoordinate> = buildList {
        forEach { x, y -> add(CellCoordinate(x, y)) }
        add(cell)
    }
}
