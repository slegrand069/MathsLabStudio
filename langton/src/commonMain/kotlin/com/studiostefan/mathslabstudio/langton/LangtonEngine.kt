package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.camera.CellBounds
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.neighbor
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y

const val NO_AUTHOR = 0L

data class MouseStatistics(
    val id: Long,
    val cell: Long,
    val direction: Direction,
    val color: MouseColor,
    val active: Boolean = true,
    val leftTurns: Long = 0,
    val rightTurns: Long = 0,
    val attributed: Int = 0,
) {
    val moves: Long get() = leftTurns + rightTurns
    val activations: Long get() = rightTurns
    val deactivations: Long get() = leftTurns
}

data class LangtonStatistics(
    val iterations: Long,
    val moves: Long,
    val activeCells: Int,
    val distinctVisited: Int,
    val exploredWidth: Long,
    val exploredHeight: Long,
    val unattributed: Int,
    val mice: List<MouseStatistics>,
) {
    val activeMice: Int get() = mice.count { it.active }
}

data class MousePosition(val id: Long, val cell: Long, val direction: Direction, val color: MouseColor)
data class LangtonProgress(
    val iterations: Long,
    val moves: Long,
    val nextId: Long,
    val mice: List<MouseStatistics>,
    val historyInterval: Long,
    val history: List<HistoryPoint>,
)

class LangtonCapacityException(message: String) : IllegalStateException(message)

