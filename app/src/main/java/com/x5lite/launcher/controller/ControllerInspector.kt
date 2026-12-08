package com.x5lite.launcher.controller

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.view.InputDevice
import android.view.KeyEvent

data class ConnectedControllerInfo(
    val deviceId: Int,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val isExternal: Boolean,
    val isGamepad: Boolean,
    val isGameSirLikely: Boolean,
    val sourcesDescription: String,
) {
    val vidPidHex: String
        get() = "0x%04X:0x%04X".format(vendorId, productId)
}

data class ConnectedUsbInfo(
    val deviceName: String,
    val productName: String,
    val manufacturerName: String,
    val vendorId: Int,
    val productId: Int,
    val isGameSirLikely: Boolean,
) {
    val vidPidHex: String
        get() = "0x%04X:0x%04X".format(vendorId, productId)
}

object ControllerInspector {
    // Known GameSir & common controller mode USB VIDs (GameSir native, Microsoft XInput, Nintendo Switch)
    private val KNOWN_GAMESIR_VIDS = setOf(
        0x3537, // GameSir (Guangzhou Chicken Run Network Technology)
        0x05AC, // Sometimes used in MFI/iOS bridges
        0x045E, // Microsoft XInput mode
        0x057E, // Nintendo Switch Pro mode
    )

    private val CONTROLLER_NAME_HINTS = listOf(
        "gamesir",
        "x5",
        "gamepad",
        "controller",
        "xbox",
        "pro controller",
        "hid-compliant game",
        "joystick",
    )

    fun isExternalControllerDevice(device: InputDevice?): Boolean {
        if (device == null || device.id <= 0 || device.isVirtual) return false

        val isExternal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            device.isExternal
        } else {
            device.vendorId != 0 || device.productId != 0
        }
        if (!isExternal) return false

        val hasGamepadSource = hasGamepadSource(device.sources)
        val nameLower = device.name.lowercase()
        val nameMatches = CONTROLLER_NAME_HINTS.any { nameLower.contains(it) }
        val vidMatches = device.vendorId in KNOWN_GAMESIR_VIDS

