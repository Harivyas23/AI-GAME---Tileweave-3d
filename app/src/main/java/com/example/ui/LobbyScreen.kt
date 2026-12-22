package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Backpack
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DedicatedServerDoc
import com.example.data.ServerMode
import com.example.data.ServerRegion
import com.example.data.WeaponType
import com.example.data.WeatherPreset
import com.example.data.signOut
import com.example.game.SURVIVAL_MISSIONS
import com.example.ui.theme.CrimsonFlare
import com.example.ui.theme.GlacierCyan
import com.example.ui.theme.MeadowSage
import com.example.ui.theme.PineObsidian
import com.example.ui.theme.SignalEmber

private enum class LobbyTab(val label: String) {
    PLAY("Play"),
    SERVERS("Servers"),
    GEAR("Gear"),
    PROFILE("Profile")
}

@Composable
fun LobbyScreen(
    viewModel: GameViewModel,
    onSignedOut: () -> Unit
) {
    var currentTab by remember { mutableStateOf(LobbyTab.PLAY) }
    var showCreateServer by remember { mutableStateOf(false) }

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val hud by viewModel.hud.collectAsStateWithLifecycle()
    val publicServersState by viewModel.publicServersState.collectAsStateWithLifecycle()
    val myServersState by viewModel.myServersState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatus()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (currentTab == LobbyTab.SERVERS && !viewModel.isGuestMode) {
                FloatingActionButton(
                    onClick = { showCreateServer = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("create_server_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Create dedicated server")
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                windowInsets = WindowInsets.navigationBars
            ) {
                LobbyTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val icon = when (tab) {
                        LobbyTab.PLAY -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
                        LobbyTab.SERVERS -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
                        LobbyTab.GEAR -> if (selected) Icons.Filled.Backpack else Icons.Outlined.Backpack
                        LobbyTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
                    }
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
            ) {
                when (currentTab) {
                    LobbyTab.PLAY -> PlayTab(
                        profileCallsign = profile?.callsign ?: "Ranger",
                        isGuestMode = viewModel.isGuestMode,
                        hud = hud,
                        onStartSolo = { viewModel.startSoloWorld() },
                        onOpenServers = { currentTab = LobbyTab.SERVERS },
                        onSwitchToGoogle = onSignedOut
                    )
                    LobbyTab.SERVERS -> ServersTab(
                        isGuestMode = viewModel.isGuestMode,
                        publicState = publicServersState,
                        myState = myServersState,
                        onJoinServer = { viewModel.joinAndEnterServer(it) },
                        onCreateClick = { showCreateServer = true },
                        onSwitchToGoogle = onSignedOut
                    )
                    LobbyTab.GEAR -> GearTab(
                        hud = hud,
                        onEquipWeapon = { viewModel.selectWeapon(it) }
                    )
                    LobbyTab.PROFILE -> ProfileTab(
                        callsign = profile?.callsign ?: "Ranger",
                        isGuestMode = viewModel.isGuestMode,
                        hud = hud,
                        onUpdateCallsign = { viewModel.updateCallsign(it) },
                        onSignedOut = onSignedOut
                    )
                }
            }
        }
    }

    if (showCreateServer) {
        CreateServerDialog(
            onDismiss = { showCreateServer = false },
            onConfirm = { name, region, mode, weather, maxPlayers, isPublic ->
                showCreateServer = false
                viewModel.createAndJoinServer(name, region, mode, weather, maxPlayers, isPublic)
            }
        )
    }
}

