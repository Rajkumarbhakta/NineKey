package com.rkexus.ninekey.bridge

import android.app.Application
import android.content.Context
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.view.Display
import android.view.WindowManager
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.rkexus.ninekey.bridge.data.AppSettingsDao
import com.rkexus.ninekey.bridge.data.AppSettingsRow
import com.rkexus.ninekey.bridge.data.GameFileDao
import com.rkexus.ninekey.bridge.data.GameMeta
import com.rkexus.ninekey.bridge.data.GameMetaDao
import com.rkexus.ninekey.bridge.data.KeypadJson
import com.rkexus.ninekey.bridge.data.KeypadLayoutDao
import com.rkexus.ninekey.bridge.data.KeypadLayoutRow
import com.rkexus.ninekey.bridge.game.BridgeGameActivity
import com.rkexus.ninekey.bridge.game.CoreGameSession
import com.rkexus.ninekey.bridge.game.GameActivityClass
import com.rkexus.ninekey.bridge.game.GameSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.applist.AppListModel
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.config.ProfileModel
import ru.playsoftware.j2meloader.config.ProfilesManager
import ru.playsoftware.j2meloader.config.ShaderInfo
import ru.playsoftware.j2meloader.util.Constants
import ru.playsoftware.j2meloader.util.FileUtils
import ru.woesss.j2me.jar.Descriptor

/**
 * [NineKeyBridge] backed by the unchanged J2ME Loader core plus NineKey's own database.
 *
 * The core's game list lives in an activity-scoped [AppListModel] (its installer dialog
 * looks it up from the activity), so the bridge follows whichever activity is attached.
 */
