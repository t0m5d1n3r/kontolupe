package io.github.t0m5d1n3r.kontolupe.data

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import io.github.t0m5d1n3r.kontolupe.core.bank.ApiCredentials
import io.github.t0m5d1n3r.kontolupe.core.bank.GuardState
import io.github.t0m5d1n3r.kontolupe.core.bank.GuardStore
import androidx.core.content.edit
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Verschlüsselter Speicher auf dem Gerät.
 *
 * - Zugangsdaten: AES-256-GCM mit einem Schlüssel im Android Keystore, der nur kurz nach
 *   Fingerabdruck, Gesicht oder Geräte-PIN benutzbar ist. Wird ein neuer Fingerabdruck
 *   eingerichtet, macht Android den Schlüssel ungültig; dann müssen die Zugangsdaten neu eingegeben werden.
 * - Zwischenspeicher (Konten, Umsätze, Depot) und Planung (Budgets, Sparziele, eigene Regeln):
 *   AES-256-GCM mit einem eigenen Keystore-Schlüssel. Sie sind ohnehin nur nach dem Entsperren der App sichtbar.
 * - Alles liegt im Ordner ohne Sicherung (`noBackupFilesDir`).
 */
class Vault(private val context: Context) {
    private val dir: File get() = context.noBackupFilesDir
    private val credFile get() = File(dir, "credentials.bin")
    private val cacheFile get() = File(dir, "snapshot.bin")
    private val settingsFile get() = File(dir, "planning.bin")
    private val keyStore: KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    /** Fehler, nach dem die Zugangsdaten neu eingegeben werden müssen. */
    class CredentialsLost(val reason: Reason) : Exception("credentials lost: $reason") {
        enum class Reason { NONE_SAVED, KEY_MISSING, KEY_INVALIDATED }
    }

    /** Das Entsperren ist zu lange her (oder hat nicht stattgefunden). */
    class NeedsUnlock : Exception("user authentication required")

