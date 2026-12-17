package com.rkexus.ninekey.bridge

import android.content.Context
import android.util.Log
import com.google.firebase.storage.FileDownloadTask
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** How heavy a downloadable AI model is for the phone's GPU; shown next to it. */
enum class AiModelSpeed {
    /** About as quick as the built-in AI HD. */
    Fast,

    /** A game's first start takes minutes on a mid-range phone. */
    Heavy,

    /** Made for the fastest phones; slow elsewhere. */
    HighEnd,
}

/**
 * A downloadable AI HD model, as the catalog in NineKey's Cloud Storage lists it
 * (models/catalog.json). The model is a LiteRT file that upscales 4× from 32×32 tiles, like
 * the built-in one.
 */
data class AiModel(
    val id: String,
    val name: String,
    val description: String,
    /** File name under models/ in the bucket. */
    val file: String,
    val bytes: Long,
    /** Checked after the download; a file that doesn't match is thrown away. */
    val sha256: String,
    val speed: AiModelSpeed,
    /** Who made it and its licence, shown with the model. */
    val credit: String,
)

/** A model's state on this phone. */
sealed interface AiModelState {
    /** Not on the phone. */
    data object Missing : AiModelState

    data class Downloading(val percent: Int) : AiModelState

    /** On the phone. */
    data object Ready : AiModelState

    /** The last download didn't finish; it can be tried again. */
    data object Failed : AiModelState
}

data class AiModelItem(val model: AiModel, val state: AiModelState)

/** Where a downloaded model lives. The game process checks it when a game set to the model starts. */
internal fun aiModelFile(context: Context, id: String) = File(context.noBackupFilesDir, "$MODELS_DIR/$id.tflite")

/** Pictures a downloaded model made (AiUpscaler's folder for it), deleted with the model. */
internal fun aiModelCacheDir(id: String) = "ai-hd/m-$id"

private const val MODELS_DIR = "ai-models"

/**
 * The models NineKey knows without network: what the catalog listed when the app was made.
 * The catalog in the bucket replaces this list, so new models need no app update.
 */
private val BUILT_IN_CATALOG = listOf(
    AiModel(
        id = "pixelperfect-v4",
        name = "AI HD Quality",
        description = "Sharper, more detailed art than AI HD",
        file = "ai_hd_quality_v1.tflite",
        bytes = 67_443_120,
        sha256 = "b09d0a19bc36234fba14143dad11263b7071e1df04c6b355cba97e7b1c28332a",
        speed = AiModelSpeed.Heavy,
        credit = "PixelPerfect V4 by mutin-choler · WTFPL",
    ),
)

/**
 * Lists, downloads and deletes the optional AI models from NineKey's Cloud Storage for Firebase
 * bucket. A download goes to a temporary file that is renamed only when it is complete and its
 * checksum matches, so a half-downloaded or wrong model is never loaded. Each downloaded model
 * keeps a copy of its catalog entry, so it stays listed (and deletable) if the catalog drops it.
 */
internal class AiModelDownloads(private val context: Context, private val scope: CoroutineScope) {

    private val dir = File(context.noBackupFilesDir, MODELS_DIR).apply { mkdirs() }
    private val catalogFile = File(dir, "catalog.json")
    private val tasks = ConcurrentHashMap<String, FileDownloadTask>()

    private val catalog = MutableStateFlow(loadCatalog())
    private val transient = MutableStateFlow<Map<String, AiModelState>>(emptyMap())
    private val _items = MutableStateFlow(items())
    val items: StateFlow<List<AiModelItem>> = _items.asStateFlow()

    /** Fetches the catalog from the bucket; the list on screen updates when it arrives. */
    fun refresh() {
        FirebaseStorage.getInstance().reference.child("models/catalog.json").getBytes(CATALOG_MAX_BYTES)
            .addOnSuccessListener { bytes ->
                val parsed = runCatching { parse(String(bytes)) }.getOrNull()
                if (parsed.isNullOrEmpty()) {
                    Log.w(TAG, "Model catalog is empty or unreadable")
                } else {
                    runCatching { catalogFile.writeBytes(bytes) }
                    catalog.value = parsed
                    publish()
                }
            }
            .addOnFailureListener { Log.w(TAG, "Couldn't fetch the model catalog: ${it.message}") }
    }

