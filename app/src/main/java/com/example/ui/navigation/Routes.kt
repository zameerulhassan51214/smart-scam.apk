package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data class DocumentRoute(val documentId: Long)

@Serializable
data object SettingsRoute
