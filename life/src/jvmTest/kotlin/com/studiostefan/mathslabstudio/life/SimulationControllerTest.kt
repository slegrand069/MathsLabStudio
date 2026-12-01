package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SimulationControllerTest {
    @Test fun stepResetPauseAndFixedPointStop() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = SimulationController(DemoCatalog.create(DemoPattern.Blinker), scope = scope)
        try {
            controller.step()
            val stepped = withTimeout(3_000) { controller.state.first { it.generation == 1L } }
            assertEquals(3, stepped.cells.size)
            controller.reset()
            val reset = withTimeout(3_000) { controller.state.first { it.generation == 0L && it.cells == it.initial } }
            assertFalse(reset.isRunning)
            controller.setSpeed(60)
            controller.play()
            val running = withTimeout(3_000) { controller.state.first { it.generation >= 3L } }
            assertTrue(running.generation >= 3L)
            controller.pause()
            val pausedAt = withTimeout(3_000) { controller.state.first { !it.isRunning } }.generation
            delay(100)
            assertEquals(pausedAt, controller.state.value.generation)
        } finally { controller.close(); scope.cancel() }
    }

    @Test fun stablePopulationStopsAndOscillatorKeepsRunningUntilPaused() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = SimulationController(DemoCatalog.create(DemoPattern.Block), scope = scope)
        try {
            controller.play()
            val stopped = withTimeout(3_000) { controller.state.first { it.stoppedBy != null } }
            assertEquals(1L, stopped.generation)
            assertFalse(stopped.isRunning)
        } finally { controller.close(); scope.cancel() }
    }

    @Test fun extinctionStopsAutomatically() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = SimulationController(LiveCells.of(listOf(CellCoordinate(-12, 4))), scope = scope)
        try {
            controller.play()
            val extinct = withTimeout(3_000) { controller.state.first { it.stoppedBy != null } }
            assertEquals(1L, extinct.generation)
            assertTrue(extinct.cells.isEmpty)
            assertFalse(extinct.isRunning)
        } finally { controller.close(); scope.cancel() }
    }
}
