package com.x5lite.launcher.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import com.x5lite.launcher.controller.ControllerInspector
import com.x5lite.launcher.controller.KeyInput
import com.x5lite.launcher.controller.KeyTriggerEngine
import com.x5lite.launcher.data.ConfigStore
import com.x5lite.launcher.data.LauncherConfig

/**
 * Isolated :listener process — zero Jetpack Compose / Coroutines / UI dependencies.
 * Minimal background RAM and O(1) zero-allocation fast-path for all unbound gameplay keys.
 */
class X5KeyInterceptorService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val triggerEngine = KeyTriggerEngine()
    private val pendingLongPresses = HashMap<String, Runnable>(2)
    private var pendingDelayedLaunch: Runnable? = null

    @Volatile private var currentConfig: LauncherConfig = LauncherConfig()
    @Volatile private var captureActive: Boolean = false

    private var receiversRegistered = false

    private val internalReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ServiceBridge.ACTION_RELOAD_CONFIG -> reloadConfig()
                ServiceBridge.ACTION_SET_UI_STATE -> {
                    captureActive = intent.getBooleanExtra(ServiceBridge.EXTRA_CAPTURE_ACTIVE, false)
                }
                ServiceBridge.ACTION_PING_SERVICE -> {
                    ServiceBridge.sendPong(applicationContext)
                }
            }
        }
    }

    private val usbAttachReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != UsbManager.ACTION_USB_DEVICE_ATTACHED) return
            val config = currentConfig
            if (!config.enabled) return
            // Per-mapping USB Auto-Launch: launch the mapping that opted into USB attach
            val target = config.mappings.firstOrNull {
                it.enabled && it.autoLaunchOnUsbAttach && it.hasTargetApp
            } ?: return

            val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE, UsbDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(UsbManager.EXTRA_DEVICE)
            }

            if (device != null && ControllerInspector.isControllerUsbDevice(device)) {
                val matchesPin = (config.pinnedVendorId == 0 && config.pinnedProductId == 0) ||
                    (device.vendorId == config.pinnedVendorId && device.productId == config.pinnedProductId)
                if (matchesPin) {
                    launchPackage(
                        packageName = target.targetPackage,
                        appLabel = target.targetAppName.ifBlank { target.targetPackage },
                    )
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        reloadConfig()
        registerReceivers()
        ServiceBridge.sendPong(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Unused — eventTypes is omitted in XML so Android never wakes this service for window events.
    }

    override fun onInterrupt() {
        cancelAllLongPresses()
        triggerEngine.reset()
    }

    override fun onDestroy() {
        cancelAllLongPresses()
        unregisterReceivers()
        super.onDestroy()
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null) return false

        val keyCode = event.keyCode
        val scanCode = event.scanCode

        // ZERO-ALLOCATION FAST PATH: Unbound gameplay keys exit in nanoseconds
        if (!captureActive && !triggerEngine.mightMatchRaw(keyCode, scanCode)) {
            return false
        }

        val device = event.device
        val vendorId = device?.vendorId ?: 0
        val productId = device?.productId ?: 0
        val isExternalController = ControllerInspector.isExternalControllerDevice(device)

        // Optional physical-button capture (only active while user taps "Detect Press" in editor)
        if (captureActive) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                captureActive = false
                sendBroadcast(
                    Intent(ServiceBridge.ACTION_KEY_OBSERVED)
                        .setPackage(packageName)
                        .putExtra(ServiceBridge.EXTRA_SOURCE, "SERVICE")
                        .putExtra(ServiceBridge.EXTRA_ACTION, "DOWN")
                        .putExtra(ServiceBridge.EXTRA_KEY_CODE, keyCode)
                        .putExtra(ServiceBridge.EXTRA_SCAN_CODE, scanCode)
                        .putExtra(ServiceBridge.EXTRA_DEVICE_NAME, device?.name ?: "Unknown")
                        .putExtra(ServiceBridge.EXTRA_VENDOR_ID, vendorId)
                        .putExtra(ServiceBridge.EXTRA_PRODUCT_ID, productId)
                        .putExtra(ServiceBridge.EXTRA_IS_EXTERNAL, isExternalController)
                        .putExtra(ServiceBridge.EXTRA_TRIGGERED, false)
                        .putExtra(ServiceBridge.EXTRA_CAPTURED, true),
                )
                return true
            }
            return event.action == KeyEvent.ACTION_UP
        }

        val config = currentConfig
        val engineAction = when (event.action) {
            KeyEvent.ACTION_DOWN -> KeyTriggerEngine.ACTION_DOWN
            KeyEvent.ACTION_UP -> KeyTriggerEngine.ACTION_UP
            else -> -1
        }

        val decision = if (engineAction >= 0) {
            triggerEngine.onKeyInput(
                input = KeyInput(
                    action = engineAction,
                    keyCode = keyCode,
                    scanCode = scanCode,
                    repeatCount = event.repeatCount,
                    eventTimeMs = event.eventTime,
                    vendorId = vendorId,
                    productId = productId,
                    isExternalController = isExternalController,
                ),
                config = config,
            )
        } else {
            com.x5lite.launcher.controller.TriggerDecision()
        }

        decision.cancelLongPressMappingId?.let { id -> cancelLongPress(id) }

        val scheduleId = decision.scheduleLongPressMappingId
        val scheduleMs = decision.scheduleLongPressMs
        if (scheduleId != null && scheduleMs != null) {
            cancelLongPress(scheduleId)
            val runnable = Runnable {
                pendingLongPresses.remove(scheduleId)
                val latest = currentConfig
                val matched = triggerEngine.onLongPressTimeout(scheduleId, SystemClock.uptimeMillis(), latest)
                if (matched != null) {
                    launchPackage(
                        packageName = matched.targetPackage,
                        appLabel = matched.targetAppName.ifBlank { matched.targetPackage },
                    )
                }
            }
            pendingLongPresses[scheduleId] = runnable
            mainHandler.postDelayed(runnable, scheduleMs)
        }

        val matched = decision.matchedMapping
        if (matched != null) {
            val pkg = matched.targetPackage
            val label = matched.targetAppName.ifBlank { pkg }
            if (decision.launchDelayMs > 0L) {
                pendingDelayedLaunch?.let { mainHandler.removeCallbacks(it) }
                val delayed = Runnable {
                    pendingDelayedLaunch = null
                    launchPackage(packageName = pkg, appLabel = label)
                }
                pendingDelayedLaunch = delayed
                mainHandler.postDelayed(delayed, decision.launchDelayMs)
            } else {
                launchPackage(packageName = pkg, appLabel = label)
            }
        }

        return decision.consumeEvent
    }

    private fun reloadConfig() {
        val loaded = ConfigStore.load(applicationContext)
        currentConfig = loaded
        triggerEngine.configureFastPath(loaded)
        triggerEngine.reset()
        cancelAllLongPresses()
    }

    private fun launchPackage(packageName: String, appLabel: String) {
        if (packageName.isBlank()) return
        val result = runCatching {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                ?: throw IllegalStateException("No launcher activity for $packageName")
            launchIntent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED,
            )
            startActivity(launchIntent)
        }
        if (result.isSuccess) {
            if (currentConfig.showToastOnLaunch) {
                mainHandler.post {
                    Toast.makeText(applicationContext, "Opening $appLabel", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            mainHandler.post {
                Toast.makeText(applicationContext, "Could not open $appLabel", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun cancelLongPress(mappingId: String) {
        pendingLongPresses.remove(mappingId)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun cancelAllLongPresses() {
        pendingLongPresses.values.forEach { mainHandler.removeCallbacks(it) }
        pendingLongPresses.clear()
        pendingDelayedLaunch?.let { mainHandler.removeCallbacks(it) }
        pendingDelayedLaunch = null
    }

    private fun registerReceivers() {
        if (receiversRegistered) return
        val internalFilter = IntentFilter().apply {
            addAction(ServiceBridge.ACTION_RELOAD_CONFIG)
            addAction(ServiceBridge.ACTION_SET_UI_STATE)
            addAction(ServiceBridge.ACTION_PING_SERVICE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(internalReceiver, internalFilter, Context.RECEIVER_NOT_EXPORTED)
            registerReceiver(
                usbAttachReceiver,
                IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED),
                Context.RECEIVER_EXPORTED,
            )
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(internalReceiver, internalFilter)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(usbAttachReceiver, IntentFilter(UsbManager.ACTION_USB_DEVICE_ATTACHED))
        }
        receiversRegistered = true
    }

    private fun unregisterReceivers() {
        if (!receiversRegistered) return
        runCatching { unregisterReceiver(internalReceiver) }
        runCatching { unregisterReceiver(usbAttachReceiver) }
        receiversRegistered = false
    }
}
