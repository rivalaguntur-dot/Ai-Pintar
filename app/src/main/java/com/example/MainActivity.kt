package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.FloatingOverlayService
import com.example.ui.screens.MainScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var pendingAutoStartAfterOverlay = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshOverlayPermission()
        if (Settings.canDrawOverlays(this)) {
            startBubbleService()
            if (pendingAutoStartAfterOverlay && !viewModel.hasMediaProjection.value) {
                pendingAutoStartAfterOverlay = false
                requestMediaProjection()
            }
        } else {
            pendingAutoStartAfterOverlay = false
            Toast.makeText(this, "Izin overlay diperlukan untuk panel bulat", Toast.LENGTH_SHORT).show()
        }
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val intent = Intent(this, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_SET_MEDIA_PROJECTION
                putExtra(FloatingOverlayService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(FloatingOverlayService.EXTRA_DATA_INTENT, result.data)
            }
            ContextCompat.startForegroundService(this, intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Auto-launch floating circular panel immediately when overlay permission is already granted
        if (Settings.canDrawOverlays(this)) {
            startBubbleService()
        }

        setContent {
            MyApplicationTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val history by viewModel.history.collectAsStateWithLifecycle()
                val hasOverlay by viewModel.hasOverlayPermission.collectAsStateWithLifecycle()
                val hasProjection by viewModel.hasMediaProjection.collectAsStateWithLifecycle()
                val isBubbleRunning by viewModel.isBubbleRunning.collectAsStateWithLifecycle()

                MainScreen(
                    settings = settings,
                    history = history,
                    hasOverlayPermission = hasOverlay,
                    hasMediaProjection = hasProjection,
                    isBubbleRunning = isBubbleRunning,
                    onSelectMode = { mode -> viewModel.selectMode(mode) },
                    onOpacityChange = { opacity -> viewModel.setBubbleOpacity(opacity) },
                    onBubbleSizeChange = { size -> viewModel.setBubbleSize(size) },
                    onAutoCopyChange = { enabled -> viewModel.setAutoCopy(enabled) },
                    onAutoOpenGoogleChange = { enabled -> viewModel.setAutoOpenGooglePanel(enabled) },
                    onTranslateLangChange = { lang -> viewModel.setTranslateTargetLang(lang) },
                    onSaveHistoryChange = { enabled -> viewModel.setSaveHistory(enabled) },
                    onToggleBubble = { handleToggleBubble() },
                    onRequestOverlayPermission = { openOverlaySettings() },
                    onRequestMediaProjection = { requestMediaProjection() },
                    onCopyHistory = { text ->
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("FloatScan", text))
                        Toast.makeText(this, "Teks dicopy!", Toast.LENGTH_SHORT).show()
                    },
                    onOpenHistoryInGooglePanel = { item ->
                        if (Settings.canDrawOverlays(this)) {
                            val intent = Intent(this, FloatingOverlayService::class.java).apply {
                                action = FloatingOverlayService.ACTION_OPEN_GOOGLE_PANEL
                                putExtra(FloatingOverlayService.EXTRA_QUERY_TEXT, item.text)
                                putExtra(FloatingOverlayService.EXTRA_MODE_CODE, item.modeCode)
                            }
                            ContextCompat.startForegroundService(this, intent)
                        } else {
                            openOverlaySettings()
                        }
                    },
                    onFloatQueryFromBypassTab = { query, isTranslate ->
                        if (Settings.canDrawOverlays(this)) {
                            val modeCode = if (isTranslate) "03" else "02"
                            val intent = Intent(this, FloatingOverlayService::class.java).apply {
                                action = FloatingOverlayService.ACTION_OPEN_GOOGLE_PANEL
                                putExtra(FloatingOverlayService.EXTRA_QUERY_TEXT, query)
                                putExtra(FloatingOverlayService.EXTRA_MODE_CODE, modeCode)
                            }
                            ContextCompat.startForegroundService(this, intent)
                        } else {
                            openOverlaySettings()
                        }
                    },
                    onClearHistory = { viewModel.clearHistory() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshOverlayPermission()
        if (Settings.canDrawOverlays(this) && !viewModel.isBubbleRunning.value) {
            startBubbleService()
        }
    }

    private fun handleToggleBubble() {
        if (!Settings.canDrawOverlays(this)) {
            pendingAutoStartAfterOverlay = true
            openOverlaySettings()
            return
        }

        if (viewModel.isBubbleRunning.value) {
            val stopIntent = Intent(this, FloatingOverlayService::class.java).apply {
                action = FloatingOverlayService.ACTION_STOP_SERVICE
            }
            startService(stopIntent)
        } else {
            startBubbleService()
            if (!viewModel.hasMediaProjection.value) {
                requestMediaProjection()
            }
        }
    }

    private fun startBubbleService() {
        val intent = Intent(this, FloatingOverlayService::class.java).apply {
            action = FloatingOverlayService.ACTION_START_BUBBLE
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        overlayPermissionLauncher.launch(intent)
    }

    private fun requestMediaProjection() {
        if (!Settings.canDrawOverlays(this)) {
            pendingAutoStartAfterOverlay = true
            openOverlaySettings()
            return
        }
        startBubbleService()
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        mediaProjectionLauncher.launch(intent)
    }
}
