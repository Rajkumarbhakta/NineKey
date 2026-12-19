package com.rkexus.ninekey.bridge

/**
 * One import: the files the user picked or shared, in order, each with where it is. Files
 * added while it runs join it. [finished] once every file is done (or the import was stopped).
 */
data class ImportRun(
    val id: Long,
    val files: List<ImportFile>,
    val finished: Boolean = false,
    /** The user stopped it; files not reached yet are [ImportState.Stopped]. */
    val stopped: Boolean = false,
) {
    val doneCount: Int get() = files.count { it.state.isDone }

    /** Games added or updated, once each, in import order. */
    val games: List<ImportedGame>
        get() = files.mapNotNull { (it.state as? ImportState.Installed)?.game }.distinctBy { it.key }

    val addedCount: Int
        get() = files.mapNotNull { it.state as? ImportState.Installed }.filter { !it.updated }.distinctBy { it.game.key }.size

    val updatedCount: Int
        get() = files.mapNotNull { it.state as? ImportState.Installed }.filter { it.updated }.distinctBy { it.game.key }.size

    val skipped: List<ImportFile> get() = files.filter { it.state is ImportState.Skipped }
}

data class ImportFile(
    val id: Int,
    /** The file's name as the user sees it, e.g. "Neon_Rally.jar". */
    val name: String,
    val sizeBytes: Long?,
    val state: ImportState,
)

data class ImportedGame(val key: String, val title: String, val iconPath: String?)

sealed interface ImportState {
    val isDone: Boolean get() = this !is Waiting && this !is Reading && this !is Converting

    data object Waiting : ImportState

    /** Reading the game's name, version and icon from its manifest. */
    data object Reading : ImportState

    /** The core turns the game into a form Android can run; takes a few seconds. */
    data object Converting : ImportState

    /** In the library; [updated] when it replaced another file of the same game. */
    data class Installed(val game: ImportedGame, val updated: Boolean) : ImportState

    /** A JAR that came with a JAD in the same import; installed as part of [jadName]. */
    data class UsedWith(val jadName: String) : ImportState

    data class Skipped(val reason: SkipReason) : ImportState

    /** Not reached: the user stopped the import. */
    data object Stopped : ImportState
}

enum class SkipReason {
    /** Not a .jar, .jad or .kjx file. */
    NotAGame,

    /** The very same file is already installed. */
    AlreadyInLibrary,

    /** A JAD that names a JAR on the internet; NineKey never downloads games. */
    NeedsDownload,

    /** A JAD whose JAR wasn't picked with it (or doesn't match it). */
    MissingJar,

    /** Damaged, or not a game the core can read. */
    Unreadable,
}
