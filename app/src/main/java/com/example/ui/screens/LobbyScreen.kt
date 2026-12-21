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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.model.GunPart
import com.example.model.LevelInfo
import com.example.model.MatchRoom
import com.example.model.RankTier
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WeaponId
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.EsportsGameBackdrop
import com.example.ui.components.RankEmblem
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalCrimsonGlow
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import com.example.viewmodel.AppDestination
import com.example.viewmodel.CombatUiState
import kotlin.math.roundToInt

/**
 * Widescreen 3-column Esports Main Lobby command deck matching Reference Images 1 & 7:
 * - Left: Vertical glowing nav stack (PLAY / GUNSMITH / PROFILE / RANKING), 1v1 / 4v4 mode pills, VR toggle
 * - Center: Floating Hero Weapon Showcase Stage with spotlight, stats, SWAP & UPGRADE actions
 * - Right: Create Room crimson CTA, Room Code Join bar, and live Open Rooms list
 */
@Composable
fun LobbyScreen(
    profileState: UiState<UserProfile?>,
    openRoomsState: UiState<List<MatchRoom>>,
    combatState: CombatUiState,
    musicMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onCreateRoom: () -> Unit,
    onJoinRoom: (String) -> Unit,
    onSelectWeapon: (WeaponId) -> Unit,
    onToggleVrMode: () -> Unit,
    onUpdateCallsign: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismissStatus: () -> Unit
) {
    var roomCodeInput by remember { mutableStateOf("") }
    var showArmory by remember { mutableStateOf(false) }
    var showCallsignDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val callsign = profile?.callsign ?: "Operator"
    val level = LevelInfo.fromXp(profile?.xp ?: 0L)
    val rank = RankTier.fromRp((profile?.rp ?: 200L).toInt())
    val coins = profile?.coins ?: 350L
    val weapon = combatState.selectedWeapon
    val magBonus = (profile?.upgradeTier(weapon, GunPart.MAG) ?: 0) * 2
    val mode = combatState.selectedMode

    val infinite = rememberInfiniteTransition(label = "lobby_hero")
    val weaponBob by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lobby_weapon_bob"
    )

    EsportsGameBackdrop(accentColor = TacticalCrimson) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Compact Top Operator Bar
            Surface(
                color = TacticalCarbon.copy(alpha = 0.90f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TacticalSlateBorder, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        RankEmblem(
                            tier = rank.tier,
                            size = 38.dp,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onNavigate(AppDestination.RANKING) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.width(190.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clickable { showCallsignDialog = true }
                                    .testTag("edit_callsign_button")
                            ) {
                                Text(
                                    text = callsign,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TacticalWhite,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit Callsign",
                                    tint = TacticalMuted,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Lv.${level.level} • ${rank.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rank.tier.primaryColor,
                                    maxLines = 1
                                )
                            }
                            LinearProgressIndicator(
                                progress = { level.progress },
                                color = TacticalCrimson,
                                trackColor = TacticalSteel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                            )
                        }

                        if (combatState.statusMessage != null) {
                            Spacer(modifier = Modifier.width(12.dp))
                            Surface(
                                color = TacticalCrimson.copy(alpha = 0.20f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .border(1.dp, TacticalCrimson.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                    .clickable { onDismissStatus() }
                            ) {
                                Text(
                                    text = combatState.statusMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalWhite,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            color = TacticalSteel,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.border(1.dp, TacticalAmber.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.MonetizationOn, contentDescription = "Coins", tint = TacticalAmber, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("$coins", style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                            }
                        }
                        AudioToggleButtons(
                            musicMuted = musicMuted,
                            sfxMuted = combatState.isSfxMuted,
                            onToggleMusic = onToggleMusic,
                            onToggleSfx = onToggleSfx
                        )
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign Out",
                                tint = TacticalMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Main 3-Column Widescreen Command Deck
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // LEFT COLUMN (23%): Navigation Stack + Mode Picker + VR Stereo Toggle
                Column(
                    modifier = Modifier
                        .weight(0.23f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SideNavButton(
                            label = "PLAY",
                            icon = Icons.Default.PlayArrow,
                            active = true,
                            onClick = {},
                            modifier = Modifier.testTag("nav_play_button")
                        )
                        SideNavButton(
                            label = "GUNSMITH",
                            icon = Icons.Default.Build,
                            active = false,
                            onClick = { onNavigate(AppDestination.GUNSMITH) },
                            modifier = Modifier.testTag("nav_gunsmith_button")
                        )
                        SideNavButton(
                            label = "PROFILE",
                            icon = Icons.Default.Person,
                            active = false,
                            onClick = { onNavigate(AppDestination.PROFILE) },
                            modifier = Modifier.testTag("nav_profile_button")
                        )
                        SideNavButton(
                            label = "RANKING",
                            icon = Icons.Default.EmojiEvents,
                            active = false,
                            onClick = { onNavigate(AppDestination.RANKING) },
                            modifier = Modifier.testTag("nav_ranking_button")
                        )
                    }

                    // Compact Mode Selector & VR Toggle
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            GameMode.entries.forEach { gm ->
                                val selected = gm == mode
                                Surface(
                                    color = if (selected) TacticalCrimson.copy(alpha = 0.25f) else TacticalCarbon.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) TacticalCrimson else TacticalSlateBorder,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable { onSelectMode(gm) }
                                        .testTag("mode_${gm.code.lowercase()}")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = gm.code,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) TacticalWhite else TacticalMuted
                                        )
                                        Text(
                                            text = "${gm.maxPlayers}P",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) TacticalCrimsonGlow else TacticalMuted
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            color = TacticalCarbon.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (combatState.isVrMode) TacticalTeal.copy(alpha = 0.7f) else TacticalSlateBorder, RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (combatState.isVrMode) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = if (combatState.isVrMode) TacticalTeal else TacticalMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("VR EYE", style = MaterialTheme.typography.labelSmall, color = TacticalWhite)
                                }
                                Switch(
                                    checked = combatState.isVrMode,
                                    onCheckedChange = { onToggleVrMode() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = TacticalObsidian,
                                        checkedTrackColor = TacticalTeal
                                    ),
                                    modifier = Modifier.testTag("vr_mode_switch")
                                )
                            }
                        }
                    }
                }

                // CENTER COLUMN (46%): Hero Weapon Showcase Stage
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalSlateBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    TacticalCarbon.copy(alpha = 0.35f),
                                    Color(0xFF1A0B0E).copy(alpha = 0.55f),
                                    TacticalCarbon.copy(alpha = 0.78f)
                                )
                            ),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { showArmory = true }
                        .testTag("open_armory_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "${mode.label}  •  EQUIPPED",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                                    color = TacticalCrimsonGlow
                                )
                                Text(
                                    text = weapon.displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = TacticalWhite
                                )
                                Text(
                                    text = "${weapon.category}  •  ${weapon.caliber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalMuted
                                )
                            }
                            Surface(
                                color = TacticalSteel.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(1.dp, TacticalAmber.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            ) {
                                Text(
                                    text = "MAG ${weapon.magSize + magBonus}/${weapon.startReserve}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalAmber,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Floating weapon display with crimson radial spotlight
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.85f)
                                    .height(100.dp)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(TacticalCrimson.copy(alpha = 0.28f), Color.Transparent)
                                        )
                                    )
                            )
                            Image(
                                painter = painterResource(id = weapon.drawableRes),
                                contentDescription = weapon.displayName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth(0.95f)
                                    .fillMaxHeight(0.88f)
                                    .offset { IntOffset(0, weaponBob.roundToInt()) }
                            )
                        }

                        // Bottom action chips: Weapon Quick Pills + SWAP + UPGRADE
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                WeaponStatPill("ROF", "${weapon.fireRateRating}")
                                WeaponStatPill("CTRL", "${weapon.controlRating}")
                                WeaponStatPill("ADS", "${"%.1f".format(weapon.adsZoom)}x")
                            }

                            OutlinedButton(
                                onClick = { showArmory = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = TacticalTeal, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SWAP", style = MaterialTheme.typography.labelMedium, color = TacticalTeal)
                            }
                            Button(
                                onClick = { onNavigate(AppDestination.GUNSMITH) },
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalSteel),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .border(1.dp, TacticalAmber.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .testTag("upgrade_weapon_chip")
                            ) {
                                Text("UPGRADE", style = MaterialTheme.typography.labelMedium, color = TacticalAmber)
                            }
                        }
                    }
                }

                // RIGHT COLUMN (31%): Matchmaking Actions & Live Open Rooms
                Surface(
                    color = TacticalCarbon.copy(alpha = 0.90f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.31f)
                        .fillMaxHeight()
                        .border(1.dp, TacticalCrimson.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Groups, contentDescription = null, tint = TacticalCrimsonGlow, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("${mode.label} ARENA", style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
                            }
                            Text("10s SYNC", style = MaterialTheme.typography.labelSmall, color = TacticalTeal)
                        }

                        Button(
                            onClick = onCreateRoom,
                            enabled = !combatState.isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .border(1.dp, TacticalCrimsonGlow.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                .testTag("create_room_button")
                        ) {
                            if (combatState.isBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TacticalWhite, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "CREATE ${mode.code} ROOM",
                                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 0.8.sp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = roomCodeInput,
                                onValueChange = { if (it.length <= 6) roomCodeInput = it.uppercase() },
                                placeholder = { Text("CODE", style = MaterialTheme.typography.labelSmall) },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = TacticalCrimson,
                                    unfocusedBorderColor = TacticalSlateBorder,
                                    focusedTextColor = TacticalWhite,
                                    unfocusedTextColor = TacticalWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("room_code_input")
                            )
                            Button(
                                onClick = { onJoinRoom(roomCodeInput) },
                                enabled = roomCodeInput.length == 6 && !combatState.isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalSteel),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .height(52.dp)
                                    .border(1.dp, TacticalSlateBorder, RoundedCornerShape(8.dp))
                                    .testTag("join_room_button")
                            ) {
                                Text("JOIN", style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
                            }
                        }

                        Text("LIVE OPEN ROOMS", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (openRoomsState) {
                                is UiState.Loading -> {
                                    CircularProgressIndicator(
                                        color = TacticalCrimson,
                                        modifier = Modifier.size(24.dp).align(Alignment.Center)
                                    )
                                }
                                is UiState.Error -> {
                                    Text(
                                        text = openRoomsState.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TacticalCrimson
                                    )
                                }
                                is UiState.Success -> {
                                    val rooms = openRoomsState.data
                                    if (rooms.isEmpty()) {
                                        Surface(
                                            color = TacticalSteel.copy(alpha = 0.55f),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "No open rooms right now. Create a ${mode.label} room & share the code!",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TacticalMuted,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(rooms, key = { it.id }) { room ->
                                                val rMode = room.gameMode()
                                                val count = room.memberUids.size.coerceAtLeast(1)
                                                Surface(
                                                    color = TacticalSteel.copy(alpha = 0.72f),
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .border(1.dp, TacticalSlateBorder, RoundedCornerShape(8.dp))
                                                        .clickable { onJoinRoom(room.id) }
                                                        .testTag("open_room_${room.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 9.dp, vertical = 7.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(room.hostName, style = MaterialTheme.typography.labelMedium, color = TacticalWhite, maxLines = 1)
                                                            Text("${rMode.code} • $count/${room.maxPlayers} • ${room.id}", style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
                                                        }
                                                        Surface(color = TacticalCrimson, shape = RoundedCornerShape(5.dp)) {
                                                            Text(
                                                                "JOIN",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = TacticalWhite,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                            )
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

    if (showArmory) {
        ArmorySheet(
            selectedWeapon = combatState.selectedWeapon,
            onSelectWeapon = { onSelectWeapon(it) },
            onDismiss = { showArmory = false }
        )
    }

    if (showCallsignDialog) {
        var draft by remember { mutableStateOf(callsign) }
        AlertDialog(
            onDismissRequest = { showCallsignDialog = false },
            containerColor = TacticalCarbon,
            title = { Text("Tactical Callsign", color = TacticalWhite) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 24) draft = it },
                    label = { Text("Callsign (2–24 chars)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TacticalCrimson,
                        unfocusedBorderColor = TacticalSlateBorder,
                        focusedTextColor = TacticalWhite,
                        unfocusedTextColor = TacticalWhite
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCallsign(draft)
                        showCallsignDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson)
                ) {
                    Text("SAVE")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCallsignDialog = false }) {
                    Text("CANCEL", color = TacticalMuted)
                }
            }
        )
    }
}

@Composable
private fun SideNavButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (active) TacticalCrimson else TacticalCarbon.copy(alpha = 0.88f),
        shape = RoundedCornerShape(9.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .border(
                width = 1.dp,
                color = if (active) TacticalCrimsonGlow else TacticalSlateBorder,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) TacticalWhite else TacticalMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                color = if (active) TacticalWhite else TacticalMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WeaponStatPill(label: String, value: String) {
    Surface(
        color = TacticalCarbon.copy(alpha = 0.85f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(1.dp, TacticalSlateBorder, RoundedCornerShape(6.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.labelMedium, color = TacticalWhite)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
        }
    }
}
