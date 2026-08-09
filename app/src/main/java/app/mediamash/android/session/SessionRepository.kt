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

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "mediamash_session")

@Serializable
data class UserProfile(
    val id: String,
    val name: String,
    val color: String,
    val createdAt: String,
)

@Serializable
data class AppPreferences(
    val autoplayNext: Boolean = true,
    val preferredSubtitle: String = "auto",
)

@Serializable
data class SessionState(
    val onboarded: Boolean = false,
    val apiBaseUrl: String = DEFAULT_BASE_URL,
    val users: List<UserProfile> = emptyList(),
    val activeUserId: String? = null,
    val preferences: AppPreferences = AppPreferences(),
)

const val DEFAULT_BASE_URL = "http://10.0.2.2:3000"

private val KEY_JSON = stringPreferencesKey("session_json")

class SessionRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    val sessionFlow: Flow<SessionState> = context.sessionDataStore.data.map { prefs ->
        val raw = prefs[KEY_JSON]
        if (raw.isNullOrBlank()) SessionState()
        else runCatching { json.decodeFromString<SessionState>(raw) }.getOrElse { SessionState() }
    }

    suspend fun update(transform: (SessionState) -> SessionState) {
        context.sessionDataStore.edit { prefs ->
            val current = prefs[KEY_JSON]?.let {
                runCatching { json.decodeFromString<SessionState>(it) }.getOrNull()
            } ?: SessionState()
            prefs[KEY_JSON] = json.encodeToString(transform(current))
        }
    }

    suspend fun setApiBaseUrl(url: String) = update {
        it.copy(apiBaseUrl = url.trim().trimEnd('/'), onboarded = true)
    }

    suspend fun addProfile(name: String) = update { state ->
        val colors = listOf("#e50914", "#46d369", "#3d8bfd", "#f5c518", "#a855f7", "#f97316")
        val profile = UserProfile(
            id = "u_${System.currentTimeMillis().toString(36)}",
            name = name.trim().ifBlank { "Profile" },
            color = colors[state.users.size % colors.size],
            createdAt = System.currentTimeMillis().toString(),
        )
        state.copy(
            users = state.users + profile,
            activeUserId = profile.id,
            onboarded = true,
        )
    }

    suspend fun selectProfile(id: String?) = update { it.copy(activeUserId = id) }

    suspend fun setPreferences(preferences: AppPreferences) = update { it.copy(preferences = preferences) }
}
