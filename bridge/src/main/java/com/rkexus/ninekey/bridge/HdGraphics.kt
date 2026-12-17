package com.rkexus.ninekey.bridge

import java.io.File

/**
 * HD graphics is on for a game while this file is in its settings folder. A file (not the
 * core's config) because the game's process reads it the moment it starts, before the core
 * loads anything, and the core's config has no place for it.
 */
internal fun hdGraphicsFile(configDir: File) = File(configDir, "ninekey-hd")
