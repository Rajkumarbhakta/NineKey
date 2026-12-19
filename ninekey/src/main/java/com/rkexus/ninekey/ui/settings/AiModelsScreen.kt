package com.rkexus.ninekey.ui.settings

import android.net.ConnectivityManager
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.AiModelState
import com.rkexus.ninekey.ui.components.nineKeyTopAppBarColors
import com.rkexus.ninekey.ui.firstStartHint
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.label
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AI models: what AI HD is, the model built into NineKey, and the optional models to download
 * or delete at any time. Each card shows a sample picture (drawn for NineKey, not game art) as
 * the original and as that model redraws it. Games pick a model in their own HD graphics.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiModelsScreen(onBack: () -> Unit, viewModel: AiModelsViewModel = hiltViewModel()) {
    val models by viewModel.models.collectAsStateWithLifecycle()
    val connectivity = LocalContext.current.getSystemService(ConnectivityManager::class.java)
    // "download:<id>" or "delete:<id>": the question being asked.
    var ask by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("AI models") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back") } },
                colors = nineKeyTopAppBarColors(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    "AI HD redraws a game’s art when it starts. Bigger models look sharper but make a game’s first start slower; " +
                        "after that it starts as fast as ever. Pick one in a game’s HD graphics.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            item {
                ModelCard(
                    previewId = BUILT_IN_PREVIEW,
                    name = "AI HD",
                    description = "Smooth, redrawn art",
                    facts = listOf("Built in", "Fast"),
                    credit = "Real-ESRGAN anime-video by Xintao Wang · BSD 3-Clause",
                    actions = { Text("Always on this phone", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    progress = null,
                )
            }
            items(models, key = { it.model.id }) { item ->
                val model = item.model
                val state = item.state
                ModelCard(
                    previewId = model.id,
                    name = model.name,
                    description = when (state) {
                        AiModelState.Failed -> "The download didn’t finish. Check your connection and try again."
                        else -> model.description
                    },
                    facts = listOf("${megabytes(model.bytes)} MB", model.speed.label()),
                    credit = model.credit,
                    note = if (state == AiModelState.Ready) "On this phone · ${model.speed.firstStartHint().lowercase()}" else null,
                    progress = (state as? AiModelState.Downloading)?.percent,
                    actions = {
                        when (state) {
                            AiModelState.Missing -> FilledTonalButton(onClick = {
                                // A big download: ask first on mobile data.
                                if (connectivity?.isActiveNetworkMetered == true) ask = "download:${model.id}" else viewModel.download(model.id)
                            }) { Text("Download") }
                            AiModelState.Failed -> FilledTonalButton(onClick = { viewModel.download(model.id) }) { Text("Try again") }
                            is AiModelState.Downloading -> TextButton(onClick = { viewModel.cancel(model.id) }) { Text("Stop") }
                            AiModelState.Ready -> TextButton(onClick = { ask = "delete:${model.id}" }) { Text("Delete") }
                        }
                    },
                )
            }
            val usedMb = megabytes(models.filter { it.state is AiModelState.Ready }.sumOf { it.model.bytes })
            if (usedMb > 0) {
                item {
                    Text(
                        "Downloaded models use $usedMb MB on this phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }

    ask?.split(":", limit = 2)?.takeIf { it.size == 2 }?.let { (action, id) ->
        val item = models.firstOrNull { it.model.id == id }
        if (item == null) {
            ask = null
        } else if (action == "download") {
            ConfirmDialog(
                title = "Download on mobile data?",
                text = "${item.model.name} is a ${megabytes(item.model.bytes)} MB download. You’re not on Wi-Fi, so it may use your data allowance.",
                confirm = "Download",
                onConfirm = { viewModel.download(id) },
                onDismiss = { ask = null },
            )
        } else {
            ConfirmDialog(
                title = "Delete ${item.model.name}?",
                text = "Games set to it use AI HD until you download it again. The art it made is deleted too.",
                confirm = "Delete",
                onConfirm = { viewModel.delete(id) },
                onDismiss = { ask = null },
            )
        }
    }
}

/** One model: sample pictures, name, facts, credit, and its actions. [progress] is 0..100 while downloading. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ModelCard(
    previewId: String,
    name: String,
    description: String,
    facts: List<String>,
    credit: String,
    progress: Int?,
    actions: @Composable () -> Unit,
    note: String? = null,
) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Sample("original", "Original", "Sample picture, the game’s own pixels", Modifier.weight(1f))
                Sample(previewId, name, "Sample picture redrawn by $name", Modifier.weight(1f))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { facts.forEach { Fact(it) } }
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (progress != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LinearWavyProgressIndicator(progress = { progress / 100f }, modifier = Modifier.weight(1f))
                    Text("$progress %", style = MaterialTheme.typography.labelLarge)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (credit.isNotBlank()) {
                    Text(
                        credit,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                actions()
            }
        }
    }
}

/** A sample picture on a dark tile, crisp (no smoothing) so the pixels stay pixels; nothing if the asset is missing. */
@Composable
private fun Sample(previewId: String, label: String, description: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, previewId) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open("ai-previews/$previewId.png").use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth().height(112.dp)) {
            bitmap?.let {
                Image(
                    it,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize().padding(8.dp).semantics { contentDescription = description },
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun Fact(text: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
    }
}

/** A yes/no question; confirming does it and closes the dialog. */
@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = { Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Size in whole megabytes (a million bytes), rounded: 17,676,800 bytes is 18 MB. */
private fun megabytes(bytes: Long) = (bytes + 500_000L) / 1_000_000L

private const val BUILT_IN_PREVIEW = "builtin"
