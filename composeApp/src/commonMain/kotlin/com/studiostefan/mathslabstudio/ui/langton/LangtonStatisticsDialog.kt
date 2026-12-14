package com.studiostefan.mathslabstudio.ui.langton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.HistoryPoint
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.MouseStatistics
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y
import kotlin.math.roundToLong

private enum class Chart(val label: String) {
    Active("Cases actives"), Attribution("Répartition"), Visited("Cases visitées"),
}

@Composable
internal fun LangtonStatisticsDialog(controller: LangtonController, display: DisplayMode, onClose: () -> Unit) {
    val reading by controller.stats.collectAsState()
    val controls by controller.controls.collectAsState()
    val history by controller.history.collectAsState()
    val stats = reading.values
    var chart by remember { mutableStateOf(Chart.Active) }
    val slices = remember(stats, chart) {
        if (chart != Chart.Attribution) emptyList() else {
            listOf(Slice("Sans auteur", stats.unattributed, UnattributedColor)) +
                stats.mice.filter { it.attributed > 0 }.map { Slice(mouseTitle(it), it.attributed, it.color.asColor()) }
        }
    }

    LangtonDialog("Statistiques", onClose) {
        if (controls.running) TextButton(onClick = controller::pause) { Text("Mettre en pause") }
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                Metric("Itérations globales", stats.iterations.toString())
                Metric("Déplacements individuels", stats.moves.toString())
                Metric("Souris actives", stats.activeMice.toString())
                Metric("Cases actives", stats.activeCells.toString())
                Metric("Cases distinctes visitées", stats.distinctVisited.toString())
                Metric("Zone explorée", "${stats.exploredWidth} × ${stats.exploredHeight}")
                val rate = ((reading.rate * 10).roundToLong() / 10.0).toString().replace('.', ',')
                Metric("Vitesse réelle", "$rate it/s")
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (tab in Chart.entries) {
                        FilterChip(chart == tab, { chart = tab }, label = { Text(tab.label) })
                    }
                }
            }
            when (chart) {
                Chart.Active -> item { TrendChart(chart.label, history, HistoryPoint::active) }
                Chart.Visited -> item { TrendChart(chart.label, history, HistoryPoint::visited) }
                Chart.Attribution -> {
                    item { DistributionChart(slices, stats.activeCells) }
                    items(slices) { entry ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.padding(end = 7.dp).size(12.dp)) { drawRect(entry.color) }
                            Text(entry.label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(entry.count.toString(), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Par souris", style = MaterialTheme.typography.titleMedium)
            }
            items(stats.mice, key = { it.id }) { mouse ->
                MouseDetails(mouse, display)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun MouseDetails(mouse: MouseStatistics, display: DisplayMode) {
    Column(Modifier.padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (display == DisplayMode.COLOR) {
                Canvas(Modifier.padding(end = 6.dp).size(12.dp)) { drawCircle(mouse.color.asColor()) }
            }
            Text(mouseTitle(mouse), style = MaterialTheme.typography.titleSmall)
        }
        Metric("Position et orientation", "(${x(mouse.cell)}, ${y(mouse.cell)}) · ${mouse.direction.name}")
        Metric("Déplacements", mouse.moves.toString())
        Metric("Cases attribuées", mouse.attributed.toString())
        Metric("Virages à gauche", mouse.leftTurns.toString())
        Metric("Virages à droite", mouse.rightTurns.toString())
        Metric("Cases activées", mouse.activations.toString())
        Metric("Cases désactivées", mouse.deactivations.toString())
    }
}

private fun mouseTitle(mouse: MouseStatistics) = "Souris ${mouse.id}" + if (mouse.active) "" else " (supprimée)"

@Composable
private fun TrendChart(label: String, history: List<HistoryPoint>, value: (HistoryPoint) -> Int) {
    val high = history.maxOfOrNull(value)?.coerceAtLeast(1) ?: 1
    val current = history.lastOrNull()
    val lastIteration = current?.iteration ?: 0L
    val color = MaterialTheme.colorScheme.primary
    val guide = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text("$label · ${current?.let(value) ?: 0}", style = MaterialTheme.typography.labelLarge)
        Text(high.toString(), style = MaterialTheme.typography.labelSmall)
        Canvas(Modifier.fillMaxWidth().height(135.dp).semantics { contentDescription = "$label selon les itérations" }) {
            val inset = 3.dp.toPx()
            val width = (size.width - inset * 2).coerceAtLeast(1f)
            val height = (size.height - inset * 2).coerceAtLeast(1f)
            val baseline = inset + height
            for (i in 0..4) {
                val y = baseline - height * i / 4
                drawLine(guide, Offset(inset, y), Offset(inset + width, y), 1f)
            }
            val path = Path()
            history.forEachIndexed { index, point ->
                val x = inset + (point.iteration.toDouble() / lastIteration.coerceAtLeast(1L) * width).toFloat()
                val y = baseline - value(point).toFloat() / high * height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                if (index == history.lastIndex) drawCircle(color, inset, Offset(x, y))
            }
            drawPath(path, color, style = Stroke(2.dp.toPx()))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", style = MaterialTheme.typography.labelSmall)
            Text("$lastIteration itérations", style = MaterialTheme.typography.labelSmall)
        }
    }
}

private data class Slice(val label: String, val count: Int, val color: Color)

@Composable
private fun DistributionChart(slices: List<Slice>, active: Int) {
    val guide = MaterialTheme.colorScheme.outlineVariant
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(138.dp).semantics { contentDescription = "Répartition des $active cases actives" }) {
            if (active == 0) {
                drawCircle(guide, style = Stroke(2.dp.toPx()))
            } else {
                var angle = -90f
                for (slice in slices) {
                    if (slice.count == 0) continue
                    val sweep = (slice.count.toDouble() / active * 360).toFloat()
                    drawArc(slice.color, angle, sweep, useCenter = true,
                        topLeft = Offset.Zero, size = Size(size.width, size.height))
                    angle += sweep
                }
            }
        }
        if (active == 0) Text("Aucune case", style = MaterialTheme.typography.labelSmall)
    }
}
