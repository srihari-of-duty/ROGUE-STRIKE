package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.components.RogueStrikeWordmark
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import kotlin.math.roundToInt

/**
 * Widescreen landscape esports sign-in stage with floating spotlighted M4A1 weapon showcase,
 * drifting crimson embers, and Google Sign-In CTA.
 */
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    musicMuted: Boolean = false,
    onToggleMusic: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val infinite = rememberInfiniteTransition(label = "auth_hero")
    val weaponFloat by infinite.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            tween(2800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "weapon_float"
    )

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    EsportsGameBackdrop(accentColor = TacticalCrimson) {
        // Music toggle top-right
        IconButton(
            onClick = onToggleMusic,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 8.dp, end = 12.dp)
                .background(TacticalCarbon.copy(alpha = 0.72f), CircleShape)
                .border(1.dp, TacticalSlateBorder, CircleShape)
                .testTag("auth_music_toggle")
        ) {
            Icon(
                imageVector = if (musicMuted) Icons.Default.MusicOff else Icons.Default.MusicNote,
                contentDescription = if (musicMuted) "Unmute Music" else "Mute Music",
                tint = if (musicMuted) TacticalMuted else TacticalTeal,
                modifier = Modifier.size(20.dp)
            )
        }

        // Small creator credit anchored to bottom-left corner
        Text(
            text = "provide by HARRY DRACO",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TacticalAmber.copy(alpha = 0.82f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 18.dp, bottom = 12.dp)
                .testTag("auth_creator_credit")
        )

        // Main Widescreen Split Hero Layout
        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Left Column: Logo, Game Name, Subline & Creator Credit
            Column(
                modifier = Modifier
                    .weight(0.48f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ironsight_logo),
                    contentDescription = "Rogue Strike Emblem",
                    modifier = Modifier.size(84.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                RogueStrikeWordmark(
                    titleFontSize = 32.sp,
                    strikeFontSize = 14.sp,
                    wingWidth = 44.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "REAL-WORLD AR / VR  MULTIPLAYER",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                    color = TacticalCrimsonGlow,
                    textAlign = TextAlign.Center
                )
            }

            // Right Column: Spotlighted Weapon Stage + Google Sign-In CTA
            Column(
                modifier = Modifier
                    .weight(0.52f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .height(120.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(TacticalCrimson.copy(alpha = 0.30f), Color.Transparent)
                                )
                            )
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_gun_m4a1),
                        contentDescription = "M4A1 Tactical Rifle",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(0.94f)
                            .fillMaxHeight(0.86f)
                            .offset { IntOffset(0, weaponFloat.roundToInt()) }
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        color = TacticalCrimson.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .border(1.dp, TacticalCrimson.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalWhite,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Button(
                    onClick = {
                        isLoading = true
                        errorMessage = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TacticalCrimson,
                        contentColor = TacticalWhite
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .height(52.dp)
                        .border(1.dp, TacticalCrimsonGlow.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = TacticalWhite,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Login,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "SIGN IN WITH GOOGLE",
                            style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.5.sp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "play like a soldier live like a legend",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                    color = TacticalMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
