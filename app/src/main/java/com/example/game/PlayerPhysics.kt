package com.example.game

import com.example.data.WorldThemeConfig
import com.example.model.PlayerAnimState
import kotlin.math.abs

class PlayerPhysics {
    companion object {
        const val GRAVITY = 1680f
        const val MAX_FALL_SPEED = 860f
        const val GLIDE_FALL_SPEED = 175f
        const val JUMP_VELOCITY = -690f
        const val DOUBLE_JUMP_VELOCITY = -635f
        const val MAX_RUN_SPEED = 315f
        const val MAX_ICE_SPEED = 355f
        const val DASH_SPEED = 690f
        const val DASH_DURATION = 0.21f
        const val COYOTE_TIME = 0.13f
        const val JUMP_BUFFER_TIME = 0.14f
    }

    fun stepTimers(player: Player, dt: Float) {
        player.animTime += dt
        if (player.invulnerableTimer > 0f) player.invulnerableTimer = (player.invulnerableTimer - dt).coerceAtLeast(0f)
        if (player.hurtTimer > 0f) player.hurtTimer = (player.hurtTimer - dt).coerceAtLeast(0f)
        if (player.landAnimTimer > 0f) player.landAnimTimer = (player.landAnimTimer - dt).coerceAtLeast(0f)
        if (player.interactAnimTimer > 0f) player.interactAnimTimer = (player.interactAnimTimer - dt).coerceAtLeast(0f)
        if (player.dashCooldown > 0f) player.dashCooldown = (player.dashCooldown - dt).coerceAtLeast(0f)
        if (player.magnetTimer > 0f) player.magnetTimer = (player.magnetTimer - dt).coerceAtLeast(0f)
        if (player.chronoSlowTimer > 0f) player.chronoSlowTimer = (player.chronoSlowTimer - dt).coerceAtLeast(0f)
        if (player.wingedJumpTimer > 0f) {
            player.wingedJumpTimer = (player.wingedJumpTimer - dt).coerceAtLeast(0f)
            if (player.wingedJumpTimer == 0f && player.equippedPowerUp == com.example.model.PowerUpType.WINGED_JUMP) {
                player.equippedCharges = 0
                player.equippedPowerUp = null
            }
        }
        if (player.jumpBufferTimer > 0f) player.jumpBufferTimer = (player.jumpBufferTimer - dt).coerceAtLeast(0f)

        if (player.isGrounded) {
            player.coyoteTimer = COYOTE_TIME
            if (player.wingedJumpTimer > 0f) {
                player.airJumpsRemaining = 2
            }
        } else {
            player.coyoteTimer = (player.coyoteTimer - dt).coerceAtLeast(0f)
        }

        // Smooth squash & stretch recovery
        val relax = (dt * 12f).coerceIn(0f, 1f)
        player.squashX += (1f - player.squashX) * relax
        player.squashY += (1f - player.squashY) * relax
    }

    fun applyInput(
        player: Player,
        moveDir: Float,
        jumpHeld: Boolean,
        jumpJustPressed: Boolean,
        worldTheme: WorldThemeConfig,
        dt: Float,
        onJump: (Boolean) -> Unit
    ) {
        if (jumpJustPressed) {
            player.jumpBufferTimer = JUMP_BUFFER_TIME
        }

        // Active Sky Dash overrides horizontal/vertical motion
        if (player.dashTimer > 0f) {
            player.dashTimer = (player.dashTimer - dt).coerceAtLeast(0f)
            player.vx = player.dashDir * DASH_SPEED
            player.vy = 0f
            player.animState = PlayerAnimState.DASH
            return
        }

        val slippery = player.onIce || worldTheme.isSlipperyDefault
        val maxSpeed = if (slippery) MAX_ICE_SPEED else MAX_RUN_SPEED
        val accel = if (player.isGrounded) {
            if (slippery) 680f else 2250f
        } else {
            1480f
        }
        val decel = if (player.isGrounded) {
            if (slippery) 290f else 2600f
        } else {
            620f
        }

        if (abs(moveDir) > 0.05f) {
            player.facingRight = moveDir > 0f
            val targetVx = moveDir * maxSpeed
            val delta = targetVx - player.vx
            val step = accel * dt
            player.vx = if (abs(delta) <= step) targetVx else player.vx + kotlin.math.sign(delta) * step
        } else {
            val step = decel * dt
            player.vx = if (abs(player.vx) <= step) 0f else player.vx - kotlin.math.sign(player.vx) * step
        }

        // Jump execution: ground/coyote jump first, then Winged Jump air-jumps
        if (player.jumpBufferTimer > 0f) {
            if (player.coyoteTimer > 0f) {
                player.vy = JUMP_VELOCITY
                player.isGrounded = false
                player.coyoteTimer = 0f
                player.jumpBufferTimer = 0f
                player.squashX = 0.78f
                player.squashY = 1.24f
                onJump(false)
            } else if (player.wingedJumpTimer > 0f && player.airJumpsRemaining > 0) {
                player.vy = DOUBLE_JUMP_VELOCITY
                player.airJumpsRemaining--
                player.jumpBufferTimer = 0f
                player.squashX = 0.76f
                player.squashY = 1.26f
                onJump(true)
            }
        }

        // Variable jump height cut when player releases Jump early
        if (!jumpHeld && player.vy < -240f) {
            player.vy += GRAVITY * 1.4f * dt
        }

        // Gravity (+ Cloud Wings gentle glide when holding Jump while falling)
        val isGliding = jumpHeld && player.vy > 0f && player.wingedJumpTimer > 0f
        player.vy += GRAVITY * (if (isGliding) 0.42f else 1.0f) * dt
        val maxFall = if (isGliding) GLIDE_FALL_SPEED else MAX_FALL_SPEED
        if (player.vy > maxFall) player.vy = maxFall
    }

    fun updateAnimationState(player: Player) {
        player.animState = when {
            player.defeatTimer > 0f -> PlayerAnimState.DEFEAT
            player.victoryTimer > 0f -> PlayerAnimState.VICTORY
            player.hurtTimer > 0f -> PlayerAnimState.DAMAGE
            player.dashTimer > 0f -> PlayerAnimState.DASH
            player.interactAnimTimer > 0f -> PlayerAnimState.INTERACT
            !player.isGrounded && player.vy < -30f -> PlayerAnimState.JUMP
            !player.isGrounded && player.vy >= -30f -> PlayerAnimState.FALL
            player.landAnimTimer > 0f -> PlayerAnimState.LAND
            abs(player.vx) > 220f -> PlayerAnimState.RUN
            abs(player.vx) > 18f -> PlayerAnimState.WALK
            else -> PlayerAnimState.IDLE
        }
    }
}
