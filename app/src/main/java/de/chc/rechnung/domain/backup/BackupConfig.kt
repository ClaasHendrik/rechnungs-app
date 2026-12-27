package de.chc.rechnung.domain.backup

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Where and how the automatic backup is written. Kept in its own small
 * SharedPreferences file ("backup_config") that is deliberately excluded from
 * backups and from Android's cloud backup: the folder permission belongs to
 * this one device, and the password must not travel inside the very backups
 * it protects.
 */
class BackupConfig(context: Context) {

    enum class TargetKind { FOLDER, FILE }

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var targetKind: TargetKind?
        get() = prefs.getString("targetKind", null)?.let { runCatching { TargetKind.valueOf(it) }.getOrNull() }
        private set(v) = prefs.edit().putString("targetKind", v?.name).apply()

    val targetUri: Uri? get() = prefs.getString("targetUri", null)?.let(Uri::parse)
    val targetLabel: String get() = prefs.getString("targetLabel", "").orEmpty()

    /**
     * Counts every change of password or target. A run that began before such a change must not say at its end that all is
     * up to date: its copy has the old password or lies in the old place ([recordSuccess]).
     */
    val setupVersion: Int get() = prefs.getInt("setupVersion", 0)
    /** One step with the check in [recordSuccess], without waiting for a running backup. */
    private fun changeSetup(change: SharedPreferences.Editor.() -> Unit) = synchronized(SETUP) {
        prefs.edit().apply(change).putInt("setupVersion", setupVersion + 1).apply()
    }

    fun setTarget(kind: TargetKind, uri: Uri, label: String) = changeSetup {
        noteWhereSaved()
        putString("targetKind", kind.name).putString("targetUri", uri.toString())
            .putString("targetLabel", label).remove("lastHash").remove("lastError")
    }

    fun clearTarget() = changeSetup {
        noteWhereSaved()
        remove("targetKind").remove("targetUri").remove("targetLabel").remove("lastError")
    }

    /** Up to 771 nobody noted where the last copy went: it was the target of that time. Must happen before the target changes. */
    private fun SharedPreferences.Editor.noteWhereSaved() {
        if (lastSuccessAt > 0 && !prefs.contains("savedTo")) putString("savedTo", prefs.getString("targetUri", "").orEmpty())
    }

    /** There is a target, but the last copy went somewhere else or the first one there has failed. Then the page must not name its date. */
    val nothingAtTarget: Boolean get() {
        val target = prefs.getString("targetUri", null) ?: return false
        return if (prefs.contains("savedTo")) prefs.getString("savedTo", "") != target else false
    }

    /** The target is a place Android itself offers: the storage of the device, a memory card, a stick. No app uploads it from there. */
    val onThisDevice: Boolean get() = targetUri?.let { it.scheme != "content" || it.authority.orEmpty().startsWith("com.android.") } ?: false

    /**
     * Null = backups are written unencrypted (plain ZIP). M2 (pre-launch audit): stored
     * encrypted at rest under a key held in the Android Keystore, never as plain text in
     * SharedPreferences - see [BackupPasswordCrypto]. This only protects the password
     * while it sits on this device; it is unrelated to the PBKDF2-derived key that
     * encrypts the backup *files* themselves (see BackupArchive).
     */
    /**
     * 727 (review H4): a password was set but can no longer be read (lost Keystore key). Backups then **fail closed**:
     * nothing is written to the external target until the user sets the password again (see BackupService.run).
     */
    val passwordUnreadable: Boolean
        get() = prefs.getString("password_enc", null)?.let { runCatching { BackupPasswordCrypto.decrypt(it) }.isFailure } ?: false

    var password: String?
        get() {
            prefs.getString("password_enc", null)?.let {
                // A corrupted/lost Keystore key is extremely rare on a real device (the
                // SharedPreferences file itself is excluded from any OS-level device backup,
                // see the class doc), but decrypt() must never crash this read - it runs
                // inside plain Composable property reads with no try/catch around them. 727 (H4):
                // BackupService checks [passwordUnreadable] first and writes nothing to the
                // external target in that case (fail closed).
                return try { BackupPasswordCrypto.decrypt(it) } catch (e: Exception) { null }
            }
            // Migration: versions before the pre-launch audit stored the password in plain
            // text. Move it behind Keystore encryption on first read; leave lastHash/the
            // success bookkeeping untouched, since nothing about the backup itself changed.
            val legacy = prefs.getString("password", null)?.takeIf { it.isNotEmpty() } ?: return null
            prefs.edit().remove("password").putString("password_enc", BackupPasswordCrypto.encrypt(legacy)).apply()
            return legacy
        }
        set(v) {
            val encrypted = if (v.isNullOrEmpty()) null else BackupPasswordCrypto.encrypt(v)
            changeSetup { remove("password").remove("lastHash").putString("password_enc", encrypted) }
        }

    /** The data at the last successful backup as one value (see [BackupCompare]); null: the next run writes in any case. */
    val lastHash: String? get() = prefs.getString("lastHash", null)
    internal val last: LastBackup get() =
        LastBackup(lastHash, lastFileName, prefs.getLong("lastSize", -1L), prefs.getString("lastTargetFile", null)?.let(Uri::parse), lastSuccessAt)

    /** Before anything is written: if the run breaks off, even with the app closed, the next one must not say „nothing has changed“. */
    fun forgetComparison() { prefs.edit().remove("lastHash").commit() }
    val lastSuccessAt: Long get() = prefs.getLong("lastSuccessAt", 0L)
    val lastFileName: String get() = prefs.getString("lastFileName", "").orEmpty()
    val lastError: String? get() = prefs.getString("lastError", null)
    val lastAttemptAt: Long get() = prefs.getLong("lastAttemptAt", 0L)

