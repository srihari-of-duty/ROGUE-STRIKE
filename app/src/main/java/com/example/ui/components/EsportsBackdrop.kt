package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import kotlin.random.Random

/**
 * Shared widescreen esports atmosphere backdrop matching the reference screenshots:
 * Obsidian stage, subtle diagonal crimson banner ribbon, radial spotlight, floor perspective grid,
 * and low-cost drifting glowing embers.
 */
@Composable
fun EsportsGameBackdrop(
    modifier: Modifier = Modifier,
    accentColor: Color = TacticalCrimson,
    showDiagonalSlash: Boolean = true,
    showPerspectiveGrid: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val embers = remember {
        val rng = Random(1337)
        List(18) {
            Triple(rng.nextFloat(), rng.nextFloat(), 1.8f + rng.nextFloat() * 3.4f)
        }
    }
    val infinite = rememberInfiniteTransition(label = "esports_bg")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "bg_ember_drift"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF07090C), Color(0xFF13090C), TacticalObsidian)
                )
            )
    ) {
        // Static spotlight layer avoids per-frame radialGradient allocations inside Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
                        radius = 900f
                    )
                )
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Diagonal crimson ribbon accent (Reference Image 1 aesthetic)
            if (showDiagonalSlash) {
                val slash = Path().apply {
                    moveTo(0f, h * 0.78f)
                    lineTo(w, h * 0.36f)
                    lineTo(w, h * 0.52f)
                    lineTo(0f, h * 0.94f)
                    close()
                }
                drawPath(path = slash, color = accentColor.copy(alpha = 0.085f))
            }

            // Subtle floor perspective grid for grounded esports staging
            if (showPerspectiveGrid) {
                val horizonY = h * 0.68f
                val vpX = w * 0.50f
                val gridColor = accentColor.copy(alpha = 0.14f)
                for (i in 0..4) {
                    val frac = i / 4f
                    val y = horizonY + frac * frac * (h - horizonY)
                    drawLine(gridColor.copy(alpha = 0.05f + frac * 0.12f), Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }
                for (i in -6..6) {
                    val bottomX = vpX + i * (w / 7f)
                    drawLine(gridColor.copy(alpha = 0.08f), Offset(vpX, horizonY), Offset(bottomX, h), strokeWidth = 1f)
                }
            }

            // Slow drifting crimson & amber embers
            embers.forEach { (fx, fy, r) ->
                val y = ((fy - drift) + 1f) % 1f
                drawCircle(
                    color = if (r > 3.5f) TacticalCrimsonGlow.copy(alpha = 0.36f) else TacticalAmber.copy(alpha = 0.28f),
                    radius = r,
                    center = Offset(fx * w, y * h)
                )
            }
        }

        content()
    }
}

/**
 * Compact 48dp touch-target Music & SFX toggles for landscape top bars and Combat HUD.
 */
@Composable
fun AudioToggleButtons(
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    modifier: Modifier = Modifier,
    compactBackground: Boolean = false
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleMusic,
            modifier = Modifier
                .then(
                    if (compactBackground) {
                        Modifier
                            .background(TacticalCarbon.copy(alpha = 0.75f), CircleShape)
                            .border(1.dp, TacticalSlateBorder.copy(alpha = 0.6f), CircleShape)
                    } else Modifier
                )
                .testTag("music_toggle_button")
        ) {
            Icon(
                imageVector = if (musicMuted) Icons.Default.MusicOff else Icons.Default.MusicNote,
                contentDescription = if (musicMuted) "Unmute Music" else "Mute Music",
                tint = if (musicMuted) TacticalMuted else TacticalTeal,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(
            onClick = onToggleSfx,
            modifier = Modifier
                .then(
                    if (compactBackground) {
                        Modifier
                            .background(TacticalCarbon.copy(alpha = 0.75f), CircleShape)
                            .border(1.dp, TacticalSlateBorder.copy(alpha = 0.6f), CircleShape)
                    } else Modifier
                )
                .testTag("sfx_toggle_button")
        ) {
            Icon(
                imageVector = if (sfxMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (sfxMuted) "Unmute SFX" else "Mute SFX",
                tint = if (sfxMuted) TacticalMuted else TacticalWhite,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
