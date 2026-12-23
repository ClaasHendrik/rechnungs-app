package de.chc.rechnung.ausgang

import de.chc.rechnung.ausgang.OutgoingMatch.Doc
import de.chc.rechnung.ausgang.OutgoingMatch.Kind
import de.chc.rechnung.ausgang.OutgoingMatch.Payment
import de.chc.rechnung.ausgang.OutgoingMatch.Result
import de.chc.rechnung.ausgang.OutgoingMatch.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Matching rules for outgoing payments. TEST data only. */
class OutgoingMatchTest {
    private val day = LocalDate.of(2026, 12, 15)

    private fun pay(cents: Long, payee: String = "", ref: String = "", iban: String = "", id: Long = 1, date: LocalDate = day) =
        Payment(id, date, cents, payee, iban, ref)
    private fun invoice(id: Long, cents: Long, party: String = "TEST Holzhof Eiche GmbH", number: String = "", daysBefore: Long = 10, paid: Long = 0, ibans: Set<String> = emptySet(), ok: Boolean = true) =
        Doc(Kind.RECEIVED_INVOICE, id, party, number, day.minusDays(daysBefore), cents, paid, ibans, ok)
    private fun receipt(id: Long, cents: Long, party: String = "TEST Tankstelle Birkenweg", number: String = "", daysBefore: Long = 2) =
        Doc(Kind.EXPENSE, id, party, number, day.minusDays(daysBefore), cents)

    private fun one(p: Payment, vararg docs: Doc): Result = OutgoingMatch.suggestAll(listOf(p), docs.toList()).getValue(p.id)
    private fun assertSuggests(id: Long, rule: Rule, r: Result) {
        assertTrue("no suggestion: $r", r is Result.Suggestion)
        r as Result.Suggestion
        assertEquals(id, r.doc.id); assertEquals(rule, r.rule)
    }

    // ---- number

    @Test fun numberSurvivesTheBanksSpacing() {
        assertTrue(OutgoingMatch.namesNumber("Rechnung RE-2026 0815 vom 05.12.2026", "RE 2026-0815"))
        assertTrue(OutgoingMatch.namesNumber("RG.NR.4711/26,KD 99", "4711-26"))
        assertTrue(OutgoingMatch.namesNumber("Nr 1234 05.12.2026", "1234"))
        assertTrue(OutgoingMatch.namesNumber("RE1234", "1234"))
    }

    @Test fun numberInsideALongerOneIsNotNamed() {
        assertFalse(OutgoingMatch.namesNumber("Kunde 912345", "1234"))
        assertFalse(OutgoingMatch.namesNumber("Kunde 12345", "1234"))
        assertFalse(OutgoingMatch.namesNumber("XRE1234", "RE1234"))
        assertFalse(OutgoingMatch.namesNumber("Rechnung 12", "12"))
        assertFalse(OutgoingMatch.namesNumber("Rechnung", "Rechnung"))
        assertFalse(OutgoingMatch.namesNumber("Rechnung", ""))
    }

    @Test fun signsInANumberAreSeparatorsNotAPattern() {
        assertTrue(OutgoingMatch.namesNumber("RE (1234", "RE.*1234)("))
        assertFalse(OutgoingMatch.namesNumber("RE XX 1234", "RE.*1234)("))
    }

    @Test fun ruleA_numberAndAmount() {
        val r = one(pay(11900, ref = "RE 2026-0815"), invoice(1, 11900, number = "2026-0815"), invoice(2, 11900, number = "2026-0816"))
        assertSuggests(1, Rule.NUMBER_AND_AMOUNT, r)
    }

    @Test fun ruleB_partPaymentThenTheRest() {
        val whole = invoice(1, 50000, number = "2026-0815")
        assertSuggests(1, Rule.NUMBER_ONLY, one(pay(30000, ref = "2026-0815"), whole))
        // The rest is compared with what is still open, not with the total.
        assertSuggests(1, Rule.NUMBER_AND_AMOUNT, one(pay(20000, ref = "2026-0815"), whole.copy(paidCents = 30000)))
    }

    @Test fun ruleB_shortNumberNeedsTheName() {
        val d = invoice(1, 50000, number = "2026")
        assertEquals(Result.None, one(pay(4200, payee = "TEST Stadtwerke", ref = "Abschlag 12 2026"), d))
        assertSuggests(1, Rule.NUMBER_ONLY, one(pay(4200, payee = "TEST Holzhof Eiche", ref = "2026"), d))
    }

