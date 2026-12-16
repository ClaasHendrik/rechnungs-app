/* One test per class: the app keeps database and settings store per process (forkEvery = 1 gives each class a fresh one). */
package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.print.DeliveryNotePdfRenderer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Lieferschein from an order: positions and quantities, delivery date from the order stages. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DeliveryNoteTest {
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()

    @Test fun fromOrder(): Unit = runBlocking {
        GuideSeed.base(app)
        val c = GuideSeed.addCustomer(app, GuideSeed.TEST_MARIA)
        val id = app.orderRepository.save(
            Order(customerId = c, orderDate = LocalDate.of(2026, 11, 20), notes = "Bitte an der Garage abladen.",
                unterwegsAt = LocalDate.of(2026, 11, 28)),
            listOf(
                OrderLineItem(orderId = 0, position = 0, description = "TEST Buche, ofenfertig 33 cm", quantity = 3.0, unit = "SRM", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED),
                OrderLineItem(orderId = 0, position = 1, description = "Lieferung bis 25 km", quantity = 1.0, unit = "Stück", unitPriceNet = 25.0, taxRateType = TaxRateType.REDUCED)
            )
        )
        val data = DeliveryNotePdfRenderer.load(app, id)!!
        assertEquals("LS-${LocalDate.now().year}-001", data.number)
        assertEquals(LocalDate.of(2026, 11, 28), data.deliveryDate)
        assertTrue(data.lineItems.all { it.unitPriceNet == 0.0 })
        val bmp = android.graphics.Bitmap.createBitmap(595, 842, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp); cv.drawColor(android.graphics.Color.WHITE)
        DeliveryNotePdfRenderer.drawPage(cv, data)
        java.io.File("build/guide-shots").mkdirs()
        java.io.FileOutputStream("build/guide-shots/LS_01_lieferschein.png").use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
