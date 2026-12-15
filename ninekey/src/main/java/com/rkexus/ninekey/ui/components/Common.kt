package com.rkexus.ninekey.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.Game

/** Import entry points, owned by the activity (they need activity-result launchers). */
class ImportActions(val importFiles: () -> Unit, val importFolder: () -> Unit)

val LocalImportActions = staticCompositionLocalOf { ImportActions({}, {}) }
val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

/** Big screen title, e.g. "Library" (design: Space Grotesk 36/700, 20dp from the top). */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.headlineLarge, modifier = modifier)
}

/**
 * Grid tile: square art (radius 28) with the title and vendor under it.
 * Long-press toggles favourite until the Game details screen exists.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GameTile(
    game: Game,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .combinedClickable(
                role = Role.Button,
                onClickLabel = "Play ${game.title}",
                onLongClickLabel = if (game.isFavourite) "Remove from favourites" else "Add to favourites",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GameArt(
            iconPath = game.iconPath,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
        )
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                game.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (game.vendor.isNotBlank()) {
                Text(
                    game.vendor,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
