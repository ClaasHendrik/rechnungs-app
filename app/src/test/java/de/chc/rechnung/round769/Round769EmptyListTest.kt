package de.chc.rechnung.round769

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.guide.GuideHarness
import de.chc.rechnung.guide.PHONE_GUIDE
import de.chc.rechnung.ui.screens.CustomersScreen
import de.chc.rechnung.ui.screens.InvoicesScreen
import de.chc.rechnung.ui.screens.OffersScreen
import de.chc.rechnung.ui.screens.OrdersScreen
import de.chc.rechnung.ui.theme.RechnungTheme
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** C-7 finding 7: each empty list offers the first step as a labelled button. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE_GUIDE)
class Round769EmptyListTest : GuideHarness() {

    @Test
    fun everyEmptyListHasAFirstStep() {
        seedBase()
        app.database.openHelper.writableDatabase.execSQL("DELETE FROM customers")
        val page = androidx.compose.runtime.mutableStateOf(0)
        val opened = mutableListOf<String>()
        compose.setContent {
            RechnungTheme {
                when (page.value) {
                    0 -> OffersScreen(onOpenOffer = { opened += "Angebot $it" })
                    1 -> InvoicesScreen(onOpenInvoice = { opened += "Rechnung $it" })
                    2 -> OrdersScreen(onOpenOrder = { opened += "Auftrag $it" })
                    else -> CustomersScreen(onOpenCustomer = { opened += "Kunde $it" }, onOpenHistory = {})
                }
            }
        }
        listOf("Erstes Angebot schreiben", "Erste Rechnung schreiben", "Ersten Auftrag anlegen", "Ersten Kunden anlegen").forEachIndexed { i, label ->
            compose.runOnUiThread { page.value = i }
            waitForText(label)
            shot("C7_07_leer_$i")
            tap(text(label))
        }
        assertEquals(listOf("Angebot 0", "Rechnung 0", "Auftrag 0", "Kunde 0"), opened)
    }
}
