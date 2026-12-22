package com.rkexus.ninekey.ui.game

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rkexus.ninekey.bridge.game.ChoiceMode
import com.rkexus.ninekey.bridge.game.ChoiceOption
import com.rkexus.ninekey.bridge.game.FormAction
import com.rkexus.ninekey.bridge.game.FormCommand
import com.rkexus.ninekey.bridge.game.FormItem
import com.rkexus.ninekey.bridge.game.GameForm
import com.rkexus.ninekey.bridge.game.InputType

/**
 * A list, form, text box or alert from the game, as a NineKey sheet (in place of the core's
 * old-style screen). The game's commands are its buttons, the most important one filled.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GameFormSheet(
    form: GameForm,
    gameTitle: String,
    onAction: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val run: (FormCommand) -> Unit = { onAction(FormAction.RunCommand(it)) }
    val primary = form.commands.firstOrNull { it.role == FormCommand.Role.Primary }
    Surface(
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        // TalkBack announces the sheet when it appears.
        modifier = modifier.semantics { paneTitle = form.title ?: gameTitle },
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
        ) {
            Text(
                form.title ?: gameTitle,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            form.ticker?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp).basicMarquee(iterations = Int.MAX_VALUE),
                )
            }
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .padding(top = 16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                form.items.forEach { item ->
                    key(item.index) { FormItemView(
                        item = item,
                        autoFocus = form.kind == GameForm.Kind.TextBox,
                        onAction = onAction,
                        onDone = primary?.takeIf { form.kind == GameForm.Kind.TextBox }?.let { { run(it) } },
                    ) }
                }
            }
            if (form.commands.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                ) {
                    // The most important one last, at the right, as on the game's phone.
                    form.commands.filter { it !== primary }.asReversed().forEach { CommandButton(it, run) }
                    primary?.let { CommandButton(it, run) }
                }
            }
        }
    }
}

@Composable
private fun CommandButton(command: FormCommand, onClick: (FormCommand) -> Unit) {
    val modifier = Modifier.heightIn(min = 48.dp)
    val label = @Composable { Text(command.label, maxLines = 1) }
    when (command.role) {
        FormCommand.Role.Primary -> Button(
            onClick = { onClick(command) },
            modifier = Modifier.height(56.dp),
        ) { Text(command.label, maxLines = 1, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)) }
        FormCommand.Role.Other -> FilledTonalButton(onClick = { onClick(command) }, modifier = modifier.height(56.dp)) { label() }
        FormCommand.Role.Back -> OutlinedButton(onClick = { onClick(command) }, modifier = modifier.height(56.dp)) { label() }
        FormCommand.Role.Exit -> TextButton(onClick = { onClick(command) }, modifier = modifier.height(56.dp)) { label() }
    }
}

@Composable
private fun FormItemView(
    item: FormItem,
    autoFocus: Boolean,
    onAction: (FormAction) -> Unit,
    onDone: (() -> Unit)?,
) {
    when (item) {
        is FormItem.Text -> TextItem(item, onAction)
        is FormItem.TextInput -> TextInputItem(item, autoFocus, onAction, onDone)
        is FormItem.Choices -> ChoicesItem(item, onAction)
        is FormItem.Level -> LevelItem(item, onAction)
        is FormItem.Picture -> PictureItem(item, onAction)
        is FormItem.Gap -> Spacer(Modifier.height(minOf(item.heightPx, 24).dp))
    }
}

@Composable
private fun ItemLabel(label: String?) {
    if (label != null) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
}

@Composable
private fun TextItem(item: FormItem.Text, onAction: (FormAction) -> Unit) {
    if (item.commands.isEmpty()) {
        if (item.label == null && item.text.isEmpty()) return
        Column {
            ItemLabel(item.label)
            if (item.text.isNotEmpty()) Text(item.text, style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    // A button or link: it runs its first command; any others sit beside it.
    Column {
        ItemLabel(item.label.takeIf { item.text.isNotEmpty() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
                onClick = { onAction(FormAction.RunCommand(item.commands.first())) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(item.text.ifEmpty { item.label ?: item.commands.first().label }) }
            item.commands.drop(1).forEach { command ->
                TextButton(onClick = { onAction(FormAction.RunCommand(command)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(command.label)
                }
            }
        }
    }
}

@Composable
private fun TextInputItem(
    item: FormItem.TextInput,
    autoFocus: Boolean,
    onAction: (FormAction) -> Unit,
    onDone: (() -> Unit)?,
) {
    var value by remember { mutableStateOf(TextFieldValue(item.text, TextRange(item.text.length))) }
    // The game may change the text itself.
    LaunchedEffect(item.text) {
        if (item.text != value.text) value = TextFieldValue(item.text, TextRange(item.text.length))
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    if (autoFocus && item.editable) {
        LaunchedEffect(Unit) {
            // After the frame that lets the overlay take focus.
            withFrameNanos { }
            focus.requestFocus()
        }
    }
    OutlinedTextField(
        value = value,
        onValueChange = { new ->
            val text = new.text.filter { item.type.allows(it) }.take(item.maxSize)
            value = if (text == new.text) new else TextFieldValue(text, TextRange(text.length))
            if (text != item.text) onAction(FormAction.SetText(item.index, text))
        },
        label = item.label?.let { { Text(it) } },
        readOnly = !item.editable,
        singleLine = item.maxSize <= SINGLE_LINE_MAX || item.password,
        visualTransformation = if (item.password) PasswordVisualTransformation() else VisualTransformation.None,
        supportingText = if (item.editable) {
            { Text("${value.text.length} / ${item.maxSize}") }
        } else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = when {
                item.password && item.type == InputType.Number -> KeyboardType.NumberPassword
                item.password -> KeyboardType.Password
                else -> when (item.type) {
                    InputType.Text -> KeyboardType.Text
                    InputType.Number -> KeyboardType.Number
                    InputType.Decimal -> KeyboardType.Decimal
                    InputType.Phone -> KeyboardType.Phone
                    InputType.Email -> KeyboardType.Email
                    InputType.Url -> KeyboardType.Uri
                }
            },
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = {
            keyboard?.hide()
            onDone?.invoke()
        }),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}

/** Characters the game accepts for this kind of input. */
private fun InputType.allows(c: Char): Boolean = when (this) {
    InputType.Number -> c.isDigit() || c == '-'
    InputType.Decimal -> c.isDigit() || c == '-' || c == '.' || c == ','
    InputType.Phone -> c.isDigit() || c in "+*#pw ()-"
    else -> true
}

