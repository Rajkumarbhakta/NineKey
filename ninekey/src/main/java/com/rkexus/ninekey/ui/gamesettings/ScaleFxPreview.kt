package com.rkexus.ninekey.ui.gamesettings

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.rkexus.ninekey.bridge.scaleFxUpscale as scaleFx

/** The settings preview's ScaleFX (the bridge's CPU version, 3×). */
internal fun scaleFxUpscale(src: ImageBitmap): ImageBitmap = scaleFx(src.asAndroidBitmap()).asImageBitmap()
