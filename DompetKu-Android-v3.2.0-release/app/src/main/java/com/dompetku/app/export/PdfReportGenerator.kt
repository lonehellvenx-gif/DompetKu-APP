package com.dompetku.app.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.dompetku.app.R
import com.dompetku.app.domain.CurrencyFormatter
import com.dompetku.app.domain.DesignTokens
import com.dompetku.app.domain.IndonesianDateFormatter
import com.dompetku.app.domain.SignColorResolver
import java.io.ByteArrayOutputStream

object PdfReportGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f
    private const val FOOTER_H = 34f
    private const val ROW_H = 22f

    fun generateBytes(context: Context, data: ExportReportData): ByteArray {
        val doc = PdfDocument()
        try {
            val pagesOfRows = paginateRows(data.transactions)
            val totalPages = pagesOfRows.size

            pagesOfRows.forEachIndexed { pageIndex, rows ->
                val pageNum = pageIndex + 1
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas

                var y = MARGIN
                if (pageNum == 1) {
                    y = drawTitleBanner(canvas, context, data, y)
                    y = drawSummaryCards(canvas, data, y)
                } else {
                    y = drawContinuationHeader(canvas, data, y)
                }

                y = drawTableHeader(canvas, context, y)

                if (rows.isEmpty() && pageNum == 1) {
                    val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor(DesignTokens.LIGHT.onSurfaceVariant)
                        textSize = 10.5f
                    }
                    canvas.drawText(context.getString(R.string.export_empty_notice), MARGIN + 6f, y + 18f, emptyPaint)
                } else {
                    rows.forEachIndexed { idx, tx ->
                        drawTransactionRow(canvas, tx, y, striped = idx % 2 == 1)
                        y += ROW_H
                    }
                }

                drawFooter(canvas, context, pageNum, totalPages)
                doc.finishPage(page)
            }

            val baos = ByteArrayOutputStream()
            doc.writeTo(baos)
            return baos.toByteArray()
        } finally {
            doc.close()
        }
    }

    private fun paginateRows(allRows: List<ExportTransactionRow>): List<List<ExportTransactionRow>> {
        if (allRows.isEmpty()) return listOf(emptyList())
        val maxY = PAGE_H - MARGIN - FOOTER_H
        val firstPageCapacity = ((maxY - 240f) / ROW_H).toInt().coerceAtLeast(1)
        val nextPageCapacity = ((maxY - 98f) / ROW_H).toInt().coerceAtLeast(1)

        val chunks = mutableListOf<List<ExportTransactionRow>>()
        var cursor = 0
        val firstEnd = (cursor + firstPageCapacity).coerceAtMost(allRows.size)
        chunks.add(allRows.subList(cursor, firstEnd))
        cursor = firstEnd

        while (cursor < allRows.size) {
            val end = (cursor + nextPageCapacity).coerceAtMost(allRows.size)
            chunks.add(allRows.subList(cursor, end))
            cursor = end
        }
        return chunks
    }

    private fun drawTitleBanner(canvas: Canvas, context: Context, data: ExportReportData, startY: Float): Float {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DesignTokens.LIGHT.primary) }
        val rect = RectF(MARGIN, startY, PAGE_W - MARGIN, startY + 62f)
        canvas.drawRoundRect(rect, 12f, 12f, bgPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onPrimary)
            textSize = 16f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.primaryContainer)
            textSize = 9.5f
        }
        canvas.drawText(context.getString(R.string.pdf_report_title), MARGIN + 16f, startY + 26f, titlePaint)
        canvas.drawText("Periode: ${data.periodLabel}", MARGIN + 16f, startY + 46f, subPaint)

        val rightPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Dicetak: ${data.exportedAtLabel}", PAGE_W - MARGIN - 16f, startY + 46f, rightPaint)
        return startY + 74f
    }

    private fun drawContinuationHeader(canvas: Canvas, data: ExportReportData, startY: Float): Float {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.primary)
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("DompetKu — ${data.periodLabel} (lanjutan)", MARGIN, startY + 12f, p)
        return startY + 24f
    }

    private fun drawSummaryCards(canvas: Canvas, data: ExportReportData, startY: Float): Float {
        val gap = 8f
        val contentW = PAGE_W - MARGIN * 2
        val cardW = (contentW - gap * 3) / 4f
        val cardH = 56f

        val netSign = SignColorResolver.signColor(data.netCashFlow)
        val cards = listOf(
            Triple("Total Pemasukan", CurrencyFormatter.formatIdr(data.totalIncome), DesignTokens.LIGHT.income),
            Triple("Total Pengeluaran", CurrencyFormatter.formatIdr(data.totalExpense), DesignTokens.LIGHT.expense),
            Triple(
                "Arus Kas Bersih",
                CurrencyFormatter.formatIdr(data.netCashFlow, showPlusSign = true),
                netSign.colorHex(isDark = false)
            ),
            Triple("Total Saldo Aktif", CurrencyFormatter.formatIdr(data.totalBalance), if (data.totalBalance < 0L) DesignTokens.LIGHT.expense else DesignTokens.LIGHT.primary)
        )

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DesignTokens.LIGHT.surface2) }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.outline)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onSurfaceVariant)
            textSize = 8.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        cards.forEachIndexed { idx, (label, value, colorHex) ->
            val left = MARGIN + idx * (cardW + gap)
            val rect = RectF(left, startY, left + cardW, startY + cardH)
            canvas.drawRoundRect(rect, 8f, 8f, fillPaint)
            canvas.drawRoundRect(rect, 8f, 8f, strokePaint)
            canvas.drawText(label, left + 8f, startY + 19f, lblPaint)
            valPaint.color = Color.parseColor(colorHex)
            canvas.drawText(ellipsize(value, valPaint, cardW - 14f), left + 8f, startY + 39f, valPaint)
        }

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onSurfaceVariant)
            textSize = 8.2f
        }
        val corrStr = CurrencyFormatter.formatIdr(data.totalCorrectionsNet, showPlusSign = true)
        val metaLine = "Transfer: ${CurrencyFormatter.formatIdr(data.totalTransfers)}  •  " +
            "Koreksi Saldo (${data.correctionCount}): $corrStr (terpisah)  •  " +
            "Investasi: +${CurrencyFormatter.formatIdr(data.totalInvestmentIn)} / -${CurrencyFormatter.formatIdr(data.totalInvestmentOut)}"
        canvas.drawText(ellipsize(metaLine, metaPaint, contentW), MARGIN, startY + cardH + 16f, metaPaint)
        return startY + cardH + 28f
    }

    private fun drawTableHeader(canvas: Canvas, context: Context, startY: Float): Float {
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onSurface)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("${context.getString(R.string.pdf_table_title)} (${context.getString(R.string.pdf_summary_title)})", MARGIN, startY + 10f, sectionPaint)

        val barTop = startY + 16f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(DesignTokens.LIGHT.primary) }
        canvas.drawRect(MARGIN, barTop, PAGE_W - MARGIN, barTop + 22f, barPaint)

        val hdrText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val hdrRight = Paint(hdrText).apply { textAlign = Paint.Align.RIGHT }

        canvas.drawText("Hari / Tanggal", MARGIN + 5f, barTop + 14.5f, hdrText)
        canvas.drawText("Jenis", MARGIN + 98f, barTop + 14.5f, hdrText)
        canvas.drawText("Kategori / Sub", MARGIN + 154f, barTop + 14.5f, hdrText)
        canvas.drawText("Kantong", MARGIN + 266f, barTop + 14.5f, hdrText)
        canvas.drawText("Catatan", MARGIN + 338f, barTop + 14.5f, hdrText)
        canvas.drawText("Nominal", PAGE_W - MARGIN - 5f, barTop + 14.5f, hdrRight)

        return barTop + 22f
    }

    private fun drawTransactionRow(canvas: Canvas, tx: ExportTransactionRow, y: Float, striped: Boolean) {
        if (striped) {
            val stripePaint = Paint().apply { color = Color.parseColor(DesignTokens.LIGHT.bg) }
            canvas.drawRect(MARGIN, y, PAGE_W - MARGIN, y + ROW_H, stripePaint)
        }
        val linePaint = Paint().apply {
            color = Color.parseColor(DesignTokens.LIGHT.outline)
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN, y + ROW_H, PAGE_W - MARGIN, y + ROW_H, linePaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onSurface)
            textSize = 8.0f
        }
        val amtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
            color = when (tx.rawType) {
                "income" -> Color.parseColor(DesignTokens.LIGHT.income)
                "expense" -> Color.parseColor(DesignTokens.LIGHT.expense)
                "transfer" -> Color.parseColor(DesignTokens.LIGHT.transfer)
                "adjustment" -> Color.parseColor(DesignTokens.LIGHT.correction)
                else -> Color.parseColor(DesignTokens.LIGHT.investment)
            }
        }

        val baseline = y + 14.5f
        val wdDate = "${IndonesianDateFormatter.formatWeekdayDateFromIso(tx.dateIso)} ${tx.timeHm}".trim()
        val catCombined = if (tx.subcategoryName.isNotBlank()) "${tx.categoryName} · ${tx.subcategoryName}" else tx.categoryName
        val pocketCombined = if (tx.toPocketName.isNotBlank()) "${tx.pocketName}→${tx.toPocketName}" else tx.pocketName
        val amtText = when (tx.rawType) {
            "income" -> "+${CurrencyFormatter.formatIdr(tx.amount)}"
            "expense" -> "-${CurrencyFormatter.formatIdr(tx.amount)}"
            "adjustment" -> CurrencyFormatter.formatIdr(tx.amount, showPlusSign = true)
            else -> CurrencyFormatter.formatIdr(tx.amount)
        }

        canvas.drawText(ellipsize(wdDate, textPaint, 90f), MARGIN + 5f, baseline, textPaint)
        canvas.drawText(ellipsize(tx.typeLabel, textPaint, 52f), MARGIN + 98f, baseline, textPaint)
        canvas.drawText(ellipsize(catCombined, textPaint, 108f), MARGIN + 154f, baseline, textPaint)
        canvas.drawText(ellipsize(pocketCombined, textPaint, 68f), MARGIN + 266f, baseline, textPaint)
        canvas.drawText(ellipsize(tx.note.ifBlank { "-" }, textPaint, 102f), MARGIN + 338f, baseline, textPaint)
        canvas.drawText(ellipsize(amtText, amtPaint, 82f), PAGE_W - MARGIN - 5f, baseline, amtPaint)
    }

    private fun drawFooter(canvas: Canvas, context: Context, pageNum: Int, totalPages: Int) {
        val footerY = PAGE_H - MARGIN + 8f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(DesignTokens.LIGHT.onSurfaceVariant)
            textSize = 8.5f
        }
        val rightP = Paint(p).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("DompetKu v3.2.0 — Pelacak Keuangan Pribadi", MARGIN, footerY, p)
        canvas.drawText(context.getString(R.string.pdf_page_footer, pageNum, totalPages), PAGE_W - MARGIN, footerY, rightP)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end) + "…"
    }
}
