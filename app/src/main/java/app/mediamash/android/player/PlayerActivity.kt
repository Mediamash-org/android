package app.mediamash.android.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import app.mediamash.android.MediaMashApp
import app.mediamash.android.R
import app.mediamash.android.data.StreamSource
import app.mediamash.android.data.StreamSubtitle
import kotlinx.coroutines.launch

class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null

    private var sources: List<StreamSource> = emptyList()
    private var apiSubtitles: List<StreamSubtitle> = emptyList()
    private var sourceIndex: Int = 0
    private var resumePositionMs: Long = C.TIME_UNSET
    private var playWhenReady = true

    private var audioOptions: List<AudioOption> = emptyList()
    private var subtitleOptions: List<SubtitleOption> = emptyList()
    private var activeAudioId: String? = null
    private var activeSubtitleId: String = "off"
    private var preferredSubtitle: String = "auto"
    private var appliedPreferredSub = false

    private lateinit var btnQuality: Button
    private lateinit var btnAudio: Button
    private lateinit var btnSubs: Button
    private lateinit var trackBar: LinearLayout
    private lateinit var overlay: LinearLayout
    private lateinit var loadingText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_MOVIE
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val season = intent.getIntExtra(EXTRA_SEASON, 1)
        val episode = intent.getIntExtra(EXTRA_EPISODE, 1)
        val streamPath = intent.getStringExtra(EXTRA_STREAM_PATH)

        val playerView = findViewById<PlayerView>(R.id.player_view)
        overlay = findViewById(R.id.loading_overlay)
        loadingText = findViewById(R.id.loading_text)
        trackBar = findViewById(R.id.track_bar)
        btnQuality = findViewById(R.id.btn_quality)
        btnAudio = findViewById(R.id.btn_audio)
        btnSubs = findViewById(R.id.btn_subs)
        loadingText.text = "Finding a stream for $title…"
        trackBar.visibility = View.GONE

        val selector = DefaultTrackSelector(this).also { trackSelector = it }
        val exo = ExoPlayer.Builder(this)
            .setTrackSelector(selector)
            .build()
            .also {
                player = it
                playerView.player = it
            }

        exo.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                refreshExoTrackMenus(tracks)
            }
        })

        btnQuality.setOnClickListener { showQualityPicker() }
        btnAudio.setOnClickListener { showAudioPicker() }
        btnSubs.setOnClickListener { showSubtitlePicker() }

        val app = application as MediaMashApp
        preferredSubtitle = app.container.sessionState.value.preferences.preferredSubtitle

        lifecycleScope.launch {
            try {
                val response = when {
                    !streamPath.isNullOrBlank() -> app.container.sourcesRepository.sourcesByPath(streamPath)
                    kind == KIND_EPISODE -> app.container.sourcesRepository.episodeSources(id, season, episode)
                    else -> app.container.sourcesRepository.movieSources(id)
                }
                sources = response.sources.sortedByQuality { it.quality }
                apiSubtitles = response.subtitles
                if (sources.isEmpty()) {
                    Toast.makeText(this@PlayerActivity, "No playable sources", Toast.LENGTH_LONG).show()
                    finish()
                    return@launch
                }
                audioOptions = collectSourceAudioOptions(sources)
                activeAudioId = audioOptions.firstOrNull()?.id
                subtitleOptions = collectApiSubtitleOptions(apiSubtitles)
                activeSubtitleId = "off"
                sourceIndex = 0
                overlay.visibility = View.GONE
                trackBar.visibility = View.VISIBLE
                updateButtonLabels()
                playCurrentSource(resume = false)
            } catch (e: Exception) {
                Toast.makeText(this@PlayerActivity, e.message ?: "Playback failed", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun capturePlayback() {
        val exo = player ?: return
        resumePositionMs = exo.currentPosition.coerceAtLeast(0L)
        playWhenReady = exo.playWhenReady
    }

    private fun playCurrentSource(resume: Boolean) {
        val exo = player ?: return
        val source = sources.getOrNull(sourceIndex) ?: return
        val builder = MediaItem.Builder().setUri(source.url)
        if (source.url.contains(".m3u8", ignoreCase = true) ||
            source.type?.contains("hls", ignoreCase = true) == true
        ) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }

        // Attach external API subtitles as side-loaded tracks (VTT preferred).
        val subtitleConfigs = apiSubtitles.mapNotNull { sub ->
            val mime = when {
                sub.format.equals("vtt", true) || sub.url.contains(".vtt", true) -> MimeTypes.TEXT_VTT
                sub.format.equals("srt", true) || sub.url.contains(".srt", true) -> MimeTypes.APPLICATION_SUBRIP
                else -> MimeTypes.TEXT_VTT
            }
            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(sub.url))
                .setMimeType(mime)
                .setLanguage(sub.label.take(8).lowercase())
                .setLabel(sub.label)
                .setSelectionFlags(0)
                .build()
        }
        if (subtitleConfigs.isNotEmpty()) {
            builder.setSubtitleConfigurations(subtitleConfigs)
        }

        exo.setMediaItem(builder.build())
        exo.prepare()
        if (resume && resumePositionMs != C.TIME_UNSET) {
            exo.seekTo(resumePositionMs)
        }
        exo.playWhenReady = playWhenReady
        updateButtonLabels()
    }

    private fun refreshExoTrackMenus(tracks: Tracks) {
        val exoAudio = mutableListOf<AudioOption>()
        val exoSubs = mutableListOf<SubtitleOption>()

        tracks.groups.forEachIndexed { groupIndex, group ->
            val type = group.type
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val label = format.label
                    ?: format.language
                    ?: if (type == C.TRACK_TYPE_AUDIO) "Audio ${i + 1}" else "Subtitle ${i + 1}"
                when (type) {
                    C.TRACK_TYPE_AUDIO -> exoAudio += AudioOption(
                        id = "exo:a:$groupIndex:$i",
                        label = label,
                        language = format.language,
                        exoGroupIndex = groupIndex,
                        exoTrackIndex = i,
                    )
                    C.TRACK_TYPE_TEXT -> exoSubs += SubtitleOption(
                        id = "exo:t:$groupIndex:$i",
                        label = label,
                        language = format.language,
                        exoGroupIndex = groupIndex,
                        exoTrackIndex = i,
                    )
                }
            }
        }

        // Prefer in-stream HLS audio when available; else keep source-level options.
        audioOptions = if (exoAudio.size > 1) exoAudio else collectSourceAudioOptions(sources).ifEmpty { exoAudio }
        if (activeAudioId == null || audioOptions.none { it.id == activeAudioId }) {
            activeAudioId = audioOptions.firstOrNull()?.id
        }

        val apiOpts = collectApiSubtitleOptions(apiSubtitles).filter { it.id != "off" }
        subtitleOptions = buildList {
            add(SubtitleOption(id = "off", label = "Off"))
            addAll(exoSubs)
            addAll(apiOpts)
        }
        if (subtitleOptions.none { it.id == activeSubtitleId }) {
            activeSubtitleId = "off"
        }

        maybeApplyPreferredSubtitle()
        updateButtonLabels()
    }

    private fun maybeApplyPreferredSubtitle() {
        if (appliedPreferredSub || preferredSubtitle == "off") return
        if (subtitleOptions.size <= 1) return
        val pick = when (preferredSubtitle) {
            "auto" -> subtitleOptions.firstOrNull {
                it.id != "off" && (it.language?.startsWith("en", true) == true ||
                    it.label.contains("english", true) || it.label.contains("en", true))
            } ?: subtitleOptions.firstOrNull { it.id != "off" }
            else -> subtitleOptions.firstOrNull {
                it.id != "off" && (
                    it.language?.startsWith(preferredSubtitle, true) == true ||
                        it.label.contains(preferredSubtitle, true)
                    )
            }
        } ?: return
        appliedPreferredSub = true
        selectSubtitle(pick, showToast = false)
    }

    private fun selectSource(index: Int) {
        if (index == sourceIndex || index !in sources.indices) return
        capturePlayback()
        sourceIndex = index
        appliedPreferredSub = false
        playCurrentSource(resume = true)
    }

    private fun selectAudio(opt: AudioOption) {
        activeAudioId = opt.id
        when {
            opt.exoGroupIndex != null && opt.exoTrackIndex != null -> {
                val tracks = player?.currentTracks ?: return updateButtonLabels()
                val group = tracks.groups.getOrNull(opt.exoGroupIndex) ?: return
                val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.exoTrackIndex))
                player?.trackSelectionParameters = player!!.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(override)
                    .build()
            }
            opt.sourceIndex != null && opt.sourceIndex != sourceIndex -> selectSource(opt.sourceIndex)
        }
        updateButtonLabels()
    }

    private fun selectSubtitle(opt: SubtitleOption, showToast: Boolean = true) {
        activeSubtitleId = opt.id
        val exo = player ?: return updateButtonLabels()
        val params = exo.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)

        if (opt.id == "off") {
            params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            exo.trackSelectionParameters = params.build()
            updateButtonLabels()
            return
        }

        params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)

        if (opt.exoGroupIndex != null && opt.exoTrackIndex != null) {
            val group = exo.currentTracks.groups.getOrNull(opt.exoGroupIndex)
            if (group != null) {
                params.setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, listOf(opt.exoTrackIndex)),
                )
            }
        } else if (!opt.url.isNullOrBlank()) {
            var matched = false
            exo.currentTracks.groups.forEach { group ->
                if (matched || group.type != C.TRACK_TYPE_TEXT) return@forEach
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    val hit = format.label.equals(opt.label, true) ||
                        format.id?.contains(opt.url) == true ||
                        format.language.equals(opt.language, true)
                    if (hit) {
                        params.setOverrideForType(
                            TrackSelectionOverride(group.mediaTrackGroup, listOf(i)),
                        )
                        matched = true
                        break
                    }
                }
            }
            if (!matched && showToast) {
                Toast.makeText(this, "Subtitle track loading…", Toast.LENGTH_SHORT).show()
            }
        }

        exo.trackSelectionParameters = params.build()
        updateButtonLabels()
    }

    private fun updateButtonLabels() {
        val src = sources.getOrNull(sourceIndex)
        btnQuality.text = src?.let { sourceMenuLabel(it, sourceIndex) } ?: "Quality"
        btnQuality.isEnabled = sources.size > 1

        val audio = audioOptions.find { it.id == activeAudioId }
        btnAudio.text = audio?.label?.let { "Audio · $it" } ?: "Audio"
        btnAudio.isEnabled = audioOptions.size > 1

        val sub = subtitleOptions.find { it.id == activeSubtitleId }
        btnSubs.text = when {
            sub == null || sub.id == "off" -> "Subs · Off"
            else -> "Subs · ${sub.label}"
        }
        btnSubs.isEnabled = subtitleOptions.size > 1
    }

    private fun showQualityPicker() {
        val labels = sources.mapIndexed { i, s ->
            val mark = if (i == sourceIndex) "✓ " else ""
            mark + sourceMenuLabel(s, i)
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Quality / Source")
            .setItems(labels) { _, which -> selectSource(which) }
            .show()
    }

    private fun showAudioPicker() {
        if (audioOptions.isEmpty()) {
            Toast.makeText(this, "No audio tracks", Toast.LENGTH_SHORT).show()
            return
        }
        val labels = audioOptions.map {
            val mark = if (it.id == activeAudioId) "✓ " else ""
            mark + it.label
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Audio")
            .setItems(labels) { _, which -> selectAudio(audioOptions[which]) }
            .show()
    }

    private fun showSubtitlePicker() {
        val labels = subtitleOptions.map {
            val mark = if (it.id == activeSubtitleId) "✓ " else ""
            mark + it.label
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Subtitles")
            .setItems(labels) { _, which -> selectSubtitle(subtitleOptions[which]) }
            .show()
    }

    override fun onStop() {
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        player?.release()
        player = null
        trackSelector = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_SEASON = "season"
        const val EXTRA_EPISODE = "episode"
        const val EXTRA_STREAM_PATH = "streamPath"
        const val KIND_MOVIE = "movie"
        const val KIND_EPISODE = "episode"

        fun movieIntent(context: Context, id: String, title: String): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_KIND, KIND_MOVIE)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_TITLE, title)

        fun episodeIntent(
            context: Context,
            id: String,
            season: Int,
            episode: Int,
            title: String,
            streamPath: String? = null,
        ): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_KIND, KIND_EPISODE)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_SEASON, season)
                .putExtra(EXTRA_EPISODE, episode)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_STREAM_PATH, streamPath)
    }
}
