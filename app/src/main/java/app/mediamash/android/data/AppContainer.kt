package app.mediamash.android.data

import android.content.Context
import app.mediamash.android.session.SessionRepository
import app.mediamash.android.session.SessionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionRepository = SessionRepository(appContext)

    val sessionState: StateFlow<SessionState> = sessionRepository.sessionFlow
        .stateIn(scope, SharingStarted.Eagerly, SessionState())

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: OmssApi? = null

    private fun api(): OmssApi {
        val base = sessionState.value.apiBaseUrl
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
        apiBaseUrlProvider = { sessionState.value.apiBaseUrl },
    )

    fun invalidateApi() {
        synchronized(this) {
            cachedApi = null
            cachedBaseUrl = null
        }
    }

    /** Blocking read for Leanback fragments that are not coroutine-first. */
    fun currentSession(): SessionState = runBlocking { sessionRepository.sessionFlow.first() }
}