/** Mutable engine with a single caller. IDs are monotonic within a simulation and also define creation order. */
class LangtonEngine private constructor(
    configuration: LangtonConfiguration,
    initialize: Boolean,
) {
    constructor(configuration: LangtonConfiguration = LangtonPresets.classic) : this(configuration, true)
    private val grid = SparseLangtonGrid()
    private val visited = HashSet<Long>()
    private val allMice = LinkedHashMap<Long, Mouse>()
    private val activeMice = ArrayList<Mouse>(MAX_MICE)
    private val history = LangtonHistory()
    private val directions = arrayOfNulls<Direction>(MAX_MICE)
    private val destinations = LongArray(MAX_MICE)
    private val initialCells = configuration.cells.toMutableSet()
    private var initialMice = configuration.mice.toList()
    private val name = configuration.name
    private val description = configuration.description

    private var minX = Int.MAX_VALUE
    private var minY = Int.MAX_VALUE
    private var maxX = Int.MIN_VALUE
    private var maxY = Int.MIN_VALUE
    private var nextId = 1L
    private var unattributed = 0

    var iterations = 0L
        private set
    var moves = 0L
        private set
    val activeCellCount: Int get() = grid.size
    val visitedCount: Int get() = visited.size
    val activeMouseCount: Int get() = activeMice.size
    val initialName: String get() = name
    val estimatedBytes: Long get() = grid.size * 112L + grid.blockCount * 192L +
        (visited.size.toLong() + initialCells.size) * 80L + allMice.size * 320L

    val initialConfiguration: LangtonConfiguration
        get() = LangtonConfiguration(name, description, initialCells.toSet(), initialMice)

    init {
        if (initialize) {
            for (cell in initialCells) grid.set(cell, NO_AUTHOR)
            unattributed = initialCells.size
            for (start in initialMice) {
                val mouse = Mouse(nextId++, start.cell, start.direction, start.color)
                allMice[mouse.id] = mouse
                activeMice.add(mouse)
                visit(mouse.cell)
            }
            recordHistory()
        }
    }

    fun step(memoryBudget: Long = Long.MAX_VALUE) {
        checkBudget(memoryBudget)
        if (iterations == Long.MAX_VALUE || moves > Long.MAX_VALUE - activeMice.size) {
            throw LangtonCapacityException("Limite numérique des compteurs atteinte. Simulation en pause.")
        }

        // Calculate destinations before any writes. Earlier flips to the same origin
        // are visible to later mice, and overflow leaves the entire iteration intact.
        for (i in activeMice.indices) {
            val mouse = activeMice[i]
            var active = grid[mouse.cell] != null
            for (previous in 0 until i) if (activeMice[previous].cell == mouse.cell) active = !active
            val direction = mouse.direction.turn(right = !active)
            directions[i] = direction
            destinations[i] = neighbor(mouse.cell, direction.dx, direction.dy)
        }

        for (i in activeMice.indices) {
            val mouse = activeMice[i]
            val previousOwner = removeCell(mouse.cell)
            if (previousOwner == null) {
                grid.set(mouse.cell, mouse.id)
                mouse.attributed++
                mouse.right++
            } else {
                mouse.left++
            }
            visit(mouse.cell)
            mouse.cell = destinations[i]
            mouse.direction = checkNotNull(directions[i])
            visit(mouse.cell)
        }
        iterations++
        moves += activeMice.size
        recordHistory()
    }

    fun toggleCell(cell: Long, memoryBudget: Long = Long.MAX_VALUE) {
        if (grid[cell] == null) {
            checkBudget(memoryBudget)
            grid.set(cell, NO_AUTHOR)
            unattributed++
            if (iterations == 0L) initialCells.add(cell)
        } else {
            removeCell(cell)
            if (iterations == 0L) initialCells.remove(cell)
        }
        recordHistory()
    }

    fun addMouse(cell: Long, direction: Direction, memoryBudget: Long = Long.MAX_VALUE): Long {
        require(activeMice.size < MAX_MICE) { "La grille contient déjà 10 souris." }
        checkBudget(memoryBudget)
        if (nextId == Long.MAX_VALUE) throw LangtonCapacityException("Limite numérique des identifiants atteinte.")
        val color = MouseColor.entries.first { candidate -> activeMice.none { it.color == candidate } }
        val mouse = Mouse(nextId++, cell, direction, color)
        allMice[mouse.id] = mouse
        activeMice.add(mouse)
        updateInitialMice()
        return mouse.id
    }

    fun removeMouse(id: Long) {
        val mouse = activeMouse(id)
        require(activeMice.size > 1) { "Au moins une souris doit rester active." }
        mouse.active = false
        activeMice.remove(mouse)
        updateInitialMice()
    }

    fun placeMouse(id: Long, cell: Long) {
        activeMouse(id).cell = cell
        updateInitialMice()
    }

    fun orientMouse(id: Long, direction: Direction) {
        activeMouse(id).direction = direction
        updateInitialMice()
    }

    fun reset(): LangtonEngine = LangtonEngine(initialConfiguration)

    fun ownerAt(cell: Long): Long? = grid[cell]
    fun colorOf(owner: Long): MouseColor? = allMice[owner]?.color
    fun mousePositions(): List<MousePosition> =
        activeMice.map { MousePosition(it.id, it.cell, it.direction, it.color) }

    fun statistics(): LangtonStatistics = LangtonStatistics(
        iterations, moves, grid.size, visited.size, maxX.toLong() - minX + 1,
        maxY.toLong() - minY + 1, unattributed, allMice.values.map(Mouse::statistics),
    )

    fun chartHistory(): List<HistoryPoint> =
        history.points.filter { it.iteration < iterations } + HistoryPoint(iterations, grid.size, visited.size)

    fun progress(): LangtonProgress = LangtonProgress(
        iterations, moves, nextId, allMice.values.map(Mouse::statistics), history.interval, history.points.toList(),
    )

    fun forEachCell(visit: (cell: Long, owner: Long) -> Unit) = grid.forEach(visit)
    fun forEachVisibleCell(bounds: CellBounds, visit: (cell: Long, owner: Long) -> Unit) = grid.visible(bounds, visit)
    fun forEachVisited(visit: (Long) -> Unit) = visited.forEach(visit)

    private fun activeMouse(id: Long): Mouse = requireNotNull(allMice[id]?.takeIf { it.active }) {
        "Cette souris n’est plus active."
    }

    private fun updateInitialMice() {
        if (iterations == 0L) initialMice = activeMice.map { MouseStart(it.cell, it.direction, it.color) }
    }

    private fun checkBudget(memoryBudget: Long) {
        // Reserve headroom for one iteration, table expansion and a manual edit.
        if (memoryBudget < 8_192 || estimatedBytes > memoryBudget - 8_192) {
            throw LangtonCapacityException("Budget mémoire atteint. Simulation en pause.")
        }
    }

    private fun removeCell(cell: Long): Long? {
        val owner = grid.remove(cell) ?: return null
        if (owner == NO_AUTHOR) unattributed-- else allMice.getValue(owner).attributed--
        return owner
    }

    private fun visit(cell: Long) {
        if (!visited.add(cell)) return
        val x = x(cell)
        val y = y(cell)
        minX = minOf(minX, x)
        maxX = maxOf(maxX, x)
        minY = minOf(minY, y)
        maxY = maxOf(maxY, y)
    }

    private fun recordHistory() = history.record(iterations, grid.size, visited.size)

    private class Mouse(val id: Long, var cell: Long, var direction: Direction, val color: MouseColor) {
        var active = true
        var left = 0L
        var right = 0L
        var attributed = 0
        fun statistics() = MouseStatistics(id, cell, direction, color, active, left, right, attributed)
    }

    companion object {
        fun restore(
            configuration: LangtonConfiguration,
            progress: LangtonProgress,
            cells: Sequence<Pair<Long, Long>>,
            visited: Sequence<Long>,
            memoryBudget: Long = Long.MAX_VALUE,
        ): LangtonEngine {
            require(progress.iterations in 0..progress.moves)
            val engine = LangtonEngine(configuration, initialize = false)
            engine.checkBudget(memoryBudget)
            var remainingMoves = progress.moves
            var previousId = 0L
            for (saved in progress.mice) {
                engine.checkBudget(memoryBudget)
                require(saved.id > previousId && saved.id < progress.nextId && saved.attributed >= 0)
                require(saved.leftTurns in 0..remainingMoves && saved.rightTurns in 0..remainingMoves - saved.leftTurns)
                remainingMoves -= saved.moves
                previousId = saved.id
                val mouse = Mouse(saved.id, saved.cell, saved.direction, saved.color)
                mouse.active = saved.active
                mouse.left = saved.leftTurns
                mouse.right = saved.rightTurns
                engine.allMice[mouse.id] = mouse
                if (mouse.active) engine.activeMice.add(mouse)
            }
            require(remainingMoves == 0L)
            require(engine.activeMice.size in 1..MAX_MICE)
            require(engine.activeMice.map { it.color }.distinct().size == engine.activeMice.size)
            for ((cell, owner) in cells) {
                engine.checkBudget(memoryBudget)
                require(engine.grid[cell] == null)
                if (owner == NO_AUTHOR) engine.unattributed++ else engine.allMice.getValue(owner).attributed++
                engine.grid.set(cell, owner)
            }
            for (saved in progress.mice) require(engine.allMice.getValue(saved.id).attributed == saved.attributed)
            for (cell in visited) {
                engine.checkBudget(memoryBudget)
                val count = engine.visited.size
                engine.visit(cell)
                require(engine.visited.size > count)
            }
            require(engine.visited.isNotEmpty())
            require(progress.history.all { it.iteration <= progress.iterations && it.visited <= engine.visited.size })
            engine.history.restore(progress.historyInterval, progress.history)
            engine.iterations = progress.iterations
            engine.moves = progress.moves
            engine.nextId = progress.nextId
            return engine
        }
    }
}
