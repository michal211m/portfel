package pl.portfel

import android.app.Application
import pl.portfel.di.AppContainer
import pl.portfel.di.DefaultAppContainer

class PortfelApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
    }
}
