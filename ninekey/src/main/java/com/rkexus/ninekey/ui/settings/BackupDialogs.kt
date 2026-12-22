package com.rkexus.ninekey.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.rkexus.ninekey.bridge.BackupInfo
import com.rkexus.ninekey.bridge.BackupProblem
import com.rkexus.ninekey.bridge.BackupSource
import com.rkexus.ninekey.bridge.BackupTask
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/**
 * What a backup export or import shows over App settings: progress while it runs, the
 * import's confirmation, a problem, or a snackbar when it's done.
 */
@Composable
fun BackupDialogs(task: BackupTask?, onImport: () -> Unit, onClear: () -> Unit) {
    val snackbar = LocalSnackbarHostState.current
    // Outlives the task: clearing it ends the effect below, but not the snackbar.
    val scope = rememberCoroutineScope()
    when (task) {
        is BackupTask.Exporting -> ProgressDialog("Exporting backup", task.progress)
        BackupTask.Reading -> ProgressDialog("Reading backup", null)
        is BackupTask.Importing -> ProgressDialog("Importing backup", task.progress)
        is BackupTask.Ready -> ConfirmImportDialog(task.info, onImport = onImport, onCancel = onClear)
        is BackupTask.Failed -> AlertDialog(
            onDismissRequest = onClear,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(NineKeyIcons.AlertCircle, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(if (task.export) "Couldn’t export" else "Couldn’t import") },
            text = { Text(problemText(task.problem, task.export)) },
            confirmButton = { TextButton(onClick = onClear) { Text("OK") } },
        )
        is BackupTask.Exported, is BackupTask.Imported -> LaunchedEffect(task) {
            val text = doneText(task)
            onClear()
            scope.launch { snackbar.showSnackbar(text) }
        }
        null -> Unit
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ProgressDialog(title: String, progress: Float?) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                if (progress == null) {
                    LinearWavyProgressIndicator(
                        trackColor = trackColor,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
                    )
                } else {
                    val percent = (progress * 100).toInt()
                    LinearWavyProgressIndicator(
                        progress = { progress },
                        trackColor = trackColor,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "$title: $percent %" },
                    )
                    Text("$percent %", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun ConfirmImportDialog(info: BackupInfo, onImport: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(NineKeyIcons.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Import this backup?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val from = when (info.source) {
                    BackupSource.NineKey -> "From NineKey"
                    BackupSource.J2meLoader -> "From J2ME Loader"
                }
                val made = info.createdAt?.let {
                    " · " + DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                        .format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
                }.orEmpty()
                Text(from + made, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when (info.games) {
                        0 -> "No games, only saves and settings."
                        1 -> "1 game, with its saves and settings."
                        else -> "${info.games} games, with their saves and settings."
                    },
                )
                if (info.replacing.size > 1 && info.replacing.size == info.games) {
                    Text("All of them are already in your library and will be replaced by the backup\u2019s copies.")
                } else if (info.replacing.isNotEmpty()) {
                    val names = info.replacing.take(NAMES_SHOWN).joinToString(", ") +
                        if (info.replacing.size > NAMES_SHOWN) " and ${info.replacing.size - NAMES_SHOWN} more" else ""
                    val already = if (info.replacing.size == 1) "1 is already in your library and will be replaced by the backup’s copy"
                    else "${info.replacing.size} are already in your library and will be replaced by the backup’s copies"
                    Text("$already: $names.")
                }
                Text(
                    when (info.source) {
                        BackupSource.NineKey -> "Favourites, time played, keypads and app settings come back too. Games that aren’t in the backup stay as they are."
                        BackupSource.J2meLoader -> "Games that aren’t in the backup stay as they are."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onImport) { Text("Import") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

private fun problemText(problem: BackupProblem, export: Boolean) = when (problem) {
    BackupProblem.NotABackup -> "This file isn’t a NineKey or J2ME Loader backup."
    BackupProblem.TooNew -> "This backup was made by a newer app version. Update NineKey and try again."
    BackupProblem.Damaged -> "This backup is damaged. Nothing in your library was changed."
    BackupProblem.NoSpace -> "There isn’t enough free space on your phone."
    BackupProblem.Unreadable -> "NineKey couldn’t read that file."
    BackupProblem.CantWrite ->
        if (export) "NineKey couldn’t save the backup there. Try another place." else "NineKey couldn’t write to its games folder."
}

private fun doneText(task: BackupTask): String = when (task) {
    is BackupTask.Exported -> if (task.games == 1) "Backup saved · 1 game" else "Backup saved · ${task.games} games"
    is BackupTask.Imported -> {
        val parts = listOfNotNull(
            task.added.takeIf { it > 0 }?.let { "$it added" },
            task.replaced.takeIf { it > 0 }?.let { "$it replaced" },
        )
        if (parts.isEmpty()) "Backup imported" else "Backup imported · " + parts.joinToString(", ")
    }
    else -> ""
}

private const val NAMES_SHOWN = 5
