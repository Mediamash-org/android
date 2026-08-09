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

class SourcesRepository(private val apiProvider: () -> OmssApi) {
    private val api get() = apiProvider()

    suspend fun movieSources(id: String) = api.movieSources(id)

    suspend fun episodeSources(id: String, season: Int, episode: Int) =
        api.episodeSources(id, season, episode)

    suspend fun sourcesByPath(path: String): SourcesResponse {
        val trimmed = path.trim()
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            api.sourcesByPath(trimmed)
        } else {
            val relative = trimmed.trimStart('/')
            api.sourcesByPath(relative)
        }
    }

    fun pickBestSource(sources: List<StreamSource>): StreamSource? {
        if (sources.isEmpty()) return null
        return sources.maxByOrNull { qualityRank(it.quality) }
    }
}
