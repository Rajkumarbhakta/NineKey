# NineKey — Product Plan

Dec 3, 2026 · @Rajkumar

## Vision & positioning

NineKey is the best-looking, easiest way to replay the Java phone games of the 2000s on a modern Android phone. It is a fork of the open-source J2ME Loader (Apache 2.0) with a new Material 3 Expressive interface, a real game library and better-than-original graphics.

**Pitch:** Your old phone games, reimagined.

**Why now:** Existing J2ME emulators run games well but look and feel like developer tools. A large audience, especially in India and other markets where Nokia and Sony Ericsson phones dominated, grew up on these games and now carries flagship-class phones.

**What makes it different**

- A library that feels like a game launcher, not a file list
- Visual upgrades the original phones never had: upscaling filters, phone skins, high-resolution 3D and, later, on-device AI upscaling ("NineKey HD")
- Setup in seconds: sensible per-game defaults and community-tested settings instead of manual tweaking

## Target users

The primary user is the nostalgic player; the other two shape later features.

| Persona | Who | Job to be done | What they need from NineKey |
| --- | --- | --- | --- |
| Nostalgic player (primary) | 22–35, played Java games on a family Nokia, casual today | "Let me replay the game I loved in five minutes, without fiddling" | One-tap import, games that just work, good touch controls |
| Retro enthusiast | Collects and tests many games, active on Reddit, Discord and XDA | "Make my collection look and sound as good as possible" | Shaders, skins, SF2 audio, per-game tuning, gamepad support |
| Homebrew developer | Still builds or ports J2ME games as a hobby | "Get my game in front of players" | Accurate emulation, a way to package a game as its own APK (from JL-Mod) |

## Principles & guardrails

NineKey is an emulator and a library, never a source of games. Every feature decision is checked against these rules.

1. **No game distribution.** No built-in store, no links to download sites, no "free games" wording in the app, listing or screenshots. Users import files they already have.
2. **Credit the base.** Keep the Apache 2.0 notices; "Based on J2ME Loader by Nikita Shakarun" appears in the README and the About screen, and JL-Mod is credited for any code ported from it.
3. **No borrowed brands.** No "Java", "J2ME", "Nokia" or "T9" in the name, icon or store listing.
4. **Works offline.** Everything except optional backup, community data and optional AI model downloads works with no account and no network. The built-in AI HD model ships inside the app.
5. **Respect the game.** Enhancements are opt-in per game and never change gameplay; the original look is always one tap away.

## Features by release

The MVP ships the new experience on top of the existing emulator core; graphics upgrades follow in two waves, with AI upscaling as the v2 headline.

