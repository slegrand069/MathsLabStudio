package com.studiostefan.mathslabstudio.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationViewModelTest {
    @Test
    fun routesBothAutomataAndSettingsAndReturnsToHome() {
        val viewModel = AppNavigationViewModel()
        assertEquals(AppDestination.Home, viewModel.state.value.currentDestination)
        assertFalse(viewModel.state.value.canNavigateBack)

        viewModel.onAction(AppNavigationAction.OpenLife)
        assertEquals(AppDestination.Life, viewModel.state.value.currentDestination)
        assertTrue(viewModel.state.value.canNavigateBack)

        viewModel.onAction(AppNavigationAction.Back)
        viewModel.onAction(AppNavigationAction.OpenLangton)
        assertEquals(AppDestination.Langton, viewModel.state.value.currentDestination)
        assertTrue(viewModel.state.value.canNavigateBack)
        viewModel.onAction(AppNavigationAction.Back)
        viewModel.onAction(AppNavigationAction.OpenSettings)
        assertEquals(AppDestination.Settings, viewModel.state.value.currentDestination)
        viewModel.onAction(AppNavigationAction.Back)
        assertEquals(AppDestination.Home, viewModel.state.value.currentDestination)
        assertFalse(viewModel.state.value.canNavigateBack)
    }
}
