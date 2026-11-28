package com.example.lumenai.data

import android.content.ContentResolver
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

/** Extracts text from common office containers without executing embedded content. */
class DocumentExtractor(private val resolver: ContentResolver) {
    fun extract(uri: Uri, displayName: String): String {
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                require(total <= MAX_BYTES) { "文件超过 12 MB。" }
                output.write(buffer, 0, n)
            }
            output.toByteArray()
        } ?: error("无法读取文件。")
        val lower = displayName.lowercase()
        return when {
            lower.endsWith(".txt") || lower.endsWith(".md") || lower.endsWith(".csv") || lower.endsWith(".json") || lower.endsWith(".xml") -> bytes.toString(Charsets.UTF_8)
            lower.endsWith(".docx") -> extractZipXml(bytes, "word/document.xml")
            lower.endsWith(".xlsx") -> extractXlsx(bytes)
            lower.endsWith(".pdf") -> extractPdf(bytes)
            else -> error("暂不支持该文件格式，请选择 TXT、MD、CSV、JSON、XML、PDF、DOCX 或 XLSX。")
        }.take(MAX_TEXT_CHARS)
    }

    private fun extractZipXml(bytes: ByteArray, entryName: String): String {
        val xml = readZipEntry(bytes, entryName) ?: error("Office 文档内容缺失或文件损坏。")
        return parseXmlText(xml)
    }

    private fun extractXlsx(bytes: ByteArray): String {
        val shared = readZipEntry(bytes, "xl/sharedStrings.xml")?.let(::parseSharedStrings).orEmpty()
        val sheets = mutableListOf<String>()
        for (index in 1..20) {
            val xml = readZipEntry(bytes, "xl/worksheets/sheet$index.xml") ?: break
            val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(xml), "UTF-8") }
            val rows = mutableListOf<String>()
            var inCell = false
            var cellType = ""
            var value = ""
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "c" -> { inCell = true; cellType = parser.getAttributeValue(null, "t") ?: ""; value = "" }
                        "v", "t" -> if (inCell) value = parser.nextText()
                    }
                } else if (event == XmlPullParser.END_TAG && parser.name == "c") {
                    val resolved = if (cellType == "s") shared.getOrNull(value.toIntOrNull() ?: -1).orEmpty() else value
                    rows += resolved
                    inCell = false
                } else if (event == XmlPullParser.END_TAG && parser.name == "row") {
                    if (rows.isNotEmpty()) rows += "\n"
                }
                event = parser.next()
            }
            if (rows.isNotEmpty()) sheets += rows.joinToString("\t")
        }
        return sheets.joinToString("\n").ifBlank { error("Excel 工作簿没有可提取的单元格文本。") }
    }

    private fun parseXmlText(bytes: ByteArray): String {
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
        val out = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "t") {
                val text = parser.nextText()
                if (text.isNotBlank()) out.append(text).append(' ')
            } else if (event == XmlPullParser.END_TAG && parser.name == "p") {
                out.append('\n')
            }
            event = parser.next()
        }
        return out.toString()
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val parser = Xml.newPullParser().apply { setInput(ByteArrayInputStream(bytes), "UTF-8") }
        val values = mutableListOf<String>()
        var current = StringBuilder()
        var inItem = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "si") {
                inItem = true
                current = StringBuilder()
            } else if (event == XmlPullParser.START_TAG && parser.name == "t" && inItem) {
                current.append(parser.nextText())
            } else if (event == XmlPullParser.END_TAG && parser.name == "si") {
                values += current.toString()
                inItem = false
            }
            event = parser.next()
        }
        return values
    }

    private fun readZipEntry(bytes: ByteArray, target: String): ByteArray? {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.name == target) {
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_BYTES) { "文档解压后的内容超过 12 MB。" }
                        output.write(buffer, 0, count)
                    }
                    return output.toByteArray()
                }
            }
        }
        return null
    }

    private fun extractPdf(bytes: ByteArray): String {
        val document = com.tom_roush.pdfbox.pdmodel.PDDocument.load(ByteArrayInputStream(bytes))
        return document.use { com.tom_roush.pdfbox.text.PDFTextStripper().getText(it) }
    }

    companion object {
        private const val MAX_BYTES = 12 * 1024 * 1024
        private const val MAX_TEXT_CHARS = 200_000
    }
}