@Singleton
internal class CoreBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metaDao: GameMetaDao,
    private val keypadDao: KeypadLayoutDao,
    private val fileDao: GameFileDao,
    private val appSettingsDao: AppSettingsDao,
    @GameActivityClass private val gameActivity: Class<out BridgeGameActivity>,
) : NineKeyBridge {

    private val host = MutableStateFlow<FragmentActivity?>(null)

    /** Lives as long as the app: imports carry on while the user browses. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val importer by lazy {
        GameImporter(context.applicationContext as Application, metaDao, fileDao, appScope) { latestApps }
    }

    private val backups by lazy {
        GameBackup(context.applicationContext, metaDao, keypadDao, fileDao, appSettingsDao, appScope) { latestApps }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val coreApps: Flow<List<AppItem>> = host.flatMapLatest { activity ->
        // No activity (e.g. between config-change instances): emit nothing, keep the last list.
        if (activity == null) emptyFlow() else observeCoreApps(activity)
    }

    /** The core's latest list, so a [Game] can be mapped back to its [AppItem]. */
    @Volatile private var latestApps: List<AppItem> = emptyList()

    override val games: Flow<List<Game>> = coreApps
        .onEach { apps ->
            latestApps = apps
            apps.forEach { metaDao.insertIfMissing(GameMeta(gameKey = it.path)) }
        }
        .combine(metaDao.observeAll()) { apps, metas ->
            val byKey = metas.associateBy { it.gameKey }
            apps.map { it.toGame(byKey[it.path]) }
        }

    override fun attach(activity: FragmentActivity) {
        val dir = File(Config.getEmulatorDir())
        val model = ViewModelProvider(activity)[AppListModel::class.java]
        if (FileUtils.initWorkDir(dir)) model.onWorkDirReady()
        host.value = activity
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            // Another NineKey window (e.g. opened by sharing a file) may have taken over.
            override fun onResume(owner: LifecycleOwner) {
                host.value = activity
            }

            override fun onDestroy(owner: LifecycleOwner) {
                if (host.value === activity) host.value = null
            }
        })
    }

    override val importRun: StateFlow<ImportRun?> get() = importer.run

    override fun importGames(uris: List<Uri>) {
        val activity = host.value ?: return
        if (moving) return
        importer.start(uris, ViewModelProvider(activity)[AppListModel::class.java].appRepository)
    }

    override fun stopImport() = importer.stop()

    override fun clearImport() = importer.clear()

    override fun importFolder(treeUri: Uri): Int {
        val activity = host.value ?: return 0
        val resolver = activity.contentResolver
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri),
        )
        val uris = mutableListOf<Uri>()
        resolver.query(
            children,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(1) ?: continue
                if (name.substringAfterLast('.', "").lowercase() in GameImporter.GAME_EXTENSIONS) {
                    uris += DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0))
                }
            }
        }
        importGames(uris)
        return uris.size
    }

    override val backup: StateFlow<BackupTask?> get() = backups.task

    override fun exportBackup(target: Uri) {
        if (!moving) backups.export(target)
    }

    override fun openBackup(source: Uri) = backups.open(source)

    override fun importBackup() {
        val activity = host.value ?: return
        if (moving) return
        backups.import(ViewModelProvider(activity)[AppListModel::class.java].appRepository)
    }

    override fun clearBackup() = backups.clear()

    private val storage by lazy { GameStorage(context.applicationContext, appScope) }

    override suspend fun storageInfo(): StorageInfo = storage.info()

    override val storageMove: StateFlow<StorageMove?> get() = storage.move

    override fun moveStorage(to: StoragePlace) {
        val activity = host.value ?: return
        val importing = importer.run.value?.finished == false
        if (importing || backups.task.value?.isRunning == true) {
            storage.failBusy(to)
            return
        }
        storage.moveTo(to, ViewModelProvider(activity)[AppListModel::class.java].appRepository)
    }

    override fun clearStorageMove() = storage.clear()

    /** The games folder is being moved: imports and backups wait (the Settings dialog shows it). */
    private val moving get() = storage.move.value?.isRunning == true

    private val aiModelDownloads by lazy { AiModelDownloads(context.applicationContext, appScope) }

    override val aiModels: StateFlow<List<AiModelItem>> get() = aiModelDownloads.items

    override fun refreshAiModels() = aiModelDownloads.refresh()

    override fun downloadAiModel(id: String) = aiModelDownloads.download(id)

    override fun cancelAiModel(id: String) = aiModelDownloads.cancel(id)

    override fun deleteAiModel(id: String) = aiModelDownloads.delete(id)

    override suspend fun setFavourite(game: Game, favourite: Boolean) {
        metaDao.insertIfMissing(GameMeta(gameKey = game.key))
        metaDao.updateFavourite(game.key, favourite)
    }

    override suspend fun launch(game: Game) {
        val activity = host.value ?: return
        // The game process reads the filter files from the core's shaders folder.
        withContext(Dispatchers.IO) { installShaders() }
        metaDao.insertIfMissing(GameMeta(gameKey = game.key))
        // A game without settings would open the core's first-launch settings screen; NineKey
        // gives it App settings' default preset instead (plan: "it launches with the Auto preset").
        val app = followAppSettings(game.key)
        withContext(Dispatchers.IO) { useNineKeyKeypad(game.key, app.theme) }
        metaDao.updateLastPlayed(game.key, System.currentTimeMillis())
        // What the core's Config.startApp does, but in NineKey's game screen (with the overlay).
        val intent = Intent(Intent.ACTION_DEFAULT, Uri.parse(Config.getAppDir() + game.key), activity, gameActivity)
            .putExtra(Constants.KEY_MIDLET_NAME, game.title)
            .putExtra(CoreGameSession.EXTRA_GAME_KEY, game.key)
            .putExtra(CoreGameSession.EXTRA_ICON_PATH, game.iconPath)
        // No window animation: the app already shows the Starting screen the game screen opens
        // with, so the switch can't be seen (NineKey's launch motion).
        activity.startActivity(intent, ActivityOptions.makeCustomAnimation(activity, 0, 0).toBundle())
    }

    /**
     * Brings a game that wasn't tuned by hand in line with App settings: its picture gets the
     * default preset and its key vibration the default. Settings changed outside NineKey's
     * presets (or before NineKey kept track) count as tuned by hand and are kept.
     */
    private suspend fun followAppSettings(key: String): AppSettings {
        val meta = metaDao.get(key) ?: GameMeta(gameKey = key)
        val app = withContext(Dispatchers.IO) { currentAppSettings() }
        if (!meta.lookTuned) {
            val (handTuned, matchesDefault) = withContext(Dispatchers.IO) {
                val profile = ProfilesManager.loadConfig(configDir(key))
                if (profile == null) {
                    false to false
                } else {
                    val look = profile.look()
                    (look != lookFor(storedPreset(meta) ?: Preset.Auto, profile)) to
                        (look == lookFor(app.defaultPreset, profile))
                }
            }
            when {
                handTuned -> metaDao.setLookTuned(key, true)
                !matchesDefault || storedPreset(meta) != app.defaultPreset -> applyLook(key, app.defaultPreset, tuned = false)
            }
        }
        if (!meta.vibrationTuned) {
            withContext(Dispatchers.IO) {
                val profile = loadOrCreateProfile(key) ?: return@withContext
                if (profile.vkFeedback != app.haptics) {
                    profile.vkFeedback = app.haptics
                    ProfilesManager.saveConfig(profile)
                }
            }
        }
        return app
    }

    private fun storedPreset(meta: GameMeta?): Preset? =
        meta?.preset?.let { name -> Preset.entries.firstOrNull { it.name == name } }

    /** Blocking read; call off the main thread. */
    private fun currentAppSettings(): AppSettings = appSettingsDao.getNow()?.toModel() ?: AppSettings()

    /**
     * NineKey draws its own keypad over the game, so the core's is switched off. Around the game
     * NineKey shows its Night colour (design 10), or black with the Black theme, unless the game
     * was given a colour of its own.
     */
    private fun useNineKeyKeypad(key: String, theme: AppTheme) {
        val profile = ProfilesManager.loadConfig(configDir(key)) ?: return
        val ours = profile.screenBackgroundColor in setOf(CORE_BACKGROUND, NIGHT_BACKGROUND, BLACK_BACKGROUND)
        val background = if (theme == AppTheme.Black) BLACK_BACKGROUND else NIGHT_BACKGROUND
        if (!profile.showKeyboard && (!ours || profile.screenBackgroundColor == background)) return
        profile.showKeyboard = false
        if (ours) profile.screenBackgroundColor = background
        ProfilesManager.saveConfig(profile)
    }

    override fun openSession(activity: BridgeGameActivity): GameSession =
        CoreGameSession(activity, metaDao).also { activity.hooks = it }

    override fun keypad(key: String?, orientation: KeypadOrientation): Flow<GameKeypad> {
        val scope = key ?: KeypadLayoutRow.SHARED_SCOPE
        val builtIn = KeypadLayout.default(orientation)
        return keypadDao.observe(scope, orientation.name)
            .map { rows ->
                val own = rows.firstOrNull { it.scope == scope && scope != KeypadLayoutRow.SHARED_SCOPE }
                val shared = rows.firstOrNull { it.scope == KeypadLayoutRow.SHARED_SCOPE }
                val sharedLayout = shared?.let { KeypadJson.decode(it.json, builtIn) } ?: builtIn
                val ownLayout = own?.let { KeypadJson.decode(it.json, sharedLayout) }
                GameKeypad(ownLayout ?: sharedLayout, ownLayout = ownLayout != null)
            }
            .distinctUntilChanged()
    }

    override suspend fun saveKeypad(key: String?, orientation: KeypadOrientation, layout: KeypadLayout) {
        keypadDao.save(KeypadLayoutRow(key ?: KeypadLayoutRow.SHARED_SCOPE, orientation.name, KeypadJson.encode(layout)))
    }

    override suspend fun resetKeypad(key: String?, orientation: KeypadOrientation) {
        keypadDao.delete(key ?: KeypadLayoutRow.SHARED_SCOPE, orientation.name)
    }

    override suspend fun launch(key: String): Boolean {
        // The key can come from a shortcut intent: only plain folder names inside the games folder.
        if (host.value == null || key.isBlank() || '/' in key || key.startsWith(".")) return false
        // The list may not have loaded yet when a shortcut opens the app: fall back to the manifest.
        val title = latestApps.firstOrNull { it.path == key }?.title
            ?: withContext(Dispatchers.IO) { appDir(key).takeIf { it.isDirectory }?.let(::readTitle) }
            ?: return false
        val icon = latestApps.firstOrNull { it.path == key }?.imagePathExt?.takeIf { File(it).isFile }
        launch(Game(key = key, title = title, vendor = "", version = "", iconPath = icon))
        return true
    }

    private fun readTitle(dir: File): String? = runCatching {
        Descriptor(File(dir, Config.MIDLET_MANIFEST_FILE), false).name
    }.getOrNull()

    override suspend fun details(key: String): GameDetails? = withContext(Dispatchers.IO) {
        val dir = appDir(key)
        if (!dir.isDirectory) return@withContext null
        val attrs = runCatching { Descriptor(File(dir, Config.MIDLET_MANIFEST_FILE), false).attrs }
            .getOrNull().orEmpty()
        val profile = ProfilesManager.loadConfig(configDir(key))
        GameDetails(
            sizeBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
            importedAt = File(dir, Config.MIDLET_DEX_FILE).takeIf { it.exists() }?.lastModified(),
            profile = attrs["MicroEdition-Profile"]?.trim()?.replace('-', ' ')?.takeIf { it.isNotEmpty() },
            screenWidth = profile?.screenWidth?.takeIf { it > 0 },
            screenHeight = profile?.screenHeight?.takeIf { it > 0 },
        )
    }

    /** Bumped after every settings write, so [settings] flows re-read the config file. */
    private val settingsWrites = MutableStateFlow(0)

    override fun settings(key: String): Flow<GameSettings?> =
        combine(settingsWrites, metaDao.observe(key), appSettings) { _, meta, app -> meta to app }
            .mapLatest { (meta, app) ->
                withContext(Dispatchers.IO) {
                    if (!appDir(key).isDirectory) return@withContext null
                    readSettings(key, meta, app)
                }
            }
            .distinctUntilChanged()

    override suspend fun applyPreset(key: String, preset: Preset) = applyLook(key, preset, tuned = true)

    override suspend fun resetSettings(key: String) {
        val preset = withContext(Dispatchers.IO) { currentAppSettings().defaultPreset }
        applyLook(key, preset, tuned = false)
    }

    /** Writes a preset's picture settings; [tuned] says whether the user picked it for this game. */
    private suspend fun applyLook(key: String, preset: Preset, tuned: Boolean) {
        require(preset != Preset.Custom) { "Custom is not a preset to apply" }
        val compatibility = metaDao.get(key)?.compatibilityMode == true
        val saved = withContext(Dispatchers.IO) {
            val profile = loadOrCreateProfile(key) ?: return@withContext false
            // A preset is NineKey's normal drawing: it leaves compatibility mode (first, since
            // Smooth depends on the graphics mode).
            if (compatibility) profile.graphicsMode = OPENGL_GRAPHICS
            profile.applyLook(lookFor(preset, profile), screenFit(profile))
            ProfilesManager.saveConfig(profile)
        }
        if (!saved) return
        metaDao.insertIfMissing(GameMeta(gameKey = key))
        metaDao.updatePreset(key, preset.name)
        metaDao.setLookTuned(key, tuned)
        if (compatibility) metaDao.setCompatibilityMode(key, false)
        settingsWrites.value++
    }

    override suspend fun startInCompatibilityMode(key: String): Boolean {
        val saved = withContext(Dispatchers.IO) {
            val profile = loadOrCreateProfile(key) ?: return@withContext false
            profile.graphicsMode = SOFTWARE_GRAPHICS
            profile.parallelRedrawScreen = false
            profile.screenWidth = DEFAULT_WIDTH
            profile.screenHeight = DEFAULT_HEIGHT
            if (profile.orientation == LANDSCAPE_ORIENTATION) profile.orientation = 0
            // Same picture as before, but software drawing can't run the shader filters.
            val fit = screenFit(profile)
            val look = profile.look()
            val filter = if (look.filter.needsShaders) Filter.Smoothing else look.filter
            profile.applyLook(Look.of(look.scaling, filter, fit), fit)
            ProfilesManager.saveConfig(profile)
        }
        if (!saved) return false
        metaDao.insertIfMissing(GameMeta(gameKey = key))
        metaDao.setLookTuned(key, true)
        metaDao.setCompatibilityMode(key, true)
        settingsWrites.value++
        return launch(key)
    }

    override val appSettings: Flow<AppSettings> =
        appSettingsDao.observe().map { it?.toModel() ?: AppSettings() }.distinctUntilChanged()

    override suspend fun changeAppSettings(
        theme: AppTheme?,
        dynamicColor: Boolean?,
        defaultPreset: Preset?,
        haptics: Boolean?,
        libraryView: LibraryView?,
        highContrastKeypad: Boolean?,
        keypadTextSize: KeypadTextSize?,
    ) {
        require(defaultPreset != Preset.Custom) { "Custom is not a preset" }
        val current = withContext(Dispatchers.IO) { currentAppSettings() }
        appSettingsDao.save(
            AppSettingsRow.of(
                current.copy(
                    theme = theme ?: current.theme,
                    dynamicColor = dynamicColor ?: current.dynamicColor,
                    defaultPreset = defaultPreset ?: current.defaultPreset,
                    haptics = haptics ?: current.haptics,
                    libraryView = libraryView ?: current.libraryView,
                    highContrastKeypad = highContrastKeypad ?: current.highContrastKeypad,
                    keypadTextSize = keypadTextSize ?: current.keypadTextSize,
                ),
            ),
        )
        // Games that follow the defaults pick up the change when they next start.
    }

    override suspend fun changeSettings(
        key: String,
        scaling: Scaling?,
        filter: Filter?,
        vibration: Boolean?,
        showFrameRate: Boolean?,
        hdGraphics: HdGraphics?,
        internet: Boolean?,
        phoneSkin: PhoneSkin?,
        screenSize: ScreenSize?,
    ) {
        val meta = metaDao.get(key)
        val app = withContext(Dispatchers.IO) { currentAppSettings() }
        withContext(Dispatchers.IO) {
            // A game that was never opened has no config yet: it has no look of its own to keep.
            val fresh = appDir(key).isDirectory && ProfilesManager.loadConfig(configDir(key)) == null
            val profile = loadOrCreateProfile(key) ?: return@withContext
            if (screenSize != null) resize(profile, screenSize, meta, app, fresh)
            if (scaling != null || filter != null) {
                val current = profile.look()
                val fit = screenFit(profile)
                val wanted = filter ?: current.filter
                val usable = if (wanted.needsShaders && !profile.canRunShaders()) Filter.Smoothing else wanted
                profile.applyLook(Look.of(scaling ?: current.scaling, usable, fit), fit)
            }
            vibration?.let { profile.vkFeedback = it }
            showFrameRate?.let { profile.showFps = it }
            ProfilesManager.saveConfig(profile)
            hdGraphics?.let { writeHdGraphics(configDir(key), it) }
            internet?.let { writeInternet(configDir(key), it) }
            phoneSkin?.let { writePhoneSkin(configDir(key), it) }
        }
        metaDao.insertIfMissing(GameMeta(gameKey = key))
        if (scaling != null || filter != null) metaDao.setLookTuned(key, true)
        if (vibration != null) metaDao.setVibrationTuned(key, true)
        metaDao.touch(key)
        // The stored preset stays: readSettings shows Custom while the picture no longer matches it.
        settingsWrites.value++
    }

    /**
     * Gives the game a new screen size and fits its picture settings to it again: a game that
     * follows a preset keeps following it, one that was changed by hand keeps its scaling and
     * filter (a whole-number scale is worked out again for the new size).
     */
    private fun resize(profile: ProfileModel, size: ScreenSize, meta: GameMeta?, app: AppSettings, fresh: Boolean) {
        val oldLook = profile.look()
        val stored = storedPreset(meta)?.takeIf { it != Preset.Custom }
        val followedPreset = when {
            meta?.lookTuned != true && (fresh || oldLook == lookFor(stored ?: Preset.Auto, profile)) -> app.defaultPreset
            stored != null && oldLook == lookFor(stored, profile) -> stored
            else -> null
        }
        profile.screenWidth = size.width
        profile.screenHeight = size.height
        // A landscape size needs a landscape screen; going back lets the phone's own rotation decide again.
        if (size.landscape) profile.orientation = LANDSCAPE_ORIENTATION
        else if (profile.orientation == LANDSCAPE_ORIENTATION) profile.orientation = 0
        val fit = screenFit(profile)
        val newLook = followedPreset?.let { lookFor(it, profile) } ?: Look.of(oldLook.scaling, oldLook.filter, fit)
        profile.applyLook(newLook, fit)
    }

    /** The screen sizes to pick from, with [current] kept in the list even when it is a custom one. */
    private fun screenSizes(current: ScreenSize): List<ScreenSize> {
        val (short, long) = displaySizePx()
        val sizes = FIXED_SCREEN_SIZES + listOf(
            ScreenSize(short, short * 4 / 3),
            ScreenSize(short, short * 3 / 4),
            ScreenSize(short, long),
        ) + current
        return sizes.distinct().sortedWith(compareBy({ it.width }, { it.height }))
    }

    /**
     * The game's settings as the sheet shows them. A game that follows App settings shows what
     * it will get on its next start: the default preset and the default vibration.
     */
    private fun readSettings(key: String, meta: GameMeta?, app: AppSettings): GameSettings {
        val existing = ProfilesManager.loadConfig(configDir(key))
        val profile = existing ?: newProfile(key)
        val fit = screenFit(profile)
        val look = profile.look()
        val currentSize = ScreenSize(
            profile.screenWidth.takeIf { it > 0 } ?: DEFAULT_WIDTH,
            profile.screenHeight.takeIf { it > 0 } ?: DEFAULT_HEIGHT,
        )
        val stored = storedPreset(meta)
        val followsDefault = meta?.lookTuned != true &&
            (existing == null || look == lookFor(stored ?: Preset.Auto, profile))
        val compatibility = meta?.compatibilityMode == true
        val preset = when {
            compatibility -> Preset.Custom
            followsDefault -> app.defaultPreset
            stored != null && stored != Preset.Custom && look == lookFor(stored, profile) -> stored
            else -> listOf(Preset.Sharp, Preset.Smooth, Preset.Original)
                .firstOrNull { look == lookFor(it, profile) } ?: Preset.Custom
        }
        val shown = if (followsDefault) lookFor(app.defaultPreset, profile) else look
        return GameSettings(
            preset = preset,
            scaling = shown.scaling,
            filter = shown.filter,
            xbrAvailable = profile.canRunShaders(),
            vibration = if (meta?.vibrationTuned == true) profile.vkFeedback else app.haptics,
            showFrameRate = profile.showFps,
            hdGraphics = readHdGraphics(configDir(key)),
            internet = readInternet(configDir(key)),
            phoneSkin = readPhoneSkin(configDir(key)),
            wholeScale = fit.wholeScale,
            fitScale = fit.fitScale,
            autoPicks = fit.autoPicks,
            compatibilityMode = compatibility,
            screenSize = currentSize,
            screenSizes = screenSizes(currentSize),
        )
    }

    /** The picture settings a preset stands for, for this game on this phone. */
    private fun lookFor(preset: Preset, profile: ProfileModel): Look {
        val fit = screenFit(profile)
        // xBR makes a picture bigger; when the game's screen is bigger than the phone's it is shrunk, softly.
        val smooth = if (profile.canRunShaders() && fit.fitScale >= 1f) Filter.Xbr else Filter.Smoothing
        return when (if (preset == Preset.Auto) fit.autoPicks else preset) {
            Preset.Sharp -> Look.of(Scaling.WholeNumber, Filter.None, fit)
            Preset.Smooth -> Look.of(Scaling.Fit, smooth, fit)
            else -> Look.of(Scaling.Fit, Filter.None, fit)
        }
    }

    /** How the game's screen fits this phone's screen, in the orientation the game is shaped for. */
    private fun screenFit(profile: ProfileModel): ScreenFit {
        val (short, long) = displaySizePx()
        val w = profile.screenWidth.takeIf { it > 0 } ?: DEFAULT_WIDTH
        val h = profile.screenHeight.takeIf { it > 0 } ?: DEFAULT_HEIGHT
        val (dw, dh) = if (w > h) long to short else short to long
        val fit = minOf(dw.toFloat() / w, dh.toFloat() / h)
        val whole = fit.toInt().coerceAtLeast(1)
        // "Fills most of the screen": the whole-number picture is at least 80% of the fitted one.
        val autoPicks = if (fit >= 1f && whole / fit >= AUTO_SHARP_MIN_FILL) Preset.Sharp else Preset.Smooth
        return ScreenFit(whole, fit, autoPicks)
    }

    /** The phone's full screen size in pixels as (short side, long side). */
    private fun displaySizePx(): Pair<Int, Int> {
        val (w, h) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = (host.value ?: context).getSystemService(WindowManager::class.java)
                .maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val size = Point()
            @Suppress("DEPRECATION")
            context.getSystemService(DisplayManager::class.java)
                .getDisplay(Display.DEFAULT_DISPLAY).getRealSize(size)
            size.x to size.y
        }
        return minOf(w, h) to maxOf(w, h)
    }

    /** The game's config, created the way the core's first-launch screen would if it is missing. */
    private fun loadOrCreateProfile(key: String): ProfileModel? {
        if (!appDir(key).isDirectory) return null
        return ProfilesManager.loadConfig(configDir(key)) ?: newProfile(key)
    }

    /** Same as the core's ConfigActivity.loadConfig for a new game: the default profile, if set. */
    private fun newProfile(key: String): ProfileModel {
        val dir = configDir(key).apply { mkdirs() }
        val defaultProfile = context
            .getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
            .getString(Constants.PREF_DEFAULT_PROFILE, null)
        if (defaultProfile != null) {
            FileUtils.copyFiles(File(Config.getProfilesDir(), defaultProfile), dir, null)
            ProfilesManager.loadConfig(dir)?.let { return it }
        }
        return ProfileModel(dir)
    }

    override suspend fun remove(game: Game, keepSaves: Boolean) {
        val app = latestApps.firstOrNull { it.path == game.key }
        withContext(Dispatchers.IO) {
            // Same as the core's AppUtils.deleteApp, but the save folder is optional.
            FileUtils.deleteDirectory(appDir(game.key))
            FileUtils.deleteDirectory(configDir(game.key))
            if (!keepSaves) FileUtils.deleteDirectory(File(Config.getDataDir(), game.key))
        }
        metaDao.delete(game.key)
        keypadDao.deleteAll(game.key)
        fileDao.delete(game.key)
        val activity = host.value
        if (app != null && activity != null) {
            ViewModelProvider(activity)[AppListModel::class.java].appRepository.delete(app)
        }
    }

    override suspend fun addToHomeScreen(game: Game, launchIntent: Intent): Boolean {
        val activity = host.value ?: return false
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(activity)) return false
        val icon = withContext(Dispatchers.IO) {
            game.iconPath?.let(BitmapFactory::decodeFile)?.let { shortcutIcon(it, activity.resources.displayMetrics.density) }
        }
        val shortcut = ShortcutInfoCompat.Builder(activity, "game:${game.key}")
            .setShortLabel(game.title)
            .setIcon(icon?.let(IconCompat::createWithAdaptiveBitmap) ?: IconCompat.createWithResource(activity, activity.applicationInfo.icon))
            .setIntent(launchIntent)
            .build()
        return ShortcutManagerCompat.requestPinShortcut(activity, shortcut, null)
    }

    private fun appDir(key: String) = File(Config.getAppDir(), key)

    /** Copies NineKey's filter shaders into the core's shaders folder when missing or changed. */
    private fun installShaders() {
        val dir = File(Config.getShadersDir(), SHADER_FOLDER).apply { mkdirs() }
        for (name in context.assets.list(SHADER_ASSETS).orEmpty()) {
            val bytes = context.assets.open("$SHADER_ASSETS/$name").use { it.readBytes() }
            val target = File(dir, name)
            if (!target.isFile || !target.readBytes().contentEquals(bytes)) target.writeBytes(bytes)
        }
    }

    private fun configDir(key: String) = File(Config.getConfigsDir(), key)

    private fun observeCoreApps(activity: FragmentActivity): Flow<List<AppItem>> = callbackFlow {
        val model = ViewModelProvider(activity)[AppListModel::class.java]
        val observer = Observer<List<AppItem>> { trySend(it) }
        model.appRepository.observeApps(activity, observer)
        awaitClose { /* LiveData drops the observer with the activity's lifecycle */ }
    }

    private companion object {
        /** The core's grey around the game, and NineKey's Night (design 10) that replaces it. */
        const val CORE_BACKGROUND = 0xD0D0D0
        const val NIGHT_BACKGROUND = 0x0B1611
        const val BLACK_BACKGROUND = 0x000000

        /** The core's screen size for a game with no settings. */
        const val DEFAULT_WIDTH = 240

        /** The core's graphics modes: 0 = software, 1 = OpenGL ES (its default for new games). */
        const val SOFTWARE_GRAPHICS = 0
        const val OPENGL_GRAPHICS = 1
        const val DEFAULT_HEIGHT = 320

        const val AUTO_SHARP_MIN_FILL = 0.8f

        /** The core's orientation setting that locks the game to landscape. */
        const val LANDSCAPE_ORIENTATION = 3

        /** The screen sizes of the old phones, as the core lists them (plus 176 × 208, the other common one). */
        val FIXED_SCREEN_SIZES = listOf(
            ScreenSize(128, 128), ScreenSize(128, 160), ScreenSize(132, 176), ScreenSize(176, 208),
            ScreenSize(176, 220), ScreenSize(240, 320), ScreenSize(352, 416), ScreenSize(640, 360),
            ScreenSize(800, 480),
        )
    }
}

