package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MatchRepository
import com.example.data.signOut
import com.example.engine.GameTrack
import com.example.engine.MusicEngine
import com.example.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CombatArenaScreen
import com.example.ui.screens.GunsmithScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.SplashIntroScreen
import com.example.ui.screens.WaitingRoomScreen
import com.example.ui.theme.IronSightTheme
import com.example.viewmodel.AppDestination
import com.example.viewmodel.GameViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {

    // Physical hardware volume-button trigger hook for VR headset / two-hand grip firing
    var onVolumeTriggerFire: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IronSightTheme {
                AppContent(
                    registerVolumeTrigger = { cb -> onVolumeTriggerFire = cb }
                )
            }
        }
        // Defer hiding system bars until after the initial window surface attaches
        // to avoid stalling SurfaceSyncGroup during cold landscape launch.
        window.decorView.post { enterImmersiveMode() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.post { enterImmersiveMode() }
        }
    }

    private fun enterImmersiveMode() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val trigger = onVolumeTriggerFire
        if (trigger != null && (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)) {
            trigger()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
private fun AppContent(
    registerVolumeTrigger: (((() -> Unit)?) -> Unit)
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val musicEngine = remember { MusicEngine() }
    var musicMuted by remember { mutableStateOf(false) }
    var showIntro by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(lifecycleOwner, musicEngine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> musicEngine.setAppPaused(true)
                Lifecycle.Event.ON_RESUME -> musicEngine.setAppPaused(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            musicEngine.release()
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    val toggleMusic: () -> Unit = {
        val next = !musicMuted
        musicMuted = next
        musicEngine.setMuted(next)
    }

    when {
        showIntro -> {
            LaunchedEffect(Unit) {
                musicEngine.setTrack(GameTrack.INTRO)
            }
            DisposableEffect(Unit) {
                registerVolumeTrigger(null)
                onDispose { }
            }
            SplashIntroScreen(onFinished = { showIntro = false })
        }

        currentUser == null -> {
            LaunchedEffect(Unit) {
                musicEngine.setTrack(GameTrack.AUTH)
            }
            DisposableEffect(Unit) {
                registerVolumeTrigger(null)
                onDispose { }
            }
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                musicMuted = musicMuted,
                onToggleMusic = toggleMusic
            )
        }

        else -> {
            val user = currentUser!!
            val uid = user.uid
            val defaultCallsign = user.displayName?.take(24)?.takeIf { it.length >= 2 } ?: "Operator"

            key(uid) {
                AuthenticatedApp(
                    uid = uid,
                    defaultCallsign = defaultCallsign,
                    musicEngine = musicEngine,
                    musicMuted = musicMuted,
                    onToggleMusic = toggleMusic,
                    registerVolumeTrigger = registerVolumeTrigger
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedApp(
    uid: String,
    defaultCallsign: String,
    musicEngine: MusicEngine,
    musicMuted: Boolean,
    onToggleMusic: () -> Unit,
    registerVolumeTrigger: (((() -> Unit)?) -> Unit)
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: GameViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                GameViewModel(
                    userId = uid,
                    defaultCallsign = defaultCallsign,
                    repository = MatchRepository(context.applicationContext),
                    appContext = context.applicationContext
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val leaderboardState by vm.leaderboardState.collectAsStateWithLifecycle()
    val openRoomsState by vm.openRoomsState.collectAsStateWithLifecycle()
    val combatState by vm.combatState.collectAsStateWithLifecycle()
    val activeMatch by vm.activeMatch.collectAsStateWithLifecycle()
    val currentProfile = (profileState as? UiState.Success)?.data

    // Independent soundtrack per screen / match phase
    val matchStatus = activeMatch?.status
    val isMatchWinner = activeMatch?.isWinner(uid) == true
    LaunchedEffect(combatState.destination, matchStatus, isMatchWinner, combatState.syncLabel) {
        val track = when (combatState.destination) {
            AppDestination.LOBBY -> GameTrack.LOBBY
            AppDestination.GUNSMITH -> GameTrack.GUNSMITH
            AppDestination.PROFILE -> GameTrack.PROFILE
            AppDestination.RANKING -> GameTrack.RANKING
            AppDestination.WAITING -> GameTrack.WAITING
            AppDestination.COMBAT -> when {
                matchStatus == "FINISHED" && isMatchWinner -> GameTrack.CHAMPIONS
                matchStatus == "SYNC_CHECK" || combatState.syncLabel.isNotBlank() -> GameTrack.SYNC_CHECK
                else -> GameTrack.COMBAT
            }
        }
        musicEngine.setTrack(track)
    }

    DisposableEffect(combatState.destination) {
        if (combatState.destination == AppDestination.COMBAT) {
            registerVolumeTrigger { vm.triggerFire() }
        } else {
            registerVolumeTrigger(null)
        }
        onDispose { registerVolumeTrigger(null) }
    }

    when (combatState.destination) {
        AppDestination.LOBBY -> LobbyScreen(
            profileState = profileState,
            openRoomsState = openRoomsState,
            combatState = combatState,
            musicMuted = musicMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onSelectMode = vm::selectMode,
            onNavigate = vm::navigateTo,
            onCreateRoom = vm::createRoom,
            onJoinRoom = vm::joinRoom,
            onSelectWeapon = vm::selectWeapon,
            onToggleVrMode = vm::toggleVrMode,
            onUpdateCallsign = vm::updateCallsign,
            onSignOut = {
                vm.leaveMatch()
                signOut(credentialManager, scope)
            },
            onDismissStatus = vm::clearStatusMessage
        )

        AppDestination.GUNSMITH -> GunsmithScreen(
            selectedWeapon = combatState.selectedWeapon,
            profile = currentProfile,
            statusMessage = combatState.statusMessage,
            isBusy = combatState.isBusy,
            musicMuted = musicMuted,
            sfxMuted = combatState.isSfxMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onSelectWeapon = vm::selectWeapon,
            onUpgradePart = vm::upgradeWeaponPart,
            onBack = { vm.navigateTo(AppDestination.LOBBY) }
        )

        AppDestination.PROFILE -> ProfileScreen(
            profile = currentProfile,
            musicMuted = musicMuted,
            sfxMuted = combatState.isSfxMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onBack = { vm.navigateTo(AppDestination.LOBBY) }
        )

        AppDestination.RANKING -> RankingScreen(
            currentUserId = uid,
            profile = currentProfile,
            leaderboardState = leaderboardState,
            musicMuted = musicMuted,
            sfxMuted = combatState.isSfxMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onPlayRanked = { vm.navigateTo(AppDestination.LOBBY) },
            onBack = { vm.navigateTo(AppDestination.LOBBY) }
        )

        AppDestination.WAITING -> WaitingRoomScreen(
            roomCode = combatState.activeMatchId ?: "------",
            match = activeMatch,
            currentUserId = uid,
            selectedWeapon = combatState.selectedWeapon,
            musicMuted = musicMuted,
            sfxMuted = combatState.isSfxMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onSelectWeapon = vm::selectWeapon,
            onStartMatch = vm::hostStartSyncCheck,
            onCancelRoom = vm::leaveMatch
        )

        AppDestination.COMBAT -> CombatArenaScreen(
            currentUserId = uid,
            profile = currentProfile,
            match = activeMatch,
            combatState = combatState,
            musicMuted = musicMuted,
            onToggleMusic = onToggleMusic,
            onToggleSfx = vm::toggleSfx,
            onPoseTargetUpdated = vm::onPoseTargetUpdated,
            onFire = vm::triggerFire,
            onReload = vm::triggerReload,
            onClaimHealPad = vm::claimHealPad,
            onToggleAds = vm::toggleAds,
            onToggleVrMode = vm::toggleVrMode,
            onSelectWeapon = vm::selectWeapon,
            onLeaveMatch = vm::leaveMatch
        )
    }
}
