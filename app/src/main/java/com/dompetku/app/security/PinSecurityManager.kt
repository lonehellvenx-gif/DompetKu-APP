package com.dompetku.app.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

enum class PinMode(val wireKey: String) {
    NONE("none"),
    ACTIVE_6_DIGIT("active_6"),
    MIGRATE_LEGACY("migrate_legacy")
}

data class PinHashRecord(
    val saltHex: String,
    val hashHex: String,
    val iterations: Int,
    val algorithm: String,
    val pinLength: Int
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("saltHex", saltHex)
        put("hashHex", hashHex)
        put("iterations", iterations)
        put("algorithm", algorithm)
        put("pinLength", pinLength)
    }

    companion object {
        fun fromJson(obj: JSONObject?): PinHashRecord? {
            if (obj == null) return null
            val salt = obj.optString("saltHex", "")
            val hash = obj.optString("hashHex", "")
            if (salt.isBlank() || hash.isBlank()) return null
            return PinHashRecord(
                saltHex = salt,
                hashHex = hash,
                iterations = obj.optInt("iterations", PinCryptoEngine.DEFAULT_ITERATIONS),
                algorithm = obj.optString("algorithm", PinCryptoEngine.ALG_SHA256),
                pinLength = obj.optInt("pinLength", PinCryptoEngine.REQUIRED_PIN_LENGTH)
            )
        }
    }
}

data class PinLockoutState(
    val failedAttempts: Int = 0,
    val lockoutUntilEpochMs: Long = 0L
) {
    fun remainingLockoutSeconds(nowEpochMs: Long): Long {
        if (lockoutUntilEpochMs <= nowEpochMs) return 0L
        return ((lockoutUntilEpochMs - nowEpochMs) + 999L) / 1000L
    }

    fun isLockedOut(nowEpochMs: Long): Boolean = lockoutUntilEpochMs > nowEpochMs

    fun toJson(): JSONObject = JSONObject().apply {
        put("failedAttempts", failedAttempts)
        put("lockoutUntilEpochMs", lockoutUntilEpochMs)
    }

    companion object {
        fun fromJson(obj: JSONObject?): PinLockoutState {
            if (obj == null) return PinLockoutState()
            return PinLockoutState(
                failedAttempts = obj.optInt("failedAttempts", 0).coerceAtLeast(0),
                lockoutUntilEpochMs = obj.optLong("lockoutUntilEpochMs", 0L).coerceAtLeast(0L)
            )
        }
    }
}

sealed class PinVerifyResult {
    data class Verified(val requiresUpgradeTo6Digits: Boolean) : PinVerifyResult()
    data class WrongPin(
        val failedAttempts: Int,
        val lockoutSeconds: Long,
        val remainingBeforeLockout: Int
    ) : PinVerifyResult()
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult()
    object NotConfigured : PinVerifyResult()
}

/**
 * Pure, JVM-testable cryptographic PIN hashing, validation, and exponential-backoff lockout engine.
 * Never logs PIN values. Uses salted PBKDF2 and constant-time MessageDigest.isEqual verification.
 */
object PinCryptoEngine {
    const val REQUIRED_PIN_LENGTH = 6
    const val LEGACY_MIN_LENGTH = 4
    const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    const val SALT_BYTES = 16
    const val HASH_BITS = 256
    const val DEFAULT_ITERATIONS = 120_000
    const val ALG_SHA256 = "PBKDF2WithHmacSHA256"
    const val ALG_SHA1_FALLBACK = "PBKDF2WithHmacSHA1"

    private val secureRandom = SecureRandom()

    fun isValidSixDigitPin(pin: String): Boolean {
        if (pin.length != REQUIRED_PIN_LENGTH) return false
        return pin.all { it in '0'..'9' }
    }

    fun isValidLegacyPin(pin: String): Boolean {
        if (pin.length !in LEGACY_MIN_LENGTH until REQUIRED_PIN_LENGTH) return false
        return pin.all { it in '0'..'9' }
    }

    fun hashPin(
        pin: String,
        iterations: Int = DEFAULT_ITERATIONS,
        saltOverride: ByteArray? = null
    ): PinHashRecord {
        val salt = saltOverride?.copyOf() ?: ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val (alg, derived) = deriveKey(pin, salt, iterations, preferredAlg = ALG_SHA256)
        return PinHashRecord(
            saltHex = bytesToHex(salt),
            hashHex = bytesToHex(derived),
            iterations = iterations,
            algorithm = alg,
            pinLength = pin.length
        )
    }

    fun verifyPinConstantTime(pin: String, record: PinHashRecord): Boolean {
        val salt = hexToBytes(record.saltHex) ?: return false
        val expected = hexToBytes(record.hashHex) ?: return false
        val (_, candidate) = deriveKey(pin, salt, record.iterations, preferredAlg = record.algorithm)
        return MessageDigest.isEqual(expected, candidate)
    }

