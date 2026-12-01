package com.studiostefan.mathslabstudio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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

class MainActivity : ComponentActivity() {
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
                MathsLabApp(viewModel, favorites, preferences)
            }
        }
    }
}
