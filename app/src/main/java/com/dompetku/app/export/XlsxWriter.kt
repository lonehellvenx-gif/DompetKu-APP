package com.dompetku.app.export

import com.dompetku.app.domain.IndonesianDateFormatter
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportTransactionRow(
    val dateIso: String,
    val timeHm: String,
    val typeLabel: String,
    val rawType: String,
    val categoryName: String,
    val subcategoryName: String,
    val pocketName: String,
    val toPocketName: String,
    val amount: Long,
    val note: String,
    val tags: String
)

data class PeriodSummaryRow(
    val periodLabel: String,
    val income: Long,
    val expense: Long,
    val netBalance: Long
)

data class ExportReportData(
    val reportTitle: String,
    val periodLabel: String,
    val exportedAtLabel: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netCashFlow: Long,
    val totalBalance: Long,
    val totalTransfers: Long,
    val totalInvestmentIn: Long,
    val totalInvestmentOut: Long,
    val totalCorrectionsNet: Long = 0L,
    val correctionCount: Int = 0,
    val periodSummaries: List<PeriodSummaryRow>,
    val transactions: List<ExportTransactionRow>
)

object XlsxWriter {

    private val EXCEL_EPOCH = LocalDate.of(1899, 12, 30)

    private const val STYLE_DEFAULT = 0
    private const val STYLE_HEADER = 1
    private const val STYLE_TITLE = 2
    private const val STYLE_BOLD = 3
    private const val STYLE_NUMBER = 4
    private const val STYLE_NUMBER_BOLD = 5
    private const val STYLE_DATE = 6
    private const val STYLE_TIME = 7
    private const val STYLE_SUBHEADER = 8

    fun generateBytes(data: ExportReportData): ByteArray {
        val baos = ByteArrayOutputStream()
        write(data, baos)
        return baos.toByteArray()
    }

    fun write(data: ExportReportData, outputStream: OutputStream) {
        ZipOutputStream(outputStream).use { zos ->
            putXmlEntry(zos, "[Content_Types].xml", buildContentTypes())
            putXmlEntry(zos, "_rels/.rels", buildRootRels())
            putXmlEntry(zos, "xl/workbook.xml", buildWorkbook())
            putXmlEntry(zos, "xl/_rels/workbook.xml.rels", buildWorkbookRels())
            putXmlEntry(zos, "xl/styles.xml", buildStyles())
            putXmlEntry(zos, "xl/worksheets/sheet1.xml", buildSummarySheet(data))
            putXmlEntry(zos, "xl/worksheets/sheet2.xml", buildTransactionsSheet(data))
        }
    }

