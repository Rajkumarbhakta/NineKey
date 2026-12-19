package com.rkexus.ninekey.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.AppTheme
import com.rkexus.ninekey.ui.keypad.LocalKeypadStyle
import com.rkexus.ninekey.ui.keypad.keypadStyle

/**
 * NineKey theme: dark only (with a pure-black option), Material 3 Expressive with spring motion.
 *
 * @param dynamicColor use wallpaper colours (Android 12+). Off by default so screenshots
 * stay on-brand (plan: "Dynamic colour offered as an option").
 * @param black pure black backgrounds instead of Night (kinder to OLED screens).
 */
@Composable
fun NineKeyTheme(
    dynamicColor: Boolean = false,
    black: Boolean = false,
    content: @Composable () -> Unit,
) {
    val base = if (dynamicColor && supportsDynamicColor) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        NineKeyDarkColorScheme
    }
    val colorScheme = if (black) {
        base.copy(background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black)
    } else {
        base
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = NineKeyTypography,
        shapes = NineKeyShapes,
        content = content,
    )
}

/** NineKey's theme as App settings ask for it. */
@Composable
fun NineKeyTheme(settings: AppSettings, content: @Composable () -> Unit) =
    NineKeyTheme(dynamicColor = settings.dynamicColor, black = settings.theme == AppTheme.Black) {
        CompositionLocalProvider(LocalKeypadStyle provides settings.keypadStyle(), content = content)
    }

/** Wallpaper colours need Android 12. */
val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
