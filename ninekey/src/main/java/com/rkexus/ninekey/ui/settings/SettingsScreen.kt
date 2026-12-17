package com.rkexus.ninekey.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import android.net.ConnectivityManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.BuildConfig
import com.rkexus.ninekey.bridge.AiModelItem
import com.rkexus.ninekey.bridge.AiModelState
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.AppTheme
import com.rkexus.ninekey.bridge.KeypadTextSize
import com.rkexus.ninekey.bridge.Preset
import com.rkexus.ninekey.ui.components.NineKeyLargeTopAppBar
import com.rkexus.ninekey.ui.components.NineKeySnackbarHost
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.label
import com.rkexus.ninekey.ui.theme.supportsDynamicColor
import java.time.LocalDate

/**
 * App settings (design 16): Display, Controls, Storage and About. The default preset and haptic
 * feedback apply to every game whose own settings haven't been changed by hand.
 */
@Composable
fun SettingsScreen(onOpenLicences: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val backup by viewModel.backup.collectAsStateWithLifecycle()
    val aiModels by viewModel.aiModels.collectAsStateWithLifecycle()
    // "download:<id>" or "delete:<id>": the model question being asked.
    var modelAsk by rememberSaveable { mutableStateOf<String?>(null) }
    val shareUsage by viewModel.shareUsage.collectAsStateWithLifecycle()
    val connectivity = LocalContext.current.getSystemService(ConnectivityManager::class.java)
    val exportTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ZIP_MIME)) { uri ->
        uri?.let(viewModel::exportBackup)
    }
    val importSource = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::openBackup)
    }
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { NineKeyLargeTopAppBar("Settings", scrollBehavior) },
        snackbarHost = { NineKeySnackbarHost() },
    ) { innerPadding ->
        SettingsContent(
            settings = settings ?: AppSettings(),
            contentPadding = innerPadding,
            onOpenDialog = { dialog = it },
            onDynamicColor = viewModel::setDynamicColor,
            onHaptics = viewModel::setHaptics,
            onHighContrastKeypad = viewModel::setHighContrastKeypad,
            onOpenLicences = onOpenLicences,
            onExportBackup = { exportTarget.launch("NineKey-backup-${LocalDate.now()}.zip") },
            onImportBackup = { importSource.launch(BACKUP_MIME_TYPES) },
            aiModels = aiModels,
            onDownloadAiModel = { id ->
                // A big download: ask first on mobile data.
                if (connectivity?.isActiveNetworkMetered == true) {
                    modelAsk = "download:$id"
                } else {
                    viewModel.downloadAiModel(id)
                }
            },
            onCancelAiModel = viewModel::cancelAiModel,
            onDeleteAiModel = { id -> modelAsk = "delete:$id" },
            shareUsage = shareUsage,
            onShareUsage = viewModel::setShareUsage,
        )
    }
    BackupDialogs(backup, onImport = viewModel::importBackup, onClear = viewModel::clearBackup)

    val current = settings ?: AppSettings()
    when (dialog) {
        SettingsDialog.Theme -> ChoiceDialog(
            title = "Theme",
            choices = AppTheme.entries,
            selected = current.theme,
            label = ::themeName,
            description = {
                when (it) {
                    AppTheme.Dark -> "NineKey’s dark green"
                    AppTheme.Black -> "Pure black, easier on OLED screens and their batteries"
                }
            },
            onSelect = viewModel::setTheme,
            onDismiss = { dialog = null },
        )
        SettingsDialog.DefaultPreset -> ChoiceDialog(
            title = "Default preset",
            note = "For every game whose picture you haven’t changed. Games you tuned keep their own.",
            choices = listOf(Preset.Auto, Preset.Sharp, Preset.Smooth, Preset.Original),
            selected = current.defaultPreset,
            label = { it.name },
            description = {
                when (it) {
                    Preset.Auto -> "Sharp or Smooth, chosen per game"
                    Preset.Sharp -> "Crisp pixels at a whole-number scale"
                    Preset.Smooth -> "Fills the screen with soft, clean edges"
                    else -> "Fills the screen, plain pixels"
                }
            },
            onSelect = viewModel::setDefaultPreset,
            onDismiss = { dialog = null },
        )
        SettingsDialog.KeypadTextSize -> ChoiceDialog(
            title = "Keypad text size",
            note = "For the labels on NineKey’s on-screen keypad in every game.",
            choices = KeypadTextSize.entries,
            selected = current.keypadTextSize,
            label = ::keypadTextSizeName,
            description = {
                when (it) {
                    KeypadTextSize.Default -> "As designed, with the letters under the numbers"
                    KeypadTextSize.Large -> "25 % bigger; letters under the numbers hidden"
                    KeypadTextSize.Largest -> "50 % bigger; letters under the numbers hidden"
                }
            },
            onSelect = viewModel::setKeypadTextSize,
            onDismiss = { dialog = null },
        )
        SettingsDialog.About -> AboutDialog(onDismiss = { dialog = null })
        null -> Unit
    }

    modelAsk?.split(":", limit = 2)?.takeIf { it.size == 2 }?.let { (action, id) ->
        val item = aiModels.firstOrNull { it.model.id == id }
        if (item == null) {
            modelAsk = null
        } else if (action == "download") {
            ConfirmDialog(
                title = "Download on mobile data?",
                text = "${item.model.name} is a ${item.model.bytes / BYTES_PER_MB} MB download. You’re not on Wi-Fi, so it may use your data allowance.",
                confirm = "Download",
                onConfirm = { viewModel.downloadAiModel(id) },
                onDismiss = { modelAsk = null },
            )
        } else {
            ConfirmDialog(
                title = "Delete ${item.model.name}?",
                text = "Games set to it use AI HD until you download it again. The art it made is deleted too.",
                confirm = "Delete",
                onConfirm = { viewModel.deleteAiModel(id) },
                onDismiss = { modelAsk = null },
            )
        }
    }
}


