package org.bramble.launcher.parent

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.bramble.launcher.data.Rules
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class Credentials(private val context: Context) {
    private val prefs = context.getSharedPreferences("credentials", Context.MODE_PRIVATE)
    val configured get() = prefs.contains("pin") && prefs.contains("recovery")
    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(value: String) = Base64.decode(value, Base64.NO_WRAP)
    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey("bramble-auth", null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("bramble-auth", KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build()); generateKey()
        }
    }
    private fun verifier(value: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(value.toCharArray(), salt, 210_000, 256)
        val derived = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
        return Mac.getInstance("HmacSHA256").run { init(key()); doFinal(derived) }
    }
    /** Returned recovery secret must be shown only once, never logged/exported. */
    fun setPin(pin: String): String {
        require(Rules.pinValid(pin))
        val salt = ByteArray(32).also(SecureRandom()::nextBytes)
        val recovery = ByteArray(20).also(SecureRandom()::nextBytes).joinToString("") { "%02X".format(it) }
        val pinHash = verifier(pin, salt)
        val recoveryHash = verifier(recovery, salt)
        check(prefs.edit().putString("salt", encode(salt)).putString("pin", encode(pinHash))
            .putString("recovery", encode(recoveryHash)).putInt("failures", 0).putLong("deadline", 0).commit())
        return recovery.chunked(5).joinToString("-")
    }
    fun waitMillis(): Long {
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
        if (prefs.getInt("boot", -2) != boot) {
            check(prefs.edit().putInt("boot", boot).putLong("deadline", SystemClock.elapsedRealtime() + Rules.retryDelayMillis(prefs.getInt("failures", 0))).commit())
        }
        return Rules.remainingDelay(prefs.getLong("deadline", 0), SystemClock.elapsedRealtime())
    }
    fun verify(input: String, recovery: Boolean = false): Boolean {
        if (!configured || waitMillis() > 0) return false
        val normalized = if (recovery) input.replace("-", "").replace(" ", "").uppercase() else input
        val success = MessageDigest.isEqual(verifier(normalized, decode(prefs.getString("salt", "")!!)), decode(prefs.getString(if (recovery) "recovery" else "pin", "")!!))
        val failures = if (success) 0 else (prefs.getInt("failures", 0) + 1).coerceAtMost(100)
        check(prefs.edit().putInt("failures", failures).putLong("deadline", SystemClock.elapsedRealtime() + Rules.retryDelayMillis(failures)).commit())
        return success
    }
}
