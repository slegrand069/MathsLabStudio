package com.studiostefan.mathslabstudio.core.preferences

import kotlinx.serialization.Serializable
import kotlinx.serialization.serializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class VersionedPreferencesCodecTest {
    @Serializable
    data class Sample(val darkMode: Boolean, val density: Int)

    private val codec = VersionedPreferencesCodec(currentSchemaVersion = 1)

    @Test
    fun roundTripsVersionedJson() {
        val input = Sample(darkMode = true, density = 2)
        val encoded = codec.encode(input, serializer<Sample>())
        assertEquals(input, codec.decode(encoded, serializer<Sample>()))
        kotlin.test.assertTrue(encoded.contains("\"schemaVersion\":1"))
    }

    @Test
    fun rejectsUnsupportedSchemaVersion() {
        val error = assertFailsWith<UnsupportedPreferencesVersionException> {
            codec.decode("{\"schemaVersion\":2,\"data\":{}}", serializer<Sample>())
        }
        assertEquals(2, error.stored)
    }
}
