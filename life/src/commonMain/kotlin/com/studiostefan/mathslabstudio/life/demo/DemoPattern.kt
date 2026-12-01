package com.studiostefan.mathslabstudio.life.demo

import com.studiostefan.mathslabstudio.life.engine.LongHashSet
import com.studiostefan.mathslabstudio.life.model.CellCoordinates
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells

enum class DemoPattern(val label: String, val benchmarkPopulation: Int = 0, val dispersed: Boolean = false) {
    Block("Bloc stable"),
    Blinker("Clignotant"),
    Toad("Crapaud"),
    Glider("Planeur"),
    RPentomino("R-pentomino"),
    Benchmark1000Compact("Test compact · 1 000", 1_000),
    Benchmark1000Dispersed("Test dispersé · 1 000", 1_000, true),
    Benchmark10000Compact("Test compact · 10 000", 10_000),
    Benchmark10000Dispersed("Test dispersé · 10 000", 10_000, true),
    Benchmark100000Compact("Test compact · 100 000", 100_000),
    Benchmark100000Dispersed("Test dispersé · 100 000", 100_000, true),
    Benchmark500000Compact("Test compact · 500 000", 500_000),
    Benchmark500000Dispersed("Test dispersé · 500 000", 500_000, true),
    Benchmark1000000Compact("Test compact · 1 000 000", 1_000_000),
    Benchmark1000000Dispersed("Test dispersé · 1 000 000", 1_000_000, true),
}

/** Provisional LG01.1 test fixtures. Replace with the LG01.2 pattern/favorites flow later. */
object DemoCatalog {
    val default = DemoPattern.Glider
    const val BENCHMARK_SEED_VERSION = 1

    fun create(pattern: DemoPattern): LiveCells = when (pattern) {
        DemoPattern.Block -> LiveCells.of(listOf(CellCoordinate(0, 0), CellCoordinate(1, 0), CellCoordinate(0, 1), CellCoordinate(1, 1)))
        DemoPattern.Blinker -> LiveCells.of(listOf(CellCoordinate(-1, 0), CellCoordinate(0, 0), CellCoordinate(1, 0)))
        DemoPattern.Toad -> LiveCells.of(listOf(
            CellCoordinate(1, 0), CellCoordinate(2, 0), CellCoordinate(3, 0),
            CellCoordinate(0, 1), CellCoordinate(1, 1), CellCoordinate(2, 1),
        ))
        DemoPattern.Glider -> LiveCells.of(listOf(
            CellCoordinate(1, 0), CellCoordinate(2, 1), CellCoordinate(0, 2),
            CellCoordinate(1, 2), CellCoordinate(2, 2),
        ))
        DemoPattern.RPentomino -> LiveCells.of(listOf(
            CellCoordinate(0, 0), CellCoordinate(1, 0), CellCoordinate(-1, 1),
            CellCoordinate(0, 1), CellCoordinate(0, 2),
        ))
        else -> createBenchmark(pattern)
    }

    private fun createBenchmark(pattern: DemoPattern): LiveCells {
        val count = pattern.benchmarkPopulation
        require(count > 0)
        val cells = LongHashSet(expectedSize = count, maximumSize = count)
        val random = SplitMix64(0x4d4c_3030_0001_0000L xor count.toLong() xor if (pattern.dispersed) 0x5a5aL else 0L)
        if (pattern.dispersed) {
            while (cells.size < count) {
                val x = random.nextSignedInt(200_000_001) - 100_000_000
                val y = random.nextSignedInt(200_000_001) - 100_000_000
                cells.add(CellCoordinates.pack(x, y))
            }
        } else {
            val side = (kotlin.math.sqrt(count.toDouble()) * 1.5).toInt().coerceAtLeast(1)
            while (cells.size < count) {
                val x = random.nextSignedInt(side)
                val y = random.nextSignedInt(side)
                cells.add(CellCoordinates.pack(x, y))
            }
        }
        return LiveCells.fromUniquePacked(cells.toLongArray())
    }
}

/** SplitMix64 with fixed mixing constants for reproducible benchmark fixtures. */
private class SplitMix64(seed: Long) {
    private var state = seed

    fun nextSignedInt(bound: Int): Int {
        require(bound > 0)
        val bits = nextLong().ushr(1)
        return (bits % bound.toLong()).toInt()
    }

    private fun nextLong(): Long {
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
}
