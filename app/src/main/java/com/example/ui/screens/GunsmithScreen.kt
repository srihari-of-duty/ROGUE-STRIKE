package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.GunPart
import com.example.model.UserProfile
import com.example.model.WeaponId
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import kotlin.math.roundToInt

/**
 * Widescreen landscape Weapon Upgrades / Gunsmith blueprint workshop matching Reference Image 5:
 * Left weapon rail | Center blueprint canvas with animated scanline & pins | Right stats + INSTALL
 * Bottom horizontal attachment selector strip.
 */
@Composable
fun GunsmithScreen(
    selectedWeapon: WeaponId,
    profile: UserProfile?,
    statusMessage: String?,
    isBusy: Boolean = false,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onSelectWeapon: (WeaponId) -> Unit,
    onUpgradePart: (WeaponId, GunPart) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val p = profile ?: UserProfile()
    var selectedPart by remember { mutableStateOf(GunPart.BARREL) }
    val curTier = p.upgradeTier(selectedWeapon, selectedPart)
    val magBonus = p.upgradeTier(selectedWeapon, GunPart.MAG) * 2
    val cost = selectedPart.costCoins * (curTier + 1)

    val infinite = rememberInfiniteTransition(label = "blueprint_scan")
    val scanFrac by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "scan_line"
    )

    EsportsGameBackdrop(accentColor = TacticalTeal, showDiagonalSlash = false, showPerspectiveGrid = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("gunsmith_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TacticalWhite)
                    }
                    Column {
                        Text("WEAPON UPGRADES", style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
                        Text(selectedWeapon.displayName, style = MaterialTheme.typography.labelSmall, color = TacticalCrimsonGlow)
                    }
                    if (statusMessage != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Surface(
                            color = TacticalTeal.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.border(1.dp, TacticalTeal.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        ) {
                            Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = TacticalWhite, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = TacticalSteel,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, TacticalAmber.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${p.coins}", style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                        }
                    }
                    AudioToggleButtons(musicMuted = musicMuted, sfxMuted = sfxMuted, onToggleMusic = onToggleMusic, onToggleSfx = onToggleSfx)
                }
            }

            // Main 3-Column Blueprint Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Weapon Selector List
                LazyColumn(
                    modifier = Modifier
                        .weight(0.19f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(WeaponId.entries) { w ->
                        val active = w == selectedWeapon
                        Surface(
                            color = if (active) TacticalCrimson.copy(alpha = 0.22f) else TacticalCarbon.copy(alpha = 0.9f),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (active) TacticalCrimson else TacticalSlateBorder, RoundedCornerShape(9.dp))
                                .clickable { onSelectWeapon(w) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(w.code, style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
                                    if (active) {
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = TacticalCrimsonGlow)
                                    }
                                }
                                Image(
                                    painter = painterResource(id = w.drawableRes),
                                    contentDescription = w.displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(32.dp)
                                )
                            }
                        }
                    }
                }

                // Center: Interactive Blueprint Canvas with responsive pins & animated scanline
                Surface(
                    color = Color(0xFF08111A),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.53f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalTeal.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    val density = LocalDensity.current
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val stageW = with(density) { maxWidth.toPx() }
                        val stageH = with(density) { maxHeight.toPx() }
                        val halfPinPx = with(density) { 24.dp.toPx() }

                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 34f
                            var x = 0f
                            while (x < size.width) {
                                drawLine(Color(0xFF1E3A5F).copy(alpha = 0.28f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                x += step
                            }
                            var y = 0f
                            while (y < size.height) {
                                drawLine(Color(0xFF1E3A5F).copy(alpha = 0.28f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += step
                            }
                            val scanY = size.height * scanFrac
                            drawLine(
                                color = TacticalTeal.copy(alpha = 0.14f),
                                start = Offset(0f, scanY),
                                end = Offset(size.width, scanY),
                                strokeWidth = 10f
                            )
                            drawLine(
                                color = TacticalTeal.copy(alpha = 0.42f),
                                start = Offset(0f, scanY),
                                end = Offset(size.width, scanY),
                                strokeWidth = 2f
                            )
                        }

                        Image(
                            painter = painterResource(id = selectedWeapon.drawableRes),
                            contentDescription = selectedWeapon.displayName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 22.dp)
                        )

                        GunPart.entries.forEach { part ->
                            val isSelected = part == selectedPart
                            val tier = p.upgradeTier(selectedWeapon, part)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .offset {
                                        IntOffset(
                                            x = (part.pinX * stageW - halfPinPx).roundToInt(),
                                            y = (part.pinY * stageH - halfPinPx).roundToInt()
                                        )
                                    }
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clickable { selectedPart = part },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (isSelected) 30.dp else 24.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) TacticalCrimson else TacticalCarbon.copy(alpha = 0.90f))
                                        .border(2.dp, if (tier > 0) TacticalGreen else TacticalWhite, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$tier", style = MaterialTheme.typography.labelSmall, color = TacticalWhite)
                                }
                            }
                        }

                        Text(
                            text = selectedPart.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalTeal,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        )
                    }
                }

                // Right: Live Stats & Install Action
                Surface(
                    color = TacticalCarbon.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.28f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalCrimson.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(selectedPart.label, style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
                                Text("T$curTier/${selectedPart.maxTier}", style = MaterialTheme.typography.labelLarge, color = TacticalAmber)
                            }
                            Text(selectedPart.perkDescription, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)

                            Spacer(modifier = Modifier.height(2.dp))
                            GunStatBar("FIRE RATE", (selectedWeapon.fireRateRating + p.upgradeTier(selectedWeapon, GunPart.TRIGGER) * 3) / 100f, TacticalCrimson)
                            GunStatBar("CONTROL", (selectedWeapon.controlRating + p.upgradeTier(selectedWeapon, GunPart.MUZZLE) * 4 + p.upgradeTier(selectedWeapon, GunPart.GRIP) * 3) / 100f, TacticalTeal)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("MAGAZINE", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                                Text("${selectedWeapon.magSize + magBonus}/${selectedWeapon.startReserve}", style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                            }
                        }

                        val canAfford = p.coins >= cost
                        val isMaxed = curTier >= selectedPart.maxTier
                        Button(
                            onClick = { onUpgradePart(selectedWeapon, selectedPart) },
                            enabled = !isBusy && !isMaxed && canAfford,
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gunsmith_install_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = TacticalWhite,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isMaxed -> "MAXED"
                                        !canAfford -> "NEED $cost COINS"
                                        else -> "INSTALL • $cost"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Horizontal Attachment Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GunPart.entries) { part ->
                    val active = part == selectedPart
                    val tier = p.upgradeTier(selectedWeapon, part)
                    Surface(
                        color = if (active) TacticalCrimson.copy(alpha = 0.24f) else TacticalCarbon.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .border(1.dp, if (active) TacticalCrimson else TacticalSlateBorder, RoundedCornerShape(8.dp))
                            .clickable { selectedPart = part }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(part.label, style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
                            Text("TIER $tier/${part.maxTier}", style = MaterialTheme.typography.labelSmall, color = if (tier > 0) TacticalGreen else TacticalMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GunStatBar(label: String, fraction: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = TacticalSteel,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
