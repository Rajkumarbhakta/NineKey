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

package ru.woesss.j2me.installer;

import android.util.Log;

import com.android.dx.cf.cst.MethodRefRemap;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * NineKey hook: while a game is converted, its calls to {@code System.currentTimeMillis()} and
 * {@code Thread.sleep(long)} are sent to {@link javax.microedition.shell.GameClock}, which
 * behaves the same at normal speed and lets NineKey fast-forward the game.
 * <p>
 * {@code sleep(50)} written inside a class that extends {@code Thread} names that class, not
 * {@code Thread}, so the game's classes are read first to know which of them are threads.
 */
final class GameClockRewrite {
	private static final String TAG = "GameClockRewrite";
	static final String CLOCK = "javax/microedition/shell/GameClock";
	private static final String THREAD = "java/lang/Thread";
	private static final String SLEEP = "sleep";
	private static final String SLEEP_DESC = "(J)V";

	private GameClockRewrite() {}

	/** Turns the rewrite on for the conversion of {@code jar} that follows. */
	static void prepare(File jar) {
		Set<String> threads = threadClasses(jar);
		MethodRefRemap.setRule((className, name, descriptor) -> {
			if (SLEEP.equals(name) && SLEEP_DESC.equals(descriptor)
					&& (THREAD.equals(className) || threads.contains(className))) {
				return CLOCK;
			}
			if ("currentTimeMillis".equals(name) && "()J".equals(descriptor)
					&& "java/lang/System".equals(className)) {
				return CLOCK;
			}
			return null;
		});
	}

	/** Turns the rewrite off again. */
	static void clear() {
		MethodRefRemap.setRule(null);
	}

	/**
	 * The game's classes whose {@code sleep(long)} is {@code Thread}'s: they extend it (directly or
	 * through other game classes) and none of them on the way declares its own.
	 */
	private static Set<String> threadClasses(File jar) {
		Map<String, String> supers = new HashMap<>();
		Set<String> ownSleep = new HashSet<>();
		try (ZipFile zip = new ZipFile(jar)) {
			Enumeration<? extends ZipEntry> entries = zip.entries();
			while (entries.hasMoreElements()) {
				ZipEntry entry = entries.nextElement();
				if (entry.isDirectory() || !entry.getName().endsWith(".class")) {
					continue;
				}
				try (InputStream in = zip.getInputStream(entry)) {
					readClass(readAll(in), supers, ownSleep);
				} catch (IOException | RuntimeException e) {
					Log.w(TAG, "skipped " + entry.getName(), e);
				}
			}
		} catch (IOException e) {
			Log.w(TAG, "can't read " + jar, e);
		}
		Set<String> threads = new HashSet<>();
		for (String name : supers.keySet()) {
			String c = name;
			int depth = 0;
			while (c != null && !THREAD.equals(c) && !ownSleep.contains(c) && depth++ < 64) {
				c = supers.get(c);
			}
			if (THREAD.equals(c)) {
				threads.add(name);
			}
		}
		return threads;
	}

	/** Notes the class's name, superclass, and whether it declares {@code sleep(J)V}. */
	private static void readClass(byte[] bytes, Map<String, String> supers, Set<String> ownSleep)
			throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
		if (in.readInt() != 0xCAFEBABE) {
			return;
		}
		in.readUnsignedShort(); // minor
		in.readUnsignedShort(); // major
		int count = in.readUnsignedShort();
		String[] utf8 = new String[count];
		int[] classNameIndex = new int[count];
		for (int i = 1; i < count; i++) {
			int tag = in.readUnsignedByte();
			switch (tag) {
				case 1: utf8[i] = in.readUTF(); break;
				case 7: classNameIndex[i] = in.readUnsignedShort(); break;
				case 8: case 16: case 19: case 20: in.skipBytes(2); break;
				case 15: in.skipBytes(3); break;
				case 3: case 4: case 9: case 10: case 11: case 12: case 17: case 18: in.skipBytes(4); break;
				case 5: case 6: in.skipBytes(8); i++; break;
				default: throw new IOException("constant pool tag " + tag);
			}
		}
		in.readUnsignedShort(); // access
		String self = utf8[classNameIndex[in.readUnsignedShort()]];
		int superIndex = in.readUnsignedShort();
		String parent = superIndex == 0 ? null : utf8[classNameIndex[superIndex]];
		if (self == null) {
			return;
		}
		supers.put(self, parent);
		in.skipBytes(2 * in.readUnsignedShort()); // interfaces
		skipMembers(in, null, null); // fields
		if (skipMembers(in, utf8, SLEEP)) {
			ownSleep.add(self);
		}
	}

	/** Skips fields or methods; true if one is named {@code name} with descriptor (J)V. */
	private static boolean skipMembers(DataInputStream in, String[] utf8, String name)
			throws IOException {
		boolean found = false;
		int members = in.readUnsignedShort();
		for (int m = 0; m < members; m++) {
			in.readUnsignedShort(); // access
			int nameIndex = in.readUnsignedShort();
			int descIndex = in.readUnsignedShort();
			if (name != null && name.equals(utf8[nameIndex]) && SLEEP_DESC.equals(utf8[descIndex])) {
				found = true;
			}
			int attributes = in.readUnsignedShort();
			for (int a = 0; a < attributes; a++) {
				in.readUnsignedShort();
				in.skipBytes(in.readInt());
			}
		}
		return found;
	}

	private static byte[] readAll(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int n;
		while ((n = in.read(buffer)) > 0) {
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}
}
