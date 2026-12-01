package com.studiostefan.mathslabstudio.life.engine

data class SimulationLimits(
    val maxPopulation: Int = DEFAULT_MAX_POPULATION,
    val memoryBudgetBytes: Long = DEFAULT_MEMORY_BUDGET_BYTES,
) {
    init {
        require(maxPopulation in MIN_POPULATION_LIMIT..MAX_POPULATION_LIMIT)
        require(memoryBudgetBytes >= MIN_MEMORY_BUDGET_BYTES)
    }

    companion object {
        const val MIN_POPULATION_LIMIT = 10_000
        const val DEFAULT_MAX_POPULATION = 100_000
        const val MAX_POPULATION_LIMIT = 1_000_000
        const val WARNING_PERCENT = 80
        const val DEFAULT_MEMORY_BUDGET_BYTES = 256L * 1024L * 1024L
        const val MIN_MEMORY_BUDGET_BYTES = 16L * 1024L * 1024L

        /** Conservative estimate for two cell buffers, neighbor counts, and published snapshots. */
        fun estimatedBytes(maxPopulation: Int): Long =
            maxPopulation.toLong() * 8L * 22L + maxPopulation.toLong() * 60L
    }
}

class PopulationLimitExceededException(val limit: Int) :
    IllegalStateException("La génération dépasserait la limite de $limit cellules")

class MemoryBudgetExceededException(val budgetBytes: Long) :
    IllegalStateException("La génération dépasserait le budget mémoire de $budgetBytes octets")
