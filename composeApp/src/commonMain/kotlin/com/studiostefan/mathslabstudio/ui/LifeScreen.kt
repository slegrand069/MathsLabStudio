package com.studiostefan.mathslabstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Square
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.studiostefan.mathslabstudio.core.favorites.FavoriteDraft
import com.studiostefan.mathslabstudio.core.favorites.FavoriteMetadata
import com.studiostefan.mathslabstudio.core.favorites.FavoriteRepository
import com.studiostefan.mathslabstudio.core.preferences.PreferencesRepository
import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.RandomPopulationParameters
import com.studiostefan.mathslabstudio.life.edit.EditTool
import com.studiostefan.mathslabstudio.life.edit.EditPanelState
import com.studiostefan.mathslabstudio.life.edit.UniverseEditor
import com.studiostefan.mathslabstudio.life.engine.SimulationLimits
import com.studiostefan.mathslabstudio.life.model.CellCoordinate
import com.studiostefan.mathslabstudio.life.model.LiveCells
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.sqrt

private val Mint = Color(0xFF72E6B1)
private val Neutral = Color(0xFFE7ECE9)
private val Muted = Color(0xFFADB8B3)
private val Overlay = Color.Black.copy(alpha = .4f)
private val ControlSurface = Color(0xFF4A514E).copy(alpha = .4f)
private val ControlShape = RoundedCornerShape(13.dp)

private data class ShapePreview(val start: CellCoordinate, val end: CellCoordinate, val tool: EditTool)
private enum class FavoriteSort { Name, Recent, Population }

