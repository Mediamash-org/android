package app.mediamash.android.ui.tv

import android.content.Intent
import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import app.mediamash.android.R

class TvMainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv_main)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.tv_fragment_container, TvMainFragment())
                .commit()
        }
    }
}

class TvDetailsActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv_main)
        if (savedInstanceState == null) {
            val id = intent.getStringExtra(EXTRA_ID).orEmpty()
            val type = intent.getStringExtra(EXTRA_TYPE) ?: "movie"
            supportFragmentManager.beginTransaction()
                .replace(R.id.tv_fragment_container, TvDetailsFragment.newInstance(id, type))
                .commit()
        }
    }

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TYPE = "type"

        fun intent(activity: FragmentActivity, id: String, type: String): Intent =
            Intent(activity, TvDetailsActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_TYPE, type)
    }
}
