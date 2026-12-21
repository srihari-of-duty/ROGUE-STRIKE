package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.HitZone
import com.example.model.NormRect
import com.example.model.TrackedTarget
import com.example.model.WeaponId
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import com.example.viewmodel.HitMarkerEvent
import com.example.viewmodel.IncomingHitBanner

private val TargetDashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)

@Composable
fun AnatomicalTargetOverlay(
    target: TrackedTarget?,
    lockedZone: HitZone,
    modifier: Modifier = Modifier
) {
    if (target == null) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val dash = TargetDashEffect

        fun drawZone(rect: NormRect, zone: HitZone, baseColor: Color) {
            val isLocked = lockedZone == zone
            val color = if (isLocked) baseColor else baseColor.copy(alpha = 0.36f)
            val strokeW = if (isLocked) 4f else 2f
            val left = rect.left * w
            val top = rect.top * h
            val rw = (rect.right - rect.left) * w
            val rh = (rect.bottom - rect.top) * h
            drawRect(
                color = color.copy(alpha = if (isLocked) 0.16f else 0.04f),
                topLeft = Offset(left, top),
                size = Size(rw, rh)
            )
            drawRect(
                color = color,
                topLeft = Offset(left, top),
                size = Size(rw, rh),
                style = Stroke(width = strokeW, pathEffect = if (isLocked) null else dash)
            )
        }

        drawZone(target.head, HitZone.HEAD, TacticalCrimson)
        drawZone(target.upperChest, HitZone.UPPER_CHEST, TacticalAmber)
        drawZone(target.chest, HitZone.CHEST, TacticalWhite)
        drawZone(target.underChest, HitZone.UNDER_CHEST, TacticalTeal)
    }
}

