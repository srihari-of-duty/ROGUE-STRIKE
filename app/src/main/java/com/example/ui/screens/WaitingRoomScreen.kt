package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.model.MatchRoom
import com.example.model.WeaponId
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite

/**
 * Widescreen 3-column Staging Lobby:
 * Left Team Alpha roster | Center giant Room Code + Share + Loadout + Start Match | Right Team Bravo roster
 */
@Composable
fun WaitingRoomScreen(
    roomCode: String,
    match: MatchRoom?,
    currentUserId: String,
    selectedWeapon: WeaponId,
    musicMuted: Boolean,
    sfxMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onSelectWeapon: (WeaponId) -> Unit,
    onStartMatch: () -> Unit,
    onCancelRoom: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    var showArmory by remember { mutableStateOf(false) }

    val mode = match?.gameMode() ?: GameMode.DUEL_1V1
    val isHost = match?.isHost(currentUserId) ?: true
    val alphaUids = match?.alphaUids?.ifEmpty { listOfNotNull(match.hostUid.takeIf { it.isNotBlank() }) }
        ?: listOf(currentUserId)
    val bravoUids = match?.bravoUids?.ifEmpty { listOfNotNull(match.guestUid.takeIf { it.isNotBlank() }) }
        ?: emptyList()
    val playerCount = (match?.memberUids?.size ?: 1).coerceAtLeast(alphaUids.size + bravoUids.size)
    val canStart = playerCount >= 2

    BackHandler { onCancelRoom() }

    EsportsGameBackdrop(accentColor = if (canStart) TacticalGreen else TacticalCrimson) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!canStart) {
                        CircularProgressIndicator(color = TacticalCrimson, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text("${mode.label} STAGING LOBBY", style = MaterialTheme.typography.titleMedium, color = TacticalWhite)
                        Text(
                            text = if (canStart) "$playerCount/${mode.maxPlayers} players ready — launch 10s sync check" else "Share code for real players (${playerCount}/${mode.maxPlayers})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canStart) TacticalGreen else TacticalMuted
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AudioToggleButtons(musicMuted = musicMuted, sfxMuted = sfxMuted, onToggleMusic = onToggleMusic, onToggleSfx = onToggleSfx)
                    OutlinedButton(
                        onClick = onCancelRoom,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cancel_room_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null, tint = TacticalMuted, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("LEAVE", style = MaterialTheme.typography.labelMedium, color = TacticalMuted)
                    }
                }
            }

            // Main 3-Column Staging Stage
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SquadRosterCard(
                    teamTitle = "TEAM ALPHA",
                    accent = TacticalTeal,
                    uids = alphaUids,
                    slots = mode.teamSize,
                    names = match?.playerNames ?: emptyMap(),
                    hostUid = match?.hostUid ?: currentUserId,
                    currentUserId = currentUserId,
                    modifier = Modifier.weight(0.26f).fillMaxHeight()
                )

                // Center Room Code + Actions + Weapon Swap
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = TacticalCarbon.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.5.dp, TacticalCrimson.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("ROOM CODE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp), color = TacticalMuted)
                            Text(
                                text = roomCode,
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp, letterSpacing = 8.sp),
                                color = TacticalWhite,
                                modifier = Modifier.testTag("waiting_room_code_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("Room Code", roomCode))
                                        copied = true
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("copy_room_code_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = TacticalTeal)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (copied) "COPIED" else "COPY", color = TacticalTeal)
                                }
                                Button(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "Join my real-life ${mode.label} AR/VR match on Rogue Strike! Room Code: $roomCode"
                                            )
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Room Code"))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = TacticalSteel),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(1.dp, TacticalSlateBorder, RoundedCornerShape(24.dp))
                                        .testTag("share_room_code_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = TacticalWhite)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("SHARE", color = TacticalWhite)
                                }
                            }
                        }
                    }

                    // Quick Loadout Swap Strip
                    Surface(
                        color = TacticalCarbon.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, TacticalSlateBorder, RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = selectedWeapon.drawableRes),
                                    contentDescription = selectedWeapon.displayName,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.width(86.dp).height(40.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(selectedWeapon.displayName, style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
                                    Text("MAG ${selectedWeapon.magSize}/${selectedWeapon.startReserve}", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                                }
                            }
                            OutlinedButton(onClick = { showArmory = true }, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp), tint = TacticalWhite)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SWAP", style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
                            }
                        }
                    }

                    if (isHost) {
                        Button(
                            onClick = onStartMatch,
                            enabled = canStart,
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .border(1.dp, if (canStart) TacticalCrimsonGlow else TacticalSlateBorder, RoundedCornerShape(10.dp))
                                .testTag("start_match_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (canStart) "START MATCH (10s SYNC CHECK)" else "WAITING FOR PLAYERS...",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    } else {
                        Surface(
                            color = TacticalSteel,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, TacticalTeal.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = "Waiting for Host to launch 10s sync check...",
                                style = MaterialTheme.typography.labelLarge,
                                color = TacticalTeal,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                SquadRosterCard(
                    teamTitle = "TEAM BRAVO",
                    accent = TacticalCrimson,
                    uids = bravoUids,
                    slots = mode.teamSize,
                    names = match?.playerNames ?: emptyMap(),
                    hostUid = match?.hostUid ?: "",
                    currentUserId = currentUserId,
                    modifier = Modifier.weight(0.26f).fillMaxHeight()
                )
            }
        }
    }

    if (showArmory) {
        ArmorySheet(
            selectedWeapon = selectedWeapon,
            onSelectWeapon = onSelectWeapon,
            onDismiss = { showArmory = false }
        )
    }
}

@Composable
private fun SquadRosterCard(
    teamTitle: String,
    accent: Color,
    uids: List<String>,
    slots: Int,
    names: Map<String, String>,
    hostUid: String,
    currentUserId: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TacticalCarbon.copy(alpha = 0.90f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(teamTitle, style = MaterialTheme.typography.labelLarge, color = accent)
            for (i in 0 until slots) {
                val uid = uids.getOrNull(i)
                val filled = uid != null
                val displayName = when {
                    uid == null -> "OPEN SLOT"
                    uid == currentUserId -> "YOU"
                    else -> names[uid] ?: "Operator"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (filled) accent.copy(alpha = 0.16f) else TacticalSteel.copy(alpha = 0.55f),
                            RoundedCornerShape(7.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        tint = if (filled) accent else TacticalMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uid != null && uid == hostUid) "$displayName ★" else displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (filled) TacticalWhite else TacticalMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
