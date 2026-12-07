package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import com.example.navigation.FlixVisionApp
import com.example.network.FlixImageLoader
import com.example.network.NetworkModule
import com.example.viewmodel.FlixAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lightweight cold-start entry Activity:
 * - Configures edge-to-edge system bars with transparent scrims
 * - Creates the lazy [FlixAppContainer] once across recompositions
 * - Defers non-critical OkHttp/Retrofit/Coil warm-up until AFTER the first frame draws
 *   so frame 0 renders immediately with zero main-thread contention
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appContext = applicationContext

        // Instant non-blocking cache path binding (zero disk/network I/O)
        NetworkModule.init(appContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            val container = remember { FlixAppContainer(appContext) }
            FlixVisionApp(container = container)
        }

        // Defer Retrofit/Moshi/TLS and Coil ImageLoader warm-up until after first frame posts
        window.decorView.post {
            lifecycleScope.launch(Dispatchers.IO) {
                NetworkModule.warmUp(appContext)
                FlixImageLoader.get(appContext)
            }
        }
    }
}
