package com.rkexus.ninekey.ui.settings

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rkexus.ninekey.ui.components.nineKeyTopAppBarColors
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One piece of open-source software in NineKey; [textAsset] is its full licence, if bundled. */
private data class Licence(val name: String, val notice: String, val textAsset: String? = null)

/** What NineKey itself adds on top of the core. */
private val nineKeyLicences = listOf(
    Licence("J2ME Loader", "Nikita Shakarun and contributors · Apache License 2.0", "licenses/Apache-2.0.txt"),
    Licence("JL-Mod", "Yury Kharchenko · Apache License 2.0", "licenses/Apache-2.0.txt"),
    Licence("xBR shader", "Hyllian · MIT License", "licenses/xBR-MIT.txt"),
    Licence("ScaleFX shader", "Sp00kyFox · MIT License", "licenses/ScaleFX-MIT.txt"),
    Licence("Real-ESRGAN (AI HD model)", "Xintao Wang · BSD 3-Clause License", "licenses/Real-ESRGAN-BSD-3.txt"),
    Licence("PixelPerfect V4 (AI HD Quality model, downloaded)", "mutin-choler · WTFPL", "licenses/PixelPerfectV4-WTFPL.txt"),
    Licence("Inter", "The Inter Project Authors · SIL Open Font License 1.1", "licenses/Inter-OFL.txt"),
    Licence("Space Grotesk", "The Space Grotesk Project Authors · SIL Open Font License 1.1", "licenses/SpaceGrotesk-OFL.txt"),
    Licence(
        "Android Jetpack, Jetpack Compose, Material Components, Hilt, Kotlin, LiteRT, Firebase",
        "Google, JetBrains · Apache License 2.0",
        "licenses/Apache-2.0.txt",
    ),
)

/**
 * Open-source licences: NineKey's own parts first, then the emulator core's list (its
 * licenses.html, read as it ships). Tapping an entry with a bundled text opens it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicencesScreen(onBack: () -> Unit, onOpenText: (title: String, asset: String) -> Unit) {
    val context = LocalContext.current
    var core by remember { mutableStateOf<List<Licence>>(emptyList()) }
    LaunchedEffect(Unit) { core = withContext(Dispatchers.IO) { readCoreLicences(context) } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Open-source licences") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back") } },
                colors = nineKeyTopAppBarColors(),
            )
        },
    ) { innerPadding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item { SectionTitle("NineKey") }
            items(nineKeyLicences) { LicenceRow(it, onOpenText) }
            if (core.isNotEmpty()) {
                item { SectionTitle("Emulator core") }
                items(core) { LicenceRow(it, onOpenText) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun LicenceRow(licence: Licence, onOpenText: (String, String) -> Unit) {
    val asset = licence.textAsset
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .then(if (asset != null) Modifier.clickable(role = Role.Button) { onOpenText(licence.name, asset) } else Modifier)
            .padding(horizontal = 32.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(licence.name, style = MaterialTheme.typography.bodyLarge)
            Text(licence.notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (asset != null) {
            Icon(NineKeyIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** The core's licenses.html: an `<h4>` name, then a `<p>` with copyright and licence. */
private fun readCoreLicences(context: Context): List<Licence> = runCatching {
    val html = context.assets.open("licenses.html").bufferedReader().use { it.readText() }
    Regex("<h4>(.*?)</h4>\\s*<p>(.*?)</p>", RegexOption.DOT_MATCHES_ALL).findAll(html).map { m ->
        val notice = m.groupValues[2]
            .replace(Regex("<br\\s*/?>"), " · ")
            .replace(Regex("<[^>]+>"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trimEnd('·', ' ')
        val name = m.groupValues[1].trim()
        val apache = notice.contains("Apache License 2.0") && !notice.contains("/")
        Licence(name, notice, if (apache) "licenses/Apache-2.0.txt" else null)
    }.toList()
}.getOrDefault(emptyList())

/** One licence's full text from the app's assets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenceTextScreen(title: String, asset: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    LaunchedEffect(asset) {
        text = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(asset).bufferedReader().use { it.readText() } }.getOrDefault("")
        }
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back") } },
                colors = nineKeyTopAppBarColors(),
            )
        },
    ) { innerPadding ->
        Text(
            text,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
