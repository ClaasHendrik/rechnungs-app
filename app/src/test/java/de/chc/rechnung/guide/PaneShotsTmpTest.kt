package de.chc.rechnung.guide

import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

abstract class PaneShots(private val id: String, private val font: Float) : MarketingHarness() {
    override val belegeModule = false
    override val fontScaleOverride: Float? get() = font
    private fun row(t: String) = compose.onAllNodes(hasText(t, substring = true) and hasClickAction())[0]
    protected fun scene(which: String) {
        kotlinx.coroutines.runBlocking { MarketingSeed.base(app, prefix = "TEST ") }
        startApp()
        waitFor(hasContentDescription("Neue Rechnung"))
        when (which) {
            "start" -> goTo("Start")
            "list" -> {}
            "invoice" -> { tap(row("TEST Schreinerei Ott")); waitForText("Positionen") }
            "customer" -> { goTo("Kunden"); waitForText("TEST Familie Brenner", substring = true); tap(row("TEST Familie Brenner")); waitForText("Kundennummer") }
        }
        Thread.sleep(400); compose.waitForIdle()
        shot("pane__${id}__${(font * 100).toInt()}__$which")
    }
}
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_1_startTest : PaneShots("p600", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_1_listTest : PaneShots("p600", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_1_invoiceTest : PaneShots("p600", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_1_customerTest : PaneShots("p600", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_2_startTest : PaneShots("p600", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_2_listTest : PaneShots("p600", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_2_invoiceTest : PaneShots("p600", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w600dp-h960dp-port-mdpi")
class Pane_p600_2_customerTest : PaneShots("p600", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_1_startTest : PaneShots("p640", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_1_listTest : PaneShots("p640", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_1_invoiceTest : PaneShots("p640", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_1_customerTest : PaneShots("p640", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_2_startTest : PaneShots("p640", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_2_listTest : PaneShots("p640", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_2_invoiceTest : PaneShots("p640", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w640dp-h1024dp-port-mdpi")
class Pane_p640_2_customerTest : PaneShots("p640", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_1_startTest : PaneShots("p700", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_1_listTest : PaneShots("p700", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_1_invoiceTest : PaneShots("p700", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_1_customerTest : PaneShots("p700", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_2_startTest : PaneShots("p700", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_2_listTest : PaneShots("p700", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_2_invoiceTest : PaneShots("p700", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w700dp-h1050dp-port-mdpi")
class Pane_p700_2_customerTest : PaneShots("p700", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_1_startTest : PaneShots("p768", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_1_listTest : PaneShots("p768", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_1_invoiceTest : PaneShots("p768", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_1_customerTest : PaneShots("p768", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_2_startTest : PaneShots("p768", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_2_listTest : PaneShots("p768", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_2_invoiceTest : PaneShots("p768", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w768dp-h1024dp-port-mdpi")
class Pane_p768_2_customerTest : PaneShots("p768", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_1_startTest : PaneShots("p840", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_1_listTest : PaneShots("p840", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_1_invoiceTest : PaneShots("p840", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_1_customerTest : PaneShots("p840", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_2_startTest : PaneShots("p840", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_2_listTest : PaneShots("p840", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_2_invoiceTest : PaneShots("p840", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w840dp-h1200dp-port-mdpi")
class Pane_p840_2_customerTest : PaneShots("p840", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_1_startTest : PaneShots("l600", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_1_listTest : PaneShots("l600", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_1_invoiceTest : PaneShots("l600", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_1_customerTest : PaneShots("l600", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_2_startTest : PaneShots("l600", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_2_listTest : PaneShots("l600", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_2_invoiceTest : PaneShots("l600", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w960dp-h600dp-land-mdpi")
class Pane_l600_2_customerTest : PaneShots("l600", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_1_startTest : PaneShots("l640", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_1_listTest : PaneShots("l640", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_1_invoiceTest : PaneShots("l640", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_1_customerTest : PaneShots("l640", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_2_startTest : PaneShots("l640", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_2_listTest : PaneShots("l640", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_2_invoiceTest : PaneShots("l640", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h640dp-land-mdpi")
class Pane_l640_2_customerTest : PaneShots("l640", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_1_startTest : PaneShots("l700", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_1_listTest : PaneShots("l700", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_1_invoiceTest : PaneShots("l700", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_1_customerTest : PaneShots("l700", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_2_startTest : PaneShots("l700", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_2_listTest : PaneShots("l700", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_2_invoiceTest : PaneShots("l700", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1050dp-h700dp-land-mdpi")
class Pane_l700_2_customerTest : PaneShots("l700", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_1_startTest : PaneShots("l768", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_1_listTest : PaneShots("l768", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_1_invoiceTest : PaneShots("l768", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_1_customerTest : PaneShots("l768", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_2_startTest : PaneShots("l768", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_2_listTest : PaneShots("l768", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_2_invoiceTest : PaneShots("l768", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1024dp-h768dp-land-mdpi")
class Pane_l768_2_customerTest : PaneShots("l768", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_1_startTest : PaneShots("l840", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_1_listTest : PaneShots("l840", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_1_invoiceTest : PaneShots("l840", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_1_customerTest : PaneShots("l840", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_2_startTest : PaneShots("l840", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_2_listTest : PaneShots("l840", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_2_invoiceTest : PaneShots("l840", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w1200dp-h840dp-land-mdpi")
class Pane_l840_2_customerTest : PaneShots("l840", 2f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_1_startTest : PaneShots("phone", 1f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_1_listTest : PaneShots("phone", 1f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_1_invoiceTest : PaneShots("phone", 1f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_1_customerTest : PaneShots("phone", 1f) { @Test fun shot() = scene("customer") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_2_startTest : PaneShots("phone", 2f) { @Test fun shot() = scene("start") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_2_listTest : PaneShots("phone", 2f) { @Test fun shot() = scene("list") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_2_invoiceTest : PaneShots("phone", 2f) { @Test fun shot() = scene("invoice") }
@RunWith(AndroidJUnit4::class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(qualifiers = "w360dp-h780dp-port-mdpi")
class Pane_phone_2_customerTest : PaneShots("phone", 2f) { @Test fun shot() = scene("customer") }
