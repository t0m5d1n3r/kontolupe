package io.github.t0m5d1n3r.kontolupe

import io.github.t0m5d1n3r.kontolupe.core.bank.HttpTransport
import io.github.t0m5d1n3r.kontolupe.data.OkHttpTransport

/** Echte comdirect. (Gleiche Datei in src/release; die Variante „mock“ hat eine eigene.) */
object BuildEnvironment {
    const val SECURE_WINDOW = true
    const val TEST_BANK = false
    fun transport(): HttpTransport = OkHttpTransport()
}
