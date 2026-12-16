package com.rkexus.ninekey.bridge

/** One-tap looks for a game. Presets only change the picture (scaling and smoothing). */
enum class Preset {
    /** Sharp when a whole-number scale fills most of the screen, otherwise Smooth. */
    Auto,

    /** Biggest whole-number scale, no smoothing: crisp pixels, maybe thin borders. */
    Sharp,

    /** Fit to screen with smoothing. */
    Smooth,

    /** Fit to screen, no smoothing (the core's default look). */
    Original,

    /** The settings were changed by hand and match no preset. */
    Custom,
}

enum class Scaling {
    /** As big as fits, keeping the shape. */
    Fit,

    /** The biggest whole-number scale that fits (2×, 3×, 4×…), so every pixel is the same size. */
    WholeNumber,

    /** Fill the whole screen, ignoring the shape. */
    Stretch,

    /** The game's own pixel size, no scaling. */
    OriginalSize,
}

/** A game's settings as NineKey shows them in the settings sheet. */
data class GameSettings(
    val preset: Preset,
    val scaling: Scaling,
    /** Soften the edges of the pixels (the core's basic filter for now). */
    val smoothing: Boolean,
    /** Short buzz on key press. */
    val vibration: Boolean,
    /** The whole-number scale used on this phone, e.g. 4. */
    val wholeScale: Int,
    /** How many times bigger the game's screen is when fitted to this phone's screen, e.g. 4.5. */
    val fitScale: Float,
    /** What [Preset.Auto] picks for this game on this phone: [Preset.Sharp] or [Preset.Smooth]. */
    val autoPicks: Preset,
)
