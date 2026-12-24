package com.menglimi.gdust.v2.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.StringReader
import java.io.Writer
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.XMLConstants
import javax.xml.parsers.SAXParserFactory

/** 已读取的本地草稿；不保留 Uri，也不会自行发送到网络。 */
data class IncomingFile(
    val name: String,
    val mimeType: String,
    val textContent: String? = null,
    val imageDataUrl: String? = null,
    val sizeBytes: Long,
)

/** 只向界面暴露本地提示，不携带文件内容、Uri 或底层异常链。 */
class IncomingFileException internal constructor(message: String) : IOException(message)

internal const val MAX_INCOMING_FILE_BYTES = 8 * 1024 * 1024
internal const val MAX_INCOMING_TEXT_CHARS = 120_000
internal const val MAX_DOCX_ENTRIES = 512
internal const val MAX_DOCX_ENTRY_BYTES = 8 * 1024 * 1024
internal const val MAX_DOCX_EXPANDED_BYTES = 24 * 1024 * 1024
private const val DOCX_MIME = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"

/** 只接受具备临时读取授权的 content Uri；元数据和实际流均有上限。 */
suspend fun readIncomingFile(context: Context, uri: Uri): IncomingFile = withContext(Dispatchers.IO) {
    if (uri.scheme != "content") throw IncomingFileException("请通过系统文件选择器或分享菜单选择本地文件。")
    val coroutine = currentCoroutineContext()
    try {
        val resolver = context.contentResolver
        var name = "导入文件"
        var declaredSize: Long? = null
        // 部分 provider 不提供元数据；仍以实际读取字节数为准。
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = safeIncomingFileName(cursor.getString(nameIndex))
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) declaredSize = cursor.getLong(sizeIndex)
                }
            }
        } catch (_: SecurityException) {
            throw IncomingFileException("没有读取此文件的权限，请重新选择或分享文件。")
        } catch (_: Exception) { /* 不可靠的元数据不影响有界读取。 */ }
        if ((declaredSize ?: 0) > MAX_INCOMING_FILE_BYTES) throw fileTooLarge()
        coroutine.ensureActive()
        val mime = resolver.getType(uri)?.substringBefore(';')?.lowercase(Locale.ROOT).orEmpty()
        val bytes = resolver.openInputStream(uri)?.use { readIncomingBytes(it) { coroutine.ensureActive() } }
            ?: throw IncomingFileException("无法打开此文件，请重新选择。")
        coroutine.ensureActive()
        val kind = incomingFileKind(name, mime, bytes)
        when {
            kind.startsWith("image/") -> {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) {
                    throw IncomingFileException("图片已损坏或格式不受支持，请换一张图片。")
                }
                if (options.outWidth > 8192 || options.outHeight > 8192 ||
                    options.outWidth.toLong() * options.outHeight > 32_000_000L) {
                    throw IncomingFileException("图片分辨率过大，请缩小到 3200 万像素以内、边长不超过 8192 后重试。")
                }
                IncomingFile(name, kind, imageDataUrl = "data:$kind;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}",
                    sizeBytes = bytes.size.toLong())
            }
            else -> {
                val text = when (kind) {
                    DOCX_MIME -> extractIncomingDocx(bytes) { coroutine.ensureActive() }
                    "application/pdf" -> extractIncomingPdf(context, bytes) { coroutine.ensureActive() }
                    else -> decodeIncomingText(bytes)
                }
                IncomingFile(name, kind, textContent = text, sizeBytes = bytes.size.toLong())
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: IncomingFileException) {
        throw error
    } catch (_: SecurityException) {
        throw IncomingFileException("没有读取此文件的权限，请重新选择或分享文件。")
    } catch (_: Exception) {
        throw IncomingFileException("无法读取此文件，可能已损坏、被加密或暂时不可用，请换一个文件重试。")
    }
}

