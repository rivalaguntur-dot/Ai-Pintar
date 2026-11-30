package com.example.ocr

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.util.DisplayMetrics
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

class ScreenCaptureManager(
    private val context: Context,
    private val onSessionStopped: () -> Unit
) {
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private val frameLock = Any()
    private var latestBitmap: Bitmap? = null
    private val latestFrameTimeMs = AtomicLong(0L)

    private var screenWidth = 1080
    private var screenHeight = 1920
    private var screenDensity = 320

    val isReady: Boolean
        get() = mediaProjection != null && virtualDisplay != null

    fun startSession(resultCode: Int, data: Intent): Boolean {
        stopSession()
        updateDisplayMetrics()

        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = try {
            manager.getMediaProjection(resultCode, data)
        } catch (_: Exception) {
            null
        } ?: return false

        mediaProjection = projection

        val thread = HandlerThread("FloatScanCapture").apply { start() }
        captureThread = thread
        val handler = Handler(thread.looper)
        captureHandler = handler

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSession()
                onSessionStopped()
            }

            override fun onCapturedContentResize(width: Int, height: Int) {
                if (width > 0 && height > 0 && (width != screenWidth || height != screenHeight)) {
                    screenWidth = width
                    screenHeight = height
                    recreateReaderAndDisplay()
                }
            }
        }, handler)

        createReaderAndDisplay(projection, handler)
        return true
    }

    @SuppressLint("WrongConstant")
    private fun createReaderAndDisplay(projection: MediaProjection, handler: Handler) {
        imageReader?.close()
        val reader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
        reader.setOnImageAvailableListener({ r ->
            var image: Image? = null
            try {
                image = r.acquireLatestImage()
                if (image != null) {
                    val bmp = imageToBitmap(image)
                    if (bmp != null) {
                        synchronized(frameLock) {
                            latestBitmap?.recycle()
                            latestBitmap = bmp
                        }
                        latestFrameTimeMs.set(System.currentTimeMillis())
                    }
                }
            } catch (_: Exception) {
            } finally {
                image?.close()
            }
        }, handler)
        imageReader = reader

        virtualDisplay?.release()
        virtualDisplay = projection.createVirtualDisplay(
            "FloatScanDisplay",
            screenWidth,
            screenHeight,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )
    }

    private fun recreateReaderAndDisplay() {
        val projection = mediaProjection ?: return
        val handler = captureHandler ?: return
        createReaderAndDisplay(projection, handler)
    }

    suspend fun captureRegion(cropRect: Rect?): Bitmap? = withContext(Dispatchers.Default) {
        if (!isReady) return@withContext null

        val triggerTime = System.currentTimeMillis()
        // Wait briefly for a post-overlay-hide frame to arrive
        var waited = 0
        while (latestFrameTimeMs.get() < triggerTime && waited < 280) {
            delay(30)
            waited += 30
        }

        val fullCopy: Bitmap? = synchronized(frameLock) {
            latestBitmap?.let { src ->
                if (!src.isRecycled) src.copy(Bitmap.Config.ARGB_8888, false) else null
            }
        }

        if (fullCopy == null) return@withContext null
        if (cropRect == null) return@withContext fullCopy

        val left = cropRect.left.coerceIn(0, fullCopy.width - 1)
        val top = cropRect.top.coerceIn(0, fullCopy.height - 1)
        val right = cropRect.right.coerceIn(left + 1, fullCopy.width)
        val bottom = cropRect.bottom.coerceIn(top + 1, fullCopy.height)
        val width = (right - left).coerceAtLeast(1)
        val height = (bottom - top).coerceAtLeast(1)

        return@withContext try {
            val cropped = Bitmap.createBitmap(fullCopy, left, top, width, height)
            if (cropped !== fullCopy) {
                fullCopy.recycle()
            }
            cropped
        } catch (_: Exception) {
            fullCopy
        }
    }

    fun stopSession() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        try {
            mediaProjection?.stop()
        } catch (_: Exception) {
        }
        mediaProjection = null
        synchronized(frameLock) {
            latestBitmap?.recycle()
            latestBitmap = null
        }
        captureThread?.quitSafely()
        captureThread = null
        captureHandler = null
    }

    @Suppress("DEPRECATION")
    private fun updateDisplayMetrics() {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.maximumWindowMetrics
            screenWidth = metrics.bounds.width().coerceAtLeast(1)
            screenHeight = metrics.bounds.height().coerceAtLeast(1)
            screenDensity = context.resources.displayMetrics.densityDpi
        } else {
            val dm = DisplayMetrics()
            wm.defaultDisplay.getRealMetrics(dm)
            screenWidth = dm.widthPixels.coerceAtLeast(1)
            screenHeight = dm.heightPixels.coerceAtLeast(1)
            screenDensity = dm.densityDpi
        }
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val planes = image.planes
        if (planes.isEmpty()) return null
        val buffer = planes[0].buffer
        val pixelStride = planes[0].pixelStride
        val rowStride = planes[0].rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val bitmapWidth = image.width + rowPadding / pixelStride
        val temp = Bitmap.createBitmap(bitmapWidth, image.height, Bitmap.Config.ARGB_8888)
        temp.copyPixelsFromBuffer(buffer)
        return if (bitmapWidth != image.width) {
            val cropped = Bitmap.createBitmap(temp, 0, 0, image.width, image.height)
            temp.recycle()
            cropped
        } else {
            temp
        }
    }
}
