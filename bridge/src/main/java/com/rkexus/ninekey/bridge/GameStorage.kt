package com.rkexus.ninekey.bridge

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.Process
import android.util.Log
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.playsoftware.j2meloader.appsdb.AppRepository
import ru.playsoftware.j2meloader.config.Config
import ru.playsoftware.j2meloader.util.Constants

/** Where NineKey keeps games, saves and settings ("Games folder" in App settings). */
enum class StoragePlace { Phone, SdCard }

data class StorageInfo(
    /** Where they are now. */
    val current: StoragePlace,
    /** Free bytes on each place; no [StoragePlace.SdCard] entry when no card is in. */
    val free: Map<StoragePlace, Long>,
    /** Bytes the games folder takes. */
    val used: Long,
    /** The SD card was chosen but isn't in: NineKey uses the phone's storage until it's back. */
    val sdCardMissing: Boolean,
    /** A game is open (left in the background); moving closes it first. */
    val gameOpen: Boolean,
)

/** A move of the games folder to the other storage. */
sealed interface StorageMove {
    data class Moving(val to: StoragePlace, val progress: Float) : StorageMove
    data class Moved(val to: StoragePlace) : StorageMove
    data class Failed(val to: StoragePlace, val problem: StorageProblem) : StorageMove
}

val StorageMove.isRunning: Boolean get() = this is StorageMove.Moving

enum class StorageProblem {
    /** Not enough free space where the games should go. */
    NoSpace,

    /** The SD card was taken out, or the place can't be written. Nothing was moved. */
    CantWrite,

    /** An import or backup is running; try again when it's done. */
    Busy,
}

/**
 * Moves the core's working folder between NineKey's own folders on the phone and on an SD card
 * (no storage permission needed for either). Everything is copied first; only when the copy is
 * whole does the core switch to it (its `emulator_dir` setting, which a small core hook honours
 * on Android 10+), and then the old copy is deleted. The core's game list database isn't copied:
 * the core builds it again from the game folders, as after a backup import.
 */
