package de.chc.rechnung.safety

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.UI_WAIT_MS
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.ReceivedInvoice
import de.chc.rechnung.domain.ReceivedInvoices
import de.chc.rechnung.einvoice.EInvoiceReader
import de.chc.rechnung.ui.screens.ReceivedInvoicesScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import de.chc.rechnung.verbund.KontorEinkaufHandlers
import de.chc.verbund.KontorEinkaufContract as E
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

private const val HUGE = "1E+2147483000"
private const val REFUSED = "Die E-Rechnung enthält eine Zahl, die nicht stimmen kann ($HUGE). Bitte lassen Sie sich die Rechnung noch einmal schicken."
private const val REFUSED_LONG = "Die E-Rechnung enthält eine Zahl, die nicht stimmen kann (99999999999999999999…). Bitte lassen Sie sich die Rechnung noch einmal schicken."

private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
private val sample = File("src/test/resources/einvoice/ubl-xrechnung-sample.xml").readText()
private fun String.with(old: String, new: String) = also { check(old in it) { "sample changed: $old" } }.replace(old, new)
private fun quantity(q: String, number: String = "TEST-RE-4711") =
    sample.with("unitCode=\"MTQ\">10<", "unitCode=\"MTQ\">$q<").with("TEST-RE-4711", number).toByteArray()

/** Numbers no invoice can hold are refused when the file arrives; everything a real invoice holds is still read. */
@RunWith(AndroidJUnit4::class)
class EInvoiceNumbersTest {
    private fun refusal(file: ByteArray) = (runBlocking { ReceivedInvoices.add(app, file, "TEST.xml") } as? ReceivedInvoices.AddResult.NotAnEInvoice)?.reason

    @Test fun aNumberThatCannotBeRightIsRefusedAndNothingIsStored(): Unit = runBlocking {
        val total = "<cbc:PayableAmount currencyID=\"EUR\">416.50<"
        assertEquals("quantity", REFUSED, refusal(quantity(HUGE)))
        assertEquals("amount", REFUSED, refusal(sample.with(total, total.replace("416.50", HUGE)).toByteArray()))
        assertEquals("many digits", REFUSED_LONG, refusal(sample.with(total, total.replace("416.50", "9".repeat(400))).toByteArray()))
        assertEquals("many zeros", "Die E-Rechnung enthält eine Zahl, die nicht stimmen kann (1E-2147483000). Bitte lassen Sie sich die Rechnung noch einmal schicken.",
            refusal(quantity("1E-2147483000")))
        assertEquals(emptyList<ReceivedInvoice>(), app.database.receivedInvoiceDao().getAll())
        assertEquals("no file left behind", 0, ReceivedInvoices.dir(app).listFiles().orEmpty().size)
    }

    @Test fun theOtherFormatFollowsTheSameRule() {
        fun cii(quantity: String, tax: String) = """<rsm:CrossIndustryInvoice xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100"
            xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100"><rsm:SupplyChainTradeTransaction>
            <ram:IncludedSupplyChainTradeLineItem><ram:SpecifiedLineTradeDelivery><ram:BilledQuantity unitCode="C62">$quantity</ram:BilledQuantity></ram:SpecifiedLineTradeDelivery></ram:IncludedSupplyChainTradeLineItem>
            <ram:ApplicableHeaderTradeSettlement><ram:SpecifiedTradeSettlementHeaderMonetarySummation><ram:TaxTotalAmount currencyID="EUR">$tax</ram:TaxTotalAmount>
            </ram:SpecifiedTradeSettlementHeaderMonetarySummation></ram:ApplicableHeaderTradeSettlement></rsm:SupplyChainTradeTransaction></rsm:CrossIndustryInvoice>""".toByteArray()
        val good = EInvoiceReader.read(cii("3", "19.00"))
        assertEquals(BigDecimal("3"), good.lines.single().quantity)
        assertEquals(BigDecimal("19.00"), good.taxTotal)
        assertEquals(REFUSED, runCatching { EInvoiceReader.read(cii(HUGE, "19.00")) }.exceptionOrNull()?.message)
        assertEquals(REFUSED, runCatching { EInvoiceReader.read(cii("3", HUGE)) }.exceptionOrNull()?.message)
    }

    @Test fun usualNumbersAreReadAsBefore() {
        for (q in listOf("10", "0", "-2.5", "1234567.89", "999999999999999", "0.3333333333333333333333333333", "1E+3", "2.500000000000000000000000000000"))
            assertEquals(q, BigDecimal(q), EInvoiceReader.read(quantity(q)).lines[0].quantity)
        assertEquals("a text is still no number", null, EInvoiceReader.read(quantity("zehn")).lines[0].quantity)
    }
}

/** An invoice stored by an earlier version keeps the list working and can be deleted. */
@RunWith(AndroidJUnit4::class)
class EInvoiceStoredEarlierTest {
    @Test fun theListStillOpens(): Unit = runBlocking {
        File(ReceivedInvoices.dir(app), "TEST_alt.xml").writeBytes(quantity(HUGE, "TEST-RE-1").decodeToString()
            .with("<cbc:LineExtensionAmount currencyID=\"EUR\">300.00</cbc:LineExtensionAmount>", "").toByteArray())
        app.database.receivedInvoiceDao().upsert(ReceivedInvoice(storedName = "TEST_alt.xml", originalName = "TEST_alt.xml", receivedAt = 0, sellerName = "TEST Holz GmbH",
            number = "TEST-RE-1", issueDate = LocalDate.of(2026, 12, 1), dueDate = null, grandTotal = 416.5, currency = "EUR", syntax = "UBL", sourceKind = "XML"))
        ReceivedInvoices.add(app, quantity("10", "TEST-RE-2"), "TEST_neu.xml")

        val list = E.receivedInvoices(E.json(KontorEinkaufHandlers.call(app, E.RECEIVED_INVOICES, null, null)))!!
        assertEquals(mapOf("TEST-RE-1" to 0, "TEST-RE-2" to 2), list.associate { it.number to it.lines.size })

        val old = app.database.receivedInvoiceDao().getAll().single { it.number == "TEST-RE-1" }
        ReceivedInvoices.delete(app, old)
        assertEquals(listOf("TEST-RE-2"), app.database.receivedInvoiceDao().getAll().map { it.number })
    }
}

/** What the user sees after choosing such a file. Writes `build/guide-shots/safety/`. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class EInvoiceRefusedScreenTest {
    @get:Rule val compose = createMainThreadComposeRule()

    @Test fun theReasonIsShownInTheList() {
        val file = File(app.cacheDir, "TEST.xml").apply { writeBytes(quantity("9".repeat(400))) }
        val picker = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    dispatchResult(requestCode, Uri.fromFile(file))
                }
            }
        }
        compose.setContent { CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) { RechnungTheme { ReceivedInvoicesScreen(onBack = {}, onOpen = {}) } } }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("E-Rechnung öffnen").performClick()
        compose.waitUntil(UI_WAIT_MS) { compose.onAllNodesWithText(REFUSED_LONG).fetchSemanticsNodes().isNotEmpty() }
        compose.waitForIdle()
        captureScreenRoboImage("build/guide-shots/safety/e-rechnung-abgelehnt.png")
        assertTrue(runBlocking { app.database.receivedInvoiceDao().getAll() }.isEmpty())
    }
}
