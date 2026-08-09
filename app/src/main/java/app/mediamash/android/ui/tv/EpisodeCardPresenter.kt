package app.mediamash.android.ui.tv

import android.graphics.drawable.Drawable
import android.view.ViewGroup
import android.widget.ImageView
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.Presenter
import app.mediamash.android.R
import app.mediamash.android.data.EpisodeSummary
import coil.load
import coil.size.Scale

class EpisodeCardPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): ViewHolder {
        val card = ImageCardView(parent.context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setMainImageDimensions(CARD_WIDTH, CARD_HEIGHT)
            setMainImageScaleType(ImageView.ScaleType.CENTER_CROP)
        }
        return ViewHolder(card)
    }

    override fun onBindViewHolder(viewHolder: ViewHolder, item: Any) {
        val ep = item as EpisodeSummary
        val card = viewHolder.view as ImageCardView
        card.titleText = "E${ep.episodeNumber} · ${ep.title.ifBlank { "Episode ${ep.episodeNumber}" }}"
        card.contentText = listOfNotNull(
            ep.runtime?.let { "${it}m" },
            ep.airDate,
        ).joinToString(" · ")
        card.mainImageView?.load(ep.thumbnail) {
            crossfade(true)
            scale(Scale.FILL)
            placeholder(R.color.mm_surface)
            error(R.color.mm_surface)
        }
    }

    override fun onUnbindViewHolder(viewHolder: ViewHolder) {
        val card = viewHolder.view as ImageCardView
        card.badgeImage = null as Drawable?
        card.mainImage = null
    }

    companion object {
        private const val CARD_WIDTH = 280
        private const val CARD_HEIGHT = 158
    }
}
