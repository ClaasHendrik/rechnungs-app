package de.chc.zeiten

import android.content.Context
import de.chc.verbund.KontorConnection

/** Is Kontor there for this app? The shared check ([KontorConnection]), replaceable in tests (Robolectric has no second app). */
object KontorStatus {
    @Volatile var probe: (Context) -> KontorConnection.State = ::check
    fun check(context: Context): KontorConnection.State = KontorConnection.check(context)
}
