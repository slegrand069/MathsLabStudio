package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y
import com.studiostefan.mathslabstudio.life.model.CoordinateOverflowException
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LangtonEngineTest {
    @Test
    fun allOrientationsTurnAndMoveExactlyOnceFromWhiteAndBlack() {
        val origin = pack(-5, -12)
        val right = listOf(Direction.E, Direction.S, Direction.W, Direction.N)
        val left = listOf(Direction.W, Direction.N, Direction.E, Direction.S)
        for ((index, direction) in Direction.entries.withIndex()) {
            for (active in listOf(false, true)) {
                val configuration = LangtonConfiguration("Rotation", cells = if (active) setOf(origin) else emptySet(),
                    mice = listOf(MouseStart(origin, direction, MouseColor.BLACK)))
                val engine = LangtonEngine(configuration)
                val turned = if (active) left[index] else right[index]
                engine.step()
                val mouse = engine.statistics().mice.single()
                assertEquals(turned, mouse.direction)
                assertEquals(pack(-5 + turned.dx, -12 + turned.dy), mouse.cell)
                assertEquals(if (active) null else mouse.id, engine.ownerAt(origin))
                assertNull(engine.ownerAt(mouse.cell))
                assertEquals(1L, mouse.moves)
                assertEquals(if (active) 1L else 0L, mouse.leftTurns)
                assertEquals(if (active) 0L else 1L, mouse.rightTurns)
            }
        }
    }

    @Test
    fun redThenBlueSeeTheSuccessiveStatesOfAGreenCell() {
        val origin = pack(0, 0)
        val engine = LangtonEngine(LangtonConfiguration("Rouge, bleu et vert", mice = listOf(
            MouseStart(pack(100, 100), Direction.N, MouseColor.RED),
            MouseStart(pack(-100, 100), Direction.N, MouseColor.BLUE_DARK),
            MouseStart(origin, Direction.N, MouseColor.GREEN_DARK),
        )))
        engine.step()
        assertEquals(3L, engine.ownerAt(origin))
        engine.removeMouse(3)
        engine.placeMouse(1, origin)
        engine.placeMouse(2, origin)
        engine.orientMouse(1, Direction.N)
        engine.orientMouse(2, Direction.N)
        engine.step()

        val (red, blue, green) = engine.statistics().mice
        assertEquals(pack(-1, 0), red.cell)
        assertEquals(Direction.W, red.direction)
        assertEquals(pack(1, 0), blue.cell)
        assertEquals(Direction.E, blue.direction)
        assertEquals(2L, engine.ownerAt(origin))
        assertEquals(MouseColor.BLUE_DARK, engine.colorOf(2L))
        assertEquals(false, green.active)
        assertEquals(pack(1, 0), green.cell)
        assertEquals(Direction.E, green.direction)
        assertEquals(0, green.attributed)
        assertEquals(5L, engine.moves)
        assertEquals(2L, engine.iterations)
    }

    @Test
    fun colorReuseKeepsBothIdentitiesAndUpdatesHistoricalAttribution() {
        val engine = LangtonEngine()
        val second = engine.addMouse(pack(20, 20), Direction.N)
        engine.step()
        engine.removeMouse(second)
        val successor = engine.addMouse(pack(20, 20), Direction.N)
        assertNotEquals(second, successor)
        assertEquals(engine.colorOf(second), engine.colorOf(successor))
        assertEquals(second, engine.ownerAt(pack(20, 20)))
        assertEquals(1, engine.statistics().mice[1].attributed)
        engine.step()
        assertNull(engine.ownerAt(pack(20, 20)))
        assertEquals(0, engine.statistics().mice[1].attributed)
        assertEquals(listOf(1L, second, successor), engine.statistics().mice.map { it.id })
    }

    @Test
    fun oneToTenMiceCanShareTheSamePositionAndKeepCreationOrder() {
        val engine = LangtonEngine()
        assertFailsWith<IllegalArgumentException> { engine.removeMouse(1) }
        repeat(9) { engine.addMouse(pack(0, 0), Direction.N) }
        assertEquals(10, engine.activeMouseCount)
        assertFailsWith<IllegalArgumentException> { engine.addMouse(0, Direction.W) }
        assertEquals(MouseColor.entries, engine.mousePositions().map { it.color })
        engine.step()
        assertEquals(10L, engine.moves)
        assertEquals(listOf(1, -1, 1, -1, 1, -1, 1, -1, 1, -1), engine.mousePositions().map { x(it.cell) })
        assertNull(engine.ownerAt(0))
        engine.removeMouse(4)
        val newId = engine.addMouse(0, Direction.S)
        assertEquals(11L, newId)
        assertEquals((1L..11).filter { it != 4L }, engine.mousePositions().map { it.id })
        assertEquals(MouseColor.GREEN_DARK, engine.colorOf(newId))
    }

    @Test
    fun fixedPaletteOrdersAutomaticColorsAndPresets() {
        val expected = listOf(
            "BLACK" to 0xFF000000, "RED" to 0xFFEF4444, "BLUE_DARK" to 0xFF1D4ED8,
            "GREEN_DARK" to 0xFF15803D, "YELLOW" to 0xFFEAB308, "PURPLE" to 0xFF9333EA,
            "ORANGE" to 0xFFF97316, "BLUE_LIGHT" to 0xFF38BDF8, "BROWN" to 0xFF795548,
            "GREEN_LIGHT" to 0xFF84CC16,
        )
        val engine = LangtonEngine()
        repeat(9) { engine.addMouse(pack(it + 1, 0), Direction.N) }
        val colony = LangtonPresets.all.single { it.mice.size == 10 }
        val random = LangtonPresets.random(20, 20, 30, 42L, 10)
        assertEquals(expected, engine.mousePositions().map { it.color.name to it.color.argb })
        assertEquals(expected, colony.mice.map { it.color.name to it.color.argb })
        assertEquals(expected, random.mice.map { it.color.name to it.color.argb })
    }

    @Test
    fun visitsAndBoundsIncludeStartAndWalkButExcludeTeleportsAndEdits() {
        val engine = LangtonEngine()
        engine.toggleCell(pack(-100, 100))
        val placed = pack(100, -25)
        engine.placeMouse(1, placed)
        assertEquals(1, engine.statistics().distinctVisited)
        engine.step()
        val stats = engine.statistics()
        assertEquals(3, stats.distinctVisited)
        assertEquals(102L, stats.exploredWidth)
        assertEquals(26L, stats.exploredHeight)
        assertEquals(1, stats.unattributed)
        assertEquals(2, stats.activeCells)
        assertEquals(1, stats.mice.single().attributed)
        engine.toggleCell(placed)
        assertEquals(0, engine.statistics().mice.single().attributed)
        assertEquals(1L, engine.statistics().moves)
    }

    @Test
    fun randomInitializationIsDeterministicAndResetUsesTheExactInitialState() {
        val initial = LangtonPresets.random(51, 22, 38, -309, 8)
        assertEquals(initial, LangtonPresets.random(51, 22, 38, -309, 8))
        assertNotEquals(initial, LangtonPresets.random(51, 22, 38, -308, 8))
        assertTrue(initial.cells.all { x(it) in -25..25 && y(it) in -11..10 })
        assertEquals(8, initial.mice.size)
        val first = LangtonEngine(initial)
        val second = LangtonEngine(initial)
        repeat(5_000) {
            first.step()
            second.step()
        }
        assertEquals(first.progress(), second.progress())
        assertEquals(grid(first), grid(second))
        first.removeMouse(2L)
        first.toggleCell(pack(31, 24))
        val reset = first.reset()
        assertEquals(initial, reset.initialConfiguration)
        assertEquals(LangtonEngine(initial).statistics(), reset.statistics())
        assertEquals(listOf(0L), reset.chartHistory().map { it.iteration })
        assertEquals(10, LangtonPresets.all.distinctBy { it.name }.size)
    }

    @Test
    fun preparationEditsBecomeTheStartingConfiguration() {
        val engine = LangtonEngine()
        engine.toggleCell(pack(4, -7))
        engine.orientMouse(1, Direction.W)
        engine.addMouse(pack(-1, -2), Direction.E)
        val initial = engine.initialConfiguration
        engine.step()
        engine.toggleCell(pack(500, 500))
        engine.placeMouse(1, pack(40, 40))
        assertEquals(initial, engine.reset().initialConfiguration)
        assertEquals(setOf(pack(4, -7)), initial.cells)
        assertEquals(listOf(Direction.W, Direction.E), initial.mice.map { it.direction })
    }

    @Test
    fun symbolicOverflowAndMemoryPressureLeaveAnEntireIterationIntact() {
        val engine = LangtonEngine(LangtonConfiguration("Bord signé", mice = listOf(
            MouseStart(0, Direction.N, MouseColor.BLACK),
            MouseStart(pack(Int.MAX_VALUE, -2), Direction.N, MouseColor.RED),
        )))
        val progress = engine.progress()
        val stats = engine.statistics()
        assertFailsWith<CoordinateOverflowException> { engine.step() }
        assertFailsWith<LangtonCapacityException> { engine.step(memoryBudget = 10) }
        assertEquals(progress, engine.progress())
        assertEquals(stats, engine.statistics())
        assertTrue(grid(engine).isEmpty())

        val saved = LangtonEngine().progress()
        val atLimit = LangtonEngine.restore(LangtonPresets.classic,
            saved.copy(iterations = Long.MAX_VALUE, moves = Long.MAX_VALUE,
                mice = listOf(saved.mice.single().copy(rightTurns = Long.MAX_VALUE))), emptySequence(), sequenceOf(0L))
        assertFailsWith<LangtonCapacityException> { atLimit.step() }
        assertEquals(Long.MAX_VALUE, atLimit.moves)
    }

    @Test
    fun classicMatchesAReferenceGridAndRepeatsTheTranslated104StepHighway() {
        val engine = LangtonEngine()
        // Independent reference: tuple coordinates, complex-plane rotations, binary set.
        val black = HashSet<Pair<Int, Int>>()
        var px = 0
        var py = 0
        var dx = 0
        var dy = -1
        val path = ArrayList<MousePosition>()
        val counts = ArrayList<Int>()
        repeat(10_832) { n ->
            val p = px to py
            val previousDx = dx
            if (black.remove(p)) {
                dx = dy
                dy = -previousDx
            } else {
                black.add(p)
                dx = -dy
                dy = previousDx
            }
            px += dx
            py += dy
            engine.step()
            val mouse = engine.mousePositions().single()
            assertEquals(px to py, x(mouse.cell) to y(mouse.cell), "Déplacement ${n + 1}")
            assertEquals(dx to dy, mouse.direction.dx to mouse.direction.dy)
            assertEquals(black.size, engine.activeCellCount)
            path.add(mouse)
            counts.add(engine.activeCellCount)
        }
        assertEquals(black.map { pack(it.first, it.second) }.toSet(), grid(engine).keys)

        val start = 10_400 - 1
        val period = 104
        val driftX = x(path[start + period].cell) - x(path[start].cell)
        val driftY = y(path[start + period].cell) - y(path[start].cell)
        assertEquals(2, abs(driftX))
        assertEquals(2, abs(driftY))
        for (i in start until path.size - period) {
            val current = path[i]
            val later = path[i + period]
            assertEquals(current.direction, later.direction)
            assertEquals(pack(x(current.cell) + driftX, y(current.cell) + driftY), later.cell)
            assertEquals(12, counts[i + period] - counts[i])
        }
        val stats = engine.statistics()
        val mouse = stats.mice.single()
        assertEquals(10_832L, stats.iterations)
        assertEquals(stats.iterations, stats.moves)
        assertEquals(stats.moves, mouse.leftTurns + mouse.rightTurns)
        assertEquals(stats.activeCells.toLong(), mouse.activations - mouse.deactivations)
        assertEquals(stats.activeCells, mouse.attributed)
        assertTrue(engine.chartHistory().size <= 1025)
        assertEquals(HistoryPoint(stats.iterations, stats.activeCells, stats.distinctVisited), engine.chartHistory().last())
    }

    private fun grid(engine: LangtonEngine): Map<Long, Long> = buildMap { engine.forEachCell { cell, owner -> put(cell, owner) } }
}
