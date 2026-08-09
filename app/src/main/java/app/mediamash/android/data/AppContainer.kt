package app.mediamash.android.data

import android.content.Context
import app.mediamash.android.session.ContinueWatchingStore
import app.mediamash.android.session.SessionRepository
import app.mediamash.android.session.SessionState
import app.mediamash.android.session.WatchProgress
import app.mediamash.android.session.normalizeBaseUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionRepository = SessionRepository(appContext)
    val continueWatchingStore = ContinueWatchingStore(appContext)

    val sessionState: StateFlow<SessionState> = sessionRepository.sessionFlow
        .stateIn(scope, SharingStarted.Eagerly, SessionState())

    val continueWatching: StateFlow<List<WatchProgress>> =
        continueWatchingStore.itemsFlow
            .stateIn(scope, SharingStarted.Eagerly, emptyList())

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: OmssApi? = null

    /** Applied immediately so probes don't race DataStore / StateFlow updates. */
    @Volatile
    private var activeBaseUrl: String? = null

    private fun currentBaseUrl(): String =
        activeBaseUrl ?: sessionState.value.apiBaseUrl

    private fun api(): OmssApi {
        val base = currentBaseUrl()
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == base) return existing
        synchronized(this) {
            if (cachedApi != null && cachedBaseUrl == base) return cachedApi!!
            cachedBaseUrl = base
            cachedApi = ApiFactory.create(base)
            return cachedApi!!
        }
    }

    val catalogRepository = CatalogRepository { api() }
    val sourcesRepository = SourcesRepository(
        apiProvider = { api() },
        apiBaseUrlProvider = { currentBaseUrl() },
    )

    /**
     * Normalize, persist, and immediately switch the live API client to [raw].
     * Returns the normalized origin URL.
     */
    suspend fun applyApiBaseUrl(raw: String): String {
        val normalized = normalizeBaseUrl(raw)
        activeBaseUrl = normalized
        invalidateApi()
        sessionRepository.setApiBaseUrl(normalized)
        withTimeoutOrNull(3_000) {
            sessionState.first { normalizeBaseUrl(it.apiBaseUrl) == normalized }
        }
        // Keep activeBaseUrl pinned to what we just applied.
        activeBaseUrl = normalized
        invalidateApi()
        return normalized
    }

    fun invalidateApi() {
        synchronized(this) {
            cachedApi = null
            cachedBaseUrl = null
        }
    }

    /** Blocking read for Leanback fragments that are not coroutine-first. */
    fun currentSession(): SessionState = runBlocking { sessionRepository.sessionFlow.first() }
}
