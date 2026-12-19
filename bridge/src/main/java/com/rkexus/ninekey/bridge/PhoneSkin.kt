package com.rkexus.ninekey.bridge

import java.io.File

/**
 * The handset NineKey draws around a game in portrait: a body behind the keypad and a strip
 * above the picture, with the keys taking the skin's colours. All art is NineKey's own and
 * brand-free; the drawing is in the app module, this only names the skins.
 */
enum class PhoneSkin(val id: String, val label: String) {
    /** No handset: the plain NineKey keypad on Night. */
    Off("", "Off"),
    Silver("silver", "Silver"),
    Graphite("graphite", "Graphite"),
    Ocean("ocean", "Ocean"),
    Coral("coral", "Coral");

    val isOn: Boolean get() = this != Off

    companion object {
        fun fromId(id: String): PhoneSkin = entries.firstOrNull { it.isOn && it.id == id.trim() } ?: Off
    }
}

/**
 * Room a skin keeps around the game's picture in portrait (dp): [SKIN_FOREHEAD_DP] above it, under the
 * menu strip, for the earpiece grille; and [SKIN_ASIDE_DP] on each side, for the handset's body and
 * the dark frame round the picture ([SKIN_BODY_MARGIN_DP] gap + the body's bezel + [SKIN_FRAME_PAD_DP]).
 */
const val SKIN_FOREHEAD_DP = 40
const val SKIN_ASIDE_DP = 32
const val SKIN_BODY_MARGIN_DP = 10
const val SKIN_FRAME_PAD_DP = 8

/** In landscape the handset wraps the picture closely: room above (earpiece) and below it, in dp. */
const val SKIN_LAND_ABOVE_DP = 30
const val SKIN_LAND_BELOW_DP = 22

/**
 * The skin is a file in the game's settings folder, not the core's config, for the same reason
 * as [hdGraphicsFile]: the game's process reads it. No file means no skin.
 */
internal fun skinFile(configDir: File) = File(configDir, "ninekey-skin")

internal fun readPhoneSkin(configDir: File): PhoneSkin {
    val file = skinFile(configDir)
    return if (file.isFile) PhoneSkin.fromId(file.readText()) else PhoneSkin.Off
}

internal fun writePhoneSkin(configDir: File, skin: PhoneSkin) {
    val file = skinFile(configDir)
    if (skin.isOn) {
        configDir.mkdirs()
        file.writeText(skin.id)
    } else {
        file.delete()
    }
}
