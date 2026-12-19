package com.rkexus.ninekey

import dagger.hilt.android.HiltAndroidApp
import ru.playsoftware.j2meloader.EmulatorApplication

/**
 * Extends the core's Application (the core reads EmulatorApplication.getInstance())
 * and adds Hilt. Also runs in the :midlet game process.
 */
@HiltAndroidApp
class NineKeyApplication : EmulatorApplication()
