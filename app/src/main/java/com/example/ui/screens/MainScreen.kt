package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.model.BubbleSize
import com.example.model.OverlaySettings
import com.example.model.ScanHistoryItem
import com.example.model.ScanMode
import com.example.ui.theme.CyberBlack
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MainScreen(
    settings: OverlaySettings,
    history: List<ScanHistoryItem>,
    hasOverlayPermission: Boolean,
    hasMediaProjection: Boolean,
    isBubbleRunning: Boolean,
    onSelectMode: (ScanMode) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onBubbleSizeChange: (BubbleSize) -> Unit,
    onAutoCopyChange: (Boolean) -> Unit,
    onAutoOpenGoogleChange: (Boolean) -> Unit,
    onTranslateLangChange: (String) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit,
    onToggleBubble: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestMediaProjection: () -> Unit,
    onCopyHistory: (String) -> Unit,
    onOpenHistoryInGooglePanel: (ScanHistoryItem) -> Unit,
    onFloatQueryFromBypassTab: (query: String, isTranslate: Boolean) -> Unit,
    onClearHistory: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Box(modifier = Modifier.fillMaxSize().background(CyberBlack)) {
        Image(
            painter = painterResource(id = R.drawable.img_cyber_bg_1796048341423),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            CyberBlack.copy(alpha = 0.70f),
                            CyberBlack.copy(alpha = 0.52f),
                            CyberBlack.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                NavigationBar(
                    containerColor = CyberSurface.copy(alpha = 0.94f),
                    contentColor = TextPrimary
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Rounded.Home else Icons.Outlined.Home,
                                contentDescription = "Home"
                            )
                        },
                        label = { Text("Home") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = TextPrimary,
                            indicatorColor = DeepViolet.copy(alpha = 0.7f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_home")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 1) Icons.Rounded.Layers else Icons.Outlined.Layers,
                                contentDescription = "Bypass"
                            )
                        },
                        label = { Text("Bypass") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = TextPrimary,
                            indicatorColor = DeepViolet.copy(alpha = 0.7f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_bypass")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 2) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                contentDescription = "Settings"
                            )
                        },
                        label = { Text("Settings") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = TextPrimary,
                            indicatorColor = DeepViolet.copy(alpha = 0.7f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_settings")
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 3) Icons.Rounded.Info else Icons.Outlined.Info,
                                contentDescription = "Info"
                            )
                        },
                        label = { Text("Info") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonCyan,
                            selectedTextColor = TextPrimary,
                            indicatorColor = DeepViolet.copy(alpha = 0.7f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary
                        ),
                        modifier = Modifier.testTag("nav_info")
                    )
                }
            }
        ) { innerPadding ->
            when (selectedTab) {
                0 -> HomeScreen(
                    settings = settings,
                    hasOverlayPermission = hasOverlayPermission,
                    hasMediaProjection = hasMediaProjection,
                    isBubbleRunning = isBubbleRunning,
                    onSelectMode = onSelectMode,
                    onOpacityChange = onOpacityChange,
                    onToggleBubble = onToggleBubble,
                    onRequestMediaProjection = onRequestMediaProjection,
                    onOpenBypassTab = { selectedTab = 1 },
                    modifier = Modifier.padding(innerPadding)
                )
                1 -> BypassTabScreen(
                    translateTargetLang = settings.translateTargetLang,
                    onFloatCurrentQuery = onFloatQueryFromBypassTab,
                    modifier = Modifier.padding(innerPadding)
                )
                2 -> SettingsScreen(
                    settings = settings,
                    hasOverlayPermission = hasOverlayPermission,
                    hasMediaProjection = hasMediaProjection,
                    onOpacityChange = onOpacityChange,
                    onBubbleSizeChange = onBubbleSizeChange,
                    onAutoCopyChange = onAutoCopyChange,
                    onAutoOpenGoogleChange = onAutoOpenGoogleChange,
                    onTranslateLangChange = onTranslateLangChange,
                    onSaveHistoryChange = onSaveHistoryChange,
                    onRequestOverlayPermission = onRequestOverlayPermission,
                    onRequestMediaProjection = onRequestMediaProjection,
                    modifier = Modifier.padding(innerPadding)
                )
                3 -> InfoScreen(
                    history = history,
                    onCopyHistory = onCopyHistory,
                    onOpenInGooglePanel = onOpenHistoryInGooglePanel,
                    onClearHistory = onClearHistory,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}
