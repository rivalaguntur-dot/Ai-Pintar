package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.OverlaySettings
import com.example.model.ScanMode
import com.example.ui.theme.AlertRed
import com.example.ui.theme.CyberCardBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SoftViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    settings: OverlaySettings,
    hasOverlayPermission: Boolean,
    hasMediaProjection: Boolean,
    isBubbleRunning: Boolean,
    onSelectMode: (ScanMode) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleBubble: () -> Unit,
    onRequestMediaProjection: () -> Unit,
    onOpenBypassTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val opacityPercent = (settings.bubbleOpacity * 100).roundToInt()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "FloatScan",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isBubbleRunning) EmeraldSuccess else AlertRed)
                            )
                            Text(
                                text = if (isBubbleRunning) "Panel Bulat Aktif" else "Panel Bulat Siap",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isBubbleRunning) NeonCyan else TextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isBubbleRunning) DeepViolet.copy(alpha = 0.85f) else CyberSurfaceElevated.copy(alpha = 0.9f),
                        border = BorderStroke(
                            1.dp,
                            if (isBubbleRunning) ElectricViolet else CyberCardBorder
                        ),
                        modifier = Modifier
                            .testTag("toggle_bubble_button")
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { onToggleBubble() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (isBubbleRunning) "Matikan panel bulat" else "Aktifkan panel bulat",
                                tint = if (isBubbleRunning) NeonCyan else TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isBubbleRunning) "Aktif" else "Mulai",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Always-on Bypass Tab card (no on/off switch required)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EmeraldSuccess.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_bypass_tab_card")
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenBypassTab() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bypass Tab • Aktif Otomatis",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = EmeraldSuccess
                            )
                            Text(
                                text = "Multi-tab Google langsung tanpa perlu on/off",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = "Buka →",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Permission readiness banner if Overlay or Screen Capture not yet authorized
                if (!hasOverlayPermission || !hasMediaProjection) {
                    PermissionBannerCard(
                        hasOverlayPermission = hasOverlayPermission,
                        hasMediaProjection = hasMediaProjection,
                        onActivateOverlay = onToggleBubble,
                        onActivateScreenCapture = onRequestMediaProjection
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // 2x3 Mode Grid matching the video
                val modes = ScanMode.entries
                for (rowIndex in 0 until 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val first = modes[rowIndex * 2]
                        val second = modes[rowIndex * 2 + 1]
                        ModeGridCard(
                            mode = first,
                            selected = settings.activeMode == first,
                            onClick = { onSelectMode(first) },
                            modifier = Modifier.weight(1f)
                        )
                        ModeGridCard(
                            mode = second,
                            selected = settings.activeMode == second,
                            onClick = { onSelectMode(second) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowIndex < 2) {
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Center Opacity Percentage (69% default, matching video)
                Text(
                    text = "$opacityPercent%",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
                    color = TextPrimary,
                    modifier = Modifier.testTag("opacity_percent_text")
                )
                Text(
                    text = "Transparansi Panel Bulat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                Slider(
                    value = settings.bubbleOpacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.20f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = ElectricViolet,
                        inactiveTrackColor = CyberCardBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .testTag("opacity_slider")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom active mode banner ("Mode aktif: copytext")
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .testTag("active_mode_banner")
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = DeepViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Mode aktif: ${settings.activeMode.statusKey}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF0F172A)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Quick action CTA if bubble is not yet started
                if (!isBubbleRunning) {
                    Button(
                        onClick = onToggleBubble,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricViolet,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("launch_floating_panel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Keluarkan Panel Bulat",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        // Interactive in-app preview bubble when system overlay is not active yet
        if (!isBubbleRunning) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
                    .size(settings.bubbleSize.sizeDp.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(
                        color = CyberSurface.copy(alpha = settings.bubbleOpacity),
                        shape = CircleShape
                    )
                    .border(
                        width = 3.dp,
                        brush = Brush.linearGradient(listOf(NeonCyan, ElectricViolet, NeonCyan)),
                        shape = CircleShape
                    )
                    .clickable { onToggleBubble() }
                    .testTag("preview_floating_bubble"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(NeonCyan)
                )
            }
        }
    }
}

@Composable
private fun ModeGridCard(
    mode: ScanMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) ElectricViolet else CyberCardBorder.copy(alpha = 0.75f),
        animationSpec = tween(220),
        label = "mode_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (selected) DeepViolet.copy(alpha = 0.28f) else CyberSurface.copy(alpha = 0.76f),
        animationSpec = tween(220),
        label = "mode_bg"
    )

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .height(106.dp)
            .testTag("mode_card_${mode.code}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = mode.code,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                ),
                color = if (selected) Color.White else SoftViolet
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = mode.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (selected) Color.White else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PermissionBannerCard(
    hasOverlayPermission: Boolean,
    hasMediaProjection: Boolean,
    onActivateOverlay: () -> Unit,
    onActivateScreenCapture: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurfaceElevated.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenshotMonitor,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Izin Diperlukan Untuk Scan Layar",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionChipButton(
                    label = if (hasOverlayPermission) "Overlay Aktif" else "1. Izinkan Overlay",
                    granted = hasOverlayPermission,
                    onClick = onActivateOverlay,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("grant_overlay_button")
                )
                PermissionChipButton(
                    label = if (hasMediaProjection) "Layar Siap" else "2. Izin Layar",
                    granted = hasMediaProjection,
                    onClick = onActivateScreenCapture,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("grant_capture_button")
                )
            }
        }
    }
}

@Composable
private fun PermissionChipButton(
    label: String,
    granted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (granted) EmeraldSuccess.copy(alpha = 0.16f) else ElectricViolet.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, if (granted) EmeraldSuccess else ElectricViolet),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !granted) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldSuccess,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = if (granted) EmeraldSuccess else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
