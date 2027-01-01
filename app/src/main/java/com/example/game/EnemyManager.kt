package com.example.game

import com.example.model.EnemyDef
import com.example.model.EnemyKind
import com.example.model.EnemyState
import com.example.model.Projectile
import kotlin.math.abs
import kotlin.math.sin

class EnemyManager {
    val enemies = mutableListOf<EnemyState>()

    fun load(defs: List<EnemyDef>) {
        enemies.clear()
        defs.forEach { enemies.add(EnemyState(it)) }
    }

    fun update(
        dt: Float,
        timeScale: Float,
        player: Player,
        projectiles: MutableList<Projectile>,
        onBossAttack: () -> Unit
    ) {
        val effDt = dt * timeScale
        for (e in enemies) {
            e.animTime += effDt
            if (e.hurtFlash > 0f) e.hurtFlash = (e.hurtFlash - dt).coerceAtLeast(0f)

            if (!e.alive) {
                if (e.defeatTimer > 0f) e.defeatTimer = (e.defeatTimer - dt).coerceAtLeast(0f)
                continue
            }

            if (e.def.kind == EnemyKind.BOSS_WARDEN) {
                updateBoss(e, effDt, player, projectiles, onBossAttack)
                continue
            }

            // Patrol movement
            e.x += e.vx * effDt
            if (e.x <= e.def.patrolMinX) {
                e.x = e.def.patrolMinX
                e.vx = abs(e.def.speed)
                e.facingRight = true
            } else if (e.x >= e.def.patrolMaxX) {
                e.x = e.def.patrolMaxX
                e.vx = -abs(e.def.speed)
                e.facingRight = false
            }

            if (e.def.kind == EnemyKind.FLYER) {
                e.y = e.baseY + sin(e.animTime * 3.1f) * e.def.amplitudeY
            }
        }
    }

    private fun updateBoss(
        e: EnemyState,
        dt: Float,
        player: Player,
        projectiles: MutableList<Projectile>,
        onBossAttack: () -> Unit
    ) {
        val rageMultiplier = if (e.hp <= e.def.maxHp / 2) 1.38f else 1.0f
        e.x += e.vx * rageMultiplier * dt
        if (e.x <= e.def.patrolMinX) {
            e.x = e.def.patrolMinX
            e.vx = abs(e.def.speed)
        } else if (e.x >= e.def.patrolMaxX) {
            e.x = e.def.patrolMaxX
            e.vx = -abs(e.def.speed)
        }
        e.facingRight = player.centerX >= (e.x + e.width * 0.5f)
        // Gentle hover bob
        e.y = e.baseY + sin(e.animTime * 2.4f) * 28f

        e.attackCooldown -= dt * rageMultiplier
        if (e.attackCooldown <= 0f && abs(player.centerX - (e.x + e.width * 0.5f)) < 760f) {
            e.attackCooldown = 2.35f
            val dirX = if (player.centerX >= e.x + e.width * 0.5f) 1f else -1f
            val spawnX = e.x + e.width * 0.5f + dirX * 42f
            val spawnY = e.y + e.height * 0.45f
            projectiles.add(
                Projectile(
                    x = spawnX,
                    y = spawnY,
                    vx = dirX * 290f,
                    vy = -40f,
                    radius = 14f,
                    fromPlayer = false,
                    life = 3.2f,
                    bouncesLeft = 0,
                    color = 0xFFFF3D00
                )
            )
            if (e.hp <= e.def.maxHp / 2) {
                projectiles.add(
                    Projectile(
                        x = spawnX,
                        y = spawnY - 24f,
                        vx = dirX * 240f,
                        vy = -120f,
                        radius = 12f,
                        fromPlayer = false,
                        life = 3.0f,
                        bouncesLeft = 0,
                        color = 0xFFE040FB
                    )
                )
            }
            onBossAttack()
        }
    }

    fun activeBoss(): EnemyState? = enemies.firstOrNull { it.def.kind == EnemyKind.BOSS_WARDEN && it.alive }

    fun bossDefeated(): Boolean {
        val boss = enemies.firstOrNull { it.def.kind == EnemyKind.BOSS_WARDEN } ?: return true
        return !boss.alive
    }
}
