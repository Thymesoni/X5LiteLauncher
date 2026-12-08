package com.x5lite.launcher.data

import android.content.Context
import com.x5lite.launcher.service.ServiceBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * UI-process reactive wrapper around ConfigStore.
 * Notifies the isolated :listener service process whenever config is updated.
 */
object ConfigRepository {
    @Volatile
    private var appContext: Context? = null

    private val _config = MutableStateFlow(LauncherConfig())
    val config: StateFlow<LauncherConfig> = _config.asStateFlow()

    fun init(context: Context) {
        if (appContext != null) return
        synchronized(this) {
            if (appContext != null) return
            val ctx = context.applicationContext
            appContext = ctx
            _config.value = ConfigStore.load(ctx)
        }
    }

    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        synchronized(this) {
            val updated = transform(_config.value)
            _config.value = updated
            appContext?.let { ctx ->
                ConfigStore.save(ctx, updated)
                ServiceBridge.notifyConfigReload(ctx)
            }
        }
    }
}
