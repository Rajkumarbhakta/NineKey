package com.rkexus.ninekey.ui.problem

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rkexus.ninekey.bridge.GameProblem
import com.rkexus.ninekey.navigation.GameProblemRoute
import com.rkexus.ninekey.ui.components.LocalSnackbarHostState
import com.rkexus.ninekey.ui.components.nineKeyTopAppBarColors
import com.rkexus.ninekey.ui.icons.NineKeyIcons
import com.rkexus.ninekey.ui.theme.SpaceGrotesk
import kotlinx.coroutines.launch

/**
 * Design 18, "Game couldn't start": what went wrong in plain words, the error in one line,
 * and what to do: compatibility mode, copy the details, report (Coming soon until v1.3).
 * Also shown, titled "… stopped", when a game crashes while playing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameProblemScreen(
    route: GameProblemRoute,
    onBack: () -> Unit,
    viewModel: GameProblemViewModel = hiltViewModel<GameProblemViewModel, GameProblemViewModel.Factory>(
        key = route.key,
        creationCallback = { it.create(route.key) },
    ),
) {
    val problem = GameProblem.entries.firstOrNull { it.name == route.problem } ?: GameProblem.Unknown
    val compatibilityOn by viewModel.compatibilityMode.collectAsStateWithLifecycle()
    // Compatibility mode can't fix a file that isn't a game or is damaged; and once on, it's been tried.
    val offerCompatibility = compatibilityOn == false && problem !in setOf(GameProblem.NotAGame, GameProblem.DamagedFile)
    val context = LocalContext.current
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    val name = route.title.ifBlank { "The game" }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { IconButton(onClick = onBack) { Icon(NineKeyIcons.Back, contentDescription = "Back") } },
                colors = nineKeyTopAppBarColors(),
            )
        },
        bottomBar = {
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (offerCompatibility) {
                    Button(
                        onClick = {
                            viewModel.tryCompatibilityMode { started ->
                                if (started) {
                                    onBack()
                                } else {
                                    scope.launch { snackbar.showSnackbar("That game isn’t in your library any more") }
                                }
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                    ) { Text("Try compatibility mode", style = MaterialTheme.typography.titleMedium) }
                }
                FilledTonalButton(
                    onClick = {
                        context.getSystemService<ClipboardManager>()
                            ?.setPrimaryClip(ClipData.newPlainText("NineKey error details", route.details))
                        // Android 13+ confirms a copy itself.
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            scope.launch { snackbar.showSnackbar("Error details copied") }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                ) {
                    Icon(NineKeyIcons.File, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Copy error details", style = MaterialTheme.typography.titleMedium)
                }
                // The public compatibility list comes with community data (plan v1.3).
                TextButton(
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 56.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Report to the compatibility list", style = MaterialTheme.typography.titleMedium)
                        Text("Coming soon", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ProblemBadge()
            Text(
                if (route.started) "$name stopped" else "$name couldn’t start",
                fontFamily = SpaceGrotesk,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 34.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp),
            )
            Text(
                explanation(problem, route.started, compatibilityOn == true),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp),
            )
            if (route.summary.isNotBlank()) {
                Row(
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        NineKeyIcons.Code,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        route.summary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** What went wrong and what helps, in the player's words. */
private fun explanation(problem: GameProblem, started: Boolean, compatibilityOn: Boolean): String {
    val what = when (problem) {
        GameProblem.Needs3D -> "The game uses a 3D feature this version doesn’t support yet."
        GameProblem.NeedsPhoneFeature -> "The game uses a phone feature this version doesn’t support yet."
        GameProblem.OutOfMemory -> "The game ran out of memory. Closing other apps can help."
        GameProblem.NotAGame -> return "This file doesn’t contain a game NineKey can start."
        GameProblem.DamagedFile -> return "The game’s file seems damaged or incomplete. Try importing it again from the original file."
        GameProblem.Unknown ->
            if (started) "Something went wrong in the game while it was running." else "Something went wrong as the game started."
    }
    val help = if (compatibilityOn) {
        "Compatibility mode is already on and didn’t help."
    } else {
        "Compatibility mode often helps."
    }
    return "$what $help"
}

/** The 18-point burst with an alert mark (design 18), in the error colours. */
@Composable
private fun ProblemBadge() {
    val fill = MaterialTheme.colorScheme.errorContainer
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // The design's polygon, drawn in a 100×100 box and inset so its rounded stroke fits.
            val unit = size.minDimension / 100f
            val path = Path().apply {
                BURST.forEachIndexed { i, (x, y) ->
                    val p = Offset(x * unit, y * unit)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(path, fill, style = Fill)
            drawPath(path, fill, style = Stroke(width = 6f * unit, join = StrokeJoin.Round))
        }
        Icon(
            NineKeyIcons.AlertCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.size(56.dp),
        )
    }
}

private val BURST = listOf(
    50.0f to 0.0f, 64.7f to 9.6f, 82.1f to 11.7f, 87.2f to 28.5f, 99.2f to 41.3f, 92.3f to 57.5f,
    93.3f to 75.0f, 77.6f to 82.9f, 67.1f to 97.0f, 50.0f to 93.0f, 32.9f to 97.0f, 22.4f to 82.9f,
    6.7f to 75.0f, 7.7f to 57.5f, 0.8f to 41.3f, 12.8f to 28.5f, 17.9f to 11.7f, 35.3f to 9.6f,
)
