package com.example.game

import com.example.audio.AudioManager
import com.example.audio.SfxEvent
import com.example.data.LevelManager
import com.example.data.SkinCatalog
import com.example.data.WorldManager
import com.example.model.*
import kotlin.math.abs

class GameEngine(
    private val audio: AudioManager,
    private val onLevelWon: (LevelData, Float, Int, Int, Int, Boolean) -> Unit,
    private val onPlayerFailed: () -> Unit,
    private val onHudUpdated: (HudSnapshot) -> Unit
) {
    val player = Player()
    val physics = PlayerPhysics()
    val collision = CollisionSystem()
    val platforms = PlatformManager()
    val enemies = EnemyManager()
    val collectibles = CollectibleManager()
    val puzzles = PuzzleManager()
    val camera = CameraController()
    val animations = AnimationController()

    val projectiles = mutableListOf<Projectile>()
    val popups = mutableListOf<FloatingPopup>()

    var currentLevel: LevelData = LevelManager.getLevel(1)
        private set
    var currentSkin: SkinDef = SkinCatalog.byId("explorer")
    var graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
    var totalGemsBank: Int = 60

    var moveInput: Float = 0f
    var jumpHeld: Boolean = false
    private var jumpJustPressed: Boolean = false
    private var actionJustPressed: Boolean = false

    var viewWidth: Float = 1138f
    val viewHeight: Float = 640f

    private var elapsedSeconds: Float = 0f
    private var finishedLevel: Boolean = false
    private var levelFailed: Boolean = false
    private var hudThrottle: Float = 0f
    private var portalLockedNotice: String? = null
    private var portalNoticeTimer: Float = 0f

    fun loadLevel(level: LevelData, skin: SkinDef, quality: GraphicsQuality, gemsBank: Int) {
        currentLevel = level
        currentSkin = skin
        graphicsQuality = quality
        totalGemsBank = gemsBank

        player.resetForLevel(level.spawnX, level.spawnY)
        platforms.load(level.platforms)
        enemies.load(level.enemies)
        collectibles.load(level.collectibles, level.powerUps)
        puzzles.load(level.switches, level.doors, level.crates, level.checkpoints)
        hazardsState.clear()
        level.hazards.forEach { hazardsState.add(HazardState(it)) }
        projectiles.clear()
        popups.clear()
        animations.clear()

        elapsedSeconds = 0f
        finishedLevel = false
        levelFailed = false
        moveInput = 0f
        jumpHeld = false
        jumpJustPressed = false
        actionJustPressed = false
        portalLockedNotice = null
        portalNoticeTimer = 0f

        camera.snapTo(player, viewWidth, level.worldWidth)
        emitHud(force = true)
    }

    val hazardsState = mutableListOf<HazardState>()

    fun pressJump() {
        jumpHeld = true
        jumpJustPressed = true
    }

    fun releaseJump() {
        jumpHeld = false
    }

    fun pressActionOrPowerUp() {
        actionJustPressed = true
    }

    fun step(dt: Float) {
        if (finishedLevel || levelFailed) {
            animations.update(dt, currentLevel.worldId, camera.x, viewWidth, graphicsQuality)
            updatePopups(dt)
            if (finishedLevel) {
                player.victoryTimer += dt
                player.updateScarf(dt)
                physics.updateAnimationState(player)
            }
            return
        }

        elapsedSeconds += dt
        val worldTheme = WorldManager.config(currentLevel.worldId)
        val timeScale = if (player.chronoSlowTimer > 0f) 0.45f else 1.0f

        if (portalNoticeTimer > 0f) {
            portalNoticeTimer -= dt
            if (portalNoticeTimer <= 0f) portalLockedNotice = null
        }

        // 1. Update timers & handle contextual action / power-up activation
        physics.stepTimers(player, dt)
        if (actionJustPressed) {
            actionJustPressed = false
            handleActionOrPowerUp()
        }

        // 2. Update moving platforms, disappearing ledges, puzzles
        platforms.update(dt, timeScale, puzzles.switches)
        puzzles.update(dt, platforms.platforms) { sw ->
            audio.playSfx(SfxEvent.SWITCH)
            spawnPopup(sw.def.x, sw.def.y - 48f, "SWITCH!", 0xFF4CFF88)
            animations.burst(sw.def.x, sw.def.y - 12f, 12, 0xFF4CFF88, shape = ParticleShape.STAR, quality = graphicsQuality)
            camera.shake(4f, 0.14f)
        }

        // 3. Player physics & collision
        val jPressed = jumpJustPressed
        jumpJustPressed = false
        physics.applyInput(player, moveInput, jumpHeld, jPressed, worldTheme, dt) { isDouble ->
            audio.playSfx(if (isDouble) SfxEvent.DOUBLE_JUMP else SfxEvent.JUMP)
            val burstColor = if (isDouble) 0xFFFFF59D else 0xFFFFFFFF
            animations.burst(player.centerX, player.bottom, if (isDouble) 12 else 7, burstColor, speed = 110f, gravity = 80f, quality = graphicsQuality)
        }
        collision.moveAndCollidePlayer(
            player,
            platforms.platforms,
            puzzles.doors,
            puzzles.crates,
            currentLevel.worldWidth,
            dt
        ) {
            audio.playSfx(SfxEvent.LAND)
            animations.burst(player.centerX, player.bottom, 5, 0xFFD7CCC8, speed = 85f, gravity = 180f, quality = graphicsQuality)
        }
        player.updateScarf(dt)
        physics.updateAnimationState(player)

        // Dash sparkle trail
        if (player.dashTimer > 0f && graphicsQuality != GraphicsQuality.LOW) {
            animations.burst(player.centerX, player.centerY, 2, 0xFF28F0FF, speed = 70f, gravity = 0f, shape = ParticleShape.SPARK, quality = graphicsQuality)
        }

        // 4. Falling out of the world
        if (player.y > currentLevel.worldHeight + 130f) {
            damagePlayer(instantPitFall = true)
        }

        // 5. Enemies & Boss
        enemies.update(dt, timeScale, player, projectiles) {
            audio.playSfx(SfxEvent.FIREBALL)
            camera.shake(4f, 0.15f)
        }
        checkEnemyCollisions()

        // 6. Hazards (spikes, falling rocks/icicles, spinning blades)
        updateHazards(dt, timeScale)

        // 7. Projectiles
        updateProjectiles(dt)

        // 8. Collectibles, Power-Ups, Checkpoints, Switches
        collectibles.update(dt, player)
        checkCollectiblesAndPowerUps()
        checkCheckpoints()
        checkTouchSwitches()

        // 9. Portal check
        checkPortal()

        // 10. Camera, ambient particles & popups
        camera.update(player, viewWidth, currentLevel.worldWidth, dt)
        animations.update(dt, currentLevel.worldId, camera.x, viewWidth, graphicsQuality)
        updatePopups(dt)

        hudThrottle += dt
        if (hudThrottle >= 0.06f) {
            hudThrottle = 0f
            emitHud(force = false)
        }
    }

    private fun handleActionOrPowerUp() {
        // First priority: contextual interaction (Switch / Locked Door)
        val interacted = puzzles.triggerNearbyInteraction(
            player,
            onSwitch = { sw ->
                audio.playSfx(SfxEvent.SWITCH)
                spawnPopup(sw.def.x, sw.def.y - 48f, "ACTIVATED!", 0xFF4CFF88)
                animations.burst(sw.def.x, sw.def.y - 16f, 14, 0xFF4CFF88, shape = ParticleShape.STAR, quality = graphicsQuality)
                camera.shake(4f, 0.15f)
            },
            onDoorOpen = { door ->
                audio.playSfx(SfxEvent.DOOR_OPEN)
                spawnPopup(door.def.x + 20f, door.def.y - 20f, "UNLOCKED!", 0xFFFFD835)
                animations.burst(door.def.x + 20f, door.def.y + 50f, 18, 0xFFFFD835, shape = ParticleShape.STAR, quality = graphicsQuality)
                camera.shake(6f, 0.22f)
            }
        )
        if (interacted) return

        // Second priority: use Equipped Active Power-Up!
        val pu = player.equippedPowerUp ?: return
        when (pu) {
            PowerUpType.SKY_DASH -> {
                if (player.equippedCharges > 0 && player.dashCooldown <= 0f) {
                    player.equippedCharges--
                    player.dashTimer = PlayerPhysics.DASH_DURATION
                    player.dashCooldown = 0.28f
                    player.dashDir = if (player.facingRight) 1f else -1f
                    player.invulnerableTimer = maxOf(player.invulnerableTimer, PlayerPhysics.DASH_DURATION + 0.12f)
                    player.squashX = 1.32f
                    player.squashY = 0.78f
                    audio.playSfx(SfxEvent.DASH)
                    animations.burst(player.centerX, player.centerY, 14, 0xFF28F0FF, speed = 210f, gravity = 0f, shape = ParticleShape.SPARK, quality = graphicsQuality)
                    spawnPopup(player.centerX, player.y - 18f, "SKY DASH!", 0xFF28F0FF)
                    if (player.equippedCharges <= 0) player.equippedPowerUp = null
                }
            }
            PowerUpType.SUNFIRE_BLASTER -> {
                if (player.equippedCharges > 0) {
                    player.equippedCharges--
                    val dir = if (player.facingRight) 1f else -1f
                    projectiles.add(
                        Projectile(
                            x = player.centerX + dir * 24f,
                            y = player.centerY - 4f,
                            vx = dir * 510f,
                            vy = -140f,
                            radius = 12f,
                            fromPlayer = true,
                            life = 2.0f,
                            bouncesLeft = 2,
                            color = 0xFFFF8F00
                        )
                    )
                    player.interactAnimTimer = 0.16f
                    audio.playSfx(SfxEvent.FIREBALL)
                    animations.burst(player.centerX + dir * 22f, player.centerY, 8, 0xFFFFB74D, speed = 150f, gravity = 60f, shape = ParticleShape.SPARK, quality = graphicsQuality)
                    if (player.equippedCharges <= 0) player.equippedPowerUp = null
                }
            }
            PowerUpType.WINGED_JUMP -> {
                if (player.wingedJumpTimer > 0f && player.airJumpsRemaining > 0) {
                    player.vy = PlayerPhysics.DOUBLE_JUMP_VELOCITY
                    player.airJumpsRemaining--
                    player.equippedCharges = player.airJumpsRemaining
                    player.isGrounded = false
                    audio.playSfx(SfxEvent.DOUBLE_JUMP)
                    animations.burst(player.centerX, player.bottom, 12, 0xFFFFF59D, speed = 160f, gravity = 30f, shape = ParticleShape.STAR, quality = graphicsQuality)
                    spawnPopup(player.centerX, player.y - 16f, "WING BOOST!", 0xFFFFF59D)
                }
            }
            else -> Unit
        }
        emitHud(force = true)
    }

    private fun checkEnemyCollisions() {
        for (e in enemies.enemies) {
            if (!e.alive) continue
            if (!collision.aabbOverlap(player.x + 4f, player.y + 4f, player.width - 8f, player.height - 6f, e.x, e.y, e.width, e.height)) {
                continue
            }

            // Sky Dash smashes enemies safely!
            if (player.dashTimer > 0f) {
                hitEnemy(e, damage = 1, fromStomp = false)
                player.vy = -220f
                continue
            }

            // Stomp check: falling from above enemy midpoint
            val stomping = player.vy > 0f && player.bottom <= e.y + e.height * 0.56f
            if (stomping) {
                player.vy = -510f
                player.squashX = 1.24f
                player.squashY = 0.78f
                hitEnemy(e, damage = 1, fromStomp = true)
            } else {
                damagePlayer(instantPitFall = false)
            }
        }
    }

    private fun hitEnemy(e: EnemyState, damage: Int, fromStomp: Boolean) {
        e.hp -= damage
        e.hurtFlash = 0.25f
        audio.playSfx(SfxEvent.ENEMY_STOMP)
        camera.shake(if (e.def.kind == EnemyKind.BOSS_WARDEN) 8f else 5f, 0.18f)

        if (e.hp <= 0) {
            e.alive = false
            e.defeatTimer = 0.45f
            val rewardGems = if (e.def.kind == EnemyKind.BOSS_WARDEN) 25 else 1
            collectibles.gemsCollected += rewardGems
            spawnPopup(e.x + e.width * 0.5f, e.y - 12f, "+$rewardGems ${if (rewardGems == 1) "GEM" else "GEMS"}", 0xFFEA80FC)
            animations.burst(e.x + e.width * 0.5f, e.y + e.height * 0.5f, 18, 0xFFFFD835, speed = 220f, shape = ParticleShape.STAR, quality = graphicsQuality)
            if (e.def.kind == EnemyKind.BOSS_WARDEN) {
                audio.playSfx(SfxEvent.CRYSTAL_FRAGMENT)
                spawnPopup(e.x + e.width * 0.5f, e.y - 36f, "WARDEN DEFEATED!", 0xFF28F0FF)
            }
        } else {
            spawnPopup(e.x + e.width * 0.5f, e.y - 12f, if (fromStomp) "BONK!" else "HIT!", 0xFFFFAB40)
            animations.burst(e.x + e.width * 0.5f, e.y + e.height * 0.4f, 10, 0xFFFFAB40, speed = 160f, shape = ParticleShape.SPARK, quality = graphicsQuality)
        }
    }

    private fun updateHazards(dt: Float, timeScale: Float) {
        val effDt = dt * timeScale
        for (h in hazardsState) {
            when (h.def.kind) {
                HazardKind.SPINNING_BLADE -> {
                    h.angle += h.def.spinSpeed * effDt
                }
                HazardKind.FALLING_ROCK, HazardKind.ICICLE -> {
                    if (!h.triggered) {
                        val distX = abs(player.centerX - (h.x + h.def.width * 0.5f))
                        if (distX < h.def.triggerRange && player.y > h.y) {
                            h.triggered = true
                            h.vy = 20f
                        }
                    } else {
                        h.vy += 1100f * effDt
                        h.y += h.vy * effDt
                        if (h.y > currentLevel.worldHeight + 80f) {
                            h.resetTimer += dt
                            if (h.resetTimer >= 2.2f) {
                                h.y = h.def.y
                                h.vy = 0f
                                h.triggered = false
                                h.resetTimer = 0f
                            }
                        }
                    }
                }
                HazardKind.SPIKES -> Unit
            }

            if (collision.aabbOverlap(
                    player.x + 6f, player.y + 8f, player.width - 12f, player.height - 10f,
                    h.x + 3f, h.y + 3f, h.def.width - 6f, h.def.height - 4f
                )
            ) {
                damagePlayer(instantPitFall = false)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val pr = iter.next()
            pr.life -= dt
            if (pr.life <= 0f) {
                iter.remove()
                continue
            }
            pr.vy += 680f * dt
            pr.x += pr.vx * dt
            pr.y += pr.vy * dt

            // Bounce on solid platforms
            for (p in platforms.platforms) {
                if (!p.isSolidNow) continue
                if (pr.x + pr.radius > p.x && pr.x - pr.radius < p.x + p.def.width &&
                    pr.y + pr.radius >= p.y && pr.y - pr.radius <= p.y + 26f && pr.vy > 0f
                ) {
                    if (pr.bouncesLeft > 0) {
                        pr.y = p.y - pr.radius
                        pr.vy = -310f
                        pr.bouncesLeft--
                    } else {
                        iter.remove()
                        break
                    }
                }
            }

            if (pr.fromPlayer) {
                // Check hit crystal switches with Sunfire Orb!
                for (sw in puzzles.switches) {
                    if (!sw.activated && abs(pr.x - sw.def.x) < 36f && abs(pr.y - (sw.def.y - 26f)) < 38f) {
                        sw.activated = true
                        sw.timer = sw.def.duration
                        audio.playSfx(SfxEvent.SWITCH)
                        spawnPopup(sw.def.x, sw.def.y - 48f, "SWITCH!", 0xFF4CFF88)
                        animations.burst(sw.def.x, sw.def.y - 16f, 12, 0xFF4CFF88, shape = ParticleShape.STAR, quality = graphicsQuality)
                        iter.remove()
                        break
                    }
                }
                // Check hit enemy
                var removed = false
                for (e in enemies.enemies) {
                    if (!e.alive) continue
                    if (collision.aabbOverlap(pr.x - pr.radius, pr.y - pr.radius, pr.radius * 2f, pr.radius * 2f, e.x, e.y, e.width, e.height)) {
                        hitEnemy(e, damage = 1, fromStomp = false)
                        removed = true
                        break
                    }
                }
                if (removed) iter.remove()
            } else {
                // Enemy/Boss projectile hitting player
                if (collision.aabbOverlap(
                        pr.x - pr.radius + 3f, pr.y - pr.radius + 3f, pr.radius * 2f - 6f, pr.radius * 2f - 6f,
                        player.x + 4f, player.y + 4f, player.width - 8f, player.height - 6f
                    )
                ) {
                    damagePlayer(instantPitFall = false)
                    iter.remove()
                }
            }
        }
    }

    private fun checkCollectiblesAndPowerUps() {
        for (c in collectibles.collectibles) {
            if (c.collected) continue
            val rad = when (c.def.kind) {
                CollectibleKind.STAR, CollectibleKind.CRYSTAL_FRAGMENT -> 32f
                CollectibleKind.KEY -> 28f
                else -> 24f
            }
            if (collision.aabbOverlap(
                    player.x, player.y, player.width, player.height,
                    c.x - rad, c.y - rad, rad * 2f, rad * 2f
                )
            ) {
                c.collected = true
                when (c.def.kind) {
                    CollectibleKind.COIN -> {
                        collectibles.coinsCollected += c.def.value
                        audio.playSfx(SfxEvent.COIN)
                        animations.burst(c.x, c.y, 6, 0xFFFFD835, speed = 110f, gravity = 140f, quality = graphicsQuality)
                    }
                    CollectibleKind.GEM -> {
                        collectibles.gemsCollected += c.def.value
                        audio.playSfx(SfxEvent.GEM)
                        spawnPopup(c.x, c.y - 18f, "+${c.def.value}", 0xFFEA80FC)
                        animations.burst(c.x, c.y, 12, 0xFFE040FB, speed = 170f, shape = ParticleShape.STAR, quality = graphicsQuality)
                    }
                    CollectibleKind.STAR -> {
                        collectibles.starsCollected++
                        audio.playSfx(SfxEvent.STAR)
                        spawnPopup(c.x, c.y - 24f, "STAR ${collectibles.starsCollected}/${collectibles.totalStars}!", 0xFFFFEE58)
                        animations.burst(c.x, c.y, 20, 0xFFFFD835, speed = 220f, shape = ParticleShape.STAR, quality = graphicsQuality)
                    }
                    CollectibleKind.KEY -> {
                        player.keysHeld++
                        audio.playSfx(SfxEvent.POWER_UP)
                        spawnPopup(c.x, c.y - 24f, "KEY!", 0xFFFFD835)
                        animations.burst(c.x, c.y, 14, 0xFFFFD835, speed = 170f, shape = ParticleShape.STAR, quality = graphicsQuality)
                    }
                    CollectibleKind.CRYSTAL_FRAGMENT -> {
                        collectibles.crystalFragmentCollected = true
                        audio.playSfx(SfxEvent.CRYSTAL_FRAGMENT)
                        spawnPopup(c.x, c.y - 32f, "SHARD FOUND!", 0xFF28F0FF)
                        animations.burst(c.x, c.y, 28, 0xFF28F0FF, speed = 260f, shape = ParticleShape.STAR, quality = graphicsQuality)
                        camera.shake(7f, 0.30f)
                    }
                }
            }
        }

        for (p in collectibles.powerUps) {
            if (p.collected) continue
            if (collision.aabbOverlap(
                    player.x, player.y, player.width, player.height,
                    p.def.x - 26f, p.def.y - 26f, 52f, 52f
                )
            ) {
                p.collected = true
                if (currentLevel.isBossLevel) p.respawnTimer = 11f
                player.grantPowerUp(p.def.type)
                audio.playSfx(SfxEvent.POWER_UP)
                spawnPopup(p.def.x, p.def.y - 26f, p.def.type.displayName.uppercase(), p.def.type.colorHex)
                animations.burst(p.def.x, p.def.y, 18, p.def.type.colorHex, speed = 200f, shape = ParticleShape.SPARK, quality = graphicsQuality)
                emitHud(force = true)
            }
        }
    }

    private fun checkCheckpoints() {
        for (cp in puzzles.checkpoints) {
            if (cp.activated) continue
            if (abs(player.centerX - cp.def.x) < 48f && abs(player.bottom - cp.def.y) < 70f) {
                cp.activated = true
                player.checkpointX = cp.def.x - player.width * 0.5f
                player.checkpointY = cp.def.y - player.height - 6f
                audio.playSfx(SfxEvent.CHECKPOINT)
                spawnPopup(cp.def.x, cp.def.y - 70f, "CHECKPOINT!", 0xFF4CFF88)
                animations.burst(cp.def.x, cp.def.y - 45f, 16, 0xFF4CFF88, shape = ParticleShape.STAR, quality = graphicsQuality)
            }
        }
    }

    private fun checkTouchSwitches() {
        for (sw in puzzles.switches) {
            if (sw.activated) continue
            if (!sw.def.isCrystalSwitch && abs(player.centerX - sw.def.x) < 34f && abs(player.bottom - sw.def.y) < 18f) {
                sw.activated = true
                sw.timer = sw.def.duration
                audio.playSfx(SfxEvent.SWITCH)
                spawnPopup(sw.def.x, sw.def.y - 48f, "BRIDGE READY!", 0xFF4CFF88)
                animations.burst(sw.def.x, sw.def.y - 12f, 14, 0xFF4CFF88, shape = ParticleShape.STAR, quality = graphicsQuality)
                camera.shake(4f, 0.14f)
            }
        }
    }

    private fun checkPortal() {
        val px = currentLevel.portalX
        val py = currentLevel.portalY
        if (abs(player.centerX - px) < 52f && abs(player.bottom - py) < 88f) {
            if (currentLevel.isBossLevel && !enemies.bossDefeated()) {
                portalLockedNotice = "Defeat the Sky Warden!"
                portalNoticeTimer = 1.6f
                return
            }
            if (currentLevel.hasCrystalFragment && !collectibles.crystalFragmentCollected) {
                portalLockedNotice = "Grab the Crystal Shard!"
                portalNoticeTimer = 1.6f
                return
            }

            finishedLevel = true
            player.victoryTimer = 0.01f
            audio.playSfx(SfxEvent.LEVEL_COMPLETE)
            animations.burst(px, py - 56f, 34, 0xFFFFD835, speed = 280f, shape = ParticleShape.STAR, quality = graphicsQuality)
            animations.burst(px, py - 56f, 22, 0xFF28F0FF, speed = 240f, shape = ParticleShape.SPARK, quality = graphicsQuality)

            // Calculate stars: 1 for completion, +1 for 2 stars collected, +1 for all 3 stars (plus generous bonus if crystal collected)
            val earnedStars = when {
                collectibles.starsCollected >= 3 -> 3
                collectibles.starsCollected == 2 -> 2
                else -> 1
            }.coerceIn(1, 3)

            // Balanced gem bonus from coins & stars so 20 outfits feel rewarding to unlock
            val totalRewardGems = collectibles.gemsCollected + (collectibles.coinsCollected / 6) + (earnedStars * 2)
            emitHud(force = true)
            onLevelWon(
                currentLevel,
                elapsedSeconds,
                earnedStars,
                totalRewardGems,
                collectibles.coinsCollected,
                collectibles.crystalFragmentCollected
            )
        }
    }

    private fun damagePlayer(instantPitFall: Boolean) {
        if (!instantPitFall && player.invulnerableTimer > 0f) return

        // Crystal Shield absorbs non-pit hits!
        if (!instantPitFall && player.hasShield) {
            player.hasShield = false
            player.invulnerableTimer = 1.4f
            player.vy = -340f
            audio.playSfx(SfxEvent.SHIELD_BREAK)
            spawnPopup(player.centerX, player.y - 24f, "SHIELD SAVED!", 0xFF40C4FF)
            animations.burst(player.centerX, player.centerY, 20, 0xFF40C4FF, speed = 230f, shape = ParticleShape.SPARK, quality = graphicsQuality)
            camera.shake(6f, 0.2f)
            emitHud(force = true)
            return
        }

        player.lives--
        audio.playSfx(SfxEvent.HURT)
        camera.shake(9f, 0.28f)
        animations.burst(player.centerX, player.centerY, 18, 0xFFFF5252, speed = 210f, quality = graphicsQuality)

        if (player.lives <= 0) {
            player.lives = 0
            player.defeatTimer = 1.0f
            levelFailed = true
            audio.stopMusic()
            audio.playSfx(SfxEvent.GAME_OVER)
            emitHud(force = true)
            onPlayerFailed()
        } else {
            player.hurtTimer = 0.35f
            player.invulnerableTimer = 1.7f
            if (instantPitFall) {
                player.respawnAtCheckpoint()
                spawnPopup(player.centerX, player.y - 20f, "RESPAWN!", 0xFFFFEE58)
            } else {
                player.vy = -380f
                player.vx = if (player.facingRight) -210f else 210f
            }
            emitHud(force = true)
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Long) {
        popups.add(FloatingPopup(x, y, text, color, life = 1.05f, maxLife = 1.05f))
    }

    private fun updatePopups(dt: Float) {
        val iter = popups.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            p.y -= 42f * dt
            if (p.life <= 0f) iter.remove()
        }
    }

    fun emitHud(force: Boolean) {
        val activeBuffs = buildList {
            if (player.hasShield) add(ActiveBuffInfo(PowerUpType.CRYSTAL_SHIELD, 1f, 1f, 1))
            if (player.magnetTimer > 0f) add(ActiveBuffInfo(PowerUpType.STAR_MAGNET, player.magnetTimer, PowerUpType.STAR_MAGNET.defaultDuration, 0))
            if (player.wingedJumpTimer > 0f) add(ActiveBuffInfo(PowerUpType.WINGED_JUMP, player.wingedJumpTimer, PowerUpType.WINGED_JUMP.defaultDuration, player.airJumpsRemaining))
            if (player.chronoSlowTimer > 0f) add(ActiveBuffInfo(PowerUpType.CHRONO_SLOW, player.chronoSlowTimer, PowerUpType.CHRONO_SLOW.defaultDuration, 0))
        }
        val boss = enemies.activeBoss()
        val interact = puzzles.tryInteractPrompt(player)

        onHudUpdated(
            HudSnapshot(
                worldId = currentLevel.worldId,
                levelNumber = currentLevel.levelNumber,
                globalLevel = currentLevel.globalIndex,
                levelTitle = currentLevel.title,
                objectiveText = currentLevel.objectiveText,
                storyIntro = currentLevel.storyIntro,
                lives = player.lives,
                maxLives = player.maxLives,
                starsCollected = collectibles.starsCollected,
                totalStars = collectibles.totalStars,
                gemsCollected = collectibles.gemsCollected,
                totalGemsBank = totalGemsBank + collectibles.gemsCollected,
                coinsCollected = collectibles.coinsCollected,
                keysHeld = player.keysHeld,
                elapsedSeconds = elapsedSeconds,
                equippedPowerUp = player.equippedPowerUp,
                equippedCharges = player.equippedCharges,
                hasShield = player.hasShield,
                activeBuffs = activeBuffs,
                interactPrompt = interact,
                bossName = if (boss != null) "SKY WARDEN" else null,
                bossHp = boss?.hp ?: 0,
                bossMaxHp = boss?.def?.maxHp ?: 0,
                crystalFragmentCollected = collectibles.crystalFragmentCollected,
                portalLockedReason = portalLockedNotice
            )
        )
    }
}
