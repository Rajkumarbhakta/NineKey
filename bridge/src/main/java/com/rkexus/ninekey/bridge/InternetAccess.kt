package com.rkexus.ninekey.bridge

import java.io.File

/**
 * Whether a game may use the internet. Off unless this file is in the game's settings folder:
 * the game's process checks it at every connection, so the switch works while the game runs.
 * A file (not the core's config) for the same reason as [hdGraphicsFile].
 */
internal fun internetFile(configDir: File) = File(configDir, "ninekey-internet")

internal fun readInternet(configDir: File): Boolean = internetFile(configDir).isFile

internal fun writeInternet(configDir: File, allowed: Boolean) {
    val file = internetFile(configDir)
    if (allowed) {
        configDir.mkdirs()
        file.writeText("")
    } else {
        file.delete()
    }
}

/** Connection kinds that reach the internet (or a local network). Others (files, resources, Bluetooth) are not affected. */
private val NETWORK_SCHEMES = setOf("http", "https", "socket", "serversocket", "ssl", "tls", "datagram", "ftp", "rtsp")

internal fun isNetworkConnection(name: String): Boolean {
    val scheme = name.substringBefore(':', "").lowercase()
    return scheme in NETWORK_SCHEMES
}
