package com.studiostefan.mathslabstudio.core.preferences

import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.decodeFromJsonElement

@Serializable
data class VersionedPreferences(
    val schemaVersion: Int,
    val data: JsonElement,
)

class VersionedPreferencesCodec(
    private val currentSchemaVersion: Int,
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) {
    init { require(currentSchemaVersion > 0) }

    fun <T> encode(value: T, serializer: kotlinx.serialization.SerializationStrategy<T>): String =
        json.encodeToString(VersionedPreferences.serializer(), VersionedPreferences(currentSchemaVersion, json.encodeToJsonElement(serializer, value)))

    fun <T> decode(raw: String, deserializer: kotlinx.serialization.DeserializationStrategy<T>): T {
        val envelope = try {
            json.decodeFromString(VersionedPreferences.serializer(), raw)
        } catch (error: SerializationException) {
            throw InvalidPreferencesException("Préférences JSON invalides", error)
        }
        if (envelope.schemaVersion != currentSchemaVersion) {
            throw UnsupportedPreferencesVersionException(envelope.schemaVersion, currentSchemaVersion)
        }
        return try {
            json.decodeFromJsonElement(deserializer, envelope.data)
        } catch (error: SerializationException) {
            throw InvalidPreferencesException("Contenu des préférences invalide", error)
        }
    }
}

class UnsupportedPreferencesVersionException(val stored: Int, val supported: Int) :
    IllegalStateException("Version de préférences $stored non prise en charge (version actuelle : $supported)")

class InvalidPreferencesException(message: String, cause: Throwable) : IllegalArgumentException(message, cause)