private enum class SettingsDialog { Theme, DefaultPreset, KeypadTextSize, About }

@Composable
private fun SettingsContent(
    settings: AppSettings,
    contentPadding: PaddingValues,
    onOpenDialog: (SettingsDialog) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onHighContrastKeypad: (Boolean) -> Unit,
    onOpenLicences: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    aiModels: List<AiModelItem>,
    onDownloadAiModel: (String) -> Unit,
    onCancelAiModel: (String) -> Unit,
    onDeleteAiModel: (String) -> Unit,
    shareUsage: Boolean,
    onShareUsage: (Boolean) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Group("Display") {
            SettingRow(NineKeyIcons.Sun, "Theme", themeName(settings.theme), onClick = { onOpenDialog(SettingsDialog.Theme) })
            SettingRow(
                NineKeyIcons.Filter,
                "Default preset",
                if (settings.defaultPreset == Preset.Auto) "Auto, chosen per game" else settings.defaultPreset.name,
                onClick = { onOpenDialog(SettingsDialog.DefaultPreset) },
            )
            SwitchRow(
                NineKeyIcons.Grid,
                "Dynamic colour",
                if (supportsDynamicColor) "Use your wallpaper colours" else "Needs Android 12 or newer",
                checked = settings.dynamicColor && supportsDynamicColor,
                enabled = supportsDynamicColor,
                onCheckedChange = onDynamicColor,
            )
        }
        Group("Controls") {
            SwitchRow(NineKeyIcons.Vibration, "Haptic feedback", "On key press", checked = settings.haptics, onCheckedChange = onHaptics)
            SwitchRow(
                NineKeyIcons.Contrast,
                "High-contrast keypad",
                "Black keys with white outlines, always solid",
                checked = settings.highContrastKeypad,
                onCheckedChange = onHighContrastKeypad,
            )
            SettingRow(
                NineKeyIcons.TextSize,
                "Keypad text size",
                keypadTextSizeName(settings.keypadTextSize),
                onClick = { onOpenDialog(SettingsDialog.KeypadTextSize) },
            )
            SettingRow(NineKeyIcons.Gamepad, "Game controller", "Coming soon", enabled = false)
        }
        Group("Storage") {
            SettingRow(NineKeyIcons.Folder, "Games folder", "Coming soon", enabled = false)
            SettingRow(NineKeyIcons.Upload, "Export backup", "Games, saves and settings in one file", onClick = onExportBackup)
            SettingRow(NineKeyIcons.Download, "Import backup", "From NineKey or J2ME Loader", onClick = onImportBackup)
            aiModels.forEach { item ->
                AiModelRow(
                    item,
                    onDownload = { onDownloadAiModel(item.model.id) },
                    onCancel = { onCancelAiModel(item.model.id) },
                    onDelete = { onDeleteAiModel(item.model.id) },
                )
            }
        }
        Group("About") {
            SettingRow(
                NineKeyIcons.Info,
                "About NineKey",
                "Version ${BuildConfig.VERSION_NAME} · based on J2ME Loader by Nikita Shakarun",
                onClick = { onOpenDialog(SettingsDialog.About) },
            )
            SettingRow(NineKeyIcons.File, "Open-source licences", "Apache 2.0 and others", onClick = onOpenLicences)
            SwitchRow(
                NineKeyIcons.Gauge,
                "Share crash reports and usage statistics",
                "Sent to Firebase to help fix problems",
                checked = shareUsage,
                onCheckedChange = onShareUsage,
            )
        }
    }
}

