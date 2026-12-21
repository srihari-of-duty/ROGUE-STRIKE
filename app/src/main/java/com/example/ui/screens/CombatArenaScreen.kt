package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.NetworkPing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.MotionTelemetry
import com.example.engine.PoseTargetAnalyzer
import com.example.engine.rememberMotionTelemetry
import com.example.model.GameMode
import com.example.model.HealPad
import com.example.model.MatchRoom
import com.example.model.RankTier
import com.example.model.TrackedTarget
import com.example.model.UserProfile
import com.example.model.WeaponId
import com.example.ui.components.AnatomicalTargetOverlay
import com.example.ui.components.AudioToggleButtons
import com.example.ui.components.FirstPersonWeaponOverlay
import com.example.ui.components.FoggyBloodOverlay
import com.example.ui.components.HealingBeacons3DOverlay
import com.example.ui.components.HealingHandsAnimation
import com.example.ui.components.HealthBarPanel
import com.example.ui.components.IncomingHitAlert
import com.example.ui.components.RankEmblem
import com.example.ui.components.TacticalCrosshairOverlay
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TacticalCarbon
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalMuted
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSlateBorder
import com.example.ui.theme.TacticalSteel
import com.example.ui.theme.TacticalTeal
import com.example.ui.theme.TacticalWhite
import com.example.viewmodel.CombatUiState
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/**
 * Full-bleed live CameraX AR/VR combat arena (1v1 DUEL & 4v4 SQUAD).
 * Strictly NO run/sprint/jump controls — real players move physically in real life.
 */
