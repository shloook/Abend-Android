package com.bandpilot.app.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object AuthRoute : NavKey

@Serializable
data object HomeRoute : NavKey

@Serializable
data object RewardsRoute : NavKey

@Serializable
data object ProfileRoute : NavKey

@Serializable
data class WritingRoute(val promptId: String? = null) : NavKey

@Serializable
data class SpeakingRoute(val promptId: String? = null) : NavKey

@Serializable
data class ReportRoute(
    val attemptId: Long,
    val showPostFreeMockPaywall: Boolean = false
) : NavKey
