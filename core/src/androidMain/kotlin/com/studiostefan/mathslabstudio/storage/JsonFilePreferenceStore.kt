package com.studiostefan.mathslabstudio.storage

import android.content.Context
import android.system.Os
import com.studiostefan.mathslabstudio.core.preferences.PreferenceStore
import java.io.File
import java.io.FileOutputStream

/** Private local JSON storage. A temp file is synced before replacing preferences.json. */
class JsonFilePreferenceStore(context: Context) : PreferenceStore {
    private val file = File(context.filesDir, FILE_NAME)
    private val temporaryFile = File(context.filesDir, "$FILE_NAME.tmp")

    override suspend fun read(): String? = synchronized(lock) {
        if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override suspend fun write(serialized: String) = synchronized(lock) {
        try {
            FileOutputStream(temporaryFile).use { output ->
                output.write(serialized.toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            Os.rename(temporaryFile.absolutePath, file.absolutePath)
        } catch (error: Exception) {
            temporaryFile.delete()
            throw error
        }
    }

    private companion object {
        const val FILE_NAME = "preferences.json"
        val lock = Any()
    }
}
