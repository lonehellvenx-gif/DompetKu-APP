package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CustomTimeframeRepositoryTest {

    @Test
    fun autoNameFallback_formatsSameYearCrossYearAndSingleDayInIndonesian() {
        assertEquals("1 Nov - 15 Nov 2026", CustomTimeframeRepository.autoGenerateName(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 15)))
        assertEquals("20 Des 2025 - 5 Jan 2026", CustomTimeframeRepository.autoGenerateName(LocalDate.of(2025, 12, 20), LocalDate.of(2026, 1, 5)))
        assertEquals("2 Des 2026", CustomTimeframeRepository.autoGenerateName(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 2)))
    }

    @Test
    fun crudLifecycle_validatesOrder_enforcesMax10_andRoundTripsJson() {
        val bad = CustomTimeframeRepository.create(emptyList(), "Salah", "2026-11-20", "2026-11-10")
        assertTrue(bad is CustomTimeframeOpResult.Error)

        var list = emptyList<SavedCustomTimeframe>()
        for (i in 1..10) {
            val res = CustomTimeframeRepository.create(list, if (i == 1) "" else "Rentang $i", "2026-11-01", "2026-11-15", nowEpochMs = 1000L + i, idOverride = "ctf_$i")
            assertTrue(res is CustomTimeframeOpResult.Success)
            list = (res as CustomTimeframeOpResult.Success).items
        }
        assertEquals("1 Nov - 15 Nov 2026", list.first().name)
        assertEquals(10, list.size)

        val overLimit = CustomTimeframeRepository.create(list, "Ke-11", "2026-11-01", "2026-11-05")
        assertTrue(overLimit is CustomTimeframeOpResult.Error)
        assertEquals("LIMIT_REACHED", (overLimit as CustomTimeframeOpResult.Error).code)

        val renamed = CustomTimeframeRepository.rename(list, "ctf_1", "Gajian November") as CustomTimeframeOpResult.Success
        assertEquals("Gajian November", renamed.affected?.name)

        val deleted = CustomTimeframeRepository.delete(renamed.items, "ctf_10") as CustomTimeframeOpResult.Success
        assertEquals(9, deleted.items.size)

        val jsonArr = CustomTimeframeRepository.toJsonArray(deleted.items)
        val restored = CustomTimeframeRepository.parseJsonArray(jsonArr)
        assertEquals(deleted.items.map { it.id to it.name }, restored.map { it.id to it.name })
    }
}
