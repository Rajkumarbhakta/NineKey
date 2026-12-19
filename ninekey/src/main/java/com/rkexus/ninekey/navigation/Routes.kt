package com.rkexus.ninekey.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Top-level tabs
@Serializable data object LibraryRoute : NavKey
@Serializable data object FavouritesRoute : NavKey
@Serializable data object SettingsRoute : NavKey

// Inside the Library tab
@Serializable data object SearchRoute : NavKey

/** A game couldn't start or stopped while playing (design 18); fields from the bridge's GameFailure. */
@Serializable
data class GameProblemRoute(
    val key: String,
    val title: String,
    val started: Boolean,
    val problem: String,
    val summary: String,
    val details: String,
) : NavKey

// Inside the Settings tab
@Serializable data object LicencesRoute : NavKey

/** Download and delete the optional AI HD models. */
@Serializable data object AiModelsRoute : NavKey

/** One licence's full text; [asset] is its path in the app's assets. */
@Serializable data class LicenceTextRoute(val title: String, val asset: String) : NavKey

val TopLevelRoutes: Set<NavKey> = setOf(LibraryRoute, FavouritesRoute, SettingsRoute)

/** One game's page; [key] is the bridge's game key. */
@Serializable data class GameDetailsRoute(val key: String) : NavKey

/** Design 12 for one game, opened from its page; [iconPath] fills the preview where the game sits. */
@Serializable data class KeypadEditorRoute(val key: String, val iconPath: String?) : NavKey

/** Designs 02, 03: the running import and its result; covers the bottom bar. */
@Serializable data object ImportRoute : NavKey
