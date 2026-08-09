package app.mediamash.android.ui.tv

import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.leanback.app.BrowseSupportFragment
import androidx.leanback.widget.ArrayObjectAdapter
import androidx.leanback.widget.HeaderItem
import androidx.leanback.widget.ListRow
import androidx.leanback.widget.ListRowPresenter
import androidx.leanback.widget.OnItemViewClickedListener
import androidx.lifecycle.lifecycleScope
import app.mediamash.android.MediaMashApp
import app.mediamash.android.R
import app.mediamash.android.data.MediaSummary
import kotlinx.coroutines.launch

class TvMainFragment : BrowseSupportFragment() {
    private lateinit var rowsAdapter: ArrayObjectAdapter

    override fun onActivityCreated(savedInstanceState: Bundle?) {
        super.onActivityCreated(savedInstanceState)
        title = getString(R.string.browse_title)
        headersState = HEADERS_ENABLED
        isHeadersTransitionOnBackEnabled = true
        brandColor = ContextCompat.getColor(requireContext(), R.color.mm_red)
        searchAffordanceColor = ContextCompat.getColor(requireContext(), R.color.mm_red)

        rowsAdapter = ArrayObjectAdapter(ListRowPresenter())
        adapter = rowsAdapter

        onItemViewClickedListener = OnItemViewClickedListener { _, item, _, _ ->
            if (item is MediaSummary) {
                startActivity(TvDetailsActivity.intent(requireActivity(), item.id, item.type))
            }
        }

        loadHome()
    }

    private fun loadHome() {
        val app = requireActivity().application as MediaMashApp
        lifecycleScope.launch {
            try {
                val home = app.container.catalogRepository.home()
                rowsAdapter.clear()
                val cardPresenter = PosterCardPresenter()

                home.hero?.let { hero ->
                    val list = ArrayObjectAdapter(cardPresenter)
                    list.add(hero)
                    rowsAdapter.add(ListRow(HeaderItem(0, "Featured"), list))
                }

                home.sections.forEachIndexed { index, section ->
                    val list = ArrayObjectAdapter(cardPresenter)
                    section.items.forEach { list.add(it) }
                    rowsAdapter.add(ListRow(HeaderItem((index + 1).toLong(), section.title), list))
                }

                if (rowsAdapter.size() == 0) {
                    Toast.makeText(requireContext(), "No catalog rows — check server URL in phone Settings", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("TvMainFragment", "home failed", e)
                Toast.makeText(requireContext(), e.message ?: "Failed to load home", Toast.LENGTH_LONG).show()
            }
        }
    }
}
