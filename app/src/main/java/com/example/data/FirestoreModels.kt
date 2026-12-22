package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class WeaponType(
    val displayName: String,
    val damage: Int,
    val range: Float,
    val cooldown: Float,
    val usesAmmo: Boolean,
    val projectileSpeed: Float,
    val harvestBonus: Int
) {
    KNIFE("Field Knife", 22, 46f, 0.32f, false, 0f, 1),
    AXE("Hatchet Axe", 34, 54f, 0.48f, false, 0f, 3),
    SPEAR("Pine Spear", 42, 76f, 0.56f, false, 0f, 2),
    BOW("Recurve Bow", 48, 340f, 0.62f, true, 520f, 1),
    RIFLE("Bolt Rifle", 78, 520f, 0.82f, true, 980f, 1);

    companion object {
        fun fromRaw(raw: String?): WeaponType =
            entries.firstOrNull { it.name == raw } ?: KNIFE
    }
}

enum class StructureType(
    val displayName: String,
    val maxHp: Int,
    val woodCost: Int,
    val stoneCost: Int,
    val scrapCost: Int,
    val fiberCost: Int,
    val radius: Float,
    val providesWarmth: Boolean,
    val providesShelter: Boolean
) {
    CAMPFIRE("Campfire", 150, 5, 3, 0, 0, 18f, true, false),
    TENT("Canvas Tent", 220, 6, 0, 0, 6, 26f, false, true),
    CABIN("Timber Cabin", 550, 18, 6, 2, 0, 40f, true, true),
    WALL("Palisade Wall", 380, 8, 2, 0, 0, 22f, false, false),
    TOWER("Watchtower", 620, 20, 8, 4, 0, 34f, false, true),
    WORKBENCH("Workbench", 260, 8, 4, 4, 0, 20f, false, false),
    STORAGE("Supply Crate", 240, 6, 0, 2, 0, 18f, false, false);

    companion object {
        fun fromRaw(raw: String?): StructureType =
            entries.firstOrNull { it.name == raw } ?: CAMPFIRE
    }
}

enum class ServerMode(val label: String) {
    COOP("CO-OP"),
    PVP("PVP"),
    HARDCORE("HARDCORE");

    companion object {
        fun fromRaw(raw: String?): ServerMode =
            entries.firstOrNull { it.name == raw } ?: COOP
    }
}

enum class ServerRegion(val label: String, val basePingMs: Int) {
    NA_WEST("NA-WEST", 24),
    EU_CENTRAL("EU-CENTRAL", 48),
    AP_SOUTH("AP-SOUTH", 36),
    SA_EAST("SA-EAST", 64);

    val wireName: String
        get() = label

    companion object {
        fun fromRaw(raw: String?): ServerRegion =
            entries.firstOrNull { it.label == raw } ?: NA_WEST
    }
}

enum class WeatherPreset(val label: String) {
    DYNAMIC("Dynamic"),
    STORM("Storm"),
    FOG("Dense Fog"),
    CLEAR("Clear");

    companion object {
        fun fromRaw(raw: String?): WeatherPreset =
            entries.firstOrNull { it.name == raw } ?: DYNAMIC
    }
}

enum class ServerEventType(val label: String) {
    PVP_HIT("COMBAT"),
    COOP_HELP("SOS"),
    PING("PING"),
    CHAT("RADIO"),
    BOSS_KILL("APEX");

    companion object {
        fun fromRaw(raw: String?): ServerEventType =
            entries.firstOrNull { it.name == raw } ?: CHAT
    }
}

@Keep
@IgnoreExtraProperties
data class SurvivorProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Ranger",
    val health: Long = 100L,
    val hunger: Long = 95L,
    val thirst: Long = 92L,
    val stamina: Long = 100L,
    val warmth: Long = 82L,
    val xp: Long = 0L,
    val level: Long = 1L,
    val daysSurvived: Long = 1L,
    val kills: Long = 0L,
    val pvpKills: Long = 0L,
    val wood: Long = 10L,
    val stone: Long = 6L,
    val fiber: Long = 6L,
    val scrap: Long = 2L,
    val meat: Long = 2L,
    val waterFlasks: Long = 2L,
    val berries: Long = 4L,
    val medkits: Long = 1L,
    val ammo: Long = 12L,
    val fuel: Long = 40L,
    val equippedWeapon: String = WeaponType.AXE.name,
    val ownedWeapons: List<String> = listOf(WeaponType.KNIFE.name, WeaponType.AXE.name),
    val worldX: Double = 1520.0,
    val worldY: Double = 1560.0,
    val activeMissionId: String = "m_campfire",
    val completedMissionIds: List<String> = emptyList(),
    val activeServerId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SoloShelterDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val structureType: String = StructureType.CAMPFIRE.name,
    val worldX: Double = 1520.0,
    val worldY: Double = 1560.0,
    val rotation: Double = 0.0,
    val hp: Long = 150L,
    val maxHp: Long = 150L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DedicatedServerDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val region: String = ServerRegion.NA_WEST.label,
    val mode: String = ServerMode.COOP.name,
    val visibility: String = "PUBLIC",
    val weatherPreset: String = WeatherPreset.DYNAMIC.name,
    val maxPlayers: Long = 16L,
    val playerCount: Long = 1L,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerPlayerDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val serverId: String = "",
    val visibility: String = "PUBLIC",
    val memberUids: List<String> = emptyList(),
    val callsign: String = "Ranger",
    val worldX: Double = 1520.0,
    val worldY: Double = 1560.0,
    val heading: Double = 0.0,
    val health: Long = 100L,
    val mode: String = ServerMode.COOP.name,
    val weapon: String = WeaponType.AXE.name,
    val driving: Boolean = false,
    val alive: Boolean = true,
    val kills: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerStructureDoc(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val serverId: String = "",
    val visibility: String = "PUBLIC",
    val memberUids: List<String> = emptyList(),
    val structureType: String = StructureType.CAMPFIRE.name,
    val worldX: Double = 1520.0,
    val worldY: Double = 1560.0,
    val rotation: Double = 0.0,
    val hp: Long = 150L,
    val maxHp: Long = 150L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServerEventDoc(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "Ranger",
    val serverId: String = "",
    val visibility: String = "PUBLIC",
    val memberUids: List<String> = emptyList(),
    val eventType: String = ServerEventType.CHAT.name,
    val message: String = "",
    val targetUid: String? = null,
    val damage: Long = 0L,
    val worldX: Double = 1520.0,
    val worldY: Double = 1560.0,
    @ServerTimestamp val createdAt: Timestamp? = null
)