    private fun putXmlEntry(zos: ZipOutputStream, path: String, xml: String) {
        zos.putNextEntry(ZipEntry(path))
        zos.write(xml.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun buildContentTypes(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    private fun buildRootRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun buildWorkbook(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Ringkasan" sheetId="1" r:id="rId1"/>
    <sheet name="Transaksi" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private fun buildWorkbookRels(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun buildStyles(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="3">
    <numFmt numFmtId="164" formatCode="#,##0;-#,##0;&quot;-&quot;"/>
    <numFmt numFmtId="165" formatCode="dd/mm/yyyy"/>
    <numFmt numFmtId="166" formatCode="hh:mm"/>
  </numFmts>
  <fonts count="4">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="14"/><color rgb="FF4B5563"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF111827"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF4B5563"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF3F4F6"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFE5E7EB"/></left>
      <right style="thin"><color rgb="FFE5E7EB"/></right>
      <top style="thin"><color rgb="FFE5E7EB"/></top>
      <bottom style="thin"><color rgb="FFE5E7EB"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="9">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
    <xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="3" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1"/>
    <xf numFmtId="164" fontId="3" fillId="3" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1"/>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
    <xf numFmtId="166" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
  </cellXfs>
  <cellStyles count="1">
    <cellStyle name="Normal" xfId="0" builtinId="0"/>
  </cellStyles>
</styleSheet>"""

    private fun buildSummarySheet(data: ExportReportData): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews><sheetView workbookViewId="0"/></sheetViews>
  <cols>
    <col min="1" max="1" width="38" customWidth="1"/>
    <col min="2" max="2" width="20" customWidth="1"/>
    <col min="3" max="3" width="20" customWidth="1"/>
    <col min="4" max="4" width="22" customWidth="1"/>
  </cols>
  <sheetData>
""")
        var row = 1
        sb.append(rowXml(row++, listOf(strCell("A1", data.reportTitle, STYLE_TITLE))))
        sb.append(rowXml(row++, listOf(
            strCell("A2", "Periode: ${data.periodLabel}", STYLE_SUBHEADER),
            strCell("C2", "Diekspor: ${data.exportedAtLabel}", STYLE_SUBHEADER)
        )))
        row++

        sb.append(rowXml(row++, listOf(
            strCell("A4", "Metrik Ringkasan", STYLE_HEADER),
            strCell("B4", "Nilai (IDR)", STYLE_HEADER)
        )))

        val kpis = listOf(
            Triple("Total Pemasukan", data.totalIncome, false),
            Triple("Total Pengeluaran", data.totalExpense, false),
            Triple("Arus Kas Bersih (Surplus/Defisit)", data.netCashFlow, true),
            Triple("Total Saldo Aktif Saat Ini", data.totalBalance, true),
            Triple("Volume Transfer Internal (Dikecualikan)", data.totalTransfers, false),
            Triple("Koreksi Saldo Neto (${data.correctionCount} item, Terpisah)", data.totalCorrectionsNet, false),
            Triple("Investasi Masuk", data.totalInvestmentIn, false),
            Triple("Investasi Keluar", data.totalInvestmentOut, false),
            Triple("Jumlah Transaksi Diekspor", data.transactions.size.toLong(), false)
        )
        for ((label, value, highlight) in kpis) {
            val lStyle = if (highlight) STYLE_BOLD else STYLE_DEFAULT
            val vStyle = if (highlight) STYLE_NUMBER_BOLD else STYLE_NUMBER
            sb.append(rowXml(row, listOf(
                strCell("A$row", label, lStyle),
                numCell("B$row", value, vStyle)
            )))
            row++
        }

        if (data.periodSummaries.isNotEmpty()) {
            row++
            sb.append(rowXml(row, listOf(strCell("A$row", "Rekapitulasi Per Periode", STYLE_SUBHEADER))))
            row++
            val hdrRow = row
            sb.append(rowXml(hdrRow, listOf(
                strCell("A$hdrRow", "Periode", STYLE_HEADER),
                strCell("B$hdrRow", "Pemasukan (IDR)", STYLE_HEADER),
                strCell("C$hdrRow", "Pengeluaran (IDR)", STYLE_HEADER),
                strCell("D$hdrRow", "Selisih / Saldo (IDR)", STYLE_HEADER)
            )))
            row++
            val firstDataRow = row
            for (ps in data.periodSummaries) {
                sb.append(rowXml(row, listOf(
                    strCell("A$row", ps.periodLabel, STYLE_DEFAULT),
                    numCell("B$row", ps.income, STYLE_NUMBER),
                    numCell("C$row", ps.expense, STYLE_NUMBER),
                    formulaCell("D$row", "B$row-C$row", ps.netBalance, STYLE_NUMBER)
                )))
                row++
            }
            val lastDataRow = row - 1
            sb.append(rowXml(row, listOf(
                strCell("A$row", "TOTAL", STYLE_BOLD),
                formulaCell("B$row", "SUM(B$firstDataRow:B$lastDataRow)", data.totalIncome, STYLE_NUMBER_BOLD),
                formulaCell("C$row", "SUM(C$firstDataRow:C$lastDataRow)", data.totalExpense, STYLE_NUMBER_BOLD),
                formulaCell("D$row", "B$row-C$row", data.netCashFlow, STYLE_NUMBER_BOLD)
            )))
        }

        sb.append("  </sheetData>\n</worksheet>")
        return sb.toString()
    }

    private fun buildTransactionsSheet(data: ExportReportData): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetViews>
    <sheetView workbookViewId="0">
      <pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>
    </sheetView>
  </sheetViews>
  <cols>
    <col min="1" max="1" width="11" customWidth="1"/>
    <col min="2" max="2" width="13" customWidth="1"/>
    <col min="3" max="3" width="9" customWidth="1"/>
    <col min="4" max="4" width="16" customWidth="1"/>
    <col min="5" max="5" width="20" customWidth="1"/>
    <col min="6" max="6" width="20" customWidth="1"/>
    <col min="7" max="7" width="16" customWidth="1"/>
    <col min="8" max="8" width="16" customWidth="1"/>
    <col min="9" max="9" width="18" customWidth="1"/>
    <col min="10" max="10" width="32" customWidth="1"/>
    <col min="11" max="11" width="20" customWidth="1"/>
  </cols>
  <sheetData>
""")
        val headers = listOf(
            "Hari", "Tanggal", "Waktu", "Jenis", "Kategori", "Sub-kategori",
            "Kantong", "Ke Kantong", "Nominal (IDR)", "Catatan", "Tag"
        )
        sb.append(rowXml(1, headers.mapIndexed { idx, h ->
            strCell("${colLetter(idx)}1", h, STYLE_HEADER)
        }))

        if (data.transactions.isEmpty()) {
            sb.append(rowXml(2, listOf(
                strCell("A2", "Tidak ada transaksi pada periode ini", STYLE_DEFAULT)
            )))
        } else {
            data.transactions.forEachIndexed { index, tx ->
                val r = index + 2
            val dateSerial = parseExcelDateSerial(tx.dateIso)
            val timeSerial = parseExcelTimeSerial(tx.timeHm)
            val weekdayName = try {
                IndonesianDateFormatter.shortWeekday(LocalDate.parse(tx.dateIso.trim()).dayOfWeek)
            } catch (_: Exception) {
                ""
            }
            val cells = listOf(
                strCell("A$r", weekdayName, STYLE_DEFAULT),
                if (dateSerial != null) doubleCell("B$r", dateSerial.toDouble(), STYLE_DATE)
                else strCell("B$r", tx.dateIso, STYLE_DEFAULT),
                if (timeSerial != null) doubleCell("C$r", timeSerial, STYLE_TIME)
                else strCell("C$r", tx.timeHm, STYLE_DEFAULT),
                strCell("D$r", tx.typeLabel, STYLE_DEFAULT),
                strCell("E$r", tx.categoryName, STYLE_DEFAULT),
                strCell("F$r", tx.subcategoryName, STYLE_DEFAULT),
                strCell("G$r", tx.pocketName, STYLE_DEFAULT),
                strCell("H$r", tx.toPocketName, STYLE_DEFAULT),
                numCell("I$r", tx.amount, STYLE_NUMBER),
                strCell("J$r", tx.note, STYLE_DEFAULT),
                strCell("K$r", tx.tags, STYLE_DEFAULT)
            )
                sb.append(rowXml(r, cells))
            }
        }

        sb.append("  </sheetData>\n</worksheet>")
        return sb.toString()
    }

    internal fun parseExcelDateSerial(dateIso: String): Long? {
        return try {
            val d = LocalDate.parse(dateIso.trim())
            ChronoUnit.DAYS.between(EXCEL_EPOCH, d)
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseExcelTimeSerial(timeHm: String): Double? {
        return try {
            val parts = timeHm.trim().split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return null
            val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            val s = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            LocalTime.of(h, m, s).toSecondOfDay().toDouble() / 86_400.0
        } catch (_: Exception) {
            null
        }
    }

    private fun colLetter(zeroBasedIndex: Int): String = ('A' + zeroBasedIndex).toString()
    private fun rowXml(rowNum: Int, cells: List<String>): String = "    <row r=\"$rowNum\">${cells.joinToString("")}</row>\n"
    private fun strCell(ref: String, value: String, style: Int): String = "<c r=\"$ref\" t=\"inlineStr\" s=\"$style\"><is><t>${escapeXml(value)}</t></is></c>"
    private fun numCell(ref: String, value: Long, style: Int): String = "<c r=\"$ref\" t=\"n\" s=\"$style\"><v>$value</v></c>"
    private fun doubleCell(ref: String, value: Double, style: Int): String = "<c r=\"$ref\" t=\"n\" s=\"$style\"><v>$value</v></c>"
    private fun formulaCell(ref: String, formula: String, cachedValue: Long, style: Int): String = "<c r=\"$ref\" s=\"$style\"><f>${escapeXml(formula)}</f><v>$cachedValue</v></c>"

    internal fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val code = ch.code
            if (code in 0x00..0x08 || code == 0x0B || code == 0x0C || code in 0x0E..0x1F) continue
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
