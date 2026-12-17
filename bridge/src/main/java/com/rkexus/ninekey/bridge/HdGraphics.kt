package com.rkexus.ninekey.bridge

import java.io.File

/** How a game's art is redrawn at 3× when it loads (game settings > HD graphics). */
enum class HdGraphics {
    /** The game's own art. */
    Off,

    /** Upscaled with ScaleFX: smoother edges made of the game's own colours. */
    PixelArt,

    /** Redrawn by an AI model on the phone's GPU; saved, so only the first start takes time. */
    Ai,
}

/**
 * HD graphics is on for a game while this file is in its settings folder: empty for
 * [HdGraphics.PixelArt] (as before AI HD), "ai" for [HdGraphics.Ai]. A file (not the core's
 * config) because the game's process reads it the moment it starts, before the core loads
 * anything, and the core's config has no place for it.
 */
internal fun hdGraphicsFile(configDir: File) = File(configDir, "ninekey-hd")

internal fun readHdGraphics(configDir: File): HdGraphics {
    val file = hdGraphicsFile(configDir)
    if (!file.isFile) return HdGraphics.Off
    val text = runCatching { file.readText().trim() }.getOrDefault("")
    return if (text == AI) HdGraphics.Ai else HdGraphics.PixelArt
}

internal fun writeHdGraphics(configDir: File, hd: HdGraphics) {
    val file = hdGraphicsFile(configDir)
    when (hd) {
        HdGraphics.Off -> file.delete()
        HdGraphics.PixelArt -> file.writeText("")
        HdGraphics.Ai -> file.writeText(AI)
    }
}

private const val AI = "ai"
