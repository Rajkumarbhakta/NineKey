package com.rkexus.ninekey.bridge

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.rkexus.ninekey.bridge.data.AppSettingsDao
import com.rkexus.ninekey.bridge.data.AppSettingsRow
import com.rkexus.ninekey.bridge.data.GameFileDao
import com.rkexus.ninekey.bridge.data.GameMeta
import com.rkexus.ninekey.bridge.data.GameMetaDao
import com.rkexus.ninekey.bridge.data.KeypadJson
import com.rkexus.ninekey.bridge.data.KeypadLayoutDao
import com.rkexus.ninekey.bridge.data.KeypadLayoutRow
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.playsoftware.j2meloader.applist.AppItem
import ru.playsoftware.j2meloader.appsdb.AppRepository
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.util.FileUtils
import ru.woesss.j2me.jar.Descriptor

/**
 * Backup export and import (see [BackupTask]). The zip is J2ME Loader's format: the core's
 * working folder (games, saves, settings) plus `backup.json`. NineKey adds `ninekey/data.json`.
 *
 * Import is "backup wins": each game in the backup replaces the same game here (its files,
 * settings, and saves if the backup has them); other games stay. Files are unpacked into a
 * staging folder first, so a damaged backup leaves the library as it was.
 */
internal class GameBackup(
    private val context: Context,
    private val metaDao: GameMetaDao,
    private val keypadDao: KeypadLayoutDao,
    private val fileDao: GameFileDao,
    private val appSettingsDao: AppSettingsDao,
    private val scope: CoroutineScope,
    private val installedApps: () -> List<AppItem>,
) {
    private val _task = MutableStateFlow<BackupTask?>(null)
    val task: StateFlow<BackupTask?> = _task

    /** The opened backup, copied into the cache, waiting for the user to confirm. */
    private var pending: File? = null
    private var pendingSource: BackupSource? = null

    private val busy get() = _task.value?.isRunning == true

    fun export(target: Uri) {
        if (busy) return
        _task.value = BackupTask.Exporting(0f)
        scope.launch {
            _task.value = try {
                BackupTask.Exported(writeBackup(target))
            } catch (e: Throwable) {
                Log.w(TAG, "Export failed", e)
                // Don't leave half a file where the user asked for the backup.
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, target) }
                BackupTask.Failed(problemOf(e, BackupProblem.CantWrite), export = true)
            }
        }
    }

    fun open(source: Uri) {
        if (busy) return
        dropPending()
        _task.value = BackupTask.Reading
        scope.launch {
            _task.value = try {
                BackupTask.Ready(readBackup(source))
            } catch (e: Throwable) {
                Log.w(TAG, "Couldn't open backup", e)
                dropPending()
                BackupTask.Failed(problemOf(e, BackupProblem.Unreadable), export = false)
            }
        }
    }

    /** Imports the backup [open] read. [repository] is the core's game list. */
    fun import(repository: AppRepository) {
        val file = pending ?: return
        val source = pendingSource ?: return
        if (busy) return
        _task.value = BackupTask.Importing(0f)
        scope.launch {
            _task.value = try {
                restore(file, source, repository)
            } catch (e: Throwable) {
                Log.w(TAG, "Import failed", e)
                BackupTask.Failed(problemOf(e, BackupProblem.Damaged), export = false)
            } finally {
                dropPending()
            }
        }
    }

    /** Forgets a finished task, or a backup the user chose not to import. */
    fun clear() {
        if (busy) return
        dropPending()
        _task.value = null
    }

    private fun dropPending() {
        pending?.delete()
        pending = null
        pendingSource = null
    }

    // ---- Export ----

    private suspend fun writeBackup(target: Uri): Int {
        val root = File(Config.getEmulatorDir())
        if (!root.isDirectory) throw BackupException(BackupProblem.CantWrite)
        val files = mutableListOf<Pair<File, String>>()
        collect(root, "", files)
        files.sortBy { it.second }
        val total = files.sumOf { it.first.length() }.coerceAtLeast(1)
        val data = nineKeyData()

        val out = context.contentResolver.openOutputStream(target, "wt")
            ?: throw BackupException(BackupProblem.CantWrite)
        ZipOutputStream(out.buffered(BUFFER)).use { zip ->
            zip.putNextEntry(ZipEntry(MANIFEST))
            zip.write(manifest().toByteArray())
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(NINEKEY_DATA))
            zip.write(data.toByteArray())
            zip.closeEntry()
            var written = 0L
            val reporter = Progress { _task.value = BackupTask.Exporting(it) }
            for ((file, path) in files) {
                zip.putNextEntry(ZipEntry(path).apply { time = file.lastModified() })
                file.inputStream().use { input -> copy(input, zip) { written += it; reporter.report(written.toFloat() / total) } }
                zip.closeEntry()
            }
        }
        return files.count { (_, path) -> gameKeyOfDex(path) != null }
    }

    /** J2ME Loader's manifest; it checks only format and version. */
    private fun manifest(): String = JSONObject()
        .put("format", FORMAT)
        .put("version", FORMAT_VERSION)
        .put("created", System.currentTimeMillis())
        .put("app_version", "$NINEKEY_APP ${appVersion()}")
        .toString()

    private fun appVersion(): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

    private fun collect(root: File, relative: String, out: MutableList<Pair<File, String>>) {
        val dir = if (relative.isEmpty()) root else File(root, relative)
        for (file in dir.listFiles().orEmpty()) {
            val path = if (relative.isEmpty()) file.name else "$relative/${file.name}"
            if (isSkipped(path)) continue
            if (file.isDirectory) collect(root, path, out) else if (file.isFile) out += file to path
        }
    }

    private suspend fun nineKeyData(): String {
        val app = AppSettingsRow.of(appSettingsDao.getNow()?.toModel() ?: AppSettings())
        return JSONObject()
            .put("v", DATA_VERSION)
            .put(
                "app",
                JSONObject()
                    .put("theme", app.theme)
                    .put("dynamicColor", app.dynamicColor)
                    .put("defaultPreset", app.defaultPreset)
                    .put("haptics", app.haptics)
                    .put("libraryView", app.libraryView)
                    .put("highContrastKeypad", app.highContrastKeypad)
                    .put("keypadTextSize", app.keypadTextSize),
            )
            .put(
                "games",
                JSONArray().apply {
                    metaDao.all().forEach { m ->
                        put(
                            JSONObject()
                                .put("key", m.gameKey)
                                .put("favourite", m.favourite)
                                .put("lastPlayedAt", m.lastPlayedAt ?: JSONObject.NULL)
                                .put("playTimeMs", m.playTimeMs)
                                .put("preset", m.preset ?: JSONObject.NULL)
                                .put("lookTuned", m.lookTuned)
                                .put("vibrationTuned", m.vibrationTuned)
                                .put("compatibilityMode", m.compatibilityMode),
                        )
                    }
                },
            )
            .put(
                "keypads",
                JSONArray().apply {
                    keypadDao.all().forEach { k ->
                        put(JSONObject().put("scope", k.scope).put("orientation", k.orientation).put("json", k.json))
                    }
                },
            )
            .toString()
    }

    // ---- Import ----

    private fun readBackup(source: Uri): BackupInfo {
        val file = File(context.cacheDir, PENDING_FILE)
        file.delete()
        val input = try {
            context.contentResolver.openInputStream(source)
        } catch (e: Exception) {
            throw BackupException(BackupProblem.Unreadable, e)
        } ?: throw BackupException(BackupProblem.Unreadable)
        input.use { i -> file.outputStream().use { o -> copy(i, o) {} } }
        pending = file

        val zip = try {
            ZipFile(file)
        } catch (e: ZipException) {
            throw BackupException(BackupProblem.NotABackup, e)
        }
        zip.use {
            val manifest = zip.getEntry(MANIFEST)?.let { e -> zip.getInputStream(e).use { s -> s.readBytes().decodeToString() } }
                ?: throw BackupException(BackupProblem.NotABackup)
            val json = try {
                JSONObject(manifest)
            } catch (e: JSONException) {
                throw BackupException(BackupProblem.NotABackup, e)
            }
            if (json.optString("format") != FORMAT) throw BackupException(BackupProblem.NotABackup)
            if (json.optInt("version") !in 1..FORMAT_VERSION) throw BackupException(BackupProblem.TooNew)
            val source = if (json.optString("app_version").startsWith(NINEKEY_APP)) BackupSource.NineKey else BackupSource.J2meLoader

            val keys = mutableSetOf<String>()
            var unpacked = 0L
            for (entry in zip.entries()) {
                val name = normalize(entry.name)
                if (entry.isDirectory || name == MANIFEST || isSkipped(name) || name.startsWith(NINEKEY_DIR)) continue
                if (!isSafe(name)) throw BackupException(BackupProblem.Damaged)
                gameKeyOfDex(name)?.let(keys::add)
                unpacked += entry.size.coerceAtLeast(0)
            }
            // Room for the unpacked files next to the current ones (staging, then moved in).
            val root = File(Config.getEmulatorDir())
            if (root.usableSpace in 0 until unpacked + SPACE_MARGIN) throw BackupException(BackupProblem.NoSpace)

            val installed = installedApps().associateBy { it.path }
            val replacing = keys.filter { it in installed || File(Config.getAppDir(), it).isDirectory }
                .map { installed[it]?.title ?: it }
                .sorted()
            pendingSource = source
            return BackupInfo(
                source = source,
                createdAt = json.optLong("created").takeIf { it > 0 },
                games = keys.size,
                replacing = replacing,
            )
        }
    }

    private suspend fun restore(file: File, source: BackupSource, repository: AppRepository): BackupTask {
        val root = File(Config.getEmulatorDir())
        if (!FileUtils.initWorkDir(root)) throw BackupException(BackupProblem.CantWrite)
        val stage = File(root, STAGING)
        stage.deleteRecursively()
        if (!stage.mkdirs()) throw BackupException(BackupProblem.CantWrite)
        val stagePrefix = stage.canonicalPath + File.separator
        var nineKeyJson: String? = null

        try {
            ZipFile(file).use { zip ->
                val total = zip.entries().asSequence().sumOf { it.size.coerceAtLeast(0) }.coerceAtLeast(1)
                var done = 0L
                // Unpacking is most of the work; moving into place and the database are the rest.
                val reporter = Progress { _task.value = BackupTask.Importing(it * UNPACK_SHARE) }
                for (entry in zip.entries()) {
                    val name = normalize(entry.name)
                    if (entry.isDirectory || name == MANIFEST || isSkipped(name)) continue
                    if (name.startsWith(NINEKEY_DIR)) {
                        // Only NineKey's own backups: a J2ME Loader folder may carry an old copy.
                        if (name == NINEKEY_DATA && source == BackupSource.NineKey) {
                            nineKeyJson = zip.getInputStream(entry).use { it.readBytes().decodeToString() }
                        }
                        continue
                    }
                    if (!isSafe(name)) throw BackupException(BackupProblem.Damaged)
                    val target = File(stage, name)
                    if (!target.canonicalPath.startsWith(stagePrefix)) throw BackupException(BackupProblem.Damaged)
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input ->
                        target.outputStream().use { output -> copy(input, output) { done += it; reporter.report(done.toFloat() / total) } }
                    }
                    if (entry.time > 0) target.setLastModified(entry.time)
                }
            }

            val keys = File(stage, GAMES_DIR).listFiles().orEmpty()
                .filter { File(it, DEX_FILE).isFile }
                .map { it.name }
                .toSet()
            val before = installedApps()
            val replaced = keys.count { File(Config.getAppDir(), it).isDirectory }
            moveIntoPlace(stage, root)
            _task.value = BackupTask.Importing(0.95f)

            nineKeyJson?.let { runCatching { applyNineKeyData(it, keys) }.onFailure { e -> Log.w(TAG, "NineKey data skipped", e) } }
            for (key in keys) {
                // The fingerprint is worked out again from the restored files on the next import.
                fileDao.delete(key)
                metaDao.insertIfMissing(GameMeta(gameKey = key))
            }
            refreshCoreList(repository, keys, before)
            return BackupTask.Imported(added = keys.size - replaced, replaced = replaced)
        } finally {
            stage.deleteRecursively()
        }
    }

    /**
     * Each game's folder in `converted`, `configs` and `data` replaces the one here as a whole;
     * everything else (shared files, templates, shaders) is merged file by file.
     */
    private fun moveIntoPlace(stage: File, root: File) {
        for (top in stage.listFiles().orEmpty()) {
            val target = File(root, top.name)
            if (top.isDirectory && top.name in PER_GAME_DIRS) {
                if (target.isFile) target.delete()
                target.mkdirs()
                for (child in top.listFiles().orEmpty()) {
                    val dest = File(target, child.name)
                    dest.deleteRecursively()
                    move(child, dest)
                }
            } else {
                merge(top, target)
            }
        }
    }

    private fun merge(src: File, dest: File) {
        if (src.isDirectory) {
            if (dest.isFile) dest.delete()
            dest.mkdirs()
            for (child in src.listFiles().orEmpty()) merge(child, File(dest, child.name))
        } else {
            dest.deleteRecursively()
            move(src, dest)
        }
    }

    private fun move(src: File, dest: File) {
        if (src.renameTo(dest)) return
        if (!src.copyRecursively(dest, overwrite = true)) throw IOException("Couldn't move $src")
        src.deleteRecursively()
    }

    /** Backup wins: the restored games' NineKey data, shared keypads and app settings. */
    private suspend fun applyNineKeyData(json: String, keys: Set<String>) {
        val root = JSONObject(json)
        if (root.optInt("v", 1) > DATA_VERSION) return
        root.optJSONObject("app")?.let { o ->
            val defaults = AppSettingsRow.of(AppSettings())
            val row = AppSettingsRow(
                theme = o.optString("theme", defaults.theme),
                dynamicColor = o.optBoolean("dynamicColor", defaults.dynamicColor),
                defaultPreset = o.optString("defaultPreset", defaults.defaultPreset),
                haptics = o.optBoolean("haptics", defaults.haptics),
                libraryView = o.optString("libraryView", defaults.libraryView),
                highContrastKeypad = o.optBoolean("highContrastKeypad", defaults.highContrastKeypad),
                keypadTextSize = o.optString("keypadTextSize", defaults.keypadTextSize),
            )
            // Through the model, so unknown names fall back to the defaults.
            appSettingsDao.save(AppSettingsRow.of(row.toModel()))
        }
        root.optJSONArray("games")?.let { games ->
            for (i in 0 until games.length()) {
                val o = games.optJSONObject(i) ?: continue
                val key = o.optString("key")
                if (key !in keys) continue
                metaDao.save(
                    GameMeta(
                        gameKey = key,
                        favourite = o.optBoolean("favourite"),
                        lastPlayedAt = o.optLong("lastPlayedAt").takeIf { !o.isNull("lastPlayedAt") && it > 0 },
                        playTimeMs = o.optLong("playTimeMs").coerceAtLeast(0),
                        preset = o.optString("preset").takeIf { !o.isNull("preset") && it.isNotEmpty() },
                        lookTuned = o.optBoolean("lookTuned"),
                        vibrationTuned = o.optBoolean("vibrationTuned"),
                        compatibilityMode = o.optBoolean("compatibilityMode"),
                    ),
                )
            }
        }
        val keypads = root.optJSONArray("keypads") ?: return
        // The backup's layouts replace these games' own ones and the shared one.
        keys.forEach { keypadDao.deleteAll(it) }
        keypadDao.deleteAll(KeypadLayoutRow.SHARED_SCOPE)
        for (i in 0 until keypads.length()) {
            val o = keypads.optJSONObject(i) ?: continue
            val scope = o.optString("scope")
            if (scope != KeypadLayoutRow.SHARED_SCOPE && scope !in keys) continue
            val orientation = KeypadOrientation.entries.firstOrNull { it.name == o.optString("orientation") } ?: continue
            val layout = o.optString("json")
            if (KeypadJson.decode(layout, KeypadLayout.default(orientation)) == null) continue
            keypadDao.save(KeypadLayoutRow(scope, orientation.name, layout))
        }
    }

    /**
     * The core's game list: restored games are added, or their row updated (a different
     * version may have a new title or icon). The core's own restore restarts the app instead.
     */
    private fun refreshCoreList(repository: AppRepository, keys: Set<String>, before: List<AppItem>) {
        for (key in keys) {
            val item = runCatching { appItem(File(Config.getAppDir(), key)) }.getOrNull() ?: continue
            val existing = before.firstOrNull { it.path == key }
                ?: runCatching { repository.get(item.title, item.author) }.getOrNull()?.takeIf { it.path == key }
            if (existing != null) item.id = existing.id
            repository.insert(item) // replaces the row with the same id
        }
    }

    /** Same as the core's AppUtils.getApp (private there). */
    private fun appItem(dir: File): AppItem {
        val params = Descriptor(File(dir, Config.MIDLET_MANIFEST_FILE), false)
        val item = AppItem(dir.name, params.name, params.vendor, params.version)
        if (File(dir, Config.MIDLET_ICON_FILE).exists()) {
            item.setImagePathExt(Config.MIDLET_ICON_FILE)
        } else {
            val iconPath = Config.MIDLET_RES_DIR + '/' + params.icon
            if (File(dir, iconPath).exists()) item.setImagePathExt(iconPath)
        }
        return item
    }

    // ---- Shared ----

    /** Reports progress only when it moved by a percent or more. */
    private class Progress(private val sink: (Float) -> Unit) {
        private var last = -1
        fun report(fraction: Float) {
            val percent = (fraction.coerceIn(0f, 1f) * 100).toInt()
            if (percent != last) {
                last = percent
                sink(percent / 100f)
            }
        }
    }

    private fun copy(input: InputStream, output: OutputStream, onBytes: (Int) -> Unit) {
        val buffer = ByteArray(BUFFER)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            onBytes(read)
        }
    }

    private class BackupException(val problem: BackupProblem, cause: Throwable? = null) : IOException(problem.name, cause)

    private fun problemOf(e: Throwable, fallback: BackupProblem): BackupProblem = when {
        e is BackupException -> e.problem
        e is ZipException -> BackupProblem.Damaged
        e is IOException && e.message?.contains("ENOSPC") == true -> BackupProblem.NoSpace
        else -> fallback
    }

    companion object {
        private const val TAG = "NineKeyBackup"

        /** J2ME Loader's BackupManager format, version 1. */
        const val FORMAT = "j2me-loader-backup"
        const val FORMAT_VERSION = 1
        const val MANIFEST = "backup.json"

        /** Marks NineKey's backups in the manifest's app_version ("NineKey 1.0"). */
        const val NINEKEY_APP = "NineKey"
        const val NINEKEY_DIR = "ninekey/"
        const val NINEKEY_DATA = "ninekey/data.json"
        const val DATA_VERSION = 1

        private const val GAMES_DIR = "converted"
        private val DEX_FILE = Config.MIDLET_DEX_FILE.trimStart('/')
        private val PER_GAME_DIRS = setOf(GAMES_DIR, "configs", "data")
        private const val STAGING = ".ninekey-restore"
        private const val PENDING_FILE = "backup-import.zip"
        private const val BUFFER = 64 * 1024
        private const val SPACE_MARGIN = 16L * 1024 * 1024
        private const val UNPACK_SHARE = 0.9f

        /** As the core's BackupManager: its database (rebuilt from the folders) and temp files. */
        private val SKIPPED_ROOT = setOf("J2ME-apps.db", "J2ME-apps.db-journal", "J2ME-apps.db-shm", "J2ME-apps.db-wal", ".nomedia")
        private const val CORE_TEMP = "converted/.tmp"

        fun isSkipped(path: String): Boolean =
            path == CORE_TEMP || path.startsWith("$CORE_TEMP/") ||
                path == STAGING || path.startsWith("$STAGING/") ||
                ('/' !in path && path in SKIPPED_ROOT)

        fun normalize(name: String): String {
            var path = name.replace('\\', '/')
            while (path.startsWith("./")) path = path.substring(2)
            return path
        }

        fun isSafe(path: String): Boolean =
            path.isNotEmpty() && !path.startsWith("/") && path.split('/').none { it.isEmpty() || it == "." || it == ".." }

        /** The game key when [path] is a game's `converted/<key>/converted.dex`. */
        fun gameKeyOfDex(path: String): String? {
            val parts = path.split('/')
            return if (parts.size == 3 && parts[0] == GAMES_DIR && parts[2] == DEX_FILE && !parts[1].startsWith(".")) parts[1] else null
        }
    }
}
