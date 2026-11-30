package com.example.data

import android.text.Html
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder

data class SearchResultItem(
    val title: String,
    val url: String,
    val snippet: String
)

data class SearchResponse(
    val query: String,
    val summaryTitle: String?,
    val summaryText: String?,
    val results: List<SearchResultItem>,
    val sourceLabel: String,
    val errorMessage: String? = null
)

data class TranslateResponse(
    val originalText: String,
    val translatedText: String,
    val detectedSourceLang: String,
    val targetLang: String,
    val errorMessage: String? = null
)

object LiveSearchRepository {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    suspend fun search(query: String): SearchResponse = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            return@withContext SearchResponse(
                query = "",
                summaryTitle = null,
                summaryText = null,
                results = emptyList(),
                sourceLabel = "Google"
            )
        }

        val googleResults = runCatching { fetchGoogleBasic(cleanQuery) }.getOrDefault(emptyList())
        val wikiSummary = runCatching { fetchWikipediaSummary(cleanQuery) }.getOrNull()

        if (googleResults.isNotEmpty()) {
            val topSummary = wikiSummary ?: googleResults.firstOrNull()?.let {
                it.title to it.snippet
            }
            return@withContext SearchResponse(
                query = cleanQuery,
                summaryTitle = topSummary?.first,
                summaryText = topSummary?.second,
                results = googleResults,
                sourceLabel = "Google Search"
            )
        }

        // Fallback to DuckDuckGo HTML + Wikipedia API when Google serves consent/captcha to cloud IP
        val ddgResults = runCatching { fetchDuckDuckGoHtml(cleanQuery) }.getOrDefault(emptyList())
        if (ddgResults.isNotEmpty() || wikiSummary != null) {
            val topSummary = wikiSummary ?: ddgResults.firstOrNull()?.let {
                it.title to it.snippet
            }
            return@withContext SearchResponse(
                query = cleanQuery,
                summaryTitle = topSummary?.first,
                summaryText = topSummary?.second,
                results = ddgResults,
                sourceLabel = "Google / Web Search"
            )
        }

        SearchResponse(
            query = cleanQuery,
            summaryTitle = null,
            summaryText = null,
            results = emptyList(),
            sourceLabel = "Google Search",
            errorMessage = "Tidak dapat memuat hasil saat ini. Periksa koneksi internet atau buka di browser."
        )
    }

    suspend fun translate(text: String, targetLang: String): TranslateResponse = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isBlank()) {
            return@withContext TranslateResponse(
                originalText = "",
                translatedText = "",
                detectedSourceLang = "auto",
                targetLang = targetLang
            )
        }

        return@withContext try {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=$targetLang&dt=t&q=$encoded"
            val body = httpGet(endpoint)
            val root = JSONArray(body)
            val sentences = root.optJSONArray(0)
            val translated = buildString {
                if (sentences != null) {
                    for (i in 0 until sentences.length()) {
                        val part = sentences.optJSONArray(i)?.optString(0).orEmpty()
                        append(part)
                    }
                }
            }.trim()
            val detected = root.optString(2, "auto")
            TranslateResponse(
                originalText = clean,
                translatedText = translated.ifBlank { clean },
                detectedSourceLang = detected,
                targetLang = targetLang
            )
        } catch (e: Exception) {
            TranslateResponse(
                originalText = clean,
                translatedText = "",
                detectedSourceLang = "auto",
                targetLang = targetLang,
                errorMessage = "Gagal menerjemahkan: ${e.localizedMessage ?: "cek koneksi internet"}"
            )
        }
    }

    private fun fetchGoogleBasic(query: String): List<SearchResultItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = httpGet("https://www.google.com/search?q=$encoded&hl=id&gbv=1")
        if (html.contains("detected unusual traffic", ignoreCase = true) ||
            html.contains("/sorry/index", ignoreCase = true)
        ) {
            return emptyList()
        }

        val items = mutableListOf<SearchResultItem>()
        val seenUrls = HashSet<String>()
        val anchorRegex = Regex(
            """<a[^>]+href="/url\?q=(https?://[^"&]+)[^"]*"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val matches = anchorRegex.findAll(html).toList()
        for ((idx, match) in matches.withIndex()) {
            val rawUrl = runCatching { URLDecoder.decode(match.groupValues[1], "UTF-8") }.getOrDefault(match.groupValues[1])
            if (rawUrl.contains("google.com/") || rawUrl.contains("accounts.google.") || rawUrl.contains("support.google.")) {
                continue
            }
            if (!seenUrls.add(rawUrl)) continue

            val rawTitle = stripHtml(match.groupValues[2])
            if (rawTitle.length < 4) continue

            val nextStart = matches.getOrNull(idx + 1)?.range?.first ?: minOf(html.length, match.range.last + 1400)
            val chunk = html.substring(match.range.last + 1, minOf(nextStart, match.range.last + 1400))
            val snippet = stripHtml(chunk)
                .replace(rawTitle, "")
                .trim()
                .take(260)

            items.add(
                SearchResultItem(
                    title = rawTitle,
                    url = rawUrl,
                    snippet = snippet.ifBlank { rawUrl }
                )
            )
            if (items.size >= 8) break
        }
        return items
    }

    private fun fetchDuckDuckGoHtml(query: String): List<SearchResultItem> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val html = httpGet("https://html.duckduckgo.com/html/?q=$encoded")
        val items = mutableListOf<SearchResultItem>()
        val titleRegex = Regex(
            """<a[^>]*class="[^"]*result__a[^"]*"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val snippetRegex = Regex(
            """<a[^>]*class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</a>|<div[^>]*class="[^"]*result__snippet[^"]*"[^>]*>(.*?)</div>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        val titleMatches = titleRegex.findAll(html).toList()
        val snippetMatches = snippetRegex.findAll(html).toList()

        for ((index, tMatch) in titleMatches.withIndex()) {
            var href = htmlDecode(tMatch.groupValues[1])
            if (href.contains("uddg=")) {
                val extracted = href.substringAfter("uddg=").substringBefore("&")
                href = runCatching { URLDecoder.decode(extracted, "UTF-8") }.getOrDefault(href)
            }
            if (href.startsWith("//")) href = "https:$href"
            val title = stripHtml(tMatch.groupValues[2])
            if (title.isBlank() || !href.startsWith("http")) continue

            val rawSnippet = snippetMatches.getOrNull(index)?.let {
                it.groupValues[1].ifBlank { it.groupValues[2] }
            }.orEmpty()
            val snippet = stripHtml(rawSnippet).take(260)

            items.add(
                SearchResultItem(
                    title = title,
                    url = href,
                    snippet = snippet.ifBlank { href }
                )
            )
            if (items.size >= 8) break
        }
        return items
    }

    private fun fetchWikipediaSummary(query: String): Pair<String, String>? {
        val langs = listOf("id", "en")
        val encoded = URLEncoder.encode(query.take(120), "UTF-8")
        for (lang in langs) {
            val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&format=json&utf8=1&srlimit=1"
            val body = runCatching { httpGet(url) }.getOrNull() ?: continue
            val searchArr = JSONObject(body).optJSONObject("query")?.optJSONArray("search") ?: continue
            if (searchArr.length() > 0) {
                val first = searchArr.getJSONObject(0)
                val title = first.optString("title", "").trim()
                val snippet = stripHtml(first.optString("snippet", "")).trim()
                if (title.isNotBlank() && snippet.isNotBlank()) {
                    return title to "$snippet..."
                }
            }
        }
        return null
    }

    private fun httpGet(urlString: String): String {
        val url = URL(urlString)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7000
            readTimeout = 7000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun stripHtml(raw: String): String {
        val decoded = Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        return decoded.replace(Regex("\\s+"), " ").trim()
    }

    private fun htmlDecode(raw: String): String {
        return Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
    }
}
