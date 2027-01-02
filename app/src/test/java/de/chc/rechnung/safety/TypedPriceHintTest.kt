package de.chc.rechnung.safety

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.Product
import de.chc.rechnung.domain.BulkPriceChange
import de.chc.rechnung.ui.components.Unfinished
import de.chc.rechnung.ui.screens.BulkPriceDialog
import de.chc.rechnung.ui.screens.ProductParts
import de.chc.rechnung.ui.components.valuesOf
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.ObjectOutputStream
import java.util.TreeMap

/** 773 (A5): „Alle Preise ändern“ says for how many articles a price was typed but not saved. It stops nothing. TEST data only. */
@RunWith(AndroidJUnit4::class)
class TypedPriceHintTest {
    @get:Rule val compose = createComposeRule()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    private val parts = ProductParts.all(false) { "" }

    @Before @After fun clean() = Unfinished.clearAll(app)

    private fun bytes(v: Any) = ByteArrayOutputStream().also { b -> ObjectOutputStream(b).use { it.writeObject(v) } }.toByteArray()

    /** Input as the article form keeps it; [start] = null is a file of 772, which knows no start. */
    private fun keep(p: Product, price: String, name: String = p.name, start: Product? = p, at: Long = 1000) {
        val all = TreeMap<String, ByteArray>()
        fun put(field: String, v: Any?) { all["ProductsScreen.ProductEditorScreen.$field:0"] = bytes(Unfinished.pack(mutableStateOf(v))!!) }
        put("priceText", price); put("name", name); put("startInForm", start?.let { HashMap(parts.valuesOf(it)) })
        Unfinished.write(app, Unfinished.Slot("product", p.id, at, bytes(all)))
    }

    private fun article(name: String, net: Double) = Product(name = name, unit = "Stück", defaultUnitPriceNet = net)
        .let { p -> p.copy(id = runBlocking { app.database.productDao().upsert(p) }) }
    private fun count(vararg p: Product) = runBlocking { BulkPriceChange.typedButNotSaved(app, p.toList()) }

    @Test fun countsOnlyArticlesWithAnotherPrice() {
        val a = article("TEST Buche", 80.0); val b = article("TEST Eiche", 1234.5); val c = article("TEST Birke", 70.0)
        assertEquals(0, count(a, b, c))
        keep(a, "90,00"); keep(b, "1.234,50", name = "TEST Eiche lang")
        assertEquals("another name is no other price", 1, count(a, b, c))
        assertEquals("only articles the change is about", 0, count(b, c))
        keep(a, "95,00", at = 2000)
        assertEquals("one article, kept twice", 1, count(a, b, c))
        keep(c, "75,00", start = null)
        assertEquals("kept by 772: compared with the stored price", 2, count(a, b, c))
    }

    @Test fun aPriceRaisedMeanwhileIsNotTakenForTyped() {
        val a = article("TEST Buche", 80.0)
        keep(a, "80,00", name = "TEST Buche kurz")
        val raised = a.copy(defaultUnitPriceNet = 84.0)
        runBlocking { app.database.productDao().upsert(raised) }
        assertEquals(0, count(raised))
    }

    @Test fun thePreviewSaysItAndStillChanges() {
        val a = article("TEST Buche", 80.0); val b = article("TEST Eiche", 100.0)
        keep(a, "90,00")
        compose.setContent { RechnungTheme { BulkPriceDialog(listOf(a, b), emptyList(), emptyMap(), true) {} } }
        compose.onNode(hasSetTextAction()).performTextReplacement("5")
        val line = hasText("Bei 1 Artikel haben Sie einen Preis eingegeben und noch nicht gespeichert.")
        compose.waitUntil(30_000) { compose.waitForIdle(); compose.onAllNodes(line).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(line).performScrollTo()
        compose.onNode(hasText("2 Preise ändern") and hasClickAction()).assertExists()
    }
}
