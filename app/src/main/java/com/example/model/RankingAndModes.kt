package com.example.model

import androidx.compose.ui.graphics.Color

enum class GameMode(
    val code: String,
    val label: String,
    val subtitle: String,
    val maxPlayers: Int,
    val teamSize: Int
) {
    DUEL_1V1("1V1", "1v1 DUEL", "Head-to-head real player showdown", 2, 1),
    SQUAD_4V4("4V4", "4v4 SQUAD", "Team Alpha vs Team Bravo live AR clash", 8, 4);

    companion object {
        fun fromCode(raw: String?): GameMode =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: DUEL_1V1
    }
}

enum class RankTier(
    val displayName: String,
    val minRp: Int,
    val maxRp: Int,
    val primaryColor: Color,
    val accentColor: Color
) {
    BRONZE("BRONZE", 0, 499, Color(0xFFCD7F32), Color(0xFF8C4A1B)),
    SILVER("SILVER", 500, 999, Color(0xFFC0C8D4), Color(0xFF6B7280)),
    GOLD("GOLD", 1000, 1499, Color(0xFFF5B700), Color(0xFFB45309)),
    PLATINUM("PLATINUM", 1500, 1999, Color(0xFF38BDF8), Color(0xFF0284C7)),
    DIAMOND("DIAMOND", 2000, 2499, Color(0xFF60A5FA), Color(0xFF2563EB)),
    MASTER("MASTER", 2500, 2999, Color(0xFFC084FC), Color(0xFF7E22CE)),
    GRANDMASTER("GRANDMASTER", 3000, 3599, Color(0xFFFF4D4B), Color(0xFFB91C1C)),
    CHAMPION("CHAMPION", 3600, 10000, Color(0xFFFDE047), Color(0xFFE62E2D));

    companion object {
        fun fromRp(rp: Int): RankInfo {
            val safeRp = rp.coerceAtLeast(0)
            val tier = entries.lastOrNull { safeRp >= it.minRp } ?: BRONZE
            val span = (tier.maxRp - tier.minRp + 1).coerceAtLeast(1)
            val into = (safeRp - tier.minRp).coerceIn(0, span)
            val division = when {
                tier == CHAMPION -> ""
                into < span / 3 -> "III"
                into < (span * 2) / 3 -> "II"
                else -> "I"
            }
            val nextTierRp = if (tier == CHAMPION) tier.maxRp else tier.maxRp + 1
            val progress = if (tier == CHAMPION) 1f else (into.toFloat() / span.toFloat()).coerceIn(0f, 1f)
            return RankInfo(
                tier = tier,
                division = division,
                rp = safeRp,
                nextThresholdRp = nextTierRp,
                progress = progress,
                title = if (division.isBlank()) tier.displayName else "${tier.displayName} $division"
            )
        }
    }
}

data class RankInfo(
    val tier: RankTier,
    val division: String,
    val rp: Int,
    val nextThresholdRp: Int,
    val progress: Float,
    val title: String
)

data class LevelInfo(
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNextLevel: Int,
    val progress: Float
) {
    companion object {
        const val XP_PER_LEVEL = 600
        fun fromXp(totalXp: Long): LevelInfo {
            val safe = totalXp.coerceAtLeast(0L)
            val lvl = (safe / XP_PER_LEVEL).toInt() + 1
            val into = (safe % XP_PER_LEVEL).toInt()
            return LevelInfo(
                level = lvl,
                xpIntoLevel = into,
                xpForNextLevel = XP_PER_LEVEL,
                progress = into.toFloat() / XP_PER_LEVEL.toFloat()
            )
        }
    }
}

data class HealPad(
    val id: String = "",
    val angleDeg: Float = 0f,       // World compass azimuth 0..360°
    val elevationDeg: Float = -6f,  // Slightly below horizon
    val distanceM: Float = 3.5f,    // Virtual 3D AR distance
    val healAmount: Int = 35,
    val active: Boolean = true
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id,
        "angleDeg" to angleDeg.toDouble(),
        "elevationDeg" to elevationDeg.toDouble(),
        "distanceM" to distanceM.toDouble(),
        "healAmount" to healAmount.toLong(),
        "active" to active
    )

    companion object {
        fun fromMap(map: Map<*, *>): HealPad = HealPad(
            id = map["id"] as? String ?: "",
            angleDeg = (map["angleDeg"] as? Number)?.toFloat() ?: 0f,
            elevationDeg = (map["elevationDeg"] as? Number)?.toFloat() ?: -6f,
            distanceM = (map["distanceM"] as? Number)?.toFloat() ?: 3.5f,
            healAmount = (map["healAmount"] as? Number)?.toInt() ?: 35,
            active = map["active"] as? Boolean ?: true
        )
    }
}

enum class GunPart(
    val code: String,
    val label: String,
    val perkDescription: String,
    val costCoins: Int,
    val maxTier: Int,
    val pinX: Float,
    val pinY: Float
) {
    MUZZLE("MUZZLE", "MUZZLE", "Reduces vertical muzzle kick", 120, 3, 0.14f, 0.56f),
    BARREL("BARREL", "BARREL", "Tightens shot spread stability", 150, 3, 0.34f, 0.44f),
    OPTIC("OPTIC", "OPTIC", "Faster ADS optical zoom lock", 140, 3, 0.54f, 0.22f),
    MAG("MAG", "MAG WELL", "+2 rounds capacity per tier", 160, 3, 0.56f, 0.72f),
    TRIGGER("TRIGGER", "TRIGGER", "Crisper fire-rate response", 130, 3, 0.68f, 0.56f),
    GRIP("GRIP", "GRIP", "Reduces handheld sway & recoil", 110, 2, 0.78f, 0.68f)
}
