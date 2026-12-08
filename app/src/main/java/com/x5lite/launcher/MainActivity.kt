package com.x5lite.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.x5lite.launcher.controller.ControllerInspector
import com.x5lite.launcher.controller.LiveEventBus
import com.x5lite.launcher.data.ConfigRepository
import com.x5lite.launcher.service.ServiceBridge
import com.x5lite.launcher.ui.MainScreen
import com.x5lite.launcher.ui.X5LiteTheme

class MainActivity : ComponentActivity() {

    private var bridgeReceiverRegistered = false

    private val bridgeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ServiceBridge.ACTION_PONG_SERVICE -> {
                    LiveEventBus.setServiceConnected(true)
                }
                ServiceBridge.ACTION_KEY_OBSERVED -> {
                    if (intent.getBooleanExtra(ServiceBridge.EXTRA_CAPTURED, false)) {
                        val observed = LiveEventBus.recordEvent(
                            source = intent.getStringExtra(ServiceBridge.EXTRA_SOURCE) ?: "SERVICE",
                            action = intent.getStringExtra(ServiceBridge.EXTRA_ACTION) ?: "DOWN",
                            keyCode = intent.getIntExtra(ServiceBridge.EXTRA_KEY_CODE, 0),
                            scanCode = intent.getIntExtra(ServiceBridge.EXTRA_SCAN_CODE, 0),
                            deviceName = intent.getStringExtra(ServiceBridge.EXTRA_DEVICE_NAME) ?: "Unknown",
                            vendorId = intent.getIntExtra(ServiceBridge.EXTRA_VENDOR_ID, 0),
                            productId = intent.getIntExtra(ServiceBridge.EXTRA_PRODUCT_ID, 0),
                            isExternalController = intent.getBooleanExtra(ServiceBridge.EXTRA_IS_EXTERNAL, false),
                            matchedAndTriggered = false,
                        )
                        LiveEventBus.emitCapturedKey(observed)
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ConfigRepository.init(applicationContext)
        enableEdgeToEdge()
        setContent {
            X5LiteTheme {
                MainScreen()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        registerBridgeReceiver()
        ServiceBridge.pingService(applicationContext)
    }

    override fun onStop() {
        unregisterBridgeReceiver()
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (LiveEventBus.captureModeActive.value) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val device = event.device
                val observed = LiveEventBus.recordEvent(
                    source = "APP",
                    action = "DOWN",
                    keyCode = event.keyCode,
                    scanCode = event.scanCode,
                    deviceName = device?.name ?: "Unknown",
                    vendorId = device?.vendorId ?: 0,
                    productId = device?.productId ?: 0,
                    isExternalController = ControllerInspector.isExternalControllerDevice(device),
                )
                LiveEventBus.emitCapturedKey(observed)
                return true
            }
            if (event.action == KeyEvent.ACTION_UP) return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun registerBridgeReceiver() {
        if (bridgeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(ServiceBridge.ACTION_PONG_SERVICE)
            addAction(ServiceBridge.ACTION_KEY_OBSERVED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bridgeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(bridgeReceiver, filter)
        }
        bridgeReceiverRegistered = true
    }

    private fun unregisterBridgeReceiver() {
        if (!bridgeReceiverRegistered) return
        runCatching { unregisterReceiver(bridgeReceiver) }
        bridgeReceiverRegistered = false
    }
}
