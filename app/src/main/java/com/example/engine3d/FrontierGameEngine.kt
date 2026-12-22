package com.example.engine3d

import com.example.data.ServerMode
import com.example.data.ServerPlayerDoc
import com.example.data.SurvivorProfile
import com.example.data.WeaponType
import com.example.data.WeatherPreset
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class FrontierHudSnapshot(
    val health: Int = 100,
    val stamina: Int = 100,
    val deadEye: Int = 100,
    val horseStamina: Int = 100,
    val hunger: Int = 96,
    val thirst: Int = 94,
    val warmth: Int = 88,
    val honor: Int = 62,
    val bounty: Int = 0,
    val cash: Int = 120,
    val xp: Int = 0,
    val level: Int = 1,
    val daysSurvived: Int = 1,
    val kills: Int = 0,
    val ammo: Int = 42,
    val tonics: Int = 3,
    val provisions: Int = 4,
    val equippedWeapon: FrontierWeapon = FrontierWeapon.CATTLEMAN,
    val mounted: Boolean = true,
    val speedKmh: Int = 0,
    val weather: FrontierWeather = FrontierWeather.GOLDEN_CLEAR,
    val clock: String = "17:36",
    val biome: FrontierBiome = FrontierBiome.TOWN,
    val x: Float = 0f,
    val z: Float = 24f,
    val yaw: Float = 0f,
    val activeMission: FrontierMission? = null,
    val completedMissionsCount: Int = 0,
    val deadEyeActive: Boolean = false,
    val markedCount: Int = 0,
    val deadEyeMarkers: List<DeadEyeMarkerScreen> = emptyList(),
    val hitMarkerAlpha: Float = 0f,
    val damageFlashAlpha: Float = 0f,
    val alive: Boolean = true,
    val remoteCount: Int = 0,
    val nearCampfire: Boolean = false,
    val nearbyTargetName: String? = null,
    val nearbyTargetHpRatio: Float = 0f
)

data class FrontierRenderFrame(
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val playerYaw: Float,
    val moveSpeed: Float,
    val walkPhase: Float,
    val mounted: Boolean,
    val horseYaw: Float,
    val horseX: Float,
    val horseY: Float,
    val horseZ: Float,
    val equippedWeapon: FrontierWeapon,
    val muzzleFlash: Float,
    val recoilKick: Float,
    val camX: Float,
    val camY: Float,
    val camZ: Float,
    val camYaw: Float,
    val camPitch: Float,
    val camFov: Float,
    val shakeX: Float,
    val shakeY: Float,
    val timeOfDayHours: Float,
    val weather: FrontierWeather,
    val lightningFlash: Float,
    val deadEyeBlend: Float,
    val npcs: List<FrontierNpc>,
    val tracers: List<BulletTracer3D>,
    val particles: List<Particle3D>,
    val remotePlayers: List<ServerPlayerDoc>,
    val activeCampfirePos: Triple<Float, Float, Float>?,
    val animClock: Float,
    val missionX: Float?,
    val missionZ: Float?
)

class FrontierGameEngine {

    private val lock = Any()
    private val rng = Random(1899L)

    // Player physical state (Right-handed Y-up; yaw=0 faces -Z North down Main Street)
    var playerX = 0f
    var playerZ = 24f
    var playerY = FrontierWorld.elevationAt(playerX, playerZ)
    var playerYaw = 0f
    var camPitch = -0.10f
    var camFov = 58f
    var moveSpeed = 0f
    var walkPhase = 0f

    // Parked horse location when dismounted
    var mountedHorse = true
    var horseX = 0f
    var horseZ = 24f
    var horseYaw = 0f
    var horseStamina = 100f

    // Survival & Western RPG vitals
    var health = 100f
    var stamina = 100f
    var deadEye = 100f
    var hunger = 96f
    var thirst = 94f
    var warmth = 88f
    var honor = 64
    var bounty = 0
    var cash = 120
    var xp = 0
    var level = 1
    var daysSurvived = 1
    var kills = 0
    var ammo = 48
    var tonics = 3
    var provisions = 4
    var alive = true

    var equippedWeapon = FrontierWeapon.CATTLEMAN
    var activeServerMode: ServerMode? = null
    var weatherPreset: WeatherPreset = WeatherPreset.DYNAMIC

    // Dead Eye & Combat
    var deadEyeActive = false
    private var deadEyeBlend = 0f
    private var fireCooldown = 0f
    private var muzzleFlash = 0f
    private var recoilKick = 0f
    private var screenShake = 0f
    private var hitMarkerAlpha = 0f
    private var damageFlashAlpha = 0f
    private var lastHitNpcId: Int = -1
    private var lastHitNpcTimer: Float = 0f

    // Environment
    var timeOfDayHours = 17.6f // Dramatic RDR2 golden sunset overlooking Timberline!
    var weather = FrontierWeather.GOLDEN_CLEAR
    private var weatherTimer = 55f
    private var lightningFlash = 0f
    private var animClock = 0f

    // World entities
    private val npcs = mutableListOf<FrontierNpc>()
    private val tracers = mutableListOf<BulletTracer3D>()
    private val particles = mutableListOf<Particle3D>()
    var remotePlayers: List<ServerPlayerDoc> = emptyList()
    val completedMissionIds = mutableSetOf<String>()

    // Pending input from Compose UI (written on UI thread, consumed on GL thread)
    @Volatile var inputMoveX = 0f
    @Volatile var inputMoveY = 0f
    @Volatile var inputSprinting = false
    @Volatile var inputAiming = false
    @Volatile private var pendingLookYaw = 0f
    @Volatile private var pendingLookPitch = 0f
    @Volatile private var pendingFire = false

