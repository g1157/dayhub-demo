package com.a1157.mobilehub

import android.app.Application
import com.a1157.mobilehub.core.AppContainer

class HubApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

