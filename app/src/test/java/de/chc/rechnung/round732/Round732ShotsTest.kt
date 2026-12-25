package de.chc.rechnung.round732

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadComposeRule
import de.chc.rechnung.data.Customer
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceKind
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AdvanceInvoices
import de.chc.rechnung.domain.IssuedArchive
import de.chc.rechnung.einvoice.EInvoiceExport
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.guide.MARKETING_PHONE
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Visual check for build 732 at phone size: a Schlussrechnung draft with its deductions. TEST data only. */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING_PHONE)
class Round732ShotsTest {
    @get:Rule val compose = createMainThreadComposeRule()
    private val dir = "build/guide-shots/732"

    @Test fun finalInvoiceEditor() {
        val app: RechnungApp = ApplicationProvider.getApplicationContext()
        val finalId = runBlocking {
            IssuedArchive.pdfRenderer = { a, id -> EInvoiceExport.Result(InvoiceRenderDataLoader.load(a, id)!!.second, "%PDF-TEST".toByteArray(), false) }
            GuideSeed.base(app)
            val c = GuideSeed.addCustomer(app, Customer(customerNumber = "10732", name = "TEST Bauherr Muster", street = "Testweg", houseNumber = "1", postalCode = "67471", city = "Elmstein"))
            val t = app.database.invoiceTemplateDao().getDefault() ?: app.database.invoiceTemplateDao().observeAll().first().first()
            fun l(d: String, net: Double) = InvoiceLineItem(invoiceId = 0, position = 0, description = d, quantity = 1.0, unit = "pauschal", unitPriceNet = net, taxRateType = TaxRateType.STANDARD)
            suspend fun partial(net: Double, group: Long?): Long {
                val id = app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = t.id, invoiceKind = InvoiceKind.PARTIAL, advanceGroupId = group,
                    advanceLabel = "TEST Badsanierung Testweg 1", performanceDate = LocalDate.now()), listOf(l("Abschlag", net)))
                return app.invoiceRepository.finalize(id).id
            }
            val p1 = partial(2000.0, null); partial(1500.0, p1)
            val ded = AdvanceInvoices.deductionLines(app.database, AdvanceInvoices.job(app.database, c, p1)!!, 1)
            app.invoiceRepository.saveDraft(Invoice(customerId = c, templateId = t.id, invoiceKind = InvoiceKind.FINAL, advanceGroupId = p1,
                advanceLabel = "TEST Badsanierung Testweg 1", performanceDate = LocalDate.now()), listOf(l("Badsanierung komplett laut Aufmaß", 6200.0)) + ded)
        }
        compose.setContent { de.chc.rechnung.ui.theme.RechnungTheme { de.chc.rechnung.ui.screens.InvoiceEditorScreen(invoiceId = finalId, onDone = {}, onPreview = {}) } }
        compose.waitUntil(de.chc.rechnung.UI_WAIT_MS) { compose.onAllNodesWithText("Art der Rechnung").fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Art der Rechnung")).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("$dir/final_1_kind.png")
        compose.onNode(hasText("abzüglich 2.", substring = true)).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("$dir/final_2_deductions.png")
    }
}
