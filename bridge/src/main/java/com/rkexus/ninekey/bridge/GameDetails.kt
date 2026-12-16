package com.rkexus.ninekey.bridge

/** Facts about one installed game, read from the core's files. Fields are null when unknown. */
data class GameDetails(
    /** Size of the installed game on this phone, in bytes. */
    val sizeBytes: Long,
    /** When the game was imported (epoch millis), or null. */
    val importedAt: Long?,
    /** e.g. "MIDP 2.0", from the game's manifest. */
    val profile: String?,
    /** e.g. 240×320, from the game's settings once it has been started. */
    val screenWidth: Int?,
    val screenHeight: Int?,
)
