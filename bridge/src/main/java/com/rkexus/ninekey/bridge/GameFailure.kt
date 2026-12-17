package com.rkexus.ninekey.bridge

import android.content.Intent

/** What most likely went wrong, in words a player can act on. */
enum class GameProblem {
    /** The game uses a 3D library (M3G, Mascot Capsule…) that isn't supported. */
    Needs3D,

    /** The game uses a phone feature or a phone maker's extra that isn't supported. */
    NeedsPhoneFeature,
    OutOfMemory,

    /** The file has no game NineKey can start. */
    NotAGame,

    /** The game's files couldn't be read or are incomplete. */
    DamagedFile,
    Unknown,
}

/**
 * A game that couldn't start or stopped while playing. The game process sends it to the app,
 * which shows design 18 ("Game couldn't start").
 */
data class GameFailure(
    val key: String,
    val title: String,
    /** False: the game failed before its first screen. True: it stopped while playing. */
    val started: Boolean,
    val problem: GameProblem,
    /** One line for the screen, e.g. "NoClassDefFoundError: javax.microedition.m3g.World". */
    val summary: String,
    /** Everything for "Copy error details": app, game, phone and the full error. */
    val details: String,
) {
    companion object {
        /** The action of the intent that brings the app forward with a [GameFailure]. */
        const val ACTION = "com.rkexus.ninekey.action.GAME_FAILED"
        private const val EXTRA_KEY = "com.rkexus.ninekey.extra.FAILED_KEY"
        private const val EXTRA_TITLE = "com.rkexus.ninekey.extra.FAILED_TITLE"
        private const val EXTRA_STARTED = "com.rkexus.ninekey.extra.FAILED_STARTED"
        private const val EXTRA_PROBLEM = "com.rkexus.ninekey.extra.FAILED_PROBLEM"
        private const val EXTRA_SUMMARY = "com.rkexus.ninekey.extra.FAILED_SUMMARY"
        private const val EXTRA_DETAILS = "com.rkexus.ninekey.extra.FAILED_DETAILS"

        /** The failure an app intent carries, or null if it isn't one. */
        fun from(intent: Intent): GameFailure? {
            if (intent.action != ACTION) return null
            return GameFailure(
                key = intent.getStringExtra(EXTRA_KEY) ?: return null,
                title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                started = intent.getBooleanExtra(EXTRA_STARTED, false),
                problem = intent.getStringExtra(EXTRA_PROBLEM)
                    ?.let { name -> GameProblem.entries.firstOrNull { it.name == name } } ?: GameProblem.Unknown,
                summary = intent.getStringExtra(EXTRA_SUMMARY).orEmpty(),
                details = intent.getStringExtra(EXTRA_DETAILS).orEmpty(),
            )
        }

        internal fun GameFailure.putInto(intent: Intent): Intent = intent
            .setAction(ACTION)
            .putExtra(EXTRA_KEY, key)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_STARTED, started)
            .putExtra(EXTRA_PROBLEM, problem.name)
            .putExtra(EXTRA_SUMMARY, summary)
            .putExtra(EXTRA_DETAILS, details)
    }
}
