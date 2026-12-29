package com.shyam.autotypex1

import android.app.Application
import com.shyam.autotypex1.di.AppContainer

/**
 * Application entry point holding the manual DI [AppContainer].
 */
class AutoTypeApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        appContainer.themeRepository.applySystemNightMode()
    }
}
