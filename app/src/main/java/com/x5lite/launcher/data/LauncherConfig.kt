package com.x5lite.launcher.data

import android.view.KeyEvent

enum class TriggerMode(val label: String, val shortLabel: String) {
    SINGLE_PRESS("Single Press", "Single"),
    DOUBLE_PRESS("Double Press", "Double"),
    LONG_PRESS("Long Press", "Long"),
}

data class ButtonMapping(
    val id: String = "primary",
    val enabled: Boolean = true,
    val targetPackage: String = "",
    val targetAppName: String = "",
    val triggerKeyCode: Int = KeyEvent.KEYCODE_BUTTON_MODE, // 110: GameSir / Guide button
    val triggerScanCode: Int = 0,
    val comboKeyCode: Int = 0, // 0 = single button; >0 = requires both triggerKeyCode + comboKeyCode
    val triggerMode: TriggerMode = TriggerMode.SINGLE_PRESS,
    val longPressMs: Long = 450L,
    val doublePressWindowMs: Long = 450L,
    val consumeKeyEvent: Boolean = true,
    val autoLaunchOnUsbAttach: Boolean = false,
    val cardColorIndex: Int = 0, // 0 = Lime, 1 = Gold, 2 = Coral, 3 = Mist
) {
    val isCombo: Boolean
        get() = comboKeyCode > 0 && triggerKeyCode > 0

    val hasTargetApp: Boolean
        get() = targetPackage.isNotBlank()
}

data class LauncherConfig(
    val enabled: Boolean = true,
    val onlyExternalControllers: Boolean = true,
    val pinnedVendorId: Int = 0,
    val pinnedProductId: Int = 0,
    val pinnedDeviceName: String = "",
    val showToastOnLaunch: Boolean = true,
    val mappings: List<ButtonMapping> = listOf(ButtonMapping()),
) {
    val primaryMapping: ButtonMapping
        get() = mappings.firstOrNull() ?: ButtonMapping()
}
