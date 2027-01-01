package com.example.game

import com.example.model.GraphicsQuality
import com.example.model.Particle
import com.example.model.ParticleShape
import com.example.model.WorldId
import kotlin.random.Random

class AnimationController {
    var worldTime: Float = 0f
    val particles = mutableListOf<Particle>()
    private val rng = Random(77)

    private var ambientSpawnTimer = 0f

    fun clear() {
        particles.clear()
        ambientSpawnTimer = 0f
    }

    fun update(dt: Float, worldId: WorldId, cameraX: Float, viewWidth: Float, quality: GraphicsQuality) {
        worldTime += dt

        // Spawn gentle ambient environmental particles per world
        ambientSpawnTimer -= dt
        val spawnInterval = when (quality) {
            GraphicsQuality.HIGH -> 0.14f
            GraphicsQuality.MEDIUM -> 0.28f
            GraphicsQuality.LOW -> 0.65f
        }
        if (ambientSpawnTimer <= 0f && particles.size < (120 * quality.particleMultiplier).toInt()) {
            ambientSpawnTimer = spawnInterval
            val sx = cameraX + rng.nextFloat() * viewWidth
            when (worldId) {
                WorldId.GREEN_FOREST -> {
                    particles.add(
                        Particle(
                            x = sx, y = -10f,
                            vx = -22f - rng.nextFloat() * 25f, vy = 35f + rng.nextFloat() * 30f,
                            size = 5f + rng.nextFloat() * 4f,
                            life = 6f, maxLife = 6f,
                            color = if (rng.nextBoolean()) 0xFF7BE84A else 0xFFFFE066,
                            gravity = 0f, shape = ParticleShape.LEAF
                        )
                    )
                }
                WorldId.FROZEN_KINGDOM -> {
                    particles.add(
                        Particle(
                            x = sx, y = -8f,
                            vx = -18f + rng.nextFloat() * 36f, vy = 65f + rng.nextFloat() * 45f,
                            size = 3.5f + rng.nextFloat() * 3.5f,
                            life = 5.5f, maxLife = 5.5f,
                            color = 0xFFEAF9FF, gravity = 0f, shape = ParticleShape.SNOW
                        )
                    )
                }
                WorldId.LOST_DESERT -> {
                    particles.add(
                        Particle(
                            x = cameraX + viewWidth + 12f, y = rng.nextFloat() * 600f,
                            vx = -(150f + rng.nextFloat() * 110f), vy = 10f + rng.nextFloat() * 20f,
                            size = 3f + rng.nextFloat() * 3f,
                            life = 3.5f, maxLife = 3.5f,
                            color = 0xFFFFE082, gravity = 0f, shape = ParticleShape.CIRCLE
                        )
                    )
                }
                WorldId.CRYSTAL_CAVES -> {
                    particles.add(
                        Particle(
                            x = sx, y = 610f,
                            vx = (rng.nextFloat() - 0.5f) * 24f, vy = -(30f + rng.nextFloat() * 40f),
                            size = 4f + rng.nextFloat() * 4f,
                            life = 5f, maxLife = 5f,
                            color = if (rng.nextBoolean()) 0xFF28F0FF else 0xFFE040FB,
                            gravity = 0f, shape = ParticleShape.SPARK
                        )
                    )
                }
                WorldId.SKY_KINGDOM -> {
                    particles.add(
                        Particle(
                            x = sx, y = rng.nextFloat() * 520f,
                            vx = 14f + rng.nextFloat() * 20f, vy = -18f - rng.nextFloat() * 20f,
                            size = 4f + rng.nextFloat() * 4f,
                            life = 3.8f, maxLife = 3.8f,
                            color = 0xFFFFF176, gravity = 0f, shape = ParticleShape.STAR
                        )
                    )
                }
            }
        }

        // Update particles
        val iter = particles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.life -= dt
            if (p.life <= 0f) {
                iter.remove()
                continue
            }
            p.vy += p.gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
        }
    }

    fun burst(
        x: Float,
        y: Float,
        count: Int,
        color: Long,
        speed: Float = 160f,
        shape: ParticleShape = ParticleShape.CIRCLE,
        gravity: Float = 320f,
        quality: GraphicsQuality = GraphicsQuality.HIGH
    ) {
        val scaledCount = (count * quality.particleMultiplier).toInt().coerceAtLeast(3)
        repeat(scaledCount) {
            val angle = rng.nextFloat() * 6.28318f
            val mag = speed * (0.35f + rng.nextFloat() * 0.75f)
            particles.add(
                Particle(
                    x = x, y = y,
                    vx = kotlin.math.cos(angle) * mag,
                    vy = kotlin.math.sin(angle) * mag - 60f,
                    size = 4f + rng.nextFloat() * 5f,
                    life = 0.45f + rng.nextFloat() * 0.45f,
                    maxLife = 0.9f,
                    color = color,
                    gravity = gravity,
                    shape = shape
                )
            )
        }
    }
}
