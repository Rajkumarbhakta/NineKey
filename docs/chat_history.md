# NineKey — Chat History

A running log of every working session with Claude. Read this before starting a new chat; add a new dated entry at the end of each session.

---

## 2026-12-16 — Session 1: Project rules set up

**Discussed**
- Rajkumar set the standing rules for all future sessions:
  1. Plan source: `docs/NineKey — Product Plan.md`
  2. UI design source: `docs/NineKey app design.html`
  3. Always use the Android skills for Android work
  4. Always update this file (`docs/chat_history.md`)
  5. Read this file before starting a chat
  6. Always ask Rajkumar about doubts and decisions

**Done**
- Read the product plan (MVP v1.0 → v2.0 NineKey HD, week-1 bridge spike gate, Kotlin + Compose + M3 Expressive stack).
- Confirmed the design file exists (bundled HTML, ~7.7 MB — will be read in parts when needed).
- Saved the rules to Claude's project memory so they load in every session.
- Started this chat history file.

**Repo state**
- Branch `master`, last upstream commit `776f13e3 Version 1.9.1` (J2ME Loader).
- Untracked: `docs/`, `gradle/gradle-daemon-jvm.properties`, `.DS_Store`.

**Decisions (Rajkumar)**
- Rules also go in `CLAUDE.md` at the repo root → created.
- First task: the week-1 spike (Gate 1).

### Week-1 spike — step 1: build upstream unchanged ✅
- First build failed: `tsf.h` not found, because the `TinySoundFont` git submodule was never checked out.
- Fixed with `git submodule update --init --recursive` (pinned commit `92a8f0e`).
- `./gradlew :app:assembleDevDebug` → BUILD SUCCESSFUL → `J2ME_Loader-1.9.1-dev-2040-debug.apk`.
- Note: `gradlew` is not executable in this checkout; run it with `sh ./gradlew`.
- Toolchain: AGP 9.4.1, Gradle 9.6.0, JDK 25, compileSdk 37, NDK 29.0.14206865.

**How the core works (what the bridge must wrap)**
- Install: `ru.woesss.j2me.installer.AppInstaller` (JAR/JAD conversion)
- Library data: Room DB in `ru.playsoftware.j2meloader.appsdb`
- Launch: `Config.startApp(context, name, path, showSettings)` → `MicroActivity` (or `ConfigActivity` the first time)

**Decisions for step 2 (Rajkumar)**
- Modules: new modules — `:bridge` + a new UI module; `:app` becomes the core library.
- minSdk: 26 now.
- Test game: Rajkumar will provide a JAR he owns.
- Git/device: new branch `spike/bridge`, test on his phone `R9ZY30X6A8H`; no commits until he asks.
- Package name: `com.rkexus.ninekey` (debug builds add `.debug`).
- Flavours: NineKey builds against the core's `play` flavour only; `midlet` (game-as-APK) returns later with the homebrew-dev feature.
- Old J2ME Loader UI: hidden (no launcher icon), still in code.

### Week-1 spike — step 2: Compose screen + stub bridge (built, waiting on a test game)
**Module layout (branch `spike/bridge`, nothing committed yet)**
- `:app` → emulator core, now `com.android.library`. Only `app/build.gradle` changed; no Java code touched.
  - Removed app-only settings (applicationId, versioning, signing, shrinking, bundle, multidex, APK naming, locale config).
  - Added `buildConfigField VERSION_NAME "1.9.1"` (core code reads it) and `consumerProguardFiles`.
  - Flavours kept for upstream merges; `midlet` flavour no longer sets applicationId.
- `:bridge` (Kotlin) → `NineKeyBridge` interface + `CoreBridge` stub: `games` Flow (core `AppListModel`), `start()` (init work dir + DB), `importGame(uri)` (core `InstallerDialog`), `launch(game)` (`Config.startApp`).
- `:ninekey` (Kotlin + Compose, M3 Expressive 1.5.0, BOM 2026.12.00) → `LibraryActivity` + `LibraryScreen`: brand palette, game list, "Import games" button, empty-state note that NineKey contains no games.
- Root: `MIN_SDK` 26; Compose compiler plugin 2.4.21; `settings.gradle` includes `:bridge`, `:ninekey`.
- `:ninekey` uses compileSdk 37.1 (Compose 1.13 requires it); core stays on 37.
- Merged manifest: one launcher (`LibraryActivity`); old `MainActivity` has no intent filters; Application = core's `EmulatorApplication`.

**Verified on phone R9ZY30X6A8H**
- `./gradlew :ninekey:assembleDebug` OK; installs and opens with no crash.
- Fixed: Import button sat under the navigation bar → `navigationBarsPadding()`.

**Known spike limitations**
- First launch of each game opens the core's old settings screen (`ConfigActivity`), as upstream does.
- Import uses the core's old installer dialog.
- Core module still named "J2ME Loader" (rootProject.name); rename later.

### Week-1 spike — step 3: real game through the bridge → ✅ GATE 1 PASSED
- Test game: `DiamondRush_s40v3a-N6280.jar` (Rajkumar's copy; sits at the repo root, excluded from git via `.git/info/exclude`, never commit it). Pushed to the phone's Downloads.
- Import: "Import games" → system picker → core installer → "Application successfully installed" → Diamond Rush (Gameloft SA · 1.1.1) shows in the NineKey list with its icon; it is still there after an app restart.
- Launch from the NineKey card → core settings (first time) → START → game runs (Sound on/off menu + virtual keypad).
- Exit the game → back in the NineKey library; tap again → straight into the game. ✅

**Bugs found and fixed on the way**
1. Crash opening the core's `ConfigActivity`: the NineKey theme was set app-wide, so the core's screens lacked their theme attributes → `Theme.NineKey` is now only on `LibraryActivity`.
2. Settings screen + NineKey UI killed ~1 s after launch: the earlier crash left a half-written settings folder, so `MicroActivity` fell back to `ConfigActivity`, finished, and `MidletThread.destroyApp()` killed its own process. Upstream's debug manifest runs games in the main process, so that took the whole app down. → NineKey's manifest puts `MicroActivity` back in `:midlet` (as in upstream release builds). Games now always run isolated from the NineKey UI.

**Files changed in step 3:** `ninekey/src/main/AndroidManifest.xml` only.

**Notes for later**
- The core's exit path is "Exit → force-close confirmation"; the NineKey in-game overlay should replace this.
- The core shows a "J2ME Loader" document provider in the system picker; NineKey's will need renaming (guardrail 3).

**Next step**
- Rajkumar decides: commit the spike? what comes after Gate 1?
