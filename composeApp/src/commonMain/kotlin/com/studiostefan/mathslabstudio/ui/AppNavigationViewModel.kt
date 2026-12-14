package com.studiostefan.mathslabstudio.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppDestination { Home, Life, Langton, Settings }

data class AppNavigationState(val backStack: List<AppDestination> = listOf(AppDestination.Home)) {
    init { require(backStack.isNotEmpty()) }

    val currentDestination: AppDestination get() = backStack.last()
    val canNavigateBack: Boolean get() = backStack.size > 1
}

sealed interface AppNavigationAction {
    data object OpenLife : AppNavigationAction
    data object OpenLangton : AppNavigationAction
    data object OpenSettings : AppNavigationAction
    data object Back : AppNavigationAction
}

/** Single source of truth for the ML00 screen stack. */
class AppNavigationViewModel {
    private val mutableState = MutableStateFlow(AppNavigationState())
    val state: StateFlow<AppNavigationState> = mutableState.asStateFlow()

    fun onAction(action: AppNavigationAction) {
        mutableState.update { current ->
            when (action) {
                AppNavigationAction.OpenLife -> current.push(AppDestination.Life)
                AppNavigationAction.OpenLangton -> current.push(AppDestination.Langton)
                AppNavigationAction.OpenSettings -> current.push(AppDestination.Settings)
                AppNavigationAction.Back -> if (current.canNavigateBack) {
                    AppNavigationState(current.backStack.dropLast(1))
                } else current
            }
        }
    }

    private fun AppNavigationState.push(destination: AppDestination): AppNavigationState =
        if (currentDestination == destination) this else AppNavigationState(backStack + destination)
}