    fun isDeviceSecure(): Boolean =
        (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isDeviceSecure

    fun hasCredentials(): Boolean = credFile.exists()

    /** Legt den Schlüssel an, falls nötig. Vor dem Entsperren aufrufen, damit das Entsperren für ihn gilt. */
    fun prepareCredentialsKey() {
        credentialsKey()
    }

    /** Nur direkt nach erfolgreichem Entsperren aufrufen. */
    fun saveCredentials(c: ApiCredentials) {
        val json = JSONObject()
            .put("clientId", c.clientId)
            .put("clientSecret", c.clientSecret)
            .put("zugangsnummer", c.zugangsnummer)
            .put("pin", c.pin)
            .toString()
        val data = encrypt(credentialsKey(), json.toByteArray())
        writeAtomically(credFile, data)
    }

    /** Nur direkt nach erfolgreichem Entsperren aufrufen. */
    fun loadCredentials(): ApiCredentials {
        val data = credFile.takeIf { it.exists() }?.readBytes() ?: throw CredentialsLost(CredentialsLost.Reason.NONE_SAVED)
        val key = (keyStore.getKey(CRED_KEY, null) as? SecretKey)
            ?: throw CredentialsLost(CredentialsLost.Reason.KEY_MISSING)
        val json = JSONObject(String(decrypt(key, data)))
        return ApiCredentials(
            clientId = json.getString("clientId"),
            clientSecret = json.getString("clientSecret"),
            zugangsnummer = json.getString("zugangsnummer"),
            pin = json.getString("pin"),
        )
    }

    fun saveCache(text: String) = writeAtomically(cacheFile, encrypt(cacheKey(), text.toByteArray()))

    fun loadCache(): String? = try {
        cacheFile.takeIf { it.exists() }?.readBytes()?.let { String(decrypt(cacheKey(), it)) }
    } catch (_: Exception) {
        null // unlesbarer Zwischenspeicher ist kein Drama: er wird beim nächsten Abruf neu geschrieben
    }

    /** Planungseinstellungen (Text aus PlanningCodec), gleich verschlüsselt wie der Zwischenspeicher. */
    fun saveSettings(text: String) = writeAtomically(settingsFile, encrypt(cacheKey(), text.toByteArray()))

    /** null, wenn nichts gespeichert oder unlesbar ist (z. B. Schlüssel nach einer Wiederherstellung verloren). */
    fun loadSettings(): String? = try {
        settingsFile.takeIf { it.exists() }?.readBytes()?.let { String(decrypt(cacheKey(), it)) }
    } catch (_: Exception) {
        null
    }

    /** Entfernt Zugangsdaten, Zwischenspeicher, Planung und Schlüssel. */
    fun wipe() {
        credFile.delete()
        cacheFile.delete()
        settingsFile.delete()
        deleteKey(CRED_KEY)
        deleteKey(CACHE_KEY)
        context.getSharedPreferences(GUARD_PREFS, Context.MODE_PRIVATE).edit(commit = true) { clear() }
    }

    fun forgetCredentials() {
        credFile.delete()
        deleteKey(CRED_KEY)
    }

    private fun deleteKey(alias: String) {
        try {
            keyStore.deleteEntry(alias)
        } catch (_: Exception) {
            // Schlüssel gibt es nicht (mehr): nichts zu tun
        }
    }

    // ------------------------------------------------------------------ Schlüssel

    private fun credentialsKey(): SecretKey = (keyStore.getKey(CRED_KEY, null) as? SecretKey) ?: generate(CRED_KEY) {
        setUserAuthenticationRequired(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            setUserAuthenticationParameters(AUTH_SECONDS, KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            setUserAuthenticationValidityDurationSeconds(AUTH_SECONDS)
        }
    }

    private fun cacheKey(): SecretKey = (keyStore.getKey(CACHE_KEY, null) as? SecretKey) ?: generate(CACHE_KEY) {}

    private fun generate(alias: String, configure: KeyGenParameterSpec.Builder.() -> Unit): SecretKey {
        val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .apply(configure)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).run {
            init(spec)
            generateKey()
        }
    }

    private fun encrypt(key: SecretKey, plain: ByteArray): ByteArray = guarded {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        byteArrayOf(iv.size.toByte()) + iv + cipher.doFinal(plain)
    }

    private fun decrypt(key: SecretKey, data: ByteArray): ByteArray = guarded {
        val ivLen = data[0].toInt()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, data, 1, ivLen))
        cipher.doFinal(data, 1 + ivLen, data.size - 1 - ivLen)
    }

    private inline fun <T> guarded(block: () -> T): T = try {
        block()
    } catch (_: KeyPermanentlyInvalidatedException) {
        forgetCredentials()
        throw CredentialsLost(CredentialsLost.Reason.KEY_INVALIDATED)
    } catch (_: UserNotAuthenticatedException) {
        throw NeedsUnlock()
    }

    private fun writeAtomically(target: File, data: ByteArray) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeBytes(data)
        if (!tmp.renameTo(target)) {
            target.delete()
            tmp.renameTo(target)
        }
    }

    companion object {
        private const val PROVIDER = "AndroidKeyStore"
        private const val CRED_KEY = "kontolupe.credentials"
        private const val CACHE_KEY = "kontolupe.cache"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val AUTH_SECONDS = 30
        const val GUARD_PREFS = "tan_guard"
    }
}

/** Zähler des Sperrschutzes; keine Geheimnisse, deshalb unverschlüsselt. */
class PrefsGuardStore(context: Context) : GuardStore {
    private val prefs = context.getSharedPreferences(Vault.GUARD_PREFS, Context.MODE_PRIVATE)

    override fun load() = GuardState(
        openChallenges = prefs.getInt("open", 0),
        wrongTans = prefs.getInt("wrongTans", 0),
        wrongLogins = prefs.getInt("wrongLogins", 0),
    )

    // commit statt apply: Der Zähler muss auf der Platte stehen, bevor die Bank die Anfrage sieht.
    override fun save(state: GuardState) {
        prefs.edit(commit = true) {
            putInt("open", state.openChallenges)
            putInt("wrongTans", state.wrongTans)
            putInt("wrongLogins", state.wrongLogins)
        }
    }
}