@Composable
fun LifeScreen(
    favorites: FavoriteRepository,
    preferences: PreferencesRepository<LifePreferences>,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val viewModel = remember { LifeViewModel(SimulationController(initial = LiveCells.Empty, scope = scope), scope, favorites, preferences) }
    val state by viewModel.simulation.collectAsState()
    val camera by viewModel.camera.collectAsState()
    val initialCamera by viewModel.initialCamera.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val favoriteItems by viewModel.favorites.collectAsState()
    var viewport by remember { mutableStateOf(Viewport(1.0, 1.0)) }
    var panelState by remember { mutableStateOf(EditPanelState()) }
    val selectedTool = panelState.selectedTool
    var pencilRadius by remember(prefs.pencilRadius) { mutableIntStateOf(prefs.pencilRadius.coerceIn(1, 64)) }
    var eraserRadius by remember(prefs.eraserRadius) { mutableIntStateOf(prefs.eraserRadius.coerceIn(1, 64)) }
    var preview by remember { mutableStateOf<ShapePreview?>(null) }
    var previewCells by remember { mutableStateOf(LiveCells.Empty) }
    var draftCells by remember { mutableStateOf<LiveCells?>(null) }
    var gestureError by remember { mutableStateOf<String?>(null) }
    var speedExpanded by remember { mutableStateOf(false) }
    var showRandomDialog by remember { mutableStateOf(false) }
    var showFavoriteEditor by remember { mutableStateOf(false) }
    var editingFavorite by remember { mutableStateOf<FavoriteMetadata?>(null) }
    var showFavorites by remember { mutableStateOf(false) }
    var insertingFavorite by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var pendingReplacement by remember { mutableStateOf<(() -> Unit)?>(null) }
    var replacementDescription by remember { mutableStateOf("") }
    var confirmReplacement by remember { mutableStateOf(false) }
    fun showReplacement(description: String, action: () -> Unit) {
        replacementDescription = description
        pendingReplacement = action
        confirmReplacement = true
    }

    DisposableEffect(viewModel) { onDispose { viewModel.close() } }
    LaunchedEffect(viewModel) { viewModel.initialize() }

    val livingColor = prefs.livingColor()
    val strokeRadius = if (selectedTool == EditTool.Eraser) eraserRadius else pencilRadius
    val currentCamera by rememberUpdatedState(camera)
    val currentState by rememberUpdatedState(state)
    val currentPanelState by rememberUpdatedState(panelState)
    val currentTool by rememberUpdatedState(selectedTool)
    val currentRadius by rememberUpdatedState(strokeRadius)

    LaunchedEffect(panelState, state.isRunning) {
        if (!panelState.expanded || selectedTool == null || state.isRunning) { draftCells = null; preview = null; previewCells = LiveCells.Empty }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(panelState, state.isRunning, selectedTool, strokeRadius) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    val view = Viewport(size.width.toDouble(), size.height.toDouble())
                    viewport = view
                    var lastPosition = first.position
                    var lastCell = screenToCell(first.position, currentCamera, view)
                    val originalCells = currentState.cells
                    var strokeCells = originalCells
                    val editingEnabled = currentPanelState.usesToolWhilePaused(currentState.isRunning)
                    var shapeStarted: CellCoordinate? = null
                    var interruptedByPinch = false
                    var navigatingWithTouch = !editingEnabled
                    var twoFinger = false
                    var previousPoints = listOf(first.position)

                    if (editingEnabled && lastCell != null && currentTool != null) {
                        when (currentTool!!) {
                            EditTool.Toggle, EditTool.Pencil, EditTool.Eraser -> applyEdit(currentTool!!, lastCell, lastCell, strokeCells, currentRadius, currentState.limit)?.let { strokeCells = it; draftCells = it }
                            EditTool.Segment, EditTool.Rectangle, EditTool.Circle -> { shapeStarted = lastCell; preview = ShapePreview(lastCell, lastCell, currentTool!!); previewCells = previewCells(currentTool!!, lastCell, lastCell, currentRadius, currentState.limit) }
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter(PointerInputChange::pressed).sortedBy { it.id.value }
                        if (pressed.isEmpty()) {
                            if (!interruptedByPinch) {
                                val candidate = if (shapeStarted != null && lastCell != null && currentTool != null)
                                    applyEdit(currentTool!!, shapeStarted, lastCell, originalCells, currentRadius, currentState.limit) else strokeCells
                                if (candidate != null && candidate != originalCells) viewModel.intervene(candidate)
                            }
                            draftCells = null
                            preview = null
                            previewCells = LiveCells.Empty
                            event.changes.forEach { it.consume() }
                            break
                        }
                        if (pressed.size >= 2 && !twoFinger) {
                            twoFinger = true
                            interruptedByPinch = true
                            navigatingWithTouch = true
                            strokeCells = originalCells
                            draftCells = null
                            shapeStarted = null
                            preview = null
                            previewCells = LiveCells.Empty
                            previousPoints = pressed.take(2).map { it.position }
                        } else if (twoFinger || pressed.size >= 2 || navigatingWithTouch) {
                            val points = if (pressed.size >= 2) pressed.take(2).map { it.position } else listOf(pressed.first().position)
                            if (twoFinger && points.size >= 2 && previousPoints.size >= 2) {
                                val previousCenter = midpoint(previousPoints[0], previousPoints[1])
                                val center = midpoint(points[0], points[1])
                                val oldDistance = distance(previousPoints[0], previousPoints[1]).coerceAtLeast(1f)
                                val zoom = distance(points[0], points[1]) / oldDistance
                                viewModel.panZoom((center.x - previousCenter.x).toDouble(), (center.y - previousCenter.y).toDouble(), zoom.toDouble(), ScreenPoint(center.x.toDouble(), center.y.toDouble()), view)
                            } else if (navigatingWithTouch && points.size == 1) {
                                val position = points[0]
                                if (previousPoints.size == 1) {
                                    viewModel.panZoom((position.x - lastPosition.x).toDouble(), (position.y - lastPosition.y).toDouble(), 1.0, ScreenPoint(position.x.toDouble(), position.y.toDouble()), view)
                                }
                            }
                            previousPoints = points
                            if (pressed.size == 1) lastPosition = pressed[0].position
                        } else if (!interruptedByPinch && pressed.size == 1) {
                            val position = pressed[0].position
                            val cell = screenToCell(position, currentCamera, view)
                            if (cell != null && lastCell != null && cell != lastCell && currentTool != null) {
                                when (currentTool!!) {
                                    EditTool.Pencil, EditTool.Eraser -> applyEdit(currentTool!!, lastCell, cell, strokeCells, currentRadius, currentState.limit)?.let { strokeCells = it; draftCells = it }
                                    EditTool.Toggle -> Unit
                                    EditTool.Segment, EditTool.Rectangle, EditTool.Circle -> shapeStarted?.let { start -> preview = ShapePreview(start, cell, currentTool!!); previewCells = previewCells(currentTool!!, start, cell, currentRadius, currentState.limit) }
                                }
                                lastCell = cell
                            }
                            lastPosition = position
                        }
                        event.changes.forEach { it.consume() }
                    }
                }
            },
        ) {
            viewport = Viewport(size.width.toDouble(), size.height.toDouble())
            val cellPx = camera.pixelsPerCell.toFloat()
            val bounds = camera.visibleCellBounds(viewport)
            if (camera.pixelsPerCell >= 4.0) {
                val step = camera.pixelsPerCell.toFloat().coerceAtLeast(1f)
                val origin = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(0.0, 0.0), viewport)
                var x = (origin.x.toFloat() % step + step) % step
                while (x < size.width) { drawLine(Color(0x332D5145), Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                var y = (origin.y.toFloat() % step + step) % step
                while (y < size.height) { drawLine(Color(0x332D5145), Offset(0f, y), Offset(size.width, y), 1f); y += step }
            }
            val cells = draftCells ?: state.cells
            if (camera.pixelsPerCell < 1.0) {
                val occupiedPixels = HashSet<Long>()
                cells.forEach { cx, cy -> if (bounds.contains(cx, cy)) {
                    val screen = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(cx.toDouble(), cy.toDouble()), viewport)
                    occupiedPixels.add((floor(screen.x).toLong() shl 32) or (floor(screen.y).toLong() and 0xffff_ffffL))
                } }
                occupiedPixels.forEach { key -> drawRect(livingColor.copy(alpha = .8f), Offset((key shr 32).toInt().toFloat(), key.toInt().toFloat()), androidx.compose.ui.geometry.Size(1f, 1f)) }
            } else cells.forEach { cx, cy ->
                if (bounds.contains(cx, cy)) {
                    val top = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(cx.toDouble(), cy.toDouble()), viewport)
                    drawRect(livingColor, Offset(top.x.toFloat(), top.y.toFloat()), androidx.compose.ui.geometry.Size(cellPx, cellPx))
                }
            }
            previewCells.forEach { cx, cy ->
                val top = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(cx.toDouble(), cy.toDouble()), viewport)
                drawRect(Color.White.copy(alpha = .58f), Offset(top.x.toFloat(), top.y.toFloat()), androidx.compose.ui.geometry.Size(cellPx.coerceAtLeast(2f), cellPx.coerceAtLeast(2f)))
            }
            val gridAlpha = when {
                camera.pixelsPerCell >= 8.0 -> if (selectedTool != null && panelState.expanded && !state.isRunning) .58f else .43f
                camera.pixelsPerCell >= 4.0 -> .30f
                camera.pixelsPerCell >= 1.0 -> ((camera.pixelsPerCell - 1.0) / 3.0 * .22).toFloat()
                else -> 0f
            }
            if (gridAlpha > 0f) {
                val step = camera.pixelsPerCell.toFloat().coerceAtLeast(1f)
                val origin = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(0.0, 0.0), viewport)
                var x = (origin.x.toFloat() % step + step) % step
                while (x < size.width) { drawLine(Color(0xFF8A9690).copy(alpha = gridAlpha), Offset(x, 0f), Offset(x, size.height), if (camera.pixelsPerCell >= 8) 1.2f else 1f); x += step }
                var y = (origin.y.toFloat() % step + step) % step
                while (y < size.height) { drawLine(Color(0xFF8A9690).copy(alpha = gridAlpha), Offset(0f, y), Offset(size.width, y), if (camera.pixelsPerCell >= 8) 1.2f else 1f); y += step }
            }
        }

        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp).panel(ControlShape).padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconControl(Icons.Filled.ArrowBack, "Retour à l’accueil", "Revenir au menu principal", onClick = onBack)
            Spacer(Modifier.width(6.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Counter("Gen", "${state.generation}${if (state.editedSinceInitial) "*" else ""}")
                Counter("Pop", state.cells.size.toString())
            }
            IconControl(Icons.Filled.Star, "Enregistrer la configuration initiale comme favori", "Enregistrer uniquement la population de Gen 0", onClick = { editingFavorite = null; showFavoriteEditor = true })
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth().panel(ControlShape).padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconControl(if (state.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (state.isRunning) "Pause" else "Lecture", if (state.isRunning) "Mettre en pause à la fin de la génération en cours" else "Démarrer la simulation", active = state.isRunning, onClick = { if (!state.isRunning) panelState = panelState.closeForPlayback(); viewModel.togglePlayback() })
                IconControl(Icons.Filled.SkipNext, "Pas à pas", "Calculer une génération", enabled = !state.isRunning, onClick = viewModel::step)
                IconControl(Icons.Filled.Replay, "Réinitialiser", "Restaurer la configuration initiale", enabled = !state.isRunning, onClick = viewModel::reset)
                Box {
                    MenuControl("${state.speed} g/s", "Choisir la vitesse", "Vitesse : ${state.speed} générations par seconde") { speedExpanded = true }
                    DropdownMenu(speedExpanded, { speedExpanded = false }) {
                        listOf(1, 5, 10, 20, 30, 60).forEach { speed -> DropdownMenuItem(text = { Text("$speed g/s") }, onClick = { speedExpanded = false; viewModel.setSpeed(speed) }) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().panel(ControlShape).padding(horizontal = 6.dp, vertical = 3.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconControl(Icons.Filled.ZoomOut, "Zoom arrière", "Réduire le niveau de zoom") { viewModel.zoomBy(.7, ScreenPoint(viewport.width / 2, viewport.height / 2), viewport) }
                Text("×${formatZoom(camera.pixelsPerCell)}", color = Neutral.copy(alpha = .6f), fontSize = 8.sp, maxLines = 1)
                IconControl(Icons.Filled.ZoomIn, "Zoom avant", "Augmenter le niveau de zoom") { viewModel.zoomBy(1.4, ScreenPoint(viewport.width / 2, viewport.height / 2), viewport) }
                Spacer(Modifier.width(1.dp).height(22.dp).background(Neutral.copy(alpha = .2f)))
                IconControl(Icons.Filled.FitScreen, "Ajuster à la population", "Cadrer les cellules vivantes", enabled = !state.cells.isEmpty) { viewModel.fitPopulation(viewport) }
                IconControl(Icons.Filled.CenterFocusStrong, "Retour à l’origine", "Centrer sur l’origine sans changer le zoom") { viewModel.centerOnOrigin() }
                IconControl(Icons.Filled.Home, "Vue initiale", "Restaurer le cadrage initial") { viewModel.restoreInitialView() }
            }
            state.error?.let { Text(it, color = Color(0xFFFF827A).copy(alpha = .8f), fontSize = 12.sp, modifier = Modifier.panel(RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) }
            gestureError?.let { Text(it, color = Color(0xFFFF827A).copy(alpha = .8f), fontSize = 12.sp, modifier = Modifier.panel(RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) }
            if (state.warning) Text("Attention : limite de population bientôt atteinte", color = Neutral.copy(alpha = .6f), fontSize = 12.sp, modifier = Modifier.panel(RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp))
        }

        EditSidePanel(
            modifier = Modifier.align(Alignment.CenterStart),
            state = panelState,
            color = livingColor,
            undoEnabled = state.undoCount > 0,
            pencilRadius = pencilRadius,
            eraserRadius = eraserRadius,
            onToggle = { val opening = !panelState.expanded; if (opening && state.isRunning) viewModel.togglePlayback(); panelState = panelState.togglePanel() },
            onSelect = { panelState = panelState.select(it) },
            onUndo = viewModel::undo,
            onColor = { showColorPicker = true }, onRandom = { showRandomDialog = true }, onClear = { confirmClear = true }, onFavorites = { showFavorites = true },
            onRadius = { tool, radius -> if (tool == EditTool.Pencil) pencilRadius = radius else eraserRadius = radius },
            onRadiusCommit = { tool, radius -> viewModel.updatePreferences { if (tool == EditTool.Pencil) it.copy(pencilRadius = radius) else it.copy(eraserRadius = radius) } },
        )
    }

    if (showRandomDialog) {
        RandomPopulationDialog(prefs, onDismiss = { showRandomDialog = false }, onGenerate = { width, height, density, seed ->
            showRandomDialog = false
            requestReplacement(state, "Générer une nouvelle population", { scope.launch { runCatching { viewModel.generateRandom(width, height, density, seed) }.onFailure { gestureError = it.message ?: "Génération impossible" } } }, ::showReplacement)
        })
    }
    if (confirmReplacement) AlertDialog(
        onDismissRequest = { confirmReplacement = false; pendingReplacement = null },
        title = { Text("Remplacer l’expérience ?") },
        text = { Text("$replacementDescription va remplacer la population et réinitialiser la génération à 0.") },
        confirmButton = { TextButton(onClick = { confirmReplacement = false; pendingReplacement?.invoke(); pendingReplacement = null }) { Text("Remplacer") } },
        dismissButton = { TextButton(onClick = { confirmReplacement = false; pendingReplacement = null }) { Text("Annuler") } },
    )
    if (confirmClear) ClearUniverseDialog(
        onDismiss = { confirmClear = false },
        onClearCurrent = { confirmClear = false; viewModel.clearCurrent() },
        onNewExperience = { confirmClear = false; requestReplacement(state, "Créer une expérience vide", { scope.launch { viewModel.newExperience(LiveCells.Empty) } }, ::showReplacement) },
    )
    if (showFavoriteEditor) FavoriteEditorDialog(
        existing = editingFavorite,
        initialPopulationCount = state.initial.size,
        editedSinceInitial = state.editedSinceInitial,
        defaultName = "Favori ${favoriteItems.size + 1}",
        onDismiss = { showFavoriteEditor = false; editingFavorite = null },
        onSave = { name, description ->
            scope.launch {
                runCatching {
                    if (editingFavorite == null) {
                        val random = state.randomPopulation
                        viewModel.createFavorite(FavoriteDraft(name, description, random?.width, random?.height, random?.densityPercent, random?.seed, random?.algorithmVersion, initialCamera.centerX, initialCamera.centerY, initialCamera.pixelsPerCell))
                    } else viewModel.updateFavorite(editingFavorite!!.copy(name = name, description = description))
                    showFavoriteEditor = false; editingFavorite = null
                }.onFailure { gestureError = it.message ?: "Enregistrement impossible" }
            }
        },
    )
    if (showFavorites) FavoritesDialog(
        items = favoriteItems,
        inserting = insertingFavorite,
        onDismiss = { if (!insertingFavorite) showFavorites = false },
        onInsert = { favorite ->
            if (!insertingFavorite) {
                insertingFavorite = true
                gestureError = null
                scope.launch {
                    try {
                        viewModel.insertFavorite(favorite.id)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        gestureError = failure.message ?: "Insertion impossible"
                    } finally {
                        insertingFavorite = false
                        showFavorites = false
                    }
                }
            }
        },
        onEdit = { editingFavorite = it; showFavoriteEditor = true; showFavorites = false },
        onDelete = { scope.launch { viewModel.deleteFavorite(it.id) } },
    )
    if (showColorPicker) ColorPickerDialog(
        initial = livingColor,
        onDismiss = { showColorPicker = false },
        onApply = { color -> viewModel.updatePreferences { it.copy(livingColorArgb = color.toStoredArgbLong()) }; showColorPicker = false },
    )

}

@Composable
private fun Counter(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted.copy(alpha = .6f), fontSize = 14.sp)
        Text(value, color = Neutral.copy(alpha = .75f), fontSize = 16.sp, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun EditSidePanel(
    modifier: Modifier = Modifier,
    state: EditPanelState, color: Color, undoEnabled: Boolean, pencilRadius: Int, eraserRadius: Int,
    onToggle: () -> Unit, onSelect: (EditTool) -> Unit, onUndo: () -> Unit,
    onColor: () -> Unit, onRandom: () -> Unit, onClear: () -> Unit, onFavorites: () -> Unit,
    onRadius: (EditTool, Int) -> Unit, onRadiusCommit: (EditTool, Int) -> Unit,
) {
    Column(
        modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
            .padding(start = 4.dp).width(if (state.expanded) 64.dp else 48.dp)
            .heightIn(max = 520.dp).panel(ControlShape).verticalScroll(rememberScrollState())
            .pointerInput(state.expanded) { var total = 0f; detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> total += amount }, onDragEnd = { if (kotlin.math.abs(total) > 24f) onToggle(); total = 0f }) }
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        IconControl(if (state.expanded) Icons.Filled.ChevronLeft else Icons.Filled.ChevronRight, if (state.expanded) "Réduire le panneau" else "Ouvrir le panneau d’édition", "Ouvrir ou réduire les outils", onClick = onToggle)
        if (state.expanded) {
            ToolControl(Icons.Filled.TouchApp, "Cellule individuelle", state.selectedTool == EditTool.Toggle) { onSelect(EditTool.Toggle) }
            ToolControl(Icons.Filled.Brush, "Crayon", state.selectedTool == EditTool.Pencil) { onSelect(EditTool.Pencil) }
            if (state.selectedTool == EditTool.Pencil) RadiusControl("Rayon", pencilRadius, { onRadius(EditTool.Pencil, it) }, { onRadiusCommit(EditTool.Pencil, pencilRadius) })
            ToolControl(Icons.Filled.CleaningServices, "Gomme", state.selectedTool == EditTool.Eraser) { onSelect(EditTool.Eraser) }
            if (state.selectedTool == EditTool.Eraser) RadiusControl("Rayon", eraserRadius, { onRadius(EditTool.Eraser, it) }, { onRadiusCommit(EditTool.Eraser, eraserRadius) })
            ToolControl(Icons.Filled.LinearScale, "Segment", state.selectedTool == EditTool.Segment) { onSelect(EditTool.Segment) }
            ToolControl(Icons.Outlined.Square, "Rectangle creux", state.selectedTool == EditTool.Rectangle) { onSelect(EditTool.Rectangle) }
            ToolControl(Icons.Outlined.Circle, "Cercle creux", state.selectedTool == EditTool.Circle) { onSelect(EditTool.Circle) }
            HorizontalDivider(Modifier.padding(vertical = 3.dp), color = Neutral.copy(alpha = .18f))
            IconControl(Icons.Filled.Undo, "Annuler la dernière intervention", "Annuler l’action complète", enabled = undoEnabled, onClick = onUndo)
            HorizontalDivider(Modifier.padding(vertical = 3.dp), color = Neutral.copy(alpha = .18f))
            PanelActionControl("Couleur des cellules", "Choisir la couleur actuelle des cellules", color, false, onColor)
            PanelActionControl("Peuplement aléatoire", "Créer une population déterministe ou aléatoire", Neutral, true, onRandom)
            IconControl(Icons.Outlined.Square, "Effacer l’univers", "Effacer la population ou créer une nouvelle expérience", onClick = onClear)
            IconControl(Icons.Filled.FolderOpen, "Favoris", "Rechercher, insérer et gérer les favoris", onClick = onFavorites)
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun PanelActionControl(description: String, tooltip: String, color: Color, scatter: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    TooltipBox(positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(), tooltip = { PlainTooltip { Text(tooltip) } }, state = rememberTooltipState()) {
        IconButton(onClick = onClick, modifier = Modifier.size(48.dp).clip(shape).background(ControlSurface).border(1.dp, Neutral.copy(alpha = .16f), shape).semantics { contentDescription = description }) {
            Canvas(Modifier.size(23.dp)) {
                val left = size.width * .18f; val top = size.height * .18f; val right = size.width * .82f; val bottom = size.height * .82f
                if (scatter) {
                    drawRect(color.copy(alpha = .6f), topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(right - left, bottom - top), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
                    listOf(.32f to .34f, .66f to .30f, .45f to .60f, .69f to .68f, .29f to .74f).forEach { (x, y) -> drawCircle(color.copy(alpha = .62f), size.minDimension * .07f, Offset(size.width * x, size.height * y)) }
                } else drawRect(color.copy(alpha = .6f), topLeft = Offset(left, top), size = androidx.compose.ui.geometry.Size(right - left, bottom - top))
            }
        }
    }
}

@Composable
private fun RadiusControl(label: String, radius: Int, onValue: (Int) -> Unit, onCommit: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$label $radius", color = Muted, fontSize = 9.sp, maxLines = 1)
        Slider(radius.toFloat(), { onValue(it.toInt().coerceIn(1, 32)) }, onValueChangeFinished = onCommit, valueRange = 1f..32f, modifier = Modifier.width(58.dp).height(34.dp))
    }
}

@Composable
private fun ClearUniverseDialog(onDismiss: () -> Unit, onClearCurrent: () -> Unit, onNewExperience: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Effacer l’univers") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onClearCurrent, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = RoundedCornerShape(14.dp)) {
                Column { Text("Effacer la population courante"); Text("Conserver la génération et la configuration initiale.", color = Muted, fontSize = 12.sp) }
            }
            OutlinedButton(onClick = onNewExperience, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), shape = RoundedCornerShape(14.dp)) {
                Column { Text("Nouvelle expérience"); Text("Repartir d’un univers vide à la génération 0.", color = Muted, fontSize = 12.sp) }
            }
        } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun IconControl(icon: ImageVector, description: String, tooltip: String, active: Boolean = false, enabled: Boolean = true, tint: Color? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    TooltipBox(positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(), tooltip = { PlainTooltip { Text(tooltip) } }, state = rememberTooltipState()) {
        IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp).clip(shape).background(ControlSurface).border(1.dp, Neutral.copy(alpha = .16f), shape).semantics { contentDescription = description }) {
            Icon(icon, null, tint = (tint ?: if (active) Mint else Neutral).copy(alpha = if (enabled) .6f else .3f), modifier = Modifier.size(23.dp))
        }
    }
}

@Composable
private fun ToolControl(icon: ImageVector, description: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (selected) Mint.copy(alpha = .22f) else Color.Transparent)) {
        IconControl(icon, description, if (selected) "$description sélectionné" else "Sélectionner $description", active = selected, onClick = onClick)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MenuControl(label: String, description: String, tooltip: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    TooltipBox(positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(), tooltip = { PlainTooltip { Text(tooltip) } }, state = rememberTooltipState()) {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = description }, shape = RoundedCornerShape(12.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Neutral.copy(alpha = .16f)), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Neutral.copy(alpha = .6f))) {
            Text(label, maxLines = 1, fontSize = 12.sp, color = Neutral.copy(alpha = .6f))
        }
    }
}

