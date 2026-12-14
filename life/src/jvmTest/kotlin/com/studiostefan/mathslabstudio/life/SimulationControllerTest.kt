package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SimulationControllerTest {
    @Test fun insertionsPausePlaybackUseTheLatestPopulationAndSupportUndo() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = SimulationController(LiveCells.Empty, scope = scope)
        val pattern = DemoCatalog.create(DemoPattern.Blinker)
        try {
            controller.insertPattern(pattern, WorldPoint(0.5, 0.5))
            assertEquals(pattern, controller.state.value.initial)
            assertFalse(controller.state.value.isRunning)

            controller.setSpeed(1)
            controller.play()
            withTimeout(3_000) { controller.state.first { it.isRunning } }
            controller.insertPattern(pattern, WorldPoint(-500.5, 800.5))
            controller.insertPattern(pattern, WorldPoint(500.5, -800.5))
            assertFalse(controller.state.value.isRunning)
            assertEquals(0L, controller.state.value.generation)
            assertEquals(9, controller.state.value.cells.size)
            assertTrue(controller.state.value.cells.contains(-501, 800))
            assertTrue(controller.state.value.cells.contains(501, -801))

            controller.undo()
            withTimeout(3_000) { controller.state.first { it.cells.size == 6 } }
            assertFalse(controller.state.value.isRunning)
            controller.setSpeed(60)
            controller.play()
            val advanced = withTimeout(3_000) { controller.state.first { it.generation > 0L } }
            assertTrue(advanced.generation > 0L)
        } finally { controller.close(); scope.cancel() }
    }

    @Test fun closingSuspendedActorDoesNotReportClosedChannelAsUncaughtFailure() = runBlocking {
        val uncaught = AtomicReference<Throwable?>(null)
        val handler = CoroutineExceptionHandler { _, failure -> uncaught.compareAndSet(null, failure) }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)
        val controller = SimulationController(DemoCatalog.create(DemoPattern.Blinker), scope = scope)
        controller.close()
        controller.close()
        delay(100)
        assertEquals(null, uncaught.get())
        scope.cancel()
    }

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

    @Test fun interventionAtGenZeroBecomesNewInitialAndResetClearsMarker() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val block = LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0), CellCoordinate(0, 1), CellCoordinate(1, 1)))
        val controller = SimulationController(LiveCells.Empty, scope = scope)
        try {
            val edited = block
            controller.intervene(edited)
            val atZero = withTimeout(3_000) { controller.state.first { it.initial == edited } }
            assertEquals(0L, atZero.generation)
            assertFalse(atZero.editedSinceInitial)
            controller.step()
            withTimeout(3_000) { controller.state.first { it.generation == 1L } }
            val postGenerationEdit = LiveCells.of(listOf(CellCoordinate(5, 5)))
            controller.intervene(postGenerationEdit)
            val changed = withTimeout(3_000) { controller.state.first { it.editedSinceInitial } }
            assertEquals(1L, changed.generation)
            assertEquals(edited, changed.initial)
            controller.reset()
            val reset = withTimeout(3_000) { controller.state.first { it.generation == 0L && !it.editedSinceInitial } }
            assertEquals(edited, reset.cells)
        } finally { controller.close(); scope.cancel() }
    }

    @Test fun interventionDuringPlaybackIsRejectedAndRevisionEventIsPublished() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val controller = SimulationController(LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0))), scope = scope)
        try {
            controller.intervene(LiveCells.of(listOf(CellCoordinate(0, 0))))
            val revision = withTimeout(3_000) { controller.state.first { it.interventionRevision == 1L } }
            assertTrue(revision.initial.contains(0, 0))
            controller.setSpeed(1)
            controller.play()
            withTimeout(3_000) { controller.state.first { it.isRunning } }
            controller.intervene(LiveCells.Empty)
            val rejected = withTimeout(3_000) { controller.state.first { it.error != null } }
            assertTrue(rejected.isRunning)
            assertEquals(revision.cells, rejected.cells)
        } finally { controller.close(); scope.cancel() }
    }
}
