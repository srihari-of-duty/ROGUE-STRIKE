package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

enum class WeaponId(
    val code: String,
    val displayName: String,
    val category: String,
    val caliber: String,
    val magSize: Int,
    val startReserve: Int,
    val reloadMs: Long,
    val fireIntervalMs: Long,
    val isAutomatic: Boolean,
    val recoilKickDp: Float,
    val recoilPitchDeg: Float,
    val spreadDeg: Float,
    val adsZoom: Float,
    val controlRating: Int,
    val fireRateRating: Int,
    val mobilityRating: Int,
    val muzzleXFraction: Float,
    val muzzleYFraction: Float,
    @param:DrawableRes val drawableRes: Int,
    val description: String
) {
    M9(
        code = "M9",
        displayName = "M9A3 Tactical",
        category = "PISTOL",
        caliber = "9×19mm",
        magSize = 15,
        startReserve = 60,
        reloadMs = 1400L,
        fireIntervalMs = 165L,
        isAutomatic = false,
        recoilKickDp = 16f,
        recoilPitchDeg = 7.5f,
        spreadDeg = 0.8f,
        adsZoom = 1.35f,
        controlRating = 88,
        fireRateRating = 62,
        mobilityRating = 96,
        muzzleXFraction = 0.08f,
        muzzleYFraction = 0.14f,
        drawableRes = R.drawable.img_gun_m9,
        description = "Fast-draw sidearm with glowing tritium sights and crisp single-action trigger."
    ),
    MP5K(
        code = "MP5K",
        displayName = "MP5K-SD",
        category = "SMG",
        caliber = "9×19mm SUP",
        magSize = 30,
        startReserve = 120,
        reloadMs = 1850L,
        fireIntervalMs = 78L,
        isAutomatic = true,
        recoilKickDp = 11f,
        recoilPitchDeg = 4.2f,
        spreadDeg = 1.4f,
        adsZoom = 1.5f,
        controlRating = 80,
        fireRateRating = 95,
        mobilityRating = 90,
        muzzleXFraction = 0.06f,
        muzzleYFraction = 0.24f,
        drawableRes = R.drawable.img_gun_mp5k,
        description = "Suppressed close-quarters submachine gun built for blistering full-auto bursts."
    ),
    M4A1(
        code = "M4A1",
        displayName = "M4A1 Carbine",
        category = "RIFLE",
        caliber = "5.56×45mm",
        magSize = 30,
        startReserve = 90,
        reloadMs = 2150L,
        fireIntervalMs = 96L,
        isAutomatic = true,
        recoilKickDp = 18f,
        recoilPitchDeg = 6.5f,
        spreadDeg = 0.9f,
        adsZoom = 2.0f,
        controlRating = 76,
        fireRateRating = 82,
        mobilityRating = 78,
        muzzleXFraction = 0.05f,
        muzzleYFraction = 0.68f,
        drawableRes = R.drawable.img_gun_m4a1,
        description = "Balanced M-LOK service carbine with holographic optic and steady recoil."
    ),
    SR25(
        code = "SR25",
        displayName = "SR-25 Marksman",
        category = "DMR SNIPER",
        caliber = "7.62×51mm",
        magSize = 10,
        startReserve = 40,
        reloadMs = 2600L,
        fireIntervalMs = 540L,
        isAutomatic = false,
        recoilKickDp = 28f,
        recoilPitchDeg = 12.0f,
        spreadDeg = 0.2f,
        adsZoom = 3.5f,
        controlRating = 62,
        fireRateRating = 42,
        mobilityRating = 62,
        muzzleXFraction = 0.04f,
        muzzleYFraction = 0.56f,
        drawableRes = R.drawable.img_gun_sr25,
        description = "Heavy fluted-barrel precision rifle featuring a 3.5× variable mil-dot glass scope."
    );

    companion object {
        fun fromCode(raw: String?): WeaponId =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: M4A1
    }
}

data class WeaponAmmoState(
    val inMag: Int,
    val reserve: Int
)
