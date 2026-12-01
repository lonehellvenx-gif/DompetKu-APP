package com.dompetku.app.backup

import android.app.Activity
import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes

/**
 * Encapsulates Google Drive OAuth authorization and ActivityResult decoding.
 * Fixes the v2.0.0 bug where any non-RESULT_OK response was blindly labeled "dibatalkan oleh pengguna"
 * without inspecting the underlying ApiException status code (10 DEVELOPER_ERROR, 12500, 7, etc.).
 */
class DriveAuthActivityHandler(
    private val activity: Activity,
    private val driveManager: GoogleDriveBackupManager,
    private val launchResolution: (IntentSenderRequest) -> Unit,
    private val onAccessTokenReady: (accessToken: String, isRetryAfterRefresh: Boolean) -> Unit,
    private val onAuthError: (DriveAuthDiagnostic) -> Unit
) {
    companion object {
        private const val TAG = "DompetKuDriveAuth"
    }

    private var pendingRetryAfterRefresh = false

    fun requestDriveAccessToken(isRetryAfterRefresh: Boolean = false) {
        pendingRetryAfterRefresh = isRetryAfterRefresh
        val sha1 = driveManager.getRuntimeSigningSha1()
        val pkg = activity.packageName

        if (!driveManager.isOnline()) {
            onAuthError(
                DriveAuthErrorMapper.mapStatusCode(
                    statusCode = CommonStatusCodes.NETWORK_ERROR,
                    rawDetail = "Device reports offline prior to authorize()",
                    packageName = pkg,
                    apkSha1 = sha1
                )
            )
            return
        }

        val (gmsOk, gmsCode) = driveManager.isPlayServicesAvailable()
        if (!gmsOk) {
            onAuthError(
                DriveAuthErrorMapper.mapStatusCode(
                    statusCode = gmsCode,
                    rawDetail = "GoogleApiAvailability status=$gmsCode",
                    packageName = pkg,
                    apkSha1 = sha1
                )
            )
            return
        }

        val authRequest = driveManager.buildAuthorizationRequest()
        Identity.getAuthorizationClient(activity)
            .authorize(authRequest)
            .addOnSuccessListener { authResult ->
                if (authResult.hasResolution()) {
                    val sender = authResult.pendingIntent?.intentSender
                    if (sender != null) {
                        try {
                            launchResolution(IntentSenderRequest.Builder(sender).build())
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed launching Drive consent IntentSender", e)
                            onAuthError(
                                DriveAuthErrorMapper.mapStatusCode(
                                    statusCode = null,
                                    rawDetail = "IntentSender launch failed: ${e.javaClass.simpleName}: ${e.message}",
                                    packageName = pkg,
                                    apkSha1 = sha1
                                )
                            )
                        }
                    } else {
                        onAuthError(
                            DriveAuthErrorMapper.mapStatusCode(
                                statusCode = CommonStatusCodes.INTERNAL_ERROR,
                                rawDetail = "hasResolution() was true but pendingIntent was null",
                                packageName = pkg,
                                apkSha1 = sha1
                            )
                        )
                    }
                } else {
                    val token = authResult.accessToken
                    if (token.isNullOrBlank()) {
                        onAuthError(
                            DriveAuthErrorMapper.mapStatusCode(
                                statusCode = CommonStatusCodes.DEVELOPER_ERROR,
                                rawDetail = "authorize() succeeded without resolution but accessToken was blank",
                                packageName = pkg,
                                apkSha1 = sha1
                            )
                        )
                    } else {
                        onAccessTokenReady(token, pendingRetryAfterRefresh)
                    }
                }
            }
            .addOnFailureListener { err ->
                val apiStatus = (err as? ApiException)?.statusCode
                val raw = "${err.javaClass.simpleName}(code=$apiStatus): ${err.localizedMessage ?: err.message ?: "no message"}"
                Log.e(TAG, "Drive authorize() failure: $raw")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = apiStatus,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1
                    )
                )
            }
    }

    /**
     * Always attempts to parse the AuthorizationResult from Intent data BEFORE treating
     * RESULT_CANCELED as user cancellation, so Play Services status codes (10, 12500, 7) are never swallowed.
     */
    fun handleActivityResult(result: ActivityResult) {
        val sha1 = driveManager.getRuntimeSigningSha1()
        val pkg = activity.packageName
        val data: Intent? = result.data

        if (data != null) {
            try {
                val authResult = Identity.getAuthorizationClient(activity)
                    .getAuthorizationResultFromIntent(data)
                val token = authResult.accessToken
                if (result.resultCode == Activity.RESULT_OK && !token.isNullOrBlank()) {
                    onAccessTokenReady(token, pendingRetryAfterRefresh)
                    return
                }
                // Non-OK or empty token despite parseable result
                val inferredStatus = if (result.resultCode == Activity.RESULT_CANCELED) {
                    DriveAuthErrorMapper.STATUS_SIGN_IN_CANCELLED
                } else {
                    CommonStatusCodes.INTERNAL_ERROR
                }
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = inferredStatus,
                        rawDetail = "resultCode=${result.resultCode}, tokenPresent=${!token.isNullOrBlank()}",
                        packageName = pkg,
                        apkSha1 = sha1
                    )
                )
                return
            } catch (apiEx: ApiException) {
                val raw = "ApiException(statusCode=${apiEx.statusCode}): ${apiEx.statusMessage ?: apiEx.message}"
                Log.e(TAG, "Drive resolution ApiException: $raw")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = apiEx.statusCode,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1
                    )
                )
                return
            } catch (e: Exception) {
                val raw = "${e.javaClass.simpleName}: ${e.message} (resultCode=${result.resultCode})"
                Log.e(TAG, "Drive resolution unexpected exception: $raw")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = null,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1
                    )
                )
                return
            }
        }

        // data == null: genuinely canceled by back-press / dismiss, OR Play Services rejected without payload
        val statusCode = if (result.resultCode == Activity.RESULT_CANCELED) {
            DriveAuthErrorMapper.STATUS_SIGN_IN_CANCELLED
        } else {
            CommonStatusCodes.INTERNAL_ERROR
        }
        onAuthError(
            DriveAuthErrorMapper.mapStatusCode(
                statusCode = statusCode,
                rawDetail = "resultCode=${result.resultCode}, intentData=null",
                packageName = pkg,
                apkSha1 = sha1
            )
        )
    }
}
