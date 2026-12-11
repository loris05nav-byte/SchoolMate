package com.moneole.hub

import android.app.Application
import com.moneole.hub.di.AppContainer

class MonEcoleApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
