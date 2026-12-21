package com.example.viewmodel

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.engine.SoundEngine
import com.example.model.GameMode
import com.example.model.GunPart
import com.example.model.HealPad
import com.example.model.HitZone
import com.example.model.LeaderboardEntry
import com.example.model.MatchRoom
import com.example.model.TrackedTarget
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WeaponAmmoState
import com.example.model.WeaponId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class BloodMark(
    val id: Long,
    val centerX: Float,
    val centerY: Float,
    val radiusFraction: Float,
    val alpha: Float,
    val seed: Int,
    val zone: HitZone
)

data class ShellCasing(
    val id: Long,
    val startMs: Long,
    val vx: Float,
    val vy: Float,
    val spin: Float
)

data class HitMarkerEvent(
    val id: Long,
    val zone: HitZone,
    val damage: Int,
    val timestampMs: Long
)

data class IncomingHitBanner(
    val id: Long,
    val zone: HitZone,
    val damage: Int,
    val timestampMs: Long
)

enum class AppDestination {
    LOBBY,
    GUNSMITH,
    PROFILE,
    RANKING,
    WAITING,
    COMBAT
}

data class CombatUiState(
    val destination: AppDestination = AppDestination.LOBBY,
    val selectedMode: GameMode = GameMode.DUEL_1V1,
    val activeMatchId: String? = null,
    val selectedWeapon: WeaponId = WeaponId.M4A1,
    val ammoByWeapon: Map<WeaponId, WeaponAmmoState> = WeaponId.entries.associateWith {
        WeaponAmmoState(it.magSize, it.startReserve)
    },
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isAds: Boolean = false,
    val isVrMode: Boolean = false,
    val recoilKickCounter: Long = 0L,
    val muzzleFlashId: Long = 0L,
    val shellCasings: List<ShellCasing> = emptyList(),
    val hitMarker: HitMarkerEvent? = null,
    val bloodMarks: List<BloodMark> = emptyList(),
    val damageFlashAlpha: Float = 0f,
    val incomingBanner: IncomingHitBanner? = null,
    val trackedTarget: TrackedTarget? = null,
    val lockedZone: HitZone = HitZone.NONE,
    val sessionHeadshots: Int = 0,
    val sessionHealsUsed: Int = 0,
    val healAnimId: Long = 0L,
    val isHealing: Boolean = false,
    val syncSecondsLeft: Int = 10,
    val syncLabel: String = "",
    val measuredPingMs: Int = 0,
    val lastRpDelta: Int = 0,
    val lastXpDelta: Int = 0,
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val isSfxMuted: Boolean = false,
    val resultRecordedForMatch: String? = null
) {
    val currentAmmo: WeaponAmmoState
        get() = ammoByWeapon[selectedWeapon] ?: WeaponAmmoState(selectedWeapon.magSize, selectedWeapon.startReserve)
}

