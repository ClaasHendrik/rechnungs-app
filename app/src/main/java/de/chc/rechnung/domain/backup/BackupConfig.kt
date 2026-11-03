package de.chc.rechnung.domain.backup

import android.content.Context
import android.net.Uri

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

    fun setTarget(kind: TargetKind, uri: Uri, label: String) {
        prefs.edit().putString("targetKind", kind.name).putString("targetUri", uri.toString())
            .putString("targetLabel", label).remove("lastHash").remove("lastError").apply()
    }

    fun clearTarget() {
        prefs.edit().remove("targetKind").remove("targetUri").remove("targetLabel").remove("lastError").apply()
    }

    /** Null = backups are written unencrypted (plain ZIP). */
    var password: String?
        get() = prefs.getString("password", null)?.takeIf { it.isNotEmpty() }
        set(v) = prefs.edit().putString("password", v).remove("lastHash").apply()

    /** Fingerprint of the data at the last successful backup (see BackupArchive.fingerprint). */
    val lastHash: String? get() = prefs.getString("lastHash", null)
    val lastSuccessAt: Long get() = prefs.getLong("lastSuccessAt", 0L)
    val lastFileName: String get() = prefs.getString("lastFileName", "").orEmpty()
    val lastError: String? get() = prefs.getString("lastError", null)
    val lastAttemptAt: Long get() = prefs.getLong("lastAttemptAt", 0L)

    fun recordSuccess(hash: String, at: Long, fileName: String) {
        prefs.edit().putString("lastHash", hash).putLong("lastSuccessAt", at).putLong("lastAttemptAt", at)
            .putString("lastFileName", fileName).remove("lastError").apply()
    }

    fun recordUnchanged(at: Long) {
        prefs.edit().putLong("lastAttemptAt", at).remove("lastError").apply()
    }

    fun recordError(message: String, at: Long) {
        prefs.edit().putString("lastError", message).putLong("lastAttemptAt", at).apply()
    }

    companion object {
        const val PREFS_NAME = "backup_config"
    }
}