    @Test fun sameNumberFromTwoSuppliers_theNameDecides() {
        val a = invoice(1, 11900, "TEST Holzhof Eiche", "100200"); val b = invoice(2, 11900, "TEST Maschinen Ahorn", "100200")
        assertSuggests(2, Rule.NUMBER_AND_AMOUNT, one(pay(11900, "Ahorn Maschinen", "100200"), a, b))
        assertTrue(one(pay(11900, "TEST Unbekannt", "100200"), a, b) is Result.Several)
    }

    @Test fun exactNumberWinsOverSameAmountElsewhere() {
        val r = one(pay(11900, "TEST Holzhof Eiche", "2026-0815"), invoice(1, 11900, daysBefore = 1), invoice(2, 11900, "TEST Ahorn", "2026-0815"))
        assertSuggests(2, Rule.NUMBER_AND_AMOUNT, r)
    }

    // ---- amount and name

    @Test fun ruleC_nameInPayeeOrReference() {
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(11900, "HOLZHOF EICHE GMBH"), invoice(1, 11900)))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, "VISA DEBITKARTE", "BIRKENWEG//BERLIN/DE"), receipt(1, 6050)))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, "Muehlenbeck KG"), receipt(1, 6050, "TEST Mühlenbeck", daysBefore = 30)))
    }

    @Test fun ruleC_generalWordsProveNothing() {
        val d = receipt(1, 6050, "TEST Tankstelle Birkenweg GmbH", daysBefore = 30)
        assertEquals(Result.None, one(pay(6050, "TEST Tankstelle Lindenhof GmbH"), d))
        assertEquals(Result.None, one(pay(6050, "TEST Tankstelle"), receipt(1, 6050, "TEST Tankstelle", daysBefore = 30)))
    }

    @Test fun ruleC_shortNameMustBeAWholeWord() {
        val d = invoice(1, 6050, "TEST Aral", daysBefore = 30)
        assertEquals(Result.None, one(pay(6050, "TEST Aralia Blumen"), d))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, "ARAL AG"), d))
    }

    @Test fun ruleC_knownIban() {
        val d = invoice(1, 11900, ibans = setOf("DE00 TEST 0000 0001"), daysBefore = 40)
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(11900, "TEST Inkasso", iban = "DE00TEST00000001"), d))
        assertEquals(Result.None, one(pay(11900, "TEST Inkasso", iban = "DE00TEST00000002"), d))
        assertEquals(Result.None, one(pay(11900, "TEST Inkasso"), d.copy(knownIbans = setOf(""))))
    }

    @Test fun ruleC_dateWindow() {
        val payee = "TEST Birkenweg"
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, payee), receipt(1, 6050, daysBefore = 60)))
        assertEquals(Result.None, one(pay(6050, payee), receipt(1, 6050, daysBefore = 61)))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, payee), receipt(1, 6050, daysBefore = -10)))
        assertEquals(Result.None, one(pay(6050, payee), receipt(1, 6050, daysBefore = -11)))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, one(pay(6050, "TEST Eiche"), invoice(1, 6050, daysBefore = 120)))
        assertEquals(Result.None, one(pay(6050, "TEST Eiche"), invoice(1, 6050, daysBefore = 121)))
    }

    @Test fun monthlyBills_theClearlyNearestOrNone() {
        val nov = receipt(1, 3999, "TEST Funknetz", daysBefore = 33); val dec = receipt(2, 3999, "TEST Funknetz", daysBefore = 3)
        assertSuggests(2, Rule.AMOUNT_AND_PARTY, one(pay(3999, "Funknetz AG"), nov, dec))
        val r = one(pay(3999, "Funknetz AG"), dec, receipt(3, 3999, "TEST Funknetz", daysBefore = 8))
        assertEquals(listOf(2L, 3L), (r as Result.Several).docs.map { it.id })
    }

    @Test fun receiptAndInvoiceOfTheSamePurchase_theUserChooses() {
        val r = one(pay(11900, "TEST Holzhof Eiche", "2026-0815"),
            invoice(7, 11900, number = "2026-0815"), Doc(Kind.EXPENSE, 7, "TEST Holzhof Eiche", "2026-0815", day.minusDays(10), 11900))
        assertEquals(2, (r as Result.Several).docs.size)
    }

    // ---- amount and date only

    @Test fun ruleD_onlyWhenNothingElseFits() {
        assertSuggests(1, Rule.AMOUNT_AND_DATE, one(pay(4711, "VISA 0815"), receipt(1, 4711, daysBefore = 7)))
        assertEquals(Result.None, one(pay(4711, "VISA 0815"), receipt(1, 4711, daysBefore = 8)))
        assertEquals(Result.None, one(pay(4711, "VISA 0815"), receipt(1, 4711, daysBefore = -1)))
        assertEquals(Result.None, one(pay(4711, "VISA 0815"), receipt(1, 4712)))
        assertTrue(one(pay(4711, "VISA 0815"), receipt(1, 4711), receipt(2, 4711)) is Result.Several)
    }

    @Test fun ruleD_twoPaymentsOneReceipt_noGuess() {
        val r = OutgoingMatch.suggestAll(listOf(pay(5000, "VISA", id = 1), pay(5000, "Geldautomat", id = 2)), listOf(receipt(1, 5000)))
        assertTrue(r.getValue(1) is Result.Several); assertTrue(r.getValue(2) is Result.Several)
    }

    // ---- several payments together

    @Test fun sameSupplierSameAmountTwice_nearestPaymentGetsTheReceipt() {
        val p1 = pay(3999, "Funknetz AG", id = 1, date = day); val p2 = pay(3999, "Funknetz AG", id = 2, date = day.plusDays(31))
        val r = OutgoingMatch.suggestAll(listOf(p1, p2), listOf(receipt(1, 3999, "TEST Funknetz", daysBefore = 3)))
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, r.getValue(1))
        assertTrue(r.getValue(2) is Result.Several)
    }

    @Test fun nameBeatsDateOnlyForTheSameReceipt() {
        val r = OutgoingMatch.suggestAll(listOf(pay(5000, "VISA", id = 1), pay(5000, "Birkenweg", id = 2)), listOf(receipt(1, 5000)))
        assertTrue(r.getValue(1) is Result.Several)
        assertSuggests(1, Rule.AMOUNT_AND_PARTY, r.getValue(2))
    }

    @Test fun aDocumentNamedByNumberIsNotOfferedToAnotherPayment() {
        val d = invoice(1, 11900, number = "2026-0815")
        val r = OutgoingMatch.suggestAll(listOf(pay(11900, "Holzhof Eiche", "2026-0815", id = 1), pay(11900, "Holzhof Eiche", id = 2)), listOf(d))
        assertSuggests(1, Rule.NUMBER_AND_AMOUNT, r.getValue(1))
        assertTrue(r.getValue(2) is Result.Several)
    }

    @Test fun instalmentsMayPointToTheSameInvoice() {
        val d = invoice(1, 90000, number = "2026-0815")
        val r = OutgoingMatch.suggestAll(listOf(pay(30000, ref = "2026-0815 Rate 1", id = 1), pay(30000, ref = "2026-0815 Rate 2", id = 2)), listOf(d))
        assertSuggests(1, Rule.NUMBER_ONLY, r.getValue(1)); assertSuggests(1, Rule.NUMBER_ONLY, r.getValue(2))
    }

    // ---- never suggested

    @Test fun neverSuggested() {
        val p = pay(11900, "TEST Holzhof Eiche", "2026-0815")
        assertEquals(Result.None, one(p))
        assertEquals(Result.None, one(p, invoice(1, 11900, number = "2026-0815", ok = false)))
        assertEquals(Result.None, one(p, invoice(1, 11900, number = "2026-0815", paid = 11900)))
        assertEquals(Result.None, one(p.copy(cents = 0), invoice(1, 11900, number = "2026-0815")))
        assertEquals(Result.None, one(p.copy(cents = -11900), invoice(1, 11900, number = "2026-0815")))
    }

    @Test fun centsDontSufferFromDoubles() {
        assertEquals(30L, OutgoingMatch.cents(0.1 + 0.2)); assertEquals(1999L, OutgoingMatch.cents(19.99)); assertEquals(115L, OutgoingMatch.cents(1.15))
    }

    /** Ten years of unmatched data: the first look after an update must not take minutes. */
    @Test fun manyRecords() {
        val payments = (1..5000L).map { pay(1000 + it % 700, "TEST Laden ${it % 90}", "Kartenzahlung Nr ${900000 + it}", id = it, date = day.minusDays(it % 3650)) }
        val docs = (1..5000L).map { receipt(it, 1000 + it % 700, "TEST Laden ${it % 90}", "RE-${800000 + it}", daysBefore = it % 3650) }
        val start = System.nanoTime()
        assertEquals(5000, OutgoingMatch.suggestAll(payments, docs).size)
        val ms = (System.nanoTime() - start) / 1_000_000
        println("manyRecords: $ms ms")
        assertTrue("$ms ms", ms < 20_000)
    }
}
