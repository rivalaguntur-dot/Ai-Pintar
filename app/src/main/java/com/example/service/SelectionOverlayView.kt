package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.ScanMode
import kotlin.math.abs

@SuppressLint("ViewConstructor")
class SelectionOverlayView(
    context: Context,
    initialMode: ScanMode,
    hasMinimizedTab: Boolean,
    private val onConfirm: (Rect, ScanMode) -> Unit,
    private val onResumeMinimizedTab: () -> Unit,
    private val onCancel: () -> Unit,
    private val onModeChanged: (ScanMode) -> Unit
) : FrameLayout(context) {

    private var activeMode: ScanMode = initialMode
    private val density = resources.displayMetrics.density

    private val cropCanvasView = CropCanvasView(context)
    private val modeChipViews = mutableMapOf<ScanMode, TextView>()

    init {
        setWillNotDraw(true)
        addView(
            cropCanvasView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        // Top quick-mode bar + cancel button
        val topContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(38), dp(12), dp(8))
        }

        val chipScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        val chipRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        ScanMode.entries.forEach { mode ->
            val chip = TextView(context).apply {
                text = "${mode.code} ${mode.title}"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(10), dp(6), dp(10), dp(6))
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                layoutParams = lp
                setOnClickListener {
                    activeMode = mode
                    updateChipStyles()
                    cropCanvasView.applyMode(mode)
                    onModeChanged(mode)
                }
            }
            modeChipViews[mode] = chip
            chipRow.addView(chip)
        }
        chipScroll.addView(chipRow)
        topContainer.addView(
            chipScroll,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        if (hasMinimizedTab) {
            val resumeTabBtn = TextView(context).apply {
                text = "Tab"
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = createRoundBg(Color.parseColor("#0891B2"), dp(16).toFloat(), Color.parseColor("#22D3EE"))
                setOnClickListener { onResumeMinimizedTab() }
            }
            topContainer.addView(resumeTabBtn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(6) })
        }

        val closeBtn = TextView(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = createRoundBg(Color.argb(180, 30, 32, 48), dp(18).toFloat())
            setOnClickListener { onCancel() }
        }
        topContainer.addView(closeBtn, LinearLayout.LayoutParams(dp(38), dp(38)).apply {
            marginStart = dp(8)
        })

        addView(
            topContainer,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.TOP)
        )

        // Bottom-center purple circular Checkmark button matching the screenshot
        val confirmButton = CheckmarkCircleButton(context).apply {
            contentDescription = "Scan area terpilih"
            setOnClickListener {
                val rect = cropCanvasView.getSelectionScreenRect()
                onConfirm(rect, activeMode)
            }
        }
        val confirmLp = LayoutParams(dp(64), dp(64), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(48)
        }
        addView(confirmButton, confirmLp)

        updateChipStyles()
        cropCanvasView.applyMode(activeMode)
    }

    private fun updateChipStyles() {
        modeChipViews.forEach { (mode, tv) ->
            val isSelected = mode == activeMode
            tv.setTextColor(if (isSelected) Color.WHITE else Color.parseColor("#CBD5E1"))
            tv.background = createRoundBg(
                color = if (isSelected) Color.parseColor("#7C3AED") else Color.argb(190, 18, 20, 34),
                radius = dp(16).toFloat(),
                strokeColor = if (isSelected) Color.parseColor("#C4B5FD") else Color.argb(90, 148, 163, 184)
            )
        }
    }

    private fun createRoundBg(
        color: Int,
        radius: Float,
        strokeColor: Int? = null
    ) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeColor != null) {
            setStroke(dp(1), strokeColor)
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    private inner class CheckmarkCircleButton(context: Context) : View(context) {
        private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6D28D9")
            style = Paint.Style.FILL
        }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#A78BFA")
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
        }
        private val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3.5f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val checkPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val r = minOf(width, height) / 2f - 3f * density
            canvas.drawCircle(cx, cy, r, circlePaint)
            canvas.drawCircle(cx, cy, r, ringPaint)

            checkPath.reset()
            checkPath.moveTo(cx - r * 0.34f, cy + r * 0.02f)
            checkPath.lineTo(cx - r * 0.08f, cy + r * 0.28f)
            checkPath.lineTo(cx + r * 0.36f, cy - r * 0.24f)
            canvas.drawPath(checkPath, checkPaint)
        }
    }

    private inner class CropCanvasView(context: Context) : View(context) {
        private val selectionRect = RectF()
        private var initialized = false
        private var noEffectMode = false

        private val scrimPaint = Paint().apply {
            color = Color.argb(145, 0, 0, 0)
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#7C3AED")
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
        }
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9333EA")
            style = Paint.Style.FILL
        }
        private val handleInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 241, 245, 249)
            textSize = 11.5f * density
            typeface = Typeface.DEFAULT_BOLD
        }
        private val scrimPath = Path()

        private var activeHandle = Handle.NONE
        private var lastX = 0f
        private var lastY = 0f

        fun applyMode(mode: ScanMode) {
            noEffectMode = mode == ScanMode.NO_EFFECT
            scrimPaint.color = if (noEffectMode) Color.argb(28, 0, 0, 0) else Color.argb(145, 0, 0, 0)
            if (mode == ScanMode.AUTO_FULL && width > 0 && height > 0) {
                selectionRect.set(
                    dp(16).toFloat(),
                    dp(96).toFloat(),
                    (width - dp(16)).toFloat(),
                    (height - dp(136)).toFloat()
                )
            }
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (!initialized && w > 0 && h > 0) {
                initialized = true
                if (activeMode == ScanMode.AUTO_FULL) {
                    selectionRect.set(dp(16).toFloat(), dp(96).toFloat(), (w - dp(16)).toFloat(), (h - dp(136)).toFloat())
                } else {
                    // Default region matches the screenshot's upper-left purple box
                    selectionRect.set(w * 0.08f, h * 0.14f, w * 0.72f, h * 0.42f)
                }
            }
        }

        fun getSelectionScreenRect(): Rect {
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            return Rect(
                (selectionRect.left + loc[0]).toInt(),
                (selectionRect.top + loc[1]).toInt(),
                (selectionRect.right + loc[0]).toInt(),
                (selectionRect.bottom + loc[1]).toInt()
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            scrimPath.reset()
            scrimPath.fillType = Path.FillType.EVEN_ODD
            scrimPath.addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
            scrimPath.addRect(selectionRect, Path.Direction.CW)
            canvas.drawPath(scrimPath, scrimPaint)

            canvas.drawRect(selectionRect, borderPaint)

            val handleR = 8.5f * density
            val innerR = 3f * density
            val corners = listOf(
                selectionRect.left to selectionRect.top,
                selectionRect.right to selectionRect.top,
                selectionRect.left to selectionRect.bottom,
                selectionRect.right to selectionRect.bottom
            )
            corners.forEach { (cx, cy) ->
                canvas.drawCircle(cx, cy, handleR, handlePaint)
                canvas.drawCircle(cx, cy, innerR, handleInnerPaint)
            }

            val label = "Geser sudut untuk atur area"
            val labelY = (selectionRect.bottom + 20f * density).coerceAtMost(height - 130f * density)
            canvas.drawText(label, selectionRect.left + 4f * density, labelY, hintPaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x
            val y = event.y
            val touchSlop = 32f * density
            val minSize = 72f * density

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = x
                    lastY = y
                    activeHandle = when {
                        abs(x - selectionRect.left) < touchSlop && abs(y - selectionRect.top) < touchSlop -> Handle.TOP_LEFT
                        abs(x - selectionRect.right) < touchSlop && abs(y - selectionRect.top) < touchSlop -> Handle.TOP_RIGHT
                        abs(x - selectionRect.left) < touchSlop && abs(y - selectionRect.bottom) < touchSlop -> Handle.BOTTOM_LEFT
                        abs(x - selectionRect.right) < touchSlop && abs(y - selectionRect.bottom) < touchSlop -> Handle.BOTTOM_RIGHT
                        selectionRect.contains(x, y) -> Handle.MOVE
                        else -> Handle.DRAW_NEW
                    }
                    if (activeHandle == Handle.DRAW_NEW) {
                        selectionRect.set(x, y, x + minSize, y + minSize)
                        clampRect()
                        activeHandle = Handle.BOTTOM_RIGHT
                    }
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = x - lastX
                    val dy = y - lastY
                    lastX = x
                    lastY = y

                    when (activeHandle) {
                        Handle.MOVE -> {
                            selectionRect.offset(dx, dy)
                            keepInsideBounds()
                        }
                        Handle.TOP_LEFT -> {
                            selectionRect.left = (selectionRect.left + dx).coerceAtMost(selectionRect.right - minSize)
                            selectionRect.top = (selectionRect.top + dy).coerceAtMost(selectionRect.bottom - minSize)
                            clampRect()
                        }
                        Handle.TOP_RIGHT -> {
                            selectionRect.right = (selectionRect.right + dx).coerceAtLeast(selectionRect.left + minSize)
                            selectionRect.top = (selectionRect.top + dy).coerceAtMost(selectionRect.bottom - minSize)
                            clampRect()
                        }
                        Handle.BOTTOM_LEFT -> {
                            selectionRect.left = (selectionRect.left + dx).coerceAtMost(selectionRect.right - minSize)
                            selectionRect.bottom = (selectionRect.bottom + dy).coerceAtLeast(selectionRect.top + minSize)
                            clampRect()
                        }
                        Handle.BOTTOM_RIGHT -> {
                            selectionRect.right = (selectionRect.right + dx).coerceAtLeast(selectionRect.left + minSize)
                            selectionRect.bottom = (selectionRect.bottom + dy).coerceAtLeast(selectionRect.top + minSize)
                            clampRect()
                        }
                        else -> Unit
                    }
                    invalidate()
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    activeHandle = Handle.NONE
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun clampRect() {
            val minSize = 72f * density
            selectionRect.left = selectionRect.left.coerceIn(0f, (width - minSize).coerceAtLeast(0f))
            selectionRect.top = selectionRect.top.coerceIn(0f, (height - minSize).coerceAtLeast(0f))
            selectionRect.right = selectionRect.right.coerceIn(selectionRect.left + minSize, width.toFloat())
            selectionRect.bottom = selectionRect.bottom.coerceIn(selectionRect.top + minSize, height.toFloat())
        }

        private fun keepInsideBounds() {
            val rw = selectionRect.width()
            val rh = selectionRect.height()
            if (selectionRect.left < 0f) {
                selectionRect.left = 0f
                selectionRect.right = rw
            }
            if (selectionRect.top < 0f) {
                selectionRect.top = 0f
                selectionRect.bottom = rh
            }
            if (selectionRect.right > width) {
                selectionRect.right = width.toFloat()
                selectionRect.left = (width - rw).coerceAtLeast(0f)
            }
            if (selectionRect.bottom > height) {
                selectionRect.bottom = height.toFloat()
                selectionRect.top = (height - rh).coerceAtLeast(0f)
            }
        }
    }

    private enum class Handle {
        NONE, MOVE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, DRAW_NEW
    }
}