internal fun safeIncomingFileName(value: String): String = value.substringAfterLast('/').substringAfterLast('\\')
    .filterNot { it.isISOControl() }.trim().take(180).ifBlank { "导入文件" }

private fun fileTooLarge() = IncomingFileException("文件超过 8 MiB 上限，已停止读取，请缩小文件后重试。")
private fun textTooLarge() = IncomingFileException("文件提取的文本超过 120000 字上限，未添加附件。请拆分文件后重试。")

internal fun readIncomingBytes(input: InputStream, checkActive: () -> Unit = {}): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        checkActive()
        val count = input.read(buffer, 0, minOf(buffer.size, MAX_INCOMING_FILE_BYTES + 1 - output.size()))
        if (count < 0) break
        if (count == 0) {
            val next = input.read()
            if (next < 0) break
            output.write(next)
        } else output.write(buffer, 0, count)
        if (output.size() > MAX_INCOMING_FILE_BYTES) throw fileTooLarge()
    }
    if (output.size() == 0) throw IncomingFileException("文件为空，无法添加附件。")
    return output.toByteArray()
}

internal fun incomingFileKind(name: String, mime: String, bytes: ByteArray): String {
    fun starts(vararg magic: Int): Boolean = bytes.size >= magic.size && magic.indices.all { (bytes[it].toInt() and 255) == magic[it] }
    val image = when {
        starts(0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a) -> "image/png"
        starts(0xff, 0xd8, 0xff) -> "image/jpeg"
        bytes.size >= 6 && String(bytes, 0, 6, Charsets.US_ASCII) in setOf("GIF87a", "GIF89a") -> "image/gif"
        bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP" -> "image/webp"
        else -> null
    }
    if (image != null) return image
    if (starts(0x25, 0x50, 0x44, 0x46, 0x2d)) return "application/pdf"
    val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
    if (starts(0x50, 0x4b, 0x03, 0x04)) {
        if (extension == "docx" || mime == DOCX_MIME) return DOCX_MIME
        throw IncomingFileException("此压缩包不是支持的 DOCX 文档，请选择文本、PDF、DOCX 或图片。")
    }
    if (extension in setOf("pdf", "docx") || mime in setOf("application/pdf", DOCX_MIME) ||
        mime.startsWith("image/") || extension in setOf("png", "jpg", "jpeg", "gif", "webp", "bmp", "heic")) {
        throw IncomingFileException("文件内容与标注格式不符，或图片格式不受支持，请重新导出文件。")
    }
    // 常见二进制文件不能因为后缀被改成 txt 而进入模型。
    if (starts(0x4d, 0x5a) || starts(0x7f, 0x45, 0x4c, 0x46) || starts(0xd0, 0xcf, 0x11, 0xe0) ||
        starts(0x1f, 0x8b) || starts(0x50, 0x4b)) {
        throw IncomingFileException("不支持此二进制文件，请转换为文本、PDF、DOCX 或图片。")
    }
    val types = mapOf("txt" to "text/plain", "md" to "text/markdown", "json" to "application/json",
        "csv" to "text/csv", "ics" to "text/calendar", "html" to "text/html", "htm" to "text/html",
        "xml" to "application/xml")
    types[extension]?.let { return it }
    if (mime in types.values || mime in setOf("text/xml", "application/ics", "application/icalendar")) return mime
    throw IncomingFileException("暂不支持此文件类型。可选择 TXT、MD、JSON、CSV、ICS、HTML、XML、DOCX、PDF 或常见图片。")
}

