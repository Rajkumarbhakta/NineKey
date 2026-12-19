package com.rkexus.ninekey.bridge

/** Where NineKey's shaders live, inside the core's shaders folder and in the bridge's assets. */
internal const val SHADER_FOLDER = "ninekey"
internal const val SHADER_ASSETS = "ninekey-shaders"
internal const val XBR_VERTEX = "$SHADER_FOLDER/xbr-lv2.vsh"
internal const val XBR_FRAGMENT = "$SHADER_FOLDER/xbr-lv2.fsh"

/** NineKey's own LCD and CRT screen looks; both read the game's scale on screen from u_setting.x like xBR. */
internal const val LOOK_VERTEX = "$SHADER_FOLDER/pixel.vsh"
internal const val LCD_FRAGMENT = "$SHADER_FOLDER/lcd.fsh"
internal const val CRT_FRAGMENT = "$SHADER_FOLDER/crt.fsh"

/**
 * ScaleFX's five passes, which NineKey's own renderer runs (assets, never copied to the core).
 * The marker is the plain shader a game's settings name so the renderer knows to run them;
 * on its own it draws the frame without a filter.
 */
internal const val SCALEFX_ASSETS = "ninekey-scalefx"
internal const val SCALEFX_MARKER_VERTEX = "$SHADER_FOLDER/scalefx.vsh"
internal const val SCALEFX_MARKER_FRAGMENT = "$SHADER_FOLDER/scalefx.fsh"