@Composable
private fun ChoicesItem(item: FormItem.Choices, onAction: (FormAction) -> Unit) {
    Column {
        ItemLabel(item.label)
        // A pop-up choice shows all its entries here: easier to tap than a folded menu.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item.options.forEachIndexed { i, option ->
                ChoiceRow(
                    option = option,
                    mode = item.mode,
                    shape = rowShape(i, item.options.size),
                    onClick = {
                        val select = if (item.mode == ChoiceMode.Multiple) !option.selected else true
                        onAction(FormAction.Choose(item.index, i, select))
                    },
                )
            }
        }
    }
}

/** Rows of one list read as one group: the outer corners rounder than the inner ones. */
private fun rowShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 20.dp
    val inner = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        topEnd = if (index == 0) outer else inner,
        bottomStart = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

@Composable
private fun ChoiceRow(option: ChoiceOption, mode: ChoiceMode, shape: RoundedCornerShape, onClick: () -> Unit) {
    val highlighted = mode == ChoiceMode.Tap && option.selected
    val toggle = when (mode) {
        ChoiceMode.Multiple -> Modifier.toggleable(value = option.selected, role = Role.Checkbox, onValueChange = { onClick() })
        ChoiceMode.Single, ChoiceMode.Popup -> Modifier.selectable(selected = option.selected, role = Role.RadioButton, onClick = onClick)
        else -> Modifier.selectable(selected = option.selected, role = Role.Button, onClick = onClick)
    }
    Surface(
        shape = shape,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (highlighted) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            toggle.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (mode) {
                ChoiceMode.Multiple -> Checkbox(checked = option.selected, onCheckedChange = null)
                ChoiceMode.Single, ChoiceMode.Popup -> RadioButton(selected = option.selected, onClick = null)
                else -> Unit
            }
            option.bitmap?.let { GamePicture(it, Modifier.size(32.dp)) }
            Text(option.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LevelItem(item: FormItem.Level, onAction: (FormAction) -> Unit) {
    Column {
        val max = item.max
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { ItemLabel(item.label) }
            if (max != null) {
                Text(
                    "${item.value} / $max",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
        when {
            max == null -> LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            item.adjustable && max > 0 -> {
                var dragging by remember { mutableStateOf(false) }
                var value by remember { mutableFloatStateOf(item.value.toFloat()) }
                if (!dragging) value = item.value.toFloat()
                Slider(
                    value = value,
                    onValueChange = {
                        dragging = true
                        value = it
                        onAction(FormAction.SetLevel(item.index, Math.round(it)))
                    },
                    onValueChangeFinished = { dragging = false },
                    valueRange = 0f..max.toFloat(),
                    steps = if (max in 2..SLIDER_STEPS_MAX) max - 1 else 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        // Its name and value for TalkBack (the label and "6 / 10" are separate texts).
                        .semantics {
                            item.label?.takeIf { it.isNotBlank() }?.let { contentDescription = it }
                            stateDescription = "${item.value} of $max"
                        },
                )
            }
            else -> LinearWavyProgressIndicator(
                progress = { if (max > 0) item.value.toFloat() / max else 0f },
                modifier = Modifier.fillMaxWidth().semantics {
                    item.label?.takeIf { it.isNotBlank() }?.let { contentDescription = it }
                    stateDescription = "${item.value} of $max"
                },
            )
        }
    }
}

@Composable
private fun PictureItem(item: FormItem.Picture, onAction: (FormAction) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) { ItemLabel(item.label) }
        val picture = Modifier
            .widthIn(max = (item.gameWidth * PICTURE_DP_PER_PIXEL).dp)
            .fillMaxWidth()
            .aspectRatio(item.bitmap.width.toFloat() / item.bitmap.height.coerceAtLeast(1))
        val command = item.commands.firstOrNull()
        if (command == null) {
            GamePicture(item.bitmap, picture)
        } else {
            Surface(
                onClick = { onAction(FormAction.RunCommand(command)) },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) { GamePicture(item.bitmap, picture.padding(4.dp)) }
        }
    }
}

/** The game's own pixel art, kept sharp. */
@Composable
private fun GamePicture(bitmap: Bitmap, modifier: Modifier) {
    val image = remember(bitmap, bitmap.generationId) { bitmap.asImageBitmap() }
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
        modifier = modifier,
    )
}

/** Longer texts get room for several lines. */
private const val SINGLE_LINE_MAX = 64
private const val SLIDER_STEPS_MAX = 20
/** A game pixel at most this many dp wide. */
private const val PICTURE_DP_PER_PIXEL = 3