private data class ScreenFit(val wholeScale: Int, val fitScale: Float, val autoPicks: Preset)

/**
 * The picture part of a game's settings: what presets set. [wholeScale] only counts for
 * [Scaling.WholeNumber] (0 otherwise), so two looks compare equal when they show the same.
 */
private data class Look(val scaling: Scaling, val filter: Filter, val wholeScale: Int) {
    companion object {
        /**
         * A whole-number scale needs the picture to fit at least once; a game screen bigger than
         * the phone's is fitted (shrunk) instead.
         */
        fun of(scaling: Scaling, filter: Filter, fit: ScreenFit): Look {
            val shrinks = fit.fitScale < 1f
            val actual = when {
                scaling != Scaling.WholeNumber -> scaling
                shrinks -> Scaling.Fit
                // A whole-number scale of 1 is the game's own size; the config stores both the same way.
                fit.wholeScale <= 1 -> Scaling.OriginalSize
                else -> scaling
            }
            return Look(actual, filter, if (actual == Scaling.WholeNumber) fit.wholeScale else 0)
        }
    }
}

/** The core only runs shaders in its OpenGL ES graphics mode (1). */
private fun ProfileModel.canRunShaders() = graphicsMode == 1

private fun ProfileModel.usesXbr() = shader?.fragment == XBR_FRAGMENT

