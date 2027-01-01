package com.example.game

import com.example.model.PlayerAnimState
import com.example.model.PowerUpType

data class ScarfNode(var x: Float, var y: Float)

class Player {
    var x: Float = 100f
    var y: Float = 380f
    val width: Float = 40f
    val height: Float = 56f

    var vx: Float = 0f
    var vy: Float = 0f
    var facingRight: Boolean = true

    var isGrounded: Boolean = false
    var wasGrounded: Boolean = false
    var onIce: Boolean = false
    var currentGroundPlatformId: String? = null

    var coyoteTimer: Float = 0f
    var jumpBufferTimer: Float = 0f
    var landAnimTimer: Float = 0f
    var interactAnimTimer: Float = 0f
    var invulnerableTimer: Float = 0f
    var hurtTimer: Float = 0f
    var defeatTimer: Float = 0f
    var victoryTimer: Float = 0f

    // Power-up states
    var equippedPowerUp: PowerUpType? = null
    var equippedCharges: Int = 0
    var hasShield: Boolean = false
    var magnetTimer: Float = 0f
    var chronoSlowTimer: Float = 0f
    var wingedJumpTimer: Float = 0f
    var airJumpsRemaining: Int = 0
    var dashTimer: Float = 0f
    var dashDir: Float = 1f
    var dashCooldown: Float = 0f

    // Progression inside current level
    var lives: Int = 3
    val maxLives: Int = 3
    var keysHeld: Int = 0
    var checkpointX: Float = 100f
    var checkpointY: Float = 380f

    var animState: PlayerAnimState = PlayerAnimState.IDLE
    var animTime: Float = 0f
    var squashX: Float = 1f
    var squashY: Float = 1f

    // Flowing red/themed scarf trail nodes
    val scarfNodes: MutableList<ScarfNode> = MutableList(5) { ScarfNode(100f, 400f) }

    val centerX: Float get() = x + width * 0.5f
    val centerY: Float get() = y + height * 0.5f
    val bottom: Float get() = y + height
    val right: Float get() = x + width

    fun resetForLevel(spawnX: Float, spawnY: Float) {
        x = spawnX
        y = spawnY
        vx = 0f
        vy = 0f
        facingRight = true
        isGrounded = false
        wasGrounded = false
        onIce = false
        currentGroundPlatformId = null
        coyoteTimer = 0f
        jumpBufferTimer = 0f
        landAnimTimer = 0f
        interactAnimTimer = 0f
        invulnerableTimer = 0.6f
        hurtTimer = 0f
        defeatTimer = 0f
        victoryTimer = 0f
        equippedPowerUp = null
        equippedCharges = 0
        hasShield = false
        magnetTimer = 0f
        chronoSlowTimer = 0f
        wingedJumpTimer = 0f
        airJumpsRemaining = 0
        dashTimer = 0f
        dashCooldown = 0f
        lives = maxLives
        keysHeld = 0
        checkpointX = spawnX
        checkpointY = spawnY
        animState = PlayerAnimState.IDLE
        squashX = 1f
        squashY = 1f
        scarfNodes.forEach {
            it.x = spawnX
            it.y = spawnY + 20f
        }
    }

    fun respawnAtCheckpoint() {
        x = checkpointX
        y = checkpointY
        vx = 0f
        vy = 0f
        dashTimer = 0f
        invulnerableTimer = 1.6f
        hurtTimer = 0f
        defeatTimer = 0f
        isGrounded = false
        coyoteTimer = 0.1f
        animState = PlayerAnimState.IDLE
        squashX = 1f
        squashY = 1f
        scarfNodes.forEach {
            it.x = checkpointX
            it.y = checkpointY + 20f
        }
    }

    fun grantPowerUp(type: PowerUpType) {
        when (type) {
            PowerUpType.CRYSTAL_SHIELD -> {
                hasShield = true
            }
            PowerUpType.STAR_MAGNET -> {
                magnetTimer = type.defaultDuration
            }
            PowerUpType.CHRONO_SLOW -> {
                chronoSlowTimer = type.defaultDuration
            }
            PowerUpType.WINGED_JUMP -> {
                wingedJumpTimer = type.defaultDuration
                airJumpsRemaining = 2
                equippedPowerUp = PowerUpType.WINGED_JUMP
                equippedCharges = 2
            }
            PowerUpType.SKY_DASH -> {
                equippedPowerUp = PowerUpType.SKY_DASH
                equippedCharges = (equippedCharges.takeIf { equippedPowerUp == PowerUpType.SKY_DASH } ?: 0) + type.defaultCharges
                if (equippedCharges < type.defaultCharges) equippedCharges = type.defaultCharges
            }
            PowerUpType.SUNFIRE_BLASTER -> {
                equippedPowerUp = PowerUpType.SUNFIRE_BLASTER
                equippedCharges = type.defaultCharges
            }
        }
    }

    fun updateScarf(dt: Float) {
        if (scarfNodes.isEmpty()) return
        val anchorX = if (facingRight) x + 14f else x + width - 14f
        val anchorY = y + 24f
        scarfNodes[0].x = anchorX
        scarfNodes[0].y = anchorY

        val backDir = if (facingRight) -1f else 1f
        for (i in 1 until scarfNodes.size) {
            val prev = scarfNodes[i - 1]
            val cur = scarfNodes[i]
            val targetX = prev.x + backDir * (8f + kotlin.math.abs(vx) * 0.015f)
            val wave = kotlin.math.sin(animTime * 9f + i * 0.9f) * (2.5f + kotlin.math.abs(vx) * 0.008f)
            val targetY = prev.y + 1.5f + wave
            val follow = (dt * 18f).coerceIn(0f, 1f)
            cur.x += (targetX - cur.x) * follow
            cur.y += (targetY - cur.y) * follow
        }
    }
}
