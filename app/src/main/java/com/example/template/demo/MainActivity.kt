package com.example.template.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.template.core.ui.theme.AppTheme
import com.example.template.demo.navigation.AppNavHost

/**
 * MainActivity: the single Activity. All screens are composables navigated by Navigation Compose.
 *
 * Legacy mapping: instead of setContentView(R.layout.activity_main) + Fragments, `setContent {}`
 * hosts a Compose tree. ComponentActivity is enough — AppCompatActivity isn't needed for Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind status/navigation bars (mandatory when targeting Android 15).
        // Scaffold supplies the matching insets as innerPadding.
        enableEdgeToEdge()
        setContent {
            AppTheme {
                AppNavHost()
            }
        }
    }
}
