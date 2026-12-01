package com.studiostefan.mathslabstudio.ui

import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** UI-facing MVVM boundary; the simulation state remains owned by the controller. */
class LifeViewModel(
    private val controller: SimulationController,
    private val scope: CoroutineScope,
) {
    val simulation = controller.state
    private val mutableCamera = MutableStateFlow(Camera())
    val camera: StateFlow<Camera> = mutableCamera.asStateFlow()

    fun togglePlayback() = scope.launch { if (simulation.value.isRunning) controller.pause() else controller.play() }
    fun step() = scope.launch { controller.step() }
    fun reset() = scope.launch { controller.reset() }
    fun setSpeed(speed: Int) = scope.launch { controller.setSpeed(speed) }
    fun setLimit(limit: Int) = scope.launch { controller.setLimit(limit) }
    fun load(pattern: DemoPattern) = scope.launch {
        if (pattern.benchmarkPopulation > simulation.value.limit) controller.setLimit(pattern.benchmarkPopulation)
        controller.load(pattern)
        mutableCamera.value = Camera()
    }
    fun panZoom(panX: Double, panY: Double, zoom: Double, anchor: ScreenPoint, viewport: Viewport) {
        mutableCamera.value = mutableCamera.value.panPixels(panX, panY).zoomAt(zoom, anchor, viewport)
    }
    fun zoomBy(factor: Double, anchor: ScreenPoint, viewport: Viewport) {
        mutableCamera.value = mutableCamera.value.zoomAt(factor, anchor, viewport)
    }
    fun centerOnOrigin() { mutableCamera.value = mutableCamera.value.centerOnOrigin() }
    fun restoreInitialView() { mutableCamera.value = Camera() }
    fun fitPopulation(viewport: Viewport) {
        mutableCamera.value.fit(simulation.value.cells, viewport)?.let { mutableCamera.value = it }
    }
    fun close() = controller.close()
}