internal fun decodeIncomingText(bytes: ByteArray): String {
    fun starts(vararg prefix: Int) = bytes.size >= prefix.size && prefix.indices.all { (bytes[it].toInt() and 255) == prefix[it] }
    val (charset, offset) = when {
        starts(0x00, 0x00, 0xfe, 0xff) -> Charset.forName("UTF-32BE") to 4
        starts(0xff, 0xfe, 0x00, 0x00) -> Charset.forName("UTF-32LE") to 4
        starts(0xef, 0xbb, 0xbf) -> Charsets.UTF_8 to 3
        starts(0xff, 0xfe) -> Charsets.UTF_16LE to 2
        starts(0xfe, 0xff) -> Charsets.UTF_16BE to 2
        else -> Charsets.UTF_8 to 0
    }
    fun decode(encoding: Charset) = encoding.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString()
    val text = try {
        decode(charset)
    } catch (_: Exception) {
        if (offset != 0) throw IncomingFileException("文件编码无法识别，请另存为 UTF-8 后重试。")
        try { decode(Charset.forName("GB18030")) }
        catch (_: Exception) { throw IncomingFileException("文件不是可读文本，请另存为 UTF-8 或 GB18030 后重试。") }
    }
    if (text.length > MAX_INCOMING_TEXT_CHARS && text.trimStart().startsWith('{')) {
        val root = runCatching { McpJson.objectFrom(text, MAX_INCOMING_FILE_BYTES) }.getOrNull()
        if (root != null && root.has("schedule_name") && root.has("courses")) {
            return checkedIncomingText(text, MAX_INCOMING_FILE_BYTES)
        }
    }
    return checkedIncomingText(text)
}

internal fun checkedIncomingText(text: String, limit: Int = MAX_INCOMING_TEXT_CHARS): String {
    if (text.length > limit) throw textTooLarge()
    if (text.any { (it.isISOControl() && it !in "\n\r\t") || it == '\ufffd' }) {
        throw IncomingFileException("文件包含二进制或无法识别的字符，未添加附件，请转换为纯文本后重试。")
    }
    return text.trim().takeIf { it.isNotEmpty() }
        ?: throw IncomingFileException("文件没有可提取的文本。扫描件 PDF 请改用图片，或先进行 OCR。")
}

/** 不落盘解压；限制整个 ZIP 的条目数、每项及总展开量（包括不提取的条目）。 */
internal fun extractIncomingDocx(bytes: ByteArray, checkActive: () -> Unit = {}): String {
    var entries = 0
    var expanded = 0L
    var document: ByteArray? = null
    var hasContentTypes = false
    ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
        val buffer = ByteArray(8192)
        while (true) {
            checkActive()
            val entry = zip.nextEntry ?: break
            if (++entries > MAX_DOCX_ENTRIES) throw IncomingFileException("DOCX 包含过多内部文件，已拒绝读取。")
            if (entry.name.startsWith('/') || '\\' in entry.name || entry.name.split('/').any { it == ".." } ||
                entry.size > MAX_DOCX_ENTRY_BYTES) throw IncomingFileException("DOCX 内部文件不安全或展开后过大，已拒绝读取。")
            val capture = entry.name == "word/document.xml"
            if (capture && document != null) throw IncomingFileException("DOCX 包含重复正文，无法安全读取。")
            val output = if (capture) ByteArrayOutputStream() else null
            var entryBytes = 0L
            while (true) {
                checkActive()
                val count = zip.read(buffer)
                if (count < 0) break
                entryBytes += count
                expanded += count
                if (entryBytes > MAX_DOCX_ENTRY_BYTES || expanded > MAX_DOCX_EXPANDED_BYTES) {
                    throw IncomingFileException("DOCX 展开后超过安全大小上限，已停止读取，请精简文档后重试。")
                }
                output?.write(buffer, 0, count)
            }
            if (capture) document = output!!.toByteArray()
            if (entry.name == "[Content_Types].xml") hasContentTypes = true
            zip.closeEntry()
        }
    }
    if (!hasContentTypes || document == null) throw IncomingFileException("文件不是有效的 DOCX 文档，或缺少正文。")
    return extractDocxDocumentXml(document!!, checkActive)
}

