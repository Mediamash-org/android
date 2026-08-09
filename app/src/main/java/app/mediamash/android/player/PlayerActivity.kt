package app.mediamash.android.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.mediamash.android.MediaMashApp
import app.mediamash.android.R
import kotlinx.coroutines.launch

class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null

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
        val overlay = findViewById<LinearLayout>(R.id.loading_overlay)
        val loadingText = findViewById<TextView>(R.id.loading_text)
        loadingText.text = "Finding a stream for $title…"

        val exo = ExoPlayer.Builder(this).build().also {
            player = it
            playerView.player = it
        }

        val app = application as MediaMashApp
        lifecycleScope.launch {
            try {
                val sources = when {
                    !streamPath.isNullOrBlank() -> app.container.sourcesRepository.sourcesByPath(streamPath)
                    kind == KIND_EPISODE -> app.container.sourcesRepository.episodeSources(id, season, episode)
                    else -> app.container.sourcesRepository.movieSources(id)
                }
                val best = app.container.sourcesRepository.pickBestSource(sources.sources)
                if (best == null) {
                    Toast.makeText(this@PlayerActivity, "No playable sources", Toast.LENGTH_LONG).show()
                    finish()
                    return@launch
                }
                val item = MediaItem.Builder()
                    .setUri(best.url)
                    .setMimeType(
                        when {
                            best.url.contains(".m3u8", ignoreCase = true) ||
                                best.type?.contains("hls", ignoreCase = true) == true -> MimeTypes.APPLICATION_M3U8
                            else -> null
                        },
                    )
                    .build()
                overlay.visibility = View.GONE
                exo.setMediaItem(item)
                exo.prepare()
                exo.playWhenReady = true
            } catch (e: Exception) {
                Toast.makeText(
                    this@PlayerActivity,
                    e.message ?: "Playback failed",
                    Toast.LENGTH_LONG,
                ).show()
                finish()
            }
        }
    }

    override fun onStop() {
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        player?.release()
        player = null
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
