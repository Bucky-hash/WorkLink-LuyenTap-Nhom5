package com.example.worklink.data.cvparse

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import android.util.Xml
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser

/**
 * Đọc chữ từ file CV người dùng chọn (D1). Mọi xử lý trên máy, không gửi file ra mạng.
 *  - PDF có lớp chữ: PdfBox-Android (PDFTextStripper).
 *  - DOCX: mở như file zip, đọc word/document.xml, lấy chữ trong thẻ w:t, xuống dòng ở cuối mỗi đoạn w:p.
 *  - PDF dạng ảnh scan (gần như không có chữ): báo [Result.Scanned].
 */
class CvFileReader(context: Context) {

    private val resolver = context.applicationContext.contentResolver

    sealed interface Result {
        data class Text(val text: String) : Result
        /** Không phải PDF / DOCX. */
        object Unsupported : Result
        /** PDF không có lớp chữ (ảnh scan). */
        object Scanned : Result
        object Failed : Result
    }

    suspend fun read(uri: Uri): Result = withContext(Dispatchers.IO) {
        try {
            when (kindOf(uri)) {
                Kind.PDF -> {
                    val text = resolver.openInputStream(uri)?.use(::readPdf) ?: return@withContext Result.Failed
                    if (CvTextParser.hasReadableText(text)) Result.Text(text) else Result.Scanned
                }
                Kind.DOCX -> {
                    val text = resolver.openInputStream(uri)?.use(::readDocx) ?: return@withContext Result.Failed
                    if (CvTextParser.hasReadableText(text)) Result.Text(text) else Result.Failed
                }
                Kind.OTHER -> Result.Unsupported
            }
        } catch (e: Exception) {
            Log.w(TAG, "Không đọc được CV", e)
            Result.Failed
        }
    }

    private enum class Kind { PDF, DOCX, OTHER }

    private fun kindOf(uri: Uri): Kind {
        val type = resolver.getType(uri).orEmpty()
        val name = displayName(uri).lowercase()
        return when {
            type == MIME_PDF || name.endsWith(".pdf") -> Kind.PDF
            type == MIME_DOCX || name.endsWith(".docx") -> Kind.DOCX
            else -> Kind.OTHER
        }
    }

    private fun displayName(uri: Uri): String =
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
        }.orEmpty()

    private fun readPdf(input: InputStream): String =
        PDDocument.load(input).use { document -> PDFTextStripper().getText(document) }

    private fun readDocx(input: InputStream): String {
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == DOCX_BODY) return parseDocumentXml(zip)
                entry = zip.nextEntry
            }
        }
        return ""
    }

    /** Lấy chữ trong word/document.xml: w:t là chữ, w:tab là tab, w:br là xuống dòng, hết w:p là hết đoạn. */
    private fun parseDocumentXml(stream: InputStream): String {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")
        val out = StringBuilder()
        var inText = false
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "w:t" -> inText = true
                    "w:tab" -> out.append('\t')
                    "w:br", "w:cr" -> out.append('\n')
                }
                XmlPullParser.TEXT -> if (inText) out.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "w:t" -> inText = false
                    "w:p" -> out.append('\n')
                }
            }
            event = parser.next()
        }
        return out.toString()
    }

    companion object {
        const val MIME_PDF = "application/pdf"
        const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        val SUPPORTED_MIME_TYPES = arrayOf(MIME_PDF, MIME_DOCX)
        private const val DOCX_BODY = "word/document.xml"
        private const val TAG = "CvFileReader"
    }
}
