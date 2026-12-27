package de.chc.scanner

import de.chc.rechnung.TransferRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 772: what a move from phone to phone takes along. A new folder or database makes this test fail on purpose. TEST data only. */
class ScannerTransferTest {
    private val rules = TransferRules()

    @Test fun theListIsUsedAndNothingGoesToACloud() {
        assertTrue("android:dataExtractionRules=\"@xml/data_extraction_rules\"" in rules.manifest)
        assertTrue("android:allowBackup=\"false\"" in rules.manifest); assertFalse(rules.cloud)
    }
    @Test fun scansAndQuotaMove() {
        assertTrue(rules.moves("file", "scans/TEST/page.jpg")); assertFalse(rules.moves("file", "ocr/TEST"))
        for (p in listOf("quota", "scanner_look")) assertTrue(p, rules.moves("sharedpref", "$p.xml"))
        assertTrue("a save without an answer stays the same save", rules.moves("sharedpref", "verbund_requests.xml"))
        assertTrue("android:hasFragileUserData=\"true\"" in rules.manifest)
    }
    @Test fun nothingIsForgotten() = assertEquals(setOf<String>("ocr/x"), rules.namedInSources().filterNot { rules.moves(if (it.endsWith(".db")) "database" else "file", it) }.toSet())
}
