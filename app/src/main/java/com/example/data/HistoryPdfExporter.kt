package com.example.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.ReminderSlot
import com.example.model.ReminderSource
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HistoryPdfExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_H = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2f)
    private const val CONTENT_BOTTOM = PAGE_HEIGHT - 44f
    private const val FOOTER_BASELINE = PAGE_HEIGHT - 20f

    // Table column widths summing to CONTENT_WIDTH (527f)
    private const val COL_DATE_W = 86f
    private const val COL_SLOT_W = 70f
    private const val COL_DESC_W = 229f
    private const val COL_SOURCE_W = 74f
    private const val COL_STATUS_W = 68f

    private const val HEADER_BAND_HEIGHT = 76f
    private const val CONTINUATION_HEADER_H = 38f
    private const val TABLE_HEADER_H = 24f
    private const val KPI_CARD_H = 52f
    private const val ROW_PADDING_V = 7f
    private const val LINE_HEIGHT_TITLE = 11.5f
    private const val LINE_HEIGHT_MSG = 10.5f

    private val ACCENT_PRIMARY = Color.rgb(30, 96, 145)      // #1E6091
    private val ACCENT_SOFT = Color.rgb(232, 242, 250)       // #E8F2FA
    private val ACCENT_BORDER = Color.rgb(206, 223, 238)     // #CEDFEE
    private val TEXT_DARK = Color.rgb(22, 31, 40)            // #161F28
    private val TEXT_MUTED = Color.rgb(88, 102, 118)         // #586676
    private val ROW_ALT_BG = Color.rgb(245, 248, 251)        // #F5F8FB
    private val DIVIDER_COLOR = Color.rgb(224, 232, 240)     // #E0E8F0
    private val STATUS_DONE_BG = Color.rgb(218, 242, 229)    // #DAF2E5
    private val STATUS_DONE_TEXT = Color.rgb(21, 107, 68)    // #156B44
    private val STATUS_PENDING_BG = Color.rgb(252, 237, 214) // #FCEDD6
    private val STATUS_PENDING_TEXT = Color.rgb(148, 86, 15) // #94560F

    private val PT_BR: Locale = Locale.forLanguageTag("pt-BR")

    private val DATE_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("dd/MM/yyyy\nHH:mm", PT_BR)
    }

    private val GENERATED_FORMATTER = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", PT_BR)
    }

    private data class PreparedRow(
        val dateLines: List<String>,
        val slotLabel: String,
        val titleLines: List<String>,
        val messageLines: List<String>,
        val sourceLabel: String,
        val completed: Boolean,
        val rowHeight: Float,
    )

    internal data class ReportSummary(
        val realTotal: Int,
        val realCompleted: Int,
        val completionRate: Int,
        val testCount: Int,
    )

    private val EXPORT_LOCK = Any()

    internal fun outputFile(context: Context): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(exportDir, "ciclo-da-agua-historico.pdf")
    }

    fun buildSharePdfIntent(
        context: Context,
        pdfFile: File,
        chooserTitle: String,
    ): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
            putExtra(Intent.EXTRA_TITLE, pdfFile.name)
            clipData = ClipData.newUri(context.contentResolver, pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    internal fun computeSummary(logs: List<ReminderLogEntity>): ReportSummary {
        val realLogs = logs.filter { it.source != ReminderSource.TEST.code }
        val realTotal = realLogs.size
        val realCompleted = realLogs.count { it.completed }
        val completionRate = if (realTotal == 0) 0 else (realCompleted * 100) / realTotal
        val testCount = logs.size - realTotal
        return ReportSummary(
            realTotal = realTotal,
            realCompleted = realCompleted,
            completionRate = completionRate,
            testCount = testCount,
        )
    }

    fun export(
        context: Context,
        logs: List<ReminderLogEntity>,
        generatedAtMillis: Long = System.currentTimeMillis(),
    ): File = synchronized(EXPORT_LOCK) {
        val pdfFile = outputFile(context)

        val paints = createPaints()
        val summary = computeSummary(logs)
        val realTotal = summary.realTotal
        val realCompleted = summary.realCompleted
        val completionRate = summary.completionRate
        val testCount = summary.testCount

        val preparedRows = logs.map { prepareRow(it, paints) }
        val firstPageStartY = 26f + HEADER_BAND_HEIGHT + 16f + KPI_CARD_H + (if (testCount > 0) 18f else 8f) + TABLE_HEADER_H
        val nextPageStartY = 26f + CONTINUATION_HEADER_H + 12f + TABLE_HEADER_H

        val pages = paginateRows(preparedRows, firstPageStartY, nextPageStartY)
        val totalPages = pages.size
        val generatedText = "Gerado em ${GENERATED_FORMATTER.get()!!.format(Date(generatedAtMillis))}"

        val document = PdfDocument()
        try {
            pages.forEachIndexed { pageIndex, pageRows ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas

                // Clean white paper background
                canvas.drawColor(Color.WHITE)

                val tableHeaderY: Float
                if (pageIndex == 0) {
                    drawFirstPageHeader(canvas, paints, generatedText)
                    val kpiY = 26f + HEADER_BAND_HEIGHT + 16f
                    drawKpiCards(canvas, paints, kpiY, realTotal, realCompleted, completionRate, testCount)
                    tableHeaderY = kpiY + KPI_CARD_H + if (testCount > 0) 18f else 8f
                } else {
                    drawContinuationHeader(canvas, paints, generatedText)
                    tableHeaderY = 26f + CONTINUATION_HEADER_H + 12f
                }

                drawTableHeader(canvas, paints, tableHeaderY)

                var cursorY = tableHeaderY + TABLE_HEADER_H
                if (pageRows.isEmpty()) {
                    drawEmptyMessage(canvas, paints, cursorY + 34f)
                } else {
                    pageRows.forEachIndexed { rowIndex, row ->
                        drawRow(canvas, paints, row, cursorY, rowIndex % 2 == 1)
                        cursorY += row.rowHeight
                    }
                }

                drawFooter(canvas, paints, pageIndex + 1, totalPages)
                document.finishPage(page)
            }

            val partFile = File(pdfFile.parentFile, "${pdfFile.name}.part")
            FileOutputStream(partFile).use { output ->
                document.writeTo(output)
                output.flush()
            }
            if (pdfFile.exists()) {
                pdfFile.delete()
            }
            if (!partFile.renameTo(pdfFile)) {
                partFile.copyTo(pdfFile, overwrite = true)
                partFile.delete()
            }
        } finally {
            document.close()
        }

        pdfFile
    }

    private fun prepareRow(log: ReminderLogEntity, paints: ReportPaints): PreparedRow {
        val dateRaw = DATE_FORMATTER.get()!!.format(Date(log.triggeredAtMillis))
        val dateLines = dateRaw.split("\n")
        val slotLabel = if (log.slotId == ReminderSlot.MORNING.id) "Manhã" else "Fim de tarde"
        val sourceLabel = when (log.source) {
            ReminderSource.ALARM.code -> "Alarme"
            ReminderSource.WORKER.code -> "2º plano"
            ReminderSource.TEST.code -> "Teste"
            else -> log.source
        }

        val descMaxW = COL_DESC_W - 12f
        val titleLines = wrapText(log.title.trim(), paints.cellTitle, descMaxW, maxLines = 2)
        val messageLines = if (log.message.isNotBlank()) {
            wrapText(log.message.trim(), paints.cellBody, descMaxW, maxLines = 3)
        } else {
            emptyList()
        }

        val descHeight = (titleLines.size * LINE_HEIGHT_TITLE) +
            (if (messageLines.isNotEmpty()) 2f + (messageLines.size * LINE_HEIGHT_MSG) else 0f)
        val minHeight = 32f
        val rowHeight = maxOf(minHeight, descHeight + (ROW_PADDING_V * 2f))

        return PreparedRow(
            dateLines = dateLines,
            slotLabel = slotLabel,
            titleLines = titleLines,
            messageLines = messageLines,
            sourceLabel = sourceLabel,
            completed = log.completed,
            rowHeight = rowHeight,
        )
    }

    private fun paginateRows(
        rows: List<PreparedRow>,
        firstPageStartY: Float,
        nextPageStartY: Float,
    ): List<List<PreparedRow>> {
        if (rows.isEmpty()) return listOf(emptyList())

        val pages = mutableListOf<List<PreparedRow>>()
        var current = mutableListOf<PreparedRow>()
        var cursorY = firstPageStartY

        for (row in rows) {
            if (current.isNotEmpty() && cursorY + row.rowHeight > CONTENT_BOTTOM) {
                pages.add(current)
                current = mutableListOf()
                cursorY = nextPageStartY
            }
            current.add(row)
            cursorY += row.rowHeight
        }

        if (current.isNotEmpty()) {
            pages.add(current)
        }
        return pages
    }

    private fun drawFirstPageHeader(canvas: Canvas, paints: ReportPaints, generatedText: String) {
        val rect = RectF(MARGIN_H, 26f, PAGE_WIDTH - MARGIN_H, 26f + HEADER_BAND_HEIGHT)
        canvas.drawRoundRect(rect, 10f, 10f, paints.headerBg)

        // Left decorative water accent stripe
        val stripeRect = RectF(MARGIN_H, 26f, MARGIN_H + 6f, 26f + HEADER_BAND_HEIGHT)
        canvas.drawRoundRect(stripeRect, 3f, 3f, paints.headerStripe)

        canvas.drawText("Ciclo da Água", MARGIN_H + 20f, 54f, paints.headerTitle)
        canvas.drawText(
            "Relatório do Histórico de Disparos",
            MARGIN_H + 20f,
            72f,
            paints.headerSubtitle,
        )
        canvas.drawText(generatedText, MARGIN_H + 20f, 89f, paints.headerMeta)
    }

    private fun drawContinuationHeader(canvas: Canvas, paints: ReportPaints, generatedText: String) {
        canvas.drawText("Ciclo da Água — Histórico de Disparos", MARGIN_H, 44f, paints.contTitle)
        val metaWidth = paints.footerText.measureText(generatedText)
        canvas.drawText(generatedText, PAGE_WIDTH - MARGIN_H - metaWidth, 44f, paints.footerText)
        canvas.drawLine(MARGIN_H, 54f, PAGE_WIDTH - MARGIN_H, 54f, paints.divider)
    }

    private fun drawKpiCards(
        canvas: Canvas,
        paints: ReportPaints,
        topY: Float,
        realTotal: Int,
        realCompleted: Int,
        completionRate: Int,
        testCount: Int,
    ) {
        val gap = 10f
        val cardW = (CONTENT_WIDTH - (gap * 2f)) / 3f
        val items = listOf(
            realTotal.toString() to "Disparos reais",
            realCompleted.toString() to "Concluídos",
            "$completionRate%" to "Taxa de conclusão",
        )

        items.forEachIndexed { index, (value, label) ->
            val left = MARGIN_H + index * (cardW + gap)
            val rect = RectF(left, topY, left + cardW, topY + KPI_CARD_H)
            canvas.drawRoundRect(rect, 8f, 8f, paints.kpiBg)
            canvas.drawRoundRect(rect, 8f, 8f, paints.kpiBorder)

            val valW = paints.kpiValue.measureText(value)
            canvas.drawText(value, left + (cardW - valW) / 2f, topY + 26f, paints.kpiValue)

            val lblW = paints.kpiLabel.measureText(label)
            canvas.drawText(label, left + (cardW - lblW) / 2f, topY + 42f, paints.kpiLabel)
        }

        if (testCount > 0) {
            val totalLogs = realTotal + testCount
            val note = "Inclui $testCount ${if (testCount == 1) "teste manual" else "testes manuais"} na lista abaixo ($totalLogs registros ao todo)."
            canvas.drawText(note, MARGIN_H, topY + KPI_CARD_H + 12f, paints.noteText)
        }
    }

    private fun drawTableHeader(canvas: Canvas, paints: ReportPaints, topY: Float) {
        val rect = RectF(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + TABLE_HEADER_H)
        canvas.drawRoundRect(rect, 5f, 5f, paints.tableHeaderBg)

        val baseline = topY + 15.5f
        var x = MARGIN_H + 6f
        canvas.drawText("Data / Hora", x, baseline, paints.tableHeaderText)
        x += COL_DATE_W
        canvas.drawText("Período", x, baseline, paints.tableHeaderText)
        x += COL_SLOT_W
        canvas.drawText("Título e mensagem", x, baseline, paints.tableHeaderText)
        x += COL_DESC_W
        canvas.drawText("Origem", x, baseline, paints.tableHeaderText)
        x += COL_SOURCE_W
        val statusLabel = "Status"
        val statusW = paints.tableHeaderText.measureText(statusLabel)
        canvas.drawText(statusLabel, x + ((COL_STATUS_W - 6f - statusW) / 2f), baseline, paints.tableHeaderText)
    }

    private fun drawRow(
        canvas: Canvas,
        paints: ReportPaints,
        row: PreparedRow,
        topY: Float,
        shaded: Boolean,
    ) {
        if (shaded) {
            canvas.drawRect(MARGIN_H, topY, PAGE_WIDTH - MARGIN_H, topY + row.rowHeight, paints.rowAltBg)
        }

        var x = MARGIN_H + 6f

        // Date / time
        var dateY = topY + ROW_PADDING_V + 8.5f
        row.dateLines.forEachIndexed { idx, line ->
            val p = if (idx == 0) paints.cellBodyStrong else paints.cellSubtle
            canvas.drawText(line, x, dateY, p)
            dateY += 10.5f
        }
        x += COL_DATE_W

        // Slot
        canvas.drawText(row.slotLabel, x, topY + ROW_PADDING_V + 10f, paints.cellBodyStrong)
        x += COL_SLOT_W

        // Title & message
        var descY = topY + ROW_PADDING_V + 8.5f
        row.titleLines.forEach { line ->
            canvas.drawText(line, x, descY, paints.cellTitle)
            descY += LINE_HEIGHT_TITLE
        }
        if (row.messageLines.isNotEmpty()) {
            descY += 1.5f
            row.messageLines.forEach { line ->
                canvas.drawText(line, x, descY, paints.cellBody)
                descY += LINE_HEIGHT_MSG
            }
        }
        x += COL_DESC_W

        // Source
        canvas.drawText(row.sourceLabel, x, topY + ROW_PADDING_V + 10f, paints.cellSubtle)
        x += COL_SOURCE_W

        // Status pill
        val pillLabel = if (row.completed) "Feito" else "Pendente"
        val pillW = 54f
        val pillH = 16f
        val pillLeft = x + ((COL_STATUS_W - 6f - pillW) / 2f)
        val pillTop = topY + (row.rowHeight - pillH) / 2f
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        canvas.drawRoundRect(
            pillRect,
            8f,
            8f,
            if (row.completed) paints.statusDoneBg else paints.statusPendingBg,
        )
        val textPaint = if (row.completed) paints.statusDoneText else paints.statusPendingText
        val tw = textPaint.measureText(pillLabel)
        canvas.drawText(pillLabel, pillLeft + (pillW - tw) / 2f, pillTop + 11f, textPaint)

        // Bottom divider
        canvas.drawLine(
            MARGIN_H,
            topY + row.rowHeight,
            PAGE_WIDTH - MARGIN_H,
            topY + row.rowHeight,
            paints.divider,
        )
    }

    private fun drawEmptyMessage(canvas: Canvas, paints: ReportPaints, baselineY: Float) {
        val text = "Nenhum registro encontrado para incluir neste relatório."
        val w = paints.cellSubtle.measureText(text)
        canvas.drawText(text, (PAGE_WIDTH - w) / 2f, baselineY, paints.cellSubtle)
    }

    private fun drawFooter(canvas: Canvas, paints: ReportPaints, pageNumber: Int, totalPages: Int) {
        canvas.drawLine(MARGIN_H, FOOTER_BASELINE - 12f, PAGE_WIDTH - MARGIN_H, FOOTER_BASELINE - 12f, paints.divider)
        canvas.drawText("Dev. Robson Silva Dos Anjos • Ciclo da Água", MARGIN_H, FOOTER_BASELINE, paints.footerText)
        val pageText = "Página $pageNumber de $totalPages"
        val pw = paints.footerText.measureText(pageText)
        canvas.drawText(pageText, PAGE_WIDTH - MARGIN_H - pw, FOOTER_BASELINE, paints.footerText)
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        if (text.isEmpty()) return emptyList()
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        val words = normalized.split(' ')
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size == maxLines) {
                        lines[maxLines - 1] = ellipsize(lines[maxLines - 1], paint, maxWidth)
                        return lines
                    }
                    current = StringBuilder()
                }
                if (paint.measureText(word) <= maxWidth) {
                    current.append(word)
                } else {
                    lines.add(ellipsize(word, paint, maxWidth))
                    if (lines.size == maxLines) return lines
                }
            }
        }

        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        val ellipsis = "…"
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            val prevCount = Character.charCount(Character.codePointBefore(text, end))
            end = (end - prevCount).coerceAtLeast(0)
        }
        return if (end <= 0) ellipsis else text.substring(0, end).trimEnd() + ellipsis
    }

    private class ReportPaints(
        val headerBg: Paint,
        val headerStripe: Paint,
        val headerTitle: Paint,
        val headerSubtitle: Paint,
        val headerMeta: Paint,
        val contTitle: Paint,
        val kpiBg: Paint,
        val kpiBorder: Paint,
        val kpiValue: Paint,
        val kpiLabel: Paint,
        val noteText: Paint,
        val tableHeaderBg: Paint,
        val tableHeaderText: Paint,
        val rowAltBg: Paint,
        val divider: Paint,
        val cellTitle: Paint,
        val cellBody: Paint,
        val cellBodyStrong: Paint,
        val cellSubtle: Paint,
        val statusDoneBg: Paint,
        val statusDoneText: Paint,
        val statusPendingBg: Paint,
        val statusPendingText: Paint,
        val footerText: Paint,
    )

    private fun createPaints(): ReportPaints {
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normal = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)

        fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }

        fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.color = color
            strokeWidth = width
        }

        fun text(color: Int, size: Float, typeface: Typeface = normal) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            this.typeface = typeface
        }

        return ReportPaints(
            headerBg = fill(ACCENT_PRIMARY),
            headerStripe = fill(Color.rgb(91, 164, 230)),
            headerTitle = text(Color.WHITE, 19f, bold),
            headerSubtitle = text(Color.rgb(220, 236, 249), 11f, normal),
            headerMeta = text(Color.rgb(190, 217, 240), 8.5f, normal),
            contTitle = text(ACCENT_PRIMARY, 11f, bold),
            kpiBg = fill(ACCENT_SOFT),
            kpiBorder = stroke(ACCENT_BORDER, 0.8f),
            kpiValue = text(ACCENT_PRIMARY, 16.5f, bold),
            kpiLabel = text(TEXT_MUTED, 8.2f, normal),
            noteText = text(TEXT_MUTED, 7.6f, normal),
            tableHeaderBg = fill(Color.rgb(233, 240, 247)),
            tableHeaderText = text(TEXT_DARK, 8.2f, bold),
            rowAltBg = fill(ROW_ALT_BG),
            divider = stroke(DIVIDER_COLOR, 0.6f),
            cellTitle = text(TEXT_DARK, 8.6f, bold),
            cellBody = text(TEXT_MUTED, 7.8f, normal),
            cellBodyStrong = text(TEXT_DARK, 8.0f, bold),
            cellSubtle = text(TEXT_MUTED, 7.6f, normal),
            statusDoneBg = fill(STATUS_DONE_BG),
            statusDoneText = text(STATUS_DONE_TEXT, 7.4f, bold),
            statusPendingBg = fill(STATUS_PENDING_BG),
            statusPendingText = text(STATUS_PENDING_TEXT, 7.4f, bold),
            footerText = text(TEXT_MUTED, 7.6f, normal),
        )
    }
}
