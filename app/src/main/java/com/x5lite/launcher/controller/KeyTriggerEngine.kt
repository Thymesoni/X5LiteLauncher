package com.x5lite.launcher.controller

import com.x5lite.launcher.data.ButtonMapping
import com.x5lite.launcher.data.LauncherConfig
import com.x5lite.launcher.data.TriggerMode

data class KeyInput(
    val action: Int, // 0 = ACTION_DOWN, 1 = ACTION_UP
    val keyCode: Int,
    val scanCode: Int,
    val repeatCount: Int,
    val eventTimeMs: Long,
    val vendorId: Int,
    val productId: Int,
    val isExternalController: Boolean,
)

data class TriggerDecision(
    val matchedMapping: ButtonMapping? = null,
    val consumeEvent: Boolean = false,
    val launchDelayMs: Long = 0L,
    val scheduleLongPressMappingId: String? = null,
    val scheduleLongPressMs: Long? = null,
    val cancelLongPressMappingId: String? = null,
) {
    val shouldLaunch: Boolean
        get() = matchedMapping != null
}

/**
 * Pure Kotlin multi-mapping state machine for gamepad button & combo detection.
 *
 * Smart coexistence:
 * - Supports combos like GameSir + A or GameSir + B without blocking normal A/B presses in games.
 * - If a single-press mapping shares a key with a combo mapping (e.g. GameSir single press AND
 *   GameSir + A combo), the single-press defers to key-release and is suppressed if the combo fires.
 * - Precomputes primitive IntArrays so non-bound gameplay keys return false in O(1) with zero allocations.
 */
