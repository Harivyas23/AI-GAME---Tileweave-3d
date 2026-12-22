package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.ContextActionKind
import com.example.game.WORLD_SIZE
import com.example.game.WeatherState
import com.example.game.WorldGenerator
import com.example.game.renderTimberlineWorld
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.RiverShallow
import com.example.ui.theme.SignalEmber
import kotlin.math.hypot

@Composable
fun SurvivalGameScreen(viewModel: GameViewModel) {
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val activeServer by viewModel.activeServer.collectAsStateWithLifecycle()
    val serverEvents by viewModel.serverEvents.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    var joyX by remember { mutableFloatStateOf(0f) }
    var joyY by remember { mutableFloatStateOf(0f) }
    var sprinting by remember { mutableStateOf(false) }

    var showCrafting by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    var showRadio by remember { mutableStateOf(false) }
    var showPause by remember { mutableStateOf(false) }

    var renderTick by remember { mutableLongStateOf(0L) }

    BackHandler {
        when {
            showCrafting -> showCrafting = false
            showMap -> showMap = false
            showRadio -> showRadio = false
            hud.buildBlueprint != null -> viewModel.toggleBuildMode(null)
            else -> showPause = !showPause
        }
    }

    // 60 FPS Simulation Loop (pauses cleanly when modal overlays open)
    LaunchedEffect(showPause, showCrafting, showMap, showRadio) {
        var lastNs = 0L
        while (!showPause && !showCrafting && !showMap && !showRadio) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    viewModel.onFrameStep(dt, joyX, joyY, sprinting)
                    renderTick++
                }
                lastNs = frameNs
            }
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            kotlinx.coroutines.delay(2800L)
            viewModel.clearStatus()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PineObsidian)) {
        // 1. Full-Bleed Live 60 FPS Open-World Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read renderTick so Canvas redraws smoothly every frame without recomposing whole HUD
            @Suppress("UNUSED_EXPRESSION")
            renderTick
            renderTimberlineWorld(
                sim = viewModel.sim,
                textMeasurer = textMeasurer,
                localUid = viewModel.currentUserId
            )
        }

        // 2. Top Minimal Tactical HUD (safe from notch / status bar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Compact Vitals Cluster
            Surface(
                color = PineObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HudMiniBar("HP", hud.health, CrimsonFlare)
                    HudMiniBar("FD", hud.hunger, SignalEmber)
                    HudMiniBar("TH", hud.thirst, GlacierCyan)
                    HudMiniBar("WM", hud.warmth, Color(0xFFFB923C))
                    if (hud.insideShelter || hud.nearCampfire || hud.inWater) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (hud.insideShelter) Icon(Icons.Filled.Home, "Sheltered", tint = MeadowSage, modifier = Modifier.size(13.dp))
                            if (hud.nearCampfire) Icon(Icons.Filled.LocalFireDepartment, "Warm", tint = SignalEmber, modifier = Modifier.size(13.dp))
                            if (hud.inWater) Icon(Icons.Filled.WaterDrop, "In river", tint = GlacierCyan, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }

            // Center: Clock, Weather & Shard Indicator
            Surface(
                color = PineObsidian.copy(alpha = 0.72f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(
                            imageVector = when (hud.weather) {
                                WeatherState.CLEAR -> Icons.Filled.WbSunny
                                WeatherState.FOG -> Icons.Filled.Cloud
                                WeatherState.RAIN -> Icons.Filled.WaterDrop
                                WeatherState.STORM -> Icons.Filled.Thunderstorm
                            },
                            contentDescription = hud.weather.displayName,
                            tint = if (hud.weather == WeatherState.STORM) GlacierCyan else SignalEmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${hud.clock}  ${hud.temperatureC}°C",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = activeServer?.let { "${it.mode} • ${hud.remotePlayerCount + 1} ONLINE" }
                            ?: "DAY ${hud.daysSurvived} • ${hud.biome.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (activeServer != null) GlacierCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Right: Radar Mini-Map + Controls
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PineObsidian.copy(alpha = 0.8f))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                        .clickable { showMap = true }
                        .testTag("open_map_button")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                        val sx = size.width / WORLD_SIZE
                        val sy = size.height / WORLD_SIZE
                        WorldGenerator.riverPoints.forEach { pt ->
                            drawCircle(RiverShallow, 1.5f, Offset(pt.x * sx, pt.y * sy))
                        }
                        hud.activeMission?.let { m ->
                            drawCircle(SignalEmber, 3f, Offset(m.targetX * sx, m.targetY * sy))
                        }
                        drawCircle(Color.White, 3.2f, Offset(hud.worldX * sx, hud.worldY * sy))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { showRadio = true },
                        modifier = Modifier
                            .background(PineObsidian.copy(alpha = 0.72f), CircleShape)
                            .testTag("open_radio_button")
                    ) {
                        Icon(Icons.Filled.Radio, contentDescription = "Open radio", tint = GlacierCyan, modifier = Modifier.size(20.dp))
                    }
                    IconButton(
                        onClick = { showPause = true },
                        modifier = Modifier
                            .background(PineObsidian.copy(alpha = 0.72f), CircleShape)
                            .testTag("pause_game_button")
                    ) {
                        Icon(Icons.Filled.Pause, contentDescription = "Pause game", tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // Toast Status Banner
        statusMessage?.let { msg ->
            Surface(
                color = PineObsidian.copy(alpha = 0.88f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 74.dp)
            ) {
                Text(
                    msg,
                    style = MaterialTheme.typography.labelMedium,
                    color = SignalEmber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // Vehicle Telemetry Badge when Driving
        if (hud.driving) {
            Surface(
                color = PineObsidian.copy(alpha = 0.82f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 112.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = MeadowSage, modifier = Modifier.size(18.dp))
                    Text("${hud.vehicleSpeedKmh} KM/H", style = MaterialTheme.typography.labelLarge, color = MeadowSage)
                    Text("FUEL ${hud.fuel}%", style = MaterialTheme.typography.labelMedium, color = SignalEmber)
                    IconButton(onClick = { viewModel.toggleHeadlights() }) {
                        Icon(Icons.Filled.FlashlightOn, "Toggle headlights", tint = if (hud.headlightsOn) SignalEmber else Color.Gray, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Build Ghost Confirm Strip
        hud.buildBlueprint?.let { bp ->
            Surface(
                color = PineObsidian.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 100.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bp.displayName.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hud.buildPreviewValid) MeadowSage else CrimsonFlare
                    )
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.confirmBuildPlacement()
                        },
                        enabled = hud.buildPreviewValid,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("BUILD")
                    }
                    IconButton(onClick = { viewModel.toggleBuildMode(null) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel build")
                    }
                }
            }
        }

        // 3. Bottom Mobile Controls (Joystick left, Action Arc + Weapon Hotbar right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Left: Virtual Analog Joystick
            VirtualJoystick(
                onMove = { dx, dy ->
                    joyX = dx
                    joyY = dy
                }
            )

            // Right: Ergonomic Thumb Controls
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Quick Consumable + Crafting Strip
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickIconPill(Icons.Filled.Healing, "${hud.medkits}", CrimsonFlare, "Use medkit") {
                        viewModel.sim.useQuickConsumable("MED")
                    }
                    QuickIconPill(Icons.Filled.Restaurant, "${hud.meat + hud.berries}", SignalEmber, "Eat food") {
                        viewModel.sim.useQuickConsumable("FOOD")
                    }
                    QuickIconPill(Icons.Filled.WaterDrop, "${hud.waterFlasks}", GlacierCyan, "Drink water") {
                        viewModel.sim.useQuickConsumable("WATER")
                    }
                    QuickIconPill(Icons.Filled.Build, "CRAFT", MeadowSage, "Open crafting") {
                        showCrafting = true
                    }
                }

                // Weapon Hotbar
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    hud.ownedWeapons.forEach { w ->
                        val selected = w == hud.equippedWeapon
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) SignalEmber else PineObsidian.copy(alpha = 0.72f),
                            modifier = Modifier
                                .height(48.dp)
                                .clickable { viewModel.selectWeapon(w) }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                Text(
                                    text = if (w.usesAmmo) "${w.name.take(3)} ${hud.ammo}" else w.name.take(3),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) PineObsidian else MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Primary Action Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (hud.contextPrompt.kind != ContextActionKind.NONE) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.sim.triggerContextAction()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GlacierCyan, contentColor = PineObsidian),
                            shape = CircleShape,
                            modifier = Modifier.height(54.dp).testTag("context_action_button")
                        ) {
                            Text(hud.contextPrompt.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    // Sprint Toggle
                    Surface(
                        shape = CircleShape,
                        color = if (sprinting) MeadowSage else PineObsidian.copy(alpha = 0.78f),
                        modifier = Modifier
                            .size(50.dp)
                            .clickable { sprinting = !sprinting }
                            .testTag("sprint_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.DirectionsRun,
                                contentDescription = "Toggle sprint",
                                tint = if (sprinting) PineObsidian else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Primary Attack / Shoot
                    Surface(
                        shape = CircleShape,
                        color = SignalEmber,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(66.dp)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.sim.triggerAttack()
                            }
                            .testTag("attack_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.GpsFixed,
                                contentDescription = "Attack or shoot",
                                tint = PineObsidian,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        // Downed / Respawn Overlay
        if (!hud.alive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PineObsidian.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = CrimsonFlare, modifier = Modifier.size(48.dp))
                    Text("SURVIVOR DOWN", style = MaterialTheme.typography.displayMedium, color = CrimsonFlare)
                    Button(
                        onClick = { viewModel.sim.respawn() },
                        modifier = Modifier.height(54.dp).testTag("respawn_button")
                    ) {
                        Text("RESPAWN AT WATCHTOWER")
                    }
                }
            }
        }

        // Modals
        if (showCrafting) {
            CraftingOverlay(
                hud = hud,
                canCraft = { viewModel.sim.canCraft(it) },
                onCraft = { viewModel.craftRecipe(it) },
                onSelectBuild = { st ->
                    showCrafting = false
                    viewModel.toggleBuildMode(st)
                },
                onClose = { showCrafting = false }
            )
        }
        if (showMap) {
            WorldMapOverlay(sim = viewModel.sim, onClose = { showMap = false })
        }
        if (showRadio) {
            RadioFeedOverlay(
                serverName = activeServer?.name,
                events = serverEvents,
                onSendMessage = { type, msg -> viewModel.sendRadioMessage(type, msg) },
                onClose = { showRadio = false }
            )
        }
        if (showPause) {
            PauseOverlay(
                serverName = activeServer?.name,
                onResume = { showPause = false },
                onCycleTime = { viewModel.cycleTimeOfDay() },
                onCycleWeather = { viewModel.cycleWeather() },
                onLeaveToLobby = {
                    showPause = false
                    viewModel.returnToLobby()
                }
            )
        }
    }
}

@Composable
private fun HudMiniBar(label: String, value: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.width(22.dp))
        Box(
            modifier = Modifier
                .width(66.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((value / 100f).coerceIn(0f, 1f))
                    .height(6.dp)
                    .background(color, RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun QuickIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    contentDesc: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = PineObsidian.copy(alpha = 0.78f),
        modifier = Modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit
) {
    var knobX by remember { mutableFloatStateOf(0f) }
    var knobY by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .size(124.dp)
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val nx = knobX + dragAmount.x
                        val ny = knobY + dragAmount.y
                        val dist = hypot(nx, ny)
                        if (dist > maxRadius) {
                            knobX = (nx / dist) * maxRadius
                            knobY = (ny / dist) * maxRadius
                        } else {
                            knobX = nx
                            knobY = ny
                        }
                        onMove(knobX / maxRadius, knobY / maxRadius)
                    }
                )
            }
            .testTag("virtual_joystick")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.width * 0.44f
            drawCircle(PineObsidian.copy(alpha = 0.52f), outerR, center)
            drawCircle(Color.White.copy(alpha = 0.25f), outerR, center, style = Stroke(width = 2.dp.toPx()))
            drawCircle(
                SignalEmber.copy(alpha = 0.85f),
                radius = size.width * 0.18f,
                center = Offset(center.x + knobX, center.y + knobY)
            )
        }
    }
}
