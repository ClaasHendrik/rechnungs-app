package de.chc.rechnung.ui.theme

import de.chc.rechnung.ui.components.greetingText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

/** 757 (style gap audit A16): greeting line on Start. */
class GreetingTest {
    @Test fun textFollowsTheTimeOfDay() {
        assertEquals("Guten Morgen!", greetingText(LocalTime.of(6, 0)))
        assertEquals("Guten Morgen!", greetingText(LocalTime.of(10, 59)))
        assertEquals("Guten Tag!", greetingText(LocalTime.of(11, 0)))
        assertEquals("Guten Tag!", greetingText(LocalTime.of(17, 59)))
        assertEquals("Guten Abend!", greetingText(LocalTime.of(18, 0)))
        assertEquals("Guten Abend!", greetingText(LocalTime.of(2, 0)))
    }

    @Test fun nordlichtIIHasNoGreetingAndEveryOtherStyleHasOne() {
        assertNull(AppStyles.NORDLICHT_II.spec.greetingFont)
        AppStyles.all.filter { it != AppStyles.NORDLICHT_II }.forEach {
            assertNotNull(it.id, it.spec.greetingFont)
            assertNotNull(it.id, it.light.extras.greetingColor)
            assertNotNull(it.id, it.dark.extras.greetingColor)
        }
    }
}
