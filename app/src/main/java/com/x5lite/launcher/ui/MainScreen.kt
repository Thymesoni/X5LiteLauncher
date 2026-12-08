package com.x5lite.launcher.ui

import android.content.Context
import android.graphics.drawable.Drawable
import android.hardware.input.InputManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.x5lite.launcher.controller.ConnectedControllerInfo
import com.x5lite.launcher.controller.ControllerInspector
import com.x5lite.launcher.controller.LiveEventBus
import com.x5lite.launcher.data.ButtonMapping
import com.x5lite.launcher.data.ConfigRepository
import com.x5lite.launcher.data.LauncherConfig
import com.x5lite.launcher.service.ServiceBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val config by ConfigRepository.config.collectAsState()
    val serviceConnected by LiveEventBus.serviceConnected.collectAsState()
    val captureMode by LiveEventBus.captureModeActive.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Home, 1 = System
    var serviceSettingEnabled by remember { mutableStateOf(AppLauncherHelper.isAccessibilityServiceEnabled(context)) }
    var canDrawOverlays by remember { mutableStateOf(AppLauncherHelper.canDrawOverlays(context)) }
    var batteryExempt by remember { mutableStateOf(AppLauncherHelper.isIgnoringBatteryOptimizations(context)) }
    var controllers by remember { mutableStateOf<List<ConnectedControllerInfo>>(emptyList()) }

    var editingDraft by remember { mutableStateOf<ButtonMapping?>(null) }
    var editingIsNew by remember { mutableStateOf(false) }

    var showAppPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }

    fun refreshSystemState() {
        serviceSettingEnabled = AppLauncherHelper.isAccessibilityServiceEnabled(context)
        canDrawOverlays = AppLauncherHelper.canDrawOverlays(context)
        batteryExempt = AppLauncherHelper.isIgnoringBatteryOptimizations(context)
        controllers = ControllerInspector.listInputControllers()
        ServiceBridge.pingService(context)
    }

    // Only notify :listener when physical Detect Capture dialog is actively open
    LaunchedEffect(captureMode) {
        ServiceBridge.sendUiState(
            context = context,
            inspectorActive = false,
            captureActive = captureMode,
        )
    }

    // Auto-update connected controller banner in real time when X5 Lite plugs in or unplugs!
    DisposableEffect(context) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                controllers = ControllerInspector.listInputControllers()
            }
            override fun onInputDeviceRemoved(deviceId: Int) {
                controllers = ControllerInspector.listInputControllers()
            }
            override fun onInputDeviceChanged(deviceId: Int) {
                controllers = ControllerInspector.listInputControllers()
            }
        }
        inputManager?.registerInputDeviceListener(listener, null)
        onDispose { inputManager?.unregisterInputDeviceListener(listener) }
    }

    LaunchedEffect(Unit) {
        refreshSystemState()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> refreshSystemState()
                Lifecycle.Event.ON_STOP -> {
                    LiveEventBus.setCaptureMode(false)
                    ServiceBridge.sendUiState(context, inspectorActive = false, captureActive = false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        LiveEventBus.capturedKey.collect { ev ->
            val currentDraft = editingDraft ?: return@collect
            editingDraft = if (currentDraft.isCombo) {
                // In combo mode, set as second button (or swap if duplicate)
                val first = if (currentDraft.triggerKeyCode > 0 && currentDraft.triggerKeyCode != ev.keyCode) {
                    currentDraft.triggerKeyCode
                } else {
                    KeyEvent.KEYCODE_BUTTON_MODE
                }
                currentDraft.copy(
                    triggerKeyCode = first,
                    triggerScanCode = 0,
                    comboKeyCode = ev.keyCode,
                )
            } else {
                currentDraft.copy(
                    triggerKeyCode = ev.keyCode,
                    triggerScanCode = ev.scanCode,
                    comboKeyCode = 0,
                )
            }
            Toast.makeText(context, "Detected ${ev.keyLabel}", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(showAppPicker) {
        if (showAppPicker && installedApps.isEmpty()) {
            loadingApps = true
            installedApps = withContext(Dispatchers.IO) {
                AppLauncherHelper.loadLaunchableApps(context)
            }
            loadingApps = false
        }
    }

    val isServiceActive = serviceConnected || serviceSettingEnabled
    val connectedController = controllers.firstOrNull { it.isGameSirLikely } ?: controllers.firstOrNull()

    fun iconForPackage(pkg: String): Drawable? {
        if (pkg.isBlank()) return null
        return installedApps.firstOrNull { it.packageName == pkg }?.icon
            ?: runCatching { context.packageManager.getApplicationIcon(pkg) }.getOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(X5Palette.CanvasBg),
    ) {
        // Main Home / System shell
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // Top Header: Yellow "+ Add Mapping" pill + Service health avatar badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(X5Palette.CardYellow)
                        .bounceClickable(pressedScale = 0.93f) {
                            val nextColor = config.mappings.size % X5Palette.CardColors.size
                            val isFirst = config.mappings.isEmpty()
                            editingIsNew = true
                            // New secondary mappings default to safe GameSir + A / B combo!
                            val usedCombos = config.mappings.map { it.comboKeyCode }.toSet()
                            val nextComboSecond = listOf(
                                KeyEvent.KEYCODE_BUTTON_A,
                                KeyEvent.KEYCODE_BUTTON_B,
                                KeyEvent.KEYCODE_BUTTON_X,
                                KeyEvent.KEYCODE_BUTTON_Y,
                            ).firstOrNull { it !in usedCombos } ?: KeyEvent.KEYCODE_BUTTON_A

                            editingDraft = ButtonMapping(
                                id = UUID.randomUUID().toString().take(8),
                                triggerKeyCode = KeyEvent.KEYCODE_BUTTON_MODE,
                                comboKeyCode = if (isFirst) 0 else nextComboSecond,
                                cardColorIndex = nextColor,
                            )
                        }
                        .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(X5Palette.InkBlack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = null,
                            tint = X5Palette.CardYellow,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Add Mapping",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = X5Palette.InkBlack,
                    )
                }

                // Right circular status indicator
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(X5Palette.DarkPill)
                        .bounceClickable(pressedScale = 0.90f) {
                            if (!isServiceActive) AppLauncherHelper.openAccessibilitySettings(context)
                            else refreshSystemState()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.SportsEsports,
                        contentDescription = "Status",
                        tint = if (connectedController != null) X5Palette.CardLime else X5Palette.TextMutedOnDark,
                        modifier = Modifier.size(22.dp),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (isServiceActive) X5Palette.CardLime else X5Palette.CardCoral),
                    )
                }
            }

            // Smooth animated tab transition between Home & System
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    ) { if (forward) it / 6 else -it / 6 } + fadeIn(tween(220))
                    val exit = slideOutHorizontally(tween(180)) { if (forward) -it / 6 else it / 6 } + fadeOut(tween(150))
                    enter togetherWith exit
                },
                modifier = Modifier.weight(1f),
                label = "tab_content",
            ) { tab ->
                if (tab == 0) {
                    MappingsHomeTab(
                        config = config,
                        isServiceActive = isServiceActive,
                        connectedController = connectedController,
                        iconForPackage = ::iconForPackage,
                        onRefreshController = { refreshSystemState() },
                        onOpenAccessibility = { AppLauncherHelper.openAccessibilitySettings(context) },
                        onEditMapping = { mapping ->
                            editingIsNew = false
                            editingDraft = mapping
                        },
                        onToggleMappingEnabled = { mapping ->
                            ConfigRepository.update { cfg ->
                                cfg.copy(
                                    mappings = cfg.mappings.map {
                                        if (it.id == mapping.id) it.copy(enabled = !it.enabled) else it
                                    },
                                )
                            }
                        },
                        onTestLaunch = { mapping ->
                            if (!mapping.hasTargetApp) {
                                editingIsNew = false
                                editingDraft = mapping
                            } else {
                                val res = AppLauncherHelper.launchApp(context, mapping.targetPackage)
                                if (res.isFailure) {
                                    Toast.makeText(
                                        context,
                                        res.exceptionOrNull()?.message ?: "Launch failed",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            }
                        },
                    )
                } else {
                    SettingsTab(
                        config = config,
                        isServiceActive = isServiceActive,
                        canDrawOverlays = canDrawOverlays,
                        batteryExempt = batteryExempt,
                        onOpenAccessibility = { AppLauncherHelper.openAccessibilitySettings(context) },
                        onOpenOverlaySettings = { AppLauncherHelper.openOverlaySettings(context) },
                        onOpenBatterySettings = { AppLauncherHelper.openBatteryOptimizationSettings(context) },
                    )
                }
            }
        }

        // Floating Dark Capsule Bottom Dock (2 clean tabs: Home & System)
        FloatingBottomNavDock(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 44.dp, vertical = 14.dp),
        )

        // Smooth Spring Slide-Up Coral Mapping Editor Sheet
        AnimatedVisibility(
            visible = editingDraft != null,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(180)),
        ) {
            val draft = editingDraft
            if (draft != null) {
                MappingEditorScreen(
                    draft = draft,
                    isNew = editingIsNew,
                    canDelete = !editingIsNew && config.mappings.size > 1,
                    appIcon = iconForPackage(draft.targetPackage),
                    onDraftChange = { editingDraft = it },
                    onPickApp = { showAppPicker = true },
                    onCaptureKey = { LiveEventBus.setCaptureMode(true) },
                    onSave = {
                        ConfigRepository.update { cfg ->
                            // If user turned on USB Auto-Launch for this mapping, turn it off on others
                            // so only one app launches cleanly on plug-in.
                            val base = if (draft.autoLaunchOnUsbAttach) {
                                cfg.mappings.map {
                                    if (it.id == draft.id) it else it.copy(autoLaunchOnUsbAttach = false)
                                }
                            } else {
                                cfg.mappings
                            }.toMutableList()
                            val idx = base.indexOfFirst { it.id == draft.id }
                            if (idx >= 0) base[idx] = draft else base += draft
                            cfg.copy(mappings = base)
                        }
                        editingDraft = null
                        Toast.makeText(context, "Mapping saved", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = {
                        ConfigRepository.update { cfg ->
                            val remaining = cfg.mappings.filterNot { it.id == draft.id }
                            cfg.copy(mappings = remaining.ifEmpty { listOf(ButtonMapping()) })
                        }
                        editingDraft = null
                    },
                    onCancel = { editingDraft = null },
                )
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            apps = installedApps,
            isLoading = loadingApps,
            selectedPackage = editingDraft?.targetPackage.orEmpty(),
            onSelect = { app ->
                editingDraft = editingDraft?.copy(
                    targetPackage = app.packageName,
                    targetAppName = app.label,
                )
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false },
        )
    }

    if (captureMode) {
        AlertDialog(
            onDismissRequest = { LiveEventBus.setCaptureMode(false) },
            containerColor = X5Palette.DarkSurface,
            titleContentColor = X5Palette.TextWhite,
            textContentColor = X5Palette.TextMutedOnDark,
            icon = {
                Icon(
                    Icons.Default.RadioButtonChecked,
                    contentDescription = null,
                    tint = X5Palette.CardCoral,
                )
            },
            title = { Text("Press a Button on X5 Lite", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Press the button you want to detect on your GameSir X5 Lite right now.\n\n" +
                        "Most buttons can also be picked directly on the controller Blueprint without detecting.",
                )
            },
            confirmButton = {
                TextButton(onClick = { LiveEventBus.setCaptureMode(false) }) {
                    Text("Cancel", color = X5Palette.CardYellow, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun MappingsHomeTab(
    config: LauncherConfig,
    isServiceActive: Boolean,
    connectedController: ConnectedControllerInfo?,
    iconForPackage: (String) -> Drawable?,
    onRefreshController: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onEditMapping: (ButtonMapping) -> Unit,
    onToggleMappingEnabled: (ButtonMapping) -> Unit,
    onTestLaunch: (ButtonMapping) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Title row
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Manage Your X5 Lite",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = X5Palette.TextWhite,
                )
                Text(
                    text = "${config.mappings.count { it.enabled && it.hasTargetApp }} active",
                    style = MaterialTheme.typography.labelLarge,
                    color = X5Palette.TextMutedOnDark,
                )
            }
        }

        // Live Connected Controller Pill Banner (replaces Tester tab!)
        item(key = "controller_banner") {
            ConnectedControllerBanner(
                controller = connectedController,
                onRefresh = onRefreshController,
            )
        }

        // Quick Status Strip (Master ON/OFF + Service status)
        item(key = "status_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusStripPill(
                    topText = "Launcher",
                    bottomText = if (config.enabled) "Active" else "Paused",
                    highlighted = config.enabled,
                    onClick = { ConfigRepository.update { it.copy(enabled = !it.enabled) } },
                )
                StatusStripPill(
                    topText = "Service",
                    bottomText = if (isServiceActive) "Running" else "Turn On",
                    highlighted = !isServiceActive,
                    highlightColor = X5Palette.CardCoral,
                    onClick = onOpenAccessibility,
                )
                val usbMapping = config.mappings.firstOrNull { it.enabled && it.autoLaunchOnUsbAttach && it.hasTargetApp }
                StatusStripPill(
                    topText = "USB Plug-In",
                    bottomText = usbMapping?.targetAppName?.take(12) ?: "Off",
                    highlighted = usbMapping != null,
                    highlightColor = X5Palette.CardLime,
                    onClick = {
                        val target = usbMapping ?: config.primaryMapping
                        onEditMapping(target)
                    },
                )
            }
        }

        // Coral callout card if Accessibility Service is off
        if (!isServiceActive) {
            item(key = "service_callout") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .bounceClickable(pressedScale = 0.97f, onClick = onOpenAccessibility),
                    shape = RoundedCornerShape(28.dp),
                    color = X5Palette.CardCoral,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Enable Button\nListener Service",
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(X5Palette.InkBlack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = X5Palette.CardCoral,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Turn on 'X5 Lite Button Launcher' in Android Accessibility Settings so your controller buttons work from anywhere.",
                            style = MaterialTheme.typography.bodySmall,
                            color = X5Palette.InkMutedOnLight,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Tap to open Accessibility Settings",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = X5Palette.InkBlack,
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(X5Palette.CardCoral)
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = "Setup",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = X5Palette.InkBlack,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Stacked Vibrant Mapping Cards
        items(config.mappings, key = { it.id }) { mapping ->
            val cardColor by animateColorAsState(
                targetValue = X5Palette.cardColorFor(mapping.cardColorIndex),
                label = "card_color",
            )
            val appIcon = iconForPackage(mapping.targetPackage)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = tween(260),
                        fadeOutSpec = tween(200),
                        placementSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                    )
                    .bounceClickable(pressedScale = 0.97f) { onEditMapping(mapping) },
                shape = RoundedCornerShape(28.dp),
                color = cardColor,
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .animateContentSize(),
                ) {
                    // Top row: Big App Name + dark circular Test Launch button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = mapping.targetAppName.ifBlank { "Tap to Pick\nTarget App" },
                                fontSize = 21.sp,
                                lineHeight = 25.sp,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(X5Palette.InkBlack)
                                .bounceClickable(pressedScale = 0.86f) { onTestLaunch(mapping) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = "Launch App",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Middle metadata row: Button badge + Press Style + optional USB Auto badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetadataBadge(
                            icon = Icons.Default.SportsEsports,
                            text = ControllerInspector.formatKeyLabel(
                                mapping.triggerKeyCode,
                                mapping.triggerScanCode,
                                mapping.comboKeyCode,
                            ),
                        )
                        MetadataBadge(
                            icon = Icons.Default.TouchApp,
                            text = if (mapping.isCombo) "Combo" else mapping.triggerMode.shortLabel,
                        )
                        if (mapping.autoLaunchOnUsbAttach) {
                            MetadataBadge(
                                icon = Icons.Default.Usb,
                                text = "USB Auto",
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Crisp white inner pill bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                            .background(Color.White)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (appIcon != null) {
                                AppIconImage(
                                    drawable = appIcon,
                                    contentDescription = mapping.targetAppName,
                                    modifier = Modifier.size(30.dp),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(cardColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Default.Apps,
                                        contentDescription = null,
                                        tint = X5Palette.InkBlack,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(X5Palette.InkBlack),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = cardColor,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            Text(
                                text = "Tap card to edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = X5Palette.InkMutedOnLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        val isActive = config.enabled && mapping.enabled && mapping.hasTargetApp
                        val statusBg by animateColorAsState(
                            targetValue = if (isActive) cardColor else Color(0xFFE2E2E6),
                            label = "status_pill_bg",
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(statusBg)
                                .bounceClickable(pressedScale = 0.90f) { onToggleMappingEnabled(mapping) }
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = when {
                                    !mapping.hasTargetApp -> "Pick App"
                                    isActive -> "Active"
                                    else -> "Paused"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = X5Palette.InkBlack,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedControllerBanner(
    controller: ConnectedControllerInfo?,
    onRefresh: () -> Unit,
) {
    val isConnected = controller != null
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_dot")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(X5Palette.DarkSurface)
            .border(
                1.dp,
                if (isConnected) X5Palette.CardLime.copy(alpha = 0.45f) else X5Palette.BorderSubtle,
                RoundedCornerShape(22.dp),
            )
            .bounceClickable(pressedScale = 0.98f, onClick = onRefresh)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) X5Palette.CardLime else X5Palette.DarkPill),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.SportsEsports,
                    contentDescription = null,
                    tint = if (isConnected) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(if (isConnected) pulseAlpha else 1f)
                            .clip(CircleShape)
                            .background(if (isConnected) X5Palette.CardLime else X5Palette.TextMutedOnDark),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isConnected) "Controller Connected" else "No Controller Connected",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isConnected) X5Palette.CardLime else X5Palette.TextMutedOnDark,
                    )
                }
                Text(
                    text = controller?.name ?: "Plug in your GameSir X5 Lite via USB-C",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = X5Palette.TextWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            Icons.Default.Refresh,
            contentDescription = "Refresh",
            tint = X5Palette.TextMutedOnDark,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun StatusStripPill(
    topText: String,
    bottomText: String,
    highlighted: Boolean,
    highlightColor: Color = X5Palette.CardYellow,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (highlighted) highlightColor else X5Palette.DarkPill,
        label = "strip_pill_bg",
    )
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .bounceClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = topText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (highlighted) X5Palette.InkMutedOnLight else X5Palette.TextMutedOnDark,
        )
        Text(
            text = bottomText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) X5Palette.InkBlack else X5Palette.TextWhite,
        )
    }
}

@Composable
private fun MetadataBadge(
    icon: ImageVector,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0x22141416)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = X5Palette.InkBlack,
                modifier = Modifier.size(13.dp),
            )
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = X5Palette.InkBlack,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FloatingBottomNavDock(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(X5Palette.DarkNavDock)
            .border(1.dp, X5Palette.BorderSubtle, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DockIconItem(
            icon = Icons.Default.Home,
            label = "Home",
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            modifier = Modifier.weight(1f),
        )
        DockIconItem(
            icon = Icons.Default.Settings,
            label = "System",
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DockIconItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) X5Palette.CardYellow else X5Palette.DarkSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_bg",
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .bounceClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) X5Palette.InkBlack else X5Palette.TextMutedOnDark,
        )
    }
}