internal fun extractDocxDocumentXml(xml: ByteArray, checkActive: () -> Unit = {}): String {
    val text = StringBuilder()
    val namespace = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    var inText = false
    fun append(value: String) {
        checkActive()
        if (text.length + value.length > MAX_INCOMING_TEXT_CHARS) throw textTooLarge()
        text.append(value)
    }
    // Android 的 SAX 实现并不支持所有 Xerces feature；先按确定编码解码并拒绝 DTD/实体声明，
    // 再尝试关闭各类外部资源，同时保留拒绝一切外部解析的 EntityResolver。
    val bom = when {
        xml.size >= 2 && xml[0] == 0xff.toByte() && xml[1] == 0xfe.toByte() -> Charsets.UTF_16LE to 2
        xml.size >= 2 && xml[0] == 0xfe.toByte() && xml[1] == 0xff.toByte() -> Charsets.UTF_16BE to 2
        xml.size >= 3 && xml[0] == 0xef.toByte() && xml[1] == 0xbb.toByte() && xml[2] == 0xbf.toByte() -> Charsets.UTF_8 to 3
        else -> Charsets.UTF_8 to 0
    }
    val xmlText = try {
        bom.first.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(xml, bom.second, xml.size - bom.second)).toString()
    } catch (_: Exception) { throw IncomingFileException("DOCX 正文编码无效，请重新导出文档。") }
    if (xmlText.contains("<!DOCTYPE", ignoreCase = true) || xmlText.contains("<!ENTITY", ignoreCase = true) ||
        '\u0000' in xmlText) throw IncomingFileException("DOCX 包含不安全的 XML 声明，已拒绝读取。")
    val factory = SAXParserFactory.newInstance().apply {
        isNamespaceAware = true
        listOf(
            XMLConstants.FEATURE_SECURE_PROCESSING to true,
            "http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
            "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false,
        ).forEach { (name, enabled) -> runCatching { setFeature(name, enabled) } }
    }
    val reader = factory.newSAXParser().xmlReader
    reader.entityResolver = org.xml.sax.EntityResolver { _, _ -> throw SAXException("外部实体已禁用") }
    reader.contentHandler = object : DefaultHandler() {
        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            checkActive()
            if (uri != namespace) return
            if (localName == "t") inText = true
            if (localName == "tab") append("\t")
            if (localName == "br" || localName == "cr") append("\n")
        }
        override fun characters(ch: CharArray, start: Int, length: Int) {
            if (inText) append(String(ch, start, length))
        }
        override fun endElement(uri: String, localName: String, qName: String) {
            checkActive()
            if (uri != namespace) return
            if (localName == "t") inText = false
            if (localName == "p") append("\n")
            if (localName == "tc") append("\t")
        }
    }
    try { reader.parse(InputSource(StringReader(xmlText))) }
    catch (error: IncomingFileException) { throw error }
    catch (cancelled: CancellationException) { throw cancelled }
    catch (_: SAXException) { throw IncomingFileException("DOCX 正文损坏或包含不安全的 XML，已拒绝读取。") }
    return checkedIncomingText(text.toString())
}

private fun extractIncomingPdf(context: Context, bytes: ByteArray, checkActive: () -> Unit): String {
    PDFBoxResourceLoader.init(context.applicationContext)
    val text = StringBuilder()
    PDDocument.load(ByteArrayInputStream(bytes), MemoryUsageSetting.setupMixed(4L * 1024 * 1024)).use { document ->
        checkActive()
        if (!document.currentAccessPermission.canExtractContent()) throw IncomingFileException("此 PDF 不允许提取文本，请先取得可读取的副本。")
        if (document.numberOfPages > 500) throw IncomingFileException("PDF 超过 500 页读取上限，请拆分文件后重试。")
        PDFTextStripper().writeText(document, object : Writer() {
            override fun write(chars: CharArray, offset: Int, length: Int) {
                checkActive()
                if (text.length + length > MAX_INCOMING_TEXT_CHARS) throw textTooLarge()
                text.append(chars, offset, length)
            }
            override fun flush() = Unit
            override fun close() = Unit
        })
    }
    return checkedIncomingText(text.toString())
}
