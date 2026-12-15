package com.rkexus.ninekey.bridge

import android.net.Uri
import android.provider.DocumentsContract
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.applist.AppListModel
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.util.FileUtils
import ru.woesss.j2me.installer.BatchInstallerDialog
import ru.woesss.j2me.installer.InstallerDialog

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

    override val games: Flow<List<Game>> = coreApps
        .onEach { apps -> apps.forEach { metaDao.insertIfMissing(GameMeta(gameKey = it.path)) } }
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

private fun AppItem.toGame(meta: GameMeta?) = Game(
    key = path,
    title = title,
    vendor = author.orEmpty(),
    version = version.orEmpty(),
    iconPath = imagePathExt?.takeIf { File(it).isFile },
    isFavourite = meta?.favourite ?: false,
    lastPlayedAt = meta?.lastPlayedAt,
)