class GameViewModel(
    private val userId: String,
    defaultCallsign: String,
    private val repository: MatchRepository,
    private val appContext: Context
) : ViewModel() {

    private val soundEngine = SoundEngine(appContext.cacheDir)
    private val _combatState = MutableStateFlow(CombatUiState())
    val combatState: StateFlow<CombatUiState> = _combatState.asStateFlow()

    private val _activeMatch = MutableStateFlow<MatchRoom?>(null)
    val activeMatch: StateFlow<MatchRoom?> = _activeMatch.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> = repository.observeLeaderboard(userId)
        .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load rankings"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val openRoomsState: StateFlow<UiState<List<MatchRoom>>> = repository.observeOpenRooms(userId)
        .map<List<MatchRoom>, UiState<List<MatchRoom>>> { rooms ->
            UiState.Success(rooms.filter { it.hostUid != userId })
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Unable to fetch open rooms"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private var matchListenerJob: Job? = null
    private var reloadJob: Job? = null
    private var heartbeatJob: Job? = null
    private var syncCheckJob: Job? = null
    private var lastShotTimestampMs = 0L
    private var lastSeenShotId = ""
    private var eventSeq = 1L

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultCallsign).onSuccess { profile ->
                val pref = WeaponId.fromCode(profile.preferredWeapon)
                _combatState.update { it.copy(selectedWeapon = pref) }
            }
        }
    }

    fun navigateTo(dest: AppDestination) {
        soundEngine.playUiClick()
        _combatState.update { it.copy(destination = dest, statusMessage = null) }
    }

    fun selectMode(mode: GameMode) {
        soundEngine.playUiClick()
        _combatState.update { it.copy(selectedMode = mode) }
    }

    fun toggleSfx() {
        val nextMuted = !_combatState.value.isSfxMuted
        soundEngine.setMuted(nextMuted)
        if (!nextMuted) soundEngine.playUiClick()
        _combatState.update { it.copy(isSfxMuted = nextMuted) }
    }

    fun playUiClick() {
        soundEngine.playUiClick()
    }

    fun playEquip() {
        soundEngine.playEquip()
    }

    fun clearStatusMessage() {
        _combatState.update { it.copy(statusMessage = null) }
    }

    fun updateCallsign(newCallsign: String) {
        val clean = newCallsign.trim()
        if (clean.length < 2) {
            _combatState.update { it.copy(statusMessage = "Callsign must be at least 2 characters.") }
            return
        }
        viewModelScope.launch {
            repository.updateProfile(callsign = clean)
                .onSuccess { _combatState.update { it.copy(statusMessage = "Callsign updated.") } }
                .onFailure { _combatState.update { it.copy(statusMessage = "Failed to update callsign.") } }
        }
    }

    fun upgradeWeaponPart(weapon: WeaponId, part: GunPart) {
        if (_combatState.value.isBusy) return
        _combatState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            repository.purchaseWeaponUpgrade(weapon, part)
                .onSuccess { updatedProfile ->
                    soundEngine.playReload()
                    _combatState.update { state ->
                        val updatedAmmo = if (part == GunPart.MAG) {
                            val newMag = weapon.magSize + updatedProfile.upgradeTier(weapon, GunPart.MAG) * 2
                            state.ammoByWeapon.toMutableMap().apply {
                                put(weapon, WeaponAmmoState(newMag, weapon.startReserve))
                            }
                        } else {
                            state.ammoByWeapon
                        }
                        state.copy(
                            isBusy = false,
                            ammoByWeapon = updatedAmmo,
                            statusMessage = "${weapon.code} ${part.label} upgraded!"
                        )
                    }
                }
                .onFailure { e ->
                    _combatState.update { it.copy(isBusy = false, statusMessage = e.localizedMessage ?: "Upgrade failed.") }
                }
        }
    }

    private fun effectiveMagSize(weapon: WeaponId): Int {
        val profile = (profileState.value as? UiState.Success)?.data
        val magTier = profile?.upgradeTier(weapon, GunPart.MAG) ?: 0
        return weapon.magSize + magTier * 2
    }

    fun selectWeapon(weapon: WeaponId) {
        val current = _combatState.value
        if (current.selectedWeapon == weapon) return
        reloadJob?.cancel()
        soundEngine.playEquip()
        _combatState.update {
            it.copy(
                selectedWeapon = weapon,
                isReloading = false,
                reloadProgress = 0f,
                isAds = if (weapon == WeaponId.SR25) it.isAds else false
            )
        }
        viewModelScope.launch {
            repository.updateProfile(preferredWeapon = weapon)
            val match = _activeMatch.value
            val matchId = current.activeMatchId
            if (match != null && matchId != null && match.status != "FINISHED") {
                repository.switchWeapon(matchId, match.isHost(userId), weapon)
            }
        }
    }

    fun toggleVrMode() {
        _combatState.update { it.copy(isVrMode = !it.isVrMode) }
    }

    fun toggleAds() {
        _combatState.update { it.copy(isAds = !it.isAds) }
    }

    fun createRoom() {
        val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Operator"
        val weapon = _combatState.value.selectedWeapon
        val mode = _combatState.value.selectedMode
        _combatState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            repository.createMatch(callsign, weapon, mode)
                .onSuccess { code ->
                    resetCombatSession(code)
                    _combatState.update {
                        it.copy(isBusy = false, activeMatchId = code, destination = AppDestination.WAITING)
                    }
                    observeActiveMatch(code)
                }
                .onFailure { err ->
                    _combatState.update { it.copy(isBusy = false, statusMessage = err.localizedMessage ?: "Failed to create room.") }
                }
        }
    }

    fun joinRoom(roomCode: String) {
        val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Operator"
        val weapon = _combatState.value.selectedWeapon
        _combatState.update { it.copy(isBusy = true, statusMessage = null) }
        viewModelScope.launch {
            repository.joinMatch(roomCode, callsign, weapon)
                .onSuccess { code ->
                    resetCombatSession(code)
                    _combatState.update {
                        it.copy(isBusy = false, activeMatchId = code, destination = AppDestination.WAITING)
                    }
                    observeActiveMatch(code)
                }
                .onFailure { err ->
                    _combatState.update { it.copy(isBusy = false, statusMessage = err.localizedMessage ?: "Failed to join room.") }
                }
        }
    }

    fun hostStartSyncCheck() {
        val matchId = _combatState.value.activeMatchId ?: return
        viewModelScope.launch {
            repository.startSyncCheck(matchId)
                .onFailure { err ->
                    _combatState.update { it.copy(statusMessage = err.localizedMessage ?: "Need at least 2 players to start.") }
                }
        }
    }

    fun leaveMatch() {
        val matchId = _combatState.value.activeMatchId
        val currentMatch = _activeMatch.value
        matchListenerJob?.cancel()
        reloadJob?.cancel()
        heartbeatJob?.cancel()
        syncCheckJob?.cancel()
        if (matchId != null && currentMatch != null && currentMatch.status == "WAITING" && currentMatch.isHost(userId)) {
            viewModelScope.launch { repository.deleteWaitingMatch(matchId) }
        }
        _activeMatch.value = null
        _combatState.update {
            it.copy(
                activeMatchId = null,
                destination = AppDestination.LOBBY,
                isReloading = false,
                reloadProgress = 0f,
                isAds = false,
                bloodMarks = emptyList(),
                damageFlashAlpha = 0f,
                incomingBanner = null,
                hitMarker = null,
                trackedTarget = null,
                lockedZone = HitZone.NONE,
                syncSecondsLeft = 10,
                syncLabel = "",
                healAnimId = 0L,
                isHealing = false
            )
        }
    }

    fun onPoseTargetUpdated(target: TrackedTarget?) {
        val now = SystemClock.elapsedRealtime()
        val effective = when {
            target != null -> target
            else -> {
                val prev = _combatState.value.trackedTarget
                if (prev != null && now - prev.timestampMs < 140L) prev else null
            }
        }
        val zone = effective?.zoneAt(0.5f, 0.5f) ?: HitZone.NONE
        _combatState.update {
            if (it.trackedTarget == effective && it.lockedZone == zone) it
            else it.copy(trackedTarget = effective, lockedZone = zone)
        }
    }

    fun claimHealPad(pad: HealPad) {
        val state = _combatState.value
        val match = _activeMatch.value ?: return
        val matchId = state.activeMatchId ?: return
        if (match.status != "ACTIVE" || state.isHealing) return
        val curHp = match.myHp(userId)
        if (curHp >= 100) {
            _combatState.update { it.copy(statusMessage = "HP already full (100)") }
            return
        }
        _combatState.update {
            it.copy(
                isHealing = true,
                healAnimId = ++eventSeq,
                sessionHealsUsed = it.sessionHealsUsed + 1,
                isAds = false
            )
        }
        soundEngine.playHeal()
        vibrate(55L)
        viewModelScope.launch {
            repository.claimHealPad(matchId, pad.id)
            delay(1280L)
            // Clear partial foggy blood marks after healing!
            _combatState.update { s ->
                s.copy(
                    isHealing = false,
                    bloodMarks = s.bloodMarks.drop(3),
                    damageFlashAlpha = 0f
                )
            }
        }
    }

    fun triggerFire() {
        val state = _combatState.value
        val match = _activeMatch.value
        val matchId = state.activeMatchId
        if (state.destination != AppDestination.COMBAT || match == null || matchId == null || match.status != "ACTIVE") {
            return
        }
        if (state.isReloading || state.isHealing || match.myHp(userId) <= 0) return

        val weapon = state.selectedWeapon
        val now = SystemClock.elapsedRealtime()
        if (now - lastShotTimestampMs < weapon.fireIntervalMs) return

        val ammo = state.currentAmmo
        if (ammo.inMag <= 0) {
            lastShotTimestampMs = now
            soundEngine.playDryFire()
            vibrate(18L)
            if (ammo.reserve > 0) triggerReload()
            else _combatState.update { it.copy(statusMessage = "OUT OF AMMO — SWITCH WEAPON") }
            return
        }

        lastShotTimestampMs = now
        val newAmmoMap = state.ammoByWeapon.toMutableMap()
        newAmmoMap[weapon] = ammo.copy(inMag = ammo.inMag - 1)

        val shotSeq = ++eventSeq
        val shell = ShellCasing(
            id = shotSeq,
            startMs = now,
            vx = Random.nextFloat() * 140f + 160f,
            vy = -(Random.nextFloat() * 160f + 170f),
            spin = Random.nextFloat() * 360f
        )

        val hitZone = state.lockedZone
        soundEngine.playGunshot(weapon)
        vibrate(if (weapon == WeaponId.SR25) 60L else if (weapon == WeaponId.M4A1) 36L else 22L)

        _combatState.update {
            it.copy(
                ammoByWeapon = newAmmoMap,
                recoilKickCounter = it.recoilKickCounter + 1,
                muzzleFlashId = shotSeq,
                shellCasings = (it.shellCasings.filter { c -> now - c.startMs < 650L } + shell).takeLast(10)
            )
        }

        if (hitZone != HitZone.NONE) {
            val hitEvent = HitMarkerEvent(id = shotSeq, zone = hitZone, damage = hitZone.damage, timestampMs = now)
            soundEngine.playHitMarker(hitZone == HitZone.HEAD)
            _combatState.update {
                it.copy(
                    hitMarker = hitEvent,
                    sessionHeadshots = if (hitZone == HitZone.HEAD) it.sessionHeadshots + 1 else it.sessionHeadshots
                )
            }
            viewModelScope.launch {
                repository.registerHitShot(matchId, hitZone, weapon, _combatState.value.measuredPingMs)
            }
        }
    }

    fun triggerReload() {
        val state = _combatState.value
        if (state.isReloading || state.isHealing) return
        val weapon = state.selectedWeapon
        val maxMag = effectiveMagSize(weapon)
        val ammo = state.currentAmmo
        if (ammo.inMag >= maxMag || ammo.reserve <= 0) return

        reloadJob?.cancel()
        soundEngine.playReload()
        _combatState.update { it.copy(isReloading = true, reloadProgress = 0f, isAds = false) }

        reloadJob = viewModelScope.launch {
            val steps = 20
            val stepDelay = weapon.reloadMs / steps
            for (i in 1..steps) {
                delay(stepDelay)
                _combatState.update { it.copy(reloadProgress = i.toFloat() / steps) }
            }
            _combatState.update { s ->
                val cur = s.ammoByWeapon[weapon] ?: WeaponAmmoState(0, 0)
                val needed = maxMag - cur.inMag
                val loaded = needed.coerceAtMost(cur.reserve)
                val updatedMap = s.ammoByWeapon.toMutableMap()
                updatedMap[weapon] = WeaponAmmoState(cur.inMag + loaded, cur.reserve - loaded)
                s.copy(ammoByWeapon = updatedMap, isReloading = false, reloadProgress = 0f)
            }
        }
    }

    private fun startPreMatchSyncCheck(matchId: String) {
        if (syncCheckJob?.isActive == true) return
        syncCheckJob = viewModelScope.launch {
            _combatState.update { it.copy(destination = AppDestination.COMBAT, syncSecondsLeft = 10, syncLabel = "Testing server connection...") }
            for (sec in 10 downTo 0) {
                val label = when {
                    sec >= 8 -> "Checking player-to-player server latency..."
                    sec >= 6 -> "Verifying real-time sync & squad packets..."
                    sec >= 4 -> "Calibrating accelerometer & 3D heal points..."
                    sec == 3 -> "3"
                    sec == 2 -> "2"
                    sec == 1 -> "1"
                    else -> "LETS ROCK DUDE!"
                }
                _combatState.update { it.copy(syncSecondsLeft = sec, syncLabel = label) }

                if (sec == 9 || sec == 6) {
                    val ping = repository.measurePingMs(matchId)
                    if (ping > 0) _combatState.update { it.copy(measuredPingMs = ping) }
                }
                if (sec in 1..3) soundEngine.playCountdownTick(go = false)
                if (sec == 0) {
                    soundEngine.playCountdownTick(go = true)
                    vibrate(90L)
                    repository.activateMatch(matchId, _combatState.value.measuredPingMs)
                    delay(950L)
                    _combatState.update { it.copy(syncLabel = "") }
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun resetCombatSession(matchId: String) {
        lastSeenShotId = ""
        reloadJob?.cancel()
        heartbeatJob?.cancel()
        syncCheckJob?.cancel()
        _combatState.update {
            it.copy(
                ammoByWeapon = WeaponId.entries.associateWith { w ->
                    WeaponAmmoState(effectiveMagSize(w), w.startReserve)
                },
                isReloading = false,
                reloadProgress = 0f,
                isAds = false,
                bloodMarks = emptyList(),
                damageFlashAlpha = 0f,
                incomingBanner = null,
                hitMarker = null,
                sessionHeadshots = 0,
                sessionHealsUsed = 0,
                healAnimId = 0L,
                isHealing = false,
                syncSecondsLeft = 10,
                syncLabel = "",
                lastRpDelta = 0,
                lastXpDelta = 0,
                resultRecordedForMatch = null,
                activeMatchId = matchId
            )
        }
    }

    private fun observeActiveMatch(matchId: String) {
        matchListenerJob?.cancel()
        matchListenerJob = viewModelScope.launch {
            repository.observeMatch(matchId, userId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _combatState.update { it.copy(statusMessage = (fsError ?: error).message ?: "Match sync lost.") }
                }
                .collect { match ->
                    if (match == null) {
                        leaveMatch()
                        return@collect
                    }
                    _activeMatch.value = match

                    // Enter 10-second pre-match server performance check + "3, 2, 1, LETS ROCK DUDE!"
                    if (match.status == "SYNC_CHECK") {
                        startPreMatchSyncCheck(matchId)
                    } else if (match.status == "ACTIVE" && _combatState.value.destination == AppDestination.WAITING) {
                        syncCheckJob?.cancel()
                        _combatState.update { it.copy(destination = AppDestination.COMBAT, syncSecondsLeft = 0, syncLabel = "") }
                    } else if (match.status == "ACTIVE" && _combatState.value.syncSecondsLeft > 3) {
                        syncCheckJob?.cancel()
                        _combatState.update { it.copy(syncSecondsLeft = 0, syncLabel = "") }
                    }

                    // Live shot hitting ME -> spawn foggy blood marks!
                    if (match.lastShotId.isNotBlank() && match.lastShotId != lastSeenShotId) {
                        lastSeenShotId = match.lastShotId
                        if (match.lastShotTargetUid == userId) {
                            onTookRealDamage(HitZone.fromCode(match.lastShotZone), match.lastShotDamage.toInt())
                        }
                    }

                    // Low-HP heartbeat loop
                    val myHp = match.myHp(userId)
                    if (match.status == "ACTIVE" && myHp in 1..39) startHeartbeatLoop()
                    else {
                        heartbeatJob?.cancel()
                        heartbeatJob = null
                    }

                    // Match finish -> Champions fanfare + RP/XP/Leaderboard persistence
                    if (match.status == "FINISHED" && _combatState.value.resultRecordedForMatch != matchId) {
                        _combatState.update { it.copy(resultRecordedForMatch = matchId) }
                        val won = match.isWinner(userId)
                        if (won) soundEngine.playChampions()
                        viewModelScope.launch {
                            repository.recordMatchResult(
                                mode = match.gameMode(),
                                won = won,
                                killsDelta = match.myKills(userId).toLong(),
                                headshotsDelta = _combatState.value.sessionHeadshots.toLong(),
                                healsUsedDelta = _combatState.value.sessionHealsUsed.toLong()
                            ).onSuccess { (rpDelta, xpDelta) ->
                                _combatState.update { it.copy(lastRpDelta = rpDelta, lastXpDelta = xpDelta) }
                            }
                        }
                    }
                }
        }
    }

    private fun onTookRealDamage(zone: HitZone, damage: Int) {
        soundEngine.playIncomingHit()
        vibrate(if (zone == HitZone.HEAD) 180L else 95L)
        val now = SystemClock.elapsedRealtime()
        val markCount = when (zone) {
            HitZone.HEAD -> 5
            HitZone.UPPER_CHEST -> 3
            HitZone.CHEST -> 2
            else -> 1
        }
        val newMarks = (0 until markCount).map {
            val edge = Random.nextInt(4)
            val cx = when {
                zone == HitZone.UNDER_CHEST -> Random.nextFloat() * 0.8f + 0.1f
                edge == 0 -> Random.nextFloat() * 0.24f
                edge == 1 -> 0.76f + Random.nextFloat() * 0.24f
                else -> Random.nextFloat() * 0.85f + 0.08f
            }
            val cy = when {
                zone == HitZone.UNDER_CHEST -> 0.68f + Random.nextFloat() * 0.28f
                zone == HitZone.HEAD -> Random.nextFloat() * 0.36f + 0.04f
                edge == 2 -> Random.nextFloat() * 0.28f
                edge == 3 -> 0.68f + Random.nextFloat() * 0.28f
                else -> Random.nextFloat() * 0.6f + 0.2f
            }
            BloodMark(
                id = ++eventSeq,
                centerX = cx,
                centerY = cy,
                radiusFraction = when (zone) {
                    HitZone.HEAD -> 0.28f + Random.nextFloat() * 0.18f
                    HitZone.UPPER_CHEST -> 0.22f + Random.nextFloat() * 0.14f
                    HitZone.CHEST -> 0.18f + Random.nextFloat() * 0.12f
                    else -> 0.15f + Random.nextFloat() * 0.10f
                },
                alpha = when (zone) {
                    HitZone.HEAD -> 0.86f
                    HitZone.UPPER_CHEST -> 0.72f
                    HitZone.CHEST -> 0.58f
                    else -> 0.48f
                },
                seed = Random.nextInt(1, 99999),
                zone = zone
            )
        }
        val banner = IncomingHitBanner(id = ++eventSeq, zone = zone, damage = damage, timestampMs = now)
        _combatState.update {
            it.copy(
                bloodMarks = (it.bloodMarks + newMarks).takeLast(14),
                damageFlashAlpha = if (zone == HitZone.HEAD) 0.75f else 0.48f,
                incomingBanner = banner
            )
        }
        viewModelScope.launch {
            for (step in 10 downTo 0) {
                delay(45L)
                _combatState.update { it.copy(damageFlashAlpha = it.damageFlashAlpha * 0.82f) }
            }
            delay(1100L)
            _combatState.update { s -> if (s.incomingBanner?.id == banner.id) s.copy(incomingBanner = null) else s }
        }
    }

    private fun startHeartbeatLoop() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = viewModelScope.launch {
            while (true) {
                soundEngine.playHeartbeat()
                delay(920L)
            }
        }
    }

    private fun vibrate(ms: Long) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                val v = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(ms)
                }
            }
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        matchListenerJob?.cancel()
        reloadJob?.cancel()
        heartbeatJob?.cancel()
        syncCheckJob?.cancel()
        soundEngine.release()
    }
}
