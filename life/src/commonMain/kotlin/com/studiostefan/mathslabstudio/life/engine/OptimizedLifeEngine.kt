package com.studiostefan.mathslabstudio.life.engine

import com.studiostefan.mathslabstudio.life.model.CellCoordinates
import com.studiostefan.mathslabstudio.life.model.LifeRule
import com.studiostefan.mathslabstudio.life.model.LiveCells

/** Neighbor-count engine with two reusable primitive cell buffers and a primitive counter table. */
class OptimizedLifeEngine(initial: LiveCells = LiveCells.Empty) : LifeEngine {
    private var current = LongHashSet(initial.size)
    private var next = LongHashSet()
    private var neighborCounts = LongIntHashMap()

    init { reset(initial) }

    override fun reset(initial: LiveCells) {
        current.clear()
        initial.forEachPacked(current::add)
        next.clear()
        neighborCounts.clear()
    }

    override fun nextGeneration(rule: LifeRule, limits: SimulationLimits): LiveCells {
        ensureBudget(limits)
        next.clear()
        neighborCounts.clear()
        current.forEach { cell ->
            for (dx in -1..1) for (dy in -1..1) {
                if (dx == 0 && dy == 0) continue
                neighborCounts.increment(CellCoordinates.neighbor(cell, dx, dy))
            }
        }

        current.forEach { cell ->
            val count = neighborCounts.getOrZero(cell)
            if (rule.isSurvival(count)) addWithinLimit(next, cell, limits.maxPopulation)
        }
        neighborCounts.forEach { cell, count ->
            if (!current.contains(cell) && rule.isBirth(count)) addWithinLimit(next, cell, limits.maxPopulation)
        }

        val result = LiveCells.fromUniquePacked(next.toLongArray())
        val previousBuffer = current
        current = next
        next = previousBuffer
        return result
    }
}
