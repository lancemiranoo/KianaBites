package com.kianabites.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kianabites.app.ui.components.preloadSplash
import com.kianabites.app.ui.navigation.KianaBitesRoot
import com.kianabites.app.ui.theme.KianaBitesTheme
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var supabase: SupabaseClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preloadSplash(resources)
        handleAuthLink(intent)
        enableEdgeToEdge()
        setContent {
            KianaBitesTheme {
                KianaBitesRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthLink(intent)
    }

    /** Signs the user in when they open the confirmation link from their email (kianabites://auth-callback). */
    private fun handleAuthLink(intent: Intent?) {
        if (intent?.data?.scheme == AuthLinks.SCHEME) {
            runCatching { supabase.handleDeeplinks(intent) }
        }
    }
}

object AuthLinks {
    const val SCHEME = "kianabites"
    const val HOST = "auth-callback"
    const val REDIRECT_URL = "$SCHEME://$HOST"
}
