package de.chc.rechnung.pakete

import android.content.Context

/**
 * Interface rule 3 (docs/ui-rules.md): unfinished input comes back. The answers given so far in a package setup are
 * kept per package until the package is applied or the user chooses „Neu beginnen“. Device-local on purpose: an
 * unfinished setup is not business data, so it is not part of backups.
 */
object PaketEntwurf {
    private const val PREFS = "pakete_entwurf"

    fun load(context: Context, packageId: String): Antworten? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(packageId, null)
            ?.let { PaketInstaller.decodeAnswers(it) }?.takeIf { it.isNotEmpty() }

    fun save(context: Context, packageId: String, answers: Antworten) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(packageId, PaketInstaller.encodeAnswers(answers)).apply()
    }

    fun clear(context: Context, packageId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(packageId).apply()
    }
}
