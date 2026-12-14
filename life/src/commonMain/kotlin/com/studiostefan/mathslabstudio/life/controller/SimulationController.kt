package com.studiostefan.mathslabstudio.life.controller

import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.demo.RandomPopulationParameters
import com.studiostefan.mathslabstudio.life.engine.LifeEngine
import com.studiostefan.mathslabstudio.life.engine.OptimizedLifeEngine
import com.studiostefan.mathslabstudio.life.engine.SimulationLimits
import com.studiostefan.mathslabstudio.life.edit.UndoHistory
import com.studiostefan.mathslabstudio.life.edit.UniverseEditor
import com.studiostefan.mathslabstudio.life.model.LifeRule
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Immutable screen-facing state; only the controller actor can publish it. */
data class SimulationState(
    val initial: LiveCells,
    val cells: LiveCells = initial,
    val generation: Long = 0,
    val isRunning: Boolean = false,
    val speed: Int = 10,
    val limit: Int = SimulationLimits.DEFAULT_MAX_POPULATION,
    val warning: Boolean = false,
    val error: String? = null,
    val stoppedBy: StopReason? = null,
    val editedSinceInitial: Boolean = false,
    val interventionRevision: Long = 0,
    val randomPopulation: RandomPopulationParameters? = null,
    val undoCount: Int = 0,
)
enum class StopReason { Extinction, FixedPoint }
data class ManualIntervention(val generation: Long, val revision: Long)

