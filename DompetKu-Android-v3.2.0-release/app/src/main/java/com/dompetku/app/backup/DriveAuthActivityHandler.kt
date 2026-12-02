package com.dompetku.app.backup

import android.app.Activity
import android.content.Intent
import android.util.Log
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import java.util.concurrent.Executors

/**
 * Encapsulates Google Drive OAuth authorization, token eviction, sign-out/re-login,
 * UserRecoverableAuthException consent Intents, and ActivityResult decoding (R1).
 */
class DriveAuthActivityHandler(
    private val activity: Activity,
    private val driveManager: GoogleDriveBackupManager,
    private val launchResolution: (IntentSenderRequest) -> Unit,
    private val launchConsentIntent: (Intent) -> Unit,
    private val onAccessTokenReady: (accessToken: String, isRetryAfterRefresh: Boolean) -> Unit,
    private val onAuthError: (DriveAuthDiagnostic) -> Unit
) {
    companion object {
        private const val TAG = "DompetKuDriveAuth"
    }

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private var pendingRetryAfterRefresh = false
    @Volatile
    private var lastIssuedToken: String? = null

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
                    apkSha1 = sha1,
                    step = "sign-in",
                    exceptionClass = "OfflineState"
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
                    apkSha1 = sha1,
                    step = "sign-in",
                    exceptionClass = "GooglePlayServicesUnavailable"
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
                            Log.e(TAG, "Failed launching Drive consent IntentSender: ${e.javaClass.simpleName}")
                            onAuthError(
                                DriveAuthErrorMapper.mapStatusCode(
                                    statusCode = null,
                                    rawDetail = "IntentSender launch failed: ${e.message}",
                                    packageName = pkg,
                                    apkSha1 = sha1,
                                    step = "sign-in",
                                    exceptionClass = e.javaClass.simpleName
                                )
                            )
                        }
                    } else {
                        onAuthError(
                            DriveAuthErrorMapper.mapStatusCode(
                                statusCode = CommonStatusCodes.INTERNAL_ERROR,
                                rawDetail = "hasResolution() was true but pendingIntent was null",
                                packageName = pkg,
                                apkSha1 = sha1,
                                step = "sign-in",
                                exceptionClass = "NullPendingIntent"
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
                                apkSha1 = sha1,
                                step = "sign-in",
                                exceptionClass = "EmptyAccessToken"
                            )
                        )
                    } else {
                        lastIssuedToken = token
                        onAccessTokenReady(token, pendingRetryAfterRefresh)
                    }
                }
            }
            .addOnFailureListener { err ->
                if (err is UserRecoverableAuthException) {
                    val consentIntent = err.intent
                    if (consentIntent != null) {
                        try {
                            launchConsentIntent(consentIntent)
                            return@addOnFailureListener
                        } catch (launchErr: Exception) {
                            Log.e(TAG, "Failed launching recoverable consent intent: ${launchErr.javaClass.simpleName}")
                        }
                    }
                }
                val apiStatus = (err as? ApiException)?.statusCode
                val raw = "${err.javaClass.simpleName}(code=$apiStatus): ${err.localizedMessage ?: err.message ?: "no message"}"
                Log.e(TAG, "Drive authorize() failure: ${DriveAuthErrorMapper.sanitizeForDiagnostics(raw)}")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = apiStatus,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1,
                        step = "sign-in",
                        exceptionClass = err.javaClass.simpleName
                    )
                )
            }
    }

    /**
     * Sign-out + token cache clear so the user can switch Google account or recover from revoked/7-day expired grants.
     */
    fun signOutAndResetSession(onDone: (Boolean, String) -> Unit) {
        val tokenToClear = lastIssuedToken
        lastIssuedToken = null
        pendingRetryAfterRefresh = false
        ioExecutor.execute {
            if (!tokenToClear.isNullOrBlank()) {
                try {
                    com.google.android.gms.auth.GoogleAuthUtil.clearToken(activity.applicationContext, tokenToClear)
                } catch (_: Exception) {
                }
            }
            activity.runOnUiThread {
                Identity.getSignInClient(activity)
                    .signOut()
                    .addOnCompleteListener {
                        onDone(true, "Sesi Google Drive direset. Silakan login ulang saat Backup/Restore.")
                    }
            }
        }
    }

    fun handleConsentIntentResult(result: ActivityResult) {
        val sha1 = driveManager.getRuntimeSigningSha1()
        val pkg = activity.packageName
        if (result.resultCode == Activity.RESULT_OK) {
            requestDriveAccessToken(isRetryAfterRefresh = true)
            return
        }
        val status = if (result.resultCode == Activity.RESULT_CANCELED) {
            DriveAuthErrorMapper.STATUS_SIGN_IN_CANCELLED
        } else {
            CommonStatusCodes.INTERNAL_ERROR
        }
        onAuthError(
            DriveAuthErrorMapper.mapStatusCode(
                statusCode = status,
                rawDetail = "Consent intent returned resultCode=${result.resultCode}",
                packageName = pkg,
                apkSha1 = sha1,
                step = "sign-in",
                exceptionClass = "UserRecoverableAuthException"
            )
        )
    }

    /**
     * Always attempts to parse AuthorizationResult from Intent data BEFORE treating
     * RESULT_CANCELED as user cancellation, so Play Services status codes (10, 8, 12500, 7) are never swallowed.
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
                    lastIssuedToken = token
                    onAccessTokenReady(token, pendingRetryAfterRefresh)
                    return
                }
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
                        apkSha1 = sha1,
                        step = "sign-in",
                        exceptionClass = "AuthorizationResult"
                    )
                )
                return
            } catch (apiEx: ApiException) {
                val raw = "ApiException(statusCode=${apiEx.statusCode}): ${apiEx.statusMessage ?: apiEx.message}"
                Log.e(TAG, "Drive resolution ApiException: ${DriveAuthErrorMapper.sanitizeForDiagnostics(raw)}")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = apiEx.statusCode,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1,
                        step = "sign-in",
                        exceptionClass = apiEx.javaClass.simpleName
                    )
                )
                return
            } catch (e: Exception) {
                val raw = "${e.javaClass.simpleName}: ${e.message} (resultCode=${result.resultCode})"
                Log.e(TAG, "Drive resolution unexpected exception: ${DriveAuthErrorMapper.sanitizeForDiagnostics(raw)}")
                onAuthError(
                    DriveAuthErrorMapper.mapStatusCode(
                        statusCode = null,
                        rawDetail = raw,
                        packageName = pkg,
                        apkSha1 = sha1,
                        step = "sign-in",
                        exceptionClass = e.javaClass.simpleName
                    )
                )
                return
            }
        }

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
                apkSha1 = sha1,
                step = "sign-in",
                exceptionClass = "NullIntentData"
            )
        )
    }
}
