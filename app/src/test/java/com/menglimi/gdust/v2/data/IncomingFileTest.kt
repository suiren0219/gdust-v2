package com.menglimi.gdust.v2.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class IncomingFileTest {
    @Test
    fun textSupportsUtf8BomUtf16AndGb18030() {
        val text = "课程表：周一\n高等数学\t第二节"
        assertEquals(text, decodeIncomingText(text.toByteArray()))
        assertEquals(text, decodeIncomingText(byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + text.toByteArray()))
        assertEquals(text, decodeIncomingText(byteArrayOf(0xff.toByte(), 0xfe.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(text, decodeIncomingText(text.toByteArray(Charset.forName("GB18030"))))
    }

    @Test
    fun oversizedAndBinaryTextAreRejectedWithoutPartialContent() {
        val error = assertThrows(IncomingFileException::class.java) {
            decodeIncomingText("字".repeat(MAX_INCOMING_TEXT_CHARS + 1).toByteArray())
        }
        assertTrue(error.message.orEmpty().contains("120000"))
        assertTrue(error.message.orEmpty().contains("未添加"))
        assertThrows(IncomingFileException::class.java) { decodeIncomingText(byteArrayOf(0, 1, 2, 3)) }
        assertThrows(IncomingFileException::class.java) { decodeIncomingText(byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte(), 0xff.toByte())) }
        assertThrows(IncomingFileException::class.java) { decodeIncomingText(" \n\t ".toByteArray()) }
    }

    @Test
    fun actualUnknownLengthStreamIsBoundedEvenIfItReturnsZero() {
        var bytesRead = 0
        val source = object : InputStream() {
            override fun read(): Int { bytesRead++; return 65 }
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = 0
        }
        val error = assertThrows(IncomingFileException::class.java) { readIncomingBytes(source) }
        assertTrue(error.message.orEmpty().contains("8 MiB"))
        assertEquals(MAX_INCOMING_FILE_BYTES + 1, bytesRead)
        assertEquals("abc", String(readIncomingBytes(ByteArrayInputStream("abc".toByteArray()))))
    }

    @Test
    fun contentSignaturePreventsSpoofedBinaryText() {
        assertEquals("application/pdf", incomingFileKind("file.txt", "text/plain", "%PDF-1.7\n".toByteArray()))
        assertEquals("image/png", incomingFileKind("file.txt", "text/plain",
            byteArrayOf(0x89.toByte(), 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a)))
        assertThrows(IncomingFileException::class.java) { incomingFileKind("file.txt", "text/plain", "MZbinary".toByteArray()) }
        assertThrows(IncomingFileException::class.java) { incomingFileKind("file.pdf", "application/pdf", "not PDF".toByteArray()) }
        assertThrows(IncomingFileException::class.java) { incomingFileKind("file.exe", "application/octet-stream", "not supported".toByteArray()) }
        assertEquals("text/calendar", incomingFileKind("calendar.ICS", "application/octet-stream", "BEGIN:VCALENDAR".toByteArray()))
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip -> entries.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
        } }
    }.toByteArray()

    private fun document(text: String): ByteArray = """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>$text</w:t></w:r></w:p></w:body></w:document>""".toByteArray()

    @Test
    fun docxExtractsOnlyBodyTextAndKeepsParagraphsAndTabs() {
        val xml = """<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>第一节</w:t><w:tab/><w:t>数学 &amp; 实验</w:t></w:r></w:p><w:p><w:r><w:t>第二节</w:t></w:r></w:p></w:body></w:document>""".toByteArray()
        val result = extractIncomingDocx(zip("[Content_Types].xml" to "<Types/>".toByteArray(),
            "word/document.xml" to xml, "word/ignored.xml" to "hidden".toByteArray()))
        assertEquals("第一节\t数学 & 实验\n第二节", result)
        assertFalse(result.contains("hidden"))
    }

    @Test
    fun docxRejectsPathTraversalTooManyEntriesAndLargeExpandedIgnoredEntries() {
        assertThrows(IncomingFileException::class.java) { extractIncomingDocx(zip("../file" to byteArrayOf(1))) }
        assertThrows(IncomingFileException::class.java) {
            extractIncomingDocx(zip(*(0..MAX_DOCX_ENTRIES).map { "entry-$it" to byteArrayOf(1) }.toTypedArray()))
        }
        val tooLarge = zip("word/media/ignored.bin" to ByteArray(MAX_DOCX_ENTRY_BYTES + 1))
        assertTrue(tooLarge.size < MAX_INCOMING_FILE_BYTES)
        assertThrows(IncomingFileException::class.java) { extractIncomingDocx(tooLarge) }
    }

    @Test
    fun docxRejectsEntityExpansionMissingBodyAndOverlongExtractedText() {
        val malicious = """<!DOCTYPE document [<!ENTITY xxe SYSTEM "https://example.invalid/private">]><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body><w:p><w:r><w:t>&xxe;</w:t></w:r></w:p></w:body></w:document>""".toByteArray()
        assertThrows(IncomingFileException::class.java) { extractDocxDocumentXml(malicious) }
        assertThrows(IncomingFileException::class.java) { extractIncomingDocx(zip("[Content_Types].xml" to "<Types/>".toByteArray())) }
        assertThrows(IncomingFileException::class.java) { extractDocxDocumentXml(document("字".repeat(MAX_INCOMING_TEXT_CHARS + 1))) }
    }

    @Test
    fun visibleNameDoesNotExposePathsOrControlCharacters() {
        assertEquals("作业.docx", safeIncomingFileName("C:\\private\\作业\n.docx"))
        assertEquals("导入文件", safeIncomingFileName("\u0000\n"))
        assertEquals(180, safeIncomingFileName("a".repeat(200)).length)
    }
}
