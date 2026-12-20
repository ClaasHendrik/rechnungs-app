package de.chc.scanner.core

import android.content.Context
import de.chc.verbund.KontorClient
import de.chc.verbund.KontorKontakteContract as K
import de.chc.verbund.Verbund

/**
 * Asks Kontor which customer/supplier a scanned name and address belong to (M #48.2). Kontor owns the data and the
 * matching; without Kontor (or with an older one) there is simply no suggestion – never an error.
 */
interface Matching {
    /** Null = Kontor missing or too old (no card at all); empty = asked, nothing fits. */
    suspend fun match(q: K.Query): List<K.Candidate>?
    suspend fun supplement(s: K.Supplement): K.Answer<K.Candidate>

    class Kontor(private val context: Context) : Matching {
        override suspend fun match(q: K.Query): List<K.Candidate>? {
            val pkg = KontorClient.kontorPackage(context) ?: return null
            val b = Verbund.call(context, pkg, K.MATCH, K.queryJson(q)) ?: return null
            return K.candidates(K.json(b))
        }
        override suspend fun supplement(s: K.Supplement): K.Answer<K.Candidate> {
            val pkg = KontorClient.kontorPackage(context) ?: return K.Answer(null, "Kontor ist auf diesem Gerät nicht installiert.")
            return K.answer(K.json(Verbund.call(context, pkg, K.SUPPLEMENT, K.supplementJson(s))))
        }
    }
}
