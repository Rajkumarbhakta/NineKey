package com.rkexus.ninekey.bridge

import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import java.io.File
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.applist.AppListModel
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.util.FileUtils
import ru.woesss.j2me.installer.InstallerDialog

/**
 * [NineKeyBridge] backed by the unchanged J2ME Loader core.
 *
 * It reuses the core's [AppListModel] (scoped to [activity]) so the core's installer
 * dialog and our game list share the same repository.
 */
class CoreBridge(private val activity: FragmentActivity) : NineKeyBridge {

    private val appListModel: AppListModel =
        ViewModelProvider(activity)[AppListModel::class.java]

    override val games: Flow<List<Game>> = callbackFlow {
        val observer = Observer<List<AppItem>> { items -> trySend(items.map { it.toGame() }) }
        appListModel.appRepository.observeApps(activity, observer)
        awaitClose { /* removed with the activity's lifecycle */ }
    }

    override fun start() {
        val dir = File(Config.getEmulatorDir())
        if (FileUtils.initWorkDir(dir)) {
            appListModel.onWorkDirReady()
        }
    }

    override fun importGame(uri: Uri) {
        InstallerDialog.newInstance(uri).show(activity.supportFragmentManager, "installer")
    }

    override fun launch(game: Game) {
        Config.startApp(activity, game.title, game.corePath, false)
    }
}

private fun AppItem.toGame() = Game(
    id = id,
    title = title,
    vendor = author.orEmpty(),
    version = version.orEmpty(),
    iconPath = imagePathExt?.takeIf { File(it).isFile },
    corePath = pathExt,
)
