package app.mediamash.android.player

import app.mediamash.android.data.StreamSource
import app.mediamash.android.data.StreamSubtitle

data class AudioOption(
    val id: String,
    val label: String,
    val language: String? = null,
    /** Switch to this OMSS source when selected (provider multi-audio). */
    val sourceIndex: Int? = null,
    /** ExoPlayer audio track group index within current period. */
    val exoGroupIndex: Int? = null,
    val exoTrackIndex: Int? = null,
)

data class SubtitleOption(
    val id: String,
    val label: String,
    val language: String? = null,
    val url: String? = null,
    val format: String? = null,
    val exoGroupIndex: Int? = null,
    val exoTrackIndex: Int? = null,
)

fun collectSourceAudioOptions(sources: List<StreamSource>): List<AudioOption> {
    val out = mutableListOf<AudioOption>()
    val seen = mutableSetOf<String>()
    sources.forEachIndexed { sourceIndex, source ->
        val tracks = source.audioTracks
        if (tracks.isEmpty()) {
            val label = source.provider?.name ?: source.quality ?: "Source ${sourceIndex + 1}"
            val key = "src:$sourceIndex:$label"
            if (seen.add(key)) {
                out += AudioOption(id = key, label = "Default · $label", sourceIndex = sourceIndex)
            }
            return@forEachIndexed
        }
        tracks.forEachIndexed { i, raw ->
            val label = raw.label ?: raw.language ?: "Audio ${i + 1}"
            val key = "${raw.language.orEmpty()}:$label:$sourceIndex"
            if (seen.add(key)) {
                out += AudioOption(
                    id = key,
                    label = label,
                    language = raw.language,
                    sourceIndex = sourceIndex,
                )
            }
        }
    }
    return out
}

fun collectApiSubtitleOptions(subs: List<StreamSubtitle>): List<SubtitleOption> {
    val out = mutableListOf(SubtitleOption(id = "off", label = "Off"))
    val seen = mutableSetOf("off")
    subs.forEachIndexed { i, sub ->
        val label = sub.label.ifBlank { "Subtitle ${i + 1}" }
        val key = "api:${sub.languageOrTag()}:$label:$i"
        if (seen.add(key)) {
            out += SubtitleOption(
                id = key,
                label = label,
                language = sub.languageOrTag(),
                url = sub.url,
                format = sub.format,
            )
        }
    }
    return out
}

private fun StreamSubtitle.languageOrTag(): String? {
    val fromLabel = Regex("\\b([a-z]{2})(-[A-Z]{2})?\\b").find(label)?.value
    return fromLabel
}

fun sourceMenuLabel(source: StreamSource, index: Int): String {
    val q = source.quality?.takeIf { it.isNotBlank() }
    val provider = source.provider?.name
    val audio = source.audioTracks.firstOrNull()?.label
    val base = q ?: provider ?: "Source ${index + 1}"
    return if (!audio.isNullOrBlank()) "$base · $audio" else base
}
