package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SurvivalRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun handleStreamError(error: Throwable, uid: String, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- Survivor Profile ---

    fun observeProfile(userId: String): Flow<SurvivorProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Profile stream UID mismatch." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SurvivorProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.GET, docRef.path)
                    throw error
                }
        )
    }

    suspend fun ensureProfile(defaultCallsign: String): Result<SurvivorProfile> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    SurvivorProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val safeCallsign = defaultCallsign.trim().take(24).ifBlank { "Ranger" }
                .let { if (it.length < 2) "Ranger" else it }
            val payload = mapOf(
                "userId" to uid,
                "callsign" to safeCallsign,
                "health" to 100L,
                "hunger" to 96L,
                "thirst" to 94L,
                "stamina" to 100L,
                "warmth" to 84L,
                "xp" to 0L,
                "level" to 1L,
                "daysSurvived" to 1L,
                "kills" to 0L,
                "pvpKills" to 0L,
                "wood" to 14L,
                "stone" to 8L,
                "fiber" to 8L,
                "scrap" to 4L,
                "meat" to 3L,
                "waterFlasks" to 2L,
                "berries" to 5L,
                "medkits" to 1L,
                "ammo" to 16L,
                "fuel" to 45L,
                "equippedWeapon" to WeaponType.AXE.name,
                "ownedWeapons" to listOf(WeaponType.KNIFE.name, WeaponType.AXE.name),
                "worldX" to 1520.0,
                "worldY" to 1560.0,
                "activeMissionId" to "m_campfire",
                "completedMissionIds" to emptyList<String>(),
                "activeServerId" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = SurvivorProfile(
                id = uid,
                userId = uid,
                callsign = safeCallsign
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProfileProgress(profile: SurvivorProfile): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeCallsign = profile.callsign.trim().take(24).ifBlank { "Ranger" }
                .let { if (it.length < 2) "Ranger" else it }
            val payload = mapOf(
                "callsign" to safeCallsign,
                "health" to profile.health.coerceIn(0L, 100L),
                "hunger" to profile.hunger.coerceIn(0L, 100L),
                "thirst" to profile.thirst.coerceIn(0L, 100L),
                "stamina" to profile.stamina.coerceIn(0L, 100L),
                "warmth" to profile.warmth.coerceIn(0L, 100L),
                "xp" to profile.xp.coerceIn(0L, 10_000_000L),
                "level" to profile.level.coerceIn(1L, 999L),
                "daysSurvived" to profile.daysSurvived.coerceIn(0L, 100_000L),
                "kills" to profile.kills.coerceIn(0L, 1_000_000L),
                "pvpKills" to profile.pvpKills.coerceIn(0L, 1_000_000L),
                "wood" to profile.wood.coerceIn(0L, 100_000L),
                "stone" to profile.stone.coerceIn(0L, 100_000L),
                "fiber" to profile.fiber.coerceIn(0L, 100_000L),
                "scrap" to profile.scrap.coerceIn(0L, 100_000L),
                "meat" to profile.meat.coerceIn(0L, 10_000L),
                "waterFlasks" to profile.waterFlasks.coerceIn(0L, 10_000L),
                "berries" to profile.berries.coerceIn(0L, 10_000L),
                "medkits" to profile.medkits.coerceIn(0L, 10_000L),
                "ammo" to profile.ammo.coerceIn(0L, 100_000L),
                "fuel" to profile.fuel.coerceIn(0L, 100_000L),
                "equippedWeapon" to WeaponType.fromRaw(profile.equippedWeapon).name,
                "ownedWeapons" to profile.ownedWeapons.distinct().take(8),
                "worldX" to profile.worldX.coerceIn(0.0, 3200.0),
                "worldY" to profile.worldY.coerceIn(0.0, 3200.0),
                "activeMissionId" to profile.activeMissionId.take(64),
                "completedMissionIds" to profile.completedMissionIds.distinct().take(32),
                "activeServerId" to profile.activeServerId.take(64),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCallsign(callsign: String): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val cleaned = callsign.trim().take(24)
            require(cleaned.length >= 2) { "Callsign must be at least 2 characters." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "callsign" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Solo Shelters ---

    fun observeSoloShelters(userId: String): Flow<List<SoloShelterDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Shelter stream UID mismatch." }
        val colRef = db.collection("users").document(uid).collection("shelters")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SoloShelterDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, colRef.path)
                    throw error
                }
        )
    }

    suspend fun saveSoloShelter(
        type: StructureType,
        worldX: Double,
        worldY: Double,
        rotation: Double
    ): Result<String> {
        var docPath = "users/unknown/shelters"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("shelters").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "structureType" to type.name,
                "worldX" to worldX.coerceIn(0.0, 3200.0),
                "worldY" to worldY.coerceIn(0.0, 3200.0),
                "rotation" to rotation,
                "hp" to type.maxHp.toLong(),
                "maxHp" to type.maxHp.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Dedicated Multiplayer Servers ---

    fun observePublicServers(): Flow<List<DedicatedServerDoc>> = flow {
        val uid = requireUserId()
        val query = db.collection("servers").whereEqualTo("visibility", "PUBLIC")
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DedicatedServerDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.playerCount }
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, "servers")
                    throw error
                }
        )
    }

    fun observeMyServers(): Flow<List<DedicatedServerDoc>> = flow {
        val uid = requireUserId()
        val query = db.collection("servers").whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DedicatedServerDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, "servers")
                    throw error
                }
        )
    }

    suspend fun createServer(
        name: String,
        region: ServerRegion,
        mode: ServerMode,
        weatherPreset: WeatherPreset,
        maxPlayers: Int,
        isPublic: Boolean
    ): Result<DedicatedServerDoc> {
        var docPath = "servers"
        return try {
            val uid = requireUserId()
            val cleanedName = name.trim().take(40)
            require(cleanedName.length >= 3) { "Server name must be at least 3 characters." }
            val clampedMax = maxPlayers.coerceIn(2, 32).toLong()
            val visibility = if (isPublic) "PUBLIC" else "PRIVATE"
            val docRef = db.collection("servers").document()
            docPath = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanedName,
                "region" to region.wireName,
                "mode" to mode.name,
                "visibility" to visibility,
                "weatherPreset" to weatherPreset.name,
                "maxPlayers" to clampedMax,
                "playerCount" to 1L,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                DedicatedServerDoc(
                    id = docRef.id,
                    ownerId = uid,
                    name = cleanedName,
                    region = region.wireName,
                    mode = mode.name,
                    visibility = visibility,
                    weatherPreset = weatherPreset.name,
                    maxPlayers = clampedMax,
                    playerCount = 1L,
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinServer(server: DedicatedServerDoc): Result<DedicatedServerDoc> {
        val docPath = "servers/${server.id}"
        return try {
            val uid = requireUserId()
            val serverRef = db.collection("servers").document(server.id)
            val alreadyMember = server.memberUids.contains(uid)
            val updatedMembers = if (alreadyMember) {
                server.memberUids.take(32)
            } else {
                (server.memberUids + uid).distinct().take(32)
            }
            val newCount = updatedMembers.size.toLong().coerceIn(1L, server.maxPlayers)
            if (server.visibility == "PUBLIC" || server.ownerId == uid) {
                serverRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "playerCount" to newCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(server.copy(memberUids = updatedMembers, playerCount = newCount))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveServer(server: DedicatedServerDoc): Result<Unit> {
        val docPath = "servers/${server.id}"
        return try {
            val uid = requireUserId()
            val playerRef = db.collection("servers").document(server.id)
                .collection("players").document(uid)
            try {
                playerRef.delete().await()
            } catch (_: Exception) {
                // Player presence doc may already be removed
            }
            val remaining = server.memberUids.filterNot { it == uid }
            db.collection("servers").document(server.id).update(
                mapOf(
                    "memberUids" to remaining,
                    "playerCount" to remaining.size.toLong().coerceIn(0L, server.maxPlayers),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Live Players in Server ---

    fun observeServerPlayers(server: DedicatedServerDoc): Flow<List<ServerPlayerDoc>> = flow {
        val uid = requireUserId()
        val base = db.collection("servers").document(server.id).collection("players")
        val query = if (server.visibility == "PUBLIC") {
            base.whereEqualTo("visibility", "PUBLIC")
        } else {
            base.whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ServerPlayerDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, base.path)
                    throw error
                }
        )
    }

    suspend fun syncPlayerPresence(
        server: DedicatedServerDoc,
        callsign: String,
        worldX: Double,
        worldY: Double,
        heading: Double,
        health: Long,
        weapon: WeaponType,
        driving: Boolean,
        alive: Boolean,
        kills: Long
    ): Result<Unit> {
        var docPath = "servers/${server.id}/players/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("servers").document(server.id)
                .collection("players").document(uid)
            docPath = docRef.path
            val safeCallsign = callsign.trim().take(24).let { if (it.length < 2) "Ranger" else it }
            val members = (server.memberUids + uid).distinct().take(32)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "visibility" to server.visibility,
                        "memberUids" to members,
                        "callsign" to safeCallsign,
                        "worldX" to worldX.coerceIn(0.0, 3200.0),
                        "worldY" to worldY.coerceIn(0.0, 3200.0),
                        "heading" to heading,
                        "health" to health.coerceIn(0L, 100L),
                        "mode" to server.mode,
                        "weapon" to weapon.name,
                        "driving" to driving,
                        "alive" to alive,
                        "kills" to kills.coerceIn(0L, 1_000_000L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "serverId" to server.id,
                        "visibility" to server.visibility,
                        "memberUids" to members,
                        "callsign" to safeCallsign,
                        "worldX" to worldX.coerceIn(0.0, 3200.0),
                        "worldY" to worldY.coerceIn(0.0, 3200.0),
                        "heading" to heading,
                        "health" to health.coerceIn(0L, 100L),
                        "mode" to server.mode,
                        "weapon" to weapon.name,
                        "driving" to driving,
                        "alive" to alive,
                        "kills" to kills.coerceIn(0L, 1_000_000L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Shared Server Structures ---

    fun observeServerStructures(server: DedicatedServerDoc): Flow<List<ServerStructureDoc>> = flow {
        val uid = requireUserId()
        val base = db.collection("servers").document(server.id).collection("structures")
        val query = if (server.visibility == "PUBLIC") {
            base.whereEqualTo("visibility", "PUBLIC")
        } else {
            base.whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ServerStructureDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, base.path)
                    throw error
                }
        )
    }

    suspend fun saveServerStructure(
        server: DedicatedServerDoc,
        type: StructureType,
        worldX: Double,
        worldY: Double,
        rotation: Double
    ): Result<String> {
        var docPath = "servers/${server.id}/structures"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("servers").document(server.id)
                .collection("structures").document()
            docPath = docRef.path
            val members = (server.memberUids + uid).distinct().take(32)
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "serverId" to server.id,
                    "visibility" to server.visibility,
                    "memberUids" to members,
                    "structureType" to type.name,
                    "worldX" to worldX.coerceIn(0.0, 3200.0),
                    "worldY" to worldY.coerceIn(0.0, 3200.0),
                    "rotation" to rotation,
                    "hp" to type.maxHp.toLong(),
                    "maxHp" to type.maxHp.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- Live Radio & PvP Events ---

    fun observeServerEvents(server: DedicatedServerDoc): Flow<List<ServerEventDoc>> = flow {
        val uid = requireUserId()
        val base = db.collection("servers").document(server.id).collection("events")
        val query = if (server.visibility == "PUBLIC") {
            base.whereEqualTo("visibility", "PUBLIC")
        } else {
            base.whereArrayContains("memberUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ServerEventDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }.take(30)
                }
                .catch { error ->
                    handleStreamError(error, uid, OperationType.LIST, base.path)
                    throw error
                }
        )
    }

    suspend fun postServerEvent(
        server: DedicatedServerDoc,
        senderName: String,
        eventType: ServerEventType,
        message: String,
        targetUid: String? = null,
        damage: Int = 0,
        worldX: Double,
        worldY: Double
    ): Result<Unit> {
        var docPath = "servers/${server.id}/events"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("servers").document(server.id)
                .collection("events").document()
            docPath = docRef.path
            val members = (server.memberUids + uid).distinct().take(32)
            val payload = mapOf(
                "senderId" to uid,
                "senderName" to senderName.trim().take(24).ifBlank { "Ranger" },
                "serverId" to server.id,
                "visibility" to server.visibility,
                "memberUids" to members,
                "eventType" to eventType.name,
                "message" to message.trim().take(140),
                "targetUid" to targetUid?.take(128),
                "damage" to damage.coerceIn(0, 100).toLong(),
                "worldX" to worldX.coerceIn(0.0, 3200.0),
                "worldY" to worldY.coerceIn(0.0, 3200.0),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
