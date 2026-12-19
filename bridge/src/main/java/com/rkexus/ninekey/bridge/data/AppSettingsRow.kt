package com.rkexus.ninekey.bridge.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import com.rkexus.ninekey.bridge.AppSettings
import com.rkexus.ninekey.bridge.AppTheme
import com.rkexus.ninekey.bridge.KeypadTextSize
import com.rkexus.ninekey.bridge.LibraryView
import com.rkexus.ninekey.bridge.Preset
import kotlinx.coroutines.flow.Flow

/** The one row of app-wide settings; missing until the user changes something. */
@Entity(tableName = "app_settings")
internal data class AppSettingsRow(
    @PrimaryKey val id: Int = ID,
    val theme: String,
    val dynamicColor: Boolean,
    val defaultPreset: String,
    val haptics: Boolean,
    @ColumnInfo(defaultValue = "Grid") val libraryView: String = LibraryView.Grid.name,
    @ColumnInfo(defaultValue = "0") val highContrastKeypad: Boolean = false,
    @ColumnInfo(defaultValue = "Default") val keypadTextSize: String = KeypadTextSize.Default.name,
) {
    fun toModel(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = AppTheme.entries.firstOrNull { it.name == theme } ?: defaults.theme,
            dynamicColor = dynamicColor,
            defaultPreset = Preset.entries.firstOrNull { it.name == defaultPreset && it != Preset.Custom }
                ?: defaults.defaultPreset,
            haptics = haptics,
            libraryView = LibraryView.entries.firstOrNull { it.name == libraryView } ?: defaults.libraryView,
            highContrastKeypad = highContrastKeypad,
            keypadTextSize = KeypadTextSize.entries.firstOrNull { it.name == keypadTextSize } ?: defaults.keypadTextSize,
        )
    }

    companion object {
        const val ID = 0

        fun of(settings: AppSettings) = AppSettingsRow(
            theme = settings.theme.name,
            dynamicColor = settings.dynamicColor,
            defaultPreset = settings.defaultPreset.name,
            haptics = settings.haptics,
            libraryView = settings.libraryView.name,
            highContrastKeypad = settings.highContrastKeypad,
            keypadTextSize = settings.keypadTextSize.name,
        )
    }
}

@Dao
internal interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 0")
    fun observe(): Flow<AppSettingsRow?>

    /** Blocking read, for code already off the main thread. */
    @Query("SELECT * FROM app_settings WHERE id = 0")
    fun getNow(): AppSettingsRow?

    @Upsert
    suspend fun save(row: AppSettingsRow)
}