    // Screen-projected Dead Eye markers updated by GL Renderer
    @Volatile var projectedDeadEyeMarkers: List<DeadEyeMarkerScreen> = emptyList()

    // Cached camera coordinates updated every step so firing matches reticle 100%
    private var lastCamX = 0f
    private var lastCamY = 4f
    private var lastCamZ = 30f

    // Callbacks
    var onStatusBanner: ((String) -> Unit)? = null
    var onMissionCompleted: ((FrontierMission) -> Unit)? = null
    var onRequestSync: (() -> Unit)? = null
    var onPvpHit: ((ServerPlayerDoc, Int) -> Unit)? = null

    private var saveNoticeCooldown = 0f

    init {
        npcs.addAll(FrontierWorld.initialNpcs())
    }

    fun addLookDelta(deltaYaw: Float, deltaPitch: Float) {
        synchronized(lock) {
            pendingLookYaw += deltaYaw
            pendingLookPitch += deltaPitch
        }
    }

    fun requestFire() {
        pendingFire = true
    }

    fun selectWeapon(weapon: FrontierWeapon) {
        synchronized(lock) {
            equippedWeapon = weapon
            onStatusBanner?.invoke("${weapon.displayName} drawn")
        }
    }

    fun toggleMount() {
        synchronized(lock) {
            if (!alive) return
            if (mountedHorse) {
                mountedHorse = false
                horseX = playerX
                horseZ = playerZ
                horseYaw = playerYaw
                playerX += cos(playerYaw) * 1.6f
                playerZ -= sin(playerYaw) * 1.6f
                onStatusBanner?.invoke("Dismounted horse")
            } else {
                val dist = hypot(playerX - horseX, playerZ - horseZ)
                if (dist > 14f) {
                    // Whistle brings your horse galloping beside you!
                    horseX = playerX - sin(playerYaw) * 2.4f
                    horseZ = playerZ - cos(playerYaw) * 2.4f
                    horseYaw = playerYaw
                }
                mountedHorse = true
                playerX = horseX
                playerZ = horseZ
                onStatusBanner?.invoke("Mounted Missouri Fox Trotter")
            }
        }
    }

    fun toggleDeadEye() {
        synchronized(lock) {
            if (!alive) return
            if (deadEyeActive) {
                val marked = npcs.filter { it.alive && it.deadEyeMarked }
                if (marked.isNotEmpty()) {
                    fireDeadEyeChain(marked)
                }
                deadEyeActive = false
                npcs.indices.forEach { npcs[it] = npcs[it].copy(deadEyeMarked = false) }
            } else if (deadEye >= 14f) {
                deadEyeActive = true
                onStatusBanner?.invoke("DEAD EYE — Sweep targets & FIRE")
            } else {
                onStatusBanner?.invoke("Dead Eye depleted — drink tonic or fight")
            }
        }
    }

    fun useTonic() {
        synchronized(lock) {
            if (!alive) return
            if (tonics > 0) {
                tonics--
                health = (health + 55f).coerceAtMost(100f)
                deadEye = (deadEye + 60f).coerceAtMost(100f)
                stamina = (stamina + 40f).coerceAtMost(100f)
                onStatusBanner?.invoke("Miracle Tonic used (+HP +Dead Eye)")
            } else if (provisions > 0) {
                provisions--
                hunger = (hunger + 45f).coerceAtMost(100f)
                thirst = (thirst + 45f).coerceAtMost(100f)
                health = (health + 22f).coerceAtMost(100f)
                onStatusBanner?.invoke("Camp Provisions consumed")
            } else {
                onStatusBanner?.invoke("Out of tonics & provisions")
            }
        }
    }

    fun respawn() {
        synchronized(lock) {
            alive = true
            health = 100f
            stamina = 100f
            deadEye = 100f
            hunger = 90f
            thirst = 90f
            warmth = 88f
            playerX = 0f
            playerZ = 24f
            playerY = FrontierWorld.elevationAt(playerX, playerZ)
            playerYaw = 0f
            camPitch = -0.10f
            mountedHorse = true
            horseX = playerX
            horseZ = playerZ
            horseYaw = 0f
            deadEyeActive = false
            bounty = (bounty - 15).coerceAtLeast(0)
            onStatusBanner?.invoke("Respawned at Timberline camp")
            onRequestSync?.invoke()
        }
    }

    fun cycleTimeOfDay() {
        synchronized(lock) {
            timeOfDayHours = (timeOfDayHours + 4f) % 24f
            onStatusBanner?.invoke("Time shifted to ${formattedClock()}")
        }
    }

    fun cycleWeather() {
        synchronized(lock) {
            val all = FrontierWeather.entries
            weather = all[(all.indexOf(weather) + 1) % all.size]
            weatherTimer = 50f
            onStatusBanner?.invoke("Weather: ${weather.displayName}")
        }
    }

    fun currentMission(): FrontierMission? =
        FRONTIER_MISSIONS.firstOrNull { it.id !in completedMissionIds }

