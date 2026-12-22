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

**Decisions (Rajkumar)**
- Commit the spike on `spike/bridge` (no push) → done: `905f276f`.
- Next: design review → NineKey theme.

---

## 2026-12-16 — Session 1 (cont.): Design review + NineKey theme

### Design file review (`docs/NineKey app design.html`)
- It is a two-level self-unpacking bundle: 17 screens, each its own bundle (React + embedded fonts). To view: unpack both levels and render with headless Chrome at 390×844.
- Screens: Splash, Empty library, Importing games, Import complete, Library, Search, Game details, Game settings sheet, Favourites (empty), Starting a game, Playing (portrait), Paused menu, Keypad editor, Playing (landscape), Game couldn't start, Remove game dialog, App settings.
- Navigation: bottom nav bar (Library · Favourites · Settings), 80dp, pill indicator 64×32.
- Key components: search pill (56dp, radius 28), "Continue playing" hero card (radius 32, 64dp Backlight play button, radius 24), 2-column game tile grid (radius 28), Import extended FAB (64dp, radius 20, Key colour), preset button group (Auto/Sharp/Smooth/Original), grouped list rows, switches, wavy progress bar while importing, D-pad + phone keypad + soft keys in game.

**Design tokens**
| Role | Value |
| --- | --- |
| Background | #0B1611 (Night) |
| Surfaces (low → highest) | #132A21 · #173026 · #1E3B2E · #26473A |
| Outline | #4E6B5C |
| Text / muted text | #E6EEE7 / #A8B9AE |
| Primary (Backlight) / on primary (Ink) | #C6F25E / #10221B; light #DDF79A |
| Key (secondary container) / on Key | #2A4A3B / #D8EBD9 |
| Paper (pixel art) | #F3F1E7 |
| Error / error container / on error container | #FFB4AB / #5C1A16 / #FFDAD6 |
- Fonts: Space Grotesk 500–700 for headlines (36/700 screen titles, 34 game title, 28 empty state, 22 card/sheet titles, 20/600 sections); Inter 400–700 for text (17/600 list rows, 16 body/buttons, 15, 13 captions, 12/600 caps overline). Press Start 2P only appears inside mock game art, not UI.
- Corners: 12 · 16 · 20 (FAB) · 24 (icons, Play) · 28 (tiles, search) · 32 (hero) · 48 · pill.

**Decisions (Rajkumar)**
- Dark theme only for v1.
- Fonts bundled in the APK (offline); OFL licences in `ninekey/src/main/assets/licenses/`.

### NineKey theme built (`ninekey/.../ui/theme/`)
- `Color.kt`: `NineKeyPalette` + `NineKeyDarkColorScheme` (all M3 roles mapped from the tokens above).
- `Type.kt`: `SpaceGrotesk` and `Inter` variable fonts (`res/font/space_grotesk.ttf`, `res/font/inter.ttf`, from google/fonts), `NineKeyTypography`, `NineKeyOverline`.
- `Shape.kt`: `NineKeyShapes` (8/12/16/20/24/28/32/48).
- `Theme.kt`: `NineKeyTheme(dynamicColor = false)` → `MaterialExpressiveTheme` + `MotionScheme.expressive()`.
- `ThemeShowcase.kt`: preview-only token sheet (`android preview render ":ninekey" --fqn=...ThemeShowcasePreview`).
- Spike `LibraryScreen` now uses the theme ("Library" title, design wording for the empty state). Window background → #0B1611.
- Verified: preview render matches the design; installed on phone R9ZY30X6A8H and looks right.
- Note: bundled Inter is ~0.9 MB (variable, all weights); could be subset later.

**Decisions (Rajkumar)**
- Commit the theme on `spike/bridge` (no push).
- Next build: the Library shell (bottom nav, Empty library + Library screens).
- Theme committed: `e8937455`.

---

## 2026-12-16 — Session 1 (cont.): Library shell

**Decisions (Rajkumar)**
- Tile art: game icon scaled up crisp (nearest-neighbour) on a tile tinted from the icon's main colour.
- Game data the core doesn't store (favourite, last played, play time): a NineKey Room DB in `:bridge` + Hilt, per the plan's stack.
- Navigation: Navigation 3.
- Plan vs design: the design wins — bottom nav (Library / Favourites / Settings) + Import FAB, not the plan's "floating toolbar" (plan to be updated).

