package com.studiostefan.mathslabstudio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studiostefan.mathslabstudio.life.camera.ScreenPoint
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.controller.SimulationController
import com.studiostefan.mathslabstudio.life.demo.DemoCatalog
import com.studiostefan.mathslabstudio.life.demo.DemoPattern
import com.studiostefan.mathslabstudio.life.engine.SimulationLimits
import kotlin.math.floor

private val Mint = Color(0xFF72E6B1)
private val Neutral = Color(0xFFE7ECE9)
private val Muted = Color(0xFFADB8B3)
private val Night = Color.Black
private val Overlay = Color.Black.copy(alpha = .4f) // 60% transparent
private val ControlSurface = Color(0xFF4A514E).copy(alpha = .4f) // 60% transparent
private val ControlShape = RoundedCornerShape(13.dp)

@Composable
fun LifeScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val viewModel = remember { LifeViewModel(SimulationController(scope = scope), scope) }
    val state by viewModel.simulation.collectAsState()
    val camera by viewModel.camera.collectAsState()
    var viewport by remember { mutableStateOf(Viewport(1.0, 1.0)) }
    var speedExpanded by remember { mutableStateOf(false) }
    var patternExpanded by remember { mutableStateOf(false) }
    var limitExpanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(DemoCatalog.default) }
    DisposableEffect(viewModel) { onDispose { viewModel.close() } }

    Box(Modifier.fillMaxSize().background(Night)) {
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            detectTransformGestures { centroid, pan, zoom, _ ->
                val currentViewport = Viewport(size.width.toDouble(), size.height.toDouble())
                viewport = currentViewport
                viewModel.panZoom(pan.x.toDouble(), pan.y.toDouble(), zoom.toDouble(), ScreenPoint(centroid.x.toDouble(), centroid.y.toDouble()), currentViewport)
            }
        }) {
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
            if (camera.pixelsPerCell < 1.0) {
                val occupiedPixels = HashSet<Long>()
                state.cells.forEach { cx, cy -> if (bounds.contains(cx, cy)) {
                    val screen = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(cx.toDouble(), cy.toDouble()), viewport)
                    val px = floor(screen.x).toInt(); val py = floor(screen.y).toInt()
                    occupiedPixels.add((px.toLong() shl 32) or (py.toLong() and 0xffff_ffffL))
                } }
                occupiedPixels.forEach { key ->
                    drawRect(Mint.copy(alpha = .8f), Offset((key shr 32).toInt().toFloat(), key.toInt().toFloat()), androidx.compose.ui.geometry.Size(1f, 1f))
                }
            } else state.cells.forEach { cx, cy ->
                if (bounds.contains(cx, cy)) {
                    val top = camera.worldToScreen(com.studiostefan.mathslabstudio.life.camera.WorldPoint(cx.toDouble(), cy.toDouble()), viewport)
                    drawRect(Mint, Offset(top.x.toFloat(), top.y.toFloat()), androidx.compose.ui.geometry.Size(cellPx, cellPx))
                }
            }
        }

        Row(
            Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .panel(ControlShape).padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconControl(Icons.Filled.ArrowBack, "Retour à l’accueil", "Revenir au menu principal", onClick = onBack)
            Spacer(Modifier.width(6.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Counter("Gen", state.generation.toString())
                Counter("Pop", state.cells.size.toString())
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().panel(ControlShape).padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconControl(
                    if (state.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    if (state.isRunning) "Pause" else "Lecture",
                    if (state.isRunning) "Mettre en pause à la fin de la génération en cours" else "Démarrer la simulation",
                    active = state.isRunning,
                    onClick = viewModel::togglePlayback,
                )
                IconControl(Icons.Filled.SkipNext, "Pas à pas", "Calculer une génération", enabled = !state.isRunning, onClick = viewModel::step)
                IconControl(Icons.Filled.Replay, "Réinitialiser", "Revenir à la génération zéro", onClick = viewModel::reset)
                Box {
                    MenuControl("${state.speed} gén/s", "Choisir la vitesse de simulation", "Vitesse : ${state.speed} générations par seconde") { speedExpanded = true }
                    DropdownMenu(speedExpanded, { speedExpanded = false }) {
                        listOf(1, 5, 10, 20, 30, 60).forEach { speed ->
                            DropdownMenuItem(text = { Text("$speed gén/s") }, onClick = { speedExpanded = false; viewModel.setSpeed(speed) })
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().panel(ControlShape).padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconControl(Icons.Filled.ZoomOut, "Zoom arrière", "Réduire le niveau de zoom") {
                    viewModel.zoomBy(.7, ScreenPoint(viewport.width / 2, viewport.height / 2), viewport)
                }
                IconControl(Icons.Filled.ZoomIn, "Zoom avant", "Augmenter le niveau de zoom") {
                    viewModel.zoomBy(1.4, ScreenPoint(viewport.width / 2, viewport.height / 2), viewport)
                }
                IconControl(Icons.Filled.FitScreen, "Ajuster à la population", "Cadrer les cellules vivantes") {
                    viewModel.fitPopulation(viewport)
                }
                IconControl(Icons.Filled.CenterFocusStrong, "Retour à l’origine", "Centrer la caméra sur l’origine sans changer le zoom") {
                    viewModel.centerOnOrigin()
                }
                IconControl(Icons.Filled.Home, "Vue initiale", "Restaurer la vue initiale") { viewModel.restoreInitialView() }
            }

            Row(
                Modifier.fillMaxWidth().panel(ControlShape).padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.weight(1f)) {
                    MenuControl(patternLabel(selected), "Choisir une configuration de test", "Configuration : ${selected.label}", Modifier.widthIn(max = 190.dp)) { patternExpanded = true }
                    DropdownMenu(patternExpanded, { patternExpanded = false }) {
                        DemoPattern.entries.forEach { pattern ->
                            DropdownMenuItem(text = { Text(pattern.label) }, onClick = { selected = pattern; patternExpanded = false; viewModel.load(pattern) })
                        }
                    }
                }
                Box {
                    MenuControl("${state.limit / 1000}k", "Choisir la limite de population", "Limite actuelle : ${state.limit} cellules") { limitExpanded = true }
                    DropdownMenu(limitExpanded, { limitExpanded = false }) {
                        listOf(10_000 to "10 000 cellules", 100_000 to "100 000 cellules", 500_000 to "500 000 cellules", SimulationLimits.MAX_POPULATION_LIMIT to "1 000 000 cellules").forEach { (limit, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = { limitExpanded = false; viewModel.setLimit(limit) })
                        }
                    }
                }
            }
            if (state.warning || state.error != null) {
                Text(
                    state.error ?: "Attention : limite de population bientôt atteinte",
                    color = if (state.error != null) Color(0xFFFF827A).copy(alpha = .8f) else Neutral.copy(alpha = .6f),
                    fontSize = 12.sp,
                    modifier = Modifier.panel(RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Counter(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = Muted.copy(alpha = .6f), fontSize = 14.sp)
        Text(value, color = Neutral.copy(alpha = .6f), fontSize = 16.sp, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun IconControl(
    icon: ImageVector,
    description: String,
    tooltip: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(tooltip) } },
        state = rememberTooltipState(),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp).clip(shape).background(ControlSurface)
                .border(1.dp, Neutral.copy(alpha = .16f), shape)
                .semantics { contentDescription = description },
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = (if (active) Mint else Neutral).copy(alpha = if (enabled) .6f else .3f),
                modifier = Modifier.size(23.dp),
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MenuControl(
    label: String,
    description: String,
    tooltip: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(tooltip) } },
        state = rememberTooltipState(),
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Neutral.copy(alpha = .16f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Neutral.copy(alpha = .6f)),
        ) {
            Text(label, maxLines = 1, fontSize = 13.sp, color = Neutral.copy(alpha = .6f))
            Text(" ▾", maxLines = 1, fontSize = 12.sp, color = Neutral.copy(alpha = .6f))
        }
    }
}

private fun Modifier.panel(shape: RoundedCornerShape): Modifier =
    clip(shape).background(Overlay).border(1.dp, Neutral.copy(alpha = .12f), shape)

private fun patternLabel(pattern: DemoPattern): String = if (pattern.benchmarkPopulation == 0) pattern.label else {
    val distribution = if (pattern.dispersed) "diffus" else "compact"
    "${pattern.benchmarkPopulation / 1000}k $distribution"
}
