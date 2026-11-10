package com.afyaqueue.app

import android.app.Application

class AfyaQueueApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