@Composable
fun CombatArenaScreen(
    currentUserId: String,
    profile: UserProfile?,
    match: MatchRoom?,
    combatState: CombatUiState,
    musicMuted: Boolean,
    onToggleMusic: () -> Unit,
    onToggleSfx: () -> Unit,
    onPoseTargetUpdated: (TrackedTarget?) -> Unit,
    onFire: () -> Unit,
    onReload: () -> Unit,
    onClaimHealPad: (HealPad) -> Unit,
    onToggleAds: () -> Unit,
    onToggleVrMode: () -> Unit,
    onSelectWeapon: (WeaponId) -> Unit,
    onLeaveMatch: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val view = LocalView.current

    // Keep display awake during real-life AR/VR duels
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    BackHandler { onLeaveMatch() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var isHoldingFire by remember { mutableStateOf(false) }
    var showHitMarker by remember { mutableStateOf(false) }
    var recoilBloom by remember { mutableFloatStateOf(0f) }

    // Keep as State<T> (NOT `by`!) so sensor ticks NEVER recompose the full camera/HUD tree
    val telemetryState = rememberMotionTelemetry()
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val poseAnalyzer = remember { PoseTargetAnalyzer(onPoseTargetUpdated) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProviderRef?.unbindAll()
            } catch (_: Exception) {
            }
            poseAnalyzer.close()
            analysisExecutor.shutdown()
        }
    }

    // Apply real CameraX optical zoom when ADS toggles
    LaunchedEffect(combatState.isAds, combatState.selectedWeapon, cameraRef) {
        val targetZoom = if (combatState.isAds) combatState.selectedWeapon.adsZoom else 1.0f
        try {
            val maxZoom = cameraRef?.cameraInfo?.zoomState?.value?.maxZoomRatio ?: 4f
            cameraRef?.cameraControl?.setZoomRatio(targetZoom.coerceIn(1f, maxZoom))
        } catch (_: Exception) {
        }
    }

    // Full-auto hold-to-fire loop
    LaunchedEffect(isHoldingFire, combatState.selectedWeapon, combatState.isReloading) {
        if (isHoldingFire && combatState.selectedWeapon.isAutomatic) {
            while (isHoldingFire) {
                onFire()
                delay(combatState.selectedWeapon.fireIntervalMs)
            }
        }
    }

    // Hit marker flash decay
    LaunchedEffect(combatState.hitMarker?.id) {
        if (combatState.hitMarker != null) {
            showHitMarker = true
            delay(260L)
            showHitMarker = false
        }
    }

    // Recoil bloom pulse
    LaunchedEffect(combatState.recoilKickCounter) {
        if (combatState.recoilKickCounter > 0L) {
            recoilBloom = 1f
            delay(110L)
            recoilBloom = 0f
        }
    }

    val myHp = match?.myHp(currentUserId) ?: 100
    val oppHp = match?.opponentHp(currentUserId) ?: 100
    val oppName = match?.opponentName(currentUserId) ?: "OPPONENT"
    val isSquad = match?.gameMode() == GameMode.SQUAD_4V4
    val isFinished = match?.status == "FINISHED"
    val isSyncCheck = match?.status == "SYNC_CHECK" || combatState.syncLabel.isNotBlank()
    val won = match?.isWinner(currentUserId) ?: false
    val ammo = combatState.currentAmmo
    val activeHealPads = remember(match?.healPads) {
        match?.parsedHealPads()?.filter { it.active } ?: emptyList()
    }
    val pingMs = if (combatState.measuredPingMs > 0) combatState.measuredPingMs else (match?.lastPingMs?.toInt() ?: 0)
    val myRank = RankTier.fromRp((profile?.rp ?: 200L).toInt())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TacticalObsidian)
    ) {
        if (hasCameraPermission) {
            // Live CameraX rear preview feed
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val provider = cameraProviderFuture.get()
                            cameraProviderRef = provider
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val resSelector = ResolutionSelector.Builder()
                                .setResolutionStrategy(
                                    ResolutionStrategy(
                                        Size(480, 640),
                                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                    )
                                )
                                .build()
                            val analysis = ImageAnalysis.Builder()
                                .setResolutionSelector(resSelector)
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also {
                                    it.setAnalyzer(analysisExecutor, poseAnalyzer)
                                }
                            provider.unbindAll()
                            cameraRef = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (_: Exception) {
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Graceful camera permission prompt
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = TacticalCrimson, modifier = Modifier.size(56.dp))
                Text("Camera Required for AR Combat", style = MaterialTheme.typography.headlineMedium, color = TacticalWhite, textAlign = TextAlign.Center)
                Text(
                    "Grant camera access to aim at opposite real players and track anatomical hit zones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TacticalMuted,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                    modifier = Modifier.testTag("grant_camera_button")
                ) {
                    Text("ENABLE CAMERA")
                }
            }
        }

        // Standard Single-View AR vs Dual-Eye VR Stereo Overlay
        if (combatState.isVrMode) {
            Row(modifier = Modifier.fillMaxSize()) {
                repeat(2) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .border(1.dp, Color.Black)
                    ) {
                        HealingBeacons3DOverlay(
                            healPads = activeHealPads,
                            telemetryProvider = { telemetryState.value },
                            currentHp = myHp,
                            onClaimPad = onClaimHealPad
                        )
                        AnatomicalTargetOverlay(combatState.trackedTarget, combatState.lockedZone)
                        HealingHandsAnimation(healAnimId = combatState.healAnimId)
                        TacticalCrosshairOverlay(
                            weapon = combatState.selectedWeapon,
                            lockedZone = combatState.lockedZone,
                            isAds = combatState.isAds,
                            hitMarker = combatState.hitMarker,
                            showHitMarker = showHitMarker,
                            recoilBloom = recoilBloom
                        )
                        FoggyBloodOverlay(
                            bloodMarks = combatState.bloodMarks,
                            currentHp = myHp,
                            damageFlashAlpha = combatState.damageFlashAlpha
                        )
                    }
                }
            }
        } else {
            HealingBeacons3DOverlay(
                healPads = activeHealPads,
                telemetryProvider = { telemetryState.value },
                currentHp = myHp,
                onClaimPad = onClaimHealPad
            )
            AnatomicalTargetOverlay(
                target = combatState.trackedTarget,
                lockedZone = combatState.lockedZone
            )
            FirstPersonWeaponOverlay(
                weapon = combatState.selectedWeapon,
                recoilKickCounter = combatState.recoilKickCounter,
                muzzleFlashId = combatState.muzzleFlashId,
                isReloading = combatState.isReloading,
                reloadProgress = combatState.reloadProgress,
                isAds = combatState.isAds,
                gyroSwayProvider = { telemetryState.value.sway },
                shellCasings = combatState.shellCasings,
                hideWeapon = combatState.isHealing
            )
            HealingHandsAnimation(healAnimId = combatState.healAnimId)
            TacticalCrosshairOverlay(
                weapon = combatState.selectedWeapon,
                lockedZone = combatState.lockedZone,
                isAds = combatState.isAds,
                hitMarker = combatState.hitMarker,
                showHitMarker = showHitMarker,
                recoilBloom = recoilBloom
            )
            FoggyBloodOverlay(
                bloodMarks = combatState.bloodMarks,
                currentHp = myHp,
                damageFlashAlpha = combatState.damageFlashAlpha
            )
        }

        // Top HUD: Health Bars (or 4v4 Team Scoreboard), Ping, Accelerometer Dodge, VR Toggle, Exit
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HealthBarPanel(
                    label = if (isSquad) "YOU (${match.myTeamName(currentUserId)})" else "YOU",
                    hp = myHp,
                    accent = TacticalGreen,
                    alignEnd = false,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    color = TacticalCarbon.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.border(1.dp, TacticalSlateBorder, RoundedCornerShape(8.dp))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (isSquad) {
                            Text(
                                "${match.alphaScore} : ${match.bravoScore}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TacticalWhite
                            )
                            Text("ALPHA / BRAVO", style = MaterialTheme.typography.labelSmall, color = TacticalTeal)
                        } else {
                            Text(match?.id ?: "------", style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
                            Text(
                                if (combatState.isVrMode) "VR STEREO" else "1v1 AR LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalTeal
                            )
                        }
                    }
                }

                HealthBarPanel(
                    label = oppName,
                    hp = oppHp,
                    accent = TacticalCrimson,
                    alignEnd = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Telemetry bar: target detection, real-time server ping ms, accelerometer G-force / dodge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = TacticalCarbon.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (combatState.trackedTarget != null) "LOCKED" else "SCAN",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (combatState.trackedTarget != null) TacticalGreen else TacticalAmber,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = TacticalCarbon.copy(alpha = 0.78f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.NetworkPing,
                                contentDescription = "Server Ping",
                                tint = if (pingMs in 1..120) TacticalGreen else TacticalAmber,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (pingMs > 0) "${pingMs}ms" else "SYNC",
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalWhite
                            )
                        }
                    }
                    AccelerometerDodgeBadge(telemetryProvider = { telemetryState.value })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AudioToggleButtons(
                        musicMuted = musicMuted,
                        sfxMuted = combatState.isSfxMuted,
                        onToggleMusic = onToggleMusic,
                        onToggleSfx = onToggleSfx,
                        compactBackground = true
                    )
                    IconButton(
                        onClick = onToggleVrMode,
                        modifier = Modifier
                            .background(TacticalCarbon.copy(alpha = 0.75f), CircleShape)
                            .testTag("combat_vr_toggle")
                    ) {
                        Icon(
                            if (combatState.isVrMode) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                            contentDescription = "Toggle VR Stereo Mode",
                            tint = if (combatState.isVrMode) TacticalTeal else TacticalWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onLeaveMatch,
                        modifier = Modifier
                            .background(TacticalCarbon.copy(alpha = 0.75f), CircleShape)
                            .testTag("combat_leave_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Leave Match",
                            tint = TacticalWhite,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Incoming Hit Banner (when opposite real player shoots me)
        IncomingHitAlert(
            banner = combatState.incomingBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 86.dp)
        )

        // Bottom Tactical Controls (Corner STIM HEAL, Ammo/Mag, Weapon Switch, ADS, Reload, FIRE — NO joystick/run/jump)
        if (!isFinished && !isSyncCheck) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Bottom-left: Quick Stim Heal + Compact Ammo + Weapon Switcher
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Surface(
                            color = TacticalCarbon.copy(alpha = 0.84f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(
                                1.dp,
                                if (ammo.inMag == 0) TacticalCrimson else TacticalSlateBorder,
                                RoundedCornerShape(10.dp)
                            )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                Text(
                                    text = combatState.selectedWeapon.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalMuted
                                )
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${ammo.inMag}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = if (ammo.inMag <= 3) TacticalCrimson else TacticalWhite
                                    )
                                    Text(
                                        text = " / ${ammo.reserve}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TacticalMuted,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                if (combatState.isReloading) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { combatState.reloadProgress },
                                        color = TacticalAmber,
                                        trackColor = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .width(96.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }
                        }

                        val nearestPad = activeHealPads.firstOrNull()
                        if (nearestPad != null) {
                            val canHeal = myHp < 100 && !combatState.isHealing
                            Surface(
                                color = if (canHeal) TacticalGreen.copy(alpha = 0.25f) else TacticalCarbon.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (canHeal) TacticalGreen else TacticalSlateBorder,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(enabled = canHeal) { onClaimHealPad(nearestPad) }
                                    .testTag("quick_heal_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Healing,
                                        contentDescription = "Use Healing Point",
                                        tint = if (canHeal) TacticalGreen else TacticalMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (combatState.isHealing) "HEALING" else "STIM +${nearestPad.healAmount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (canHeal) TacticalGreen else TacticalMuted
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WeaponId.entries.forEach { weapon ->
                            val selected = weapon == combatState.selectedWeapon
                            Surface(
                                color = if (selected) TacticalCrimson.copy(alpha = 0.9f) else TacticalCarbon.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) TacticalWhite.copy(alpha = 0.7f) else TacticalSlateBorder,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSelectWeapon(weapon) }
                                    .testTag("hud_weapon_${weapon.code.lowercase()}")
                            ) {
                                Text(
                                    text = weapon.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TacticalWhite,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom-right: ADS Zoom + Reload + Ergonomic FIRE Trigger
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = if (combatState.isAds) TacticalTeal else TacticalCarbon.copy(alpha = 0.84f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .border(1.dp, TacticalSlateBorder, CircleShape)
                                .clickable { onToggleAds() }
                                .testTag("ads_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.CenterFocusStrong,
                                    contentDescription = "ADS Scope Zoom",
                                    tint = if (combatState.isAds) TacticalObsidian else TacticalWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Surface(
                            color = if (ammo.inMag == 0) TacticalAmber else TacticalCarbon.copy(alpha = 0.84f),
                            shape = CircleShape,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .border(1.dp, TacticalSlateBorder, CircleShape)
                                .clickable { onReload() }
                                .testTag("reload_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Reload Magazine",
                                    tint = if (ammo.inMag == 0) TacticalObsidian else TacticalWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(
                                if (isHoldingFire) Color(0xFFFF4D4B)
                                else TacticalCrimson.copy(alpha = 0.92f)
                            )
                            .border(3.dp, TacticalWhite.copy(alpha = 0.85f), CircleShape)
                            .pointerInput(combatState.selectedWeapon) {
                                detectTapGestures(
                                    onPress = {
                                        isHoldingFire = true
                                        onFire()
                                        try {
                                            awaitRelease()
                                        } finally {
                                            isHoldingFire = false
                                        }
                                    }
                                )
                            }
                            .testTag("fire_trigger_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Default.GpsFixed,
                                contentDescription = "Fire Weapon",
                                tint = TacticalWhite,
                                modifier = Modifier.size(30.dp)
                            )
                            Text("FIRE", style = MaterialTheme.typography.labelSmall, color = TacticalWhite)
                        }
                    }
                }
            }
        }

        // 10-Second Pre-Match Server Sync Check & "3, 2, 1, LETS ROCK DUDE!" Overlay
        if (isSyncCheck) {
            val sec = combatState.syncSecondsLeft
            val isCountdown = sec <= 3
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (isCountdown) 0.56f else 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                if (isCountdown) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Text(
                            text = if (sec == 0) "LETS ROCK DUDE!" else "$sec",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = if (sec == 0) 44.sp else 112.sp,
                                letterSpacing = if (sec == 0) 3.sp else 0.sp
                            ),
                            color = if (sec == 0) TacticalAmber else TacticalCrimson,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("countdown_banner_text")
                        )
                        if (sec > 0) {
                            Text(
                                text = "WEAPONS LOCKED — READY UP",
                                style = MaterialTheme.typography.labelLarge,
                                color = TacticalWhite
                            )
                        }
                    }
                } else {
                    Surface(
                        color = TacticalCarbon.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth(0.76f)
                            .border(1.5.dp, TacticalTeal.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                color = TacticalTeal,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "SERVER SYNC CHECK  •  ${sec}s",
                                style = MaterialTheme.typography.titleLarge,
                                color = TacticalWhite
                            )
                            Text(
                                text = combatState.syncLabel.ifBlank { "Verifying real-time connection..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TacticalTeal,
                                textAlign = TextAlign.Center
                            )
                            LinearProgressIndicator(
                                progress = { ((10 - sec) / 10f).coerceIn(0f, 1f) },
                                color = TacticalCrimson,
                                trackColor = TacticalSteel,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                SyncStatPill("PING", if (pingMs > 0) "${pingMs}ms" else "...")
                                SyncStatPill("MODE", match?.gameMode()?.code ?: "1V1")
                                SyncStatPill("SQUAD", "${match?.memberUids?.size ?: 1}/${match?.maxPlayers ?: 2}")
                                SyncSensorPill(telemetryProvider = { telemetryState.value })
                            }
                        }
                    }
                }
            }
        }

        // Match Result Overlay — Winners celebrated as CHAMPIONS
        if (isFinished) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = TacticalCarbon,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .fillMaxWidth(0.76f)
                        .border(
                            2.dp,
                            if (won) TacticalAmber else TacticalCrimson,
                            RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (won) {
                                Icon(
                                    Icons.Default.EmojiEvents,
                                    contentDescription = "Champions Trophy",
                                    tint = TacticalAmber,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            RankEmblem(tier = myRank.tier, size = 50.dp)
                        }
                        Text(
                            text = if (won) "CHAMPIONS" else "ELIMINATED",
                            style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 3.sp),
                            color = if (won) TacticalAmber else TacticalCrimson,
                            modifier = Modifier.testTag("match_result_title")
                        )
                        Text(
                            text = when {
                                won && isSquad -> "Team ${match.myTeamName(currentUserId)} conquered room ${match.id}"
                                won -> "Champion of room ${match.id}"
                                else -> "Outgunned by $oppName"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TacticalMuted,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val rpText = if (combatState.lastRpDelta >= 0) "+${combatState.lastRpDelta}" else "${combatState.lastRpDelta}"
                            ResultMetric("RP", rpText, if (combatState.lastRpDelta >= 0) TacticalGreen else TacticalCrimson)
                            ResultMetric("XP", "+${combatState.lastXpDelta}", TacticalTeal)
                            ResultMetric("KILLS", "${match.myKills(currentUserId)}", TacticalWhite)
                            ResultMetric("HEADSHOTS", "${combatState.sessionHeadshots}", TacticalAmber)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = onLeaveMatch,
                            colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("return_lobby_button")
                        ) {
                            Text("RETURN TO LOBBY", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccelerometerDodgeBadge(telemetryProvider: () -> MotionTelemetry) {
    val telemetry = telemetryProvider()
    Surface(
        color = if (telemetry.isMovingDodge) TacticalTeal.copy(alpha = 0.35f) else TacticalCarbon.copy(alpha = 0.78f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Speed,
                contentDescription = "Accelerometer",
                tint = if (telemetry.isMovingDodge) TacticalTeal else TacticalMuted,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = if (telemetry.isMovingDodge) "DODGE ${"%.1f".format(telemetry.accelG)}G" else "${"%.1f".format(telemetry.accelG)}G",
                style = MaterialTheme.typography.labelSmall,
                color = if (telemetry.isMovingDodge) TacticalTeal else TacticalMuted
            )
        }
    }
}

@Composable
private fun SyncSensorPill(telemetryProvider: () -> MotionTelemetry) {
    val telemetry = telemetryProvider()
    SyncStatPill("SENSOR", "${"%.1f".format(telemetry.accelG)}G")
}

@Composable
private fun SyncStatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelLarge, color = TacticalWhite)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
    }
}

@Composable
private fun ResultMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TacticalMuted)
    }
}
