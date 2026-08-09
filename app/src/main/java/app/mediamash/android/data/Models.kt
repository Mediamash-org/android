package app.mediamash.android.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaSummary(
    val id: String,
    val type: String,
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val description: String? = null,
)

@Serializable
data class PersonCredit(
    val id: String,
    val name: String,
    val role: String,
    val photo: String? = null,
)

@Serializable
data class TrailerInfo(
    val key: String,
    val name: String,
    val site: String,
    val type: String,
    val url: String,
)

@Serializable
data class SeasonSummary(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val poster: String? = null,
    val airDate: String? = null,
    val description: String? = null,
)

@Serializable
data class EpisodeSummary(
    val id: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val description: String? = null,
    val airDate: String? = null,
    val runtime: Int? = null,
    val thumbnail: String? = null,
    val rating: Double? = null,
    val streamPath: String,
)

@Serializable
data class StreamPaths(
    val moviePath: String? = null,
    val tvPathTemplate: String? = null,
)

@Serializable
data class MovieDetails(
    val id: String,
    val type: String = "movie",
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val description: String? = null,
    val runtime: Int? = null,
    val releaseDate: String? = null,
    val cast: List<PersonCredit> = emptyList(),
    val crew: List<PersonCredit> = emptyList(),
    val trailers: List<TrailerInfo> = emptyList(),
    val recommendations: List<MediaSummary> = emptyList(),
    val stream: StreamPaths = StreamPaths(),
)

@Serializable
data class SeriesDetails(
    val id: String,
    val type: String = "series",
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val year: Int? = null,
    val rating: Double? = null,
    val genres: List<String>? = null,
    val description: String? = null,
    val runtime: Int? = null,
    val releaseDate: String? = null,
    val status: String? = null,
    val numberOfSeasons: Int = 0,
    val numberOfEpisodes: Int = 0,
    val cast: List<PersonCredit> = emptyList(),
    val crew: List<PersonCredit> = emptyList(),
    val trailers: List<TrailerInfo> = emptyList(),
    val seasons: List<SeasonSummary> = emptyList(),
    val recommendations: List<MediaSummary> = emptyList(),
    val stream: StreamPaths = StreamPaths(),
)

@Serializable
data class GenreItem(
    val id: Int,
    val name: String,
    val mediaType: String,
)

@Serializable
data class HomeSection(
    val id: String,
    val title: String,
    val type: String = "carousel",
    val items: List<MediaSummary> = emptyList(),
)

@Serializable
data class HomeResponse(
    val hero: MediaSummary? = null,
    val sections: List<HomeSection> = emptyList(),
)

@Serializable
data class PaginatedMedia(
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
    val items: List<MediaSummary> = emptyList(),
)

@Serializable
data class SearchResponse(
    val query: String = "",
    val page: Int = 1,
    val totalPages: Int = 1,
    val totalResults: Int = 0,
    val items: List<MediaSummary> = emptyList(),
)

@Serializable
data class GenresResponse(
    val movies: List<GenreItem> = emptyList(),
    val series: List<GenreItem> = emptyList(),
)

@Serializable
data class SeasonsResponse(
    val id: String,
    val seasons: List<SeasonSummary> = emptyList(),
)

@Serializable
data class SeasonEpisodesResponse(
    val id: String,
    val seasonNumber: Int,
    val name: String? = null,
    val description: String? = null,
    val poster: String? = null,
    val airDate: String? = null,
    val episodes: List<EpisodeSummary> = emptyList(),
)

@Serializable
data class ProviderInfo(
    val id: String,
    val name: String,
)

@Serializable
data class SourceAudioTrack(
    val label: String? = null,
    val language: String? = null,
)

@Serializable
data class StreamSource(
    val url: String,
    val type: String? = null,
    val quality: String? = null,
    val audioTracks: List<SourceAudioTrack> = emptyList(),
    val provider: ProviderInfo? = null,
)

@Serializable
data class StreamSubtitle(
    val url: String,
    val label: String,
    val format: String? = null,
)

@Serializable
data class Diagnostic(
    val code: String,
    val message: String,
)

@Serializable
data class SourcesResponse(
    val id: String? = null,
    val responseId: String? = null,
    val expiresAt: String? = null,
    val sources: List<StreamSource> = emptyList(),
    val subtitles: List<StreamSubtitle> = emptyList(),
    val diagnostics: List<Diagnostic> = emptyList(),
)