/** Serial command actor; synchronous generation work executes on the injected worker dispatcher. */
class SimulationController(
    initial: LiveCells = DemoCatalog.create(DemoCatalog.default),
    private val engine: LifeEngine = OptimizedLifeEngine(initial),
    private val scope: CoroutineScope,
    private val worker: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
) {
    private sealed interface Command {
        data class Load(val cells: LiveCells) : Command
        data class NewExperience(val cells: LiveCells, val random: RandomPopulationParameters?) : Command
        data class Intervene(val cells: LiveCells) : Command
        data class InsertPattern(val pattern: LiveCells, val center: WorldPoint, val done: CompletableDeferred<Unit>) : Command
        data object ClearCurrent : Command
        data object Undo : Command
        data object Play : Command
        data object Pause : Command
        data object Step : Command
        data object Reset : Command
        data class Speed(val value: Int) : Command
        data class Limit(val value: Int) : Command
    }
    private val commands = Channel<Command>(Channel.UNLIMITED)
    private val undoHistory = UndoHistory()
    private val mutable = MutableStateFlow(SimulationState(initial))
    val state: StateFlow<SimulationState> = mutable.asStateFlow()
    private val interventionEventsFlow = MutableSharedFlow<ManualIntervention>(extraBufferCapacity = 16)
    val interventionEvents: SharedFlow<ManualIntervention> = interventionEventsFlow
    private val actor: Job

    init {
        require(initial.size <= mutable.value.limit)
        actor = scope.launch {
            var running = false
            for (command in commands) {
                when (command) {
                    Command.Play -> { if (!mutable.value.cells.isEmpty) { running = true; mutable.value = mutable.value.copy(isRunning = true, error = null) } }
                    Command.Pause -> { running = false; mutable.value = mutable.value.copy(isRunning = false) }
                    Command.Step -> if (!running) advance()
                    Command.Reset -> { running = false; undoHistory.clear(); engine.reset(mutable.value.initial); mutable.value = mutable.value.copy(cells = mutable.value.initial, generation = 0, isRunning = false, warning = false, error = null, stoppedBy = null, editedSinceInitial = false, interventionRevision = 0, undoCount = 0) }
                    is Command.Speed -> mutable.value = mutable.value.copy(speed = command.value)
                    is Command.Limit -> if (command.value >= mutable.value.cells.size) mutable.value = mutable.value.copy(limit = command.value, warning = mutable.value.cells.size * 100 >= command.value * SimulationLimits.WARNING_PERCENT, error = null) else mutable.value = mutable.value.copy(error = "La limite doit couvrir la population actuelle")
                    is Command.Load -> { running = false; undoHistory.clear(); engine.reset(command.cells); mutable.value = SimulationState(command.cells, limit = mutable.value.limit, speed = mutable.value.speed) }
                    is Command.NewExperience -> { running = false; undoHistory.clear(); engine.reset(command.cells); mutable.value = SimulationState(command.cells, limit = mutable.value.limit, speed = mutable.value.speed, randomPopulation = command.random) }
                    is Command.Intervene -> applyIntervention(command.cells, running)
                    is Command.InsertPattern -> insertPattern(command)
                    Command.ClearCurrent -> applyIntervention(LiveCells.Empty, running)
                    Command.Undo -> undo(running)
                }
                while (running) {
                    val stateNow = mutable.value
                    val commandDue = kotlinx.coroutines.withTimeoutOrNull((1000L / stateNow.speed).coerceAtLeast(1L)) { commands.receive() }
                    if (commandDue != null) {
                        when (commandDue) {
                            Command.Pause -> { running = false; mutable.value = mutable.value.copy(isRunning = false) }
                            Command.Play -> Unit
                            Command.Step -> Unit
                            Command.Reset -> { running = false; undoHistory.clear(); engine.reset(mutable.value.initial); mutable.value = mutable.value.copy(cells = mutable.value.initial, generation = 0, isRunning = false, warning = false, error = null, stoppedBy = null, editedSinceInitial = false, interventionRevision = 0, undoCount = 0) }
                            is Command.Speed -> mutable.value = mutable.value.copy(speed = commandDue.value)
                            is Command.Limit -> if (commandDue.value >= mutable.value.cells.size) mutable.value = mutable.value.copy(limit = commandDue.value, warning = mutable.value.cells.size * 100 >= commandDue.value * SimulationLimits.WARNING_PERCENT, error = null) else mutable.value = mutable.value.copy(error = "La limite doit couvrir la population actuelle")
                            is Command.Load -> { running = false; undoHistory.clear(); engine.reset(commandDue.cells); mutable.value = SimulationState(commandDue.cells, limit = mutable.value.limit, speed = mutable.value.speed) }
                            is Command.NewExperience -> { running = false; undoHistory.clear(); engine.reset(commandDue.cells); mutable.value = SimulationState(commandDue.cells, limit = mutable.value.limit, speed = mutable.value.speed, randomPopulation = commandDue.random) }
                            is Command.Intervene -> applyIntervention(commandDue.cells, true)
                            is Command.InsertPattern -> {
                                running = false
                                insertPattern(commandDue)
                            }
                            Command.ClearCurrent -> mutable.value = mutable.value.copy(error = "Mettez la simulation en pause pour modifier les cellules")
                            Command.Undo -> mutable.value = mutable.value.copy(error = "Mettez la simulation en pause pour annuler une intervention")
                        }
                    } else if (running) advance().also { if (!mutable.value.isRunning) running = false }
                }
            }
        }
    }

    suspend fun load(pattern: DemoPattern) = send(Command.Load(withContext(worker) { DemoCatalog.create(pattern) }))
    suspend fun newExperience(cells: LiveCells, random: RandomPopulationParameters? = null) {
        require(cells.size <= mutable.value.limit) { "La population dépasse la limite sélectionnée" }
        send(Command.NewExperience(cells, random))
    }
    suspend fun intervene(cells: LiveCells) {
        require(cells.size <= mutable.value.limit) { "La population dépasse la limite sélectionnée" }
        send(Command.Intervene(cells))
    }
    suspend fun insertPattern(pattern: LiveCells, center: WorldPoint) {
        val done = CompletableDeferred<Unit>(actor)
        try {
            send(Command.InsertPattern(pattern, center, done))
            done.await()
        } finally {
            done.cancel()
        }
    }
    suspend fun clearCurrent() = send(Command.ClearCurrent)
    suspend fun undo() = send(Command.Undo)
    suspend fun play() = send(Command.Play)
    suspend fun pause() = send(Command.Pause)
    suspend fun step() = send(Command.Step)
    suspend fun reset() = send(Command.Reset)
    suspend fun setSpeed(value: Int) { require(value in 1..60); send(Command.Speed(value)) }
    suspend fun setLimit(value: Int) { require(value in SimulationLimits.MIN_POPULATION_LIMIT..SimulationLimits.MAX_POPULATION_LIMIT); send(Command.Limit(value)) }
    /** Cancels the receiver as well as the actor; closing the channel can surface as an uncaught receive failure. */
    fun close() {
        actor.cancel()
        commands.cancel()
    }
    private suspend fun send(command: Command) { commands.send(command) }

    private suspend fun insertPattern(command: Command.InsertPattern) {
        val before = mutable.value.copy(isRunning = false, error = null)
        mutable.value = before
        try {
            val cells = withContext(worker) {
                UniverseEditor.insertPattern(before.cells, command.pattern, command.center, before.limit)
            }
            applyIntervention(cells, running = false)
        } catch (failure: IllegalArgumentException) {
            mutable.value = before.copy(error = failure.message ?: "Insertion impossible")
        } finally {
            command.done.complete(Unit)
        }
    }

    private suspend fun applyIntervention(cells: LiveCells, running: Boolean) {
        val before = mutable.value
        if (running) { mutable.value = before.copy(error = "Mettez la simulation en pause pour modifier les cellules"); return }
        if (cells == before.cells) return
        if (!undoHistory.record(before.cells, cells, before.generation > 0L && before.editedSinceInitial)) {
            mutable.value = before.copy(error = "Action trop volumineuse pour être mémorisée : aucune modification appliquée")
            return
        }
        val revision = before.interventionRevision + 1
        engine.reset(cells)
        mutable.value = if (before.generation == 0L) {
            before.copy(initial = cells, cells = cells, editedSinceInitial = false, interventionRevision = revision, undoCount = undoHistory.size, error = null, warning = cells.size * 100 >= before.limit * SimulationLimits.WARNING_PERCENT)
        } else {
            before.copy(cells = cells, editedSinceInitial = true, interventionRevision = revision, undoCount = undoHistory.size, error = null, warning = cells.size * 100 >= before.limit * SimulationLimits.WARNING_PERCENT)
        }
        interventionEventsFlow.emit(ManualIntervention(before.generation, revision))
    }

    private suspend fun undo(running: Boolean) {
        val before = mutable.value
        if (running) { mutable.value = before.copy(error = "Mettez la simulation en pause pour annuler une intervention"); return }
        val result = undoHistory.undo(before.cells) ?: return
        engine.reset(result.cells)
        mutable.value = before.copy(
            initial = if (before.generation == 0L) result.cells else before.initial,
            cells = result.cells,
            editedSinceInitial = if (before.generation == 0L) false else result.editedSinceInitial,
            undoCount = undoHistory.size,
            error = null,
            warning = result.cells.size * 100 >= before.limit * SimulationLimits.WARNING_PERCENT,
        )
        interventionEventsFlow.emit(ManualIntervention(before.generation, before.interventionRevision + 1))
    }

    private suspend fun advance() = withContext(worker) {
        val before = mutable.value
        if (before.generation == Long.MAX_VALUE) {
            mutable.value = before.copy(isRunning = false, error = "Le compteur de générations a atteint sa limite numérique")
            return@withContext
        }
        try {
            val next = engine.nextGeneration(LifeRule.Conway, SimulationLimits(before.limit))
            undoHistory.clear()
            val reason = when { next.isEmpty -> StopReason.Extinction; next == before.cells -> StopReason.FixedPoint; else -> null }
            mutable.value = before.copy(cells = next, generation = before.generation + 1, isRunning = reason == null && before.isRunning, warning = next.size * 100 >= before.limit * SimulationLimits.WARNING_PERCENT, error = null, stoppedBy = reason, undoCount = 0)
        } catch (failure: Exception) {
            mutable.value = before.copy(isRunning = false, error = failure.message ?: "Calcul impossible")
        }
    }
}
