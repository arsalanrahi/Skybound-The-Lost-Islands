package com.example

import com.example.data.LevelManager
import com.example.data.SkinCatalog
import com.example.data.WorldManager
import com.example.game.CollisionSystem
import com.example.game.Player
import com.example.game.PlayerPhysics
import com.example.model.CollectibleKind
import com.example.model.LevelProgress
import com.example.model.PowerUpType
import com.example.model.SaveData
import com.example.model.WorldId
import org.junit.Assert.*
import org.junit.Test

class GameLevelsAndSaveTest {

    @Test
    fun all100LevelsAreUniqueAndValid() {
        val signatures = mutableSetOf<String>()
        for (i in 1..100) {
            val lvl = LevelManager.getLevel(i)
            assertEquals(i, lvl.globalIndex)
            assertTrue("Level $i should have platforms", lvl.platforms.size >= 5)
            assertTrue("Level $i should have power-ups", lvl.powerUps.isNotEmpty())
            val starCount = lvl.collectibles.count { it.kind == CollectibleKind.STAR }
            assertEquals("Level $i must have 3 stars", 3, starCount)
            assertTrue("Portal inside level $i width", lvl.portalX > 400f && lvl.portalX < lvl.worldWidth)
            if (lvl.levelNumber == 20) {
                assertTrue("Level $i should hold a Crystal Fragment", lvl.hasCrystalFragment)
            }
            if (i == 100) {
                assertTrue("Level 100 must be boss level", lvl.isBossLevel)
            }
            val sig = lvl.platforms.joinToString("|") { "${it.x.toInt()},${it.y.toInt()},${it.width.toInt()},${it.kind}" }
            assertTrue("Level $i layout must be unique", signatures.add(sig))
        }
        assertEquals(100, signatures.size)
    }

    @Test
    fun playerPowerUpsAndPhysicsWorkCorrectly() {
        val player = Player()
        player.resetForLevel(100f, 380f)
        assertNull(player.equippedPowerUp)

        player.grantPowerUp(PowerUpType.SKY_DASH)
        assertEquals(PowerUpType.SKY_DASH, player.equippedPowerUp)
        assertTrue(player.equippedCharges > 0)

        player.grantPowerUp(PowerUpType.CRYSTAL_SHIELD)
        assertTrue(player.hasShield)

        player.grantPowerUp(PowerUpType.STAR_MAGNET)
        assertTrue(player.magnetTimer > 0f)

        val physics = PlayerPhysics()
        var jumped = false
        player.isGrounded = true
        physics.stepTimers(player, 0.016f)
        physics.applyInput(
            player = player,
            moveDir = 1f,
            jumpHeld = true,
            jumpJustPressed = true,
            worldTheme = WorldManager.config(WorldId.GREEN_FOREST),
            dt = 0.016f,
            onJump = { jumped = true }
        )
        assertTrue("Player should jump when grounded", jumped)
        assertTrue("Jump velocity should be upward", player.vy < 0f)
    }

    @Test
    fun iceWorldHasSlipperyFrictionAndSkinsExist() {
        val forest = WorldManager.config(WorldId.GREEN_FOREST)
        val frozen = WorldManager.config(WorldId.FROZEN_KINGDOM)
        assertFalse(forest.isSlipperyDefault)
        assertTrue(frozen.isSlipperyDefault)
        assertTrue(frozen.groundFriction < forest.groundFriction)
        assertEquals(20, SkinCatalog.allSkins.size)
    }

    @Test
    fun saveDataCalculatesStarsWorldProgressAndResumeLevel() {
        val save = SaveData(
            unlockedWorldIndex = 1,
            highestUnlockedGlobalLevel = 8,
            lastPlayedGlobalLevel = 1,
            levelProgress = mapOf(
                1 to LevelProgress(true, 3, 45f),
                2 to LevelProgress(true, 2, 55f)
            )
        )
        assertEquals(5, save.worldStars(WorldId.GREEN_FOREST))
        assertEquals(10, save.worldCompletionPercent(WorldId.GREEN_FOREST))
        assertEquals(8, save.resumeGlobalLevel())
        assertEquals("1-8", save.formatLevelLabel(save.resumeGlobalLevel()))
        assertTrue(save.hasProgress())
        assertTrue(save.isWorldUnlocked(WorldId.FROZEN_KINGDOM))
        assertTrue("Legacy unlocked World 2 entrance remains accessible", save.isLevelUnlocked(21))
        assertFalse(save.isWorldUnlocked(WorldId.LOST_DESERT))
    }

    @Test
    fun aabbCollisionDetectsOverlapCorrectly() {
        val col = CollisionSystem()
        assertTrue(col.aabbOverlap(0f, 0f, 40f, 40f, 20f, 20f, 40f, 40f))
        assertFalse(col.aabbOverlap(0f, 0f, 40f, 40f, 60f, 0f, 40f, 40f))
    }
}
