package com.example.engine3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

const val WORLD_HALF = 160f
const val WORLD_SPAN = 320f
const val WATER_LEVEL = -0.45f

enum class FrontierWeapon(
    val displayName: String,
    val shortName: String,
    val damage: Int,
    val range: Float,
    val cooldown: Float,
    val spread: Float,
    val pellets: Int,
    val usesAmmo: Boolean,
    val zoomFov: Float
) {
    CATTLEMAN("Cattleman Revolver", "REV", 42, 72f, 0.36f, 0.018f, 1, true, 52f),
    REPEATER("Lancaster Repeater", "REP", 64, 115f, 0.48f, 0.008f, 1, true, 36f),
    SHOTGUN("Sawed-Off Shotgun", "SHG", 24, 28f, 0.68f, 0.085f, 5, true, 54f),
    BOW("Hunting Bow", "BOW", 58, 78f, 0.58f, 0.010f, 1, true, 42f),
    KNIFE("Bowie Knife", "KNF", 40, 4.2f, 0.30f, 0f, 1, false, 58f)
}

enum class FrontierBiome(val displayName: String) {
    TOWN("Timberline Town"),
    CANYON("Red Canyon Mesas"),
    PLAINS("Heartland Plains"),
    TIMBER("Big Valley Pines"),
    RIVER("Copper Creek"),
    SNOW_PASS("Grizzly Pass")
}

enum class FrontierWeather(val displayName: String, val fogDensity: Float) {
    GOLDEN_CLEAR("Clear Sunset", 0.0062f),
    DUST_FOG("Canyon Haze", 0.0155f),
    PRAIRIE_RAIN("Frontier Rain", 0.0115f),
    THUNDERSTORM("Dust Storm", 0.0185f)
}

data class FrontierBuilding(
    val id: String,
    val name: String,
    val x: Float,
    val z: Float,
    val width: Float,
    val depth: Float,
    val height: Float,
    val kind: BuildingKind
)

enum class BuildingKind { SALOON, SHERIFF, STORE, BANK, WATER_TOWER, DEPOT, BARN, SHACK }

data class FrontierProp(
    val x: Float,
    val z: Float,
    val scale: Float,
    val rotY: Float,
    val kind: PropKind
)

enum class PropKind { PINE_TREE, CACTUS, RED_BUTTE, BOULDER, CAMPFIRE, FENCE_X, FENCE_Z }

enum class NpcKind(
    val displayName: String,
    val maxHp: Int,
    val speed: Float,
    val damage: Int,
    val radius: Float,
    val hostile: Boolean,
    val rewardCash: Int,
    val rewardXp: Int
) {
    OUTLAW("Red Canyon Outlaw", 90, 6.2f, 12, 0.9f, true, 35, 110),
    LAWMAN("Town Lawman", 100, 5.5f, 10, 0.9f, false, 0, 0),
    BISON("Plains Bison", 180, 6.0f, 18, 1.55f, false, 28, 95),
    DEER("Whitetail Deer", 50, 9.5f, 0, 0.85f, false, 16, 55),
    WOLF("Timber Wolf", 72, 8.8f, 11, 0.8f, true, 20, 75),
    GRIZZLY("Grizzly Bear", 220, 7.2f, 24, 1.6f, true, 65, 210)
}

data class FrontierNpc(
    val id: Int,
    val kind: NpcKind,
    val x: Float,
    val z: Float,
    val heading: Float,
    val hp: Int = kind.maxHp,
    val maxHp: Int = kind.maxHp,
    val homeX: Float = x,
    val homeZ: Float = z,
    val targetX: Float = x,
    val targetZ: Float = z,
    val attackCooldown: Float = 0f,
    val hitFlash: Float = 0f,
    val alive: Boolean = true,
    val respawnTimer: Float = 0f,
    val animPhase: Float = 0f,
    val deadEyeMarked: Boolean = false
)

data class DeadEyeMarkerScreen(
    val npcId: Int,
    val screenX: Float,
    val screenY: Float
)

data class BulletTracer3D(
    val x1: Float, val y1: Float, val z1: Float,
    val x2: Float, val y2: Float, val z2: Float,
    val life: Float, val maxLife: Float,
    val isEnemy: Boolean = false
)

data class Particle3D(
    val x: Float, val y: Float, val z: Float,
    val vx: Float, val vy: Float, val vz: Float,
    val life: Float, val maxLife: Float,
    val size: Float,
    val r: Float, val g: Float, val b: Float
)

