package com.bandpilot.app

import android.app.Application
import com.bandpilot.app.di.AppContainer

class BandPilotApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        appContainer.initializeAppSession()
    }
}
