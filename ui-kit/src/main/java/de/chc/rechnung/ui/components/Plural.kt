package de.chc.rechnung.ui.components

/** „1 Rechnung“ / „3 Rechnungen“ instead of „Rechnung(en)“: the number with the matching form. */
fun counted(n: Int, one: String, many: String): String = "$n ${if (n == 1) one else many}"
