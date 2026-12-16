package com.rkexus.ninekey.bridge

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.rkexus.ninekey.bridge.data.GameMeta
import com.rkexus.ninekey.bridge.data.GameMetaDao
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.applist.AppListModel
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.config.ProfilesManager
import ru.playsoftware.j2meloader.util.FileUtils
import ru.woesss.j2me.installer.BatchInstallerDialog
import ru.woesss.j2me.installer.InstallerDialog
import ru.woesss.j2me.jar.Descriptor

/**
 * [NineKeyBridge] backed by the unchanged J2ME Loader core plus NineKey's own database.
 *
 * The core's game list lives in an activity-scoped [AppListModel] (its installer dialog
 * looks it up from the activity), so the bridge follows whichever activity is attached.
 */
@Singleton
internal class CoreBridge @Inject constructor(
    private val metaDao: GameMetaDao,
) : NineKeyBridge {

    private val host = MutableStateFlow<FragmentActivity?>(null)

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
            override fun onDestroy(owner: LifecycleOwner) {
                if (host.value === activity) host.value = null
            }
        })
    }

    override fun importGames(uris: List<Uri>) {
        val activity = host.value ?: return
        when (uris.size) {
            0 -> Unit
            1 -> InstallerDialog.newInstance(uris[0]).show(activity.supportFragmentManager, "installer")
            else -> BatchInstallerDialog.newInstance(uris).show(activity.supportFragmentManager, "installer")
        }
    }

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
                if (name.substringAfterLast('.', "").lowercase() in GAME_EXTENSIONS) {
                    uris += DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0))
                }
            }
        }
        importGames(uris)
        return uris.size
    }

    override suspend fun setFavourite(game: Game, favourite: Boolean) {
        metaDao.insertIfMissing(GameMeta(gameKey = game.key))
        metaDao.updateFavourite(game.key, favourite)
    }

    override suspend fun launch(game: Game) {
        val activity = host.value ?: return
        metaDao.insertIfMissing(GameMeta(gameKey = game.key))
        metaDao.updateLastPlayed(game.key, System.currentTimeMillis())
        Config.startApp(activity, game.title, Config.getAppDir() + game.key, false)
    }

    override suspend fun launch(key: String): Boolean {
        // The key can come from a shortcut intent: only plain folder names inside the games folder.
        if (host.value == null || key.isBlank() || '/' in key || key.startsWith(".")) return false
        // The list may not have loaded yet when a shortcut opens the app: fall back to the manifest.
        val title = latestApps.firstOrNull { it.path == key }?.title
            ?: withContext(Dispatchers.IO) { appDir(key).takeIf { it.isDirectory }?.let(::readTitle) }
            ?: return false
        launch(Game(key = key, title = title, vendor = "", version = "", iconPath = null))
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
        val profile = ProfilesManager.loadConfig(File(Config.getConfigsDir(), key))
        GameDetails(
            sizeBytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() },
            importedAt = File(dir, Config.MIDLET_DEX_FILE).takeIf { it.exists() }?.lastModified(),
            profile = attrs["MicroEdition-Profile"]?.trim()?.replace('-', ' ')?.takeIf { it.isNotEmpty() },
            screenWidth = profile?.screenWidth?.takeIf { it > 0 },
            screenHeight = profile?.screenHeight?.takeIf { it > 0 },
        )
    }

    override suspend fun remove(game: Game, keepSaves: Boolean) {
        val app = latestApps.firstOrNull { it.path == game.key }
        withContext(Dispatchers.IO) {
            // Same as the core's AppUtils.deleteApp, but the save folder is optional.
            FileUtils.deleteDirectory(appDir(game.key))
            FileUtils.deleteDirectory(File(Config.getConfigsDir(), game.key))
            if (!keepSaves) FileUtils.deleteDirectory(File(Config.getDataDir(), game.key))
        }
        metaDao.delete(game.key)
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

    private fun observeCoreApps(activity: FragmentActivity): Flow<List<AppItem>> = callbackFlow {
        val model = ViewModelProvider(activity)[AppListModel::class.java]
        val observer = Observer<List<AppItem>> { trySend(it) }
        model.appRepository.observeApps(activity, observer)
        awaitClose { /* LiveData drops the observer with the activity's lifecycle */ }
    }

    private companion object {
        val GAME_EXTENSIONS = setOf("jar", "jad", "kjx")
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
)
