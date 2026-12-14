package com.studiostefan.mathslabstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.studiostefan.mathslabstudio.ui.AppNavigationAction
import com.studiostefan.mathslabstudio.ui.AppNavigationViewModel
import com.studiostefan.mathslabstudio.ui.MathsLabApp
import com.studiostefan.mathslabstudio.ui.theme.MathsLabTheme
import com.studiostefan.mathslabstudio.storage.JsonBinaryFavoriteRepository
import com.studiostefan.mathslabstudio.storage.JsonFilePreferenceStore
import com.studiostefan.mathslabstudio.core.preferences.PreferencesRepository
import com.studiostefan.mathslabstudio.core.preferences.VersionedPreferencesCodec
import com.studiostefan.mathslabstudio.ui.LifePreferences
import com.studiostefan.mathslabstudio.langton.readLangtonDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val langton get() = (application as MathsLabApplication).langton

    private val langtonImport = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val resolver = applicationContext.contentResolver
            langton.importConfigurations {
                withContext(Dispatchers.IO) {
                    requireNotNull(resolver.openInputStream(uri)) { "Impossible d’ouvrir le fichier sélectionné." }
                        .use(::readLangtonDocument)
                }
            }
        }
    }

    private val langtonExport = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val resolver = applicationContext.contentResolver
            langton.exportConfigurations { text ->
                withContext(Dispatchers.IO) {
                    requireNotNull(resolver.openOutputStream(uri, "wt")) { "Impossible d’écrire le fichier sélectionné." }
                        .use { it.write(text.encodeToByteArray()) }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val viewModel = remember { AppNavigationViewModel() }
            val preferenceStore = remember { JsonFilePreferenceStore(this@MainActivity) }
            val preferences = remember {
                PreferencesRepository(preferenceStore, VersionedPreferencesCodec(1), LifePreferences.serializer(), LifePreferences.serializer(), LifePreferences())
            }
            val favorites = remember { JsonBinaryFavoriteRepository(this@MainActivity) }
            val state by viewModel.state.collectAsState()
            BackHandler(enabled = state.canNavigateBack) {
                viewModel.onAction(AppNavigationAction.Back)
            }
            MathsLabTheme {
                MathsLabApp(
                    viewModel, favorites, preferences, langton,
                    importLangton = { langtonImport.launch(arrayOf("*/*")) },
                    exportLangton = { langtonExport.launch("configurations.langton.json") },
                )
            }
        }
    }

    override fun onPause() {
        langton.pause()
        super.onPause()
    }
}
