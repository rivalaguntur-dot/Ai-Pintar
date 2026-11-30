package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.LiveSearchRepository
import com.example.data.SearchResponse
import com.example.data.TranslateResponse
import com.example.model.ScanMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.net.URLEncoder

@SuppressLint("ViewConstructor")
class GooglePanelOverlayView(
    context: Context,
    initialQuery: String,
    initialMode: ScanMode,
    private val translateTargetLang: String,
    croppedPreview: Bitmap?,
    private val onCopyText: (String) -> Unit,
    private val onRequestInputFocus: (Boolean) -> Unit,
    private val onMinimize: () -> Unit,
    private val onClose: () -> Unit
) : FrameLayout(context) {

    private data class PanelTab(
        val id: Int,
        var title: String,
        var query: String,
        var isTranslate: Boolean,
        var searchResponse: SearchResponse? = null,
        var translateResponse: TranslateResponse? = null,
        var isLoading: Boolean = false
    )

    private val density = resources.displayMetrics.density
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeJob: Job? = null

    private val progressBar: ProgressBar
    private val searchInput: EditText
    private val tabStripContainer: LinearLayout
    private val resultsContainer: LinearLayout
    private val resultsScroll: ScrollView

    private var nextTabId = 2
    private val tabs = mutableListOf<PanelTab>()
    private var activeTabIndex = 0

    private val tabGoogle: TextView
    private val tabTranslate: TextView

    init {
        setBackgroundColor(Color.argb(135, 0, 0, 0))

        val initialTranslate = initialMode == ScanMode.TRANSLATE
        tabs.add(
            PanelTab(
                id = 1,
                title = initialQuery.take(14).ifBlank { "Tab 1" },
                query = initialQuery,
                isTranslate = initialTranslate
            )
        )

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels
        val cardWidth = (screenW * 0.92f).toInt()
        val cardHeight = (screenH * 0.84f).toInt()

        val cardContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            clipToOutline = true
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(16).toFloat()
            }
            elevation = dp(12).toFloat()
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            setPadding(dp(12), dp(10), dp(12), dp(8))
        }

        // Google logo + open in browser strip
        val brandRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(6))
        }
        val googleLogo = TextView(context).apply {
            text = buildGoogleWordmark()
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
        }
        val openBrowserBtn = TextView(context).apply {
            text = "Buka Browser ↗"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1A73E8"))
            setPadding(dp(8), dp(4), dp(8), dp(4))
            setOnClickListener { openExternalBrowser() }
        }
        brandRow.addView(googleLogo)
        brandRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        brandRow.addView(openBrowserBtn)
        header.addView(brandRow)

        // Bypass Multi-Tab Strip
        val multiTabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        val tabScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
        }
        tabStripContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabScroll.addView(tabStripContainer)
        multiTabRow.addView(tabScroll, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val addTabBtn = TextView(context).apply {
            text = "+ Tab"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#6D28D9"))
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EDE9FE"))
                cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { addNewTab() }
        }
        multiTabRow.addView(addTabBtn, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(6) })
        header.addView(multiTabRow)

        if (initialMode == ScanMode.SCAN_GAMBAR && croppedPreview != null && !croppedPreview.isRecycled) {
            val previewRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(8))
            }
            val thumb = ImageView(context).apply {
                setImageBitmap(croppedPreview)
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#E2E8F0"))
                    cornerRadius = dp(8).toFloat()
                }
            }
            val caption = TextView(context).apply {
                text = if (initialQuery.isNotBlank()) {
                    "Hasil Scan Gambar"
                } else {
                    "Gambar tertangkap — ketik kata kunci jika belum ada teks"
                }
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
                setPadding(dp(10), 0, 0, 0)
            }
            previewRow.addView(thumb, LinearLayout.LayoutParams(dp(56), dp(42)))
            previewRow.addView(caption, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            header.addView(previewRow)
        }

        val queryRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        searchInput = EditText(context).apply {
            setText(initialQuery)
            hint = "Ketik atau edit hasil scan..."
            textSize = 13.5f
            setTextColor(Color.parseColor("#0F172A"))
            setHintTextColor(Color.parseColor("#94A3B8"))
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#CBD5E1"))
            }
            setOnTouchListener { v, event ->
                if (event.action == MotionEvent.ACTION_UP) {
                    onRequestInputFocus(true)
                    v.post {
                        v.requestFocus()
                        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
                    }
                }
                false
            }
            setOnEditorActionListener { v, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    hideKeyboardAndReleaseFocus(v)
                    executeCurrentTabQuery()
                    true
                } else {
                    false
                }
            }
        }

        val searchBtn = TextView(context).apply {
            text = "Cari"
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2563EB"))
                cornerRadius = dp(18).toFloat()
            }
            setOnClickListener {
                hideKeyboardAndReleaseFocus(searchInput)
                executeCurrentTabQuery()
            }
        }

        val copyBtn = TextView(context).apply {
            text = "Salin"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#334155"))
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E2E8F0"))
                cornerRadius = dp(18).toFloat()
            }
            setOnClickListener {
                val txt = searchInput.text?.toString().orEmpty()
                if (txt.isNotBlank()) onCopyText(txt)
            }
        }

        queryRow.addView(searchInput, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        queryRow.addView(searchBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(6)
        })
        queryRow.addView(copyBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(6)
        })
        header.addView(queryRow)

        val tabRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }

        tabGoogle = TextView(context).apply {
            text = "Google Search"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                currentTab().isTranslate = false
                updateModeTabStyles()
                executeCurrentTabQuery()
            }
        }
        tabTranslate = TextView(context).apply {
            text = "Translate"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                currentTab().isTranslate = true
                updateModeTabStyles()
                executeCurrentTabQuery()
            }
        }

        tabRow.addView(tabGoogle)
        tabRow.addView(tabTranslate, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(8)
        })
        header.addView(tabRow)

        cardContainer.addView(header)

        progressBar = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
        }
        cardContainer.addView(progressBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(3)))

        resultsContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(14))
        }
        resultsScroll = ScrollView(context).apply {
            setBackgroundColor(Color.WHITE)
            addView(resultsContainer, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        cardContainer.addView(resultsScroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val minimizeButton = TextView(context).apply {
            text = "PERKECIL"
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#6D28D9"))
            setOnClickListener {
                hideKeyboardAndReleaseFocus(searchInput)
                onMinimize()
            }
        }

        val closeButton = TextView(context).apply {
            text = "TUTUP"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E53935"))
            setOnClickListener {
                hideKeyboardAndReleaseFocus(searchInput)
                onClose()
            }
        }

        bottomRow.addView(minimizeButton, LinearLayout.LayoutParams(0, dp(50), 0.36f))
        bottomRow.addView(closeButton, LinearLayout.LayoutParams(0, dp(50), 0.64f))
        cardContainer.addView(bottomRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(50)))

        val cardLp = LayoutParams(cardWidth, cardHeight, Gravity.CENTER)
        addView(cardContainer, cardLp)

        renderTabStrip()
        updateModeTabStyles()
        executeCurrentTabQuery()
    }

    private fun buildGoogleWordmark(): CharSequence {
        val colors = intArrayOf(
            Color.parseColor("#4285F4"),
            Color.parseColor("#EA4335"),
            Color.parseColor("#FBBC05"),
            Color.parseColor("#4285F4"),
            Color.parseColor("#34A853"),
            Color.parseColor("#EA4335")
        )
        val ssb = SpannableStringBuilder("Google")
        for (i in 0 until ssb.length) {
            ssb.setSpan(ForegroundColorSpan(colors[i]), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return ssb
    }

    private fun currentTab(): PanelTab = tabs[activeTabIndex]

    private fun renderTabStrip() {
        tabStripContainer.removeAllViews()
        tabs.forEachIndexed { index, tab ->
            val selected = index == activeTabIndex
            val chip = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(5), dp(6), dp(5))
                background = GradientDrawable().apply {
                    setColor(if (selected) Color.parseColor("#6D28D9") else Color.parseColor("#E2E8F0"))
                    cornerRadius = dp(12).toFloat()
                }
                setOnClickListener { switchToTab(index) }
            }
            val label = TextView(context).apply {
                text = tab.title
                textSize = 11.5f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#334155"))
                maxLines = 1
            }
            val closeTabBtn = TextView(context).apply {
                text = " ✕"
                textSize = 11f
                setTextColor(if (selected) Color.parseColor("#E9D5FF") else Color.parseColor("#64748B"))
                setPadding(dp(4), 0, dp(2), 0)
                setOnClickListener { closeTabAt(index) }
            }
            chip.addView(label)
            chip.addView(closeTabBtn)
            tabStripContainer.addView(chip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) })
        }
    }

    private fun addNewTab() {
        val id = nextTabId++
        val newTab = PanelTab(
            id = id,
            title = "Tab $id",
            query = "",
            isTranslate = false
        )
        tabs.add(newTab)
        activeTabIndex = tabs.lastIndex
        searchInput.setText("")
        renderTabStrip()
        updateModeTabStyles()
        renderCurrentTabContent()
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        val tab = tabs[index]
        searchInput.setText(tab.query)
        renderTabStrip()
        updateModeTabStyles()
        renderCurrentTabContent()
    }

    private fun closeTabAt(index: Int) {
        if (tabs.size <= 1) {
            tabs[0] = PanelTab(id = 1, title = "Tab 1", query = "", isTranslate = false)
            searchInput.setText("")
            renderTabStrip()
            updateModeTabStyles()
            renderCurrentTabContent()
            return
        }
        tabs.removeAt(index)
        activeTabIndex = activeTabIndex.coerceAtMost(tabs.lastIndex)
        switchToTab(activeTabIndex)
    }

    private fun updateModeTabStyles() {
        val isTranslate = currentTab().isTranslate
        tabGoogle.setTextColor(if (!isTranslate) Color.WHITE else Color.parseColor("#475569"))
        tabGoogle.background = GradientDrawable().apply {
            setColor(if (!isTranslate) Color.parseColor("#1A73E8") else Color.parseColor("#E2E8F0"))
            cornerRadius = dp(14).toFloat()
        }
        tabTranslate.setTextColor(if (isTranslate) Color.WHITE else Color.parseColor("#475569"))
        tabTranslate.background = GradientDrawable().apply {
            setColor(if (isTranslate) Color.parseColor("#1A73E8") else Color.parseColor("#E2E8F0"))
            cornerRadius = dp(14).toFloat()
        }
    }

    private fun executeCurrentTabQuery() {
        val raw = searchInput.text?.toString()?.trim().orEmpty()
        val tab = currentTab()
        tab.query = raw
        if (raw.isNotBlank()) tab.title = raw.take(14)
        renderTabStrip()

        if (raw.isBlank()) {
            tab.isLoading = false
            renderCurrentTabContent()
            return
        }

        activeJob?.cancel()
        tab.isLoading = true
        renderCurrentTabContent()

        activeJob = scope.launch {
            if (tab.isTranslate) {
                val res = LiveSearchRepository.translate(raw, translateTargetLang)
                tab.translateResponse = res
            } else {
                val res = LiveSearchRepository.search(raw)
                tab.searchResponse = res
            }
            tab.isLoading = false
            renderCurrentTabContent()
        }
    }

    private fun renderCurrentTabContent() {
        val tab = currentTab()
        progressBar.visibility = if (tab.isLoading) View.VISIBLE else View.GONE
        resultsContainer.removeAllViews()
        resultsScroll.scrollTo(0, 0)

        if (tab.query.isBlank()) {
            resultsContainer.addView(TextView(context).apply {
                text = "Ketik kata kunci di kotak pencarian atas atau pindai area layar untuk melihat hasil Google."
                textSize = 14f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(dp(8), dp(24), dp(8), dp(12))
                gravity = Gravity.CENTER
            })
            return
        }

        if (tab.isLoading) {
            resultsContainer.addView(TextView(context).apply {
                text = if (tab.isTranslate) "Menerjemahkan..." else "Mencari di Google..."
                textSize = 14f
                setTextColor(Color.parseColor("#475569"))
                setPadding(dp(4), dp(16), dp(4), dp(12))
            })
            return
        }

        if (tab.isTranslate) {
            val tr = tab.translateResponse
            if (tr == null) return
            if (!tr.errorMessage.isNullOrBlank()) {
                resultsContainer.addView(TextView(context).apply {
                    text = tr.errorMessage
                    textSize = 13.5f
                    setTextColor(Color.parseColor("#DC2626"))
                })
                return
            }
            resultsContainer.addView(buildSummaryCard(
                headerLabel = "Terjemahan (${tr.detectedSourceLang.uppercase()} → ${tr.targetLang.uppercase()})",
                title = tr.translatedText,
                body = "Teks asli: ${tr.originalText}",
                copyPayload = tr.translatedText
            ))
            return
        }

        val sr = tab.searchResponse ?: return
        if (!sr.errorMessage.isNullOrBlank() && sr.results.isEmpty()) {
            resultsContainer.addView(TextView(context).apply {
                text = sr.errorMessage
                textSize = 13.5f
                setTextColor(Color.parseColor("#DC2626"))
                setPadding(0, dp(8), 0, dp(12))
            })
            return
        }

        if (!sr.summaryText.isNullOrBlank()) {
            resultsContainer.addView(buildSummaryCard(
                headerLabel = "Ringkasan • ${sr.sourceLabel}",
                title = sr.summaryTitle ?: sr.query,
                body = sr.summaryText,
                copyPayload = sr.summaryText
            ))
        }

        if (sr.results.isEmpty()) {
            resultsContainer.addView(TextView(context).apply {
                text = "Tidak ada hasil ditemukan untuk \"${sr.query}\"."
                textSize = 13.5f
                setTextColor(Color.parseColor("#64748B"))
                setPadding(0, dp(12), 0, dp(12))
            })
            return
        }

        sr.results.forEach { item ->
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FFFFFF"))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), Color.parseColor("#E2E8F0"))
                }
                setOnClickListener { openUrlInBrowser(item.url) }
            }

            card.addView(TextView(context).apply {
                text = item.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                textSize = 11.5f
                setTextColor(Color.parseColor("#188038"))
                maxLines = 1
            })
            card.addView(TextView(context).apply {
                text = item.title
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#1A0DAB"))
                setPadding(0, dp(2), 0, dp(4))
            })
            card.addView(TextView(context).apply {
                text = item.snippet
                textSize = 13f
                setTextColor(Color.parseColor("#334155"))
            })

            resultsContainer.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })
        }
    }

    private fun buildSummaryCard(
        headerLabel: String,
        title: String,
        body: String,
        copyPayload: String
    ): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EFF6FF"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#BFDBFE"))
            }
        }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(context).apply {
            text = headerLabel
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1D4ED8"))
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(TextView(context).apply {
            text = "Salin"
            textSize = 11.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1D4ED8"))
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(10).toFloat()
            }
            setOnClickListener { onCopyText(copyPayload) }
        })
        card.addView(topRow)

        card.addView(TextView(context).apply {
            text = title
            textSize = 15.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, dp(6), 0, dp(4))
        })
        card.addView(TextView(context).apply {
            text = body
            textSize = 13.5f
            setTextColor(Color.parseColor("#1E293B"))
        })

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(card)
            setPadding(0, 0, 0, dp(12))
        }
    }

    private fun openExternalBrowser() {
        val raw = currentTab().query.trim()
        val encoded = URLEncoder.encode(raw.ifBlank { "Google" }, "UTF-8")
        val url = if (currentTab().isTranslate) {
            "https://translate.google.com/?sl=auto&tl=$translateTargetLang&text=$encoded&op=translate"
        } else {
            if (raw.isBlank()) "https://www.google.com/" else "https://www.google.com/search?q=$encoded"
        }
        openUrlInBrowser(url)
    }

    private fun openUrlInBrowser(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    private fun hideKeyboardAndReleaseFocus(view: View) {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
        view.clearFocus()
        onRequestInputFocus(false)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onMinimize()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    fun destroyPanel() {
        activeJob?.cancel()
        scope.cancel()
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
