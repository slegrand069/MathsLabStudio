package com.studiostefan.mathslabstudio.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.studiostefan.mathslabstudio.langton.AndroidLangtonStore
import com.studiostefan.mathslabstudio.langton.Direction
import com.studiostefan.mathslabstudio.langton.DisplayMode
import com.studiostefan.mathslabstudio.langton.GridMode
import com.studiostefan.mathslabstudio.langton.HistoryPoint
import com.studiostefan.mathslabstudio.langton.LangtonConfigCodec
import com.studiostefan.mathslabstudio.langton.LangtonController
import com.studiostefan.mathslabstudio.langton.LangtonEngine
import com.studiostefan.mathslabstudio.langton.LangtonLibrary
import com.studiostefan.mathslabstudio.langton.LangtonPresets
import com.studiostefan.mathslabstudio.langton.LangtonSession
import com.studiostefan.mathslabstudio.langton.LangtonSettings
import com.studiostefan.mathslabstudio.langton.MouseColor
import com.studiostefan.mathslabstudio.langton.MouseStart
import com.studiostefan.mathslabstudio.life.camera.Camera
import com.studiostefan.mathslabstudio.life.model.CellCoordinates.pack
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@RunWith(AndroidJUnit4::class)
class LangtonStorageTest {
    @Test
    fun restoresTheExactCheckpointIncludingDeletedOwnersAndRandomInitialState() = runBlocking {
        withStore { directory, store ->
            val initial = LangtonPresets.random(48, 36, 40, 81, 5)
            val engine = LangtonEngine(initial)
            repeat(3000) { engine.step() }
            engine.placeMouse(2, pack(10000, 10000))
            engine.orientMouse(2, Direction.S)
            engine.step()
            engine.removeMouse(2)
            engine.addMouse(pack(-9000, 9000), Direction.N)
            val settings = LangtonSettings(Camera(-25.5, 490.25, 30.0), DisplayMode.COLOR, GridMode.HIDDEN, 118, true)
            store.writeSession(LangtonSession(engine, settings))

            // An uncommitted replacement cannot hide the last complete checkpoint.
            File(directory, "langton-session.gz.tmp").writeText("écriture interrompue")
            val restored = requireNotNull(AndroidLangtonStore(context(), directory).readSession(BUDGET))
            assertEquals(settings, restored.settings)
            assertEquals(initial, restored.engine.initialConfiguration)
            assertEquals(engine.statistics(), restored.engine.statistics())
            assertEquals(engine.progress(), restored.engine.progress())
            assertEquals(engine.chartHistory(), restored.engine.chartHistory())
            assertEquals(cells(engine), cells(restored.engine))
            assertEquals(visited(engine), visited(restored.engine))
            assertEquals(2L, restored.engine.ownerAt(pack(10000, 10000)))
            assertFalse(restored.engine.statistics().mice.first { it.id == 2L }.active)
            assertEquals(initial, restored.engine.reset().initialConfiguration)
            repeat(130) {
                engine.step()
                restored.engine.step()
            }
            assertEquals(engine.progress(), restored.engine.progress())
            assertEquals(cells(engine), cells(restored.engine))
        }
    }

