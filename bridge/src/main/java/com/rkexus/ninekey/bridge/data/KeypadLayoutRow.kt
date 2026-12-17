package com.rkexus.ninekey.bridge.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Query
import androidx.room.Upsert
import com.rkexus.ninekey.bridge.KeyPlacement
import com.rkexus.ninekey.bridge.KeypadKey
import com.rkexus.ninekey.bridge.KeypadLayout
import com.rkexus.ninekey.bridge.KeysShown
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * A saved keypad layout. [scope] is a game key for a game's own layout, or [SHARED_SCOPE] for
 * the layout all other games use.
 */
@Entity(tableName = "keypad_layout", primaryKeys = ["scope", "orientation"])
internal data class KeypadLayoutRow(
    val scope: String,
    /** A [com.rkexus.ninekey.bridge.KeypadOrientation] name. */
    val orientation: String,
    val json: String,
) {
    companion object {
        const val SHARED_SCOPE = ""
    }
}

@Dao
internal interface KeypadLayoutDao {
    @Query("SELECT * FROM keypad_layout WHERE scope IN (:scope, '') AND orientation = :orientation")
    fun observe(scope: String, orientation: String): Flow<List<KeypadLayoutRow>>

    @Query("SELECT * FROM keypad_layout")
    suspend fun all(): List<KeypadLayoutRow>

    @Upsert
    suspend fun save(row: KeypadLayoutRow)

    @Query("DELETE FROM keypad_layout WHERE scope = :scope AND orientation = :orientation")
    suspend fun delete(scope: String, orientation: String)

    @Query("DELETE FROM keypad_layout WHERE scope = :scope")
    suspend fun deleteAll(scope: String)
}

internal object KeypadJson {
    private const val VERSION = 1

    fun encode(layout: KeypadLayout): String = JSONObject()
        .put("v", VERSION)
        .put("shown", layout.shown.name)
        .put(
            "keys",
            JSONArray().apply {
                layout.keys.forEach { k ->
                    put(
                        JSONObject()
                            .put("k", k.key.name)
                            .put("x", k.x.toDouble()).put("r", k.fromRight)
                            .put("y", k.y.toDouble()).put("b", k.fromBottom)
                            .put("s", k.scale.toDouble()).put("o", k.opacity.toDouble())
                            .put("h", k.hidden),
                    )
                }
            },
        )
        .toString()

    /**
     * Reads a saved layout. Keys missing from it (none yet, but new pieces may come) take their
     * place from [fallback]; unknown keys are skipped. Null if the text can't be read.
     */
    fun decode(json: String, fallback: KeypadLayout): KeypadLayout? = runCatching {
        val root = JSONObject(json)
        val array = root.getJSONArray("keys")
        val saved = (0 until array.length()).mapNotNull { i ->
            val o = array.getJSONObject(i)
            val key = KeypadKey.entries.firstOrNull { it.name == o.getString("k") } ?: return@mapNotNull null
            KeyPlacement(
                key = key,
                x = o.getDouble("x").toFloat(),
                fromRight = o.getBoolean("r"),
                y = o.getDouble("y").toFloat(),
                fromBottom = o.getBoolean("b"),
                scale = o.optDouble("s", 1.0).toFloat()
                    .coerceIn(KeyPlacement.MIN_SCALE, KeyPlacement.MAX_SCALE),
                opacity = o.optDouble("o", 1.0).toFloat().coerceIn(KeyPlacement.MIN_OPACITY, 1f),
                hidden = o.optBoolean("h", false),
            )
        }.associateBy { it.key }
        val shown = KeysShown.entries.firstOrNull { it.name == root.optString("shown") } ?: fallback.shown
        KeypadLayout(fallback.keys.map { saved[it.key] ?: it }, shown)
    }.getOrNull()
}
