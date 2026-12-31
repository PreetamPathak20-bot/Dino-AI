package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.StudyPdfContent
import java.io.File
import java.io.FileOutputStream
import java.util.zip.Inflater

object PdfAndFileUtils {

    private const val PAGE_WIDTH = 595 // A4 points
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 44

    fun getStudyPdfDir(context: Context): File {
        val dir = File(context.filesDir, "study_pdfs")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getWhiteboardDir(context: Context): File {
        val dir = File(context.filesDir, "whiteboards")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Generates a real, multi-page A4 PDF using Android PdfDocument and stores it in offline filesDir.
     */
    fun generateRealStudyPdf(context: Context, content: StudyPdfContent): File {
        val pdf = PdfDocument()
        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas
        var y = MARGIN.toFloat()

        val headerPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val titlePaint = TextPaint().apply {
            color = Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = TextPaint().apply {
            color = Color.parseColor("#93C5FD")
            textSize = 11f
            isAntiAlias = true
        }
        val h2Paint = TextPaint().apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = TextPaint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11f
            isAntiAlias = true
        }
        val footerPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val accentBoxPaint = Paint().apply {
            color = Color.parseColor("#EEF2FF")
            style = Paint.Style.FILL
        }
        val usableWidth = PAGE_WIDTH - MARGIN * 2

        fun drawFooter() {
            canvas.drawText(
                "Dino AI Study Notes  •  ${content.subject} (${content.classLevel})",
                MARGIN.toFloat(),
                (PAGE_HEIGHT - 22).toFloat(),
                footerPaint
            )
            canvas.drawText(
                "Page $pageNumber",
                (PAGE_WIDTH - MARGIN - 45).toFloat(),
                (PAGE_HEIGHT - 22).toFloat(),
                footerPaint
            )
        }

        fun newPage() {
            drawFooter()
            pdf.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            y = MARGIN.toFloat()
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > PAGE_HEIGHT - 46) {
                newPage()
            }
        }

        fun drawWrapped(text: String, paint: TextPaint, indent: Int = 0, extraSpacing: Float = 8f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder.obtain(
                text, 0, text.length, paint, (usableWidth - indent).coerceAtLeast(100)
            )
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2.5f, 1.15f)
                .build()
            ensureSpace(layout.height + extraSpacing)
            canvas.save()
            canvas.translate((MARGIN + indent).toFloat(), y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraSpacing
        }

        fun drawSectionTitle(label: String) {
            ensureSpace(34f)
            y += 6f
            canvas.drawText(label, MARGIN.toFloat(), y + 14f, h2Paint)
            y += 22f
            val linePaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                strokeWidth = 1f
            }
            canvas.drawLine(MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y, linePaint)
            y += 10f
        }

        // Cover Header Band
        canvas.drawRoundRect(
            MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(), y + 96f, 12f, 12f, headerPaint
        )
        val tLayout = StaticLayout.Builder.obtain(
            content.title, 0, content.title.length, titlePaint, usableWidth - 32
        ).setMaxLines(2).build()
        canvas.save()
        canvas.translate((MARGIN + 16).toFloat(), y + 18f)
        tLayout.draw(canvas)
        canvas.restore()
        canvas.drawText(
            "${content.subject}  •  ${content.classLevel}  •  ${content.difficulty}  •  Dino AI",
            (MARGIN + 16).toFloat(),
            y + 78f,
            metaPaint
        )
        y += 116f

        if (content.introduction.isNotBlank()) {
            drawSectionTitle("Topic Introduction")
            drawWrapped(content.introduction, bodyPaint)
        }
        if (content.keyConcepts.isNotEmpty()) {
            drawSectionTitle("Key Concepts")
            content.keyConcepts.forEach { drawWrapped("• $it", bodyPaint, indent = 8, extraSpacing = 5f) }
        }
        if (content.detailedExplanations.isNotEmpty()) {
            drawSectionTitle("Detailed Explanations")
            content.detailedExplanations.forEach { sec ->
                val boldSub = TextPaint(bodyPaint).apply {
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    color = Color.parseColor("#0F172A")
                }
                drawWrapped(sec.heading, boldSub, extraSpacing = 3f)
                drawWrapped(sec.body, bodyPaint, extraSpacing = 10f)
            }
        }
        if (content.definitions.isNotEmpty()) {
            drawSectionTitle("Key Definitions")
            content.definitions.forEach { def ->
                drawWrapped("${def.term}: ${def.definition}", bodyPaint, indent = 6, extraSpacing = 6f)
            }
        }
        if (content.formulas.isNotEmpty()) {
            drawSectionTitle("Important Formulas & Rules")
            content.formulas.forEach { formula ->
                val layout = StaticLayout.Builder.obtain(
                    formula, 0, formula.length, bodyPaint, usableWidth - 24
                ).build()
                ensureSpace(layout.height + 16f)
                canvas.drawRoundRect(
                    MARGIN.toFloat(), y, (PAGE_WIDTH - MARGIN).toFloat(),
                    y + layout.height + 12f, 6f, 6f, accentBoxPaint
                )
                canvas.save()
                canvas.translate((MARGIN + 12).toFloat(), y + 6f)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + 18f
            }
        }
        if (content.examples.isNotEmpty()) {
            drawSectionTitle("Worked Examples")
            content.examples.forEachIndexed { idx, ex ->
                drawWrapped("Example ${idx + 1}: $ex", bodyPaint, extraSpacing = 8f)
            }
        }
        if (content.importantPoints.isNotEmpty()) {
            drawSectionTitle("Important Exam Points")
            content.importantPoints.forEach { drawWrapped("★ $it", bodyPaint, indent = 6, extraSpacing = 5f) }
        }
        if (content.practiceQuestions.isNotEmpty()) {
            drawSectionTitle("Practice Questions (CBSE Pattern)")
            content.practiceQuestions.forEachIndexed { idx, q ->
                drawWrapped("Q${idx + 1}. $q", bodyPaint, extraSpacing = 7f)
            }
        }
        if (content.revisionSummary.isNotBlank()) {
            drawSectionTitle("Quick Revision Summary")
            drawWrapped(content.revisionSummary, bodyPaint, extraSpacing = 12f)
        }

        drawFooter()
        pdf.finishPage(page)

        val safeName = content.title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
            .ifBlank { "study_notes" }
        val file = File(getStudyPdfDir(context), "${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun saveWhiteboardPng(context: Context, bitmap: Bitmap, title: String): File {
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(30).ifBlank { "board" }
        val file = File(getWhiteboardDir(context), "${safeName}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 95, it) }
        return file
    }

    fun saveWhiteboardPdf(context: Context, bitmap: Bitmap, title: String): File {
        val pdf = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create()
        val page = pdf.startPage(info)
        page.canvas.drawColor(Color.WHITE)
        page.canvas.drawBitmap(bitmap, 0f, 0f, null)
        pdf.finishPage(page)
        val safeName = title.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(30).ifBlank { "board" }
        val file = File(getStudyPdfDir(context), "WB_${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun openPdfExternally(context: Context, file: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Copies an uploaded PDF/text file into app-private offline storage and performs
     * lightweight readable text extraction (FlateDecode streams + plain PDF text operators).
     * If a PDF is image-scanned / encrypted, returns blank text so the UI honestly informs the student.
     */
    fun copyAndExtractDocument(context: Context, uri: Uri, displayName: String): Pair<File, String> {
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").take(60)
            .ifBlank { "document.pdf" }
        val target = File(getStudyPdfDir(context), "DOC_${System.currentTimeMillis()}_$safeName")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Could not read selected file.")
        if (bytes.size > 12 * 1024 * 1024) {
            throw IllegalArgumentException("Please select a file smaller than 12 MB.")
        }
        target.writeBytes(bytes)

        val extracted = if (safeName.lowercase().endsWith(".txt") || safeName.lowercase().endsWith(".md")) {
            String(bytes, Charsets.UTF_8)
        } else {
            extractTextFromPdfBytes(bytes)
        }
        return target to extracted.trim().take(100_000)
    }

    private fun extractTextFromPdfBytes(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val out = StringBuilder()

        // 1. Decompress FlateDecode streams safely
        val streamRegex = Regex("stream\\r?\\n([\\s\\S]*?)\\r?\\nendstream")
        var count = 0
        for (match in streamRegex.findAll(raw)) {
            if (count++ > 40) break
            val streamBytes = match.groupValues[1].toByteArray(Charsets.ISO_8859_1)
            val decoded = try {
                val inflater = Inflater()
                inflater.setInput(streamBytes)
                val buf = ByteArray(16384)
                val baos = java.io.ByteArrayOutputStream()
                var loops = 0
                while (!inflater.finished() && loops++ < 64) {
                    val n = inflater.inflate(buf)
                    if (n == 0) break
                    baos.write(buf, 0, n)
                }
                inflater.end()
                baos.toString(Charsets.ISO_8859_1.name())
            } catch (_: Exception) {
                match.groupValues[1]
            }
            extractTjStrings(decoded, out)
            if (out.length > 40_000) break
        }
        // Fallback pass on raw bytes if streams yielded nothing
        if (out.isBlank()) {
            extractTjStrings(raw, out)
        }
        return out.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun extractTjStrings(content: String, out: StringBuilder) {
        val literalRegex = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)")
        for (m in literalRegex.findAll(content)) {
            val cleaned = m.groupValues[1]
                .replace("\\n", "\n")
                .replace("\\r", " ")
                .replace("\\t", " ")
                .replace("\\(", "(")
                .replace("\\)", ")")
                .replace("\\\\", "\\")
            if (cleaned.any { it.isLetterOrDigit() } && cleaned.length >= 2) {
                out.append(cleaned).append(' ')
            }
        }
    }

    fun listOfflinePdfs(context: Context): List<File> =
        getStudyPdfDir(context).listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".pdf") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
}