    fun formattedClock(): String {
        val h = timeOfDayHours.toInt() % 24
        val m = ((timeOfDayHours - timeOfDayHours.toInt()) * 60f).toInt().coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    fun loadFromProfile(p: SurvivorProfile) {
        synchronized(lock) {
            val hasCustomPos = p.worldX > 10.0 && p.worldY > 10.0
            if (hasCustomPos) {
                playerX = FrontierWorld.fromCloudX(p.worldX)
                playerZ = FrontierWorld.fromCloudZ(p.worldY)
            } else {
                playerX = 0f
                playerZ = 24f
            }
            playerY = FrontierWorld.elevationAt(playerX, playerZ)
            horseX = playerX
            horseZ = playerZ
            health = p.health.toFloat().coerceIn(20f, 100f)
            hunger = p.hunger.toFloat().coerceIn(10f, 100f)
            thirst = p.thirst.toFloat().coerceIn(10f, 100f)
            stamina = p.stamina.toFloat().coerceIn(15f, 100f)
            warmth = p.warmth.toFloat().coerceIn(15f, 100f)
            xp = p.xp.toInt()
            level = p.level.toInt().coerceAtLeast(1)
            daysSurvived = p.daysSurvived.toInt().coerceAtLeast(1)
            kills = p.kills.toInt()
            ammo = p.ammo.toInt().coerceAtLeast(24)
            tonics = p.medkits.toInt().coerceAtLeast(2)
            provisions = p.meat.toInt().coerceAtLeast(3)
            cash = (80 + kills * 20).coerceAtLeast(120)
            alive = health > 0f
        }
    }

    fun exportToProfile(base: SurvivorProfile, activeServerId: String): SurvivorProfile {
        synchronized(lock) {
            return base.copy(
                worldX = FrontierWorld.toCloudX(playerX),
                worldY = FrontierWorld.toCloudY(playerZ),
                health = health.toLong().coerceIn(0L, 100L),
                hunger = hunger.toLong().coerceIn(0L, 100L),
                thirst = thirst.toLong().coerceIn(0L, 100L),
                stamina = stamina.toLong().coerceIn(0L, 100L),
                warmth = warmth.toLong().coerceIn(0L, 100L),
                xp = xp.toLong(),
                level = level.toLong(),
                daysSurvived = daysSurvived.toLong(),
                kills = kills.toLong(),
                ammo = ammo.toLong(),
                medkits = tonics.toLong(),
                meat = provisions.toLong(),
                activeServerId = activeServerId,
                equippedWeapon = when (equippedWeapon) {
                    FrontierWeapon.CATTLEMAN -> WeaponType.RIFLE.name
                    FrontierWeapon.REPEATER -> WeaponType.RIFLE.name
                    FrontierWeapon.SHOTGUN -> WeaponType.RIFLE.name
                    FrontierWeapon.BOW -> WeaponType.BOW.name
                    FrontierWeapon.KNIFE -> WeaponType.KNIFE.name
                }
            )
        }
    }

    fun applyRemoteDamage(dmg: Int, attackerName: String) {
        synchronized(lock) {
            if (!alive) return
            health = (health - dmg).coerceAtLeast(0f)
            damageFlashAlpha = 0.85f
            screenShake = (screenShake + 0.35f).coerceAtMost(0.9f)
            if (health <= 0f) {
                alive = false
                deadEyeActive = false
                onStatusBanner?.invoke("Downed by $attackerName!")
            } else {
                onStatusBanner?.invoke("Hit by $attackerName (-$dmg HP)")
            }
        }
    }

    fun step(rawDt: Float): FrontierRenderFrame {
        val realDt = rawDt.coerceIn(0.001f, 0.05f)
        synchronized(lock) {
            animClock += realDt

            // Consume free-look deltas (always responsive even in Dead Eye!)
            playerYaw = FrontierWorld.normalizeAngle(playerYaw + pendingLookYaw)
            camPitch = (camPitch + pendingLookPitch).coerceIn(-0.62f, 0.42f)
            pendingLookYaw = 0f
            pendingLookPitch = 0f

            // Dead Eye slow motion time dilation
            if (deadEyeActive && alive) {
                deadEye = (deadEye - realDt * 12.5f).coerceAtLeast(0f)
                deadEyeBlend = (deadEyeBlend + realDt * 5.2f).coerceAtMost(1f)
                if (deadEye <= 0.1f) {
                    val marked = npcs.filter { it.alive && it.deadEyeMarked }
                    if (marked.isNotEmpty()) fireDeadEyeChain(marked)
                    deadEyeActive = false
                    npcs.indices.forEach { npcs[it] = npcs[it].copy(deadEyeMarked = false) }
                }
            } else {
                deadEyeBlend = (deadEyeBlend - realDt * 4.5f).coerceAtLeast(0f)
                if (alive) {
                    deadEye = (deadEye + realDt * 2.4f).coerceAtMost(100f)
                }
            }

            val timeScale = if (deadEyeActive) 0.28f else 1f
            val dt = realDt * timeScale

            // Update timers
            fireCooldown = (fireCooldown - realDt).coerceAtLeast(0f)
            muzzleFlash = (muzzleFlash - realDt * 14f).coerceAtLeast(0f)
            recoilKick = (recoilKick - realDt * 6.5f).coerceAtLeast(0f)
            screenShake = (screenShake - realDt * 2.8f).coerceAtLeast(0f)
            hitMarkerAlpha = (hitMarkerAlpha - realDt * 3.8f).coerceAtLeast(0f)
            damageFlashAlpha = (damageFlashAlpha - realDt * 2.5f).coerceAtLeast(0f)
            lastHitNpcTimer = (lastHitNpcTimer - realDt).coerceAtLeast(0f)
            lightningFlash = (lightningFlash - realDt * 3.8f).coerceAtLeast(0f)
            saveNoticeCooldown = (saveNoticeCooldown - realDt).coerceAtLeast(0f)

            // Dynamic Day/Night & Weather
            val prevHour = timeOfDayHours
            timeOfDayHours = (timeOfDayHours + dt * 0.045f) % 24f
            if (timeOfDayHours < prevHour) daysSurvived++

            if (weatherPreset == WeatherPreset.STORM) {
                weather = FrontierWeather.THUNDERSTORM
            } else {
                weatherTimer -= dt
                if (weatherTimer <= 0f) {
                    val all = FrontierWeather.entries
                    weather = all[rng.nextInt(all.size)]
                    weatherTimer = 42f + rng.nextFloat() * 35f
                }
            }
            if (weather == FrontierWeather.THUNDERSTORM && rng.nextFloat() < dt * 0.22f) {
                lightningFlash = 0.85f
            }

            // Camera geometry (computed first so reticle raycast matches crosshair precisely)
            val targetFov = when {
                deadEyeActive -> 40f
                inputAiming -> equippedWeapon.zoomFov
                inputSprinting && mountedHorse -> 66f
                else -> 58f
            }
            camFov += (targetFov - camFov) * (realDt * 8f).coerceAtMost(1f)

            val fwdX = -sin(playerYaw)
            val fwdZ = -cos(playerYaw)
            val rightX = cos(playerYaw)
            val rightZ = -sin(playerYaw)

            // Player movement & collision
            if (alive) {
                val mx = inputMoveX.coerceIn(-1f, 1f)
                val my = inputMoveY.coerceIn(-1f, 1f)
                val mag = hypot(mx, my).coerceAtMost(1f)
                val moveDirX = rightX * mx + fwdX * my
                val moveDirZ = rightZ * mx + fwdZ * my

                val wantsSprint = inputSprinting && mag > 0.2f
                val maxSpeed = when {
                    mountedHorse && wantsSprint && horseStamina > 5f -> 16.5f
                    mountedHorse -> 11.2f
                    wantsSprint && stamina > 5f -> 8.2f
                    else -> 5.4f
                }

                if (mag > 0.05f) {
                    val speed = maxSpeed * mag
                    val nextX = (playerX + moveDirX * speed * dt).coerceIn(-WORLD_HALF + 8f, WORLD_HALF - 8f)
                    val nextZ = (playerZ + moveDirZ * speed * dt).coerceIn(-WORLD_HALF + 8f, WORLD_HALF - 8f)
                    if (!collidesWithBuilding(nextX, playerZ)) playerX = nextX
                    if (!collidesWithBuilding(playerX, nextZ)) playerZ = nextZ
                    moveSpeed = speed
                    walkPhase += dt * speed * (if (mountedHorse) 1.05f else 1.7f)

                    if (mountedHorse) {
                        horseX = playerX
                        horseZ = playerZ
                        horseYaw = atan2(-moveDirX, -moveDirZ)
                        if (wantsSprint) horseStamina = (horseStamina - dt * 11f).coerceAtLeast(0f)
                        else horseStamina = (horseStamina + dt * 6f).coerceAtMost(100f)

                        // Hoof dust trail!
                        if (rng.nextFloat() < dt * (if (wantsSprint) 18f else 8f)) {
                            spawnParticle(
                                playerX + (rng.nextFloat() - 0.5f) * 0.9f,
                                playerY + 0.15f,
                                playerZ + (rng.nextFloat() - 0.5f) * 0.9f,
                                (rng.nextFloat() - 0.5f) * 1.4f,
                                0.9f + rng.nextFloat() * 0.8f,
                                (rng.nextFloat() - 0.5f) * 1.4f,
                                0.55f, 0.34f,
                                0.68f, 0.56f, 0.42f
                            )
                        }
                    } else {
                        if (wantsSprint) stamina = (stamina - dt * 13f).coerceAtLeast(0f)
                        else stamina = (stamina + dt * 9f).coerceAtMost(100f)
                    }
                } else {
                    moveSpeed = 0f
                    stamina = (stamina + dt * 14f).coerceAtMost(100f)
                    horseStamina = (horseStamina + dt * 14f).coerceAtMost(100f)
                }

                // Follow terrain surface smoothly
                val groundY = max(FrontierWorld.elevationAt(playerX, playerZ), WATER_LEVEL - 0.35f)
                playerY += (groundY - playerY) * (dt * 12f).coerceAtMost(1f)

                // Survival drains & campfire warmth
                hunger = (hunger - dt * 0.09f).coerceAtLeast(0f)
                thirst = (thirst - dt * 0.12f).coerceAtLeast(0f)
                val nearFire = isNearCampfire()
                val targetWarmth = when {
                    nearFire -> 100f
                    timeOfDayHours > 20f || timeOfDayHours < 6f -> 48f
                    weather == FrontierWeather.THUNDERSTORM -> 55f
                    else -> 88f
                }
                warmth += (targetWarmth - warmth) * (dt * 0.12f)
                if (nearFire && health < 100f) health = (health + dt * 3.5f).coerceAtMost(100f)
                if (hunger <= 0f || thirst <= 0f) health = (health - dt * 1.6f).coerceAtLeast(0f)
                if (health <= 0f) {
                    alive = false
                    deadEyeActive = false
                    onStatusBanner?.invoke("Outlawed! Tap Respawn to return to camp")
                }
            }

            // Over-the-shoulder RDR2 3rd-person camera!
            val distBack = if (inputAiming || deadEyeActive) 4.4f else if (mountedHorse) 6.6f else 5.2f
            val shoulderOffset = if (inputAiming || deadEyeActive) 1.05f else 0.72f
            val lookHeight = if (mountedHorse) 2.75f else 1.85f
            val camHeightOffset = sin(-camPitch) * distBack + (if (mountedHorse) 1.65f else 1.15f)
            val camX = playerX - fwdX * distBack + rightX * shoulderOffset
            val camZ = playerZ - fwdZ * distBack + rightZ * shoulderOffset
            val camGround = FrontierWorld.elevationAt(camX, camZ) + 1.2f
            val camY = max(playerY + lookHeight + camHeightOffset, camGround)
            lastCamX = camX
            lastCamY = camY
            lastCamZ = camZ

            // Dead Eye automatic crosshair target painting!
            if (deadEyeActive && alive) {
                val markedCount = npcs.count { it.alive && it.deadEyeMarked }
                if (markedCount < 6) {
                    val aimHit = findNpcAlongCameraRay(camX, camY, camZ, fwdX, fwdZ, camPitch, equippedWeapon.range, 1.35f)
                    if (aimHit != null && !aimHit.deadEyeMarked) {
                        val idx = npcs.indexOfFirst { it.id == aimHit.id }
                        if (idx >= 0) {
                            npcs[idx] = npcs[idx].copy(deadEyeMarked = true)
                            hitMarkerAlpha = 0.55f
                        }
                    }
                }
            }

            // Handle weapon firing
            if (pendingFire) {
                pendingFire = false
                if (alive && fireCooldown <= 0f) {
                    if (deadEyeActive) {
                        val marked = npcs.filter { it.alive && it.deadEyeMarked }
                        if (marked.isNotEmpty()) {
                            fireDeadEyeChain(marked)
                            deadEyeActive = false
                            npcs.indices.forEach { npcs[it] = npcs[it].copy(deadEyeMarked = false) }
                        } else {
                            fireWeapon(camX, camY, camZ, fwdX, fwdZ, camPitch)
                        }
                    } else {
                        fireWeapon(camX, camY, camZ, fwdX, fwdZ, camPitch)
                    }
                }
            }

            // Update NPCs (AI, patrol, chase, gunshots, respawns)
            updateNpcs(dt)

            // Check Mission objectives
            checkMissions()

            // Update tracers & particles
            tracers.indices.reversed().forEach { i ->
                val tr = tracers[i]
                val nextLife = tr.life - realDt
                if (nextLife <= 0f) tracers.removeAt(i) else tracers[i] = tr.copy(life = nextLife)
            }
            particles.indices.reversed().forEach { i ->
                val p = particles[i]
                val nextLife = p.life - realDt
                if (nextLife <= 0f) {
                    particles.removeAt(i)
                } else {
                    particles[i] = p.copy(
                        x = p.x + p.vx * realDt,
                        y = p.y + p.vy * realDt,
                        z = p.z + p.vz * realDt,
                        vy = p.vy - 3.6f * realDt,
                        life = nextLife
                    )
                }
            }

            // Ambient flickering embers near closest campfire
            val fire = closestCampfire()
            if (fire != null && rng.nextFloat() < realDt * 12f) {
                spawnParticle(
                    fire.first + (rng.nextFloat() - 0.5f) * 0.55f,
                    fire.second + 0.55f,
                    fire.third + (rng.nextFloat() - 0.5f) * 0.55f,
                    (rng.nextFloat() - 0.5f) * 0.5f,
                    2.4f + rng.nextFloat() * 1.4f,
                    (rng.nextFloat() - 0.5f) * 0.5f,
                    0.95f, 0.22f,
                    1.0f, 0.62f, 0.16f
                )
            }

            val shakeX = if (screenShake > 0.01f) (rng.nextFloat() - 0.5f) * screenShake else 0f
            val shakeY = if (screenShake > 0.01f) (rng.nextFloat() - 0.5f) * screenShake else 0f
            val activeMission = currentMission()

            return FrontierRenderFrame(
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                playerYaw = playerYaw,
                moveSpeed = moveSpeed,
                walkPhase = walkPhase,
                mounted = mountedHorse,
                horseYaw = if (mountedHorse) horseYaw else horseYaw,
                horseX = if (mountedHorse) playerX else horseX,
                horseY = if (mountedHorse) playerY else FrontierWorld.elevationAt(horseX, horseZ),
                horseZ = if (mountedHorse) playerZ else horseZ,
                equippedWeapon = equippedWeapon,
                muzzleFlash = muzzleFlash,
                recoilKick = recoilKick,
                camX = camX,
                camY = camY,
                camZ = camZ,
                camYaw = playerYaw,
                camPitch = camPitch,
                camFov = camFov,
                shakeX = shakeX,
                shakeY = shakeY,
                timeOfDayHours = timeOfDayHours,
                weather = weather,
                lightningFlash = lightningFlash,
                deadEyeBlend = deadEyeBlend,
                npcs = npcs.toList(),
                tracers = tracers.toList(),
                particles = particles.toList(),
                remotePlayers = remotePlayers,
                activeCampfirePos = fire,
                animClock = animClock,
                missionX = activeMission?.x,
                missionZ = activeMission?.z
            )
        }
    }

    private fun fireDeadEyeChain(targets: List<FrontierNpc>) {
        val originX = playerX
        val originY = playerY + (if (mountedHorse) 2.6f else 1.65f)
        val originZ = playerZ
        var used = 0
        for (target in targets) {
            if (equippedWeapon.usesAmmo && ammo <= 0) break
            if (equippedWeapon.usesAmmo) {
                ammo--
                used++
            }
            val ty = FrontierWorld.elevationAt(target.x, target.z) + if (target.kind == NpcKind.OUTLAW || target.kind == NpcKind.LAWMAN) 1.55f else 1.15f
            tracers.add(BulletTracer3D(originX, originY, originZ, target.x, ty, target.z, 0.28f, 0.28f))
            damageNpc(target.id, (equippedWeapon.damage * 2.1f).toInt(), target.x, ty, target.z)
        }
        muzzleFlash = 1f
        recoilKick = 1f
        screenShake = 0.55f
        fireCooldown = 0.45f
        if (used > 0) onStatusBanner?.invoke("DEAD EYE CHAIN: $used SHOTS")
    }

    private fun fireWeapon(camX: Float, camY: Float, camZ: Float, fwdX: Float, fwdZ: Float, pitch: Float) {
        val w = equippedWeapon
        if (w.usesAmmo && ammo <= 0) {
            onStatusBanner?.invoke("Out of ammo! Switch to Bowie Knife")
            fireCooldown = 0.25f
            return
        }
        if (w.usesAmmo) ammo--
        fireCooldown = w.cooldown
        muzzleFlash = if (w.usesAmmo && w != FrontierWeapon.BOW) 1f else 0.2f
        recoilKick = 0.9f
        screenShake = when (w) {
            FrontierWeapon.SHOTGUN -> 0.52f
            FrontierWeapon.REPEATER -> 0.30f
            FrontierWeapon.CATTLEMAN -> 0.24f
            else -> 0.12f
        }

        val originX = playerX - sin(playerYaw) * 0.4f + cos(playerYaw) * 0.35f
        val originY = playerY + (if (mountedHorse) 2.55f else 1.58f)
        val originZ = playerZ - cos(playerYaw) * 0.4f - sin(playerYaw) * 0.35f

        val cp = cos(pitch)
        val dirXBase = fwdX * cp
        val dirYBase = sin(pitch)
        val dirZBase = fwdZ * cp

        repeat(w.pellets) {
            val sx = (rng.nextFloat() - 0.5f) * w.spread
            val sy = (rng.nextFloat() - 0.5f) * w.spread
            val dx = dirXBase + sx
            val dy = dirYBase + sy
            val dz = dirZBase - sx * 0.5f
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val ndx = dx / len; val ndy = dy / len; val ndz = dz / len

            val hitNpc = findNpcAlongRay(camX, camY, camZ, ndx, ndy, ndz, w.range, 0.95f)
            if (hitNpc != null) {
                val hy = FrontierWorld.elevationAt(hitNpc.x, hitNpc.z) + if (hitNpc.kind == NpcKind.OUTLAW || hitNpc.kind == NpcKind.LAWMAN) 1.45f else 1.0f
                if (w != FrontierWeapon.KNIFE) {
                    tracers.add(BulletTracer3D(originX, originY, originZ, hitNpc.x, hy, hitNpc.z, 0.14f, 0.14f))
                }
                damageNpc(hitNpc.id, w.damage, hitNpc.x, hy, hitNpc.z)
            } else {
                // Check online PvP players if in PVP/HARDCORE mode
                val mode = activeServerMode
                val hitRemote = if (mode == ServerMode.PVP || mode == ServerMode.HARDCORE) {
                    findRemoteAlongRay(camX, camY, camZ, ndx, ndy, ndz, w.range)
                } else null
                if (hitRemote != null) {
                    val rx = FrontierWorld.fromCloudX(hitRemote.worldX)
                    val rz = FrontierWorld.fromCloudZ(hitRemote.worldY)
                    val ry = FrontierWorld.elevationAt(rx, rz) + 1.4f
                    tracers.add(BulletTracer3D(originX, originY, originZ, rx, ry, rz, 0.16f, 0.16f))
                    hitMarkerAlpha = 1f
                    onPvpHit?.invoke(hitRemote, w.damage)
                } else if (w != FrontierWeapon.KNIFE) {
                    val ex = camX + ndx * w.range
                    val ey = camY + ndy * w.range
                    val ez = camZ + ndz * w.range
                    tracers.add(BulletTracer3D(originX, originY, originZ, ex, ey, ez, 0.11f, 0.11f))
                }
            }
        }
    }

    private fun damageNpc(npcId: Int, dmg: Int, hx: Float, hy: Float, hz: Float) {
        val idx = npcs.indexOfFirst { it.id == npcId && it.alive }
        if (idx < 0) return
        val target = npcs[idx]
        val nextHp = (target.hp - dmg).coerceAtLeast(0)
        hitMarkerAlpha = 1f
        lastHitNpcId = npcId
        lastHitNpcTimer = 3.2f

        repeat(6) {
            spawnParticle(
                hx, hy, hz,
                (rng.nextFloat() - 0.5f) * 3.5f,
                1.5f + rng.nextFloat() * 2.2f,
                (rng.nextFloat() - 0.5f) * 3.5f,
                0.35f, 0.22f,
                0.85f, 0.16f, 0.12f
            )
        }

        if (nextHp <= 0) {
            npcs[idx] = target.copy(hp = 0, alive = false, respawnTimer = 38f, deadEyeMarked = false, hitFlash = 0.2f)
            kills++
            cash += target.kind.rewardCash
            gainXp(target.kind.rewardXp)
            deadEye = (deadEye + 14f).coerceAtMost(100f)
            when (target.kind) {
                NpcKind.OUTLAW, NpcKind.WOLF, NpcKind.GRIZZLY -> {
                    honor = (honor + 4).coerceAtMost(100)
                    ammo = (ammo + 6).coerceAtMost(120)
                    onStatusBanner?.invoke("${target.kind.displayName} down  +$${target.kind.rewardCash}")
                }
                NpcKind.LAWMAN -> {
                    honor = (honor - 14).coerceAtLeast(0)
                    bounty += 45
                    onStatusBanner?.invoke("WANTED! Bounty +$45")
                }
                NpcKind.BISON, NpcKind.DEER -> {
                    provisions += 1
                    onStatusBanner?.invoke("Harvested ${target.kind.displayName} (+Provisions +$${target.kind.rewardCash})")
                }
            }
            if (saveNoticeCooldown <= 0f) {
                saveNoticeCooldown = 8f
                onRequestSync?.invoke()
            }
        } else {
            npcs[idx] = target.copy(hp = nextHp, hitFlash = 0.18f)
        }
    }

    private fun findNpcAlongCameraRay(
        ox: Float, oy: Float, oz: Float,
        fwdX: Float, fwdZ: Float, pitch: Float,
        maxRange: Float, pad: Float
    ): FrontierNpc? {
        val cp = cos(pitch)
        return findNpcAlongRay(ox, oy, oz, fwdX * cp, sin(pitch), fwdZ * cp, maxRange, pad)
    }

    private fun findNpcAlongRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxRange: Float, pad: Float
    ): FrontierNpc? {
        var best: FrontierNpc? = null
        var bestDist = maxRange
        for (npc in npcs) {
            if (!npc.alive) continue
            val cy = FrontierWorld.elevationAt(npc.x, npc.z) + if (npc.kind == NpcKind.OUTLAW || npc.kind == NpcKind.LAWMAN) 1.25f else 0.95f
            val vx = npc.x - ox
            val vy = cy - oy
            val vz = npc.z - oz
            val proj = vx * dx + vy * dy + vz * dz
            if (proj < 1.5f || proj > bestDist) continue
            val px = ox + dx * proj
            val py = oy + dy * proj
            val pz = oz + dz * proj
            val perp = sqrt((npc.x - px) * (npc.x - px) + (cy - py) * (cy - py) + (npc.z - pz) * (npc.z - pz))
            if (perp <= npc.kind.radius + pad) {
                best = npc
                bestDist = proj
            }
        }
        return best
    }