    @Test
    fun legacyCheckpointKeepsTheOwnersAndCountersOfActiveAndDeletedMice() = runBlocking {
        withStore { directory, store ->
            val file = File(directory, "langton-session.gz")
            writeLegacyCheckpoint(file)
            val (engine, settings) = requireNotNull(store.readSession(BUDGET))
            assertEquals(LangtonSettings(Camera(120.0, -40.0, 17.0), DisplayMode.COLOR, GridMode.HIDDEN, 118, true), settings)
            assertEquals(listOf(MouseColor.BLACK, MouseColor.GREEN_LIGHT, MouseColor.GREEN_DARK),
                engine.initialConfiguration.mice.map { it.color })
            assertEquals(listOf(1L, 3L, 4L), engine.mousePositions().map { it.id })
            assertEquals(listOf(MouseColor.BLACK, MouseColor.GREEN_DARK, MouseColor.GREEN_LIGHT),
                engine.mousePositions().map { it.color })
            val deleted = engine.statistics().mice.single { !it.active }
            assertEquals(2L, deleted.id)
            assertEquals(MouseColor.GREEN_LIGHT, deleted.color)
            assertEquals(pack(9, 0), deleted.cell)
            assertEquals(1L, deleted.moves)
            assertEquals(1, deleted.attributed)
            assertEquals(2L, engine.ownerAt(pack(8, 0)))
            assertEquals(3L, engine.ownerAt(pack(20, 0)))
            assertEquals(listOf(HistoryPoint(0, 0, 3), HistoryPoint(1, 3, 6)), engine.chartHistory())

            store.writeSession(LangtonSession(engine, settings))
            val upgraded = requireNotNull(store.readSession(BUDGET))
            assertEquals(engine.progress(), upgraded.engine.progress())
            assertEquals(engine.initialConfiguration, upgraded.engine.initialConfiguration)
            assertEquals(cells(engine), cells(upgraded.engine))
            assertEquals(visited(engine), visited(upgraded.engine))
            val saved = GZIPInputStream(file.inputStream()).use { it.readBytes().decodeToString() }
            assertTrue(saved.contains("GREEN_LIGHT") && saved.contains("GREEN_DARK"))
            assertFalse(saved.contains("PINK"))

            upgraded.engine.placeMouse(4, pack(8, 0))
            upgraded.engine.orientMouse(4, Direction.N)
            upgraded.engine.step()
            val formerOwner = upgraded.engine.statistics().mice.single { it.id == 2L }
            assertEquals(1L, formerOwner.moves)
            assertEquals(0, formerOwner.attributed)
            assertEquals(1L, upgraded.engine.statistics().mice.single { it.id == 4L }.deactivations)
        }
    }

    @Test
    fun importCommitsAllEntriesOrLeavesTheStoredLibraryIntact() = runBlocking {
        withStore { directory, store ->
            val existing = LangtonLibrary().add(LangtonPresets.classic.copy(name = "Duel")).toggleFavorite("Duel")
            store.writeLibrary(existing)
            val controller = LangtonController(store, BUDGET)
            try {
                withTimeout(5_000) {
                    controller.controls.first { it.ready }
                    val valid = LangtonConfigCodec.encode(listOf(
                        LangtonPresets.all[1].copy(name = "Duel"),
                        LangtonPresets.classic.copy(name = "Duel", mice = listOf(MouseStart(0L, Direction.N, MouseColor.RED))),
                    ))
                    controller.importConfigurations { valid.replace("\"N\"", "\"Invalide\"") }
                    controller.controls.first { it.message?.contains("Configuration") == true }
                    assertEquals(existing.entries, AndroidLangtonStore(context(), directory).readLibrary().entries)
                    controller.importConfigurations { valid }
                    controller.controls.first { it.library.size == 3 }
                    val loaded = AndroidLangtonStore(context(), directory).readLibrary()
                    assertEquals(listOf("Duel", "Duel (2)", "Duel (3)"), loaded.entries.map { it.configuration.name })
                    assertTrue(loaded.find("Duel").favorite)
                    assertEquals(loaded.entries.map { it.configuration }, LangtonConfigCodec.decode(loaded.export()))
                }
            } finally {
                controller.close()
            }
        }
    }

