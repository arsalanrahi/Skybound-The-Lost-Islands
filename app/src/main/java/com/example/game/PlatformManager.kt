package com.example.game

import com.example.model.MovingPlatformState
import com.example.model.PlatformDef
import com.example.model.PlatformKind
import com.example.model.SwitchState
import kotlin.math.PI
import kotlin.math.sin

class PlatformManager {
    val platforms = mutableListOf<MovingPlatformState>()

    fun load(defs: List<PlatformDef>) {
        platforms.clear()
        defs.forEach { platforms.add(MovingPlatformState(it)) }
    }

    fun update(dt: Float, timeScale: Float, switches: List<SwitchState>) {
        val effDt = dt * timeScale
        for (p in platforms) {
            p.prevX = p.x
            p.prevY = p.y

            when (p.def.kind) {
                PlatformKind.MOVING -> {
                    p.t += effDt * p.def.moveSpeed
                    val factor = (sin(p.t) * 0.5f + 0.5f)
                    p.x = p.def.x + (p.def.moveEndX - p.def.x) * factor
                    p.y = p.def.y + (p.def.moveEndY - p.def.y) * factor
                    p.isSolidNow = true
                    p.alpha = 1f
                }
                PlatformKind.DISAPPEARING -> {
                    p.t += effDt
                    val phase = (p.t + p.def.phaseOffset) % p.def.cycleDuration
                    val ratio = phase / p.def.cycleDuration
                    when {
                        ratio < 0.52f -> {
                            p.isSolidNow = true
                            p.alpha = 1f
                        }
                        ratio < 0.72f -> {
                            // Shimmer warning before fading out
                            p.isSolidNow = true
                            p.alpha = if (((ratio * 30f).toInt() % 2) == 0) 0.45f else 0.92f
                        }
                        else -> {
                            p.isSolidNow = false
                            p.alpha = 0.14f
                        }
                    }
                }
                PlatformKind.HIDDEN -> {
                    val linked = p.def.linkedSwitchId
                    val active = linked != null && switches.any { it.def.id == linked && it.activated }
                    val targetAlpha = if (active) 1f else 0f
                    p.alpha += (targetAlpha - p.alpha) * (dt * 8f).coerceIn(0f, 1f)
                    p.isSolidNow = active
                }
                else -> {
                    p.isSolidNow = true
                    p.alpha = 1f
                }
            }
            p.dx = p.x - p.prevX
            p.dy = p.y - p.prevY
        }
    }
}
