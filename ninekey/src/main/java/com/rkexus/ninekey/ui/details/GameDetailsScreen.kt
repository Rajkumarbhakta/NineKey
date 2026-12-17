package com.rkexus.ninekey.ui.details

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.Game
import com.rkexus.ninekey.bridge.GameDetails
import com.rkexus.ninekey.bridge.Preset
import com.rkexus.ninekey.ui.gamesettings.GameSettingsSheet
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.launch.LaunchSource
import com.rkexus.ninekey.ui.launch.LocalGameLauncher
import com.rkexus.ninekey.ui.launch.rememberLaunchSource
import com.rkexus.ninekey.ui.components.LocalAppActions
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.components.NineKeySnackbarHost
import com.rkexus.ninekey.ui.components.nineKeyTopAppBarColors
import com.rkexus.ninekey.ui.components.relativeTime
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import java.text.DateFormat
import java.util.Date

@Composable
fun GameDetailsScreen(
    key: String,
    onBack: () -> Unit,
    onEditKeypad: (Game) -> Unit,
    viewModel: GameDetailsViewModel = hiltViewModel<GameDetailsViewModel, GameDetailsViewModel.Factory>(
        key = key,
        creationCallback = { it.create(key) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preset by viewModel.preset.collectAsStateWithLifecycle()
    val internet by viewModel.internet.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val message by viewModel.messages.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbarHostState.current
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.messageShown() }
    }
    when (val s = state) {
        GameDetailsUiState.Loading -> Box(Modifier.fillMaxSize())
        GameDetailsUiState.Gone -> LaunchedEffect(Unit) { onBack() }
        is GameDetailsUiState.Content -> {
            val actions = LocalAppActions.current
            val launcher = LocalGameLauncher.current
            GameDetailsContent(
                game = s.game,
                details = s.details,
                preset = preset,
                internet = internet,
                onBack = onBack,
                onPlay = { from -> launcher.play(s.game, from) },
                onOpenSettings = { showSettings = true },
                onEditKeypad = { onEditKeypad(s.game) },
                onToggleFavourite = { viewModel.toggleFavourite(s.game) },
                onAddToHomeScreen = { viewModel.addToHomeScreen(s.game, actions.gameShortcutIntent(s.game.key)) },
                onRemove = { keepSaves ->
                    viewModel.remove(s.game, keepSaves)
                },
            )
            if (showSettings) {
                GameSettingsSheet(key = key, title = s.game.title, onDismiss = { showSettings = false })
            }
        }
    }
}

@Composable
fun GameDetailsContent(
    game: Game,
    details: GameDetails?,
    preset: Preset?,
    internet: Boolean = false,
    onBack: () -> Unit,
    onPlay: (from: LaunchSource?) -> Unit,
    onOpenSettings: () -> Unit,
    onEditKeypad: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onRemove: (keepSaves: Boolean) -> Unit,
) {
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            DetailsTopAppBar(
                favourite = game.isFavourite,
                scrollBehavior = scrollBehavior,
                onBack = onBack,
                onToggleFavourite = onToggleFavourite,
                onAddToHomeScreen = onAddToHomeScreen,
                onRemove = { confirmRemove = true },
            )
        },
        snackbarHost = { NineKeySnackbarHost() },
    ) { innerPadding ->
        DetailsBody(game, details, preset, internet, innerPadding, onPlay, onOpenSettings, onEditKeypad)
    }
    if (confirmRemove) {
        RemoveDialog(
            title = game.title,
            onDismiss = { confirmRemove = false },
            onConfirm = { keepSaves -> confirmRemove = false; onRemove(keepSaves) },
        )
    }
}