| Release | Feature | Why it matters |
| --- | --- | --- |
| MVP (v1.0) | Library: grid of games with icon or cover, recently played, favourites, search | First impression; replaces the old file list |
| MVP (v1.0) | Import: system file picker, folder import, share-to-NineKey, duplicate detection by file hash | The only way games get in, so it must be effortless |
| MVP (v1.0) | Game details: settings, controls, stats (time played, last played) | One place to tune a game |
| MVP (v1.0) | Per-game settings as a bottom sheet with presets (Auto, Sharp, Smooth, Original) | Replaces long preference screens |
| MVP (v1.0) | Per-game **Internet access** switch, **off by default** for every game (Game settings, shown on the details page) | Old games can open connections on their own; the player decides which ones may go online |
| MVP (v1.0) | Visual keypad editor: drag, resize, opacity, layout per orientation | The biggest pain point in today's apps |
| MVP (v1.0) | D-pad only / Number pad only fills the screen under the game (portrait); in a short window (pop-up) the game picture gets smaller so the pad keeps at least 200dp | Big, easy-to-hit keys when the player only needs one pad |
| MVP (v1.0) | Upscaling filters (xBRZ, ScaleFX) and an integer-scale option | Instant visual win on every 2D game |
| MVP (v1.0) | In-game overlay: pause, quick settings, screenshot, exit, **Mute** and **2× fast-forward** (both reset when the game restarts; a 2× chip shows while fast) | Basic control without leaving the game |
| MVP (v1.0) | Game screens (text input, forms, lists, alerts) shown as a NineKey bottom sheet over the dimmed game, with the game's own commands as buttons | The old core dialogs were hard to read and broke the look |
| MVP (v1.0) | **Games folder** (Settings > Storage): keep games, saves and settings on the phone's storage or an SD card, and move them across | Big collections and phones with little space |
| MVP (v1.0) | Crash reports and usage statistics (Firebase Crashlytics and Analytics), with a "Share crash reports and usage statistics" switch in Settings > About, on by default | Fix crashes fast and learn which games and settings matter, with the user in control |
| v1.1 | Phone skins: a rounded handset drawn around the game in portrait (Silver, Graphite, Ocean, Coral), picked per game in Game settings, with the keys in the skin's colours. NineKey's own brand-free art, not ported from JL-Mod | Nostalgia and shareable screenshots |
| v1.1 | LCD/CRT shaders (ported from JL-Mod) | The look of the old screens |
| v1.1 | SF2 soundfonts for MIDI music | Music closer to the original phones |
| v1.2 | Gamepad support, haptic key presses and FPS cap (fast-forward moved to v1.0) | Comfort for long sessions |
| v1.2 | Save backup and restore of game saves (RMS) to Google Drive | Progress survives a new phone |
| v1.3 | Community data: compatibility reports, shared keymaps and settings presets | Network effect without hosting any game |
| v2.0 | High-resolution 3D for M3G and Mascot Capsule games | Large jump for 3D titles |
| v2.0 | NineKey HD: on-device AI super-resolution via LiteRT, shader fallback on weak devices | Unique feature and portfolio centrepiece |
| v2.0 | Downloadable AI models: an AI models screen (opened from a row in Settings > Storage) shows the built-in AI HD and each optional model as a card with a before/after sample picture, size, speed class and credit; the user downloads or deletes any of them at any time, and each game picks one in HD graphics | Sharper models for people with fast phones, without making the app bigger |
| v2.0 | Fast-phone support: every model carries a speed class (Fast, Heavy, For high-end phones); the in-game chip shows the minutes left, measured on the phone | Big models stay available to everyone, and nobody is surprised by a slow first start |
| v2.x | Snapdragon NPU models: AI HD models that run on the phone's NPU (for example Qualcomm AI Hub's runtime), which is far faster than the GPU on 8 Gen 3 and 8 Elite phones | High-end phones can run big models in seconds per game; needs a Snapdragon test phone |

**Not doing:** game store or catalog, cheats that edit game memory, save states (snapshotting the Java VM is high effort and fragile).

## Key flows & screens

The core loop is import, play, tune; each should take seconds.

**First launch to first game (target: under 60 seconds)**

1. Welcome screen with one line on what NineKey does and an "Import games" button
2. File picker opens; the user selects one or more JAR/JAD files or a folder
3. NineKey reads each game's name, vendor and icon from its manifest and adds it to the library
4. The user taps a game; it launches with the Auto preset and a default keypad
5. A one-time tip shows how to open the in-game overlay

**Tuning a game**

1. Long-press the game, or open the overlay while playing
2. Pick a preset (Sharp, Smooth, Original) or open full settings in a bottom sheet
3. Changes preview live behind the sheet; "Reset to default" is always visible

| Screen | Purpose | Key elements |
| --- | --- | --- |
| Welcome / empty library | Get the first game in | Illustration, Import button, short legal note that NineKey contains no games |
| Library | Browse and launch | Large cards, Recently played row, Favourites, search, sort, grid or list toggle |
| Game details | Everything about one game | Cover, Play button, stats, settings, controls, delete |
| Settings sheet | Tune one game | Presets, resolution, filter, shader, skin, audio, FPS |
| Keypad editor | Arrange touch controls | Drag handles, size and opacity sliders, snap grid, per-orientation layouts |
| In-game overlay | Control while playing | Resume, quick filter toggle, screenshot, keypad edit, exit |
| App settings | Global defaults | Theme, default preset, games folder (phone or SD card), backup, AI models, About and licenses |
| AI models | Download and delete AI HD models | Built-in AI HD card, a card per downloadable model (before/after sample, size, speed class, credit, Download / progress / Delete), total space used |

## Design direction

The app should feel like a modern game launcher with a wink to old phones: dark, calm UI, with backlight green used only where the user acts.

