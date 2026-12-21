package com.example.ui.components

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.WeaponId
import com.example.ui.theme.BrassGold
import com.example.ui.theme.MuzzleHot
import com.example.ui.theme.MuzzleOrange
import com.example.viewmodel.ShellCasing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val SleeveColor = Color(0xFF1F2A38)
private val GloveBodyColor = Color(0xFF141820)
private val GloveTrimColor = Color(0xFF334155)

/**
 * Photorealistic first-person weapon renderer with tactical gloved supporting hand & sleeve,
 * recoil kickback, muzzle flash, gyro sway lambda (zero parent recomposition!), and vsync-paced brass casings.
 */
@Composable
fun FirstPersonWeaponOverlay(
    weapon: WeaponId,
    recoilKickCounter: Long,
    muzzleFlashId: Long,
    isReloading: Boolean,
    reloadProgress: Float,
    isAds: Boolean,
    gyroSwayProvider: () -> Offset,
    shellCasings: List<ShellCasing>,
    modifier: Modifier = Modifier,
    hideWeapon: Boolean = false
) {
    val kickAnim = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(recoilKickCounter) {
        if (recoilKickCounter > 0L) {
            kickAnim.snapTo(1f)
            kickAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    LaunchedEffect(muzzleFlashId) {
        if (muzzleFlashId > 0L) {
            flashAlpha.snapTo(1f)
            flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 85))
        }
    }

    // Key on last casing ID (NOT size!) so sustained full-auto fire past 10 casings stays buttery smooth
    val latestCasingId = shellCasings.lastOrNull()?.id ?: 0L
    LaunchedEffect(latestCasingId) {
        if (latestCasingId > 0L) {
            val end = SystemClock.elapsedRealtime() + 700L
            while (SystemClock.elapsedRealtime() < end) {
                withFrameNanos {
                    nowMs = SystemClock.elapsedRealtime()
                }
            }
        }
    }

    val reloadDropY by animateFloatAsState(
        targetValue = if (isReloading) sin(reloadProgress * PI).toFloat() * 140f else 0f,
        label = "reload_drop"
    )
    val reloadTilt by animateFloatAsState(
        targetValue = if (isReloading) sin(reloadProgress * PI).toFloat() * -24f else 0f,
        label = "reload_tilt"
    )

    val adsHide = if ((isAds && weapon == WeaponId.SR25) || hideWeapon) 0f else 1f
    val adsShiftX = if (isAds) -48f else 0f
    val adsShiftY = if (isAds) -24f else 0f
    val kickVal = kickAnim.value

    // Pre-compute muzzle flash spike path once per shot instead of every animation frame
    val flashSpikes = remember(muzzleFlashId, weapon) {
        val rng = Random(muzzleFlashId)
        val r = when (weapon) {
            WeaponId.SR25 -> 115f
            WeaponId.MP5K -> 52f
            else -> 82f
        }
        val spikes = 6
        val radii = FloatArray(spikes * 2) { i ->
            if (i % 2 == 0) r * (0.75f + rng.nextFloat() * 0.55f) else r * 0.24f
        }
        val angles = FloatArray(spikes * 2) { i ->
            (i * PI / spikes).toFloat() + rng.nextFloat() * 0.18f
        }
        Triple(r, radii, angles)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth(0.82f)
                .height(260.dp)
                .offset {
                    val sway = gyroSwayProvider()
                    IntOffset(
                        x = (sway.x + kickVal * 26f + adsShiftX + 24f).roundToInt(),
                        y = (sway.y + kickVal * weapon.recoilKickDp * 2.2f + reloadDropY + adsShiftY + 12f).roundToInt()
                    )
                }
                .rotate(kickVal * weapon.recoilPitchDeg + reloadTilt + gyroSwayProvider().x * 0.08f)
                .scale(if (isAds) 1.08f else 1.0f)
                .alpha(adsHide)
        ) {
            // Tactical gloved arm & supporting hand beneath weapon handguard/grip
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val sleeve = Path().apply {
                    moveTo(w * 0.06f, h + 20f)
                    lineTo(w * 0.34f, h * 0.56f)
                    lineTo(w * 0.50f, h * 0.62f)
                    lineTo(w * 0.28f, h + 20f)
                    close()
                }
                drawPath(sleeve, SleeveColor)
                drawRoundRect(
                    color = GloveBodyColor,
                    topLeft = Offset(w * 0.31f, h * 0.50f),
                    size = Size(w * 0.14f, h * 0.22f),
                    cornerRadius = CornerRadius(18f, 18f)
                )
                drawRoundRect(
                    color = GloveTrimColor,
                    topLeft = Offset(w * 0.32f, h * 0.53f),
                    size = Size(w * 0.11f, h * 0.04f),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = GloveBodyColor,
                    topLeft = Offset(w * 0.68f, h * 0.62f),
                    size = Size(w * 0.18f, h * 0.42f),
                    cornerRadius = CornerRadius(24f, 24f)
                )
            }

            Image(
                painter = painterResource(id = weapon.drawableRes),
                contentDescription = weapon.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            if (flashAlpha.value > 0.02f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val mx = size.width * weapon.muzzleXFraction
                    val my = size.height * weapon.muzzleYFraction
                    val (r, radii, angles) = flashSpikes
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                MuzzleHot.copy(alpha = flashAlpha.value),
                                MuzzleOrange.copy(alpha = flashAlpha.value * 0.78f),
                                Color.Transparent
                            ),
                            center = Offset(mx, my),
                            radius = r * 1.4f
                        ),
                        radius = r * 1.4f,
                        center = Offset(mx, my)
                    )
                    val path = Path()
                    for (i in radii.indices) {
                        val px = mx + cos(angles[i]) * radii[i]
                        val py = my + sin(angles[i]) * radii[i]
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, color = MuzzleHot.copy(alpha = flashAlpha.value * 0.92f))
                }
            }
        }

        if (shellCasings.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val originX = size.width * 0.68f
                val originY = size.height * 0.72f
                shellCasings.forEach { casing ->
                    val t = ((nowMs - casing.startMs) / 1000f).coerceIn(0f, 0.8f)
                    if (t < 0.65f) {
                        val x = originX + casing.vx * t
                        val y = originY + casing.vy * t + 980f * t * t
                        val alpha = (1f - t / 0.65f).coerceIn(0f, 1f)
                        rotate(degrees = casing.spin + t * 920f, pivot = Offset(x, y)) {
                            drawRoundRect(
                                color = BrassGold.copy(alpha = alpha),
                                topLeft = Offset(x - 10f, y - 4f),
                                size = Size(20f, 8f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    }
                }
            }
        }
    }
}
