package com.studiostefan.mathslabstudio.ui

import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.studiostefan.mathslabstudio.MainActivity
import com.studiostefan.mathslabstudio.MathsLabApplication
import com.studiostefan.mathslabstudio.langton.Direction
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.GridMode
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.LangtonPresets
import com.studiostefan.mathslabstudio.langton.MouseStart
import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.camera.Viewport
import com.studiostefan.mathslabstudio.life.camera.WorldPoint
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.x
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.y
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class LangtonScreenTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation get() = instrumentation.uiAutomation

    @Test
    fun navigatesEditsChangesDisplayAndContinuesInPause() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var application: MathsLabApplication
            scenario.onActivity { application = it.application as MathsLabApplication }
            val controller = application.langton

            tap("Jeu de la vie")
            node("Zoom avant")
            instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
            tap("Souris de Langton")
            node("Grille de Langton")

            tap("Réinitialiser")
            tap("Réinitialisation totale")
            await("grille classique") { controller.stats.value.values.iterations == 0L && controller.stats.value.values.activeCells == 0 }
            controller.display(DisplayMode.MONOCHROME)
            controller.grid(GridMode.HIDDEN)
            controller.turbo(false)
            controller.speed(15)
            controller.zoom(20.0 / controller.controls.value.settings.camera.pixelsPerCell)
            await("zoom initial") { abs(controller.controls.value.settings.camera.pixelsPerCell - 20) < .001 }
            val current = controller.controls.value.settings.camera
            controller.transform((current.centerX - .5) * 20, (current.centerY - .5) * 20, 1.0, 0.0, 0.0)
            await("caméra initiale") { abs(controller.frame.value.camera.centerX - .5) < .001 }
            await("flèche visible") { centerIsInk() }

            repeat(3) { tap("Zoom arrière") }
            await("zoom arrière") { controller.frame.value.camera.pixelsPerCell < 8 }
            await("flèche masquée") { !centerIsInk() }
            tap("Quadrillage")
            tap("Toujours visible")
            await("quadrillage forcé") { controller.controls.value.settings.grid == GridMode.VISIBLE }
            await("traits visibles à faible zoom") { hasInkAwayFromCenter() }
            tap("Quadrillage")
            tap("Automatique")
            await("quadrillage automatique") { controller.controls.value.settings.grid == GridMode.AUTO }
            await("traits masqués à faible zoom") { !hasInkAwayFromCenter() }
            repeat(3) { tap("Zoom avant") }
            await("zoom avant") { controller.frame.value.camera.pixelsPerCell >= 14 }
            await("traits visibles à fort zoom") { hasInkAwayFromCenter() }

            val box = bounds("Grille de Langton")
            val previous = controller.frame.value.camera.centerX
            swipe(box.centerX(), box.centerY(), box.centerX() + 140, box.centerY())
            await("déplacement manuel") { abs(controller.frame.value.camera.centerX - previous) > 2 }

            panFarFromOrigin(controller)
            val away = controller.frame.value.camera
            val duel = LangtonPresets.all[1]
            controller.load(duel)
            await("configuration chargée") { controller.controls.value.initialName == duel.name }
            assertEquals(away, controller.frame.value.camera)
            controller.load(LangtonPresets.classic)
            await("retour à la configuration classique") {
                controller.controls.value.initialName == LangtonPresets.classic.name
            }
            val beforeCenter = controller.stats.value.values
            val historyBeforeCenter = controller.history.value
            val centerButton = bounds("Recentrer la grille")
            assertTrue(bounds("Réinitialiser").centerX() < centerButton.centerX())
            assertTrue(centerButton.centerX() < bounds("Zoom arrière").centerX())
            tap("Recentrer la grille")
            await("recentrage en pause") { controller.frame.value.camera == away.centerOnOrigin() }
            assertEquals(beforeCenter, controller.stats.value.values)
            assertEquals(historyBeforeCenter, controller.history.value)

            tap("Édition")
            node("Touchez une case pour la modifier.")
            tapCanvas()
            await("case éditée") { controller.stats.value.values.activeCells == 1 }
            tap("Terminer")

            tap("Souris")
            tap("Ajouter sur la grille")
            node("Touchez une case pour ajouter la souris.")
            tapCanvas()
            await("deux souris") { controller.stats.value.values.activeMice == 2 }
            tap("Souris")
            tap("E")
            await("orientation est") { controller.stats.value.values.mice.any { it.direction == Direction.E } }
            tap("Fermer")

            tap("Pas-à-pas")
            await("une itération de deux souris") { controller.stats.value.values.moves == 2L }
            tap("Lecture")
            node("Pause")
            tap("Monochrome")
            await("couleur en cours de lecture") {
                controller.controls.value.running && controller.controls.value.settings.display == DisplayMode.COLOR
            }
            panFarFromOrigin(controller)
            val target = controller.frame.value.camera.centerOnOrigin()
            val beforeRunningCenter = controller.stats.value.values.iterations
            tap("Recentrer la grille")
            await("recentrage et avance en lecture") {
                controller.frame.value.camera == target && controller.controls.value.running &&
                    controller.stats.value.values.iterations > beforeRunningCenter
            }
            tap("Pause")
            await("commandes après pause") { !controller.controls.value.running }
            val paused = controller.stats.value.values
            tap("Couleur")
            await("retour au monochrome") { controller.controls.value.settings.display == DisplayMode.MONOCHROME }
            assertEquals(paused, controller.stats.value.values)

            tap("Statistiques")
            node("Itérations globales")
            scrollTo("Cases actives selon les itérations")
            scrollTo("Répartition")
            tap("Répartition")
            scrollTo("Répartition des ${paused.activeCells} cases actives")
            scrollTo("Cases visitées")
            tap("Cases visitées")
            scrollTo("Cases visitées selon les itérations")
            tap("Fermer")

            tap("Lecture")
            await("reprise avant interruption") { controller.stats.value.values.iterations > paused.iterations }
            scenario.moveToState(Lifecycle.State.CREATED)
            await("pause de cycle de vie") { !controller.controls.value.running }
            val interrupted = controller.stats.value.values
            scenario.moveToState(Lifecycle.State.RESUMED)
            node("Lecture")
            assertEquals(interrupted, controller.stats.value.values)

            val colony = LangtonPresets.all.single { it.mice.size == 10 }
            controller.load(colony)
            controller.display(DisplayMode.COLOR)
            controller.grid(GridMode.HIDDEN)
            controller.zoom(6.5 / controller.frame.value.camera.pixelsPerCell)
            controller.step()
            await("traces au faible zoom") {
                controller.stats.value.values.activeCells == 10 && controller.frame.value.camera.pixelsPerCell < 8 &&
                    cellColors(controller.frame.value.camera, colony.mice.take(4)) ==
                    listOf(Color.BLACK, 0xFFEF4444.toInt(), 0xFF1D4ED8.toInt(), 0xFF15803D.toInt())
            }
        }
    }

    private fun panFarFromOrigin(controller: LangtonController) {
        val zoom = controller.frame.value.camera.pixelsPerCell
        controller.transform(2_000 * zoom, 1_500 * zoom, 1.0, 0.0, 0.0)
        await("grille déplacée loin de l’origine") {
            val camera = controller.frame.value.camera
            abs(camera.centerX) > 1_000 && abs(camera.centerY) > 1_000
        }
    }

    private fun cellColors(camera: Camera, mice: List<MouseStart>): List<Int> {
        val box = bounds("Grille de Langton")
        val viewport = Viewport(box.width().toDouble(), box.height().toDouble())
        val bitmap = automation.takeScreenshot() ?: return emptyList()
        try {
            return mice.map { mouse ->
                val point = camera.worldToScreen(WorldPoint(x(mouse.cell) + .5, y(mouse.cell) + .5), viewport)
                bitmap.getPixel(box.left + point.x.toInt(), box.top + point.y.toInt())
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun tapCanvas() {
        val box = bounds("Grille de Langton")
        val time = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, box.centerX(), box.centerY(), time)
        touch(MotionEvent.ACTION_UP, box.centerX(), box.centerY(), time)
    }

    private fun tap(label: String) {
        val box = bounds(label)
        val time = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, box.centerX(), box.centerY(), time)
        touch(MotionEvent.ACTION_UP, box.centerX(), box.centerY(), time)
    }

    private fun swipe(x: Int, y: Int, endX: Int, endY: Int) {
        val time = SystemClock.uptimeMillis()
        touch(MotionEvent.ACTION_DOWN, x, y, time)
        for (i in 1..8) {
            SystemClock.sleep(15)
            touch(MotionEvent.ACTION_MOVE, x + (endX - x) * i / 8, y + (endY - y) * i / 8, time)
        }
        touch(MotionEvent.ACTION_UP, endX, endY, time)
    }

    private fun touch(action: Int, x: Int, y: Int, time: Long) {
        val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
        try {
            instrumentation.sendPointerSync(event)
        } finally {
            event.recycle()
        }
    }

    private fun centerIsInk(): Boolean {
        val bounds = bounds("Grille de Langton")
        return hasInk(bounds.centerX() - 2, bounds.centerY() - 2, 5)
    }

    private fun hasInkAwayFromCenter(): Boolean {
        val bounds = bounds("Grille de Langton")
        return hasInk(bounds.centerX() + 30, bounds.centerY() + 30, 30)
    }

    private fun hasInk(x: Int, y: Int, side: Int): Boolean {
        val bitmap = automation.takeScreenshot() ?: return false
        try {
            return (y until y + side).any { row -> (x until x + side).any { bitmap.getPixel(it, row) != Color.WHITE } }
        } finally {
            bitmap.recycle()
        }
    }

    private fun scrollTo(label: String) {
        for (direction in listOf(1, -1)) {
            repeat(5) {
                if (search(automation.rootInActiveWindow, label) != null) return
                val window = Rect().also { automation.rootInActiveWindow?.getBoundsInScreen(it) }
                swipe(window.centerX(), window.centerY() + 120 * direction, window.centerX(), window.centerY() - 120 * direction)
                SystemClock.sleep(200)
            }
        }
        node(label)
    }

    private fun bounds(label: String): Rect = Rect().also { node(label).getBoundsInScreen(it) }

    private fun node(label: String): AccessibilityNodeInfo {
        var result: AccessibilityNodeInfo? = null
        await("commande « $label »") {
            result = search(automation.rootInActiveWindow, label)
            result != null
        }
        return requireNotNull(result)
    }

    private fun search(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isVisibleToUser && (node.text?.toString() == label || node.contentDescription?.toString() == label)) return node
        for (i in 0 until node.childCount) {
            search(node.getChild(i), label)?.let { return it }
        }
        return null
    }

    private fun await(label: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            SystemClock.sleep(40)
        }
        assertTrue("Délai dépassé — $label", condition())
    }
}
