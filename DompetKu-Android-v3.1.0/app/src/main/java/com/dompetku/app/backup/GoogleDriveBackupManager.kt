package com.dompetku.app.backup

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.dompetku.app.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("modifiedTime", modifiedTime)
        put("sizeBytes", sizeBytes)
    }
}

data class DriveAuthDiagnostic(
    val code: String,
    val statusCode: Int?,
    val isUserCancellation: Boolean,
    val userMessage: String,
    val troubleshootingHint: String,
    val packageName: String,
    val apkSha1: String,
    val scope: String,
    val rawDetail: String
) {
    fun toCopyableText(): String = buildString {
        appendLine("=== DompetKu Google Drive Diagnostics ===")
        appendLine("Error Code   : $code (status=${statusCode ?: "none"})")
        appendLine("User Cancel  : $isUserCancellation")
        appendLine("Package Name : $packageName")
        appendLine("APK SHA-1    : $apkSha1")
        appendLine("OAuth Scope  : $scope")
        appendLine("Detail       : $rawDetail")
        appendLine("Saran Perbaikan: $troubleshootingHint")
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("code", code)
        put("statusCode", statusCode ?: -1)
        put("isUserCancellation", isUserCancellation)
        put("userMessage", userMessage)
        put("troubleshootingHint", troubleshootingHint)
        put("packageName", packageName)
        put("apkSha1", apkSha1)
        put("scope", scope)
        put("rawDetail", rawDetail)
        put("copyableText", toCopyableText())
    }
}

sealed class DriveOpResult<out T> {
    data class Success<T>(val value: T) : DriveOpResult<T>()
    data class Failure(
        val code: String,
        val userMessage: String,
        val requiresReauth: Boolean = false,
        val httpStatus: Int? = null
    ) : DriveOpResult<Nothing>()
}

/**
 * Pure, JVM-testable mapper for Google Play Services / Identity AuthorizationClient status codes.
 * Distinguishes real user cancellation (12501 / 16) from OAuth/SHA-1 configuration errors (10 / 12500 / 7).
 */
object DriveAuthErrorMapper {
    const val STATUS_SIGN_IN_FAILED = 12500
    const val STATUS_SIGN_IN_CANCELLED = 12501
    const val STATUS_SIGN_IN_CURRENTLY_IN_PROGRESS = 12502

    fun mapStatusCode(
        statusCode: Int?,
        rawDetail: String,
        packageName: String,
        apkSha1: String,
        scope: String = GoogleDriveBackupManager.DRIVE_APPDATA_SCOPE
    ): DriveAuthDiagnostic {
        return when (statusCode) {
            STATUS_SIGN_IN_CANCELLED, CommonStatusCodes.CANCELED -> DriveAuthDiagnostic(
                code = "USER_CANCELLED",
                statusCode = statusCode,
                isUserCancellation = true,
                userMessage = "Login Google Drive dibatalkan oleh pengguna.",
                troubleshootingHint = "Jika Anda TIDAK menekan tombol batal, periksa apakah akun Gmail Anda sudah didaftarkan sebagai Test User di OAuth Consent Screen dan SHA-1 APK di bawah ini cocok dengan Google Cloud Console.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            CommonStatusCodes.DEVELOPER_ERROR -> DriveAuthDiagnostic(
                code = "DEVELOPER_ERROR_10",
                statusCode = 10,
                isUserCancellation = false,
                userMessage = "Konfigurasi OAuth Google Cloud tidak cocok (Kode 10: DEVELOPER_ERROR).",
                troubleshootingHint = "Pastikan OAuth Client ID tipe Android di Google Cloud Console menggunakan Package Name '$packageName' dan SHA-1 '$apkSha1'. Gunakan fixed keystore di GitHub Secrets agar SHA-1 tidak berubah setiap build.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            STATUS_SIGN_IN_FAILED -> DriveAuthDiagnostic(
                code = "SIGN_IN_FAILED_12500",
                statusCode = STATUS_SIGN_IN_FAILED,
                isUserCancellation = false,
                userMessage = "Autentikasi Google gagal (Kode 12500: SIGN_IN_FAILED).",
                troubleshootingHint = "Buka Google Cloud Console → OAuth Consent Screen: tambahkan email Gmail Anda ke daftar Test Users, isi Support Email, dan pastikan Google Drive API berstatus Enabled.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            CommonStatusCodes.NETWORK_ERROR -> DriveAuthDiagnostic(
                code = "NETWORK_ERROR_7",
                statusCode = 7,
                isUserCancellation = false,
                userMessage = "Gagal terhubung ke server Google (Kode 7: NETWORK_ERROR).",
                troubleshootingHint = "Periksa koneksi internet, matikan VPN/Private DNS pemblokir sementara, lalu coba lagi.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            CommonStatusCodes.INTERNAL_ERROR -> DriveAuthDiagnostic(
                code = "INTERNAL_ERROR_8",
                statusCode = 8,
                isUserCancellation = false,
                userMessage = "Terjadi kesalahan internal Google Play Services (Kode 8).",
                troubleshootingHint = "Tunggu beberapa detik lalu coba login ulang. Jika berulang, perbarui Google Play Services di Play Store.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            CommonStatusCodes.API_NOT_CONNECTED, CommonStatusCodes.SIGN_IN_REQUIRED -> DriveAuthDiagnostic(
                code = "PLAY_SERVICES_${statusCode}",
                statusCode = statusCode,
                isUserCancellation = false,
                userMessage = "Layanan Google Play belum siap atau sesi berakhir (Kode $statusCode).",
                troubleshootingHint = "Pastikan Google Play Services aktif & diperbarui, lalu ketuk ulang tombol Backup/Restore.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )

            else -> DriveAuthDiagnostic(
                code = "AUTH_ERROR_${statusCode ?: "UNKNOWN"}",
                statusCode = statusCode,
                isUserCancellation = false,
                userMessage = "Login Google Drive gagal (Kode ${statusCode ?: "tidak diketahui"}).",
                troubleshootingHint = "Salin info diagnostik di bawah ini dan cocokkan Package Name + SHA-1 dengan OAuth Android Client ID di Google Cloud Console.",
                packageName = packageName,
                apkSha1 = apkSha1,
                scope = scope,
                rawDetail = rawDetail
            )
        }
    }
}

class GoogleDriveBackupManager(private val context: Context) {

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
        const val MAX_BACKUP_BYTES = 15L * 1024L * 1024L
        const val MAX_BACKUPS_TO_KEEP = 5
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
    }

