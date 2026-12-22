package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ServerEventDoc
import com.example.data.ServerEventType
import com.example.data.ServerMode
import com.example.data.StructureType
import com.example.game.CRAFTING_RECIPES
import com.example.game.CraftingRecipe
import com.example.game.WORLD_SIZE
import com.example.game.WorldGenerator
import com.example.game.WorldSimulation
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.ForestFloorDeep
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.RiverShallow
import com.example.ui.theme.SignalEmber

@Composable
fun CraftingOverlay(
    hud: HudSnapshot,
    canCraft: (CraftingRecipe) -> Boolean,
    onCraft: (CraftingRecipe) -> Unit,
    onSelectBuild: (StructureType) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian.copy(alpha = 0.78f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("CRAFT & BUILD", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_craft_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close crafting")
                    }
                }
                Text(
                    "Wood ${hud.wood} • Stone ${hud.stone} • Fiber ${hud.fiber} • Scrap ${hud.scrap} • Meat ${hud.meat} • Berries ${hud.berries}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SignalEmber
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        Text("SHELTER BLUEPRINTS", style = MaterialTheme.typography.labelMedium, color = GlacierCyan)
                    }
                    items(StructureType.entries) { st ->
                        val affordable = hud.wood >= st.woodCost && hud.stone >= st.stoneCost &&
                            hud.scrap >= st.scrapCost && hud.fiber >= st.fiberCost
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(st.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        buildList {
                                            if (st.woodCost > 0) add("${st.woodCost} Wood")
                                            if (st.stoneCost > 0) add("${st.stoneCost} Stone")
                                            if (st.fiberCost > 0) add("${st.fiberCost} Fiber")
                                            if (st.scrapCost > 0) add("${st.scrapCost} Scrap")
                                        }.joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { onSelectBuild(st) },
                                    enabled = affordable,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PLACE")
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("GEAR & PROVISIONS", style = MaterialTheme.typography.labelMedium, color = MeadowSage)
                    }
                    items(CRAFTING_RECIPES) { recipe ->
                        val craftable = canCraft(recipe)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(recipe.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        recipe.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        buildList {
                                            if (recipe.wood > 0) add("${recipe.wood}W")
                                            if (recipe.stone > 0) add("${recipe.stone}S")
                                            if (recipe.fiber > 0) add("${recipe.fiber}F")
                                            if (recipe.scrap > 0) add("${recipe.scrap}Sc")
                                            if (recipe.meat > 0) add("${recipe.meat}M")
                                            if (recipe.berries > 0) add("${recipe.berries}B")
                                        }.joinToString(" "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalEmber
                                    )
                                }
                                Button(
                                    onClick = { onCraft(recipe) },
                                    enabled = craftable,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("CRAFT")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WorldMapOverlay(
    sim: WorldSimulation,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian.copy(alpha = 0.85f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TACTICAL TOPO MAP", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_map_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close map")
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .background(ForestFloorDeep, RoundedCornerShape(12.dp))
                ) {
                    val sx = size.width / WORLD_SIZE
                    val sy = size.height / WORLD_SIZE
                    val riverPath = Path()
                    WorldGenerator.riverPoints.forEachIndexed { idx, pt ->
                        if (idx == 0) riverPath.moveTo(pt.x * sx, pt.y * sy)
                        else riverPath.lineTo(pt.x * sx, pt.y * sy)
                    }
                    drawPath(riverPath, RiverShallow, style = Stroke(width = 12f, cap = StrokeCap.Round))
                    WorldGenerator.roads.forEach { r ->
                        drawLine(Color(0xFF9C8466), Offset(r.x1 * sx, r.y1 * sy), Offset(r.x2 * sx, r.y2 * sy), strokeWidth = 3f)
                    }
                    WorldGenerator.buildings.forEach { b ->
                        drawRect(Color(0xFFD6D3D1), Offset((b.x - 45f) * sx, (b.y - 45f) * sy), Size(90f * sx, 90f * sy))
                    }
                    sim.structures.forEach { s ->
                        drawCircle(SignalEmber, 4.5f, Offset(s.x * sx, s.y * sy))
                    }
                    sim.vehicles.forEach { v ->
                        drawCircle(MeadowSage, 5f, Offset(v.x * sx, v.y * sy))
                    }
                    sim.remotePlayers.forEach { rp ->
                        val c = if (sim.activeServerMode == ServerMode.PVP) CrimsonFlare else GlacierCyan
                        drawCircle(c, 5.5f, Offset(rp.worldX.toFloat() * sx, rp.worldY.toFloat() * sy))
                    }
                    sim.currentMission()?.let { m ->
                        drawCircle(SignalEmber.copy(alpha = 0.35f), 11f, Offset(m.targetX * sx, m.targetY * sy))
                        drawCircle(SignalEmber, 4.5f, Offset(m.targetX * sx, m.targetY * sy))
                    }
                    // Player marker
                    drawCircle(Color.White, 6.5f, Offset(sim.playerX * sx, sim.playerY * sy))
                }
                Text(
                    "White: You • Ember: Mission/Shelter • Green: 4x4/ATV • Cyan/Red: Survivors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun RadioFeedOverlay(
    serverName: String?,
    events: List<ServerEventDoc>,
    onSendMessage: (ServerEventType, String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler { onClose() }
    var draft by remember { mutableStateOf("") }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian.copy(alpha = 0.8f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth().heightIn(max = 500.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(serverName ?: "SOLO RADIO", style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close radio") }
                }
                if (serverName == null) {
                    Text(
                        "Join a dedicated multiplayer server from the Lobby to communicate with squadmates and receive PvP alerts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(events, key = { it.id }) { ev ->
                            val type = ServerEventType.fromRaw(ev.eventType)
                            val c = when (type) {
                                ServerEventType.PVP_HIT -> CrimsonFlare
                                ServerEventType.COOP_HELP -> SignalEmber
                                else -> GlacierCyan
                            }
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                    Text("[${type.label}] ${ev.senderName}", style = MaterialTheme.typography.labelSmall, color = c, fontWeight = FontWeight.Bold)
                                    Text(ev.message, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { if (it.length <= 140) draft = it },
                            placeholder = { Text("Radio squad...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(ServerEventType.CHAT, draft)
                                draft = ""
                            }
                        }) {
                            Icon(Icons.Filled.Send, contentDescription = "Send radio message", tint = SignalEmber)
                        }
                    }
                    OutlinedButton(
                        onClick = { onSendMessage(ServerEventType.COOP_HELP, "Need backup at my coordinates!") },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Sos, contentDescription = null, tint = SignalEmber)
                        Spacer(Modifier.width(6.dp))
                        Text("BROADCAST SOS BEACON", color = SignalEmber)
                    }
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    serverName: String?,
    onResume: () -> Unit,
    onCycleTime: () -> Unit,
    onCycleWeather: () -> Unit,
    onLeaveToLobby: () -> Unit
) {
    BackHandler { onResume() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PineObsidian.copy(alpha = 0.8f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("EXPEDITION PAUSED", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (serverName != null) "Connected to shard: $serverName" else "Solo Wilderness Session (Cloud Auto-Save)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_button")) {
                    Text("RESUME EXPEDITION")
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onCycleTime, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("+4 HRS")
                    }
                    OutlinedButton(onClick = onCycleWeather, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WEATHER")
                    }
                }
                OutlinedButton(
                    onClick = onLeaveToLobby,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("return_lobby_button")
                ) {
                    Text("SAVE & RETURN TO LOBBY", color = SignalEmber)
                }
            }
        }
    }
}
