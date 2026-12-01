package com.studiostefan.mathslabstudio.storage

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class JsonFilePreferenceStoreTest {
    @Test
    fun persistsVersionedJsonInPrivatePreferencesFile() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File(context.filesDir, "preferences.json")
        file.delete()

        val firstStore = JsonFilePreferenceStore(context)
        val json = "{\"schemaVersion\":1,\"data\":{\"enabled\":true}}"
        firstStore.write(json)

        assertTrue(file.isFile)
        assertEquals(json, file.readText(Charsets.UTF_8))
        assertEquals(json, JsonFilePreferenceStore(context).read())
    }
}
