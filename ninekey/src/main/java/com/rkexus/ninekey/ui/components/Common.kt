package com.rkexus.ninekey.ui.components

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TwoRowsTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.Game

/** Things only the activity can do: pickers (activity-result launchers) and its own intents. */
class AppActions(
    val importFiles: () -> Unit,
    val importFolder: () -> Unit,
    /** Intent a home-screen shortcut uses to start the game with this key. */
    val gameShortcutIntent: (key: String) -> Intent,
)

val LocalAppActions = staticCompositionLocalOf { AppActions({}, {}, { Intent() }) }
val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

/**
 * Top app bar for the tab screens: the design's big title (Space Grotesk 36/700) when
 * expanded, shrinking to a small title bar as the content scrolls. Pass the same
 * [scrollBehavior] to the Scaffold's `Modifier.nestedScroll`.
 */
@Composable
fun NineKeyLargeTopAppBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TwoRowsTopAppBar(
        title = { expanded ->
            Text(
                title,
                style = if (expanded) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (expanded) Modifier.padding(bottom = 12.dp) else Modifier,
            )
        },
        actions = actions,
        expandedHeight = TopAppBarDefaults.LargeFlexibleAppBarWithoutSubtitleExpandedHeight,
        colors = nineKeyTopAppBarColors(),
        scrollBehavior = scrollBehavior,
    )
}

/** Night background at rest, a raised surface once content scrolls under the bar. */
@Composable
fun nineKeyTopAppBarColors(): TopAppBarColors = TopAppBarDefaults.topAppBarColors(
    containerColor = MaterialTheme.colorScheme.background,
    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
)

/** Snackbar slot for a screen's Scaffold, showing the app-wide snackbar state. */
@Composable
fun NineKeySnackbarHost() {
    SnackbarHost(LocalSnackbarHostState.current)
}

/** Grid tile: square art (radius 28) with the title and vendor under it. Opens Game details. */
@Composable
fun GameTile(
    game: Game,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.clickable(role = Role.Button, onClickLabel = "Open ${game.title}", onClick = onClick),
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

/** "Just now", "2 hrs ago", "Yesterday"… for a past time. */
fun relativeTime(epochMillis: Long): String =
    if (System.currentTimeMillis() - epochMillis < 60_000) "Just now" else android.text.format.DateUtils.getRelativeTimeSpanString(
        epochMillis,
        System.currentTimeMillis(),
        android.text.format.DateUtils.MINUTE_IN_MILLIS,
        android.text.format.DateUtils.FORMAT_ABBREV_RELATIVE,
    ).toString()