data class FrontierMission(
    val id: String,
    val title: String,
    val objective: String,
    val x: Float,
    val z: Float,
    val cashReward: Int,
    val xpReward: Int
)

val FRONTIER_MISSIONS = listOf(
    FrontierMission("fm_saloon", "Timberline Trouble", "Ride into Main Street & clear the Red Canyon Outlaws", 0f, -6f, 120, 200),
    FrontierMission("fm_creek", "Copper Creek Ford", "Cross Copper Creek to the West Mesa trail", -28f, 14f, 95, 160),
    FrontierMission("fm_hideout", "Red Canyon Hideout", "Storm the outlaw camp beneath the western mesas", -68f, -24f, 220, 320),
    FrontierMission("fm_bison", "Heartland Hunt", "Hunt a Plains Bison across the golden eastern prairie", 58f, 26f, 150, 220),
    FrontierMission("fm_depot", "Blackwater Siding", "Clear bandits raiding the northern train depot", 0f, -52f, 240, 340),
    FrontierMission("fm_grizzly", "Grizzly Pass", "Defeat the apex Grizzly Bear on the snowy ridge", 52f, -92f, 380, 520)
)

object FrontierWorld {

    private const val SEED = 1899L

    fun toCloudX(x: Float): Double = ((x + WORLD_HALF) / WORLD_SPAN * 3200f).toDouble().coerceIn(0.0, 3200.0)
    fun toCloudY(z: Float): Double = ((z + WORLD_HALF) / WORLD_SPAN * 3200f).toDouble().coerceIn(0.0, 3200.0)
    fun fromCloudX(cx: Double): Float = ((cx / 3200.0) * WORLD_SPAN - WORLD_HALF).toFloat().coerceIn(-WORLD_HALF + 8f, WORLD_HALF - 8f)
    fun fromCloudZ(cy: Double): Float = ((cy / 3200.0) * WORLD_SPAN - WORLD_HALF).toFloat().coerceIn(-WORLD_HALF + 8f, WORLD_HALF - 8f)

    private fun hash(ix: Int, iz: Int): Float {
        var n = ix * 374761393L + iz * 668265263L + SEED * 1442695041L
        n = (n xor (n shr 13)) * 1274126177L
        n = n xor (n shr 16)
        return ((n and 0x7FFFFFFFL).toFloat() / 0x7FFFFFFFL.toFloat())
    }

    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    fun noise(x: Float, z: Float, scale: Float): Float {
        val sx = x / scale
        val sz = z / scale
        val x0 = floor(sx).toInt()
        val z0 = floor(sz).toInt()
        val fx = smooth(sx - x0)
        val fz = smooth(sz - z0)
        val v00 = hash(x0, z0)
        val v10 = hash(x0 + 1, z0)
        val v01 = hash(x0, z0 + 1)
        val v11 = hash(x0 + 1, z0 + 1)
        val nx0 = v00 + (v10 - v00) * fx
        val nx1 = v01 + (v11 - v01) * fx
        return nx0 + (nx1 - nx0) * fz
    }

    fun riverCenterX(z: Float): Float =
        -32f + sin(z * 0.032f) * 11f + cos(z * 0.014f) * 6f

    fun isInRiver(x: Float, z: Float): Boolean =
        abs(x - riverCenterX(z)) < 5.6f

    fun isOnRoad(x: Float, z: Float): Boolean {
        // Main street N-S running through Timberline Town
        if (abs(x) < 4.5f && z in -72f..62f) return true
        // West canyon road crossing Copper Creek to Hideout
        if (abs(z - 12f) < 3.6f && x in -82f..55f) return true
        // Depot railroad bed E-W
        if (abs(z + 52f) < 3.8f && x in -115f..115f) return true
        return false
    }

