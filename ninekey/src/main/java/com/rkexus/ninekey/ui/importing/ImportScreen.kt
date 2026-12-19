package com.rkexus.ninekey.ui.importing

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.ImportFile
import com.rkexus.ninekey.bridge.ImportRun
import com.rkexus.ninekey.bridge.ImportState
import com.rkexus.ninekey.bridge.SkipReason
import com.rkexus.ninekey.ui.components.GameArt
import com.rkexus.ninekey.ui.components.LocalAppActions
import com.rkexus.ninekey.ui.components.nineKeyTopAppBarColors
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlinx.coroutines.delay

/**
 * Designs 02 and 03: the running import, then its result. The import itself runs in the
 * bridge, so [onHide] (and Back) only leave the screen; X stops it.
 */
@Composable
fun ImportScreen(
    onHide: () -> Unit,
    onGoToLibrary: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel(),
) {
    val run by viewModel.run.collectAsStateWithLifecycle()
    val current = run
    // Process restarted, or the result was already closed: nothing to show here.
    LaunchedEffect(current == null) { if (current == null) onHide() }
    if (current == null) return

    // Shown once every file is done (a short beat so the last tick is seen).
    var showResult by rememberSaveable(current.id) { mutableStateOf(current.finished) }
    LaunchedEffect(current.id, current.finished) {
        if (current.finished && !showResult) {
            delay(RESULT_DELAY_MS)
            showResult = true
        }
    }

    val enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())
    val exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    AnimatedContent(
        targetState = showResult,
        transitionSpec = { enter togetherWith exit },
        label = "import",
    ) { result ->
        if (result) {
            val importMore = LocalAppActions.current.importFiles
            BackHandler { viewModel.clear(); onHide() }
            ImportResult(
                run = current,
                onClose = { viewModel.clear(); onHide() },
                onGoToLibrary = { viewModel.clear(); onGoToLibrary() },
                onImportMore = importMore,
            )
        } else {
            BackHandler(onBack = onHide)
            Importing(
                run = current,
                onStop = { viewModel.stop(); onHide() },
                onHide = onHide,
                onSeeResult = { showResult = true },
            )
        }
    }
}

private const val RESULT_DELAY_MS = 700L

