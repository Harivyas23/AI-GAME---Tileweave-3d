package com.example.game

import androidx.compose.runtime.Immutable
import com.example.data.StructureType
import com.example.data.WeaponType

const val WORLD_SIZE = 3200f

enum class WorldBiome(val displayName: String) {
    FOREST("Old-Growth Pine"),
    MEADOW("Alpine Meadow"),
    MOUNTAIN("Granite Ridge"),
    RIVER("Glacial River"),
    OUTPOST("Abandoned Ruins")
}

enum class WeatherState(val displayName: String, val tempDelta: Float, val visibility: Float, val traction: Float) {
    CLEAR("Clear", 2f, 1.0f, 1.0f),
    FOG("Dense Fog", -3f, 0.56f, 0.94f),
    RAIN("Heavy Rain", -7f, 0.72f, 0.74f),
    STORM("Thunderstorm", -13f, 0.5f, 0.62f)
}

enum class ResourceKind { TREE_PINE, TREE_SPRUCE, BOULDER_STONE, BOULDER_ORE, BERRY_BUSH, SUPPLY_CRATE }

@Immutable
data class WorldResource(
    val id: Int,
    val kind: ResourceKind,
    val x: Float,
    val y: Float,
    val radius: Float,
    val hp: Int,
    val maxHp: Int,
    val respawnTimer: Float = 0f,
    val swayPhase: Float = 0f,
    val hitFlash: Float = 0f
)

@Immutable
data class WorldBuilding(
    val id: String,
    val name: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val isRoofOpen: Boolean = false
)

enum class VehicleKind(
    val displayName: String,
    val maxSpeed: Float,
    val accel: Float,
    val brake: Float,
    val turnRate: Float,
    val length: Float,
    val width: Float,
    val fuelBurnRate: Float
) {
    TRUCK_4X4("Ranger 4x4", 265f, 220f, 340f, 2.3f, 58f, 30f, 1.4f),
    ATV("Trail ATV", 300f, 270f, 360f, 3.1f, 38f, 22f, 0.95f)
}

@Immutable
data class WorldVehicle(
    val id: String,
    val kind: VehicleKind,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val heading: Float = 0f,
    val speed: Float = 0f,
    val fuel: Float = 100f,
    val hp: Int = 100,
    val occupied: Boolean = false,
    val headlightsOn: Boolean = false
)

enum class WildlifeKind(
    val displayName: String,
    val maxHp: Int,
    val speed: Float,
    val damage: Int,
    val radius: Float,
    val aggroRange: Float,
    val isHostile: Boolean
) {
    STAG("Alpine Stag", 55, 138f, 0, 14f, 165f, false),
    WOLF("Grey Wolf", 68, 168f, 11, 13f, 235f, true),
    BEAR("Grizzly Bear", 185, 118f, 22, 22f, 210f, true),
    RAIDER("Outpost Raider", 95, 128f, 14, 15f, 310f, true)
}

enum class AiState { IDLE, PATROL, FLEE, CHASE, ATTACK, RETREAT }

@Immutable
data class WildlifeEntity(
    val id: Int,
    val kind: WildlifeKind,
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val heading: Float = 0f,
    val hp: Int = kind.maxHp,
    val maxHp: Int = kind.maxHp,
    val state: AiState = AiState.PATROL,
    val homeX: Float = x,
    val homeY: Float = y,
    val targetX: Float = x,
    val targetY: Float = y,
    val attackCooldown: Float = 0f,
    val hitFlash: Float = 0f,
    val alive: Boolean = true,
    val respawnTimer: Float = 0f,
    val animPhase: Float = 0f
)

@Immutable
data class BuiltStructure(
    val id: String,
    val type: StructureType,
    val x: Float,
    val y: Float,
    val rotation: Float,
    val hp: Int,
    val maxHp: Int,
    val ownerId: String = ""
)

@Immutable
data class Projectile(
    val id: Int,
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val damage: Int,
    val rangeRemaining: Float,
    val fromPlayer: Boolean,
    val isArrow: Boolean
)

enum class ParticleKind { SPARK, WOOD_CHIP, STONE_CHIP, BLOOD, EMBER, SMOKE, RIPPLE, SPLASH, TRACK }

@Immutable
data class Particle(
    val x: Float,
    val y: Float,
    val vx: Float,
    val vy: Float,
    val life: Float,
    val maxLife: Float,
    val size: Float,
    val kind: ParticleKind
)

