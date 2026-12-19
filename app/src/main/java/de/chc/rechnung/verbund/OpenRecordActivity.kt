package de.chc.rechnung.verbund

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import de.chc.rechnung.MainActivity
import de.chc.rechnung.RechnungApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import de.chc.verbund.KontorZeitenContract as C

/**
 * „Öffnen“ from a sibling app (Zeiten: the invoice of a time entry, the project's offer or order; Einkauf: a supplier invoice). Only apps signed
 * with our key reach it (manifest permission). The record must exist; otherwise Kontor simply opens as usual.
 * The request is handed to the running UI through [pending], which RechnungAppRoot turns into a navigation.
 */
class OpenRecordActivity : Activity() {
    companion object {
        /** kind + id waiting for the UI (null = nothing). */
        val pending = MutableStateFlow<Pair<String, Long>?>(null)

        /** True if [kind]/[id] names a record that exists in Kontor. */
        fun exists(app: RechnungApp, kind: String?, id: Long): Boolean = id > 0 && runBlocking {
            when (kind) {
                C.KIND_INVOICE -> app.database.invoiceDao().getById(id) != null
                C.KIND_OFFER -> app.database.offerDao().getById(id) != null
                C.KIND_ORDER -> app.database.orderDao().getById(id) != null
                C.KIND_RECEIVED_INVOICE -> app.database.receivedInvoiceDao().getById(id) != null
                else -> false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = intent?.getStringExtra(C.EXTRA_KIND)
        val id = intent?.getLongExtra(C.EXTRA_ID, 0L) ?: 0L
        // The database check runs off the main thread (Z 05:34); Kontor opens right away, the record follows when checked.
        val app = application as RechnungApp
        Thread { if (runCatching { exists(app, kind, id) }.getOrDefault(false)) pending.value = kind!! to id }.start()
        // Storyboard proposal 2 (Claas 19.12.2026): Kontor opens in the calling app's task, so Back returns there.
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        finish()
    }
}
