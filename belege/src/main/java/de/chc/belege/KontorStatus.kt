package de.chc.belege

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import de.chc.verbund.Verbund

/**
 * Is Kontor there for this Belege app? (design §3/§4, Claas 18.12.: without Kontor = read-only + „Kontor installieren“)
 * - [State.CONNECTED]: a Kontor signed with our key is installed and answers `contract`.
 * - [State.OTHER_VERSION]: Kontor is installed but does not answer (other key, or a build without the Verbund).
 * - [State.MISSING]: no Kontor at all.
 * Only CONNECTED allows new entries. Reading is always possible.
 */
object KontorStatus {
    enum class State { CONNECTED, OTHER_VERSION, MISSING }

    /** Overridable for tests (Robolectric has no second app). */
    @Volatile var probe: (Context) -> State = ::check

    fun check(context: Context): State {
        val trusted = Verbund.findSibling(context, Verbund.KONTOR_PACKAGES)
        if (trusted != null) {
            val answer: Bundle? = Verbund.call(context, trusted, Verbund.METHOD_CONTRACT)
            if (answer != null && answer.getInt(Verbund.KEY_CONTRACT, 0) >= 1) return State.CONNECTED
            return State.OTHER_VERSION
        }
        return if (Verbund.KONTOR_PACKAGES.any { Verbund.isInstalled(context, it) }) State.OTHER_VERSION else State.MISSING
    }

    /** Kontor's page in the Play Store app (the only „online“ step, and it is the Play Store's, not ours). */
    fun openPlayPage(context: Context) {
        val pkg = Verbund.KONTOR_PACKAGES.first()
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
