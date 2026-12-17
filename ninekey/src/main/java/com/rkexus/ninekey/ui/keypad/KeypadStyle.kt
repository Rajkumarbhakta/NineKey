package com.rkexus.ninekey.ui.keypad

import androidx.compose.runtime.staticCompositionLocalOf
import com.rkexus.ninekey.bridge.AppSettings

/**
 * How NineKey's keypad is drawn (App settings > Controls): [highContrast] keys are black with
 * white outlines and always fully opaque; [textScale] sizes the labels (1, 1.25 or 1.5).
 */
data class KeypadStyle(val highContrast: Boolean = false, val textScale: Float = 1f) {
    /** At the bigger sizes the letters under the numbers are left out so the number fits. */
    val showLetters: Boolean get() = textScale <= 1f
}

val LocalKeypadStyle = staticCompositionLocalOf { KeypadStyle() }

fun AppSettings.keypadStyle() = KeypadStyle(highContrastKeypad, keypadTextSize.scale)

/** A key's opacity: its own, except that high-contrast keys are always fully opaque. */
fun KeypadStyle.opacity(own: Float) = if (highContrast) 1f else own
