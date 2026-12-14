package com.studiostefan.mathslabstudio.ui.langton

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.GridMode
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.LangtonFrame
import com.studiostefan.mathslabstudio.langton.MouseColor
import com.studiostefan.mathslabstudio.langton.MousePosition
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sqrt

internal val UnattributedColor = Color(0xFF858585)
internal fun MouseColor.asColor() = Color(argb)

@Composable
internal fun LangtonCanvas(
    frames: StateFlow<LangtonFrame>,
    display: DisplayMode,
    grid: GridMode,
    controller: LangtonController,
    modifier: Modifier,
    onTap: (Offset) -> Unit,
) {
    val tap by rememberUpdatedState(onTap)
    val frame by frames.collectAsState()
    Canvas(
        modifier.clipToBounds().background(Color.White)
            .semantics { contentDescription = "Grille de Langton" }
            .onSizeChanged { controller.viewport(it.width, it.height) }
            .pointerInput(controller) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    controller.transform(pan.x.toDouble(), pan.y.toDouble(), zoom.toDouble(),
                        centroid.x.toDouble(), centroid.y.toDouble())
                }
            }
            .pointerInput(Unit) { detectTapGestures { tap(it) } },
    ) {
        val snapshot = frame
        val camera = snapshot.camera
        val scale = camera.pixelsPerCell
        val cellSize = scale.toFloat().coerceAtLeast(1f)
        fun screenX(worldX: Double) = ((worldX - camera.centerX) * scale + size.width / 2.0).toFloat()
        fun screenY(worldY: Double) = ((worldY - camera.centerY) * scale + size.height / 2.0).toFloat()

        for (i in 0 until snapshot.size) {
            val cell = snapshot.cells[i]
            val color = if (display == DisplayMode.MONOCHROME) Color.Black
                else MouseColor.entries.getOrNull(snapshot.colors[i].toInt())?.asColor() ?: UnattributedColor
            drawRect(color, Offset(screenX(x(cell).toDouble()), screenY(y(cell).toDouble())), Size(cellSize, cellSize))
        }

        if (grid == GridMode.VISIBLE || (grid == GridMode.AUTO && scale >= 8.0)) {
            var step = scale
            while (step < 4.0) step *= 2.0
            drawGrid(step, screenX(0.0).toDouble(), screenY(0.0).toDouble())
        }

        if (scale >= 14.0) {
            for ((cell, group) in snapshot.mice.groupBy { it.cell }) {
                val left = screenX(x(cell).toDouble())
                val top = screenY(y(cell).toDouble())
                val pixelScale = scale.toFloat()
                if (left + pixelScale < 0 || top + pixelScale < 0 || left >= size.width || top >= size.height) continue
                val columns = ceil(sqrt(group.size.toFloat())).toInt()
                val slot = pixelScale / columns
                if (slot < 7f) continue
                group.forEachIndexed { index, mouse ->
                    val center = Offset(left + (index % columns + .5f) * slot, top + (index / columns + .5f) * slot)
                    drawMouse(mouse, center, slot, display)
                }
            }
        }
    }
}

private fun DrawScope.drawGrid(step: Double, originX: Double, originY: Double) {
    val tint = Color(0x44687680)
    var x = originX - floor(originX / step) * step
    var y = originY - floor(originY / step) * step
    while (x < size.width) {
        drawLine(tint, Offset(x.toFloat(), 0f), Offset(x.toFloat(), size.height))
        x += step
    }
    while (y < size.height) {
        drawLine(tint, Offset(0f, y.toFloat()), Offset(size.width, y.toFloat()))
        y += step
    }
}

private fun DrawScope.drawMouse(mouse: MousePosition, center: Offset, slot: Float, display: DisplayMode) {
    val forward = Offset(mouse.direction.dx.toFloat(), mouse.direction.dy.toFloat())
    val side = Offset(-forward.y, forward.x)
    fun point(along: Float, across: Float) = center + forward * (along * slot) + side * (across * slot)
    val tip = point(.40f, 0f)
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        fun edge(along: Float, across: Float) {
            val p = point(along, across)
            lineTo(p.x, p.y)
        }
        edge(-.02f, .29f)
        edge(-.02f, .11f)
        edge(-.35f, .11f)
        edge(-.35f, -.11f)
        edge(-.02f, -.11f)
        edge(-.02f, -.29f)
        close()
    }
    drawPath(path, Color.White, style = Stroke((slot * .14f).coerceIn(2f, 6f), join = StrokeJoin.Round))
    drawPath(path, if (display == DisplayMode.COLOR) mouse.color.asColor() else Color.Black)
    drawPath(path, Color.Black, style = Stroke((slot * .035f).coerceIn(.75f, 2f), join = StrokeJoin.Round))
}
