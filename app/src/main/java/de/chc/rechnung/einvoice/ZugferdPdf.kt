package de.chc.rechnung.einvoice

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentNameDictionary
import com.tom_roush.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode
import com.tom_roush.pdfbox.pdmodel.common.PDMetadata
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification
import com.tom_roush.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile
import com.tom_roush.pdfbox.pdmodel.graphics.color.PDOutputIntent
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Turns a rendered invoice PDF into a ZUGFeRD / Factur-X PDF/A-3b (0.9.0): sRGB output intent,
 * XMP metadata (PDF/A id + Factur-X extension schema), the CII XML embedded as an associated file
 * (AFRelationship "Alternative") and document info matching the XMP.
 */
object ZugferdPdf {

    data class Meta(val title: String, val author: String, val subject: String, val profile: ZugferdXml.Profile)

    private const val PRODUCER = "Kontor (Coors Software)"

    fun fileName(profile: ZugferdXml.Profile) = if (profile == ZugferdXml.Profile.XRECHNUNG) "xrechnung.xml" else "factur-x.xml"
    private fun conformance(profile: ZugferdXml.Profile) = if (profile == ZugferdXml.Profile.XRECHNUNG) "XRECHNUNG" else "EN 16931"

    /** In the app: the colour profile comes from the assets. */
    fun convert(context: Context, pdf: ByteArray, xml: String, meta: Meta, now: Calendar = Calendar.getInstance()): ByteArray {
        PDFBoxResourceLoader.init(context.applicationContext)
        return context.assets.open("icc/sRGB.icc").use { convert(pdf, xml, meta, it, now) }
    }

