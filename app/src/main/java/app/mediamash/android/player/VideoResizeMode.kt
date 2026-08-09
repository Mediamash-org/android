package app.mediamash.android.player

import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * VLC-style picture size modes for [PlayerView].
 */
enum class VideoResizeMode(val labelRes: String, val menuLabel: String) {
    FIT("Fit", "Fit (best fit)"),
    FILL("Fill", "Fill (stretch)"),
    CROP("Crop", "Crop (zoom)"),
    RATIO_16_9("16:9", "16:9"),
    RATIO_4_3("4:3", "4:3");

    fun next(): VideoResizeMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    fun applyTo(playerView: PlayerView) {
        val frame = playerView.findViewById<AspectRatioFrameLayout>(
            androidx.media3.ui.R.id.exo_content_frame,
        )
        when (this) {
            FIT -> {
                frame?.setAspectRatio(0f)
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            FILL -> {
                frame?.setAspectRatio(0f)
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FILL
            }
            CROP -> {
                frame?.setAspectRatio(0f)
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
            RATIO_16_9 -> {
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                frame?.setAspectRatio(16f / 9f)
            }
            RATIO_4_3 -> {
                playerView.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                frame?.setAspectRatio(4f / 3f)
            }
        }
    }
}
