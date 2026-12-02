package com.dompetku.app.export

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class XlsxWriterTest {

    @Test
    fun generatesValidOoxmlArchive_withWeekdayColumn_andSeparateCorrectionLine() {
        val report = ExportReportData(
            reportTitle = "Laporan Keuangan DompetKu",
            periodLabel = "Desember 2026",
            exportedAtLabel = "01/12/2026 08:00",
            totalIncome = 6_718_720L,
            totalExpense = 125_000L,
            netCashFlow = 6_593_720L,
            totalBalance = 12_000_000L,
            totalTransfers = 1_000_000L,
            totalInvestmentIn = 0L,
            totalInvestmentOut = 0L,
            totalCorrectionsNet = -50_000L,
            correctionCount = 1,
            periodSummaries = listOf(PeriodSummaryRow("2026-12", 6_718_720L, 125_000L, 6_593_720L)),
            transactions = listOf(
                ExportTransactionRow(
                    dateIso = "2026-12-01",
                    timeHm = "07:30",
                    typeLabel = "Pengeluaran",
                    rawType = "expense",
                    categoryName = "Makanan",
                    subcategoryName = "Sarapan",
                    pocketName = "Tunai",
                    toPocketName = "",
                    amount = 125_000L,
                    note = "Kopi & Roti <Pagi>",
                    tags = "#harian"
                )
            )
        )

        val bytes = XlsxWriter.generateBytes(report)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.bufferedReader(Charsets.UTF_8).readText()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheet1 = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("Koreksi Saldo Neto"))
        assertTrue(sheet1.contains("-50000"))

        val sheet2 = entries.getValue("xl/worksheets/sheet2.xml")
        assertTrue(sheet2.contains("state=\"frozen\""))
        assertTrue(sheet2.contains("<t>Sel</t>")) // 2026-12-01 is Tuesday (Sel)
        assertTrue(sheet2.contains("Kopi &amp; Roti &lt;Pagi&gt;"))
        assertTrue(sheet2.contains("<v>125000</v>"))
    }

    @Test
    fun emptyTransactions_generatesValidOoxmlWithEmptyNoticeAndZeroTotals() {
        val report = ExportReportData(
            reportTitle = "Laporan Keuangan DompetKu",
            periodLabel = "02 Des 2026",
            exportedAtLabel = "02/12/2026 10:00",
            totalIncome = 0L,
            totalExpense = 0L,
            netCashFlow = 0L,
            totalBalance = 500_000L,
            totalTransfers = 0L,
            totalInvestmentIn = 0L,
            totalInvestmentOut = 0L,
            totalCorrectionsNet = 0L,
            correctionCount = 0,
            periodSummaries = emptyList(),
            transactions = emptyList()
        )
        val bytes = XlsxWriter.generateBytes(report)
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.bufferedReader(Charsets.UTF_8).readText()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val sheet1 = entries.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("Jumlah Transaksi Diekspor"))
        assertTrue(sheet1.contains("<v>0</v>"))
        val sheet2 = entries.getValue("xl/worksheets/sheet2.xml")
        assertTrue(sheet2.contains("Hari"))
        assertTrue(sheet2.contains("Tidak ada transaksi pada periode ini"))
    }

    @Test
    fun excelDateSerialMatchesStandard1900Epoch() {
        assertEquals(46357L, XlsxWriter.parseExcelDateSerial("2026-12-01"))
        assertEquals(0.5, XlsxWriter.parseExcelTimeSerial("12:00")!!, 0.0001)
    }
}
