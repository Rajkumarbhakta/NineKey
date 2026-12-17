package com.rkexus.ninekey.bridge

import java.io.File

/** How a game's art is redrawn at 3× when it loads (game settings > HD graphics). */
sealed interface HdGraphics {
    /** The game's own art. */
    data object Off : HdGraphics

    /** Upscaled with ScaleFX: smoother edges made of the game's own colours. */
    data object PixelArt : HdGraphics

    /** Redrawn by the AI model built into NineKey, on the phone's GPU; saved, so only the first start takes time. */
    data object Ai : HdGraphics

    /**
     * Redrawn by a downloaded AI model ([AiModel.id], Settings > Storage), the same way as [Ai]
     * but bigger and slower. Without its model on the phone a game uses [Ai].
     */
    data class AiModelChoice(val id: String) : HdGraphics
}

/**
 * HD graphics is on for a game while this file is in its settings folder: empty for
 * [HdGraphics.PixelArt] (as before AI HD), "ai" for [HdGraphics.Ai], "ai:<model id>" for
 * [HdGraphics.AiModelChoice]. A file (not the core's config) because the game's process reads
 * it the moment it starts, before the core loads anything, and the core's config has no place
 * for it.
 */
internal fun hdGraphicsFile(configDir: File) = File(configDir, "ninekey-hd")

internal fun readHdGraphics(configDir: File): HdGraphics {
    val file = hdGraphicsFile(configDir)
    if (!file.isFile) return HdGraphics.Off
    val text = runCatching { file.readText().trim() }.getOrDefault("")
    return when {
        text == AI -> HdGraphics.Ai
        text.startsWith(AI_MODEL_PREFIX) && text.length > AI_MODEL_PREFIX.length ->
            HdGraphics.AiModelChoice(text.removePrefix(AI_MODEL_PREFIX))
        else -> HdGraphics.PixelArt
    }
}

internal fun writeHdGraphics(configDir: File, hd: HdGraphics) {
    val file = hdGraphicsFile(configDir)
    when (hd) {
        HdGraphics.Off -> file.delete()
        HdGraphics.PixelArt -> file.writeText("")
        HdGraphics.Ai -> file.writeText(AI)
        is HdGraphics.AiModelChoice -> file.writeText(AI_MODEL_PREFIX + hd.id)
    }
}

private const val AI = "ai"
private const val AI_MODEL_PREFIX = "ai:"