private fun ProfileModel.usesScaleFx() = shader?.fragment == SCALEFX_MARKER_FRAGMENT

private fun ProfileModel.usesLcd() = shader?.fragment == LCD_FRAGMENT

private fun ProfileModel.usesCrt() = shader?.fragment == CRT_FRAGMENT

/** The filters that need shaders, which only the core's OpenGL graphics mode runs. */
private val Filter.needsShaders get() = this == Filter.Xbr || this == Filter.ScaleFx || this == Filter.Lcd || this == Filter.Crt

// The core's scale types: 0 = no scaling (times screenScaleRatio %), 1 = fit, 2 = stretch.
private fun ProfileModel.look(): Look {
    val scaling = when (screenScaleType) {
        2 -> Scaling.Stretch
        0 -> if (screenScaleRatio > 100) Scaling.WholeNumber else Scaling.OriginalSize
        else -> Scaling.Fit
    }
    val whole = if (scaling == Scaling.WholeNumber) screenScaleRatio / 100 else 0
    val filter = when {
        usesXbr() -> Filter.Xbr
        usesScaleFx() -> Filter.ScaleFx
        usesLcd() -> Filter.Lcd
        usesCrt() -> Filter.Crt
        screenFilter -> Filter.Smoothing
        else -> Filter.None
    }
    return Look(scaling, filter, whole)
}

