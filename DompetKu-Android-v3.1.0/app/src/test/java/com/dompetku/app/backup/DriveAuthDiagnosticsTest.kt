package com.dompetku.app.backup

import com.google.android.gms.common.api.CommonStatusCodes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveAuthDiagnosticsTest {

    private val pkg = "com.dompetku.app"
    private val sha1 = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD"

    @Test
    fun mapsDeveloperError10_asConfigErrorNotUserCancel() {
        val diag = DriveAuthErrorMapper.mapStatusCode(CommonStatusCodes.DEVELOPER_ERROR, "10: ", pkg, sha1)
        assertEquals("DEVELOPER_ERROR_10", diag.code)
        assertFalse(diag.isUserCancellation)
        assertTrue(diag.troubleshootingHint.contains(sha1))
        assertTrue(diag.troubleshootingHint.contains(pkg))
        assertTrue(diag.toCopyableText().contains("APK SHA-1"))
    }

    @Test
    fun mapsSignInFailed12500_asConsentScreenError() {
        val diag = DriveAuthErrorMapper.mapStatusCode(12500, "12500", pkg, sha1)
        assertEquals("SIGN_IN_FAILED_12500", diag.code)
        assertFalse(diag.isUserCancellation)
        assertTrue(diag.troubleshootingHint.contains("Test Users"))
    }

    @Test
    fun mapsSignInCancelled12501_asUserCancellationWithSha1Hint() {
        val diag = DriveAuthErrorMapper.mapStatusCode(12501, "12501", pkg, sha1)
        assertEquals("USER_CANCELLED", diag.code)
        assertTrue(diag.isUserCancellation)
        assertTrue(diag.toCopyableText().contains("User Cancel  : true"))
    }

    @Test
    fun mapsNetworkError7() {
        val diag = DriveAuthErrorMapper.mapStatusCode(CommonStatusCodes.NETWORK_ERROR, "7", pkg, sha1)
        assertEquals("NETWORK_ERROR_7", diag.code)
        assertFalse(diag.isUserCancellation)
    }
}
