package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.NovaApp
import com.example.ui.state.NovaViewModel
import com.example.ui.theme.NovaDownloaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val appContainer = (application as NovaApplication).container
        setContent {
            NovaDownloaderTheme {
                val vm: NovaViewModel = viewModel(factory = NovaViewModel.Factory(appContainer))
                NovaApp(viewModel = vm)
            }
        }
    }
}
