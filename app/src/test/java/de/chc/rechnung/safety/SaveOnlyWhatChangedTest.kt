package de.chc.rechnung.safety

import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.createMainThreadAndroidComposeRule
import de.chc.rechnung.data.*
import de.chc.rechnung.guide.GuideSeed
import de.chc.rechnung.ui.components.*
import de.chc.rechnung.ui.screens.ProductEditorScreen
import de.chc.rechnung.ui.screens.ProductParts
import de.chc.rechnung.ui.theme.RechnungTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.nio.ByteBuffer

/** 773: a form saves only what the user has changed; the same thing changed in two places is asked. Article form. TEST data only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class SaveOnlyWhatChangedTest {
    @get:Rule val compose = createMainThreadAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app: RechnungApp get() = ApplicationProvider.getApplicationContext()
    @Before @After fun clear() = Unfinished.clearAll(app)

    private val parts = ProductParts.all(false) { "" }
    private val base = Product(id = 7, name = "TEST Buche", unit = "RM", unitId = 3, defaultUnitPriceNet = 90.0)
    private fun start(p: Product, form: Product = p) = FormStart(parts.valuesOf(p), parts.valuesOf(form))
    private fun merge(entered: Product, stored: Product, s: FormStart = start(base), a: Map<String, ClashAnswer> = emptyMap()) = parts.merge(s, entered, stored, a)

    // --- the function ---
    @Test fun untouchedPriceKeepsTheNewOne() {
        val m = merge(base.copy(name = "TEST Eiche"), base.copy(defaultUnitPriceNet = 95.0))
        assertTrue(m.clashes.isEmpty()); assertEquals(base.copy(name = "TEST Eiche", defaultUnitPriceNet = 95.0), m.record)
    }
    @Test fun samePriceOnBothSidesIsNoQuestion() = assertTrue(merge(base.copy(defaultUnitPriceNet = 95.0), base.copy(defaultUnitPriceNet = 95.0)).clashes.isEmpty())
    @Test fun twoPricesAreAskedAndTheAnswerCounts() {
        val mine = base.copy(defaultUnitPriceNet = 80.0); val now = base.copy(defaultUnitPriceNet = 95.0)
        val c = merge(mine, now).clashes.single()
        assertEquals("Preis", c.label); assertTrue(c.stored.startsWith("95,00") && c.entered.startsWith("80,00"))
        fun answer(take: Boolean) = mapOf(c.key to ClashAnswer(c.storedValue, take))
        assertEquals(80.0, merge(mine, now, a = answer(true)).record.defaultUnitPriceNet, 0.0)
        assertEquals(95.0, merge(mine, now, a = answer(false)).record.defaultUnitPriceNet, 0.0)
        assertEquals("changed again: asked again", 1, merge(mine, base.copy(defaultUnitPriceNet = 99.0), a = answer(true)).clashes.size)
    }
    @Test fun roundingInTheFormIsNoChange() {
        val exact = base.copy(defaultUnitPriceNet = 1.005); val shown = base.copy(defaultUnitPriceNet = 1.01)
        assertEquals(1.005, merge(shown.copy(name = "TEST neu"), exact, start(exact, shown)).record.defaultUnitPriceNet, 0.0)
    }
    @Test fun inputOf772IsAskedForEveryDifference() =
        assertEquals(setOf("name", "price"), merge(base.copy(name = "TEST x", defaultUnitPriceNet = 1.0), base, FormStart(null, null)).clashes.map { it.key }.toSet())
    /** A column that is in no part would never be saved. */
    @Test fun everyColumnIsInAPart() {
        val other = Product(7, "b", "b", "b", 2.0, TaxRateType.ZERO, AttributeJson.encode(mapOf(1L to AttributeValue.Number(2.0))), 9, "b", ProductUse.BEIDES, 3.0)
        val columns = Product::class.java.declaredFields.filter { !java.lang.reflect.Modifier.isStatic(it.modifiers) }.onEach { it.isAccessible = true }
        assertEquals("only the number is the same", listOf("id"), columns.filter { it.get(base) == it.get(other) }.map { it.name })
        assertEquals(other, merge(other, base).record)
    }

    // --- the form ---
    private var visit by mutableStateOf<Int?>(null); private var started = false
    private fun open(id: Long, n: Int) {
        visit = n
        if (!started) { started = true; compose.setContent { RechnungTheme { visit?.let { v -> key(v) { DraftScope(persistAs = "product", recordId = id, storeKey = "v$v") { ProductEditorScreen(id) { visit = null } } } } } } }
        compose.waitForIdle()
    }
    private fun there(t: String, part: Boolean = false) = compose.onAllNodes(hasText(t, part)).fetchSemanticsNodes().isNotEmpty()
    private fun wait(t: String, part: Boolean = false) = compose.waitUntil(30_000) { there(t, part) }
    private fun type(label: String, t: String) { wait(label); compose.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(t); compose.waitForIdle() }
    private fun tap(t: String) { compose.onNode(hasText(t)).let { runCatching { it.performScrollTo() }; it.performClick() }; compose.waitForIdle() }
    private fun now(id: Long) = runBlocking { app.database.productDao().getById(id)!! }
    private fun raise(id: Long, net: Double) = runBlocking { ProductParts.savePrice(app.database, id, net) }
    private fun article() = runBlocking { GuideSeed.base(app); app.database.productDao().upsert(Product(name = "TEST Buche", unit = "RM", defaultUnitPriceNet = 90.0)) }

    @Test fun formKeepsThePriceRaisedMeanwhile() {
        val id = article(); open(id, 1); type("Bezeichnung", "TEST Eiche"); raise(id, 95.0); tap("Speichern")
        compose.waitUntil(30_000) { compose.waitForIdle(); visit == null }
        assertEquals("TEST Eiche" to 95.0, now(id).let { it.name to it.defaultUnitPriceNet })
    }
    /** Left, price raised, opened again: the question comes, going back writes nothing, the answer is stored. */
    @Test fun formAsksAfterComingBack() {
        val id = article(); open(id, 1); type("Preis je Einheit (€) – ohne USt (§ 19 UStG)", "80,00"); visit = null; compose.waitForIdle()
        raise(id, 95.0); open(id, 2); wait("Weiter bearbeiten"); tap("Weiter bearbeiten"); wait("Speichern"); tap("Speichern")
        wait("Inzwischen geändert")
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].assertIsNotEnabled() }
        tap("Zurück zum Formular"); assertEquals(95.0, now(id).defaultUnitPriceNet, 0.0); assertTrue(there("80,00", true))
        tap("Speichern"); wait("Inzwischen geändert")
        compose.onNode(hasText("Ihre Eingabe: 80,00", true)).performClick(); compose.waitForIdle()
        compose.onAllNodes(hasText("Speichern")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        compose.waitUntil(30_000) { compose.waitForIdle(); visit == null }
        assertEquals(80.0, now(id).defaultUnitPriceNet, 0.0); assertTrue(Unfinished.list(app, "product").isEmpty())
    }

    // --- kept input after an update ---
    /** The class got another number, its fields are the same: the value is still read. */
    @Test fun anotherClassNumberWithTheSameFieldsIsRead() {
        fun bytes(v: Any) = ByteArrayOutputStream().also { b -> ObjectOutputStream(b).use { it.writeObject(v) } }.toByteArray()
        val value = AttributeValue.Text("TEST"); val b = bytes(arrayOf<Any?>("S", value))
        val number = ByteBuffer.allocate(8).putLong(ObjectStreamClass.lookup(AttributeValue.Text::class.java).serialVersionUID).array()
        val at = (0..b.size - 8).single { i -> b.copyOfRange(i, i + 8).contentEquals(number) }
        b[at] = (b[at] + 1).toByte()
        val read = Unfinished.unpackAll(bytes(hashMapOf("A.b.x:1" to b)))!!.values.single() as Array<*>
        assertEquals(value, read[1])
    }
}
