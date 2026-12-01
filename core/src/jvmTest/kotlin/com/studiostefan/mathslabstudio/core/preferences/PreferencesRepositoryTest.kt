package com.studiostefan.mathslabstudio.core.preferences

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferencesRepositoryTest {
    @Serializable
    data class Sample(val enabled: Boolean)

    private class MemoryStore : PreferenceStore {
        var stored: String? = null
        override suspend fun read(): String? = stored
        override suspend fun write(serialized: String) { stored = serialized }
    }

    @Test
    fun writesAndReloadsVersionedPreferences() = runBlocking {
        val store = MemoryStore()
        val codec = VersionedPreferencesCodec(1)
        val serializer = serializer<Sample>()
        val repository = PreferencesRepository(store, codec, serializer, serializer, Sample(false))

        repository.update(Sample(true))
        assertEquals(Sample(true), repository.value.value)

        val reloaded = PreferencesRepository(store, codec, serializer, serializer, Sample(false))
        assertEquals(Sample(true), reloaded.load())
        assertEquals(Sample(true), reloaded.value.value)
    }
}
