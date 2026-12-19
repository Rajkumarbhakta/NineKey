package com.rkexus.ninekey.bridge.game

import android.graphics.Bitmap
import java.text.DateFormat
import javax.microedition.lcdui.Alert
import javax.microedition.lcdui.Choice
import javax.microedition.lcdui.ChoiceGroup
import javax.microedition.lcdui.Command
import javax.microedition.lcdui.CustomItem
import javax.microedition.lcdui.DateField
import javax.microedition.lcdui.Displayable
import javax.microedition.lcdui.Form
import javax.microedition.lcdui.Gauge
import javax.microedition.lcdui.ImageItem
import javax.microedition.lcdui.Item
import javax.microedition.lcdui.List as LcduiList
import javax.microedition.lcdui.NineKeyScreens
import javax.microedition.lcdui.Spacer
import javax.microedition.lcdui.StringItem
import javax.microedition.lcdui.TextBox
import javax.microedition.lcdui.TextField

/**
 * A screen the game shows instead of drawing itself: a form, a list, a text box or an alert.
 * NineKey shows it as its own sheet; the player's input goes back through [GameSession.formAction].
 */
data class GameForm(
    /** Changes when the game shows another screen, so the sheet starts afresh. */
    val id: Int,
    val kind: Kind,
    val title: String?,
    /** The game's scrolling news line, if it has one. */
    val ticker: String?,
    val items: List<FormItem>,
    /** The screen's commands, most important first. */
    val commands: List<FormCommand>,
    /** Back and a tap outside close it with this command (alerts with just OK). */
    val dismissCommand: FormCommand?,
) {
    enum class Kind { Form, List, TextBox, Alert }
}

/** One of the game's commands, shown as a button. */
data class FormCommand(val id: Int, val label: String, val role: Role) {
    enum class Role { Primary, Other, Back, Exit }
}

sealed interface FormItem {
    /** Its place on the screen, which [FormAction]s name. */
    val index: Int
    val label: String?

    /** Text; with [commands] it's a button or link that runs the first one. */
    data class Text(
        override val index: Int,
        override val label: String?,
        val text: String,
        val commands: List<FormCommand>,
    ) : FormItem

    data class TextInput(
        override val index: Int,
        override val label: String?,
        val text: String,
        val maxSize: Int,
        val type: InputType,
        val password: Boolean,
        val editable: Boolean,
    ) : FormItem

    data class Choices(
        override val index: Int,
        override val label: String?,
        val mode: ChoiceMode,
        val options: List<ChoiceOption>,
    ) : FormItem

    /** A bar or slider; [max] is null for "busy, no end known". */
    data class Level(
        override val index: Int,
        override val label: String?,
        val value: Int,
        val max: Int?,
        val adjustable: Boolean,
    ) : FormItem

    data class Picture(
        override val index: Int,
        override val label: String?,
        val bitmap: Bitmap,
        /** The picture's width in the game's own pixels. */
        val gameWidth: Int,
        val description: String?,
        val commands: List<FormCommand>,
    ) : FormItem

    data class Gap(override val index: Int, val heightPx: Int) : FormItem {
        override val label: String? get() = null
    }
}

enum class InputType { Text, Number, Decimal, Phone, Email, Url }

enum class ChoiceMode {
    /** Tapping an entry chooses it at once (a menu). */
    Tap,
    /** One of several. */
    Single,
    /** One of several, shown folded. */
    Popup,
    /** Any number. */
    Multiple,
}

data class ChoiceOption(val text: String, val bitmap: Bitmap?, val selected: Boolean)

/** What the player did on a [GameForm]. */
sealed interface FormAction {
    data class RunCommand(val command: FormCommand) : FormAction
    data class SetText(val index: Int, val text: String) : FormAction
    data class Choose(val index: Int, val option: Int, val selected: Boolean) : FormAction
    data class SetLevel(val index: Int, val value: Int) : FormAction
}

/**
 * Reads the game's screen into a [GameForm] and applies the player's [FormAction]s to it, through
 * the core's public screen classes (and [NineKeyScreens] for what they keep to themselves). Main thread.
 */
internal class GameFormReader {

    /** The commands of the last screen read, by [FormCommand.id]: the command and, for an item's, the item. */
    private val commandTargets = HashMap<Int, Pair<Command, Item?>>()

