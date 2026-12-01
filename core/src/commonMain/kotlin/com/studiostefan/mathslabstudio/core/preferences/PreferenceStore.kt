package com.studiostefan.mathslabstudio.core.preferences

/** Platform storage boundary; implementations live outside commonMain. */
interface PreferenceStore {
    suspend fun read(): String?
    suspend fun write(serialized: String)
}
