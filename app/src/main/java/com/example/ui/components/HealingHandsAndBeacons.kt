package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.engine.MotionTelemetry
import com.example.model.HealPad
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Renders floating 3D-projected virtual AR healing points anchored in real-world compass space
 * using the device's real Accelerometer + Magnetometer heading telemetry.
 */
@Composable
fun HealingBeacons3DOverlay(
    healPads: List<HealPad>,
    telemetryProvider: () -> MotionTelemetry,
    currentHp: Int,
    onClaimPad: (HealPad) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePads = healPads.filter { it.active }
    if (activePads.isEmpty()) return

    val infinite = rememberInfiniteTransition(label = "heal_beacon_anim")
    val bob by infinite.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bob"
    )
    val spin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin"
    )

    val hfov = 68f
    val vfov = 52f
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val telemetry = telemetryProvider()
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // Determine nearest off-screen pad direction for edge guidance arrow
        val nearestDelta = activePads.map { pad ->
            var d = pad.angleDeg - telemetry.azimuthDeg
            if (d > 180f) d -= 360f
            if (d < -180f) d += 360f
            pad to d
        }.minByOrNull { abs(it.second) }

        if (nearestDelta != null && abs(nearestDelta.second) > hfov * 0.48f) {
            val isRight = nearestDelta.second > 0f
            Surface(
                color = TacticalGreen.copy(alpha = 0.22f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 10.dp)
                    .border(1.dp, TacticalGreen.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .clickable { onClaimPad(nearestDelta.first) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isRight) "HEAL +${nearestDelta.first.healAmount} ▶" else "◀ HEAL +${nearestDelta.first.healAmount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalGreen
                    )
                }
            }
        }

        // Draw every visible 3D floating AR healing pad beacon inside camera frustum
        activePads.forEach { pad ->
            var deltaAz = pad.angleDeg - telemetry.azimuthDeg
            if (deltaAz > 180f) deltaAz -= 360f
            if (deltaAz < -180f) deltaAz += 360f
            val deltaEl = pad.elevationDeg - telemetry.pitchDeg.coerceIn(-45f, 45f)

            if (abs(deltaAz) <= hfov * 0.56f && abs(deltaEl) <= vfov * 0.72f) {
                val nx = (0.5f + deltaAz / hfov).coerceIn(0.12f, 0.88f)
                val ny = (0.5f - deltaEl / vfov).coerceIn(0.20f, 0.76f)
                val perspScale = (1.35f - (pad.distanceM / 9f)).coerceIn(0.58f, 1.15f)
                val beaconSize = (78f * perspScale).dp
                val halfBeaconPx = with(density) { (beaconSize / 2f).toPx() }

                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    x = (nx * widthPx - halfBeaconPx).roundToInt(),
                                    y = (ny * heightPx - halfBeaconPx + bob).roundToInt()
                                )
                            }
                            .clickable { onClaimPad(pad) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(beaconSize)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val r = size.minDimension * 0.42f

                                // Vertical AR beam halo
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, TacticalGreen.copy(alpha = 0.25f), TacticalTeal.copy(alpha = 0.5f))
                                    ),
                                    topLeft = Offset(cx - r * 0.35f, 0f),
                                    size = Size(r * 0.7f, size.height)
                                )
                                // Rotating 3D isometric hexagon ring
                                rotate(degrees = spin, pivot = Offset(cx, cy)) {
                                    val hex = Path()
                                    for (i in 0 until 6) {
                                        val a = i * PI / 3
                                        val px = cx + (cos(a) * r).toFloat()
                                        val py = cy + (sin(a) * r * 0.72f).toFloat()
                                        if (i == 0) hex.moveTo(px, py) else hex.lineTo(px, py)
                                    }
                                    hex.close()
                                    drawPath(hex, TacticalGreen.copy(alpha = 0.26f))
                                    drawPath(hex, TacticalGreen, style = Stroke(width = 3.5f))
                                }
                                // Glowing radial core
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(TacticalGreen.copy(alpha = 0.78f), Color.Transparent),
                                        center = Offset(cx, cy),
                                        radius = r * 0.9f
                                    ),
                                    radius = r * 0.9f,
                                    center = Offset(cx, cy)
                                )
                            }
                            Icon(
                                Icons.Default.Add,
                                contentDescription = "3D Heal Point",
                                tint = TacticalWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Surface(
                            color = TacticalCarbon.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, TacticalGreen, RoundedCornerShape(6.dp))
                        ) {
                            Text(
                                text = "+${pad.healAmount} HP  •  ${"%.1f".format(pad.distanceM)}m",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * First-person tactical GLOVED HANDS healing animation:
 * Both gloved hands lift a glowing emerald Med-Syringe / Stim Pack into center view,
 * press the plunger with pulsing bio-heal rings & rising green healing particles.
 */
@Composable
fun HealingHandsAnimation(
    healAnimId: Long,
    modifier: Modifier = Modifier
) {
    if (healAnimId <= 0L) return
    val progress = remember { Animatable(0f) }

    LaunchedEffect(healAnimId) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1250, easing = FastOutSlowInEasing))
    }

    val p = progress.value
    if (p <= 0f || p >= 1f) return

    // Lift up smoothly (0..0.28), hold & inject (0.28..0.72), lower away (0.72..1.0)
    val lift = when {
        p < 0.28f -> p / 0.28f
        p < 0.72f -> 1f
        else -> 1f - ((p - 0.72f) / 0.28f)
    }
    val pulseRing = if (p in 0.28f..0.82f) (p - 0.28f) / 0.54f else 0f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * (0.98f - lift * 0.32f)

        // Emerald healing mist glow over camera lens
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    TacticalGreen.copy(alpha = lift * 0.28f),
                    TacticalTeal.copy(alpha = lift * 0.14f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = minOf(w, h) * 0.75f
            )
        )

        // Expanding heal pulse wave
        if (pulseRing > 0f) {
            drawCircle(
                color = TacticalGreen.copy(alpha = (1f - pulseRing) * 0.75f),
                radius = pulseRing * minOf(w, h) * 0.48f,
                center = Offset(cx, cy - 40f),
                style = Stroke(width = 8f * (1f - pulseRing) + 2f)
            )
        }

        val gloveDark = Color(0xFF1A2029)
        val gloveTrim = Color(0xFF334155)
        val sleeveColor = Color(0xFF1E293B)
        val injectDrop = if (p in 0.35f..0.68f) ((p - 0.35f) / 0.33f) * 28f else 0f

        // Left Tactical Gloved Arm & Hand gripping med-injector body
        val leftArm = Path().apply {
            moveTo(w * 0.08f, h + 40f)
            lineTo(cx - 115f, cy - 10f)
            lineTo(cx - 50f, cy - 20f)
            lineTo(w * 0.28f, h + 40f)
            close()
        }
        drawPath(leftArm, sleeveColor)
        drawRoundRect(
            color = gloveDark,
            topLeft = Offset(cx - 108f, cy - 42f),
            size = Size(86f, 108f),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = gloveTrim,
            topLeft = Offset(cx - 100f, cy - 20f),
            size = Size(70f, 16f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        // Tactical Glowing Emerald Med-Syringe / Stim Pack centered between hands
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(cx - 28f, cy - 120f),
            size = Size(56f, 195f),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            color = TacticalGreen,
            topLeft = Offset(cx - 20f, cy - 95f + injectDrop * 0.6f),
            size = Size(40f, 128f - injectDrop * 0.6f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Medical white cross emblem on stim vial
        drawRect(TacticalWhite, topLeft = Offset(cx - 14f, cy - 40f), size = Size(28f, 9f))
        drawRect(TacticalWhite, topLeft = Offset(cx - 4.5f, cy - 49.5f), size = Size(9f, 28f))
        // Steel injector needle cap
        drawRect(Color(0xFFCBD5E1), topLeft = Offset(cx - 6f, cy - 150f), size = Size(12f, 32f))

        // Right Tactical Gloved Arm & Hand pressing plunger
        val rightArm = Path().apply {
            moveTo(w * 0.92f, h + 40f)
            lineTo(cx + 115f, cy - 45f + injectDrop)
            lineTo(cx + 42f, cy - 115f + injectDrop)
            lineTo(w * 0.72f, h + 40f)
            close()
        }
        drawPath(rightArm, sleeveColor)
        drawRoundRect(
            color = gloveDark,
            topLeft = Offset(cx + 18f, cy - 135f + injectDrop),
            size = Size(88f, 102f),
            cornerRadius = CornerRadius(24f, 24f)
        )
        drawRoundRect(
            color = TacticalGreen.copy(alpha = 0.7f),
            topLeft = Offset(cx + 28f, cy - 115f + injectDrop),
            size = Size(68f, 10f),
            cornerRadius = CornerRadius(5f, 5f)
        )

        // Rising emerald healing sparkles
        val rng = Random(healAnimId)
        for (i in 0 until 18) {
            val sx = cx + (rng.nextFloat() - 0.5f) * w * 0.72f
            val speed = 0.5f + rng.nextFloat() * 0.8f
            val sy = h - ((p * speed * h * 1.15f) + rng.nextFloat() * h * 0.35f) % h
            drawCircle(
                color = TacticalGreen.copy(alpha = (1f - p * 0.75f) * 0.85f),
                radius = 5f + rng.nextFloat() * 8f,
                center = Offset(sx, sy)
            )
        }
    }
}
