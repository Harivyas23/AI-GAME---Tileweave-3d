package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object WorldGenerator {

    private const val WORLD_SEED = 73319L

    fun hash2D(ix: Int, iy: Int, seed: Long = WORLD_SEED): Float {
        var n = ix * 374761393L + iy * 668265263L + seed * 1442695041L
        n = (n xor (n shr 13)) * 1274126177L
        n = n xor (n shr 16)
        return ((n and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat())
    }

    private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

    fun valueNoise(x: Float, y: Float, scale: Float, seed: Long = WORLD_SEED): Float {
        val sx = x / scale
        val sy = y / scale
        val x0 = kotlin.math.floor(sx).toInt()
        val y0 = kotlin.math.floor(sy).toInt()
        val fx = smoothstep(sx - x0)
        val fy = smoothstep(sy - y0)

        val v00 = hash2D(x0, y0, seed)
        val v10 = hash2D(x0 + 1, y0, seed)
        val v01 = hash2D(x0, y0 + 1, seed)
        val v11 = hash2D(x0 + 1, y0 + 1, seed)

        val nx0 = v00 + (v10 - v00) * fx
        val nx1 = v01 + (v11 - v01) * fx
        return nx0 + (nx1 - nx0) * fy
    }

    fun elevationAt(x: Float, y: Float): Float {
        val base = valueNoise(x, y, 640f) * 0.55f +
            valueNoise(x, y, 240f, WORLD_SEED + 19) * 0.30f +
            valueNoise(x, y, 90f, WORLD_SEED + 73) * 0.15f
        // Boost northeast & north edges into jagged alpine ridges
        val northFactor = (1f - (y / WORLD_SIZE)).coerceIn(0f, 1f)
        val eastFactor = (x / WORLD_SIZE).coerceIn(0f, 1f)
        val ridgeBonus = (northFactor * 0.32f + eastFactor * northFactor * 0.28f)
        return (base + ridgeBonus).coerceIn(0f, 1f)
    }

    val riverPoints: List<RiverPoint> by lazy {
        val pts = mutableListOf<RiverPoint>()
        val steps = 42
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val y = t * WORLD_SIZE
            val x = 1160f + sin(t * PI * 2.45f).toFloat() * 240f + cos(t * PI * 1.15f).toFloat() * 110f
            val nextT = (t + 0.025f).coerceAtMost(1f)
            val nextY = nextT * WORLD_SIZE
            val nextX = 1160f + sin(nextT * PI * 2.45f).toFloat() * 240f + cos(nextT * PI * 1.15f).toFloat() * 110f
            val dx = nextX - x
            val dy = nextY - y
            val len = hypot(dx, dy).coerceAtLeast(0.001f)
            val width = 108f + sin(t * PI * 4.2f).toFloat() * 24f
            pts.add(RiverPoint(x, y, width, dx / len, dy / len))
        }
        pts
    }

    val buildings: List<WorldBuilding> = listOf(
        WorldBuilding("b_watchtower", "Ranger Watchtower", 1560f, 1400f, 130f, 110f),
        WorldBuilding("b_mill", "Mill Foundry Ruins", 2120f, 1140f, 220f, 140f, isRoofOpen = true),
        WorldBuilding("b_hydro", "Hydro Station", 880f, 980f, 180f, 130f),
        WorldBuilding("b_depot", "Supply Depot", 1840f, 2140f, 175f, 125f, isRoofOpen = true),
        WorldBuilding("b_gas", "Timberline Gas Shack", 720f, 2180f, 150f, 100f)
    )

    val roads: List<RoadSegment> = listOf(
        RoadSegment(1560f, 1560f, 1560f, 1400f, 52f),
        RoadSegment(1560f, 1560f, 2120f, 1140f, 48f),
        RoadSegment(1560f, 1560f, 1840f, 2140f, 52f),
        RoadSegment(1560f, 1560f, 1240f, 1760f, 48f),
        RoadSegment(1240f, 1760f, 720f, 2180f, 48f),
        RoadSegment(880f, 980f, 1240f, 1340f, 46f),
        RoadSegment(1240f, 1340f, 1560f, 1400f, 46f)
    )

    fun riverSampleNear(x: Float, y: Float): Pair<Float, RiverPoint> {
        var bestDist = Float.MAX_VALUE
        var bestPt = riverPoints.first()
        for (pt in riverPoints) {
            val d = hypot(x - pt.x, y - pt.y)
            if (d < bestDist) {
                bestDist = d
                bestPt = pt
            }
        }
        return bestDist to bestPt
    }

    fun isInRiver(x: Float, y: Float): Boolean {
        val (d, pt) = riverSampleNear(x, y)
        return d < pt.width * 0.5f
    }

    fun isNearRiverBank(x: Float, y: Float): Boolean {
        val (d, pt) = riverSampleNear(x, y)
        return d < pt.width * 0.85f
    }

    fun isOnRoad(x: Float, y: Float): Boolean {
        for (r in roads) {
            if (distanceToSegment(x, y, r.x1, r.y1, r.x2, r.y2) < r.width * 0.55f) return true
        }
        return false
    }

    fun isInsideBuilding(x: Float, y: Float): Boolean {
        for (b in buildings) {
            val hw = b.width * 0.5f
            val hh = b.height * 0.5f
            if (x in (b.x - hw)..(b.x + hw) && y in (b.y - hh)..(b.y + hh)) return true
        }
        return false
    }

    fun distanceToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        val lenSq = dx * dx + dy * dy
        if (lenSq < 0.001f) return hypot(px - x1, py - y1)
        val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
        return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
    }

    fun biomeAt(x: Float, y: Float): WorldBiome {
        if (isInRiver(x, y)) return WorldBiome.RIVER
        if (isInsideBuilding(x, y)) return WorldBiome.OUTPOST
        val elev = elevationAt(x, y)
        return when {
            elev > 0.72f -> WorldBiome.MOUNTAIN
            elev > 0.53f -> WorldBiome.FOREST
            else -> WorldBiome.MEADOW
        }
    }

    fun generateResources(): List<WorldResource> {
        val rng = Random(WORLD_SEED + 404)
        val list = mutableListOf<WorldResource>()
        var nextId = 1

        // Spawn guaranteed supply crates near every outpost
        for (b in buildings) {
            list.add(
                WorldResource(
                    id = nextId++,
                    kind = ResourceKind.SUPPLY_CRATE,
                    x = b.x + rng.nextFloat() * 48f - 24f,
                    y = b.y + rng.nextFloat() * 34f - 17f,
                    radius = 16f,
                    hp = 1,
                    maxHp = 1
                )
            )
            list.add(
                WorldResource(
                    id = nextId++,
                    kind = ResourceKind.SUPPLY_CRATE,
                    x = b.x + b.width * 0.3f,
                    y = b.y - b.height * 0.2f,
                    radius = 16f,
                    hp = 1,
                    maxHp = 1
                )
            )
        }

        // Dense trees, boulders, and berry bushes across the valley
        var attempts = 0
        while (list.size < 245 && attempts < 1400) {
            attempts++
            val x = 140f + rng.nextFloat() * (WORLD_SIZE - 280f)
            val y = 140f + rng.nextFloat() * (WORLD_SIZE - 280f)

            // Keep spawn clearing clean
            if (hypot(x - 1520f, y - 1560f) < 96f) continue
            if (isInRiver(x, y) || isOnRoad(x, y) || isInsideBuilding(x, y)) continue
            if (list.any { hypot(it.x - x, it.y - y) < 62f }) continue

            val elev = elevationAt(x, y)
            val roll = rng.nextFloat()
            val kind = when {
                elev > 0.72f -> if (roll < 0.45f) ResourceKind.BOULDER_ORE else ResourceKind.BOULDER_STONE
                roll < 0.42f -> ResourceKind.TREE_PINE
                roll < 0.72f -> ResourceKind.TREE_SPRUCE
                roll < 0.85f -> ResourceKind.BERRY_BUSH
                roll < 0.94f -> ResourceKind.BOULDER_STONE
                else -> ResourceKind.BOULDER_ORE
            }
            val (radius, hp) = when (kind) {
                ResourceKind.TREE_PINE -> 20f to 60
                ResourceKind.TREE_SPRUCE -> 22f to 75
                ResourceKind.BOULDER_STONE -> 22f to 80
                ResourceKind.BOULDER_ORE -> 24f to 105
                ResourceKind.BERRY_BUSH -> 14f to 25
                ResourceKind.SUPPLY_CRATE -> 16f to 1
            }
            list.add(
                WorldResource(
                    id = nextId++,
                    kind = kind,
                    x = x,
                    y = y,
                    radius = radius,
                    hp = hp,
                    maxHp = hp,
                    swayPhase = rng.nextFloat() * 6.28f
                )
            )
        }
        return list
    }

    fun generateVehicles(): List<WorldVehicle> = listOf(
        WorldVehicle("v_truck_spawn", VehicleKind.TRUCK_4X4, 1480f, 1780f, heading = -0.35f, fuel = 92f),
        WorldVehicle("v_atv_mill", VehicleKind.ATV, 2005f, 1215f, heading = 2.1f, fuel = 80f),
        WorldVehicle("v_truck_depot", VehicleKind.TRUCK_4X4, 1720f, 2060f, heading = 1.2f, fuel = 74f),
        WorldVehicle("v_atv_gas", VehicleKind.ATV, 825f, 2110f, heading = -0.6f, fuel = 88f)
    )

    fun generateWildlife(): List<WildlifeEntity> {
        val rng = Random(WORLD_SEED + 888)
        val entities = mutableListOf<WildlifeEntity>()
        var nextId = 1

        // Passive Stag herds
        val stagCenters = listOf(1820f to 1440f, 1340f to 1980f, 680f to 1640f, 2180f to 1880f)
        stagCenters.forEach { (cx, cy) ->
            repeat(3) {
                val x = cx + rng.nextFloat() * 140f - 70f
                val y = cy + rng.nextFloat() * 140f - 70f
                entities.add(WildlifeEntity(nextId++, WildlifeKind.STAG, x, y, animPhase = rng.nextFloat() * 6f))
            }
        }

        // Grey Wolf packs
        val wolfCenters = listOf(1900f to 1320f, 920f to 1460f, 2240f to 2280f, 1520f to 900f)
        wolfCenters.forEach { (cx, cy) ->
            repeat(2) {
                val x = cx + rng.nextFloat() * 120f - 60f
                val y = cy + rng.nextFloat() * 120f - 60f
                entities.add(WildlifeEntity(nextId++, WildlifeKind.WOLF, x, y, animPhase = rng.nextFloat() * 6f))
            }
        }

        // Apex Grizzly Bears on mountain ridges
        val bearSpots = listOf(2560f to 720f, 2320f to 840f, 520f to 760f)
        bearSpots.forEach { (bx, by) ->
            entities.add(WildlifeEntity(nextId++, WildlifeKind.BEAR, bx, by, animPhase = rng.nextFloat() * 6f))
        }

        // Armed Outpost Raiders
        val raiderSpots = listOf(
            850f to 940f, 960f to 1050f,
            2080f to 1080f, 2180f to 1180f,
            1880f to 2190f
        )
        raiderSpots.forEach { (rx, ry) ->
            entities.add(WildlifeEntity(nextId++, WildlifeKind.RAIDER, rx, ry, animPhase = rng.nextFloat() * 6f))
        }

        return entities
    }

    fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a > PI) a -= (2.0 * PI).toFloat()
        while (a < -PI) a += (2.0 * PI).toFloat()
        return a
    }

    fun terrainTint(x: Float, y: Float, weather: WeatherState): Float {
        val wet = if (weather == WeatherState.RAIN || weather == WeatherState.STORM) 1f else 0f
        return sqrt((x * 0.001f) * (y * 0.001f)) * 0.01f + wet
    }
}
