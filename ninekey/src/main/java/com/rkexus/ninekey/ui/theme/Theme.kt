package com.rkexus.ninekey.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * NineKey theme: dark only, Material 3 Expressive with spring motion.
 *
 * @param dynamicColor use wallpaper colours (Android 12+). Off by default so screenshots
 * stay on-brand (plan: "Dynamic colour offered as an option").
 */
@Composable
fun NineKeyTheme(
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        NineKeyDarkColorScheme
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = NineKeyTypography,
        shapes = NineKeyShapes,
        content = content,
    )
}
