package com.dompetku.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.MediaStore
import android.util.Base64
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.webkit.WebViewAssetLoader
import com.dompetku.app.backup.DriveAuthActivityHandler
import com.dompetku.app.backup.DriveAuthDiagnostic
import com.dompetku.app.backup.DriveOpResult
import com.dompetku.app.backup.GoogleDriveBackupManager
import com.dompetku.app.domain.BackupSchemaMigrator
import com.dompetku.app.domain.BalanceVisibilityController
import com.dompetku.app.domain.CurrencyFormatter
import com.dompetku.app.domain.CustomTimeframeRepository
import com.dompetku.app.domain.DateRangeResolver
import com.dompetku.app.domain.DefaultMonthlyBudget
import com.dompetku.app.domain.DesignTokens
import com.dompetku.app.domain.IconKeyResolver
import com.dompetku.app.domain.IndonesianDateFormatter
import com.dompetku.app.domain.MigrationErrorCode
import com.dompetku.app.domain.MigrationResult
import com.dompetku.app.domain.SignColorResolver
import com.dompetku.app.domain.Timeframe
import com.dompetku.app.domain.TransactionThemeTokens
import com.dompetku.app.export.ExportReportData
import com.dompetku.app.export.ExportTransactionRow
import com.dompetku.app.export.PdfReportGenerator
import com.dompetku.app.export.PeriodSummaryRow
import com.dompetku.app.export.XlsxWriter
import com.dompetku.app.platform.DayRolloverMonitor
import com.dompetku.app.reminder.ReminderItem
import com.dompetku.app.reminder.ReminderMode
import com.dompetku.app.reminder.ReminderRepeat
import com.dompetku.app.reminder.ReminderScheduleCalculator
import com.dompetku.app.reminder.ReminderScheduler
import com.dompetku.app.reminder.ReminderStore
import com.dompetku.app.security.AndroidKeystorePinStorage
import com.dompetku.app.security.PinMode
import com.dompetku.app.security.PinSecurityManager
import com.dompetku.app.security.PinVerifyResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import com.google.android.material.datepicker.MaterialDatePicker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_OPEN_ADD_TX = "com.dompetku.app.EXTRA_OPEN_ADD_TX"
    }

    private lateinit var webView: WebView
    private lateinit var rolloverMonitor: DayRolloverMonitor
    private lateinit var driveManager: GoogleDriveBackupManager
    private lateinit var driveAuthHandler: DriveAuthActivityHandler
    private lateinit var pinManager: PinSecurityManager
    private lateinit var reminderStore: ReminderStore
    private lateinit var reminderScheduler: ReminderScheduler

    private val dateRangeResolver = DateRangeResolver()
    private val balanceVisibility = BalanceVisibilityController(rehideTimeoutMs = 0L)

    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var lastBackPressedTime = 0L
    private var webReady = false
    private var pendingDeepLinkAddTx = false

    private var pendingLocalBackupJson: String? = null
    private var pendingDriveAction: PendingDriveAction? = null

    private sealed class PendingDriveAction {
        data class Upload(val wrappedBackupJson: String) : PendingDriveAction()
        object RestoreLatest : PendingDriveAction()
    }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        callback.onReceiveValue(if (uri != null) arrayOf(uri) else null)
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        emitJsEvent("onNotificationPermissionResult", JSONObject().apply { put("granted", granted) })
    }

    private val deviceCredentialLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pinManager.resetAfterDeviceCredentialUnlock()
            applyFlagSecureIfNeeded()
            emitJsEvent("onPinDeviceCredentialRecovery", JSONObject().apply { put("ok", true) })
            Toast.makeText(this, getString(R.string.pin_disabled), Toast.LENGTH_LONG).show()
        } else {
            emitJsEvent("onPinDeviceCredentialRecovery", JSONObject().apply { put("ok", false) })
        }
    }

    private val createLocalBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val dataToWrite = pendingLocalBackupJson
        pendingLocalBackupJson = null
        if (uri == null || dataToWrite == null) return@registerForActivityResult

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(dataToWrite.toByteArray(Charsets.UTF_8))
                }
                withContext(Dispatchers.Main) {
                    val msg = getString(R.string.backup_local_success)
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    emitJsEvent("onLocalBackupDone", JSONObject().apply {
                        put("ok", true)
                        put("timestamp", System.currentTimeMillis())
                        put("message", msg)
                    })
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@MainActivity,
                        getString(R.string.export_failed, e.message ?: "I/O error"),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private val openLocalBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val rawText = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                } ?: throw IllegalStateException("File kosong")
                handleRestoreCandidate(rawText, source = "local")
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val msg = getString(R.string.restore_failed, e.message ?: "Error membaca file")
                    emitSimpleDriveFailure(
                        code = "LOCAL_READ_ERROR",
                        message = msg,
                        httpStatus = null,
                        step = "download",
                        exceptionClass = e.javaClass.simpleName,
                        rawDetail = e.message ?: "Error membaca file lokal"
                    )
                }
            }
        }
    }

    private val driveAuthLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        driveAuthHandler.handleActivityResult(result)
    }

    private val driveConsentIntentLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        driveAuthHandler.handleConsentIntentResult(result)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        pendingDeepLinkAddTx = intent?.getBooleanExtra(EXTRA_OPEN_ADD_TX, false) == true
        pinManager = PinSecurityManager(AndroidKeystorePinStorage(applicationContext))
        driveManager = GoogleDriveBackupManager(applicationContext)
        reminderStore = ReminderStore(applicationContext)
        reminderScheduler = ReminderScheduler(applicationContext)

        driveAuthHandler = DriveAuthActivityHandler(
            activity = this,
            driveManager = driveManager,
            launchResolution = { req -> driveAuthLauncher.launch(req) },
            launchConsentIntent = { intent -> driveConsentIntentLauncher.launch(intent) },
            onAccessTokenReady = { token, isRetry ->
                val action = pendingDriveAction
                if (action != null) {
                    executeDriveAction(token, action, isRetry)
                }
            },
            onAuthError = { diag ->
                pendingDriveAction = null
                emitDriveDiagnostic(diag)
            }
        )

        applyFlagSecureIfNeeded()

        rolloverMonitor = DayRolloverMonitor(applicationContext, lifecycleScope)
        lifecycle.addObserver(rolloverMonitor)

        createNotificationChannel()

        webView = WebView(this)
        setContentView(webView)

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.overScrollMode = WebView.OVER_SCROLL_NEVER
        webView.addJavascriptInterface(AndroidBridge(this), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                webReady = true
                pushCurrentDateToWeb(rolloverMonitor.refreshNow())
                if (pendingDeepLinkAddTx) {
                    pendingDeepLinkAddTx = false
                    emitJsEvent("onDeepLinkOpenAddTx", JSONObject().apply { put("open", true) })
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent()
                        ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "*/*"
                        }
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                rolloverMonitor.currentDate.collect { today ->
                    if (webReady) pushCurrentDateToWeb(today)
                }
            }
        }

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        } else {
            webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){ return window.dompetkuHandleBack ? window.dompetkuHandleBack() : false; })()"
                ) { result ->
                    if (result != "true") {
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressedTime < 2000) {
                            finish()
                        } else {
                            lastBackPressedTime = now
                            Toast.makeText(
                                this@MainActivity,
                                getString(R.string.exit_press_again),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD_TX, false)) {
            if (webReady) {
                emitJsEvent("onDeepLinkOpenAddTx", JSONObject().apply { put("open", true) })
            } else {
                pendingDeepLinkAddTx = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        balanceVisibility.onBackgrounded(System.currentTimeMillis())
    }

    override fun onStart() {
        super.onStart()
        val hasPin = pinManager.getMode() != PinMode.NONE
        balanceVisibility.onForegrounded(System.currentTimeMillis(), wasAppLocked = hasPin)
        if (webReady) {
            if (hasPin) {
                emitJsEvent("onBalanceVisibilityReset", JSONObject().apply {
                    put("visible", false)
                })
            }
            pushCurrentDateToWeb(rolloverMonitor.refreshNow())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) webView.saveState(outState)
    }

    private fun applyFlagSecureIfNeeded() {
        runOnUiThread {
            if (pinManager.isFlagSecureEnabled()) {
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    private fun vibrateError() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(70L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(70L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(70L)
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun pushCurrentDateToWeb(today: LocalDate) {
        emitJsEvent("onNativeDateRollover", JSONObject().apply {
            put("todayIso", today.format(DateTimeFormatter.ISO_LOCAL_DATE))
            put("todayFullDateId", IndonesianDateFormatter.formatFullIndonesianDate(today))
            put("zoneId", ZoneId.systemDefault().id)
        })
    }

    private fun emitJsEvent(fnName: String, payload: JSONObject) {
        val safeArg = JSONObject.quote(payload.toString())
        runOnUiThread {
            if (::webView.isInitialized) {
                webView.evaluateJavascript(
                    "if (window.$fnName) { window.$fnName(JSON.parse($safeArg)); }",
                    null
                )
            }
        }
    }

    private fun emitDriveDiagnostic(diag: DriveAuthDiagnostic) {
        runOnUiThread {
            Toast.makeText(this, diag.userMessage, Toast.LENGTH_LONG).show()
            emitJsEvent("onDriveOperationResult", JSONObject().apply {
                put("ok", false)
                put("code", diag.code)
                put("message", diag.userMessage)
                put("diagnostic", diag.toJson())
            })
        }
    }

    private fun executeDriveAction(accessToken: String, action: PendingDriveAction, isRetryAfterRefresh: Boolean) {
        lifecycleScope.launch(Dispatchers.IO) {
            when (action) {
                is PendingDriveAction.Upload -> {
                    when (val res = driveManager.uploadBackup(accessToken, action.wrappedBackupJson)) {
                        is DriveOpResult.Success -> {
                            pendingDriveAction = null
                            withContext(Dispatchers.Main) {
                                val msg = getString(R.string.drive_backup_success)
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                emitJsEvent("onDriveOperationResult", JSONObject().apply {
                                    put("ok", true)
                                    put("action", "backup")
                                    put("timestamp", System.currentTimeMillis())
                                    put("file", res.value.toJson())
                                    put("message", msg)
                                })
                            }
                        }
                        is DriveOpResult.Failure -> handleDriveApiFailure(res, accessToken, "upload", isRetryAfterRefresh)
                    }
                }

                is PendingDriveAction.RestoreLatest -> {
                    when (val listRes = driveManager.listBackups(accessToken)) {
                        is DriveOpResult.Failure -> handleDriveApiFailure(listRes, accessToken, "list files", isRetryAfterRefresh)
                        is DriveOpResult.Success -> {
                            val latest = listRes.value.firstOrNull()
                            if (latest == null) {
                                pendingDriveAction = null
                                emitSimpleDriveFailure(
                                    code = "NOT_FOUND",
                                    message = getString(R.string.drive_no_backup_found),
                                    httpStatus = 200,
                                    step = "list files",
                                    exceptionClass = "EmptyBackupList",
                                    rawDetail = "appDataFolder contains 0 DompetKu .json files"
                                )
                                return@launch
                            }
                            when (val dlRes = driveManager.downloadBackup(accessToken, latest.id)) {
                                is DriveOpResult.Failure -> handleDriveApiFailure(dlRes, accessToken, "download", isRetryAfterRefresh)
                                is DriveOpResult.Success -> {
                                    pendingDriveAction = null
                                    handleRestoreCandidate(dlRes.value, source = "drive", driveFileName = latest.name)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun handleDriveApiFailure(
        failure: DriveOpResult.Failure,
        staleAccessToken: String,
        step: String,
        alreadyRetried: Boolean
    ) {
        if (failure.requiresReauth && !alreadyRetried) {
            // R1: Always evict stale/revoked cached token before retrying authorize() once
            driveManager.clearCachedAccessToken(staleAccessToken)
            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, getString(R.string.drive_token_expired), Toast.LENGTH_SHORT).show()
                driveAuthHandler.requestDriveAccessToken(isRetryAfterRefresh = true)
            }
            return
        }
        pendingDriveAction = null
        emitSimpleDriveFailure(
            code = failure.code,
            message = failure.userMessage,
            httpStatus = failure.httpStatus,
            step = step,
            exceptionClass = failure.exceptionClass,
            rawDetail = failure.detail.ifBlank { "Drive REST failure code=${failure.code} http=${failure.httpStatus ?: -1}" }
        )
    }

    private fun emitSimpleDriveFailure(
        code: String,
        message: String,
        httpStatus: Int? = null,
        step: String = "sign-in",
        exceptionClass: String = "",
        rawDetail: String = ""
    ) {
        val hint = when (code) {
            "DRIVE_API_DISABLED" -> "Buka Google Cloud Console → APIs & Services → Library → aktifkan Google Drive API."
            "TOKEN_EXPIRED", "PERMISSION_DENIED" -> "Token Google berakhir atau dicabut. Ketuk Reset Sesi Google lalu coba login ulang. Jika OAuth Consent Screen masih berstatus Testing, tambahkan Gmail Anda ke Test Users atau Publish App."
            "NOT_FOUND" -> "Pastikan Anda login dengan akun Gmail yang sebelumnya dipakai untuk Backup Drive."
            else -> "Periksa koneksi internet, ketuk Reset Sesi Google untuk login ulang, dan pastikan konfigurasi OAuth Google Cloud Console cocok."
        }
        val diag = DriveAuthDiagnostic(
            code = code,
            statusCode = httpStatus,
            isUserCancellation = false,
            userMessage = message,
            troubleshootingHint = hint,
            packageName = packageName,
            apkSha1 = driveManager.getRuntimeSigningSha1(),
            scope = GoogleDriveBackupManager.DRIVE_APPDATA_SCOPE,
            rawDetail = rawDetail.ifBlank { "Failure code=$code http=${httpStatus ?: -1}" },
            step = step,
            exceptionClass = exceptionClass,
            httpStatus = httpStatus
        )
        emitDriveDiagnostic(diag)
    }

    private suspend fun handleRestoreCandidate(rawJson: String, source: String, driveFileName: String? = null) {
        val migration = BackupSchemaMigrator.validateAndMigrate(rawJson, ZoneId.systemDefault())
        withContext(Dispatchers.Main) {
            when (migration) {
                is MigrationResult.Success -> {
                    emitJsEvent("onBackupRestoreCandidate", JSONObject().apply {
                        put("ok", true)
                        put("source", source)
                        put("fileName", driveFileName ?: "")
                        put("transactionCount", migration.transactionCount)
                        put("sourceSchemaVersion", migration.sourceSchemaVersion)
                        put("exportedAtEpochMs", migration.exportedAtEpochMs ?: 0L)
                        put("migratedPayload", JSONObject(migration.migratedPayloadJson))
                    })
                }
                is MigrationResult.Error -> {
                    val msg = when (migration.code) {
                        MigrationErrorCode.NEWER_SCHEMA ->
                            getString(R.string.backup_newer_schema, migration.detectedVersion ?: 99)
                        MigrationErrorCode.CHECKSUM_MISMATCH, MigrationErrorCode.CORRUPT_JSON ->
                            getString(R.string.backup_corrupt)
                        MigrationErrorCode.MISSING_REQUIRED_FIELDS ->
                            getString(R.string.restore_failed, migration.detail)
                    }
                    val diag = DriveAuthDiagnostic(
                        code = migration.code.name,
                        statusCode = migration.detectedVersion,
                        isUserCancellation = false,
                        userMessage = msg,
                        troubleshootingHint = "Pastikan file backup DompetKu tidak terpotong/rusak dan versi aplikasi sudah terbaru.",
                        packageName = packageName,
                        apkSha1 = driveManager.getRuntimeSigningSha1(),
                        scope = GoogleDriveBackupManager.DRIVE_APPDATA_SCOPE,
                        rawDetail = migration.detail,
                        step = "parse",
                        exceptionClass = "MigrationError:${migration.code.name}"
                    )
                    emitJsEvent("onBackupRestoreCandidate", JSONObject().apply {
                        put("ok", false)
                        put("source", source)
                        put("message", msg)
                        put("diagnostic", diag.toJson())
                    })
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun saveAndShareExport(fileName: String, mimeType: String, bytes: ByteArray, isPdf: Boolean) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val cacheDir = File(cacheDir, "exports").apply { if (!exists()) mkdirs() }
                val shareFile = File(cacheDir, fileName)
                FileOutputStream(shareFile).use { it.write(bytes) }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                        put(MediaStore.Downloads.MIME_TYPE, mimeType)
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DompetKu")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        contentResolver.update(uri, values, null, null)
                    }
                } else {
                    val hasLegacyPerm = ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.WRITE_EXTERNAL_STORAGE
                    ) == PackageManager.PERMISSION_GRANTED
                    val targetDir = if (hasLegacyPerm) {
                        @Suppress("DEPRECATION")
                        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "DompetKu")
                    } else {
                        File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "DompetKu")
                    }
                    if (!targetDir.exists()) targetDir.mkdirs()
                    FileOutputStream(File(targetDir, fileName)).use { it.write(bytes) }
                }

                val shareUri = FileProvider.getUriForFile(
                    this@MainActivity,
                    "${packageName}.fileprovider",
                    shareFile
                )

                withContext(Dispatchers.Main) {
                    val msg = if (isPdf) getString(R.string.export_pdf_success, fileName)
                    else getString(R.string.export_xlsx_success, fileName)
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    emitJsEvent("onExportDone", JSONObject().apply {
                        put("ok", true)
                        put("fileName", fileName)
                        put("message", msg)
                    })

                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mimeType
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        putExtra(Intent.EXTRA_SUBJECT, fileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(shareUri, mimeType)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(shareIntent, getString(R.string.share_report_title)).apply {
                        putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(viewIntent))
                    }
                    startActivity(chooser)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    val msg = getString(R.string.export_failed, e.message ?: "Error tidak diketahui")
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                    emitJsEvent("onExportDone", JSONObject().apply {
                        put("ok", false)
                        put("message", msg)
                    })
                }
            }
        }
    }

    private fun parseExportReportData(reportJson: String): ExportReportData {
        val obj = JSONObject(reportJson)
        val summaryArr = obj.optJSONArray("periodSummaries") ?: JSONArray()
        val summaries = mutableListOf<PeriodSummaryRow>()
        for (i in 0 until summaryArr.length()) {
            val s = summaryArr.optJSONObject(i) ?: continue
            summaries.add(
                PeriodSummaryRow(
                    periodLabel = s.optString("periodLabel"),
                    income = s.optLong("income", 0L),
                    expense = s.optLong("expense", 0L),
                    netBalance = s.optLong("netBalance", 0L)
                )
            )
        }
        val txArr = obj.optJSONArray("transactions") ?: JSONArray()
        val txs = mutableListOf<ExportTransactionRow>()
        for (i in 0 until txArr.length()) {
            val t = txArr.optJSONObject(i) ?: continue
            txs.add(
                ExportTransactionRow(
                    dateIso = t.optString("dateIso"),
                    timeHm = t.optString("timeHm"),
                    typeLabel = t.optString("typeLabel"),
                    rawType = t.optString("rawType"),
                    categoryName = t.optString("categoryName"),
                    subcategoryName = t.optString("subcategoryName"),
                    pocketName = t.optString("pocketName"),
                    toPocketName = t.optString("toPocketName"),
                    amount = t.optLong("amount", 0L),
                    note = t.optString("note"),
                    tags = t.optString("tags")
                )
            )
        }
        return ExportReportData(
            reportTitle = obj.optString("reportTitle", getString(R.string.pdf_report_title)),
            periodLabel = obj.optString("periodLabel", ""),
            exportedAtLabel = obj.optString(
                "exportedAtLabel",
                DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(Instant.now())
            ),
            totalIncome = obj.optLong("totalIncome", 0L),
            totalExpense = obj.optLong("totalExpense", 0L),
            netCashFlow = obj.optLong("netCashFlow", 0L),
            totalBalance = obj.optLong("totalBalance", 0L),
            totalTransfers = obj.optLong("totalTransfers", 0L),
            totalInvestmentIn = obj.optLong("totalInvestmentIn", 0L),
            totalInvestmentOut = obj.optLong("totalInvestmentOut", 0L),
            totalCorrectionsNet = obj.optLong("totalCorrectionsNet", 0L),
            correctionCount = obj.optInt("correctionCount", 0),
            periodSummaries = summaries,
            transactions = txs
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "dompetku_alerts",
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    inner class AndroidBridge(private val context: Context) {

        @JavascriptInterface
        fun getBootstrapConfigJson(): String {
            val today = rolloverMonitor.refreshNow()
            return JSONObject().apply {
                put("todayIso", today.format(DateTimeFormatter.ISO_LOCAL_DATE))
                put("todayFullDateId", IndonesianDateFormatter.formatFullIndonesianDate(today))
                put("zoneId", ZoneId.systemDefault().id)
                put("schemaVersion", BackupSchemaMigrator.CURRENT_SCHEMA_VERSION)
                put("appVersion", "3.2.0")
                put("packageName", packageName)
                put("apkSha1", driveManager.getRuntimeSigningSha1())
                put("balanceVisible", balanceVisibility.isVisible.value)
                put("designTokens", DesignTokens.allTokensJson())
                put("themeTokens", TransactionThemeTokens.allPalettesJson())
                put("signTokens", SignColorResolver.allTokensJson())
                put("iconMapping", IconKeyResolver.mappingJson())
                put("pinStatus", pinManager.getStatusJson())
                put("defaultMonthlyBudgetLines", DefaultMonthlyBudget.defaultLinesJsonArray())
                put("activeReminders", reminderStore.toJsonArray())
                put("canExactAlarm", reminderScheduler.canUseExactAlarms())
            }.toString()
        }

        @JavascriptInterface
        fun resolveDateRangeJson(timeframeKey: String, stepOffset: Int): String {
            val tf = Timeframe.fromWireKey(timeframeKey)
            val today = rolloverMonitor.refreshNow()
            val cur = dateRangeResolver.resolve(tf, stepOffset, today)
            val prev = dateRangeResolver.resolvePrevious(cur, today)
            return JSONObject().apply {
                put("current", cur.toJson())
                put("previous", prev.toJson())
            }.toString()
        }

        @JavascriptInterface
        fun openMaterialDateRangePicker(initialStartIso: String, initialEndIso: String) {
            runOnUiThread {
                val builder = MaterialDatePicker.Builder.dateRangePicker()
                    .setTitleText("Pilih Rentang Tanggal")
                val validPair = CustomTimeframeRepository.validateRange(initialStartIso, initialEndIso)
                if (validPair != null) {
                    val sMs = validPair.first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    val eMs = validPair.second.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                    builder.setSelection(androidx.core.util.Pair(sMs, eMs))
                }
                val picker = builder.build()
                picker.addOnPositiveButtonClickListener { sel ->
                    val sMs = sel.first ?: return@addOnPositiveButtonClickListener
                    val eMs = sel.second ?: sMs
                    val sDate = Instant.ofEpochMilli(sMs).atZone(ZoneOffset.UTC).toLocalDate()
                    val eDate = Instant.ofEpochMilli(eMs).atZone(ZoneOffset.UTC).toLocalDate()
                    val finalS = if (sDate.isAfter(eDate)) eDate else sDate
                    val finalE = if (sDate.isAfter(eDate)) sDate else eDate
                    emitJsEvent("onNativeDateRangePicked", JSONObject().apply {
                        put("startDate", finalS.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        put("endDate", finalE.format(DateTimeFormatter.ISO_LOCAL_DATE))
                        put("autoName", CustomTimeframeRepository.autoGenerateName(finalS, finalE))
                    })
                }
                picker.show(supportFragmentManager, "dompetku_date_range_picker")
            }
        }

        @JavascriptInterface
        fun resolveDateRangeForAnchorJson(timeframeKey: String, anchorIso: String): String {
            val tf = Timeframe.fromWireKey(timeframeKey)
            val anchor = try {
                LocalDate.parse(anchorIso.trim())
            } catch (_: Exception) {
                rolloverMonitor.refreshNow()
            }
            val cur = dateRangeResolver.resolve(tf, 0, anchor)
            return cur.toJson().toString()
        }

        @JavascriptInterface
        fun toggleBalanceVisibility(): Boolean = balanceVisibility.toggle()

        @JavascriptInterface
        fun migrateStateJson(rawStateJson: String): String {
            return when (val res = BackupSchemaMigrator.validateAndMigrate(rawStateJson, ZoneId.systemDefault())) {
                is MigrationResult.Success -> {
                    val legacy = res.extractedLegacyPin
                    if (!legacy.isNullOrBlank()) {
                        pinManager.stageLegacyPinIfNeeded(legacy)
                        applyFlagSecureIfNeeded()
                    }
                    res.migratedPayloadJson
                }
                is MigrationResult.Error -> rawStateJson
            }
        }

        /* ---------- [2] 6-Digit PIN & Keystore Security Bridge ---------- */
        @JavascriptInterface
        fun getPinStatusJson(): String = pinManager.getStatusJson().toString()

        @JavascriptInterface
        fun stageLegacyPin(legacyPin: String): Boolean {
            val ok = pinManager.stageLegacyPinIfNeeded(legacyPin)
            if (ok) applyFlagSecureIfNeeded()
            return ok
        }

        @JavascriptInterface
        fun setSixDigitPin(pin: String): Boolean {
            val ok = pinManager.setNewSixDigitPin(pin)
            if (ok) applyFlagSecureIfNeeded()
            return ok
        }

        @JavascriptInterface
        fun verifyPinJson(candidatePin: String): String {
            val obj = JSONObject()
            when (val res = pinManager.verify(candidatePin)) {
                is PinVerifyResult.Verified -> {
                    obj.put("status", "verified")
                    obj.put("requiresUpgrade", res.requiresUpgradeTo6Digits)
                }
                is PinVerifyResult.WrongPin -> {
                    vibrateError()
                    obj.put("status", "wrong")
                    obj.put("failedAttempts", res.failedAttempts)
                    obj.put("lockoutSeconds", res.lockoutSeconds)
                    obj.put("remainingBeforeLockout", res.remainingBeforeLockout)
                    obj.put(
                        "message",
                        if (res.lockoutSeconds > 0L) getString(R.string.pin_locked_out, res.lockoutSeconds)
                        else getString(R.string.pin_wrong_attempts, res.remainingBeforeLockout)
                    )
                }
                is PinVerifyResult.LockedOut -> {
                    vibrateError()
                    obj.put("status", "locked")
                    obj.put("lockoutSeconds", res.remainingSeconds)
                    obj.put("message", getString(R.string.pin_locked_out, res.remainingSeconds))
                }
                PinVerifyResult.NotConfigured -> {
                    obj.put("status", "none")
                }
            }
            return obj.toString()
        }

        @JavascriptInterface
        fun disablePinWithCurrent(currentPin: String): Boolean {
            val ok = pinManager.disablePin(verifiedByDeviceCredential = false, currentPin = currentPin)
            if (ok) applyFlagSecureIfNeeded()
            return ok
        }

        @JavascriptInterface
        fun setFlagSecure(enabled: Boolean) {
            pinManager.setFlagSecureEnabled(enabled)
            applyFlagSecureIfNeeded()
        }

        @JavascriptInterface
        fun startForgotPinDeviceRecovery(): Boolean {
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
            if (!km.isDeviceSecure) return false
            @Suppress("DEPRECATION")
            val intent = km.createConfirmDeviceCredentialIntent(
                getString(R.string.pin_forgot_title),
                getString(R.string.pin_forgot_desc)
            ) ?: return false
            runOnUiThread { deviceCredentialLauncher.launch(intent) }
            return true
        }

        /* ---------- [7] Reminders Bridge ---------- */
        @JavascriptInterface
        fun requestNotificationPermissionIfNeeded(): Boolean {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED
                ) {
                    runOnUiThread { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    return false
                }
            }
            return true
        }

        @JavascriptInterface
        fun getActiveRemindersJson(): String = reminderStore.toJsonArray().toString()

        @JavascriptInterface
        fun scheduleReminderAt(dateIso: String, timeHm: String, repeatKey: String, label: String): String {
            requestNotificationPermissionIfNeeded()
            val repeat = ReminderRepeat.fromWireKey(repeatKey)
            val now = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val trigger = ReminderScheduleCalculator.computeTriggerForDateTime(dateIso, timeHm, repeat, now, zone)
            val parts = timeHm.split(":")
            val item = ReminderItem(
                id = reminderStore.nextId(),
                mode = ReminderMode.AT_TIME,
                repeat = repeat,
                triggerAtEpochMs = trigger,
                label = label.ifBlank { getString(R.string.reminder_default_body) },
                hourOfDay = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 20,
                minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0,
                enabled = true
            )
            reminderScheduler.schedule(item)
            return reminderStore.toJsonArray().toString()
        }

        @JavascriptInterface
        fun scheduleReminderCountdown(delayMinutes: Int, label: String): String {
            requestNotificationPermissionIfNeeded()
            val now = System.currentTimeMillis()
            val trigger = ReminderScheduleCalculator.computeTriggerForCountdown(delayMinutes, now)
            val item = ReminderItem(
                id = reminderStore.nextId(),
                mode = ReminderMode.COUNTDOWN,
                repeat = ReminderRepeat.ONCE,
                triggerAtEpochMs = trigger,
                label = label.ifBlank { getString(R.string.reminder_default_body) },
                enabled = true
            )
            reminderScheduler.schedule(item)
            return reminderStore.toJsonArray().toString()
        }

        @JavascriptInterface
        fun cancelReminder(reminderId: Int): String {
            reminderScheduler.cancel(reminderId)
            return reminderStore.toJsonArray().toString()
        }

        /* ---------- [13] Drive Diagnostics & Clipboard ---------- */
        @JavascriptInterface
        fun copyToClipboard(text: String) {
            runOnUiThread {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("DompetKu Diagnostics", text))
                Toast.makeText(context, getString(R.string.diag_copied), Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun getDriveDiagnosticsSummaryJson(): String {
            val (gmsOk, gmsCode) = driveManager.isPlayServicesAvailable()
            return JSONObject().apply {
                put("packageName", packageName)
                put("apkSha1", driveManager.getRuntimeSigningSha1())
                put("scope", GoogleDriveBackupManager.DRIVE_APPDATA_SCOPE)
                put("online", driveManager.isOnline())
                put("playServicesOk", gmsOk)
                put("playServicesCode", gmsCode)
            }.toString()
        }

        /* ---------- [14] Export & Backup Bridge ---------- */
        @JavascriptInterface
        fun exportXlsxReport(reportJson: String, fileName: String) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val data = parseExportReportData(reportJson)
                    val bytes = XlsxWriter.generateBytes(data)
                    val safeName = if (fileName.endsWith(".xlsx")) fileName else "$fileName.xlsx"
                    saveAndShareExport(
                        fileName = safeName,
                        mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        bytes = bytes,
                        isPdf = false
                    )
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, getString(R.string.export_failed, e.message ?: "XLSX"), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        @JavascriptInterface
        fun exportPdfReport(reportJson: String, fileName: String) {
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val data = parseExportReportData(reportJson)
                    val bytes = PdfReportGenerator.generateBytes(this@MainActivity, data)
                    val safeName = if (fileName.endsWith(".pdf")) fileName else "$fileName.pdf"
                    saveAndShareExport(fileName = safeName, mimeType = "application/pdf", bytes = bytes, isPdf = true)
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, getString(R.string.export_failed, e.message ?: "PDF"), Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        @JavascriptInterface
        fun startLocalBackupSaf(payloadJson: String, suggestedName: String) {
            lifecycleScope.launch(Dispatchers.IO) {
                val wrapped = BackupSchemaMigrator.wrapWithEnvelope(payloadJson, appVersion = "3.2.0")
                withContext(Dispatchers.Main) {
                    pendingLocalBackupJson = wrapped
                    createLocalBackupLauncher.launch(suggestedName)
                }
            }
        }

        @JavascriptInterface
        fun startLocalRestoreSaf() {
            runOnUiThread { openLocalBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }

        @JavascriptInterface
        fun startDriveBackup(payloadJson: String) {
            lifecycleScope.launch(Dispatchers.IO) {
                val wrapped = BackupSchemaMigrator.wrapWithEnvelope(payloadJson, appVersion = "3.2.0")
                withContext(Dispatchers.Main) {
                    pendingDriveAction = PendingDriveAction.Upload(wrapped)
                    driveAuthHandler.requestDriveAccessToken(isRetryAfterRefresh = false)
                }
            }
        }

        @JavascriptInterface
        fun startDriveRestore() {
            runOnUiThread {
                pendingDriveAction = PendingDriveAction.RestoreLatest
                driveAuthHandler.requestDriveAccessToken(isRetryAfterRefresh = false)
            }
        }

        @JavascriptInterface
        fun signOutDriveAccount() {
            runOnUiThread {
                pendingDriveAction = null
                driveAuthHandler.signOutAndResetSession { ok, msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    emitJsEvent("onDriveSignOutDone", JSONObject().apply {
                        put("ok", ok)
                        put("message", msg)
                    })
                }
            }
        }

        @JavascriptInterface
        fun saveFile(fileName: String, mimeType: String, base64Data: String): Boolean {
            return try {
                val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                saveAndShareExport(fileName, mimeType, bytes, isPdf = mimeType == "application/pdf")
                true
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(context, getString(R.string.export_failed, e.message ?: ""), Toast.LENGTH_LONG).show()
                }
                false
            }
        }

        @JavascriptInterface
        fun setStatusBarDark(isDark: Boolean) {
            runOnUiThread {
                val bgColor = Color.parseColor(if (isDark) DesignTokens.DARK.bg else DesignTokens.LIGHT.bg)
                window.statusBarColor = bgColor
                window.navigationBarColor = bgColor
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }

        @JavascriptInterface
        fun showToast(message: String) {
            runOnUiThread { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
        }
    }
}
