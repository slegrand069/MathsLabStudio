package com.studiostefan.mathslabstudio.ui.langton

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.GridMode
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.LangtonControls
import com.studiostefan.mathslabstudio.langton.MAX_SPEED
import kotlin.math.roundToInt

private enum class Panel { Speed, Reset, Mice, Configurations, Statistics }
private sealed interface GridTool {
    data object Pan : GridTool
    data object Edit : GridTool
    data object Add : GridTool
    data class Move(val id: Long) : GridTool
}

@Composable
fun LangtonScreen(
    controller: LangtonController,
    onBack: () -> Unit,
    onImport: () -> Unit,
    onExport: () -> Unit,
) {
    val controls by controller.controls.collectAsState()
    val stats by controller.stats.collectAsState()
    var panel by remember { mutableStateOf<Panel?>(null) }
    var tool by remember { mutableStateOf<GridTool>(GridTool.Pan) }
    var gridMenu by remember { mutableStateOf(false) }
    val editable = controls.ready && !controls.running
    val currentTool = if (editable) tool else GridTool.Pan
    val settings = controls.settings
    val close = { panel = null }

    DisposableEffect(controller) {
        controller.enter()
        onDispose { controller.leave() }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", onClick = onBack)
                Text("Souris de Langton", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = {
                    controller.display(if (settings.display == DisplayMode.COLOR) DisplayMode.MONOCHROME else DisplayMode.COLOR)
                }) { Text(settings.display.label) }
                Box {
                    ActionIcon(Icons.Default.MoreVert, "Quadrillage", onClick = { gridMenu = true })
                    DropdownMenu(expanded = gridMenu, onDismissRequest = { gridMenu = false }) {
                        Text("Quadrillage", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelLarge)
                        GridMode.entries.forEach { mode ->
                            DropdownMenuItem(text = { Text(mode.label) }, onClick = {
                                controller.grid(mode)
                                gridMenu = false
                            }, leadingIcon = if (settings.grid == mode) ({ Text("✓") }) else null)
                        }
                    }
                }
            }
            LangtonCanvas(controller.frame, settings.display, settings.grid, controller, Modifier.weight(1f).fillMaxWidth()) { cell ->
                if (settings.camera.pixelsPerCell < LangtonController.EDIT_ZOOM) return@LangtonCanvas
                val x = cell.x.toDouble()
                val y = cell.y.toDouble()
                when (currentTool) {
                    GridTool.Pan -> Unit
                    GridTool.Edit -> controller.toggleAt(x, y)
                    GridTool.Add -> {
                        controller.addAt(x, y)
                        tool = GridTool.Pan
                    }
                    is GridTool.Move -> {
                        controller.placeAt(currentTool.id, x, y)
                        tool = GridTool.Pan
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                val reading = stats.values
                Text("${reading.iterations} itérations · ${reading.activeCells} cases actives", style = MaterialTheme.typography.bodySmall)
                Text("${((settings.camera.pixelsPerCell * 10).roundToInt() / 10.0).toString().replace('.', ',')} px/case",
                    style = MaterialTheme.typography.bodySmall)
            }
            if (currentTool != GridTool.Pan) {
                val instruction = if (settings.camera.pixelsPerCell < LangtonController.EDIT_ZOOM) {
                    "Zoomez pour sélectionner une case."
                } else when (currentTool) {
                    GridTool.Pan -> ""
                    GridTool.Edit -> "Touchez une case pour la modifier."
                    GridTool.Add -> "Touchez une case pour ajouter la souris."
                    is GridTool.Move -> "Touchez la nouvelle case de la souris ${currentTool.id}."
                }
                Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(instruction, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { tool = GridTool.Pan }) { Text("Terminer") }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(if (controls.running) Icons.Default.Pause else Icons.Default.PlayArrow,
                    if (controls.running) "Pause" else "Lecture", controls.ready, Modifier.weight(1f)) {
                    if (controls.running) controller.pause() else {
                        tool = GridTool.Pan
                        controller.play()
                    }
                }
                ActionIcon(Icons.Default.SkipNext, "Pas-à-pas", editable, Modifier.weight(1f), controller::step)
                ActionIcon(Icons.Default.Refresh, "Réinitialiser", editable, Modifier.weight(1f)) { panel = Panel.Reset }
                ActionIcon(Icons.Default.MyLocation, "Recentrer la grille", controls.ready, Modifier.weight(1f),
                    controller::centerOnOrigin)
                ActionIcon(Icons.Default.ZoomOut, "Zoom arrière", controls.ready, Modifier.weight(1f)) { controller.zoom(.7) }
                ActionIcon(Icons.Default.ZoomIn, "Zoom avant", controls.ready, Modifier.weight(1f)) { controller.zoom(1.4) }
                TextButton(
                    onClick = { panel = Panel.Speed },
                    modifier = Modifier.weight(1f),
                    enabled = controls.ready,
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    Text(if (settings.turbo) "TURBO" else "${settings.speed} it/s",
                        style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(currentTool == GridTool.Edit, {
                    tool = if (currentTool == GridTool.Edit) GridTool.Pan else GridTool.Edit
                }, label = { Text("Édition") }, enabled = editable)
                TextButton(onClick = { panel = Panel.Mice }, enabled = editable) { Text("Souris") }
                TextButton(onClick = { panel = Panel.Configurations }, enabled = editable) { Text("Configurations") }
                TextButton(onClick = { panel = Panel.Statistics }, enabled = controls.ready) { Text("Statistiques") }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    when (panel) {
        Panel.Speed -> SpeedDialog(controls, controller, close)
        Panel.Reset -> AlertDialog(
            onDismissRequest = close,
            title = { Text("Réinitialiser la simulation") },
            text = { Text("Les statistiques et les graphiques repartent de zéro.") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { controller.reset(total = false); tool = GridTool.Pan; close() }) {
                        Text("Configuration initiale")
                    }
                    TextButton(onClick = { controller.reset(total = true); tool = GridTool.Pan; close() }) {
                        Text("Réinitialisation totale")
                    }
                }
            },
            dismissButton = { TextButton(onClick = close) { Text("Annuler") } },
        )
        Panel.Mice -> MiceDialog(stats.values, settings.display, controller, close, onPlace = { id ->
            tool = if (id == null) GridTool.Add else GridTool.Move(id)
            close()
        })
        Panel.Configurations -> ConfigurationsDialog(controls, controller, close, onImport, onExport)
        Panel.Statistics -> LangtonStatisticsDialog(controller, settings.display, close)
        null -> Unit
    }

    controls.message?.let { message ->
        AlertDialog(
            onDismissRequest = controller::dismissMessage,
            text = { Text(message) },
            confirmButton = { TextButton(onClick = controller::dismissMessage) { Text("Fermer") } },
        )
    }
}

@Composable
private fun ActionIcon(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) { Icon(icon, contentDescription = label) }
}

@Composable
private fun SpeedDialog(controls: LangtonControls, controller: LangtonController, close: () -> Unit) {
    val settings = controls.settings
    var speed by remember { mutableStateOf(settings.speed.toFloat()) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Vitesse de simulation") },
        text = {
            Column {
                Text("${speed.roundToInt()} itérations par seconde")
                Slider(value = speed, onValueChange = { speed = it }, valueRange = 1f..MAX_SPEED.toFloat(),
                    onValueChangeFinished = { controller.speed(speed.roundToInt()) }, enabled = !settings.turbo)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TURBO")
                    Switch(checked = settings.turbo, onCheckedChange = controller::turbo)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Fermer") } },
        dismissButton = if (controls.running) {
            { TextButton(onClick = controller::pause) { Text("Pause") } }
        } else null,
    )
}
