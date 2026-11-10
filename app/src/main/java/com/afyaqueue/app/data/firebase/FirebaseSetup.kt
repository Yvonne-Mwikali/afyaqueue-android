package com.afyaqueue.app.data.firebase

import android.content.Context
import com.afyaqueue.app.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * Connects to the existing AfyaQueue Firebase project (same Auth users and
 * Firestore data as the reference app). With app/google-services.json the
 * Google Services plugin initializes Firebase itself; otherwise the public
 * client values from local.properties are used. Never an admin key.
 */
object FirebaseSetup {
    fun init(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isNotEmpty()) return true
        if (BuildConfig.HAS_GOOGLE_SERVICES) return FirebaseApp.initializeApp(context) != null
        if (BuildConfig.FIREBASE_API_KEY.isBlank() || BuildConfig.FIREBASE_PROJECT_ID.isBlank()) return false
        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .apply {
                if (BuildConfig.FIREBASE_STORAGE_BUCKET.isNotBlank()) setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
                if (BuildConfig.FIREBASE_SENDER_ID.isNotBlank()) setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
            }
            .build()
        FirebaseApp.initializeApp(context, options)
        return true
    }
}
