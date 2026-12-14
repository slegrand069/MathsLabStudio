package com.studiostefan.mathslabstudio.ui

import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.studiostefan.mathslabstudio.MainActivity
import com.studiostefan.mathslabstudio.core.favorites.FavoriteDraft
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import com.studiostefan.mathslabstudio.storage.JsonBinaryFavoriteRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LifeCompositionScreenTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun editsAtAllZoomLevelsAndComposesFavoritesBeforeExplicitPlayback() {
        val repository = JsonBinaryFavoriteRepository(instrumentation.targetContext)
        val blinker = runBlocking {
            repository.create(
                FavoriteDraft("! Recette Conway A", "", cameraCenterX = 37_000.0, cameraCenterY = 52_000.0, cameraPixelsPerCell = 24.0),
                longArrayOf(pack(900, 600), pack(901, 600), pack(902, 600)),
            )
        }
        try {
            val corner = runBlocking {
                repository.create(
                    FavoriteDraft("! Recette Conway B", "", cameraCenterX = 50_000.0, cameraCenterY = 20_000.0, cameraPixelsPerCell = 32.0),
                    longArrayOf(pack(10, 10), pack(12, 11), pack(12, 12)),
                )
            }
            try {
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    val screen = Rect()
                    scenario.onActivity { it.window.decorView.getGlobalVisibleRect(screen) }
                    val x = screen.centerX()
                    val y = screen.centerY()
                    val offset = screen.width() / 4
                    tap("Jeu de la vie")
                    tap("Ouvrir le panneau d’édition")
                    tap("Cellule individuelle")
                    touch(x + offset, y)
                    node("1")
                    tap("Annuler la dernière intervention")
                    tap("Cellule individuelle")

                    repeat(14) { tap("Zoom arrière") }
                    node("×0,12")
                    swipe(x, y, x + offset, y + offset)
                    tap("Cellule individuelle")
                    touch(x - offset / 2, y)
                    node("1")
                    tap("Segment")
                    swipe(x + offset / 2, y, x + offset, y)
                    node((offset / 2 * 8 + 2).toString())
                    tap("Annuler la dernière intervention")
                    node("1")
                    tap("Annuler la dernière intervention")

                    insert(blinker.name)
                    node("3")
                    node("×0,12")
                    insert(blinker.name)
                    node("3")
                    node("Lecture")

                    repeat(21) { tap("Zoom avant") }
                    node("×128,0")
                    tap("Cellule individuelle")
                    touch(x, y)
                    node("2")
                    tap("Annuler la dernière intervention")
                    insert(corner.name)
                    node("5")
                    node("×128,0")
                    tap("Cellule individuelle")
                    repeat(6) { tap("Zoom arrière") }
                    val intermediateZoom = "×15,05"
                    node(intermediateZoom)
                    swipe(x, y, x + offset, y)
                    insert(blinker.name)
                    node("8")
                    node(intermediateZoom)
                    node("Lecture")
                    node("0")
                    tap("Choisir la vitesse")
                    tap("1 g/s")
                    tap("Lecture")
                    node("Pause")
                    node("1")
                }
            } finally {
                runBlocking { repository.delete(corner.id) }
            }
        } finally {
            runBlocking { repository.delete(blinker.id) }
        }
    }

    private fun insert(name: String) {
        val panel = Rect().also { node("Réduire le panneau").getBoundsInScreen(it) }
        val x = panel.centerX()
        val top = panel.centerY() + panel.height()
        val bottom = top + panel.height() * 4
        val needsScroll = find(instrumentation.uiAutomation.rootInActiveWindow, "Favoris") == null
        if (needsScroll) swipe(x, bottom, x, top)
        tap("Favoris")
        tap("Insérer $name")
        node("Zoom avant")
        if (needsScroll) swipe(x, top, x, bottom)
        node("Réduire le panneau")
    }

    private fun tap(label: String) {
        val bounds = Rect().also { node(label).getBoundsInScreen(it) }
        touch(bounds.centerX(), bounds.centerY())
    }

    private fun touch(x: Int, y: Int) {
        val start = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, x, y, start)
        inject(MotionEvent.ACTION_UP, x, y, start)
    }

    private fun swipe(x: Int, y: Int, endX: Int, endY: Int) {
        val start = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, x, y, start)
        for (i in 1..8) {
            SystemClock.sleep(20)
            inject(MotionEvent.ACTION_MOVE, x + (endX - x) * i / 8, y + (endY - y) * i / 8, start)
        }
        inject(MotionEvent.ACTION_UP, endX, endY, start)
    }

    private fun inject(action: Int, x: Int, y: Int, start: Long) {
        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x.toFloat(), y.toFloat(), 0)
        try {
            instrumentation.sendPointerSync(event)
        } finally {
            event.recycle()
        }
    }

    private fun node(label: String): AccessibilityNodeInfo {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        while (SystemClock.elapsedRealtime() < deadline) {
            find(instrumentation.uiAutomation.rootInActiveWindow, label)?.let { return it }
            SystemClock.sleep(25)
        }
        error("Élément introuvable — $label")
    }

    private fun find(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isVisibleToUser && (node.text?.toString() == label || node.contentDescription?.toString() == label)) return node
        for (index in 0 until node.childCount) {
            find(node.getChild(index), label)?.let { return it }
        }
        return null
    }
}
