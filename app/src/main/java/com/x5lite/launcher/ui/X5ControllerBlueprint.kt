package com.x5lite.launcher.ui

import android.view.KeyEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.x5lite.launcher.controller.ControllerInspector

data class X5ButtonDef(
    val keyCode: Int,
    val shortLabel: String,
    val fullName: String,
    val group: String,
)

object X5ControllerButtons {
    val all = listOf(
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_MODE, "G", "GameSir (G)", "Main"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_A, "A", "A Button", "Main"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_B, "B", "B Button", "Main"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_X, "X", "X Button", "Main"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_Y, "Y", "Y Button", "Main"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_L1, "LB", "Left Bumper (LB)", "Shoulders"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_R1, "RB", "Right Bumper (RB)", "Shoulders"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_L2, "LT", "Left Trigger (LT)", "Shoulders"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_R2, "RT", "Right Trigger (RT)", "Shoulders"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_THUMBL, "L3", "Left Stick Click (L3)", "Sticks & Menu"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_THUMBR, "R3", "Right Stick Click (R3)", "Sticks & Menu"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_SELECT, "View", "View / Select", "Sticks & Menu"),
        X5ButtonDef(KeyEvent.KEYCODE_BUTTON_START, "Menu", "Menu / Start", "Sticks & Menu"),
        X5ButtonDef(KeyEvent.KEYCODE_DPAD_UP, "↑", "D-Pad Up", "D-Pad"),
        X5ButtonDef(KeyEvent.KEYCODE_DPAD_DOWN, "↓", "D-Pad Down", "D-Pad"),
        X5ButtonDef(KeyEvent.KEYCODE_DPAD_LEFT, "←", "D-Pad Left", "D-Pad"),
        X5ButtonDef(KeyEvent.KEYCODE_DPAD_RIGHT, "→", "D-Pad Right", "D-Pad"),
        X5ButtonDef(KeyEvent.KEYCODE_HOME, "Home", "Android Home", "Sticks & Menu"),
    )

    // Safe combo shortcuts that stay clear of GameSir X5 Lite hardware built-ins (View+Menu, M+keys)
    val safeComboPresets = listOf(
        Triple("G + A", KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_A),
        Triple("G + B", KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_B),
        Triple("G + X", KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_X),
        Triple("G + Y", KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_BUTTON_Y),
        Triple("LB + RB", KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1),
        Triple("L3 + R3", KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR),
    )

    fun reservedComboWarning(keyCode1: Int, keyCode2: Int): String? {
        if (keyCode1 <= 0 || keyCode2 <= 0) return null
        val pair = setOf(keyCode1, keyCode2)
        if (pair == setOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START)) {
            return "View + Menu is reserved by GameSir X5 Lite to switch Android/Switch mode. Try G + A or G + B instead."
        }
        return null
    }
}

