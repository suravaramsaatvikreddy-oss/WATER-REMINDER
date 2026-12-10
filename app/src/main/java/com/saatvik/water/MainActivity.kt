package com.saatvik.water

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.saatvik.water.ui.DashboardScreen
import com.saatvik.water.ui.theme.SaatvikTheme

class MainActivity : ComponentActivity() {

    // Bumped on every resume so permission status is re-checked after returning from Settings.
    private var refreshTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SaatvikTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    DashboardScreen(refreshTick = refreshTick)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshTick++
    }
}
