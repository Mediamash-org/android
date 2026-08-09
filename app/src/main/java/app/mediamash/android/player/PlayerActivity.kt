package app.mediamash.android.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TimeBar
import app.mediamash.android.MediaMashApp
import app.mediamash.android.R
import app.mediamash.android.data.StreamSource
import app.mediamash.android.data.StreamSubtitle
import app.mediamash.android.session.WatchProgress
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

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
    private var resizeMode: VideoResizeMode = VideoResizeMode.FIT

    private lateinit var playerView: PlayerView
    private lateinit var chrome: View
    private lateinit var bottomControls: View
    private lateinit var btnQuality: TextView
    private lateinit var btnAudio: TextView
    private lateinit var btnSubs: TextView
    private lateinit var btnAspect: TextView
    private lateinit var btnAspectChip: TextView
    private lateinit var overlay: LinearLayout
    private lateinit var loadingText: TextView
    private lateinit var titleText: TextView
    private lateinit var metaText: TextView
    private lateinit var resizeOsd: TextView
    private lateinit var timeBar: DefaultTimeBar
    private lateinit var positionText: TextView
    private lateinit var durationText: TextView

    private var scrubbing = false
    private var progressTick = 0
    private var mediaPoster: String? = null
    private var mediaBackdrop: String? = null

    private val uiHandler = Handler(Looper.getMainLooper())
    private val hideOsd = Runnable { resizeOsd.visibility = View.GONE }
    private val tickProgress = object : Runnable {
        override fun run() {
            updateTimeline()
            progressTick++
            if (progressTick % 20 == 0) saveContinueWatching()
            uiHandler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_player)
        enterImmersive()

        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_MOVIE
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        val season = intent.getIntExtra(EXTRA_SEASON, 1)
        val episode = intent.getIntExtra(EXTRA_EPISODE, 1)
        val streamPath = intent.getStringExtra(EXTRA_STREAM_PATH)
        mediaPoster = intent.getStringExtra(EXTRA_POSTER)
        mediaBackdrop = intent.getStringExtra(EXTRA_BACKDROP)
        val startAt = intent.getLongExtra(EXTRA_START_POSITION_MS, C.TIME_UNSET)
        if (startAt != C.TIME_UNSET && startAt > 0L) {
            resumePositionMs = startAt
        }

        playerView = findViewById(R.id.player_view)
        chrome = findViewById(R.id.chrome)
        bottomControls = findViewById(R.id.bottom_controls)
        overlay = findViewById(R.id.loading_overlay)
        loadingText = findViewById(R.id.loading_text)
        btnQuality = findViewById(R.id.btn_quality)
        btnAudio = findViewById(R.id.btn_audio)
        btnSubs = findViewById(R.id.btn_subs)
        btnAspect = findViewById(R.id.btn_aspect)
        btnAspectChip = findViewById(R.id.btn_aspect_chip)
        titleText = findViewById(R.id.title_text)
        metaText = findViewById(R.id.subtitle_meta)
        resizeOsd = findViewById(R.id.resize_osd)
        timeBar = findViewById(R.id.time_bar)
        positionText = findViewById(R.id.position_text)
        durationText = findViewById(R.id.duration_text)

        titleText.text = title
        metaText.text = when (kind) {
            KIND_EPISODE -> "S${season} · E$episode"
            else -> "Movie"
        }
        loadingText.text = getString(R.string.player_finding_stream)
        bottomControls.visibility = View.GONE
        chrome.visibility = View.GONE

        findViewById<ImageButton>(R.id.btn_back).setOnClickListener { finish() }

        val selector = DefaultTrackSelector(this).also { trackSelector = it }
        val exo = ExoPlayer.Builder(this)
            .setTrackSelector(selector)
            .build()
            .also {
                player = it
                playerView.player = it
            }

        resizeMode.applyTo(playerView)
        playerView.post { hideStockTimeline() }

        playerView.setControllerVisibilityListener(
            PlayerView.ControllerVisibilityListener { visibility ->
                val show = visibility == View.VISIBLE && overlay.visibility != View.VISIBLE
                chrome.visibility = if (show) View.VISIBLE else View.GONE
                if (show) {
                    hideStockTimeline()
                    enterImmersive()
                }
            },
        )

        timeBar.addListener(object : TimeBar.OnScrubListener {
            override fun onScrubStart(timeBar: TimeBar, position: Long) {
                scrubbing = true
                playerView.showController()
                positionText.text = formatTime(position)
            }

            override fun onScrubMove(timeBar: TimeBar, position: Long) {
                positionText.text = formatTime(position)
            }

            override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                scrubbing = false
                if (!canceled) player?.seekTo(position)
                playerView.showController()
            }
        })

        exo.addListener(object : Player.Listener {
            override fun onTracksChanged(tracks: Tracks) {
                refreshExoTrackMenus(tracks)
            }

            override fun onEvents(player: Player, events: Player.Events) {
                if (events.containsAny(
                        Player.EVENT_PLAYBACK_STATE_CHANGED,
                        Player.EVENT_IS_PLAYING_CHANGED,
                        Player.EVENT_POSITION_DISCONTINUITY,
                        Player.EVENT_TIMELINE_CHANGED,
                    )
                ) {
                    updateTimeline()
                }
            }
        })

        btnQuality.setOnClickListener { showQualityPicker() }
        btnAudio.setOnClickListener { showAudioPicker() }
        btnSubs.setOnClickListener { showSubtitlePicker() }
        // Tap cycles like VLC; long-press opens full list
        val cycleAspect = View.OnClickListener { cycleResizeMode() }
        val pickAspect = View.OnLongClickListener {
            showAspectPicker()
            true
        }
        btnAspect.setOnClickListener(cycleAspect)
        btnAspect.setOnLongClickListener(pickAspect)
        btnAspectChip.setOnClickListener(cycleAspect)
        btnAspectChip.setOnLongClickListener(pickAspect)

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
                bottomControls.visibility = View.VISIBLE
                chrome.visibility = View.VISIBLE
                playerView.showController()
                hideStockTimeline()
                updateButtonLabels()
                playCurrentSource(resume = resumePositionMs != C.TIME_UNSET && resumePositionMs > 0L)
                uiHandler.post(tickProgress)
            } catch (e: Exception) {
                Toast.makeText(this@PlayerActivity, e.message ?: "Playback failed", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    private fun hideStockTimeline() {
        listOf(
            androidx.media3.ui.R.id.exo_bottom_bar,
            androidx.media3.ui.R.id.exo_progress,
            androidx.media3.ui.R.id.exo_progress_placeholder,
            androidx.media3.ui.R.id.exo_minimal_controls,
        ).forEach { id ->
            playerView.findViewById<View>(id)?.visibility = View.GONE
        }
    }

    private fun updateTimeline() {
        if (scrubbing) return
        val exo = player ?: return
        val duration = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        val position = exo.currentPosition.coerceAtLeast(0L)
        val buffered = exo.bufferedPosition.coerceAtLeast(0L)
        timeBar.setDuration(duration)
        timeBar.setPosition(position)
        timeBar.setBufferedPosition(buffered)
        positionText.text = formatTime(position)
        durationText.text = formatTime(duration)
    }

    private fun formatTime(ms: Long): String {
        if (ms <= 0L) return "0:00"
        val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms)
        val hours = totalSec / 3600
        val minutes = (totalSec % 3600) / 60
        val seconds = totalSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    private fun enterImmersive() {
        WindowInsetsControllerCompat(window, window.decorView).let { c ->
            c.hide(WindowInsetsCompat.Type.systemBars())
            c.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun cycleResizeMode() {
        resizeMode = resizeMode.next()
        applyResizeMode(showOsd = true)
    }

    private fun applyResizeMode(showOsd: Boolean) {
        resizeMode.applyTo(playerView)
        btnAspect.text = resizeMode.labelRes
        btnAspectChip.text = "Aspect · ${resizeMode.labelRes}"
        if (showOsd) {
            resizeOsd.text = getString(R.string.resize_toast, resizeMode.menuLabel)
            resizeOsd.visibility = View.VISIBLE
            uiHandler.removeCallbacks(hideOsd)
            uiHandler.postDelayed(hideOsd, 1400)
        }
    }

    private fun showAspectPicker() {
        val modes = VideoResizeMode.entries
        val labels = modes.map {
            val mark = if (it == resizeMode) "✓ " else ""
            mark + it.menuLabel
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.player_aspect_title)
            .setItems(labels) { _, which ->
                resizeMode = modes[which]
                applyResizeMode(showOsd = true)
            }
            .show()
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

        val subtitleConfigs = apiSubtitles.map { sub ->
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
        btnQuality.text = src?.let { sourceMenuLabel(it, sourceIndex) } ?: getString(R.string.player_quality)
        btnQuality.alpha = if (sources.size > 1) 1f else 0.45f
        btnQuality.isEnabled = sources.isNotEmpty()

        val audio = audioOptions.find { it.id == activeAudioId }
        btnAudio.text = audio?.label?.let { "Audio · $it" } ?: getString(R.string.player_audio)
        btnAudio.alpha = if (audioOptions.size > 1) 1f else 0.45f
        btnAudio.isEnabled = audioOptions.isNotEmpty()

        val sub = subtitleOptions.find { it.id == activeSubtitleId }
        btnSubs.text = when {
            sub == null || sub.id == "off" -> "Subs · Off"
            else -> "Subs · ${sub.label}"
        }
        btnSubs.alpha = if (subtitleOptions.size > 1) 1f else 0.45f
        btnSubs.isEnabled = subtitleOptions.isNotEmpty()

        btnAspect.text = resizeMode.labelRes
        btnAspectChip.text = "Aspect · ${resizeMode.labelRes}"

        metaText.text = buildString {
            when (intent.getStringExtra(EXTRA_KIND)) {
                KIND_EPISODE -> append("S${intent.getIntExtra(EXTRA_SEASON, 1)} · E${intent.getIntExtra(EXTRA_EPISODE, 1)}")
                else -> append("Movie")
            }
            src?.quality?.takeIf { it.isNotBlank() }?.let { append("  ·  $it") }
            src?.provider?.name?.let { append("  ·  $it") }
        }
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

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersive()
    }

    override fun onStop() {
        saveContinueWatching()
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        saveContinueWatching()
        uiHandler.removeCallbacks(hideOsd)
        uiHandler.removeCallbacks(tickProgress)
        player?.release()
        player = null
        trackSelector = null
        super.onDestroy()
    }

    private fun saveContinueWatching() {
        val exo = player ?: return
        val id = intent.getStringExtra(EXTRA_ID).orEmpty()
        if (id.isBlank()) return
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_MOVIE
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val position = exo.currentPosition.coerceAtLeast(0L)
        val duration = exo.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        if (position < 15_000L) return
        val progress = WatchProgress(
            id = id,
            type = if (kind == KIND_EPISODE) "series" else "movie",
            title = title,
            poster = mediaPoster,
            backdrop = mediaBackdrop,
            positionMs = position,
            durationMs = duration,
            season = if (kind == KIND_EPISODE) intent.getIntExtra(EXTRA_SEASON, 1) else null,
            episode = if (kind == KIND_EPISODE) intent.getIntExtra(EXTRA_EPISODE, 1) else null,
        )
        val app = application as MediaMashApp
        lifecycleScope.launch(Dispatchers.IO) {
            app.container.continueWatchingStore.upsert(progress)
        }
    }

    companion object {
        const val EXTRA_KIND = "kind"
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_SEASON = "season"
        const val EXTRA_EPISODE = "episode"
        const val EXTRA_STREAM_PATH = "streamPath"
        const val EXTRA_POSTER = "poster"
        const val EXTRA_BACKDROP = "backdrop"
        const val EXTRA_START_POSITION_MS = "startPositionMs"
        const val KIND_MOVIE = "movie"
        const val KIND_EPISODE = "episode"

        fun movieIntent(
            context: Context,
            id: String,
            title: String,
            poster: String? = null,
            backdrop: String? = null,
            startPositionMs: Long = C.TIME_UNSET,
        ): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_KIND, KIND_MOVIE)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_POSTER, poster)
                .putExtra(EXTRA_BACKDROP, backdrop)
                .putExtra(EXTRA_START_POSITION_MS, startPositionMs)

        fun episodeIntent(
            context: Context,
            id: String,
            season: Int,
            episode: Int,
            title: String,
            streamPath: String? = null,
            poster: String? = null,
            backdrop: String? = null,
            startPositionMs: Long = C.TIME_UNSET,
        ): Intent =
            Intent(context, PlayerActivity::class.java)
                .putExtra(EXTRA_KIND, KIND_EPISODE)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_SEASON, season)
                .putExtra(EXTRA_EPISODE, episode)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_STREAM_PATH, streamPath)
                .putExtra(EXTRA_POSTER, poster)
                .putExtra(EXTRA_BACKDROP, backdrop)
                .putExtra(EXTRA_START_POSITION_MS, startPositionMs)
    }
}
