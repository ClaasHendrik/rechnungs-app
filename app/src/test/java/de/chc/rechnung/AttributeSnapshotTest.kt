/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.AttributeCategory
import de.chc.rechnung.data.AttributeJson
import de.chc.rechnung.data.AttributeOption
import de.chc.rechnung.data.AttributeValue
import de.chc.rechnung.data.Invoice
import de.chc.rechnung.data.InvoiceLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.domain.AttributeFormatter
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.InvoiceRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Renaming an attribute option after finalizing must not change how the issued invoice prints (29.11.2026). */
@RunWith(AndroidJUnit4::class)
class AttributeSnapshotTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun finalizedInvoiceKeepsTheAttributeLabelsItWasIssuedWith() = runBlocking {
        GuideSeed.base(app)
        val db = app.database
        val catId = db.attributeCategoryDao().upsert(AttributeCategory(name = "Verpackung"))
        val optId = db.attributeOptionDao().upsert(AttributeOption(categoryId = catId, label = "lose im Karton"))
        val customerId = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val template = db.invoiceTemplateDao().getDefault() ?: db.invoiceTemplateDao().observeAll().first().first()
        fun line() = InvoiceLineItem(
            invoiceId = 0, position = 0, description = "Kaminholz", quantity = 1.0, unit = "Stück", unitPriceNet = 50.0,
            taxRateType = TaxRateType.STANDARD, attributeValuesJson = AttributeJson.encode(mapOf(catId to AttributeValue.SelectOption(optId)))
        )
        val issuedId = app.invoiceRepository.saveDraft(Invoice(customerId = customerId, templateId = template.id, kleinunternehmerAtIssue = true), listOf(line()))
        app.invoiceRepository.finalize(issuedId)
        val draftId = app.invoiceRepository.saveDraft(Invoice(customerId = customerId, templateId = template.id, kleinunternehmerAtIssue = true), listOf(line()))

        db.attributeOptionDao().upsert(AttributeOption(id = optId, categoryId = catId, label = "gestapelt im Karton"))

        suspend fun printed(id: Long): String {
            val data = InvoiceRenderDataLoader.load(app, id)!!.second
            val li = data.lineItems.single()
            return AttributeFormatter.compactSummary(AttributeJson.decode(li.attributeValuesJson), data.attributeCategories, data.attributeOptionsByCategory)
        }
        val issued = printed(issuedId)
        assertTrue(issued, issued.contains("lose im Karton"))
        val draft = printed(draftId)
        assertTrue(draft, draft.contains("gestapelt im Karton"))
    }
}