    fun elevationAt(x: Float, z: Float): Float {
        val townDist = hypot(x, z)
        val townFlatten = ((townDist - 19f) / 14f).coerceIn(0f, 1f)

        var h = (noise(x, z, 52f) * 2.6f + noise(x, z, 19f) * 1.1f) - 1.1f
        h *= townFlatten

        // Red-rock stepped mesas rising dramatically in the west!
        if (x < -44f) {
            val wFactor = ((-x - 44f) / 68f).coerceIn(0f, 1f)
            val rawMesa = wFactor * 14f + noise(x, z, 28f) * 5.5f
            // Flat-top mesa step curve
            val stepped = when {
                rawMesa > 9.5f -> 10.5f + (rawMesa - 9.5f) * 0.25f
                rawMesa > 5.0f -> 5.5f + (rawMesa - 5.0f) * 0.85f
                else -> rawMesa
            }
            h += stepped * smooth(wFactor)
        }

        // Snowy Big Valley / Grizzly mountain range in the north!
        if (z < -62f) {
            val nFactor = ((-z - 62f) / 72f).coerceIn(0f, 1f)
            val ridge = nFactor * nFactor * 22f + noise(x, z, 24f) * 6.5f * nFactor
            h += ridge
        }

        // Rolling golden hills on outer East/South horizon
        val edgeDist = max(abs(x), abs(z))
        if (edgeDist > 118f) {
            val eFactor = ((edgeDist - 118f) / 42f).coerceIn(0f, 1f)
            h += eFactor * eFactor * 14f
        }

        // Carve Copper Creek river channel
        val rDist = abs(x - riverCenterX(z))
        if (rDist < 12f) {
            val channel = (1f - rDist / 12f).coerceIn(0f, 1f)
            h = h * (1f - channel * 0.9f) + (-1.75f * channel)
        }

        // Keep town basin gently flat around Y = 0.0
        if (townDist < 18f) {
            h *= (townDist / 18f) * 0.1f
        }

        return h
    }

    fun normalAt(x: Float, z: Float): Triple<Float, Float, Float> {
        val e = 0.8f
        val hL = elevationAt(x - e, z)
        val hR = elevationAt(x + e, z)
        val hD = elevationAt(x, z - e)
        val hU = elevationAt(x, z + e)
        val nx = hL - hR
        val ny = 2f * e
        val nz = hD - hU
        val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        return Triple(nx / len, ny / len, nz / len)
    }

    fun biomeAt(x: Float, z: Float): FrontierBiome {
        if (isInRiver(x, z)) return FrontierBiome.RIVER
        if (hypot(x, z) < 24f) return FrontierBiome.TOWN
        if (z < -76f) return FrontierBiome.SNOW_PASS
        if (z < -38f || x > 32f && z < 8f) return FrontierBiome.TIMBER
        if (x < -42f) return FrontierBiome.CANYON
        return FrontierBiome.PLAINS
    }

    val buildings: List<FrontierBuilding> = listOf(
        FrontierBuilding("saloon", "Timberline Saloon", -11.5f, -6f, 11f, 13f, 7.2f, BuildingKind.SALOON),
        FrontierBuilding("sheriff", "Sheriff & Jail", 11f, -8f, 9f, 9.5f, 4.6f, BuildingKind.SHERIFF),
        FrontierBuilding("store", "General Store", -11f, 11f, 9.5f, 10f, 4.8f, BuildingKind.STORE),
        FrontierBuilding("bank", "Frontier Bank", 11.5f, 10f, 10f, 11f, 6.2f, BuildingKind.BANK),
        FrontierBuilding("wtower", "Water Tower", 22f, -2f, 4.4f, 4.4f, 11.5f, BuildingKind.WATER_TOWER),
        FrontierBuilding("depot", "Blackwater Depot", 0f, -59f, 17f, 8.5f, 5.4f, BuildingKind.DEPOT),
        FrontierBuilding("barn", "Heartland Barn", 44f, 34f, 13f, 15f, 7.5f, BuildingKind.BARN),
        FrontierBuilding("hideout", "Canyon Hideout", -68f, -24f, 8.5f, 7f, 4.2f, BuildingKind.SHACK)
    )

    val campfires: List<Pair<Float, Float>> = listOf(
        Pair(2.5f, 18f),       // Spawn welcome campfire overlooking town!
        Pair(-62f, -18f),      // Red Canyon Gang camp
        Pair(36f, 28f),        // Heartland ranch camp
        Pair(8f, -44f),        // Depot guard fire
        Pair(-18f, -14f)       // Saloon back-alley lantern fire
    )

