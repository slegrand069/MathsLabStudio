package com.studiostefan.mathslabstudio.life.model

/** Birth and survival masks use bit n for a neighbor count from zero through eight. */
data class LifeRule(val birthMask: Int, val survivalMask: Int) {
    init {
        require(birthMask in 0..0x1ff) { "Le masque de naissance doit tenir sur 9 bits" }
        require(survivalMask in 0..0x1ff) { "Le masque de survie doit tenir sur 9 bits" }
        require(birthMask and 1 == 0) { "B0 ne peut pas être représentée sur un univers creux infini" }
    }

    fun isBirth(neighbors: Int): Boolean = birthMask and (1 shl neighbors) != 0
    fun isSurvival(neighbors: Int): Boolean = survivalMask and (1 shl neighbors) != 0

    companion object {
        val Conway = LifeRule(birthMask = 1 shl 3, survivalMask = (1 shl 2) or (1 shl 3))
    }
}
