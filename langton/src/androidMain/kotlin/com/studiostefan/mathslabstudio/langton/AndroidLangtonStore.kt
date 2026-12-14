package com.studiostefan.mathslabstudio.langton

import android.content.Context
import android.system.Os
import com.studiostefan.mathslabstudio.life.camera.Camera
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.charset.CharacterCodingException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

class AndroidLangtonStore(context: Context, directory: File = context.filesDir) : LangtonStore {
    private val sessionFile = File(directory, "langton-session.gz")
    private val libraryFile = File(directory, "langton-library.json")

    override suspend fun readSession(memoryBudget: Long): LangtonSession? = withContext(Dispatchers.IO) {
        if (!sessionFile.exists()) return@withContext null
        sessionFile.inputStream().use { file ->
            DataInputStream(GZIPInputStream(file, BUFFER_SIZE).buffered(BUFFER_SIZE)).use {
                readSession(it, memoryBudget)
            }
        }
    }

    override suspend fun writeSession(session: LangtonSession) = withContext(Dispatchers.IO) {
        replaceAtomically(sessionFile) { temporary ->
            DataOutputStream(GZIPOutputStream(temporary.outputStream(), BUFFER_SIZE).buffered(BUFFER_SIZE)).use {
                writeSession(it, session)
            }
        }
    }

    override suspend fun readLibrary(): LangtonLibrary = withContext(Dispatchers.IO) {
        if (!libraryFile.exists()) return@withContext LangtonLibrary()
        val entries = libraryFile.inputStream().use { LangtonConfigCodec.decodeLibrary(readLangtonDocument(it)) }
        LangtonLibrary(entries)
    }

    override suspend fun writeLibrary(library: LangtonLibrary) = withContext(Dispatchers.IO) {
        val bytes = LangtonConfigCodec.encodeLibrary(library.entries).encodeToByteArray()
        replaceAtomically(libraryFile) { it.writeBytes(bytes) }
    }

    private fun replaceAtomically(file: File, write: (File) -> Unit) {
        val temporary = File(file.parentFile, "${file.name}.tmp")
        try {
            write(temporary)
            RandomAccessFile(temporary, "rw").use { it.fd.sync() }
            Os.rename(temporary.absolutePath, file.absolutePath)
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
    }

    private fun writeSession(out: DataOutputStream, session: LangtonSession) {
        out.writeInt(MAGIC)
        out.writeInt(VERSION)
        val (engine, settings) = session
        val camera = settings.camera
        out.writeDouble(camera.centerX)
        out.writeDouble(camera.centerY)
        out.writeDouble(camera.pixelsPerCell)
        out.writeUTF(settings.display.name)
        out.writeUTF(settings.grid.name)
        out.writeInt(settings.speed)
        out.writeBoolean(settings.turbo)

        val initial = engine.initialConfiguration
        out.writeUTF(initial.name)
        out.writeUTF(initial.description)
        out.writeInt(initial.cells.size)
        initial.cells.forEach(out::writeLong)
        out.writeInt(initial.mice.size)
        for (mouse in initial.mice) {
            out.writeLong(mouse.cell)
            out.writeUTF(mouse.direction.name)
            out.writeUTF(mouse.color.name)
        }

        val progress = engine.progress()
        out.writeLong(progress.iterations)
        out.writeLong(progress.moves)
        out.writeLong(progress.nextId)
        out.writeInt(progress.mice.size)
        for (mouse in progress.mice) {
            out.writeLong(mouse.id)
            out.writeLong(mouse.cell)
            out.writeUTF(mouse.direction.name)
            out.writeUTF(mouse.color.name)
            out.writeBoolean(mouse.active)
            out.writeLong(mouse.leftTurns)
            out.writeLong(mouse.rightTurns)
            out.writeInt(mouse.attributed)
        }
        out.writeLong(progress.historyInterval)
        out.writeInt(progress.history.size)
        for (point in progress.history) {
            out.writeLong(point.iteration)
            out.writeInt(point.active)
            out.writeInt(point.visited)
        }

        out.writeInt(engine.activeCellCount)
        engine.forEachCell { cell, owner -> out.writeLong(cell); out.writeLong(owner) }
        out.writeInt(engine.visitedCount)
        engine.forEachVisited(out::writeLong)
    }

    private fun readSession(input: DataInputStream, memoryBudget: Long): LangtonSession {
        require(input.readInt() == MAGIC && input.readInt() == VERSION) { "Session Langton incompatible." }
        val camera = Camera(input.readDouble(), input.readDouble(), input.readDouble())
        require(camera.pixelsPerCell in Camera.MIN_ZOOM..Camera.MAX_ZOOM)
        val settings = LangtonSettings(camera, DisplayMode.valueOf(input.readUTF()), GridMode.valueOf(input.readUTF()),
            input.readInt(), input.readBoolean())
        val name = input.readUTF()
        val description = input.readUTF()
        val initialCount = input.readInt()
        require(initialCount >= 0 && initialCount * 80L <= memoryBudget)
        val initialCells = buildSet {
            repeat(initialCount) { require(add(input.readLong())) }
        }
        val initialMice = List(input.count(1..MAX_MICE)) {
            MouseStart(input.readLong(), Direction.valueOf(input.readUTF()), MouseColor.fromStoredId(input.readUTF()))
        }
        val initial = LangtonConfiguration(name, description, initialCells, initialMice)

        val iterations = input.readLong()
        val moves = input.readLong()
        val nextId = input.readLong()
        val mouseCount = input.readInt()
        require(mouseCount > 0 && mouseCount * 320L + initialCount * 80L <= memoryBudget)
        val mice = List(mouseCount) {
            MouseStatistics(input.readLong(), input.readLong(), Direction.valueOf(input.readUTF()),
                MouseColor.fromStoredId(input.readUTF()), input.readBoolean(), input.readLong(), input.readLong(), input.readInt())
        }
        val interval = input.readLong()
        val history = List(input.count(1..LangtonHistory.CAPACITY)) {
            HistoryPoint(input.readLong(), input.readInt(), input.readInt())
        }
        val cells = sequence {
            repeat(input.count(0..Int.MAX_VALUE)) { yield(input.readLong() to input.readLong()) }
        }
        val visited = sequence {
            repeat(input.count(1..Int.MAX_VALUE)) { yield(input.readLong()) }
        }
        val progress = LangtonProgress(iterations, moves, nextId, mice, interval, history)
        val engine = LangtonEngine.restore(initial, progress, cells, visited, memoryBudget)
        require(input.read() == -1) { "Des données inattendues suivent la session." }
        return LangtonSession(engine, settings)
    }

    private fun DataInputStream.count(range: IntRange): Int = readInt().also { require(it in range) }

    private companion object {
        const val MAGIC = 0x4D4C4C53 // MLLS
        const val VERSION = 1
        const val BUFFER_SIZE = 64 * 1024
    }
}

fun readLangtonDocument(input: InputStream): String {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        require(result.size() + read <= LangtonConfigCodec.MAX_BYTES) { "Le fichier est limité à 6 Mio." }
        result.write(buffer, 0, read)
    }
    return try {
        result.toByteArray().decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        throw IllegalArgumentException("Le fichier doit être encodé en UTF-8.")
    }
}
