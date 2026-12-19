package de.chc.verbund

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VerbundTest {
    @Test fun handoverRoundTrip() {
        val h = ScannerHandover(
            art = ScannerHandover.Art.RECHNUNG_ALT, pages = 2,
            party = ScannerHandover.Party("TEST Bäckerei Sonntag", "Hauptstraße 3", "54321", "Beispielort"),
            date = "2026-12-02", number = "R-TEST-0469", dueDate = "2026-12-16", net = "333.00", gross = "362.07",
            vat = listOf(ScannerHandover.VatPart("7", "285.00", "19.95"), ScannerHandover.VatPart("19", "48.00", "9.12")),
            paid = false, lines = listOf(ScannerHandover.Line("Buche, gespalten 33 cm", "3", "RM", "95.00", "285.00", "7")),
        )
        assertEquals(h, ScannerHandover.fromJson(h.toJson()))
        val list = ScannerHandover(art = ScannerHandover.Art.ARTIKEL, products = listOf(ScannerHandover.Product("Anzündholz", "Sack", "6.75")))
        assertEquals(list, ScannerHandover.fromJson(list.toJson()))
    }

    @Test fun newerOrForeignPayloadIsRefusedCalmly() {
        assertNull(ScannerHandover.fromJson("""{"v": 99, "art": "BELEG"}"""))
        assertNull(ScannerHandover.fromJson("not json"))
        assertNull(ScannerHandover.fromJson(null))
    }

    @Test fun entitlementsBundleAndGrace() {
        val e = Entitlements(base = true, scanner = true, validUntil = 1_000L, checkedAt = 500L)
        assertEquals(e, Entitlements.fromBundle(e.toBundle()))
        assertTrue(e.basePaid(now = 1_000L + Entitlements.GRACE_MILLIS))
        assertFalse(e.basePaid(now = 1_001L + Entitlements.GRACE_MILLIS))
        assertTrue(Entitlements(testUnlocked = true).basePaid())
        assertNull(Entitlements.fromBundle(null))
    }
}
