package com.studiostefan.mathslabstudio.storage

import android.content.Context
import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.graphics.Color
import com.studiostefan.mathslabstudio.core.favorites.FavoriteDraft
import com.studiostefan.mathslabstudio.core.preferences.PreferencesRepository
import com.studiostefan.mathslabstudio.core.preferences.VersionedPreferencesCodec
import com.studiostefan.mathslabstudio.life.model.CellCoordinates
import com.studiostefan.mathslabstudio.ui.LifePreferences
import com.studiostefan.mathslabstudio.ui.livingColor
import com.studiostefan.mathslabstudio.ui.toStoredArgbLong
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FavoritesAndLifePreferencesTest {
    @Test fun hybridFavoriteSurvivesRepositoryRecreationAndSupportsMetadataOperations() = runBlocking {
        val (context, isolated) = isolatedContext()
        try {
            val original = longArrayOf(CellCoordinates.pack(-9, 5), CellCoordinates.pack(0, 0), CellCoordinates.pack(27, -31))
            val first = JsonBinaryFavoriteRepository(context)
            val saved = first.create(FavoriteDraft("Planeur", "Essai", 128, 128, 5.0, 123456L, 1, -3.25, 8.5, 24.0), original)
            assertTrue(UUID.fromString(saved.id).toString() == saved.id)
            assertEquals(original.size, saved.populationCount)

            val reopened = JsonBinaryFavoriteRepository(context)
            assertEquals(listOf(saved), reopened.list())
            assertArrayEquals(original, reopened.population(saved.id))
            reopened.update(saved.copy(name = "Planeur renommé", description = "Description"))
            assertEquals("Planeur renommé", JsonBinaryFavoriteRepository(context).list().single().name)
            reopened.delete(saved.id)
            assertTrue(JsonBinaryFavoriteRepository(context).list().isEmpty())
        } finally { isolated.deleteRecursively() }
    }

    @Test fun lifePreferencesPersistColorPopulationDefaultsAndBrushRadii() = runBlocking {
        val (context, isolated) = isolatedContext()
        try {
            val first = PreferencesRepository(JsonFilePreferenceStore(context), VersionedPreferencesCodec(1), LifePreferences.serializer(), LifePreferences.serializer(), LifePreferences())
            val chosen = LifePreferences(0xFF1677CCL, 384, 192, 22.5, 7, 4)
            first.update(chosen)
            val reloaded = PreferencesRepository(JsonFilePreferenceStore(context), VersionedPreferencesCodec(1), LifePreferences.serializer(), LifePreferences.serializer(), LifePreferences())
            assertEquals(chosen, reloaded.load())
        } finally { isolated.deleteRecursively() }
    }

    @Test fun livingColorUsesPortableArgbAndRecoversFromPreviouslyPackedComposeValues() {
        val selected = Color(0xFF1677CC)
        assertEquals(0xFF1677CCL, selected.toStoredArgbLong())
        assertEquals(selected, LifePreferences(livingColorArgb = selected.toStoredArgbLong()).livingColor())
        assertEquals(Color(0xFF72E6B1), LifePreferences(livingColorArgb = Long.MIN_VALUE).livingColor())
    }

    private fun isolatedContext(): Pair<Context, File> {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(base.cacheDir, "lg012-test-${UUID.randomUUID()}").apply { check(mkdirs()) }
        return object : ContextWrapper(base) { override fun getFilesDir(): File = directory } to directory
    }
}
