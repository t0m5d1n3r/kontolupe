package io.github.t0m5d1n3r.kontolupe

import io.github.t0m5d1n3r.kontolupe.core.bank.HttpTransport
import io.github.t0m5d1n3r.kontolupe.mock.MockBankTransport

/** Testvariante: nachgebaute comdirect statt Internet. */
object BuildEnvironment {
    const val SECURE_WINDOW = false
    const val TEST_BANK = true
    fun transport(): HttpTransport = MockBankTransport()
}
