package com.studiostefan.mathslabstudio.core.preferences

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.SerializationStrategy

/** Keeps the current value in memory and persists every accepted update as versioned JSON. */
class PreferencesRepository<T>(
    private val store: PreferenceStore,
    private val codec: VersionedPreferencesCodec,
    private val serializer: SerializationStrategy<T>,
    private val deserializer: DeserializationStrategy<T>,
    initialValue: T,
) {
    private val mutableValue = MutableStateFlow(initialValue)
    val value: StateFlow<T> = mutableValue.asStateFlow()

    suspend fun load(): T {
        val saved = store.read()?.let { codec.decode(it, deserializer) } ?: mutableValue.value
        mutableValue.value = saved
        return saved
    }

    suspend fun update(value: T) {
        store.write(codec.encode(value, serializer))
        mutableValue.value = value
    }
}
