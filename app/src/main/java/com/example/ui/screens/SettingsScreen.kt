package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.BubbleSize
import com.example.model.OverlaySettings
import com.example.ui.theme.CyberCardBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: OverlaySettings,
    hasOverlayPermission: Boolean,
    hasMediaProjection: Boolean,
    onOpacityChange: (Float) -> Unit,
    onBubbleSizeChange: (BubbleSize) -> Unit,
    onAutoCopyChange: (Boolean) -> Unit,
    onAutoOpenGoogleChange: (Boolean) -> Unit,
    onTranslateLangChange: (String) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestMediaProjection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pengaturan Panel",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary
            )

            // Bubble Appearance Card
            SettingsSectionCard(title = "Tampilan Panel Bulat") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transparansi",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "${(settings.bubbleOpacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonCyan
                    )
                }
                Slider(
                    value = settings.bubbleOpacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.20f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = NeonCyan,
                        activeTrackColor = ElectricViolet,
                        inactiveTrackColor = CyberCardBorder
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Ukuran Panel Bulat",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BubbleSize.entries.forEach { size ->
                        val selected = settings.bubbleSize == size
                        FilterChip(
                            selected = selected,
                            onClick = { onBubbleSizeChange(size) },
                            label = { Text("${size.label} (${size.sizeDp}dp)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepViolet,
                                selectedLabelColor = Color.White,
                                containerColor = CyberSurface,
                                labelColor = TextSecondary
                            ),
                            modifier = Modifier.testTag("bubble_size_${size.name}")
                        )
                    }
                }
            }

            // Behavior Card
            SettingsSectionCard(title = "Perilaku Scan & Google Panel") {
                ToggleRow(
                    title = "Langsung Buka Panel Google",
                    subtitle = "Tampilkan hasil pencarian Google mengambang setelah scan",
                    checked = settings.autoOpenGooglePanel,
                    onCheckedChange = onAutoOpenGoogleChange,
                    tag = "switch_auto_google"
                )
                ToggleRow(
                    title = "Simpan Riwayat Scan",
                    subtitle = "Catat teks yang berhasil dipindai di tab Info",
                    checked = settings.saveHistory,
                    onCheckedChange = onSaveHistoryChange,
                    tag = "switch_save_history"
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Papan Klip Sistem",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Salin otomatis dimatikan; bersihkan sisa salinan lama jika perlu",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                cm.clearPrimaryClip()
                            } else {
                                cm.setPrimaryClip(ClipData.newPlainText("", ""))
                            }
                            Toast.makeText(context, "Papan klip dibersihkan", Toast.LENGTH_SHORT).show()
                        },
                        border = BorderStroke(1.dp, ElectricViolet),
                        modifier = Modifier.testTag("clear_clipboard_button")
                    ) {
                        Text("Bersihkan", color = NeonCyan)
                    }
                }
            }

            // Translate Target Language Card
            SettingsSectionCard(title = "Bahasa Terjemahan (Mode 03)") {
                val languages = listOf(
                    "id" to "Indonesia",
                    "en" to "English",
                    "ja" to "Jepang",
                    "ar" to "Arab"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    languages.forEach { (code, label) ->
                        FilterChip(
                            selected = settings.translateTargetLang == code,
                            onClick = { onTranslateLangChange(code) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DeepViolet,
                                selectedLabelColor = Color.White,
                                containerColor = CyberSurface,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }
            }

            // System Permissions Card
            SettingsSectionCard(title = "Izin Sistem Android") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Izin Overlay (Panel Bulat)", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (hasOverlayPermission) "Diizinkan" else "Belum diizinkan",
                            color = if (hasOverlayPermission) EmeraldSuccess else TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Button(
                        onClick = onRequestOverlayPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Text("Atur")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Izin Tangkap Layar", color = TextPrimary, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (hasMediaProjection) "Sesi Aktif" else "Siap Diaktifkan",
                            color = if (hasMediaProjection) EmeraldSuccess else TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Button(
                        onClick = onRequestMediaProjection,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                    ) {
                        Text(if (hasMediaProjection) "Muat Ulang" else "Izinkan")
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CyberSurface.copy(alpha = 0.85f)),
        border = BorderStroke(1.dp, CyberCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NeonCyan
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = ElectricViolet
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
