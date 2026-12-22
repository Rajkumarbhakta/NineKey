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
 * NineKey hook: the clock a game reads. When a game is imported, its calls to
 * {@code System.currentTimeMillis()} and {@code Thread.sleep(long)} are sent here instead
 * (see {@code ru.woesss.j2me.installer.GameClockRewrite}). At speed 1 both behave exactly as
 * the originals; at speed 2 the game's time runs twice as fast and its sleeps are halved, which
 * is how fast-forward works. The game's time never jumps back when the speed changes.
 */
public final class GameClock {
	/** A fixed point the game's time is counted from: game time = game + (real - real0) * speed. */
	private static final class Base {
		final long real;
		final long game;
		final float speed;

		Base(long real, long game, float speed) {
			this.real = real;
			this.game = game;
			this.speed = speed;
		}
	}

	private static volatile Base base;

	static {
		long now = System.currentTimeMillis();
		base = new Base(now, now, 1f);
	}

	private GameClock() {}

	/** The speed the game runs at: 1 is normal. */
	public static float getSpeed() {
		return base.speed;
	}

	/** Sets the speed (above 0); the game's time carries on from where it is. */
	public static synchronized void setSpeed(float speed) {
		if (!(speed > 0f)) {
			throw new IllegalArgumentException("speed " + speed);
		}
		long now = System.currentTimeMillis();
		base = new Base(now, gameTime(base, now), speed);
	}

	/** Replaces {@code System.currentTimeMillis()} in game code. */
	public static long currentTimeMillis() {
		Base b = base;
		long now = System.currentTimeMillis();
		return b.speed == 1f ? b.game + (now - b.real) : gameTime(b, now);
	}

	/** Replaces {@code Thread.sleep(long)} in game code. */
	public static void sleep(long millis) throws InterruptedException {
		float speed = base.speed;
		Thread.sleep(speed == 1f || millis <= 0 ? millis : (long) (millis / speed));
	}

	private static long gameTime(Base b, long now) {
		return b.game + (long) ((now - b.real) * (double) b.speed);
	}
}