internal class GameStorage(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val _move = MutableStateFlow<StorageMove?>(null)
    val move: StateFlow<StorageMove?> = _move

    /** NineKey's folder on the phone's own storage. */
    private val phoneDir: File get() = context.getExternalFilesDir(null)!!

    /** NineKey's folder on an inserted SD card, or null. */
    private val sdCardDir: File?
        get() = context.getExternalFilesDirs(null).drop(1).firstOrNull { dir ->
            dir != null &&
                Environment.isExternalStorageRemovable(dir) &&
                Environment.getExternalStorageState(dir) == Environment.MEDIA_MOUNTED
        }

    private fun dirOf(place: StoragePlace): File? = when (place) {
        StoragePlace.Phone -> phoneDir
        StoragePlace.SdCard -> sdCardDir
    }

    suspend fun info(): StorageInfo = withContext(Dispatchers.IO) {
        val current = File(Config.getEmulatorDir())
        val sd = sdCardDir
        val place = if (sd != null && current.path.startsWith(sd.path)) StoragePlace.SdCard else StoragePlace.Phone
        val chosen = corePrefs().getString(Constants.PREF_EMULATOR_DIR, null)
        StorageInfo(
            current = place,
            free = buildMap {
                put(StoragePlace.Phone, phoneDir.usableSpace)
                sd?.let { put(StoragePlace.SdCard, it.usableSpace) }
            },
            used = sizeOf(current),
            // The core falls back to the phone when the chosen card isn't there.
            sdCardMissing = sd == null && chosen != null && chosen != current.path,
            gameOpen = gameProcess() != null,
        )
    }

    /** Moves everything to [to]; [repository] is the core's game list, opened again there. */
    fun moveTo(to: StoragePlace, repository: AppRepository) {
        if (_move.value?.isRunning == true) return
        _move.value = StorageMove.Moving(to, 0f)
        scope.launch {
            _move.value = try {
                copyAndSwitch(to, repository)
                StorageMove.Moved(to)
            } catch (e: MoveException) {
                StorageMove.Failed(to, e.problem)
            } catch (e: Throwable) {
                Log.w(TAG, "Move failed", e)
                val noSpace = e is IOException && e.message?.contains("ENOSPC") == true
                StorageMove.Failed(to, if (noSpace) StorageProblem.NoSpace else StorageProblem.CantWrite)
            }
        }
    }

    fun failBusy(to: StoragePlace) {
        if (_move.value?.isRunning == true) return
        _move.value = StorageMove.Failed(to, StorageProblem.Busy)
    }

    fun clear() {
        if (_move.value?.isRunning == true) return
        _move.value = null
    }

    private suspend fun copyAndSwitch(to: StoragePlace, repository: AppRepository) {
        val source = File(Config.getEmulatorDir())
        val target = dirOf(to) ?: throw MoveException(StorageProblem.CantWrite)
        if (source.canonicalPath == target.canonicalPath) return

        // A game left open would go on writing its saves to the old place.
        gameProcess()?.let { Process.killProcess(it) }

        val entries = source.walkTopDown()
            .onEnter { it == source || it.name !in SKIPPED_DIRS || it.parentFile != source }
            .filter { it != source && !(it.parentFile == source && it.name in SKIPPED_ROOT) }
            .toList()
        val files = entries.filter { it.isFile }
        // Empty folders too (the core expects some, like fs/ for the games' own files).
        val folders = entries.filter { it.isDirectory }
        val total = files.sumOf { it.length() }.coerceAtLeast(1)
        if (target.usableSpace < total + SPARE_BYTES) throw MoveException(StorageProblem.NoSpace)

        // NineKey's own folder there: left over from an earlier move that didn't finish.
        target.listFiles()?.forEach { it.deleteRecursively() }
        var copied = 0L
        try {
            for (folder in folders) {
                File(target, folder.relativeTo(source).path).mkdirs()
            }
            val buffer = ByteArray(BUFFER)
            for (file in files) {
                val dest = File(target, file.relativeTo(source).path)
                dest.parentFile?.mkdirs()
                file.inputStream().use { input ->
                    dest.outputStream().use { output ->
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            copied += n
                            _move.value = StorageMove.Moving(to, copied.toFloat() / total)
                        }
                        output.fd.sync()
                    }
                }
                // The import date is the game's file date.
                dest.setLastModified(file.lastModified())
                if (dest.length() != file.length()) throw IOException("Copy of ${file.name} is incomplete")
            }
        } catch (e: Throwable) {
            target.listFiles()?.forEach { it.deleteRecursively() }
            throw e
        }

        // Switch: the core (and its game list) follow the setting at once, in this process and in
        // games started from now on.
        withContext(Dispatchers.Main) {
            repository.close()
            corePrefs().edit()
                .putString(Constants.PREF_EMULATOR_DIR, target.path)
                .commit()
        }
        if (File(Config.getEmulatorDir()).canonicalPath != target.canonicalPath) {
            throw MoveException(StorageProblem.CantWrite)
        }
        // Let the core finish reading the new folder before the old one goes.
        delay(SETTLE_MS)
        source.listFiles()?.forEach { it.deleteRecursively() }
    }

    /** The core's settings (its default preferences, where `emulator_dir` lives). */
    private fun corePrefs() = context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    /** The game process's id, if a game is open. */
    private fun gameProcess(): Int? {
        val am = context.getSystemService(ActivityManager::class.java) ?: return null
        return am.runningAppProcesses
            ?.firstOrNull { it.processName.endsWith(GAME_PROCESS) && it.pid != Process.myPid() }
            ?.pid
    }

    private class MoveException(val problem: StorageProblem) : Exception(problem.name)

    companion object {
        private const val TAG = "NineKeyStorage"
        private const val GAME_PROCESS = ":midlet"
        private const val BUFFER = 64 * 1024
        /** Kept free on the target beyond what the games take. */
        private const val SPARE_BYTES = 50L * 1024 * 1024
        private const val SETTLE_MS = 2_000L
        /** The core's game list database: built again from the game folders at the new place. */
        private val SKIPPED_ROOT = setOf("J2ME-apps.db", "J2ME-apps.db-journal", "J2ME-apps.db-shm", "J2ME-apps.db-wal", "log.txt")
        /** The core's scratch folder. */
        private val SKIPPED_DIRS = setOf("cache")

        private fun sizeOf(dir: File): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
