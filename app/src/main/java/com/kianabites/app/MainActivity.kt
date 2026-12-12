package com.kianabites.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kianabites.app.ui.navigation.KianaBitesRoot
import com.kianabites.app.ui.theme.KianaBitesTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KianaBitesTheme {
                KianaBitesRoot()
            }
        }
    }
}