    /** Null when NineKey can't show this screen itself (it has a part the game draws itself). */
    fun read(screen: Displayable): GameForm? {
        commandTargets.clear()
        val kind: GameForm.Kind
        val items: List<FormItem>
        when (screen) {
            is Form -> {
                kind = GameForm.Kind.Form
                items = (0 until screen.size()).map { i ->
                    readItem(i, screen.get(i)) ?: return null
                }
            }
            is LcduiList -> {
                kind = GameForm.Kind.List
                val mode = when (NineKeyScreens.listType(screen)) {
                    Choice.MULTIPLE -> ChoiceMode.Multiple
                    Choice.EXCLUSIVE -> ChoiceMode.Single
                    else -> ChoiceMode.Tap
                }
                items = listOf(FormItem.Choices(0, null, mode, options(screen.size(), screen::getString, screen::getImage, screen::isSelected)))
            }
            is TextBox -> {
                kind = GameForm.Kind.TextBox
                items = listOf(textInput(0, null, screen.string, screen.maxSize, screen.constraints))
            }
            is Alert -> {
                kind = GameForm.Kind.Alert
                items = buildList {
                    screen.image?.let(::picture)?.let { (bitmap, width) -> add(FormItem.Picture(size, null, bitmap, width, null, emptyList())) }
                    screen.string?.takeIf { it.isNotBlank() }?.let { add(FormItem.Text(size, null, it, emptyList())) }
                    screen.indicator?.let { add(level(size, null, it)) }
                }
            }
            else -> return null
        }
        val commands = commandsOf(screen.commands.toList(), null)
        val dismiss = if (screen is Alert && commands.size == 1 && screen.commands.firstOrNull() == Alert.DISMISS_COMMAND) {
            commands.first()
        } else null
        return GameForm(
            id = System.identityHashCode(screen),
            kind = kind,
            title = screen.title?.takeIf { it.isNotBlank() },
            ticker = screen.ticker?.string?.takeIf { it.isNotBlank() },
            items = items,
            commands = commands,
            dismissCommand = dismiss,
        )
    }

    fun apply(screen: Displayable, action: FormAction) {
        when (action) {
            is FormAction.RunCommand -> {
                val (command, item) = commandTargets[action.command.id] ?: return
                if (item != null) NineKeyScreens.fireItemCommand(item, command) else screen.fireCommandAction(command)
            }
            is FormAction.SetText -> when (screen) {
                is TextBox -> runCatching { screen.string = action.text.take(screen.maxSize) }
                is Form -> (screen.itemAt(action.index) as? TextField)?.let { field ->
                    if (runCatching { field.string = action.text.take(field.maxSize) }.isSuccess) field.notifyStateChanged()
                }
            }
            is FormAction.Choose -> when (screen) {
                is LcduiList -> if (NineKeyScreens.listType(screen) == Choice.IMPLICIT) {
                    NineKeyScreens.tapListEntry(screen, action.option)
                } else {
                    screen.choose(action.option, action.selected)
                }
                is Form -> (screen.itemAt(action.index) as? ChoiceGroup)?.let { group ->
                    if (group.choose(action.option, action.selected)) group.notifyStateChanged()
                }
            }
            is FormAction.SetLevel -> (screen as? Form)?.let { form ->
                (form.itemAt(action.index) as? Gauge)?.takeIf { it.isInteractive && it.value != action.value }?.let {
                    it.value = action.value
                    it.notifyStateChanged()
                }
            }
        }
    }

    private fun readItem(index: Int, item: Item): FormItem? {
        val label = item.label?.takeIf { it.isNotBlank() }
        return when (item) {
            is StringItem -> FormItem.Text(index, label, item.text.orEmpty(), commandsOf(NineKeyScreens.itemCommands(item).toList(), item))
            is TextField -> textInput(index, label, item.string, item.maxSize, item.constraints)
            is ChoiceGroup -> {
                val mode = when (NineKeyScreens.choiceType(item)) {
                    Choice.MULTIPLE -> ChoiceMode.Multiple
                    Choice.POPUP -> ChoiceMode.Popup
                    else -> ChoiceMode.Single
                }
                FormItem.Choices(index, label, mode, options(item.size(), item::getString, item::getImage, item::isSelected))
            }
            is Gauge -> level(index, label, item)
            is ImageItem -> item.image?.let(::picture)?.let { (bitmap, width) ->
                FormItem.Picture(index, label, bitmap, width, item.altText, commandsOf(NineKeyScreens.itemCommands(item).toList(), item))
            } ?: FormItem.Text(index, label, item.altText.orEmpty(), emptyList())
            is DateField -> FormItem.Text(
                index, label,
                item.date?.let { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(it) }.orEmpty(),
                emptyList(),
            )
            is Spacer -> FormItem.Gap(index, item.minimumHeight)
            // Drawn by the game itself: only the core's own screen can show it.
            is CustomItem -> null
            else -> FormItem.Text(index, label, "", emptyList())
        }
    }