@Immutable
data class FloatingPopup(
    val id: Int,
    val x: Float,
    val y: Float,
    val text: String,
    val life: Float,
    val isPositive: Boolean,
    val isCritical: Boolean = false
)

@Immutable
data class RiverPoint(val x: Float, val y: Float, val width: Float, val flowX: Float, val flowY: Float)

@Immutable
data class RoadSegment(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val width: Float)

@Immutable
data class CraftingRecipe(
    val id: String,
    val title: String,
    val subtitle: String,
    val wood: Int = 0,
    val stone: Int = 0,
    val fiber: Int = 0,
    val scrap: Int = 0,
    val meat: Int = 0,
    val berries: Int = 0,
    val weaponUnlock: WeaponType? = null,
    val grantAmmo: Int = 0,
    val grantMedkit: Int = 0,
    val grantFuel: Int = 0,
    val grantWater: Int = 0,
    val healAmount: Int = 0,
    val hungerRestore: Int = 0,
    val thirstRestore: Int = 0
)

@Immutable
data class SurvivalMission(
    val id: String,
    val title: String,
    val objective: String,
    val xpReward: Int,
    val targetX: Float,
    val targetY: Float
)

data class ContextActionPrompt(
    val label: String,
    val kind: ContextActionKind,
    val targetId: String = "",
    val resourceId: Int = -1
)

enum class ContextActionKind { NONE, CHOP, MINE, FORAGE, LOOT, DRINK, ENTER_VEHICLE, EXIT_VEHICLE }

val CRAFTING_RECIPES = listOf(
    CraftingRecipe("r_spear", "Pine Spear", "Extended melee reach & hunting damage", wood = 6, stone = 3, fiber = 4, weaponUnlock = WeaponType.SPEAR),
    CraftingRecipe("r_bow", "Recurve Bow", "Silent ranged hunting + 10 arrows", wood = 10, fiber = 8, weaponUnlock = WeaponType.BOW, grantAmmo = 10),
    CraftingRecipe("r_rifle", "Bolt Rifle", "High-velocity ballistic rifle + 12 rounds", wood = 14, scrap = 10, stone = 4, weaponUnlock = WeaponType.RIFLE, grantAmmo = 12),
    CraftingRecipe("r_ammo", "Field Ammo Pack", "+12 arrows & rifle cartridges", wood = 3, stone = 2, scrap = 2, grantAmmo = 12),
    CraftingRecipe("r_medkit", "Herbal Medkit", "Bandage & salve (+55 HP on use)", fiber = 6, berries = 3, grantMedkit = 1),
    CraftingRecipe("r_fuel", "Bio-Fuel Can", "+35 fuel for Ranger 4x4 & ATV", scrap = 3, fiber = 5, grantFuel = 35),
    CraftingRecipe("r_cook_meat", "Campfire Roast", "Restore +38 Hunger & +14 HP", wood = 1, meat = 1, healAmount = 14, hungerRestore = 38),
    CraftingRecipe("r_berry_tonic", "Alpine Tonic", "Restore +32 Thirst & +18 Hunger", berries = 2, fiber = 1, thirstRestore = 32, hungerRestore = 18)
)

val SURVIVAL_MISSIONS = listOf(
    SurvivalMission("m_campfire", "Kindle the Dark", "Build a Campfire to withstand freezing night air", 150, 1520f, 1560f),
    SurvivalMission("m_river", "River Lifeline", "Reach the Glacial River bank & refill your water flask", 180, 1180f, 1520f),
    SurvivalMission("m_hunt", "First Hunt", "Hunt wildlife or fend off a Grey Wolf", 220, 1860f, 1340f),
    SurvivalMission("m_salvage", "Outpost Salvage", "Loot a Supply Crate at Mill Foundry Ruins", 260, 2120f, 1140f),
    SurvivalMission("m_vehicle", "Overland Wheels", "Board the Ranger 4x4 or Trail ATV", 240, 1480f, 1780f),
    SurvivalMission("m_cabin", "Shelter the Storm", "Construct a Timber Cabin or Canvas Tent", 350, 1560f, 1460f),
    SurvivalMission("m_raider", "Signal Clearance", "Defeat an armed Outpost Raider at Hydro Station", 420, 880f, 980f),
    SurvivalMission("m_apex", "Apex Ridge", "Conquer a Grizzly Bear on Granite Ridge", 600, 2560f, 720f)
)
