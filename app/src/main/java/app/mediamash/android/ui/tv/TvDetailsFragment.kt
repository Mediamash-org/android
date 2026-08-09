package app.mediamash.android.ui.tv

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.leanback.app.DetailsSupportFragment
import androidx.leanback.widget.Action
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.ClassPresenterSelector
import androidx.leanback.widget.DetailsOverviewRow
import androidx.leanback.widget.FullWidthDetailsOverviewRowPresenter
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.SparseArrayObjectAdapter
import androidx.lifecycle.lifecycleScope
import app.mediamash.android.MediaMashApp
import app.mediamash.android.R
import app.mediamash.android.data.MediaSummary
import app.mediamash.android.player.PlayerActivity
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.launch

class TvDetailsFragment : DetailsSupportFragment() {
    private lateinit var mediaId: String
    private lateinit var mediaType: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mediaId = requireArguments().getString(ARG_ID).orEmpty()
        mediaType = requireArguments().getString(ARG_TYPE) ?: "movie"
        loadDetails()
    }

    private fun loadDetails() {
        val app = requireActivity().application as MediaMashApp
        lifecycleScope.launch {
            try {
                if (mediaType == "series") {
                    val series = app.container.catalogRepository.seriesDetails(mediaId)
                    bindOverview(
                        title = series.title,
                        description = series.description.orEmpty(),
                        imageUrl = series.poster ?: series.backdrop,
                        recommendations = series.recommendations,
                        onPlay = {
                            Toast.makeText(
                                requireContext(),
                                "Open a season episode from phone for now, or play S1E1",
                                Toast.LENGTH_SHORT,
                            ).show()
                            startActivity(
                                PlayerActivity.episodeIntent(
                                    requireContext(),
                                    series.id,
                                    1,
                                    1,
                                    series.title,
                                ),
                            )
                        },
                    )
                } else {
                    val movie = app.container.catalogRepository.movie(mediaId)
                    bindOverview(
                        title = movie.title,
                        description = movie.description.orEmpty(),
                        imageUrl = movie.poster ?: movie.backdrop,
                        recommendations = movie.recommendations,
                        onPlay = {
                            startActivity(PlayerActivity.movieIntent(requireContext(), movie.id, movie.title))
                        },
                    )
                }
            } catch (e: Exception) {
                Toast.makeText(requireContext(), e.message ?: "Failed to load", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun bindOverview(
        title: String,
        description: String,
        imageUrl: String?,
        recommendations: List<MediaSummary>,
        onPlay: () -> Unit,
    ) {
        val selector = ClassPresenterSelector().apply {
            addClassPresenter(
                DetailsOverviewRow::class.java,
                FullWidthDetailsOverviewRowPresenter(DetailsDescriptionPresenter()).apply {
                    backgroundColor = ContextCompat.getColor(requireContext(), R.color.mm_surface)
                },
            )
            addClassPresenter(ListRow::class.java, ListRowPresenter())
        }
        val rowsAdapter = ArrayObjectAdapter(selector)
        val row = DetailsOverviewRow(DetailsItem(title, description))
        val actions = SparseArrayObjectAdapter().apply {
            set(1, Action(1, getString(R.string.play)))
        }
        row.actionsAdapter = actions

        adapter = rowsAdapter
        rowsAdapter.add(row)

        if (recommendations.isNotEmpty()) {
            val list = ArrayObjectAdapter(PosterCardPresenter())
            recommendations.forEach { list.add(it) }
            rowsAdapter.add(
                androidx.leanback.widget.ListRow(
                    androidx.leanback.widget.HeaderItem(1, "More like this"),
                    list,
                ),
            )
        }

        onActionClickedListener = androidx.leanback.widget.OnActionClickedListener { action ->
            if (action.id == 1L) onPlay()
        }

        lifecycleScope.launch {
            val bmp = loadBitmap(imageUrl)
            if (bmp != null) row.setImageBitmap(requireContext(), bmp)
        }
    }

    private suspend fun loadBitmap(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        val loader = ImageLoader(requireContext())
        val request = ImageRequest.Builder(requireContext()).data(url).build()
        val result = loader.execute(request)
        return (result as? SuccessResult)?.drawable?.let { drawableToBitmap(it) }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceAtLeast(1)
        val height = drawable.intrinsicHeight.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ARG_ID = "id"
        private const val ARG_TYPE = "type"

        fun newInstance(id: String, type: String) = TvDetailsFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_ID, id)
                putString(ARG_TYPE, type)
            }
        }
    }
}

data class DetailsItem(val title: String, val body: String)

class DetailsDescriptionPresenter : androidx.leanback.widget.AbstractDetailsDescriptionPresenter() {
    override fun onBindDescription(viewHolder: ViewHolder, item: Any) {
        val details = item as DetailsItem
        viewHolder.title.text = details.title
        viewHolder.body.text = details.body
    }
}
