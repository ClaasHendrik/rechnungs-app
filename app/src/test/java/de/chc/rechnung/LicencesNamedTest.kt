package de.chc.rechnung

import androidx.test.core.app.ApplicationProvider
import de.chc.rechnung.ui.screens.licensesText
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Parts carried inside a library count, too: their licence asks for its text in the app. */
@RunWith(RobolectricTestRunner::class)
class LicencesNamedTest {
    @Test fun partsInsideLibrariesAreNamedWithTheirText() {
        val text = licensesText(ApplicationProvider.getApplicationContext())
        val missing = listOf(
            "Protocol Buffers – Google LLC", "BSD-Lizenz (3 Klauseln)", "Copyright 2008 Google Inc.", "Neither the name of Google Inc.",
            "Bouncy Castle", "Apache License",
        ).filter { it !in text }
        assertEquals(emptyList<String>(), missing)
    }
}
