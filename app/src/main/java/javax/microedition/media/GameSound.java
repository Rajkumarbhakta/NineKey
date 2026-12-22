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

package javax.microedition.media;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * NineKey hook: one switch that silences every player of the running game at once (the in-game
 * Mute), without the game knowing. A player joins when it first starts and applies the switch
 * from then on; its own volume and mute, as the game set them, come back when the switch is off.
 * Never set, it changes nothing.
 */
public final class GameSound {
	/** A player that follows the switch. */
	public interface Listener {
		/** The switch changed: apply the volume again. */
		void onGameMuteChanged();
	}

	private static volatile boolean muted;
	private static final Set<Listener> players =
			Collections.newSetFromMap(new WeakHashMap<>());

	private GameSound() {}

	public static boolean isMuted() {
		return muted;
	}

	public static void setMuted(boolean muted) {
		List<Listener> copy;
		synchronized (players) {
			if (GameSound.muted == muted) {
				return;
			}
			GameSound.muted = muted;
			copy = new ArrayList<>(players);
		}
		for (Listener player : copy) {
			try {
				player.onGameMuteChanged();
			} catch (RuntimeException ignored) {
				// A player in a bad state keeps its old volume.
			}
		}
	}

	public static void register(Listener player) {
		synchronized (players) {
			players.add(player);
		}
	}
}
