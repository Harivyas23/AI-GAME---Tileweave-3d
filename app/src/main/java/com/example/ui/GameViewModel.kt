package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DedicatedServerDoc
import com.example.data.ServerEventDoc
import com.example.data.ServerEventType
import com.example.data.ServerMode
import com.example.data.ServerPlayerDoc
import com.example.data.ServerRegion
import com.example.data.ServerStructureDoc
import com.example.data.SoloShelterDoc
import com.example.data.StructureType
import com.example.data.SurvivalRepository
import com.example.data.SurvivorProfile
import com.example.data.WeaponType
import com.example.data.WeatherPreset
import com.example.engine3d.FrontierGameEngine
import com.example.engine3d.FrontierHudSnapshot
import com.example.engine3d.FrontierWorld
import com.example.game.BuiltStructure
import com.example.game.ContextActionPrompt
import com.example.game.CraftingRecipe
import com.example.game.SurvivalMission
import com.example.game.WeatherState
import com.example.game.WorldBiome
import com.example.game.WorldSimulation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HudSnapshot(
    val health: Int = 100,
    val hunger: Int = 96,
    val thirst: Int = 94,
    val stamina: Int = 100,
    val warmth: Int = 84,
    val alive: Boolean = true,
    val wood: Int = 14,
    val stone: Int = 8,
    val fiber: Int = 8,
    val scrap: Int = 4,
    val meat: Int = 3,
    val waterFlasks: Int = 2,
    val berries: Int = 5,
    val medkits: Int = 1,
    val ammo: Int = 16,
    val fuel: Int = 45,
    val xp: Int = 0,
    val level: Int = 1,
    val daysSurvived: Int = 1,
    val kills: Int = 0,
    val pvpKills: Int = 0,
    val equippedWeapon: WeaponType = WeaponType.AXE,
    val ownedWeapons: List<WeaponType> = listOf(WeaponType.KNIFE, WeaponType.AXE),
    val clock: String = "07:12",
    val weather: WeatherState = WeatherState.CLEAR,
    val temperatureC: Int = 11,
    val biome: WorldBiome = WorldBiome.MEADOW,
    val worldX: Int = 1520,
    val worldY: Int = 1560,
    val driving: Boolean = false,
    val vehicleSpeedKmh: Int = 0,
    val vehicleFuel: Int = 0,
    val headlightsOn: Boolean = true,
    val insideShelter: Boolean = false,
    val nearCampfire: Boolean = false,
    val inWater: Boolean = false,
    val buildBlueprint: StructureType? = null,
    val buildPreviewValid: Boolean = false,
    val contextPrompt: ContextActionPrompt = ContextActionPrompt("", com.example.game.ContextActionKind.NONE),
    val activeMission: SurvivalMission? = null,
    val completedMissionsCount: Int = 0,
    val remotePlayerCount: Int = 0,
    val frameTick: Long = 0L
)

enum class AppScreen { LOBBY, GAME }

