package de.chc.rechnung.scanner

import androidx.test.ext.junit.runners.AndroidJUnit4
import de.chc.rechnung.data.TaxRateType
import de.chc.rechnung.belege.text.DocumentTextSuggestions
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Scanner spike (S, 18.12.2026): applies the PDF-text parser (Belege item 3) to OCR text of the TEST documents from
 * tools/scanner-spike (make_docs.py → run_ocr.py) and writes a hit table to build/scanner-spike/hits.md.
 * Skipped when the spike files are not there (normal test runs). Measures, asserts nothing.
 */
@RunWith(AndroidJUnit4::class)
class OcrParserHitRateTest {
    private fun eur(s: String) = s.replace(".", "").replace(',', '.').toDouble()

    @Test fun hitRates() {
        val base = generateSequence(File("").absoluteFile) { it.parentFile }.map { File(it, "build/scanner-spike") }.firstOrNull { File(it, "docs/truth.json").exists() }
        assumeTrue("no spike files", base != null)
        val report = StringBuilder()
        for (variant in listOf("docs", "docs_flat", "docs_warp")) {
            val dir = File(base, variant).takeIf { it.isDirectory } ?: continue
            report.append("\n### ").append(when (variant) { "docs" -> "Rohbild"; "docs_flat" -> "mit Vorverarbeitung (Hintergrund ausgleichen, Kontrast)"; else -> "Handyfotos: Ecken erkannt + entzerrt + Vorverarbeitung" }).append("\n\n")
            report.append(table(dir))
        }
        File(base, "hits.md").writeText(report.toString())
        println(report)
    }

    private fun table(dir: File): String {
        val truth = JSONObject(File(dir.parentFile, "docs/truth.json").readText())
        val fields = listOf("Lieferant", "Datum", "Nummer", "Brutto", "Brutto je Satz")
        val rows = mutableListOf<Pair<String, List<Boolean?>>>()
        for (txt in dir.listFiles { f -> f.name.endsWith(".txt") }!!.sortedBy { it.name }) {
            val key = txt.name.substringBefore("__")
            val t = truth.optJSONObject(key)?.takeIf { it.optString("kind") in setOf("receipt", "invoice") } ?: continue
            val s = DocumentTextSuggestions.fromText(txt.readText(), LocalDate.of(2026, 12, 18))
            val rates = t.getJSONArray("rates")
            val expected = (0 until rates.length()).associate { i ->
                val r = rates.getJSONObject(i)
                (if (r.getInt("rate") == 7) TaxRateType.REDUCED else TaxRateType.STANDARD) to eur(r.getString("gross"))
            }
            val perRate: Boolean? = if (expected.size < 2) null
                else expected.all { (k, v) -> s.perRate[k]?.let { kotlin.math.abs(it - v) < 0.005 } == true }
            rows += txt.nameWithoutExtension to listOf(
                s.supplier == t.getString("supplier"),
                s.date == LocalDate.parse(t.getString("date"), DateTimeFormatter.ofPattern("dd.MM.yyyy")),
                s.receiptNumber == t.getString("number"),
                s.gross?.let { kotlin.math.abs(it - eur(t.getString("gross"))) < 0.005 } == true,
                perRate,
            )
        }
        val sb = StringBuilder("| Dokument | " + fields.joinToString(" | ") + " |\n|---|" + "---|".repeat(fields.size) + "\n")
        rows.forEach { (n, h) -> sb.append("| $n | " + h.joinToString(" | ") { when (it) { true -> "✓"; false -> "✗"; null -> "–" } } + " |\n") }
        sb.append("| **Trefferquote** | " + fields.indices.joinToString(" | ") { i ->
            val v = rows.mapNotNull { it.second[i] }; "${v.count { it }}/${v.size}"
        } + " |\n")
        return sb.toString()
    }
}
