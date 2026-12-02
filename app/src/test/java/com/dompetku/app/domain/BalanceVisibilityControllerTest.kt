package com.dompetku.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceVisibilityControllerTest {

    @Test
    fun defaultsHiddenOnColdStart_andMasksMagnitude() {
        val ctrl = BalanceVisibilityController(rehideTimeoutMs = 0L)
        assertFalse(ctrl.isVisible.value)
        assertEquals("Rp ••••••••", ctrl.formatDisplay(1_000L))
        assertEquals("Rp ••••••••", ctrl.formatDisplay(999_999_999L))
    }

    @Test
    fun togglesVisibility_andAutoRehidesAfterBackgroundOrAppLock() {
        val ctrl = BalanceVisibilityController(rehideTimeoutMs = 5_000L)
        assertTrue(ctrl.toggle())
        assertEquals("Rp 500.000", ctrl.formatDisplay(500_000L))

        // Quick return (< 5s) without app lock keeps visible
        ctrl.onBackgrounded(10_000L)
        ctrl.onForegrounded(12_000L, wasAppLocked = false)
        assertTrue(ctrl.isVisible.value)

        // Return after timeout (>= 5s) hides automatically
        ctrl.onBackgrounded(20_000L)
        ctrl.onForegrounded(26_000L, wasAppLocked = false)
        assertFalse(ctrl.isVisible.value)

        // Return after app lock always hides even if < timeout
        ctrl.toggle()
        ctrl.onBackgrounded(30_000L)
        ctrl.onForegrounded(30_500L, wasAppLocked = true)
        assertFalse(ctrl.isVisible.value)
    }
}
