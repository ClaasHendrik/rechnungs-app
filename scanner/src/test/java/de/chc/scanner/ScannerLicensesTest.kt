package de.chc.scanner

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Everything the Scanner ships is named with its licence, also what is carried inside a library (libyuv in CameraX). */
class ScannerLicensesTest {
    @Test fun noticeNamesEverythingShipped() {
        val text = File("src/main/assets/licenses/NOTICE.txt").readText()
        val missing = listOf("Tesseract", "Leptonica", "libjpeg", "libpng", "CameraX", "Apache License",
            "libyuv", "Copyright 2011 The LibYuv Project Authors", "Neither the name of Google nor").filter { it !in text }
        assertEquals(emptyList<String>(), missing)
    }
}