@Composable
private fun RandomPopulationDialog(prefs: LifePreferences, onDismiss: () -> Unit, onGenerate: (Int, Int, Double, Long?) -> Unit) {
    var width by remember { mutableStateOf(prefs.randomWidth.toString()) }
    var height by remember { mutableStateOf(prefs.randomHeight.toString()) }
    var density by remember { mutableFloatStateOf(prefs.randomDensityPercent.toFloat().coerceIn(0f, 100f)) }
    var seed by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Peuplement aléatoire") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                NumberField("Largeur (cellules)", width, { width = it }, 1..50_000_000)
                NumberField("Hauteur (cellules)", height, { height = it }, 1..50_000_000)
                Text("Densité : ${density.toString().take(4)} %", color = Neutral)
                Slider(density, { density = it }, valueRange = 0f..100f)
                OutlinedTextField(seed, { seed = it.filter { ch -> ch.isDigit() || ch == '-' } }, label = { Text("Graine (facultative)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Text("Une graine vide est générée et affichée dans les métadonnées du favori.", color = Muted, fontSize = 12.sp)
                error?.let { Text(it, color = Color(0xFFFF827A), fontSize = 12.sp) }
            }
        },
        confirmButton = { TextButton(onClick = {
            val w = width.toIntOrNull(); val h = height.toIntOrNull(); val s = if (seed.isBlank()) null else seed.toLongOrNull()
            if (w == null || h == null || w <= 0 || h <= 0 || w.toLong() * h.toLong() > 50_000_000L || seed.isNotBlank() && s == null) error = "Dimensions ou graine invalides (zone maximale : 50 000 000 cellules)."
            else onGenerate(w, h, density.toDouble(), s)
        }) { Text("Générer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, range: IntRange) {
    OutlinedTextField(value, { text -> onChange(text.filter(Char::isDigit)) }, label = { Text(label) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun FavoriteEditorDialog(existing: FavoriteMetadata?, initialPopulationCount: Int, editedSinceInitial: Boolean, defaultName: String, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: defaultName) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Enregistrer le favori" else "Modifier le favori") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (existing == null && editedSinceInitial) Text("Les interventions après Gen 0 ne seront pas enregistrées et ne seront pas reproduites automatiquement.", color = Mint)
            OutlinedTextField(name, { name = it }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(description, { description = it }, label = { Text("Description (facultative)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            if (existing == null) Text("$initialPopulationCount cellules de la configuration Gen 0 seront enregistrées.", color = Muted, fontSize = 12.sp)
        } },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), description.trim()) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun FavoritesDialog(
    items: List<FavoriteMetadata>,
    inserting: Boolean,
    onDismiss: () -> Unit,
    onInsert: (FavoriteMetadata) -> Unit,
    onEdit: (FavoriteMetadata) -> Unit,
    onDelete: (FavoriteMetadata) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(FavoriteSort.Name) }
    var selectedForDelete by remember { mutableStateOf<FavoriteMetadata?>(null) }
    val visible = items.filter { it.name.contains(query, true) || it.description.contains(query, true) }.let { filtered ->
        when (sort) { FavoriteSort.Name -> filtered.sortedBy { it.name.lowercase() }; FavoriteSort.Recent -> filtered.sortedByDescending { it.createdAtEpochMillis }; FavoriteSort.Population -> filtered.sortedByDescending { it.populationCount } }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(.96f).fillMaxHeight(.88f).clip(ControlShape).background(Color(0xFF101311)).border(1.dp, Neutral.copy(alpha = .18f), ControlShape).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Favoris", style = MaterialTheme.typography.titleLarge, color = Neutral, modifier = Modifier.weight(1f)); IconControl(Icons.Filled.Close, "Fermer les favoris", "Fermer") { onDismiss() } }
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Rechercher") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Trier :", color = Muted)
                FavoriteSort.entries.forEach { candidate -> TextButton(onClick = { sort = candidate }) { Text(when (candidate) { FavoriteSort.Name -> "Nom"; FavoriteSort.Recent -> "Date"; FavoriteSort.Population -> "Population" }, color = if (sort == candidate) Mint else Neutral) } }
            }
            if (visible.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text(if (items.isEmpty()) "Aucun favori enregistré" else "Aucun résultat", color = Muted) }
            else androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(visible.size, key = { visible[it].id }) { index ->
                    val favorite = visible[index]
                    Row(Modifier.fillMaxWidth().panel(ControlShape).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(favorite.name, color = Neutral, style = MaterialTheme.typography.titleSmall)
                            if (favorite.description.isNotBlank()) Text(favorite.description, color = Muted, maxLines = 2, fontSize = 12.sp)
                            Text("${favorite.populationCount} cellules", color = Mint.copy(alpha = .7f), fontSize = 11.sp)
                        }
                        IconControl(Icons.Filled.Add, "Insérer ${favorite.name}", "Insérer au centre de la vue", enabled = !inserting) { onInsert(favorite) }
                        IconControl(Icons.Filled.Edit, "Modifier ${favorite.name}", "Renommer ou modifier sa description", enabled = !inserting) { onEdit(favorite) }
                        IconControl(Icons.Filled.Delete, "Supprimer ${favorite.name}", "Supprimer ce favori", enabled = !inserting) { selectedForDelete = favorite }
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Fermer") }
        }
    }
    selectedForDelete?.let { favorite -> AlertDialog(
        onDismissRequest = { selectedForDelete = null }, title = { Text("Supprimer le favori ?") }, text = { Text("« ${favorite.name} » sera supprimé de cet appareil.") },
        confirmButton = { TextButton(onClick = { onDelete(favorite); selectedForDelete = null }) { Text("Supprimer") } }, dismissButton = { TextButton(onClick = { selectedForDelete = null }) { Text("Annuler") } },
    ) }
}

@Composable
private fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onApply: (Color) -> Unit) {
    val initialHsv = remember(initial) { rgbToHsv(initial) }
    var hue by remember(initial) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initial) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(initial) { mutableFloatStateOf(initialHsv[2]) }
    val selected = Color.hsv(hue, saturation, value)
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Couleur des cellules") },
        text = { Column {
            Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(8.dp)).background(selected))
            Text("Teinte", color = Neutral); Slider(hue, { hue = it }, valueRange = 0f..360f)
            Text("Saturation", color = Neutral); Slider(saturation, { saturation = it }, valueRange = 0f..1f)
            Text("Luminosité", color = Neutral); Slider(value, { value = it }, valueRange = .05f..1f)
        } },
        confirmButton = { TextButton(onClick = { onApply(selected) }) { Text("Appliquer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

private fun rgbToHsv(color: Color): FloatArray {
    val r = color.red; val g = color.green; val b = color.blue
    val maximum = maxOf(r, g, b); val minimum = minOf(r, g, b); val delta = maximum - minimum
    val hue = when {
        delta == 0f -> 0f
        maximum == r -> (60f * ((g - b) / delta) + 360f) % 360f
        maximum == g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return floatArrayOf(hue, if (maximum == 0f) 0f else delta / maximum, maximum)
}

private fun Modifier.panel(shape: RoundedCornerShape): Modifier = clip(shape).background(Overlay).border(1.dp, Neutral.copy(alpha = .12f), shape)
private fun toolLabel(tool: EditTool) = when (tool) { EditTool.Toggle -> "Cellule"; EditTool.Pencil -> "Crayon"; EditTool.Eraser -> "Gomme"; EditTool.Segment -> "Segment"; EditTool.Rectangle -> "Rectangle"; EditTool.Circle -> "Cercle" }

private fun formatZoom(value: Double): String = ((value * 100).toInt() / 100.0).toString().replace('.', ',')

private fun midpoint(a: Offset, b: Offset) = Offset((a.x + b.x) / 2f, (a.y + b.y) / 2f)
private fun distance(a: Offset, b: Offset): Float { val dx = b.x - a.x; val dy = b.y - a.y; return sqrt(dx * dx + dy * dy) }

private fun screenToCell(position: Offset, camera: Camera, viewport: Viewport): CellCoordinate? =
    camera.screenToCell(ScreenPoint(position.x.toDouble(), position.y.toDouble()), viewport)

private fun previewCells(tool: EditTool, start: CellCoordinate, end: CellCoordinate, radius: Int, limit: Int): LiveCells = runCatching {
    UniverseEditor.apply(LiveCells.Empty, tool, start, end, radius, limit)
}.getOrDefault(LiveCells.Empty)

private fun applyEdit(tool: EditTool, start: CellCoordinate, end: CellCoordinate, cells: LiveCells, radius: Int, limit: Int): LiveCells? = try {
    UniverseEditor.apply(cells, tool, start, end, radius, limit)
} catch (_: IllegalArgumentException) { null }

private fun requestReplacement(state: com.studiostefan.mathslabstudio.life.controller.SimulationState, description: String, replace: () -> Unit, showConfirmation: (String, () -> Unit) -> Unit) {
    if (state.generation != 0L || !state.initial.isEmpty || !state.cells.isEmpty || state.randomPopulation != null) showConfirmation(description, replace) else replace()
}
