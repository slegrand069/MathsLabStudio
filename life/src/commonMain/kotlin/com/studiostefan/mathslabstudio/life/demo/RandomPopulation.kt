package com.studiostefan.mathslabstudio.life.demo

import com.studiostefan.mathslabstudio.life.engine.SimulationLimits
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlin.random.Random

data class RandomPopulationParameters(
    val width: Int,
    val height: Int,
    val densityPercent: Double,
    val seed: Long,
    val algorithmVersion: Int = PopulationSplitMix64V1.VERSION,
)

/** SplitMix64 PRNG, algorithm version 1. */
class PopulationSplitMix64V1(seed: Long) {
    private var state = seed
    fun nextLong(): Long {
        state += -7046029254386353131L
        var z = state
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }
    fun nextDouble(): Double = (nextLong().ushr(11).toDouble()) * 1.1102230246251565E-16
    companion object { const val VERSION = 1 }
}

object RandomPopulationGenerator {
    const val MAX_AREA = 50_000_000L

    fun generate(parameters: RandomPopulationParameters, limit: Int = SimulationLimits.DEFAULT_MAX_POPULATION): LiveCells {
        require(parameters.algorithmVersion == PopulationSplitMix64V1.VERSION) { "Version SplitMix64 non prise en charge" }
        require(parameters.width in 1..Int.MAX_VALUE && parameters.height in 1..Int.MAX_VALUE)
        require(parameters.densityPercent.isFinite() && parameters.densityPercent in 0.0..100.0)
        val area = parameters.width.toLong() * parameters.height.toLong()
        require(area <= MAX_AREA) { "Zone trop grande pour le budget mémoire de génération" }
        require(limit in SimulationLimits.MIN_POPULATION_LIMIT..SimulationLimits.MAX_POPULATION_LIMIT)
        val expected = area.toDouble() * parameters.densityPercent / 100.0
        require(expected <= limit.toDouble()) { "La population attendue dépasse la limite sélectionnée" }
        val random = PopulationSplitMix64V1(parameters.seed)
        val left = -(parameters.width.toLong() / 2L)
        val top = -(parameters.height.toLong() / 2L)
        val cells = ArrayList<CellCoordinate>(expected.toInt().coerceAtMost(limit))
        for (row in 0 until parameters.height) for (column in 0 until parameters.width) {
            if (random.nextDouble() * 100.0 < parameters.densityPercent) {
                require(cells.size < limit) { "La population générée dépasse la limite sélectionnée" }
                cells += CellCoordinate((left + column).toInt(), (top + row).toInt())
            }
        }
        return LiveCells.of(cells)
    }
}
