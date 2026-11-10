package com.afyaqueue.app

import android.content.Intent
import android.os.Bundle
import com.afyaqueue.app.notifications.PhoneAlerts
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.afyaqueue.app.navigation.AfyaRoot
import com.afyaqueue.app.ui.theme.AfyaQueueTheme
import com.afyaqueue.app.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        val container = (application as AfyaQueueApp).container
        // The splash stays only while startup work runs: session restore, then
        // memberships/workspace/patient hospital. No artificial delay.
        splash.setKeepOnScreenCondition {
            if (!container.firebaseConfigured) return@setKeepOnScreenCondition false
            val s = container.session.state.value
            s.restoring || (s.user != null && !s.ready && !s.error)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (container.firebaseConfigured) container.notificationCenter
        handleOpen(intent)
        setContent {
            val theme by container.prefs.theme.collectAsStateWithLifecycle(ThemeMode.System)
            AfyaQueueTheme(theme) { AfyaRoot() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpen(intent)
    }

    /** A tapped phone alert opens the notification center of the current area. */
    private fun handleOpen(intent: Intent?) {
        val container = (application as AfyaQueueApp).container
        if (container.firebaseConfigured && intent?.getStringExtra(PhoneAlerts.EXTRA_OPEN) == PhoneAlerts.OPEN_NOTIFICATIONS) {
            container.notificationCenter.openCenterRequest.value = true
            intent.removeExtra(PhoneAlerts.EXTRA_OPEN)
        }
    }
}
