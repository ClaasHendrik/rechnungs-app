package de.chc.rechnung.print

/** 1 mm in PDF points (a PDF/print point is always 1/72 inch, independent of screen density). */
const val MM_TO_PT = 72f / 25.4f

fun mmToPt(mm: Float): Float = mm * MM_TO_PT
