package com.rkexus.ninekey.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Top-level tabs
@Serializable data object LibraryRoute : NavKey
@Serializable data object FavouritesRoute : NavKey
@Serializable data object SettingsRoute : NavKey

// Inside the Library tab
@Serializable data object SearchRoute : NavKey

val TopLevelRoutes: Set<NavKey> = setOf(LibraryRoute, FavouritesRoute, SettingsRoute)

/** One game's page; [key] is the bridge's game key. */
@Serializable data class GameDetailsRoute(val key: String) : NavKey
