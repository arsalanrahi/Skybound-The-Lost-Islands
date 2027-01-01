package com.example.game

import kotlin.math.sin

class CameraController {
    var x: Float = 0f
    var y: Float = 0f
    var shakeTimer: Float = 0f
    var shakeIntensity: Float = 0f
    var shakeOffsetX: Float = 0f
    var shakeOffsetY: Float = 0f

    fun snapTo(player: Player, viewWidth: Float, worldWidth: Float) {
        val targetX = player.centerX - viewWidth * 0.36f
        x = targetX.coerceIn(0f, (worldWidth - viewWidth).coerceAtLeast(0f))
        y = 0f
    }

    fun update(player: Player, viewWidth: Float, worldWidth: Float, dt: Float) {
        val lookAhead = if (player.facingRight) viewWidth * 0.08f else -viewWidth * 0.05f
        val targetX = (player.centerX - viewWidth * 0.38f + lookAhead)
            .coerceIn(0f, (worldWidth - viewWidth).coerceAtLeast(0f))

        val smooth = (dt * 7.2f).coerceIn(0f, 1f)
        x += (targetX - x) * smooth

        if (shakeTimer > 0f) {
            shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
            val decay = (shakeTimer * 6f).coerceIn(0f, 1f)
            shakeOffsetX = sin(shakeTimer * 85f) * shakeIntensity * decay
            shakeOffsetY = sin(shakeTimer * 112f + 1.3f) * shakeIntensity * 0.7f * decay
        } else {
            shakeOffsetX = 0f
            shakeOffsetY = 0f
        }
    }

    fun shake(intensity: Float = 7f, duration: Float = 0.22f) {
        shakeIntensity = maxOf(shakeIntensity, intensity)
        shakeTimer = maxOf(shakeTimer, duration)
    }
}
