package io.github.t0m5d1n3r.kontolupe

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.t0m5d1n3r.kontolupe.core.demo.DemoData
import io.github.t0m5d1n3r.kontolupe.ui.KontolupeApp
import io.github.t0m5d1n3r.kontolupe.ui.theme.KontolupeTheme
import kotlinx.datetime.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keine Kontodaten in der Liste der letzten Apps und keine Bildschirmfotos.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()

        val today = java.time.LocalDate.now().let { LocalDate(it.year, it.monthValue, it.dayOfMonth) }
        val snapshot = DemoData.snapshot(today)

        setContent {
            KontolupeTheme {
                KontolupeApp(snapshot = snapshot, today = today, demo = true)
            }
        }
    }
}
