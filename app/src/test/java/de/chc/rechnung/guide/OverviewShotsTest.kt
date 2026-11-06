package de.chc.rechnung.guide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Offer
import de.chc.rechnung.data.OfferLineItem
import de.chc.rechnung.data.Order
import de.chc.rechnung.data.OrderLineItem
import de.chc.rechnung.print.OfferPdfRenderer
import de.chc.rechnung.print.OfferRenderDataLoader
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Clean screenshots for the PDF overview of the app (invented data only, no markers).
 * Output: build/guide-shots/overview_*.png. One class per app start (database and settings live per process).
 */
private fun GuideHarness.rowWith(text: String) = compose.onAllNodes(hasText(text, substring = true) and hasClickAction())[0]

private suspend fun product(app: RechnungApp, wood: String, delivery: String) =
    app.database.productDao().observeAll().first().first { it.name.startsWith("$wood, ofenfertig (trocken)") && it.name.endsWith(delivery) }

private suspend fun customerId(app: RechnungApp, name: String) = app.database.customerDao().getAll().first { it.name == name }.id

private suspend fun addOffer(app: RechnungApp, customer: String, day: LocalDate, notes: String, vararg lines: Triple<String, String, Double>): Long {
    val offer = app.offerRepository.newDraft(customerId(app, customer), day).copy(notes = notes)
    val items = lines.map { (wood, delivery, qty) ->
        val p = product(app, wood, delivery)
        OfferLineItem(offerId = 0, position = 0, description = p.name, quantity = qty, unit = p.unit, unitPriceNet = p.defaultUnitPriceNet,
            taxRateType = p.defaultTaxRate, attributeValuesJson = p.attributeValuesJson, sourceProductId = p.id)
    }
    return app.offerRepository.saveDraft(offer, items)
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class OverviewOffersTest : MarketingHarness() {
    @Test fun shots() {
        seedMarketing()
        runBlocking {
            val d = { day: Int -> LocalDate.of(2027, 1, day) }
            val accepted = addOffer(app, "Hofgut Seebach", d(4), "Lieferung innerhalb von 14 Tagen.", Triple("Buche", "Lieferung", 6.0), Triple("Eiche", "Lieferung", 2.0))
            app.offerRepository.finalize(accepted, d(4)); app.offerRepository.convertToInvoice(accepted, d(7))
            val open = addOffer(app, "Pension Waldblick", d(18), "Lieferung innerhalb von 14 Tagen nach Auftragseingang.", Triple("Buche", "Lieferung", 8.0), Triple("Birke", "Lieferung", 2.0))
            app.offerRepository.finalize(open, d(18))
            val rejected = addOffer(app, "Familie Wagner", d(11), "", Triple("Fichte/Kiefer", "Abholung", 3.0))
            app.offerRepository.finalize(rejected, d(11)); app.offerRepository.markRejected(rejected, d(15))
            val expired = addOffer(app, "Gärtnerei Lindner", LocalDate.of(2026, 10, 5), "", Triple("Birke", "Abholung", 4.0))
            app.offerRepository.finalize(expired, LocalDate.of(2026, 10, 5))
            addOffer(app, "Schreinerei Ott", d(21), "Preise freibleibend.", Triple("Buche", "Lieferung", 4.0), Triple("Eiche", "Lieferung", 2.0))

            val data = OfferRenderDataLoader.load(app, open)!!
            val bmp = Bitmap.createBitmap(1190, 1684, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp).apply { drawColor(Color.WHITE); scale(2f, 2f) }
            OfferPdfRenderer.drawPage(canvas, data)
            File(System.getProperty("shots.dir") ?: "build/guide-shots", "overview_offer_pdf.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        startApp()
        tap(rail("Angebote"))
        waitFor(hasText("Pension Waldblick", substring = true) and hasClickAction())
        tap(rowWith("Pension Waldblick"))
        waitForText("In Rechnung umwandeln")
        shot("overview_offers_open")
        scrollTo(text("Als neues Angebot duplizieren"))
        shot("overview_offers_actions")
        tap(rowWith("Schreinerei Ott"))
        waitForText("Angebot abschließen")
        shot("overview_offers_draft")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class OverviewOrdersTest : MarketingHarness() {
    @Test fun shots() {
        seedMarketing()
        runBlocking {
            suspend fun order(customer: String, day: Int, vararg lines: Triple<String, String, Double>): Long {
                val items = lines.map { (wood, delivery, qty) ->
                    val p = product(app, wood, delivery)
                    OrderLineItem(orderId = 0, position = 0, description = p.name, quantity = qty, unit = p.unit, unitPriceNet = p.defaultUnitPriceNet,
                        taxRateType = p.defaultTaxRate, attributeValuesJson = p.attributeValuesJson, sourceProductId = p.id)
                }
                return app.orderRepository.save(Order(customerId = customerId(app, customer), orderDate = LocalDate.of(2027, 1, day)), items)
            }
            val a = order("Hofgut Seebach", 20, Triple("Buche", "Lieferung", 6.0), Triple("Eiche", "Lieferung", 2.0))
            app.orderRepository.markStages(a, bestaetigtAt = LocalDate.of(2027, 1, 20), unterwegsAt = LocalDate.of(2027, 1, 22))
            val b = order("Familie Wagner", 14, Triple("Fichte/Kiefer", "Lieferung", 3.0))
            app.orderRepository.markStages(b, bestaetigtAt = LocalDate.of(2027, 1, 14), unterwegsAt = LocalDate.of(2027, 1, 15), geliefertAt = LocalDate.of(2027, 1, 15))
            order("Gärtnerei Lindner", 25, Triple("Birke", "Abholung", 4.0))
        }
        startApp()
        tap(rail("Aufträge"))
        waitFor(hasText("Hofgut Seebach", substring = true) and hasClickAction())
        tap(rowWith("Hofgut Seebach"))
        waitForText("Positionen")
        shot("overview_orders_top")
        scrollTo(text("Geliefert"))
        shot("overview_orders_status")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = MARKETING)
class OverviewMasterDataTest : MarketingHarness() {
    @Test fun shots() {
        seedMarketing(); startApp()
        tap(rail("Produkte")); Thread.sleep(600); compose.waitForIdle(); shot("overview_products")
        tap(rail("Vordrucke")); Thread.sleep(600); compose.waitForIdle(); shot("overview_templates")
        tap(rail("Optionen")); waitForText("Angebot gültig (Tage)")
        shot("overview_settings_top")
        scrollTo(text("Angebot gültig (Tage)")); shot("overview_settings_offers")
    }
}

@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w412dp-h915dp-xhdpi")
class OverviewPhoneTest : MarketingHarness() {
    @Test fun shots() {
        seedMarketing()
        runBlocking {
            val id = addOffer(app, "Pension Waldblick", LocalDate.of(2027, 1, 18), "", Triple("Buche", "Lieferung", 8.0))
            app.offerRepository.finalize(id, LocalDate.of(2027, 1, 18))
        }
        startApp()
        waitFor(hasText("2027-003", substring = true) and hasClickAction())
        shot("overview_phone_invoices")
        tap(rail("Angebote")); waitFor(hasText("Pension Waldblick", substring = true) and hasClickAction())
        shot("overview_phone_offers")
        tap(rail("Mehr")); waitForText("Optionen")
        shot("overview_phone_more")
    }
}