private fun keypadTextSizeName(size: KeypadTextSize) = when (size) {
    KeypadTextSize.Default -> "Default"
    KeypadTextSize.Large -> "Large"
    KeypadTextSize.Largest -> "Largest"
}

private fun themeName(theme: AppTheme) = when (theme) {
    AppTheme.Dark -> "Dark"
    AppTheme.Black -> "Black"
}

/** Design 16: a Backlight group title over a rounded card of rows. */
@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp),
        )
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    RowFrame(
        icon = icon,
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        modifier = if (onClick != null && enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier,
    ) {
        if (onClick != null) {
            Icon(NineKeyIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** The whole row toggles the switch. */
@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    RowFrame(
        icon = icon,
        title = title,
        subtitle = subtitle,
        enabled = enabled,
        modifier = Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            thumbContent = if (checked) {
                { Icon(NineKeyIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp)) }
            } else {
                null
            },
        )
    }
}

@Composable
private fun RowFrame(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    modifier: Modifier,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        trailing()
    }
}

/**
 * One downloadable AI model: download it, see its progress (it carries on in the background),
 * or delete it. Games pick it in their HD graphics once it is here.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AiModelRow(item: AiModelItem, onDownload: () -> Unit, onCancel: () -> Unit, onDelete: () -> Unit) {
    val model = item.model
    val state = item.state
    val facts = "${model.bytes / BYTES_PER_MB} MB · ${model.speed.label()}"
    val subtitle = when (state) {
        AiModelState.Missing -> "${model.description}\n$facts"
        AiModelState.Failed -> "The download didn’t finish. Check your connection and try again\n$facts"
        is AiModelState.Downloading -> "Downloading… ${state.percent} %\n$facts"
        AiModelState.Ready -> "On this phone · pick it in a game’s HD graphics\n$facts" +
            (if (model.credit.isNotBlank()) "\n${model.credit}" else "")
    }
    RowFrame(icon = NineKeyIcons.Sparkle, title = model.name, subtitle = subtitle, enabled = true, modifier = Modifier) {
        when (state) {
            AiModelState.Missing -> FilledTonalButton(onClick = onDownload) { Text("Download") }
            AiModelState.Failed -> FilledTonalButton(onClick = onDownload) { Text("Try again") }
            is AiModelState.Downloading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularWavyProgressIndicator(progress = { state.percent / 100f }, modifier = Modifier.size(24.dp))
                IconButton(onClick = onCancel) { Icon(NineKeyIcons.Close, contentDescription = "Stop the download of ${model.name}") }
            }
            AiModelState.Ready -> TextButton(onClick = onDelete) { Text("Delete") }
        }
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
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private const val BYTES_PER_MB = 1_000_000L

/** A short list of choices; picking one saves it and closes the dialog. */
@Composable
private fun <T> ChoiceDialog(
    title: String,
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    note: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (note != null) {
                    Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(4.dp))
                }
                Column(Modifier.selectableGroup()) {
                    choices.forEach { choice ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .selectable(
                                    selected = choice == selected,
                                    role = Role.RadioButton,
                                    onClick = {
                                        onSelect(choice)
                                        onDismiss()
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            RadioButton(selected = choice == selected, onClick = null)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(label(choice), style = MaterialTheme.typography.bodyLarge)
                                Text(description(choice), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Version, credits (guardrail 2) and the plan's legal note that NineKey contains no games. */
@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(NineKeyIcons.Keypad, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("NineKey ${BuildConfig.VERSION_NAME}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Your old phone games, reimagined.")
                Text(
                    "Based on J2ME Loader by Nikita Shakarun, with code from JL-Mod by Yury Kharchenko. " +
                        "Both are open source under the Apache License 2.0.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "NineKey contains no games. It plays the game files you add from your own phone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private const val DISABLED_ALPHA = 0.38f

private const val ZIP_MIME = "application/zip"

/** J2ME Loader's picker types; some file managers report zips as octet-stream. */
private val BACKUP_MIME_TYPES = arrayOf(ZIP_MIME, "application/x-zip-compressed", "application/octet-stream")
