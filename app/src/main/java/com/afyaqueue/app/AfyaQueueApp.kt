package com.afyaqueue.app

import android.app.Application
import com.afyaqueue.app.logging.CrashlyticsTree
import com.google.firebase.Firebase
import com.google.firebase.crashlytics.crashlytics
import timber.log.Timber

class AfyaQueueApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())

        // Initializes FirebaseApp (FirebaseSetup); Crashlytics is unusable before this.
        container = AppContainer(this)

        if (container.firebaseConfigured) {
            // Debug crashes stay out of the console; every other build type reports.
            Firebase.crashlytics.isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
            if (!BuildConfig.DEBUG) Timber.plant(CrashlyticsTree())
        }
    }
}