- **Brand:** the keypad-grid icon with the lit ninth key ([logo canvas](https://claude.ai/artifact/8vrc9dNH8nqkRXM6wrbhyP)). Palette: Ink #10221B, Key #2A4A3B, Backlight #C6F25E, Paper #F3F1E7. Wordmark in Space Grotesk Bold.
- **Material 3 Expressive:** expressive shapes on game cards and the Play button, button groups for presets, a floating toolbar in the library, and the wavy loading indicator while a game boots.
- **Dynamic colour:** offered as an option, with the NineKey palette as the default so screenshots stay on-brand.
- **Motion:** spring-based transitions; the game cover expands into the game screen on launch; the lit-key pulse is the splash animation.
- **Keypad feel:** large rounded keys, a subtle press animation and haptic tick on each press; the D-pad and soft keys visually grouped like a real phone.
- **Accessibility:** text contrast at least 4.5:1, touch targets at least 48dp, TalkBack labels on every control, a high-contrast keypad option and scalable keypad text.

## Architecture & technical plan

Keep the emulator core untouched and build everything new around it, so upstream fixes can still be merged.

The core has small, agreed hooks: ScaleFX, HD sprites (`Image.java`, plus calls in `Graphics`: a lookup in `drawRGB` so pictures a game decodes and draws itself are upscaled too, and a note of where each whole picture is drawn, for joined pictures) and the **internet gate** in `Connector.java` (one check before any connection opens; unset, the core behaves as before). The gate is needed because Android's internet permission covers the whole app, so a single game can't be blocked from outside. NineKey sets it in the game's process: `http`, `https`, `socket`, `serversocket`, `ssl`, `datagram`, `ftp` and `rtsp` connections fail with a normal connection error unless the game's `ninekey-internet` file exists, and the player is told once ("This game tried to go online") with a Settings shortcut. It is read at every connection, so the switch works while the game runs. A game that opens a link in the phone's browser (`platformRequest`) is not covered.

Three more hooks came with v1.0's overlay and storage work:

- **Mute** (`GameSound` in `javax.microedition.media`): one switch for all of a game's sound. The core's two player bases (`BasePlayer` for Android's media player, `SynthPlayer` for the native MIDI synths and tones) join it when they first start and apply it to their volume; the game's own volume and mute come back when it's off. Vendor sound APIs go through these players. Never set, nothing changes.
- **Fast-forward clock** (`GameClock` in `javax.microedition.shell`, set up by the installer's `GameClockRewrite` through a `MethodRefRemap` hook in the converter's constant-pool reader): when a game is imported, its calls to `System.currentTimeMillis()` and `Thread.sleep(long)` are sent to `GameClock`, which behaves the same at speed 1 and runs the game's time twice as fast at 2× (sleeps halved; time never jumps back). `sleep(...)` written inside a game class that extends `Thread` names that class, so the installer reads the game's classes first to find them. Games imported before this need importing again (the overlay's Fast says "Re-import"); NineKey tells by looking for `GameClock` in the converted code. Not covered: `Object.wait(long)`, `java.util.Timer`, and games that run flat out without sleeping. Music doesn't speed up.
- **Games folder** (`Config`): on Android 10 and later the core always used NineKey's folder on the phone; it now also accepts NineKey's choice (`emulator_dir`) when it is NineKey's own folder on a mounted SD card, else falls back to the phone's. No storage permission is needed for either. The bridge's `GameStorage` copies everything (keeping file dates), switches the setting only when the copy is whole (the core and its game list follow at once), then deletes the old copy; a game left open is closed first. The core's game-list database isn't copied: the core builds it again from the game folders, as after a backup import. With the card out the library is empty until it's back and NineKey restarts.

- **Game screens:** when a game shows a text box, form, list or alert, the bridge reads it (through `NineKeyScreens`, a small accessor class in the core's own package inside the bridge module, so the core is not edited) and the UI draws it as a bottom sheet. Typing, choices and sliders are written back to the core's own screen, and the game's commands run as usual. The core's old screen stays hidden underneath; a form with a game-drawn item (`CustomItem`) keeps the old screen.
- **Joined pictures (AI HD):** many games draw one picture as several pieces (N.O.V.A.'s menu background is 20 of 60×64, Asphalt's title 8 of 120×80 that overlap by a pixel). Upscaled one by one, lines show where they meet. The bridge's `PieceJoiner` notes where every piece bigger than 16 px is drawn; when the drawing settles, pieces that meet edge to edge (or overlap by up to 2 px) on one surface and cover a rectangle (up to 360×360, each piece once) are joined, upscaled once on the HD thread, and each piece gets its part. The part is also saved as the piece's own AI copy, so later starts show the joined look from the first frame, also in games that draw a screen only once. Pixel-art HD doesn't need it.
- **Phone skins:** a skin is a rounded handset NineKey draws on top of the game in the overlay: an earpiece grille, a dark rounded frame round the picture, then the keys. The body has a window cut out where the core puts the picture (the bridge works out that rectangle from the game's size and scaling, as it does for the filled pad). Portrait gives the core's game frame margins: 40 dp above (under the menu strip) and 32 dp on each side. Landscape wraps the picture closely (30 dp above, 22 dp below) with the keys in the side areas, so the core is untouched and a fitted picture or whole-number scale shrinks to fit. The choice is a `ninekey-skin` file in the game's settings folder, read in the game's process and applied at once. Not with a stretched picture. The art is drawn in code (`ui/skin/PhoneSkins.kt`): Silver, Graphite, Ocean, Coral are colour sets of one shape.
- **Key style:** keys are raised (a darker lower edge), the soft keys are short pills with a dash, letters sit beside the numbers (2 ABC), the D-pad is a ringed disc with bare arrows and a big OK. A pressed key sinks onto its edge and shrinks a little. This is the look with or without a skin (theme colours when there is none); high contrast keeps plain labelled keys.
- **Both pads, portrait:** with a phone skin on, NineKey arranges them: the D-pad on top, centred, with the soft keys at its sides, and the number pad filling the width under it (the picture shrinks to leave 400 dp), like the D-pad only and Number pad only modes. Without a skin the player's own layout is used, side by side by default (D-pad left, number pad right), and keys can be dragged. Landscape keeps free placement: soft keys above the D-pad on the left, the number pad on the right.
- **Keypad editor groups:** select a number key, then "Whole pad", to move the whole number pad (drag any of its keys) or size it with one slider; opacity too. Single keys still move on their own.
- **D-pad only:** the disc shows four corner brackets for the diagonals (up-left, up-right, down-left, down-right) and the eight directions share the circle equally (45° each); the * and # keys sit in the bottom corners beside the disc (they are the number keys that stay when only the D-pad is shown, and can be hidden like any key).
- **LCD and CRT looks (v1.1):** two extra choices in the Screen filter list (one filter at a time), written for NineKey (not ported): LCD draws a thin dark grid between the game's pixels, CRT draws bright scanlines with dark gaps and slight sideways blending. Both run as core shaders (need the OpenGL graphics mode, like xBR), read the game's size on screen from `u_setting.x`, and fade out when pixels are under about 2 screen pixels. The settings preview draws the same grid or lines.
- **Keys:** NineKey's keypad holds every key down for at least 120 ms, because many games read keys once a frame and miss a press and release that fall between two frames. Besides the number pad, soft keys and D-pad it has the extra keys some games need: A and B (Sony Ericsson's gaming keys) and the green Call and red End keys. They are hidden by default; the player shows them in the keypad editor, per game or in the shared layout.
- **Import with a JAD:** when a JAD and its JAR are picked together, the JAR is used and nothing is downloaded, even if the JAD names a web address; a game already in the library is updated with the JAD's values. A game imported without a JAD gets `URL-OPERATOR="0"` (some games refuse to start without it); values from a JAD always win.

&#91;embedded content: NineKey modules · new UI over the existing core\]

The bridge is the key design decision: if the UI only ever calls the bridge, the core can be updated from upstream with few conflicts.

- **Stack:** Kotlin, Jetpack Compose with Material 3 Expressive, Hilt, Room, DataStore, Coroutines and Flow, Clean Architecture per feature module.
- **Minimum Android:** Android 8.0 (API 26) to keep adaptive icons and modern storage simple; confirm against the core's native requirements.
- **First spike (week 1):** build upstream unchanged, then launch one game from a bare Compose screen through a stub bridge. This proves the integration before any design work.
- **Rendering:** the core's frame is drawn into a GL surface where filters run as shaders; the AI step in v2 reads the same texture, so the pipeline is built once.
- **Quality:** a test list of 20 popular 2D and 3D games checked on three device tiers before every release; Firebase Crashlytics for crashes.
- **Firebase (project ninekey-rkexus):** Crashlytics and Analytics, both behind one switch in Settings > About (on by default, kept by the SDKs from the next start). `google-services.json` stays out of git; the debug app has its own Firebase app (`com.rkexus.ninekey.debug`). Cloud Storage for Firebase hosts the model files and a `models/catalog.json`; its rules allow reading one file by name and nothing else, and the project is on the Blaze plan with a budget alert. Firebase ML's model downloader is not used because it shuts down on 15 June 2027.
- **AI HD models:** the built-in model is Real-ESRGAN's compact anime model (BSD-3, 2.5 MB) and always works offline. Downloadable models share its contract (LiteRT file, 4× from 32×32 tiles, run on the GPU in a single "NineKeyHd" thread) and are listed in `catalog.json` with id, size, SHA-256, speed class and credit, so a new model needs a catalog line and an uploaded file, not an app update. A download goes to a temporary file and is kept only if its size and checksum match. Art made by a model is cached per model and deleted with it. A game set to a model that isn't on the phone uses the built-in AI HD.
- **Model choice:** a pixel-art model must be licensed for commercial use, because NineKey Plus is paid (WTFPL, CC0, BSD and Apache are fine; most community pixel-art models are non-commercial and are left out). First candidate: PixelPerfect V4 (WTFPL, 16.7M parameters), the sharpest of five tested, at about 250 ms per tile on a Dimensity 6300 GPU (a game's first start takes about 8 minutes; later starts are instant). It is offered in three sizes: 32-bit (67 MB), 16-bit (34 MB, the same look and speed, so the one to recommend) and 8-bit (18 MB, about a quarter slower). Qualcomm AI Hub's ESRGAN (Apache-2.0, same network and size) was tested and is a photo model: it runs on plain LiteRT but draws noise and jagged edges on pixel art, so it is not offered. Its value is Qualcomm's NPU speed (about 25–48 ms per 128×128 tile on 8 Gen 3 and 8 Elite), which is the target of the v2.x NPU step with a pixel-art model.

## Roadmap

At side-project pace (about 10–12 hours a week), v1.0 reaches Google Play in May 2027 and NineKey HD in November 2027.

&#91;embedded content: NineKey roadmap · 5 phases, 2 gates\]

The two gates are hard stops: if the bridge spike fails, rethink the base (JL-Mod or a thinner fork) before any UI work; if the test list does not pass, launch slips rather than shipping a broken first impression.

## Success metrics

The first-year targets below are starting guesses to revisit after the beta.

| Metric | Target | Why |
| --- | --- | --- |
| Time from install to first game running | Under 60 seconds (median) | Proves the import flow works |
| Games that launch on the first try | 90% or more of imported games | Compatibility is the product |
| Crash-free sessions | 99% or more | Emulators crash easily; quality builds ratings |
| Day-7 retention | 25% or more | Shows players come back, not just try once |
| Play Store rating | 4.5 or higher | Main driver of organic installs |
| Games tuned with a preset, not manual settings | 80% or more | Validates the "no fiddling" promise |
| NineKey HD frame rate on a mid-range phone | 30 fps or more | Bar for shipping AI upscaling |

## Risks, monetization & open questions

The biggest risks are legal positioning and the old codebase; both are handled by the guardrails and the week-1 spike.

| Risk | Impact | Mitigation |
| --- | --- | --- |
| Store listing or a user review implies piracy | Play removal, and the personal account (with TooAi, GDealz and Clearbox) put at risk | Guardrails above; listing shows only homebrew or self-made test games; no download links anywhere |
| Old core is hard to build or wrap | MVP delayed | Week-1 spike gate; fall back to JL-Mod or a thinner fork |
| Game compatibility gaps | Bad reviews | Public compatibility list; per-game settings; credit and contribute fixes upstream |
| AI upscaling too slow on mid-range phones | v2 headline misses | Device tiers; shader upscaling as fallback; tiny built-in model; heavy models are optional downloads with a speed class and a time estimate |
| A downloadable model's licence forbids commercial use, or its source can't be checked | Plus purchase or Play listing at risk | Catalog models must be WTFPL, CC0, BSD or Apache; credit shown in the app and Licences; checked before each model is uploaded |
| Model downloads cost more than expected | Surprise Firebase bill | Blaze budget alert; models are 67 MB each and read once per user; rules allow reading one file by name only; revisit hosting if usage grows |
| Crash reports and statistics need to be declared | Play data-safety form rejected | Declare Crashlytics, Analytics and Cloud Storage downloads on Play's data-safety form; the Settings switch turns collection off |
| Solo time runs out | Roadmap slips | Phases are shippable on their own; v1.x items can move freely |

**Monetization (recommended):** free and fully usable, with no ads during gameplay. An optional one-time "NineKey Plus" purchase unlocks extra skin packs, NineKey HD and Drive backup, priced for the Indian market. Apache 2.0 allows a commercial fork as long as notices are kept.

**Open questions**

- [ ] Open-source the NineKey app too, or keep the new UI closed? Open source builds goodwill and portfolio value; closed protects Plus.
- [ ] Is the developer account subject to Play's closed-testing requirement for newer personal accounts? If so, recruit testers during the MVP phase.
- [ ] Which 20 games form the test list, and which three phones are the device tiers?
- [ ] Where do covers come from for the library: game icons only at launch, or a community-maintained art set later?
