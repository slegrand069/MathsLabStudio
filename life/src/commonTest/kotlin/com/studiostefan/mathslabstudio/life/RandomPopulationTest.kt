package com.studiostefan.mathslabstudio.life

import com.studiostefan.mathslabstudio.life.demo.RandomPopulationGenerator
import com.studiostefan.mathslabstudio.life.demo.RandomPopulationParameters
import com.studiostefan.mathslabstudio.life.demo.PopulationSplitMix64V1
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class RandomPopulationTest {
    @Test fun splitMix64VersionOneHasStableKnownSequence() {
        val random = PopulationSplitMix64V1(0)
        assertEquals(-2152535657050944081L, random.nextLong())
        assertEquals(0x6E789E6AA1B965F4L, random.nextLong())
    }

    @Test fun sameSeedAndParametersProduceExactSamePopulation() {
        val parameters = RandomPopulationParameters(80, 60, 17.5, 0x1234ABCDL)
        assertEquals(RandomPopulationGenerator.generate(parameters), RandomPopulationGenerator.generate(parameters))
        assertNotEquals(RandomPopulationGenerator.generate(parameters), RandomPopulationGenerator.generate(parameters.copy(seed = parameters.seed + 1)))
    }

    @Test fun fullDensityAndInvalidBudgetAreHandledWithoutTruncation() {
        assertEquals(6, RandomPopulationGenerator.generate(RandomPopulationParameters(3, 2, 100.0, 1)).size)
        assertFailsWith<IllegalArgumentException> { RandomPopulationGenerator.generate(RandomPopulationParameters(150, 100, 100.0, 1), limit = 10_000) }
        assertFailsWith<IllegalArgumentException> { RandomPopulationGenerator.generate(RandomPopulationParameters(10_000, 10_000, 1.0, 1)) }
    }
}
