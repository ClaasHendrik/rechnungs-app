package de.chc.rechnung.belege

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Separate-app preparation (M #11.2, 18.12.2026): code outside `belege/` may use Belege only through
 * [BelegeEntry], [BelegeExportSource] and [BelegeBackupPart] – plus the shared database registration in
 * data/AppDatabase.kt and data/Schema44.kt (one AppDatabase for every module, by decision; links need foreign keys). Fails with the offending lines otherwise.
 */
class BelegeBoundaryTest {
    private val root = File("src/main/java/de/chc/rechnung")
    // Z 18.12.: BelegeTransfer + BelegeHandoverContract = the move to the separate Belege app (Kontor's Verbund provider).
    private val facades = listOf("BelegeEntry", "BelegeExportSource", "BelegeBackupPart", "BelegeTransfer", "BelegeHandoverContract", "KontorBankContract", "KontorLookContract",
        // Z 19.12.: the Belege app on Kontor's DB – Kontor's Verbund endpoint runs the shared DAO calls and row format.
        "BelegeDaoCalls", "BelegeJson",
        // M2 23.12.: outgoing payments and receipts for matching (package ausgang).
        "BelegePaymentSource")

    private val databaseFiles = listOf("AppDatabase.kt", "Schema44.kt")

    private fun refs(line: String, prefix: String) =
        Regex(Regex.escape(prefix) + """([A-Za-z.]+)""").findAll(line).map { it.groupValues[1] }.toList()

    @Test fun restOfAppUsesOnlyTheFacades() {
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && !it.path.contains("/belege/") && it.name !in databaseFiles }
            .flatMap { f ->
                f.readLines().mapIndexedNotNull { i, line ->
                    refs(line, "de.chc.rechnung.belege.")
                        .filter { ref -> facades.none { ref == it || ref.startsWith("$it.") } }
                        .takeIf { it.isNotEmpty() }?.let { "${f.relativeTo(root)}:${i + 1}: $it" }
                }
            }.toList()
        assertEquals("Direct use of Belege internals outside belege/:\n" + offenders.joinToString("\n"), emptyList<String>(), offenders)
    }

    @Test fun belegeUsesOnlyListedHostParts() {
        // Allowed: shared UI kit, core types, the explicit interfaces owned by Rechnungen, the app object (shared DB),
        // the e-invoice reader, Eingang; anything else only inside BelegeHost.kt (the one file a standalone app replaces).
        val allowed = listOf(
            "ui.components.", "ui.screens.InfoNote", "ui.screens.DatePickerField", "ui.rechnungApp", "ui.theme.",
            "data.TaxRateType", "data.inBlocks", "data.FileLimits", "domain.OpenInvoiceList", "domain.PaymentBooking", "RechnungApp", "einvoice.EInvoiceReader",
            "eingang.Eingang", // Z's hand-over of shared files (explicit interface)
        )
        val offenders = File(root, "belege").walkTopDown().filter { it.isFile && it.extension == "kt" }
            .flatMap { f ->
                f.readLines().mapIndexedNotNull { i, line ->
                    refs(line, "de.chc.rechnung.")
                        .filter { !it.startsWith("belege") }
                        .filter { ref -> allowed.none { ref.startsWith(it) } && !(f.name == "BelegeHost.kt") }
                        .takeIf { it.isNotEmpty() }?.let { "${f.name}:${i + 1}: $it" }
                }
            }.toList()
        assertEquals("Belege uses host parts not on the list:\n" + offenders.joinToString("\n"), emptyList<String>(), offenders)
    }
}
