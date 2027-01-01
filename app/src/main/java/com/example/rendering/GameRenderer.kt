package com.example.rendering

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.WorldManager
import com.example.data.WorldThemeConfig
import com.example.game.GameEngine
import com.example.model.*
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

object GameRenderer {

    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun render(
        drawScope: DrawScope,
        engine: GameEngine,
        backdropBitmap: ImageBitmap? = null
    ) = with(drawScope) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@with

        // Fit vertical world height (640f) cleanly across landscape screen height
        val scale = h / engine.viewHeight
        engine.viewWidth = w / scale

        val level = engine.currentLevel
        val theme = WorldManager.config(level.worldId)
        val time = engine.animations.worldTime

        // 1. Rich Painted Parallax Fantasy Sky & Backdrop
        drawWorldBackdrop(
            theme = theme,
            time = time,
            cameraX = engine.camera.x,
            quality = engine.graphicsQuality,
            w = w,
            h = h,
            showCastle = true,
            backdropBitmap = backdropBitmap,
            worldId = level.worldId
        )

        // Subtle Chrono Slow tint overlay
        if (engine.player.chronoSlowTimer > 0f) {
            drawRect(color = Color(0x1E9C27B0))
        }

        // 2. Camera-space world rendering
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(
                left = -engine.camera.x + engine.camera.shakeOffsetX,
                top = -engine.camera.y + engine.camera.shakeOffsetY
            )
        }) {
            val viewLeft = engine.camera.x - 160f
            val viewRight = engine.camera.x + engine.viewWidth + 160f

            // Waterfalls behind platforms
            for (p in engine.platforms.platforms) {
                if (p.def.hasWaterfall && p.x + p.def.width > viewLeft && p.x < viewRight) {
                    drawWaterfall(p.x + p.def.width * 0.45f, p.y + 30f, 54f, 420f, time, level.worldId)
                }
            }

            // Decorative props
            for (d in level.decor) {
                if (d.x > viewLeft - 80f && d.x < viewRight + 80f) {
                    drawDecorProp(d, time, level.worldId)
                }
            }

            // Platforms
            for (p in engine.platforms.platforms) {
                if (p.x + p.def.width < viewLeft || p.x > viewRight) continue
                if (p.alpha <= 0.03f) continue
                drawPlatform(p, theme, time, level.worldId)
            }

            // Checkpoints
            for (cp in engine.puzzles.checkpoints) {
                drawCheckpoint(cp, time)
            }

            // Switches
            for (sw in engine.puzzles.switches) {
                drawSwitch(sw, time)
            }

            // Doors
            for (door in engine.puzzles.doors) {
                drawDoor(door)
            }

            // Sky Portal (Goal!)
            drawSkyPortal(
                level.portalX,
                level.portalY,
                time,
                locked = (level.isBossLevel && !engine.enemies.bossDefeated()) ||
                        (level.hasCrystalFragment && !engine.collectibles.crystalFragmentCollected)
            )

            // Crates
            for (cr in engine.puzzles.crates) {
                drawCrate(cr)
            }

            // Hazards
            for (hz in engine.hazardsState) {
                if (hz.x + hz.def.width < viewLeft || hz.x > viewRight) continue
                drawHazard(hz, theme)
            }

            // Collectibles
            for (c in engine.collectibles.collectibles) {
                if (c.collected || c.x < viewLeft || c.x > viewRight) continue
                drawCollectible(c, time)
            }

            // Power-Up pickups
            for (pu in engine.collectibles.powerUps) {
                if (pu.collected || pu.def.x < viewLeft || pu.def.x > viewRight) continue
                drawPowerUpPickup(pu, time)
            }

            // Enemies & Boss
            for (e in engine.enemies.enemies) {
                if (!e.alive && e.defeatTimer <= 0f) continue
                if (e.x + e.width < viewLeft || e.x > viewRight) continue
                drawEnemy(e, time)
            }

            // Explorer Player
            CharacterRenderer.drawInGamePlayer(this, engine.player, engine.currentSkin)

            // Projectiles
            for (pr in engine.projectiles) {
                drawCircle(Color(pr.color).copy(alpha = 0.45f), pr.radius * 1.45f, Offset(pr.x, pr.y))
                drawCircle(Color(pr.color), pr.radius, Offset(pr.x, pr.y))
                drawCircle(Color(0xFFFFF59D), pr.radius * 0.48f, Offset(pr.x - 2f, pr.y - 2f))
            }

            // World Particles
            drawParticles(engine.animations.particles)

            // Floating text popups
            for (pop in engine.popups) {
                val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
                popupPaint.textSize = 20f
                popupPaint.color = android.graphics.Color.argb((alpha * 255).toInt(), 15, 25, 50)
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x + 2f, pop.y + 2f, popupPaint)
                val baseColor = Color(pop.color)
                popupPaint.color = android.graphics.Color.argb(
                    (alpha * 255).toInt(),
                    (baseColor.red * 255).toInt(),
                    (baseColor.green * 255).toInt(),
                    (baseColor.blue * 255).toInt()
                )
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x, pop.y, popupPaint)
            }
        }

        // 3. Soft foreground atmospheric depth motes (keeps gameplay crystal clear while adding magic!)
        if (engine.graphicsQuality != GraphicsQuality.LOW) {
            drawAmbientAtmosphere(level.worldId, time, engine.camera.x, w, h)
        }
    }

    /**
     * Reusable parallax fantasy sky backdrop (also used for Menus, World Select, Story Ending!).
     */
    fun DrawScope.drawWorldBackdrop(
        theme: WorldThemeConfig,
        time: Float,
        cameraX: Float,
        quality: GraphicsQuality,
        w: Float,
        h: Float,
        showCastle: Boolean = true,
        backdropBitmap: ImageBitmap? = null,
        worldId: WorldId? = null
    ) {
        // Base sky gradient (visible behind artwork edges & fallback)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(theme.skyTop), Color(theme.skyMid), Color(theme.skyBottom))
            ),
            size = Size(w, h)
        )

        if (backdropBitmap != null && backdropBitmap.width > 0 && backdropBitmap.height > 0) {
            // Seamless mirrored-tile parallax painted landscape matching World Select art quality!
            val aspect = backdropBitmap.width.toFloat() / backdropBitmap.height.toFloat()
            val tileH = h * 1.06f
            val tileW = (tileH * aspect).coerceAtLeast(w * 0.72f)
            val scrollX = (cameraX * 0.12f) % (tileW * 2f)
            val startTile = if (scrollX < 0f) -2 else -1
            val tilesNeeded = ceil((w + tileW * 2f) / tileW).toInt() + 1
            val srcSize = IntSize(backdropBitmap.width, backdropBitmap.height)
            val dstY = (-h * 0.03f).toInt()
            val dstSize = IntSize(tileW.toInt() + 2, tileH.toInt())

            for (i in startTile..(startTile + tilesNeeded)) {
                val tx = i * tileW - scrollX
                if (tx + tileW < -4f || tx > w + 4f) continue
                val mirrored = ((i % 2) + 2) % 2 == 1
                if (mirrored) {
                    withTransform({
                        translate(left = tx + tileW, top = 0f)
                        scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                    }) {
                        drawImage(
                            image = backdropBitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize = srcSize,
                            dstOffset = IntOffset(0, dstY),
                            dstSize = dstSize,
                            alpha = 0.92f
                        )
                    }
                } else {
                    drawImage(
                        image = backdropBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = srcSize,
                        dstOffset = IntOffset(tx.toInt(), dstY),
                        dstSize = dstSize,
                        alpha = 0.92f
                    )
                }
            }

            // Soft atmospheric veil so foreground platforms, enemies & hero pop crisply!
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(theme.skyTop).copy(alpha = 0.18f),
                        0.45f to Color(theme.skyMid).copy(alpha = 0.10f),
                        0.82f to Color(theme.skyBottom).copy(alpha = 0.24f),
                        1.0f to Color(theme.skyBottom).copy(alpha = 0.42f)
                    )
                ),
                size = Size(w, h)
            )
        } else {
            // Procedural fallback when no bitmap is supplied
            val sunX = w * 0.72f
            val sunY = h * 0.24f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x88FFFFFF), Color(0x28FFF59D), Color.Transparent),
                    center = Offset(sunX, sunY),
                    radius = h * 0.55f
                ),
                radius = h * 0.55f,
                center = Offset(sunX, sunY)
            )
            val islandParallax = cameraX * 0.14f
            for (i in 0 until 3) {
                val ix = ((i * w * 0.45f - islandParallax + w * 0.15f) % (w * 1.45f)) - w * 0.15f
                val iy = h * (0.50f + (i % 2) * 0.08f) + sin(time * 0.8f + i) * 6f
                val iw = h * 0.34f
                drawDistantFloatingIsland(ix, iy, iw, theme, hasCastle = showCastle && i == 1)
            }
            val mPath = Path().apply {
                moveTo(0f, h)
                val step = w / 6f
                for (i in 0..6) {
                    val mx = i * step
                    val my = h * 0.78f + sin((i + cameraX * 0.0005f) * 1.3f) * h * 0.08f
                    lineTo(mx, my)
                }
                lineTo(w, h)
                close()
            }
            drawPath(mPath, Color(theme.mountainFar).copy(alpha = 0.50f))
            val nPath = Path().apply {
                moveTo(0f, h)
                val step = w / 7f
                for (i in 0..7) {
                    val mx = i * step
                    val my = h * 0.87f + cos((i + cameraX * 0.0009f) * 1.6f) * h * 0.06f
                    lineTo(mx, my)
                }
                lineTo(w, h)
                close()
            }
            drawPath(nPath, Color(theme.mountainNear).copy(alpha = 0.55f))
        }

        // Soft drifting diagonal volumetric light rays across all worlds
        if (quality != GraphicsQuality.LOW) {
            val rayColor = when (worldId) {
                WorldId.CRYSTAL_CAVES -> Color(0x1480F5FF)
                WorldId.FROZEN_KINGDOM -> Color(0x16E1F5FE)
                WorldId.LOST_DESERT -> Color(0x18FFE082)
                else -> Color(0x15FFF59D)
            }
            val sway = sin(time * 0.42f) * w * 0.025f
            for (rIdx in 0..2) {
                val topX = w * (0.14f + rIdx * 0.30f) + sway * (rIdx + 1) * 0.35f
                val rayW = w * (0.09f + (rIdx % 2) * 0.05f)
                val ray = Path().apply {
                    moveTo(topX, 0f)
                    lineTo(topX + rayW, 0f)
                    lineTo(topX + rayW + h * 0.34f, h)
                    lineTo(topX + h * 0.14f, h)
                    close()
                }
                drawPath(ray, Brush.verticalGradient(listOf(rayColor, Color.Transparent)))
            }
        }

        // Translucent high-altitude clouds drifting gently across the sky
        val cloudParallax = cameraX * 0.08f
        val cloudCount = if (quality == GraphicsQuality.LOW) 3 else 5
        val cloudAlpha = if (backdropBitmap != null) 0.28f else 0.88f
        for (i in 0 until cloudCount) {
            val span = w + 320f
            val rawX = (i * w * 0.30f - cloudParallax + time * (7f + i % 3 * 3f)) % span
            val baseX = (if (rawX < 0f) rawX + span else rawX) - 160f
            val cy = h * (0.11f + (i % 3) * 0.11f)
            val cw = 118f + (i % 3) * 44f
            drawFluffyCloud(baseX, cy, cw, Color(theme.cloudColor).copy(alpha = cloudAlpha))
        }
    }

    private fun DrawScope.drawAmbientAtmosphere(
        worldId: WorldId,
        time: Float,
        cameraX: Float,
        w: Float,
        h: Float
    ) {
        val count = 14
        val colorA = when (worldId) {
            WorldId.GREEN_FOREST -> Color(0xFFFFF176)
            WorldId.FROZEN_KINGDOM -> Color(0xFFFFFFFF)
            WorldId.LOST_DESERT -> Color(0xFFFFD54F)
            WorldId.CRYSTAL_CAVES -> Color(0xFF40F2FF)
            WorldId.SKY_KINGDOM -> Color(0xFFFFF59D)
        }
        val colorB = when (worldId) {
            WorldId.GREEN_FOREST -> Color(0xFF9EFF80)
            WorldId.FROZEN_KINGDOM -> Color(0xFF81D4FA)
            WorldId.LOST_DESERT -> Color(0xFFFFB74D)
            WorldId.CRYSTAL_CAVES -> Color(0xFFEA80FC)
            WorldId.SKY_KINGDOM -> Color(0xFF80F4FF)
        }
        for (i in 0 until count) {
            val seed = i * 3.17f
            val parallax = cameraX * (0.18f + (i % 3) * 0.08f)
            val px = (((seed * 97f - parallax + sin(time * 0.6f + seed) * 24f) % w) + w) % w
            val fallDir = if (worldId == WorldId.FROZEN_KINGDOM) 1f else -1f
            val py = (((seed * 61f + time * (16f + (i % 4) * 5f) * fallDir) % h) + h) % h
            val pulse = 0.3f + 0.7f * ((sin(time * 2.2f + seed * 2f) + 1f) * 0.5f)
            val r = 2.0f + (i % 3) * 1.1f
            val c = if (i % 2 == 0) colorA else colorB
            drawCircle(c.copy(alpha = 0.16f * pulse), r * 2.7f, Offset(px, py))
            drawCircle(c.copy(alpha = 0.55f * pulse), r, Offset(px, py))
        }
    }

    fun DrawScope.drawFluffyCloud(x: Float, y: Float, width: Float, color: Color) {
        val h = width * 0.34f
        drawRoundRect(color, Offset(x, y), Size(width, h), CornerRadius(h * 0.5f))
        drawCircle(color, h * 0.65f, Offset(x + width * 0.28f, y))
        drawCircle(color, h * 0.82f, Offset(x + width * 0.54f, y - h * 0.16f))
        drawCircle(color, h * 0.58f, Offset(x + width * 0.76f, y + h * 0.04f))
    }

    private fun DrawScope.drawDistantFloatingIsland(
        x: Float,
        y: Float,
        width: Float,
        theme: WorldThemeConfig,
        hasCastle: Boolean
    ) {
        // Tapered rock belly
        val rock = Path().apply {
            moveTo(x, y)
            lineTo(x + width, y)
            lineTo(x + width * 0.76f, y + width * 0.42f)
            lineTo(x + width * 0.52f, y + width * 0.64f)
            lineTo(x + width * 0.24f, y + width * 0.40f)
            close()
        }
        drawPath(rock, Color(theme.mountainNear).copy(alpha = 0.72f))
        // Cap
        drawRoundRect(
            color = Color(theme.platformTop).copy(alpha = 0.82f),
            topLeft = Offset(x - 4f, y - 8f),
            size = Size(width + 8f, 18f),
            cornerRadius = CornerRadius(9f)
        )
        // Tiny waterfall ribbon
        drawRect(
            color = Color(0x8878E5FF),
            topLeft = Offset(x + width * 0.46f, y + 6f),
            size = Size(width * 0.09f, width * 0.85f)
        )

        if (hasCastle) {
            val cw = width * 0.62f
            val cx = x + (width - cw) * 0.5f
            val bodyCol = Color(0xFFE3F2FD).copy(alpha = 0.86f)
            val roofCol = Color(0xFF42A5F5).copy(alpha = 0.90f)
            // Keep
            drawRect(bodyCol, Offset(cx + cw * 0.25f, y - cw * 0.55f), Size(cw * 0.5f, cw * 0.52f))
            // Side towers
            drawRect(bodyCol, Offset(cx, y - cw * 0.48f), Size(cw * 0.24f, cw * 0.46f))
            drawRect(bodyCol, Offset(cx + cw * 0.76f, y - cw * 0.48f), Size(cw * 0.24f, cw * 0.46f))
            // Roofs
            for (rx in listOf(cx + cw * 0.12f, cx + cw * 0.5f, cx + cw * 0.88f)) {
                val roofH = if (rx == cx + cw * 0.5f) cw * 0.45f else cw * 0.28f
                val roofBaseY = if (rx == cx + cw * 0.5f) y - cw * 0.55f else y - cw * 0.48f
                val rw = if (rx == cx + cw * 0.5f) cw * 0.30f else cw * 0.16f
                val roof = Path().apply {
                    moveTo(rx - rw, roofBaseY)
                    lineTo(rx, roofBaseY - roofH)
                    lineTo(rx + rw, roofBaseY)
                    close()
                }
                drawPath(roof, roofCol)
            }
            // Glowing crystal spire gem
            drawCircle(Color(0xFF28F0FF), width * 0.045f, Offset(cx + cw * 0.5f, y - cw * 1.05f))
        }
    }

    private fun DrawScope.drawWaterfall(x: Float, y: Float, width: Float, height: Float, time: Float, worldId: WorldId) {
        val waterColor = when (worldId) {
            WorldId.CRYSTAL_CAVES -> Color(0xBBBA68C8)
            WorldId.FROZEN_KINGDOM -> Color(0xCCB3E5FC)
            else -> Color(0xBB29B6F6)
        }
        val foamColor = Color(0xEEFFFFFF)
        // Outer soft spray glow
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, waterColor.copy(alpha = 0.35f), Color.Transparent),
                startX = x - 12f,
                endX = x + width + 12f
            ),
            topLeft = Offset(x - 12f, y),
            size = Size(width + 24f, height)
        )
        // Main water sheet
        drawRect(
            brush = Brush.verticalGradient(listOf(foamColor, waterColor, Color(0x33FFFFFF))),
            topLeft = Offset(x, y),
            size = Size(width, height)
        )
        // Top foaming spill lip
        drawOval(foamColor, Offset(x - 6f, y - 6f), Size(width + 12f, 16f))
        // Animated rushing streaks
        for (i in 0..4) {
            val sx = x + width * (0.14f + i * 0.18f)
            val offset = ((time * (165f + (i % 2) * 35f) + i * 68f) % height)
            drawLine(
                color = Color(0xBBFFFFFF),
                start = Offset(sx, y + offset),
                end = Offset(sx, (y + offset + 56f).coerceAtMost(y + height)),
                strokeWidth = 3.8f,
                cap = StrokeCap.Round
            )
        }
        // Misty cloud plumes swirling at the bottom
        val mistPulse = sin(time * 3.5f) * 5f
        drawCircle(Color(0x55FFFFFF), width * 0.56f + mistPulse, Offset(x + width * 0.25f, y + height - 8f))
        drawCircle(Color(0x66E1F5FE), width * 0.62f - mistPulse, Offset(x + width * 0.72f, y + height - 4f))
    }

    private fun DrawScope.drawPlatform(p: MovingPlatformState, theme: WorldThemeConfig, time: Float, worldId: WorldId) {
        val x = p.x
        val y = p.y
        val w = p.def.width
        val h = p.def.height
        val a = p.alpha.coerceIn(0f, 1f)
        val outline = Color(theme.platformOutline).copy(alpha = a)

        if (p.def.kind == PlatformKind.BRIDGE) {
            // Roped suspension bridge with individual beveled planks & posts
            val plankCount = (w / 24f).toInt().coerceAtLeast(3)
            val pw = w / plankCount
            // Soft underside shadow
            drawRoundRect(Color(0x44000000).copy(alpha = 0.25f * a), Offset(x + 2f, y + 8f), Size(w - 4f, h * 0.74f), CornerRadius(6f))
            // Rope cable
            drawLine(Color(0xFF6D4C2D).copy(alpha = a), Offset(x, y + 10f), Offset(x + w, y + 10f), strokeWidth = 4f)
            for (i in 0 until plankCount) {
                val px = x + i * pw + 1f
                val shade = if (i % 2 == 0) Color(0xFF9C6231) else Color(0xFF875227)
                drawRoundRect(shade.copy(alpha = a), Offset(px, y), Size((pw - 2f).coerceAtLeast(4f), h * 0.68f), CornerRadius(4f))
                drawRect(Color(0xFFD69A5C).copy(alpha = 0.8f * a), Offset(px + 2f, y + 2f), Size((pw - 6f).coerceAtLeast(2f), 5f))
                drawCircle(Color(0xFF3E2723).copy(alpha = a), 2f, Offset(px + pw * 0.5f, y + h * 0.42f))
                drawRoundRect(outline, Offset(px, y), Size((pw - 2f).coerceAtLeast(4f), h * 0.68f), CornerRadius(4f), style = Stroke(2f))
            }
            return
        }

        if (p.def.kind == PlatformKind.DISAPPEARING || p.def.kind == PlatformKind.HIDDEN) {
            val glowCol = if (p.def.kind == PlatformKind.HIDDEN) Color(0xFF4CFF88) else Color(0xFF40EAFF)
            val pulse = 0.75f + 0.25f * sin(time * 5.2f)
            drawRoundRect(
                color = glowCol.copy(alpha = a * 0.40f * pulse),
                topLeft = Offset(x - 6f, y - 6f),
                size = Size(w + 12f, h + 12f),
                cornerRadius = CornerRadius(14f)
            )
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = a), glowCol.copy(alpha = a * 0.88f))),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(10f)
            )
            // Inner glowing rune diamonds
            val count = (w / 34f).toInt().coerceAtLeast(1)
            for (i in 0 until count) {
                val rx = x + (i + 0.5f) * (w / count)
                val ry = y + h * 0.5f
                val d = Path().apply {
                    moveTo(rx, ry - 6f)
                    lineTo(rx + 6f, ry)
                    lineTo(rx, ry + 6f)
                    lineTo(rx - 6f, ry)
                    close()
                }
                drawPath(d, Color.White.copy(alpha = a * 0.85f))
            }
            drawRoundRect(
                color = Color.White.copy(alpha = a),
                topLeft = Offset(x, y),
                size = Size(w, h),
                cornerRadius = CornerRadius(10f),
                style = Stroke(2.6f)
            )
            return
        }

        // Soft floating cliff drop shadow for grounded depth
        drawRoundRect(
            color = Color(0x38050D22).copy(alpha = 0.28f * a),
            topLeft = Offset(x + 4f, y + 10f),
            size = Size(w, h + 4f),
            cornerRadius = CornerRadius(16f)
        )

        // Hanging world-specific underside accents (vines / icicles / crystal shards)
        val hangStep = 58f
        var hx = x + 22f
        while (hx < x + w - 22f) {
            when (worldId) {
                WorldId.GREEN_FOREST -> {
                    val vLen = 14f + ((hx.toInt() % 3) * 7f)
                    val sway = sin(time * 2.3f + hx * 0.05f) * 2.5f
                    drawLine(
                        color = Color(0xFF2E7D32).copy(alpha = a * 0.88f),
                        start = Offset(hx, y + h - 2f),
                        end = Offset(hx + sway, y + h + vLen),
                        strokeWidth = 3.2f,
                        cap = StrokeCap.Round
                    )
                    drawCircle(Color(0xFF66BB6A).copy(alpha = a), 3.6f, Offset(hx + sway, y + h + vLen))
                }
                WorldId.FROZEN_KINGDOM -> {
                    val icLen = 16f + ((hx.toInt() % 3) * 6f)
                    val ic = Path().apply {
                        moveTo(hx - 6f, y + h - 2f)
                        lineTo(hx, y + h + icLen)
                        lineTo(hx + 6f, y + h - 2f)
                        close()
                    }
                    drawPath(ic, Color(0xFFB3E5FC).copy(alpha = a * 0.90f))
                    drawPath(ic, Color.White.copy(alpha = a * 0.85f), style = Stroke(1.4f))
                }
                WorldId.CRYSTAL_CAVES -> {
                    val shLen = 14f + ((hx.toInt() % 2) * 8f)
                    val sh = Path().apply {
                        moveTo(hx - 5f, y + h - 2f)
                        lineTo(hx + 1f, y + h + shLen)
                        lineTo(hx + 6f, y + h - 2f)
                        close()
                    }
                    drawPath(sh, Color(0xFFEA80FC).copy(alpha = a * 0.85f))
                }
                else -> Unit
            }
            hx += hangStep
        }

        // Earth/rock/ice/sand body with rich beveled stone strata
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(theme.platformBody).copy(alpha = a),
                    Color(theme.platformBodyDark).copy(alpha = a)
                ),
                startY = y + 6f,
                endY = y + h
            ),
            topLeft = Offset(x, y + 6f),
            size = Size(w, (h - 6f).coerceAtLeast(18f)),
            cornerRadius = CornerRadius(13f)
        )

        // Chiseled beveled rock masonry blocks with sunlit top facets & dark crevices
        val cols = (w / 52f).toInt().coerceAtLeast(1)
        for (i in 0 until cols) {
            val bx = x + 8f + i * 52f
            if (bx + 40f < x + w) {
                val blockY = y + 28f
                val blockH = (h - 38f).coerceIn(14f, 22f)
                drawRoundRect(
                    color = Color(theme.platformBodyDark).copy(alpha = 0.62f * a),
                    topLeft = Offset(bx, blockY),
                    size = Size(38f, blockH),
                    cornerRadius = CornerRadius(6f)
                )
                drawRoundRect(
                    color = Color(0x36FFFFFF).copy(alpha = 0.28f * a),
                    topLeft = Offset(bx + 2f, blockY + 2f),
                    size = Size(34f, 4.5f),
                    cornerRadius = CornerRadius(2f)
                )
                // Diagonal rock highlight chip
                drawCircle(
                    color = Color(0x28FFF8E1).copy(alpha = 0.22f * a),
                    radius = 2.6f,
                    center = Offset(bx + 8f, blockY + blockH * 0.65f)
                )
            }
            val bx2 = bx + 20f
            if (h > 82f && bx2 + 34f < x + w) {
                drawRoundRect(
                    color = Color(theme.platformBodyDark).copy(alpha = 0.48f * a),
                    topLeft = Offset(bx2, y + 58f),
                    size = Size(32f, 18f),
                    cornerRadius = CornerRadius(5f)
                )
                drawRoundRect(
                    color = Color(0x26FFFFFF).copy(alpha = 0.20f * a),
                    topLeft = Offset(bx2 + 2f, y + 60f),
                    size = Size(26f, 3.5f),
                    cornerRadius = CornerRadius(2f)
                )
            }
        }

        // World-specific decorative trim band under the top cap
        if (worldId == WorldId.SKY_KINGDOM) {
            drawRect(Color(0xFFFFD54F).copy(alpha = 0.85f * a), Offset(x + 2f, y + 20f), Size((w - 4f).coerceAtLeast(4f), 4f))
        } else if (worldId == WorldId.LOST_DESERT) {
            var gx = x + 14f
            while (gx < x + w - 14f) {
                drawCircle(Color(0xFFFFCA28).copy(alpha = 0.65f * a), 2.5f, Offset(gx, y + 23f))
                gx += 22f
            }
        }

        // Deep under-cap contact shadow
        drawRect(
            color = Color(0x52000000).copy(alpha = 0.32f * a),
            topLeft = Offset(x + 2f, y + 18f),
            size = Size((w - 4f).coerceAtLeast(4f), 10f)
        )

        // Lush layered top cap (Grass / Snow / Sand / Crystal / Gold)
        val topCapColor = if (p.def.kind == PlatformKind.ICE) Color(0xFFD6F7FF) else Color(theme.platformTop)
        val highlightColor = if (p.def.kind == PlatformKind.ICE) Color.White else Color(theme.platformTopHighlight)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(highlightColor.copy(alpha = a), topCapColor.copy(alpha = a)),
                startY = y - 2f,
                endY = y + 22f
            ),
            topLeft = Offset(x - 4f, y - 1f),
            size = Size(w + 8f, 22f),
            cornerRadius = CornerRadius(11f)
        )

        // Sunlit top rim specular line
        drawRoundRect(
            color = Color.White.copy(alpha = a * 0.42f),
            topLeft = Offset(x + 6f, y + 1.5f),
            size = Size((w - 12f).coerceAtLeast(8f), 4.5f),
            cornerRadius = CornerRadius(3f)
        )

        // Scalloped overhanging tufts with crisp depth shadows
        val tuftStep = 28f
        var tx = x + 12f
        while (tx < x + w - 12f) {
            val r = 8.0f + ((tx.toInt() % 3) * 1.4f)
            drawCircle(outline.copy(alpha = 0.38f * a), radius = r + 1.1f, center = Offset(tx, y + 21f))
            drawCircle(topCapColor.copy(alpha = a), radius = r, center = Offset(tx, y + 19f))
            tx += tuftStep
        }

        // Delicate grass blades / snow glints on top edge
        if (worldId == WorldId.GREEN_FOREST && p.def.kind == PlatformKind.SOLID) {
            var bx = x + 16f
            while (bx < x + w - 16f) {
                drawLine(highlightColor.copy(alpha = a), Offset(bx, y + 1f), Offset(bx - 3f, y - 6f), strokeWidth = 2.4f, cap = StrokeCap.Round)
                drawLine(topCapColor.copy(alpha = a), Offset(bx + 4f, y + 1f), Offset(bx + 6f, y - 5f), strokeWidth = 2.0f, cap = StrokeCap.Round)
                bx += 46f
            }
        }

        // Moving platform brass brackets & rivets
        if (p.def.kind == PlatformKind.MOVING) {
            for (rx in listOf(x + 15f, x + w - 15f)) {
                drawCircle(outline, 8f, Offset(rx, y + h * 0.56f))
                drawCircle(Color(0xFFFFD54F), 6f, Offset(rx, y + h * 0.56f))
                drawCircle(Color.White, 2.2f, Offset(rx - 1.5f, y + h * 0.56f - 1.5f))
            }
        }

        // Crisp dark ink outline
        drawRoundRect(
            color = outline,
            topLeft = Offset(x, y),
            size = Size(w, h),
            cornerRadius = CornerRadius(13f),
            style = Stroke(width = 3.2f)
        )
    }

    private fun DrawScope.drawDecorProp(d: DecorProp, time: Float, worldId: WorldId) {
        val s = d.scale
        val sway = sin(time * 2.1f + d.x * 0.02f) * 3f * s
        when (d.kind) {
            DecorKind.TREE -> {
                // Soft contact shadow
                drawOval(Color(0x38000000), Offset(d.x - 18f * s, d.y - 4f * s), Size(36f * s, 9f * s))
                // Shaded curved trunk with bark highlight
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF4E342E), Color(0xFF8D6E63), Color(0xFF5D4037)),
                        startX = d.x - 9f * s,
                        endX = d.x + 9f * s
                    ),
                    topLeft = Offset(d.x - 8f * s, d.y - 48f * s),
                    size = Size(16f * s, 50f * s),
                    cornerRadius = CornerRadius(4f * s)
                )
                drawRoundRect(Color(0xFF2B180A), Offset(d.x - 8f * s, d.y - 48f * s), Size(16f * s, 50f * s), CornerRadius(4f * s), style = Stroke(2f * s))
                // Layered cel-shaded canopy
                drawCircle(Color(0xFF1B5E20), 29f * s, Offset(d.x + sway, d.y - 58f * s))
                drawCircle(Color(0xFF2E7D32), 23f * s, Offset(d.x - 14f * s + sway, d.y - 49f * s))
                drawCircle(Color(0xFF388E3C), 21f * s, Offset(d.x + 15f * s + sway, d.y - 50f * s))
                drawCircle(Color(0xFF66BB6A), 17f * s, Offset(d.x - 5f * s + sway, d.y - 66f * s))
                drawCircle(Color(0xFFA5D6A7), 8f * s, Offset(d.x - 10f * s + sway, d.y - 72f * s))
            }
            DecorKind.PINE_TREE -> {
                drawOval(Color(0x38000000), Offset(d.x - 16f * s, d.y - 4f * s), Size(32f * s, 8f * s))
                drawRect(Color(0xFF5D4037), Offset(d.x - 6f * s, d.y - 24f * s), Size(12f * s, 24f * s))
                for (tier in 0..2) {
                    val ty = d.y - (20f + tier * 19f) * s
                    val tw = (35f - tier * 8f) * s
                    val p = Path().apply {
                        moveTo(d.x - tw, ty)
                        lineTo(d.x + sway * 0.45f, ty - 29f * s)
                        lineTo(d.x + tw, ty)
                        close()
                    }
                    val fill = if (worldId == WorldId.FROZEN_KINGDOM) {
                        if (tier == 2) Color(0xFFE1F5FE) else Color(0xFF1F6E7D)
                    } else {
                        if (tier == 2) Color(0xFF66BB6A) else Color(0xFF2E7D32)
                    }
                    drawPath(p, fill)
                    drawPath(p, Color(0xFF102A36), style = Stroke(2f * s, join = StrokeJoin.Round))
                    if (worldId == WorldId.FROZEN_KINGDOM) {
                        // Crisp snow cap tip
                        val cap = Path().apply {
                            moveTo(d.x - tw * 0.36f, ty - 18f * s)
                            lineTo(d.x + sway * 0.45f, ty - 29f * s)
                            lineTo(d.x + tw * 0.36f, ty - 18f * s)
                            close()
                        }
                        drawPath(cap, Color.White.copy(alpha = 0.9f))
                    }
                }
            }
            DecorKind.BUSH -> {
                drawOval(Color(0x32000000), Offset(d.x - 24f * s, d.y - 3f * s), Size(48f * s, 7f * s))
                drawCircle(Color(0xFF2E7D32), 16f * s, Offset(d.x - 13f * s, d.y - 10f * s))
                drawCircle(Color(0xFF43A047), 20f * s, Offset(d.x, d.y - 15f * s))
                drawCircle(Color(0xFF66BB6A), 14f * s, Offset(d.x + 14f * s, d.y - 10f * s))
                drawCircle(Color(0xFF81C784), 6f * s, Offset(d.x - 5f * s, d.y - 23f * s))
                if (d.variant % 2 == 0) {
                    drawCircle(Color(0xFFFFE082), 3f * s, Offset(d.x + 6f * s, d.y - 17f * s))
                    drawCircle(Color(0xFFFF80AB), 2.8f * s, Offset(d.x - 9f * s, d.y - 12f * s))
                }
            }
            DecorKind.FLOWER -> {
                drawLine(Color(0xFF2E7D32), Offset(d.x, d.y), Offset(d.x + sway * 0.25f, d.y - 17f * s), strokeWidth = 3f * s, cap = StrokeCap.Round)
                val col = if (d.variant % 2 == 0) Color(0xFFFFEB3B) else Color(0xFFFF80AB)
                drawCircle(col.copy(alpha = 0.28f), 10f * s, Offset(d.x + sway * 0.25f, d.y - 18f * s))
                drawCircle(col, 6.2f * s, Offset(d.x + sway * 0.25f, d.y - 18f * s))
                drawCircle(Color.White, 2.5f * s, Offset(d.x + sway * 0.25f, d.y - 18f * s))
            }
            DecorKind.SIGNPOST -> {
                drawRect(Color(0xFF5D4037), Offset(d.x - 4.5f * s, d.y - 54f * s), Size(9f * s, 54f * s))
                val sign = Path().apply {
                    moveTo(d.x - 19f * s, d.y - 46f * s)
                    lineTo(d.x + 18f * s, d.y - 46f * s)
                    lineTo(d.x + 29f * s, d.y - 36f * s)
                    lineTo(d.x + 18f * s, d.y - 26f * s)
                    lineTo(d.x - 19f * s, d.y - 26f * s)
                    close()
                }
                drawPath(sign, Brush.verticalGradient(listOf(Color(0xFFD19352), Color(0xFFA8662B))))
                drawPath(sign, Color(0xFF3E1E08), style = Stroke(2.2f * s, join = StrokeJoin.Round))
            }
            DecorKind.CRYSTAL_CLUSTER -> {
                val cMain = if (worldId == WorldId.FROZEN_KINGDOM) Color(0xFF40EAFF) else Color(0xFFE040FB)
                val pulse = 0.72f + 0.28f * sin(time * 3.2f + d.x * 0.05f)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(cMain.copy(alpha = 0.42f * pulse), Color.Transparent),
                        center = Offset(d.x + 4f * s, d.y - 20f * s),
                        radius = 38f * s
                    ),
                    radius = 38f * s,
                    center = Offset(d.x + 4f * s, d.y - 20f * s)
                )
                val p1 = Path().apply {
                    moveTo(d.x - 13f * s, d.y)
                    lineTo(d.x - 2f * s, d.y - 44f * s)
                    lineTo(d.x + 11f * s, d.y)
                    close()
                }
                drawPath(p1, Brush.verticalGradient(listOf(Color.White, cMain)))
                drawPath(p1, Color.White.copy(alpha = 0.8f), style = Stroke(1.8f * s))
                val p2 = Path().apply {
                    moveTo(d.x + 2f * s, d.y)
                    lineTo(d.x + 17f * s, d.y - 30f * s)
                    lineTo(d.x + 23f * s, d.y)
                    close()
                }
                drawPath(p2, Brush.verticalGradient(listOf(Color(0xFFE0FFFF), Color(0xFF00B8D4))))
                drawPath(p2, Color.White.copy(alpha = 0.7f), style = Stroke(1.4f * s))
            }
            DecorKind.PYRAMID -> {
                val leftFace = Path().apply {
                    moveTo(d.x - 38f * s, d.y)
                    lineTo(d.x, d.y - 52f * s)
                    lineTo(d.x, d.y)
                    close()
                }
                val rightFace = Path().apply {
                    moveTo(d.x, d.y - 52f * s)
                    lineTo(d.x + 38f * s, d.y)
                    lineTo(d.x, d.y)
                    close()
                }
                drawPath(leftFace, Color(0xFFFFCA61))
                drawPath(rightFace, Color(0xFFBA7A2E))
                drawPath(Path().apply {
                    moveTo(d.x - 38f * s, d.y)
                    lineTo(d.x, d.y - 52f * s)
                    lineTo(d.x + 38f * s, d.y)
                    close()
                }, Color(0xFF7A4410), style = Stroke(2.2f * s, join = StrokeJoin.Round))
            }
            DecorKind.CACTUS -> {
                drawRoundRect(Color(0xFF2E7D32), Offset(d.x - 7f * s, d.y - 44f * s), Size(14f * s, 44f * s), CornerRadius(7f * s))
                drawRoundRect(Color(0xFF4CAF50), Offset(d.x - 19f * s, d.y - 29f * s), Size(13f * s, 8f * s), CornerRadius(4f * s))
                drawRoundRect(Color(0xFF4CAF50), Offset(d.x - 19f * s, d.y - 40f * s), Size(7f * s, 17f * s), CornerRadius(3.5f * s))
                drawRoundRect(Color(0xFF1B5E20), Offset(d.x - 7f * s, d.y - 44f * s), Size(14f * s, 44f * s), CornerRadius(7f * s), style = Stroke(1.8f * s))
            }
            DecorKind.SNOWMAN -> {
                drawOval(Color(0x33000000), Offset(d.x - 16f * s, d.y - 4f * s), Size(32f * s, 7f * s))
                drawCircle(Color.White, 15f * s, Offset(d.x, d.y - 14f * s))
                drawCircle(Color(0xFF90A4AE), 15f * s, Offset(d.x, d.y - 14f * s), style = Stroke(1.5f * s))
                drawCircle(Color.White, 11f * s, Offset(d.x, d.y - 34f * s))
                drawCircle(Color(0xFF90A4AE), 11f * s, Offset(d.x, d.y - 34f * s), style = Stroke(1.5f * s))
                // Little red scarf
                drawRoundRect(Color(0xFFE53935), Offset(d.x - 10f * s, d.y - 25f * s), Size(20f * s, 5f * s), CornerRadius(2.5f * s))
                drawCircle(Color(0xFF263238), 2f * s, Offset(d.x - 3f * s, d.y - 36f * s))
                drawCircle(Color(0xFF263238), 2f * s, Offset(d.x + 3f * s, d.y - 36f * s))
                drawRect(Color(0xFFFF7043), Offset(d.x, d.y - 34f * s), Size(9f * s, 3f * s))
            }
            DecorKind.COLUMN -> {
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFBDB6A3), Color(0xFFF5F1E6), Color(0xFFCFC7B2)),
                        startX = d.x - 12f * s,
                        endX = d.x + 12f * s
                    ),
                    Offset(d.x - 12f * s, d.y - 68f * s),
                    Size(24f * s, 68f * s)
                )
                drawLine(Color(0x558D8169), Offset(d.x - 5f * s, d.y - 64f * s), Offset(d.x - 5f * s, d.y - 10f * s), strokeWidth = 1.6f * s)
                drawLine(Color(0x558D8169), Offset(d.x + 5f * s, d.y - 64f * s), Offset(d.x + 5f * s, d.y - 10f * s), strokeWidth = 1.6f * s)
                drawRoundRect(Color(0xFFE2DAC6), Offset(d.x - 16f * s, d.y - 75f * s), Size(32f * s, 10f * s), CornerRadius(3f * s))
                drawRoundRect(Color(0xFFD5CCB8), Offset(d.x - 16f * s, d.y - 9f * s), Size(32f * s, 9f * s), CornerRadius(3f * s))
            }
            DecorKind.CLOUD_ARCH -> {
                drawArc(Color(0xDDFFFFFF), 180f, 180f, false, Offset(d.x - 56f * s, d.y - 52f * s), Size(112f * s, 100f * s), style = Stroke(14f * s, cap = StrokeCap.Round))
            }
            DecorKind.LANTERN -> {
                val glow = 0.78f + 0.22f * sin(time * 4.6f + d.x * 0.08f)
                drawRect(Color(0xFF4E342E), Offset(d.x - 3f * s, d.y - 46f * s), Size(6f * s, 46f * s))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color(0xAAFFF176).copy(alpha = 0.7f * glow), Color.Transparent),
                        center = Offset(d.x, d.y - 52f * s),
                        radius = 34f * s
                    ),
                    radius = 34f * s,
                    center = Offset(d.x, d.y - 52f * s)
                )
                drawCircle(Color(0xFFFFE066), 9.5f * s, Offset(d.x, d.y - 52f * s))
                drawCircle(Color.White, 4.2f * s, Offset(d.x - 1.5f * s, d.y - 54f * s))
            }
        }
    }

    private fun DrawScope.drawCrate(cr: CrateState) {
        val x = cr.x
        val y = cr.y
        val s = cr.def.size
        val ink = Color(0xFF281305)
        drawRoundRect(Color(0xFF8B4F1F), Offset(x, y), Size(s, s), CornerRadius(6f))
        drawRoundRect(Color(0xFFD18F49), Offset(x + 5f, y + 5f), Size(s - 10f, s - 10f), CornerRadius(4f))
        drawRect(Color(0x35FFFFFF), Offset(x + 6f, y + 6f), Size(s - 12f, 5f))
        drawLine(Color(0xFF6B3912), Offset(x + 6f, y + 6f), Offset(x + s - 6f, y + s - 6f), strokeWidth = 5.2f)
        drawLine(Color(0xFF6B3912), Offset(x + s - 6f, y + 6f), Offset(x + 6f, y + s - 6f), strokeWidth = 5.2f)
        // Iron corner rivets
        for ((rx, ry) in listOf(x + 6f to y + 6f, x + s - 6f to y + 6f, x + 6f to y + s - 6f, x + s - 6f to y + s - 6f)) {
            drawCircle(Color(0xFF546E7A), 2.8f, Offset(rx, ry))
            drawCircle(Color.White, 1f, Offset(rx - 0.8f, ry - 0.8f))
        }
        drawRoundRect(ink, Offset(x, y), Size(s, s), CornerRadius(6f), style = Stroke(3.2f))
    }

    private fun DrawScope.drawCheckpoint(cp: CheckpointState, time: Float) {
        val x = cp.def.x
        val y = cp.def.y
        drawRect(Color(0xFF6D4C2D), Offset(x - 4f, y - 62f), Size(8f, 62f))
        val flagCol = if (cp.activated) Color(0xFF4CFF88) else Color(0xFF90A4AE)
        val wave = if (cp.activated) sin(time * 8f) * 4f else 0f
        val flag = Path().apply {
            moveTo(x + 4f, y - 60f)
            lineTo(x + 42f, y - 48f + wave)
            lineTo(x + 4f, y - 34f)
            close()
        }
        drawPath(flag, flagCol)
        drawPath(flag, Color(0xFF1E293B), style = Stroke(2.2f))
        if (cp.activated) {
            drawCircle(Color(0x554CFF88), 22f + sin(time * 6f) * 4f, Offset(x, y - 64f))
        }
        drawCircle(if (cp.activated) Color(0xFFFFEE58) else Color(0xFFCFD8DC), 7f, Offset(x, y - 64f))
    }

    private fun DrawScope.drawSwitch(sw: SwitchState, time: Float) {
        val x = sw.def.x
        val y = sw.def.y
        val activeCol = if (sw.activated) Color(0xFF4CFF88) else Color(0xFFFF7043)
        if (sw.def.isCrystalSwitch) {
            drawCircle(activeCol.copy(alpha = 0.35f), 26f + sin(time * 5f) * 3f, Offset(x, y - 28f))
            val diamond = Path().apply {
                moveTo(x, y - 46f)
                lineTo(x + 15f, y - 28f)
                lineTo(x, y - 10f)
                lineTo(x - 15f, y - 28f)
                close()
            }
            drawPath(diamond, activeCol)
            drawPath(diamond, Color.White, style = Stroke(2.4f))
            drawRect(Color(0xFF546E7A), Offset(x - 14f, y - 10f), Size(28f, 10f))
        } else {
            drawRoundRect(Color(0xFF455A64), Offset(x - 24f, y - 10f), Size(48f, 10f), CornerRadius(4f))
            val padY = if (sw.activated) y - 12f else y - 19f
            drawRoundRect(activeCol, Offset(x - 18f, padY), Size(36f, 9f), CornerRadius(4f))
            drawRoundRect(Color(0xFF1E293B), Offset(x - 18f, padY), Size(36f, 9f), CornerRadius(4f), style = Stroke(2f))
        }
    }

    private fun DrawScope.drawDoor(d: DoorState) {
        val shift = d.openProgress * (d.def.height * 0.92f)
        val x = d.def.x
        val y = d.def.y - shift
        val w = d.def.width
        val h = d.def.height
        drawRoundRect(Color(0xFF5D4037), Offset(x, y), Size(w, h), CornerRadius(6f))
        drawRoundRect(Color(0xFF8D6E63), Offset(x + 6f, y + 8f), Size(w - 12f, h - 16f), CornerRadius(4f))
        if (d.def.requiresKey && !d.isOpen) {
            drawCircle(Color(0xFFFFD54F), 11f, Offset(x + w * 0.5f, y + h * 0.52f))
            drawCircle(Color(0xFF3E2723), 3.8f, Offset(x + w * 0.5f, y + h * 0.52f))
        }
        drawRoundRect(Color(0xFF28170F), Offset(x, y), Size(w, h), CornerRadius(6f), style = Stroke(3f))
    }

    private fun DrawScope.drawSkyPortal(x: Float, y: Float, time: Float, locked: Boolean) {
        val pw = 96f
        val ph = 120f
        val left = x - pw * 0.5f
        val top = y - ph
        val center = Offset(x, y - ph * 0.44f)
        val cOuter = if (locked) Color(0xFF7E57C2) else Color(0xFF0077FF)
        val cInner = if (locked) Color(0xFFFF8A80) else Color(0xFF80F4FF)

        // Radiant ambient portal aura spilling outward
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cInner.copy(alpha = 0.48f), cOuter.copy(alpha = 0.14f), Color.Transparent),
                center = center,
                radius = ph * 0.92f
            ),
            radius = ph * 0.92f,
            center = center
        )

        // Outer carved stone archway with shaded relief
        val archPath = Path().apply {
            moveTo(left - 6f, y)
            lineTo(left, top + pw * 0.46f)
            quadraticTo(x, top - 20f, left + pw, top + pw * 0.46f)
            lineTo(left + pw + 6f, y)
            close()
        }
        drawPath(
            archPath,
            Brush.verticalGradient(listOf(Color(0xFFB0BEC5), Color(0xFF607D8B), Color(0xFF37474F)))
        )
        drawPath(archPath, Color(0xFF1C2833), style = Stroke(3.8f, join = StrokeJoin.Round))

        // Glowing carved keystone gem at arch crown
        val crown = Path().apply {
            moveTo(x, top - 16f)
            lineTo(x + 9f, top - 2f)
            lineTo(x, top + 8f)
            lineTo(x - 9f, top - 2f)
            close()
        }
        drawPath(crown, cInner)
        drawPath(crown, Color.White, style = Stroke(1.8f))

        // Inner swirling energy vortex
        val vLeft = left + 15f
        val vTop = top + 20f
        val vw = pw - 30f
        val vh = ph - 20f
        drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White, cInner, cOuter),
                center = Offset(x, vTop + vh * 0.48f),
                radius = vh * 0.56f
            ),
            topLeft = Offset(vLeft, vTop),
            size = Size(vw, vh),
            cornerRadius = CornerRadius(vw * 0.5f)
        )
        // Rotating energy arcs inside portal
        val rOuter = 20f + sin(time * 4.5f) * 3f
        val spin = (time * 95f) % 360f
        drawArc(
            color = Color.White.copy(alpha = 0.85f),
            startAngle = spin,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(x - rOuter, vTop + vh * 0.48f - rOuter),
            size = Size(rOuter * 2f, rOuter * 2f),
            style = Stroke(3.2f, cap = StrokeCap.Round)
        )
        drawArc(
            color = cInner.copy(alpha = 0.9f),
            startAngle = spin + 180f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(x - rOuter * 0.65f, vTop + vh * 0.48f - rOuter * 0.65f),
            size = Size(rOuter * 1.3f, rOuter * 1.3f),
            style = Stroke(2.6f, cap = StrokeCap.Round)
        )
        // Orbiting sparkles around the arch
        for (i in 0..3) {
            val ang = time * 1.8f + i * (PI / 2.0)
            val sx = x + cos(ang).toFloat() * (pw * 0.52f)
            val sy = vTop + vh * 0.46f + sin(ang).toFloat() * (vh * 0.48f)
            drawCircle(Color.White.copy(alpha = 0.8f), 3.4f, Offset(sx, sy))
        }
    }

    private fun DrawScope.drawHazard(hz: HazardState, theme: WorldThemeConfig) {
        when (hz.def.kind) {
            HazardKind.SPIKES -> {
                val count = (hz.def.width / 18f).toInt().coerceAtLeast(3)
                val sw = hz.def.width / count
                for (i in 0 until count) {
                    val sx = hz.x + i * sw
                    val p = Path().apply {
                        moveTo(sx, hz.y + hz.def.height)
                        lineTo(sx + sw * 0.5f, hz.y)
                        lineTo(sx + sw, hz.y + hz.def.height)
                        close()
                    }
                    drawPath(p, Color(0xFFCFD8DC))
                    drawPath(p, Color(0xFF37474F), style = Stroke(2.2f))
                }
            }
            HazardKind.ICICLE -> {
                val p = Path().apply {
                    moveTo(hz.x, hz.y)
                    lineTo(hz.x + hz.def.width, hz.y)
                    lineTo(hz.x + hz.def.width * 0.5f, hz.y + hz.def.height)
                    close()
                }
                drawPath(p, Color(0xFF80E8FF))
                drawPath(p, Color.White, style = Stroke(2.2f))
            }
            HazardKind.FALLING_ROCK -> {
                drawRoundRect(
                    Color(theme.platformBodyDark),
                    Offset(hz.x, hz.y),
                    Size(hz.def.width, hz.def.height),
                    CornerRadius(10f)
                )
                drawRoundRect(
                    Color(0xFF21120A),
                    Offset(hz.x, hz.y),
                    Size(hz.def.width, hz.def.height),
                    CornerRadius(10f),
                    style = Stroke(2.8f)
                )
            }
            HazardKind.SPINNING_BLADE -> {
                val cx = hz.x + hz.def.width * 0.5f
                val cy = hz.y + hz.def.height * 0.5f
                val r = hz.def.width * 0.5f
                withTransform({ rotate(hz.angle * 57.3f, Offset(cx, cy)) }) {
                    for (i in 0 until 8) {
                        val ang = i * (PI / 4.0)
                        val px = cx + cos(ang).toFloat() * (r + 5f)
                        val py = cy + sin(ang).toFloat() * (r + 5f)
                        drawCircle(Color(0xFFCFD8DC), 6f, Offset(px, py))
                    }
                    drawCircle(Color(0xFF607D8B), r * 0.85f, Offset(cx, cy))
                    drawCircle(Color(0xFFFF5252), r * 0.35f, Offset(cx, cy))
                }
            }
        }
    }

    private fun DrawScope.drawCollectible(c: CollectibleState, time: Float) {
        val bob = sin(time * 4.2f + c.bobOffset) * 5.5f
        val x = c.x
        val y = c.y + bob

        when (c.def.kind) {
            CollectibleKind.COIN -> {
                val spinW = (abs(cos(time * 4f + c.bobOffset)) * 12f + 4f)
                drawOval(Color(0xFFFFC107), Offset(x - spinW, y - 13f), Size(spinW * 2f, 26f))
                drawOval(Color(0xFFFFF59D), Offset(x - spinW * 0.6f, y - 8f), Size(spinW * 1.2f, 16f))
                drawOval(Color(0xFF7A4B00), Offset(x - spinW, y - 13f), Size(spinW * 2f, 26f), style = Stroke(2f))
            }
            CollectibleKind.STAR -> {
                drawCircle(Color(0x55FFD835), 27f + sin(time * 6f) * 3f, Offset(x, y))
                drawStarShape(x, y, 20f, 9f, Color(0xFFFFD835), Color(0xFF8A4B00))
            }
            CollectibleKind.GEM -> {
                drawCircle(Color(0x55EA80FC), 22f, Offset(x, y))
                val p = Path().apply {
                    moveTo(x, y - 16f)
                    lineTo(x + 13f, y - 3f)
                    lineTo(x + 9f, y + 14f)
                    lineTo(x - 9f, y + 14f)
                    lineTo(x - 13f, y - 3f)
                    close()
                }
                drawPath(p, Color(0xFFD500F9))
                drawPath(p, Color(0xFFFFB2FF), style = Stroke(2f))
                drawCircle(Color.White, 3.2f, Offset(x - 4f, y - 5f))
            }
            CollectibleKind.KEY -> {
                drawCircle(Color(0x44FFD54F), 24f, Offset(x, y))
                drawCircle(Color(0xFFFFD54F), 9f, Offset(x - 8f, y), style = Stroke(4.5f))
                drawLine(Color(0xFFFFD54F), Offset(x, y), Offset(x + 18f, y), strokeWidth = 5f, cap = StrokeCap.Round)
                drawLine(Color(0xFFFFD54F), Offset(x + 12f, y), Offset(x + 12f, y + 8f), strokeWidth = 4f)
                drawLine(Color(0xFFFFD54F), Offset(x + 17f, y), Offset(x + 17f, y + 7f), strokeWidth = 4f)
            }
            CollectibleKind.CRYSTAL_FRAGMENT -> {
                drawCircle(Color(0x6628F0FF), 42f + sin(time * 5f) * 6f, Offset(x, y))
                val shard = Path().apply {
                    moveTo(x, y - 30f)
                    lineTo(x + 22f, y)
                    lineTo(x, y + 30f)
                    lineTo(x - 22f, y)
                    close()
                }
                drawPath(shard, Brush.verticalGradient(listOf(Color(0xFFB3F5FF), Color(0xFF00B8D4))))
                drawPath(shard, Color.White, style = Stroke(3f))
                drawStarShape(x + 18f, y - 22f, 9f, 4f, Color.White, Color.Transparent)
            }
        }
    }

    private fun DrawScope.drawPowerUpPickup(pu: PowerUpPickupState, time: Float) {
        val bob = sin(time * 4.5f + pu.bobOffset) * 6f
        val x = pu.def.x
        val y = pu.def.y + bob
        val baseCol = Color(pu.def.type.colorHex)
        val accentCol = Color(pu.def.type.accentHex)

        // Glowing floating orb aura
        drawCircle(baseCol.copy(alpha = 0.35f), 28f + sin(time * 7f) * 4f, Offset(x, y))
        drawCircle(baseCol, 20f, Offset(x, y))
        drawCircle(Color.White, 20f, Offset(x, y), style = Stroke(2.6f))

        // Crisp inner icon symbol per power-up type
        when (pu.def.type) {
            PowerUpType.SKY_DASH -> {
                val bolt = Path().apply {
                    moveTo(x + 3f, y - 11f)
                    lineTo(x - 6f, y + 1f)
                    lineTo(x + 1f, y + 1f)
                    lineTo(x - 3f, y + 11f)
                    lineTo(x + 7f, y - 1f)
                    lineTo(x, y - 1f)
                    close()
                }
                drawPath(bolt, Color.White)
            }
            PowerUpType.WINGED_JUMP -> {
                drawArc(Color.White, 160f, 180f, false, Offset(x - 11f, y - 7f), Size(22f, 14f), style = Stroke(3.5f, cap = StrokeCap.Round))
                drawArc(accentCol, 200f, 140f, false, Offset(x - 8f, y - 12f), Size(16f, 12f), style = Stroke(2.5f, cap = StrokeCap.Round))
            }
            PowerUpType.CRYSTAL_SHIELD -> {
                val sh = Path().apply {
                    moveTo(x, y - 11f)
                    lineTo(x + 9f, y - 6f)
                    lineTo(x + 7f, y + 5f)
                    lineTo(x, y + 11f)
                    lineTo(x - 7f, y + 5f)
                    lineTo(x - 9f, y - 6f)
                    close()
                }
                drawPath(sh, accentCol)
                drawPath(sh, Color(0xFF01579B), style = Stroke(1.8f))
            }
            PowerUpType.STAR_MAGNET -> {
                drawArc(Color.White, 180f, 180f, false, Offset(x - 8f, y - 8f), Size(16f, 16f), style = Stroke(4.5f, cap = StrokeCap.Round))
                drawLine(Color.Red, Offset(x - 8f, y), Offset(x - 8f, y + 7f), strokeWidth = 4.5f)
                drawLine(Color.Red, Offset(x + 8f, y), Offset(x + 8f, y + 7f), strokeWidth = 4.5f)
            }
            PowerUpType.SUNFIRE_BLASTER -> {
                drawCircle(Color(0xFFFFEE58), 9f, Offset(x, y + 1f))
                drawCircle(Color.White, 4.5f, Offset(x - 1f, y))
            }
            PowerUpType.CHRONO_SLOW -> {
                val hg = Path().apply {
                    moveTo(x - 7f, y - 9f)
                    lineTo(x + 7f, y - 9f)
                    lineTo(x - 7f, y + 9f)
                    lineTo(x + 7f, y + 9f)
                    close()
                }
                drawPath(hg, Color.White)
            }
        }
    }

    fun DrawScope.drawEnemy(e: EnemyState, time: Float) {
        val alpha = if (e.alive) 1f else (e.defeatTimer / 0.45f).coerceIn(0f, 1f)
        val cx = e.x + e.width * 0.5f
        val cy = e.y + e.height * 0.5f
        val flash = e.hurtFlash > 0f
        val ink = Color(0xFF140D0A).copy(alpha = alpha)
        val bounce = if (e.alive) kotlin.math.abs(sin(time * 9f + e.x * 0.04f)) * 3.5f else 0f

        // Contact shadow
        if (e.def.kind != EnemyKind.FLYER && e.def.kind != EnemyKind.BOSS_WARDEN) {
            drawOval(Color(0x42000000), Offset(e.x + 2f, e.y + e.height - 4f), Size(e.width - 4f, 8f))
        }

        withTransform({
            translate(0f, -bounce)
            if (!e.alive) scale(1.3f, 0.30f, Offset(cx, e.y + e.height))
            if (!e.facingRight && e.alive) scale(-1f, 1f, Offset(cx, cy))
        }) {
            when (e.def.kind) {
                EnemyKind.MUSHROOM -> {
                    // Punchy angry arcade Mushroom cap with cel highlight, furrowed brows & little stomping boots!
                    drawOval(Color(0xFF4E342E), Offset(cx - 14f, e.y + e.height - 8f), Size(11f, 8f))
                    drawOval(Color(0xFF4E342E), Offset(cx + 3f, e.y + e.height - 8f), Size(11f, 8f))
                    drawRoundRect(
                        if (flash) Color.White else Color(0xFFFFF3E0).copy(alpha = alpha),
                        Offset(cx - 13f, cy - 1f), Size(26f, 19f), CornerRadius(7f)
                    )
                    drawRoundRect(ink, Offset(cx - 13f, cy - 1f), Size(26f, 19f), CornerRadius(7f), style = Stroke(2.6f))
                    // Red cel-shaded cap
                    drawArc(
                        if (flash) Color.White else Color(0xFFE53935).copy(alpha = alpha),
                        180f, 180f, true, Offset(e.x - 2f, e.y - 2f), Size(e.width + 4f, e.height * 0.88f)
                    )
                    drawArc(
                        if (flash) Color.White else Color(0xFFB71C1C).copy(alpha = alpha),
                        270f, 90f, true, Offset(e.x - 2f, e.y - 2f), Size(e.width + 4f, e.height * 0.88f)
                    )
                    drawCircle(Color.White.copy(alpha = alpha), 5.2f, Offset(cx - 10f, e.y + 9f))
                    drawCircle(Color.White.copy(alpha = alpha), 5.8f, Offset(cx + 9f, e.y + 8f))
                    drawArc(ink, 180f, 180f, true, Offset(e.x - 2f, e.y - 2f), Size(e.width + 4f, e.height * 0.88f), style = Stroke(3.0f))
                    // Fierce cartoon eyes & angry brows
                    drawOval(Color.White, Offset(cx - 8f, cy + 2f), Size(7f, 8.5f))
                    drawOval(Color.White, Offset(cx + 2f, cy + 2f), Size(7f, 8.5f))
                    drawCircle(Color.Black, 2.8f, Offset(cx - 3.5f, cy + 6.5f))
                    drawCircle(Color.Black, 2.8f, Offset(cx + 6.5f, cy + 6.5f))
                    drawLine(ink, Offset(cx - 9f, cy + 1f), Offset(cx - 1f, cy + 4.5f), strokeWidth = 2.8f, cap = StrokeCap.Round)
                    drawLine(ink, Offset(cx + 10f, cy + 1f), Offset(cx + 2f, cy + 4.5f), strokeWidth = 2.8f, cap = StrokeCap.Round)
                }
                EnemyKind.FLYER -> {
                    val flap = sin(time * 18f) * 10f
                    val wingL = Path().apply {
                        moveTo(cx - 10f, cy)
                        lineTo(cx - 28f, cy - 12f + flap)
                        lineTo(cx - 22f, cy + 8f + flap * 0.5f)
                        close()
                    }
                    val wingR = Path().apply {
                        moveTo(cx + 10f, cy)
                        lineTo(cx + 28f, cy - 12f + flap)
                        lineTo(cx + 22f, cy + 8f + flap * 0.5f)
                        close()
                    }
                    drawPath(wingL, Color(0xFFCE93D8)); drawPath(wingL, ink, style = Stroke(2.2f))
                    drawPath(wingR, Color(0xFFCE93D8)); drawPath(wingR, ink, style = Stroke(2.2f))
                    drawCircle(if (flash) Color.White else Color(0xFF5E35B1).copy(alpha = alpha), 15.5f, Offset(cx, cy))
                    drawArc(Color(0xFF9575CD), 200f, 110f, false, Offset(cx - 12f, cy - 12f), Size(24f, 24f), style = Stroke(3.2f, cap = StrokeCap.Round))
                    drawCircle(ink, 15.5f, Offset(cx, cy), style = Stroke(2.8f))
                    // Glowing yellow angry eyes
                    drawOval(Color(0xFFFFEE58), Offset(cx - 8f, cy - 5f), Size(6.5f, 7f))
                    drawOval(Color(0xFFFFEE58), Offset(cx + 2f, cy - 5f), Size(6.5f, 7f))
                    drawLine(ink, Offset(cx - 9f, cy - 7f), Offset(cx - 1f, cy - 3.5f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                    drawLine(ink, Offset(cx + 9f, cy - 7f), Offset(cx + 2f, cy - 3.5f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                }
                EnemyKind.DESERT_GUARDIAN -> {
                    // Armored Anubis-style temple sentinel with golden visor & glowing spear
                    drawRoundRect(if (flash) Color.White else Color(0xFFB8792A), Offset(e.x, e.y + 8f), Size(e.width, e.height - 8f), CornerRadius(10f))
                    drawRoundRect(Color(0xFFD9A452), Offset(e.x + 3f, e.y + 10f), Size(e.width * 0.45f, e.height - 14f), CornerRadius(6f))
                    drawRect(Color(0xFFFFD54F), Offset(e.x + 4f, e.y + 14f), Size(e.width - 8f, 9f))
                    // Jackal ears
                    val earL = Path().apply { moveTo(e.x + 6f, e.y + 10f); lineTo(e.x + 12f, e.y - 6f); lineTo(e.x + 18f, e.y + 10f); close() }
                    val earR = Path().apply { moveTo(e.x + e.width - 18f, e.y + 10f); lineTo(e.x + e.width - 12f, e.y - 6f); lineTo(e.x + e.width - 6f, e.y + 10f); close() }
                    drawPath(earL, Color(0xFF4E342E)); drawPath(earL, ink, style = Stroke(2.4f))
                    drawPath(earR, Color(0xFF4E342E)); drawPath(earR, ink, style = Stroke(2.4f))
                    drawRoundRect(ink, Offset(e.x, e.y + 8f), Size(e.width, e.height - 8f), CornerRadius(10f), style = Stroke(3f))
                    drawCircle(Color(0xFFFF3D00), 4.8f, Offset(cx - 6f, cy + 2f))
                    drawCircle(Color(0xFFFF3D00), 4.8f, Offset(cx + 8f, cy + 2f))
                    drawCircle(Color.White, 1.6f, Offset(cx - 5f, cy + 1f))
                    drawCircle(Color.White, 1.6f, Offset(cx + 9f, cy + 1f))
                    // Mini spear
                    drawLine(ink, Offset(e.x + e.width + 2f, e.y + e.height - 4f), Offset(e.x + e.width + 6f, e.y - 2f), strokeWidth = 5f, cap = StrokeCap.Round)
                    drawCircle(Color(0xFFFFD54F), 5f, Offset(e.x + e.width + 6f, e.y - 3f))
                }
                EnemyKind.CRYSTAL_GOLEM -> {
                    // Chunky cel-shaded amethyst brute with glowing cyan core & rocky shoulder spikes
                    drawRoundRect(if (flash) Color.White else Color(0xFF6A1B9A), Offset(e.x, e.y + 6f), Size(e.width, e.height - 6f), CornerRadius(12f))
                    drawRoundRect(Color(0xFFAB47BC), Offset(e.x + 4f, e.y + 9f), Size(e.width * 0.45f, e.height - 14f), CornerRadius(8f))
                    // Shoulder crystal spikes
                    val sp = Path().apply { moveTo(e.x + 4f, e.y + 10f); lineTo(e.x + 12f, e.y - 8f); lineTo(e.x + 22f, e.y + 10f); close() }
                    drawPath(sp, Color(0xFF28F0FF)); drawPath(sp, ink, style = Stroke(2.2f))
                    // Glowing visor & chest core
                    drawRoundRect(Color(0xFF28F0FF), Offset(cx - 12f, e.y + 16f), Size(24f, 10f), CornerRadius(4f))
                    drawCircle(Color(0xFFE040FB), 7f, Offset(cx, cy + 10f))
                    drawCircle(Color.White, 3f, Offset(cx - 1f, cy + 9f))
                    drawRoundRect(ink, Offset(e.x, e.y + 6f), Size(e.width, e.height - 6f), CornerRadius(12f), style = Stroke(3.2f))
                }
                EnemyKind.SKY_KNIGHT -> {
                    // Bold cartoon paladin with golden crest, flowing cape & kite shield
                    drawRoundRect(Color(0xFFD50000), Offset(e.x - 8f, e.y + 14f), Size(14f, e.height - 20f), CornerRadius(5f))
                    drawRoundRect(if (flash) Color.White else Color(0xFF283593), Offset(e.x, e.y + 8f), Size(e.width, e.height - 8f), CornerRadius(10f))
                    drawRoundRect(Color(0xFF5C6BC0), Offset(e.x + 4f, e.y + 10f), Size(e.width * 0.45f, e.height - 14f), CornerRadius(7f))
                    // Helmet visor + plume
                    drawRoundRect(Color(0xFFFFD54F), Offset(e.x + 6f, e.y - 1f), Size(e.width - 12f, 15f), CornerRadius(5f))
                    drawRoundRect(ink, Offset(e.x + 6f, e.y - 1f), Size(e.width - 12f, 15f), CornerRadius(5f), style = Stroke(2.6f))
                    drawRoundRect(ink, Offset(e.x, e.y + 8f), Size(e.width, e.height - 8f), CornerRadius(10f), style = Stroke(3.0f))
                    drawCircle(Color(0xFF28F0FF), 4.2f, Offset(cx - 5f, cy - 2f))
                    drawCircle(Color(0xFF28F0FF), 4.2f, Offset(cx + 7f, cy - 2f))
                }
                EnemyKind.BOSS_WARDEN -> {
                    // Grand floating Sky Warden Boss with dramatic aura, cape, layered golden wings & glowing crystal heart!
                    drawCircle(Color(0x55FFD54F), 74f + sin(time * 5f) * 8f, Offset(cx, cy))
                    val flap = sin(time * 6.5f) * 16f
                    val wingL = Path().apply {
                        moveTo(cx - 32f, cy - 4f)
                        lineTo(cx - 98f, cy - 48f + flap)
                        lineTo(cx - 72f, cy + 4f + flap * 0.5f)
                        lineTo(cx - 82f, cy + 28f + flap * 0.4f)
                        lineTo(cx - 34f, cy + 22f)
                        close()
                    }
                    val wingR = Path().apply {
                        moveTo(cx + 32f, cy - 4f)
                        lineTo(cx + 98f, cy - 48f + flap)
                        lineTo(cx + 72f, cy + 4f + flap * 0.5f)
                        lineTo(cx + 82f, cy + 28f + flap * 0.4f)
                        lineTo(cx + 34f, cy + 22f)
                        close()
                    }
                    drawPath(wingL, Color(0xFFFFD54F)); drawPath(wingL, ink, style = Stroke(3.2f, join = StrokeJoin.Round))
                    drawPath(wingR, Color(0xFFFFD54F)); drawPath(wingR, ink, style = Stroke(3.2f, join = StrokeJoin.Round))
                    // Armor body with cel shade
                    drawRoundRect(
                        if (flash) Color.White else Color(0xFF1A237E),
                        Offset(e.x, e.y + 12f), Size(e.width, e.height - 12f), CornerRadius(24f)
                    )
                    drawRoundRect(
                        if (flash) Color.White else Color(0xFF3949AB),
                        Offset(e.x + 8f, e.y + 18f), Size(e.width * 0.46f, e.height - 26f), CornerRadius(16f)
                    )
                    drawRoundRect(Color(0xFFFFD54F), Offset(e.x + 12f, e.y + 28f), Size(e.width - 24f, 18f), CornerRadius(6f))
                    drawRoundRect(ink, Offset(e.x, e.y + 12f), Size(e.width, e.height - 12f), CornerRadius(24f), style = Stroke(4f))
                    // Glowing crystal heart
                    drawCircle(Color(0x6628F0FF), 22f + sin(time * 8f) * 3f, Offset(cx, cy + 16f))
                    drawCircle(Color(0xFF28F0FF), 14f, Offset(cx, cy + 16f))
                    drawCircle(Color.White, 6f, Offset(cx - 3f, cy + 12f))
                    drawCircle(ink, 14f, Offset(cx, cy + 16f), style = Stroke(2.6f))
                    // Royal Crown
                    val crown = Path().apply {
                        moveTo(cx - 34f, e.y + 14f)
                        lineTo(cx - 38f, e.y - 18f)
                        lineTo(cx - 12f, e.y + 2f)
                        lineTo(cx, e.y - 28f)
                        lineTo(cx + 12f, e.y + 2f)
                        lineTo(cx + 38f, e.y - 18f)
                        lineTo(cx + 34f, e.y + 14f)
                        close()
                    }
                    drawPath(crown, Color(0xFFFFCA28))
                    drawPath(crown, ink, style = Stroke(3.6f, join = StrokeJoin.Round))
                    // Fierce glowing eyes + angled brows
                    drawOval(Color(0xFFFF5252), Offset(cx - 22f, e.y + 34f), Size(15f, 10f))
                    drawOval(Color(0xFFFF5252), Offset(cx + 8f, e.y + 34f), Size(15f, 10f))
                    drawCircle(Color.White, 3f, Offset(cx - 14f, e.y + 37f))
                    drawCircle(Color.White, 3f, Offset(cx + 16f, e.y + 37f))
                    drawLine(ink, Offset(cx - 26f, e.y + 30f), Offset(cx - 6f, e.y + 36f), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(ink, Offset(cx + 26f, e.y + 30f), Offset(cx + 6f, e.y + 36f), strokeWidth = 4f, cap = StrokeCap.Round)
                }
            }
        }
    }

    private fun DrawScope.drawParticles(particles: List<Particle>) {
        for (p in particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val col = Color(p.color).copy(alpha = alpha)
            when (p.shape) {
                ParticleShape.STAR -> drawStarShape(p.x, p.y, p.size * 1.4f, p.size * 0.6f, col, Color.Transparent)
                ParticleShape.LEAF -> drawOval(col, Offset(p.x - p.size, p.y - p.size * 0.5f), Size(p.size * 2f, p.size))
                else -> drawCircle(col, p.size, Offset(p.x, p.y))
            }
        }
    }

    fun DrawScope.drawStarShape(
        cx: Float,
        cy: Float,
        outerR: Float,
        innerR: Float,
        fill: Color,
        stroke: Color
    ) {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val angle = -PI / 2.0 + i * (PI / 5.0)
            val px = cx + (cos(angle) * r).toFloat()
            val py = cy + (sin(angle) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        drawPath(path, fill)
        if (stroke.alpha > 0.01f) {
            drawPath(path, stroke, style = Stroke(width = 2.2f, join = StrokeJoin.Round))
        }
    }
}