        return hasGamepadSource || nameMatches || vidMatches
    }

    fun hasGamepadSource(sources: Int): Boolean {
        return (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
    }

    fun isGameSirLikely(name: String?, vendorId: Int): Boolean {
        val lower = name?.lowercase().orEmpty()
        return lower.contains("gamesir") ||
            lower.contains("x5") ||
            vendorId == 0x3537
    }

    fun isControllerUsbDevice(device: UsbDevice): Boolean {
        if (isGameSirLikely(device.productName ?: device.manufacturerName, device.vendorId)) {
            return true
        }
        if (device.vendorId in KNOWN_GAMESIR_VIDS) return true
        if (device.deviceClass == UsbConstants.USB_CLASS_HID) return true
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_HID ||
                iface.interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC
            ) {
                return true
            }
        }
        return false
    }

    fun listInputControllers(): List<ConnectedControllerInfo> {
        val ids = InputDevice.getDeviceIds()
        return ids.toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            if (dev.isVirtual) return@mapNotNull null

            val isExt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dev.isExternal
            } else {
                dev.vendorId != 0 || dev.productId != 0
            }
            val isGamepad = hasGamepadSource(dev.sources)
            val isGameSir = isGameSirLikely(dev.name, dev.vendorId)

            if (!isExt && !isGamepad && !isGameSir) return@mapNotNull null

            ConnectedControllerInfo(
                deviceId = dev.id,
                name = dev.name.ifBlank { "External Input #${dev.id}" },
                vendorId = dev.vendorId,
                productId = dev.productId,
                isExternal = isExt,
                isGamepad = isGamepad,
                isGameSirLikely = isGameSir,
                sourcesDescription = describeSources(dev.sources),
            )
        }.sortedWith(
            compareByDescending<ConnectedControllerInfo> { it.isGameSirLikely }
                .thenByDescending { it.isGamepad }
                .thenBy { it.name },
        )
    }

    fun listUsbDevices(context: Context): List<ConnectedUsbInfo> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return emptyList()
        return usbManager.deviceList.values.map { d ->
            val prod = d.productName?.takeIf { it.isNotBlank() } ?: "USB Device"
            val mfg = d.manufacturerName?.takeIf { it.isNotBlank() } ?: "Unknown Vendor"
            ConnectedUsbInfo(
                deviceName = d.deviceName,
                productName = prod,
                manufacturerName = mfg,
                vendorId = d.vendorId,
                productId = d.productId,
                isGameSirLikely = isGameSirLikely("$mfg $prod", d.vendorId),
            )
        }.sortedByDescending { it.isGameSirLikely }
    }

    fun describeSources(sources: Int): String {
        val parts = mutableListOf<String>()
        if ((sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) parts += "Gamepad"
        if ((sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) parts += "Joystick"
        if ((sources and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD) parts += "D-Pad"
        if ((sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD) parts += "Keyboard/HID"
        if (parts.isEmpty()) parts += "Other (0x${sources.toString(16)})"
        return parts.joinToString(", ")
    }

    fun formatKeyLabel(keyCode: Int, scanCode: Int = 0, comboKeyCode: Int = 0): String {
        if (comboKeyCode > 0 && keyCode > 0) {
            return "${shortButtonName(keyCode)} + ${shortButtonName(comboKeyCode)}"
        }
        return if (keyCode > 0) {
            friendlyKeyName(keyCode)
        } else if (scanCode > 0) {
            "Custom Key #$scanCode"
        } else {
            "Unassigned"
        }
    }

    fun shortComboOrKeyLabel(keyCode: Int, scanCode: Int = 0, comboKeyCode: Int = 0): String {
        if (comboKeyCode > 0 && keyCode > 0) {
            return "${shortButtonName(keyCode)} + ${shortButtonName(comboKeyCode)}"
        }
        return if (keyCode > 0) {
            shortButtonName(keyCode)
        } else if (scanCode > 0) {
            "#$scanCode"
        } else {
            "—"
        }
    }

    fun shortButtonName(keyCode: Int): String = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_MODE -> "G"
        KeyEvent.KEYCODE_HOME -> "Home"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "View"
        KeyEvent.KEYCODE_BUTTON_START -> "Menu"
        KeyEvent.KEYCODE_BUTTON_L1 -> "LB"
        KeyEvent.KEYCODE_BUTTON_R1 -> "RB"
        KeyEvent.KEYCODE_BUTTON_L2 -> "LT"
        KeyEvent.KEYCODE_BUTTON_R2 -> "RT"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        KeyEvent.KEYCODE_BUTTON_A -> "A"
        KeyEvent.KEYCODE_BUTTON_B -> "B"
        KeyEvent.KEYCODE_BUTTON_X -> "X"
        KeyEvent.KEYCODE_BUTTON_Y -> "Y"
        KeyEvent.KEYCODE_DPAD_UP -> "D-Up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "D-Down"
        KeyEvent.KEYCODE_DPAD_LEFT -> "D-Left"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Right"
        else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_").removePrefix("BUTTON_")
    }

    fun friendlyKeyName(keyCode: Int): String = when (keyCode) {
        KeyEvent.KEYCODE_BUTTON_MODE -> "GameSir (G)"
        KeyEvent.KEYCODE_HOME -> "Home"
        KeyEvent.KEYCODE_BUTTON_SELECT -> "View"
        KeyEvent.KEYCODE_BUTTON_START -> "Menu"
        KeyEvent.KEYCODE_BUTTON_L1 -> "LB"
        KeyEvent.KEYCODE_BUTTON_R1 -> "RB"
        KeyEvent.KEYCODE_BUTTON_L2 -> "LT"
        KeyEvent.KEYCODE_BUTTON_R2 -> "RT"
        KeyEvent.KEYCODE_BUTTON_THUMBL -> "L3"
        KeyEvent.KEYCODE_BUTTON_THUMBR -> "R3"
        KeyEvent.KEYCODE_BUTTON_A -> "A"
        KeyEvent.KEYCODE_BUTTON_B -> "B"
        KeyEvent.KEYCODE_BUTTON_X -> "X"
        KeyEvent.KEYCODE_BUTTON_Y -> "Y"
        KeyEvent.KEYCODE_DPAD_UP -> "D-Pad Up"
        KeyEvent.KEYCODE_DPAD_DOWN -> "D-Pad Down"
        KeyEvent.KEYCODE_DPAD_LEFT -> "D-Pad Left"
        KeyEvent.KEYCODE_DPAD_RIGHT -> "D-Pad Right"
        KeyEvent.KEYCODE_BACK -> "Back"
        KeyEvent.KEYCODE_MENU -> "Menu"
        KeyEvent.KEYCODE_ASSIST -> "Assist"
        KeyEvent.KEYCODE_SEARCH -> "Search"
        KeyEvent.KEYCODE_SYSRQ -> "Screenshot"
        else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
    }
}
