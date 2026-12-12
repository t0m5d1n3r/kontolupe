package io.github.t0m5d1n3r.kontolupe

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import io.github.t0m5d1n3r.kontolupe.ui.KontolupeRoot
import io.github.t0m5d1n3r.kontolupe.ui.theme.KontolupeTheme

/** FragmentActivity, weil die Entsperr-Abfrage (BiometricPrompt) sie voraussetzt. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keine Kontodaten in der Liste der letzten Apps und keine Bildschirmfotos.
        // Nur die Testvariante "mock" erlaubt Bildschirmfotos.
        if (BuildEnvironment.SECURE_WINDOW) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        enableEdgeToEdge()

        setContent {
            KontolupeTheme {
                KontolupeRoot()
            }
        }
    }
}
