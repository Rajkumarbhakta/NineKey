package com.rkexus.ninekey.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

/**
 * NineKey palette. Values come from docs/NineKey app design.html; the four brand
 * colours (Ink, Key, Backlight, Paper) are from the product plan.
 */
object NineKeyPalette {
    // Brand
    val Ink = Color(0xFF10221B)
    val Key = Color(0xFF2A4A3B)
    val Backlight = Color(0xFFC6F25E)
    val BacklightLight = Color(0xFFDDF79A)
    val Paper = Color(0xFFF3F1E7)

    // Surfaces, darkest to lightest
    val Night = Color(0xFF0B1611)
    val Surface1 = Color(0xFF132A21)
    val Surface2 = Color(0xFF173026)
    val Surface3 = Color(0xFF1E3B2E)
    val Surface4 = Color(0xFF26473A)
    val Outline = Color(0xFF4E6B5C)

    // Content
    val Text = Color(0xFFE6EEE7)
    val TextMuted = Color(0xFFA8B9AE)
    val OnKey = Color(0xFFD8EBD9)

    // Error
    val Error = Color(0xFFFFB4AB)
    val ErrorContainer = Color(0xFF5C1A16)
    val OnErrorContainer = Color(0xFFFFDAD6)
    val OnError = Color(0xFF690005)
}

/** NineKey is dark-only for v1 (decision 2026-12-16). */
internal val NineKeyDarkColorScheme = with(NineKeyPalette) {
    darkColorScheme(
        primary = Backlight,
        onPrimary = Ink,
        primaryContainer = Backlight,
        onPrimaryContainer = Ink,
        inversePrimary = Key,
        primaryFixed = BacklightLight,
        primaryFixedDim = Backlight,
        onPrimaryFixed = Ink,

        secondary = OnKey,
        onSecondary = Ink,
        secondaryContainer = Key,
        onSecondaryContainer = OnKey,

        tertiary = Paper,
        onTertiary = Ink,
        tertiaryContainer = Surface4,
        onTertiaryContainer = Paper,

        background = Night,
        onBackground = Text,
        surface = Night,
        onSurface = Text,
        surfaceVariant = Surface3,
        onSurfaceVariant = TextMuted,
        surfaceTint = Backlight,
        surfaceDim = Night,
        surfaceBright = Surface4,
        surfaceContainerLowest = Night,
        surfaceContainerLow = Surface1,
        surfaceContainer = Surface2,
        surfaceContainerHigh = Surface3,
        surfaceContainerHighest = Surface4,

        inverseSurface = Text,
        inverseOnSurface = Ink,

        outline = Outline,
        outlineVariant = Surface4,
        scrim = Color.Black,

        error = Error,
        onError = OnError,
        errorContainer = ErrorContainer,
        onErrorContainer = OnErrorContainer,
    )
}
