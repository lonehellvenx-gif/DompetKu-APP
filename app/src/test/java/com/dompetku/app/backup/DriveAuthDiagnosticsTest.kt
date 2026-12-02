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

    @Test
    fun sanitizesSecrets_andIncludesStepAndExceptionClassInDiagnostics() {
        val leaked = "Bearer ya29.a0AfH6SMB_SUPER_SECRET_TOKEN access_token=xyz123456 failed"
        val diag = DriveAuthErrorMapper.mapStatusCode(
            statusCode = CommonStatusCodes.INTERNAL_ERROR,
            rawDetail = leaked,
            packageName = pkg,
            apkSha1 = sha1,
            step = "sign-in",
            exceptionClass = "ApiException",
            httpStatus = 401
        )
        assertEquals("INTERNAL_ERROR_8", diag.code)
        val copy = diag.toCopyableText()
        assertFalse(copy.contains("SUPER_SECRET_TOKEN"))
        assertFalse(copy.contains("xyz123456"))
        assertTrue(copy.contains("[REDACTED]"))
        assertTrue(copy.contains("Tahap Gagal  : sign-in"))
        assertTrue(copy.contains("Exception    : ApiException"))
        assertTrue(diag.technicalLine().contains("http=401"))
    }
}
