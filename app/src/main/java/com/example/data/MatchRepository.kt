package com.example.data

import android.content.Context
import android.os.SystemClock
import com.example.R
import com.example.model.GameMode
import com.example.model.GunPart
import com.example.model.HealPad
import com.example.model.HitZone
import com.example.model.LeaderboardEntry
import com.example.model.LevelInfo
import com.example.model.MatchRoom
import com.example.model.UserProfile
import com.example.model.WeaponId
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.UUID
import kotlin.random.Random

class MatchRepository(private val db: FirebaseFirestore) {

    private class ValidationException(message: String) : IllegalStateException(message)

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val random = SecureRandom()
    private val codeChars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateRoomCode(): String =
        buildString(6) { repeat(6) { append(codeChars[random.nextInt(codeChars.length)]) } }

    fun generateRandomHealPads(count: Int = 4): List<HealPad> =
        (0 until count).map { idx ->
            val baseAngle = (idx * (360f / count) + Random.nextFloat() * 52f - 26f + 360f) % 360f
            HealPad(
                id = "hp_${idx}_${UUID.randomUUID().toString().take(4)}",
                angleDeg = baseAngle,
                elevationDeg = -10f + Random.nextFloat() * 14f,
                distanceM = 2.0f + Random.nextFloat() * 4.5f,
                healAmount = if (idx % 2 == 0) 35 else 45,
                active = true
            )
        }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { doc ->
                    if (!doc.exists()) null
                    else doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(uid: String): Flow<List<LeaderboardEntry>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .orderBy("rp", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultCallsign: String): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    syncLeaderboard(existing)
                    return Result.success(existing)
                }
            }
            val safeCallsign = sanitizeCallsign(defaultCallsign)
            val payload = mapOf(
                "userId" to uid,
                "callsign" to safeCallsign,
                "preferredWeapon" to WeaponId.M4A1.code,
                "matchesPlayed" to 0L,
                "matches1v1" to 0L,
                "matches4v4" to 0L,
                "wins" to 0L,
                "wins1v1" to 0L,
                "wins4v4" to 0L,
                "kills" to 0L,
                "deaths" to 0L,
                "headshots" to 0L,
                "healsUsed" to 0L,
                "rp" to 200L,
                "xp" to 0L,
                "coins" to 350L,
                "winStreak" to 0L,
                "bestStreak" to 0L,
                "weaponUpgrades" to emptyMap<String, Long>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            val profile = UserProfile(id = uid, userId = uid, callsign = safeCallsign)
            syncLeaderboard(profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboard(profile: UserProfile) {
        val uid = auth.currentUser?.uid ?: return
        val lvl = LevelInfo.fromXp(profile.xp).level.toLong()
        try {
            db.collection("leaderboard").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "callsign" to sanitizeCallsign(profile.callsign),
                    "rp" to profile.rp.coerceIn(0L, 20000L),
                    "level" to lvl.coerceIn(1L, 500L),
                    "wins" to profile.wins.coerceAtLeast(0L),
                    "matchesPlayed" to profile.matchesPlayed.coerceAtLeast(0L),
                    "kills" to profile.kills.coerceAtLeast(0L),
                    "headshots" to profile.headshots.coerceAtLeast(0L),
                    "winStreak" to profile.winStreak.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun updateProfile(callsign: String? = null, preferredWeapon: WeaponId? = null): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (callsign != null) updates["callsign"] = sanitizeCallsign(callsign)
            if (preferredWeapon != null) updates["preferredWeapon"] = preferredWeapon.code
            ref.update(updates).await()
            if (callsign != null) {
                db.collection("leaderboard").document(uid)
                    .update(mapOf("callsign" to sanitizeCallsign(callsign), "updatedAt" to FieldValue.serverTimestamp()))
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purchaseWeaponUpgrade(weapon: WeaponId, part: GunPart): Result<UserProfile> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updated = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw ValidationException("Profile not loaded.")
                val key = "${weapon.code}_${part.code}"
                val curTier = (profile.weaponUpgrades[key] ?: 0L).toInt()
                if (curTier >= part.maxTier) throw ValidationException("${part.label} already maxed.")
                val cost = (part.costCoins * (curTier + 1)).toLong()
                if (profile.coins < cost) throw ValidationException("Need $cost Coins (play matches to earn more).")
                val newMap = profile.weaponUpgrades.toMutableMap()
                newMap[key] = (curTier + 1).toLong()
                val newCoins = profile.coins - cost
                tx.update(
                    ref,
                    mapOf(
                        "coins" to newCoins,
                        "weaponUpgrades" to newMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                profile.copy(coins = newCoins, weaponUpgrades = newMap)
            }.await()
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ValidationException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        mode: GameMode,
        won: Boolean,
        killsDelta: Long,
        headshotsDelta: Long,
        healsUsedDelta: Long
    ): Result<Pair<Int, Int>> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val rpDelta = if (won) (28 + (headshotsDelta.toInt() * 6)) else -14
            val xpDelta = (if (won) 260 else 110) + (killsDelta.toInt() * 45) + (headshotsDelta.toInt() * 30)
            val coinsDelta = if (won) 180L else 70L

            val updatedProfile = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val p = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Profile missing")
                val newRp = (p.rp + rpDelta).coerceIn(0L, 20000L)
                val newXp = (p.xp + xpDelta).coerceAtLeast(0L)
                val newCoins = (p.coins + coinsDelta).coerceAtLeast(0L)
                val newStreak = if (won) p.winStreak + 1L else 0L
                val bestStreak = maxOf(p.bestStreak, newStreak)
                val newMatches = p.matchesPlayed + 1L
                val newWins = p.wins + (if (won) 1L else 0L)
                val newKills = p.kills + killsDelta.coerceAtLeast(0L)
                val newDeaths = p.deaths + (if (won) 0L else 1L)
                val newHeadshots = p.headshots + headshotsDelta.coerceAtLeast(0L)
                val newHeals = p.healsUsed + healsUsedDelta.coerceAtLeast(0L)
                val m1 = p.matches1v1 + (if (mode == GameMode.DUEL_1V1) 1L else 0L)
                val m4 = p.matches4v4 + (if (mode == GameMode.SQUAD_4V4) 1L else 0L)
                val w1 = p.wins1v1 + (if (mode == GameMode.DUEL_1V1 && won) 1L else 0L)
                val w4 = p.wins4v4 + (if (mode == GameMode.SQUAD_4V4 && won) 1L else 0L)

                tx.update(
                    ref,
                    mapOf(
                        "matchesPlayed" to newMatches,
                        "matches1v1" to m1,
                        "matches4v4" to m4,
                        "wins" to newWins,
                        "wins1v1" to w1,
                        "wins4v4" to w4,
                        "kills" to newKills,
                        "deaths" to newDeaths,
                        "headshots" to newHeadshots,
                        "healsUsed" to newHeals,
                        "rp" to newRp,
                        "xp" to newXp,
                        "coins" to newCoins,
                        "winStreak" to newStreak,
                        "bestStreak" to bestStreak,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                p.copy(
                    matchesPlayed = newMatches, wins = newWins, kills = newKills,
                    headshots = newHeadshots, rp = newRp, xp = newXp, winStreak = newStreak
                )
            }.await()
            syncLeaderboard(updatedProfile)
            Result.success(rpDelta to xpDelta)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeOpenRooms(uid: String): Flow<List<MatchRoom>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "matches"
        emitAll(
            db.collection("matches")
                .whereEqualTo("status", "WAITING")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMatch(matchId: String, uid: String): Flow<MatchRoom?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        require(matchId.isNotBlank()) { "Match ID must not be blank" }
        val path = "matches/$matchId"
        emitAll(
            db.collection("matches").document(matchId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createMatch(hostCallsign: String, weapon: WeaponId, mode: GameMode): Result<String> {
        var docPath = "matches/new"
        return try {
            val uid = requireUserId()
            val code = generateRoomCode()
            val ref = db.collection("matches").document(code)
            docPath = ref.path
            val safeName = sanitizeCallsign(hostCallsign)
            val payload = mapOf(
                "hostUid" to uid,
                "guestUid" to "",
                "hostName" to safeName,
                "guestName" to "",
                "mode" to mode.code,
                "maxPlayers" to mode.maxPlayers.toLong(),
                "memberUids" to listOf(uid),
                "alphaUids" to listOf(uid),
                "bravoUids" to emptyList<String>(),
                "playerNames" to mapOf(uid to safeName),
                "playerHp" to mapOf(uid to 100L),
                "playerKills" to mapOf(uid to 0L),
                "status" to "WAITING",
                "syncStartMs" to 0L,
                "winnerUid" to "",
                "winnerTeam" to "",
                "hostHp" to 100L,
                "guestHp" to 100L,
                "alphaScore" to 0L,
                "bravoScore" to 0L,
                "hostWeapon" to weapon.code,
                "guestWeapon" to WeaponId.M9.code,
                "hostKills" to 0L,
                "guestKills" to 0L,
                "hostHits" to 0L,
                "guestHits" to 0L,
                "healPads" to emptyList<Map<String, Any>>(),
                "lastShotId" to "",
                "lastShotByUid" to "",
                "lastShotTargetUid" to "",
                "lastShotZone" to "NONE",
                "lastShotDamage" to 0L,
                "lastShotWeapon" to "NONE",
                "lastPingMs" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinMatch(rawCode: String, guestCallsign: String, weapon: WeaponId): Result<String> {
        val code = rawCode.trim().uppercase()
        if (code.length != 6 || !code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val docPath = "matches/$code"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(code)
            val safeName = sanitizeCallsign(guestCallsign)
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) throw ValidationException("Room $code not found.")
                val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw ValidationException("Invalid room data.")
                if (uid in room.memberUids) return@runTransaction code
                val maxP = room.maxPlayers.toInt().coerceAtLeast(2)
                if (room.status != "WAITING" || room.memberUids.size >= maxP) {
                    throw ValidationException("Room $code is full or already started.")
                }

                val newMembers = room.memberUids + uid
                val newAlpha = room.alphaUids.toMutableList()
                val newBravo = room.bravoUids.toMutableList()
                // Auto-balance squads (Team Bravo gets filled first after host Alpha)
                if (newBravo.size < newAlpha.size) newBravo.add(uid) else newAlpha.add(uid)

                val names = room.playerNames.toMutableMap().apply { put(uid, safeName) }
                val hpMap = room.playerHp.toMutableMap().apply { put(uid, 100L) }
                val killsMap = room.playerKills.toMutableMap().apply { put(uid, 0L) }
                val shouldAutoSync = newMembers.size >= maxP

                val updates = mutableMapOf<String, Any>(
                    "memberUids" to newMembers,
                    "alphaUids" to newAlpha,
                    "bravoUids" to newBravo,
                    "playerNames" to names,
                    "playerHp" to hpMap,
                    "playerKills" to killsMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (room.guestUid.isBlank()) {
                    updates["guestUid"] = uid
                    updates["guestName"] = safeName
                    updates["guestWeapon"] = weapon.code
                }
                if (shouldAutoSync) {
                    updates["status"] = "SYNC_CHECK"
                    updates["syncStartMs"] = System.currentTimeMillis()
                    updates["healPads"] = generateRandomHealPads(4).map { it.toFirestoreMap() }
                }
                tx.update(ref, updates)
                code
            }.await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ValidationException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun startSyncCheck(matchId: String): Result<Unit> {
        val docPath = "matches/$matchId"
        return try {
            requireUserId()
            val pads = generateRandomHealPads(4).map { it.toFirestoreMap() }
            db.collection("matches").document(matchId).update(
                mapOf(
                    "status" to "SYNC_CHECK",
                    "syncStartMs" to System.currentTimeMillis(),
                    "healPads" to pads,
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

    suspend fun measurePingMs(matchId: String): Int {
        val start = SystemClock.elapsedRealtime()
        return try {
            db.collection("matches").document(matchId).get(Source.SERVER).await()
            (SystemClock.elapsedRealtime() - start).toInt().coerceIn(8, 999)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            -1
        }
    }

    suspend fun activateMatch(matchId: String, measuredPingMs: Int): Result<Unit> {
        val docPath = "matches/$matchId"
        return try {
            requireUserId()
            val ref = db.collection("matches").document(matchId)
            val fallbackPads = generateRandomHealPads(4).map { it.toFirestoreMap() }
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction
                // Guard against race where another squadmate already transitioned SYNC_CHECK -> ACTIVE
                if (room.status != "SYNC_CHECK") return@runTransaction
                val padsToKeep = if (room.healPads.any { (it["active"] as? Boolean) == true }) {
                    room.healPads
                } else {
                    fallbackPads
                }
                tx.update(
                    ref,
                    mapOf(
                        "status" to "ACTIVE",
                        "lastPingMs" to measuredPingMs.coerceAtLeast(0).toLong(),
                        "healPads" to padsToKeep,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun claimHealPad(matchId: String, padId: String): Result<Int> {
        val docPath = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId)
            val newHp = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction -1
                if (room.status != "ACTIVE") return@runTransaction -1
                val curHp = room.myHp(uid)
                // Prevent wasting a healing beacon if already full HP or eliminated
                if (curHp <= 0 || curHp >= 100) return@runTransaction -1

                val activePads = room.parsedHealPads().filter { it.active }.toMutableList()
                val idx = activePads.indexOfFirst { it.id == padId }
                if (idx == -1) return@runTransaction -1
                val pad = activePads.removeAt(idx)

                // Respawn a fresh random healing beacon in world space & drop dead pads to keep docs compact
                val replacement = HealPad(
                    id = "hp_${UUID.randomUUID().toString().take(6)}",
                    angleDeg = Random.nextFloat() * 360f,
                    elevationDeg = -10f + Random.nextFloat() * 14f,
                    distanceM = 2.0f + Random.nextFloat() * 4.5f,
                    healAmount = if (Random.nextBoolean()) 35 else 45,
                    active = true
                )
                activePads.add(replacement)

                val healedHp = (curHp + pad.healAmount).coerceAtMost(100)
                val hpMap = room.playerHp.toMutableMap().apply { put(uid, healedHp.toLong()) }
                val updates = mutableMapOf<String, Any>(
                    "playerHp" to hpMap,
                    "healPads" to activePads.takeLast(4).map { it.toFirestoreMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (room.isHost(uid)) updates["hostHp"] = healedHp.toLong()
                if (room.guestUid == uid) updates["guestHp"] = healedHp.toLong()
                tx.update(ref, updates)
                healedHp
            }.await()
            Result.success(newHp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun switchWeapon(matchId: String, isHost: Boolean, weapon: WeaponId): Result<Unit> {
        val docPath = "matches/$matchId"
        return try {
            requireUserId()
            val field = if (isHost) "hostWeapon" else "guestWeapon"
            db.collection("matches").document(matchId)
                .update(mapOf(field to weapon.code, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun registerHitShot(
        matchId: String,
        zone: HitZone,
        weapon: WeaponId,
        pingMs: Int
    ): Result<Int> {
        if (zone == HitZone.NONE || zone.damage <= 0) return Result.success(0)
        val docPath = "matches/$matchId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("matches").document(matchId)
            val newTargetHp = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val room = snap.toObject(MatchRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: return@runTransaction -1
                if (room.status != "ACTIVE") return@runTransaction -1
                if (room.myHp(uid) <= 0) return@runTransaction -1
                val targetUid = room.defaultEnemyUid(uid)
                if (targetUid.isBlank()) return@runTransaction -1

                val isHost = room.isHost(uid)
                val shooterIsAlpha = room.isAlpha(uid)
                val curTargetHp = (room.playerHp[targetUid]
                    ?: if (targetUid == room.hostUid) room.hostHp else room.guestHp).toInt()
                if (curTargetHp <= 0) return@runTransaction 0
                val updatedHp = (curTargetHp - zone.damage).coerceAtLeast(0)
                val killed = updatedHp == 0 && curTargetHp > 0

                val hpMap = room.playerHp.toMutableMap().apply { put(targetUid, updatedHp.toLong()) }
                val killsMap = room.playerKills.toMutableMap()
                if (killed) killsMap[uid] = (killsMap[uid] ?: 0L) + 1L

                val enemies = if (shooterIsAlpha) room.bravoUids else room.alphaUids
                val allEnemiesDown = if (room.gameMode() == GameMode.SQUAD_4V4 && enemies.isNotEmpty()) {
                    enemies.all { (hpMap[it] ?: 100L) <= 0L }
                } else {
                    updatedHp == 0
                }

                val newAlphaScore = room.alphaScore + (if (killed && shooterIsAlpha) 1L else 0L)
                val newBravoScore = room.bravoScore + (if (killed && !shooterIsAlpha) 1L else 0L)
                val shotId = "s_${UUID.randomUUID().toString().replace("-", "").take(12)}"

                val updates = mutableMapOf<String, Any>(
                    "playerHp" to hpMap,
                    "playerKills" to killsMap,
                    "alphaScore" to newAlphaScore,
                    "bravoScore" to newBravoScore,
                    "status" to (if (allEnemiesDown) "FINISHED" else "ACTIVE"),
                    "winnerUid" to (if (allEnemiesDown) uid else ""),
                    "winnerTeam" to (if (allEnemiesDown) (if (shooterIsAlpha) "ALPHA" else "BRAVO") else ""),
                    "lastShotId" to shotId,
                    "lastShotByUid" to uid,
                    "lastShotTargetUid" to targetUid,
                    "lastShotZone" to zone.code,
                    "lastShotDamage" to zone.damage.toLong(),
                    "lastShotWeapon" to weapon.code,
                    "lastPingMs" to pingMs.coerceAtLeast(0).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (targetUid == room.hostUid) updates["hostHp"] = updatedHp.toLong()
                if (targetUid == room.guestUid) updates["guestHp"] = updatedHp.toLong()
                if (isHost) {
                    updates["hostHits"] = room.hostHits + 1L
                    if (killed) updates["hostKills"] = room.hostKills + 1L
                } else {
                    updates["guestHits"] = room.guestHits + 1L
                    if (killed) updates["guestKills"] = room.guestKills + 1L
                }
                tx.update(ref, updates)
                updatedHp
            }.await()
            Result.success(newTargetHp)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWaitingMatch(matchId: String): Result<Unit> {
        val docPath = "matches/$matchId"
        return try {
            requireUserId()
            db.collection("matches").document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeCallsign(raw: String): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        return when {
            trimmed.length < 2 -> "Operator"
            trimmed.length > 24 -> trimmed.take(24)
            else -> trimmed
        }
    }
}