    private fun textInput(index: Int, label: String?, text: String?, maxSize: Int, constraints: Int) = FormItem.TextInput(
        index = index,
        label = label,
        text = text.orEmpty(),
        maxSize = maxSize,
        type = when (constraints and TextField.CONSTRAINT_MASK) {
            TextField.NUMERIC -> InputType.Number
            TextField.DECIMAL -> InputType.Decimal
            TextField.PHONENUMBER -> InputType.Phone
            TextField.EMAILADDR -> InputType.Email
            TextField.URL -> InputType.Url
            else -> InputType.Text
        },
        password = constraints and TextField.PASSWORD != 0,
        editable = constraints and TextField.UNEDITABLE == 0,
    )

    private fun level(index: Int, label: String?, gauge: Gauge) = FormItem.Level(
        index = index,
        label = label,
        value = gauge.value,
        max = gauge.maxValue.takeIf { it != Gauge.INDEFINITE },
        adjustable = gauge.isInteractive,
    )

    private fun picture(image: javax.microedition.lcdui.Image): Pair<Bitmap, Int>? =
        image.bitmap?.let { it to image.width }

    private fun options(
        count: Int,
        text: (Int) -> String?,
        image: (Int) -> javax.microedition.lcdui.Image?,
        selected: (Int) -> Boolean,
    ) = (0 until count).map { ChoiceOption(text(it).orEmpty(), image(it)?.bitmap, selected(it)) }

    private fun commandsOf(commands: List<Command>, item: Item?): List<FormCommand> {
        if (commands.isEmpty()) return emptyList()
        // Item commands keep the game's order (its default one first); a screen's go by importance.
        val ordered = if (item != null) commands else commands.sortedWith(compareBy({ rank(it.commandType) }, { it.priority }))
        val primaryAt = if (item != null) 0 else ordered.indexOfFirst { rank(it.commandType) <= 1 }
        return ordered.mapIndexed { i, command ->
            val id = System.identityHashCode(command) * 31 + (item?.let(System::identityHashCode) ?: 0)
            commandTargets[id] = command to item
            val role = when {
                i == primaryAt -> FormCommand.Role.Primary
                command.commandType == Command.EXIT -> FormCommand.Role.Exit
                command.commandType == Command.BACK || command.commandType == Command.CANCEL -> FormCommand.Role.Back
                else -> FormCommand.Role.Other
            }
            val label = if (command == Alert.DISMISS_COMMAND) "OK" else command.longLabel?.takeIf { it.isNotBlank() } ?: command.androidLabel
            FormCommand(id, label, role)
        }
    }

    private fun rank(type: Int) = when (type) {
        Command.OK -> 0
        Command.SCREEN -> 1
        Command.ITEM -> 2
        Command.HELP -> 3
        Command.STOP -> 4
        Command.CANCEL -> 5
        Command.BACK -> 6
        else -> 7 // EXIT
    }

    private fun Form.itemAt(index: Int): Item? = if (index in 0 until size()) get(index) else null

    /** Sets one entry; false when nothing changed. One-of-several choices can't be unchosen. */
    private fun Choice.choose(option: Int, select: Boolean): Boolean {
        if (option !in 0 until size()) return false
        val multiple = when (this) {
            is ChoiceGroup -> NineKeyScreens.choiceType(this) == Choice.MULTIPLE
            is LcduiList -> NineKeyScreens.listType(this) == Choice.MULTIPLE
            else -> false
        }
        if (!multiple && !select) return false
        if (isSelected(option) == select) return false
        setSelectedIndex(option, select)
        return true
    }
}
