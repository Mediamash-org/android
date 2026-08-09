package app.mediamash.android.data

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface OmssApi {
    @GET("api/home")
    suspend fun home(): HomeResponse

    @GET("api/trending")
    suspend fun trending(
        @Query("type") type: String = "all",
        @Query("page") page: Int = 1,
    ): PaginatedMedia

    @GET("api/movies")
    suspend fun movies(
        @Query("category") category: String? = null,
        @Query("page") page: Int = 1,
        @Query("genre") genre: String? = null,
    ): PaginatedMedia

    @GET("api/series")
    suspend fun series(
        @Query("category") category: String? = null,
        @Query("page") page: Int = 1,
        @Query("genre") genre: String? = null,
    ): PaginatedMedia

    @GET("api/genres")
    suspend fun genres(): GenresResponse

    @GET("api/search")
    suspend fun search(
        @Query("q") q: String,
        @Query("page") page: Int = 1,
    ): SearchResponse

    @GET("api/movie/{id}")
    suspend fun movie(@Path("id") id: String): MovieDetails

    @GET("api/series/{id}")
    suspend fun seriesDetails(@Path("id") id: String): SeriesDetails

    @GET("api/series/{id}/seasons")
    suspend fun seasons(@Path("id") id: String): SeasonsResponse

    @GET("api/series/{id}/season/{season}")
    suspend fun seasonEpisodes(
        @Path("id") id: String,
        @Path("season") season: Int,
    ): SeasonEpisodesResponse

    @GET("v1/movies/{id}")
    suspend fun movieSources(@Path("id") id: String): SourcesResponse

    @GET("v1/tv/{id}/seasons/{season}/episodes/{episode}")
    suspend fun episodeSources(
        @Path("id") id: String,
        @Path("season") season: Int,
        @Path("episode") episode: Int,
    ): SourcesResponse

    @GET
    suspend fun sourcesByPath(@Url path: String): SourcesResponse
}
