package com.studiostefan.mathslabstudio.life.engine

import com.studiostefan.mathslabstudio.life.model.LifeRule
import com.studiostefan.mathslabstudio.life.model.LiveCells

/** Implementations publish only complete generations and leave the current generation intact on failure. */
interface LifeEngine {
    fun reset(initial: LiveCells)
    fun nextGeneration(rule: LifeRule, limits: SimulationLimits): LiveCells
}
