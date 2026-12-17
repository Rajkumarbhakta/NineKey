package com.rkexus.ninekey.bridge

/**
 * Export and import of the whole library as one zip, in J2ME Loader's backup format (so a
 * J2ME Loader backup imports here, and J2ME Loader can open NineKey's). NineKey adds its own
 * data (favourites, time played, presets, keypads, app settings) in a `ninekey/` folder.
 */
sealed interface BackupTask {
    /** Writing the backup file; [progress] 0..1. */
    data class Exporting(val progress: Float) : BackupTask

    /** Copying and checking the file the user picked to import. */
    data object Reading : BackupTask

    /** The picked file is a backup; waiting for the user to confirm the import. */
    data class Ready(val info: BackupInfo) : BackupTask

    /** Restoring the backup; [progress] 0..1. */
    data class Importing(val progress: Float) : BackupTask

    data class Exported(val games: Int) : BackupTask

    /** [added] games weren't in the library; [replaced] ones were, and now are as in the backup. */
    data class Imported(val added: Int, val replaced: Int) : BackupTask

    data class Failed(val problem: BackupProblem, val export: Boolean) : BackupTask
}

val BackupTask.isRunning: Boolean
    get() = this is BackupTask.Exporting || this is BackupTask.Reading || this is BackupTask.Importing

enum class BackupSource { NineKey, J2meLoader }

data class BackupInfo(
    val source: BackupSource,
    /** Epoch millis when the backup was made, if it says. */
    val createdAt: Long?,
    /** Games in the backup. */
    val games: Int,
    /** Titles of the backup's games that are already in the library (they'll be replaced). */
    val replacing: List<String>,
)

enum class BackupProblem {
    /** Not a NineKey or J2ME Loader backup. */
    NotABackup,

    /** Made by a newer app with a format this one can't read. */
    TooNew,

    /** Broken zip, or paths that point outside the games folder. */
    Damaged,
    NoSpace,

    /** The picked file couldn't be read. */
    Unreadable,

    /** The place picked for the export couldn't be written. */
    CantWrite,
}
