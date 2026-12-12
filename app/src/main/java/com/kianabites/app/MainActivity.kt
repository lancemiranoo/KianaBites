package com.kianabites.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.viewModels
import com.kianabites.app.ui.navigation.AppState
import com.kianabites.app.ui.navigation.RootViewModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kianabites.app.ui.components.LoadingSplash
import com.kianabites.app.ui.components.preloadSplash
import com.kianabites.app.ui.components.rememberSplashIconSize
import com.kianabites.app.ui.navigation.KianaBitesRoot
import com.kianabites.app.ui.theme.KianaBitesTheme
import dagger.hilt.android.AndroidEntryPoint
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.handleDeeplinks
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var supabase: SupabaseClient

    /** The same instance KianaBitesRoot gets from hiltViewModel(), so both see one app state. */
    private val root: RootViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preloadSplash(resources)
        handleAuthLink(intent)
        enableEdgeToEdge()
        if (!(BuildConfig.DEBUG && intent.getBooleanExtra("splash_preview", false))) holdSplashWhileLoading()
        setContent {
            KianaBitesTheme {
                // Debug builds only: `adb shell am start -n com.kianabites.app/.MainActivity --ez splash_preview true`
                // keeps the in-app loading screen up, to compare it with the system splash.
                if (BuildConfig.DEBUG && intent.getBooleanExtra("splash_preview", false)) LoadingSplash() else KianaBitesRoot()
            }
        }
    }

    /**
     * Android 12+ shows its launch splash, then normally fades it out onto the app's own loading
     * screen. Both look the same, but the fade reads as a blink. Instead, keep the system splash up
     * until the app knows where to go, then remove it at once with no fade.
     */
    private fun holdSplashWhileLoading() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (root.state.value is AppState.Loading) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { view ->
                // Phones draw the splash icon at their own size (this Redmi isn't the documented 240 dp),
                // so measure it and have the in-app loading screen copy it exactly.
                view.iconView?.let { icon ->
                    Log.i("KianaBites", "Splash icon ${icon.width}x${icon.height} px")
                    rememberSplashIconSize(this, icon.width)
                }
                view.remove()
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
