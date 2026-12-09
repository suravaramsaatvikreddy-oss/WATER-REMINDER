package com.saatvikwater.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saatvikwater.app.ui.DashboardScreen
import com.saatvikwater.app.ui.DashboardViewModel
import com.saatvikwater.app.ui.theme.SaatvikWaterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SaatvikWaterTheme {
                val viewModel: DashboardViewModel = viewModel()
                DashboardScreen(viewModel)
            }
        }
    }
}
