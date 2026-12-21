package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.LevelInfo
import com.example.model.RankTier
import com.example.model.UserProfile
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.components.RankEmblem
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite

/**
 * Widescreen landscape Player Profile & Career dashboard matching Reference Image 3:
 * Left Identity Card | Center 2x3 Career Statistics | Right 2x2 Medals & Accomplishments
 * Bottom horizontal Level Milestone Roadmap strip.
 */
@Composable
fun ProfileScreen(
    profile: UserProfile?,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val p = profile ?: UserProfile()
    val level = LevelInfo.fromXp(p.xp)
    val rank = RankTier.fromRp(p.rp.toInt())

    EsportsGameBackdrop(accentColor = rank.tier.primaryColor, showPerspectiveGrid = false) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TacticalWhite)
                    }
                    Text("PLAYER PROFILE & CAREER", style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = TacticalSteel,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.border(1.dp, TacticalAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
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

            // Main 3-Column Career Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Player Identity Card
                Surface(
                    color = TacticalCarbon.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.27f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalCrimson.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RankEmblem(tier = rank.tier, size = 76.dp)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(p.callsign, style = MaterialTheme.typography.titleLarge, color = TacticalWhite, maxLines = 1)
                            Text(rank.title, style = MaterialTheme.typography.labelMedium, color = rank.tier.primaryColor)
                            Text("LEVEL ${level.level}", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                        }
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            LinearProgressIndicator(
                                progress = { level.progress },
                                color = TacticalCrimson,
                                trackColor = TacticalSteel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "XP ${level.xpIntoLevel}/${level.xpForNextLevel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Center: 2x3 Career Statistics Grid
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CareerStatBox("K/D RATIO", "%.2f".format(p.kdRatio()), "Ranked Track", Icons.Default.GpsFixed, TacticalCrimson, Modifier.weight(1f).fillMaxHeight())
                        CareerStatBox("WIN RATE", "%.1f%%".format(p.winRatePct()), "${p.wins}/${p.matchesPlayed} Wins", Icons.Default.EmojiEvents, TacticalAmber, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CareerStatBox("MATCHES", "${p.matchesPlayed}", "1v1:${p.matches1v1} | 4v4:${p.matches4v4}", Icons.Default.MilitaryTech, TacticalTeal, Modifier.weight(1f).fillMaxHeight())
                        CareerStatBox("HEADSHOTS", "${p.headshots}", "${p.kills} Kills", Icons.Default.GpsFixed, TacticalCrimson, Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CareerStatBox("WIN STREAK", "${p.winStreak}", "Best ${p.bestStreak}", Icons.Default.LocalFireDepartment, TacticalAmber, Modifier.weight(1f).fillMaxHeight())
                        CareerStatBox("HEALS USED", "${p.healsUsed}", "AR Beacons", Icons.Default.Favorite, TacticalGreen, Modifier.weight(1f).fillMaxHeight())
                    }
                }

                // Right: 2x2 Medals & Accomplishments
                Surface(
                    color = TacticalCarbon.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.28f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalSlateBorder, RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("ACCOMPLISHMENTS", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MedalCard("FIRST\nBLOOD", "x${p.wins}", TacticalCrimson, Modifier.weight(1f).fillMaxHeight())
                            MedalCard("HEAD\nHUNTER", "x${p.headshots}", TacticalAmber, Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MedalCard("MEDIC\nPRO", "x${p.healsUsed}", TacticalGreen, Modifier.weight(1f).fillMaxHeight())
                            MedalCard("SQUAD\nVICTOR", "x${p.wins4v4}", TacticalTeal, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }

            // Bottom Horizontal Level Milestone Roadmap Strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val startLvl = (level.level - 1).coerceAtLeast(1)
                items((startLvl..(startLvl + 5)).toList()) { lvl ->
                    val reached = level.level >= lvl
                    val isCurrent = level.level == lvl
                    Surface(
                        color = if (isCurrent) TacticalCrimson.copy(alpha = 0.22f) else TacticalCarbon.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .width(126.dp)
                            .border(
                                1.dp,
                                if (isCurrent) TacticalCrimson else if (reached) TacticalGreen else TacticalSlateBorder,
                                RoundedCornerShape(9.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Lv.$lvl", style = MaterialTheme.typography.labelLarge, color = if (isCurrent) TacticalCrimson else TacticalWhite)
                                Text(
                                    when {
                                        lvl % 3 == 0 -> "+150 Coins"
                                        lvl % 2 == 0 -> "Optic Skin"
                                        else -> "Badge Tier"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalMuted
                                )
                            }
                            Text(
                                when {
                                    isCurrent -> "NOW"
                                    reached -> "OK"
                                    else -> "LOCK"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    isCurrent -> TacticalAmber
                                    reached -> TacticalGreen
                                    else -> TacticalMuted
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerStatBox(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TacticalCarbon.copy(alpha = 0.90f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.border(1.dp, TacticalSlateBorder, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted, maxLines = 1)
                Text(value, style = MaterialTheme.typography.titleLarge, color = TacticalWhite, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MedalCard(title: String, count: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = TacticalSteel.copy(alpha = 0.72f),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(count, style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
            Text(title, style = MaterialTheme.typography.labelSmall, color = TacticalMuted, textAlign = TextAlign.Center)
        }
    }
}
