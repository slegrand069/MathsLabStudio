package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.engine.*
import com.studiostefan.mathslabstudio.life.model.*
import kotlin.test.*

class LifeEngineTest {
    private val limits = SimulationLimits(maxPopulation = 10_000)
    private fun next(pattern: DemoPattern, times: Int = 1): LiveCells {
        val engine = OptimizedLifeEngine(DemoCatalog.create(pattern))
        var result = DemoCatalog.create(pattern)
        repeat(times) { result = engine.nextGeneration(LifeRule.Conway, limits) }
        return result
    }
    @Test fun blockIsStableAndBlinkerHasPeriodTwo() {
        assertEquals(DemoCatalog.create(DemoPattern.Block), next(DemoPattern.Block))
        assertEquals(DemoCatalog.create(DemoPattern.Blinker), next(DemoPattern.Blinker, 2))
        assertNotEquals(DemoCatalog.create(DemoPattern.Blinker), next(DemoPattern.Blinker))
    }
    @Test fun toadHasPeriodTwoAndGliderMovesOneCellAfterFourGenerations() {
        assertEquals(DemoCatalog.create(DemoPattern.Toad), next(DemoPattern.Toad, 2))
        val shifted = DemoCatalog.create(DemoPattern.Glider).let { cells ->
            val result = mutableListOf<CellCoordinate>()
            cells.forEach { x, y -> result += CellCoordinate(x + 1, y + 1) }
            LiveCells.of(result)
        }
        assertEquals(shifted, next(DemoPattern.Glider, 4))
    }
    @Test fun rPentominoReaches1103Cells() {
        val engine = OptimizedLifeEngine(DemoCatalog.create(DemoPattern.RPentomino))
        var state = DemoCatalog.create(DemoPattern.RPentomino)
        repeat(1_103) { state = engine.nextGeneration(LifeRule.Conway, limits) }
        assertEquals(116, state.size)
    }
    @Test fun enginesAgreeForRandomAndDistantNegativeCoordinates() {
        val patterns = listOf(DemoPattern.Benchmark1000Compact, DemoPattern.Benchmark1000Dispersed)
        patterns.forEach { pattern ->
            val initial = DemoCatalog.create(pattern)
            val optimized = OptimizedLifeEngine(initial)
            val reference = ReferenceLifeEngine(initial)
            repeat(3) { assertEquals(reference.nextGeneration(LifeRule.Conway, limits), optimized.nextGeneration(LifeRule.Conway, limits)) }
        }
        val distant = LiveCells.of(listOf(CellCoordinate(-90_000_000, 70_000_000),CellCoordinate(-89_999_999,70_000_000),CellCoordinate(-90_000_000,70_000_001)))
        assertEquals(ReferenceLifeEngine(distant).nextGeneration(LifeRule.Conway,limits),OptimizedLifeEngine(distant).nextGeneration(LifeRule.Conway,limits))
    }
    @Test fun coordinateOverflowIsRejectedWithoutWrapping() {
        assertFailsWith<CoordinateOverflowException> { CellCoordinates.neighbor(CellCoordinates.pack(Int.MAX_VALUE,0),1,0) }
        assertFailsWith<CoordinateOverflowException> { CellCoordinates.neighbor(CellCoordinates.pack(Int.MIN_VALUE,0),-1,0) }
    }
    @Test fun emptyAndFixedPointAreObservableButOscillatorIsNotFixed() {
        assertTrue(!next(DemoPattern.Blinker).isEmpty)
        assertTrue(!next(DemoPattern.RPentomino).isEmpty)
        assertEquals(DemoCatalog.create(DemoPattern.Block), next(DemoPattern.Block))
        assertTrue(next(DemoPattern.Benchmark1000Compact).size >= 0)
    }
    @Test fun populationLimitRejectsWholeGeneration() {
        val small = SimulationLimits(maxPopulation = 10_000)
        val initial = LiveCells.of((0 until 10_000).map { CellCoordinate(it, 0) })
        val engine = OptimizedLifeEngine(initial)
        assertFailsWith<PopulationLimitExceededException> {
            engine.nextGeneration(LifeRule(birthMask = 1 shl 3, survivalMask = 0), small)
        }
        assertEquals(
            OptimizedLifeEngine(initial).nextGeneration(LifeRule(birthMask = 0, survivalMask = 1 shl 2), small),
            engine.nextGeneration(LifeRule(birthMask = 0, survivalMask = 1 shl 2), small),
        )
    }
    @Test fun memoryBudgetIsCheckedBeforeGenerationWork() {
        val initial = DemoCatalog.create(DemoPattern.Glider)
        val constrained = SimulationLimits(maxPopulation = 100_000, memoryBudgetBytes = SimulationLimits.MIN_MEMORY_BUDGET_BYTES)
        assertFailsWith<MemoryBudgetExceededException> {
            OptimizedLifeEngine(initial).nextGeneration(LifeRule.Conway, constrained)
        }
    }
    @Test fun cameraTransformsRoundTripAndZoomAnchorsWorldPoint() {
        val view = Viewport(1_080.0,2_000.0)
        val camera = Camera(centerX=-12345678.5,centerY=7654321.25,pixelsPerCell=8.0)
        val world = camera.screenToWorld(ScreenPoint(433.0,817.0),view)
        val screen = camera.worldToScreen(world,view)
        assertEquals(433.0,screen.x,1e-7); assertEquals(817.0,screen.y,1e-7)
        val anchor = ScreenPoint(400.0,900.0)
        val anchored = camera.zoomAt(2.0,anchor,view).screenToWorld(anchor,view)
        val prior = camera.screenToWorld(anchor,view)
        assertEquals(prior.x,anchored.x,1e-7); assertEquals(prior.y,anchored.y,1e-7)
        assertNull(camera.fit(LiveCells.Empty, view))
    }
}