@Composable
private fun PlayTab(
    profileCallsign: String,
    isGuestMode: Boolean,
    hud: HudSnapshot,
    onStartSolo: () -> Unit,
    onOpenServers: () -> Unit,
    onSwitchToGoogle: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isGuestMode) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("TEMP GUEST MODE", style = MaterialTheme.typography.labelMedium, color = SignalEmber)
                            Text("Solo play active. Sign in with Google for cloud saves & servers.", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(onClick = onSwitchToGoogle) {
                            Text("SIGN IN", color = SignalEmber, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TIMBERLINE",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Welcome back, $profileCallsign • Rank ${hud.level}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Filled.Terrain,
                            contentDescription = null,
                            tint = SignalEmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "DAY ${hud.daysSurvived}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Hero Expedition Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_frontier_sunset),
                        contentDescription = "Timberline 1899 frontier town at sunset",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, PineObsidian.copy(alpha = 0.88f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SignalEmber
                        ) {
                            Text(
                                text = "FRONTIER 1899 • REAL-TIME 3D",
                                style = MaterialTheme.typography.labelSmall,
                                color = PineObsidian,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "TIMBERLINE TERRITORY",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ride your horse across red-rock mesas, Copper Creek, outlaw hideouts & golden sunset gunfights.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Primary Deploy Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onStartSolo,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("deploy_solo_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("RIDE FRONTIER", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onOpenServers,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("browse_servers_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = GlacierCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("ONLINE POSSES", style = MaterialTheme.typography.labelLarge, color = GlacierCyan)
                }
            }
        }

        // Vitals Snapshot
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("SURVIVOR STATUS", style = MaterialTheme.typography.titleLarge)
                    VitalRow("Health", hud.health, MeadowSage, Icons.Filled.Shield)
                    VitalRow("Hunger", hud.hunger, SignalEmber, Icons.Filled.LocalFireDepartment)
                    VitalRow("Hydration", hud.thirst, GlacierCyan, Icons.Filled.WaterDrop)
                }
            }
        }

        // Active Mission Card
        hud.activeMission?.let { mission ->
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "ACTIVE MISSION (${hud.completedMissionsCount}/${SURVIVAL_MISSIONS.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalEmber
                            )
                            Text(mission.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                mission.objective,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "+${mission.xpReward} XP",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalEmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VitalRow(
    label: String,
    value: Int,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(74.dp))
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
        )
        Text(
            "$value%",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.width(38.dp)
        )
    }
}

