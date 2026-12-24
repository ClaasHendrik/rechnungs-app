package de.chc.rechnung.belege.bank

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.belege.BankLine
import de.chc.rechnung.belege.BelegeHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The payments removed on the page „Selbst hinzugefügt“ while its message shows (771). „Rückgängig“ brings back all of
 * them: after a removal the list moves up, so a second quick tap can hit the next payment. Kept outside the page because
 * the Belege app builds its screen anew when the phone is turned.
 */
class RemovedPayments : ViewModel() {
    /**
     * Compared by identity on purpose: the same payments removed again are a new message. [again]: „Rückgängig“ got no
     * answer, so the message waits, also when the page is left, until it works or the user closes it.
     */
    class Removed(val lines: List<BankLine>, val again: Boolean = false)
    /** [lineId] = the card it belongs to, null = the whole page. [calm] = nothing went wrong. */
    class Notice(val lineId: Long?, val text: String, val calm: Boolean = false)

    var removed by mutableStateOf<Removed?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    private val running = HashSet<Long>()

    fun remove(app: RechnungApp, line: BankLine) {
        if (!running.add(line.id)) return // the same card tapped twice
        viewModelScope.launch {
            try {
                val why = BankImport.remove(app, line)
                notice = why?.let { Notice(line.id, it) }
                if (why == null) removed = Removed(removed?.lines.orEmpty().filter { it.id != line.id } + line, removed?.again == true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notice = Notice(line.id, "Die Zahlung konnte nicht entfernt werden.")
            } finally {
                running -= line.id
            }
        }
    }

    /** Brings all of them back, each once. What gets no answer stays in the message for another try. */
    fun undo(app: RechnungApp) {
        val lines = removed?.lines ?: return
        removed = null
        viewModelScope.launch {
            var replaced = 0
            var why: String? = null
            val failed = mutableListOf<BankLine>()
            // In one go: closing the app halfway must not leave a part of them behind.
            withContext(Dispatchers.IO + NonCancellable) {
                for (line in lines) try {
                    if (!BankImport.putBack(app, line)) replaced++
                } catch (e: Exception) {
                    failed += line
                    why = BelegeHost.refusal(e) ?: "Rückgängig machen hat nicht geklappt. Bitte versuchen Sie es noch einmal."
                }
            }
            notice = why?.let { Notice(null, it) } ?: when (replaced) {
                0 -> null
                1 -> Notice(null, "Eine Zahlung wurde inzwischen neu eingelesen und ist schon da.", calm = true)
                else -> Notice(null, "$replaced Zahlungen wurden inzwischen neu eingelesen und sind schon da.", calm = true)
            }
            if (failed.isNotEmpty()) removed = Removed((failed + removed?.lines.orEmpty()).distinctBy { it.id }, again = true)
        }
    }

    /** The message is gone without „Rückgängig“: these stay removed. */
    fun done(shown: Removed) {
        if (removed !== shown) return
        removed = null
        if (shown.again) notice = null
    }

    /** The user left the page. */
    fun close() {
        if (removed?.again == true) return
        removed = null; notice = null
    }
}
