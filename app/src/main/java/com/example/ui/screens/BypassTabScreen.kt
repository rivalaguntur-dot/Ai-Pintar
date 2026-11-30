package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LiveSearchRepository
import com.example.data.SearchResponse
import com.example.ui.theme.CyberCardBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import java.net.URLEncoder

data class BypassBrowserTab(
    val id: Int,
    var title: String,
    var query: String,
    var isLoading: Boolean = false,
    var response: SearchResponse? = null
)

@Composable
fun BypassTabScreen(
    translateTargetLang: String,
    onFloatCurrentQuery: (query: String, isTranslate: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var nextTabId by remember { mutableIntStateOf(2) }
    val tabs = remember {
        mutableStateListOf(
            BypassBrowserTab(
                id = 1,
                title = "Google 1",
                query = ""
            )
        )
    }
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var searchText by remember { mutableStateOf("") }

    fun runSearchOnTab(queryRaw: String) {
        val clean = queryRaw.trim()
        val index = activeTabIndex
        val tab = tabs.getOrNull(index) ?: return
        if (clean.isBlank()) {
            tabs[index] = tab.copy(title = "Google ${tab.id}", query = "", isLoading = false, response = null)
            return
        }
        tabs[index] = tab.copy(
            title = clean.take(16),
            query = clean,
            isLoading = true
        )
        scope.launch {
            val result = LiveSearchRepository.search(clean)
            val current = tabs.getOrNull(index)
            if (current != null && current.id == tab.id) {
                tabs[index] = current.copy(
                    isLoading = false,
                    response = result
                )
            }
        }
    }

    fun switchToTab(index: Int) {
        if (index in tabs.indices) {
            activeTabIndex = index
            searchText = tabs[index].query
        }
    }

    fun addNewTab() {
        val id = nextTabId++
        tabs.add(
            BypassBrowserTab(
                id = id,
                title = "Tab $id",
                query = ""
            )
        )
        activeTabIndex = tabs.lastIndex
        searchText = ""
    }

    fun closeTab(index: Int) {
        if (tabs.size <= 1) {
            tabs[0] = BypassBrowserTab(id = 1, title = "Google 1", query = "")
            searchText = ""
            return
        }
        tabs.removeAt(index)
        val newIndex = activeTabIndex.coerceAtMost(tabs.lastIndex)
        switchToTab(newIndex)
    }

    val currentTab = tabs.getOrNull(activeTabIndex)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        // Always-on Bypass Tab header + Float action
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EmeraldSuccess.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.65f)),
                modifier = Modifier.testTag("bypass_tab_always_active_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = EmeraldSuccess,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Bypass Tab Aktif Otomatis",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                        color = EmeraldSuccess
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DeepViolet.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, ElectricViolet),
                modifier = Modifier
                    .testTag("float_bypass_tab_button")
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        val query = searchText.ifBlank { currentTab?.query.orEmpty() }
                        onFloatCurrentQuery(query, false)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = "Buka mengambang",
                        tint = NeonCyan,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Apungkan Tab",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.5.sp),
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Multi-Tab strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == activeTabIndex
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) ElectricViolet.copy(alpha = 0.28f) else CyberSurface.copy(alpha = 0.85f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) ElectricViolet else CyberCardBorder
                    ),
                    modifier = Modifier
                        .testTag("bypass_browser_tab_${tab.id}")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { switchToTab(index) }
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (selected) Color.White else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(74.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup tab",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .clickable { closeTab(index) }
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = CyberSurfaceElevated,
                border = BorderStroke(1.dp, CyberCardBorder),
                modifier = Modifier
                    .size(32.dp)
                    .testTag("add_bypass_tab_button")
                    .clip(CircleShape)
                    .clickable { addNewTab() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah tab baru",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Search & Clipboard Paste Toolbar
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = CyberSurface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, CyberCardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(NeonCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearchOnTab(searchText) }),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            if (searchText.isEmpty()) {
                                Text(
                                    text = "Cari di Google atau tempel soal...",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bypass_tab_search_input")
                )

                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                        if (clip.isNotBlank()) {
                            searchText = clip
                            runSearchOnTab(clip)
                        } else {
                            Toast.makeText(context, "Clipboard kosong", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("bypass_paste_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = "Tempel dan cari",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = { runSearchOnTab(searchText) },
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("bypass_go_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari",
                        tint = ElectricViolet,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Native Google-styled Live Search Results Surface (Zero WebView renderer crashes)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CyberCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Google Wordmark Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("G") }
                            withStyle(SpanStyle(color = Color(0xFFEA4335))) { append("o") }
                            withStyle(SpanStyle(color = Color(0xFFFBBC05))) { append("o") }
                            withStyle(SpanStyle(color = Color(0xFF4285F4))) { append("g") }
                            withStyle(SpanStyle(color = Color(0xFF34A853))) { append("l") }
                            withStyle(SpanStyle(color = Color(0xFFEA4335))) { append("e") }
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val enc = URLEncoder.encode(searchText.ifBlank { "Google" }, "UTF-8")
                                val url = if (searchText.isBlank()) "https://www.google.com/" else "https://www.google.com/search?q=$enc"
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "Buka Browser",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1A73E8)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "Buka di browser",
                            tint = Color(0xFF1A73E8),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                if (currentTab?.isLoading == true) {
                    LinearProgressIndicator(
                        color = ElectricViolet,
                        trackColor = Color(0xFFE2E8F0),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }

                val response = currentTab?.response
                if (currentTab == null || (currentTab.query.isBlank() && !currentTab.isLoading)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Bypass Tab Siap Digunakan",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ketik pertanyaan atau ketuk ikon papan klip untuk langsung mencari di Google.",
                                fontSize = 13.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                } else if (response != null) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!response.summaryText.isNullOrBlank()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Ringkasan • ${response.sourceLabel}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1D4ED8)
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = "Salin ringkasan",
                                                tint = Color(0xFF1D4ED8),
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clickable {
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cm.setPrimaryClip(ClipData.newPlainText("FloatScan", response.summaryText))
                                                        Toast.makeText(context, "Teks dicopy!", Toast.LENGTH_SHORT).show()
                                                    }
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = response.summaryTitle ?: response.query,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = response.summaryText,
                                            fontSize = 13.5.sp,
                                            color = Color(0xFF1E293B)
                                        )
                                    }
                                }
                            }
                        }

                        if (!response.errorMessage.isNullOrBlank() && response.results.isEmpty()) {
                            item {
                                Text(
                                    text = response.errorMessage,
                                    fontSize = 13.5.sp,
                                    color = Color(0xFFDC2626)
                                )
                            }
                        }

                        items(response.results) { item ->
                            Card(
                                onClick = {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = item.url.removePrefix("https://").removePrefix("http://").substringBefore("/"),
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF188038),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1A0DAB)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = item.snippet,
                                        fontSize = 13.sp,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
