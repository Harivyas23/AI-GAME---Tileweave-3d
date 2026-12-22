package com.example.game

import com.example.data.ServerMode
import com.example.data.ServerPlayerDoc
import com.example.data.StructureType
import com.example.data.SurvivorProfile
import com.example.data.WeaponType
import com.example.data.WeatherPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class WorldSimulation {

    // Player physics state
    var playerX = 1520f
    var playerY = 1560f
    var playerVx = 0f
    var playerVy = 0f
    var playerHeading = -0.6f
    var playerStridePhase = 0f
    var playerHitFlash = 0f
    var attackCooldown = 0f
    var swingAnim = 0f
    var screenShake = 0f

    // Vehicle riding state
    var drivingVehicleId: String? = null
    var headlightsEnabled = true

    // Survival vitals
    var health = 100f
    var hunger = 96f
    var thirst = 94f
    var stamina = 100f
    var warmth = 84f
    var alive = true

    // Resources & inventory
    var wood = 14
    var stone = 8
    var fiber = 8
    var scrap = 4
    var meat = 3
    var waterFlasks = 2
    var berries = 5
    var medkits = 1
    var ammo = 16
    var fuel = 45
    var xp = 0
    var level = 1
    var daysSurvived = 1
    var kills = 0
    var pvpKills = 0
    var equippedWeapon = WeaponType.AXE
    val ownedWeapons = mutableListOf(WeaponType.KNIFE, WeaponType.AXE)
    var activeMissionId = SURVIVAL_MISSIONS.first().id
    val completedMissionIds = mutableListOf<String>()

    // Dynamic world environment
    var timeOfDayHours = 7.2f // 0..24
    var weather = WeatherState.CLEAR
    var weatherTimer = 42f
    var weatherPreset = WeatherPreset.DYNAMIC
    var windX = 18f
    var windY = 8f
    var lightningAlpha = 0f
    var lightningTimer = 7f
    var temperatureC = 11f
    var globalTime = 0f
    var insideShelter = false
    var nearCampfire = false
    var inWater = false

    // World objects
    val resources = mutableListOf<WorldResource>()
    val vehicles = mutableListOf<WorldVehicle>()
    val wildlife = mutableListOf<WildlifeEntity>()
    val structures = mutableListOf<BuiltStructure>()
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val popups = mutableListOf<FloatingPopup>()
    var remotePlayers: List<ServerPlayerDoc> = emptyList()
    var activeServerMode: ServerMode? = null

    // Building mode
    var buildBlueprint: StructureType? = null
    var buildPreviewX = 1520f
    var buildPreviewY = 1560f
    var buildPreviewValid = false

    // Context prompt
    var contextPrompt = ContextActionPrompt("", ContextActionKind.NONE)

    // Counters
    private var nextProjectileId = 1
    private var nextPopupId = 1
    private var trackTimer = 0f
    private val rng = Random(System.currentTimeMillis())

    // Callbacks for cloud sync events
    var onMissionCompleted: ((SurvivalMission) -> Unit)? = null
    var onPvpHit: ((ServerPlayerDoc, Int) -> Unit)? = null
    var onStatusBanner: ((String) -> Unit)? = null
    var onRequestSync: (() -> Unit)? = null

    init {
        resetWorldEntities()
    }

    fun resetWorldEntities() {
        resources.clear()
        resources.addAll(WorldGenerator.generateResources())
        vehicles.clear()
        vehicles.addAll(WorldGenerator.generateVehicles())
        wildlife.clear()
        wildlife.addAll(WorldGenerator.generateWildlife())
        projectiles.clear()
        particles.clear()
        popups.clear()
    }

    fun loadFromProfile(profile: SurvivorProfile) {
        health = profile.health.toFloat().coerceIn(20f, 100f)
        hunger = profile.hunger.toFloat().coerceIn(15f, 100f)
        thirst = profile.thirst.toFloat().coerceIn(15f, 100f)
        stamina = profile.stamina.toFloat().coerceIn(25f, 100f)
        warmth = profile.warmth.toFloat().coerceIn(20f, 100f)
        alive = true
        wood = profile.wood.toInt()
        stone = profile.stone.toInt()
        fiber = profile.fiber.toInt()
        scrap = profile.scrap.toInt()
        meat = profile.meat.toInt()
        waterFlasks = profile.waterFlasks.toInt()
        berries = profile.berries.toInt()
        medkits = profile.medkits.toInt()
        ammo = profile.ammo.toInt()
        fuel = profile.fuel.toInt()
        xp = profile.xp.toInt()
        level = profile.level.toInt().coerceAtLeast(1)
        daysSurvived = profile.daysSurvived.toInt().coerceAtLeast(1)
        kills = profile.kills.toInt()
        pvpKills = profile.pvpKills.toInt()
        equippedWeapon = WeaponType.fromRaw(profile.equippedWeapon)
        ownedWeapons.clear()
        profile.ownedWeapons.forEach { raw ->
            val w = WeaponType.fromRaw(raw)
            if (w !in ownedWeapons) ownedWeapons.add(w)
        }
        if (WeaponType.KNIFE !in ownedWeapons) ownedWeapons.add(WeaponType.KNIFE)
        if (WeaponType.AXE !in ownedWeapons) ownedWeapons.add(WeaponType.AXE)
        if (equippedWeapon !in ownedWeapons) equippedWeapon = ownedWeapons.first()
        playerX = profile.worldX.toFloat().coerceIn(120f, WORLD_SIZE - 120f)
        playerY = profile.worldY.toFloat().coerceIn(120f, WORLD_SIZE - 120f)
        activeMissionId = profile.activeMissionId.ifBlank { SURVIVAL_MISSIONS.first().id }
        completedMissionIds.clear()
        completedMissionIds.addAll(profile.completedMissionIds)
    }

    fun exportToProfile(base: SurvivorProfile, activeServerId: String): SurvivorProfile =
        base.copy(
            health = health.toLong().coerceIn(0L, 100L),
            hunger = hunger.toLong().coerceIn(0L, 100L),
            thirst = thirst.toLong().coerceIn(0L, 100L),
            stamina = stamina.toLong().coerceIn(0L, 100L),
            warmth = warmth.toLong().coerceIn(0L, 100L),
            xp = xp.toLong(),
            level = level.toLong(),
            daysSurvived = daysSurvived.toLong(),
            kills = kills.toLong(),
            pvpKills = pvpKills.toLong(),
            wood = wood.toLong(),
            stone = stone.toLong(),
            fiber = fiber.toLong(),
            scrap = scrap.toLong(),
            meat = meat.toLong(),
            waterFlasks = waterFlasks.toLong(),
            berries = berries.toLong(),
            medkits = medkits.toLong(),
            ammo = ammo.toLong(),
            fuel = fuel.toLong(),
            equippedWeapon = equippedWeapon.name,
            ownedWeapons = ownedWeapons.map { it.name }.distinct().take(8),
            worldX = playerX.toDouble().coerceIn(0.0, WORLD_SIZE.toDouble()),
            worldY = playerY.toDouble().coerceIn(0.0, WORLD_SIZE.toDouble()),
            activeMissionId = activeMissionId,
            completedMissionIds = completedMissionIds.distinct().take(32),
            activeServerId = activeServerId
        )

    fun setStructuresFromCloud(list: List<BuiltStructure>) {
        structures.clear()
        structures.addAll(list)
    }

    fun addStructureLocal(structure: BuiltStructure) {
        structures.add(structure)
        if (structure.type == StructureType.CAMPFIRE) {
            checkMission("m_campfire")
        }
        if (structure.type == StructureType.CABIN || structure.type == StructureType.TENT) {
            checkMission("m_cabin")
        }
    }

    fun currentMission(): SurvivalMission? =
        SURVIVAL_MISSIONS.firstOrNull { it.id == activeMissionId }
            ?: SURVIVAL_MISSIONS.firstOrNull { it.id !in completedMissionIds }

    fun biomeUnderPlayer(): WorldBiome = WorldGenerator.biomeAt(playerX, playerY)

    fun step(rawDt: Float, moveX: Float, moveY: Float, sprinting: Boolean) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        globalTime += dt

        if (playerHitFlash > 0f) playerHitFlash = (playerHitFlash - dt * 3f).coerceAtLeast(0f)
        if (attackCooldown > 0f) attackCooldown = (attackCooldown - dt).coerceAtLeast(0f)
        if (swingAnim > 0f) swingAnim = (swingAnim - dt * 4.5f).coerceAtLeast(0f)
        if (screenShake > 0f) screenShake = (screenShake - dt * 26f).coerceAtLeast(0f)
        if (lightningAlpha > 0f) lightningAlpha = (lightningAlpha - dt * 2.8f).coerceAtLeast(0f)

        updateEnvironment(dt)

        if (alive) {
            val drivingId = drivingVehicleId
            if (drivingId != null) {
                stepVehicleDriving(dt, drivingId, moveX, moveY)
            } else {
                stepPlayerOnFoot(dt, moveX, moveY, sprinting)
            }
            updateSurvivalVitals(dt, sprinting && drivingId == null)
        }

        updateBuildPreview()
        updateContextPrompt()
        updateResources(dt)
        updateWildlife(dt)
        updateProjectiles(dt)
        updateParticles(dt)
        updatePopups(dt)
    }

    private fun updateEnvironment(dt: Float) {
        // 1 in-game hour ≈ 20 seconds real time
        val prevHour = timeOfDayHours
        timeOfDayHours = (timeOfDayHours + dt / 20f) % 24f
        if (timeOfDayHours < prevHour) {
            daysSurvived += 1
            addXp(100)
            onStatusBanner?.invoke("Day $daysSurvived — Dawn breaks over Timberline")
        }

        // Dynamic weather transitions
        when (weatherPreset) {
            WeatherPreset.CLEAR -> weather = WeatherState.CLEAR
            WeatherPreset.FOG -> weather = WeatherState.FOG
            WeatherPreset.STORM -> weather = WeatherState.STORM
            WeatherPreset.DYNAMIC -> {
                weatherTimer -= dt
                if (weatherTimer <= 0f) {
                    weather = when (weather) {
                        WeatherState.CLEAR -> if (rng.nextFloat() < 0.55f) WeatherState.FOG else WeatherState.RAIN
                        WeatherState.FOG -> if (rng.nextFloat() < 0.5f) WeatherState.RAIN else WeatherState.CLEAR
                        WeatherState.RAIN -> if (rng.nextFloat() < 0.45f) WeatherState.STORM else WeatherState.CLEAR
                        WeatherState.STORM -> WeatherState.CLEAR
                    }
                    weatherTimer = 28f + rng.nextFloat() * 30f
                    onStatusBanner?.invoke("Weather shift: ${weather.displayName}")
                }
            }
        }

        val targetWindX = when (weather) {
            WeatherState.CLEAR -> 14f + sin(globalTime * 0.2f) * 6f
            WeatherState.FOG -> 9f + cos(globalTime * 0.15f) * 4f
            WeatherState.RAIN -> 48f + sin(globalTime * 0.6f) * 18f
            WeatherState.STORM -> 95f + sin(globalTime * 1.1f) * 35f
        }
        val targetWindY = when (weather) {
            WeatherState.CLEAR -> 6f
            WeatherState.FOG -> 3f
            WeatherState.RAIN -> 28f
            WeatherState.STORM -> 54f
        }
        windX += (targetWindX - windX) * dt * 1.5f
        windY += (targetWindY - windY) * dt * 1.5f

        if (weather == WeatherState.STORM) {
            lightningTimer -= dt
            if (lightningTimer <= 0f) {
                lightningAlpha = 0.72f
                screenShake = maxOf(screenShake, 5f)
                lightningTimer = 5f + rng.nextFloat() * 9f
            }
        }

        // Dynamic ambient temperature from time of day + altitude + weather
        val sunWarmth = -cos((timeOfDayHours / 24f) * 2f * PI.toFloat()) * 7f
        val elev = WorldGenerator.elevationAt(playerX, playerY)
        val altChill = elev * 10f
        temperatureC = (12f + sunWarmth - altChill + weather.tempDelta).coerceIn(-18f, 26f)
    }

    private fun stepPlayerOnFoot(dt: Float, inputX: Float, inputY: Float, sprinting: Boolean) {
        val mag = hypot(inputX, inputY).coerceAtMost(1f)
        val onRoad = WorldGenerator.isOnRoad(playerX, playerY)
        val (riverDist, riverPt) = WorldGenerator.riverSampleNear(playerX, playerY)
        inWater = riverDist < riverPt.width * 0.48f

        val isSprinting = sprinting && stamina > 8f && mag > 0.25f && !inWater
        val baseMaxSpeed = when {
            inWater -> 84f
            onRoad -> 182f
            WorldGenerator.elevationAt(playerX, playerY) > 0.72f -> 126f
            else -> 152f
        }
        val maxSpeed = if (isSprinting) baseMaxSpeed * 1.42f else baseMaxSpeed
        val traction = if (inWater) 0.55f else weather.traction * (if (onRoad) 1.05f else 0.92f)

        val desiredVx = if (mag > 0.08f) (inputX / mag.coerceAtLeast(1f)) * maxSpeed else 0f
        val desiredVy = if (mag > 0.08f) (inputY / mag.coerceAtLeast(1f)) * maxSpeed else 0f

        val accelRate = if (mag > 0.08f) 11f * traction else 9.5f * traction
        playerVx += (desiredVx - playerVx) * (accelRate * dt).coerceAtMost(1f)
        playerVy += (desiredVy - playerVy) * (accelRate * dt).coerceAtMost(1f)

        // Real river current drift physics!
        if (inWater) {
            playerVx += riverPt.flowX * 48f * dt
            playerVy += riverPt.flowY * 48f * dt
            if (rng.nextFloat() < dt * 8f) {
                spawnParticle(playerX, playerY, -riverPt.flowX * 14f, -riverPt.flowY * 14f, 0.75f, 11f, ParticleKind.RIPPLE)
            }
        }

        playerX = (playerX + playerVx * dt).coerceIn(48f, WORLD_SIZE - 48f)
        playerY = (playerY + playerVy * dt).coerceIn(48f, WORLD_SIZE - 48f)

        resolveEntityCollisions(radius = 15f)

        val speed = hypot(playerVx, playerVy)
        if (speed > 14f) {
            playerHeading = atan2(playerVy, playerVx)
            playerStridePhase += speed * dt * 0.09f
            trackTimer -= dt
            if (trackTimer <= 0f) {
                trackTimer = if (isSprinting) 0.14f else 0.24f
                if (!inWater) {
                    spawnParticle(playerX, playerY + 4f, 0f, 0f, 2.2f, 4f, ParticleKind.TRACK)
                }
            }
        }
    }

    private fun stepVehicleDriving(dt: Float, vehicleId: String, inputX: Float, inputY: Float) {
        val idx = vehicles.indexOfFirst { it.id == vehicleId }
        if (idx < 0) {
            drivingVehicleId = null
            return
        }
        var v = vehicles[idx]
        val throttle = (-inputY).coerceIn(-1f, 1f)
        val steer = inputX.coerceIn(-1f, 1f)

        val (riverDist, riverPt) = WorldGenerator.riverSampleNear(v.x, v.y)
        inWater = riverDist < riverPt.width * 0.45f
        val onRoad = WorldGenerator.isOnRoad(v.x, v.y)
        val traction = weather.traction * (if (onRoad) 1.0f else if (inWater) 0.42f else 0.76f)

        val hasFuel = fuel > 0 || v.fuel > 0f
        if (abs(throttle) > 0.08f && hasFuel) {
            val accel = if (throttle > 0f) v.kind.accel * throttle else v.kind.brake * throttle * 0.65f
            v = v.copy(speed = (v.speed + accel * dt * (if (onRoad) 1.05f else 0.85f)))
            val burn = v.kind.fuelBurnRate * dt * abs(throttle)
            val newVehFuel = (v.fuel - burn).coerceAtLeast(0f)
            if (newVehFuel <= 0f && fuel > 0) {
                fuel = (fuel - 1).coerceAtLeast(0)
                v = v.copy(fuel = 10f)
            } else {
                v = v.copy(fuel = newVehFuel)
            }
        } else {
            val drag = if (inWater) 4.2f else 2.2f * traction
            v = v.copy(speed = v.speed * (1f - drag * dt).coerceAtLeast(0f))
            if (abs(v.speed) < 3f) v = v.copy(speed = 0f)
        }

        val capSpeed = if (inWater) v.kind.maxSpeed * 0.36f else if (onRoad) v.kind.maxSpeed else v.kind.maxSpeed * 0.82f
        v = v.copy(speed = v.speed.coerceIn(-capSpeed * 0.45f, capSpeed))

        // Realistic bicycle steering: turning scales with forward velocity!
        val steerScale = (abs(v.speed) / 90f).coerceIn(0f, 1f) * (if (v.speed >= 0f) 1f else -1f)
        val newHeading = WorldGenerator.normalizeAngle(v.heading + steer * v.kind.turnRate * steerScale * dt)

        val fwdX = cos(newHeading) * v.speed
        val fwdY = sin(newHeading) * v.speed
        // Drift slip angle blend based on surface traction (rain/mud causes wider slides!)
        val gripLerp = (traction * 6.5f * dt).coerceIn(0.08f, 1f)
        var newVx = v.vx + (fwdX - v.vx) * gripLerp
        var newVy = v.vy + (fwdY - v.vy) * gripLerp
        if (inWater) {
            newVx += riverPt.flowX * 42f * dt
            newVy += riverPt.flowY * 42f * dt
        }

        var nx = (v.x + newVx * dt).coerceIn(60f, WORLD_SIZE - 60f)
        var ny = (v.y + newVy * dt).coerceIn(60f, WORLD_SIZE - 60f)

        // Check building/resource collision with ramming bounce
        for (b in WorldGenerator.buildings) {
            if (!b.isRoofOpen) {
                val res = resolveCircleRect(nx, ny, 22f, b.x, b.y, b.width, b.height)
                if (res.first != nx || res.second != ny) {
                    nx = res.first
                    ny = res.second
                    newVx *= 0.35f
                    newVy *= 0.35f
                    v = v.copy(speed = v.speed * 0.35f)
                    screenShake = maxOf(screenShake, 4f)
                }
            }
        }

        // Ramming wildlife physics impulse!
        val vehSpeed = hypot(newVx, newVy)
        if (vehSpeed > 85f) {
            for (i in wildlife.indices) {
                val w = wildlife[i]
                if (!w.alive) continue
                val d = hypot(w.x - nx, w.y - ny)
                if (d < 34f + w.kind.radius) {
                    val dmg = (vehSpeed * 0.25f).toInt().coerceAtLeast(18)
                    val pushX = (w.x - nx) / d.coerceAtLeast(1f)
                    val pushY = (w.y - ny) / d.coerceAtLeast(1f)
                    damageWildlife(i, dmg, pushX * 260f, pushY * 260f)
                    screenShake = maxOf(screenShake, 7f)
                }
            }
        }

        v = v.copy(
            x = nx,
            y = ny,
            vx = newVx,
            vy = newVy,
            heading = newHeading,
            occupied = true,
            headlightsOn = headlightsEnabled && (timeOfDayHours < 6.5f || timeOfDayHours > 18.2f || weather == WeatherState.FOG || weather == WeatherState.STORM)
        )
        vehicles[idx] = v
        playerX = v.x
        playerY = v.y
        playerHeading = v.heading
        playerVx = v.vx
        playerVy = v.vy

        if (vehSpeed > 40f && rng.nextFloat() < dt * 12f) {
            spawnParticle(
                v.x - cos(v.heading) * 20f,
                v.y - sin(v.heading) * 20f,
                -newVx * 0.08f,
                -newVy * 0.08f,
                0.75f,
                6f,
                if (inWater) ParticleKind.RIPPLE else ParticleKind.TRACK
            )
        }
    }

    private fun resolveEntityCollisions(radius: Float) {
        // Trees & Boulders (sliding circle resolution)
        for (r in resources) {
            if (r.hp <= 0) continue
            val dx = playerX - r.x
            val dy = playerY - r.y
            val dist = hypot(dx, dy)
            val minDist = radius + r.radius * 0.72f
            if (dist < minDist && dist > 0.001f) {
                val push = minDist - dist
                playerX += (dx / dist) * push
                playerY += (dy / dist) * push
            }
        }
        // Structures
        for (s in structures) {
            if (s.type == StructureType.CAMPFIRE || s.type == StructureType.TENT) continue
            val dx = playerX - s.x
            val dy = playerY - s.y
            val dist = hypot(dx, dy)
            val minDist = radius + s.type.radius * 0.65f
            if (dist < minDist && dist > 0.001f) {
                val push = minDist - dist
                playerX += (dx / dist) * push
                playerY += (dy / dist) * push
            }
        }
        // Abandoned buildings
        var sheltered = false
        for (b in WorldGenerator.buildings) {
            val hw = b.width * 0.5f
            val hh = b.height * 0.5f
            if (playerX in (b.x - hw)..(b.x + hw) && playerY in (b.y - hh)..(b.y + hh)) {
                sheltered = true
            }
        }
        insideShelter = sheltered || structures.any {
            it.type.providesShelter && hypot(playerX - it.x, playerY - it.y) < it.type.radius + 32f
        }
        nearCampfire = structures.any {
            it.type.providesWarmth && hypot(playerX - it.x, playerY - it.y) < 155f
        }
    }

    private fun resolveCircleRect(cx: Float, cy: Float, r: Float, rx: Float, ry: Float, rw: Float, rh: Float): Pair<Float, Float> {
        val closestX = cx.coerceIn(rx - rw * 0.5f, rx + rw * 0.5f)
        val closestY = cy.coerceIn(ry - rh * 0.5f, ry + rh * 0.5f)
        val dx = cx - closestX
        val dy = cy - closestY
        val distSq = dx * dx + dy * dy
        if (distSq < r * r && distSq > 0.0001f) {
            val dist = kotlin.math.sqrt(distSq)
            val overlap = r - dist
            return (cx + (dx / dist) * overlap) to (cy + (dy / dist) * overlap)
        }
        return cx to cy
    }

    private fun updateSurvivalVitals(dt: Float, isSprinting: Boolean) {
        val speed = hypot(playerVx, playerVy)
        hunger = (hunger - (0.36f + if (isSprinting) 0.25f else 0f) * dt).coerceAtLeast(0f)
        thirst = (thirst - (0.52f + if (isSprinting) 0.3f else 0f) * dt).coerceAtLeast(0f)

        if (isSprinting && speed > 50f) {
            stamina = (stamina - 16f * dt).coerceAtLeast(0f)
        } else {
            val regen = if (hunger > 30f && thirst > 25f) 14f else 6f
            stamina = (stamina + regen * dt).coerceAtMost(100f)
        }

        // Body warmth calculation
        val targetWarmth = when {
            nearCampfire -> 98f
            insideShelter -> 78f
            drivingVehicleId != null -> 82f
            temperatureC < 0f -> 18f
            temperatureC < 8f -> 45f
            else -> 76f
        }
        val warmthRate = when {
            nearCampfire -> 12f
            insideShelter -> 4.5f
            inWater -> 9f
            weather == WeatherState.STORM -> 5.5f
            else -> 1.8f
        }
        warmth = (warmth + (targetWarmth - warmth).coerceIn(-1f, 1f) * warmthRate * dt).coerceIn(0f, 100f)

        // Health loss when vitals critical; natural regen when well-fed & warm
        if (hunger <= 2f || thirst <= 2f || warmth <= 5f) {
            health = (health - 2.8f * dt).coerceAtLeast(0f)
        } else if (hunger > 65f && thirst > 65f && warmth > 55f) {
            health = (health + 1.2f * dt).coerceAtMost(100f)
        }

        if (health <= 0f) {
            alive = false
            onStatusBanner?.invoke("You succumbed to the wilderness — Respawn ready")
        }
    }

    private fun updateBuildPreview() {
        val bp = buildBlueprint ?: return
        val dist = 62f + bp.radius * 0.4f
        buildPreviewX = (playerX + cos(playerHeading) * dist).coerceIn(60f, WORLD_SIZE - 60f)
        buildPreviewY = (playerY + sin(playerHeading) * dist).coerceIn(60f, WORLD_SIZE - 60f)
        val blockedByRiver = WorldGenerator.isInRiver(buildPreviewX, buildPreviewY)
        val blockedByStruct = structures.any { hypot(it.x - buildPreviewX, it.y - buildPreviewY) < bp.radius + it.type.radius }
        val canAfford = wood >= bp.woodCost && stone >= bp.stoneCost && scrap >= bp.scrapCost && fiber >= bp.fiberCost
        buildPreviewValid = !blockedByRiver && !blockedByStruct && canAfford
    }

    private fun updateContextPrompt() {
        if (drivingVehicleId != null) {
            contextPrompt = ContextActionPrompt("EXIT", ContextActionKind.EXIT_VEHICLE, targetId = drivingVehicleId ?: "")
            return
        }
        // 1. Vehicle nearby
        val nearVeh = vehicles.firstOrNull { hypot(it.x - playerX, it.y - playerY) < 68f }
        if (nearVeh != null) {
            contextPrompt = ContextActionPrompt("DRIVE", ContextActionKind.ENTER_VEHICLE, targetId = nearVeh.id)
            return
        }
        // 2. Resource node nearby
        val nearRes = resources
            .filter { it.hp > 0 }
            .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
        if (nearRes != null && hypot(nearRes.x - playerX, nearRes.y - playerY) < 68f + nearRes.radius * 0.4f) {
            val (label, kind) = when (nearRes.kind) {
                ResourceKind.TREE_PINE, ResourceKind.TREE_SPRUCE -> "CHOP" to ContextActionKind.CHOP
                ResourceKind.BOULDER_STONE, ResourceKind.BOULDER_ORE -> "MINE" to ContextActionKind.MINE
                ResourceKind.BERRY_BUSH -> "FORAGE" to ContextActionKind.FORAGE
                ResourceKind.SUPPLY_CRATE -> "LOOT" to ContextActionKind.LOOT
            }
            contextPrompt = ContextActionPrompt(label, kind, resourceId = nearRes.id)
            return
        }
        // 3. Glacial river bank
        if (WorldGenerator.isNearRiverBank(playerX, playerY)) {
            contextPrompt = ContextActionPrompt("DRINK", ContextActionKind.DRINK)
            return
        }
        contextPrompt = ContextActionPrompt("", ContextActionKind.NONE)
    }

    private fun updateResources(dt: Float) {
        for (i in resources.indices) {
            val r = resources[i]
            if (r.hitFlash > 0f) {
                resources[i] = r.copy(hitFlash = (r.hitFlash - dt * 5f).coerceAtLeast(0f))
            } else if (r.hp <= 0) {
                val nt = r.respawnTimer - dt
                if (nt <= 0f) {
                    resources[i] = r.copy(hp = r.maxHp, respawnTimer = 0f)
                } else {
                    resources[i] = r.copy(respawnTimer = nt)
                }
            }
        }
    }

    private fun updateWildlife(dt: Float) {
        for (i in wildlife.indices) {
            var w = wildlife[i]
            if (!w.alive) {
                val rt = w.respawnTimer - dt
                if (rt <= 0f) {
                    w = w.copy(alive = true, hp = w.maxHp, x = w.homeX, y = w.homeY, state = AiState.PATROL)
                } else {
                    w = w.copy(respawnTimer = rt)
                }
                wildlife[i] = w
                continue
            }

            if (w.hitFlash > 0f) w = w.copy(hitFlash = (w.hitFlash - dt * 4f).coerceAtLeast(0f))
            if (w.attackCooldown > 0f) w = w.copy(attackCooldown = (w.attackCooldown - dt).coerceAtLeast(0f))
            w = w.copy(animPhase = w.animPhase + dt * (if (w.state == AiState.CHASE || w.state == AiState.FLEE) 11f else 4f))

            val dx = playerX - w.x
            val dy = playerY - w.y
            val distToPlayer = hypot(dx, dy)
            val nearFire = structures.any { it.type == StructureType.CAMPFIRE && hypot(it.x - w.x, it.y - w.y) < 115f }

            val newState = when {
                !alive -> AiState.PATROL
                w.kind == WildlifeKind.WOLF && nearFire && w.hp < w.maxHp -> AiState.RETREAT
                !w.kind.isHostile && distToPlayer < w.kind.aggroRange -> AiState.FLEE
                w.kind.isHostile && distToPlayer < w.kind.aggroRange && !insideShelter -> AiState.CHASE
                else -> AiState.PATROL
            }

            var desVx = 0f
            var desVy = 0f
            when (newState) {
                AiState.FLEE, AiState.RETREAT -> {
                    if (distToPlayer > 0.1f) {
                        desVx = -(dx / distToPlayer) * w.kind.speed * 1.1f
                        desVy = -(dy / distToPlayer) * w.kind.speed * 1.1f
                    }
                }
                AiState.CHASE -> {
                    if (w.kind == WildlifeKind.RAIDER && distToPlayer in 110f..280f) {
                        // Raiders strafe and fire ballistic shots!
                        val strafe = sin(globalTime * 2f + w.id) * 0.65f
                        desVx = (-dy / distToPlayer) * w.kind.speed * strafe
                        desVy = (dx / distToPlayer) * w.kind.speed * strafe
                        if (w.attackCooldown <= 0f) {
                            spawnProjectile(
                                x = w.x,
                                y = w.y,
                                heading = atan2(dy, dx) + (rng.nextFloat() - 0.5f) * 0.12f,
                                speed = 420f,
                                damage = w.kind.damage,
                                range = 360f,
                                fromPlayer = false,
                                isArrow = false
                            )
                            w = w.copy(attackCooldown = 1.65f)
                        }
                    } else if (distToPlayer > w.kind.radius + 18f) {
                        // Wolf pack subtle flanking offset
                        val flank = if (w.kind == WildlifeKind.WOLF) (if (w.id % 2 == 0) 0.25f else -0.25f) else 0f
                        val ang = atan2(dy, dx) + flank
                        desVx = cos(ang) * w.kind.speed
                        desVy = sin(ang) * w.kind.speed
                    } else if (w.attackCooldown <= 0f && alive) {
                        applyPlayerDamage(w.kind.damage, w.kind.displayName)
                        w = w.copy(attackCooldown = if (w.kind == WildlifeKind.WOLF) 1.05f else 1.45f)
                    }
                }
                AiState.PATROL -> {
                    val td = hypot(w.targetX - w.x, w.targetY - w.y)
                    if (td < 24f) {
                        w = w.copy(
                            targetX = (w.homeX + rng.nextFloat() * 190f - 95f).coerceIn(100f, WORLD_SIZE - 100f),
                            targetY = (w.homeY + rng.nextFloat() * 190f - 95f).coerceIn(100f, WORLD_SIZE - 100f)
                        )
                    } else {
                        desVx = ((w.targetX - w.x) / td) * w.kind.speed * 0.42f
                        desVy = ((w.targetY - w.y) / td) * w.kind.speed * 0.42f
                    }
                }
                else -> Unit
            }

            val nvx = w.vx + (desVx - w.vx) * (6f * dt).coerceAtMost(1f)
            val nvy = w.vy + (desVy - w.vy) * (6f * dt).coerceAtMost(1f)
            val nx = (w.x + nvx * dt).coerceIn(60f, WORLD_SIZE - 60f)
            val ny = (w.y + nvy * dt).coerceIn(60f, WORLD_SIZE - 60f)
            val nh = if (hypot(nvx, nvy) > 10f) atan2(nvy, nvx) else w.heading

            wildlife[i] = w.copy(x = nx, y = ny, vx = nvx, vy = nvy, heading = nh, state = newState)
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val p = iterator.next()
            // Apply storm wind drift to arrows!
            val driftX = if (p.isArrow) windX * 0.35f * dt else 0f
            val driftY = if (p.isArrow) windY * 0.35f * dt else 0f
            val nx = p.x + p.vx * dt + driftX
            val ny = p.y + p.vy * dt + driftY
            val stepDist = hypot(nx - p.x, ny - p.y)
            val rem = p.rangeRemaining - stepDist
            var remove = rem <= 0f || nx < 0f || nx > WORLD_SIZE || ny < 0f || ny > WORLD_SIZE

            if (!remove && p.fromPlayer) {
                // Hit wildlife/raiders
                for (i in wildlife.indices) {
                    val w = wildlife[i]
                    if (!w.alive) continue
                    if (hypot(w.x - nx, w.y - ny) < w.kind.radius + 10f) {
                        damageWildlife(i, p.damage, p.vx * 0.25f, p.vy * 0.25f)
                        remove = true
                        break
                    }
                }
                // Hit PvP survivor if in PVP or HARDCORE shard!
                if (!remove && (activeServerMode == ServerMode.PVP || activeServerMode == ServerMode.HARDCORE)) {
                    for (rp in remotePlayers) {
                        if (!rp.alive) continue
                        if (hypot(rp.worldX.toFloat() - nx, rp.worldY.toFloat() - ny) < 20f) {
                            spawnPopup(rp.worldX.toFloat(), rp.worldY.toFloat() - 20f, "-${p.damage} PvP", false, true)
                            spawnParticle(nx, ny, -p.vx * 0.08f, -p.vy * 0.08f, 0.3f, 5f, ParticleKind.SPARK)
                            onPvpHit?.invoke(rp, p.damage)
                            pvpKills += if (rp.health <= p.damage) 1 else 0
                            remove = true
                            break
                        }
                    }
                }
            } else if (!remove && !p.fromPlayer && alive) {
                if (hypot(playerX - nx, playerY - ny) < 18f) {
                    applyPlayerDamage(p.damage, "Outpost Raider")
                    remove = true
                }
            }

            if (remove) {
                iterator.remove()
            } else {
                val idx = projectiles.indexOf(p)
                if (idx >= 0) projectiles[idx] = p.copy(x = nx, y = ny, rangeRemaining = rem)
            }
        }
    }

    private fun updateParticles(dt: Float) {
        // Ambient campfire embers & smoke
        for (s in structures) {
            if (s.type == StructureType.CAMPFIRE && rng.nextFloat() < dt * 7f) {
                spawnParticle(
                    s.x + (rng.nextFloat() - 0.5f) * 10f,
                    s.y + (rng.nextFloat() - 0.5f) * 10f,
                    windX * 0.25f + (rng.nextFloat() - 0.5f) * 14f,
                    -28f - rng.nextFloat() * 18f,
                    0.9f + rng.nextFloat() * 0.5f,
                    if (rng.nextFloat() < 0.65f) 3.5f else 7f,
                    if (rng.nextFloat() < 0.65f) ParticleKind.EMBER else ParticleKind.SMOKE
                )
            }
        }
        val it = particles.iterator()
        while (it.hasNext()) {
            val pt = it.next()
            val nl = pt.life - dt
            if (nl <= 0f) {
                it.remove()
            } else {
                val idx = particles.indexOf(pt)
                if (idx >= 0) {
                    particles[idx] = pt.copy(
                        x = pt.x + pt.vx * dt,
                        y = pt.y + pt.vy * dt,
                        life = nl
                    )
                }
            }
        }
        if (particles.size > 160) {
            particles.subList(0, particles.size - 160).clear()
        }
    }

    private fun updatePopups(dt: Float) {
        val it = popups.iterator()
        while (it.hasNext()) {
            val p = it.next()
            val nl = p.life - dt
            if (nl <= 0f) it.remove()
            else {
                val idx = popups.indexOf(p)
                if (idx >= 0) popups[idx] = p.copy(y = p.y - 26f * dt, life = nl)
            }
        }
    }

    // --- Player Actions ---

    fun triggerAttack() {
        if (!alive || attackCooldown > 0f || drivingVehicleId != null) return
        val w = equippedWeapon
        attackCooldown = w.cooldown
        swingAnim = 1f

        if (w.usesAmmo) {
            if (ammo <= 0) {
                spawnPopup(playerX, playerY - 26f, "No Ammo!", false)
                return
            }
            ammo -= 1
            spawnProjectile(
                x = playerX + cos(playerHeading) * 18f,
                y = playerY + sin(playerHeading) * 18f,
                heading = playerHeading,
                speed = w.projectileSpeed,
                damage = w.damage,
                range = w.range,
                fromPlayer = true,
                isArrow = w == WeaponType.BOW
            )
            screenShake = maxOf(screenShake, if (w == WeaponType.RIFLE) 5.5f else 1.8f)
            return
        }

        // Melee swing hits wildlife, remote PvP targets, or harvestable resource
        var hitSomething = false
        for (i in wildlife.indices) {
            val entity = wildlife[i]
            if (!entity.alive) continue
            val d = hypot(entity.x - playerX, entity.y - playerY)
            if (d <= w.range + entity.kind.radius) {
                val angleTo = atan2(entity.y - playerY, entity.x - playerX)
                if (abs(WorldGenerator.normalizeAngle(angleTo - playerHeading)) < 1.15f || d < 36f) {
                    val pushX = (entity.x - playerX) / d.coerceAtLeast(1f)
                    val pushY = (entity.y - playerY) / d.coerceAtLeast(1f)
                    damageWildlife(i, w.damage, pushX * 160f, pushY * 160f)
                    hitSomething = true
                }
            }
        }

        if (!hitSomething && (activeServerMode == ServerMode.PVP || activeServerMode == ServerMode.HARDCORE)) {
            for (rp in remotePlayers) {
                if (!rp.alive) continue
                val d = hypot(rp.worldX.toFloat() - playerX, rp.worldY.toFloat() - playerY)
                if (d <= w.range + 18f) {
                    spawnPopup(rp.worldX.toFloat(), rp.worldY.toFloat() - 22f, "-${w.damage} PvP", false, true)
                    onPvpHit?.invoke(rp, w.damage)
                    hitSomething = true
                    break
                }
            }
        }

        if (!hitSomething) {
            val res = resources
                .filter { it.hp > 0 }
                .minByOrNull { hypot(it.x - playerX, it.y - playerY) }
            if (res != null && hypot(res.x - playerX, res.y - playerY) <= w.range + res.radius) {
                harvestResource(res.id)
            }
        }
    }

    fun triggerContextAction() {
        if (!alive) return
        val prompt = contextPrompt
        when (prompt.kind) {
            ContextActionKind.EXIT_VEHICLE -> {
                val idx = vehicles.indexOfFirst { it.id == drivingVehicleId }
                if (idx >= 0) {
                    val v = vehicles[idx]
                    vehicles[idx] = v.copy(occupied = false, speed = 0f, vx = 0f, vy = 0f)
                    playerX = v.x + cos(v.heading + 1.57f) * 34f
                    playerY = v.y + sin(v.heading + 1.57f) * 34f
                }
                drivingVehicleId = null
            }
            ContextActionKind.ENTER_VEHICLE -> {
                val idx = vehicles.indexOfFirst { it.id == prompt.targetId }
                if (idx >= 0) {
                    drivingVehicleId = prompt.targetId
                    val v = vehicles[idx]
                    vehicles[idx] = v.copy(occupied = true)
                    spawnPopup(v.x, v.y - 26f, v.kind.displayName, true)
                    checkMission("m_vehicle")
                }
            }
            ContextActionKind.CHOP, ContextActionKind.MINE, ContextActionKind.FORAGE, ContextActionKind.LOOT -> {
                harvestResource(prompt.resourceId)
            }
            ContextActionKind.DRINK -> {
                thirst = (thirst + 34f).coerceAtMost(100f)
                waterFlasks = (waterFlasks + 1).coerceAtMost(12)
                spawnPopup(playerX, playerY - 26f, "+34 Thirst  +1 Flask", true)
                checkMission("m_river")
            }
            ContextActionKind.NONE -> Unit
        }
    }

    private fun harvestResource(resourceId: Int) {
        val idx = resources.indexOfFirst { it.id == resourceId }
        if (idx < 0) return
        val r = resources[idx]
        if (r.hp <= 0) return

        val damage = 22 * equippedWeapon.harvestBonus
        val remaining = (r.hp - damage).coerceAtLeast(0)
        val kindColor = when (r.kind) {
            ResourceKind.TREE_PINE, ResourceKind.TREE_SPRUCE -> ParticleKind.WOOD_CHIP
            ResourceKind.BOULDER_STONE, ResourceKind.BOULDER_ORE -> ParticleKind.STONE_CHIP
            else -> ParticleKind.SPARK
        }
        repeat(5) {
            spawnParticle(r.x, r.y, (rng.nextFloat() - 0.5f) * 90f, (rng.nextFloat() - 0.5f) * 90f, 0.35f, 4f, kindColor)
        }
        screenShake = maxOf(screenShake, 2.2f)

        if (r.kind == ResourceKind.SUPPLY_CRATE) {
            resources[idx] = r.copy(hp = 0, respawnTimer = 95f)
            scrap += 6
            ammo += 10
            fuel += 22
            medkits += 1
            addXp(45)
            spawnPopup(r.x, r.y - 20f, "+6 Scrap  +10 Ammo  +22 Fuel", true)
            checkMission("m_salvage")
            return
        }

        if (remaining <= 0) {
            resources[idx] = r.copy(hp = 0, respawnTimer = 75f)
            when (r.kind) {
                ResourceKind.TREE_PINE, ResourceKind.TREE_SPRUCE -> {
                    wood += 5; fiber += 2
                    spawnPopup(r.x, r.y - 20f, "+5 Wood  +2 Fiber", true)
                }
                ResourceKind.BOULDER_STONE -> {
                    stone += 5
                    spawnPopup(r.x, r.y - 20f, "+5 Stone", true)
                }
                ResourceKind.BOULDER_ORE -> {
                    stone += 3; scrap += 4
                    spawnPopup(r.x, r.y - 20f, "+3 Stone  +4 Scrap", true)
                }
                ResourceKind.BERRY_BUSH -> {
                    berries += 4; fiber += 3
                    spawnPopup(r.x, r.y - 20f, "+4 Berries  +3 Fiber", true)
                }
                ResourceKind.SUPPLY_CRATE -> Unit
            }
            addXp(18)
        } else {
            resources[idx] = r.copy(hp = remaining, hitFlash = 1f)
            when (r.kind) {
                ResourceKind.TREE_PINE, ResourceKind.TREE_SPRUCE -> {
                    wood += 1
                    spawnPopup(r.x, r.y - 18f, "+1 Wood", true)
                }
                ResourceKind.BOULDER_STONE, ResourceKind.BOULDER_ORE -> {
                    stone += 1
                    spawnPopup(r.x, r.y - 18f, "+1 Stone", true)
                }
                ResourceKind.BERRY_BUSH -> {
                    berries += 2
                    spawnPopup(r.x, r.y - 18f, "+2 Berries", true)
                }
                ResourceKind.SUPPLY_CRATE -> Unit
            }
        }
    }

    private fun damageWildlife(index: Int, dmg: Int, pushVx: Float, pushVy: Float) {
        val w = wildlife[index]
        val newHp = (w.hp - dmg).coerceAtLeast(0)
        repeat(6) {
            spawnParticle(w.x, w.y, pushVx * 0.4f + (rng.nextFloat() - 0.5f) * 80f, pushVy * 0.4f + (rng.nextFloat() - 0.5f) * 80f, 0.35f, 4.5f, ParticleKind.BLOOD)
        }
        spawnPopup(w.x, w.y - 20f, "-$dmg", false, isCritical = dmg >= 48)
        screenShake = maxOf(screenShake, 3f)

        if (newHp <= 0) {
            wildlife[index] = w.copy(alive = false, hp = 0, respawnTimer = 55f)
            kills += 1
            when (w.kind) {
                WildlifeKind.STAG -> { meat += 4; fiber += 2; addXp(55); spawnPopup(w.x, w.y - 34f, "+4 Meat", true); checkMission("m_hunt") }
                WildlifeKind.WOLF -> { meat += 3; fiber += 3; addXp(75); spawnPopup(w.x, w.y - 34f, "+3 Meat  +75 XP", true); checkMission("m_hunt") }
                WildlifeKind.BEAR -> { meat += 7; fiber += 5; scrap += 4; addXp(180); spawnPopup(w.x, w.y - 34f, "APEX DOWN! +180 XP", true, true); checkMission("m_apex") }
                WildlifeKind.RAIDER -> { scrap += 6; ammo += 12; medkits += 1; fuel += 20; addXp(140); spawnPopup(w.x, w.y - 34f, "RAIDER LOOT +12 Ammo", true, true); checkMission("m_raider") }
            }
            onRequestSync?.invoke()
        } else {
            wildlife[index] = w.copy(hp = newHp, vx = pushVx, vy = pushVy, hitFlash = 1f)
        }
    }

    fun applyPlayerDamage(dmg: Int, source: String) {
        if (!alive) return
        val mitigated = if (drivingVehicleId != null) (dmg * 0.45f).toInt().coerceAtLeast(2) else dmg
        health = (health - mitigated).coerceAtLeast(0f)
        playerHitFlash = 1f
        screenShake = maxOf(screenShake, 6.5f)
        spawnPopup(playerX, playerY - 26f, "-$mitigated ($source)", false)
        if (health <= 0f) {
            alive = false
            onStatusBanner?.invoke("Downed by $source")
        }
    }

    fun respawn() {
        playerX = 1520f
        playerY = 1560f
        playerVx = 0f
        playerVy = 0f
        drivingVehicleId = null
        health = 100f
        hunger = 80f
        thirst = 80f
        stamina = 100f
        warmth = 80f
        alive = true
        onStatusBanner?.invoke("Respawned at Ranger Watchtower Clearing")
        onRequestSync?.invoke()
    }

    fun useQuickConsumable(kind: String) {
        when (kind) {
            "MED" -> if (medkits > 0) {
                medkits -= 1
                health = (health + 55f).coerceAtMost(100f)
                spawnPopup(playerX, playerY - 26f, "+55 HP", true)
            }
            "WATER" -> if (waterFlasks > 0) {
                waterFlasks -= 1
                thirst = (thirst + 42f).coerceAtMost(100f)
                spawnPopup(playerX, playerY - 26f, "+42 Thirst", true)
            }
            "FOOD" -> when {
                meat > 0 -> {
                    meat -= 1
                    hunger = (hunger + 36f).coerceAtMost(100f)
                    health = (health + 12f).coerceAtMost(100f)
                    spawnPopup(playerX, playerY - 26f, "+36 Hunger", true)
                }
                berries > 0 -> {
                    berries -= 1
                    hunger = (hunger + 16f).coerceAtMost(100f)
                    thirst = (thirst + 14f).coerceAtMost(100f)
                    spawnPopup(playerX, playerY - 26f, "+16 Food  +14 Water", true)
                }
            }
        }
    }

    fun canCraft(recipe: CraftingRecipe): Boolean =
        wood >= recipe.wood && stone >= recipe.stone && fiber >= recipe.fiber &&
            scrap >= recipe.scrap && meat >= recipe.meat && berries >= recipe.berries &&
            (recipe.weaponUnlock == null || recipe.weaponUnlock !in ownedWeapons)

    fun craft(recipe: CraftingRecipe): Boolean {
        if (!canCraft(recipe)) return false
        wood -= recipe.wood
        stone -= recipe.stone
        fiber -= recipe.fiber
        scrap -= recipe.scrap
        meat -= recipe.meat
        berries -= recipe.berries
        recipe.weaponUnlock?.let { w ->
            if (w !in ownedWeapons) ownedWeapons.add(w)
            equippedWeapon = w
        }
        ammo += recipe.grantAmmo
        medkits += recipe.grantMedkit
        fuel += recipe.grantFuel
        waterFlasks += recipe.grantWater
        if (recipe.healAmount > 0) health = (health + recipe.healAmount).coerceAtMost(100f)
        if (recipe.hungerRestore > 0) hunger = (hunger + recipe.hungerRestore).coerceAtMost(100f)
        if (recipe.thirstRestore > 0) thirst = (thirst + recipe.thirstRestore).coerceAtMost(100f)
        addXp(30)
        spawnPopup(playerX, playerY - 28f, "Crafted ${recipe.title}", true)
        onRequestSync?.invoke()
        return true
    }

    fun consumeBuildCost(type: StructureType): Boolean {
        if (wood < type.woodCost || stone < type.stoneCost || scrap < type.scrapCost || fiber < type.fiberCost) return false
        wood -= type.woodCost
        stone -= type.stoneCost
        scrap -= type.scrapCost
        fiber -= type.fiberCost
        return true
    }

    private fun checkMission(missionId: String) {
        if (missionId in completedMissionIds) return
        val m = SURVIVAL_MISSIONS.firstOrNull { it.id == missionId } ?: return
        completedMissionIds.add(missionId)
        addXp(m.xpReward)
        val next = SURVIVAL_MISSIONS.firstOrNull { it.id !in completedMissionIds }
        activeMissionId = next?.id ?: m.id
        onMissionCompleted?.invoke(m)
        onRequestSync?.invoke()
    }

    private fun addXp(amount: Int) {
        xp += amount
        val newLevel = 1 + (xp / 350)
        if (newLevel > level) {
            level = newLevel
            health = 100f
            onStatusBanner?.invoke("LEVEL UP! Survivor Rank $level")
        }
    }

    private fun spawnProjectile(
        x: Float, y: Float, heading: Float, speed: Float,
        damage: Int, range: Float, fromPlayer: Boolean, isArrow: Boolean
    ) {
        projectiles.add(
            Projectile(
                id = nextProjectileId++,
                x = x,
                y = y,
                vx = cos(heading) * speed,
                vy = sin(heading) * speed,
                damage = damage,
                rangeRemaining = range,
                fromPlayer = fromPlayer,
                isArrow = isArrow
            )
        )
    }

    private fun spawnParticle(x: Float, y: Float, vx: Float, vy: Float, life: Float, size: Float, kind: ParticleKind) {
        particles.add(Particle(x, y, vx, vy, life, life, size, kind))
    }

    private fun spawnPopup(x: Float, y: Float, text: String, isPositive: Boolean, isCritical: Boolean = false) {
        popups.add(FloatingPopup(nextPopupId++, x, y, text, 1.35f, isPositive, isCritical))
    }

    fun formattedClock(): String {
        val h = timeOfDayHours.toInt().coerceIn(0, 23)
        val m = ((timeOfDayHours - h) * 60f).toInt().coerceIn(0, 59)
        return "%02d:%02d".format(h, m)
    }
}
