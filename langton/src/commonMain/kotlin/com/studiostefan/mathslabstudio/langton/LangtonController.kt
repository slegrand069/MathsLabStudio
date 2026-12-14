package com.studiostefan.mathslabstudio.langton

import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.selects.onTimeout
import kotlinx.coroutines.selects.select
import kotlin.math.floor
import kotlin.random.Random
import kotlin.time.TimeSource

data class LangtonControls(
    val ready: Boolean = false,
    val running: Boolean = false,
    val settings: LangtonSettings = LangtonSettings(),
    val message: String? = null,
    val library: List<LibraryItem> = emptyList(),
    val initialName: String = LangtonPresets.classic.name,
)

data class LibraryItem(val name: String, val description: String, val favorite: Boolean)
data class StatsReading(val values: LangtonStatistics, val rate: Double)

class LangtonFrame(
    val camera: Camera,
    val cells: LongArray = LongArray(0),
    val colors: ByteArray = ByteArray(0),
    val size: Int = 0,
    val mice: List<MousePosition> = emptyList(),
)

/** Commands, stepping and checkpoint streaming are serialized. Published frames own their arrays. */
class LangtonController(
    private val store: LangtonStore,
    private val memoryBudget: Long,
    private val memoryPressure: () -> Boolean = { false },
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val commands = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val clock = TimeSource.Monotonic.markNow()
    private var engine = LangtonEngine()
    private var settings = LangtonSettings()
    private var library = LangtonLibrary()
    private var libraryLoaded = false
    private var visible = false
    private var frameDirty = false
    private var viewport = Viewport(0.0, 0.0)
    private var running = false
    private var dirty = false
    private var saveAt = Long.MAX_VALUE
    private var nextIteration = 0L
    private var lastFrame = 0L
    private var lastStats = 0L
    private var lastChart = 0L
    private var rateTime = 0L
    private var rateIteration = 0L
    private var pressureAt = 0L
    private var message: String? = null

    private val mutableControls = MutableStateFlow(LangtonControls())
    private val mutableFrame = MutableStateFlow(LangtonFrame(settings.camera))
    private val mutableStats = MutableStateFlow(StatsReading(engine.statistics(), 0.0))
    private val mutableHistory = MutableStateFlow(engine.chartHistory())
    val controls = mutableControls.asStateFlow()
    val frame = mutableFrame.asStateFlow()
    val stats = mutableStats.asStateFlow()
    val history = mutableHistory.asStateFlow()

    init {
        scope.launch {
            guarded {
                store.readSession(memoryBudget)?.let {
                    engine = it.engine
                    settings = it.settings
                }
            }
            guarded {
                library = store.readLibrary()
                libraryLoaded = true
            }
            publish()
            while (true) {
                val command = commands.tryReceive().getOrNull()
                val nextFrame = if (frameDirty) lastFrame + FRAME_PERIOD else Long.MAX_VALUE
                when {
                    command != null -> guarded { command() }
                    now() >= saveAt -> checkpoint()
                    now() >= nextFrame -> render()
                    running -> runSlice()
                    minOf(saveAt, nextFrame) == Long.MAX_VALUE -> guarded { commands.receive().invoke() }
                    else -> waitForCommand(minOf(saveAt, nextFrame))
                }
            }
        }
    }

    fun enter() = post {
        visible = true
        render()
    }

    fun leave() = post {
        visible = false
        frameDirty = false
        viewport = Viewport(0.0, 0.0)
        pauseAndSave()
        mutableFrame.value = LangtonFrame(settings.camera)
    }

    fun viewport(width: Int, height: Int) = post {
        viewport = Viewport(width.toDouble(), height.toDouble())
        render()
    }

    fun transform(panX: Double, panY: Double, zoom: Double, anchorX: Double, anchorY: Double) = post {
        if (viewport.width <= 0 || viewport.height <= 0) return@post
        val camera = settings.camera.zoomAt(zoom, ScreenPoint(anchorX, anchorY), viewport).panPixels(panX, panY)
        changeSettings(settings.copy(camera = camera), redraw = true)
    }

    fun zoom(factor: Double) = post {
        val camera = settings.camera.zoomAt(factor, ScreenPoint(viewport.width / 2, viewport.height / 2), viewport)
        changeSettings(settings.copy(camera = camera), redraw = true)
    }

    fun centerOnOrigin() = post {
        changeSettings(settings.copy(camera = settings.camera.centerOnOrigin()), redraw = true)
    }

    fun toggleAt(screenX: Double, screenY: Double) = tap(screenX, screenY) {
        engine.toggleCell(it, memoryBudget)
    }

    fun placeAt(id: Long, screenX: Double, screenY: Double) = tap(screenX, screenY) { engine.placeMouse(id, it) }

    fun addAt(screenX: Double, screenY: Double) = tap(screenX, screenY) {
        engine.addMouse(it, Direction.N, memoryBudget)
    }

    fun placeRandom(id: Long? = null) = edit {
        val x = randomNear(settings.camera.centerX)
        val y = randomNear(settings.camera.centerY)
        if (id == null) engine.addMouse(pack(x, y), Direction.N, memoryBudget) else engine.placeMouse(id, pack(x, y))
    }

    fun orient(id: Long, direction: Direction) = edit { engine.orientMouse(id, direction) }
    fun remove(id: Long) = edit { engine.removeMouse(id) }

    fun load(configuration: LangtonConfiguration) = edit { replace(configuration) }

    fun loadRandom(width: Int, height: Int, density: Int, seed: Long?, mice: Int) = edit {
        replace(LangtonPresets.random(width, height, density, seed ?: Random.nextLong(), mice))
    }

    fun reset(total: Boolean) = edit {
        replace(if (total) LangtonPresets.classic else engine.initialConfiguration)
    }

    fun loadPersonal(name: String) = edit { replace(library.find(name).configuration) }

    fun play() = post {
        if (!visible || running) return@post
        running = true
        message = null
        nextIteration = now()
        rateTime = nextIteration
        rateIteration = engine.iterations
        pressureAt = nextIteration
        publish()
    }

    fun pause() = post { pauseAndSave() }

    fun step() = edit {
        checkMemory()
        engine.step(memoryBudget)
    }

    fun speed(value: Int) = post {
        changeSettings(settings.copy(speed = value))
        nextIteration = now()
    }

    fun turbo(enabled: Boolean) = post {
        changeSettings(settings.copy(turbo = enabled))
        nextIteration = now()
    }

    fun display(mode: DisplayMode) = post { changeSettings(settings.copy(display = mode)) }
    fun grid(mode: GridMode) = post { changeSettings(settings.copy(grid = mode)) }
    fun dismissMessage() = post { message = null; publishControls() }

    fun saveInitial(name: String, description: String) = libraryChange {
        requirePaused()
        it.add(engine.initialConfiguration.copy(name = name.trim(), description = description.trim()))
    }

    fun rename(name: String, newName: String) = libraryChange { it.rename(name, newName) }
    fun duplicate(name: String) = libraryChange { it.duplicate(name) }
    fun toggleFavorite(name: String) = libraryChange { it.toggleFavorite(name) }
    fun delete(name: String) = libraryChange { it.delete(name) }

    fun importConfigurations(read: suspend () -> String) = libraryChange("Configurations importées.") {
        it.import(read())
    }

    fun exportConfigurations(write: suspend (String) -> Unit) = post {
        require(libraryLoaded) { "Bibliothèque indisponible." }
        write(library.export())
        message = "Configurations exportées."
        publishControls()
    }

    fun close() { scope.cancel() }

    private fun libraryChange(success: String? = null, transform: suspend (LangtonLibrary) -> LangtonLibrary) = post {
        require(libraryLoaded) { "Bibliothèque indisponible." }
        val updated = transform(library)
        store.writeLibrary(updated)
        library = updated
        message = success
        publishControls()
    }

    private fun replace(configuration: LangtonConfiguration) {
        require(configuration.cells.size * 384L < memoryBudget) { "Configuration trop volumineuse pour la mémoire disponible." }
        engine = LangtonEngine(configuration)
    }

    private fun randomNear(center: Double): Int {
        val anchor = floor(center).coerceIn(Int.MIN_VALUE.toDouble() + 10, Int.MAX_VALUE.toDouble() - 10).toInt()
        return anchor + Random.nextInt(-10, 11)
    }

    private fun tap(screenX: Double, screenY: Double, apply: (Long) -> Unit) = edit {
        require(settings.camera.pixelsPerCell >= EDIT_ZOOM) { "Zoomez pour sélectionner une case." }
        val point = settings.camera.screenToWorld(ScreenPoint(screenX, screenY), viewport)
        val x = floor(point.x)
        val y = floor(point.y)
        require(x in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble() &&
            y in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) { "Case hors des coordonnées représentables." }
        apply(pack(x.toInt(), y.toInt()))
    }

    private fun edit(apply: suspend () -> Unit) = post {
        requirePaused()
        message = null
        apply()
        markDirty()
        publish()
    }

    private fun requirePaused() {
        check(!running) { "Mettez la simulation en pause pour effectuer cette action." }
    }

    private fun changeSettings(value: LangtonSettings, redraw: Boolean = false) {
        if (settings == value) return
        settings = value
        markDirty()
        publishControls()
        if (redraw) frameDirty = true
    }

    private fun post(action: suspend () -> Unit) { commands.trySend(action) }

    private suspend fun guarded(action: suspend () -> Unit) {
        try {
            action()
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            message = failure.message ?: "L’opération a échoué."
            publishControls()
        }
    }

    private suspend fun runSlice() {
        try {
            val start = now()
            if (start >= pressureAt) {
                checkMemory()
                pressureAt = start + STATS_PERIOD
            }
            if (settings.turbo) {
                var movesInSlice = 0
                do {
                    advance()
                    movesInSlice++
                } while (movesInSlice % 16 != 0 || now() - start < SLICE_PERIOD)
            } else if (start >= nextIteration) {
                advance()
                nextIteration = maxOf(nextIteration + 1_000_000_000L / settings.speed, start)
            } else {
                val nextFrame = if (frameDirty) lastFrame + FRAME_PERIOD else Long.MAX_VALUE
                waitForCommand(minOf(nextIteration, saveAt, lastStats + STATS_PERIOD, lastChart + CHART_PERIOD, nextFrame))
            }
            val now = now()
            if (now - lastFrame >= FRAME_PERIOD) render()
            if (now - lastStats >= STATS_PERIOD) updateStats(now)
            if (now - lastChart >= CHART_PERIOD) updateChart(now)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            message = failure.message ?: "Simulation interrompue."
            pauseAndSave()
        }
    }

    private fun checkMemory() {
        if (memoryPressure()) throw LangtonCapacityException("Mémoire disponible faible. Simulation en pause.")
    }

    private fun advance() {
        engine.step(memoryBudget)
        markDirty()
    }

    private fun markDirty() {
        if (!dirty) {
            dirty = true
            saveAt = now() + if (running) CHECKPOINT_PERIOD else IDLE_SAVE_DELAY
        }
    }

    private suspend fun pauseAndSave() {
        running = false
        publish()
        if (dirty) checkpoint()
    }

    private suspend fun checkpoint() {
        try {
            store.writeSession(LangtonSession(engine, settings))
            dirty = false
            saveAt = Long.MAX_VALUE
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            saveAt = now() + CHECKPOINT_PERIOD
            val error = "Sauvegarde de session impossible. ${failure.message.orEmpty()}"
            message = listOfNotNull(message?.takeUnless { it.contains(error) }, error).joinToString(" ")
            publishControls()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun waitForCommand(until: Long) {
        select<(suspend () -> Unit)?> {
            commands.onReceive { it }
            onTimeout(((until - now()) / 1_000_000L).coerceAtLeast(1L)) { null }
        }?.let { guarded(it) }
    }

    private fun render() {
        frameDirty = false
        lastFrame = now()
        if (!visible || viewport.width <= 0 || viewport.height <= 0) return
        var cells = LongArray(minOf(engine.activeCellCount, 128))
        var colors = ByteArray(cells.size)
        var size = 0
        engine.forEachVisibleCell(settings.camera.visibleCellBounds(viewport)) { cell, owner ->
            if (size == cells.size) {
                cells = cells.copyOf(cells.size * 2)
                colors = colors.copyOf(cells.size)
            }
            cells[size] = cell
            colors[size] = (engine.colorOf(owner)?.ordinal ?: -1).toByte()
            size++
        }
        mutableFrame.value = LangtonFrame(settings.camera, cells, colors, size, engine.mousePositions())
    }

    private fun updateStats(time: Long) {
        val rate = if (running && time > rateTime) {
            (engine.iterations - rateIteration) * 1_000_000_000.0 / (time - rateTime)
        } else 0.0
        mutableStats.value = StatsReading(engine.statistics(), rate)
        lastStats = time
        rateTime = time
        rateIteration = engine.iterations
    }

    private fun updateChart(time: Long) {
        mutableHistory.value = engine.chartHistory()
        lastChart = time
    }

    private fun publish() {
        render()
        val time = now()
        updateStats(time)
        updateChart(time)
        publishControls()
    }

    private fun publishControls() {
        val items = if (publishedLibrary === library) mutableControls.value.library else {
            publishedLibrary = library
            library.entries.map { LibraryItem(it.configuration.name, it.configuration.description, it.favorite) }
                .sortedWith(compareByDescending<LibraryItem> { it.favorite }.thenBy { it.name.lowercase() })
        }
        mutableControls.value = LangtonControls(true, running, settings, message, items, engine.initialName)
    }

    private var publishedLibrary: LangtonLibrary? = null
    private fun now(): Long = clock.elapsedNow().inWholeNanoseconds

    companion object {
        const val EDIT_ZOOM = 8.0
        private const val SLICE_PERIOD = 5_000_000L
        private const val FRAME_PERIOD = 40_000_000L
        private const val STATS_PERIOD = 200_000_000L
        private const val CHART_PERIOD = 500_000_000L
        private const val CHECKPOINT_PERIOD = 15_000_000_000L
        private const val IDLE_SAVE_DELAY = 600_000_000L
    }
}
