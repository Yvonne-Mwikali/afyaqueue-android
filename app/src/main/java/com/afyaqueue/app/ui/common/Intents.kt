package com.afyaqueue.app.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import com.afyaqueue.app.domain.usecase.CallRules

/**
 * Outgoing intents. Calls always use ACTION_DIAL: the dialer opens with the
 * number and the person presses call themselves (no CALL_PHONE permission,
 * and nothing claims the call connected).
 */
object Intents {
    /** True when the dialer opened. */
    fun dial(context: Context, phone: String): Boolean {
        val number = CallRules.dialNumber(phone) ?: return false
        return start(context, Intent(Intent.ACTION_DIAL, "tel:$number".toUri()))
    }

    fun email(context: Context, address: String): Boolean =
        start(context, Intent(Intent.ACTION_SENDTO, "mailto:$address".toUri()))

    /** Directions to a facility by name/address in the maps app. */
    fun directions(context: Context, place: String): Boolean =
        start(context, Intent(Intent.ACTION_VIEW, ("geo:0,0?q=" + Uri.encode(place)).toUri()))
            || start(context, Intent(Intent.ACTION_VIEW, ("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(place)).toUri()))

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    }
}
