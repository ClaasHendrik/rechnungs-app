package de.chc.rechnung.round722

import de.chc.rechnung.domain.PostalDirectory
import de.chc.rechnung.domain.PostalDirectory.Result
import de.chc.rechnung.ui.components.PostalCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

/** Build 722: bundled PLZ directory (GeoNames + OpenPLZ, union) and the PLZ ↔ Ort rules (D-3/D-4/D-6). */
class PostalDirectoryTest {
    companion object {
        @BeforeClass @JvmStatic fun load() {
            val dir = listOf("src/main/assets/plz", "app/src/main/assets/plz").map(::File).first { it.isDirectory }
            PostalDirectory.initFrom(PostalDirectory.COUNTRIES.associateWith { File(dir, "$it.tsv").inputStream() })
        }
    }

    @Test fun matchesIgnoringCaseUmlautsAndSuffixes() {
        assertTrue(PostalDirectory.check("Deutschland", "24937", "Flensburg") is Result.Match)
        assertTrue(PostalDirectory.check("Deutschland", "24937", "  flensburg ") is Result.Match)
        assertTrue(PostalDirectory.check("Deutschland", "60311", "Frankfurt") is Result.Match)          // "Frankfurt am Main"
        assertTrue(PostalDirectory.check("Deutschland", "80331", "Muenchen") is Result.Match)           // ü = ue
        assertTrue(PostalDirectory.check("Deutschland", "01829", "Wehlen") is Result.Match)             // "Stadt Wehlen"
        assertTrue(PostalDirectory.check("Österreich", "5572", "St. Andrä im Lungau") is Result.Match)
        assertTrue(PostalDirectory.check("AT", "1010", "Wien") is Result.Match)
    }

    @Test fun bothSourcesCount() {
        // Old name (GeoNames) and new merged municipality (OpenPLZ/OSM) are both accepted.
        assertTrue(PostalDirectory.check("Deutschland", "02730", "Ebersbach/Sachsen") is Result.Match)
        assertTrue(PostalDirectory.check("Deutschland", "02730", "Ebersbach-Neugersdorf") is Result.Match)
        // Large-customer PLZ only in GeoNames: the city, not the organisation name.
        assertTrue(PostalDirectory.check("Deutschland", "12345", "Berlin") is Result.Match)
        assertEquals(listOf("Berlin"), PostalDirectory.places("Deutschland", "12345"))
    }

    @Test fun mismatchAndUnknown() {
        val r = PostalDirectory.check("Deutschland", "24937", "TEST Musterstadt")
        assertTrue(r is Result.Mismatch)
        assertTrue(PostalDirectory.message(r, "24937")!!.contains("Flensburg"))
        assertEquals(Result.UnknownPostalCode, PostalDirectory.check("Deutschland", "00999", "TEST Ort"))
    }

    @Test fun notCheckedWhereRulesDontApply() {
        assertEquals(Result.NotChecked, PostalDirectory.check("Frankreich", "67000", "Strasbourg"))
        assertEquals(Result.NotChecked, PostalDirectory.check("Deutschland", "2493", "Flensburg"))  // format: other check
        assertEquals(Result.NotChecked, PostalDirectory.check("Deutschland", "24937", ""))
    }

    @Test fun autoFillOnlyIntoEmptyOrtAndOnlyWhenUnique() {
        assertEquals("Flensburg", PostalDirectory.autoFill("Deutschland", "24937", ""))
        assertNull(PostalDirectory.autoFill("Deutschland", "24937", "TEST Ort"))       // never overwrites
        assertNull(PostalDirectory.autoFill("Deutschland", "02730", ""))               // two places: suggestions only
        assertEquals(2, PostalDirectory.suggestions("Deutschland", "02730").size)
    }

    @Test fun confirmationBelongsToExactlyThatAddress() {
        val key = PostalDirectory.confirmationKey("Deutschland", "24937", "TEST Musterstadt")
        assertTrue(PostalCheck.ok("Deutschland", "24937", "TEST Musterstadt", key))
        assertFalse(PostalCheck.ok("Deutschland", "24937", "TEST Anderer Ort", key))
        assertEquals(key, PostalCheck.toStore("Deutschland", "24937", "TEST Musterstadt", key))
        // Once the address fits, nothing is stored.
        assertEquals("", PostalCheck.toStore("Deutschland", "24937", "Flensburg", PostalDirectory.confirmationKey("Deutschland", "24937", "Flensburg")))
        assertFalse(PostalCheck.fieldCheck("Deutschland", "24937", "TEST Musterstadt", "").ok)
    }
}
