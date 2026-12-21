package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.LeaderboardEntry
import com.example.model.RankTier
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.components.RankEmblem
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalWhite

/**
 * Widescreen landscape Competitive Ranking System & Global Leaderboard matching Reference Images 4 & 6.
 */
@Composable
fun RankingScreen(
    currentUserId: String,
    profile: UserProfile?,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onPlayRanked: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val p = profile ?: UserProfile()
    val myRank = RankTier.fromRp(p.rp.toInt())

    EsportsGameBackdrop(accentColor = myRank.tier.primaryColor, showPerspectiveGrid = false) {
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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ranking_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TacticalWhite)
                    }
                    Column {
                        Text("RANKING SYSTEM", style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
                        Text("SEASON 1 • REAL-WORLD AR ARENA", style = MaterialTheme.typography.labelSmall, color = TacticalCrimson)
                    }
                }
                AudioToggleButtons(musicMuted = musicMuted, sfxMuted = sfxMuted, onToggleMusic = onToggleMusic, onToggleSfx = onToggleSfx)
            }

            // Main 2-Column Split: Personal Rank Showcase (34%) | Tier Strip + Leaderboard (66%)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left: Personal Rank Showcase + Play Ranked CTA
                Surface(
                    color = TacticalCarbon.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.34f)
                        .fillMaxHeight()
                        .border(1.5.dp, myRank.tier.primaryColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            RankEmblem(tier = myRank.tier, size = 80.dp)
                            Text(myRank.title, style = MaterialTheme.typography.titleLarge, color = myRank.tier.primaryColor)
                            Text("RP: ${myRank.rp}", style = MaterialTheme.typography.headlineMedium, color = TacticalWhite)
                        }

                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LinearProgressIndicator(
                                progress = { myRank.progress },
                                color = myRank.tier.primaryColor,
                                trackColor = TacticalSteel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                "${(myRank.nextThresholdRp - myRank.rp).coerceAtLeast(0)} RP to next tier",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                MiniRankStat("WINS", "${p.wins}")
                                MiniRankStat("WIN RATE", "%.0f%%".format(p.winRatePct()))
                                MiniRankStat("STREAK", "${p.winStreak}W")
                            }
                        }

                        Button(
                            onClick = onPlayRanked,
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("play_ranked_button")
                        ) {
                            Text("PLAY RANKED", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                // Right: 8-Tier Strip + Live Global Leaderboard
                Column(
                    modifier = Modifier
                        .weight(0.66f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RankTier.entries) { tier ->
                            val active = tier == myRank.tier
                            Surface(
                                color = if (active) tier.primaryColor.copy(alpha = 0.18f) else TacticalCarbon.copy(alpha = 0.88f),
                                shape = RoundedCornerShape(9.dp),
                                modifier = Modifier
                                    .width(80.dp)
                                    .border(
                                        width = if (active) 1.5.dp else 1.dp,
                                        color = if (active) tier.primaryColor else TacticalSlateBorder,
                                        shape = RoundedCornerShape(9.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    RankEmblem(tier = tier, size = 34.dp)
                                    Text(tier.displayName.take(7), style = MaterialTheme.typography.labelSmall, color = tier.primaryColor, maxLines = 1)
                                    Text("${tier.minRp}+", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                                }
                            }
                        }
                    }

                    Text("GLOBAL LEADERBOARD", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (leaderboardState) {
                            is UiState.Loading -> {
                                CircularProgressIndicator(color = TacticalCrimson, modifier = Modifier.align(Alignment.Center))
                            }
                            is UiState.Error -> {
                                Text(leaderboardState.message, color = TacticalCrimson, style = MaterialTheme.typography.bodyMedium)
                            }
                            is UiState.Success -> {
                                val entries = leaderboardState.data
                                if (entries.isEmpty()) {
                                    Text(
                                        "Play your first match to claim the #1 Champion slot!",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TacticalMuted
                                    )
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(entries, key = { _, e -> e.userId }) { idx, entry ->
                                            val isMe = entry.userId == currentUserId
                                            val eRank = RankTier.fromRp(entry.rp.toInt())
                                            Surface(
                                                color = if (isMe) TacticalCrimson.copy(alpha = 0.22f) else TacticalCarbon.copy(alpha = 0.90f),
                                                shape = RoundedCornerShape(9.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(
                                                        1.dp,
                                                        if (isMe) TacticalCrimson else if (idx == 0) TacticalAmber.copy(alpha = 0.7f) else TacticalSlateBorder,
                                                        RoundedCornerShape(9.dp)
                                                    )
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "#${idx + 1}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = if (idx == 0) TacticalAmber else TacticalWhite,
                                                        modifier = Modifier.width(34.dp)
                                                    )
                                                    RankEmblem(tier = eRank.tier, size = 30.dp)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = if (isMe) "YOU • ${entry.callsign}" else entry.callsign,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = TacticalWhite,
                                                            maxLines = 1
                                                        )
                                                        Text(
                                                            text = "[${eRank.title}]  •  Lv.${entry.level}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = eRank.tier.primaryColor
                                                        )
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text("${entry.rp} RP", style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
                                                        Text("%.0f%% WR".format(entry.winRatePct()), style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniRankStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
    }
}