/**
 * Interactive GameSir X5 Lite blueprint & list button picker.
 * Supports both single-button selection and 2-button combo selection (e.g. G + A, G + B).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun X5ButtonSelectorCard(
    triggerKeyCode: Int,
    triggerScanCode: Int,
    comboKeyCode: Int,
    isComboMode: Boolean,
    onSelectSingle: (keyCode: Int) -> Unit,
    onSelectCombo: (keyCode1: Int, keyCode2: Int) -> Unit,
    onDetectPhysicalPress: () -> Unit,
) {
    var showList by remember { mutableStateOf(false) }
    // When in Combo mode: 0 = editing Button 1 (Gold), 1 = editing Button 2 (Lime)
    var activeComboSlot by remember(isComboMode) { mutableIntStateOf(if (isComboMode) 1 else 0) }

    fun handleButtonTap(keyCode: Int) {
        if (!isComboMode) {
            onSelectSingle(keyCode)
        } else {
            if (activeComboSlot == 0) {
                // Avoid duplicate key in both slots
                val second = if (comboKeyCode == keyCode) KeyEvent.KEYCODE_BUTTON_A else comboKeyCode
                onSelectCombo(keyCode, if (second == keyCode) KeyEvent.KEYCODE_BUTTON_B else second)
                activeComboSlot = 1
            } else {
                val first = if (triggerKeyCode <= 0) KeyEvent.KEYCODE_BUTTON_MODE else triggerKeyCode
                if (keyCode == first) {
                    activeComboSlot = 0
                } else {
                    onSelectCombo(first, keyCode)
                }
            }
        }
    }

    val warning = if (isComboMode) {
        X5ControllerButtons.reservedComboWarning(triggerKeyCode, comboKeyCode)
    } else {
        null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(X5Palette.InkBlack)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header: Blueprint | List switcher + Detect press pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(X5Palette.DarkSurface)
                    .padding(3.dp),
            ) {
                ModeSegmentChip(
                    label = "Blueprint",
                    selected = !showList,
                    onClick = { showList = false },
                )
                ModeSegmentChip(
                    label = "List",
                    selected = showList,
                    onClick = { showList = true },
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(X5Palette.DarkPill)
                    .bounceClickable(onClick = onDetectPhysicalPress)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.RadioButtonChecked,
                    contentDescription = null,
                    tint = X5Palette.CardCoral,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Detect",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = X5Palette.TextWhite,
                )
            }
        }

        // In Combo mode, show clear Slot 1 + Slot 2 interactive pills
        AnimatedVisibility(
            visible = isComboMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ComboSlotPill(
                    slotNumber = "1",
                    label = ControllerInspector.shortButtonName(triggerKeyCode),
                    active = activeComboSlot == 0,
                    accent = X5Palette.CardYellow,
                    onClick = { activeComboSlot = 0 },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "+",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = X5Palette.TextMutedOnDark,
                )
                ComboSlotPill(
                    slotNumber = "2",
                    label = ControllerInspector.shortButtonName(comboKeyCode),
                    active = activeComboSlot == 1,
                    accent = X5Palette.CardLime,
                    onClick = { activeComboSlot = 1 },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Animated switch between X5 Lite Visual Blueprint and Clean Button List
        AnimatedContent(
            targetState = showList,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "blueprint_list_switch",
        ) { listMode ->
            if (!listMode) {
                X5LiteBlueprintSchematic(
                    primaryKeyCode = triggerKeyCode,
                    secondaryKeyCode = if (isComboMode) comboKeyCode else 0,
                    selectionBadge = ControllerInspector.shortComboOrKeyLabel(
                        triggerKeyCode,
                        triggerScanCode,
                        if (isComboMode) comboKeyCode else 0,
                    ),
                    hintText = if (isComboMode) {
                        if (activeComboSlot == 0) "Tap Button 1" else "Tap Button 2"
                    } else {
                        "Tap any button"
                    },
                    onTapButton = ::handleButtonTap,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val groups = X5ControllerButtons.all.groupBy { it.group }
                    groups.forEach { (groupName, buttons) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = groupName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = X5Palette.TextMutedOnDark,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                buttons.forEach { btn ->
                                    val isPrimary = btn.keyCode == triggerKeyCode
                                    val isSecondary = isComboMode && btn.keyCode == comboKeyCode
                                    val bg by animateColorAsState(
                                        targetValue = when {
                                            isPrimary -> X5Palette.CardYellow
                                            isSecondary -> X5Palette.CardLime
                                            else -> X5Palette.DarkSurface
                                        },
                                        label = "list_btn_bg",
                                    )
                                    val fg = if (isPrimary || isSecondary) X5Palette.InkBlack else X5Palette.TextWhite
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(bg)
                                            .border(
                                                1.dp,
                                                if (isPrimary || isSecondary) Color.Transparent else X5Palette.BorderSubtle,
                                                RoundedCornerShape(50),
                                            )
                                            .bounceClickable(pressedScale = 0.92f) { handleButtonTap(btn.keyCode) }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Text(
                                            text = btn.fullName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isPrimary || isSecondary) FontWeight.Bold else FontWeight.Medium,
                                            color = fg,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Warning if user manually picked a GameSir reserved combo (View + Menu)
        AnimatedVisibility(
            visible = warning != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(X5Palette.CardCoral.copy(alpha = 0.2f))
                    .border(1.dp, X5Palette.CardCoral, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = X5Palette.CardCoral,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = warning.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = X5Palette.TextWhite,
                )
            }
        }
    }
}

@Composable
private fun X5LiteBlueprintSchematic(
    primaryKeyCode: Int,
    secondaryKeyCode: Int,
    selectionBadge: String,
    hintText: String,
    onTapButton: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Top Shoulder & Trigger Row: LT + LB  |  Hint  |  RB + RT
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShoulderCap(
                    label = "LT",
                    keyCode = KeyEvent.KEYCODE_BUTTON_L2,
                    primaryKeyCode = primaryKeyCode,
                    secondaryKeyCode = secondaryKeyCode,
                    onClick = onTapButton,
                )
                ShoulderCap(
                    label = "LB",
                    keyCode = KeyEvent.KEYCODE_BUTTON_L1,
                    primaryKeyCode = primaryKeyCode,
                    secondaryKeyCode = secondaryKeyCode,
                    onClick = onTapButton,
                )
            }
            Text(
                text = hintText,
                style = MaterialTheme.typography.labelSmall,
                color = X5Palette.TextMutedOnDark,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShoulderCap(
                    label = "RB",
                    keyCode = KeyEvent.KEYCODE_BUTTON_R1,
                    primaryKeyCode = primaryKeyCode,
                    secondaryKeyCode = secondaryKeyCode,
                    onClick = onTapButton,
                )
                ShoulderCap(
                    label = "RT",
                    keyCode = KeyEvent.KEYCODE_BUTTON_R2,
                    primaryKeyCode = primaryKeyCode,
                    secondaryKeyCode = secondaryKeyCode,
                    onClick = onTapButton,
                )
            }
        }

        // Main GameSir X5 Lite Body: Left Grip + Phone Bridge + Right Grip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF1A1A1F))
                .border(1.dp, X5Palette.BorderSubtle, RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // LEFT GRIP: View, L3 Stick, D-Pad
            Column(
                modifier = Modifier.weight(1.1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    SmallPillButton(
                        label = "View",
                        keyCode = KeyEvent.KEYCODE_BUTTON_SELECT,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                }

                RoundPadButton(
                    label = "L3",
                    size = 44.dp,
                    keyCode = KeyEvent.KEYCODE_BUTTON_THUMBL,
                    primaryKeyCode = primaryKeyCode,
                    secondaryKeyCode = secondaryKeyCode,
                    onClick = onTapButton,
                )

                // Compact Interactive D-Pad Cross
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DpadArrowButton(
                        label = "↑",
                        keyCode = KeyEvent.KEYCODE_DPAD_UP,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        DpadArrowButton(
                            label = "←",
                            keyCode = KeyEvent.KEYCODE_DPAD_LEFT,
                            primaryKeyCode = primaryKeyCode,
                            secondaryKeyCode = secondaryKeyCode,
                            onClick = onTapButton,
                        )
                        DpadArrowButton(
                            label = "→",
                            keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
                            primaryKeyCode = primaryKeyCode,
                            secondaryKeyCode = secondaryKeyCode,
                            onClick = onTapButton,
                        )
                    }
                    DpadArrowButton(
                        label = "↓",
                        keyCode = KeyEvent.KEYCODE_DPAD_DOWN,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                }
            }

            // CENTER PHONE BRIDGE (shows live selected button / combo)
            Column(
                modifier = Modifier
                    .weight(0.95f)
                    .height(142.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(X5Palette.CanvasBg)
                    .border(1.dp, X5Palette.BorderSubtle, RoundedCornerShape(16.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "X5 LITE",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = X5Palette.TextMutedOnDark,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(X5Palette.DarkSurface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = selectionBadge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = X5Palette.CardYellow,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // RIGHT GRIP: Menu, ABXY Diamond, G (GameSir) + R3 Stick
            Column(
                modifier = Modifier.weight(1.1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    SmallPillButton(
                        label = "Menu",
                        keyCode = KeyEvent.KEYCODE_BUTTON_START,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                }

                // ABXY Diamond
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RoundPadButton(
                        label = "Y",
                        size = 28.dp,
                        keyCode = KeyEvent.KEYCODE_BUTTON_Y,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoundPadButton(
                            label = "X",
                            size = 28.dp,
                            keyCode = KeyEvent.KEYCODE_BUTTON_X,
                            primaryKeyCode = primaryKeyCode,
                            secondaryKeyCode = secondaryKeyCode,
                            onClick = onTapButton,
                        )
                        RoundPadButton(
                            label = "B",
                            size = 28.dp,
                            keyCode = KeyEvent.KEYCODE_BUTTON_B,
                            primaryKeyCode = primaryKeyCode,
                            secondaryKeyCode = secondaryKeyCode,
                            onClick = onTapButton,
                        )
                    }
                    RoundPadButton(
                        label = "A",
                        size = 28.dp,
                        keyCode = KeyEvent.KEYCODE_BUTTON_A,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                }

                // Bottom row on right grip: Prominent GameSir (G) button + Right Stick (R3)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoundPadButton(
                        label = "G",
                        size = 34.dp,
                        keyCode = KeyEvent.KEYCODE_BUTTON_MODE,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        emphasizeRing = true,
                        onClick = onTapButton,
                    )
                    RoundPadButton(
                        label = "R3",
                        size = 40.dp,
                        keyCode = KeyEvent.KEYCODE_BUTTON_THUMBR,
                        primaryKeyCode = primaryKeyCode,
                        secondaryKeyCode = secondaryKeyCode,
                        onClick = onTapButton,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShoulderCap(
    label: String,
    keyCode: Int,
    primaryKeyCode: Int,
    secondaryKeyCode: Int,
    onClick: (Int) -> Unit,
) {
    val isPrimary = keyCode == primaryKeyCode
    val isSecondary = keyCode == secondaryKeyCode
    val bg by animateColorAsState(
        targetValue = when {
            isPrimary -> X5Palette.CardYellow
            isSecondary -> X5Palette.CardLime
            else -> X5Palette.DarkPill
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "shoulder_bg",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
            .background(bg)
            .border(
                1.dp,
                if (isPrimary || isSecondary) Color.Transparent else X5Palette.BorderSubtle,
                RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            )
            .bounceClickable(pressedScale = 0.88f) { onClick(keyCode) }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPrimary || isSecondary) X5Palette.InkBlack else X5Palette.TextWhite,
        )
    }
}

@Composable
private fun RoundPadButton(
    label: String,
    size: Dp,
    keyCode: Int,
    primaryKeyCode: Int,
    secondaryKeyCode: Int,
    emphasizeRing: Boolean = false,
    onClick: (Int) -> Unit,
) {
    val isPrimary = keyCode == primaryKeyCode
    val isSecondary = keyCode == secondaryKeyCode
    val bg by animateColorAsState(
        targetValue = when {
            isPrimary -> X5Palette.CardYellow
            isSecondary -> X5Palette.CardLime
            else -> X5Palette.DarkPill
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pad_bg",
    )
    val borderColor = when {
        isPrimary || isSecondary -> Color.White
        emphasizeRing -> X5Palette.CardCoral
        else -> X5Palette.BorderSubtle
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(if (isPrimary || isSecondary || emphasizeRing) 1.5.dp else 1.dp, borderColor, CircleShape)
            .bounceClickable(pressedScale = 0.85f) { onClick(keyCode) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (size >= 34.dp) 12.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isPrimary || isSecondary) X5Palette.InkBlack else X5Palette.TextWhite,
        )
    }
}

@Composable
private fun DpadArrowButton(
    label: String,
    keyCode: Int,
    primaryKeyCode: Int,
    secondaryKeyCode: Int,
    onClick: (Int) -> Unit,
) {
    val isPrimary = keyCode == primaryKeyCode
    val isSecondary = keyCode == secondaryKeyCode
    val bg by animateColorAsState(
        targetValue = when {
            isPrimary -> X5Palette.CardYellow
            isSecondary -> X5Palette.CardLime
            else -> X5Palette.DarkPill
        },
        label = "dpad_bg",
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .bounceClickable(pressedScale = 0.85f) { onClick(keyCode) },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPrimary || isSecondary) X5Palette.InkBlack else X5Palette.TextWhite,
        )
    }
}

@Composable
private fun SmallPillButton(
    label: String,
    keyCode: Int,
    primaryKeyCode: Int,
    secondaryKeyCode: Int,
    onClick: (Int) -> Unit,
) {
    val isPrimary = keyCode == primaryKeyCode
    val isSecondary = keyCode == secondaryKeyCode
    val bg by animateColorAsState(
        targetValue = when {
            isPrimary -> X5Palette.CardYellow
            isSecondary -> X5Palette.CardLime
            else -> X5Palette.DarkPill
        },
        label = "small_pill_bg",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .bounceClickable(pressedScale = 0.88f) { onClick(keyCode) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isPrimary || isSecondary) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
        )
    }
}

@Composable
private fun ModeSegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) X5Palette.CardYellow else Color.Transparent,
        label = "seg_bg",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .bounceClickable(pressedScale = 0.94f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
        )
    }
}

@Composable
private fun ComboSlotPill(
    slotNumber: String,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (active) accent else X5Palette.DarkSurface,
        label = "slot_bg",
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(1.dp, if (active) Color.White else accent.copy(alpha = 0.5f), RoundedCornerShape(50))
            .bounceClickable(pressedScale = 0.95f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (active) X5Palette.InkBlack else accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = slotNumber,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (active) accent else X5Palette.InkBlack,
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (active) X5Palette.InkBlack else X5Palette.TextWhite,
        )
    }
}
