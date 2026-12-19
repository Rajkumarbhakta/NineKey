package com.rkexus.ninekey.bridge

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.rkexus.ninekey.bridge.data.GameFile
import com.rkexus.ninekey.bridge.data.GameFileDao
import com.rkexus.ninekey.bridge.data.GameMeta
import com.rkexus.ninekey.bridge.data.GameMetaDao
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.appsdb.AppRepository
import ru.playsoftware.j2meloader.config.Config
import ru.woesss.j2me.installer.AppInstaller
import ru.woesss.j2me.installer.NineKeyInstallerAccess as Core

/**
 * NineKey's import (designs 02, 03): installs files one at a time with the core's installer,
 * in the background, and reports each file's progress. Same file again → skipped; another
 * file of an installed game → installed over it (the core keeps its saves and settings).
 * Never downloads anything.
 */
internal class GameImporter(
    private val app: Application,
    private val metaDao: GameMetaDao,
    private val fileDao: GameFileDao,
    /** A scope on a background dispatcher that lives as long as the app. */
    scope: CoroutineScope,
    /** The core's installed games, to fingerprint games installed before NineKey did it. */
    private val installedApps: () -> List<AppItem>,
) {
    private val _run = MutableStateFlow<ImportRun?>(null)
    val run: StateFlow<ImportRun?> = _run.asStateFlow()

    private val uris = mutableMapOf<Int, Uri>()
    private var nextId = 0
    @Volatile private var repository: AppRepository? = null
    @Volatile private var stopRequested = false
    private val work = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (signal in work) processWaiting()
        }
    }

    /** Adds files to the running import, or starts a new one. Call on the main thread. */
    fun start(newUris: List<Uri>, repository: AppRepository) {
        if (newUris.isEmpty()) return
        this.repository = repository
        val files = newUris.map { uri ->
            val id = nextId++
            synchronized(uris) { uris[id] = uri }
            val (name, size) = describe(uri)
            ImportFile(id, name, size, ImportState.Waiting)
        }
        _run.update { current ->
            if (current != null && !current.finished) {
                current.copy(files = current.files + files)
            } else {
                stopRequested = false
                ImportRun(id = System.currentTimeMillis(), files = files)
            }
        }
        work.trySend(Unit)
    }

    /** Stops after the file being installed now; the rest are left out. */
    fun stop() {
        if (_run.value?.finished == false) stopRequested = true
    }

    /** Forgets a finished import (its result was seen). */
    fun clear() {
        _run.update { if (it?.finished == true) null else it }
    }

    private suspend fun processWaiting() {
        val repository = repository ?: return
        val known = knownFiles()
        while (true) {
            if (stopRequested) {
                _run.update { r ->
                    r?.copy(
                        files = r.files.map { if (it.state == ImportState.Waiting) it.copy(state = ImportState.Stopped) else it },
                        finished = true,
                        stopped = true,
                    )
                }
                return
            }
            // JADs first, so a JAR picked with its JAD is installed through it, not on its own.
            val next = _run.value?.files?.filter { it.state == ImportState.Waiting }
                ?.minByOrNull { if (it.extension == "jar") 1 else 0 }
            if (next == null) {
                _run.update { r -> if (r != null && r.files.none { it.state == ImportState.Waiting }) r.copy(finished = true) else r }
                if (_run.value?.finished != false) return else continue
            }
            importOne(next, repository, known)
        }
    }

    private suspend fun importOne(file: ImportFile, repository: AppRepository, known: MutableMap<String, String>) {
        val uri = synchronized(uris) { uris.getValue(file.id) }
        // Some apps share a link without a file name; then the first bytes tell.
        if (file.extension !in GAME_EXTENSIONS) {
            when (looksLikeGame(uri)) {
                null -> return set(file.id, ImportState.Skipped(SkipReason.Unreadable))
                false -> return set(file.id, ImportState.Skipped(SkipReason.NotAGame))
                true -> Unit
            }
        }
        set(file.id, ImportState.Reading)
        val installer = Core.create(uri, app, repository)
        try {
            var status = Core.loadInfo(installer)
            if (status == Core.STATUS_NEED_JAD || status == Core.STATUS_UNMATCHED) {
                val jar = findJar(file, installer) ?: return set(file.id, ImportState.Skipped(SkipReason.MissingJar))
                status = Core.useJar(installer, synchronized(uris) { uris.getValue(jar.id) })
                if (status == Core.STATUS_UNMATCHED) return set(file.id, ImportState.Skipped(SkipReason.MissingJar))
                if (jar.state == ImportState.Waiting) set(jar.id, ImportState.UsedWith(file.name))
            }
            if (status == Core.STATUS_UNMATCHED || status == Core.STATUS_NEED_JAD) {
                return set(file.id, ImportState.Skipped(SkipReason.Unreadable))
            }
            // A JAD naming a JAR on the internet: the core would download it. NineKey doesn't,
            // but uses the matching JAR when it was picked with the JAD.
            if (installer.jar == null && file.extension == "jad") {
                val jar = findJar(file, installer) ?: return set(file.id, ImportState.Skipped(SkipReason.NeedsDownload))
                status = Core.useJar(installer, synchronized(uris) { uris.getValue(jar.id) })
                if (status == Core.STATUS_UNMATCHED) return set(file.id, ImportState.Skipped(SkipReason.MissingJar))
                if (jar.state == ImportState.Waiting) set(jar.id, ImportState.UsedWith(file.name))
            }
            val jarPath = installer.jar ?: return set(file.id, ImportState.Skipped(SkipReason.NeedsDownload))
            val sha = sha256(File(jarPath))
            // The same JAR again is skipped, unless it comes with its JAD: then the game is
            // installed again to take the JAD's values (some games need them to start).
            if (sha in known && file.extension != "jad") return set(file.id, ImportState.Skipped(SkipReason.AlreadyInLibrary))
            val updating = installer.existsApp != null
            set(file.id, ImportState.Converting)
            if (Core.install(installer) != Core.STATUS_SUCCESS) return set(file.id, ImportState.Skipped(SkipReason.Unreadable))
            val item = installer.existsApp
            known.values.removeAll { it == item.path }
            known[sha] = item.path
            fileDao.save(GameFile(item.path, sha))
            metaDao.insertIfMissing(GameMeta(gameKey = item.path))
            val game = ImportedGame(item.path, item.title, item.imagePathExt?.takeIf { File(it).isFile })
            set(file.id, ImportState.Installed(game, updated = updating))
        } catch (e: Throwable) {
            Log.w(TAG, "Couldn't import ${file.name}", e)
            set(file.id, ImportState.Skipped(SkipReason.Unreadable))
        } finally {
            runCatching { Core.cleanUp(installer) }
        }
    }

    /** The JAR for a JAD among this import's files: the name the JAD gives, or the JAD's own name. */
    private fun findJar(jad: ImportFile, installer: AppInstaller): ImportFile? {
        val candidates = buildSet {
            Core.descriptor(installer)?.jarUrl?.let { add(it.substringAfterLast('/').substringAfterLast('\\').lowercase()) }
            add(jad.name.substringBeforeLast('.').lowercase() + ".jar")
        }
        val jars = _run.value?.files.orEmpty().filter { it.extension == "jar" && it.name.lowercase() in candidates }
        return jars.firstOrNull { it.state == ImportState.Waiting } ?: jars.firstOrNull()
    }

    /** Fingerprint → game key for installed games; fingerprints older games on the way. */
    private suspend fun knownFiles(): MutableMap<String, String> {
        val rows = fileDao.all()
        val installed = installedApps().map { it.path }.toSet()
        val known = rows.filter { installed.isEmpty() || it.gameKey in installed }
            .associate { it.sha256 to it.gameKey }.toMutableMap()
        val withPrint = rows.map { it.gameKey }.toSet()
        for (key in installed - withPrint) {
            // The core keeps an exact copy of the JAR a game was installed from.
            val jar = File(Config.getAppDir(), key + Config.MIDLET_RES_FILE)
            if (!jar.isFile) continue
            val sha = runCatching { sha256(jar) }.getOrNull() ?: continue
            fileDao.save(GameFile(key, sha))
            known[sha] = key
        }
        return known
    }

    /** A JAR (zip), KJX, or JAD (text naming MIDlet- attributes); null if it can't be read. */
    private fun looksLikeGame(uri: Uri): Boolean? = runCatching {
        app.contentResolver.openInputStream(uri)?.use { input ->
            val head = ByteArray(1024)
            val n = input.read(head)
            when {
                n >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() -> true
                n >= 3 && String(head, 0, 3, Charsets.ISO_8859_1) == "KJX" -> true
                n > 0 -> String(head, 0, n, Charsets.ISO_8859_1).contains("MIDlet-")
                else -> false
            }
        }
    }.onFailure { Log.w(TAG, "Couldn't read $uri", it) }.getOrNull()

    private fun set(id: Int, state: ImportState) {
        _run.update { r -> r?.copy(files = r.files.map { if (it.id == id) it.copy(state = state) else it }) }
    }

    private fun describe(uri: Uri): Pair<String, Long?> {
        if (uri.scheme == "file") {
            val f = File(uri.path.orEmpty())
            return f.name to f.length().takeIf { f.isFile }
        }
        return runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val name = c.getString(0) ?: uri.lastPathSegment.orEmpty()
                val size = if (c.isNull(1)) null else c.getLong(1)
                name to size
            }
        }.onFailure { Log.w(TAG, "No name for $uri", it) }.getOrNull()
            ?: (uri.lastPathSegment.orEmpty().substringAfterLast('/') to null)
    }

    private val ImportFile.extension get() = name.substringAfterLast('.', "").lowercase()

    companion object {
        private const val TAG = "NineKeyImport"
        val GAME_EXTENSIONS = setOf("jar", "jad", "kjx")

        private fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
