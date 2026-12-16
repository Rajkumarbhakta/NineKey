package com.rkexus.ninekey.ui.settings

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.BuildConfig
import com.rkexus.ninekey.ui.components.NineKeyLargeTopAppBar
import com.rkexus.ninekey.ui.components.NineKeySnackbarHost
import com.rkexus.ninekey.ui.icons.NineKeyIcons

/**
 * Shell version of App settings: only the About group for now (the design's Display,
 * Controls and Storage groups come with their features). The credit line is required
 * by guardrail 2.
 */
@Composable
fun SettingsScreen() {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { NineKeyLargeTopAppBar("Settings", scrollBehavior) },
        snackbarHost = { NineKeySnackbarHost() },
    ) { innerPadding ->
        SettingsContent(innerPadding)
    }
}

@Composable
private fun SettingsContent(contentPadding: PaddingValues) {
    Column(
        Modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        GroupLabel("About", Modifier.padding(top = 8.dp))
        Surface(
            shape = MaterialTheme.shapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(NineKeyIcons.Info, "NineKey", "Version ${BuildConfig.VERSION_NAME}")
                Row(NineKeyIcons.File, "Based on J2ME Loader", "by Nikita Shakarun · Apache License 2.0")
                // The full MIT notice ships inside the shader files and XbrPreview.kt.
                Row(NineKeyIcons.Grid, "xBR filter", "by Hyllian · MIT License")
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String, modifier: Modifier = Modifier.padding(top = 24.dp)) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun Row(icon: ImageVector, title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
