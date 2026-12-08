package com.x5lite.launcher.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x5lite.launcher.data.ConfigRepository
import com.x5lite.launcher.data.LauncherConfig

@Composable
fun SettingsTab(
    config: LauncherConfig,
    isServiceActive: Boolean,
    canDrawOverlays: Boolean,
    batteryExempt: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "System & Settings",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = X5Palette.TextWhite,
            )
        }

        // Ultra-Lean Background Architecture Status Card (Mist pastel card)
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = X5Palette.CardMist,
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Low-Memory Listener",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                            Text(
                                text = "Runs isolated in :listener when app is closed — zero UI in RAM & O(1) key filter",
                                style = MaterialTheme.typography.bodySmall,
                                color = X5Palette.InkMutedOnLight,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(X5Palette.InkBlack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.Memory,
                                contentDescription = null,
                                tint = X5Palette.CardLime,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .bounceClickable(pressedScale = 0.97f, onClick = onOpenAccessibility)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = X5Palette.InkBlack,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Accessibility Service",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = X5Palette.InkBlack,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (isServiceActive) X5Palette.CardLime else X5Palette.CardCoral)
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = if (isServiceActive) "Active" else "Enable",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                        }
                    }
                }
            }
        }

        // Global Behavior Toggles Card
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = X5Palette.DarkSurface,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "General",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.TextWhite,
                    )

                    DarkToggleRow(
                        title = "External controllers only",
                        subtitle = "Ignore built-in phone buttons and on-screen keyboards",
                        checked = config.onlyExternalControllers,
                        onCheckedChange = { v -> ConfigRepository.update { it.copy(onlyExternalControllers = v) } },
                    )
                    DarkToggleRow(
                        title = "Show launch toast",
                        subtitle = "Briefly display app name when a mapping triggers",
                        checked = config.showToastOnLaunch,
                        onCheckedChange = { v -> ConfigRepository.update { it.copy(showToastOnLaunch = v) } },
                    )
                }
            }
        }

        // OEM Permissions & X5 Lite Mode Guide (Gold Card)
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = X5Palette.CardYellow,
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "X5 Lite & Phone Tips",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.InkBlack,
                    )
                    Text(
                        text = "• GameSir reserves View + Menu (hold 2s) to toggle Dark Blue (Android) ↔ Red (Switch) mode.\n" +
                            "• Use combos like G + A or G + B to open extra apps without conflicting with games or controller shortcuts.\n" +
                            "• On Xiaomi/Samsung/OnePlus, allowing Overlay & Unrestricted Battery keeps launches instant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = X5Palette.InkMutedOnLight,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(X5Palette.InkBlack)
                                .bounceClickable(pressedScale = 0.94f, onClick = onOpenOverlaySettings)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.Layers,
                                contentDescription = null,
                                tint = if (canDrawOverlays) X5Palette.CardLime else X5Palette.CardYellow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (canDrawOverlays) "Overlay OK" else "Overlay",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.TextWhite,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(X5Palette.InkBlack)
                                .bounceClickable(pressedScale = 0.94f, onClick = onOpenBatterySettings)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.BatteryChargingFull,
                                contentDescription = null,
                                tint = if (batteryExempt) X5Palette.CardLime else X5Palette.CardYellow,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (batteryExempt) "Battery OK" else "Battery",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.TextWhite,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DarkToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = X5Palette.TextWhite,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = X5Palette.TextMutedOnDark,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = X5Palette.InkBlack,
                checkedTrackColor = X5Palette.CardYellow,
                uncheckedThumbColor = X5Palette.TextMutedOnDark,
                uncheckedTrackColor = X5Palette.DarkPill,
            ),
        )
    }
}
