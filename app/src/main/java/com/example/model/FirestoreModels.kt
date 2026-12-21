package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Operator",
    val preferredWeapon: String = "M4A1",
    val matchesPlayed: Long = 0L,
    val matches1v1: Long = 0L,
    val matches4v4: Long = 0L,
    val wins: Long = 0L,
    val wins1v1: Long = 0L,
    val wins4v4: Long = 0L,
    val kills: Long = 0L,
    val deaths: Long = 0L,
    val headshots: Long = 0L,
    val healsUsed: Long = 0L,
    val rp: Long = 200L,
    val xp: Long = 0L,
    val coins: Long = 350L,
    val winStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val weaponUpgrades: Map<String, Long> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun upgradeTier(weapon: WeaponId, part: GunPart): Int =
        (weaponUpgrades["${weapon.code}_${part.code}"] ?: 0L).toInt().coerceIn(0, part.maxTier)

    fun kdRatio(): Float = if (deaths <= 0L) kills.toFloat() else kills.toFloat() / deaths.toFloat()
    fun winRatePct(): Float = if (matchesPlayed <= 0L) 0f else (wins.toFloat() / matchesPlayed.toFloat()) * 100f
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val callsign: String = "Operator",
    val rp: Long = 200L,
    val level: Long = 1L,
    val wins: Long = 0L,
    val matchesPlayed: Long = 0L,
    val kills: Long = 0L,
    val headshots: Long = 0L,
    val winStreak: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun winRatePct(): Float = if (matchesPlayed <= 0L) 0f else (wins.toFloat() / matchesPlayed.toFloat()) * 100f
}

@Keep
@IgnoreExtraProperties
data class MatchRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val guestUid: String = "",
    val hostName: String = "Host",
    val guestName: String = "",
    val mode: String = "1V1",
    val maxPlayers: Long = 2L,
    val memberUids: List<String> = emptyList(),
    val alphaUids: List<String> = emptyList(),
    val bravoUids: List<String> = emptyList(),
    val playerNames: Map<String, String> = emptyMap(),
    val playerHp: Map<String, Long> = emptyMap(),
    val playerKills: Map<String, Long> = emptyMap(),
    val status: String = "WAITING",
    val syncStartMs: Long = 0L,
    val winnerUid: String = "",
    val winnerTeam: String = "",
    val hostHp: Long = 100L,
    val guestHp: Long = 100L,
    val alphaScore: Long = 0L,
    val bravoScore: Long = 0L,
    val hostWeapon: String = "M4A1",
    val guestWeapon: String = "M9",
    val hostKills: Long = 0L,
    val guestKills: Long = 0L,
    val hostHits: Long = 0L,
    val guestHits: Long = 0L,
    val healPads: List<Map<String, Any>> = emptyList(),
    val lastShotId: String = "",
    val lastShotByUid: String = "",
    val lastShotTargetUid: String = "",
    val lastShotZone: String = "NONE",
    val lastShotDamage: Long = 0L,
    val lastShotWeapon: String = "NONE",
    val lastPingMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun gameMode(): GameMode = GameMode.fromCode(mode)
    fun isHost(uid: String): Boolean = hostUid == uid
    fun isAlpha(uid: String): Boolean = if (alphaUids.isNotEmpty()) uid in alphaUids else hostUid == uid
    fun myTeamName(uid: String): String = if (isAlpha(uid)) "ALPHA" else "BRAVO"

    fun myHp(uid: String): Int {
        val fromMap = playerHp[uid]
        if (fromMap != null) return fromMap.toInt().coerceIn(0, 100)
        return (if (isHost(uid)) hostHp else guestHp).toInt().coerceIn(0, 100)
    }

    fun opponentHp(uid: String): Int {
        if (gameMode() == GameMode.SQUAD_4V4) {
            val enemies = if (isAlpha(uid)) bravoUids else alphaUids
            val alive = enemies.map { (playerHp[it] ?: 100L).toInt().coerceIn(0, 100) }
            return if (alive.isEmpty()) 100 else alive.average().toInt().coerceIn(0, 100)
        }
        return (if (isHost(uid)) guestHp else hostHp).toInt().coerceIn(0, 100)
    }

    fun opponentName(uid: String): String {
        if (gameMode() == GameMode.SQUAD_4V4) {
            return if (isAlpha(uid)) "TEAM BRAVO" else "TEAM ALPHA"
        }
        return if (isHost(uid)) guestName.ifBlank { "Waiting..." } else hostName.ifBlank { "Host" }
    }

    fun defaultEnemyUid(uid: String): String {
        val enemies = if (isAlpha(uid)) bravoUids else alphaUids
        val aliveEnemy = enemies.firstOrNull { (playerHp[it] ?: 100L) > 0L }
        if (aliveEnemy != null) return aliveEnemy
        return if (isHost(uid)) guestUid else hostUid
    }

    fun parsedHealPads(): List<HealPad> = healPads.map { HealPad.fromMap(it) }
    fun myHits(uid: String): Int = (if (isHost(uid)) hostHits else guestHits).toInt()
    fun myKills(uid: String): Int = (playerKills[uid] ?: if (isHost(uid)) hostKills else guestKills).toInt()

    fun isWinner(uid: String): Boolean {
        if (winnerTeam.isNotBlank()) {
            return (winnerTeam == "ALPHA" && isAlpha(uid)) || (winnerTeam == "BRAVO" && !isAlpha(uid))
        }
        return winnerUid == uid
    }
}

sealed class UiState<out T> {
    data object Loading : UiState<Nothing>()
    data class Success<T>(val data: T) : UiState<T>()
    data class Error(val message: String) : UiState<Nothing>()
}
