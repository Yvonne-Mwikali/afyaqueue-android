package com.afyaqueue.app.logging

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.crashlytics.crashlytics
import timber.log.Timber
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Release/non-debug Timber tree. Breadcrumbs land in Crashlytics' per-session
 * log (attached to the next crash or non-fatal); errors become non-fatals.
 *
 * - VERBOSE / DEBUG: dropped.
 * - INFO / WARN: breadcrumb only.
 * - ERROR, or any priority with a Throwable: breadcrumb + recorded non-fatal.
 *
 * Plant only after FirebaseApp is initialized. Never log passwords, tokens or
 * other credentials — these lines leave the device.
 */
class CrashlyticsTree : Timber.Tree() {

    override fun isLoggable(tag: String?, priority: Int): Boolean = priority >= Log.INFO

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val crashlytics = Firebase.crashlytics
        crashlytics.log("${priorityLabel(priority)}/${tag ?: "App"}: ${withoutStackTrace(message, t)}")
        when {
            t != null -> crashlytics.recordException(t)
            priority >= Log.ERROR -> crashlytics.recordException(LoggedError(tag, message))
        }
    }

    /**
     * Timber appends the full stack trace to [message] when [t] is passed. The
     * recorded exception already carries it, so keep the 64 KB breadcrumb
     * buffer for breadcrumbs.
     */
    private fun withoutStackTrace(message: String, t: Throwable?): String {
        if (t == null) return message
        val stack = StringWriter(256).also { sw -> PrintWriter(sw, false).use { t.printStackTrace(it) } }.toString()
        return when {
            message == stack -> t.toString()
            else -> message.removeSuffix("\n$stack")
        }
    }

    private fun priorityLabel(priority: Int) = when (priority) {
        Log.INFO -> "I"
        Log.WARN -> "W"
        Log.ERROR -> "E"
        Log.ASSERT -> "A"
        else -> priority.toString()
    }

    /** Stands in for `Timber.e("message")` calls that pass no Throwable, so they still show up as non-fatals. */
    class LoggedError(tag: String?, message: String) : Exception(if (tag != null) "[$tag] $message" else message)
}
