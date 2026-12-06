package de.chc.kontor.desktop

import de.chc.kontor.desktop.stand.StandStore
import de.chc.kontor.desktop.ui.AppState
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** App 1 Büro UI state: arrow-key navigation and PC view preferences (moved from LevelATest at the core split). */
class BueroStateTest {
    @Test fun arrowKeysMoveTheSelection() {
        val st = AppState(StandStore(Files.createTempDirectory("kh").toFile()))
        var sel: Long? = null
        fun reg() { st.listNav = AppState.ListNav(listOf(5L, 3L, 9L), sel) { sel = it } }
        reg(); assertTrue(st.moveSelection(1)); assertEquals(5L, sel)
        reg(); st.moveSelection(1); assertEquals(3L, sel)
        reg(); st.moveSelection(1); reg(); st.moveSelection(1); assertEquals(9L, sel) // stops at the end
        reg(); st.moveSelection(-1); assertEquals(3L, sel)
        st.listNav = null; assertEquals(false, st.moveSelection(1))
    }

    @Test fun pcPreferencesPersist() {
        val home = Files.createTempDirectory("kh").toFile()
        val a = AppState(StandStore(home))
        assertEquals(null, a.legibleOverride); assertTrue(a.showHelp)
        a.setLegible(true); a.setHelp(false)
        val b = AppState(StandStore(home))
        assertEquals(true, b.legibleOverride); assertEquals(false, b.showHelp)
        b.setLegible(null)
        assertEquals(null, AppState(StandStore(home)).legibleOverride)
    }
}
