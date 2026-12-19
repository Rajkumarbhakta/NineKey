/*
 *  Copyright 2026 NineKey
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package ru.woesss.j2me.installer;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.Nullable;

import io.reactivex.Single;
import ru.playsoftware.j2meloader.appsdb.AppRepository;
import ru.woesss.j2me.jar.Descriptor;

/**
 * Part of NineKey's bridge, not of the core: opens the core's {@link AppInstaller} steps
 * (package-private there) to NineKey's own import screen. It only calls the installer the
 * way the core's own {@code BatchInstallerDialog} does, one blocking step at a time, and must
 * be called off the main thread.
 */
public final class NineKeyInstallerAccess {
	public static final int STATUS_OLDEST = AppInstaller.STATUS_OLDEST;
	public static final int STATUS_EQUAL = AppInstaller.STATUS_EQUAL;
	public static final int STATUS_NEWEST = AppInstaller.STATUS_NEWEST;
	public static final int STATUS_NEW = AppInstaller.STATUS_NEW;
	public static final int STATUS_UNMATCHED = AppInstaller.STATUS_UNMATCHED;
	public static final int STATUS_NEED_JAD = AppInstaller.STATUS_NEED_JAD;
	public static final int STATUS_SUCCESS = AppInstaller.STATUS_SUCCESS;

	private NineKeyInstallerAccess() {
	}

	public static AppInstaller create(Uri uri, Application app, AppRepository repository) {
		return new AppInstaller(null, uri, app, repository);
	}

	/** Reads the file's descriptor and compares it with the installed games. */
	public static int loadInfo(AppInstaller installer) {
		return Single.<Integer>create(installer::loadInfo).blockingGet();
	}

	/** For a JAD whose JAR the user picked as a separate file. */
	public static int useJar(AppInstaller installer, Uri jar) {
		return installer.updateInfo(jar).blockingGet();
	}

	/** Converts and installs; only call when {@link AppInstaller#getJar()} is set (no download). */
	public static int install(AppInstaller installer) {
		return Single.<Integer>create(installer::install).blockingGet();
	}

	@Nullable
	public static Descriptor descriptor(AppInstaller installer) {
		return installer.getNewDescriptor();
	}

	public static void cleanUp(AppInstaller installer) {
		installer.deleteTemp();
		installer.clearCache();
	}
}
