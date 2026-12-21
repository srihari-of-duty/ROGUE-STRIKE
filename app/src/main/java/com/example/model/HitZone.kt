package com.example.model

data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun contains(x: Float, y: Float): Boolean =
        x in left..right && y in top..bottom
}

enum class HitZone(
    val code: String,
    val label: String,
    val damage: Int
) {
    NONE("NONE", "NO LOCK", 0),
    UNDER_CHEST("UNDER_CHEST", "UNDER CHEST", 10),
    CHEST("CHEST", "CHEST", 15),
    UPPER_CHEST("UPPER_CHEST", "UPPER CHEST", 20),
    HEAD("HEAD", "HEADSHOT", 60);

    companion object {
        fun fromCode(raw: String?): HitZone =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class TrackedTarget(
    val head: NormRect,
    val upperChest: NormRect,
    val chest: NormRect,
    val underChest: NormRect,
    val timestampMs: Long
) {
    fun zoneAt(reticleX: Float = 0.5f, reticleY: Float = 0.5f): HitZone = when {
        head.contains(reticleX, reticleY) -> HitZone.HEAD
        upperChest.contains(reticleX, reticleY) -> HitZone.UPPER_CHEST
        chest.contains(reticleX, reticleY) -> HitZone.CHEST
        underChest.contains(reticleX, reticleY) -> HitZone.UNDER_CHEST
        else -> HitZone.NONE
    }
}
