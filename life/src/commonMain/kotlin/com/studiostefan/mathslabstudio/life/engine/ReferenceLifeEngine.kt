package com.studiostefan.mathslabstudio.life.engine

import com.studiostefan.mathslabstudio.life.model.CellCoordinates
import com.studiostefan.mathslabstudio.life.model.LifeRule
import com.studiostefan.mathslabstudio.life.model.LiveCells

/** Straightforward boxed-map implementation used as the correctness oracle in tests. */
class ReferenceLifeEngine(initial: LiveCells = LiveCells.Empty) : LifeEngine {
    private var current = initial

    override fun reset(initial: LiveCells) {
        current = initial
    }

    override fun nextGeneration(rule: LifeRule, limits: SimulationLimits): LiveCells {
        ensureBudget(limits)
        val neighborCounts = HashMap<Long, Int>(current.size * 8)
        current.forEachPacked { cell ->
            for (dx in -1..1) for (dy in -1..1) {
                if (dx == 0 && dy == 0) continue
                val neighbor = CellCoordinates.neighbor(cell, dx, dy)
                neighborCounts[neighbor] = (neighborCounts[neighbor] ?: 0) + 1
            }
        }

        val next = LongHashSet(maximumSize = limits.maxPopulation)
        current.forEachPacked { cell ->
            val count = neighborCounts[cell] ?: 0
            if (rule.isSurvival(count)) addWithinLimit(next, cell, limits.maxPopulation)
        }
        neighborCounts.forEach { (cell, count) ->
            if (!current.containsPacked(cell) && rule.isBirth(count)) addWithinLimit(next, cell, limits.maxPopulation)
        }

        val result = LiveCells.fromUniquePacked(next.toLongArray())
        current = result
        return result
    }
}

internal fun ensureBudget(limits: SimulationLimits) {
    val required = SimulationLimits.estimatedBytes(limits.maxPopulation)
    if (required > limits.memoryBudgetBytes) throw MemoryBudgetExceededException(limits.memoryBudgetBytes)
}

internal fun addWithinLimit(destination: LongHashSet, cell: Long, limit: Int) {
    if (destination.contains(cell)) return
    if (destination.size >= limit) throw PopulationLimitExceededException(limit)
    destination.add(cell)
}
