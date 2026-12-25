package bankal_deir.com.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Fingerprint in place of typing the PIN.
 *
 * Turning it on seals the user's id with a hardware key that only works straight after a
 * fingerprint match. Unlocking has to open that seal, so a faked "success" callback is not
 * enough. Adding a new fingerprint to the phone destroys the key, which sends the user back
 * to the PIN once. The PIN always keeps working.
 */
object FingerprintUnlock {

    enum class Support { READY, NOT_ENROLLED, UNAVAILABLE }

    private const val PREFS = "FingerprintPrefs"
    private const val KEY_ALIAS = "fingerprint_unlock"
    private const val SEAL = "seal"
    private const val IV = "iv"
    private const val OWNER = "owner"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun support(context: Context): Support =
        when (BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Support.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Support.NOT_ENROLLED
            else -> Support.UNAVAILABLE
        }

    fun isEnabled(context: Context, uid: String): Boolean =
        uid.isNotEmpty() && prefs(context).getString(OWNER, null) == uid &&
            support(context) == Support.READY

    fun disable(context: Context) {
        prefs(context).edit().remove(SEAL).remove(IV).remove(OWNER).apply()
        try {
            keyStore().deleteEntry(KEY_ALIAS)
        } catch (_: GeneralSecurityException) {
        }
    }

    /** The offer to turn this on is made once per user, after their first correct PIN. */
    fun shouldOffer(context: Context, uid: String): Boolean =
        support(context) == Support.READY && !isEnabled(context, uid) &&
            !prefs(context).getBoolean("offered_$uid", false)

    fun markOffered(context: Context, uid: String) =
        prefs(context).edit().putBoolean("offered_$uid", true).apply()

    /** [onResult] gets false and a message (null when the user simply backed out). */
    fun enable(activity: FragmentActivity, uid: String, onResult: (Boolean, String?) -> Unit) {
        val cipher = try {
            Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, createKey()) }
        } catch (_: GeneralSecurityException) {
            onResult(false, "Fingerprint couldn't be set up on this phone.")
            return
        }
        prompt(
            activity, cipher,
            title = "Turn on fingerprint unlock",
            subtitle = "Touch the sensor to confirm it's you",
            negative = "Cancel",
            onError = { onResult(false, it) }
        ) { opened ->
            val seal = opened.doFinal(uid.toByteArray())
            prefs(activity).edit()
                .putString(SEAL, Base64.encodeToString(seal, Base64.NO_WRAP))
                .putString(IV, Base64.encodeToString(opened.iv, Base64.NO_WRAP))
                .putString(OWNER, uid)
                .apply()
            onResult(true, null)
        }
    }

    /** [onFailed] gets a message to show, or null when the user chose the PIN instead. */
    fun unlock(
        activity: FragmentActivity,
        uid: String,
        onFailed: (String?) -> Unit,
        onUnlocked: () -> Unit
    ) {
        val stored = prefs(activity)
        val changed = "Fingerprint needs setting up again. Enter your PIN."
        val cipher = try {
            val iv = Base64.decode(stored.getString(IV, ""), Base64.NO_WRAP)
            val key = keyStore().getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw KeyPermanentlyInvalidatedException()
            Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            }
        } catch (_: GeneralSecurityException) {
            disable(activity)
            onFailed(changed)
            return
        }
        prompt(
            activity, cipher,
            title = "Unlock Bank Al-Deir",
            subtitle = "Touch the fingerprint sensor",
            negative = "Use PIN",
            onError = onFailed
        ) { opened ->
            val seal = Base64.decode(stored.getString(SEAL, ""), Base64.NO_WRAP)
            if (String(opened.doFinal(seal)) == uid) {
                onUnlocked()
            } else {
                disable(activity)
                onFailed(changed)
            }
        }
    }

    private fun prompt(
        activity: FragmentActivity,
        cipher: Cipher,
        title: String,
        subtitle: String,
        negative: String,
        onError: (String?) -> Unit,
        onOpened: (Cipher) -> Unit
    ) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val opened = result.cryptoObject?.cipher
                if (opened == null) {
                    onError("Fingerprint didn't work. Use your PIN.")
                    return
                }
                try {
                    onOpened(opened)
                } catch (_: GeneralSecurityException) {
                    disable(activity)
                    onError("Fingerprint didn't work. Use your PIN.")
                }
            }

            override fun onAuthenticationError(code: Int, message: CharSequence) {
                val userLeft = code == BiometricPrompt.ERROR_USER_CANCELED ||
                    code == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    code == BiometricPrompt.ERROR_CANCELED
                onError(if (userLeft) null else message.toString())
            }
        }
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negative)
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build(),
            BiometricPrompt.CryptoObject(cipher)
        )
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun createKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec.build()) }
            .generateKey()
    }
}