class GameViewModel(
    private val repository: SurvivalRepository?,
    val currentUserId: String,
    defaultDisplayName: String,
    val isGuestMode: Boolean = false
) : ViewModel() {

    val sim = WorldSimulation()
    val engine3d = FrontierGameEngine()

    private val _screen = MutableStateFlow(AppScreen.LOBBY)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _profile = MutableStateFlow<SurvivorProfile?>(null)
    val profile: StateFlow<SurvivorProfile?> = _profile.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private val _frontierHud = MutableStateFlow(FrontierHudSnapshot())
    val frontierHud: StateFlow<FrontierHudSnapshot> = _frontierHud.asStateFlow()

    private val _activeServer = MutableStateFlow<DedicatedServerDoc?>(null)
    val activeServer: StateFlow<DedicatedServerDoc?> = _activeServer.asStateFlow()

    private val _serverPlayers = MutableStateFlow<List<ServerPlayerDoc>>(emptyList())
    val serverPlayers: StateFlow<List<ServerPlayerDoc>> = _serverPlayers.asStateFlow()

    private val _serverEvents = MutableStateFlow<List<ServerEventDoc>>(emptyList())
    val serverEvents: StateFlow<List<ServerEventDoc>> = _serverEvents.asStateFlow()

    private val _soloShelters = MutableStateFlow<List<SoloShelterDoc>>(emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var serverPlayersJob: Job? = null
    private var serverStructuresJob: Job? = null
    private var serverEventsJob: Job? = null
    private var presenceSyncJob: Job? = null
    private var autoSaveJob: Job? = null
    private var profileLoadedIntoSim = false
    private var lastProcessedEventId: String? = null
    private var frameCounter = 0L

    val publicServersState: StateFlow<UiState<List<DedicatedServerDoc>>> =
        if (repository == null || isGuestMode) {
            MutableStateFlow<UiState<List<DedicatedServerDoc>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observePublicServers()
                .map<List<DedicatedServerDoc>, UiState<List<DedicatedServerDoc>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing public servers", root)
                    emit(UiState.Error(root.message ?: "Unable to load servers"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = UiState.Loading
                )
        }

    val myServersState: StateFlow<UiState<List<DedicatedServerDoc>>> =
        if (repository == null || isGuestMode) {
            MutableStateFlow<UiState<List<DedicatedServerDoc>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            repository.observeMyServers()
                .map<List<DedicatedServerDoc>, UiState<List<DedicatedServerDoc>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    val root = fsError ?: error
                    Log.w(TAG, "Error observing joined servers", root)
                    emit(UiState.Error(root.message ?: "Unable to load joined shards"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5000L),
                    initialValue = UiState.Loading
                )
        }

    init {
        sim.onMissionCompleted = { mission ->
            showStatus("MISSION COMPLETE: ${mission.title} (+${mission.xpReward} XP)")
            persistProgress()
        }
        sim.onStatusBanner = { msg -> showStatus(msg) }
        sim.onRequestSync = { persistProgress() }
        sim.onPvpHit = { target, dmg ->
            val srv = _activeServer.value
            val repo = repository
            if (srv != null && repo != null && !isGuestMode) {
                viewModelScope.launch {
                    val callsign = _profile.value?.callsign ?: "Ranger"
                    repo.postServerEvent(
                        server = srv,
                        senderName = callsign,
                        eventType = ServerEventType.PVP_HIT,
                        message = "$callsign hit ${target.callsign} for $dmg dmg",
                        targetUid = target.userId,
                        damage = dmg,
                        worldX = target.worldX,
                        worldY = target.worldY
                    )
                }
            }
        }

        engine3d.onMissionCompleted = { mission ->
            showStatus("BOUNTY COMPLETE: ${mission.title} (+$${mission.cashReward})")
            persistProgress()
        }
        engine3d.onStatusBanner = { msg -> showStatus(msg) }
        engine3d.onRequestSync = { persistProgress() }
        engine3d.onPvpHit = { target, dmg ->
            val srv = _activeServer.value
            val repo = repository
            if (srv != null && repo != null && !isGuestMode) {
                viewModelScope.launch {
                    val callsign = _profile.value?.callsign ?: "Outlaw"
                    repo.postServerEvent(
                        server = srv,
                        senderName = callsign,
                        eventType = ServerEventType.PVP_HIT,
                        message = "$callsign shot ${target.callsign} for $dmg dmg",
                        targetUid = target.userId,
                        damage = dmg,
                        worldX = target.worldX,
                        worldY = target.worldY
                    )
                }
            }
        }

        val repo = repository
        if (repo == null || isGuestMode) {
            val guestProfile = SurvivorProfile(
                id = currentUserId,
                userId = currentUserId,
                callsign = defaultDisplayName.ifBlank { "GuestScout" }
            )
            _profile.value = guestProfile
            sim.loadFromProfile(guestProfile)
            engine3d.loadFromProfile(guestProfile)
            profileLoadedIntoSim = true
            publishHudSnapshot()
        } else {
            viewModelScope.launch {
                val initResult = repo.ensureProfile(defaultDisplayName.ifBlank { "Ranger" })
                initResult.onSuccess { p ->
                    _profile.value = p
                    if (!profileLoadedIntoSim) {
                        sim.loadFromProfile(p)
                        engine3d.loadFromProfile(p)
                        profileLoadedIntoSim = true
                        publishHudSnapshot()
                    }
                }.onFailure { err ->
                    showStatus(err.message ?: "Offline mode — cloud sync unavailable")
                }
            }

            viewModelScope.launch {
                repo.observeProfile(currentUserId)
                    .catch { error ->
                        val fsError = unwrapFirestoreError(error)
                        if (fsError == null && error is CancellationException) throw error
                        Log.w(TAG, "Profile stream error", fsError ?: error)
                    }
                    .collect { p ->
                        if (p != null) {
                            _profile.value = p
                            if (!profileLoadedIntoSim) {
                                sim.loadFromProfile(p)
                                engine3d.loadFromProfile(p)
                                profileLoadedIntoSim = true
                                publishHudSnapshot()
                            }
                        }
                    }
            }

            viewModelScope.launch {
                repo.observeSoloShelters(currentUserId)
                    .catch { error ->
                        val fsError = unwrapFirestoreError(error)
                        if (fsError == null && error is CancellationException) throw error
                        Log.w(TAG, "Solo shelters stream error", fsError ?: error)
                    }
                    .collect { list ->
                        _soloShelters.value = list
                        if (_activeServer.value == null) {
                            sim.setStructuresFromCloud(
                                list.map { doc ->
                                    BuiltStructure(
                                        id = doc.id,
                                        type = StructureType.fromRaw(doc.structureType),
                                        x = doc.worldX.toFloat(),
                                        y = doc.worldY.toFloat(),
                                        rotation = doc.rotation.toFloat(),
                                        hp = doc.hp.toInt(),
                                        maxHp = doc.maxHp.toInt(),
                                        ownerId = doc.ownerId
                                    )
                                }
                            )
                        }
                    }
            }
        }
    }

    fun startSoloWorld() {
        detachServerListeners()
        _activeServer.value = null
        sim.activeServerMode = null
        sim.weatherPreset = WeatherPreset.DYNAMIC
        sim.remotePlayers = emptyList()
        engine3d.activeServerMode = null
        engine3d.weatherPreset = WeatherPreset.DYNAMIC
        engine3d.remotePlayers = emptyList()
        sim.setStructuresFromCloud(
            _soloShelters.value.map { doc ->
                BuiltStructure(
                    id = doc.id,
                    type = StructureType.fromRaw(doc.structureType),
                    x = doc.worldX.toFloat(),
                    y = doc.worldY.toFloat(),
                    rotation = doc.rotation.toFloat(),
                    hp = doc.hp.toInt(),
                    maxHp = doc.maxHp.toInt(),
                    ownerId = doc.ownerId
                )
            }
        )
        _screen.value = AppScreen.GAME
        startBackgroundSyncLoops()
        publishHudSnapshot()
    }

    fun joinAndEnterServer(server: DedicatedServerDoc) {
        val repo = repository
        if (repo == null || isGuestMode) {
            showStatus("Sign in with Google to join online multiplayer shards")
            return
        }
        viewModelScope.launch {
            val result = repo.joinServer(server)
            result.onSuccess { updated ->
                enterServerWorld(updated)
            }.onFailure { err ->
                showStatus("Failed to join shard: ${err.message}")
            }
        }
    }

    fun createAndJoinServer(
        name: String,
        region: ServerRegion,
        mode: ServerMode,
        weatherPreset: WeatherPreset,
        maxPlayers: Int,
        isPublic: Boolean
    ) {
        val repo = repository
        if (repo == null || isGuestMode) {
            showStatus("Sign in with Google to create dedicated servers")
            return
        }
        viewModelScope.launch {
            val res = repo.createServer(name, region, mode, weatherPreset, maxPlayers, isPublic)
            res.onSuccess { created ->
                showStatus("Deployed shard: ${created.name}")
                enterServerWorld(created)
            }.onFailure { err ->
                showStatus(err.message ?: "Failed to create server")
            }
        }
    }

    private fun enterServerWorld(server: DedicatedServerDoc) {
        detachServerListeners()
        _activeServer.value = server
        sim.activeServerMode = ServerMode.fromRaw(server.mode)
        sim.weatherPreset = WeatherPreset.fromRaw(server.weatherPreset)
        engine3d.activeServerMode = ServerMode.fromRaw(server.mode)
        engine3d.weatherPreset = WeatherPreset.fromRaw(server.weatherPreset)
        _screen.value = AppScreen.GAME
        attachServerListeners(server)
        startBackgroundSyncLoops()
        publishHudSnapshot()
    }

    fun returnToLobby() {
        persistProgress()
        stopBackgroundSyncLoops()
        _screen.value = AppScreen.LOBBY
    }

    fun leaveActiveServer() {
        val srv = _activeServer.value ?: return
        val repo = repository ?: return
        viewModelScope.launch {
            repo.leaveServer(srv)
            detachServerListeners()
            _activeServer.value = null
            sim.activeServerMode = null
            sim.remotePlayers = emptyList()
            engine3d.activeServerMode = null
            engine3d.remotePlayers = emptyList()
            showStatus("Disconnected from ${srv.name}")
        }
    }

    fun onFrameStep(dt: Float, moveX: Float, moveY: Float, sprinting: Boolean) {
        sim.step(dt, moveX, moveY, sprinting)
        frameCounter++
        // Update Compose HUD smoothly (~15-20 Hz) while Canvas runs full 60 FPS
        if (frameCounter % 3L == 0L) {
            publishHudSnapshot()
        }
    }

    fun selectWeapon(weapon: WeaponType) {
        if (weapon in sim.ownedWeapons) {
            sim.equippedWeapon = weapon
            publishHudSnapshot()
        }
    }

    fun toggleBuildMode(type: StructureType?) {
        sim.buildBlueprint = if (sim.buildBlueprint == type) null else type
        publishHudSnapshot()
    }

    fun confirmBuildPlacement() {
        val bp = sim.buildBlueprint ?: return
        if (!sim.buildPreviewValid) {
            showStatus("Cannot build here — check resources or terrain")
            return
        }
        if (!sim.consumeBuildCost(bp)) {
            showStatus("Not enough resources for ${bp.displayName}")
            return
        }
        val bx = sim.buildPreviewX
        val by = sim.buildPreviewY
        val rot = sim.playerHeading
        val localStruct = BuiltStructure(
            id = "local_${System.currentTimeMillis()}",
            type = bp,
            x = bx,
            y = by,
            rotation = rot,
            hp = bp.maxHp,
            maxHp = bp.maxHp,
            ownerId = currentUserId
        )
        sim.addStructureLocal(localStruct)
        sim.buildBlueprint = null
        publishHudSnapshot()
        showStatus("Built ${bp.displayName}")

        val repo = repository
        if (repo != null && !isGuestMode) {
            val srv = _activeServer.value
            viewModelScope.launch {
                if (srv != null) {
                    repo.saveServerStructure(srv, bp, bx.toDouble(), by.toDouble(), rot.toDouble())
                } else {
                    repo.saveSoloShelter(bp, bx.toDouble(), by.toDouble(), rot.toDouble())
                }
                persistProgress()
            }
        }
    }

    fun craftRecipe(recipe: CraftingRecipe) {
        if (sim.craft(recipe)) {
            publishHudSnapshot()
        } else {
            showStatus("Missing materials for ${recipe.title}")
        }
    }

    fun cycleTimeOfDay() {
        sim.timeOfDayHours = (sim.timeOfDayHours + 4f) % 24f
        showStatus("Time shifted to ${sim.formattedClock()}")
        publishHudSnapshot()
    }

    fun cycleWeather() {
        val values = WeatherState.entries
        val next = values[(values.indexOf(sim.weather) + 1) % values.size]
        sim.weather = next
        sim.weatherTimer = 45f
        showStatus("Weather: ${next.displayName}")
        publishHudSnapshot()
    }

    fun toggleHeadlights() {
        sim.headlightsEnabled = !sim.headlightsEnabled
        publishHudSnapshot()
    }

    fun sendRadioMessage(type: ServerEventType, text: String) {
        val repo = repository
        val srv = _activeServer.value ?: run {
            showStatus("Join a multiplayer server to use Shard Radio")
            return
        }
        if (repo == null || isGuestMode) {
            showStatus("Sign in with Google to use Shard Radio")
            return
        }
        val callsign = _profile.value?.callsign ?: "Ranger"
        viewModelScope.launch {
            val res = repo.postServerEvent(
                server = srv,
                senderName = callsign,
                eventType = type,
                message = text,
                worldX = FrontierWorld.toCloudX(engine3d.playerX),
                worldY = FrontierWorld.toCloudY(engine3d.playerZ)
            )
            res.onFailure { showStatus("Radio send failed") }
        }
    }

    fun updateCallsign(newCallsign: String) {
        val cleaned = newCallsign.trim().take(24)
        if (cleaned.length < 2) {
            showStatus("Callsign must be at least 2 characters")
            return
        }
        val repo = repository
        if (repo == null || isGuestMode) {
            _profile.value = _profile.value?.copy(callsign = cleaned)
            showStatus("Local callsign set to $cleaned")
            return
        }
        viewModelScope.launch {
            val res = repo.updateCallsign(cleaned)
            res.onSuccess {
                showStatus("Callsign updated to $cleaned")
            }.onFailure { err ->
                showStatus(err.message ?: "Callsign update failed")
            }
        }
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    private fun showStatus(msg: String) {
        _statusMessage.value = msg
    }

    fun refreshFrontierHud() {
        _frontierHud.value = engine3d.hudSnapshot()
    }

    fun persistProgress() {
        val base = _profile.value ?: return
        val updated = engine3d.exportToProfile(base, _activeServer.value?.id ?: "")
        _profile.value = updated
        val repo = repository ?: return
        if (isGuestMode) return
        viewModelScope.launch {
            repo.saveProfileProgress(updated)
        }
    }

    private fun attachServerListeners(server: DedicatedServerDoc) {
        val repo = repository ?: return
        if (isGuestMode) return
        serverPlayersJob = viewModelScope.launch {
            repo.observeServerPlayers(server)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Server players stream error", fsError ?: error)
                }
                .collect { players ->
                    _serverPlayers.value = players
                    val others = players.filterNot { it.userId == currentUserId }
                    sim.remotePlayers = others
                    engine3d.remotePlayers = others
                }
        }

        serverStructuresJob = viewModelScope.launch {
            repo.observeServerStructures(server)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Server structures stream error", fsError ?: error)
                }
                .collect { docs ->
                    sim.setStructuresFromCloud(
                        docs.map { doc ->
                            BuiltStructure(
                                id = doc.id,
                                type = StructureType.fromRaw(doc.structureType),
                                x = doc.worldX.toFloat(),
                                y = doc.worldY.toFloat(),
                                rotation = doc.rotation.toFloat(),
                                hp = doc.hp.toInt(),
                                maxHp = doc.maxHp.toInt(),
                                ownerId = doc.ownerId
                            )
                        }
                    )
                }
        }

        serverEventsJob = viewModelScope.launch {
            repo.observeServerEvents(server)
                .catch { error ->
                    val fsError = unwrapFirestoreError(error)
                    if (fsError == null && error is CancellationException) throw error
                    Log.w(TAG, "Server events stream error", fsError ?: error)
                }
                .collect { events ->
                    _serverEvents.value = events
                    val newest = events.firstOrNull() ?: return@collect
                    if (lastProcessedEventId != null && newest.id != lastProcessedEventId) {
                        if (newest.eventType == ServerEventType.PVP_HIT.name &&
                            newest.targetUid == currentUserId &&
                            newest.senderId != currentUserId
                        ) {
                            sim.applyPlayerDamage(newest.damage.toInt(), newest.senderName)
                            engine3d.applyRemoteDamage(newest.damage.toInt(), newest.senderName)
                        } else if (newest.eventType == ServerEventType.COOP_HELP.name && newest.senderId != currentUserId) {
                            showStatus("SOS from ${newest.senderName}: ${newest.message}")
                        }
                    }
                    lastProcessedEventId = newest.id
                }
        }
    }

    private fun startBackgroundSyncLoops() {
        stopBackgroundSyncLoops()
        autoSaveJob = viewModelScope.launch {
            while (true) {
                delay(18_000L)
                persistProgress()
            }
        }
        presenceSyncJob = viewModelScope.launch {
            val repo = repository ?: return@launch
            if (isGuestMode) return@launch
            while (true) {
                val srv = _activeServer.value
                if (srv != null) {
                    repo.syncPlayerPresence(
                        server = srv,
                        callsign = _profile.value?.callsign ?: "Outlaw",
                        worldX = FrontierWorld.toCloudX(engine3d.playerX),
                        worldY = FrontierWorld.toCloudY(engine3d.playerZ),
                        heading = engine3d.playerYaw.toDouble(),
                        health = engine3d.health.toLong(),
                        weapon = when (engine3d.equippedWeapon) {
                            com.example.engine3d.FrontierWeapon.CATTLEMAN -> WeaponType.RIFLE
                            com.example.engine3d.FrontierWeapon.REPEATER -> WeaponType.RIFLE
                            com.example.engine3d.FrontierWeapon.SHOTGUN -> WeaponType.RIFLE
                            com.example.engine3d.FrontierWeapon.BOW -> WeaponType.BOW
                            com.example.engine3d.FrontierWeapon.KNIFE -> WeaponType.KNIFE
                        },
                        driving = engine3d.mountedHorse,
                        alive = engine3d.alive,
                        kills = engine3d.kills.toLong()
                    )
                }
                delay(2_200L)
            }
        }
    }

    private fun stopBackgroundSyncLoops() {
        presenceSyncJob?.cancel()
        presenceSyncJob = null
        autoSaveJob?.cancel()
        autoSaveJob = null
    }

    private fun detachServerListeners() {
        serverPlayersJob?.cancel()
        serverStructuresJob?.cancel()
        serverEventsJob?.cancel()
        serverPlayersJob = null
        serverStructuresJob = null
        serverEventsJob = null
        lastProcessedEventId = null
        _serverPlayers.value = emptyList()
        _serverEvents.value = emptyList()
    }

    private fun publishHudSnapshot() {
        val veh = sim.drivingVehicleId?.let { id -> sim.vehicles.firstOrNull { it.id == id } }
        _hud.value = HudSnapshot(
            health = sim.health.toInt(),
            hunger = sim.hunger.toInt(),
            thirst = sim.thirst.toInt(),
            stamina = sim.stamina.toInt(),
            warmth = sim.warmth.toInt(),
            alive = sim.alive,
            wood = sim.wood,
            stone = sim.stone,
            fiber = sim.fiber,
            scrap = sim.scrap,
            meat = sim.meat,
            waterFlasks = sim.waterFlasks,
            berries = sim.berries,
            medkits = sim.medkits,
            ammo = sim.ammo,
            fuel = sim.fuel,
            xp = sim.xp,
            level = sim.level,
            daysSurvived = sim.daysSurvived,
            kills = sim.kills,
            pvpKills = sim.pvpKills,
            equippedWeapon = sim.equippedWeapon,
            ownedWeapons = sim.ownedWeapons.toList(),
            clock = sim.formattedClock(),
            weather = sim.weather,
            temperatureC = sim.temperatureC.toInt(),
            biome = sim.biomeUnderPlayer(),
            worldX = sim.playerX.toInt(),
            worldY = sim.playerY.toInt(),
            driving = veh != null,
            vehicleSpeedKmh = veh?.let { kotlin.math.abs(it.speed * 0.28f).toInt() } ?: 0,
            vehicleFuel = veh?.fuel?.toInt() ?: 0,
            headlightsOn = sim.headlightsEnabled,
            insideShelter = sim.insideShelter,
            nearCampfire = sim.nearCampfire,
            inWater = sim.inWater,
            buildBlueprint = sim.buildBlueprint,
            buildPreviewValid = sim.buildPreviewValid,
            contextPrompt = sim.contextPrompt,
            activeMission = sim.currentMission(),
            completedMissionsCount = sim.completedMissionIds.size,
            remotePlayerCount = sim.remotePlayers.size,
            frameTick = frameCounter
        )
        _frontierHud.value = engine3d.hudSnapshot()
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    override fun onCleared() {
        super.onCleared()
        stopBackgroundSyncLoops()
        detachServerListeners()
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}
