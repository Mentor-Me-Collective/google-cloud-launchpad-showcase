package com.example.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.data.model.ClinicalVisitSynthesis
import com.example.data.model.MedicationItem
import com.example.data.model.PatientDemographics
import com.example.data.model.SymptomLog
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GeneratedPdfExport(
    val file: File,
    val contentUri: android.net.Uri
)

/**
 * Generates a formatted, multi-page US-Letter clinician-ready PDF document using
 * Android's built-in PdfDocument API (with a pure-Kotlin PDF-1.4 fallback for
 * headless JVM test environments lacking native Skia PDF libraries) and exposes
 * it securely via FileProvider.
 */
object VisitBriefPdfExporter {

    private const val PAGE_WIDTH = 612
    private const val PAGE_HEIGHT = 792
    private const val MARGIN_X = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2)
    private const val FOOTER_Y = 762f

    private data class ExportBlock(
        val text: String,
        val isSectionTitle: Boolean = false,
        val bold: Boolean = false,
        val color: Int? = null,
        val spaceAfter: Float = 0f
    )

    fun generateClinicianBriefPdf(
        context: Context,
        synthesis: ClinicalVisitSynthesis,
        logs: List<SymptomLog>,
        medications: List<MedicationItem>,
        demographics: PatientDemographics,
        anonymizeDemographics: Boolean
    ): GeneratedPdfExport {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Remove previous temporary brief exports to minimize on-disk PHI retention
        exportsDir.listFiles()?.forEach { it.delete() }

        val timestampTag = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val pdfFile = File(exportsDir, "HerSignal_Clinician_Brief_$timestampTag.pdf")

        val generatedAt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US).format(Date())
        val blocks = buildReportBlocks(
            synthesis = synthesis,
            logs = logs,
            medications = medications,
            demographics = demographics,
            anonymizeDemographics = anonymizeDemographics
        )

        val renderedNative = tryRenderWithAndroidPdfDocument(
            pdfFile = pdfFile,
            title = "HERSIGNAL CLINICAL VISIT SUMMARY",
            subtitle = "Longitudinal Symptom Synthesis • Generated $generatedAt",
            blocks = blocks
        )

        if (!renderedNative) {
            writeFallbackPdf14(
                pdfFile = pdfFile,
                title = "HERSIGNAL CLINICAL VISIT SUMMARY",
                subtitle = "Longitudinal Symptom Synthesis - Generated $generatedAt",
                blocks = blocks
            )
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        return GeneratedPdfExport(file = pdfFile, contentUri = uri)
    }

    private fun buildReportBlocks(
        synthesis: ClinicalVisitSynthesis,
        logs: List<SymptomLog>,
        medications: List<MedicationItem>,
        demographics: PatientDemographics,
        anonymizeDemographics: Boolean
    ): List<ExportBlock> = buildList {
        add(ExportBlock("PATIENT IDENTIFICATION & PRIVACY MODE", isSectionTitle = true))
        if (anonymizeDemographics || !demographics.hasEnteredProfile) {
            add(
                ExportBlock(
                    text = "Profile Mode: ANONYMIZED / BIAS-MITIGATED CLINICAL BRIEF",
                    bold = true,
                    color = Color.rgb(15, 118, 110)
                )
            )
            add(
                ExportBlock(
                    text = "Patient Reference Token: ${demographics.medicalRecordToken} • Direct Identifiers: [REDACTED / ISOLATED ON DEVICE]",
                    spaceAfter = 10f
                )
            )
        } else {
            add(ExportBlock(demographics.formattedIdentityLine(), bold = true))
            add(
                ExportBlock(
                    text = "Demographics attached from device-local encrypted vault at export time only.",
                    spaceAfter = 10f
                )
            )
        }

        val avgSeverity = if (logs.isNotEmpty()) logs.map { it.severity }.average() else 0.0
        val peakSeverity = logs.maxOfOrNull { it.severity } ?: 0
        val severeCount = logs.count { it.severity >= 7 }
        add(ExportBlock("LONGITUDINAL SEVERITY SCORING (${logs.size} ENTRIES)", isSectionTitle = true))
        add(
            ExportBlock(
                text = String.format(
                    Locale.US,
                    "Average Severity: %.1f/10   |   Peak Flare: %d/10   |   Severe Flares (>=7/10): %d",
                    avgSeverity,
                    peakSeverity,
                    severeCount
                ),
                bold = true
            )
        )
        add(ExportBlock("Trend Assessment: ${synthesis.severityTrendSummary}", spaceAfter = 10f))

        add(ExportBlock("CLINICAL EXECUTIVE OVERVIEW", isSectionTitle = true))
        add(ExportBlock(synthesis.executiveOverview, spaceAfter = 10f))

        if (synthesis.recurringPatterns.isNotEmpty()) {
            add(ExportBlock("IDENTIFIED SYMPTOM & TRIGGER PATTERNS", isSectionTitle = true))
            synthesis.recurringPatterns.forEachIndexed { i, pattern ->
                add(
                    ExportBlock(
                        text = "• $pattern",
                        spaceAfter = if (i == synthesis.recurringPatterns.lastIndex) 10f else 0f
                    )
                )
            }
        }

        if (synthesis.reportedIssues.isNotEmpty()) {
            add(ExportBlock("KEY PATIENT-REPORTED ISSUES", isSectionTitle = true))
            synthesis.reportedIssues.forEachIndexed { i, issue ->
                add(
                    ExportBlock(
                        text = "• $issue",
                        spaceAfter = if (i == synthesis.reportedIssues.lastIndex) 10f else 0f
                    )
                )
            }
        }

        add(ExportBlock("CITATION-BACKED CLINICAL FINDINGS", isSectionTitle = true))
        synthesis.bullets.forEachIndexed { idx, bullet ->
            add(ExportBlock("${idx + 1}. ${bullet.text} ${bullet.citationLabel}", spaceAfter = 4f))
        }
        add(ExportBlock("", spaceAfter = 8f))

        add(ExportBlock("ACTIVE MEDICATIONS & REPORTED EFFICACY", isSectionTitle = true))
        medications.forEach { med ->
            add(ExportBlock("${med.name} (${med.dosage}) — ${med.schedule} [${med.status}]", bold = true))
            add(ExportBlock("Reported Effect: ${med.reportedEffect}", spaceAfter = 4f))
        }
        add(ExportBlock("", spaceAfter = 8f))

        add(ExportBlock("TIMESTAMPED SYMPTOM AUDIT TRAIL", isSectionTitle = true))
        logs.forEach { log ->
            val medSuffix = log.medicationTaken?.takeIf { it.isNotBlank() }?.let { " | Med: $it" }.orEmpty()
            add(
                ExportBlock(
                    text = "[${log.id}] ${log.formattedDate} • ${log.category} • Severity ${log.severity}/10$medSuffix",
                    bold = true
                )
            )
            add(ExportBlock("Verbatim: \"${log.transcript}\"", spaceAfter = 5f))
        }
    }

    private fun tryRenderWithAndroidPdfDocument(
        pdfFile: File,
        title: String,
        subtitle: String,
        blocks: List<ExportBlock>
    ): Boolean {
        val document = PdfDocument()
        return try {
            val writer = PdfPageWriter(document)
            writer.drawBanner(title = title, subtitle = subtitle)
            blocks.forEach { block ->
                when {
                    block.isSectionTitle -> writer.drawSectionTitle(block.text)
                    block.text.isNotEmpty() -> writer.drawWrappedText(block.text, block.bold, block.color)
                }
                if (block.spaceAfter > 0f) writer.addSpace(block.spaceAfter)
            }
            writer.finish()
            FileOutputStream(pdfFile).use { out ->
                document.writeTo(out)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { document.close() }
        }
    }

    private fun writeFallbackPdf14(
        pdfFile: File,
        title: String,
        subtitle: String,
        blocks: List<ExportBlock>
    ) {
        val rawLines = buildList {
            add(title)
            add(subtitle)
            add("----------------------------------------------------------------------")
            blocks.forEach { block ->
                if (block.text.isNotEmpty()) {
                    wrapPlainAscii(block.text, 84).forEach { add(it) }
                }
                if (block.isSectionTitle || block.spaceAfter >= 8f) add("")
            }
        }

        val linesPerPage = 44
        val pages = rawLines.chunked(linesPerPage).ifEmpty { listOf(listOf(title)) }

        val out = ByteArrayOutputStream()
        fun writeAscii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))

        writeAscii("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()

        val pageCount = pages.size
        // Object layout: 1=Catalog, 2=Pages, 3=Font, then per-page (PageObj, ContentObj)
        val totalObjects = 3 + pageCount * 2

        fun beginObj(id: Int) {
            offsets.add(out.size())
            writeAscii("$id 0 obj\n")
        }

        val pageObjectIds = (0 until pageCount).map { 4 + it * 2 }

        beginObj(1)
        writeAscii("<< /Type /Catalog /Pages 2 0 R >>\nendobj\n")

        beginObj(2)
        writeAscii("<< /Type /Pages /Kids [${pageObjectIds.joinToString(" ") { "$it 0 R" }}] /Count $pageCount >>\nendobj\n")

        beginObj(3)
        writeAscii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n")

        pages.forEachIndexed { idx, pageLines ->
            val pageObjId = 4 + idx * 2
            val contentObjId = pageObjId + 1

            val streamBuilder = StringBuilder()
            streamBuilder.append("BT\n/F1 10 Tf\n44 748 Td\n14 TL\n")
            pageLines.forEachIndexed { lineIdx, line ->
                val escaped = sanitizePdfAscii(line)
                if (lineIdx == 0) {
                    streamBuilder.append("($escaped) Tj\n")
                } else {
                    streamBuilder.append("T* ($escaped) Tj\n")
                }
            }
            streamBuilder.append("ET\n")
            val streamBytes = streamBuilder.toString().toByteArray(Charsets.US_ASCII)

            beginObj(pageObjId)
            writeAscii(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] " +
                    "/Resources << /Font << /F1 3 0 R >> >> /Contents $contentObjId 0 R >>\nendobj\n"
            )

            beginObj(contentObjId)
            writeAscii("<< /Length ${streamBytes.size} >>\nstream\n")
            out.write(streamBytes)
            writeAscii("\nendstream\nendobj\n")
        }

        val xrefOffset = out.size()
        writeAscii("xref\n0 ${totalObjects + 1}\n")
        writeAscii("0000000000 65535 f \n")
        offsets.forEach { offset ->
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        writeAscii("trailer\n<< /Size ${totalObjects + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")

        FileOutputStream(pdfFile).use { fos ->
            fos.write(out.toByteArray())
        }
    }

    private fun sanitizePdfAscii(input: String): String {
        val normalized = input
            .replace("•", "-")
            .replace("—", "-")
            .replace("≥", ">=")
        val sb = StringBuilder()
        for (ch in normalized) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '(' -> sb.append("\\(")
                ')' -> sb.append("\\)")
                in ' '..'~' -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString()
    }

    private fun wrapPlainAscii(text: String, maxChars: Int): List<String> {
        val result = mutableListOf<String>()
        text.split("\n").forEach { para ->
            if (para.isBlank()) {
                result.add("")
            } else {
                var current = StringBuilder()
                para.split(" ").forEach { word ->
                    if (current.isEmpty()) {
                        current.append(word)
                    } else if (current.length + 1 + word.length <= maxChars) {
                        current.append(' ').append(word)
                    } else {
                        result.add(current.toString())
                        current = StringBuilder(word)
                    }
                }
                if (current.isNotEmpty()) result.add(current.toString())
            }
        }
        return result
    }

    private class PdfPageWriter(private val document: PdfDocument) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY = 48f

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 118, 110)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 1f
        }
        private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8.5f
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            currentPage?.let {
                drawFooter()
                document.finishPage(it)
            }
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(pageInfo)
            canvas = currentPage?.canvas
            cursorY = 48f
        }

        private fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > FOOTER_Y - 18f) {
                startNewPage()
            }
        }

        fun drawBanner(title: String, subtitle: String) {
            val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 118, 110)
            }
            canvas?.drawRect(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + 48f, bannerPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(204, 251, 241)
                textSize = 9.5f
            }
            canvas?.drawText(title, MARGIN_X + 14f, cursorY + 21f, titlePaint)
            canvas?.drawText(subtitle, MARGIN_X + 14f, cursorY + 37f, subPaint)
            cursorY += 66f
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(28f)
            canvas?.drawText(title, MARGIN_X, cursorY, sectionPaint)
            cursorY += 5f
            canvas?.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, dividerPaint)
            cursorY += 14f
        }

        fun drawWrappedText(text: String, bold: Boolean = false, color: Int? = null) {
            val paint = Paint(if (bold) boldPaint else bodyPaint)
            if (color != null) paint.color = color
            val lines = wrapText(text, paint, CONTENT_WIDTH)
            val lineHeight = 14.5f
            lines.forEach { line ->
                ensureSpace(lineHeight)
                canvas?.drawText(line, MARGIN_X, cursorY, paint)
                cursorY += lineHeight
            }
        }

        fun addSpace(height: Float) {
            cursorY += height
        }

        private fun drawFooter() {
            canvas?.drawLine(MARGIN_X, FOOTER_Y - 10f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 10f, dividerPaint)
            canvas?.drawText(
                "HerSignal Clinician Visit Summary • De-identified Evidence Report",
                MARGIN_X,
                FOOTER_Y + 4f,
                footerPaint
            )
            canvas?.drawText(
                "Page $pageNumber",
                PAGE_WIDTH - MARGIN_X - 36f,
                FOOTER_Y + 4f,
                footerPaint
            )
        }

        fun finish() {
            currentPage?.let {
                drawFooter()
                document.finishPage(it)
            }
            currentPage = null
            canvas = null
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
            val result = mutableListOf<String>()
            text.split("\n").forEach { paragraph ->
                if (paragraph.isBlank()) {
                    result.add("")
                } else {
                    val words = paragraph.split(" ")
                    var currentLine = StringBuilder()
                    for (word in words) {
                        val candidate = if (currentLine.isEmpty()) word else "${currentLine} $word"
                        if (paint.measureText(candidate) <= maxWidth) {
                            currentLine = StringBuilder(candidate)
                        } else {
                            if (currentLine.isNotEmpty()) result.add(currentLine.toString())
                            currentLine = StringBuilder(word)
                        }
                    }
                    if (currentLine.isNotEmpty()) result.add(currentLine.toString())
                }
            }
            return result
        }
    }
}
