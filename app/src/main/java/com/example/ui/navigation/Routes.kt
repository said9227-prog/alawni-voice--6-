package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object VoiceAssistant : AppRoute
    @Serializable data object ModelManager : AppRoute
    @Serializable data object CommandManager : AppRoute
    @Serializable data object CommandHistory : AppRoute
    @Serializable data object Permissions : AppRoute
    @Serializable data object PerformanceMonitor : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object About : AppRoute
}
