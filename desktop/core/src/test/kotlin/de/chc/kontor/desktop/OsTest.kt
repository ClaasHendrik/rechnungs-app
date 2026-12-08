package de.chc.kontor.desktop

import de.chc.kontor.desktop.platform.Os
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** OS differences (D-W9): data folder, Linux mail hand-off. Windows MAPI stays a manual check on Windows. */
class OsTest {
    @Test fun dataFolderPerSystem() {
        val env = mapOf("LOCALAPPDATA" to "C:/Users/TEST/AppData/Local")
        assertEquals(File("C:/Users/TEST/AppData/Local", "Kontor"), Os.dataHome(env::get, "/home/test", Os.Kind.WINDOWS))
        assertEquals(File("/home/test/.local/share", "Kontor"), Os.dataHome({ null }, "/home/test", Os.Kind.LINUX))
        assertEquals(File("/data/x", "Kontor"), Os.dataHome(mapOf("XDG_DATA_HOME" to "/data/x")::get, "/home/test", Os.Kind.LINUX))
        assertEquals(File("/home/test/Library/Application Support/Kontor"), Os.dataHome({ null }, "/home/test", Os.Kind.MAC))
    }

    // The Linux mail helpers are only used on Linux; their expected values use Linux paths.
    @Test fun thunderbirdComposeArgument() {
        if (Os.kind != Os.Kind.LINUX) return
        val a = Os.thunderbirdCompose("test@example.com", "Rechnung TEST 2026-001, Tom's", listOf(File("/tmp/Ordner mit Leer/Rechnung 1.pdf"), File("/tmp/b.pdf")))
        assertEquals("to='test@example.com',subject='Rechnung TEST 2026-001  Tom’s',attachment='file:///tmp/Ordner%20mit%20Leer/Rechnung%201.pdf,file:///tmp/b.pdf'", a)
        assertEquals("attachment='file:///tmp/b.pdf'", Os.thunderbirdCompose("", "", listOf(File("/tmp/b.pdf"))))
    }

    @Test fun xdgEmailArguments() {
        if (Os.kind != Os.Kind.LINUX) return
        assertEquals(listOf("xdg-email", "--subject", "S", "--attach", "/tmp/a.pdf", "x@example.com"),
            Os.xdgEmail("x@example.com", "S", listOf(File("/tmp/a.pdf"))))
    }

    private fun fakeProgram(dir: File, name: String, exit: Int = 0): File = File(dir, name).apply {
        writeText("#!/bin/sh\nprintf '%s\\n' \"\$@\" > \"\$0.args\"\nexit $exit\n"); setExecutable(true)
    }

    @Test fun linuxMailPrefersThunderbirdThenDefault() {
        if (Os.kind != Os.Kind.LINUX) return
        val bin = Files.createTempDirectory("bin").toFile()
        val pdf = File(bin, "TEST.pdf").apply { writeText("x") }
        assertFalse(Os.mailLinux("a@example.com", "S", listOf(pdf), bin.path)) // nothing installed
        fakeProgram(bin, "xdg-email")
        assertTrue(Os.mailLinux("a@example.com", "S", listOf(pdf), bin.path))
        assertEquals(listOf("--subject", "S", "--attach", pdf.absolutePath, "a@example.com"), File(bin, "xdg-email.args").readLines())
        fakeProgram(bin, "thunderbird")
        assertTrue(Os.mailLinux("a@example.com", "S", listOf(pdf), bin.path))
        Thread.sleep(500) // started detached
        assertEquals(listOf("-compose", Os.thunderbirdCompose("a@example.com", "S", listOf(pdf))), File(bin, "thunderbird.args").readLines())
        fakeProgram(bin, "thunderbird").delete(); fakeProgram(bin, "xdg-email", exit = 3)
        assertFalse(Os.mailLinux("a@example.com", "S", listOf(pdf), bin.path))
        assertNull(Os.which("gibt-es-nicht", bin.path))
    }
}
