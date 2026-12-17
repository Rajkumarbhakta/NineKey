package com.rkexus.ninekey.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.icons.NineKeyIcons

/** Size and corner of the game's art on the Starting screen (design 09). */
val StartingArtSize = 120.dp
val StartingArtCorner = 36.dp
const val StartingArtIconFraction = 0.5f

/**
 * Design 09, "Starting a game". Drawn by the app while the game's process loads (the cover
 * expands into it) and then by the game screen until the game shows its first picture, so the
 * hand-over between the two can't be seen.
 *
 * @param background Transparent when the caller draws the background itself.
 * @param artPlaceholder when set, the art's place is left empty with this modifier on it, for a
 * caller that draws the art itself (moving in from the cover).
 * @param contentAlpha alpha of everything but the art and the background.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StartingScreen(
    title: String,
    iconPath: String?,
    showTip: Boolean,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.background,
    artPlaceholder: Modifier? = null,
    contentAlpha: () -> Float = { 1f },
) {
    // A Surface sets the content colour and keeps touches from reaching what's underneath.
    // The content colour is set here, not derived from the background, which may be Transparent.
    Surface(color = background, contentColor = MaterialTheme.colorScheme.onBackground, modifier = modifier.fillMaxSize()) {
        Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (artPlaceholder != null) {
                    Spacer(artPlaceholder.size(StartingArtSize))
                } else {
                    GameArt(iconPath, RoundedCornerShape(StartingArtCorner), Modifier.size(StartingArtSize), StartingArtIconFraction)
                }
                val fade = Modifier.graphicsLayer { alpha = contentAlpha() }
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = fade,
                )
                LoadingIndicator(color = MaterialTheme.colorScheme.primary, modifier = fade.size(56.dp))
                Text(
                    "Starting the game",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = fade,
                )
            }
            if (showTip) {
                // Fades in: the app's copy of this screen has no tip, so it mustn't pop in.
                val visible = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(
                    visibleState = visible,
                    enter = fadeIn(MaterialTheme.motionScheme.slowEffectsSpec()),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .widthIn(max = 480.dp)
                            .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
                    ) {
                        Row(
                            Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(NineKeyIcons.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                            Text(
                                "Tip: tap Menu at the top right to pause, take screenshots or edit the keypad.",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