class KeyTriggerEngine(
    private val launchCooldownMs: Long = 350L,
) {
    companion object {
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1
        // Delay after 2nd tap release so Android's Home/exit transition settles before launching
        const val DOUBLE_PRESS_LAUNCH_DELAY_MS = 260L
    }

    private class MappingState {
        var lastTapDownTimeMs = 0L
        var doublePressReadyOnUp = false
        var holdStartTimeMs = 0L
        var isHolding = false
        var longPressFired = false
        var deferredSinglePending = false
        var comboFired = false
    }

    private val states = HashMap<String, MappingState>()
    private val activePressedKeys = HashSet<Int>(8)
    private val keysConsumedByCombo = HashSet<Int>(8)
    private var lastLaunchTimeMs = -10_000L

    // Primitive fast-path arrays updated whenever config changes
    @Volatile private var fastEnabled = false
    @Volatile private var fastKeyCodes = IntArray(0)
    @Volatile private var fastScanCodes = IntArray(0)

    fun configureFastPath(config: LauncherConfig) {
        fastEnabled = config.enabled
        if (!config.enabled) {
            fastKeyCodes = IntArray(0)
            fastScanCodes = IntArray(0)
            return
        }
        val keySet = LinkedHashSet<Int>()
        val scanSet = LinkedHashSet<Int>()
        for (m in config.mappings) {
            if (!m.enabled || !m.hasTargetApp) continue
            if (m.triggerKeyCode > 0) {
                keySet.add(m.triggerKeyCode)
                if (m.comboKeyCode > 0) keySet.add(m.comboKeyCode)
            } else if (m.triggerScanCode > 0) {
                scanSet.add(m.triggerScanCode)
            }
        }
        fastKeyCodes = keySet.toIntArray()
        fastScanCodes = scanSet.toIntArray()
    }

    /**
     * Zero-allocation fast-path check called at the very top of AccessibilityService.onKeyEvent().
     * Returns false immediately for all unbound gameplay buttons (A/B/X/Y/D-pad/etc.).
     */
    fun mightMatchRaw(keyCode: Int, scanCode: Int): Boolean {
        if (!fastEnabled) return false
        val kcs = fastKeyCodes
        for (i in kcs.indices) {
            if (kcs[i] == keyCode) return true
        }
        val scs = fastScanCodes
        if (scs.isNotEmpty()) {
            for (i in scs.indices) {
                if (scs[i] == scanCode) return true
            }
        }
        return false
    }

    fun reset() {
        states.clear()
        activePressedKeys.clear()
        keysConsumedByCombo.clear()
    }

    fun onKeyInput(input: KeyInput, config: LauncherConfig): TriggerDecision {
        if (!config.enabled) return TriggerDecision()
        if (!matchesDeviceFilter(input, config)) return TriggerDecision()

        if (input.action == ACTION_DOWN && input.repeatCount == 0 && input.keyCode > 0) {
            activePressedKeys.add(input.keyCode)
        }

        var consumeAny = false
        var launchedMapping: ButtonMapping? = null
        var launchDelayMs = 0L
        var scheduleId: String? = null
        var scheduleMs: Long? = null
        var cancelId: String? = null

        // Phase 1: Evaluate 2-button combos FIRST so they take priority over single-key triggers
        // sharing the same modifier button (e.g. GameSir + A takes priority over GameSir alone).
        for (mapping in config.mappings) {
            if (!mapping.enabled || !mapping.hasTargetApp || !mapping.isCombo) continue
            val state = states.getOrPut(mapping.id) { MappingState() }
            val res = handleCombo(input, mapping, state) ?: continue
            if (res.consumeEvent) consumeAny = true
            if (res.matchedMapping != null && launchedMapping == null) {
                launchedMapping = res.matchedMapping
                launchDelayMs = res.launchDelayMs
                keysConsumedByCombo.add(mapping.triggerKeyCode)
                keysConsumedByCombo.add(mapping.comboKeyCode)
                // Cancel any pending deferred single-press or long-press on the shared key
                for (other in config.mappings) {
                    if (!other.isCombo &&
                        (other.triggerKeyCode == mapping.triggerKeyCode || other.triggerKeyCode == mapping.comboKeyCode)
                    ) {
                        states[other.id]?.let { otherState ->
                            otherState.deferredSinglePending = false
                            otherState.doublePressReadyOnUp = false
                            otherState.isHolding = false
                            otherState.longPressFired = false
                        }
                        cancelId = other.id
                    }
                }
            }
        }

        // Phase 2: Evaluate single-button mappings
        if (launchedMapping == null) {
            for (mapping in config.mappings) {
                if (!mapping.enabled || !mapping.hasTargetApp || mapping.isCombo) continue
                if (!matchesPrimaryButton(input.keyCode, input.scanCode, mapping)) continue

                val state = states.getOrPut(mapping.id) { MappingState() }
                val sharedWithCombo = isSharedWithAnyCombo(mapping.triggerKeyCode, config)

                val res = when (mapping.triggerMode) {
                    TriggerMode.SINGLE_PRESS -> handleSinglePress(input, mapping, state, sharedWithCombo)
                    TriggerMode.DOUBLE_PRESS -> handleDoublePress(input, mapping, state)
                    TriggerMode.LONG_PRESS -> handleLongPress(input, mapping, state)
                }

                if (res.consumeEvent) consumeAny = true
                if (res.matchedMapping != null && launchedMapping == null) {
                    launchedMapping = res.matchedMapping
                    launchDelayMs = res.launchDelayMs
                }
                if (res.scheduleLongPressMappingId != null) {
                    scheduleId = res.scheduleLongPressMappingId
                    scheduleMs = res.scheduleLongPressMs
                }
                if (res.cancelLongPressMappingId != null) {
                    cancelId = res.cancelLongPressMappingId
                }
            }
        }

        if (input.action == ACTION_UP && input.keyCode > 0) {
            activePressedKeys.remove(input.keyCode)
            keysConsumedByCombo.remove(input.keyCode)
        }

        return TriggerDecision(
            matchedMapping = launchedMapping,
            consumeEvent = consumeAny,
            launchDelayMs = launchDelayMs,
            scheduleLongPressMappingId = scheduleId,
            scheduleLongPressMs = scheduleMs,
            cancelLongPressMappingId = cancelId,
        )
    }

    fun onLongPressTimeout(mappingId: String, nowMs: Long, config: LauncherConfig): ButtonMapping? {
        if (!config.enabled) return null
        val mapping = config.mappings.firstOrNull { it.id == mappingId && it.enabled && it.hasTargetApp }
            ?: return null
        val state = states[mappingId] ?: return null
        if (!state.isHolding || state.longPressFired) return null
        if (keysConsumedByCombo.contains(mapping.triggerKeyCode)) return null
        if (nowMs - lastLaunchTimeMs < launchCooldownMs) return null
        state.longPressFired = true
        lastLaunchTimeMs = nowMs
        return mapping
    }

    private fun isSharedWithAnyCombo(keyCode: Int, config: LauncherConfig): Boolean {
        if (keyCode <= 0) return false
        return config.mappings.any { m ->
            m.enabled && m.hasTargetApp && m.isCombo &&
                (m.triggerKeyCode == keyCode || m.comboKeyCode == keyCode)
        }
    }

    private fun handleSinglePress(
        input: KeyInput,
        mapping: ButtonMapping,
        state: MappingState,
        deferUntilRelease: Boolean,
    ): TriggerDecision {
        val consume = mapping.consumeKeyEvent
        if (deferUntilRelease) {
            return when (input.action) {
                ACTION_DOWN -> {
                    if (input.repeatCount == 0) {
                        state.deferredSinglePending = true
                    }
                    TriggerDecision(consumeEvent = consume)
                }
                ACTION_UP -> {
                    val shouldFire = state.deferredSinglePending &&
                        !keysConsumedByCombo.contains(input.keyCode) &&
                        (input.eventTimeMs - lastLaunchTimeMs) >= launchCooldownMs
                    state.deferredSinglePending = false
                    if (shouldFire) {
                        lastLaunchTimeMs = input.eventTimeMs
                        TriggerDecision(matchedMapping = mapping, consumeEvent = consume)
                    } else {
                        TriggerDecision(consumeEvent = consume)
                    }
                }
                else -> TriggerDecision(consumeEvent = consume)
            }
        }

        if (input.action == ACTION_DOWN && input.repeatCount == 0) {
            val canFire = (input.eventTimeMs - lastLaunchTimeMs) >= launchCooldownMs
            if (canFire) {
                lastLaunchTimeMs = input.eventTimeMs
                return TriggerDecision(matchedMapping = mapping, consumeEvent = consume)
            }
        }
        return TriggerDecision(consumeEvent = consume)
    }

    private fun handleDoublePress(
        input: KeyInput,
        mapping: ButtonMapping,
        state: MappingState,
    ): TriggerDecision {
        val consume = mapping.consumeKeyEvent
        return when (input.action) {
            ACTION_DOWN -> {
                if (input.repeatCount == 0 && !keysConsumedByCombo.contains(input.keyCode)) {
                    val delta = input.eventTimeMs - state.lastTapDownTimeMs
                    if (state.lastTapDownTimeMs > 0L && delta in 1..mapping.doublePressWindowMs) {
                        state.lastTapDownTimeMs = 0L
                        state.doublePressReadyOnUp = true
                    } else {
                        state.lastTapDownTimeMs = input.eventTimeMs
                        state.doublePressReadyOnUp = false
                    }
                }
                TriggerDecision(consumeEvent = consume)
            }
            ACTION_UP -> {
                if (state.doublePressReadyOnUp) {
                    state.doublePressReadyOnUp = false
                    val canFire = !keysConsumedByCombo.contains(input.keyCode) &&
                        (input.eventTimeMs - lastLaunchTimeMs) >= launchCooldownMs
                    if (canFire) {
                        lastLaunchTimeMs = input.eventTimeMs
                        // Fire AFTER key release + short delay so Android's Home/exit transition
                        // from the 2nd tap finishes before our target app launches on top.
                        return TriggerDecision(
                            matchedMapping = mapping,
                            consumeEvent = consume,
                            launchDelayMs = DOUBLE_PRESS_LAUNCH_DELAY_MS,
                        )
                    }
                }
                TriggerDecision(consumeEvent = consume)
            }
            else -> TriggerDecision(consumeEvent = consume)
        }
    }

    private fun handleLongPress(
        input: KeyInput,
        mapping: ButtonMapping,
        state: MappingState,
    ): TriggerDecision {
        val consume = mapping.consumeKeyEvent
        return when (input.action) {
            ACTION_DOWN -> {
                if (input.repeatCount == 0) {
                    state.isHolding = true
                    state.longPressFired = false
                    state.holdStartTimeMs = input.eventTimeMs
                    TriggerDecision(
                        consumeEvent = consume,
                        scheduleLongPressMappingId = mapping.id,
                        scheduleLongPressMs = mapping.longPressMs,
                    )
                } else {
                    TriggerDecision(consumeEvent = consume)
                }
            }
            ACTION_UP -> {
                val heldMs = if (state.isHolding) input.eventTimeMs - state.holdStartTimeMs else 0L
                val shouldFireOnRelease = state.isHolding &&
                    !state.longPressFired &&
                    !keysConsumedByCombo.contains(input.keyCode) &&
                    heldMs >= mapping.longPressMs &&
                    (input.eventTimeMs - lastLaunchTimeMs) >= launchCooldownMs
                if (shouldFireOnRelease) {
                    lastLaunchTimeMs = input.eventTimeMs
                }
                state.isHolding = false
                state.longPressFired = false
                state.holdStartTimeMs = 0L
                TriggerDecision(
                    matchedMapping = if (shouldFireOnRelease) mapping else null,
                    consumeEvent = consume,
                    cancelLongPressMappingId = mapping.id,
                )
            }
            else -> TriggerDecision(consumeEvent = consume)
        }
    }

    private fun handleCombo(
        input: KeyInput,
        mapping: ButtonMapping,
        state: MappingState,
    ): TriggerDecision? {
        val isPrimary = input.keyCode == mapping.triggerKeyCode
        val isSecondary = input.keyCode == mapping.comboKeyCode
        if (!isPrimary && !isSecondary) return null

        val primaryHeld = activePressedKeys.contains(mapping.triggerKeyCode)
        val secondaryHeld = activePressedKeys.contains(mapping.comboKeyCode)

        if (input.action == ACTION_DOWN) {
            if (input.repeatCount == 0 && !state.comboFired && primaryHeld && secondaryHeld) {
                state.comboFired = true
                val canFire = (input.eventTimeMs - lastLaunchTimeMs) >= launchCooldownMs
                if (canFire) {
                    lastLaunchTimeMs = input.eventTimeMs
                    return TriggerDecision(
                        matchedMapping = mapping,
                        consumeEvent = mapping.consumeKeyEvent,
                    )
                }
            }
            // If primary modifier (e.g. GameSir/Mode button 110) is pressed, consume it cleanly when
            // configured so holding it doesn't trigger an unwanted system menu, while keeping
            // normal gameplay buttons (like A/B) unblocked when primary isn't held!
            val consumeModifier = isPrimary &&
                (mapping.triggerKeyCode == 110 || mapping.triggerKeyCode == 3) &&
                mapping.consumeKeyEvent
            return TriggerDecision(
                consumeEvent = (state.comboFired && mapping.consumeKeyEvent) || consumeModifier,
            )
        } else if (input.action == ACTION_UP) {
            val wasFired = state.comboFired
            val otherStillHeld = if (isPrimary) secondaryHeld else primaryHeld
            if (!otherStillHeld) {
                state.comboFired = false
            }
            val consumeModifierUp = isPrimary &&
                (mapping.triggerKeyCode == 110 || mapping.triggerKeyCode == 3) &&
                mapping.consumeKeyEvent
            return TriggerDecision(
                consumeEvent = (wasFired && mapping.consumeKeyEvent) || consumeModifierUp,
            )
        }
        return null
    }

    private fun matchesDeviceFilter(input: KeyInput, config: LauncherConfig): Boolean {
        if (config.pinnedVendorId != 0 && config.pinnedProductId != 0) {
            return input.vendorId == config.pinnedVendorId &&
                input.productId == config.pinnedProductId
        }
        if (config.onlyExternalControllers) {
            return input.isExternalController
        }
        return true
    }

    private fun matchesPrimaryButton(
        keyCode: Int,
        scanCode: Int,
        mapping: ButtonMapping,
    ): Boolean {
        return if (mapping.triggerKeyCode > 0) {
            keyCode == mapping.triggerKeyCode
        } else if (mapping.triggerScanCode > 0) {
            scanCode == mapping.triggerScanCode
        } else {
            false
        }
    }
}