    /** Last run that ended without an error – a new backup or "nothing changed" (721: missed-backup warning). */
    val lastOkAt: Long get() = prefs.getLong("lastOkAt", 0L).takeIf { it > 0 } ?: lastSuccessAt

    /** [savedTo]: the target this copy was written to, null = only on the device. [startedWith]: [setupVersion] when the run began. */
    fun recordSuccess(hash: String?, at: Long, fileName: String, size: Long = -1L, targetFile: Uri? = null, savedTo: Uri? = targetUri, startedWith: Int = setupVersion) = synchronized(SETUP) {
        prefs.edit().putString("lastHash", hash.takeIf { startedWith == setupVersion }).putLong("lastSize", size).putString("savedTo", savedTo?.toString().orEmpty()).putString("lastTargetFile", targetFile?.toString()).putLong("lastSuccessAt", at).putLong("lastAttemptAt", at)
            .putLong("lastOkAt", at).putString("lastFileName", fileName).remove("lastError").apply()
    }

    fun recordUnchanged(at: Long) {
        prefs.edit().putLong("lastAttemptAt", at).putLong("lastOkAt", at).remove("lastError").apply()
    }

    // ------------------------------------------------- schedule (721, Claas 07.12.2026)

    /** How often the automatic backup runs. */
    enum class Frequency(val label: String) {
        DAILY("Täglich"),
        WEEKLY("Wöchentlich"),
        /** Daily as well, plus right after every finished invoice. */
        AFTER_INVOICE("Täglich und nach jeder abgeschlossenen Rechnung")
    }

    var frequency: Frequency
        get() = prefs.getString("frequency", null)?.let { runCatching { Frequency.valueOf(it) }.getOrNull() } ?: Frequency.DAILY
        set(v) = prefs.edit().putString("frequency", v.name).putLong("scheduleSince", System.currentTimeMillis()).apply()

    /** Local hour of day (0–23) the backup runs around. Android may run it somewhat later. */
    var hour: Int
        get() = prefs.getInt("hour", DEFAULT_HOUR).coerceIn(0, 23)
        set(v) = prefs.edit().putInt("hour", v.coerceIn(0, 23)).putLong("scheduleSince", System.currentTimeMillis()).apply()

    /** Weekday for [Frequency.WEEKLY], 1 = Monday … 7 = Sunday. */
    var weekday: Int
        get() = prefs.getInt("weekday", 5).coerceIn(1, 7)
        set(v) = prefs.edit().putInt("weekday", v.coerceIn(1, 7)).putLong("scheduleSince", System.currentTimeMillis()).apply()

    /** When the current schedule was set (or first seen) – the missed-backup check does not count time before it. */
    val scheduleSince: Long get() {
        val v = prefs.getLong("scheduleSince", 0L)
        if (v > 0) return v
        val now = System.currentTimeMillis()
        prefs.edit().putLong("scheduleSince", now).apply()
        return now
    }

    // ------------------------------------------------- setup wizard (722, D-9)

    /** Provider chosen in the setup wizard ([de.chc.rechnung.ui.screens.BackupProvider] name), for texts and "open app". */
    var provider: String?
        get() = prefs.getString("provider", null)
        set(v) = prefs.edit().putString("provider", v).apply()

    /** When the user answered "Ja, ich sehe sie" at the end of the wizard; 0 = never. */
    var setupConfirmedAt: Long
        get() = prefs.getLong("setupConfirmedAt", 0L)
        set(v) = prefs.edit().putLong("setupConfirmedAt", v).apply()

    fun recordError(message: String, at: Long) {
        prefs.edit().remove("lastHash").putString("lastError", message).putLong("lastAttemptAt", at).apply()
    }

    companion object {
        const val PREFS_NAME = "backup_config"
        private val SETUP = Any()
        const val DEFAULT_HOUR = 21
    }
}

/**
 * Encrypts the stored backup password at rest with an AES key held in the
 * Android Keystore (M2, pre-launch audit): non-exportable, generated once and
 * reused, so the password never sits in SharedPreferences as plain text. No
 * user authentication is required to use the key, since the daily background
 * backup must be able to read it without the user present.
 */
private object BackupPasswordCrypto {
    private const val KEY_ALIAS = "rechnung_backup_password_key"
    private const val IV_LEN = 12

    // Only used when the "AndroidKeyStore" provider itself cannot be reached at all - which
    // never happens on a real device (the OS registers it since API 18, well below this
    // app's minSdk 26), only in a plain-JVM test runtime (these Robolectric unit tests have
    // no hardware-backed keystore). Kept in memory only, for the life of this process, so
    // encrypt()/decrypt() still round-trip correctly there without touching real Keystore APIs.
    private val fallbackKey: SecretKey by lazy { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }

    // 727 (review H4): the in-memory key only in the Robolectric test runtime. On a device a Keystore failure is an
    // error (setting the password fails visibly) instead of a key that is lost when the process ends.
    private val isTestRuntime: Boolean get() = android.os.Build.FINGERPRINT == "robolectric"

    private fun secretKey(): SecretKey = try {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generator.generateKey()
        }
    } catch (e: Exception) {
        if (isTestRuntime) fallbackKey else throw e
    }

    fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + ciphertext, Base64.NO_WRAP)
    }

    fun decrypt(stored: String): String {
        val bytes = Base64.decode(stored, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, bytes, 0, IV_LEN))
        }
        return String(cipher.doFinal(bytes, IV_LEN, bytes.size - IV_LEN), Charsets.UTF_8)
    }
}
