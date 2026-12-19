package com.rkexus.ninekey.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.ui.components.LocalAppActions
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.theme.NineKeyPalette

/** First run / no games: the only way in is importing files the user already has. */
@Composable
fun EmptyLibrary(contentPadding: PaddingValues) {
    val import = LocalAppActions.current
    var showHelp by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            KeypadIllustration()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Bring your games home", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    "Import the JAR or JAD files you already have. NineKey doesn't include any games.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = import.importFiles,
                    shape = MaterialTheme.shapes.largeIncreased,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                ) {
                    Icon(NineKeyIcons.Plus, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Import games", style = MaterialTheme.typography.labelLarge)
                }
                FilledTonalButton(
                    onClick = import.importFolder,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Icon(NineKeyIcons.Folder, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Import a folder", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(
                    onClick = { showHelp = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 56.dp),
                ) {
                    Text("Where do I find my games?", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    if (showHelp) FindGamesDialog(onDismiss = { showHelp = false })
}

/** The logo's keypad (lit ninth key) with a tilted file card, as in the design. */
@Composable
private fun KeypadIllustration() {
    Box(
        Modifier.size(196.dp).background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(56.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(124.dp).background(NineKeyPalette.Ink, RoundedCornerShape(34.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        repeat(3) { col ->
                            val lit = row == 2 && col == 2
                            Box(
                                Modifier.size(14.dp).background(
                                    if (lit) NineKeyPalette.Backlight else NineKeyPalette.Key,
                                    RoundedCornerShape(if (lit) 7.dp else 5.dp),
                                ),
                            )
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 10.dp, y = 18.dp)
                .rotate(10f)
                .size(64.dp, 76.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                NineKeyIcons.File,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

/** Guidance only: NineKey never points to download sites (guardrail 1). */
@Composable
private fun FindGamesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Where do I find my games?") },
        text = {
            Text(
                "NineKey plays game files you already own (.jar, with an optional .jad).\n\n" +
                    "• An old phone's memory card or a backup you made of it\n" +
                    "• Files you kept on a computer\n" +
                    "• Games you or a friend made\n\n" +
                    "Copy them to this phone, then tap Import games.",
            )
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
    )
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 390, heightDp = 844, showBackground = true, backgroundColor = 0xFF0B1611)
@Composable
private fun EmptyLibraryPreview() {
    com.rkexus.ninekey.ui.theme.NineKeyTheme {
        LibraryScreen(LibraryUiState.Empty, onSortChange = {}, onViewChange = {}, onOpenSearch = {}, onPlay = { _, _ -> }, onOpenGame = {})
    }
}
