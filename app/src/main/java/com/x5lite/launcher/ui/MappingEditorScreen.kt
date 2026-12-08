package com.x5lite.launcher.ui

import android.graphics.drawable.Drawable
import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x5lite.launcher.data.ButtonMapping
import com.x5lite.launcher.data.TriggerMode

/**
 * Full-bleed Coral rounded editor sheet matching Screen 3 of the reference design.
 * Features the interactive GameSir X5 Lite Blueprint/List selector, safe combo presets,
 * and per-mapping USB Auto-Launch toggle.
 */
@Composable
fun MappingEditorScreen(
    draft: ButtonMapping,
    isNew: Boolean,
    canDelete: Boolean,
    appIcon: Drawable?,
    onDraftChange: (ButtonMapping) -> Unit,
    onPickApp: () -> Unit,
    onCaptureKey: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val sheetColor by animateColorAsState(
        targetValue = X5Palette.cardColorFor(draft.cardColorIndex),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "editor_sheet_color",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(X5Palette.CanvasBg)
            .statusBarsPadding(),
    ) {
        // Dark obsidian top bar (circular Back + optional Yellow Delete pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(X5Palette.DarkPill)
                    .bounceClickable(pressedScale = 0.88f, onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = X5Palette.TextWhite,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (canDelete) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(X5Palette.CardYellow)
                        .bounceClickable(pressedScale = 0.93f, onClick = onDelete)
                        .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(X5Palette.InkBlack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = X5Palette.CardYellow,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Delete",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.InkBlack,
                    )
                }
            }
        }

        // Dynamic rounded sheet matching the selected card color (Lime / Gold / Coral / Mist)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
            color = sheetColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ),
                    verticalArrangement = Arrangement.spacedBy(15.dp),
                ) {
                    Text(
                        text = if (isNew) "Hey, Map a button" else "Edit your mapping",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.InkBlack,
                    )

                    // 1. Target App Picker Field
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "1. App to Open",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = X5Palette.InkBlack,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .border(1.dp, Color(0x45141416), RoundedCornerShape(24.dp))
                                .bounceClickable(pressedScale = 0.97f, onClick = onPickApp)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (appIcon != null) {
                                AppIconImage(
                                    drawable = appIcon,
                                    contentDescription = draft.targetAppName,
                                    modifier = Modifier.size(36.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x22141416)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Apps,
                                        contentDescription = null,
                                        tint = X5Palette.InkBlack,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = draft.targetAppName.ifBlank { "Tap to choose an app..." },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = X5Palette.InkBlack,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = draft.targetPackage.ifBlank { "Pick any game, launcher, or app" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = X5Palette.InkMutedOnLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(X5Palette.InkBlack)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "Pick",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = X5Palette.TextWhite,
                                )
                            }
                        }
                    }

                    // 2. Press Style — Black capsule track with animated Coral pill
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "2. Trigger Style",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = X5Palette.InkBlack,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(X5Palette.InkBlack)
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            val isCombo = draft.isCombo
                            TriggerMode.entries.forEach { mode ->
                                val selected = !isCombo && draft.triggerMode == mode
                                val pillBg by animateColorAsState(
                                    targetValue = if (selected) sheetColor else X5Palette.DarkPill,
                                    label = "mode_pill_bg",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(50))
                                        .background(pillBg)
                                        .bounceClickable(pressedScale = 0.93f) {
                                            onDraftChange(draft.copy(triggerMode = mode, comboKeyCode = 0))
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = mode.shortLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
                                    )
                                }
                            }
                            val comboBg by animateColorAsState(
                                targetValue = if (isCombo) sheetColor else X5Palette.DarkPill,
                                label = "combo_pill_bg",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(comboBg)
                                    .bounceClickable(pressedScale = 0.93f) {
                                        // Safe default combo: GameSir (G) + A (avoids GameSir View+Menu!)
                                        val first = if (draft.triggerKeyCode > 0) draft.triggerKeyCode else KeyEvent.KEYCODE_BUTTON_MODE
                                        val second = if (first == KeyEvent.KEYCODE_BUTTON_A) {
                                            KeyEvent.KEYCODE_BUTTON_B
                                        } else {
                                            KeyEvent.KEYCODE_BUTTON_A
                                        }
                                        onDraftChange(
                                            draft.copy(
                                                triggerKeyCode = first,
                                                triggerScanCode = 0,
                                                comboKeyCode = second,
                                            ),
                                        )
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Combo",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCombo) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
                                )
                            }
                        }
                    }

                    // 3. Interactive X5 Lite Controller Blueprint / List Selector
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (draft.isCombo) "3. Pick 2 Buttons (e.g. G + A)" else "3. Pick Controller Button",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = X5Palette.InkBlack,
                        )

                        X5ButtonSelectorCard(
                            triggerKeyCode = draft.triggerKeyCode,
                            triggerScanCode = draft.triggerScanCode,
                            comboKeyCode = draft.comboKeyCode,
                            isComboMode = draft.isCombo,
                            onSelectSingle = { kc ->
                                onDraftChange(
                                    draft.copy(
                                        triggerKeyCode = kc,
                                        triggerScanCode = 0,
                                        comboKeyCode = 0,
                                    ),
                                )
                            },
                            onSelectCombo = { kc1, kc2 ->
                                onDraftChange(
                                    draft.copy(
                                        triggerKeyCode = kc1,
                                        triggerScanCode = 0,
                                        comboKeyCode = kc2,
                                    ),
                                )
                            },
                            onDetectPhysicalPress = onCaptureKey,
                        )

                        // Quick Safe Combo Presets (only shown in Combo mode; zero GameSir hardware conflicts!)
                        AnimatedVisibility(
                            visible = draft.isCombo,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                X5ControllerButtons.safeComboPresets.forEach { (label, k1, k2) ->
                                    val selected = draft.triggerKeyCode == k1 && draft.comboKeyCode == k2
                                    PresetPillChip(
                                        label = label,
                                        selected = selected,
                                        onClick = {
                                            onDraftChange(
                                                draft.copy(
                                                    triggerKeyCode = k1,
                                                    triggerScanCode = 0,
                                                    comboKeyCode = k2,
                                                ),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // 4. Per-Mapping USB Auto-Launch toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .border(1.dp, Color(0x45141416), RoundedCornerShape(22.dp))
                            .bounceClickable(pressedScale = 0.98f) {
                                onDraftChange(draft.copy(autoLaunchOnUsbAttach = !draft.autoLaunchOnUsbAttach))
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(X5Palette.InkBlack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Usb,
                                    contentDescription = null,
                                    tint = if (draft.autoLaunchOnUsbAttach) X5Palette.CardLime else X5Palette.TextWhite,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "USB Auto-Launch",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = X5Palette.InkBlack,
                                )
                                Text(
                                    text = "Open this app automatically when X5 Lite plugs in",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = X5Palette.InkMutedOnLight,
                                )
                            }
                        }
                        Switch(
                            checked = draft.autoLaunchOnUsbAttach,
                            onCheckedChange = { v -> onDraftChange(draft.copy(autoLaunchOnUsbAttach = v)) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = X5Palette.CardLime,
                                checkedTrackColor = X5Palette.InkBlack,
                                uncheckedThumbColor = X5Palette.InkBlack,
                                uncheckedTrackColor = Color(0x33141416),
                            ),
                        )
                    }

                    // 5. Card Color & Block Key Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, Color(0x45141416), RoundedCornerShape(20.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Card Color",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                X5Palette.CardColors.forEachIndexed { idx, color ->
                                    val selected = draft.cardColorIndex.mod(4) == idx
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) X5Palette.InkBlack else Color(0x55141416),
                                                shape = CircleShape,
                                            )
                                            .bounceClickable(pressedScale = 0.85f) {
                                                onDraftChange(draft.copy(cardColorIndex = idx))
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = X5Palette.InkBlack,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .border(1.dp, Color(0x45141416), RoundedCornerShape(20.dp))
                                .bounceClickable(pressedScale = 0.95f) {
                                    onDraftChange(draft.copy(consumeKeyEvent = !draft.consumeKeyEvent))
                                }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Block Original",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                            val pillBg by animateColorAsState(
                                targetValue = if (draft.consumeKeyEvent) X5Palette.InkBlack else Color(0x28141416),
                                label = "block_pill_bg",
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(pillBg)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = if (draft.consumeKeyEvent) "Blocked" else "Pass-thru",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (draft.consumeKeyEvent) X5Palette.TextWhite else X5Palette.InkBlack,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Big Black Pill CTA Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(50))
                        .background(X5Palette.InkBlack)
                        .bounceClickable(pressedScale = 0.96f, onClick = onSave),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isNew) "Create Mapping" else "Save Mapping",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.TextWhite,
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) X5Palette.InkBlack else Color(0xCC1C1C20))
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Color.White else Color.Transparent,
                shape = RoundedCornerShape(50),
            )
            .bounceClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (selected) X5Palette.CardYellow else X5Palette.DarkPill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.SportsEsports,
                contentDescription = null,
                tint = if (selected) X5Palette.InkBlack else X5Palette.TextWhite,
                modifier = Modifier.size(13.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = X5Palette.TextWhite,
        )
    }
}
