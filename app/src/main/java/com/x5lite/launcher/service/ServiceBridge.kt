package com.x5lite.launcher.service

import android.content.Context
import android.content.Intent

/**
 * Lightweight, zero-dependency cross-process broadcast contract between
 * the UI process (MainActivity) and the isolated :listener AccessibilityService process.
 */
object ServiceBridge {
    const val ACTION_RELOAD_CONFIG = "com.x5lite.launcher.action.RELOAD_CONFIG"
    const val ACTION_SET_UI_STATE = "com.x5lite.launcher.action.SET_UI_STATE"
    const val ACTION_PING_SERVICE = "com.x5lite.launcher.action.PING_SERVICE"
    const val ACTION_PONG_SERVICE = "com.x5lite.launcher.action.PONG_SERVICE"
    const val ACTION_KEY_OBSERVED = "com.x5lite.launcher.action.KEY_OBSERVED"
    const val ACTION_STATUS_UPDATE = "com.x5lite.launcher.action.STATUS_UPDATE"

    const val EXTRA_INSPECTOR_ACTIVE = "inspector_active"
    const val EXTRA_CAPTURE_ACTIVE = "capture_active"

    const val EXTRA_SOURCE = "source"
    const val EXTRA_ACTION = "action"
    const val EXTRA_KEY_CODE = "key_code"
    const val EXTRA_SCAN_CODE = "scan_code"
    const val EXTRA_DEVICE_NAME = "device_name"
    const val EXTRA_VENDOR_ID = "vendor_id"
    const val EXTRA_PRODUCT_ID = "product_id"
    const val EXTRA_IS_EXTERNAL = "is_external"
    const val EXTRA_TRIGGERED = "triggered"
    const val EXTRA_CAPTURED = "captured"
    const val EXTRA_STATUS_TEXT = "status_text"

    fun notifyConfigReload(context: Context) {
        context.sendBroadcast(
            Intent(ACTION_RELOAD_CONFIG).setPackage(context.packageName),
        )
    }

    fun sendUiState(context: Context, inspectorActive: Boolean, captureActive: Boolean) {
        context.sendBroadcast(
            Intent(ACTION_SET_UI_STATE)
                .setPackage(context.packageName)
                .putExtra(EXTRA_INSPECTOR_ACTIVE, inspectorActive)
                .putExtra(EXTRA_CAPTURE_ACTIVE, captureActive),
        )
    }

    fun pingService(context: Context) {
        context.sendBroadcast(
            Intent(ACTION_PING_SERVICE).setPackage(context.packageName),
        )
    }

    fun sendPong(context: Context) {
        context.sendBroadcast(
            Intent(ACTION_PONG_SERVICE).setPackage(context.packageName),
        )
    }

    fun sendStatus(context: Context, message: String) {
        context.sendBroadcast(
            Intent(ACTION_STATUS_UPDATE)
                .setPackage(context.packageName)
                .putExtra(EXTRA_STATUS_TEXT, message),
        )
    }
}
