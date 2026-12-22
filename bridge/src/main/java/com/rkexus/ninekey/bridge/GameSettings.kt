package com.rkexus.ninekey.bridge

/** One-tap looks for a game. Presets only change the picture (scaling and filter). */
enum class Preset {
    /** Sharp when a whole-number scale fills most of the screen, otherwise Smooth. */
    Auto,

    /** Biggest whole-number scale, no smoothing: crisp pixels, maybe thin borders. */
    Sharp,

    /** Fit to screen with the xBR filter (basic smoothing where xBR can't run). */
    Smooth,

    /** Fit to screen, no smoothing (the core's default look). */
    Original,

    /** The settings were changed by hand and match no preset. */
    Custom,
}

/** How the game's pixels are drawn when scaled up. */
enum class Filter {
    /** Crisp, square pixels. */
    None,

    /** The core's basic (bilinear) smoothing: soft, slightly blurry. */
    Smoothing,

    /** Hyllian's xBR-lv2 upscaling shader: rounds off jagged edges, keeps pixels crisp. */
    Xbr,

    /** Sp00kyFox's ScaleFX: smooth edges made only of the game's own colours (NineKey's renderer). */
    ScaleFx,

    /** NineKey's LCD look: a thin dark grid between the game's pixels, like a small handset display. */
    Lcd,

    /** NineKey's CRT look: bright scanlines with dark gaps and a little sideways blending. */
    Crt,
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

/** The size of the screen a game draws on, in the game's own pixels (what old phones called their resolution). */
data class ScreenSize(val width: Int, val height: Int) {
    /** Wider than tall: the game is turned to landscape. */
    val landscape: Boolean get() = width > height

    val label: String get() = "$width × $height"
}

/** A game's settings as NineKey shows them in the settings sheet. */
data class GameSettings(
    val preset: Preset,
    val scaling: Scaling,
    val filter: Filter,
    /** Whether [Filter.Xbr] and [Filter.ScaleFx] can run for this game (they need the core's OpenGL graphics mode). */
    val xbrAvailable: Boolean,
    /** Short buzz on key press. */
    val vibration: Boolean,
    /** The core's frame counter (frames drawn each second) in the game's top-left corner. */
    val showFrameRate: Boolean = false,
    /** HD graphics: how the game's art is redrawn at 3× as it loads. Takes effect when the game next starts. */
    val hdGraphics: HdGraphics = HdGraphics.Off,
    /** Whether the game may use the internet. Off for every game until the player turns it on. */
    val internet: Boolean = false,
    /** The handset drawn around the game in portrait; [PhoneSkin.Off] for none. Applies at once, also while playing. */
    val phoneSkin: PhoneSkin = PhoneSkin.Off,
    /** The whole-number scale used on this phone, e.g. 4. */
    val wholeScale: Int,
    /** How many times bigger the game's screen is when fitted to this phone's screen, e.g. 4.5. */
    val fitScale: Float,
    /** What [Preset.Auto] picks for this game on this phone: [Preset.Sharp] or [Preset.Smooth]. */
    val autoPicks: Preset,
    /** The game runs with compatibility mode's safe settings (shown as [Preset.Custom]). */
    val compatibilityMode: Boolean = false,
    /** The screen size the game draws on. It takes effect when the game next starts. */
    val screenSize: ScreenSize = ScreenSize(240, 320),
    /** The sizes to pick from: the old phone sizes and three taken from this phone's screen, plus the current one. */
    val screenSizes: List<ScreenSize> = emptyList(),
)