@Composable
private fun DetailsBody(
    game: Game,
    details: GameDetails?,
    preset: Preset?,
    internet: Boolean,
    contentPadding: PaddingValues,
    onPlay: (from: LaunchSource?) -> Unit,
    onOpenSettings: () -> Unit,
    onEditKeypad: () -> Unit,
) {
    // Play expands this cover into the Starting screen.
    val cover = rememberLaunchSource(corner = 48.dp, iconFraction = 0.5f)
    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
    ) {
        GameArt(
            game.iconPath,
            RoundedCornerShape(48.dp),
            Modifier.padding(top = 8.dp).size(184.dp).align(Alignment.CenterHorizontally).then(cover.modifier),
            iconFraction = 0.5f,
        )
        Text(
            game.title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        Text(
            metaLine(game, details),
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        PlayRow({ onPlay(cover.source()) }, onOpenSettings, Modifier.padding(top = 24.dp))
        StatsRow(game, preset, onOpenSettings, Modifier.padding(top = 16.dp))
        InfoCard(details, internet, onOpenSettings, onEditKeypad, Modifier.padding(top = 16.dp, bottom = 24.dp))
    }
}

private fun metaLine(game: Game, details: GameDetails?): String = buildList {
    if (game.vendor.isNotBlank()) add(game.vendor)
    if (game.version.isNotBlank()) add("v${game.version}")
    val w = details?.screenWidth
    val h = details?.screenHeight
    if (w != null && h != null) add("$w×$h")
    details?.profile?.let(::add)
}.joinToString(" · ")

/** Back · heart · ⋮ (Add to home screen, Remove game); no title, the page shows it large. */
@Composable
private fun DetailsTopAppBar(
    favourite: Boolean,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAddToHomeScreen: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    TopAppBar(
        title = {},
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back") }
        },
        colors = nineKeyTopAppBarColors(),
        scrollBehavior = scrollBehavior,
        actions = {
            IconButton(onClick = onToggleFavourite) {
                Icon(
                    if (favourite) NineKeyIcons.HeartFilled else NineKeyIcons.Heart,
                    contentDescription = if (favourite) "Remove from favourites" else "Add to favourites",
                    tint = if (favourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(NineKeyIcons.MoreVert, contentDescription = "More options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Add to home screen") },
                        leadingIcon = { Icon(NineKeyIcons.HomeAdd, contentDescription = null) },
                        onClick = { menu = false; onAddToHomeScreen() },
                    )
                    DropdownMenuItem(
                        text = { Text("Remove game") },
                        leadingIcon = { Icon(NineKeyIcons.Trash, contentDescription = null) },
                        onClick = { menu = false; onRemove() },
                    )
                }
            }
        },
    )
}

/** The hero action: a big Backlight Play pill, with the game settings beside it. */
@Composable
private fun PlayRow(onPlay: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onPlay,
            shape = CircleShape,
            modifier = Modifier.weight(1f).fillMaxSize(),
        ) {
            Icon(NineKeyIcons.Play, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.size(12.dp))
            Text("Play", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
        }
        Surface(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(NineKeyIcons.Filter, contentDescription = "Game settings", modifier = Modifier.size(28.dp))
            }
        }
    }
}

/** Time played stays hidden until it can be measured precisely. */
@Composable
private fun StatsRow(game: Game, preset: Preset?, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stat(playTime(game.playTimeMs), "Time played", Modifier.weight(1f))
        Stat(game.lastPlayedAt?.let(::relativeTime) ?: "Not yet", "Last played", Modifier.weight(1f))
        Stat(preset?.name ?: "…", "Preset", Modifier.weight(1f), onClick = onOpenSettings)
    }
}

/** "6h 20m", "42m", "<1m"; "0m" before the first play. */
private fun playTime(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        ms == 0L -> "0m"
        minutes < 1 -> "<1m"
        minutes < 60 -> "${minutes}m"
        else -> "${minutes / 60}h ${minutes % 60}m"
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(20.dp)
    val color = MaterialTheme.colorScheme.surfaceContainer
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = modifier) { StatText(value, label) }
    } else {
        Surface(shape = shape, color = color, modifier = modifier) { StatText(value, label) }
    }
}

@Composable
private fun StatText(value: String, label: String) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // Shrinks to fit at large font sizes ("Original", "Custom") instead of being cut off.
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 18.sp),
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoCard(details: GameDetails?, internet: Boolean, onOpenSettings: () -> Unit, onEditKeypad: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val file = details?.let {
        buildList {
            add(Formatter.formatShortFileSize(context, it.sizeBytes))
            it.importedAt?.let { at -> add("Imported " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(at))) }
        }.joinToString(" · ")
    } ?: "…"
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            InfoRow(NineKeyIcons.Keypad, "Controls", "Edit the on-screen keypad", onClick = onEditKeypad)
            InfoRow(
                NineKeyIcons.Globe, "Internet",
                if (internet) "On: this game can go online" else "Off: this game can’t go online",
                onClick = onOpenSettings,
            )
            InfoRow(NineKeyIcons.Info, "File", file)
            InfoRow(NineKeyIcons.Alert, "Compatibility", "Coming soon", enabled = false)
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, subtitle: String, enabled: Boolean = true, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) {
            Spacer(Modifier.weight(1f))
            Icon(NineKeyIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Design 15: removing never touches the file the user imported from. */
@Composable
private fun RemoveDialog(title: String, onDismiss: () -> Unit, onConfirm: (keepSaves: Boolean) -> Unit) {
    var keepSaves by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(NineKeyIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Remove $title?", textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("The game and its saved progress leave NineKey. The original file on your phone stays where it is.")
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = keepSaves, role = Role.Checkbox, onValueChange = { keepSaves = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = keepSaves, onCheckedChange = null)
                    Spacer(Modifier.size(12.dp))
                    Text("Keep saved progress", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                onClick = { onConfirm(keepSaves) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) { Text("Remove") }
        },
    )
}

private const val DISABLED_ALPHA = 0.38f
