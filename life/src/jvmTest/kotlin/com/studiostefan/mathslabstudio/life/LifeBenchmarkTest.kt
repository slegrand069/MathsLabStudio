package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.engine.OptimizedLifeEngine
import com.studiostefan.mathslabstudio.life.engine.SimulationLimits
import com.studiostefan.mathslabstudio.life.model.LifeRule
import kotlin.test.Test

/** One-step exploratory JVM benchmarks; timings are diagnostic, not CI thresholds. */
class LifeBenchmarkTest {
    @Test fun benchmarkCompactAndDispersedScenarios() {
        val scenarios = listOf(
            DemoPattern.Benchmark1000Compact, DemoPattern.Benchmark1000Dispersed,
            DemoPattern.Benchmark10000Compact, DemoPattern.Benchmark10000Dispersed,
            DemoPattern.Benchmark100000Compact, DemoPattern.Benchmark100000Dispersed,
            DemoPattern.Benchmark500000Compact, DemoPattern.Benchmark500000Dispersed,
            DemoPattern.Benchmark1000000Compact, DemoPattern.Benchmark1000000Dispersed,
        )
        scenarios.forEach { pattern ->
            val initial = DemoCatalog.create(pattern)
            val engine = OptimizedLifeEngine(initial)
            val limits = SimulationLimits(maxPopulation = pattern.benchmarkPopulation.coerceAtLeast(10_000))
            val start = System.nanoTime()
            val next = engine.nextGeneration(LifeRule.Conway, limits)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            println("LG01_BENCH pattern=${pattern.name} population=${initial.size} next=${next.size} elapsedMs=${"%.3f".format(elapsedMs)}")
        }
    }
}
