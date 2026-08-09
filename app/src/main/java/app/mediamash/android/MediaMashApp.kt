package app.mediamash.android

import android.app.Application
import app.mediamash.android.data.AppContainer

class MediaMashApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
