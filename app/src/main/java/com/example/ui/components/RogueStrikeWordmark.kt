package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BankGothicStyleFamily
import kotlin.math.roundToInt

/**
 * Stylized ROGUE STRIKE wordmark in wide squared geometric Bank Gothic-style font (Michroma):
 * - Metallic silver/white "ROGUE" headline
 * - Glowing crimson "STRIKE" flanked by double tapered red blade wings
 * - Optional subtle chromatic RGB glitch split driven by [glitchOffsetPx] during opening animation
 */
@Composable
fun RogueStrikeWordmark(
    modifier: Modifier = Modifier,
    titleFontSize: TextUnit = 34.sp,
    strikeFontSize: TextUnit = 15.sp,
    wingWidth: Dp = 50.dp,
    glitchOffsetPx: Float = 0f
) {
    val metallicBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE5EAF0),
            Color(0xFFB4BECB)
        )
    )
    val baseTitleStyle = TextStyle(
        fontFamily = BankGothicStyleFamily,
        fontSize = titleFontSize,
        fontWeight = FontWeight.Bold,
        letterSpacing = 4.5.sp
    )
    val isGlitching = kotlin.math.abs(glitchOffsetPx) > 0.5f

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isGlitching) {
                Text(
                    text = "ROGUE",
                    style = baseTitleStyle,
                    color = Color(0xFF00E5FF),
                    maxLines = 1,
                    modifier = Modifier
                        .offset { IntOffset((-glitchOffsetPx).roundToInt(), 1) }
                        .alpha(0.65f)
                )
                Text(
                    text = "ROGUE",
                    style = baseTitleStyle,
                    color = Color(0xFFFF1E1E),
                    maxLines = 1,
                    modifier = Modifier
                        .offset { IntOffset(glitchOffsetPx.roundToInt(), -1) }
                        .alpha(0.65f)
                )
            }
            Text(
                text = "ROGUE",
                style = baseTitleStyle.copy(
                    brush = metallicBrush,
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.85f),
                        offset = Offset(0f, 5f),
                        blurRadius = 10f
                    )
                ),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            TaperedRedWing(pointLeft = true, width = wingWidth)
            Spacer(modifier = Modifier.width(8.dp))
            Box(contentAlignment = Alignment.Center) {
                if (isGlitching) {
                    Text(
                        text = "STRIKE",
                        style = TextStyle(
                            fontFamily = BankGothicStyleFamily,
                            fontSize = strikeFontSize,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 5.sp
                        ),
                        color = Color(0xFF00E5FF),
                        maxLines = 1,
                        modifier = Modifier
                            .offset { IntOffset((glitchOffsetPx * 0.8f).roundToInt(), 0) }
                            .alpha(0.6f)
                    )
                }
                Text(
                    text = "STRIKE",
                    style = TextStyle(
                        fontFamily = BankGothicStyleFamily,
                        fontSize = strikeFontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 5.sp,
                        shadow = Shadow(
                            color = Color(0xFFFF1A1A).copy(alpha = 0.85f),
                            offset = Offset.Zero,
                            blurRadius = 16f
                        )
                    ),
                    color = Color(0xFFFF1E1E),
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            TaperedRedWing(pointLeft = false, width = wingWidth)
        }
    }
}

@Composable
private fun TaperedRedWing(
    pointLeft: Boolean,
    width: Dp
) {
    Canvas(
        modifier = Modifier
            .width(width)
            .height(14.dp)
    ) {
        val w = size.width
        val h = size.height
        val tipX = if (pointLeft) 0f else w
        val baseX = if (pointLeft) w else 0f

        val gradient = Brush.horizontalGradient(
            colors = if (pointLeft) {
                listOf(Color.Transparent, Color(0xFFFF1E1E), Color(0xFFFF3A3A))
            } else {
                listOf(Color(0xFFFF3A3A), Color(0xFFFF1E1E), Color.Transparent)
            }
        )

        val topBlade = Path().apply {
            moveTo(tipX, h * 0.30f)
            lineTo(baseX, h * 0.14f)
            lineTo(baseX, h * 0.38f)
            close()
        }
        drawPath(path = topBlade, brush = gradient)

        val innerTipX = if (pointLeft) w * 0.28f else w * 0.72f
        val bottomBlade = Path().apply {
            moveTo(innerTipX, h * 0.72f)
            lineTo(baseX, h * 0.56f)
            lineTo(baseX, h * 0.80f)
            close()
        }
        drawPath(path = bottomBlade, brush = gradient)
    }
}
