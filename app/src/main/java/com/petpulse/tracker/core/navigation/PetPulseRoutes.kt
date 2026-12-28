package com.petpulse.tracker.core.navigation

import kotlinx.serialization.Serializable

@Serializable
data object MainShellRoute

@Serializable
data object ShowcaseRoute

@Serializable
data class AiChatRoute(
    val petUuid: String? = null,
    val threadUuid: String? = null
)

@Serializable
data class CalendarRoute(
    val petUuid: String? = null
)

@Serializable
data object NotificationSettingsRoute

@Serializable
data class SupportRoute(
    val openTicketsTab: Boolean = false
)
