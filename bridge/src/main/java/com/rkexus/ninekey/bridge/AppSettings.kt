package com.rkexus.ninekey.bridge

/** How dark NineKey's screens are. */
enum class AppTheme {
    /** NineKey's own dark colours (Night). */
    Dark,

    /** Pure black backgrounds, kinder to OLED screens and their batteries. */
    Black,
}

/** How the Library and Favourites show games. */
enum class LibraryView {
    /** Large tiles, two or more columns. */
    Grid,

    /** Rows like the Search results: icon, title, vendor · version. */
    List,
}

/**
 * App-wide settings (App settings screen). [defaultPreset] and [haptics] are the defaults for
 * every game whose own settings haven't been changed by hand; a game's own choice always wins.
 */
data class AppSettings(
    val theme: AppTheme = AppTheme.Dark,
    /** Wallpaper colours (Android 12+) instead of NineKey's palette. */
    val dynamicColor: Boolean = false,
    val defaultPreset: Preset = Preset.Auto,
    /** Short buzz on key press. */
    val haptics: Boolean = true,
    val libraryView: LibraryView = LibraryView.Grid,
)
