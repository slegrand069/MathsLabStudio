package com.studiostefan.mathslabstudio.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.content.ContextWrapper
import kotlinx.coroutines.runBlocking
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class JsonFilePreferenceStoreTest {
    @Test
    fun persistsVersionedJsonInPrivatePreferencesFile() = runBlocking {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val isolated = File(base.cacheDir, "preferences-test-${UUID.randomUUID()}").apply { check(mkdirs()) }
        val context = object : ContextWrapper(base) { override fun getFilesDir(): File = isolated }
        try {
            val file = File(context.filesDir, "preferences.json")
            val firstStore = JsonFilePreferenceStore(context)
            val json = "{\"schemaVersion\":1,\"data\":{\"enabled\":true}}"
            firstStore.write(json)

            assertTrue(file.isFile)
            assertEquals(json, file.readText(Charsets.UTF_8))
            assertEquals(json, JsonFilePreferenceStore(context).read())
        } finally { isolated.deleteRecursively() }
    }
}