    /**
     * Exponential backoff lockout schedule:
     * Attempts 1..4 -> 0s
     * Attempt 5     -> 30s
     * Attempt 6     -> 60s
     * Attempt 7     -> 120s (2 min)
     * Attempt 8     -> 300s (5 min)
     * Attempt 9+    -> 900s (15 min)
     */
    fun lockoutDurationSeconds(failedAttempts: Int): Long {
        return when {
            failedAttempts < MAX_ATTEMPTS_BEFORE_LOCKOUT -> 0L
            failedAttempts == 5 -> 30L
            failedAttempts == 6 -> 60L
            failedAttempts == 7 -> 120L
            failedAttempts == 8 -> 300L
            else -> 900L
        }
    }

    fun recordFailure(current: PinLockoutState, nowEpochMs: Long): PinLockoutState {
        val nextAttempts = current.failedAttempts + 1
        val lockSec = lockoutDurationSeconds(nextAttempts)
        val lockUntil = if (lockSec > 0L) nowEpochMs + lockSec * 1000L else 0L
        return PinLockoutState(failedAttempts = nextAttempts, lockoutUntilEpochMs = lockUntil)
    }

    private fun deriveKey(
        pin: String,
        salt: ByteArray,
        iterations: Int,
        preferredAlg: String
    ): Pair<String, ByteArray> {
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, HASH_BITS)
        try {
            val factory = try {
                SecretKeyFactory.getInstance(preferredAlg) to preferredAlg
            } catch (_: Exception) {
                SecretKeyFactory.getInstance(ALG_SHA1_FALLBACK) to ALG_SHA1_FALLBACK
            }
            val encoded = factory.first.generateSecret(spec).encoded
            return factory.second to encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Storage abstraction so PinSecurityService can be 100% unit-tested on JVM without Robolectric.
 */
interface SecurePinStorage {
    fun readRecordJson(): String?
    fun writeRecordJson(json: String)
    fun clearAll()
}

/**
 * Android Keystore AES-256-GCM backed storage over private SharedPreferences.
 * Encrypts the salted PBKDF2 hash record and lockout state before persisting to disk.
 */
class AndroidKeystorePinStorage(context: Context) : SecurePinStorage {

    companion object {
        private const val PREFS_NAME = "dompetku_secure_pin_prefs"
        private const val KEY_BLOB = "encrypted_pin_blob_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "dompetku_pin_aes_gcm_key_v1"
        private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun readRecordJson(): String? {
        val encoded = prefs.getString(KEY_BLOB, null) ?: return null
        return try {
            val raw = Base64.decode(encoded, Base64.NO_WRAP)
            if (raw.size < 13) return null
            val iv = raw.copyOfRange(0, 12)
            val cipherBytes = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    override fun writeRecordJson(json: String) {
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv // 12 bytes generated by Keystore provider
        val cipherBytes = cipher.doFinal(json.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        prefs.edit().putString(KEY_BLOB, Base64.encodeToString(combined, Base64.NO_WRAP)).apply()
    }

    override fun clearAll() {
        prefs.edit().remove(KEY_BLOB).apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val specBuilder = KeyGenParameterSpec.Builder(
            MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            specBuilder.setUnlockedDeviceRequired(false)
        }
        generator.init(specBuilder.build())
        return generator.generateKey()
    }
}

/**
 * Coordinates 6-digit PIN lifecycle:
 * - Setup / Change / Disable
 * - Constant-time verification with persisted exponential backoff lockout
 * - One-time migration from legacy 4-digit PIN (verify old once, then force new 6-digit creation)
 */
class PinSecurityManager(
    private val storage: SecurePinStorage,
    private val clock: Clock = Clock.systemUTC(),
    private val hashIterations: Int = PinCryptoEngine.DEFAULT_ITERATIONS
) {
    private data class PersistedEnvelope(
        val activeRecord: PinHashRecord? = null,
        val legacyRecord: PinHashRecord? = null,
        val lockout: PinLockoutState = PinLockoutState(),
        val flagSecureEnabled: Boolean = false
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            if (activeRecord != null) put("activeRecord", activeRecord.toJson())
            if (legacyRecord != null) put("legacyRecord", legacyRecord.toJson())
            put("lockout", lockout.toJson())
            put("flagSecureEnabled", flagSecureEnabled)
        }

        companion object {
            fun fromJson(raw: String?): PersistedEnvelope {
                if (raw.isNullOrBlank()) return PersistedEnvelope()
                return try {
                    val obj = JSONObject(raw)
                    PersistedEnvelope(
                        activeRecord = PinHashRecord.fromJson(obj.optJSONObject("activeRecord")),
                        legacyRecord = PinHashRecord.fromJson(obj.optJSONObject("legacyRecord")),
                        lockout = PinLockoutState.fromJson(obj.optJSONObject("lockout")),
                        flagSecureEnabled = obj.optBoolean("flagSecureEnabled", false)
                    )
                } catch (_: Exception) {
                    PersistedEnvelope()
                }
            }
        }
    }

    private fun load(): PersistedEnvelope = PersistedEnvelope.fromJson(storage.readRecordJson())
    private fun save(env: PersistedEnvelope) = storage.writeRecordJson(env.toJson().toString())

    fun getMode(): PinMode {
        val env = load()
        return when {
            env.activeRecord != null -> PinMode.ACTIVE_6_DIGIT
            env.legacyRecord != null -> PinMode.MIGRATE_LEGACY
            else -> PinMode.NONE
        }
    }

    fun getLegacyPinLength(): Int = load().legacyRecord?.pinLength ?: PinCryptoEngine.LEGACY_MIN_LENGTH

    fun isFlagSecureEnabled(): Boolean = load().flagSecureEnabled

    fun setFlagSecureEnabled(enabled: Boolean) {
        val env = load()
        save(env.copy(flagSecureEnabled = enabled))
    }

    fun getStatusJson(): JSONObject {
        val env = load()
        val now = clock.millis()
        val mode = when {
            env.activeRecord != null -> PinMode.ACTIVE_6_DIGIT
            env.legacyRecord != null -> PinMode.MIGRATE_LEGACY
            else -> PinMode.NONE
        }
        return JSONObject().apply {
            put("mode", mode.wireKey)
            put("requiredLength", if (mode == PinMode.MIGRATE_LEGACY) (env.legacyRecord?.pinLength ?: 4) else PinCryptoEngine.REQUIRED_PIN_LENGTH)
            put("failedAttempts", env.lockout.failedAttempts)
            put("lockoutRemainingSeconds", env.lockout.remainingLockoutSeconds(now))
            put("flagSecureEnabled", env.flagSecureEnabled)
        }
    }

    /**
     * Stages an existing plaintext legacy shorter PIN (e.g. 4 digits from v1/v2 localStorage)
     * as a salted PBKDF2 hash so plaintext can be erased immediately.
     * Does NOT auto-pad: user must verify old PIN once and create a new 6-digit PIN.
     */
    fun stageLegacyPinIfNeeded(legacyPlaintextPin: String): Boolean {
        val trimmed = legacyPlaintextPin.trim()
        if (!PinCryptoEngine.isValidLegacyPin(trimmed)) return false
        val env = load()
        if (env.activeRecord != null || env.legacyRecord != null) return false
        val hashed = PinCryptoEngine.hashPin(trimmed, iterations = hashIterations)
        save(env.copy(legacyRecord = hashed, flagSecureEnabled = true))
        return true
    }

    /**
     * Sets a brand-new 6-digit PIN (or completes migration from a legacy PIN).
     * Rejects anything that is not exactly 6 ASCII digits.
     */
    fun setNewSixDigitPin(pin: String): Boolean {
        if (!PinCryptoEngine.isValidSixDigitPin(pin)) return false
        val env = load()
        val hashed = PinCryptoEngine.hashPin(pin, iterations = hashIterations)
        save(
            env.copy(
                activeRecord = hashed,
                legacyRecord = null,
                lockout = PinLockoutState(),
                flagSecureEnabled = true
            )
        )
        return true
    }

    fun verify(candidatePin: String): PinVerifyResult {
        val env = load()
        val now = clock.millis()
        val targetRecord = env.activeRecord ?: env.legacyRecord ?: return PinVerifyResult.NotConfigured

        if (env.lockout.isLockedOut(now)) {
            return PinVerifyResult.LockedOut(env.lockout.remainingLockoutSeconds(now))
        }

        val matches = PinCryptoEngine.verifyPinConstantTime(candidatePin, targetRecord)
        return if (matches) {
            save(env.copy(lockout = PinLockoutState()))
            PinVerifyResult.Verified(requiresUpgradeTo6Digits = (env.activeRecord == null && env.legacyRecord != null))
        } else {
            val nextLockout = PinCryptoEngine.recordFailure(env.lockout, now)
            save(env.copy(lockout = nextLockout))
            val remainingBefore = (PinCryptoEngine.MAX_ATTEMPTS_BEFORE_LOCKOUT - nextLockout.failedAttempts).coerceAtLeast(0)
            PinVerifyResult.WrongPin(
                failedAttempts = nextLockout.failedAttempts,
                lockoutSeconds = nextLockout.remainingLockoutSeconds(now),
                remainingBeforeLockout = remainingBefore
            )
        }
    }

    /**
     * Disables PIN only after verifying the current PIN (or after OS device-credential recovery).
     */
    fun disablePin(verifiedByDeviceCredential: Boolean = false, currentPin: String = ""): Boolean {
        if (!verifiedByDeviceCredential) {
            val res = verify(currentPin)
            if (res !is PinVerifyResult.Verified) return false
        }
        val env = load()
        save(
            env.copy(
                activeRecord = null,
                legacyRecord = null,
                lockout = PinLockoutState()
            )
        )
        return true
    }

    fun resetAfterDeviceCredentialUnlock() {
        val env = load()
        save(env.copy(activeRecord = null, legacyRecord = null, lockout = PinLockoutState()))
    }
}
