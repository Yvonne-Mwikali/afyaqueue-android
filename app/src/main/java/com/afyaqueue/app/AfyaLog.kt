package com.afyaqueue.app

import android.util.Log

/**
 * TEMPORARY structured diagnostics for the login → session → area flow and
 * booking repository calls (`adb logcat -s AfyaDiag`). Debug builds only.
 * Never pass passwords, tokens or credentials: ids, codes and outcomes only.
 */
object AfyaLog {
    private const val TAG = "AfyaDiag"

    fun d(area: String, message: String) {
        if (!BuildConfig.DEBUG) return
        // android.util.Log isn't available in plain JVM unit tests.
        runCatching { Log.d(TAG, "[$area] $message") }
    }

    /** Exception class and Firebase code, never its full payload. */
    fun describe(e: Throwable): String {
        val code = when (e) {
            is com.google.firebase.firestore.FirebaseFirestoreException -> " code=${e.code}"
            is com.google.firebase.auth.FirebaseAuthException -> " code=${e.errorCode}"
            else -> ""
        }
        return "${e.javaClass.simpleName}$code"
    }
}
