package app.mediamash.android.data

import app.mediamash.android.player.qualityRank

class CatalogRepository(private val apiProvider: () -> OmssApi) {
    private val api get() = apiProvider()

    suspend fun home() = api.home()
    suspend fun movies(category: String? = null, page: Int = 1, genre: String? = null) =
        api.movies(category, page, genre)

    suspend fun series(category: String? = null, page: Int = 1, genre: String? = null) =
        api.series(category, page, genre)

    suspend fun search(q: String, page: Int = 1) = api.search(q, page)
    suspend fun genres() = api.genres()
    suspend fun movie(id: String) = api.movie(id)
    suspend fun seriesDetails(id: String) = api.seriesDetails(id)
    suspend fun seasons(id: String) = api.seasons(id)
    suspend fun seasonEpisodes(id: String, season: Int) = api.seasonEpisodes(id, season)
}

class SourcesRepository(
    private val apiProvider: () -> OmssApi,
    private val apiBaseUrlProvider: () -> String,
) {
    private val api get() = apiProvider()
    private val base get() = apiBaseUrlProvider()

    suspend fun movieSources(id: String) =
        UrlRewriter.rewriteSources(api.movieSources(id), base)

    suspend fun episodeSources(id: String, season: Int, episode: Int) =
        UrlRewriter.rewriteSources(api.episodeSources(id, season, episode), base)

    suspend fun sourcesByPath(path: String): SourcesResponse {
        val trimmed = path.trim()
        val rewrittenPath = UrlRewriter.rewrite(trimmed, base) ?: trimmed
        val response = if (rewrittenPath.startsWith("http://") || rewrittenPath.startsWith("https://")) {
            // Absolute URL — Retrofit @Url needs full URL; if it still points at our API
            // base, prefer relative path so the OkHttp client base applies.
            val baseTrim = base.trimEnd('/')
            if (rewrittenPath.startsWith(baseTrim)) {
                api.sourcesByPath(rewrittenPath.removePrefix(baseTrim).trimStart('/').ifBlank { rewrittenPath })
            } else {
                api.sourcesByPath(rewrittenPath)
            }
        } else {
            api.sourcesByPath(rewrittenPath.trimStart('/'))
        }
        return UrlRewriter.rewriteSources(response, base)
    }

    fun pickBestSource(sources: List<StreamSource>): StreamSource? {
        if (sources.isEmpty()) return null
        return sources.maxByOrNull { qualityRank(it.quality) }
    }
}
