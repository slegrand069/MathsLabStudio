package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.camera.Camera

enum class GridMode(val label: String) {
    AUTO("Automatique"), VISIBLE("Toujours visible"), HIDDEN("Toujours masqué"),
}

enum class DisplayMode(val label: String) {
    MONOCHROME("Monochrome"), COLOR("Couleur"),
}

const val MAX_SPEED = 240

data class LangtonSettings(
    val camera: Camera = Camera(centerX = 0.5, centerY = 0.5, pixelsPerCell = 20.0),
    val display: DisplayMode = DisplayMode.MONOCHROME,
    val grid: GridMode = GridMode.AUTO,
    val speed: Int = 15,
    val turbo: Boolean = false,
) {
    init { require(speed in 1..MAX_SPEED) }
}

data class LangtonSession(val engine: LangtonEngine, val settings: LangtonSettings)

interface LangtonStore {
    suspend fun readSession(memoryBudget: Long): LangtonSession?
    suspend fun writeSession(session: LangtonSession)
    suspend fun readLibrary(): LangtonLibrary
    suspend fun writeLibrary(library: LangtonLibrary)
}
