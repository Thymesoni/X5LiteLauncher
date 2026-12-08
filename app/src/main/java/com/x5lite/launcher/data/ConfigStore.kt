package com.x5lite.launcher.data

import android.content.Context
import android.view.KeyEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Bare-bones cross-process config persistence using atomic JSON writes.
 * Zero Coroutines/Compose dependencies so the isolated :listener process stays minimal.
 */
object ConfigStore {
    private const val FILE_NAME = "x5_config.json"
    private const val LEGACY_PREFS = "x5_lite_launcher_prefs"

    fun load(context: Context): LauncherConfig {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (file.exists()) {
            runCatching {
                val text = file.readText(Charsets.UTF_8)
                return fromJson(JSONObject(text))
            }
        }
        val migrated = migrateLegacyPrefs(context)
        if (migrated != null) {
            save(context, migrated)
            return migrated
        }
        return LauncherConfig()
    }

    fun save(context: Context, config: LauncherConfig) {
        val dir = context.applicationContext.filesDir
        val tmp = File(dir, "$FILE_NAME.tmp")
        val target = File(dir, FILE_NAME)
        val json = toJson(config).toString()
        tmp.writeText(json, Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(json, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun migrateLegacyPrefs(context: Context): LauncherConfig? {
        val sp = context.applicationContext.getSharedPreferences(LEGACY_PREFS, Context.MODE_PRIVATE)
        if (sp.all.isEmpty()) return null
        val modeName = sp.getString("trigger_mode", TriggerMode.SINGLE_PRESS.name)
        val mode = TriggerMode.entries.firstOrNull { it.name == modeName } ?: TriggerMode.SINGLE_PRESS
        val primary = ButtonMapping(
            id = "primary",
            enabled = true,
            targetPackage = sp.getString("target_package", "") ?: "",
            targetAppName = sp.getString("target_app_name", "") ?: "",
            triggerKeyCode = sp.getInt("trigger_key_code", KeyEvent.KEYCODE_BUTTON_MODE),
            triggerScanCode = sp.getInt("trigger_scan_code", 0),
            comboKeyCode = sp.getInt("combo_key_code", 0),
            triggerMode = mode,
            longPressMs = sp.getLong("long_press_ms", 450L),
            doublePressWindowMs = sp.getLong("double_press_window_ms", 400L),
            consumeKeyEvent = sp.getBoolean("consume_key_event", true),
            autoLaunchOnUsbAttach = sp.getBoolean("auto_launch_usb", false),
            cardColorIndex = 0,
        )
        return LauncherConfig(
            enabled = sp.getBoolean("enabled", true),
            onlyExternalControllers = sp.getBoolean("only_external_controllers", true),
            pinnedVendorId = sp.getInt("pinned_vendor_id", 0),
            pinnedProductId = sp.getInt("pinned_product_id", 0),
            pinnedDeviceName = sp.getString("pinned_device_name", "") ?: "",
            showToastOnLaunch = sp.getBoolean("show_toast", true),
            mappings = listOf(primary),
        )
    }

    private fun toJson(c: LauncherConfig): JSONObject {
        val arr = JSONArray()
        c.mappings.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("enabled", m.enabled)
                    put("targetPackage", m.targetPackage)
                    put("targetAppName", m.targetAppName)
                    put("triggerKeyCode", m.triggerKeyCode)
                    put("triggerScanCode", m.triggerScanCode)
                    put("comboKeyCode", m.comboKeyCode)
                    put("triggerMode", m.triggerMode.name)
                    put("longPressMs", m.longPressMs)
                    put("doublePressWindowMs", m.doublePressWindowMs)
                    put("consumeKeyEvent", m.consumeKeyEvent)
                    put("autoLaunchOnUsbAttach", m.autoLaunchOnUsbAttach)
                    put("cardColorIndex", m.cardColorIndex)
                },
            )
        }
        return JSONObject().apply {
            put("enabled", c.enabled)
            put("onlyExternalControllers", c.onlyExternalControllers)
            put("pinnedVendorId", c.pinnedVendorId)
            put("pinnedProductId", c.pinnedProductId)
            put("pinnedDeviceName", c.pinnedDeviceName)
            put("showToastOnLaunch", c.showToastOnLaunch)
            put("mappings", arr)
        }
    }

    private fun fromJson(obj: JSONObject): LauncherConfig {
        val legacyGlobalUsb = obj.optBoolean("autoLaunchOnUsbAttach", false)
        val mappingsArr = obj.optJSONArray("mappings")
        val list = mutableListOf<ButtonMapping>()
        if (mappingsArr != null) {
            for (i in 0 until mappingsArr.length()) {
                val m = mappingsArr.optJSONObject(i) ?: continue
                val modeName = m.optString("triggerMode", TriggerMode.SINGLE_PRESS.name)
                val mode = TriggerMode.entries.firstOrNull { it.name == modeName } ?: TriggerMode.SINGLE_PRESS
                val hasPerMappingUsb = m.has("autoLaunchOnUsbAttach")
                val usbAuto = if (hasPerMappingUsb) {
                    m.optBoolean("autoLaunchOnUsbAttach", false)
                } else {
                    legacyGlobalUsb && i == 0
                }
                list += ButtonMapping(
                    id = m.optString("id", "map_$i"),
                    enabled = m.optBoolean("enabled", true),
                    targetPackage = m.optString("targetPackage", ""),
                    targetAppName = m.optString("targetAppName", ""),
                    triggerKeyCode = m.optInt("triggerKeyCode", KeyEvent.KEYCODE_BUTTON_MODE),
                    triggerScanCode = m.optInt("triggerScanCode", 0),
                    comboKeyCode = m.optInt("comboKeyCode", 0),
                    triggerMode = mode,
                    longPressMs = m.optLong("longPressMs", 450L),
                    doublePressWindowMs = m.optLong("doublePressWindowMs", 400L),
                    consumeKeyEvent = m.optBoolean("consumeKeyEvent", true),
                    autoLaunchOnUsbAttach = usbAuto,
                    cardColorIndex = m.optInt("cardColorIndex", i % 4),
                )
            }
        }
        return LauncherConfig(
            enabled = obj.optBoolean("enabled", true),
            onlyExternalControllers = obj.optBoolean("onlyExternalControllers", true),
            pinnedVendorId = obj.optInt("pinnedVendorId", 0),
            pinnedProductId = obj.optInt("pinnedProductId", 0),
            pinnedDeviceName = obj.optString("pinnedDeviceName", ""),
            showToastOnLaunch = obj.optBoolean("showToastOnLaunch", true),
            mappings = if (list.isEmpty()) listOf(ButtonMapping()) else list,
        )
    }
}
