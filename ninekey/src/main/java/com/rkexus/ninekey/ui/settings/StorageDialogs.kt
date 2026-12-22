package com.rkexus.ninekey.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.StorageInfo
import com.rkexus.ninekey.bridge.StorageMove
import com.rkexus.ninekey.bridge.StoragePlace
import com.rkexus.ninekey.bridge.StorageProblem
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlinx.coroutines.launch

/** The Games folder row's subtitle: where games are kept, and how much they take. */
internal fun storageSummary(info: StorageInfo?): String = when {
    info == null -> "Phone storage"
    info.sdCardMissing -> "SD card not found · using phone storage"
    else -> "${placeName(info.current)} · ${storageSize(info.used)}"
}

/** Phone storage or SD card; picking the other one asks before moving everything there. */
@Composable
internal fun StoragePlaceDialog(info: StorageInfo, onPick: (StoragePlace) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Games folder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Where NineKey keeps your games, their saves and settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.selectableGroup()) {
                    StoragePlace.entries.forEach { place ->
                        val free = info.free[place]
                        val selected = place == info.current
                        val available = free != null
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .alpha(if (available) 1f else DISABLED_ALPHA)
                                .selectable(
                                    selected = selected,
                                    enabled = available,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onDismiss()
                                        if (!selected) onPick(place)
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = selected, onClick = null, enabled = available)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(placeName(place), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (free != null) "${storageSize(free)} free" else "No SD card inserted",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Asks before moving everything to [to]. */
@Composable
internal fun ConfirmMoveDialog(info: StorageInfo, to: StoragePlace, onMove: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(NineKeyIcons.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (to == StoragePlace.SdCard) "Move to the SD card?" else "Move to phone storage?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Your games, saves and settings (${storageSize(info.used)}) move to " +
                        (if (to == StoragePlace.SdCard) "the SD card" else "the phone’s storage") +
                        ". Keep NineKey open until it’s done.",
                )
                if (info.gameOpen) {
                    Text("The game you left open will be closed first. Progress it hasn’t saved will be lost.")
                }
                if (to == StoragePlace.SdCard) {
                    Text(
                        "While the card is out, your library is empty. Your games come back when you put it in again.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onMove) { Text("Move") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/** Progress while a move runs, a problem if it failed, or a snackbar when it's done. */
@Composable
internal fun StorageMoveDialogs(move: StorageMove?, onClear: () -> Unit) {
    val snackbar = LocalSnackbarHostState.current
    // Outlives the move: clearing it ends the effect below, but not the snackbar.
    val scope = rememberCoroutineScope()
    when (move) {
        is StorageMove.Moving -> ProgressDialog("Moving games", move.progress)
        is StorageMove.Failed -> AlertDialog(
            onDismissRequest = onClear,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = { Icon(NineKeyIcons.AlertCircle, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Couldn’t move your games") },
            text = {
                Text(
                    when (move.problem) {
                        StorageProblem.NoSpace ->
                            "There isn’t enough free space on " + (if (move.to == StoragePlace.SdCard) "the SD card." else "the phone.")
                        StorageProblem.CantWrite ->
                            "NineKey couldn’t write there. Nothing was moved; your games are where they were."
                        StorageProblem.Busy -> "Wait until the import or backup is done, then try again."
                    },
                )
            },
            confirmButton = { TextButton(onClick = onClear) { Text("OK") } },
        )
        is StorageMove.Moved -> LaunchedEffect(move) {
            val text = if (move.to == StoragePlace.SdCard) "Games moved to the SD card" else "Games moved to phone storage"
            onClear()
            scope.launch { snackbar.showSnackbar(text) }
        }
        null -> Unit
    }
}

private fun placeName(place: StoragePlace) = when (place) {
    StoragePlace.Phone -> "Phone storage"
    StoragePlace.SdCard -> "SD card"
}

/** "412 KB", "86 MB", "1.2 GB". */
private fun storageSize(bytes: Long): String {
    val kb = 1024.0
    return when {
        bytes < kb * kb -> "${((bytes + 512) / 1024).coerceAtLeast(0)} KB"
        bytes < kb * kb * kb -> "%.0f MB".format(bytes / (kb * kb))
        else -> "%.1f GB".format(bytes / (kb * kb * kb))
    }
}

private const val DISABLED_ALPHA = 0.38f
