package com.rkexus.ninekey

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Settings > About > "Share crash reports and usage statistics" (on by default): Firebase
 * Crashlytics and Analytics. Both SDKs keep the choice themselves from the next start, in the
 * game's process too; the preference here is what the switch shows.
 */
@Singleton
class Telemetry @Inject constructor(@ApplicationContext private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun setEnabled(on: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, on) }
        FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(on)
        FirebaseAnalytics.getInstance(context).setAnalyticsCollectionEnabled(on)
        _enabled.value = on
    }

    private companion object {
        const val PREFS = "ninekey_telemetry"
        const val KEY_ENABLED = "share_usage"
    }
}