    fun download(id: String) {
        val model = known(id) ?: return
        val file = aiModelFile(context, id)
        if (tasks.containsKey(id) || file.isFile) return
        dir.mkdirs()
        val partial = File(file.path + ".part").apply { delete() }
        set(id, AiModelState.Downloading(0))
        val task = FirebaseStorage.getInstance().reference.child("models/${model.file}").getFile(partial)
        tasks[id] = task
        task
            .addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                if (total > 0) set(id, AiModelState.Downloading((snapshot.bytesTransferred * 100 / total).toInt()))
            }
            .addOnSuccessListener {
                tasks.remove(id)
                scope.launch(Dispatchers.IO) {
                    val ok = partial.length() == model.bytes && sha256(partial) == model.sha256 && partial.renameTo(file)
                    if (ok) {
                        runCatching { File(dir, "$id.json").writeText(toJson(model).toString()) }
                    } else {
                        Log.w(TAG, "${model.name} download doesn't match the catalog (${partial.length()} bytes)")
                        partial.delete()
                    }
                    set(id, if (ok) AiModelState.Ready else AiModelState.Failed)
                }
            }
            .addOnFailureListener { e ->
                tasks.remove(id)
                partial.delete()
                val cancelled = (e as? StorageException)?.errorCode == StorageException.ERROR_CANCELED
                if (!cancelled) Log.w(TAG, "${model.name} download failed", e)
                set(id, if (cancelled) AiModelState.Missing else AiModelState.Failed)
            }
    }

    fun cancel(id: String) {
        tasks[id]?.cancel()
    }

    /** Deletes the model and the pictures it made; games set to it use AI HD again. */
    fun delete(id: String) {
        cancel(id)
        scope.launch(Dispatchers.IO) {
            aiModelFile(context, id).delete()
            File(aiModelFile(context, id).path + ".part").delete()
            File(dir, "$id.json").delete()
            File(context.cacheDir, aiModelCacheDir(id)).deleteRecursively()
            set(id, AiModelState.Missing)
        }
    }

    private fun set(id: String, state: AiModelState) {
        transient.value = transient.value + (id to state)
        publish()
    }

    private fun publish() {
        _items.value = items()
    }

    private fun known(id: String): AiModel? = items().firstOrNull { it.model.id == id }?.model

    /** The catalog plus any downloaded model it no longer lists, with each one's state. */
    private fun items(): List<AiModelItem> {
        val listed = catalog.value
        val orphans = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "catalog.json" }.orEmpty()
            .mapNotNull { f -> runCatching { fromJson(JSONObject(f.readText())) }.getOrNull() }
            .filter { o -> listed.none { it.id == o.id } && aiModelFile(context, o.id).isFile }
        return (listed + orphans).map { model ->
            val state = when {
                aiModelFile(context, model.id).isFile -> AiModelState.Ready
                else -> transient.value[model.id]?.takeIf { it !is AiModelState.Ready } ?: AiModelState.Missing
            }
            AiModelItem(model, state)
        }
    }

    private fun loadCatalog(): List<AiModel> =
        runCatching { parse(catalogFile.readText()) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: BUILT_IN_CATALOG

    private companion object {
        const val TAG = "NineKeyAiModels"
        const val CATALOG_MAX_BYTES = 256L * 1024

        fun parse(text: String): List<AiModel> {
            val array: JSONArray = JSONObject(text).getJSONArray("models")
            return (0 until array.length()).mapNotNull { runCatching { fromJson(array.getJSONObject(it)) }.getOrNull() }
        }

        fun fromJson(o: JSONObject) = AiModel(
            id = o.getString("id").also { require(it.matches(Regex("[a-z0-9][a-z0-9-]{0,40}"))) },
            name = o.getString("name"),
            description = o.optString("description"),
            file = o.getString("file").also { require(!it.contains('/')) },
            bytes = o.getLong("bytes"),
            sha256 = o.getString("sha256").lowercase(),
            speed = when (o.optString("speed")) {
                "fast" -> AiModelSpeed.Fast
                "high-end" -> AiModelSpeed.HighEnd
                else -> AiModelSpeed.Heavy
            },
            credit = o.optString("credit"),
        )

        fun toJson(m: AiModel) = JSONObject()
            .put("id", m.id).put("name", m.name).put("description", m.description).put("file", m.file)
            .put("bytes", m.bytes).put("sha256", m.sha256).put("credit", m.credit)
            .put("speed", when (m.speed) { AiModelSpeed.Fast -> "fast"; AiModelSpeed.Heavy -> "heavy"; AiModelSpeed.HighEnd -> "high-end" })

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(1 shl 16)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
