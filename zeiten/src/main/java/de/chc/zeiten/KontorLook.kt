package de.chc.zeiten

import android.content.Context
import de.chc.rechnung.data.KontorData
import de.chc.rechnung.ui.theme.DarkChoice
import de.chc.rechnung.ui.theme.FontChoice
import de.chc.rechnung.ui.theme.StyleChoice

/**
 * The Zeiten app looks like the user's Kontor (M #34/#37): Kontor answers `ui.look` (Z's KontorLookContract, same keys
 * as the theme reads) with one string per key. Without Kontor the defaults (Nordlicht II, system dark mode, standard font).
 */
object KontorLook {
    /** Same method name as Kontor's KontorLookContract.METHOD (that object lives in Kontor's Belege code). */
    const val METHOD = "ui.look"

    /** Key → default, exactly as the theme reads them. */
    val CHOICES: Map<String, String> get() = mapOf(
        StyleChoice.KEY to StyleChoice.DEFAULT,
        DarkChoice.KEY to DarkChoice.SYSTEM,
        FontChoice.KEY to FontChoice.STANDARD,
    )

    /** Kontor's look as key → value, or null if Kontor does not answer. */
    fun fromKontor(context: Context): Map<String, String>? =
        runCatching { KontorData.call(context, METHOD, null, null) }.getOrNull()?.let { b -> CHOICES.mapValues { (k, d) -> b.getString(k) ?: d } }
}