    private fun findRemoteAlongRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxRange: Float
    ): ServerPlayerDoc? {
        var best: ServerPlayerDoc? = null
        var bestDist = maxRange
        for (rp in remotePlayers) {
            if (!rp.alive) continue
            val rx = FrontierWorld.fromCloudX(rp.worldX)
            val rz = FrontierWorld.fromCloudZ(rp.worldY)
            val ry = FrontierWorld.elevationAt(rx, rz) + 1.25f
            val vx = rx - ox; val vy = ry - oy; val vz = rz - oz
            val proj = vx * dx + vy * dy + vz * dz
            if (proj < 2f || proj > bestDist) continue
            val px = ox + dx * proj; val py = oy + dy * proj; val pz = oz + dz * proj
            val perp = sqrt((rx - px) * (rx - px) + (ry - py) * (ry - py) + (rz - pz) * (rz - pz))
            if (perp <= 1.25f) {
                best = rp
                bestDist = proj
            }
        }
        return best
    }

    private fun updateNpcs(dt: Float) {
        for (i in npcs.indices) {
            val npc = npcs[i]
            if (!npc.alive) {
                val t = npc.respawnTimer - dt
                npcs[i] = if (t <= 0f) {
                    npc.copy(x = npc.homeX, z = npc.homeZ, hp = npc.maxHp, alive = true, respawnTimer = 0f, deadEyeMarked = false)
                } else {
                    npc.copy(respawnTimer = t)
                }
                continue
            }

            val hitFlash = (npc.hitFlash - dt * 2.5f).coerceAtLeast(0f)
            val cooldown = (npc.attackCooldown - dt).coerceAtLeast(0f)
            val dxP = playerX - npc.x
            val dzP = playerZ - npc.z
            val distP = hypot(dxP, dzP)
            val aggro = npc.kind.hostile || (npc.kind == NpcKind.LAWMAN && bounty > 0) || (npc.kind == NpcKind.BISON && npc.hp < npc.maxHp)
            val flee = npc.kind == NpcKind.DEER && distP < 18f

            var nx = npc.x
            var nz = npc.z
            var heading = npc.heading
            var tx = npc.targetX
            var tz = npc.targetZ
            var nextCooldown = cooldown
            var anim = npc.animPhase

            if (flee) {
                val ux = -dxP / distP.coerceAtLeast(0.1f)
                val uz = -dzP / distP.coerceAtLeast(0.1f)
                nx += ux * npc.kind.speed * dt
                nz += uz * npc.kind.speed * dt
                heading = atan2(-ux, -uz)
                anim += dt * 8f
            } else if (aggro && alive && distP < 38f) {
                val ux = dxP / distP.coerceAtLeast(0.1f)
                val uz = dzP / distP.coerceAtLeast(0.1f)
                heading = atan2(-ux, -uz)

                if (npc.kind == NpcKind.OUTLAW || npc.kind == NpcKind.LAWMAN) {
                    // Gunfighters keep tactical range & fire tracers
                    if (distP > 14f) {
                        nx += ux * npc.kind.speed * 0.72f * dt
                        nz += uz * npc.kind.speed * 0.72f * dt
                        anim += dt * 6f
                    }
                    if (cooldown <= 0f && distP < 36f) {
                        nextCooldown = 1.6f + rng.nextFloat() * 1.1f
                        val py = playerY + (if (mountedHorse) 2.2f else 1.4f)
                        val ny = FrontierWorld.elevationAt(npc.x, npc.z) + 1.45f
                        tracers.add(BulletTracer3D(npc.x, ny, npc.z, playerX + (rng.nextFloat() - 0.5f) * 0.6f, py, playerZ, 0.16f, 0.16f, isEnemy = true))
                        if (rng.nextFloat() < 0.48f) {
                            health = (health - npc.kind.damage).coerceAtLeast(0f)
                            damageFlashAlpha = 0.55f
                            screenShake = (screenShake + 0.18f).coerceAtMost(0.7f)
                        }
                    }
                } else {
                    // Predators & angry bison charge player
                    if (distP > npc.kind.radius + 1.2f) {
                        nx += ux * npc.kind.speed * dt
                        nz += uz * npc.kind.speed * dt
                        anim += dt * 7.5f
                    } else if (cooldown <= 0f) {
                        nextCooldown = 1.2f
                        health = (health - npc.kind.damage).coerceAtLeast(0f)
                        damageFlashAlpha = 0.7f
                        screenShake = (screenShake + 0.3f).coerceAtMost(0.8f)
                    }
                }
            } else {
                // Peaceful patrol near home
                val dT = hypot(tx - nx, tz - nz)
                if (dT < 2.2f || rng.nextFloat() < dt * 0.15f) {
                    tx = npc.homeX + (rng.nextFloat() - 0.5f) * 16f
                    tz = npc.homeZ + (rng.nextFloat() - 0.5f) * 16f
                }
                val ux = (tx - nx) / dT.coerceAtLeast(0.1f)
                val uz = (tz - nz) / dT.coerceAtLeast(0.1f)
                nx += ux * npc.kind.speed * 0.28f * dt
                nz += uz * npc.kind.speed * 0.28f * dt
                heading = atan2(-ux, -uz)
                anim += dt * 2.5f
            }

            nx = nx.coerceIn(-WORLD_HALF + 10f, WORLD_HALF - 10f)
            nz = nz.coerceIn(-WORLD_HALF + 10f, WORLD_HALF - 10f)
            if (collidesWithBuilding(nx, nz)) {
                nx = npc.x
                nz = npc.z
            }
            npcs[i] = npc.copy(
                x = nx, z = nz, heading = heading,
                targetX = tx, targetZ = tz,
                attackCooldown = nextCooldown,
                hitFlash = hitFlash,
                animPhase = anim
            )
        }
    }

    private fun checkMissions() {
        val m = currentMission() ?: return
        val dist = hypot(playerX - m.x, playerZ - m.z)
        if (dist < 16f) {
            completedMissionIds.add(m.id)
            cash += m.cashReward
            gainXp(m.xpReward)
            onMissionCompleted?.invoke(m)
        }
    }

    private fun gainXp(amount: Int) {
        xp += amount
        val targetLevel = 1 + xp / 320
        if (targetLevel > level) {
            level = targetLevel
            onStatusBanner?.invoke("RANK UP! Frontier Rank $level")
        }
    }

    private fun collidesWithBuilding(x: Float, z: Float): Boolean {
        for (b in FrontierWorld.buildings) {
            val pad = 0.85f
            if (abs(x - b.x) < b.width * 0.5f + pad && abs(z - b.z) < b.depth * 0.5f + pad) {
                return true
            }
        }
        return false
    }

    private fun closestCampfire(): Triple<Float, Float, Float>? {
        var best: Triple<Float, Float, Float>? = null
        var bestDist = 36f
        for ((cx, cz) in FrontierWorld.campfires) {
            val d = hypot(playerX - cx, playerZ - cz)
            if (d < bestDist) {
                bestDist = d
                best = Triple(cx, FrontierWorld.elevationAt(cx, cz), cz)
            }
        }
        return best
    }

    private fun isNearCampfire(): Boolean =
        FrontierWorld.campfires.any { (cx, cz) -> hypot(playerX - cx, playerZ - cz) < 8.5f }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        life: Float, size: Float,
        r: Float, g: Float, b: Float
    ) {
        if (particles.size > 110) particles.removeAt(0)
        particles.add(Particle3D(x, y, z, vx, vy, vz, life, life, size, r, g, b))
    }

    fun hudSnapshot(): FrontierHudSnapshot {
        synchronized(lock) {
            val targetNpc = if (lastHitNpcTimer > 0f) npcs.firstOrNull { it.id == lastHitNpcId && it.alive } else null
            return FrontierHudSnapshot(
                health = health.toInt(),
                stamina = stamina.toInt(),
                deadEye = deadEye.toInt(),
                horseStamina = horseStamina.toInt(),
                hunger = hunger.toInt(),
                thirst = thirst.toInt(),
                warmth = warmth.toInt(),
                honor = honor,
                bounty = bounty,
                cash = cash,
                xp = xp,
                level = level,
                daysSurvived = daysSurvived,
                kills = kills,
                ammo = ammo,
                tonics = tonics,
                provisions = provisions,
                equippedWeapon = equippedWeapon,
                mounted = mountedHorse,
                speedKmh = (moveSpeed * 3.1f).toInt(),
                weather = weather,
                clock = formattedClock(),
                biome = FrontierWorld.biomeAt(playerX, playerZ),
                x = playerX,
                z = playerZ,
                yaw = playerYaw,
                activeMission = currentMission(),
                completedMissionsCount = completedMissionIds.size,
                deadEyeActive = deadEyeActive,
                markedCount = npcs.count { it.alive && it.deadEyeMarked },
                deadEyeMarkers = projectedDeadEyeMarkers,
                hitMarkerAlpha = hitMarkerAlpha,
                damageFlashAlpha = damageFlashAlpha,
                alive = alive,
                remoteCount = remotePlayers.size,
                nearCampfire = isNearCampfire(),
                nearbyTargetName = targetNpc?.kind?.displayName,
                nearbyTargetHpRatio = targetNpc?.let { it.hp.toFloat() / it.maxHp.coerceAtLeast(1) } ?: 0f
            )
        }
    }
}
