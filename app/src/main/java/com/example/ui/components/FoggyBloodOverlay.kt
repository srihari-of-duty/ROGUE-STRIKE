package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.viewmodel.BloodMark
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private data class PrecomputedBlob(val dx: Float, val dy: Float, val radiusFactor: Float, val alphaFactor: Float)
private data class PrecomputedSpeck(val dx: Float, val dy: Float, val radiusPx: Float, val alphaFactor: Float)
private data class PrecomputedBloodMark(
    val centerX: Float,
    val centerY: Float,
    val radiusFraction: Float,
    val alpha: Float,
    val blobs: List<PrecomputedBlob>,
    val specks: List<PrecomputedSpeck>
)

private val FogMidColor = Color(0xFF660808)
private val FogBrightColor = Color(0xFF9E1111)
private val FogEdgeColor = Color(0xFF420404)
private val MarkBloomCore = Color(0xFFB31217)
private val MarkBloomMid = Color(0xFF7D0A0E)
private val BlobCore = Color(0xFFCC1419)
private val BlobMid = Color(0xFF5A0507)
private val SpeckColor = Color(0xFF91090E)

/**
 * Renders atmospheric, organic foggy crimson blood marks & drifting mist vignette
 * whenever the real opposite player lands a shot (-10 / -15 / -20 / -60).
 * Optimized: pre-computes droplet geometry on mark list change and only runs pulse animation at low HP.
 */
@Composable
fun FoggyBloodOverlay(
    bloodMarks: List<BloodMark>,
    currentHp: Int,
    damageFlashAlpha: Float,
    modifier: Modifier = Modifier
) {
    val damageRatio = ((100 - currentHp).coerceIn(0, 100) / 100f)
    if (bloodMarks.isEmpty() && damageRatio <= 0.02f && damageFlashAlpha <= 0.02f) {
        return
    }

    val pulse = if (currentHp <= 39) {
        val infinite = rememberInfiniteTransition(label = "blood_fog_pulse")
        val p by infinite.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 860, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        p
    } else {
        1.0f
    }

    // Pre-compute random blob/speck offsets only when bloodMarks changes (zero Random calls inside draw)
    val preparedMarks = remember(bloodMarks) {
        bloodMarks.map { mark ->
            val rng = Random(mark.seed)
            val blobs = List(7) {
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist = rng.nextFloat() * 0.75f
                PrecomputedBlob(
                    dx = cos(angle) * dist,
                    dy = sin(angle) * dist,
                    radiusFactor = 0.14f + rng.nextFloat() * 0.24f,
                    alphaFactor = 0.48f + rng.nextFloat() * 0.28f
                )
            }
            val specks = List(12) {
                val angle = rng.nextFloat() * 2f * PI.toFloat()
                val dist = 0.45f + rng.nextFloat() * 0.9f
                PrecomputedSpeck(
                    dx = cos(angle) * dist,
                    dy = sin(angle) * dist,
                    radiusPx = 2.5f + rng.nextFloat() * 8f,
                    alphaFactor = 0.35f + rng.nextFloat() * 0.35f
                )
            }
            PrecomputedBloodMark(
                centerX = mark.centerX,
                centerY = mark.centerY,
                radiusFraction = mark.radiusFraction,
                alpha = mark.alpha,
                blobs = blobs,
                specks = specks
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val baseDim = min(w, h)

        // 1. Persistent misty crimson edge fog proportional to missing HP
        if (damageRatio > 0.02f || damageFlashAlpha > 0.02f) {
            val edgeAlpha = (damageRatio * 0.56f * pulse + damageFlashAlpha * 0.65f).coerceIn(0f, 0.88f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        FogMidColor.copy(alpha = edgeAlpha * 0.35f),
                        FogBrightColor.copy(alpha = edgeAlpha * 0.72f),
                        FogEdgeColor.copy(alpha = edgeAlpha)
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = baseDim * (0.98f - damageRatio * 0.25f)
                )
            )
        }

        // 2. Individual organic foggy blood splatter marks from each landed hit
        preparedMarks.forEach { mark ->
            val cx = mark.centerX * w
            val cy = mark.centerY * h
            val r = mark.radiusFraction * baseDim
            val a = mark.alpha

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        MarkBloomCore.copy(alpha = a * 0.42f),
                        MarkBloomMid.copy(alpha = a * 0.26f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.45f
                ),
                radius = r * 1.45f,
                center = Offset(cx, cy)
            )

            mark.blobs.forEach { blob ->
                val bx = cx + blob.dx * r
                val by = cy + blob.dy * r
                val br = r * blob.radiusFactor
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            BlobCore.copy(alpha = a * blob.alphaFactor),
                            BlobMid.copy(alpha = a * 0.22f),
                            Color.Transparent
                        ),
                        center = Offset(bx, by),
                        radius = br
                    ),
                    radius = br,
                    center = Offset(bx, by)
                )
            }

            mark.specks.forEach { speck ->
                drawCircle(
                    color = SpeckColor.copy(alpha = a * speck.alphaFactor),
                    radius = speck.radiusPx,
                    center = Offset(cx + speck.dx * r, cy + speck.dy * r)
                )
            }
        }
    }
}
