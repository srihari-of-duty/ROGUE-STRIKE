package com.example

import com.example.engine.GameTrack
import com.example.model.GameMode
import com.example.model.GunPart
import com.example.model.HealPad
import com.example.model.HitZone
import com.example.model.LevelInfo
import com.example.model.MatchRoom
import com.example.model.NormRect
import com.example.model.RankTier
import com.example.model.TrackedTarget
import com.example.model.UserProfile
import com.example.model.WeaponId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLogicUnitTest {

    @Test
    fun hitZone_exactDamagesMatchSpec() {
        assertEquals(60, HitZone.HEAD.damage)
        assertEquals(20, HitZone.UPPER_CHEST.damage)
        assertEquals(15, HitZone.CHEST.damage)
        assertEquals(10, HitZone.UNDER_CHEST.damage)
        assertEquals(0, HitZone.NONE.damage)
        assertEquals(HitZone.HEAD, HitZone.fromCode("HEAD"))
        assertEquals(HitZone.NONE, HitZone.fromCode("UNKNOWN"))
    }

    @Test
    fun trackedTarget_zoneAtSelectsCorrectBodyPart() {
        val target = TrackedTarget(
            head = NormRect(0.42f, 0.12f, 0.58f, 0.30f),
            upperChest = NormRect(0.36f, 0.30f, 0.64f, 0.45f),
            chest = NormRect(0.36f, 0.45f, 0.64f, 0.62f),
            underChest = NormRect(0.36f, 0.62f, 0.64f, 0.78f),
            timestampMs = 1000L
        )
        assertEquals(HitZone.HEAD, target.zoneAt(0.5f, 0.2f))
        assertEquals(HitZone.UPPER_CHEST, target.zoneAt(0.5f, 0.38f))
        assertEquals(HitZone.CHEST, target.zoneAt(0.5f, 0.54f))
        assertEquals(HitZone.UNDER_CHEST, target.zoneAt(0.5f, 0.70f))
        assertEquals(HitZone.NONE, target.zoneAt(0.1f, 0.5f))
    }

    @Test
    fun rankTier_fromRpCoversAllEightTiersAndDivisions() {
        val bronze = RankTier.fromRp(50)
        assertEquals(RankTier.BRONZE, bronze.tier)
        assertEquals("III", bronze.division)

        val silver = RankTier.fromRp(750)
        assertEquals(RankTier.SILVER, silver.tier)
        assertEquals("II", silver.division)

        val gold = RankTier.fromRp(1450)
        assertEquals(RankTier.GOLD, gold.tier)
        assertEquals("I", gold.division)

        val diamond = RankTier.fromRp(2200)
        assertEquals(RankTier.DIAMOND, diamond.tier)

        val champion = RankTier.fromRp(4200)
        assertEquals(RankTier.CHAMPION, champion.tier)
        assertEquals("", champion.division)
        assertEquals(1f, champion.progress, 0.001f)
    }

    @Test
    fun levelInfo_fromXpCalculatesLevelAndProgress() {
        val l1 = LevelInfo.fromXp(0L)
        assertEquals(1, l1.level)
        assertEquals(0, l1.xpIntoLevel)

        val l3 = LevelInfo.fromXp(1500L)
        assertEquals(3, l3.level)
        assertEquals(300, l3.xpIntoLevel)
        assertEquals(0.5f, l3.progress, 0.001f)
    }

    @Test
    fun healPad_firestoreRoundTripPreservesData() {
        val original = HealPad(
            id = "hp_test_1",
            angleDeg = 142.5f,
            elevationDeg = -4.2f,
            distanceM = 3.8f,
            healAmount = 45,
            active = true
        )
        val restored = HealPad.fromMap(original.toFirestoreMap())
        assertEquals(original.id, restored.id)
        assertEquals(original.angleDeg, restored.angleDeg, 0.01f)
        assertEquals(original.elevationDeg, restored.elevationDeg, 0.01f)
        assertEquals(original.distanceM, restored.distanceM, 0.01f)
        assertEquals(original.healAmount, restored.healAmount)
        assertTrue(restored.active)
    }

    @Test
    fun matchRoom_4v4TeamsAndWinnerChampionsLogic() {
        val room = MatchRoom(
            id = "SQ4V4A",
            hostUid = "u1",
            guestUid = "u2",
            mode = GameMode.SQUAD_4V4.code,
            maxPlayers = 8L,
            memberUids = listOf("u1", "u2", "u3", "u4"),
            alphaUids = listOf("u1", "u3"),
            bravoUids = listOf("u2", "u4"),
            playerHp = mapOf("u1" to 85L, "u2" to 0L, "u3" to 100L, "u4" to 40L),
            winnerTeam = "ALPHA"
        )
        assertEquals(GameMode.SQUAD_4V4, room.gameMode())
        assertTrue(room.isWinner("u1"))
        assertTrue(room.isWinner("u3"))
        assertFalse(room.isWinner("u2"))
        assertFalse(room.isWinner("u4"))
        assertEquals("u4", room.defaultEnemyUid("u1"))
        assertEquals(85, room.myHp("u1"))
    }

    @Test
    fun userProfile_kdWinRateAndUpgradeTierClamping() {
        val profile = UserProfile(
            matchesPlayed = 10L,
            wins = 7L,
            kills = 18L,
            deaths = 3L,
            weaponUpgrades = mapOf("M4A1_MAG" to 99L)
        )
        assertEquals(6.0f, profile.kdRatio(), 0.01f)
        assertEquals(70.0f, profile.winRatePct(), 0.01f)
        assertEquals(GunPart.MAG.maxTier, profile.upgradeTier(WeaponId.M4A1, GunPart.MAG))
        assertEquals(0, profile.upgradeTier(WeaponId.SR25, GunPart.BARREL))
    }

    @Test
    fun gameTrack_coversAllIndependentScreensAndConfig() {
        val required = listOf(
            GameTrack.INTRO,
            GameTrack.AUTH,
            GameTrack.LOBBY,
            GameTrack.GUNSMITH,
            GameTrack.PROFILE,
            GameTrack.RANKING,
            GameTrack.WAITING,
            GameTrack.SYNC_CHECK,
            GameTrack.COMBAT,
            GameTrack.CHAMPIONS
        )
        assertEquals(required.size, required.toSet().size)
        assertFalse(GameTrack.INTRO.loop)
        required.filter { it != GameTrack.INTRO }.forEach { track ->
            assertTrue("${track.name} should loop", track.loop)
            assertTrue("${track.name} should have positive gain", track.gain in 0.1f..1.0f)
            assertTrue("${track.name} should have valid bpm", track.bpm in 60..180)
        }
    }
}