/** Design 02. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Importing(run: ImportRun, onStop: () -> Unit, onHide: () -> Unit, onSeeResult: () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Importing", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)) },
                navigationIcon = {
                    IconButton(onClick = onStop) { Icon(NineKeyIcons.Close, contentDescription = "Cancel import") }
                },
                colors = nineKeyTopAppBarColors(),
            )
        },
        bottomBar = {
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilledTonalButton(
                    onClick = onHide,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text("Hide", style = MaterialTheme.typography.labelLarge) }
                Button(
                    onClick = onSeeResult,
                    enabled = run.finished,
                    modifier = Modifier.weight(1f).height(56.dp),
                ) { Text("See result", style = MaterialTheme.typography.labelLarge) }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val done = run.doneCount
                Text("$done of ${run.files.size}", style = MaterialTheme.typography.displayMedium)
                Text(
                    "Reading names and icons from each file. You can keep using the app.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearWavyProgressIndicator(
                    progress = { if (run.files.isEmpty()) 0f else done.toFloat() / run.files.size },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth().semantics {
                        contentDescription = "Import progress: $done of ${run.files.size} files"
                    },
                )
            }
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 28.dp)
                    .fillMaxWidth()
                    .weight(1f, fill = false),
            ) {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(run.files, key = { it.id }) { file -> FileRow(file) }
                }
            }
        }
    }
}

/** Design 02: file icon, name, "412 KB · Added", and a tick / loading shape / "Waiting". */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FileRow(file: ImportFile) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(NineKeyIcons.File, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(file.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val status = statusText(file.state)
            Text(
                listOfNotNull(file.sizeBytes?.let(::formatSize), status).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when (val state = file.state) {
            ImportState.Waiting -> Text("Waiting", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ImportState.Reading, ImportState.Converting -> LoadingIndicator(Modifier.size(28.dp))
            is ImportState.Installed, is ImportState.UsedWith ->
                Icon(NineKeyIcons.Check, contentDescription = "Imported", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            is ImportState.Skipped ->
                Icon(NineKeyIcons.Alert, contentDescription = "Skipped", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
            ImportState.Stopped -> Text("Stopped", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun statusText(state: ImportState): String? = when (state) {
    ImportState.Waiting -> null
    ImportState.Reading -> "Reading manifest"
    ImportState.Converting -> "Getting it ready"
    is ImportState.Installed -> if (state.updated) "Updated" else "Added"
    is ImportState.UsedWith -> "Used with ${state.jadName}"
    is ImportState.Skipped -> when (state.reason) {
        SkipReason.AlreadyInLibrary -> "Already in your library"
        else -> "Skipped"
    }
    ImportState.Stopped -> null
}

/** Design 03. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImportResult(run: ImportRun, onClose: () -> Unit, onGoToLibrary: () -> Unit, onImportMore: () -> Unit) {
    val added = run.addedCount
    val updated = run.updatedCount
    val anyGames = added + updated > 0
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onClose) { Icon(NineKeyIcons.Close, contentDescription = "Close") } },
                colors = nineKeyTopAppBarColors(),
            )
        },
        bottomBar = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(onClick = onGoToLibrary, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Go to library", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(onClick = onImportMore, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text("Import more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // The hero moment: a Backlight burst with a tick (an alert when nothing came in).
                Box(
                    Modifier
                        .size(140.dp)
                        .background(
                            if (anyGames) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            MaterialShapes.SoftBurst.toShape(),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (anyGames) NineKeyIcons.Check else NineKeyIcons.Alert,
                        contentDescription = null,
                        tint = if (anyGames) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(64.dp),
                    )
                }
                Text(
                    resultTitle(added, updated),
                    style = MaterialTheme.typography.headlineLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    resultText(added, updated, run.stopped),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (run.skipped.isNotEmpty()) SkippedCard(run.skipped, Modifier.padding(start = 16.dp, end = 16.dp, top = 28.dp))
            if (run.games.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp),
                ) {
                    items(run.games, key = { it.key }) { game ->
                        Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GameArt(game.iconPath, RoundedCornerShape(18.dp), Modifier.size(56.dp))
                            Text(
                                game.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Design 03: "1 file skipped" and why, for up to three files. */
@Composable
private fun SkippedCard(files: List<ImportFile>, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(40.dp).background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(NineKeyIcons.Alert, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (files.size == 1) "1 file skipped" else "${files.size} files skipped",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                files.take(MAX_REASONS).forEach { file ->
                    val reason = (file.state as ImportState.Skipped).reason
                    Text(reasonText(file.name, reason), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (files.size > MAX_REASONS) {
                    Text("and ${files.size - MAX_REASONS} more", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private const val MAX_REASONS = 3

private fun reasonText(name: String, reason: SkipReason) = when (reason) {
    SkipReason.NotAGame -> "$name isn’t a JAR or JAD file."
    SkipReason.AlreadyInLibrary -> "$name is already in your library."
    SkipReason.NeedsDownload -> "$name points to a download. Import the JAR file instead."
    SkipReason.MissingJar -> "$name needs its JAR file. Import both together, or just the JAR."
    SkipReason.Unreadable -> "$name couldn’t be read as a game."
}

private fun games(n: Int) = if (n == 1) "1 game" else "$n games"

private fun resultTitle(added: Int, updated: Int) = when {
    added > 0 -> "${games(added)} added"
    updated > 0 -> "${games(updated)} updated"
    else -> "No games added"
}

private fun resultText(added: Int, updated: Int, stopped: Boolean): String {
    val parts = buildList {
        when {
            added > 0 -> add(
                if (added == 1) "It’s in your library with its original icon. Default settings are ready."
                else "They’re in your library with their original icons. Default settings are ready for each one.",
            )
            updated > 0 -> add("Their saves, settings and keypad stay as they were.")
            else -> add("None of these files could be added.")
        }
        if (added > 0 && updated > 0) add("${games(updated)} already here got updated, keeping saves and settings.")
        if (stopped) add("The import was stopped before the rest.")
    }
    return parts.joinToString(" ")
}

/** "412 KB", "1.2 MB" as in design 02. */
internal fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${(bytes + 512) / 1024} KB"
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