private fun ProfileModel.applyLook(look: Look, fit: ScreenFit) {
    screenFilter = look.filter == Filter.Smoothing
    // u_setting.x tells the shaders how big each game pixel is on screen.
    val scale = when (look.scaling) {
        Scaling.WholeNumber -> look.wholeScale.toFloat()
        Scaling.OriginalSize -> 1f
        Scaling.Fit, Scaling.Stretch -> fit.fitScale
    }
    if (look.filter == Filter.Xbr) {
        shader = ShaderInfo("xBR-lv2", "Hyllian").apply {
            vertex = XBR_VERTEX
            fragment = XBR_FRAGMENT
            values = floatArrayOf(scale, 0f, 0f, 0f)
        }
    } else if (look.filter == Filter.Lcd) {
        shader = ShaderInfo("LCD", "NineKey").apply {
            vertex = LOOK_VERTEX
            fragment = LCD_FRAGMENT
            values = floatArrayOf(scale, 0f, 0f, 0f)
        }
    } else if (look.filter == Filter.Crt) {
        shader = ShaderInfo("CRT", "NineKey").apply {
            vertex = LOOK_VERTEX
            fragment = CRT_FRAGMENT
            values = floatArrayOf(scale, 0f, 0f, 0f)
        }
    } else if (look.filter == Filter.ScaleFx) {
        // NineKey's renderer runs ScaleFX's passes; the marker tells it to (see ScaleFxRenderer).
        shader = ShaderInfo("ScaleFX", "Sp00kyFox").apply {
            vertex = SCALEFX_MARKER_VERTEX
            fragment = SCALEFX_MARKER_FRAGMENT
        }
    } else if (usesXbr() || usesScaleFx() || usesLcd() || usesCrt()) {
        // Only NineKey's own shaders are removed; one the user set up in the core stays.
        shader = null
    }
    when (look.scaling) {
        Scaling.Fit -> { screenScaleType = 1; screenScaleRatio = 100 }
        Scaling.Stretch -> { screenScaleType = 2; screenScaleRatio = 100 }
        Scaling.OriginalSize -> { screenScaleType = 0; screenScaleRatio = 100 }
        Scaling.WholeNumber -> { screenScaleType = 0; screenScaleRatio = look.wholeScale * 100 }
    }
}

/**
 * Adaptive icon (108dp canvas, 72dp safe zone): the game's pixel icon scaled by a whole
 * number, no smoothing, on a light key-coloured background.
 */
private fun shortcutIcon(src: Bitmap, density: Float): Bitmap {
    val size = (108 * density).toInt()
    val safe = 56 * density
    val scale = (safe / maxOf(src.width, src.height)).toInt().coerceAtLeast(1)
    val w = src.width * scale
    val h = src.height * scale
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    Canvas(out).apply {
        drawColor(0xFF2A4A3B.toInt())
        val left = (size - w) / 2
        val top = (size - h) / 2
        drawBitmap(src, null, Rect(left, top, left + w, top + h), Paint().apply { isFilterBitmap = false })
    }
    return out
}

private fun AppItem.toGame(meta: GameMeta?) = Game(
    key = path,
    title = title,
    vendor = author.orEmpty(),
    version = version.orEmpty(),
    iconPath = imagePathExt?.takeIf { File(it).isFile },
    isFavourite = meta?.favourite ?: false,
    lastPlayedAt = meta?.lastPlayedAt,
    playTimeMs = meta?.playTimeMs ?: 0,
)
