/*
 * Copyright 2026 NineKey
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package javax.microedition.lcdui;

import java.lang.reflect.Field;

import javax.microedition.lcdui.event.CommandActionEvent;

import androidx.appcompat.app.AlertDialog;

/**
 * NineKey's bridge into the core's game screens (lists, forms, text boxes and alerts), without
 * changing the core. It sits in the core's package only to reach what the core keeps to itself:
 * an item's commands, a list's tap, and which kind of list or choice it is. NineKey draws these
 * screens itself and passes the player's choices back through here, as the core's views would.
 */
public final class NineKeyScreens {

	private NineKeyScreens() {
	}

	/** Exactly as if the player tapped entry {@code index} of the core's list view. */
	public static void tapListEntry(List list, int index) {
		if (index >= 0 && index < list.size()) {
			list.onItemClick(null, null, index, index);
		}
	}

	/** {@link Choice#EXCLUSIVE}, {@link Choice#MULTIPLE} or {@link Choice#IMPLICIT}. */
	public static int listType(List list) {
		Integer type = intField(List.class, list, "listType");
		return type != null ? type : Choice.IMPLICIT;
	}

	/** {@link Choice#EXCLUSIVE}, {@link Choice#MULTIPLE} or {@link Choice#POPUP}. */
	public static int choiceType(ChoiceGroup group) {
		Integer type = intField(ChoiceGroup.class, group, "choiceType");
		return type != null ? type : Choice.EXCLUSIVE;
	}

	/** The commands the game put on one item of a form (its default one first). */
	public static Command[] itemCommands(Item item) {
		return item.commands.toArray(new Command[0]);
	}

	/** As if the player chose {@code command} from the item's menu in the core's form view. */
	public static void fireItemCommand(Item item, Command command) {
		ItemCommandListener listener = item.listener;
		if (listener != null && item.commands.contains(command)) {
			Display.postEvent(CommandActionEvent.getInstance(listener, command, item));
		}
	}

	/** The core's own dialog for an alert while it shows one, or null. Main thread. */
	public static AlertDialog alertDialog(Alert alert) {
		try {
			Field field = Alert.class.getDeclaredField("alertDialog");
			field.setAccessible(true);
			return (AlertDialog) field.get(alert);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	private static Integer intField(Class<?> type, Object target, String name) {
		try {
			Field field = type.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(target);
		} catch (ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}
}