    fun buildAuthorizationRequest(): AuthorizationRequest {
        return AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
            .build()
    }

    fun isPlayServicesAvailable(): Pair<Boolean, Int> {
        val status = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        return (status == ConnectionResult.SUCCESS) to status
    }

    /**
     * Reads the exact SHA-1 fingerprint of the signing certificate on the running APK.
     * Displayed in Diagnostics so the user can compare it 1:1 against Google Cloud Console.
     */
    fun getRuntimeSigningSha1(): String {
        return try {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                val sigs = info.signingInfo?.apkContentsSigners ?: info.signingInfo?.signingCertificateHistory
                sigs?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }
            if (certBytes == null) return "UNAVAILABLE"
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (e: Exception) {
            "ERROR(${e.javaClass.simpleName})"
        }
    }

    fun isOnline(): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    suspend fun uploadBackup(accessToken: String, backupJson: String): DriveOpResult<DriveBackupFile> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) return@withContext DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            val payloadBytes = backupJson.toByteArray(Charsets.UTF_8)
            if (payloadBytes.size.toLong() > MAX_BACKUP_BYTES) {
                return@withContext DriveOpResult.Failure("TOO_LARGE", context.getString(R.string.drive_file_too_large))
            }

            val stamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now())
            val fileName = "dompetku_backup_$stamp.json"
            val boundary = "dompetku_boundary_${System.currentTimeMillis()}"

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("mimeType", "application/json")
                put("parents", JSONArray().put("appDataFolder"))
            }.toString()

            val multipartBody = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metadataJson)
                append("\r\n--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(backupJson)
                append("\r\n--$boundary--\r\n")
            }.toByteArray(Charsets.UTF_8)

            try {
                val url = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,modifiedTime,size")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                    setRequestProperty("Content-Length", multipartBody.size.toString())
                }
                conn.outputStream.use { it.write(multipartBody) }

                val code = conn.responseCode
                val body = readResponseBody(conn, code)
                conn.disconnect()

                if (code !in 200..299) return@withContext mapHttpError(code, body)

                val obj = JSONObject(body)
                val uploaded = DriveBackupFile(
                    id = obj.optString("id"),
                    name = obj.optString("name", fileName),
                    modifiedTime = obj.optString("modifiedTime", Instant.now().toString()),
                    sizeBytes = obj.optLong("size", payloadBytes.size.toLong())
                )

                pruneOldBackups(accessToken)
                DriveOpResult.Success(uploaded)
            } catch (_: UnknownHostException) {
                DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            } catch (_: SocketTimeoutException) {
                DriveOpResult.Failure("TIMEOUT", context.getString(R.string.drive_offline))
            } catch (e: Exception) {
                DriveOpResult.Failure("IO_ERROR", e.message ?: "Error jaringan tidak diketahui")
            }
        }

    suspend fun listBackups(accessToken: String): DriveOpResult<List<DriveBackupFile>> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) return@withContext DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            try {
                val url = URL(
                    "https://www.googleapis.com/drive/v3/files" +
                        "?spaces=appDataFolder&fields=files(id,name,modifiedTime,size)&orderBy=modifiedTime%20desc&pageSize=20"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                val code = conn.responseCode
                val body = readResponseBody(conn, code)
                conn.disconnect()

                if (code !in 200..299) return@withContext mapHttpError(code, body)

                val filesArr = JSONObject(body).optJSONArray("files") ?: JSONArray()
                val out = mutableListOf<DriveBackupFile>()
                for (i in 0 until filesArr.length()) {
                    val f = filesArr.optJSONObject(i) ?: continue
                    val name = f.optString("name", "")
                    if (name.endsWith(".json")) {
                        out.add(
                            DriveBackupFile(
                                id = f.optString("id"),
                                name = name,
                                modifiedTime = f.optString("modifiedTime", ""),
                                sizeBytes = f.optLong("size", 0L)
                            )
                        )
                    }
                }
                DriveOpResult.Success(out)
            } catch (_: UnknownHostException) {
                DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            } catch (_: SocketTimeoutException) {
                DriveOpResult.Failure("TIMEOUT", context.getString(R.string.drive_offline))
            } catch (e: Exception) {
                DriveOpResult.Failure("IO_ERROR", e.message ?: "Error jaringan tidak diketahui")
            }
        }

    suspend fun downloadBackup(accessToken: String, fileId: String): DriveOpResult<String> =
        withContext(Dispatchers.IO) {
            if (!isOnline()) return@withContext DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            try {
                val url = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val err = readResponseBody(conn, code)
                    conn.disconnect()
                    return@withContext mapHttpError(code, err)
                }

                val len = conn.contentLengthLong
                if (len > MAX_BACKUP_BYTES) {
                    conn.disconnect()
                    return@withContext DriveOpResult.Failure("TOO_LARGE", context.getString(R.string.drive_file_too_large))
                }

                val body = readResponseBody(conn, code)
                conn.disconnect()
                DriveOpResult.Success(body)
            } catch (_: UnknownHostException) {
                DriveOpResult.Failure("OFFLINE", context.getString(R.string.drive_offline))
            } catch (_: SocketTimeoutException) {
                DriveOpResult.Failure("TIMEOUT", context.getString(R.string.drive_offline))
            } catch (e: Exception) {
                DriveOpResult.Failure("IO_ERROR", e.message ?: "Error jaringan tidak diketahui")
            }
        }

    private suspend fun pruneOldBackups(accessToken: String) {
        val listRes = listBackups(accessToken)
        if (listRes !is DriveOpResult.Success) return
        for (file in listRes.value.drop(MAX_BACKUPS_TO_KEEP)) {
            try {
                val url = URL("https://www.googleapis.com/drive/v3/files/${file.id}")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "DELETE"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Authorization", "Bearer $accessToken")
                }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun readResponseBody(conn: HttpURLConnection, code: Int): String {
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun mapHttpError(code: Int, body: String): DriveOpResult.Failure {
        val lower = body.lowercase()
        return when {
            code == 401 -> DriveOpResult.Failure(
                code = "TOKEN_EXPIRED",
                userMessage = context.getString(R.string.drive_token_expired),
                requiresReauth = true,
                httpStatus = 401
            )
            code == 403 && (lower.contains("accessnotconfigured") || lower.contains("not been used in project")) ->
                DriveOpResult.Failure(
                    code = "DRIVE_API_DISABLED",
                    userMessage = context.getString(R.string.drive_api_disabled),
                    requiresReauth = false,
                    httpStatus = 403
                )
            code == 403 && (lower.contains("quota") || lower.contains("storage")) ->
                DriveOpResult.Failure(
                    code = "QUOTA",
                    userMessage = context.getString(R.string.drive_quota_exceeded),
                    requiresReauth = false,
                    httpStatus = 403
                )
            code == 429 -> DriveOpResult.Failure(
                code = "QUOTA",
                userMessage = context.getString(R.string.drive_quota_exceeded),
                requiresReauth = false,
                httpStatus = 429
            )
            code == 403 -> DriveOpResult.Failure(
                code = "PERMISSION_DENIED",
                userMessage = context.getString(R.string.drive_token_expired),
                requiresReauth = true,
                httpStatus = 403
            )
            else -> DriveOpResult.Failure(
                code = "HTTP_$code",
                userMessage = "Google Drive error (HTTP $code)",
                requiresReauth = false,
                httpStatus = code
            )
        }
    }
}