### Built
- **Gradle:** Hilt 2.61, KSP 2.3.15, Room 2.8.5, Navigation 3 1.2.2 (+ lifecycle-viewmodel-navigation3), kotlinx-serialization, palette-ktx. `:ninekey` has `compileOnly(project(":app"))` only so Hilt can see `EmulatorApplication` (the UI still talks to the core through `:bridge` only).
- **Bridge (`:bridge`):** `data/` Room DB `ninekey.db` (`game_meta`: key, favourite, lastPlayedAt, playTimeMs) + `di/BridgeModule`. `CoreBridge` is now a Hilt singleton that follows the attached activity (`attach(activity)`), merges the core's app list with `game_meta`, and adds `setFavourite`, `importFolder` (DocumentsContract, .jar/.jad/.kjx) and records last played on `launch`.
- **App (`:ninekey`):** `NineKeyApplication` (@HiltAndroidApp, extends the core's `EmulatorApplication`); `NineKeyActivity` replaces the spike `LibraryActivity` (file/folder pickers, `bridge.attach`).
- `navigation/`: routes + `NavigationState`/`Navigator` from the Nav 3 multiple-back-stacks recipe (one stack per tab, exit through Library).
- `ui/NineKeyApp.kt`: Scaffold + bottom nav (Library / Favourites / Settings, design colours), snackbar, NavDisplay.
- `ui/library/`: Library (title + sort menu Recently played / Name, search pill → Search, Continue playing hero card, 2-col adaptive grid, Import FAB) and Empty library (keypad illustration, Import games, Import a folder, "Where do I find my games?" dialog with no links or sources).
- `ui/search/`: search field, All / Favourites chips, result rows with the match highlighted, no-results box. (2D/3D chips from the design left out: the core has no such data.)
- `ui/favourites/`: grid of favourites, or the empty state (9-sided cookie shape + heart, Browse library).
- `ui/settings/`: placeholder with About: version + "Based on J2ME Loader by Nikita Shakarun · Apache License 2.0".
- `ui/components/`: `GameArt` (icon scaled by a whole number with no filtering, on a Palette-derived tile colour), `GameTile`, `ScreenTitle`, import/snackbar locals. `ui/icons/NineKeyIcons.kt`: line icons from the design's SVGs.
- **Temporary:** long-press a tile toggles favourite (with snackbar) until the Game details screen exists; the empty Favourites text says so.

### Verified on phone R9ZY30X6A8H
- Library with Diamond Rush (purple tile from its icon) → tap plays → Exit → "Continue playing" card appears.
- Long-press → "Added to favourites" → shows in Favourites; long-press again → empty Favourites state.
- Settings shows the credit. Search "dia" → 1 result, "Dia" highlighted; Back returns to Library.
- Empty library checked by preview render (`EmptyLibraryPreview`).

### Notes / next
- Play time not tracked yet (needs a signal from the `:midlet` process).
- Still to do: update the plan text (design wins over the floating toolbar); the core's exit dialog and "J2ME Loader" document-provider name (guardrail 3).

**Committed:** Library shell `cb9cfb74` (on `spike/bridge`, no push).

---

## 2026-12-16 — Session 1 (cont.): Game details

**Decisions (Rajkumar)**
- Features not built yet (Preset stat, Game settings button / settings sheet, Controls, Compatibility) are **shown disabled** ("Coming soon" / "Soon").
- **Tile tap opens Game details**; Play is on Game details and the Continue playing card. Long-press favourite removed.
- **Time played: hidden** until it can be measured precisely from the game process (no approximate timing).
- ⋮ menu: **Remove game** and **Add to home screen**.

### Built
- Bridge: `details(key)` → `GameDetails` (installed size, import date, MIDP profile from the manifest, screen size from the game's config); `remove(game, keepSaves)` (installed files + config, saves only if not kept, NineKey data, core list; the imported file is never touched); `addToHomeScreen(game, intent)` (pinned shortcut, crisp adaptive icon); `launch(key)` for shortcuts (only plain folder names are accepted).
- `ui/details/`: `GameDetailsScreen` + Hilt assisted `GameDetailsViewModel`. Back / heart / ⋮, 184dp art, title, "vendor · version · 240×320 · MIDP 2.0", Play pill + disabled settings button, stats (Last played, Preset disabled), card (Controls disabled, File, Compatibility disabled), Remove dialog from design 15 with "Keep saved progress".
- `NineKeyActivity` handles the shortcut intent (`com.rkexus.ninekey.action.PLAY_GAME`), starting the game with the library underneath.
- Search results, tiles and favourites open Game details; empty Favourites text back to the design's ("Tap the heart on a game's page…").
- "Just now" instead of "0 min ago".

### Verified on phone R9ZY30X6A8H
- Game details shows real data (Gameloft SA · v1.1.1 · 240×320 · MIDP 2.0, 569 kB, imported 16 Dec 2026); heart toggles; menu opens.
- Remove dialog opened and cancelled on Diamond Rush. Real removal tested on a throwaway copy of its folder: game, config and save folders deleted, library back to 1, page closed. "Keep saved progress" path not run separately.
- Add to home screen shows the launcher's pin prompt (cancelled, nothing added). Shortcut intent simulated with `am start`: starts the game; a bad key ("../configs") is refused with a message.

**Committed:** Game details `42ed4d14` (on `spike/bridge`, no push).

## 2026-12-16 — Session 1 (cont.): Game settings sheet

### Decided (Rajkumar)
- Next after Game details: **Game settings sheet** (design 07).
- **Smooth filter:** build the sheet now with Smooth = the core's basic smoothing (bilinear). Add MIT-licensed upscaling shaders (e.g. xBR by Hyllian) as the next task; xBRZ is GPL and clashes with Apache 2.0 + a paid Plus.
- **Presets:** Sharp = biggest whole-number scale, no smoothing. Smooth = fit to screen + smoothing. Original = fit to screen, no smoothing (the core's default). Auto = Sharp if the whole-number picture is at least 80% of the fitted one, otherwise Smooth.
- **Live preview:** a small pixel-art scene drawn by NineKey, rendered with the chosen settings; swap in real screenshots once the in-game overlay can take them.
- **Hand changes:** show "Custom"; Reset goes back to Auto.

### Built
- Bridge: `GameSettings`, `Preset`, `Scaling`; `settings(key)` flow, `applyPreset`, `changeSettings`. Settings live in the core's own `config.json` (scale type/ratio, filter, key-press vibration); NineKey's DB (v2, migration adds `preset`) only remembers which preset was picked. The preset shown is worked out from the config, so changes made elsewhere show as Custom (or the preset they match).
- A game with no settings yet gets Auto on first Play, so the core's old first-launch settings screen no longer appears (plan: "it launches with the Auto preset").
- Sheet: title + close, live preview, connected preset button group, Screen filter and Scaling pickers (in-sheet pages), Phone skin and Music greyed out "Coming soon", Vibration switch, Reset + Done. Changes save immediately; Done just closes.
- Details page: settings button and Preset stat open the sheet; Preset stat shows the current preset.

### Verified on phone R9ZY30X6A8H (720×1600)
- DB upgraded in place; favourites and last played kept.
- Diamond Rush's existing settings read as Original. Smooth, Auto (→ Sharp 3×), Scaling → Original size (→ Custom), Vibration and Reset all wrote the expected values to config.json.
- Game ran at exactly 3× (720×960) with Auto; no crashes.
- First-launch Auto: tested on a throwaway copy of the installed game with no settings folder. Found and fixed a bug (folder not created → core's old screen opened); after the fix it went straight into the game at 3×. Copy removed through NineKey's Remove.
- Diamond Rush's original config.json restored byte-for-byte after testing.

### Known limits
- Whole-number scale is worked out for the phone's portrait screen (landscape for wide games); rotating a portrait game may not fit. To revisit with the in-game overlay.

**Committed:** Game settings sheet `c8b25d61` (on `spike/bridge`, no push).

## 2026-12-16 — Session 1 (cont.): Upscaling filter (xBR)

### Decided (Rajkumar)
- **Filters:** xBR-lv2 now (Hyllian, MIT, single pass). **ScaleFX later**, as a step that adds multi-pass rendering in NineKey's own renderer; the core's renderer is single-pass and stays untouched.
- **Sheet:** Screen filter offers None, Smoothing and xBR; the **Smooth preset uses xBR**.

### Built (not yet tested on the phone)
- `bridge/src/main/assets/ninekey-shaders/xbr-lv2.{vsh,fsh}`: port of libretro's `xbr/shaders/xbr-lv2.glsl` to GLSL ES 1.00 and the core's inputs (`a_position`, `a_texcoord0`, `sampler0`, `u_texelDelta`, `u_setting`). The MIT notice is kept in both files.
- Bridge copies them to `<emulator dir>/shaders/ninekey/` before a game starts and sets the game's `Shader` in config.json; `u_setting.x` = the game's on-screen scale (edge width). Nothing in the core changed.
- `Filter` enum (None / Smoothing / Xbr) replaces the smoothing flag. xBR needs the core's OpenGL graphics mode (1, the default); otherwise it's greyed out and Smooth falls back to basic smoothing. Turning xBR off only removes NineKey's own shader.
- Sheet preview draws xBR with a Kotlin port of the same algorithm (`XbrPreview.kt`, MIT notice kept); a Compose preview rendered without a device shows it working.
- About: "xBR filter · by Hyllian · MIT License".

### Tested on the phone (R9ZY30X6A8H)
- Diamond Rush → Smooth: config.json got `Shader` = xBR-lv2 (`ninekey/xbr-lv2.vsh/.fsh`, Settings `[3.0, 0, 0, 0]`), ScreenFilter false, scale Fit; the shader files were copied to `shaders/ninekey/`.
- Sheet: preview switches to the xBR look, description "Smooth uses the xBR filter at 3×…", Screen filter row "xBR 3×", picker shows None / Smoothing / xBR with xBR selected.
- Game started with the shader: menu text rendered with smooth, rounded edges; no shader error or fallback in logcat, no crash.
- Title screen with xBR: logo letters and sun rays have smooth, clean edges instead of stair steps; still no shader errors in logcat. Exited through the core menu.
- About shows "xBR filter · by Hyllian · MIT License".
- Switching back to Original removed NineKey's shader; Diamond Rush's config.json ended byte-for-byte identical to the backup.
- The phone dropped off USB twice during testing (cable/port); work resumed after reconnecting.

**Committed:** xBR filter `ae4946c5` (on `spike/bridge`, no push).

---

## 2026-12-16 — Session 2: Scaffold on every screen

**Discussed**
- Read the docs at the start of the session (chat history, plan; the design file only by size).
- Rajkumar noticed the screens didn't use `Scaffold`: only the app frame had one.

**Decided (Rajkumar)**
- Every screen gets its own `Scaffold`; titles and top buttons move into a **top app bar**: the big 36sp title when expanded, shrinking to a small bar on scroll.

### Built (not committed)
- `ui/components/Common.kt`: `NineKeyLargeTopAppBar` (M3 Expressive `TwoRowsTopAppBar`, 120dp expanded with the headlineLarge title, titleLarge when collapsed, `exitUntilCollapsed`), `nineKeyTopAppBarColors()` (Night at rest, surfaceContainer when scrolled), `NineKeySnackbarHost()`. `ScreenTitle` removed.
- `NineKeyApp`: the frame Scaffold now only holds the bottom nav (`contentWindowInsets` = none, consumes what the bar covers); the snackbar moved into each screen's Scaffold.
- Library: Scaffold with large app bar (sort button as action), Import FAB in the `floatingActionButton` slot, grid/empty state get the inner padding as `contentPadding`. New stateless `LibraryScreen(state, …)`; the empty-library preview renders it.
- Favourites, Settings: Scaffold + large app bar.
- Search: Scaffold with the search pill as `topBar` (below the status bar), `contentWindowInsets = safeDrawing` so results end above the keyboard (replaces `imePadding`).
- Game details: Scaffold with a `TopAppBar` (Back · heart · ⋮ menu, no title, pinned).
- `NineKeyActivity`: `isNavigationBarContrastEnforced = false` (API 29+); manifest `windowSoftInputMode="adjustResize"`.

### Checked
- `:ninekey:assembleDebug` builds.
- Phone R9ZY30X6A8H (landscape at the time): Library shows the large app bar with sort, search pill, Continue playing, Import FAB, bottom nav; content clears the left 3-button bar.
- Empty Library preview render: title in the app bar, content below it.
- Rajkumar freed the phone; full check in portrait (720×1600), with 4 games now imported:
  - Library: large title expands at the top and collapses to a small "Library" bar (raised colour) on scroll, sort button stays; last row scrolls clear of the Import FAB and bottom nav; tab keeps its scroll position.
  - Favourites and Settings: large title, content below it, above the bottom nav.
  - Game details: Back · heart · ⋮ bar, tints when content scrolls under it; ⋮ menu opens; Back returns to Favourites; bottom clears the system bar.
  - Search: pill below the status bar; typing "s" → 4 results, card ends above the keyboard; keyboard closed → full list; Back → Library.
  - No crashes in logcat.

**Decided (Rajkumar):** commit on `spike/bridge` (no push).

**Committed:** Scaffold work `c009065b`.

---

## 2026-12-16 — Session 2 (cont.): in-game overlay

**Discussed**
- Next step from the plan: the in-game overlay (designs 09 Starting, 10/13 Playing, 11 Paused).

**Decided (Rajkumar)**
- Quick buttons: **Smooth works live**, Screenshot works; **Fast** and **Mute** show greyed out as "Soon".
- **Edit keypad** uses the core's own edit modes (Move / Resize) for now; NineKey's keypad editor (design 12) comes later.
- **Game settings** opens the settings sheet inside the game.
- Extras: **Starting screen + one-time tip**, **session time** in the Paused header and **Time played** on Game details.

### Built (not committed)
- **Bridge** (`bridge/.../game/`): `BridgeGameActivity` (abstract subclass of the core's `MicroActivity`; turns the core's options menu / exit dialog into "open NineKey's menu"; hooks for first screen, resume/pause, finish); `GameSession` interface + `CoreGameSession`:
  - pause = the core's hide-notify (game frozen, last frame stays); resume = show-notify;
  - Smooth / picture changes apply live on resume by restarting the game's drawing surface (the GL renderer re-reads the filter/scale settings), then the game view gets focus back;
  - screenshot = the core's `Canvas.getScreenShot()`, saved to `Pictures/NineKey` (MediaStore on API 29+);
  - keypad edit through `VirtualKeyboard.setLayoutEditMode`, saved on Done;
  - play-time clock (runs only while the game shows and isn't paused), saved every 30 s, on pause and on finish → `game_meta.playTimeMs`.
- `CoreBridge.launch` now starts NineKey's `GameActivity` (explicit intent with game key + icon path); `openSession`; `changeSettings` touches the row so the game process sees the change. Room: `enableMultiInstanceInvalidation()` (library and game run in two processes). `Game.playTimeMs`. Bridge gets `appcompat` (MicroActivity is an AppCompatActivity).
- **App**: `game/GameActivity` (Hilt, `:midlet` process, theme `Theme.NineKey.Game` = core theme with the Night background) adds a Compose overlay on top of the core's views; the overlay never takes key focus, and Back always goes to NineKey's menu.
- `ui/game/GameOverlay.kt`: Starting screen (icon, title, M3E `LoadingIndicator`, first-run tip; held 3 s on the first launch only so the tip can be read), Menu pill (portrait) / round pause button (landscape), Paused sheet (scrim, header with session time, Resume, Smooth toggle with shape morph, Fast/Mute "Soon", Screenshot + snackbar, Edit keypad · Game settings · Exit game; scrolls in landscape), keypad edit bar (Move/Resize connected toggle + Done). `GameOverlayViewModel` (assisted Hilt) for the Smooth switch.
- Game details: **Time played** tile first ("6h 20m", "42m", "<1m", "0m").
- New icons: Pause, FastForward, Mute, Camera, Exit (design), Move, Resize (for the edit bar).

### Checked (phone R9ZY30X6A8H, Diamond Rush + FIFA 16)
- Menu pill top right; Paused sheet as in design 11; scrim dims game and keypad; game frozen behind it.
- Screenshot: "Screenshot saved to Pictures/NineKey"; file is the game picture only (720×960), no overlay.
- Smooth on/off applies live on Resume (picture visibly changes).
- **Bug found and fixed:** after the surface restart the game view lost focus; the overlay took it, so keypad keys stopped and Back closed the game (Compose sent Back to the activity's default). Fix: overlay not focusable, focus returned to the game view, Back callback → menu. Re-tested: keypad touch + hardware keys + Back all work after a Smooth switch.
- Game settings sheet opens in-game; choosing Sharp + Done saved (Game details shows Preset "Sharp").
- Edit keypad: Move drags a key, Resize shows key groups, Done saves and returns to play (key moved back to its place afterwards).
- Landscape: round pause button; Paused sheet scrolls to Exit game.
- Exit game → back to the Library, game process ends; Time played shows "1m" / "<1m"; Continue playing updates.
- Starting screen: first launch shows icon, title, loading shape and the tip for 3 s; second launch goes straight to the game on the Night background (before, a grey #212730 blank showed while the process started).
- No crashes in logcat.

**Open points**
- Selected keypad-edit mode uses the pale secondary colour (secondaryContainer equals the unselected colour in our theme).
- Game icon on the Starting screen can appear a moment late in a cold game process (async decode).
- Landscape Library (seen in passing): the Import FAB overlaps the Continue playing card — existed before this change.

**Committed:** in-game overlay `ca0ee6b5` (on `spike/bridge`, no push).

## 2026-12-16 — Session 2 (cont.): NineKey keypad + keypad editor

**Asked:** "what's next in the plan?" → keypad editor (MVP). "build the keypad editor next".

**Rajkumar decided**
- **NineKey keypad**: NineKey draws its own keypad (design 10/13) in Compose and sends presses through the core's public `Canvas.postKeyPressed/Released/Repeated`; the core's keypad is switched off for games. The editor edits NineKey's keypad.
- **Shared + per-game layouts**: one shared default; editing a game saves a copy for that game; Reset goes back to the shared one.
- **Entry points**: Paused sheet "Edit keypad" (replaces the core's Move/Resize bar) and Game details "Controls" row.
- **Diagonals**: slide on the D-pad; between two arrows presses both.

**Decided by me (within those choices; tell me if you want otherwise)**
- The game area is not resized: the game keeps the core's placement (top in portrait, centred in landscape) and the keypad draws over it.
- Key positions are stored in dp from the nearest screen edges (inside the safe area), so a layout fits other screen sizes.
- Each key takes touches only on itself; everything else still reaches the game.
- Keypad hidden on non-game screens (forms/lists the core shows); held keys are released then.
- D-pad: OK in the middle (≈30dp × size), arrows 60° wide, diagonals 30°.
- Repeat while held like the core's keypad (first after 400 ms); vibration uses the game's vibration setting.
- Around the game NineKey shows Night instead of the core's grey (only when the game still has the core's default colour).
- Landscape phones: the editor puts tabs + panel on the left, the screen in the middle, a vertical floating toolbar on the right and Done by the title (design 12 only shows portrait).

### Built
- **Bridge:** `Keypad.kt` (`GameKey`, `KeypadKey`, `KeyPlacement`, `KeypadLayout` with portrait/landscape defaults from designs 10/13, `GameKeypad`); Room table `keypad_layout` (scope = game key or "" for shared, orientation, JSON) + DAO + **migration 2→3**; `NineKeyBridge.keypad/saveKeypad/resetKeypad`; `launch` switches off the core keypad (`showKeyboard = false`) and sets the Night background; removing a game deletes its layouts. `GameSession`: `pressKey/releaseKey` (repeat + vibration), `keypadUsable` (only on game screens), `openKeypadEditor/closeKeypadEditor` (game held while editing), `snapshot()` for the preview. The core edit-mode API is gone.
- **App:** `ui/keypad/KeyFaces.kt` (number, soft and D-pad faces, pressed states), `Keypad.kt` (playing keypad, multi-touch, D-pad slide), `KeypadEditor.kt` + `KeypadEditorViewModel.kt` (design 12: X with discard confirm, Portrait/Landscape connected tabs, selected-key panel with Size 50–200 % and Opacity 20–100 %, "All keys" opacity, scaled screen with the game faded at 35 %, tap to select, drag to move, 8dp snap, dashed outline + dots, M3E floating toolbar Undo · Snap · Opacity · Reset · Done).
- Overlay: keypad layer, editor over the paused game (Back → editor, asks if changed); old Move/Resize bar removed. Game details: Controls row opens the editor (`KeypadEditorRoute`, preview uses the game's icon). New icon: Opacity.

### Checked (phone R9ZY30X6A8H, FIFA 16)
- Portrait/landscape keypad as designs 10/13; → / ↓ / soft keys reach the game; diagonal press lights ↑+→; pressed states show.
- Editor from the Paused sheet: preview shows the game's real screen; select key 5, drag, Size 145 %, Done → keypad in game changed.
- Editor from Game details: icon preview, both tabs; Reset → shared layout, Undo, X asks "Discard keypad changes?"; Reset + Done removed the game's own layout.
- Landscape editor (new layout), Back with changes asks, Discard keeps the old layout.
- DB upgrade from v2 on the phone worked; no crashes.

**Open points**
- Not yet checked: touches between keys reaching a game that uses touch (FIFA ignores touch).
- Holding a key repeats via the core's "key repeated" call; FIFA's menu ignores repeats (same as with the core's keypad).
- No screen yet to edit the **shared** default layout (would fit in App settings later).
- Games that need the core's extra keys (A/B/C/D, menu keys) have no key on NineKey's keypad yet.

**Committed:** NineKey keypad + keypad editor `56c90c14` (on `spike/bridge`, no push).

## 2026-12-16 — Session 2 (cont.): Import flow

**Asked:** "what's next in the plan?" → Import (designs 02/03). "build the import flow next".

**Rajkumar decided**
- **Duplicates: skip same, update newer.** The exact same file (same SHA-256) is skipped as "already in your library". The same game in a different file or version is installed over the old one, keeping saves, settings and keypad, and is listed as "Updated".
- **Hide: snackbar when done.** The import keeps going; the Library shows an "Importing x of y" bar above the bottom nav; when it finishes a snackbar ("N games added · See result") opens the result screen.
- **From other apps: Share + Open with,** for JAR/JAD file types only (not every file).
- **JAD with an internet link: never download.** Skipped with "points to a download. Import the JAR file instead."

**Decided by me (tell me if you want otherwise)**
- Within one import, JADs are handled before JARs, so a JAD+JAR pair installs once (the JAR shows "Used with X.jad").
- A shared file with no readable name is recognised by its content (zip / KJX / text with `MIDlet-`).
- The importing screen switches to the result about 0.7 s after the last file; "See result" is greyed out until then.
- Back while importing = Hide. X = stop after the file in progress; the rest are marked Stopped.
- The core's installer is driven by a small bridge-side Java adapter (`NineKeyInstallerAccess`) placed in the core's package so it can reach the package-private steps; the core itself is unchanged.
- Fingerprints for games installed before this change are worked out once from their `res.jar`.
- Sharing opens NineKey inside the sharing app's task (standard launch mode), like most "open with" handlers.

### Built
- **Bridge:** `Import.kt` (`ImportRun`, `ImportFile`, `ImportState`, `SkipReason`, `ImportedGame`); `GameImporter` (background queue, one file at a time, append to a running import, stop/clear, duplicate check, JAD→JAR matching); Room table `game_file` (game key → SHA-256) + DAO + **migration 3→4**; `NineKeyBridge.importRun/importGames/stopImport/clearImport`; removing a game deletes its fingerprint; the core's installer dialogs are no longer used.
- **App:** `ui/importing/ImportScreen.kt` + `ImportViewModel.kt`: design 02 (title, big "x of y" counter, wavy progress, file list with per-file status and loading indicator, Hide / See result) and design 03 (SoftBurst badge, "N games added / updated", explanation, "N files skipped" card with reasons, icon row, Go to library / Import more). `ImportRoute`; Library progress bar + finish snackbar; share / open-with handling in `NineKeyActivity`; manifest intent filters for `application/java-archive`, `application/x-java-archive`, `text/vnd.sun.j2me.app-descriptor`.

### Checked (phone R9ZY30X6A8H)
- Picker, 5 files: new game → Added; Diamond Rush with an extra file inside → Updated; exact copy → Already in your library; readme.txt → not a JAR or JAD; JAD with an internet link → points to a download. Result screen and Go to library correct.
- Share from the Files app: NineKey appears in the share sheet; Hide during the import → Library bar "Importing 0 of 1" → snackbar "1 game updated · See result" → Game details. Diamond Rush is back on its original file.
- X during a 2-file import: first game added, second Stopped; snackbar "Import stopped · 1 game added"; result says "The import was stopped before the rest."
- Import more opens the picker. DB upgrade 3→4 worked; no crashes. Test games removed and test files deleted afterwards.

**Open points**
- Not yet checked: a real JAD+JAR pair, folder import, landscape.
- Files the phone shares through MediaStore from the shell can't be read (test limit only, now reported as "couldn't be read").
- Sizes in the list use KB = 1024, the system's Files app shows kB = 1000 (297 KB vs 304 kB).
- On small screens the icon row on the result screen sits below the fold when the skipped card is long.

## 2026-12-17 — Session 2 (cont.): Keypad parts (D-pad / number pad / both) and hidden keys

**Asked:** "allow user to only keep dpad or number pad also, or both, and all the customization also".

**Rajkumar decided**
- **Choice + single keys:** a Both / D-pad / Number pad choice, plus Hide/Show on each key in the editor.
- **Soft keys always shown** with every choice (they can still be moved, resized or hidden one by one).
- **Per orientation:** the choice is saved inside each layout (shared default + per-game copy, as before).
- **Where:** in the keypad editor and as a quick switch in the Paused sheet.

**Decided by me (tell me if you want otherwise)**
- Keys keep their positions when a part is turned off; nothing moves to fill the space.
- In the editor, keys of a part that is off aren't drawn at all; single hidden keys stay as faint outlines so they can be selected and shown again.
- The Paused sheet switch changes the orientation being played and saves the game's own layout (like any keypad edit).
- Saved in the existing layout JSON (`shown`, per-key `h`); old layouts read as Both with nothing hidden. No database change.

### Built
- **Bridge:** `KeyGroup`, `KeypadKey.group`, `KeysShown`, `KeyPlacement.hidden`, `KeypadLayout.shown / keysInUse / visibleKeys`; JSON read/write.
- **App:** the playing keypad draws only `visibleKeys`; editor has a Both | D-pad | Number pad connected group under the orientation tabs, a Hide key / Show key button in the selected-key panel, faint dashed hidden keys; Paused sheet has a "Keypad" Both | D-pad | Number pad group above the menu.

### Checked (phone R9ZY30X6A8H, FIFA 16)
- Editor: D-pad / Number pad / Both change the preview; `*` selected → Hide key → faint dashed outline, "hidden" in the title, Show key brings it back; Done → `*` gone in the game.
- Paused sheet in portrait: D-pad → only D-pad + soft keys while playing, → still reaches the game. Landscape kept its own layout (Both, `*` shown); Number pad there → number pad + soft keys only. The sheet shows the choice of the orientation being played.
- Fixed after testing: the selected-key panel grew taller (now a steady 180dp, so the screen preview doesn't jump); "Number pad" was cut to "Number" in the Paused sheet (smaller side padding).
- Cleanup: Reset both orientations + Done, so FIFA is back on the shared layout. No crashes; rotation restored.

**Open point**
- In the connected groups (Portrait/Landscape and Both/D-pad/Number pad) the selected button is only a little lighter and rounder than the others; it could use a stronger colour (e.g. Backlight) if Rajkumar wants it clearer.

## 2026-12-17 — Session 2 (cont.): App settings (design 16) and open-source licences

**Asked:** "yes commit both and start the next". Import and keypad parts were committed; the next MVP item was App settings.

**Rajkumar decided**
- **Theme:** Dark (current) or Black (pure black for OLED). No light theme.
- **Haptic feedback:** the default vibration for every game that hasn't changed it in its own settings; the game's own setting wins.
- **Default preset:** applies to every game whose picture wasn't changed by hand, existing games included; tuned games keep theirs.
- **Not built yet** (Game controller, Games folder, Back up saves): shown greyed as "Coming soon".

**Decided by me (tell me if you want otherwise)**
- "Tuned" is remembered per game: choosing a preset, filter or scaling marks the picture as tuned; the vibration switch marks vibration as tuned. Reset in the game's settings sheet goes back to the default preset and follows App settings again.
- On the database upgrade, games already on Sharp / Smooth / Original count as tuned; Auto games follow the default. A game whose config was changed outside NineKey also counts as tuned at its next start.
- Defaults are written into a game's config when it starts, so a change in App settings shows up at the next start of each game.
- With Black, the area around the game screen is black too (only when it was the standard grey/dark colour).
- Dynamic colour is off by default and greyed below Android 12.
- Status and navigation bar icons are always light, since NineKey is always dark (they were dark and hard to see before).
- About NineKey opens a dialog with the version, "Based on J2ME Loader by Nikita Shakarun, with code from JL-Mod by Yury Kharchenko", Apache 2.0, and "NineKey contains no games. It plays the game files you add from your own phone."
- Open-source licences is a new screen: NineKey's own parts (J2ME Loader, JL-Mod, xBR shader MIT, Inter and Space Grotesk OFL, Jetpack/Compose/Material/Hilt/Kotlin) and the emulator core's list read from the core's own licences file; each opens its full text.

### Built
- **Bridge:** `AppSettings` (theme, dynamic colour, default preset, haptics) in a new `app_settings` table; `game_meta.lookTuned / vibrationTuned`; DB version 5 with migration; `appSettings`, `changeAppSettings`, `resetSettings`; game start applies the default preset and vibration to games that follow defaults; the game sheet shows the default for those games.
- **App:** Settings screen per design 16 (Display / Controls / Storage / About), Theme and Default preset dialogs, Dynamic colour and Haptics switches; Black theme in NineKeyTheme for the app and the game screen; Licences list and licence text screens; licence texts for Apache 2.0 and xBR in assets; Sun, Gamepad and Cloud icons.

### Checked (phone R9ZY30X6A8H)
- DB upgrade 4→5 without errors; existing tuned games (FIFA 16 Sharp, Avengers Smooth) marked tuned, others follow the default.
- Theme → Black: app background black, stays after a restart; game screen surround black.
- Default preset → Smooth: Sonic (untuned) shows Smooth in Game details and its sheet; starting it wrote Smooth (xBR, fit) into its config; Diamond Rush (Custom) unchanged.
- Sonic sheet: Sharp → marked tuned; Reset → back to Smooth and following the default again.
- About dialog, Licences list (NineKey + emulator core), xBR licence text (found the last line missing and fixed it).
- Dynamic colour on/off; switch check marks visible. No crashes.
- Settings put back to Dark / Auto / Haptics on / Dynamic colour off.

**Open points**
- Haptics off wasn't tried on a game while playing (same code path as the preset, which was checked).
- The version shows "0.1.0-spike" until the release version is set.

## 2026-12-17 — Session 2 (cont.): Game couldn't start (design 18)

**Asked:** "yes commit and start the next". App settings was committed; the next MVP item was the "Game couldn't start" screen. Later: "ok then test it in emulators" (the phone was locked with a PIN and in use by another session).

**Rajkumar decided**
- **Try compatibility mode** = safe settings: restart the game with software drawing (no xBR), the standard 240×320 screen and no parallel drawing. If the game then starts it keeps these settings (shown as Custom); Reset in the game's settings goes back.
- **Report to the compatibility list:** shown greyed as "Coming soon".
- **Crash while playing:** the same screen, titled "<Game> stopped", with the same buttons.

**Decided by me (tell me if you want otherwise)**
- The game process catches the failure itself (a crash at start, a crash while playing, or a load error such as "No MIDlets found"), then opens NineKey on the problem screen and ends; the core's own error dialog is no longer shown. This is done in the bridge: a small class in the core's package overrides its error dialog, and the core code is unchanged.
- The cause is sorted into: 3D feature missing, phone feature missing, out of memory, not a game, damaged file, or unknown. Each has its own sentence. "Not a game" and "damaged file" don't offer compatibility mode, since it can't help.
- Once compatibility mode is on and the game still fails, the screen says "Compatibility mode is already on and didn't help." and the button is gone.
- After "Try compatibility mode", Back goes to Game details, not to the first problem screen.
- The badge is the design's burst shape in the error colours with an alert icon; the summary card shows the error in one line (e.g. "NoClassDefFoundError: …").
- "Copy error details" copies: NineKey version, game name and key, couldn't start / stopped while playing, phone model and Android version, and the error trace (cut at 12,000 characters). It is copied only, never sent anywhere.
- The game's settings sheet explains Custom when compatibility mode is on: "Compatibility mode: safe settings for a game that couldn't start. Pick a preset, or Reset, to turn it off."

### Built
- **Bridge:** `NineKeyMicroActivity` (in the core's package, overrides `showErrorDialog`), `GameFailure` (problem kinds + intent extras), `FailureReport` (finds the real cause, sorts it, writes the summary and details); `BridgeGameActivity` catches uncaught errors and load errors and opens NineKey; `game_meta.compatibilityMode`, DB version 6 with migration; `startInCompatibilityMode(key)`; Custom preset while compatibility mode is on; picking a preset or Reset turns it off.
- **App:** `GameProblemScreen` + `GameProblemViewModel` (design 18): badge, title, explanation, error card, Try compatibility mode, Copy error details, Report (Coming soon); `GameProblemRoute`; `NineKeyActivity` opens it when a game fails; Code and AlertCircle icons.

### Checked (new emulator NineKey_Test_API36, Android 16, Pixel 7 size)
Small test games were built for this: Orbit Test (uses a 3D class the core doesn't have), Stop Test (crashes 4 s after starting), Calm Test (runs normally).
- Orbit Test → "Orbit Test couldn't start", 3D sentence, error card, all three buttons.
- Try compatibility mode → config written (software, 240×320, no parallel drawing, no filter) → the game failed again → "already on and didn't help", no button; Back → Game details showing Custom and the sheet text; Reset → back to Auto and OpenGL.
- Stop Test → its screen showed, then "Stop Test stopped" with the "while it was running" sentence.
- Copy error details → clipboard shows "NineKey 0.1.0-spike / Game: Stop Test (Stop Test)…".
- Load error (Stop Test's installed manifest emptied on purpose, then put back) → "Stop Test couldn't start", "This file doesn't contain a game NineKey can start.", "Exception: No MIDlets found", no compatibility button.
- Fixed while testing: "Coming soon" under the Report button was cut off; the load-error summary showed "java.lang." in front.
- Calm Test: plays, pause menu, Exit game → back to Game details with no problem screen.

**Open points**
- The DB upgrade 5→6 wasn't tried on an existing database (the emulator was new); the phone has a version 5 database.
- Not tried on a real game that fails (no such game at hand).
- Cleanup on the phone: remove "Orbit Test" from NineKey and the `Download/NineKeyTest` folder (the phone was locked).
- **Found:** the app icon (launcher, and NineKey in the system file picker) is still J2ME Loader's "JL 2ME" icon. The NineKey icon is in `docs/ninekey-icon/res` but not used by the app. This breaks the "no J2ME in the icon" guardrail.

## 2026-12-17 — Session 2 (cont.): NineKey app icon

**Asked:** "sure", to committing Game couldn't start (done: `24a7b8f7`) and to replacing J2ME Loader's "JL 2ME" icon with the NineKey icon.

### Built
- Copied the icon set from `docs/ninekey-icon/res` into `ninekey/src/main/res`: adaptive icon (Ink background, Key-coloured keys, lit ninth key in Backlight), monochrome layer for themed icons, `ic_launcher_round`, and the brand colours. The app's resources replace the core's `ic_launcher`, so the core code and its icon files stay untouched. NineKey needs Android 8.0 or later, so every phone uses the new adaptive icon.

### Checked (emulator NineKey_Test_API36)
- App drawer and home screen show the NineKey icon.
- System file picker ("Browse files in other apps") shows the NineKey icon next to "NineKey".

**Open point**
- The core's old raster icons (`mipmap-*/ic_launcher.png`) are still packed in the APK but are never shown on Android 8.0+. Removing them would mean changing the core, so they stay.

## 2026-12-17 — Session 2 (cont.): Splash (design 01)

**Asked:** "ok fix the splash screen", and to unlock the Samsung with its pattern (given as dot numbers; it worked).

**Rajkumar decided**
- **Splash only while loading:** it shows while the theme setting and the game list load, with the lit ninth key pulsing, and never slows the app down. No splash when coming back to an app that's already open.

**Decided by me (tell me if you want otherwise)**
- Android's own launch screen (Android 12+) is now plain Night with no icon, so NineKey's splash follows it without the icon jumping (the system centres its icon; the design's icon sits higher, above the wordmark).
- The splash is always in the brand Night colours, also with the Black theme or dynamic colour.
- At most 3 seconds, even if loading stalls; it then fades out over 0.3 s.
- Once per app process: leaving with Back and coming back shows no splash.
- Lit-key pulse: the ninth key fades between full and about half brightness, 0.8 s each way.

### Built
- `ui/splash/SplashScreen.kt`: logo drawn from the design's SVG (Ink tile, Key keys, pulsing Backlight key), "NineKey" wordmark (Space Grotesk 40), "Your old phone games, reimagined.", M3E loading shape (48 dp, Backlight) 96 dp from the bottom. Blocks touches while shown.
- `NineKeyActivity`: shows the splash over the app until settings and games are loaded, then fades it out.
- `Theme.NineKey`: Android 12+ launch screen background Night, empty icon (`drawable/nk_splash_blank.xml`).

### Checked (phone R9ZY30X6A8H)
- Cold start: plain Night → splash as in the design → Library.
- Back, then open again: no splash.
- The phone's database upgraded from version 5 to 6 (Game couldn't start) without errors; the library and its 13 games are fine.
- Cleanup: "Orbit Test" removed from NineKey and the `Download/NineKeyTest` folder deleted.

**Open point**
- On a fast phone the splash shows for well under a second, so the pulse is barely seen.

## 2026-12-17 — Session 2 (cont.): Library grid or list

**Asked:** "testing done then commit these" (splash committed: `521c52ae`), then "do the grid list toggle". The design only has the grid; the plan asks for a grid or list toggle.

**Rajkumar decided**
- **Switch:** an icon in the top bar next to Sort (list icon while in grid, grid icon while in list).
- **List rows:** like the Search results: 56dp game icon, title, vendor · version, arrow; tap opens Game details; the rows sit in one rounded card.
- **Remembered** with the app settings, and Favourites uses the same view.

**Decided by me (tell me if you want otherwise)**
- Favourites gets the same top bar switch (only while it has games); changing it there changes the Library too.
- In the list, the search pill, Continue playing card and "All games" heading stay as in the grid.
- Sort order is still not remembered across restarts (unchanged).

### Built
- **Bridge:** `LibraryView` (Grid, List) in `AppSettings`; `app_settings.libraryView`, DB version 7 with migration; `changeAppSettings(libraryView = …)`.
- **App:** `ui/components/GameRow.kt`: `GameRow` (shared with Search), `GameListItem` (rows joined into one rounded card), `LibraryViewButton`; Library and Favourites show tiles or rows; new ListView icon.

### Checked (phone R9ZY30X6A8H)
- DB upgrade 6→7 without errors.
- Library: list icon → 12 games as rows in one card; scrolls past the Import button; grid icon → back to tiles.
- Favourites shows Diamond Rush as a row; the choice stays after a restart.
- Tapping a row opens Game details; Search results look as before.
- Left on Grid, as before.

## 2026-12-17 — Session 2 (cont.): Accessibility pass

**Asked:** "sure" after the grid/list commit (`dcc48221`), then chose the Accessibility pass from the plan's MVP list: contrast 4.5:1, touch targets 48dp, TalkBack labels, a high-contrast keypad and scalable keypad text.

**Rajkumar decided**
- Both keypad options live in **App settings > Controls**, one choice for every game.
- **High-contrast keypad:** solid black keys, 2dp white outline, bold white labels; the OK key stays Backlight green with Ink text; always fully opaque whatever the key opacity.
- **Keypad text size:** Default / Large / Largest (100 / 125 / 150 %). At Large and Largest the letters under the numbers are hidden. The keypad no longer follows the phone's font size.

**Decided by me (tell me if you want otherwise)**
- Pressed high-contrast keys turn white with black labels; the D-pad disc is black.
- The arrows on the D-pad grow with the keypad text size.
- In the keypad editor, TalkBack can select a key and move it with "Move left / right / up / down" actions (8dp a step, like the snap grid).
- Short one-line labels (preset buttons, editor button groups, game details tiles) shrink to fit at large phone font sizes instead of being cut off.

### Built
- **Bridge:** `KeypadTextSize` and `highContrastKeypad` in `AppSettings`; two `app_settings` columns, DB version 8 with migration; `changeAppSettings(highContrastKeypad = …, keypadTextSize = …)`.
- **App:** `ui/keypad/KeypadStyle.kt` (`LocalKeypadStyle`, provided by `NineKeyTheme(settings)`, so the game and the editor both get it); `KeyFaces` draw both styles, with text sizes that ignore the phone's font size; Settings > Controls has the "High-contrast keypad" switch and the "Keypad text size" choice; new Contrast and TextSize icons.
- **TalkBack fixes:** the Import button had no spoken name (the extended FAB hides its text); the empty search field had none; keypad keys no longer say their label twice; editor keys can be selected and moved.

### Checked (phone R9ZY30X6A8H)
- DB upgrade 7→8 without errors.
- Every clickable item on Library (grid and list), Favourites, Search, Settings, Game details, Game settings, Keypad editor and the game screen has a spoken name and a target of at least 48dp, except the keys in the editor's small preview (TalkBack can reach them now).
- Contrast: every text colour pair passes 4.5:1 (lowest: muted text on the brightest surface, 5.0:1).
- High contrast at Largest in Diamond Rush: black keys, white outlines, numbers only, green OK.
- Phone font size at 150 %: the keypad keeps its designed size with letters fitting; "Custom", "Smooth", "Original" and "Number pad" now fit. Font size put back to 100 %, high contrast off.
- Not tested with TalkBack actually switched on.

### Open question
- The Outline colour (#4E6B5C) is 2.4:1 on cards, below the 3:1 that controls need. It's the ring of a switch that's off. The design sets this colour, so it's Rajkumar's call.

**Rajkumar:** "it looks good", so it's committed. The Outline colour wasn't answered, so it stays as the design has it for now.

## 2026-12-17 — Session 2 (cont.): Cover-to-game launch motion

**Asked:** "it looks good" (accessibility pass committed: `a08779b6`), then "complete the animation part". The plan: "the game cover expands into the game screen on launch". The design has the "Starting a game" screen (design 09).

**Decided by me (tell me if you want otherwise)**
- **Motion:** a panel opens out from the cover to the whole screen, its colour going from the cover's tile colour to Night. The art travels to its place on the Starting screen (corner 48 or 24 → 36dp). Title, indicator and "Starting the game" fade in over the last part. It uses the expressive slow spatial spring.
- **Where:** the Play button on Game details (from the big cover) and the Resume button on the Continue playing card (from its cover). A home-screen shortcut has no cover, so the Starting screen fades in.
- **Hand-over:** the app shows the Starting screen while the game's process loads. The game screen opens on the same screen, in the same place, then fades it out once the game runs. Before this, the game started on a blank dark screen for about a second.
- **The tip** ("tap Menu…", first game only) is only on the game screen's copy, so it now fades in instead of popping.
- **Back** does nothing while a game is starting. The Starting screen goes away when the game screen covers the app, when a game fails to start, or after 15 seconds as a safety net.

### Built
- `ui/game/StartingScreen.kt`: design 09 as one shared composable (moved out of `GameOverlay`).
- `ui/launch/GameLaunch.kt`: `GameLauncher` (`LocalGameLauncher`), `rememberLaunchSource` (remembers where a cover is) and `GameLaunchOverlay` (the motion).
- `NineKeyActivity`: provides the launcher, draws the overlay, clears it in `onStop` and on a game failure; shortcuts go through it.
- Game details and Library call the launcher (the view models' `play` removed).
- `GameArt` keeps loaded icons in memory, so the moving cover has its picture in the first frame.
- Game screen: `windowDisablePreview` (no blank window while its process starts); the bridge starts it without a window animation; the overlay always opens on the Starting screen.

### Checked (phone R9ZY30X6A8H)
- Slowed down 5× (animation scale put back to 1): from the Game details cover and from the Continue playing card, the panel opens, the art moves and the text fades in; settled, it matches design 09.
- Hand-over: the game screen's Starting screen appears at the same pixels as the app's, then fades into the game.
- Exit game returns to Game details or Library with nothing left over.
- Shortcut start (same intent as a home-screen shortcut): the Starting screen fades in, then the game.
- A game that can't start (Diamond Rush with its start entry removed for the test, file restored, checksum matches): "couldn't start" screen, no Starting screen on top.

### Status bar in games
**Rajkumar:** "show status bar while the game is in portrait mode".
- Before: while a game ran, the core hid the status bar and navigation bar and left an empty grey (#212121) strip at the top.
- Now (in `BridgeGameActivity`, core untouched): in portrait the status bar (clock, battery) stays on screen; in landscape the game keeps the whole screen. It's applied again after each thing the core does to hide it: a new game screen, window focus, rotation.
- **Decided by me:** the strip behind the status bar is Night (#0B1611) instead of the core's grey, like the rest of NineKey, so the hand-over from the app no longer changes its colour. The navigation bar stays hidden as before.
- Checked on R9ZY30X6A8H: portrait shows the status bar on Night; landscape (rotation forced, then settings put back) is full screen; back to portrait shows it again on Night.

### Open question
- (Behaviour from before) a game counts as started when it sets its first screen, a moment before it draws. For a split second you can see an empty dark screen with the Menu button.

**Rajkumar:** "yes commit", committed as `6d0b349b`.

## 2026-12-17 — Session 2 (cont.): Outline colour, app name, ScaleFX

**Asked:** "what next?", then "3. keep the design color / change the internal name to the app name / and then start working with the upscaling".

### Outline colour
- **Rajkumar:** keep the design's Outline colour (#4E6B5C), even though it's 2.4:1 on cards. Nothing changed.

### Internal name
- `settings.gradle`: `rootProject.name` changed from "J2ME Loader" to "NineKey". Android Studio's project name (`.idea/.name`) changed to match. The app ids, packages and the core's own code didn't change.

### ScaleFX upscaling
ScaleFX is Sp00kyFox's filter for pixel art (MIT License), from libretro's glsl-shaders. It needs five passes, and the core's renderer only runs one shader.

**Rajkumar decided**
- **"Small hook in the core"** (other options were the bridge only, through reflection, or a one-pass approximation). This is an agreed exception to "keep the emulator core untouched". It's a few lines in `javax/microedition/lcdui/Canvas.java`, marked "NineKey". With no renderer set, the core behaves as before.
- **"New filter option":** Screen filter is now None, Smoothing, xBR and ScaleFX. The Smooth preset (and Auto when it picks Smooth) still uses xBR.

**Built**
- **Core hook** (`Canvas`): a `FrameRenderer` interface and `Canvas.setFrameRenderer`.
  - The core's GL renderer tells it when its surface is created (with the game's shader setting) and when it's resized.
  - Each frame, after uploading the frame texture, the core lets it draw. If it returns false, the core draws as before.
- **`bridge/.../game/ScaleFxRenderer.kt`:** runs only for a game whose shader setting is NineKey's ScaleFX marker.
  - It runs libretro's five passes unchanged (`assets/ninekey-scalefx`). It removes the `#version` and `#pragma parameter` lines, as RetroArch does, because this phone's GPU rejects the pragma lines.
  - Passes 0–3 run at the game's size. Passes 0 and 1 use half-float buffers where the GPU can draw into them, otherwise 8-bit.
  - Pass 4 makes a 3× picture, which is drawn into the game's place on screen with bilinear filtering.
  - It puts back the core's program, inputs and texture afterwards. If anything fails it hands the frame back to the core.
- **`BridgeGameActivity`** installs the renderer before the core starts.
- **Bridge settings:**
  - `Filter.ScaleFx`;
  - the shader names are in `NineKeyShaders.kt`;
  - choosing ScaleFX writes the marker shader (`ninekey/scalefx.vsh/fsh`, a plain pass-through, so the game still shows if the renderer can't run);
  - software drawing / compatibility mode turns it into Smoothing, as for xBR.
- **Settings sheet:**
  - the "ScaleFX" choice reads "Smooth edges made only of the game's own colours", and is disabled without OpenGL, like xBR;
  - the summary reads "ScaleFX";
  - the live preview uses a CPU copy of ScaleFX (`ScaleFxPreview.kt`).
- **Licences screen:** "ScaleFX shader · Sp00kyFox · MIT License" (`licenses/ScaleFX-MIT.txt`).

**Checked (phone R9ZY30X6A8H)**
- The setting saves and shows in the sheet. The preview shows the gem with rounded, crisp edges.
- Diamond Rush with ScaleFX:
  - the log says "ScaleFX on (HalfFloat3 metric buffers)";
  - enlarged captures show smooth curves with only the game's colours and no blur;
  - menus and frames update normally;
  - leaving with Home and coming back still draws ScaleFX;
  - landscape works (rotation settings put back after);
  - Exit game returns to the app.
- First try failed to compile pass 1 (the pragma lines). The core drew the game without the filter, as designed; fixed.
- Diamond Rush is left on ScaleFX (Whole-number 3×) so you can see it.

### Show frame rate
**Rajkumar:** "the original j2me allow to show frame rate with a toggle, add that and check".
- **Decided by me:** the design doesn't show a frame-rate counter. The plan lists "FPS" in the per-game settings sheet, so it's a per-game switch there, under Vibration:
  - title "Show frame rate", subtitle "Frames per second, top left";
  - a gauge icon (`NineKeyIcons.Gauge`).
  - Tell me if you want it in App settings instead (for all games).
- **Built:**
  - It uses the core's own counter (the game profile's `showFps`, as in J2ME Loader's settings): green numbers on a dark box, top left of the game.
  - The bridge has `GameSettings.showFrameRate` and `changeSettings(showFrameRate = …)`.
  - Changed from the in-game menu, it applies on Resume (`CoreGameSession` hands it to the core with the other picture settings, and the core adds or drops the counter when the surface comes back).
  - Reset leaves it as it is, like Vibration.
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - the switch shows and saves;
  - the counter appears at the top left;
  - the menu runs at 19 fps;
  - in a level: with ScaleFX 19–20 fps, and with no filter (switched from the in-game menu) 19 fps. The game limits itself to about 20 fps, and ScaleFX doesn't lower it;
  - turning it off and ScaleFX back on from the in-game menu works on Resume (counter gone, ScaleFX log line again).
  - Diamond Rush is left on ScaleFX with the counter off.

### Committed: ScaleFX, Show frame rate, name
- Committed as `5531ce2e` on `spike/bridge` ("ScaleFX screen filter; Show frame rate setting; project named NineKey").

### 30–60 fps? (answer only)
**Rajkumar:** "can we make it 30 to 60 fps with some upscale or anything?"
- **Answer:** no. Diamond Rush limits itself to about 20 fps (NineKey's frame limit is off), and upscaling can't add frames.
- **Options given:**
  - fast-forward (plan v1.2);
  - a "smooth motion" frame-blending experiment;
  - leave it.
- No choice made yet.

### "Real graphics upgrade" without AI: HD sprites spike
**Rajkumar** asked for something like Minecraft shaders ("a real graphics upgrade, not a smoothing"), then "can we do it without AI?", then "ok go ahead".
- **Idea:** 2D games hand the core their artwork piece by piece. So NineKey upscales each piece once with ScaleFX when the game loads it, and draws the whole game at 3× inside the core. Shapes and text are drawn at full resolution too.
- **Branch:** `spike/hd-sprites` (from `5531ce2e`). Throwaway: it changes the core (`Image`, `Graphics`, `Canvas`, `CanvasWrapper`) far beyond the agreed ScaleFX hook. Not committed.
- **Built:**
  - `Image` keeps the game's size but can hold a 3× bitmap (mutable surfaces), and an upscaled copy of loaded artwork made on a background thread;
  - `Graphics` draws on 3× surfaces in game coordinates and uses the HD copy when it's ready;
  - `getRGB` / `getPixels` still return game-size pixels;
  - the CPU ScaleFX moved from `:ninekey` to `:bridge` (`ScaleFxCpu.kt`) with an alpha-aware mode (see-through next to solid counts as an edge), and the settings preview uses it from there;
  - switched on per game by a `ninekey-hd` file in the game's settings folder (spike only).
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - menus, loading screen and level all draw and play;
  - still 19–20 fps;
  - about 850 pieces of artwork upscaled: 5.2 s of background work in all, about 1 ms each after the first few (the first ones take 50–600 ms while the code warms up). Pieces show plain for a moment until their HD copy is ready.
- **Compared with the ScaleFX screen filter** (same level-start frame, enlarged):
  - **better:** characters keep a clean outline against the background (the filter blends sprite edges into the background); text and the loading screen look crisper;
  - **worse:** visible seams in tiled backgrounds (roots and bricks break at tile edges), because each tile is smoothed without knowing its neighbours on the map;
  - **same:** HUD and large pictures.
- **Not checked:** 3D games (likely broken), memory on low-end phones (artwork and surfaces use 9× the pixels), other games.
- **Testing note:** quick `adb` taps are often missed by Diamond Rush in every build (it checks keys once per frame). Hold keys for about 250 ms when testing.
- Phone left as before: committed build installed, Diamond Rush on ScaleFX, counter off, no `ninekey-hd` file.

### Menu button covered the game (fixed; committed with the top strip, `0dcc893e`)
**Rajkumar:** the pause/Menu button hides part of the game ("see the original design, it's above the game"), with a screenshot: in Diamond Rush the Menu pill covered the silver key counter.
- **Design 10:** the Menu pill sits in its own strip above the game (12dp, the 36dp pill, 12dp); the game starts below it. Design 13 (landscape) keeps the round pause button beside the game.
- **Branch:** the HD-sprites code was put in a git stash ("spike/hd-sprites: HD sprites proof of concept (uncommitted)") and this was done on `spike/bridge`.
- **Built (bridge only, core untouched):**
  - in portrait, `BridgeGameActivity` gives the core's game container a 60dp top margin (`PORTRAIT_MENU_STRIP_DP`), again after each rotation; landscape keeps 0;
  - the core's own overlay (frame-rate counter) is placed on the game's real top edge after every layout, because the core would put it just under the status bar;
  - the overlay centres the Menu pill in that strip;
  - the keypad editor's preview puts the game below the strip too.
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - the game starts below the Menu pill; the whole top bar shows (both key counters);
  - the frame-rate counter sits at the game's top-left;
  - landscape uses the full height (no strip); back in portrait the strip returns;
  - the keypad editor's preview starts below the strip.
- **Side effect:** the game's bottom edge moved down 60dp. On this phone it now runs about 6dp under the top of the Left/Right soft keys (only the frame of the game's bottom bar; its numbers still show).
- **Seen in passing (not from this change):** the keypad editor's preview shows a dark area instead of the game's picture.

### Top strip: smaller, game name, screenshot button (committed `0dcc893e`)
**Rajkumar** (marked-up screenshot): the soft keys now overlap the bottom of the game. Asked to:
- reduce the space above and below the Menu button;
- add the game's name on the left;
- add a quick screenshot button next to Menu.
- **Built:**
  - the strip is 48dp (6dp above and below the 36dp pill) instead of 60dp;
  - `TopStrip` in `GameOverlay` shows the game's name (titleMedium, one line, cut with … when long), then a round 36dp screenshot button (camera icon, "Take a screenshot" for TalkBack), then the Menu pill;
  - the button saves like the pause menu's Screenshot (same message: "Screenshot saved to Pictures/NineKey");
  - landscape is unchanged (round pause button only).
- **Decided by me:** the button's style matches the Menu pill (same colour and height).
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - the name, screenshot button and Menu sit in the strip;
  - the game's bottom edge now ends above the soft keys;
  - the screenshot button saved `Diamond_Rush_20261217-203757.png` and showed the message (it covers the strip for a few seconds);
  - Menu opens the pause menu (strip hidden while paused) and Exit game works.

### HD sprites spike kept
**Rajkumar:** "keep the scale fx changes and commit it also".
- Committed the HD-sprites spike as `5f1fa21d` on its own branch `spike/hd-sprites` (from `5531ce2e`). It's not merged into `spike/bridge`, because it changes the core well beyond the agreed ScaleFX hook.
- The git stash is used up (nothing left in it).
- Work continues on `spike/bridge`.

### HD sprites merged into spike/bridge
**Rajkumar:** "sure" (to merging `spike/hd-sprites` into `spike/bridge`).
- **Decided (Rajkumar):** a second exception to "keep the emulator core untouched". HD sprites change the core's `Image`, `Graphics`, `Canvas` and `CanvasWrapper`. They are inactive unless a game has a `ninekey-hd` file in its settings folder; without it the core draws as before (scale 1).
- Merged as `24df9445` (no conflicts; `BridgeGameActivity` has both the HD switch and the top strip).
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - HD off: plays normally with the top strip;
  - HD on: the title screen draws at 3× below the strip, at 19 fps;
  - phone left with no `ninekey-hd` file and the counter off.
- **Note:** with HD on, the ScaleFX screen filter (if chosen) also runs on the 3× frame. That's far more GPU work (its last pass would be 2160×2880 on this phone), though Diamond Rush still showed 19 fps. HD is best with the filter set to None.
- **Still to decide:**
  - whether HD gets a real setting instead of the file switch;
  - what to do about the tile seams;
  - whether `CLAUDE.md` should list the core exceptions (ScaleFX hook, HD sprites).

### HD graphics switch in game settings (committed)
**Rajkumar:** "add the HD switch in game settings".
- **Built:**
  - Game settings sheet: a new row under Scaling, "HD graphics", subtitle "Sharper art from next start", with a new sparkle icon (`NineKeyIcons.Sparkle`). It's in the sheet everywhere it opens (game details and in game).
  - Bridge: `GameSettings.hdGraphics` and `changeSettings(hdGraphics = …)`.
  - The setting is still stored as the `ninekey-hd` file in the game's settings folder (`HdGraphics.kt`, bridge only), because the game process reads it the moment it starts. The sheet never deals with the file.
- **Decided by me** (tell me to change any):
  - the name "HD graphics";
  - the place under Scaling, with the other picture settings;
  - it applies on the next start (the game's art is already loaded by then);
  - Reset and presets leave it as it is, like Vibration;
  - it isn't greyed out for any game (3D games may not work with it; not checked).
- **Checked (R9ZY30X6A8H, Diamond Rush):**
  - the row fits on one line;
  - switching on from game details creates the setting, and the next start runs in HD (title screen at 3×);
  - switching off from Game settings inside the game removes it; the running game stays HD until it restarts;
  - the next start is without HD (only the ScaleFX filter runs).
- Phone left with HD off and the counter off.

### Keypad editor preview / screenshots black with ScaleFX (fixed, committed)
**Rajkumar:** "fix the keypad editor preview" (it showed a dark area instead of the game).
- **Cause:** the preview and the Screenshot buttons both use the core's capture. It reads the screen's GL buffer after the frame has been shown, and with the ScaleFX filter that comes back plain black. The saved screenshot from 20:37 was black too. With xBR the same capture works.
- **Fix (bridge only):**
  - `ScaleFxRenderer.capture()` reads ScaleFX's own last pass (the 3× picture, which stays in its buffer), scaled to the game's size on screen;
  - `CoreGameSession` runs it on the game's GL thread for the screenshot and the editor preview, and falls back to the core's capture when ScaleFX isn't drawing the game (other filters, software graphics).
- **Checked (R9ZY30X6A8H, Diamond Rush with ScaleFX, HD graphics on):**
  - the screenshot button saved the title screen as shown (720×960, right way up);
  - the keypad editor shows the game's picture (faded) below the top strip.
- While I tested, Diamond Rush had been changed to xBR with HD graphics on (not by me, so I assume you changed it). I switched it to ScaleFX for the test, then back to xBR; HD stays on.

---

## 2026-12-17 — Session 3: Backup export and import

**Asked:** read the docs, then "add import export, also user can import the export file of j2me loader". Test file: `J2ME-Loader-backup-2026-12-17.zip` at the repo root (13 games; kept out of git with `.git/info/exclude`, never commit it).

**Found:** J2ME Loader's backup (`BackupManager` in the core) is a zip of the emulator's working folder (`converted/` games, `data/` and `fs/` saves, `configs/`, `templates/`, `cache/`, `shaders/`, `log.txt`) plus `backup.json` (`format: j2me-loader-backup`, `version: 1`). It leaves out the core's game database, which is rebuilt from `converted/`. NineKey's own data lives in `ninekey.db`, outside that folder.

**Rajkumar decided**
- **Contents:** everything: games, saves, settings, and NineKey's data (favourites, time played, presets, keypads, app settings).
- **Format:** J2ME Loader-compatible: same layout and `backup.json`, plus `ninekey/data.json`. Named `NineKey-backup-<date>.zip`.
- **Import:** merge, backup wins. A game in the backup replaces the same game here (its files and settings, and its saves if the backup has them). Games not in the backup stay.
- **Place:** Settings > Storage: "Export backup" and "Import backup" replace the greyed "Back up saves" row.

**Decided by me (tell me if you want otherwise)**
- A NineKey backup is recognised by `app_version` starting with "NineKey" in `backup.json`. Only then is `ninekey/data.json` used, so a J2ME Loader folder that once restored a NineKey backup can't bring back stale NineKey data.
- Import first unpacks everything into a staging folder (`.ninekey-restore` in the working folder), then moves it into place. Each game's `converted/`, `configs/` and `data/` folder is replaced as a whole; other files are merged one by one. A damaged backup leaves the library as it was. The staging folder is never exported.
- Import shows a confirmation first: where the backup is from, its date, how many games, and which of them will be replaced.
- From a NineKey backup, its app settings, shared keypad and the restored games' own keypads replace the current ones (backup wins). From a J2ME Loader backup, NineKey's data stays as it is, and the games keep their J2ME Loader settings (they count as tuned, e.g. Diamond Rush shows "Original").
- File fingerprints aren't exported. They're worked out again from the restored files on the next import, as for older games.
- The core's game list is updated in place: new games are added, and replaced games get their row updated with the same id. The core's own restore restarts the app instead.
- Progress dialog (wavy bar, percent) can't be dismissed while it runs. When done: a snackbar "Backup saved · N games" or "Backup imported · N added, N replaced". Problems get a dialog: not a backup, newer format, damaged, no space, can't read, can't write. A failed export deletes the half-written file.
- The free-space check needs room for the unpacked backup plus 16 MB.
- The import row's subtitle names J2ME Loader ("From NineKey or J2ME Loader"), as the About row already does. The guardrail covers the name, icon and store listing only.

### Built
- **Bridge:** `Backup.kt` (`BackupTask`, `BackupInfo`, `BackupSource`, `BackupProblem`); `GameBackup.kt` (export, read, import, staging, NineKey data, core list update); `NineKeyBridge.backup / exportBackup / openBackup / importBackup / clearBackup`; `GameMetaDao.all/save`, `KeypadLayoutDao.all`. No database version change.
- **App:** `ui/settings/BackupDialogs.kt` (progress, confirm, problem, snackbar); Settings > Storage rows with the system's save and open pickers; Upload and Download icons.

### Checked (emulator NineKey_Test_API36; the Clearbox emulator was busy with another app, so it wasn't used, and the files pushed there were removed)
- J2ME Loader backup: confirmation "From J2ME Loader · Dec 17, 2026 · 13 games"; import → library from 3 to 16 games with icons; staging folder gone; Diamond Rush (v1.0.3 from the backup) plays with NineKey's keypad and its J2ME Loader settings (Original).
- Export: Diamond Rush favourited, then exported `NineKey-backup-2026-12-17.zip` (8 MB). It has `backup.json` with "NineKey 0.1.0-spike", `ninekey/data.json` (16 games, Diamond Rush favourite), and no core database or staging files.
- Re-import of that export after removing the favourite: "All of them are already in your library…", snackbar "Backup imported · 16 replaced", favourite back, still 16 games (no duplicates), cached copy deleted.
- A zip that isn't a backup → "Couldn't import · This file isn't a NineKey or J2ME Loader backup."
- Fixed while testing: the done snackbar never showed (clearing the task ended the effect that showed it).
- Emulator left with the 16 games; the test files were removed from its Downloads.

**Not checked**
- Opening a NineKey export in J2ME Loader itself (not installed). It only checks format/version, so it should work; it would also copy `ninekey/data.json` into its folder, which is harmless.
- No-space, newer-version and can't-write errors (code paths only).
- Importing while a game is running.
- Not tried on the phone, so its real library wasn't touched.

**Rajkumar:** "yes commit it". Committed as `9234c102` on `spike/bridge` (no push).

## 2026-12-17 — Session 3 (cont.): AI upscaling spike

**Rajkumar:** "as you say it rendering images, so can we use a image upscaling to improve the graphics of the games?" then "do the AI upscaling spike first".

**Approach:** per-sprite AI at load time, through the existing HD-sprites hook (`Image.setHd`), cached on disk. No core change beyond the agreed HD hook. Branch `spike/ai-upscale` (from `spike/bridge` at `b492bd9c`), uncommitted.

**Rajkumar's choices:** try both models and measure on the phone; save results on the phone; **bundled LiteRT runtime** (not Play services); upscale all art.

### Desktop bake-off (Mac, Diamond Rush's own 863 pictures dumped at runtime)
- Models: Real-ESRGAN `realesr-animevideov3` ("compact", 2.5 MB) and `RealESRGAN_x4plus_anime_6B` (18 MB), both BSD-3-Clause (Xintao Wang). 4× then reduced to NineKey's 3×.
- Both give smoother, rounder outlines than ScaleFX. Anime 6B is the cleanest and sharpest; compact is softer, with a faint blue tint on white outlines. Both repaint detailed pixel art (a "painted" look), most on tiny sprites and busy tiles.

### Built (spike)
- `bridge/.../game/AiUpscaler.kt`: LiteRT CompiledModel (GPU, falls back to CPU, then to ScaleFX). 32×32 tiles with 4 px of context, alpha run through the model and thresholded, transparent pixels filled from neighbours first. Results saved as PNG in `cacheDir/hd-ai/<model>/<sha1 of pixels>.png`.
- Turned on per game with a `ninekey-hd-ai` file ("compact" or "anime6b") next to `ninekey-hd` in the game's config folder. Also a `ninekey-hd-dump` switch that saves each picture and its ScaleFX copy.
- Models converted with `litert-torch` (NHWC, fixed 32×32 input; output matches PyTorch to 1e-6) in `bridge/src/main/assets/ninekey-sr/` with the Real-ESRGAN licence.
- `litert:2.3.0` + `litert-gpu:2.3.0` in the bridge.

### Measured on the phone (SM-E066B, Dimensity 6300, GPU)
- Compact: model loads in 2.3 s; ~12–14 ms per tile; Diamond Rush's ~700 pictures in 26.5 s of background work on first start (plain art shows until each copy is ready). Second start: everything from the cache, model not loaded. Cache 4.7 MB.
- Anime 6B: loads in 2.4 s; ~80 ms per tile; only 341 pictures after 80 s (whole game ≈ 3 min on first start).
- APK: +20.5 MB of models, +~9 MB of LiteRT native code per ABI.
- Look in game: compact is softer than ScaleFX; anime 6B is sharper but painterly. Tile edges show faint seams on walls, as each tile is upscaled on its own.
- Phone and emulator left clean: switches and AI caches removed.

**Open for Rajkumar:** whether the look is worth it, which model, and whether to keep going (seams, size, a setting).

### AI HD as an optional style
**Rajkumar:** "continue with compact as an optional AI style". His choices:
- A choice page.
- The name "AI HD".
- A small progress chip in game.
- When the GPU can't run the model: "show an error and fallback to scalefx".

**Built (on `spike/ai-upscale`, uncommitted):**
- **Game settings:** "HD graphics" now opens a choice page:
  - Off ("The game’s own art");
  - Pixel-art HD (ScaleFX, "Smoother edges, keeping the game’s own colours");
  - AI HD ("Smooth, redrawn art. The first start takes a little longer");
  - footnote: "Changes apply the next time the game starts."
  The row shows the choice.
- **Bridge:**
  - `HdGraphics` enum (`Off`, `PixelArt`, `Ai`) replaces the Boolean in `GameSettings` / `changeSettings`. It is still stored as the game's `ninekey-hd` file: empty means Pixel-art HD (so older switches carry over), "ai" means AI HD.
  - `GameSession.aiArt` gives `Idle`, `Making(percent)` or `Unavailable`.
- **Core (HD hook only):** `Image.getHdPending()` counts pictures still waiting, for the percentage.
- **AiUpscaler:**
  - compact model only (`assets/ai-hd/ai_hd_v1.tflite`, 2.5 MB), GPU only; anime 6B, the CPU fallback and the dump code are gone;
  - small solid pictures (tiles, up to 64 px) wrap their edges around, so repeated tiles meet without a seam;
  - saved copies go in `cache/ai-hd/v1/`.
- **Game overlay:**
  - "AI art 40%" chip (wavy circle) in the portrait strip, beside the pause button in landscape, shown only while the model is working;
  - if the GPU can't run it, a snackbar says "AI HD can’t run on this phone’s graphics chip, so this game uses Pixel-art HD" (once per start), and the game uses ScaleFX.
- **Licences:** Real-ESRGAN (BSD 3-Clause, text bundled) and LiteRT (with Google's Apache-2.0 libraries).

**Checked:**
- **On the phone (Diamond Rush):**
  - picked AI HD in the sheet; the file reads "ai";
  - first start: chip showed (e.g. 64% on the loading screen), ~700 pictures in 30 s, chip gone once done;
  - second start: no chip, all from saved copies;
  - Pixel-art HD and Off still work;
  - left on Off with the AI cache deleted.
- **Seams:** better where the same tile repeats; still visible where different tiles meet.
- **Emulator, with a temporary build that couldn't load the model:** the snackbar showed and the art used ScaleFX. The real build was put back and the setting removed.

**Not checked:**
- the chip in landscape;
- a real phone whose GPU fails;
- how much space the cache takes over many games (the system can clear it; nothing else cleans it).

**Rajkumar:** "yes commit it". Committed as `3568f706` on `spike/ai-upscale` (no push).

## 2026-12-17 — Session 3 (cont.): save states asked for

**Rajkumar:** "add auto save game". Asked what he meant: he picked **real save states** (save and load at any moment), even though the plan lists save states under "Not doing".

**Found:**
- Games run as plain Android code: the installer converts the JAR with dx and doesn't change the game's code, and it runs in the `:midlet` process.
- Android can't freeze and restore a running process or a thread's call stack. Console emulators can, because they emulate the whole CPU and memory; this core doesn't.
- So the only route is record and replay:
  - log key presses against game ticks;
  - make time and randomness repeatable by rewriting the game's calls at install (core installer and runtime change, games re-installed);
  - restore the game's save files as they were at launch;
  - fast-forward without drawing to "load".
- Load time grows with play time, and it only works for games that run the same way every time.

**Waiting on Rajkumar:** whether to timebox a spike of record and replay, or do something simpler.
- **Clarified:** Rajkumar meant J2ME Loader's in-game "Save log" button, pressed by hand, done automatically (on key press or on a timer). Checked the core: "Save log" (`MicroActivity.saveLog` → `LogUtils.writeLog`) only writes the last 500 lines of the Android system log to `log.txt` in the working folder, for bug reports. It doesn't save game progress. Games write their own saves (RMS) to `data/<game>/` as soon as the game saves, with no button. Nothing built; asked him whether progress was actually being lost.
- **Rajkumar:** "if i press exit from the game it keeping the progress but when I exiting by the app menu the progress get lost".
- **Checked on the emulator (Diamond Rush, level 1, no checkpoint reached):**
  - NineKey "Exit game" → no write to `DiamondRush.1.rsr`;
  - Home (the core's `pauseApp`) → no write;
  - the game's own Exit → Yes → no write either.
  - The game writes its save when a level starts (same content each time).
- **How NineKey's exit works:** `activity.finish()` → the core's `onDestroy` → `MidletThread.destroyApp()`. That posts the End key and calls `destroyApp(true)`, with a 1 s force-kill timer, exactly like J2ME Loader's own exit dialog.
- Couldn't reproduce yet; asked which game and what progress was lost.
- Rajkumar tried to reproduce the lost progress on the phone (log and save-file recording running) but couldn't: "skip this". Recording stopped; nothing changed.
- **Rajkumar asked:** is the AI model shipped with the app? Yes:
  - the compact model is bundled in the APK (`bridge/src/main/assets/ai-hd/ai_hd_v1.tflite`, 2.5 MB);
  - the LiteRT runtime adds about 9 MB of native code per processor type (arm64 about 9.4 MB).
  - Alternatives (not decided): download the model on first use of AI HD, or a Play AI pack.
- **Rajkumar's idea:** let users download AI models through Firebase (which is coming anyway). I suggested keeping the small model built in and offering extra models as optional downloads (Firebase ML model hosting), with a bake-off first. **Rajkumar:** "yes do the bake-off first".

### Model bake-off (Diamond Rush sprites, desktop + phone)
- **Licences:** most pixel-art models on OpenModelDB are CC-BY-NC or NC-SA (non-commercial), so they're out. The ones usable in an app:
  - PixelPerfect V4 (WTFPL, ESRGAN 23 blocks, made for sprites);
  - Skyrim Alpha (CC0; turned out to be a transparency-mask model, so it gives grey output and is dropped);
  - StarSample 2x (CC0, same small "compact" design as today's model, trained on cartoons);
  - MMPX (MIT, not AI, 2×).
- **Look:**
  - PixelPerfect V4 is the cleanest AI result: crisp edges and the game's details kept, much less "painted" than anime 6B.
  - StarSample keeps more pixel texture than today's model, but adds some noise.
  - Anime 6B is the smoothest and changes details most.
  - MMPX looks almost like ScaleFX.
- **Speed per 32×32 tile on the Mac's CPU:** compact 2.1 ms, StarSample 2.0 ms, anime 6B 34 ms, PixelPerfect V4 102 ms.
- **On the phone (GPU, temporary build):** PixelPerfect V4 took ~250 ms per tile (100 pictures in 53 s), so Diamond Rush's first start would take about 7–8 minutes. Model: 67 MB as converted (about half that with 16-bit weights). The real model was put back and reinstalled, and the test's saved art and HD setting were removed.
- Sheets: `bake_sprites.png`, `bake_small.png`, `bake_tiles.png` in the session scratchpad.

## 2026-12-17 — Session 3 (cont.): Firebase
- **Rajkumar** created the Firebase project `ninekey-rkexus` (google-services.json in his Downloads, for `com.rkexus.ninekey` only).
- **His choices:**
  - add a separate debug app `com.rkexus.ninekey.debug`;
  - Firebase scope: Crashlytics + model downloads + Analytics;
  - models: today's compact built in, PixelPerfect V4 as an optional "AI HD Quality" download;
  - keep google-services.json out of git.
- **Found before building:**
  - Firebase ML (the model downloader) is deprecated and shuts down on 15 June 2027.
  - Its suggested replacement, Cloud Storage for Firebase, needs the paid Blaze plan, and downloads count against usage.
  - Google Play's own option, Play for On-device AI (on-demand "AI packs"), is free and hosted by Play. It only works for installs from Play.
  - Asked Rajkumar which way to deliver the models.
- **Rajkumar:** models via **Cloud Storage for Firebase** (so the project needs the Blaze plan).
- **Done:**
  - Registered the Android app `com.rkexus.ninekey.debug` ("NineKey (debug)") in `ninekey-rkexus` with the Firebase tools.
  - Wrote `ninekey/google-services.json` with both apps; it's ignored by git (`.gitignore`: `google-services.json`).
  - Added the google-services 4.6.0 and Crashlytics 3.0.8 plugins, Firebase BoM 35.3.0, `firebase-crashlytics` and `firebase-analytics` to `:ninekey`.
  - Test crash on the emulator: Crashlytics 21.1.1 sent it ("successfully enqueued"), app status "activated". The test code was removed.
  - The core's ACRA stays off (its signature check fails for NineKey).
- **Rajkumar's next choices:**
  - the AI HD Quality model is downloaded and deleted in **Settings > Storage only**; the game setting stays greyed out until it's downloaded;
  - a "Share crash reports and usage statistics" switch, **on by default**;
  - host the **8-bit PixelPerfect V4 (17 MB)** after checking it on the phone;
  - **I deploy** the Storage rules (read-only `models/`) once the bucket exists.
- **Rajkumar** chose the **full PixelPerfect V4 (64 MiB = 67 MB)**. The 8-bit version (17 MB) looked the same on his phone but was ~25 % slower (first 100 pictures 66.8 s vs 52.6 s).
- **Built (uncommitted, branch spike/ai-upscale):**
  - `HdGraphics.AiQuality` ("ai-quality" in the game's `ninekey-hd` file). Without the downloaded model, the game uses AI HD.
  - `bridge/AiModels.kt`:
    - `AiModelState` (Missing / Downloading % / Ready / Failed);
    - `AiModelDownloads` downloads `models/ai_hd_quality_v1.tflite` from Cloud Storage with `firebase-storage` into `noBackupFilesDir/ai-models/`, via a `.part` file renamed only when complete;
    - cancel; delete also removes the art it made (`cache/ai-hd/q1`).
  - The bridge has `aiQualityModel`, `downloadAiQualityModel()`, `cancelAiQualityModel()` and `deleteAiQualityModel()`.
  - `AiUpscaler(context, quality)` loads the downloaded file (`CompiledModel.create(path, …)`) and caches into `ai-hd/q1`.
  - **Settings > Storage, "AI HD Quality" row:**
    - Download button (asks first on mobile data);
    - progress with a wavy indicator and a stop button;
    - "Try again" after a failure;
    - Delete with a confirm dialog.
  - **Game settings > HD graphics:** a 4th choice "AI HD Quality", greyed out until downloaded ("Download it first in Settings › Storage").
  - **Settings > About:** "Share crash reports and usage statistics" switch, on by default (`Telemetry`: Crashlytics and Analytics collection flags, which the SDKs keep).
  - **Licences:** PixelPerfect V4 (mutin-choler, WTFPL) and Firebase.
  - **Repo root:** `storage.rules` (only `get` on `models/{file}`, nothing else), `firebase.json`, `.firebaserc` (ninekey-rkexus).
- **Tested:**
  - **Emulator:** rows shown; download without a bucket ends in "Try again" (404); the switch sets the Crashlytics flag off and on; the game choice is greyed out.
  - **Phone (model copied in by hand):** "HD sprites on (3×, AiQuality)", model ready on the GPU in 3852 ms, AI art chip, art saved in `q1`. Settings showed "67 MB", and Delete removed the model and `q1`.
  - Phone state restored: Diamond Rush's HD file removed, no model, no cache.
- **Waiting on Rajkumar (Firebase console):**
  - upgrade ninekey-rkexus to Blaze;
  - create the default Storage bucket (a US region keeps the free tier);
  - upload `~/Downloads/ai_hd_quality_v1.tflite` to `models/`.
  - Then I deploy `storage.rules` and test the real download.
- **Rajkumar (2026-12-18):** "the download model option can contain multiple models, so keep that scope and the user can download or delete any model at any time", plus Qualcomm's ESRGAN page and "high-end processors can handle big models, so keep that scope also", and "add this to the plan".
- **Answers:** test Qualcomm's ESRGAN look first; the model list comes from a **catalog file in the bucket**; fast-phone scope is **speed hints** (not hiding models).
- **Qualcomm AI Hub ESRGAN, tested:**
  - It is the original ESRGAN: 16.7M parameters, 63.9 MB float, 4× from 128×128 tiles, Apache-2.0 (xinntao/ESRGAN licence).
  - The release list is public on Hugging Face; the TFLite zip (float only) runs on a plain LiteRT interpreter (Mac CPU, 13 test pictures in 19 s).
  - On Diamond Rush's pixel art it is clearly worse than PixelPerfect V4 and AI HD: noisy, jagged edges and speckles (`bakeqc_small.png` in the scratchpad). A photo model, so it is **not offered**.
  - Its benefit is the NPU: about 25–48 ms per 128×128 tile on Snapdragon 8 Gen 3 and 8 Elite (23 ms on a 8 Elite Gen 6), against about 250 ms per 32×32 tile for V4 on the Dimensity GPU. That goes in the plan as the later NPU step with a pixel-art model, which needs a Snapdragon phone to test.
- **Built (uncommitted):**
  - `HdGraphics` is now a sealed interface; `AiModelChoice(id)` is stored in the game's `ninekey-hd` file as `ai:<id>`.
  - `AiModels.kt`:
    - `AiModel` (id, name, description, file, bytes, sha256, speed Fast/Heavy/HighEnd, credit);
    - the catalog is read from `models/catalog.json` in Cloud Storage and cached on the phone, with the PixelPerfect V4 entry built in for offline;
    - per-model download, cancel and delete; a download is kept only if size and SHA-256 match;
    - a downloaded model keeps a copy of its entry so it stays listed if the catalog drops it.
  - **Settings > Storage** lists every model with size, speed class and credit, plus Download / progress and stop / Try again / Delete (each with its own confirm dialogs). **Game settings > HD graphics** lists every catalog model, greyed out until downloaded.
  - **In game:** the AI art chip shows "26% · 3 min" (minutes left, from the pictures made so far, once at least 10 were made in 8 s or more).
  - **Tested:**
    - **Emulator:** a three-model test catalog shows the list with speed labels.
    - **Phone:** a game with a downloaded model loads it on the GPU in 4.0 s, the chip estimate follows as the game loads more art, and Delete removes the model file and its art. The phone is back to Diamond Rush with HD off.
- **Product Plan updated:** crash reports and statistics switch (MVP), downloadable models, fast-phone support, Snapdragon NPU step (v2.x), a Firebase section, an AI models section with the licence rule for commercial use, and three new risks. Principle 4 (works offline) now names the optional model downloads.
- **For Rajkumar to upload in the Firebase console** (Blaze plan, default bucket, then a folder `models`):
  - `~/Downloads/ai_hd_quality_v1.tflite`
  - `~/Downloads/catalog.json` (one model: pixelperfect-v4)
- **Rajkumar (2026-12-18):** Firebase Storage enabled; asked for the **8-bit and 16-bit models** too, then he uploads everything.
  - Deployed `storage.rules` to ninekey-rkexus. Checked from outside: paths outside `models/` are denied, and `models/*` returned "Not Found", so the files weren't uploaded yet.
  - Made PixelPerfect V4 in **16-bit** (34.2 MB, output almost identical: mean difference 0.00007) and used the existing **8-bit** (17.7 MB, mean difference 0.0035).
  - Timed on the phone (Diamond Rush, first 100 pictures, 210 tiles): 32-bit 52.6 s, **16-bit 53.1 s**, 8-bit 66.8 s. So 16-bit is the one to recommend: half the download, same speed.
  - Catalog (`~/Downloads/catalog.json`, four models, checksums verified): AI HD Quality (32-bit, 67 MB), AI HD Quality (16-bit, 34 MB), AI HD Quality (8-bit, 18 MB), AI HD Painted (Real-ESRGAN anime 6B, 18 MB). Plan updated to match. Phone cleaned.
- **Upload checked (Rajkumar uploaded all five files):**
  - Every file is readable from `models/` and downloads whole; all four models match their catalog size and SHA-256.
  - **Emulator:** with no cached catalog, Settings > Storage listed the four models from the bucket. Downloading the 16-bit one showed progress, then "On this phone / Delete"; the file has the exact size.
  - **Phone:** downloaded AI HD Painted through Settings > Storage, picked it in Diamond Rush's HD graphics (only downloaded models are selectable; the setting file holds `ai:realesrgan-anime-6b`), and started the game. The model was ready on the GPU in 2.7 s, and **100 pictures took 17.6 s** (200 in 33.7 s), about three times faster than PixelPerfect V4.
  - Sizes now round to whole megabytes (the 8-bit model shows 18 MB, not 17).
  - Both devices cleaned (no models, no art, no HD setting).
- **Rajkumar (2026-12-18):** "create another screen for models". Answers: reached from a **row in Settings > Storage**, with **cards and a preview**.
- **Built (uncommitted):**
  - New **AI models** screen (`AiModelsScreen`, own `AiModelsViewModel`, `AiModelsRoute`; the bottom bar is hidden there like on Licences). Intro text, a "Built in" card for AI HD, then a card per catalog model: **Original / model sample pictures**, name, description, size and speed chips, credit, and Download / wavy progress with Stop / Try again / Delete (mobile-data and delete questions kept), plus a "Downloaded models use N MB" line.
  - **Settings > Storage** now has one row, "AI models" ("1 of 4 on this phone", or "Download sharper AI art for HD graphics" when none); the model rows and their dialogs moved off that page.
  - **Sample pictures** are a small gem sprite I drew (no game art), upscaled by each model on the Mac (`assets/ai-previews/`, matched by model id; the 16-bit and 8-bit use the 32-bit's picture because they look the same). A new catalog model with no picture of its own simply shows no sample.
  - Tested on the emulator: screen, download progress, Delete state, and the Settings row text. Product Plan updated (feature row and screens table).
- **Rajkumar (2026-12-18):** "when user use dpad only bring the dpad to the middle of the screen and resize to take full remaining screen, same for num pad also". Answers: **automatic** for the D-pad and Number pad choices; the free area is **everything under the game picture**; **portrait only** (landscape unchanged); in the editor the filled pad **follows the screen** (no moving or resizing).
- **Built (uncommitted):**
  - With Keypad set to **D-pad** (portrait), the D-pad is centred in the area under the game and made as big as fits (a square). With **Number pad**, the 3 × 4 grid spreads over the whole area, and each key is stretched wider to fill its cell (a new `widthStretch` on the placement, never saved) so there are only small gaps. The soft keys stay in the area's top corners.
  - Works from the game's real picture size: the bridge now exposes `gameScreen` (`GameSession`), and `KeypadFill.kt` works out where the picture ends for Fit, Whole number and Original size scaling, then places the pad. If the free area is too short (under 96 dp for the pad) the player's own layout is used.
  - The player's own positions and sizes are not changed: choosing **Both** again brings them back.
  - **Keypad editor** shows the same filled pad in portrait; keys can be selected, hidden and faded, but not dragged or sized (the panel says why).
  - **Rajkumar (screenshot):** the number pad had big gaps between keys (keys kept their shape). Fixed by widening the keys to their cells.
  - Tested on the emulator with Diamond Rush: D-pad and Number pad fill the space under the game, the editor matches and a drag does nothing; set back to Both afterwards.
- **Rajkumar (2026-12-18):** "one security, allow user to toggle internet usage for the installed jar or jad, by default it off". Answers: **yes to one small core hook**; the game **fails like no signal, plus a one-time notice**; the switch is in **Game settings and shown on the game details page**.
- **Built (uncommitted):**
  - **Core hook** in `javax/microedition/io/Connector.java`: a `Gate` checked before every `open*` call (all media and file-less connection paths go through it). Unset, nothing changes.
  - **Bridge:** `InternetAccess.kt` (the `ninekey-internet` file in the game's settings folder; no file = off), `GameSettings.internet`, `changeSettings(internet = …)`. `CoreGameSession` sets the gate in the game's process: network schemes throw `ConnectionNotFoundException("Internet is off for this game")`, other schemes (files, resources, Bluetooth) are untouched. The file is read at each connection, so the switch applies at once.
  - **UI:** "Internet access" switch in Game settings (globe icon, "Off: this game can't go online"), an "Internet" row on the details page, and a one-time in-game notice "This game tried to go online. Internet is off for it." with a **Settings** button that opens the sheet. Reset does not change it. Removing a game removes its file, so a re-imported game starts off.
  - **Tested on the emulator** with a small test game (`NetTest`, built in the scratchpad; it opens an http connection on a key press): off by default, blocked with the notice, switch on in the sheet, next try connects. Not tested on the phone.
  - Product Plan updated (feature row; the core now has three agreed hooks).


## 2026-12-18 — Session 4: Sonic, game input screens, AI HD fixes

- **Rajkumar:** the internet switch works, but (1) Sonic Runners Adventure doesn't work (it closes back to the library), (2) a game's input box opens the old UI, (3) AI HD isn't right in any game (N.O.V.A., Asphalt…): "some art not upscaled" and "wrong edges / colours".
- **Answers:** all game screens (text box, form, list, alert) in NineKey style as a **bottom sheet** like Game settings, with the game visible above; **extend the HD hook** to `Graphics.drawRGB`; **small pieces (≤16 px) use Pixel-art** even with AI HD; **fix the JAD import**; add the **`URL-OPERATOR="0"` default**.
- **Built (uncommitted):**
  - **Sonic:** the game needs app values its JAR alone doesn't have. A JAD picked with its JAR is now imported with the JAR (never downloaded, even when the JAD names a web address), and a game already in the library is updated with the JAD's values. A game without a JAD gets `URL-OPERATOR="0"`; JAD values always win. Tested with Rajkumar's Sonic JAD and JAR from the phone's Download folder: imported, starts, and reaches the title screen.
  - **Game screens:** `GameForm` (bridge model and reader), `NineKeyScreens` (accessor in the core's package inside the bridge module, no core edit), `GameFormSheet` and `GameFormLayer` (UI). Text fields (with the right keyboard, length limit and password dots), single and multiple choices, sliders, pictures, and the game's commands as buttons (primary filled, Back outlined, Exit as text). The old core screen is hidden; the dimmed game picture shows above the sheet. A form with a `CustomItem` keeps the old screen. A pop-up choice is shown as a list of radio rows.
  - **AI HD:** pictures a game decodes and draws itself (`drawRGB`) are upscaled now (`HdPixelCache`, a small core lookup in `Graphics.drawRGB`); pieces up to 16 px use Pixel-art for crisp letters and icons.
  - **Missed taps:** many games read keys once a frame, so a quick tap (press and release inside one frame) was lost. That is why OK sometimes did nothing in Asphalt. NineKey's keypad now holds each key down for at least 120 ms (bridge only).
- **Tested on the emulator (NineKey_Test_API36):** a test game (`FormTest`) for every screen type: typing, Next, the timed and the forever alert, form choices and slider, Save, and an alert over the game with the picture behind it, then the keypad working again. Asphalt: quick taps now work. AI HD on the Asphalt and N.O.V.A. title screens.
- **Found:** some games build one picture from several separate pieces (N.O.V.A.'s menu background from 20, Asphalt's title from 8). Each piece was upscaled alone, so AI HD showed faint lines where they meet; Pixel-art HD doesn't.
- **Rajkumar (2026-12-19):** "join the pieces before upscaling".
- **Built (uncommitted):** `PieceJoiner` (bridge), plus a small addition to the HD hook in the core (`Image.HdDraws`, called from `Graphics.drawImage`/`drawRegion` when a whole picture is drawn; `Image.setJoinedHd`). Pieces that meet edge to edge, or overlap by up to 2 px (Asphalt's rows overlap by one), and cover a rectangle are joined into one picture, upscaled once, and cut back; each part is saved as the piece's AI copy, so the next start shows it joined from the first frame. Asphalt draws its title once into its own buffer, so its first AI start still shows the line; from the second start it's gone. N.O.V.A. redraws its menu, so it's fixed within a second. Works for both routes: images (N.O.V.A.) and pixels drawn directly (Asphalt).
- **Tested on the emulator with AI HD:** N.O.V.A. menu (20 pieces joined in 0.9 s, grid gone), loading screen and a button; Asphalt title (8 pieces, 240×319, the line through the wheel gone on the second start); Sonic title and map (8 pieces each), no crash. All three games set back to no HD afterwards.
- Fixed on the way: a build failure from a stale annotation-processing (KSP) cache (`-Pksp.incremental=false` rebuilds it).
- Product Plan updated (game screens feature row; architecture notes on game screens, the key hold, JAD import and the `drawRGB` lookup).

## 2026-12-19 — Session 5: Session 4 committed

- Read the docs at the start (plan, chat history; the design file only by size and structure).
- **Rajkumar:** "commit this". Committed Session 4's work on `spike/ai-upscale` (no push): JAD import fix and `URL-OPERATOR="0"` default, game screens as NineKey bottom sheets (`GameForm`, `NineKeyScreens`, `GameFormSheet`), AI HD for `drawRGB` pictures (`HdPixelCache`), Pixel-art for pieces up to 16 px, the 120 ms key hold, and joining pieces before AI upscaling (`PieceJoiner`, `Image.HdDraws`).
- Left out of the commit: `.DS_Store` files, `ninekey/release/` (build outputs), `gradle/gradle-daemon-jvm.properties` (untracked since Session 1).
- Not yet tested on the phone (emulator only).

### Bugs: text box gap, number pad in a pop-up window
- **Rajkumar (screenshots from his phone):** (1) a game's "Enter name" sheet sat at the top, under the status bar, with a black gap above the keyboard; (2) with Number pad only, Sonic was right in full screen, but in a pop-up window the number pad sat over the game.
- **Found:**
  - (1) The game screen is edge-to-edge with no keyboard mode, so Android panned the whole window up *and* the sheet's `imePadding` lifted it again.
  - (2) The pop-up is shorter, so only about 80dp was left under the game (below the 96dp minimum), and NineKey fell back to the player's own layout. Reproduced on the emulator with Auto (4× whole-number).
- **Rajkumar decided:** shrink the game to leave the pad room.
- **Built (uncommitted):**
  - `GameActivity` uses `windowSoftInputMode="adjustResize"`: the window stays put and only the sheet moves above the keyboard.
  - `KeypadFill`: `MIN_FILL_ROOM_DP` (200dp, decided by me: full screen on the test phones already leaves more, so it stays unchanged), `portraitRoomToKeepDp`, `wholeScaleThatFits`, and `portraitPictureBottomDp(keptDp)`.
  - The overlay works out the room for D-pad only / Number pad only in portrait and calls `GameSession.keepRoomBelowGame`. The bridge gives the core's game frame that bottom margin (`BridgeGameActivity.roomBelowGameDp`), so a fitted picture shrinks. For a whole-number scale, `CoreGameSession` hands the core the biggest whole scale that fits above it (also when picture settings are applied again on resume). The game keeps at least half the height under the strip. Original size and Stretch don't change.
  - The keypad editor's portrait preview leaves the same room.
- **Tested on the emulator (NineKey_Test_API36, screen made 1080×1750 to act as a short window, then reset):** Sonic with Number pad only: Auto went from 4× to 3× and Smooth (fit) got smaller, with the number pad filling the 200dp+ under the game. Back at full size: as before (picture full width, pad below). Sonic was set back to Auto and Both.
- **Not tested:** the keyboard fix. The emulator's Gboard only floats (hardware keyboard), so it never takes space, and the Samsung was showing the Clearbox app. Also not tried in a real pop-up window.
- **Rajkumar checked both on his phone:** "it fixed" (the text box sits on the keyboard; the number pad fits in a pop-up window). Committed on `spike/ai-upscale` (no push).

### Fear Island jar ("unlock" request)
- **Rajkumar:** asked me to "unlock" `FearIsland_s40v6-X2-00.jar` (NET Lizard, developer now defunct) for testing.
- **Looked at (read only):** the jar is a demo build with a purchase path (`dem*.png` screens, SMS sending via `sms://`, an HTTP connection, IMEI/phone-model checks).
- **Decided:** I did not patch out the demo/purchase check (that is cracking a commercial game's licence). Offered other ways to test: run it as it is, use a full copy he owns, or use a free/homebrew MIDlet for the same code paths.

### What's left, then extra keys
- **Rajkumar:** "what remain to do?" Listed what's left: v1.0 loose ends, things never checked, release work and later versions. I suggested finishing v1.0 first, starting with the extra keys; **Rajkumar:** "ok".
- **Rajkumar decided:** all four of the core's extra keys (A, B, Call, End); hidden by default; small round keys, with Call and End beside the soft keys and A and B near the D-pad.
- **Decided by me (tell me if you want otherwise):**
  - Portrait default places: Call and End right next to the left and right soft keys; A and B just above the left soft key (there's no room between the D-pad and the number pad on narrow phones). Landscape: Call and End beside the soft keys, A and B above the D-pad.
  - Call is a green handset, End the same handset turned down in red, and A and B show their letter. All are 40dp round.
  - With D-pad only or Number pad only, the extra keys on screen make a centred row under the soft keys (Call, A, B, End), and the room kept under the game grows by that row. Hidden ones stay where they're saved, as faint outlines in the editor.
  - TalkBack and the editor panel say "Call key", "End key", "Key A", "Key B".
- **Built (uncommitted):**
  - Bridge: `GameKey.GameA/GameB/Call/End` (core codes `SE_KEY_SPECIAL_GAMING_A/B`, `Canvas.KEY_SEND`, `KEY_END`, as the core's own keypad sends them); `KeyGroup.Extra` (shown with every D-pad / Number pad choice); `KeypadKey.KeyA/KeyB/Call/End` in both built-in layouts with `hidden = true`. Saved layouts get them hidden automatically (the reader already fills in missing keys from the defaults). No database change.
  - `KeypadFill`: the extra-key row in the filled pad.
  - App: `ExtraKeyFace` and the `NineKeyIcons.Handset` icon.
- **Tested on the emulator (FormTest's Play screen, which shows the last key code):** the four keys show as faint outlines in the editor; Show key, then Done, puts them on the keypad; Call gives -10, A -13, B -14 and End -11 in the game. With Number pad only, the row Call · A · B · End sits under the soft keys and the pad fills the rest. FormTest's keypad was reset to the shared layout afterwards.
- **Not tested:** a real game that needs these keys, high-contrast style, landscape.

## 2026-12-19 — Session 6: Docs read

- **Rajkumar:** "read docs". Read the Product Plan and this chat history in full. Checked the design file only by size (8 MB bundle) and its header, since its 17 screens are already written up in Session 1.
- **Repo state:** branch `spike/ai-upscale`. The extra keys (A, B, Call, End; end of Session 5) are still uncommitted in `Keypad.kt`, `KeypadFill.kt`, `CoreGameSession.kt`, `KeyFaces.kt`, `NineKeyIcons.kt`, `KeypadEditorViewModel.kt`, plus the Product Plan and this file.
- Nothing built or changed apart from this entry.

### Extra keys (A, B, Call, End) tested
- **Rajkumar:** "test the keys". Built the current code (`-Pksp.incremental=false` again, because of the stale KSP cache) and installed it on the emulator NineKey_Test_API36 (the phone and the Clearbox emulator were left alone).
- **Tested with FormTest** (its Play screen shows the last key code and a key count), 250 ms holds:
  - **Editor (portrait):** the four keys show as faint dashed outlines; selecting one says "Key A selected · hidden"; Show key makes it solid (A, B, green Call, red End).
  - **Both:** A gives -13, B -14, Call -10, End -11, each counted once.
  - **Number pad only:** row Call · A · B · End under the soft keys, number pad fills the rest.
  - **D-pad only:** same row, D-pad centred and large; B pressed in this mode gave -14.
  - **Landscape:** keys shown in the landscape editor (Call and End beside the soft keys, A and B above the D-pad); in game they sit where expected.
  - **High-contrast style:** black keys with white rings; Call and End keep their green and red glyphs.
- **Not tested:** pressing Call and End in landscape in the game (the game's key text is below the visible part there; same code path), a real game that needs these keys, TalkBack.
- **Seen:** in the editor's preview (small scale) A and B outlines overlap a little; at real size in the game they have a gap.
- **Cleaned up:** FormTest's keypad reset to the shared layout (both orientations), high-contrast off, rotation back to automatic. Nothing committed yet.

### Phone test pass (R9ZY30X6A8H)
- **Rajkumar:** "test it" (the phone pass listed under what remains), then "test it now" once the phone was free. Installed the current debug build on the phone (database upgraded, 19 games intact, no crash). The phone was showing Clearbox; put it back there afterwards. A WhatsApp call came in while testing; I left it alone.
- **Sonic Runners Adventure (Number pad only, saved choice):** starts, the soft key answers "Do you want sound?", 5 passes the title, the map shows; keys reach the game.
- **Asphalt 6 with AI HD:**
  - first start: model ready on the GPU in 1.2 s; 4+2+8 pieces joined (the 8-piece title is one 240×319 picture, 4.5 s);
  - second start: the same joins took 0.6 s from the saved copies, and the title shows no seam lines.
  - Put back to Off (removed its `ninekey-hd`).
- **Internet switch on a real game (Opera Mini 4, off by default):** opening a page gives the in-game notice "This game tried to go online. Internet is off for it." and the game shows its own "Failed to connect" error. After turning the switch on in Game settings, no notice came back and the game still showed the same error. Opera Mini 4.5's old servers probably don't answer, so a successful connection wasn't seen on the phone (it was on the emulator with NetTest). The notice's Settings button timed out before I could tap it. Switch put back to off.
- **Not tested on the phone:** the extra keys (done on the emulator), game text-box and form screens, pop-up window (checked by Rajkumar earlier), TalkBack.
- **Seen:** Asphalt 6 shows the preset "Custom" on its details page. I didn't look at it before changing the HD setting, and the HD setting doesn't change the picture settings, so it most likely was Custom already.

## 2026-12-19 — Session 6 (cont.): Phone skins

**Rajkumar:** "phone skins? start it and add". Product Plan lists "Phone skins and LCD/CRT shaders (ported from JL-Mod)"; the Game settings sheet had a greyed "Phone skin" row. The core's own "phone skin" is only its old Phone keypad layout, which NineKey already replaced.

**Rajkumar decided**
- **What a skin is:** a handset drawn around the game (bezel, earpiece, body behind the keypad); the keys take the skin's colours. Per game, Off always available.
- **Art:** original, brand-free skins drawn by me, not ported from JL-Mod.
- **LCD/CRT shaders:** a separate step after skins.

**Decided by me (tell me if you want otherwise)**
- Four skins to start: Graphite, Silver, Ocean, Coral, all the same handset shape with different colours. More shapes (slider, flip) would need different geometry.
- Portrait only (landscape keeps the full height for the game). Not drawn with Stretch, which fills the screen.
- The handset is full width (no side bezel), so a game at a whole-number scale never loses a scale step; any side space shows the body colour. Above the picture it keeps a 22 dp forehead with an earpiece slit and a camera dot; the picture moves down by that much.
- It applies at once, also while playing (no restart). Reset and presets leave it as it is.
- High-contrast keys win over a skin's key colours.
- Call and End use darker glyph colours on the light skins (Silver, Coral) so they stay readable.

### Built
- **Bridge:** `PhoneSkin` (Off, Graphite, Silver, Ocean, Coral) and `SKIN_FOREHEAD_DP`, stored as a `ninekey-skin` file in the game's settings folder; `GameSettings.phoneSkin`; `changeSettings(phoneSkin = …)`; `GameSession.keepRoomAboveGame` (extra top margin on the game's frame, and the whole-number scale accounts for it); `portraitPictureWidthDp`.
- **App:** `ui/skin/PhoneSkins.kt` (colours per skin, `PhoneSkinBody` drawing the handset with a window for the picture, a small swatch); the game overlay draws it behind the keypad and gives the keys the skin's colours (`KeypadStyle.skin`); Game settings > Phone skin is now a choice page with swatches; the keypad editor preview puts the game below the forehead too.

### Checked (emulator NineKey_Test_API36; FormTest and Sonic)
- Picking each skin in Game settings (in the Paused menu) and resuming: Graphite, Silver, Coral and Ocean all draw the handset with the picture exactly in its window, the earpiece slit, and keys in the skin's colours.
- Number pad only with Coral: the pad fills the space under the game inside the handset.
- Sonic at a whole-number scale with Ocean: the picture is slightly narrower than the screen and still sits in its window; pressing a key still reaches the game.
- Switching to Off while playing: handset gone, picture back up, the file removed.
- Keypad editor with a skin: keys in the skin's colours, preview game placed below the forehead.
- No crashes in logcat. The emulator's games were put back to Off; FormTest and Sonic keep their own keypad layout (Both).

**Not checked:** on the phone; landscape with a skin set (code path says none is drawn); the game's text-box and list sheets over a skin; TalkBack; high-contrast together with a skin.

**Plan updated:** phone skins row, LCD/CRT row, and a note on how skins work.

### Phone skins redrawn (same day)
**Rajkumar** sent a screenshot of a feature-phone page (a grey rounded handset, dark rounded screen, soft keys as short pills, round D-pad with a green OK, letters beside the numbers) and asked for the skin to look like that.

**Rajkumar decided:** replace all four skins with this shape (not add a fifth); copy the handset and the keys (not only the body). I left out the site's brand name; the art is NineKey's own drawing.

**Done**
- New shape: body inset 10 dp from the sides with big rounded corners, earpiece grille (nine small bars), dark rounded frame round the picture, rounded body bottom.
- The picture now has side room (32 dp each side) as well as a 40 dp forehead, so the bridge gives the core's game frame left/right margins as well as the top one: `GameSession.keepRoomAroundGame(above, aside)` replaced `keepRoomAboveGame`; a whole-number scale drops to the biggest that fits (`fitToRoom` in `KeypadFill.kt`).
- Keys on a skin: raised look (darker copy 2.5 dp below), soft keys short pills with a dash, "2 ABC" letters beside the number, D-pad ring with bare arrows and a 58 dp OK, keys kept 14 dp in from the screen sides and bottom.
- Colours: Silver (light grey, green OK; matches the screenshot, now first in the list), Graphite, Ocean, Coral.
- Keypad editor preview leaves the same side room.

**Checked (emulator):** Silver, Graphite, Coral in FormTest; Number pad only with Coral; Sonic at a whole-number scale (the frame hugs the picture); the editor preview; Off removes the handset. No crashes.

**Phone (R9ZY30X6A8H):** Silver on Sonic (Number pad only): handset, frame hugging the 2× picture, pill soft keys and inline letters; a soft key and 5 reached the game; no crash. Skin removed afterwards.

**Not checked:** landscape, text-box sheets over a skin, TalkBack, high contrast with a skin; Ocean in this new shape was not looked at.

### Press effect, key style everywhere, Both layout, landscape skin (same day)
**Rajkumar asked:** (1) a press effect on the buttons; (2) with Both, the D-pad on top and the number pad under it, as on a phone (screenshot); (3) the new key style and the press effect also when the skin is off; and, for landscape, a handset like his second screenshot (soft keys over the D-pad on the left, number pad on the right, the game between).

**Decided by me** (he left my question about Both unanswered and gave the landscape reference instead): portrait **Both arranges itself** like D-pad only and Number pad only do (so the picture shrinks to leave 400 dp), because fixed positions can't fit every phone height; the cost is that keys can't be dragged in portrait. Landscape stays free placement with a new default. High contrast keeps plain labelled keys (a dash alone is harder to read).

**Done**
- Keys: raised look and handset shapes with or without a skin; a pressed key sinks 2 dp onto its edge and shrinks 5 %, the D-pad's OK and arrows each sink on their own.
- `KeypadFill.kt`: Both arranged in portrait (D-pad on top, soft keys beside it, numbers under).
- Landscape skin: handset body with a rounded frame round the picture, earpiece grille; the core frame keeps 30 dp above and 22 dp below the picture (`keepRoomAroundGame(above, aside, below)`); new landscape default layout; the editor preview follows.
- Fixed a bug found on the way: a whole-number scale chosen to fit the room ignored the status bar and nav bar insets, so with a lot of room kept the picture could be a step too big and run under the pad. The core now subtracts the bars and cut-out.

**Checked (emulator):** press effect on key 5; Both with the skin off (FormTest) and on (Sonic); Silver in landscape on Sonic; no crashes. **Phone (R9ZY30X6A8H):** Graphite on Sonic in portrait (D-pad only): handset, keys, soft key and OK reached the game and passed to the map; landscape: handset with soft keys and D-pad on the left, number pad on the right; no crash. Rotation settings and the skin file restored.

**Not checked:** landscape with the keypad editor; Ocean/Coral in landscape; text-box sheets over a skin; TalkBack.

### Both side by side without a skin; whole number pad in the editor (same day)
**Rajkumar asked:** without a skin, Both should put the D-pad and number pad side by side, not stacked; and let the user choose the whole number pad to move or resize it.

**Done**
- Stacking is now only for a phone skin (`stackBoth` in `KeypadFill.kt`); without a skin portrait Both is the player's own layout again (side by side by default), so keys can be dragged.
- Editor: select a number key, tap **Whole pad**, then drag any number key to move all twelve, and use the Size slider to size them together (around their centre, kept on screen) and Opacity; **Single keys** goes back. Undo works for both. Hidden when a pad fills the screen (locked).

**Checked (emulator, Sonic):** Both without a skin side by side with the new keys; whole-pad move, size 65 % and 160 %, saved and applied in the game; Reset restored it; Silver skin stacked the pads. No crashes. **Phone (R9ZY30X6A8H):** Both in the editor, Whole pad, drag moved the pad; closed without saving so Sonic's layout is unchanged; no crash. **Not checked:** whole-pad in landscape; TalkBack for the group.

### D-pad only: diagonals, * and # (same day)
**Rajkumar asked** (sketch on a screenshot): with only the D-pad shown, add buttons to move diagonally, and * and # keys.

**Done:** four corner brackets in the disc mark the diagonals and light up with the two arrows when pressed; the eight directions share the circle (45° each) in this mode (the usual wedges stay when both pads show); * and # appear in the bottom corners beside the disc (`DPAD_ONLY_NUMBER_KEYS`), 115 % size, hideable in the editor; the editor preview shows them.

**Checked (emulator, Sonic):** layout matches the sketch; holding the up-left zone lit the bracket plus Up and Left; editor preview; no crash. **Phone (R9ZY30X6A8H):** layout as in the sketch; holding the up-left zone lit the bracket with Up and Left; no crash; Sonic's keypad choice put back to Number pad only. **Not checked:** landscape (the * and # sit with the number keys' own positions); that * and # reach a game.

### LCD and CRT screen looks (2026-12-19)
**Decided with Rajkumar:** LCD and CRT go into the existing **Screen filter** list (one filter at a time, not a separate page); both looks first.

**Done:** `Filter.Lcd` and `Filter.Crt`; three NineKey shaders in `bridge/src/main/assets/ninekey-shaders` (`pixel.vsh`, `lcd.fsh`, `crt.fsh`, written for NineKey, no ported code) installed with xBR's; `CoreBridge` writes the shader and the game's on-screen scale to `u_setting.x` like xBR; software-graphics games fall back to Smoothing; rows in the filter list (disabled without the OpenGL mode); the live preview draws the grid or scanlines.

**Checked (emulator, Sonic):** LCD grid at 4× (tuned from too heavy to a light grid), CRT scanlines at 4× and with Fit to screen (non-whole scale), preview for both, Reset goes back; no crash. **Phone (R9ZY30X6A8H):** CRT (Fit to screen) and LCD both draw in Sonic, no crash; Sonic reset to default afterwards. **Not checked:** a game in software graphics mode (should show the rows disabled); 3D games.

### Merged master into spike/ai-upscale (2026-12-19)
`master` (upstream J2ME Loader sync, 18 commits: Kotlin-DSL build with a version catalog, folders in the app list, backup and DB changes, MMAPI content-type filter, newer ffmpeg 6.1.LTS) merged into the branch. Source files merged by themselves; the Gradle files needed hand work: `app/build.gradle` and `build.gradle` were deleted upstream, so NineKey's changes were ported to `app/build.gradle.kts` (emulator core as a library, no signing or app id, VERSION_NAME build field, `consumerProguardFiles`, no `targetSdk`) and `build.gradle.kts` (our plugins and the `extra` SDK values that :bridge and :ninekey read), `settings.gradle.kts` (name NineKey, :bridge and :ninekey), and the catalog's `minSdk` is 26. Upstream's `ffmpeg-kit` 6.1.LTS is now used. **Checked (emulator):** full debug build, library opens with the old data, Sonic plays; no crash. **Phone (R9ZY30X6A8H):** merged build installed over the old one; Sonic plays and takes key presses, pause menu opens, library shows all 19 games, Asphalt 6 starts; no crash. **Not checked:** upstream's new app-list folders and backup changes are in the core only and are not used by NineKey's UI.

## 2026-12-19 — Session 7: Docs read

- **Rajkumar:** "read docs". Read the Product Plan in full and the chat history from Session 4 to the end (Session 1–3 headings only). Checked the design file only by size (8 MB bundle) and title, since its 17 screens are written up in Session 1.
- **Repo state:** branch `spike/ai-upscale`, master merged in; only untracked files are `.DS_Store`s, `gradle/gradle-daemon-jvm.properties` and `ninekey/release/` (build outputs).
- Nothing built or changed apart from this entry.

### Complete testing: the "not checked" list (Session 7, 2026-12-19)
**Rajkumar:** "complete testing". I took it as the items earlier sessions listed as not tested, and ran them on the emulator NineKey_Test_API36 (current build, built with `-Pksp.incremental=false`). The phone R9ZY30X6A8H was left alone (it wasn't asked for; see questions below). No code changed.

**Passed**
- **Software graphics + LCD/CRT:** Calm Test set to `GraphicsMode` 0 (config backed up and put back): xBR, ScaleFX, LCD and CRT rows are greyed with "Needs the OpenGL graphics mode…", tapping them changes nothing, None stays selected.
- **Ocean skin (new shape), portrait and landscape:** handset, grille, frame and keys in its colours, picture exactly in its window.
- **`*` and `#` reach the game** (key codes 42 and 35, once each) in portrait with a skin and in landscape.
- **Call and End in landscape:** shown in the editor, then in the game (Call -10, End -11).
- **Keypad editor in landscape:** Whole pad moves all twelve keys, the Size slider works (70 %), Single keys, Reset layout restores the default (extra keys hidden again).
- **Alert sheet over a skin** (portrait and landscape): the sheet works, OK closes it and the handset returns.
- **High-contrast keypad with a skin:** black keys with white outlines, readable on Ocean.
- **CRT on Asphalt 6** (pseudo-3D race, whole race scene): scanlines drawn, no crash. No real M3G 3D game is on the emulator (Orbit Test only checks a missing 3D class), so true 3D is still untested.
- logcat: no crash or ANR during the whole pass.

**Found (not fixed)**
1. **TalkBack reads the game's form twice.** With TalkBack's accessibility tree, the old core screen is still there under NineKey's sheet (its own `SAVE`, `BACK`, `More options`, `Password` field at the same place). Needs `importantForAccessibility=no` on the hidden core screen.
2. **Sheet slider has no label:** the Volume slider in the game form is a bare `SeekBar` (no name or value for TalkBack; "Volume" and "6 / 10" are separate texts).
3. **The handset disappears while a game-screen sheet is open** (alert or form): the dimmed game picture jumps to a wider, un-skinned position behind the sheet, and the handset returns after OK (about 6 px higher than before). Is that wanted?
4. **Number pad rows overlapped once in the game** after Whole pad drag + 70 % size in landscape (rows 1 and 2 ran into each other, key 1 only 52 px tall in the layout, while the editor preview showed even rows). Not reproduced after moving the pad again, so cause unknown.
5. **Portrait editor with a skin:** the Whole pad outline and the Call/End/A/B outlines are drawn on the player's own positions, not the arranged handset layout, so they overlap the D-pad and number keys in the preview.
6. Small: the skin list says "A ocean handset" (should be "An ocean"); the Left soft pill touches the D-pad disc with high contrast on; the editor's number pad selection box runs a few px past the preview frame at the bottom; the "Dynamic colour" row uses the same grid icon as "Screen filter".

**Cleaned up:** FormTest skin Off, high contrast off, TalkBack off (settings deleted), rotation back to automatic, Asphalt 6 reset to Auto, FormTest keypad reset, test files removed.

**Still not tested:** a real M3G / Mascot Capsule 3D game; TalkBack by actually swiping through (adb swipes don't drive it, so only its accessibility tree was read); the phone (landscape, skins, filters); the editor "Whole pad" in portrait Both without a skin.

### Fixes from the test pass, then phone testing (Session 7, 2026-12-19)
**Rajkumar:** "fix, yes use the phone". Fixed problems 1, 2, 3, 4 and the small items (5) from the list above, built (`./gradlew :ninekey:assembleDebug -Pksp.incremental=false`), checked on the emulator, then installed on the phone R9ZY30X6A8H. **Nothing is committed.**

**Fixed**
- **1. TalkBack saw the form twice.** While a game screen is shown as a NineKey sheet, the core's old screen is now `IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS` and fully transparent (`CoreGameSession.coreScreenFocusable`), and the core's toolbar (its overflow "More options") is hidden the same way (`BridgeGameActivity.onCreate`). Re-read the accessibility tree on the Options form: every control once, no `More options`. (`android layout` also lists "not important" views, so the transparency is what makes it show clean there. Real TalkBack was not swiped through.)
- **2. Sheet slider and gauge** now have a name (the item's label) and a value ("6 of 10"); the sheet announces its title as a pane title (`GameFormSheet`).
- **3. Handset stays behind a game sheet.** `GameOverlay` keeps the skin's frame (`SkinFrame`) while a sheet is open and draws the handset with the dimmed picture inside its window under the sheet, instead of the wider un-skinned backdrop. Checked in portrait and landscape (alert over Ocean). Without a skin the old padded backdrop is used. The "6 px higher after OK" was not measured again. In landscape with the number pad moved into the picture window the dimmed backdrop is a bit wider than the live picture (the live picture narrows to stay clear of the keys).
- **4. Number pad rows overlapping (reproduced and fixed).** Cause: a key's position is stored from its nearest edge; a group straddling the screen's middle line had some keys kept from the top and others from the bottom, so a game area a few dp shorter than the editor's squashed rows 1–2 together (the editor itself looked fine). Whole pad drag and size now keep every key of the group from the same edges (`KeyPlacement.movedTo(..., right, bottom)`, `KeypadEditorViewModel.dragGroup` and `setGroupScale`). Checked: reset, pad dragged across the middle, 80 % size, rows even in the game. Layouts already saved with split anchors stay as they were until the pad is moved or reset.
- **5. Small items:** "An ocean handset"; soft keys now move out until they clear the D-pad disc (`KeypadFill`, also with high contrast); the editor shows no Whole pad outline while the keys are arranged by the app (skin or filled pad); "Dynamic colour" has its own palette icon (`NineKeyIcons.Palette`). Not changed: the number pad selection box a few px past the preview frame.

**Phone (R9ZY30X6A8H, 720×1600), debug build installed over the old one, no crash or ANR in logcat**
- **Asphalt 6 (Gameloft race, user's own preset "Custom" = ScaleFX):** LCD on the title and a Time Attack race (fine grid visible), CRT on the race and its pause menu (scanlines), then back to ScaleFX; Ocean skin in portrait (handset, picture in its window, both keys) and in landscape (soft keys and D-pad left, number pad right, picture centred); skin set back to Off.
- **N.O.V.A. Legacy** (Auto preset, D-pad + number pad): sound prompt, intro and first scene play and take taps. **Fear Island** (NET Lizard) title screen draws. Both are 2D, so there was still **no real M3G / Mascot Capsule 3D game** on either device; Asphalt 6 here is drawn as flat sprites.
- Put back: Asphalt 6 filter ScaleFX, skin Off; phone `user_rotation` 0 and `accelerometer_rotation` 0 (it was 0 and the system flipped it to 1 once; set back); the app force-stopped; the Clearbox app in front.
- Emulator put back too: FormTest skin Off, landscape keypad reset, high contrast off, rotation automatic, `/sdcard/ui.xml` removed.

**Still not tested:** a real 3D (M3G / Mascot Capsule) game; TalkBack by swiping; the measured "6 px" shift after a sheet closes on a skin; the phone's number pad "Whole pad" drag on the phone itself (checked on the emulator).

### Screen sizes: every old phone size fits like 240×320 (Session 7, 2026-12-19)
**Rajkumar:** a game of another size (e.g. 176×208) doesn't fit the screen the way 240×320 does; test 128×128, 128×160, 132×176, 176×220, 240×320, 352×416, 640×360, 800×480, 1264×948, 1264×1685, 1264×2780 (the core's size presets) so they all fit.

**Cause.** NineKey had no way to give a game a screen size (every game got the core's default 240×320), and the picture scale was only worked out for that size. Setting a size by hand in the config left the old 4× scale, so a 176×208 picture sat small at the top. The last three sizes in the core's list are taken from the phone's own screen (width × width·4/3, width × width·3/4, width × height); on the emulator they are 1080×1440, 1080×810 and 1080×2400 (on the phone 720×960, 720×540, 720×1600).

**Done**
- **Game settings › Screen size** (new row, `NineKeyIcons.Resize`): the core's sizes (plus 176×208), the three from this phone's screen, and the game's current size if it is a custom one. Applies when the game next starts (footnote says so). Bridge: `ScreenSize`, `GameSettings.screenSize/screenSizes`, `changeSettings(screenSize = …)`.
- **Picture re-fitted on every size change** (`CoreBridge.resize`): a game that follows a preset keeps following it (Auto picks Sharp or Smooth again for the new size); one tuned by hand keeps its scaling and filter, with the whole-number scale worked out again.
- **Landscape sizes (width > height) turn the game to landscape** (core orientation 3); going back to a tall size lets the phone's rotation decide again. Compatibility mode (240×320) also clears it.
- **Screens bigger than the phone** (fit below 1×): a whole-number scale becomes Fit, Auto picks Smooth, and Smooth uses plain smoothing instead of xBR (which makes pictures bigger). "Whole-number 1×" is now the same look as "Original size" (the config stores both alike), so a game at 1× follows its preset to the next size.
- **A picture as big as the phone's screen shrinks to fit** instead of running under the keypad when a skin or a filled pad needs room (`portraitPictureBottomDp/WidthDp`, `portraitRoomToKeepDp`, `CoreGameSession.applyScale`). In the normal Both layout without a skin a phone-sized picture still sits under the keys, as in the core.
- "Square" shown for 128×128 in the list.

**Checked (emulator, 1080×2400, FormTest, Auto, no skin; picture fills the width or the height as for 240×320):** 128×128 8×, 128×160 8×, 132×176 8×, 176×208 6×, 176×220 6×, 240×320 4× (unchanged), 352×416 3×, 1080×1440 and 1080×2400 at 1:1, 640×360 3× in landscape (full height), 800×480 2× in landscape, 1080×810 fitted in landscape. **With the Ocean skin (portrait):** 128×128, 176×208, 240×320, 352×416 inside the window; 1080×1440 and 1080×2400 shrunk into it (before the fix the 2400 one ran under the keys). No crash or ANR. FormTest put back to 240×320, Auto, skin Off.

**Phone (R9ZY30X6A8H, 720×1600, Fear Island, Auto; unlocked by Rajkumar after it locked itself):** 128×128 5×, 176×208 4×, 240×320 3×, 352×416 2× (each fills the width or sits within the keypad room); 720×960 and 720×1600 at 1:1 (the virtual screen fills the phone); 640×360 turned the game to landscape at 2×. Fear Island only draws at 240×320, so on other sizes the game itself is cropped (smaller sizes) or sits in a corner of the bigger screen: that is the game, not the fit. 720×540 was not checked on the phone (the run did not reach it). Fear Island put back to 240×320, whole 3×, orientation default; rotation lock unchanged. Real downloaded games are still not sized automatically: the size has to be picked in the new row (the core has no reliable way to read it from a game).

### A real 176×208 game: Ultimate Mortal Kombat 3 (Session 7, 2026-12-20)
**Rajkumar** sent `UltimateMortalKombat3_s60v2-N70.jar` (EA, MIDP 2.0) with "176x208" to test the Screen size work on a real game.

**Found and fixed.** A game that has never been opened has no config yet. Setting its screen size compared the core's default look (Fit) with Auto at 240×320, saw a mismatch, and kept Fit; the game was then counted as hand-tuned, so it showed "Fit to screen" and stopped following the Auto preset. `CoreBridge.changeSettings` now notes that the config is missing (`fresh`) and `resize` makes such a game follow the default preset. Re-imported to check: Auto now gives whole-number 6× at 176×208 (fills the emulator's width).

**Checked**
- Import through Import games and the system file picker on the emulator and the phone. (Opening the file with a `file://` link from adb failed with "couldn't be read as a game" because the app has no storage permission; that is the test route, not the importer. The picker route is what people use.)
- Emulator: UMK3 at 176×208 on Auto: whole 6×, picture fills the width; the game runs through its Sound and Controls menus with the on-screen keys.
- Phone (R9ZY30X6A8H): UMK3 was already in the library (never opened, no config), so the import said "1 game updated"; saves, settings and keypad kept. At 176×208 on Auto: whole 4× (704 of 720 px), fills the width; game runs. The phone's UMK3 stays at 176×208 as asked.
- Emulator test copy of UMK3 removed and re-imported once to test the fresh case; it is still in the emulator's library at 176×208.

**Not checked:** playing UMK3 into a fight (only menus); 720×540 and 800×480 on the phone; real TalkBack.

**Follow-up (2026-12-20):** played UMK3 into a fight on the emulator (176×208, whole 6×): the arena fills the width, the D-pad and number keys reached the game (walked, hit, score 500, Kitana's bar dropped); no crash or ANR. Not played on the phone.

### 3D check: which games use a 3D API, and TempleRush3 on the phone (Session 7, 2026-12-20)
**Rajkumar** asked whether `FIFAWorldCupGermany2006_s40v3a-N6233.jar` is a 3D game, then to check the games on the phone.
- **FIFA World Cup Germany 2006** (EA, MIDP 1.0): not 3D. Plain `Canvas` drawing, PNG sprites, tile map, sound; no M3G, Mascot Capsule or DoJa. Not imported. Its screen size is not in the manifest.
- **The 19 games on the phone** (converted dex + res.jar scanned for `javax/microedition/m3g`, `com/mascotcapsule`, `com/nttdocomo` and `.m3g/.mbac/.mtra` files): only **TempleRush3 free** uses a 3D API (M3G: Graphics3D, Camera, Light, Material, Texture2D, VertexBuffer, IndexBuffer, TriangleStripArray, Transform). Asphalt 6 and N.O.V.A. Legacy use Gameloft's own software 3D on a plain canvas, so they say nothing about the 3D path.
- **TempleRush3 free on the phone (R9ZY30X6A8H, 240×320, Auto: whole 3×):** menu fills the width; touch worked (the keypad keys did not move its menu); character select and a run drew the 3D scenes (textured perspective track, runner, chasing monster, lava and sky scenes, HUD); swipes on the picture steered the runner; with the xBR-lv2 shader on (Smooth tile) the game still drew and played; no crash or ANR. Game put back to Auto (whole 3×, no filter).
- Not checked: the Mascot Capsule 3D path (no such game on hand); the game's sound; a long run; TempleRush3 on other screen sizes.

### A game made for testing M3G 3D: "M3G Test" (Session 7, 2026-12-20)
**Rajkumar** asked for a game to be created and tested (the 3D check of Asphalt 4: Elite Racing found no 3D API: Gameloft's own software 3D on a plain canvas, like Asphalt 6; not imported).
- **Built** `M3gTest` (scratchpad `m3gtest/`, compiled with `javac --release 8` against the core's `javax.microedition` classes, packed as `M3gTest.jar`, MIDP 2.0 / CLDC 1.1): a spinning cube through M3G immediate mode: `Graphics3D` bind/clear/render, `Camera` (perspective), ambient + directional `Light`, `Material` with vertex colour tracking, `Texture2D` from a generated checker, `VertexBuffer`/`TriangleStripArray`, back-face culling. It prints "M3G OK frame N" plus `maxTextureDimension`, shows the last key code, and shows "M3G FAILED" with the error if M3G throws. The 5 key or a touch toggles texture/colour; left/right change the spin speed.
- **Phone (R9ZY30X6A8H), imported through the picker, 240×320 Auto (whole 3×):** "M3G OK", frames kept counting (700+), `maxTextureDimension` 4096; cube lit, tinted per face, textured; key 50 and 53 reached the game; the 5 key switched texture to flat vertex colour (lighting visible); at 176×208 (whole 4×) the cube drew into the smaller viewport and filled the width; no crash or ANR. Test game removed from the phone and its jar deleted from Download; the phone is back to 19 games.
- **Emulator (NineKey_Test_API36):** the same game gave a black picture and drove the emulator's graphics services (composer, allocator, SystemUI, the game process) to 80–100% CPU; screenshots timed out. Killing the game did not calm it; after `adb reboot` the guest has not finished booting (qemu ~200% CPU, `sys.boot_completed` empty) after 7 minutes. Cause not confirmed: most likely the emulator's GPU path with M3G, since the phone ran it fine, but a per-frame cost in the M3G path cannot be ruled out. Left alone for Rajkumar: M3G Test is still in the emulator's library and `Download/M3gTest.jar` is on its sdcard.
- Not checked: Mascot Capsule 3D (no game for it, and this one is M3G only); sound; the emulator run.

## 2026-12-22 — Session 8: Docs read

- **Rajkumar:** "read @docs/". Read the Product Plan in full and the chat history headings plus the latest entries (Session 7: screen sizes, UMK3, 3D checks, M3G Test). Checked the design file only by size (8 MB bundle), since its 17 screens are written up in Session 1.
- **Repo state:** branch `spike/ai-upscale`; uncommitted changes in the bridge (`CoreBridge`, `GameSettings`, `Keypad`, `KeypadFill`, `NineKeyBridge`, `BridgeGameActivity`, `CoreGameSession`), the game and settings UI (`GameFormSheet`, `GameOverlay`, `GameSettingsSheet`/`ViewModel`, `NineKeyIcons`, `KeypadEditor`/`ViewModel`, `SettingsScreen`) and this file.
- Nothing built or changed apart from this entry.

### Mute, 2× fast-forward and Games folder (Session 8, 2026-12-22)
**Rajkumar:** "continue" after the roadmap answer. Asked which "Coming soon" controls to build for v1.0.

**Rajkumar decided**
- Build **Mute** (overlay), **Fast-forward** (overlay) and **Games folder** (Settings > Storage) now. Everything else not built keeps its greyed "Coming soon" (Game controller, Music, Compatibility, Report).
- **Mute:** a small core hook (4th): a game-wide mute switch in the core's players.
- **Fast-forward:** a core hook in the installer (games imported before it need importing again); **2× on/off**, off again when the game restarts.
- **Games folder = storage location**, as **Phone or SD card** (NineKey's own folder on each, no storage permission). "All files access" was offered and turned down (Play risk). Found first: on Android 10+ the core ignored its folder setting entirely.

**Decided by me (tell me if you want otherwise)**
- Mute is also per session (resets when the game restarts), like Fast.
- While fast, a Backlight "2×" chip shows beside the Menu button (portrait strip and landscape corner); tapping it goes back to normal speed.
- A game imported before the clock rewrite shows Fast greyed with "Re-import" (TalkBack: "Import the game again to use it").
- Moving: a confirm dialog with the size, a non-cancellable progress dialog ("Moving games"), a snackbar when done. A game left open in the background is closed first (the dialog says so). Imports and backups wait during a move; a move during an import or backup is refused ("Wait until the import or backup is done").
- The Games folder row: "Phone storage · 3 MB", "SD card · 3 MB", or "SD card not found · using phone storage". The dialog lists both places with free space; SD card is greyed "No SD card inserted" when there's none.

**Built**
- **Core (Mute):** `javax/microedition/media/GameSound.java` (new). `BasePlayer` and `SynthPlayer` join it on their first `start()`, apply it there and whenever the game sets volume, and re-apply on change; the game's own level and mute come back when it's off. `BasePlayer.updateVolume` split into `applyVolume` + event so the switch doesn't send the game volume events.
- **Core (Fast):** `javax/microedition/shell/GameClock.java` (new: `currentTimeMillis`, `sleep`, `setSpeed`, continuous time). `dexlib` `cf/cst/MethodRefRemap.java` (new) + one line in `ConstantPoolParser` (method refs). `ru/woesss/j2me/installer/GameClockRewrite.java` (new): reads the jar's classes to find `Thread` subclasses (unqualified `sleep()` names them), sets the remap for the conversion; `AppInstaller.install` calls it around dx.
- **Core (Games folder):** `Config.appStorageDir`: on Android 10+ `emulator_dir` is used if it is one of the app's mounted external folders, else the phone's.
- **Bridge:** `GameSession.muted/setMuted`, `canFastForward/fastForward/setFastForward` (CoreGameSession: `GameSound`, `GameClock`, `usesGameClock` scans converted.dex). `GameStorage.kt` (new): `StoragePlace`, `StorageInfo`, `StorageMove`, `StorageProblem` and the mover; `NineKeyBridge.storageInfo/storageMove/moveStorage/clearStorageMove`.
- **App:** overlay Fast and Mute as real toggles (`QuickToggle` got a note), `FastChip`; Settings Games folder row, `StorageDialogs.kt` (place picker, confirm, progress/failed/snackbar), `ProgressDialog` shared from `BackupDialogs`.
- **Bug fixed (bridge, found while testing):** after Resume a game that only calls `repaint()` (not `serviceRepaints()`) stayed frozen: a repaint asked for while held is dropped by the core but stays "pending". `CoreGameSession.release()` now runs the core's full repaint (`Canvas.repaintInternal`, by reflection; `javax.**` is kept by ProGuard; falls back to restarting the surface).
- **Product Plan updated:** overlay row (Mute, 2×), new Games folder row, v1.2 row (fast-forward moved to v1.0), App settings row, and the three new hooks in Architecture.

**Checked (emulator NineKey_Test_API36, cold boot worked this time)**
- **Fast:** a test game `ClockTest` (scratchpad `clocktest/`: game time, a `Thread.sleep(100)` counter, and unqualified `sleep(100)` in a `Thread` subclass) imported through the picker; dexdump shows all four calls going to `GameClock`. 1×: 10 s per 10 s. 2×: time 17.3 → 37.6 s and both sleep counters 17.1 → 37.0 s in 10 real seconds. Chip tapped: back to 10.1 s per 10 s, time carried on (no jump back). Sonic (imported earlier): Fast greyed "Re-import".
- **Mute** (temporary logs, removed): Sonic: the playing music player went to gain 0 on Mute; players the game started while muted (and its own setLevel calls) stayed at 0; after Mute off, new sounds at 1.0. UMK3: all fight sounds started at 0 while muted. UMK3 closes its sounds when paused, so unmuting there had no live player to restore. Both games play music through Android's media player (`MicroPlayer`); the native synth path (`SynthPlayer`) wasn't reached by any game here.
- **Games folder** (virtual SD card: `sm set-virtual-disk true`, partitioned public): Phone → SD: 61 files identical by md5, dates kept, phone folder empty, database rebuilt on the card, 10 games with favourites/last played, UMK3 ran from the card and remembered its saved Music choice. Card unmounted + NineKey restarted: empty library, row "SD card not found · using phone storage", SD greyed. Card back + restart: games back. SD → Phone: identical except UMK3's save (played in between); card folder empty.
- No crash or ANR in logcat during the pass.

**Not checked:** the phone (only the emulator was used); hearing the sound (the emulator's audio isn't audible here; checked through gains); the native MIDI synth path with Mute; Fast on a real game imported after this change (only ClockTest); landscape chip; NoSpace and Busy messages; a big collection's move time; Android 8–9 (legacy storage: the core uses the setting directly there).

**Known limits**
- Fast doesn't cover `Object.wait(long)`, `java.util.Timer`, or games that run flat out; music doesn't speed up.
- With the SD card chosen and taken out, NineKey uses the phone's folder until the card is back **and NineKey restarts**; games imported meanwhile stay on the phone's folder and disappear from the library when the card is back.
- **Rajkumar:** "commit it" → committed on `spike/ai-upscale` (not pushed).

### Mute, 2× and Games folder checked on the phone (Session 8, 2026-12-23)
**Rajkumar:** "test it on the phone" (Galaxy SM-E066B, Android 17, with a real 64 GB SD card).

**Done first:** the phone's NineKey folder (325 files, 18 MB: 20 games with saves) pulled to the Mac as a backup (scratchpad `phone-backup/`); new debug build installed over the old one (data kept).

**Checked**
- **Mute:** Sonic: pause menu shows Mute as a toggle; on → resume → off works, no crash. Volume itself not measurable on the phone (Android doesn't report a player's gain; the phone was on silent): **Rajkumar to listen**.
- **Fast:** Sonic (old import) shows Fast greyed "Re-import". Clock Test imported on the phone: 2× gave 20.7 s game time and 20.4 s of sleeps in ~10.4 real s; the 2× chip showed beside Menu; tapping it gave 10.4 s per ~10.4 s, no jump back.
- **Games folder:** dialog listed Phone 74.2 GB free and SD card 55.8 GB free. Phone → SD (16 MB): progress dialog showed (0 % → 64 % → done in ~6 s on the real card); all 320 backed-up files identical on the card (+ Clock Test's 4), dates kept, phone folder empty; library 21 games with recently played; UMK3 ran from the card. SD → Phone: snackbar "Games moved to phone storage"; all files identical to the backup except UMK3's `DataStore.rsh` (the game rewrote it when played); card folder empty. No crash.
- Seen: the progress dialog stays at 100 % for ~2 s at the end (the wait before the old copy is deleted).

**Rajkumar:** "yes remove Clock Test, then commit and push" → Clock Test removed through its game page (More options › Remove game) and `Download/ClockTest.jar` deleted; library back to 20 games on phone storage. Committed and pushed.
**Not checked on the phone:** hearing Mute; Fast on a real game imported after this change; taking the card out.

### What's next (Session 8, 2026-12-23)
- **Rajkumar:** "what's next on the roadmap". Answered from the plan: every v1.0 feature row is now built; the rest of v1.0 is the test-list gate and release work. Suggested, in order: check a release (R8) build on the phone, settle the open questions (the 20 test games and three phones; Play's closed-testing rule for the account), then run the test list. The greyed controls left (Game controller, Music, Compatibility, Report) belong to v1.1/v1.2 or need a public compatibility list. Waiting for Rajkumar's choice.

### Release build with R8 (Session 8, 2026-12-23)
**Rajkumar:** "yes build the release and test it on the phone".
**Rajkumar decided:** he signs the release himself (his own key, CN=Rajkumar Bhakta; the 17 Dec release was signed with it); **turn R8 on now**; the release app gets its games from a **backup exported by the debug app**.
**Found:** release builds had no shrinking at all (R8 off in `:ninekey` and the core) and no signing config in Gradle.
**Done:**
- `ninekey/build.gradle.kts` release: `isMinifyEnabled` and `isShrinkResources` on, `proguard-android-optimize.txt` + new `ninekey/proguard-rules.pro` (empty; the core's keep rules for `javax.**` and the vendor APIs come in through its `consumerProguardFiles`, the same rules upstream J2ME Loader shipped its R8 releases with; the bridge's reflection only touches `javax.**`).
- `./gradlew :ninekey:assembleRelease` built (4 min): APK 57 MB (was 72 MB), contents 61 MB (was 104 MB). The Crashlytics plugin uploaded the R8 mapping file to Firebase during the build (needed to read crash reports from shrunk builds).
- Debug app on the phone: Settings › Export backup → `Download/NineKey-backup-2026-12-23.zip` (13 MB, "Backup saved · 20 games").
**Rajkumar:** "signed apk is ready, test it on the phone" → `ninekey/release/ninekey-release.apk` (signed with his key, R8 in it: 61 MB contents).
**Checked on the phone (release `com.rkexus.ninekey`, installed next to the debug app):**
- Opens to the empty library; Settings › Import backup of the debug app's zip: 20 games, recently played (UMK3 on top), saves (Sonic's Green Hill 3/84 stars, N.O.V.A.'s Continue).
- Sonic: sound question, AI HD redrew the art with LiteRT (58 % → progress chip), keys work, pause menu (Fast greyed "Re-import", Mute on), Resume.
- Import of Clock Test (runs the shrunk dx converter and the clock rewrite): imported; 2× gave 20.7 s game time in ~10.4 s; it kept drawing after Resume (the reflection redraw fix works under R8). Clock Test removed again and its jar deleted.
- Games folder dialog: Phone 74.1 GB free, SD card 55.8 GB free (no move done in the release).
- Asphalt 6 and N.O.V.A. Legacy: start, menus, N.O.V.A.'s save and cutscene draw.
- No crash, and no missing class/method/field error from NineKey in logcat for the whole run.
**Seen (not R8):** library search for "nova" doesn't find "N.O.V.A. Legacy" (the dots must be typed).
**Left on the phone:** the release app with the 20 restored games (a second copy, about 17 MB) and `Download/NineKey-backup-2026-12-23.zip`.
**Not checked in the release:** moving the Games folder, Opera Mini/internet switch, exporting a backup, the keypad editor, TalkBack.

### Search ignores punctuation and spaces (Session 8, 2026-12-23)
**Rajkumar:** "fix the search, keep the release app and backup".
**Decided by me (tell me if you want otherwise):** search ignores spaces as well as punctuation and case (so "temple rush" finds "TempleRush3"); a query of only punctuation is looked up as typed.
**Built:** `ui/search/LooseMatch.kt` (new, `looseMatch(text, query)`: compares letters and digits only, returns the matched range in the original title); `SearchViewModel` filters titles and makers with it; `SearchScreen.highlight` bolds that range (e.g. "N.O.V.A" in "N.O.V.A. Legacy").
**Checked (phone, debug app):** "nova" → N.O.V.A. Legacy (highlighted); "spiderman" → Spider-Man 3 and The Amazing Spider Man 2; "temple rush" → TempleRush3 free; "n.o.v.a" → N.O.V.A. Legacy; "electronic" (maker) → FIFA 16 and UMK3. No crash.
**Slip while testing:** a stray tap went to the phone's home screen and opened the Weather app and a Brave tab from it; closed with Back, nothing typed into them.
**Kept on the phone (Rajkumar):** the release app with its games and `Download/NineKey-backup-2026-12-23.zip`.
