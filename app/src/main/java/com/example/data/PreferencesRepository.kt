package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BubbleSize
import com.example.model.OverlaySettings
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "floatscan_prefs")

object OverlayRuntimeState {
    private val _isBubbleServiceRunning = MutableStateFlow(false)
    val isBubbleServiceRunning: StateFlow<Boolean> = _isBubbleServiceRunning.asStateFlow()

    private val _hasMediaProjection = MutableStateFlow(false)
    val hasMediaProjection: StateFlow<Boolean> = _hasMediaProjection.asStateFlow()

    private val _lastStatusMessage = MutableStateFlow<String?>(null)
    val lastStatusMessage: StateFlow<String?> = _lastStatusMessage.asStateFlow()

    fun setBubbleServiceRunning(running: Boolean) {
        _isBubbleServiceRunning.value = running
    }

    fun setMediaProjectionActive(active: Boolean) {
        _hasMediaProjection.value = active
    }

    fun setStatusMessage(msg: String?) {
        _lastStatusMessage.value = msg
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val AUTO_COPY = booleanPreferencesKey("auto_copy")
        val AUTO_OPEN_GOOGLE = booleanPreferencesKey("auto_open_google")
        val TRANSLATE_LANG = stringPreferencesKey("translate_lang")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val SCAN_HISTORY_JSON = stringPreferencesKey("scan_history_json")
    }

    val settingsFlow: Flow<OverlaySettings> = context.dataStore.data.map { prefs ->
        OverlaySettings(
            activeMode = ScanMode.fromCode(prefs[Keys.ACTIVE_MODE]),
            bubbleOpacity = (prefs[Keys.BUBBLE_OPACITY] ?: 0.69f).coerceIn(0.20f, 1.0f),
            bubbleSize = BubbleSize.fromName(prefs[Keys.BUBBLE_SIZE]),
            autoCopy = prefs[Keys.AUTO_COPY] ?: false,
            autoOpenGooglePanel = prefs[Keys.AUTO_OPEN_GOOGLE] ?: true,
            translateTargetLang = prefs[Keys.TRANSLATE_LANG] ?: "id",
            saveHistory = prefs[Keys.SAVE_HISTORY] ?: true
        )
    }

    val historyFlow: Flow<List<ScanHistoryItem>> = context.dataStore.data.map { prefs ->
        parseHistory(prefs[Keys.SCAN_HISTORY_JSON])
    }

    suspend fun setActiveMode(mode: ScanMode) {
        context.dataStore.edit { it[Keys.ACTIVE_MODE] = mode.code }
    }

    suspend fun setBubbleOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.BUBBLE_OPACITY] = opacity.coerceIn(0.20f, 1.0f) }
    }

    suspend fun setBubbleSize(size: BubbleSize) {
        context.dataStore.edit { it[Keys.BUBBLE_SIZE] = size.name }
    }

    suspend fun setAutoCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_COPY] = enabled }
    }

    suspend fun setAutoOpenGooglePanel(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_OPEN_GOOGLE] = enabled }
    }

    suspend fun setTranslateTargetLang(lang: String) {
        context.dataStore.edit { it[Keys.TRANSLATE_LANG] = lang }
    }

    suspend fun setSaveHistory(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun addHistoryItem(text: String, modeCode: String) {
        if (text.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseHistory(prefs[Keys.SCAN_HISTORY_JSON]).toMutableList()
            val now = System.currentTimeMillis()
            current.removeAll { it.text.equals(text.trim(), ignoreCase = true) }
            current.add(0, ScanHistoryItem(id = now, text = text.trim(), modeCode = modeCode, timestampMillis = now))
            val trimmed = current.take(25)
            prefs[Keys.SCAN_HISTORY_JSON] = serializeHistory(trimmed)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it[Keys.SCAN_HISTORY_JSON] = "[]" }
    }

    private fun parseHistory(json: String?): List<ScanHistoryItem> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ScanHistoryItem(
                            id = obj.optLong("id", i.toLong()),
                            text = obj.optString("text", ""),
                            modeCode = obj.optString("modeCode", "02"),
                            timestampMillis = obj.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeHistory(items: List<ScanHistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("text", item.text)
            obj.put("modeCode", item.modeCode)
            obj.put("timestampMillis", item.timestampMillis)
            array.put(obj)
        }
        return array.toString()
    }
}
