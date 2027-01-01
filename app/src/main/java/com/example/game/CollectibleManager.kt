package com.example.game

import com.example.model.CollectibleDef
import com.example.model.CollectibleKind
import com.example.model.CollectibleState
import com.example.model.PowerUpPickupDef
import com.example.model.PowerUpPickupState
import kotlin.math.hypot

class CollectibleManager {
    val collectibles = mutableListOf<CollectibleState>()
    val powerUps = mutableListOf<PowerUpPickupState>()

    var starsCollected = 0
    var totalStars = 0
    var gemsCollected = 0
    var coinsCollected = 0
    var crystalFragmentCollected = false

    fun load(cDefs: List<CollectibleDef>, pDefs: List<PowerUpPickupDef>) {
        collectibles.clear()
        powerUps.clear()
        cDefs.forEach { collectibles.add(CollectibleState(it)) }
        pDefs.forEach { powerUps.add(PowerUpPickupState(it)) }
        starsCollected = 0
        totalStars = cDefs.count { it.kind == CollectibleKind.STAR }.coerceAtLeast(1)
        gemsCollected = 0
        coinsCollected = 0
        crystalFragmentCollected = false
    }

    fun update(dt: Float, player: Player) {
        // Respawn pickups slowly in boss fights so player always has tactical power-ups
        for (p in powerUps) {
            if (p.collected && p.respawnTimer > 0f) {
                p.respawnTimer -= dt
                if (p.respawnTimer <= 0f) p.collected = false
            }
        }

        // Star Magnet pulls coins, gems & stars gently toward the explorer!
        if (player.magnetTimer > 0f) {
            val px = player.centerX
            val py = player.centerY
            val pullRadius = 250f
            for (c in collectibles) {
                if (c.collected) continue
                if (c.def.kind == CollectibleKind.COIN || c.def.kind == CollectibleKind.GEM || c.def.kind == CollectibleKind.STAR) {
                    val dx = px - c.x
                    val dy = py - c.y
                    val dist = hypot(dx, dy)
                    if (dist < pullRadius && dist > 6f) {
                        val pull = 460f * dt
                        c.x += (dx / dist) * pull
                        c.y += (dy / dist) * pull
                    }
                }
            }
        }
    }
}
