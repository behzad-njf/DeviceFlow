package ir.behzaaad.deviceflow.agent.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import ir.behzaaad.deviceflow.agent.BuildConfig
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class AgentPreferences(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) = prefs.edit { putString(KEY_SERVER, value.trimEnd('/')) }

    var deviceToken: String?
        get() {
            val stored = prefs.getString(KEY_TOKEN_ENC, null)
            if (!stored.isNullOrBlank()) return decrypt(stored)
            // Old installs stored the token as plain text. Move it to the Keystore.
            val legacy = prefs.getString(KEY_TOKEN, null)
            if (legacy.isNullOrBlank()) return null
            val encrypted = encrypt(legacy)
            prefs.edit {
                putString(KEY_TOKEN_ENC, encrypted)
                remove(KEY_TOKEN)
            }
            return legacy
        }
        set(value) {
            if (value.isNullOrBlank()) {
                prefs.edit {
                    remove(KEY_TOKEN_ENC)
                    remove(KEY_TOKEN)
                }
            } else {
                prefs.edit {
                    putString(KEY_TOKEN_ENC, encrypt(value))
                    remove(KEY_TOKEN)
                }
            }
        }

    var deviceId: String?
        get() = prefs.getString(KEY_DEVICE_ID, null)
        set(value) = prefs.edit { putString(KEY_DEVICE_ID, value) }

    var deviceName: String?
        get() = prefs.getString(KEY_NAME, null)
        set(value) = prefs.edit { putString(KEY_NAME, value) }

    var verboseLogs: Boolean
        get() = prefs.getBoolean(KEY_VERBOSE_LOGS, false)
        set(value) = prefs.edit { putBoolean(KEY_VERBOSE_LOGS, value) }

    var localQueueSize: Int
        get() = prefs.getInt(KEY_LOCAL_QUEUE, 0)
        set(value) = prefs.edit { putInt(KEY_LOCAL_QUEUE, value.coerceAtLeast(0)) }

    /** One-time first-launch prompt that points users to the permissions guide. */
    var permissionsGuidePromptShown: Boolean
        get() = prefs.getBoolean(KEY_PERM_GUIDE_PROMPT, false)
        set(value) = prefs.edit { putBoolean(KEY_PERM_GUIDE_PROMPT, value) }

    var smsSentCount: Int
        get() = prefs.getInt(KEY_SMS_SENT, 0)
        set(value) = prefs.edit { putInt(KEY_SMS_SENT, value.coerceAtLeast(0)) }

    var smsFailedCount: Int
        get() = prefs.getInt(KEY_SMS_FAILED, 0)
        set(value) = prefs.edit { putInt(KEY_SMS_FAILED, value.coerceAtLeast(0)) }

    var smsReceivedCount: Int
        get() = prefs.getInt(KEY_SMS_RECEIVED, 0)
        set(value) = prefs.edit { putInt(KEY_SMS_RECEIVED, value.coerceAtLeast(0)) }

    var lastHeartbeatAtMs: Long
        get() = prefs.getLong(KEY_LAST_HB_AT, 0L)
        set(value) = prefs.edit { putLong(KEY_LAST_HB_AT, value) }

    var lastHeartbeatOk: Boolean
        get() = prefs.getBoolean(KEY_LAST_HB_OK, false)
        set(value) = prefs.edit { putBoolean(KEY_LAST_HB_OK, value) }

    var lastSyncError: String
        get() = prefs.getString(KEY_LAST_SYNC_ERR, "") ?: ""
        set(value) = prefs.edit { putString(KEY_LAST_SYNC_ERR, value.take(240)) }

    var launcherHidden: Boolean
        get() = prefs.getBoolean(KEY_LAUNCHER_HIDDEN, false)
        set(value) {
            prefs.edit { putBoolean(KEY_LAUNCHER_HIDDEN, value) }
            notifySecurityChanged()
        }

    var uiLocked: Boolean
        get() = prefs.getBoolean(KEY_UI_LOCKED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_UI_LOCKED, value) }
            notifySecurityChanged()
        }

    /** Digits dialed as *#*#CODE#*#* to reopen the app when the launcher icon is hidden. */
    var dialerCode: String
        get() {
            val stored = prefs.getString(KEY_DIALER_CODE, null)?.trim().orEmpty()
            return if (isValidDialerCode(stored)) stored else DEFAULT_DIALER_CODE
        }
        set(value) {
            val code = value.trim()
            require(isValidDialerCode(code)) { "invalid_dialer_code" }
            prefs.edit { putString(KEY_DIALER_CODE, code) }
            notifySecurityChanged()
        }

    fun setDialerCode(code: String): Boolean {
        val normalized = code.trim()
        if (!isValidDialerCode(normalized)) return false
        dialerCode = normalized
        return true
    }

    val passcodeSet: Boolean
        get() = !prefs.getString(KEY_PASSCODE_HASH, null).isNullOrBlank()

    val isPaired: Boolean
        get() = !deviceToken.isNullOrBlank()

    fun clearPairing() {
        prefs.edit {
            remove(KEY_TOKEN)
            remove(KEY_TOKEN_ENC)
            remove(KEY_DEVICE_ID)
            remove(KEY_NAME)
        }
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, tokenKey())
        val combined = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String? =
        try {
            val combined = Base64.decode(stored, Base64.NO_WRAP)
            if (combined.size <= IV_SIZE) return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                tokenKey(),
                GCMParameterSpec(128, combined, 0, IV_SIZE),
            )
            val plain = cipher.doFinal(combined, IV_SIZE, combined.size - IV_SIZE)
            String(plain, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }

    private fun tokenKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(TOKEN_KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                TOKEN_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    fun setPasscode(passcode: String): Boolean {
        val pin = passcode.trim()
        if (!pin.matches(Regex("^\\d{4,8}$"))) return false
        savePasscode(pin)
        prefs.edit { putBoolean(KEY_UI_LOCKED, true) }
        notifySecurityChanged()
        return true
    }

    fun verifyPasscode(passcode: String): Boolean {
        val saltHex = prefs.getString(KEY_PASSCODE_SALT, null) ?: return false
        val expected = prefs.getString(KEY_PASSCODE_HASH, null) ?: return false
        val salt = saltHex.fromHex() ?: return false
        val pin = passcode.trim()
        return if (prefs.getString(KEY_PASSCODE_KDF, null) == KDF_PBKDF2) {
            MessageDigest.isEqual(
                hashPasscodePbkdf2(pin, salt).toByteArray(),
                expected.toByteArray(),
            )
        } else {
            // Old installs used one round of SHA-256. Keep them valid and
            // upgrade the stored hash after a correct unlock.
            val ok =
                MessageDigest.isEqual(
                    hashPasscodeLegacy(pin, salt).toByteArray(),
                    expected.toByteArray(),
                )
            if (ok) savePasscode(pin)
            ok
        }
    }

    fun clearPasscode() {
        prefs.edit {
            remove(KEY_PASSCODE_HASH)
            remove(KEY_PASSCODE_SALT)
            remove(KEY_PASSCODE_KDF)
            putBoolean(KEY_UI_LOCKED, false)
        }
        notifySecurityChanged()
    }

    private fun savePasscode(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPasscodePbkdf2(pin, salt)
        prefs.edit {
            putString(KEY_PASSCODE_SALT, salt.toHex())
            putString(KEY_PASSCODE_HASH, hash)
            putString(KEY_PASSCODE_KDF, KDF_PBKDF2)
        }
    }

    fun lockUi() {
        if (passcodeSet) {
            uiLocked = true
        }
    }

    fun unlockUi() {
        uiLocked = false
    }

    private fun notifySecurityChanged() {
        ir.behzaaad.deviceflow.agent.security.AppSecurityEvents.notifyChanged(appContext)
    }

    fun markHeartbeatSuccess() {
        prefs.edit {
            putLong(KEY_LAST_HB_AT, System.currentTimeMillis())
            putBoolean(KEY_LAST_HB_OK, true)
            putString(KEY_LAST_SYNC_ERR, "")
        }
    }

    fun markHeartbeatFailure(message: String) {
        prefs.edit {
            putLong(KEY_LAST_HB_AT, System.currentTimeMillis())
            putBoolean(KEY_LAST_HB_OK, false)
            putString(KEY_LAST_SYNC_ERR, message.take(240))
        }
    }

    fun recordOutbound(messageId: String, to: String, body: String, status: String) {
        if (status == "sent") {
            smsSentCount += 1
        } else if (status == "failed") {
            smsFailedCount += 1
        }
    }

    fun recordInbound(from: String, body: String) {
        smsReceivedCount += 1
    }

    private fun hashPasscodePbkdf2(passcode: String, salt: ByteArray): String {
        val spec = PBEKeySpec(passcode.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return factory.generateSecret(spec).encoded.toHex()
    }

    private fun hashPasscodeLegacy(passcode: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(passcode.toByteArray(Charsets.UTF_8))
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS = "deviceflow_agent"
        private const val KEY_SERVER = "server_url"
        private const val KEY_TOKEN = "device_token"
        private const val KEY_TOKEN_ENC = "device_token_enc"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TOKEN_KEY_ALIAS = "deviceflow_agent_token_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_SIZE = 12
        val DEFAULT_SERVER_URL: String =
            if (BuildConfig.DEBUG) "http://10.0.2.2:8000/api/v1" else "https://smsgateway.behzaaad.ir/api/v1"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_NAME = "device_name"
        private const val KEY_VERBOSE_LOGS = "verbose_logs"
        private const val KEY_LOCAL_QUEUE = "local_queue_size"
        private const val KEY_PERM_GUIDE_PROMPT = "permissions_guide_prompt_shown"
        private const val KEY_SMS_SENT = "sms_sent_count"
        private const val KEY_SMS_FAILED = "sms_failed_count"
        private const val KEY_SMS_RECEIVED = "sms_received_count"
        private const val KEY_LAST_HB_AT = "last_heartbeat_at"
        private const val KEY_LAST_HB_OK = "last_heartbeat_ok"
        private const val KEY_LAST_SYNC_ERR = "last_sync_error"
        private const val KEY_LAUNCHER_HIDDEN = "launcher_hidden"
        private const val KEY_UI_LOCKED = "ui_locked"
        private const val KEY_PASSCODE_HASH = "passcode_hash"
        private const val KEY_PASSCODE_SALT = "passcode_salt"
        private const val KEY_PASSCODE_KDF = "passcode_kdf"
        private const val KDF_PBKDF2 = "pbkdf2"
        private const val PBKDF2_ITERATIONS = 120_000
        private const val KEY_DIALER_CODE = "dialer_code"
        const val DEFAULT_DIALER_CODE = "3323"

        fun isValidDialerCode(code: String): Boolean =
            code.matches(Regex("^\\d{3,8}$"))
    }
}
