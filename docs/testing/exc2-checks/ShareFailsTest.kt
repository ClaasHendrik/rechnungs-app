package de.chc.rechnung.safety
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.*
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.*
import org.robolectric.shadows.*
import java.io.File
/** Needs PdfSameFileTest.kt beside it. The folder for shared files cannot be written: what does the page do? Run one of the two at a time (first data once per process). */
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = PHONE_GUIDE, shadows = [PagesPdf::class, PagesPdfPage::class])
class ShareFailsTest : GuideHarness() {
  override val phonePrefix = true
  private fun blocked() { File(app.cacheDir, "invoices").apply { deleteRecursively(); writeText("TEST in the way") } }
  private fun run(what: String, dest: String, seed: (Long) -> Unit, find: String, act: () -> Unit) {
    seedBase(); val c = runBlocking { app.database.customerDao().upsert(Customer(name = "TEST Voll", street = "Testweg", houseNumber = "1", postalCode = "24937", city = "Flensburg", customerNumber = "T-1")) }
    seed(c); startApp(); goTo(dest); waitFor(hasText(find, substring = true)); scrollTo(text(find, true)); tap(text(find, true)); blocked()
    val seen = mutableListOf<Throwable>(); Thread.setDefaultUncaughtExceptionHandler { _, e -> seen += e }
    val r = runCatching { act(); repeat(20) { Thread.sleep(50); ShadowLooper.idleMainLooper(); compose.waitForIdle() } }
    println("ZZ $what: thrown ${(r.exceptionOrNull() ?: seen.firstOrNull())?.toString()?.take(200)} toast ${ShadowToast.getTextOfLatestToast()}")
  }
  @Test fun delivery() = run("delivery note", "Aufträge", { c -> runBlocking { app.orderRepository.save(Order(customerId = c), listOf(OrderLineItem(orderId = 0, position = 0, description = "TEST Buche", quantity = 2.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))) } }, "TEST Voll") { waitFor(hasContentDescription("Lieferschein")); tap(desc("Lieferschein")) }
  @Test fun offer() = run("offer share", "Angebote", { c -> runBlocking { app.offerRepository.saveDraft(app.offerRepository.newDraft(c, java.time.LocalDate.now()), listOf(OfferLineItem(offerId = 0, position = 0, description = "TEST Buche", quantity = 3.0, unit = "Ster", unitPriceNet = 110.0, taxRateType = TaxRateType.REDUCED))) } }, "TEST Voll") { waitForText("Teilen"); scrollTo(text("Teilen")); tap(text("Teilen")) }
}
