package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.ExcludedFolderEntity
import com.example.data.prefs.SonoraSettings
import com.example.playback.EqualizerState
import com.example.playback.SonoraEqPresets
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.LocalSonoraAccent
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsAudioStudioSheet(
    settings: SonoraSettings,
    eqState: EqualizerState,
    sleepTimerRemainingMs: Long,
    excludedFolders: List<ExcludedFolderEntity>,
    totalTrackCount: Int,
    totalSizeBytes: Long,
    onApplyEqualizer: (Boolean, String, List<Int>, Int, Int) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onAccentChange: (AccentPreset) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onRestoreFolder: (String) -> Unit,
    onScanDevice: () -> Unit,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = LocalSonoraAccent.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column {
                Text("Audio Studio & Settings", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Equalizer, crossfade, sleep timer, theme & folder controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Equalizer Section
            StudioSectionCard(title = "Equalizer & DSP", icon = Icons.Filled.Equalizer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (eqState.enabled) "Active • ${eqState.presetName}" else "Equalizer Off",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = { enabled ->
                            onApplyEqualizer(
                                enabled,
                                eqState.presetName,
                                eqState.bandLevelsMb,
                                eqState.bassBoostStrength,
                                eqState.virtualizerStrength,
                            )
                        },
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    SonoraEqPresets.ALL.forEach { preset ->
                        FilterChip(
                            selected = eqState.presetName == preset.name,
                            onClick = {
                                onApplyEqualizer(
                                    true,
                                    preset.name,
                                    preset.bandsMb,
                                    preset.bassBoost,
                                    preset.virtualizer,
                                )
                            },
                            label = { Text(preset.name, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.accent,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 5-band sliders
                val minF = eqState.minLevelMb.toFloat()
                val maxF = eqState.maxLevelMb.toFloat().coerceAtLeast(minF + 1f)
                eqState.bandLabels.forEachIndexed { idx, label ->
                    val currentMb = eqState.bandLevelsMb.getOrElse(idx) { 0 }
                    val dbText = String.format("%+.1f dB", currentMb / 100f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(56.dp),
                        )
                        Slider(
                            value = currentMb.toFloat().coerceIn(minF, maxF),
                            onValueChange = { newVal ->
                                val updated = eqState.bandLevelsMb.toMutableList()
                                while (updated.size < 5) updated.add(0)
                                updated[idx] = newVal.toInt()
                                onApplyEqualizer(
                                    true,
                                    "Custom",
                                    updated,
                                    eqState.bassBoostStrength,
                                    eqState.virtualizerStrength,
                                )
                            },
                            valueRange = minF..maxF,
                            enabled = eqState.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = accent.accent,
                                activeTrackColor = accent.accent,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            dbText,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(56.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Bass",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = eqState.bassBoostStrength.toFloat(),
                        onValueChange = {
                            onApplyEqualizer(
                                true,
                                eqState.presetName,
                                eqState.bandLevelsMb,
                                it.toInt(),
                                eqState.virtualizerStrength,
                            )
                        },
                        valueRange = 0f..1000f,
                        enabled = eqState.enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${eqState.bassBoostStrength / 10}%",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(42.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Treble",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(56.dp),
                    )
                    Slider(
                        value = eqState.virtualizerStrength.toFloat(),
                        onValueChange = {
                            onApplyEqualizer(
                                true,
                                eqState.presetName,
                                eqState.bandLevelsMb,
                                eqState.bassBoostStrength,
                                it.toInt(),
                            )
                        },
                        valueRange = 0f..1000f,
                        enabled = eqState.enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${eqState.virtualizerStrength / 10}%",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.width(42.dp),
                    )
                }
            }

            // Playback Engine Section
            StudioSectionCard(title = "Playback & Transitions", icon = Icons.Filled.Speed) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gapless Playback", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Seamless transitions for live albums and FLAC mixes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.gaplessEnabled, onCheckedChange = onGaplessChange)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Crossfade", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (settings.crossfadeSeconds == 0) "Off" else "${settings.crossfadeSeconds}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent.accent,
                    )
                }
                Slider(
                    value = settings.crossfadeSeconds.toFloat(),
                    onValueChange = { onCrossfadeChange(it.toInt()) },
                    valueRange = 0f..12f,
                    steps = 11,
                )

                Text("Playback Speed", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                        FilterChip(
                            selected = settings.playbackSpeed == sp,
                            onClick = { onSpeedChange(sp) },
                            label = { Text("${sp}x") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.accent,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            // Sleep Timer
            StudioSectionCard(title = "Sleep Timer", icon = Icons.Filled.Bedtime) {
                if (sleepTimerRemainingMs > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Stopping in ${FormatUtils.formatDuration(sleepTimerRemainingMs)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent.accent,
                        )
                        TextButton(onClick = onCancelSleepTimer) {
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 15, 30, 45, 60).forEach { min ->
                        FilterChip(
                            selected = false,
                            onClick = { onStartSleepTimer(min) },
                            label = { Text("${min}m") },
                        )
                    }
                }
            }

            // Theme & Accent Colors
            StudioSectionCard(title = "Theme & Accent Color", icon = Icons.Filled.Palette) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AccentPreset.entries.forEach { preset ->
                        val isSelected = settings.accentPreset == preset
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(preset.primary)
                                .border(
                                    width = if (isSelected) 3.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { onAccentChange(preset) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = preset.label,
                                    tint = Color.Black,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pure AMOLED Black", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "True #000000 canvas for OLED battery savings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.amoledTrueBlack, onCheckedChange = onAmoledChange)
                }
            }

            // Library Management & Excluded Folders
            StudioSectionCard(title = "Offline Library", icon = Icons.Filled.Radar) {
                Text(
                    "$totalTrackCount tracks indexed • ${FormatUtils.formatFileSize(totalSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onDismiss()
                            onScanDevice()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rescan")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onImportFiles()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Files")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onImportFolder()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Folder")
                    }
                }

                if (excludedFolders.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Hidden Folders", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                    excludedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                folder.folderName,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onRestoreFolder(folder.folderPath) }) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Show")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(0.6.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        content()
    }
}
