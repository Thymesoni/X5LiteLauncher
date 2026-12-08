package com.x5lite.launcher.controller

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ObservedKeyEvent(
    val id: Long,
    val timestampText: String,
    val source: String, // "SERVICE" or "APP"
    val action: String, // "DOWN" or "UP"
    val keyCode: Int,
    val scanCode: Int,
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val isExternalController: Boolean,
    val matchedAndTriggered: Boolean = false,
) {
    val keyLabel: String
        get() = ControllerInspector.formatKeyLabel(keyCode, scanCode)

    val vidPidHex: String
        get() = "0x%04X:0x%04X".format(vendorId, productId)
}

object LiveEventBus {
    private const val MAX_LOG_SIZE = 40
    private var nextEventId = 1L

    private val _serviceConnected = MutableStateFlow(false)
    val serviceConnected: StateFlow<Boolean> = _serviceConnected.asStateFlow()

    private val _captureModeActive = MutableStateFlow(false)
    val captureModeActive: StateFlow<Boolean> = _captureModeActive.asStateFlow()

    private val _capturedKey = MutableSharedFlow<ObservedKeyEvent>(extraBufferCapacity = 8)
    val capturedKey: SharedFlow<ObservedKeyEvent> = _capturedKey.asSharedFlow()

    private val _recentEvents = MutableStateFlow<List<ObservedKeyEvent>>(emptyList())
    val recentEvents: StateFlow<List<ObservedKeyEvent>> = _recentEvents.asStateFlow()

    private val _lastStatusMessage = MutableStateFlow<String?>(null)
    val lastStatusMessage: StateFlow<String?> = _lastStatusMessage.asStateFlow()

    fun setServiceConnected(connected: Boolean) {
        _serviceConnected.value = connected
    }

    fun setCaptureMode(active: Boolean) {
        _captureModeActive.value = active
    }

    fun emitCapturedKey(event: ObservedKeyEvent) {
        _captureModeActive.value = false
        _capturedKey.tryEmit(event)
    }

    fun setStatusMessage(message: String) {
        _lastStatusMessage.value = message
    }

    fun clearLogs() {
        _recentEvents.value = emptyList()
    }

    fun recordEvent(
        source: String,
        action: String,
        keyCode: Int,
        scanCode: Int,
        deviceName: String,
        vendorId: Int,
        productId: Int,
        isExternalController: Boolean,
        matchedAndTriggered: Boolean = false,
    ): ObservedKeyEvent {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
        val item = ObservedKeyEvent(
            id = synchronized(this) { nextEventId++ },
            timestampText = time,
            source = source,
            action = action,
            keyCode = keyCode,
            scanCode = scanCode,
            deviceName = deviceName.ifBlank { "Unknown Device" },
            vendorId = vendorId,
            productId = productId,
            isExternalController = isExternalController,
            matchedAndTriggered = matchedAndTriggered,
        )
        _recentEvents.update { current ->
            (listOf(item) + current).take(MAX_LOG_SIZE)
        }
        return item
    }
}
