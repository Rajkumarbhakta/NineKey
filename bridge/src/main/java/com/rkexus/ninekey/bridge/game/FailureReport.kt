package com.rkexus.ninekey.bridge.game

import android.content.Context
import android.os.Build
import com.rkexus.ninekey.bridge.GameFailure
import com.rkexus.ninekey.bridge.GameProblem
import java.io.IOException
import java.util.zip.ZipException

/** Turns what the core or the game threw into a [GameFailure] the app can explain. */
internal object FailureReport {

    fun fromError(context: Context, key: String, title: String, started: Boolean, error: Throwable): GameFailure {
        val chain = generateSequence(error) { it.cause }.take(MAX_CAUSES).toList()
        val main = chain.firstOrNull { !it.isWrapper() } ?: chain.last()
        return GameFailure(
            key = key,
            title = title,
            started = started,
            problem = problemOf(chain, main),
            summary = summaryOf(main),
            details = details(context, key, title, started, error.stackTraceToString()),
        )
    }

    /** A load error from the core's dialog: only its text is known. */
    fun fromMessage(context: Context, key: String, title: String, message: String): GameFailure {
        val problem = when {
            "No MIDlets found" in message -> GameProblem.NotAGame
            "ClassNotFoundException" in message -> GameProblem.DamagedFile
            "OutOfMemoryError" in message -> GameProblem.OutOfMemory
            listOf("ZipException", "IOException", "FileNotFoundException").any { it in message } -> GameProblem.DamagedFile
            else -> GameProblem.Unknown
        }
        return GameFailure(
            key = key,
            title = title,
            started = false,
            problem = problem,
            // "java.lang.Exception: No MIDlets found" → "Exception: No MIDlets found", like errors.
            summary = message.lineSequence().first().replaceFirst(PACKAGE_PREFIX, "").take(MAX_SUMMARY),
            details = details(context, key, title, started = false, message),
        )
    }

    private fun problemOf(chain: List<Throwable>, main: Throwable): GameProblem {
        if (chain.any { it is OutOfMemoryError }) return GameProblem.OutOfMemory
        return when (main) {
            // The game's own start class is missing: the file is incomplete.
            is ClassNotFoundException -> GameProblem.DamagedFile
            is VerifyError, is ClassFormatError, is ZipException, is IOException -> GameProblem.DamagedFile
            is LinkageError -> {
                val missing = missingName(main).lowercase()
                if (THREE_D.any { it in missing }) GameProblem.Needs3D else GameProblem.NeedsPhoneFeature
            }
            else -> GameProblem.Unknown
        }
    }

    /** "NoClassDefFoundError: javax.microedition.m3g.World" rather than ART's longer wording. */
    private fun summaryOf(error: Throwable): String {
        val name = error.javaClass.simpleName
        val text = if (error is LinkageError || error is ClassNotFoundException) missingName(error) else error.message
        return (if (text.isNullOrBlank()) name else "$name: $text").take(MAX_SUMMARY)
    }

    /** The class or member a linkage error names, in Java dots ("Failed resolution of: Lx/y/Z;" → "x.y.Z"). */
    private fun missingName(error: Throwable): String {
        val message = error.message.orEmpty()
        RESOLUTION.find(message)?.let { return it.groupValues[1].replace('/', '.') }
        QUOTED_CLASS.find(message)?.let { return it.groupValues[1] }
        return message.lineSequence().first()
    }

    /** MidletThread wraps the game's error in a plain RuntimeException ("Failed startApp", …). */
    private fun Throwable.isWrapper() = javaClass == RuntimeException::class.java && cause != null

    private fun details(context: Context, key: String, title: String, started: Boolean, error: String): String {
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
        return buildString {
            appendLine("NineKey $version")
            appendLine("Game: $title ($key)")
            appendLine(if (started) "Stopped while playing" else "Couldn't start")
            appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            append(error.take(MAX_DETAILS))
        }
    }

    private val RESOLUTION = Regex("""Failed resolution of: L([\w/$]+);""")
    private val PACKAGE_PREFIX = Regex("""^(?:[a-z_][\w$]*\.)+(?=[A-Z])""")
    private val QUOTED_CLASS = Regex("""class "([\w.$]+)"""")

    /** Package fragments of the phone 3D libraries (JSR 184 M3G, Mascot Capsule, Nokia/Sony 3D). */
    private val THREE_D = listOf("m3g", "mascotcapsule", "micro3d", "m3d", "opengl", "khronos", "jsr184")

    private const val MAX_CAUSES = 10
    private const val MAX_SUMMARY = 200

    /** Keeps the intent and the saved navigation state well under Android's size limits. */
    private const val MAX_DETAILS = 12_000
}
