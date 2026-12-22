package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ServerEventDoc
import com.example.data.ServerEventType
import com.example.engine3d.FrontierGLSurface
import com.example.engine3d.FrontierHudSnapshot
import com.example.engine3d.FrontierWeapon
import com.example.engine3d.FrontierWorld
import com.example.engine3d.WORLD_HALF
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.SignalEmber
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun FrontierGameScreen(viewModel: GameViewModel) {
    val hud by viewModel.frontierHud.collectAsStateWithLifecycle()
    val serverEvents by viewModel.serverEvents.collectAsStateWithLifecycle()
    val activeServer by viewModel.activeServer.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var paused by remember { mutableStateOf(false) }
    var showRadio by remember { mutableStateOf(false) }
    var sprinting by remember { mutableStateOf(false) }
    var aiming by remember { mutableStateOf(false) }

    // Poll live 3D engine HUD smoothly (~20 Hz) while OpenGL renders full 60 FPS
    LaunchedEffect(viewModel) {
        while (true) {
            viewModel.refreshFrontierHud()
            delay(50L)
        }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            delay(2800L)
            viewModel.clearStatus()
        }
    }

    LaunchedEffect(sprinting, aiming) {
        viewModel.engine3d.inputSprinting = sprinting
        viewModel.engine3d.inputAiming = aiming
    }

    BackHandler {
        when {
            showRadio -> showRadio = false
            paused -> paused = false
            else -> paused = true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(PineObsidian)) {
        // 1. Real Hardware-Accelerated OpenGL ES 2.0 3D World
        FrontierGLSurface(
            engine = viewModel.engine3d,
            modifier = Modifier.fillMaxSize()
        )

        // 2. Free-look camera drag gesture across viewport
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.engine3d.addLookDelta(
                            deltaYaw = -dragAmount.x * 0.0052f,
                            deltaPitch = -dragAmount.y * 0.0042f
                        )
                    }
                }
        )

        // 3. Dead Eye & Damage Vignettes + Center Reticle + Projected Crimson X Markers
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wPx = constraints.maxWidth.toFloat()
            val hPx = constraints.maxHeight.toFloat()

            if (hud.deadEyeActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.Transparent, SignalEmber.copy(alpha = 0.34f)),
                                radius = wPx * 0.72f
                            )
                        )
                )
            }
            if (hud.damageFlashAlpha > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.Transparent, CrimsonFlare.copy(alpha = hud.damageFlashAlpha * 0.55f)),
                                radius = wPx * 0.68f
                            )
                        )
                )
            }

            // Projected Dead Eye X Markers directly over 3D enemies!
            hud.deadEyeMarkers.forEach { marker ->
                val px = (marker.screenX * wPx).roundToInt() - 20
                val py = (marker.screenY * hPx).roundToInt() - 20
                Text(
                    text = "✕",
                    color = CrimsonFlare,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.offset { IntOffset(px, py) }
                )
            }

            // Center Crosshair Reticle
            Canvas(modifier = Modifier.align(Alignment.Center).size(36.dp)) {
                val c = center
                val col = if (hud.deadEyeActive) CrimsonFlare else Color.White.copy(alpha = 0.85f)
                drawCircle(color = col, radius = 2.6f, center = c)
                drawCircle(color = col.copy(alpha = 0.55f), radius = if (aiming) 8f else 12f, center = c, style = Stroke(1.6f))
                if (hud.hitMarkerAlpha > 0.05f) {
                    val hm = CrimsonFlare.copy(alpha = hud.hitMarkerAlpha)
                    val s = 6f; val e = 13f
                    drawLine(hm, Offset(c.x - e, c.y - e), Offset(c.x - s, c.y - s), 3f, StrokeCap.Round)
                    drawLine(hm, Offset(c.x + e, c.y - e), Offset(c.x + s, c.y - s), 3f, StrokeCap.Round)
                    drawLine(hm, Offset(c.x - e, c.y + e), Offset(c.x - s, c.y + s), 3f, StrokeCap.Round)
                    drawLine(hm, Offset(c.x + e, c.y + e), Offset(c.x + s, c.y + s), 3f, StrokeCap.Round)
                }
            }
        }

        // 4. Top Cinematic Frontier Strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Biome, Clock, Cash, Bounty
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PineObsidian.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = hud.biome.displayName.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalEmber,
                                maxLines = 1
                            )
                            Text(
                                text = "${hud.clock} • ${hud.weather.displayName} • $${hud.cash}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        if (hud.bounty > 0) {
                            Surface(color = CrimsonFlare, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "WANTED $${hud.bounty}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (activeServer != null) {
                        Surface(shape = CircleShape, color = PineObsidian.copy(alpha = 0.74f)) {
                            IconButton(
                                onClick = { showRadio = true },
                                modifier = Modifier.size(48.dp).testTag("radio_button")
                            ) {
                                Icon(Icons.Filled.Forum, contentDescription = "Posse radio", tint = GlacierCyan)
                            }
                        }
                    }
                    Surface(shape = CircleShape, color = PineObsidian.copy(alpha = 0.74f)) {
                        IconButton(
                            onClick = { paused = true },
                            modifier = Modifier.size(48.dp).testTag("pause_button")
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause game", tint = Color.White)
                        }
                    }
                }
            }

            // Active Mission Objective Pill
            hud.activeMission?.let { mission ->
                val dist = hypot(mission.x - hud.x, mission.z - hud.z).toInt()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PineObsidian.copy(alpha = 0.66f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(SignalEmber))
                        Text(
                            text = "${mission.title} (${dist}m) — ${mission.objective}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Target health bar when engaging an outlaw/animal
            hud.nearbyTargetName?.let { tName ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = PineObsidian.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).width(160.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(tName, style = MaterialTheme.typography.labelSmall, color = Color.White)
                        LinearProgressIndicator(
                            progress = { hud.nearbyTargetHpRatio.coerceIn(0f, 1f) },
                            color = CrimsonFlare,
                            trackColor = Color.DarkGray,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }
            }

            // Status toast banner
            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SignalEmber.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = PineObsidian,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // 5. Bottom Left: RDR2 Circular Radar + Vitals + Virtual Movement Joystick
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RdrMiniMap(hud = hud)
                // Compact 3 core vitals chips
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CoreBadge(Icons.Filled.Favorite, hud.health, CrimsonFlare)
                    CoreBadge(Icons.Filled.DirectionsRun, if (hud.mounted) hud.horseStamina else hud.stamina, MeadowSage)
                    CoreBadge(Icons.Filled.RemoveRedEye, hud.deadEye, SignalEmber)
                }
            }

            VirtualJoystick(
                onMove = { mx, my ->
                    viewModel.engine3d.inputMoveX = mx
                    viewModel.engine3d.inputMoveY = my
                }
            )
        }

        // 6. Bottom Right: Weapon Bar + RDR2 Action Thumb Cluster
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Quick weapon switcher
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FrontierWeapon.entries.forEach { w ->
                    val selected = w == hud.equippedWeapon
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) SignalEmber else PineObsidian.copy(alpha = 0.72f),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { viewModel.engine3d.selectWeapon(w) }
                            .testTag("weapon_${w.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (w.usesAmmo && selected) "${w.shortName} ${hud.ammo}" else w.shortName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) PineObsidian else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionCircle(
                    label = if (hud.mounted) "DISMOUNT" else "HORSE",
                    icon = Icons.Filled.Pets,
                    active = hud.mounted,
                    accent = SignalEmber,
                    tag = "horse_button",
                    onClick = { viewModel.engine3d.toggleMount() }
                )
                ActionCircle(
                    label = if (sprinting) "GALLOP" else "SPUR",
                    icon = Icons.Filled.DirectionsRun,
                    active = sprinting,
                    accent = MeadowSage,
                    tag = "sprint_button",
                    onClick = { sprinting = !sprinting }
                )
                ActionCircle(
                    label = "TONIC (${hud.tonics})",
                    icon = Icons.Filled.LocalDrink,
                    active = hud.nearCampfire,
                    accent = GlacierCyan,
                    tag = "tonic_button",
                    onClick = { viewModel.engine3d.useTonic() }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ActionCircle(
                    label = if (aiming) "ZOOM" else "AIM",
                    icon = Icons.Filled.GpsFixed,
                    active = aiming,
                    accent = GlacierCyan,
                    tag = "aim_button",
                    onClick = { aiming = !aiming }
                )
                // DEAD EYE Slow-Motion Button
                Surface(
                    shape = CircleShape,
                    color = if (hud.deadEyeActive) CrimsonFlare else PineObsidian.copy(alpha = 0.85f),
                    modifier = Modifier
                        .size(58.dp)
                        .border(2.dp, if (hud.deadEyeActive) SignalEmber else SignalEmber.copy(alpha = 0.7f), CircleShape)
                        .clickable { viewModel.engine3d.toggleDeadEye() }
                        .testTag("dead_eye_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.RemoveRedEye, contentDescription = "Dead Eye slow motion", tint = if (hud.deadEyeActive) Color.White else SignalEmber, modifier = Modifier.size(22.dp))
                        Text(
                            text = if (hud.deadEyeActive && hud.markedCount > 0) "x${hud.markedCount}" else "EYE",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                // Primary FIRE Button
                Surface(
                    shape = CircleShape,
                    color = CrimsonFlare,
                    modifier = Modifier
                        .size(72.dp)
                        .border(2.5.dp, SignalEmber, CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures {
                                viewModel.engine3d.requestFire()
                            }
                        }
                        .testTag("fire_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = "Fire weapon", tint = Color.White, modifier = Modifier.size(28.dp))
                        Text("FIRE", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Black)
                    }
                }
            }
        }

        // 7. Downed / Respawn Overlay
        if (!hud.alive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PineObsidian.copy(alpha = 0.84f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("DEAD", style = MaterialTheme.typography.displayLarge, color = CrimsonFlare)
                    Text("Bounties cleared at Timberline clinic.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                    Button(
                        onClick = { viewModel.engine3d.respawn() },
                        modifier = Modifier.height(52.dp).testTag("respawn_button")
                    ) {
                        Text("RESPAWN AT CAMP", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 8. Pause Overlay
        if (paused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PineObsidian.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.padding(24.dp).width(310.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("TIMBERLINE 1899", style = MaterialTheme.typography.headlineMedium, color = SignalEmber)
                        Text(
                            "Rank ${hud.level} • Kills ${hud.kills} • Honor ${hud.honor}% • $${hud.cash}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.engine3d.cycleTimeOfDay() },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("+4 HRS")
                            }
                            OutlinedButton(
                                onClick = { viewModel.engine3d.cycleWeather() },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text("WEATHER")
                            }
                        }
                        Button(
                            onClick = { paused = false },
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_button")
                        ) {
                            Text("RESUME RIDE")
                        }
                        OutlinedButton(
                            onClick = {
                                paused = false
                                viewModel.returnToLobby()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonFlare),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("exit_to_lobby_button")
                        ) {
                            Text("SAVE & RETURN TO LOBBY")
                        }
                    }
                }
            }
        }

        // 9. Online Posse Radio Sheet
        if (showRadio) {
            PosseRadioOverlay(
                events = serverEvents,
                onSend = { text ->
                    viewModel.sendRadioMessage(ServerEventType.CHAT, text)
                },
                onClose = { showRadio = false }
            )
        }
    }
}

@Composable
private fun RdrMiniMap(hud: FrontierHudSnapshot) {
    val mapRadius = 46.dp
    Surface(
        shape = CircleShape,
        color = Color(0xFF1A1410).copy(alpha = 0.88f),
        modifier = Modifier
            .size(mapRadius * 2)
            .border(2.5.dp, Color(0xFF9C7B4A), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            val c = center
            val r = size.minDimension * 0.5f
            val scale = r / (WORLD_HALF * 0.65f)

            fun toMap(wx: Float, wz: Float): Offset {
                val dx = (wx - hud.x) * scale
                val dz = (wz - hud.z) * scale
                return Offset(c.x + dx, c.y + dz)
            }

            // Copper Creek river polyline
            val riverPath = Path()
            for (z in -140..140 step 14) {
                val p = toMap(FrontierWorld.riverCenterX(z.toFloat()), z.toFloat())
                if (z == -140) riverPath.moveTo(p.x, p.y) else riverPath.lineTo(p.x, p.y)
            }
            drawPath(riverPath, color = GlacierCyan.copy(alpha = 0.6f), style = Stroke(5f))

            // Main road cross
            drawLine(Color(0xFF7B6148), toMap(0f, -72f), toMap(0f, 62f), strokeWidth = 3.5f)
            drawLine(Color(0xFF7B6148), toMap(-82f, 12f), toMap(55f, 12f), strokeWidth = 3f)

            // Buildings
            for (b in FrontierWorld.buildings) {
                val p = toMap(b.x, b.z)
                if (hypot(p.x - c.x, p.y - c.y) < r - 4f) {
                    drawRect(Color(0xFFB59A72), topLeft = Offset(p.x - 3f, p.y - 3f), size = Size(6f, 6f))
                }
            }

            // Gold mission waypoint pinned to edge of radar
            hud.activeMission?.let { m ->
                val raw = toMap(m.x, m.z)
                val dx = raw.x - c.x
                val dy = raw.y - c.y
                val d = hypot(dx, dy).coerceAtLeast(0.01f)
                val clamped = if (d > r - 6f) Offset(c.x + dx / d * (r - 6f), c.y + dy / d * (r - 6f)) else raw
                drawCircle(SignalEmber, radius = 5.5f, center = clamped)
            }

            // Player directional chevron at center
            val fx = -sin(hud.yaw)
            val fz = -cos(hud.yaw)
            val rx = cos(hud.yaw)
            val rz = -sin(hud.yaw)
            val arrow = Path().apply {
                moveTo(c.x + fx * 8f, c.y + fz * 8f)
                lineTo(c.x - fx * 5f + rx * 5f, c.y - fz * 5f + rz * 5f)
                lineTo(c.x - fx * 5f - rx * 5f, c.y - fz * 5f - rz * 5f)
                close()
            }
            drawPath(arrow, color = Color.White)
        }
    }
}

@Composable
private fun CoreBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: Int,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = PineObsidian.copy(alpha = 0.78f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
            Text("$value", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun VirtualJoystick(onMove: (Float, Float) -> Unit) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxPx = 42f

    Box(
        modifier = Modifier
            .size(106.dp)
            .clip(CircleShape)
            .background(PineObsidian.copy(alpha = 0.45f))
            .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    }
                ) { change, dragAmount ->
                    change.consume()
                    val next = knob + dragAmount
                    val dist = hypot(next.x, next.y)
                    knob = if (dist > maxPx) next * (maxPx / dist) else next
                    onMove((knob.x / maxPx).coerceIn(-1f, 1f), (-knob.y / maxPx).coerceIn(-1f, 1f))
                }
            }
            .testTag("movement_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(44.dp)
                .clip(CircleShape)
                .background(SignalEmber.copy(alpha = 0.78f))
                .border(1.5.dp, Color.White, CircleShape)
        )
    }
}

@Composable
private fun ActionCircle(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (active) accent else PineObsidian.copy(alpha = 0.78f),
        modifier = Modifier
            .size(50.dp)
            .border(1.5.dp, if (active) Color.White else accent.copy(alpha = 0.75f), CircleShape)
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) PineObsidian else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label.take(5),
                style = MaterialTheme.typography.labelSmall,
                color = if (active) PineObsidian else Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PosseRadioOverlay(
    events: List<ServerEventDoc>,
    onSend: (String) -> Unit,
    onClose: () -> Unit
) {
    var draft by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(20.dp).fillMaxWidth().height(380.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("POSSE TELEGRAPH", style = MaterialTheme.typography.titleLarge, color = SignalEmber)
                    TextButton(onClick = onClose) { Text("CLOSE") }
                }
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(events.take(20), key = { it.id }) { ev ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "${ev.senderName}: ${ev.message}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 120) draft = it },
                        placeholder = { Text("Send message...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSend(draft.trim())
                                draft = ""
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SignalEmber)
                    }
                }
            }
        }
    }
}