@Composable
private fun ServersTab(
    isGuestMode: Boolean,
    publicState: UiState<List<DedicatedServerDoc>>,
    myState: UiState<List<DedicatedServerDoc>>,
    onJoinServer: (DedicatedServerDoc) -> Unit,
    onCreateClick: () -> Unit,
    onSwitchToGoogle: () -> Unit
) {
    var modeFilter by remember { mutableStateOf<ServerMode?>(null) }

    val mergedServers = remember(publicState, myState, modeFilter) {
        val pub = (publicState as? UiState.Success)?.data ?: emptyList()
        val mine = (myState as? UiState.Success)?.data ?: emptyList()
        (pub + mine).distinctBy { it.id }
            .filter { modeFilter == null || it.mode == modeFilter?.name }
            .sortedByDescending { it.playerCount }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isGuestMode) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ONLINE SHARDS REQUIRE GOOGLE SIGN-IN", style = MaterialTheme.typography.titleLarge, color = SignalEmber)
                        Text(
                            "You are playing in local Guest Mode. Sign in with Google to browse dedicated servers, build shared shelters, and play Co-op or PvP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = onSwitchToGoogle, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("RETURN TO GOOGLE SIGN-IN")
                        }
                    }
                }
            }
        }
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.img_server_storm),
                        contentDescription = "Multiplayer storm valley outpost",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, PineObsidian.copy(alpha = 0.9f))))
                    )
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp)
                    ) {
                        Text("DEDICATED SHARDS", style = MaterialTheme.typography.displayMedium)
                        Text(
                            "Live cloud-synced Co-op shelters, PvP combat & shared survival worlds.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = modeFilter == null,
                        onClick = { modeFilter = null },
                        label = { Text("ALL") }
                    )
                }
                ServerMode.entries.forEach { mode ->
                    item {
                        FilterChip(
                            selected = modeFilter == mode,
                            onClick = { modeFilter = if (modeFilter == mode) null else mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        when (publicState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Could not load shards: ${publicState.message}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (mergedServers.isEmpty()) {
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Cloud, contentDescription = null, tint = GlacierCyan, modifier = Modifier.size(36.dp))
                                Text("No Active Shards Yet", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "Launch the first dedicated Co-op or PvP wilderness server for your squad.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onCreateClick, modifier = Modifier.testTag("empty_create_server_button")) {
                                    Text("CREATE SHARD")
                                }
                            }
                        }
                    }
                } else {
                    items(mergedServers, key = { it.id }) { srv ->
                        ServerRowCard(server = srv, onJoin = { onJoinServer(srv) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerRowCard(
    server: DedicatedServerDoc,
    onJoin: () -> Unit
) {
    val mode = ServerMode.fromRaw(server.mode)
    val region = ServerRegion.fromRaw(server.region)
    val modeColor = when (mode) {
        ServerMode.COOP -> MeadowSage
        ServerMode.PVP -> CrimsonFlare
        ServerMode.HARDCORE -> SignalEmber
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        if (server.visibility == "PUBLIC") Icons.Filled.Public else Icons.Filled.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        server.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = modeColor.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = modeColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        "${region.label} • ${region.basePingMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${server.playerCount}/${server.maxPlayers}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GlacierCyan
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Button(
                onClick = onJoin,
                modifier = Modifier.height(48.dp).testTag("join_server_${server.id}")
            ) {
                Text("JOIN", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun GearTab(
    hud: HudSnapshot,
    onEquipWeapon: (WeaponType) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("ARSENAL & STOCKPILE", style = MaterialTheme.typography.displayMedium)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("RESOURCES", style = MaterialTheme.typography.titleLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatChip("WOOD", hud.wood.toString())
                        StatChip("STONE", hud.stone.toString())
                        StatChip("FIBER", hud.fiber.toString())
                        StatChip("SCRAP", hud.scrap.toString())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatChip("MEAT", hud.meat.toString())
                        StatChip("FLASKS", hud.waterFlasks.toString())
                        StatChip("AMMO", hud.ammo.toString())
                        StatChip("FUEL", hud.fuel.toString())
                    }
                }
            }
        }
        item {
            Text("WEAPONS", style = MaterialTheme.typography.titleLarge)
        }
        items(WeaponType.entries) { weapon ->
            val owned = weapon in hud.ownedWeapons
            val equipped = weapon == hud.equippedWeapon
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (equipped) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (equipped) 1.5.dp else 0.dp,
                        color = if (equipped) SignalEmber else Color.Transparent,
                        shape = MaterialTheme.shapes.medium
                    )
                    .clickable(enabled = owned) { onEquipWeapon(weapon) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(weapon.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "DMG ${weapon.damage} • RNG ${weapon.range.toInt()}m" +
                                if (weapon.usesAmmo) " • AMMO" else " • HARVEST x${weapon.harvestBonus}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = when {
                            equipped -> "EQUIPPED"
                            owned -> "EQUIP"
                            else -> "CRAFT"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (equipped) SignalEmber else if (owned) MeadowSage else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Text("SURVIVAL MISSIONS", style = MaterialTheme.typography.titleLarge)
        }
        items(SURVIVAL_MISSIONS) { m ->
            val done = hud.activeMission?.id != m.id && hud.completedMissionsCount > SURVIVAL_MISSIONS.indexOf(m)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (done) MeadowSage else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.title, style = MaterialTheme.typography.titleMedium)
                        Text(m.objective, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("+${m.xpReward} XP", style = MaterialTheme.typography.labelSmall, color = SignalEmber)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProfileTab(
    callsign: String,
    isGuestMode: Boolean,
    hud: HudSnapshot,
    onUpdateCallsign: (String) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var draftCallsign by remember(callsign) { mutableStateOf(callsign) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("SURVIVOR DOSSIER", style = MaterialTheme.typography.displayMedium)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draftCallsign,
                        onValueChange = { if (it.length <= 24) draftCallsign = it },
                        label = { Text("Survivor Callsign") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("callsign_input")
                    )
                    Button(
                        onClick = { onUpdateCallsign(draftCallsign) },
                        enabled = draftCallsign.trim().length >= 2 && draftCallsign.trim() != callsign,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_callsign_button")
                    ) {
                        Text("UPDATE CALLSIGN")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("FIELD RECORD", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatChip("RANK", hud.level.toString())
                        StatChip("DAYS", hud.daysSurvived.toString())
                        StatChip("HUNTED", hud.kills.toString())
                        StatChip("PVP", hud.pvpKills.toString())
                    }
                }
            }
        }
        item {
            if (isGuestMode) {
                Button(
                    onClick = onSignedOut,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("guest_sign_in_button")
                ) {
                    Text("SIGN IN WITH GOOGLE", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = {
                        signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_out_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonFlare)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("SIGN OUT", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun CreateServerDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, ServerRegion, ServerMode, WeatherPreset, Int, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("Cascade Outpost") }
    var region by remember { mutableStateOf(ServerRegion.NA_WEST) }
    var mode by remember { mutableStateOf(ServerMode.COOP) }
    var weather by remember { mutableStateOf(WeatherPreset.DYNAMIC) }
    var maxPlayers by remember { mutableIntStateOf(16) }
    var isPublic by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Deploy Dedicated Shard", style = MaterialTheme.typography.headlineMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Shard Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("server_name_input")
                )
                Text("Mode", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServerMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Text("Region", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ServerRegion.entries) { r ->
                        FilterChip(
                            selected = region == r,
                            onClick = { region = r },
                            label = { Text(r.label) }
                        )
                    }
                }
                Text("Weather", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WeatherPreset.entries) { wp ->
                        FilterChip(
                            selected = weather == wp,
                            onClick = { weather = wp },
                            label = { Text(wp.label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Public Server Browser")
                    Switch(checked = isPublic, onCheckedChange = { isPublic = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, region, mode, weather, maxPlayers, isPublic) },
                enabled = name.trim().length >= 3,
                modifier = Modifier.testTag("confirm_create_server")
            ) {
                Text("DEPLOY")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
