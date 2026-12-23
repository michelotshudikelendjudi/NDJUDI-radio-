package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.ai.configureAppCheck
import com.example.ui.SentinelApp
import com.example.ui.theme.NdjudiSentinelTheme
import com.example.viewmodel.SentinelViewModel

class MainActivity : ComponentActivity() {
    private lateinit var sentinelViewModel: SentinelViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE ViewModels or UI
        configureAppCheck(this, intent)

        sentinelViewModel = ViewModelProvider(this)[SentinelViewModel::class.java]

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            NdjudiSentinelTheme {
                SentinelApp(viewModel = sentinelViewModel)
            }
        }
    }
}
