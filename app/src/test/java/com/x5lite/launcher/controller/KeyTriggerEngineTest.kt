package com.x5lite.launcher.controller

import com.x5lite.launcher.data.ButtonMapping
import com.x5lite.launcher.data.LauncherConfig
import com.x5lite.launcher.data.TriggerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyTriggerEngineTest {

    private fun baseConfig(
        triggerKeyCode: Int = 110,
        triggerScanCode: Int = 0,
        comboKeyCode: Int = 0,
        triggerMode: TriggerMode = TriggerMode.SINGLE_PRESS,
        onlyExternalControllers: Boolean = true,
        pinnedVendorId: Int = 0,
        pinnedProductId: Int = 0,
        extraMappings: List<ButtonMapping> = emptyList(),
    ) = LauncherConfig(
        enabled = true,
        onlyExternalControllers = onlyExternalControllers,
        pinnedVendorId = pinnedVendorId,
        pinnedProductId = pinnedProductId,
        mappings = listOf(
            ButtonMapping(
                id = "primary",
                enabled = true,
                targetPackage = "com.example.frontend",
                targetAppName = "Frontend",
                triggerKeyCode = triggerKeyCode,
                triggerScanCode = triggerScanCode,
                comboKeyCode = comboKeyCode,
                triggerMode = triggerMode,
                longPressMs = 450L,
                doublePressWindowMs = 400L,
                consumeKeyEvent = true,
            ),
        ) + extraMappings,
    )

    private fun key(
        action: Int,
        keyCode: Int = 110,
        scanCode: Int = 316,
        repeatCount: Int = 0,
        timeMs: Long = 1000L,
        vendorId: Int = 0x3537,
        productId: Int = 0x1010,
        isExternalController: Boolean = true,
    ) = KeyInput(
        action = action,
        keyCode = keyCode,
        scanCode = scanCode,
        repeatCount = repeatCount,
        eventTimeMs = timeMs,
        vendorId = vendorId,
        productId = productId,
        isExternalController = isExternalController,
    )

    @Test
    fun fastPath_rejectsUnboundGameplayButtonsImmediately() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(triggerKeyCode = 110)
        engine.configureFastPath(cfg)

        assertTrue(engine.mightMatchRaw(110, 316))
        assertFalse(engine.mightMatchRaw(96, 304)) // BUTTON_A
        assertFalse(engine.mightMatchRaw(97, 305)) // BUTTON_B
        assertFalse(engine.mightMatchRaw(24, 115)) // VOLUME_UP
    }

    @Test
    fun singlePress_launchesOnDownAndConsumesUp() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig()

        val down = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, timeMs = 1000L), cfg)
        assertTrue(down.shouldLaunch)
        assertEquals("com.example.frontend", down.matchedMapping?.targetPackage)
        assertTrue(down.consumeEvent)

        val repeat = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, repeatCount = 1, timeMs = 1100L), cfg)
        assertFalse(repeat.shouldLaunch)
        assertTrue(repeat.consumeEvent)

        val up = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, timeMs = 1150L), cfg)
        assertFalse(up.shouldLaunch)
        assertTrue(up.consumeEvent)
    }

    @Test
    fun singlePress_ignoresBuiltInPhoneKeysWhenExternalOnly() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(onlyExternalControllers = true)

        val decision = engine.onKeyInput(
            key(KeyTriggerEngine.ACTION_DOWN, isExternalController = false, vendorId = 0, productId = 0),
            cfg,
        )
        assertFalse(decision.shouldLaunch)
        assertFalse(decision.consumeEvent)
    }

    @Test
    fun doublePress_launchesOnSecondReleaseWithPostHomeDelay() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(triggerMode = TriggerMode.DOUBLE_PRESS)

        val firstDown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, timeMs = 1000L), cfg)
        assertFalse(firstDown.shouldLaunch)
        val firstUp = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, timeMs = 1050L), cfg)
        assertFalse(firstUp.shouldLaunch)

        // 2nd tap DOWN arms double-press without launching yet (prevents OS Home from closing app)
        val secondDown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, timeMs = 1250L), cfg)
        assertFalse(secondDown.shouldLaunch)

        // 2nd tap UP launches with post-release delay so Android Home transition finishes first
        val secondUp = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, timeMs = 1300L), cfg)
        assertTrue(secondUp.shouldLaunch)
        assertEquals(KeyTriggerEngine.DOUBLE_PRESS_LAUNCH_DELAY_MS, secondUp.launchDelayMs)

        // Third tap should start a new sequence, not immediately launch
        val thirdDown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, timeMs = 1500L), cfg)
        assertFalse(thirdDown.shouldLaunch)
        val thirdUp = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, timeMs = 1540L), cfg)
        assertFalse(thirdUp.shouldLaunch)
    }

    @Test
    fun longPress_schedulesAndFiresOnTimeout() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(triggerMode = TriggerMode.LONG_PRESS)

        val down = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, timeMs = 2000L), cfg)
        assertFalse(down.shouldLaunch)
        assertEquals("primary", down.scheduleLongPressMappingId)
        assertEquals(450L, down.scheduleLongPressMs)

        val fired = engine.onLongPressTimeout("primary", nowMs = 2450L, config = cfg)
        assertNotNull(fired)
        assertEquals("com.example.frontend", fired?.targetPackage)

        val up = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, timeMs = 2600L), cfg)
        assertFalse(up.shouldLaunch)
        assertEquals("primary", up.cancelLongPressMappingId)
    }

    @Test
    fun comboMode_launchesWhenBothButtonsHeld() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(triggerKeyCode = 109, comboKeyCode = 108)

        val first = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 109, timeMs = 3000L), cfg)
        assertFalse(first.shouldLaunch)
        assertFalse(first.consumeEvent)

        val second = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 108, timeMs = 3050L), cfg)
        assertTrue(second.shouldLaunch)
        assertTrue(second.consumeEvent)

        val releaseOne = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, keyCode = 108, timeMs = 3100L), cfg)
        assertFalse(releaseOne.shouldLaunch)
    }

    @Test
    fun multiMapping_routesDistinctButtonsToDistinctApps() {
        val engine = KeyTriggerEngine()
        val secondary = ButtonMapping(
            id = "second",
            enabled = true,
            targetPackage = "com.example.moonlight",
            targetAppName = "Moonlight",
            triggerKeyCode = 109,
            comboKeyCode = 108,
        )
        val cfg = baseConfig(triggerKeyCode = 110, extraMappings = listOf(secondary))
        engine.configureFastPath(cfg)

        assertTrue(engine.mightMatchRaw(110, 0))
        assertTrue(engine.mightMatchRaw(109, 0))
        assertTrue(engine.mightMatchRaw(108, 0))
        assertFalse(engine.mightMatchRaw(96, 0))

        val guide = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 110, timeMs = 1000L), cfg)
        assertEquals("com.example.frontend", guide.matchedMapping?.targetPackage)

        engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 109, timeMs = 2000L), cfg)
        val combo = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 108, timeMs = 2050L), cfg)
        assertEquals("com.example.moonlight", combo.matchedMapping?.targetPackage)
    }

    @Test
    fun rawScanCode_matchesWhenKeyCodeIsUnknown() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(triggerKeyCode = 0, triggerScanCode = 316)
        engine.configureFastPath(cfg)

        assertTrue(engine.mightMatchRaw(0, 316))
        assertFalse(engine.mightMatchRaw(0, 999))

        val decision = engine.onKeyInput(
            key(KeyTriggerEngine.ACTION_DOWN, keyCode = 0, scanCode = 316, timeMs = 4000L),
            cfg,
        )
        assertTrue(decision.shouldLaunch)
    }

    @Test
    fun gamesirPlusA_coexistsWithGamesirSinglePressAndDoesNotBlockNormalA() {
        val engine = KeyTriggerEngine()
        val comboMapping = ButtonMapping(
            id = "combo_ga",
            enabled = true,
            targetPackage = "com.example.moonlight",
            targetAppName = "Moonlight",
            triggerKeyCode = 110, // GameSir (G)
            comboKeyCode = 96, // A
        )
        val cfg = baseConfig(triggerKeyCode = 110, extraMappings = listOf(comboMapping))
        engine.configureFastPath(cfg)

        // 1. Pressing A alone during gameplay must NOT trigger or be consumed!
        val normalADown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 96, timeMs = 1000L), cfg)
        assertFalse(normalADown.shouldLaunch)
        assertFalse(normalADown.consumeEvent)
        val normalAUp = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, keyCode = 96, timeMs = 1050L), cfg)
        assertFalse(normalAUp.shouldLaunch)
        assertFalse(normalAUp.consumeEvent)

        // 2. Holding GameSir + pressing A launches Moonlight and suppresses single-press on release!
        val gDown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 110, timeMs = 2000L), cfg)
        assertFalse(gDown.shouldLaunch) // deferred because G is shared with G+A combo
        assertTrue(gDown.consumeEvent)

        val aDownWithG = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 96, timeMs = 2040L), cfg)
        assertEquals("com.example.moonlight", aDownWithG.matchedMapping?.targetPackage)
        assertTrue(aDownWithG.consumeEvent)

        engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, keyCode = 96, timeMs = 2080L), cfg)
        val gUpAfterCombo = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, keyCode = 110, timeMs = 2100L), cfg)
        assertFalse(gUpAfterCombo.shouldLaunch) // must NOT also fire Frontend!

        // 3. Tapping & releasing GameSir alone launches Frontend cleanly on release!
        val gSoloDown = engine.onKeyInput(key(KeyTriggerEngine.ACTION_DOWN, keyCode = 110, timeMs = 3000L), cfg)
        assertFalse(gSoloDown.shouldLaunch)
        val gSoloUp = engine.onKeyInput(key(KeyTriggerEngine.ACTION_UP, keyCode = 110, timeMs = 3060L), cfg)
        assertEquals("com.example.frontend", gSoloUp.matchedMapping?.targetPackage)
    }

    @Test
    fun pinnedDeviceFilter_rejectsOtherVidPid() {
        val engine = KeyTriggerEngine()
        val cfg = baseConfig(pinnedVendorId = 0x3537, pinnedProductId = 0x1010)

        val wrongDevice = engine.onKeyInput(
            key(KeyTriggerEngine.ACTION_DOWN, vendorId = 0x1111, productId = 0x2222, timeMs = 5000L),
            cfg,
        )
        assertNull(wrongDevice.matchedMapping)

        val rightDevice = engine.onKeyInput(
            key(KeyTriggerEngine.ACTION_DOWN, vendorId = 0x3537, productId = 0x1010, timeMs = 5050L),
            cfg,
        )
        assertNotNull(rightDevice.matchedMapping)
    }
}
