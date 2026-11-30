package com.example.ui.viewmodel

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OverlayRuntimeState
import com.example.data.PreferencesRepository
import com.example.model.BubbleSize
import com.example.model.OverlaySettings
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = PreferencesRepository(application.applicationContext)

    val settings: StateFlow<OverlaySettings> = repo.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OverlaySettings()
    )

    val history: StateFlow<List<ScanHistoryItem>> = repo.historyFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val isBubbleRunning: StateFlow<Boolean> = OverlayRuntimeState.isBubbleServiceRunning
    val hasMediaProjection: StateFlow<Boolean> = OverlayRuntimeState.hasMediaProjection

    private val _hasOverlayPermission = MutableStateFlow(Settings.canDrawOverlays(application))
    val hasOverlayPermission: StateFlow<Boolean> = _hasOverlayPermission.asStateFlow()

    fun refreshOverlayPermission() {
        _hasOverlayPermission.value = Settings.canDrawOverlays(getApplication())
    }

    fun selectMode(mode: ScanMode) {
        viewModelScope.launch {
            repo.setActiveMode(mode)
        }
    }

    fun setBubbleOpacity(opacity: Float) {
        viewModelScope.launch {
            repo.setBubbleOpacity(opacity)
        }
    }

    fun setBubbleSize(size: BubbleSize) {
        viewModelScope.launch {
            repo.setBubbleSize(size)
        }
    }

    fun setAutoCopy(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAutoCopy(enabled)
        }
    }

    fun setAutoOpenGooglePanel(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAutoOpenGooglePanel(enabled)
        }
    }

    fun setTranslateTargetLang(lang: String) {
        viewModelScope.launch {
            repo.setTranslateTargetLang(lang)
        }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch {
            repo.setSaveHistory(enabled)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repo.clearHistory()
        }
    }
}
