package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.RankTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp metallic geometric emblem renderer for all 8 competitive Rank Tiers
 * (Bronze -> Silver -> Gold -> Platinum -> Diamond -> Master -> Grandmaster -> Champion).
 */
@Composable
fun RankEmblem(
    tier: RankTier,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f

        val metallic = Brush.linearGradient(
            colors = listOf(tier.primaryColor.copy(alpha = 0.98f), Color.White.copy(alpha = 0.9f), tier.accentColor),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )

        // Subtle glow halo for upper competitive tiers
        if (tier.ordinal >= RankTier.DIAMOND.ordinal) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tier.primaryColor.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.35f
                ),
                radius = r * 1.35f,
                center = Offset(cx, cy)
            )
        }

        // Wings for Master / Grandmaster / Champion
        if (tier.ordinal >= RankTier.MASTER.ordinal) {
            val wingSpread = if (tier == RankTier.CHAMPION) r * 1.18f else r * 1.02f
            val leftWing = Path().apply {
                moveTo(cx - r * 0.45f, cy - r * 0.25f)
                lineTo(cx - wingSpread, cy - r * 0.48f)
                lineTo(cx - wingSpread * 0.85f, cy)
                lineTo(cx - wingSpread * 0.95f, cy + r * 0.32f)
                lineTo(cx - r * 0.38f, cy + r * 0.28f)
                close()
            }
            val rightWing = Path().apply {
                moveTo(cx + r * 0.45f, cy - r * 0.25f)
                lineTo(cx + wingSpread, cy - r * 0.48f)
                lineTo(cx + wingSpread * 0.85f, cy)
                lineTo(cx + wingSpread * 0.95f, cy + r * 0.32f)
                lineTo(cx + r * 0.38f, cy + r * 0.28f)
                close()
            }
            drawPath(leftWing, metallic)
            drawPath(rightWing, metallic)
        }

        // Core geometric crest shape per tier
        val sides = when (tier) {
            RankTier.BRONZE -> 0 // Circle shield
            RankTier.SILVER -> 6 // Hexagon
            RankTier.GOLD -> 3   // Crown triangle
            RankTier.PLATINUM -> 5 // Star pentagon
            RankTier.DIAMOND -> 4 // Faceted gem
            RankTier.MASTER -> 8
            RankTier.GRANDMASTER -> 6
            RankTier.CHAMPION -> 4
        }

        if (sides == 0) {
            drawCircle(color = tier.accentColor, radius = r, center = Offset(cx, cy))
            drawCircle(brush = metallic, radius = r, center = Offset(cx, cy), style = Stroke(width = r * 0.22f))
            drawCircle(color = tier.primaryColor, radius = r * 0.38f, center = Offset(cx, cy))
        } else if (tier == RankTier.PLATINUM) {
            val star = Path()
            for (i in 0 until 10) {
                val angle = -PI / 2 + i * PI / 5
                val rad = if (i % 2 == 0) r else r * 0.46f
                val px = cx + (cos(angle) * rad).toFloat()
                val py = cy + (sin(angle) * rad).toFloat()
                if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
            }
            star.close()
            drawPath(star, metallic)
            drawPath(star, tier.accentColor, style = Stroke(width = 3f))
        } else {
            val crest = Path()
            for (i in 0 until sides) {
                val angle = -PI / 2 + i * (2 * PI / sides)
                val px = cx + (cos(angle) * r).toFloat()
                val py = cy + (sin(angle) * r).toFloat()
                if (i == 0) crest.moveTo(px, py) else crest.lineTo(px, py)
            }
            crest.close()
            drawPath(crest, color = tier.accentColor.copy(alpha = 0.85f))
            drawPath(crest, brush = metallic, style = Stroke(width = r * 0.2f))

            // Inner glowing core diamond
            val core = Path().apply {
                moveTo(cx, cy - r * 0.42f)
                lineTo(cx + r * 0.34f, cy)
                lineTo(cx, cy + r * 0.42f)
                lineTo(cx - r * 0.34f, cy)
                close()
            }
            drawPath(core, Color.White.copy(alpha = 0.9f))
            drawPath(core, tier.primaryColor, style = Stroke(width = 2.5f))
        }
    }
}