@Composable
fun TacticalCrosshairOverlay(
    weapon: WeaponId,
    lockedZone: HitZone,
    isAds: Boolean,
    hitMarker: HitMarkerEvent?,
    showHitMarker: Boolean,
    recoilBloom: Float,
    modifier: Modifier = Modifier
) {
    val reticleColor = when (lockedZone) {
        HitZone.HEAD -> TacticalCrimson
        HitZone.UPPER_CHEST -> TacticalAmber
        HitZone.CHEST, HitZone.UNDER_CHEST -> TacticalTeal
        HitZone.NONE -> TacticalWhite.copy(alpha = 0.88f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Sniper mil-dot full scope glass when ADS with SR-25
        if (isAds && weapon == WeaponId.SR25) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val radius = minOf(size.width, size.height) * 0.42f

                // Outer blacked-out scope housing
                drawRect(color = Color.Black.copy(alpha = 0.94f))
                drawCircle(
                    color = Color.Transparent,
                    radius = radius,
                    center = Offset(cx, cy),
                    blendMode = BlendMode.Clear
                )
                // Glass rim & subtle tactical amber tint ring
                drawCircle(
                    color = Color(0xFF1F2937),
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 18f)
                )
                drawCircle(
                    color = TacticalCrimson.copy(alpha = 0.55f),
                    radius = radius - 10f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )

                // Mil-dot precision crosshairs
                drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx - radius, cy), Offset(cx + radius, cy), strokeWidth = 2.5f)
                drawLine(Color.Black.copy(alpha = 0.88f), Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2.5f)
                for (i in 1..4) {
                    val d = i * (radius * 0.16f)
                    drawCircle(Color.Black, radius = 4f, center = Offset(cx + d, cy))
                    drawCircle(Color.Black, radius = 4f, center = Offset(cx - d, cy))
                    drawCircle(Color.Black, radius = 4f, center = Offset(cx, cy + d))
                    drawCircle(Color.Black, radius = 4f, center = Offset(cx, cy - d))
                }
                drawCircle(TacticalCrimson, radius = 5.5f, center = Offset(cx, cy))
            }
        } else {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val gap = (if (isAds) 10f else 18f) + recoilBloom * 18f + weapon.spreadDeg * 5f
                val tick = if (isAds) 16f else 22f
                val sw = if (lockedZone != HitZone.NONE) 4.2f else 3f

                // 4 reticle arms
                drawLine(reticleColor, Offset(cx - gap - tick, cy), Offset(cx - gap, cy), strokeWidth = sw)
                drawLine(reticleColor, Offset(cx + gap, cy), Offset(cx + gap + tick, cy), strokeWidth = sw)
                drawLine(reticleColor, Offset(cx, cy - gap - tick), Offset(cx, cy - gap), strokeWidth = sw)
                drawLine(reticleColor, Offset(cx, cy + gap), Offset(cx, cy + gap + tick), strokeWidth = sw)

                // Center precision dot
                drawCircle(
                    color = if (lockedZone == HitZone.HEAD) TacticalCrimson else TacticalCrimson.copy(alpha = 0.9f),
                    radius = if (lockedZone != HitZone.NONE) 5.5f else 4f,
                    center = Offset(cx, cy)
                )

                // Target lock-on outer corner brackets
                if (lockedZone != HitZone.NONE) {
                    val b = gap + tick + 12f
                    val l = 14f
                    drawLine(reticleColor, Offset(cx - b, cy - b), Offset(cx - b + l, cy - b), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx - b, cy - b), Offset(cx - b, cy - b + l), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx + b, cy - b), Offset(cx + b - l, cy - b), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx + b, cy - b), Offset(cx + b, cy - b + l), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx - b, cy + b), Offset(cx - b + l, cy + b), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx - b, cy + b), Offset(cx - b, cy + b - l), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx + b, cy + b), Offset(cx + b - l, cy + b), strokeWidth = 3f)
                    drawLine(reticleColor, Offset(cx + b, cy + b), Offset(cx + b, cy + b - l), strokeWidth = 3f)
                }

                // Crisp hitmarker X when your shot lands
                if (showHitMarker && hitMarker != null) {
                    val hc = if (hitMarker.zone == HitZone.HEAD) TacticalCrimson else TacticalWhite
                    val hd1 = 10f
                    val hd2 = 26f
                    drawLine(hc, Offset(cx - hd2, cy - hd2), Offset(cx - hd1, cy - hd1), strokeWidth = 5f)
                    drawLine(hc, Offset(cx + hd2, cy - hd2), Offset(cx + hd1, cy - hd1), strokeWidth = 5f)
                    drawLine(hc, Offset(cx - hd2, cy + hd2), Offset(cx - hd1, cy + hd1), strokeWidth = 5f)
                    drawLine(hc, Offset(cx + hd2, cy + hd2), Offset(cx + hd1, cy + hd1), strokeWidth = 5f)
                }
            }
        }

        // Floating damage indicator when YOU hit the opponent
        AnimatedVisibility(
            visible = showHitMarker && hitMarker != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-56).dp)
        ) {
            val hm = hitMarker
            if (hm != null) {
                Surface(
                    color = (if (hm.zone == HitZone.HEAD) TacticalCrimson else TacticalCarbon).copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "-${hm.damage}  ${hm.zone.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = TacticalWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Target lock status badge slightly below center crosshair
        if (lockedZone != HitZone.NONE) {
            Surface(
                color = TacticalCarbon.copy(alpha = 0.72f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 48.dp)
                    .border(1.dp, reticleColor.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
            ) {
                Text(
                    text = "LOCK: ${lockedZone.label} [-${lockedZone.damage}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = reticleColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
fun IncomingHitAlert(
    banner: IncomingHitBanner?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        if (banner != null) {
            Surface(
                color = TacticalCrimson.copy(alpha = 0.86f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.border(1.dp, TacticalWhite.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            ) {
                Text(
                    text = "-${banner.damage} HP  •  ${banner.zone.label}",
                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.2.sp),
                    color = TacticalWhite,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun HealthBarPanel(
    label: String,
    hp: Int,
    accent: Color,
    alignEnd: Boolean,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        hp <= 25 -> TacticalCrimson
        hp <= 55 -> TacticalAmber
        else -> accent
    }
    Column(
        modifier = modifier
            .background(TacticalCarbon.copy(alpha = 0.76f), RoundedCornerShape(8.dp))
            .border(1.dp, barColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.take(12),
                style = MaterialTheme.typography.labelSmall,
                color = TacticalMuted
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$hp",
                style = MaterialTheme.typography.labelLarge,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (hp.coerceIn(0, 100) / 100f) },
            color = barColor,
            trackColor = Color.White.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}