    @Test
    fun controllerCanPauseTurboAndRestoreInPauseWithTheSameExactState() = runBlocking {
        withStore { directory, store ->
            val controller = LangtonController(store, BUDGET)
            try {
                withTimeout(10_000) {
                    controller.enter()
                    controller.controls.first { it.ready }
                    controller.turbo(true)
                    controller.play()
                    controller.stats.first { it.values.iterations > 1_000 && it.rate > 0 }
                    controller.display(DisplayMode.COLOR)
                    controller.controls.first { it.running && it.settings.display == DisplayMode.COLOR }
                    controller.pause()
                    controller.controls.first { !it.running }
                    val paused = controller.stats.value.values
                    while (store.readSession(BUDGET)?.engine?.iterations != paused.iterations) delay(20)
                    val checkpoint = requireNotNull(store.readSession(BUDGET))
                    assertEquals(paused, checkpoint.engine.statistics())
                    assertEquals(DisplayMode.COLOR, checkpoint.settings.display)
                    val next = LangtonController(AndroidLangtonStore(context(), directory), BUDGET)
                    try {
                        next.controls.first { it.ready }
                        assertFalse(next.controls.value.running)
                        assertEquals(paused, next.stats.value.values)
                        assertEquals(checkpoint.engine.chartHistory(), next.history.value)
                    } finally {
                        next.close()
                    }
                }
            } finally {
                controller.close()
            }
        }
    }

    /** V1 session after one step, followed by deletion and reuse of the old PINK color. */
    private fun writeLegacyCheckpoint(file: File) {
        DataOutputStream(GZIPOutputStream(file.outputStream())).use { out ->
            out.writeInt(0x4D4C4C53)
            out.writeInt(1)
            out.writeDouble(120.0)
            out.writeDouble(-40.0)
            out.writeDouble(17.0)
            out.writeUTF("COLOR")
            out.writeUTF("HIDDEN")
            out.writeInt(118)
            out.writeBoolean(true)

            val starts = listOf(0 to "BLACK", 8 to "PINK", 20 to "GREEN")
            out.writeUTF("Ancienne session")
            out.writeUTF("")
            out.writeInt(0)
            out.writeInt(starts.size)
            for ((x, color) in starts) {
                out.writeLong(pack(x, 0))
                out.writeUTF("N")
                out.writeUTF(color)
            }

            out.writeLong(1) // iterations
            out.writeLong(3) // moves
            out.writeLong(5) // next ID
            out.writeInt(4)
            val current = starts.map { (x, color) -> x + 1 to color } + (-10 to "PINK")
            current.forEachIndexed { index, (x, color) ->
                val moved = index < 3
                out.writeLong(index + 1L)
                out.writeLong(pack(x, if (moved) 0 else -10))
                out.writeUTF(if (moved) "E" else "W")
                out.writeUTF(color)
                out.writeBoolean(index != 1)
                out.writeLong(0) // left turns
                out.writeLong(if (moved) 1 else 0)
                out.writeInt(if (moved) 1 else 0)
            }

            out.writeLong(1) // sampling interval
            val history = listOf(HistoryPoint(0, 0, 3), HistoryPoint(1, 3, 6))
            out.writeInt(history.size)
            for (point in history) {
                out.writeLong(point.iteration)
                out.writeInt(point.active)
                out.writeInt(point.visited)
            }
            out.writeInt(starts.size)
            starts.forEachIndexed { index, (x, _) ->
                out.writeLong(pack(x, 0))
                out.writeLong(index + 1L)
            }
            out.writeInt(starts.size * 2)
            for ((x, _) in starts) {
                out.writeLong(pack(x, 0))
                out.writeLong(pack(x + 1, 0))
            }
        }
    }

    private fun context() = InstrumentationRegistry.getInstrumentation().targetContext

    private suspend fun withStore(test: suspend (File, AndroidLangtonStore) -> Unit) {
        val context = context()
        val path = Files.createTempDirectory(context.cacheDir.toPath(), "langton-test").toFile()
        try {
            test(path, AndroidLangtonStore(context, path))
        } finally {
            path.deleteRecursively()
        }
    }

    private fun cells(engine: LangtonEngine) = buildMap { engine.forEachCell { cell, owner -> put(cell, owner) } }
    private fun visited(engine: LangtonEngine) = buildSet { engine.forEachVisited { add(it) } }

    private companion object { const val BUDGET = 80_000_000L }
}
