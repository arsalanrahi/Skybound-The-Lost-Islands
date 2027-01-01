package com.example.game

import com.example.model.*
import kotlin.math.abs

class CollisionSystem {

    fun moveAndCollidePlayer(
        player: Player,
        platforms: List<MovingPlatformState>,
        doors: List<DoorState>,
        crates: List<CrateState>,
        worldWidth: Float,
        dt: Float,
        onLand: () -> Unit
    ) {
        player.wasGrounded = player.isGrounded
        val prevGroundId = player.currentGroundPlatformId

        // Carry player smoothly if standing on a moving platform
        if (player.isGrounded && prevGroundId != null) {
            val groundPlat = platforms.firstOrNull { it.def.id == prevGroundId && it.isSolidNow }
            if (groundPlat != null) {
                player.x += groundPlat.dx
                player.y += groundPlat.dy
            }
        }

        // 1. Horizontal movement & collision
        player.x += player.vx * dt
        // Clamp to level boundaries
        if (player.x < 8f) {
            player.x = 8f
            player.vx = 0f
        } else if (player.right > worldWidth - 8f) {
            player.x = worldWidth - 8f - player.width
            player.vx = 0f
        }

        // Solid platform sides (skip one-way and bridge thin ledges for smooth jumping)
        for (p in platforms) {
            if (!p.isSolidNow || p.def.kind == PlatformKind.ONE_WAY || p.def.kind == PlatformKind.HIDDEN) continue
            if (aabbOverlap(player.x, player.y + 4f, player.width, player.height - 8f, p.x, p.y, p.def.width, p.def.height)) {
                if (player.vx > 0f && player.right - player.vx * dt <= p.x + 12f) {
                    player.x = p.x - player.width
                    player.vx = 0f
                } else if (player.vx < 0f && player.x - player.vx * dt >= p.x + p.def.width - 12f) {
                    player.x = p.x + p.def.width
                    player.vx = 0f
                }
            }
        }

        // Closed doors act as solid walls
        for (d in doors) {
            if (d.isOpen || d.openProgress > 0.65f) continue
            if (aabbOverlap(player.x, player.y, player.width, player.height, d.def.x, d.def.y, d.def.width, d.def.height)) {
                if (player.vx >= 0f && player.centerX < d.def.x + d.def.width * 0.5f) {
                    player.x = d.def.x - player.width
                    player.vx = 0f
                } else {
                    player.x = d.def.x + d.def.width
                    player.vx = 0f
                }
            }
        }

        // Pushable crates
        for (cr in crates) {
            if (aabbOverlap(player.x, player.y + 6f, player.width, player.height - 10f, cr.x, cr.y, cr.def.size, cr.def.size)) {
                val pushSpeed = 125f
                if (player.vx > 0f && player.centerX < cr.x + cr.def.size * 0.5f) {
                    cr.vx = pushSpeed
                    cr.x = player.right
                } else if (player.vx < 0f && player.centerX > cr.x + cr.def.size * 0.5f) {
                    cr.vx = -pushSpeed
                    cr.x = player.x - cr.def.size
                }
            }
        }

        // 2. Vertical movement & collision
        val prevBottom = player.bottom
        player.y += player.vy * dt
        player.isGrounded = false
        player.onIce = false
        player.currentGroundPlatformId = null

        for (p in platforms) {
            if (!p.isSolidNow) continue
            val isOneWay = p.def.kind == PlatformKind.ONE_WAY || p.def.kind == PlatformKind.BRIDGE || p.def.kind == PlatformKind.HIDDEN || p.def.kind == PlatformKind.DISAPPEARING

            if (player.right > p.x + 2f && player.x < p.x + p.def.width - 2f) {
                // Landing on top
                if (player.vy >= 0f && player.bottom >= p.y && prevBottom <= p.y + 22f + abs(p.dy)) {
                    player.y = p.y - player.height
                    player.vy = 0f
                    player.isGrounded = true
                    player.onIce = (p.def.kind == PlatformKind.ICE)
                    player.currentGroundPlatformId = p.def.id
                } else if (!isOneWay && player.vy < 0f && player.y <= p.y + p.def.height && player.y - player.vy * dt >= p.y + p.def.height - 20f) {
                    // Bump head on solid ceiling
                    player.y = p.y + p.def.height
                    player.vy = 0f
                }
            }
        }

        // Standing on wooden crates
        for (cr in crates) {
            if (player.right > cr.x + 3f && player.x < cr.x + cr.def.size - 3f) {
                if (player.vy >= 0f && player.bottom >= cr.y && prevBottom <= cr.y + 20f) {
                    player.y = cr.y - player.height
                    player.vy = 0f
                    player.isGrounded = true
                }
            }
        }

        if (!player.wasGrounded && player.isGrounded) {
            player.landAnimTimer = 0.14f
            player.squashX = 1.22f
            player.squashY = 0.80f
            onLand()
        }
    }

    fun aabbOverlap(
        ax: Float, ay: Float, aw: Float, ah: Float,
        bx: Float, by: Float, bw: Float, bh: Float
    ): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }
}
