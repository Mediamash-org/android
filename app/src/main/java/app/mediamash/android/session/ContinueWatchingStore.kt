package app.mediamash.android.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.watchDataStore: DataStore<Preferences> by preferencesDataStore(name = "mediamash_continue_watching")

@Serializable
data class WatchProgress(
    val id: String,
    val type: String,
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val season: Int? = null,
    val episode: Int? = null,
    val updatedAt: Long = 0L,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val isFinished: Boolean
        get() = durationMs > 0L && positionMs >= (durationMs * 0.92).toLong()
}

private val KEY_ITEMS = stringPreferencesKey("items_json")

class ContinueWatchingStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    val itemsFlow: Flow<List<WatchProgress>> = context.watchDataStore.data.map { prefs ->
        val raw = prefs[KEY_ITEMS]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<WatchProgress>>(raw) }
            .getOrElse { emptyList() }
            .filterNot { it.isFinished || it.positionMs < 15_000L }
            .sortedByDescending { it.updatedAt }
            .take(MAX_ITEMS)
    }

    suspend fun upsert(progress: WatchProgress) {
        if (progress.positionMs < 15_000L) return
        context.watchDataStore.edit { prefs ->
            val current = prefs[KEY_ITEMS]?.let {
                runCatching { json.decodeFromString<List<WatchProgress>>(it) }.getOrNull()
            }.orEmpty()
            val key = progressKey(progress)
            val next = buildList {
                add(progress.copy(updatedAt = System.currentTimeMillis()))
                current.filterNot { progressKey(it) == key }.forEach { add(it) }
            }.filterNot { it.isFinished }
                .take(MAX_ITEMS)
            prefs[KEY_ITEMS] = json.encodeToString(next)
        }
    }

    suspend fun remove(id: String, type: String, season: Int? = null, episode: Int? = null) {
        context.watchDataStore.edit { prefs ->
            val current = prefs[KEY_ITEMS]?.let {
                runCatching { json.decodeFromString<List<WatchProgress>>(it) }.getOrNull()
            }.orEmpty()
            val key = progressKey(id, type, season, episode)
            prefs[KEY_ITEMS] = json.encodeToString(current.filterNot { progressKey(it) == key })
        }
    }

    companion object {
        private const val MAX_ITEMS = 24

        fun progressKey(item: WatchProgress): String =
            progressKey(item.id, item.type, item.season, item.episode)

        fun progressKey(id: String, type: String, season: Int?, episode: Int?): String =
            if (type == "series" || type == "episode") "$type:$id:s${season ?: 0}:e${episode ?: 0}"
            else "movie:$id"
    }
}