    fun convert(pdf: ByteArray, xml: String, meta: Meta, icc: InputStream, now: Calendar = Calendar.getInstance()): ByteArray {
        PDDocument.load(pdf).use { doc ->
            doc.version = 1.7f
            val catalog = doc.documentCatalog

            // Document info, identical to the XMP below (PDF/A requires both to match).
            val info = doc.documentInformation
            info.title = meta.title; info.author = meta.author; info.subject = meta.subject
            info.producer = PRODUCER; info.creator = PRODUCER
            info.creationDate = now; info.modificationDate = now
            info.keywords = null

            // Output intent (sRGB).
            if (catalog.outputIntents.isEmpty()) {
                val intent = PDOutputIntent(doc, icc)
                intent.info = "sRGB IEC61966-2.1"
                intent.outputCondition = "sRGB IEC61966-2.1"
                intent.outputConditionIdentifier = "sRGB IEC61966-2.1"
                intent.registryName = "http://www.color.org"
                catalog.addOutputIntent(intent)
            }

            // Embedded XML as associated file.
            val bytes = xml.toByteArray(Charsets.UTF_8)
            val name = fileName(meta.profile)
            val ef = PDEmbeddedFile(doc, ByteArrayInputStream(bytes))
            ef.subtype = "text/xml"
            ef.size = bytes.size
            ef.creationDate = now
            ef.modDate = now
            val spec = PDComplexFileSpecification()
            spec.file = name
            spec.fileUnicode = name
            spec.fileDescription = "Factur-X/ZUGFeRD Rechnungsdaten"
            spec.embeddedFile = ef
            spec.embeddedFileUnicode = ef
            spec.cosObject.setName("AFRelationship", "Alternative")
            val tree = PDEmbeddedFilesNameTreeNode()
            tree.names = mapOf(name to spec)
            val names = catalog.names ?: PDDocumentNameDictionary(catalog)
            names.embeddedFiles = tree
            catalog.names = names
            val af = COSArray(); af.add(spec)
            catalog.cosObject.setItem(COSName.getPDFName("AF"), af)

            // XMP metadata.
            val metadata = PDMetadata(doc)
            metadata.importXMPMetadata(xmp(meta, now).toByteArray(Charsets.UTF_8))
            catalog.metadata = metadata

            val out = ByteArrayOutputStream()
            doc.save(out)
            return out.toByteArray()
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun isoDate(c: Calendar): String {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT); f.timeZone = c.timeZone
        return f.format(c.time)
    }

    private fun xmp(meta: Meta, now: Calendar): String {
        val d = isoDate(now)
        fun prop(n: String, desc: String) = "<rdf:li rdf:parseType=\"Resource\"><pdfaProperty:name>$n</pdfaProperty:name><pdfaProperty:valueType>Text</pdfaProperty:valueType><pdfaProperty:category>external</pdfaProperty:category><pdfaProperty:description>$desc</pdfaProperty:description></rdf:li>"
        return "<?xpacket begin=\"﻿\" id=\"W5M0MpCehiHzreSzNTczkc9d\"?>" +
            "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">" +
            "<rdf:Description rdf:about=\"\" xmlns:pdfaid=\"http://www.aiim.org/pdfa/ns/id/\"><pdfaid:part>3</pdfaid:part><pdfaid:conformance>B</pdfaid:conformance></rdf:Description>" +
            "<rdf:Description rdf:about=\"\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\">" +
            "<dc:format>application/pdf</dc:format>" +
            "<dc:title><rdf:Alt><rdf:li xml:lang=\"x-default\">${esc(meta.title)}</rdf:li></rdf:Alt></dc:title>" +
            "<dc:creator><rdf:Seq><rdf:li>${esc(meta.author)}</rdf:li></rdf:Seq></dc:creator>" +
            "<dc:description><rdf:Alt><rdf:li xml:lang=\"x-default\">${esc(meta.subject)}</rdf:li></rdf:Alt></dc:description></rdf:Description>" +
            "<rdf:Description rdf:about=\"\" xmlns:pdf=\"http://ns.adobe.com/pdf/1.3/\"><pdf:Producer>$PRODUCER</pdf:Producer></rdf:Description>" +
            "<rdf:Description rdf:about=\"\" xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\"><xmp:CreatorTool>$PRODUCER</xmp:CreatorTool><xmp:CreateDate>$d</xmp:CreateDate><xmp:ModifyDate>$d</xmp:ModifyDate></rdf:Description>" +
            "<rdf:Description rdf:about=\"\" xmlns:pdfaExtension=\"http://www.aiim.org/pdfa/ns/extension/\" xmlns:pdfaSchema=\"http://www.aiim.org/pdfa/ns/schema#\" xmlns:pdfaProperty=\"http://www.aiim.org/pdfa/ns/property#\">" +
            "<pdfaExtension:schemas><rdf:Bag><rdf:li rdf:parseType=\"Resource\">" +
            "<pdfaSchema:schema>Factur-X PDFA Extension Schema</pdfaSchema:schema>" +
            "<pdfaSchema:namespaceURI>urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#</pdfaSchema:namespaceURI>" +
            "<pdfaSchema:prefix>fx</pdfaSchema:prefix><pdfaSchema:property><rdf:Seq>" +
            prop("DocumentFileName", "The name of the embedded XML document") +
            prop("DocumentType", "The type of the hybrid document in capital letters, e.g. INVOICE or ORDER") +
            prop("Version", "The actual version of the standard applying to the embedded XML document") +
            prop("ConformanceLevel", "The conformance level of the embedded XML document") +
            "</rdf:Seq></pdfaSchema:property></rdf:li></rdf:Bag></pdfaExtension:schemas></rdf:Description>" +
            "<rdf:Description rdf:about=\"\" xmlns:fx=\"urn:factur-x:pdfa:CrossIndustryDocument:invoice:1p0#\">" +
            "<fx:DocumentType>INVOICE</fx:DocumentType><fx:DocumentFileName>${fileName(meta.profile)}</fx:DocumentFileName>" +
            "<fx:Version>1.0</fx:Version><fx:ConformanceLevel>${conformance(meta.profile)}</fx:ConformanceLevel></rdf:Description>" +
            "</rdf:RDF></x:xmpmeta><?xpacket end=\"w\"?>"
    }
}