    val props: List<FrontierProp> by lazy {
        val rng = Random(SEED + 101)
        val list = mutableListOf<FrontierProp>()

        // Campfires
        campfires.forEach { (cx, cz) -> list.add(FrontierProp(cx, cz, 1f, 0f, PropKind.CAMPFIRE)) }

        // Ranch corral fences
        for (i in 0 until 6) {
            list.add(FrontierProp(32f + i * 4f, 42f, 1f, 0f, PropKind.FENCE_X))
            list.add(FrontierProp(32f, 24f + i * 3.6f, 1f, 0f, PropKind.FENCE_Z))
        }
        // Main street hitching posts
        list.add(FrontierProp(-6.2f, -6f, 1f, 0f, PropKind.FENCE_Z))
        list.add(FrontierProp(6.2f, -8f, 1f, 0f, PropKind.FENCE_Z))
        list.add(FrontierProp(-6.2f, 11f, 1f, 0f, PropKind.FENCE_Z))

        // Dramatic Red-Rock Canyon Buttes in the west
        val butteSpots = listOf(
            -56f to 36f, -74f to 22f, -88f to -12f, -62f to -46f,
            -95f to -54f, -84f to 56f, -48f to 62f
        )
        butteSpots.forEach { (bx, bz) ->
            list.add(FrontierProp(bx, bz, 5.5f + rng.nextFloat() * 4.5f, rng.nextFloat() * 6.28f, PropKind.RED_BUTTE))
        }

        // Dense Ponderosa Pines in Big Valley & Mountain foothills
        var count = 0
        var attempts = 0
        while (count < 165 && attempts < 1000) {
            attempts++
            val px = (rng.nextFloat() * 260f) - 130f
            val pz = (rng.nextFloat() * 260f) - 130f
            if (hypot(px, pz) < 25f || isInRiver(px, pz) || isOnRoad(px, pz)) continue
            if (buildings.any { hypot(px - it.x, pz - it.z) < 13f }) continue
            val elev = elevationAt(px, pz)
            val kind = when {
                px < -42f && rng.nextFloat() < 0.72f -> PropKind.CACTUS
                elev > 13f -> PropKind.BOULDER
                pz < -28f || (px > 18f && pz < 18f) -> if (rng.nextFloat() < 0.85f) PropKind.PINE_TREE else PropKind.BOULDER
                rng.nextFloat() < 0.36f -> PropKind.CACTUS
                rng.nextFloat() < 0.65f -> PropKind.BOULDER
                else -> PropKind.PINE_TREE
            }
            list.add(FrontierProp(px, pz, 0.85f + rng.nextFloat() * 0.65f, rng.nextFloat() * 6.28f, kind))
            count++
        }
        list
    }

    fun initialNpcs(): List<FrontierNpc> {
        var id = 1
        return listOf(
            // Outlaws in Timberline ambush & Hideout & Depot
            FrontierNpc(id++, NpcKind.OUTLAW, -4f, -12f, 0.2f),
            FrontierNpc(id++, NpcKind.OUTLAW, 5f, -18f, 3.0f),
            FrontierNpc(id++, NpcKind.OUTLAW, -64f, -18f, 1.1f),
            FrontierNpc(id++, NpcKind.OUTLAW, -72f, -28f, -0.5f),
            FrontierNpc(id++, NpcKind.OUTLAW, -58f, -26f, 2.2f),
            FrontierNpc(id++, NpcKind.OUTLAW, -8f, -52f, 1.5f),
            FrontierNpc(id++, NpcKind.OUTLAW, 10f, -50f, -1.2f),
            // Friendly town lawmen
            FrontierNpc(id++, NpcKind.LAWMAN, 7f, -5f, -1.5f),
            FrontierNpc(id++, NpcKind.LAWMAN, -6f, 16f, 1.2f),
            // Plains Bison herd
            FrontierNpc(id++, NpcKind.BISON, 56f, 24f, 0.6f),
            FrontierNpc(id++, NpcKind.BISON, 62f, 29f, -0.8f),
            FrontierNpc(id++, NpcKind.BISON, 51f, 31f, 1.9f),
            // Whitetail Deer
            FrontierNpc(id++, NpcKind.DEER, 24f, 20f, 0.4f),
            FrontierNpc(id++, NpcKind.DEER, 30f, -22f, -1.1f),
            FrontierNpc(id++, NpcKind.DEER, -16f, 38f, 2.4f),
            FrontierNpc(id++, NpcKind.DEER, -44f, 8f, -0.3f),
            // Wolves & Grizzly in Big Valley pine forest
            FrontierNpc(id++, NpcKind.WOLF, 26f, -46f, 0.8f),
            FrontierNpc(id++, NpcKind.WOLF, 34f, -52f, -1.8f),
            FrontierNpc(id++, NpcKind.WOLF, -28f, -72f, 1.1f),
            FrontierNpc(id++, NpcKind.GRIZZLY, 52f, -92f, 2.1f),
            FrontierNpc(id++, NpcKind.GRIZZLY, -14f, -96f, -0.7f)
        )
    }

    fun normalizeAngle(a: Float): Float {
        var out = a
        while (out > PI) out -= (2.0 * PI).toFloat()
        while (out < -PI) out += (2.0 * PI).toFloat()
        return out
    }
}
