package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.OverlayRuntimeState
import com.example.data.PreferencesRepository
import com.example.model.OverlaySettings
import com.example.model.ScanMode
import com.example.ocr.OcrProcessor
import com.example.ocr.ScreenCaptureManager
import com.example.ui.overlay.CapturePermissionActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class FloatingOverlayService : Service() {

    companion object {
        const val ACTION_START_BUBBLE = "com.example.action.START_BUBBLE"
        const val ACTION_STOP_SERVICE = "com.example.action.STOP_SERVICE"
        const val ACTION_SET_MEDIA_PROJECTION = "com.example.action.SET_MEDIA_PROJECTION"
        const val ACTION_OPEN_GOOGLE_PANEL = "com.example.action.OPEN_GOOGLE_PANEL"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA_INTENT = "extra_data_intent"
        const val EXTRA_QUERY_TEXT = "extra_query_text"
        const val EXTRA_MODE_CODE = "extra_mode_code"

        private const val CHANNEL_ID = "floatscan_overlay_channel"
        private const val NOTIF_ID = 1042
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var ocrProcessor: OcrProcessor
    private lateinit var screenCaptureManager: ScreenCaptureManager

    private var currentSettings = OverlaySettings()

    private var bubbleView: FloatingBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var selectionView: SelectionOverlayView? = null
    private var googlePanelView: GooglePanelOverlayView? = null

    private var pendingCaptureAfterPermission = false
    private var pendingCropRect: Rect? = null
    private var pendingMode: ScanMode = ScanMode.COPY_BYPASS

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        prefsRepo = PreferencesRepository(applicationContext)
        ocrProcessor = OcrProcessor()
        screenCaptureManager = ScreenCaptureManager(applicationContext) {
            serviceScope.launch {
                OverlayRuntimeState.setMediaProjectionActive(false)
            }
        }

        createNotificationChannel()
        startForegroundCompat(useMediaProjectionType = false)
        OverlayRuntimeState.setBubbleServiceRunning(true)

        serviceScope.launch {
            prefsRepo.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                updateBubbleAppearance(settings)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_SET_MEDIA_PROJECTION -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA_INTENT)
                }

                if (resultCode == Activity.RESULT_OK && data != null) {
                    startForegroundCompat(useMediaProjectionType = true)
                    val ok = screenCaptureManager.startSession(resultCode, data)
                    OverlayRuntimeState.setMediaProjectionActive(ok)
                    ensureBubbleVisible()

                    if (ok && pendingCaptureAfterPermission) {
                        val rect = pendingCropRect
                        val mode = pendingMode
                        pendingCaptureAfterPermission = false
                        pendingCropRect = null
                        serviceScope.launch {
                            delay(220)
                            executeCaptureAndScan(rect, mode)
                        }
                    }
                } else {
                    pendingCaptureAfterPermission = false
                    pendingCropRect = null
                    ensureBubbleVisible()
                }
            }

            ACTION_OPEN_GOOGLE_PANEL -> {
                val query = intent.getStringExtra(EXTRA_QUERY_TEXT).orEmpty()
                val mode = ScanMode.fromCode(intent.getStringExtra(EXTRA_MODE_CODE))
                if (Settings.canDrawOverlays(this)) {
                    ensureBubbleVisible()
                    showGooglePanel(query, mode, null)
                }
            }

            else -> {
                if (Settings.canDrawOverlays(this)) {
                    ensureBubbleVisible()
                } else {
                    stopSelf()
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(useMediaProjectionType: Boolean) {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (useMediaProjectionType) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (useMediaProjectionType) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIF_ID, notification, fgsType)
    }

    private fun ensureBubbleVisible() {
        if (!Settings.canDrawOverlays(this)) return
        if (bubbleView != null) {
            bubbleView?.visibility = View.VISIBLE
            return
        }

        val density = resources.displayMetrics.density
        val sizePx = (currentSettings.bubbleSize.sizeDp * density).toInt()
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW - sizePx - (10 * density).toInt()
            y = (screenH * 0.34f).toInt()
        }

        val view = FloatingBubbleView(
            context = this,
            windowManager = windowManager,
            layoutParams = params,
            onTap = { onBubbleTapped() }
        ).apply {
            applyStyle(
                opacity = currentSettings.bubbleOpacity,
                noEffect = currentSettings.activeMode == ScanMode.NO_EFFECT
            )
        }

        try {
            windowManager.addView(view, params)
            bubbleView = view
            bubbleParams = params
        } catch (_: Exception) {
        }
    }

    private fun updateBubbleAppearance(settings: OverlaySettings) {
        val view = bubbleView ?: return
        val params = bubbleParams ?: return
        val density = resources.displayMetrics.density
        val targetSizePx = (settings.bubbleSize.sizeDp * density).toInt()
        if (params.width != targetSizePx || params.height != targetSizePx) {
            params.width = targetSizePx
            params.height = targetSizePx
            try {
                windowManager.updateViewLayout(view, params)
            } catch (_: Exception) {
            }
        }
        view.applyStyle(
            opacity = settings.bubbleOpacity,
            noEffect = settings.activeMode == ScanMode.NO_EFFECT
        )
    }

    private fun onBubbleTapped() {
        if (googlePanelView != null) {
            closeGooglePanel()
            return
        }
        if (selectionView != null) {
            closeSelectionOverlay()
            return
        }

        if (currentSettings.activeMode == ScanMode.AUTO_FULL) {
            triggerCaptureOrRequestPermission(cropRect = null, mode = ScanMode.AUTO_FULL)
        } else {
            showSelectionOverlay()
        }
    }

    private fun showSelectionOverlay() {
        if (!Settings.canDrawOverlays(this) || selectionView != null) return
        bubbleView?.visibility = View.GONE

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val view = SelectionOverlayView(
            context = this,
            initialMode = currentSettings.activeMode,
            hasMinimizedTab = googlePanelView != null,
            onConfirm = { rect, chosenMode ->
                closeSelectionOverlay()
                val captureRect = if (chosenMode == ScanMode.AUTO_FULL) null else rect
                triggerCaptureOrRequestPermission(captureRect, chosenMode)
            },
            onResumeMinimizedTab = {
                closeSelectionOverlay()
                resumeMinimizedGooglePanel()
            },
            onCancel = {
                closeSelectionOverlay()
                bubbleView?.visibility = View.VISIBLE
            },
            onModeChanged = { newMode ->
                serviceScope.launch {
                    prefsRepo.setActiveMode(newMode)
                }
            }
        )

        try {
            windowManager.addView(view, params)
            selectionView = view
        } catch (_: Exception) {
            bubbleView?.visibility = View.VISIBLE
        }
    }

    private fun closeSelectionOverlay() {
        selectionView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        selectionView = null
    }

    private fun triggerCaptureOrRequestPermission(cropRect: Rect?, mode: ScanMode) {
        if (!screenCaptureManager.isReady) {
            pendingCaptureAfterPermission = true
            pendingCropRect = cropRect
            pendingMode = mode
            val intent = Intent(this, CapturePermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            startActivity(intent)
            return
        }

        serviceScope.launch {
            executeCaptureAndScan(cropRect, mode)
        }
    }

    private suspend fun executeCaptureAndScan(cropRect: Rect?, mode: ScanMode) {
        bubbleView?.visibility = View.INVISIBLE
        delay(120)

        val cropped = screenCaptureManager.captureRegion(cropRect)
        bubbleView?.visibility = View.VISIBLE

        if (cropped == null) {
            Toast.makeText(this, "Gagal menangkap layar. Coba lagi.", Toast.LENGTH_SHORT).show()
            return
        }

        val ocrResult = ocrProcessor.extractText(cropped)
        val extractedText = ocrResult.getOrDefault("").trim()

        if (extractedText.isNotBlank()) {
            if (currentSettings.saveHistory) {
                prefsRepo.addHistoryItem(extractedText, mode.code)
            }
            OverlayRuntimeState.setStatusMessage("Mode aktif: ${mode.statusKey}")
        } else {
            Toast.makeText(
                this,
                if (mode == ScanMode.SCAN_GAMBAR) "Gambar tertangkap!" else "Tidak ada teks terdeteksi",
                Toast.LENGTH_SHORT
            ).show()
        }

        if (currentSettings.autoOpenGooglePanel || extractedText.isNotBlank() || mode == ScanMode.SCAN_GAMBAR) {
            showGooglePanel(
                query = extractedText,
                mode = mode,
                croppedPreview = if (mode == ScanMode.SCAN_GAMBAR) cropped else null
            )
        } else {
            cropped.recycle()
        }
    }

    private fun showGooglePanel(query: String, mode: ScanMode, croppedPreview: Bitmap?) {
        closeGooglePanel()
        if (!Settings.canDrawOverlays(this)) return
        bubbleView?.visibility = View.GONE

        // FLAG_NOT_FOCUSABLE keeps underlying app focus intact automatically (Bypass Tab)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            @Suppress("DEPRECATION")
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        val themedContext = ContextThemeWrapper(this, android.R.style.Theme_DeviceDefault_Light)
        val panel = GooglePanelOverlayView(
            context = themedContext,
            initialQuery = query,
            initialMode = mode,
            translateTargetLang = currentSettings.translateTargetLang,
            croppedPreview = croppedPreview,
            onCopyText = { txt ->
                copyToClipboard(txt)
                Toast.makeText(this, "Teks dicopy!", Toast.LENGTH_SHORT).show()
            },
            onRequestInputFocus = { needFocus ->
                val targetPanel = googlePanelView ?: return@GooglePanelOverlayView
                params.flags = if (needFocus) {
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                } else {
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                }
                try {
                    windowManager.updateViewLayout(targetPanel, params)
                } catch (_: Exception) {
                }
            },
            onMinimize = {
                minimizeGooglePanel()
            },
            onClose = {
                closeGooglePanel()
                bubbleView?.visibility = View.VISIBLE
            }
        )

        try {
            windowManager.addView(panel, params)
            googlePanelView = panel
        } catch (_: Exception) {
            bubbleView?.visibility = View.VISIBLE
        }
    }

    private fun minimizeGooglePanel() {
        googlePanelView?.visibility = View.GONE
        bubbleView?.visibility = View.VISIBLE
    }

    private fun resumeMinimizedGooglePanel() {
        val panel = googlePanelView ?: return
        bubbleView?.visibility = View.GONE
        panel.visibility = View.VISIBLE
    }

    private fun closeGooglePanel() {
        googlePanelView?.let { panel ->
            panel.destroyPanel()
            try {
                windowManager.removeView(panel)
            } catch (_: Exception) {
            }
        }
        googlePanelView = null
    }

    private fun copyToClipboard(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("FloatScan OCR", text))
    }

    private fun overlayWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).apply { action = ACTION_STOP_SERVICE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_floatscan)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Hentikan Panel", stopIntent)
            .build()
    }

    override fun onDestroy() {
        closeSelectionOverlay()
        closeGooglePanel()
        bubbleView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        bubbleView = null
        screenCaptureManager.stopSession()
        ocrProcessor.close()
        OverlayRuntimeState.setMediaProjectionActive(false)
        OverlayRuntimeState.setBubbleServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
