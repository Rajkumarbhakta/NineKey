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

package javax.microedition.shell;

/**
 * NineKey's bridge into {@link MicroActivity}'s package-private error dialog, without changing
 * the core. It sits in the core's package only so it can override {@code showErrorDialog}:
 * when the core can't load a game it calls {@link #onLoadFailed} instead of showing its dialog.
 */
public abstract class NineKeyMicroActivity extends MicroActivity {

	@Override
	void showErrorDialog(String message) {
		onLoadFailed(message);
	}

	/** The core couldn't load the game (main thread); {@code message} is the core's error text. */
	protected abstract void onLoadFailed(String message);
}
