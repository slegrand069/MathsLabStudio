package com.studiostefan.mathslabstudio.ui

import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.RandomPopulationGenerator
import com.studiostefan.mathslabstudio.life.demo.RandomPopulationParameters
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.model.LiveCells
import com.studiostefan.mathslabstudio.core.favorites.FavoriteDraft
import com.studiostefan.mathslabstudio.core.favorites.FavoriteMetadata
import com.studiostefan.mathslabstudio.core.favorites.FavoriteRepository
import com.studiostefan.mathslabstudio.core.preferences.PreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** UI-facing MVVM boundary; the simulation state remains owned by the controller. */
class LifeViewModel(
    private val controller: SimulationController,
    private val scope: CoroutineScope,
    private val favoriteRepository: FavoriteRepository,
    private val preferencesRepository: PreferencesRepository<LifePreferences>,
) {
    init {
        scope.launch {
            controller.interventionEvents.collect { event ->
                if (event.generation == 0L) mutableInitialCamera.value = mutableCamera.value
            }
        }
    }
    val simulation = controller.state
    private val mutableCamera = MutableStateFlow(Camera())
    val camera: StateFlow<Camera> = mutableCamera.asStateFlow()
    private val mutableInitialCamera = MutableStateFlow(Camera())
    val initialCamera: StateFlow<Camera> = mutableInitialCamera.asStateFlow()
    val preferences = preferencesRepository.value
    private val mutableFavorites = MutableStateFlow<List<FavoriteMetadata>>(emptyList())
    val favorites: StateFlow<List<FavoriteMetadata>> = mutableFavorites.asStateFlow()

    fun togglePlayback() = scope.launch { if (simulation.value.isRunning) controller.pause() else controller.play() }
    fun step() = scope.launch { controller.step() }
    fun reset() = scope.launch { controller.reset() }
    fun setSpeed(speed: Int) = scope.launch { controller.setSpeed(speed) }
    fun setLimit(limit: Int) = scope.launch { controller.setLimit(limit) }
    fun load(pattern: DemoPattern) = scope.launch {
        if (pattern.benchmarkPopulation > simulation.value.limit) controller.setLimit(pattern.benchmarkPopulation)
        controller.load(pattern)
        mutableCamera.value = Camera()
        mutableInitialCamera.value = Camera()
    }

    fun initialize() = scope.launch {
        runCatching { preferencesRepository.load() }
        refreshFavorites()
    }

    suspend fun newExperience(cells: LiveCells, random: RandomPopulationParameters? = null, camera: Camera = Camera()) {
        controller.newExperience(cells, random)
        mutableCamera.value = camera
        mutableInitialCamera.value = camera
    }

    suspend fun generateRandom(width: Int, height: Int, density: Double, requestedSeed: Long?) {
        val parameters = RandomPopulationParameters(width, height, density, requestedSeed ?: kotlin.random.Random.Default.nextLong())
        val result = withContext(Dispatchers.Default) { RandomPopulationGenerator.generate(parameters, simulation.value.limit) }
        preferencesRepository.update(preferencesRepository.value.value.copy(randomWidth = width, randomHeight = height, randomDensityPercent = density))
        newExperience(result, parameters)
    }

    fun intervene(cells: LiveCells) = scope.launch { controller.intervene(cells) }
    fun clearCurrent() = scope.launch { controller.clearCurrent() }
    fun undo() = scope.launch { controller.undo() }

    suspend fun createFavorite(draft: FavoriteDraft): FavoriteMetadata {
        val metadata = favoriteRepository.create(draft, simulation.value.initial.copyPackedCells())
        refreshFavorites()
        return metadata
    }

    suspend fun loadFavorite(metadata: FavoriteMetadata) {
        val packed = favoriteRepository.population(metadata.id)
        val cells = LiveCells.fromPacked(packed)
        val random = metadata.randomWidth?.let { width ->
            val height = metadata.randomHeight
            val density = metadata.randomDensityPercent
            val seed = metadata.randomSeed
            val algorithm = metadata.randomAlgorithmVersion
            if (height != null && density != null && seed != null && algorithm != null) RandomPopulationParameters(width, height, density, seed, algorithm) else null
        }
        newExperience(cells, random, Camera(metadata.cameraCenterX, metadata.cameraCenterY, metadata.cameraPixelsPerCell))
    }

    suspend fun updateFavorite(metadata: FavoriteMetadata) {
        favoriteRepository.update(metadata)
        refreshFavorites()
    }

    suspend fun deleteFavorite(id: String) {
        favoriteRepository.delete(id)
        refreshFavorites()
    }

    suspend fun refreshFavorites() { mutableFavorites.value = favoriteRepository.list() }

    fun updatePreferences(update: (LifePreferences) -> LifePreferences) = scope.launch {
        preferencesRepository.update(update(preferencesRepository.value.value))
    }
    fun panZoom(panX: Double, panY: Double, zoom: Double, anchor: ScreenPoint, viewport: Viewport) {
        mutableCamera.value = mutableCamera.value.panPixels(panX, panY).zoomAt(zoom, anchor, viewport)
    }
    fun zoomBy(factor: Double, anchor: ScreenPoint, viewport: Viewport) {
        mutableCamera.value = mutableCamera.value.zoomAt(factor, anchor, viewport)
    }
    fun centerOnOrigin() { mutableCamera.value = mutableCamera.value.centerOnOrigin() }
    fun restoreInitialView() { mutableCamera.value = mutableInitialCamera.value }
    fun fitPopulation(viewport: Viewport) {
        mutableCamera.value.fit(simulation.value.cells, viewport)?.let { mutableCamera.value = it }
    }
    fun close() = controller.close()
}
