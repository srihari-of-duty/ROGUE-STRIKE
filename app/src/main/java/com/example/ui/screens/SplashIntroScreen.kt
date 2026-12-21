package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.RogueStrikeWordmark
import com.example.ui.theme.BankGothicStyleFamily
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalObsidian
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Fullscreen landscape cinematic opening sequence:
 * Phase 1 (0.0–1.9s): Animated logo + Bank Gothic-style ROGUE STRIKE slam with subtle RGB glitch bursts
 * Phase 2 (1.9–4.3s): Matching compact slam/glow reveal of small "provide by HARRY DRACO" credit
 */
@Composable
fun SplashIntroScreen(
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(2.1f) }
    val logoAlpha = remember { Animatable(0f) }
    val ringScale = remember { Animatable(0.3f) }
    val ringAlpha = remember { Animatable(0f) }
    val flashAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val creditScale = remember { Animatable(1.75f) }
    val creditAlpha = remember { Animatable(0f) }
    val barWidth = remember { Animatable(0f) }

    // Subtle realistic glitch state (RGB chromatic split, horizontal micro-jitter, slice stripes)
    var glitchOffsetPx by remember { mutableFloatStateOf(0f) }
    var glitchJitterX by remember { mutableFloatStateOf(0f) }
    var glitchSeed by remember { mutableIntStateOf(0) }

    val embers = remember {
        val rng = Random(77)
        List(24) {
            Triple(rng.nextFloat(), rng.nextFloat(), 2.2f + rng.nextFloat() * 5.0f)
        }
    }
    val infinite = rememberInfiniteTransition(label = "intro_fx")
    val radarSpin by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_spin"
    )
    val emberDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "ember_drift"
    )

    LaunchedEffect(Unit) {
        suspend fun pulseGlitch(burstFrames: Int, maxOffset: Float, maxJitter: Float) {
            val rng = Random(burstFrames * 31 + 7)
            repeat(burstFrames) { i ->
                val sign = if (i % 2 == 0) 1f else -1f
                glitchOffsetPx = sign * (maxOffset * (0.5f + rng.nextFloat() * 0.5f))
                glitchJitterX = (rng.nextFloat() * 2f - 1f) * maxJitter
                glitchSeed = i + 1
                delay(38L)
            }
            glitchOffsetPx = 0f
            glitchJitterX = 0f
            glitchSeed = 0
        }

        // Phase 1: Dramatic Logo slam & crimson pulse ring + quick realistic glitch lock
        launch { logoAlpha.animateTo(1f, tween(380)) }
        launch { logoScale.animateTo(1f, tween(580, easing = FastOutSlowInEasing)) }
        delay(420L)
        launch {
            flashAlpha.snapTo(0.60f)
            flashAlpha.animateTo(0f, tween(420))
        }
        launch {
            ringAlpha.snapTo(0.95f)
            ringScale.animateTo(2.4f, tween(1100, easing = FastOutSlowInEasing))
        }
        launch { ringAlpha.animateTo(0f, tween(1150)) }
        launch { titleAlpha.animateTo(1f, tween(460)) }
        launch { pulseGlitch(burstFrames = 6, maxOffset = 10f, maxJitter = 5f) }

        // Subtle mid-hold glitch flicker for realistic tactical HUD vibe
        delay(780L)
        launch { pulseGlitch(burstFrames = 3, maxOffset = 6f, maxJitter = 3f) }

        // Pause until bass drop for creator credit
        delay(720L)

        // Phase 2: Matching slam-reveal of small "provide by HARRY DRACO" + brief glitch tick
        launch {
            flashAlpha.snapTo(0.36f)
            flashAlpha.animateTo(0f, tween(380))
        }
        launch {
            ringScale.snapTo(0.4f)
            ringAlpha.snapTo(0.80f)
            ringScale.animateTo(2.2f, tween(980, easing = FastOutSlowInEasing))
        }
        launch { ringAlpha.animateTo(0f, tween(1020)) }
        launch { creditAlpha.animateTo(1f, tween(380)) }
        launch { creditScale.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        launch { barWidth.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }
        launch { pulseGlitch(burstFrames = 4, maxOffset = 7f, maxJitter = 3f) }

        delay(2350L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF280B0E), TacticalObsidian, Color(0xFF040507))
                )
            )
            .clickable { onFinished() }
            .testTag("splash_intro_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Animated drifting crimson embers + rotating radar reticle ring + subtle glitch scan slices
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.44f
            val baseR = minOf(w, h) * 0.34f

            // Subtle rotating tactical arc
            rotate(degrees = radarSpin, pivot = Offset(cx, cy)) {
                drawArc(
                    color = TacticalCrimson.copy(alpha = 0.25f),
                    startAngle = 0f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = Offset(cx - baseR, cy - baseR),
                    size = Size(baseR * 2f, baseR * 2f),
                    style = Stroke(width = 3f)
                )
                drawArc(
                    color = TacticalAmber.copy(alpha = 0.20f),
                    startAngle = 180f,
                    sweepAngle = 55f,
                    useCenter = false,
                    topLeft = Offset(cx - baseR * 1.18f, cy - baseR * 1.18f),
                    size = Size(baseR * 2.36f, baseR * 2.36f),
                    style = Stroke(width = 2f)
                )
            }

            // Expanding shockwave ring on logo slam and credit reveal
            if (ringAlpha.value > 0.01f) {
                drawCircle(
                    color = TacticalCrimsonGlow.copy(alpha = ringAlpha.value),
                    radius = baseR * ringScale.value,
                    center = Offset(cx, cy),
                    style = Stroke(width = 6f)
                )
            }

            // Drifting glowing embers
            embers.forEach { (fx, fy, r) ->
                val y = ((fy - emberDrift) + 1f) % 1f
                drawCircle(
                    color = if (r > 5f) TacticalCrimsonGlow.copy(alpha = 0.55f) else TacticalAmber.copy(alpha = 0.42f),
                    radius = r,
                    center = Offset(fx * w, y * h)
                )
            }

            // Brief subtle horizontal glitch slice bands during lock-in bursts
            if (glitchSeed > 0) {
                val rng = Random(glitchSeed * 97)
                repeat(4) {
                    val sliceY = rng.nextFloat() * h
                    val sliceH = 2f + rng.nextFloat() * 7f
                    val color = if (rng.nextBoolean()) Color(0xFF00E5FF) else TacticalCrimsonGlow
                    drawRect(
                        color = color.copy(alpha = 0.14f + rng.nextFloat() * 0.14f),
                        topLeft = Offset(0f, sliceY),
                        size = Size(w, sliceH)
                    )
                }
            }
        }

        // Center Hero Stack: Logo -> Bank Gothic ROGUE STRIKE -> Small "provide by HARRY DRACO"
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .offset { IntOffset(glitchJitterX.roundToInt(), 0) }
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_ironsight_logo),
                contentDescription = "Rogue Strike Logo",
                modifier = Modifier
                    .size(104.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )
            Spacer(modifier = Modifier.height(10.dp))
            RogueStrikeWordmark(
                titleFontSize = 38.sp,
                strikeFontSize = 17.sp,
                wingWidth = 60.dp,
                glitchOffsetPx = glitchOffsetPx,
                modifier = Modifier.alpha(titleAlpha.value)
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Animated crimson-gold divider line synced to creator credit
            Box(
                modifier = Modifier
                    .width((210f * barWidth.value).dp)
                    .height(1.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, TacticalCrimsonGlow, TacticalAmber, TacticalCrimsonGlow, Color.Transparent)
                        )
                    )
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Small sleek slam + glow reveal for "provide by HARRY DRACO"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .scale(creditScale.value)
                    .alpha(creditAlpha.value)
            ) {
                Text(
                    text = "provide by HARRY DRACO",
                    style = TextStyle(
                        fontFamily = BankGothicStyleFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        letterSpacing = 2.6.sp
                    ),
                    color = TacticalAmber,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("intro_creator_credit")
                )
            }
        }

        // Screen impact flash overlay
        if (flashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TacticalCrimsonGlow.copy(alpha = flashAlpha.value))
            )
        }
    }
}
