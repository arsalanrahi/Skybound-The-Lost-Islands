package com.example.rendering

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.WorldManager
import com.example.data.WorldThemeConfig
import com.example.model.CharacterExpression
import com.example.model.CutsceneBeat
import com.example.model.CutsceneVisualScene
import com.example.model.EnemyDef
import com.example.model.EnemyKind
import com.example.model.EnemyState
import com.example.model.GraphicsQuality
import com.example.model.PlayerAnimState
import com.example.model.SkinDef
import com.example.model.WorldId
import com.example.rendering.GameRenderer.drawStarShape
import com.example.rendering.GameRenderer.drawWorldBackdrop
import com.example.story.CameraSequenceController
import com.example.ui.theme.CrystalBlue
import com.example.ui.theme.CrystalCyan
import com.example.ui.theme.GoldHighlight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class CutsceneArtBundle(
    val worldArt: Map<WorldId, ImageBitmap> = emptyMap(),
    val fiveIslands: ImageBitmap? = null,
    val crystalTemple: ImageBitmap? = null,
    val hollowWind: ImageBitmap? = null,
    val explorerCottage: ImageBitmap? = null,
    val desertMural: ImageBitmap? = null
)

object CutsceneRenderer {

    private val ink = Color(0xFF140D0A)

    fun drawBeat(
        scope: DrawScope,
        beat: CutsceneBeat,
        beatElapsed: Float,
        beatProgress: Float,
        globalTime: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        art: CutsceneArtBundle = CutsceneArtBundle()
    ) = with(scope) {
        val w = size.width
        val h = size.height
        val cam = CameraSequenceController.sample(beat, beatProgress)
        val theme = WorldManager.config(beat.worldId)

        withTransform({
            scale(cam.zoom, cam.zoom, pivot = Offset(w * 0.5f, h * 0.48f))
            translate(left = -cam.offsetX, top = -cam.offsetY)
        }) {
            when (beat.visualScene) {
                CutsceneVisualScene.SKY_WORLD_AERIAL -> drawSkyWorldAerial(w, h, globalTime, beatProgress, art)
                CutsceneVisualScene.SKY_CRYSTAL_TEMPLE -> drawSkyCrystalTemple(w, h, globalTime, beatProgress, skin, expression, beat, art)
                CutsceneVisualScene.HOLLOW_WIND_DISASTER -> drawHollowWindDisaster(w, h, globalTime, beatProgress, art)
                CutsceneVisualScene.EXPLORER_HOME_MAP -> drawExplorerHomeMap(w, h, globalTime, beatProgress, skin, expression, beat, art)
                CutsceneVisualScene.EXPLORER_CLIFF_DEPARTURE -> drawCliffDeparture(w, h, globalTime, beatProgress, skin, expression, beat, art)
                CutsceneVisualScene.WORLD_ARRIVAL -> drawWorldArrival(w, h, globalTime, theme, skin, expression, beat, art)
                CutsceneVisualScene.LEVEL_SPOTLIGHT -> drawLevelSpotlight(w, h, globalTime, theme, skin, expression, beat, art)
                CutsceneVisualScene.GUARDIAN_CONFRONTATION -> drawGuardianConfrontation(w, h, globalTime, theme, skin, expression, beat, art)
                CutsceneVisualScene.ANCIENT_MURAL_REVEAL -> drawAncientMuralReveal(w, h, globalTime, beatProgress, skin, expression, beat, art)
                CutsceneVisualScene.PORTAL_ACTIVATION -> drawPortalActivation(w, h, globalTime, beatProgress, skin, expression, beat, art)
                CutsceneVisualScene.CRYSTAL_RECOVERY -> drawCrystalRecovery(w, h, globalTime, beatProgress, theme, skin, expression, beat, art)
                CutsceneVisualScene.FINAL_RESTORATION -> drawFinalRestoration(w, h, globalTime, beatProgress, skin, expression, beat, art)
            }
        }

        // Dynamic storm overlay (Hollow Wind lightning / blizzard drift)
        if (beat.showStormOverlay) {
            drawStormAtmosphere(w, h, globalTime, beat.worldId == WorldId.FROZEN_KINGDOM)
        }
    }

    private fun DrawScope.drawCoverImage(
        bitmap: ImageBitmap,
        dstLeft: Float,
        dstTop: Float,
        dstWidth: Float,
        dstHeight: Float,
        alpha: Float = 1f,
        focusY: Float = 0.48f
    ) {
        if (dstWidth <= 1f || dstHeight <= 1f) return
        val srcW = bitmap.width.toFloat()
        val srcH = bitmap.height.toFloat()
        val srcAspect = srcW / srcH
        val dstAspect = dstWidth / dstHeight

        val cropW: Float
        val cropH: Float
        val cropX: Float
        val cropY: Float
        if (srcAspect > dstAspect) {
            cropH = srcH
            cropW = srcH * dstAspect
            cropX = (srcW - cropW) * 0.5f
            cropY = 0f
        } else {
            cropW = srcW
            cropH = srcW / dstAspect
            cropX = 0f
            cropY = ((srcH - cropH) * focusY).coerceIn(0f, srcH - cropH)
        }

        drawImage(
            image = bitmap,
            srcOffset = IntOffset(cropX.roundToInt(), cropY.roundToInt()),
            srcSize = IntSize(cropW.roundToInt().coerceAtLeast(1), cropH.roundToInt().coerceAtLeast(1)),
            dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
            dstSize = IntSize(dstWidth.roundToInt().coerceAtLeast(1), dstHeight.roundToInt().coerceAtLeast(1)),
            alpha = alpha
        )
    }

    private fun DrawScope.drawBackdropArt(
        bitmap: ImageBitmap?,
        fallbackWorldId: WorldId,
        w: Float,
        h: Float,
        time: Float,
        darkenAlpha: Float = 0.18f,
        tintColor: Color = Color(0xFF06132B),
        showRays: Boolean = true,
        rayColor: Color = GoldHighlight,
        focusY: Float = 0.45f,
        driftScale: Float = 0.012f
    ) {
        if (bitmap != null) {
            val bleedX = w * 0.04f
            val bleedY = h * 0.04f
            val driftX = sin(time * 0.34f) * w * driftScale
            val driftY = cos(time * 0.25f) * h * (driftScale * 0.45f)
            drawCoverImage(
                bitmap = bitmap,
                dstLeft = -bleedX + driftX,
                dstTop = -bleedY + driftY,
                dstWidth = w + bleedX * 2f,
                dstHeight = h + bleedY * 2f,
                alpha = 1f,
                focusY = focusY
            )
            if (darkenAlpha > 0f) {
                drawRect(tintColor.copy(alpha = darkenAlpha))
            }
        } else {
            drawWorldBackdrop(
                WorldManager.config(fallbackWorldId),
                time,
                time * 12f,
                GraphicsQuality.HIGH,
                w,
                h,
                showCastle = fallbackWorldId == WorldId.SKY_KINGDOM || fallbackWorldId == WorldId.FROZEN_KINGDOM
            )
        }

        if (showRays) {
            drawSunbeams(w, h, time, rayColor)
        }

        // Subtle cinema edge vignette for foreground depth & title/dialogue legibility
        drawRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color(0x52040B1A),
                    Color.Transparent,
                    Color.Transparent,
                    Color(0x96040B1A)
                )
            )
        )
    }

    private fun DrawScope.drawSunbeams(w: Float, h: Float, time: Float, accent: Color) {
        for (i in 0 until 3) {
            val baseX = w * (0.18f + i * 0.30f) + sin(time * 0.38f + i * 1.3f) * 26f
            val beam = Path().apply {
                moveTo(baseX - w * 0.04f, -24f)
                lineTo(baseX + w * 0.07f, -24f)
                lineTo(baseX + w * 0.25f, h * 0.96f)
                lineTo(baseX + w * 0.04f, h * 0.96f)
                close()
            }
            drawPath(
                beam,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.14f),
                        accent.copy(alpha = 0.07f),
                        Color.Transparent
                    )
                )
            )
        }
    }

    private fun DrawScope.drawFloatingMotes(w: Float, h: Float, time: Float, color: Color, count: Int = 20) {
        for (i in 0 until count) {
            val px = ((i * 211.7f + sin(time * 0.72f + i * 0.9f) * 48f) % w + w) % w
            val py = (h - ((time * (16f + (i % 5) * 6f) + i * 87f) % (h * 0.92f))) + h * 0.04f
            val pulse = 0.30f + 0.70f * ((sin(time * 3.1f + i * 1.6f) + 1f) * 0.5f)
            val r = 2.0f + (i % 3) * 1.5f
            drawCircle(color.copy(alpha = pulse * 0.34f), r * 3.1f, Offset(px, py))
            drawCircle(Color.White.copy(alpha = pulse * 0.88f), r, Offset(px, py))
        }
    }

    private fun DrawScope.drawContactShadow(cx: Float, footY: Float, radiusX: Float, alpha: Float = 0.45f) {
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.Black.copy(alpha = alpha), Color.Transparent),
                center = Offset(cx, footY + 2f),
                radius = radiusX
            ),
            topLeft = Offset(cx - radiusX, footY - radiusX * 0.18f),
            size = Size(radiusX * 2f, radiusX * 0.38f)
        )
    }

    private fun DrawScope.drawHeroGrounded(
        cx: Float,
        feetY: Float,
        scale: Float,
        animState: PlayerAnimState,
        time: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        facingRight: Boolean = true,
        rimColor: Color = GoldHighlight
    ) {
        // Subtle cinematic rim light glow behind hero silhouette so they pop against rich painted art
        drawCircle(
            brush = Brush.radialGradient(
                listOf(rimColor.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(cx, feetY - scale * 22f),
                radius = scale * 38f
            ),
            radius = scale * 38f,
            center = Offset(cx, feetY - scale * 22f)
        )
        drawContactShadow(cx, feetY, scale * 22f, alpha = 0.52f)
        CharacterRenderer.drawExplorer(
            drawScope = this,
            centerX = cx,
            feetY = feetY,
            scale = scale,
            facingRight = facingRight,
            animState = animState,
            animTime = time,
            skin = skin,
            expression = expression
        )
    }

    private fun DrawScope.drawPaintedFloatingIsland(
        worldId: WorldId,
        worldArt: Map<WorldId, ImageBitmap>,
        cx: Float,
        cy: Float,
        iw: Float,
        ih: Float,
        time: Float,
        hasWaterfall: Boolean,
        glowAlpha: Float = 0.65f,
        bobPhase: Float = 0f,
        borderColor: Color = GoldHighlight
    ) {
        val theme = WorldManager.config(worldId)
        val bob = sin(time * 1.3f + bobPhase) * 6f
        val y = cy + bob
        val rx = iw * 0.5f
        val ry = ih * 0.60f

        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(theme.accentGlow).copy(alpha = 0.42f * glowAlpha), Color.Transparent),
                center = Offset(cx, y - ih * 0.08f),
                radius = maxOf(iw, ih) * 0.85f
            ),
            radius = maxOf(iw, ih) * 0.85f,
            center = Offset(cx, y - ih * 0.08f)
        )

        // Orbiting floating rock fragments
        for (k in listOf(-1f, 0.78f)) {
            val sx = cx + rx * k * 0.72f
            val sy = y + ih * (0.68f + if (k < 0f) 0.14f else 0.05f) + sin(time * 2.1f + k * 3f + bobPhase) * 4f
            val sr = iw * 0.055f
            val shard = Path().apply {
                moveTo(sx - sr, sy - sr * 0.3f)
                lineTo(sx + sr, sy - sr * 0.4f)
                lineTo(sx + sr * 0.5f, sy + sr * 0.9f)
                lineTo(sx - sr * 0.25f, sy + sr * 1.15f)
                close()
            }
            drawPath(shard, Brush.verticalGradient(listOf(Color(theme.platformBody), Color(theme.platformBodyDark))))
            drawPath(shard, ink.copy(alpha = 0.8f), style = Stroke(1.8f))
        }

        if (hasWaterfall) {
            val wfW = iw * 0.14f
            val fall = Path().apply {
                moveTo(cx - wfW * 0.55f, y + ih * 0.10f)
                lineTo(cx + wfW * 0.55f, y + ih * 0.10f)
                lineTo(cx + wfW * 0.28f, y + ih * 1.50f)
                lineTo(cx - wfW * 0.28f, y + ih * 1.50f)
                close()
            }
            drawPath(
                fall,
                Brush.verticalGradient(
                    listOf(Color(0xDD6AE4FF), Color(0x99E1F5FE), Color(0x22FFFFFF), Color.Transparent)
                )
            )
            for (s in 0..2) {
                val fy = y + ih * 0.20f + ((time * 72f + s * 28f) % (ih * 1.05f))
                val sx = cx + (s - 1) * wfW * 0.22f
                drawLine(Color(0xDDFFFFFF), Offset(sx, fy), Offset(sx, fy + 11f), strokeWidth = 2.2f, cap = StrokeCap.Round)
            }
            drawCircle(Color(0x66FFFFFF), iw * 0.10f + sin(time * 5f + bobPhase) * 3f, Offset(cx, y + ih * 0.30f))
        }

        // Sculpted layered cliff underside
        val rockBody = Path().apply {
            moveTo(cx - rx * 0.90f, y + ih * 0.04f)
            lineTo(cx + rx * 0.90f, y + ih * 0.04f)
            lineTo(cx + rx * 0.70f, y + ih * 0.44f)
            lineTo(cx + rx * 0.34f, y + ih * 0.74f)
            lineTo(cx + rx * 0.04f, y + ih * 0.98f)
            lineTo(cx - rx * 0.20f, y + ih * 0.80f)
            lineTo(cx - rx * 0.58f, y + ih * 0.52f)
            close()
        }
        drawPath(rockBody, Brush.verticalGradient(listOf(Color(theme.platformBody), Color(theme.platformBodyDark), ink)))
        val litFacet = Path().apply {
            moveTo(cx - rx * 0.86f, y + ih * 0.08f)
            lineTo(cx - rx * 0.12f, y + ih * 0.10f)
            lineTo(cx - rx * 0.18f, y + ih * 0.78f)
            lineTo(cx - rx * 0.56f, y + ih * 0.50f)
            close()
        }
        drawPath(litFacet, Color.White.copy(alpha = 0.12f))
        drawPath(rockBody, ink.copy(alpha = 0.88f), style = Stroke(2.6f, join = StrokeJoin.Round))

        // Painted medallion crown
        val artRect = Rect(cx - rx, y - ry * 1.16f, cx + rx, y + ih * 0.20f)
        val artPath = Path().apply {
            addRoundRect(RoundRect(artRect, CornerRadius(rx * 0.50f, ry * 0.46f)))
        }
        drawRoundRect(
            color = ink.copy(alpha = 0.50f),
            topLeft = Offset(artRect.left, artRect.top + 5f),
            size = artRect.size,
            cornerRadius = CornerRadius(rx * 0.50f, ry * 0.46f)
        )
        val img = worldArt[worldId]
        clipPath(artPath) {
            if (img != null) {
                drawCoverImage(img, artRect.left, artRect.top, artRect.width, artRect.height, focusY = 0.36f)
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color(theme.platformBodyDark).copy(alpha = 0.32f))
                    ),
                    topLeft = artRect.topLeft,
                    size = artRect.size
                )
            } else {
                drawRect(Brush.verticalGradient(listOf(Color(theme.skyTop), Color(theme.platformTop))), artRect.topLeft, artRect.size)
            }
        }
        drawPath(artPath, borderColor.copy(alpha = 0.94f), style = Stroke(3.6f, join = StrokeJoin.Round))
        drawPath(artPath, Color.White.copy(alpha = 0.62f), style = Stroke(1.4f, join = StrokeJoin.Round))
    }

    private fun DrawScope.drawEnergyStream(a: Offset, b: Offset, time: Float, color: Color, phase: Float) {
        val mid = Offset((a.x + b.x) * 0.5f, minOf(a.y, b.y) - 46f + sin(time * 1.7f + phase) * 8f)
        val path = Path().apply {
            moveTo(a.x, a.y)
            quadraticTo(mid.x, mid.y, b.x, b.y)
        }
        drawPath(path, color.copy(alpha = 0.28f), style = Stroke(11f, cap = StrokeCap.Round))
        drawPath(path, GoldHighlight.copy(alpha = 0.72f), style = Stroke(3.2f, cap = StrokeCap.Round))
        val t = (time * 0.45f + phase) % 1f
        val mt = 1f - t
        val ox = mt * mt * a.x + 2 * mt * t * mid.x + t * t * b.x
        val oy = mt * mt * a.y + 2 * mt * t * mid.y + t * t * b.y
        drawCircle(color.copy(alpha = 0.60f), 11f, Offset(ox, oy))
        drawCircle(Color.White, 4.5f, Offset(ox, oy))
    }

    private fun DrawScope.drawBirds(w: Float, h: Float, time: Float) {
        for (i in 0 until 7) {
            val bx = ((time * (40f + i * 8f) + i * w * 0.19f) % (w + 140f)) - 70f
            val by = h * (0.12f + (i % 3) * 0.08f) + sin(time * 2.8f + i) * 9f
            val flap = sin(time * 8.5f + i * 1.3f) * 6f
            val path = Path().apply {
                moveTo(bx - 12f, by + flap)
                quadraticTo(bx - 5f, by - 7f, bx, by)
                quadraticTo(bx + 5f, by - 7f, bx + 12f, by + flap)
            }
            drawPath(path, Color(0xEEFFFFFF), style = Stroke(2.4f, cap = StrokeCap.Round))
        }
    }

    private fun DrawScope.drawSkyCrystal(
        cx: Float,
        cy: Float,
        radius: Float,
        time: Float,
        cracked: Boolean,
        pulseAlpha: Float = 1f
    ) {
        val glow = radius * (2.35f + sin(time * 3.4f) * 0.16f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(
                    Color.White.copy(alpha = 0.88f * pulseAlpha),
                    (if (cracked) Color(0xFFE040FB) else CrystalCyan).copy(alpha = 0.56f * pulseAlpha),
                    Color.Transparent
                ),
                Offset(cx, cy),
                glow
            ),
            radius = glow,
            center = Offset(cx, cy)
        )

        // Rotating volumetric radiant rays
        for (i in 0 until 10) {
            val ang = time * 0.42f + i * (2.0 * PI / 10.0)
            val rIn = radius * 0.65f
            val rOut = radius * (if (i % 2 == 0) 2.25f else 1.50f)
            drawLine(
                color = (if (cracked) Color(0xFFFF80AB) else GoldHighlight).copy(alpha = 0.28f * pulseAlpha),
                start = Offset(cx + cos(ang).toFloat() * rIn, cy + sin(ang).toFloat() * rIn),
                end = Offset(cx + cos(ang).toFloat() * rOut, cy + sin(ang).toFloat() * rOut),
                strokeWidth = 5.5f,
                cap = StrokeCap.Round
            )
        }

        // Orbiting arcane halo rings
        drawArc(
            color = (if (cracked) Color(0xFFFF4081) else GoldHighlight).copy(alpha = 0.72f * pulseAlpha),
            startAngle = (time * 38f) % 360f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.28f, cy - radius * 0.36f),
            size = Size(radius * 2.56f, radius * 0.72f),
            style = Stroke(3.2f, cap = StrokeCap.Round)
        )
        drawArc(
            color = (if (cracked) Color(0xFFCE93D8) else Color.White).copy(alpha = 0.50f * pulseAlpha),
            startAngle = (-time * 52f) % 360f,
            sweepAngle = 190f,
            useCenter = false,
            topLeft = Offset(cx - radius * 1.05f, cy - radius * 0.28f),
            size = Size(radius * 2.10f, radius * 0.56f),
            style = Stroke(2.2f, cap = StrokeCap.Round)
        )

        val body = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx + radius * 0.58f, cy - radius * 0.16f)
            lineTo(cx + radius * 0.42f, cy + radius * 0.56f)
            lineTo(cx, cy + radius)
            lineTo(cx - radius * 0.42f, cy + radius * 0.56f)
            lineTo(cx - radius * 0.58f, cy - radius * 0.16f)
            close()
        }
        val grad = if (cracked) {
            listOf(Color(0xFFF3E5F5), Color(0xFFE040FB), Color(0xFF4A148C))
        } else {
            listOf(Color.White, CrystalCyan, CrystalBlue)
        }
        drawPath(body, Brush.verticalGradient(grad))

        // Crisp multi-faceted jewel planes
        val topLeftFacet = Path().apply {
            moveTo(cx, cy - radius)
            lineTo(cx - radius * 0.58f, cy - radius * 0.16f)
            lineTo(cx, cy - radius * 0.08f)
            close()
        }
        drawPath(topLeftFacet, Color.White.copy(alpha = 0.52f))
        val lowerRightFacet = Path().apply {
            moveTo(cx, cy - radius * 0.08f)
            lineTo(cx + radius * 0.58f, cy - radius * 0.16f)
            lineTo(cx + radius * 0.42f, cy + radius * 0.56f)
            lineTo(cx, cy + radius)
            close()
        }
        drawPath(lowerRightFacet, Color(0xFF0A2463).copy(alpha = 0.28f))

        drawPath(body, Color.White, style = Stroke(3.2f, join = StrokeJoin.Round))
        drawLine(Color(0xBBFFFFFF), Offset(cx, cy - radius), Offset(cx, cy + radius), strokeWidth = 2f)
        drawLine(
            Color(0xBBFFFFFF),
            Offset(cx - radius * 0.56f, cy - radius * 0.15f),
            Offset(cx + radius * 0.56f, cy - radius * 0.15f),
            strokeWidth = 2f
        )

        if (cracked) {
            drawLine(ink, Offset(cx - 10f, cy - radius * 0.66f), Offset(cx + 14f, cy - 6f), strokeWidth = 4.4f)
            drawLine(ink, Offset(cx + 14f, cy - 6f), Offset(cx - 16f, cy + radius * 0.48f), strokeWidth = 3.8f)
            drawLine(ink, Offset(cx + 14f, cy - 6f), Offset(cx + 28f, cy + radius * 0.34f), strokeWidth = 3.0f)
            drawLine(Color(0xFFFF80AB), Offset(cx - 8f, cy - radius * 0.64f), Offset(cx + 16f, cy - 6f), strokeWidth = 1.8f)
        }
    }

    private fun DrawScope.drawGroundedLedge(w: Float, h: Float, topY: Float, theme: WorldThemeConfig) {
        // Multi-strata carved stone/earth/ice ledge with beveled highlights
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(theme.platformBody), Color(theme.platformBodyDark), ink)
            ),
            topLeft = Offset(-28f, topY + 12f),
            size = Size(w + 56f, h - topY + 34f)
        )
        val tileW = (w / 7f).coerceAtLeast(82f)
        for (i in 0..7) {
            val tx = i * tileW - 14f
            drawLine(ink.copy(alpha = 0.32f), Offset(tx, topY + 26f), Offset(tx + 10f, h + 14f), strokeWidth = 2.6f)
            drawRoundRect(
                color = Color.White.copy(alpha = 0.09f),
                topLeft = Offset(tx + 10f, topY + 30f),
                size = Size(tileW - 24f, 18f),
                cornerRadius = CornerRadius(6f)
            )
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.16f),
                topLeft = Offset(tx + 16f, topY + 56f),
                size = Size(tileW - 28f, 14f),
                cornerRadius = CornerRadius(5f)
            )
        }
        // Rich top cap matching world biome
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(theme.platformTop), Color(theme.platformBody))),
            topLeft = Offset(-28f, topY),
            size = Size(w + 56f, 26f),
            cornerRadius = CornerRadius(10f)
        )
        drawLine(Color.White.copy(alpha = 0.50f), Offset(0f, topY + 3.5f), Offset(w, topY + 3.5f), strokeWidth = 3f)
        drawLine(Color(theme.platformOutline), Offset(0f, topY + 24f), Offset(w, topY + 24f), strokeWidth = 3f)

        // Overhanging biome tufts
        var tx = 20f
        while (tx < w - 16f) {
            drawCircle(Color(theme.platformOutline).copy(alpha = 0.35f), 8f, Offset(tx, topY + 24f))
            drawCircle(Color(theme.platformTop), 6.8f, Offset(tx, topY + 22f))
            tx += 44f
        }
    }

    private fun DrawScope.drawTorch(x: Float, y: Float, time: Float, scale: Float = 1f) {
        val flicker = sin(time * 16f + x * 0.1f) * 4f * scale
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x99FFAB00), Color(0x38FF5722), Color.Transparent),
                Offset(x, y - 16f * scale),
                74f * scale + flicker
            ),
            radius = 74f * scale + flicker,
            center = Offset(x, y - 16f * scale)
        )
        // Bronze bracket & handle
        drawRoundRect(Color(0xFF4E342E), Offset(x - 5f * scale, y), Size(10f * scale, 40f * scale), CornerRadius(3f))
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFFD4A054), Color(0xFF8D5524))),
            Offset(x - 13f * scale, y - 6f * scale),
            Size(26f * scale, 10f * scale),
            CornerRadius(4f)
        )
        drawRoundRect(ink, Offset(x - 13f * scale, y - 6f * scale), Size(26f * scale, 10f * scale), CornerRadius(4f), style = Stroke(2f))
        val flame = Path().apply {
            moveTo(x - 10f * scale, y - 4f * scale)
            quadraticTo(x - 8f * scale, y - 28f * scale + flicker, x, y - 38f * scale + flicker)
            quadraticTo(x + 8f * scale, y - 28f * scale - flicker * 0.5f, x + 10f * scale, y - 4f * scale)
            close()
        }
        drawPath(flame, Brush.verticalGradient(listOf(Color.White, Color(0xFFFFEE58), Color(0xFFFF6D00))))
    }

    private fun DrawScope.drawCrystalCluster(cx: Float, bottomY: Float, color: Color, scale: Float, time: Float) {
        val pulse = 0.72f + sin(time * 3.4f + cx * 0.03f) * 0.28f
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.36f * pulse), Color.Transparent), Offset(cx, bottomY - 36f * scale), 66f * scale),
            radius = 66f * scale, center = Offset(cx, bottomY - 36f * scale)
        )
        val specs = listOf(
            Triple(-16f, 44f, -0.26f),
            Triple(16f, 38f, 0.28f),
            Triple(0f, 64f, 0f)
        )
        specs.forEach { (dx, ch, rot) ->
            withTransform({
                rotate(rot * 57f, pivot = Offset(cx + dx * scale, bottomY))
            }) {
                val baseX = cx + dx * scale
                val halfW = 10f * scale
                val hgt = ch * scale
                val shard = Path().apply {
                    moveTo(baseX - halfW, bottomY)
                    lineTo(baseX - halfW * 0.72f, bottomY - hgt * 0.70f)
                    lineTo(baseX, bottomY - hgt)
                    lineTo(baseX + halfW * 0.72f, bottomY - hgt * 0.70f)
                    lineTo(baseX + halfW, bottomY)
                    close()
                }
                drawPath(shard, Brush.verticalGradient(listOf(Color.White, color, ink.copy(alpha = 0.65f))))
                drawPath(shard, Color.White.copy(alpha = 0.85f), style = Stroke(1.8f, join = StrokeJoin.Round))
            }
        }
    }

    // ============================================================================================
    // SCENE 1: OPENING AERIAL PANORAMA — PAINTED FIVE FLOATING ISLANDS
    // ============================================================================================
    private fun DrawScope.drawSkyWorldAerial(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.fiveIslands ?: art.worldArt[WorldId.SKY_KINGDOM],
            fallbackWorldId = WorldId.SKY_KINGDOM,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.08f,
            tintColor = Color(0xFF0A2454),
            showRays = true,
            rayColor = GoldHighlight,
            focusY = 0.48f,
            driftScale = 0.015f
        )

        // Subtle live glowing pulse beacons & moving energy motes over each of the 5 floating realms
        val nodes = listOf(
            Offset(w * 0.14f, h * 0.54f),
            Offset(w * 0.30f, h * 0.41f),
            Offset(w * 0.50f, h * 0.24f),
            Offset(w * 0.70f, h * 0.41f),
            Offset(w * 0.86f, h * 0.56f)
        )
        val nodeColors = listOf(Color(0xFF8CFF6A), Color(0xFF7BE8FF), GoldHighlight, Color(0xFFFFD166), Color(0xFFE040FB))
        if (art.fiveIslands == null) {
            for (i in 0 until nodes.lastIndex) {
                drawEnergyStream(nodes[i], nodes[i + 1], time, CrystalCyan, i * 0.25f)
            }
            val worldIds = listOf(WorldId.GREEN_FOREST, WorldId.FROZEN_KINGDOM, WorldId.SKY_KINGDOM, WorldId.LOST_DESERT, WorldId.CRYSTAL_CAVES)
            listOf(0, 4, 1, 3, 2).forEach { i ->
                drawPaintedFloatingIsland(worldIds[i], art.worldArt, nodes[i].x, nodes[i].y, w * 0.15f, h * 0.20f, time, i != 3, borderColor = nodeColors[i])
            }
        } else {
            // Animate shimmering energy motes traveling smoothly across the painted sky arcs!
            for (i in 0 until nodes.lastIndex) {
                drawEnergyStream(nodes[i], nodes[i + 1], time * 0.9f, nodeColors[i], i * 0.28f)
            }
            // Gentle pulsing crown radiance on the central Sky Kingdom spire
            val crownPulse = 0.55f + sin(time * 2.8f) * 0.25f
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.65f * crownPulse), GoldHighlight.copy(alpha = 0.30f * crownPulse), Color.Transparent), Offset(w * 0.50f, h * 0.16f), h * 0.22f),
                radius = h * 0.22f, center = Offset(w * 0.50f, h * 0.16f)
            )
        }

        drawFloatingMotes(w, h, time, GoldHighlight, count = 24)
        drawBirds(w, h, time)
    }

    // ============================================================================================
    // SCENE 2: ANCIENT SKY CRYSTAL SANCTUARY TEMPLE
    // ============================================================================================
    private fun DrawScope.drawSkyCrystalTemple(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.crystalTemple ?: art.worldArt[WorldId.SKY_KINGDOM],
            fallbackWorldId = WorldId.SKY_KINGDOM,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.10f,
            tintColor = Color(0xFF0B1F46),
            showRays = true,
            rayColor = GoldHighlight,
            focusY = 0.52f
        )

        val cx = w * 0.5f
        val crystalY = h * 0.35f + sin(time * 2.2f) * 8f

        // Five harmonic light beams radiating outward across the open sky colonnade
        val realmColors = listOf(Color(0xFF56D63F), Color(0xFF40EAFF), Color(0xFFFFD166), Color(0xFFE040FB), GoldHighlight)
        for (i in 0 until 5) {
            val ang = -PI * 0.86 + i * (PI * 0.72 / 4.0)
            val tx = cx + cos(ang).toFloat() * w * 0.44f
            val ty = crystalY + sin(ang).toFloat() * h * 0.32f
            drawLine(
                brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f), realmColors[i].copy(alpha = 0.52f), Color.Transparent), Offset(cx, crystalY), Offset(tx, ty)),
                start = Offset(cx, crystalY),
                end = Offset(tx, ty),
                strokeWidth = 6f,
                cap = StrokeCap.Round
            )
        }

        // Glow reflection onto the carved marble altar pedestal directly beneath
        drawCircle(
            Brush.radialGradient(listOf(CrystalCyan.copy(alpha = 0.48f), Color.Transparent), Offset(cx, h * 0.62f), h * 0.24f),
            radius = h * 0.24f, center = Offset(cx, h * 0.62f)
        )

        drawSkyCrystal(cx, crystalY, h * 0.165f, time, cracked = false)
        drawFloatingMotes(w, h, time, GoldHighlight, count = 20)

        if (beat.showCrystalCount > 0) {
            for (i in 0 until beat.showCrystalCount.coerceAtMost(5)) {
                val a = time * 2.1f + i * (2 * PI.toFloat() / 5f)
                val ox = cx + cos(a) * w * (0.145f - progress * 0.085f)
                val oy = crystalY + sin(a) * h * (0.105f - progress * 0.055f)
                drawCircle(realmColors[i].copy(alpha = 0.48f), 22f, Offset(ox, oy))
                drawStarShape(ox, oy, 13f, 6f, realmColors[i], Color.White)
            }
            drawHeroGrounded(
                w * beat.explorerX,
                h * beat.explorerY,
                (h / 265f).coerceIn(1.30f, 2.15f),
                beat.explorerAnim,
                time,
                skin,
                expression
            )
        }
    }

    // ============================================================================================
    // SCENE 3: THE HOLLOW WIND DISASTER
    // ============================================================================================
    private fun DrawScope.drawHollowWindDisaster(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.hollowWind ?: art.worldArt[WorldId.SKY_KINGDOM],
            fallbackWorldId = WorldId.SKY_KINGDOM,
            w = w,
            h = h,
            time = time * 1.4f,
            darkenAlpha = if (art.hollowWind != null) 0.16f else 0.72f,
            tintColor = Color(0xFF1A0636),
            showRays = false,
            driftScale = 0.018f
        )

        val cx = w * 0.5f
        val cy = h * 0.36f

        // Swirling wind vortex energy rings over the painted storm
        for (i in 0 until 5) {
            val r = h * (0.15f + i * 0.095f)
            val rot = time * (1.7f + i * 0.28f)
            drawArc(
                color = if (i % 2 == 0) Color(0xFFE040FB).copy(alpha = 0.26f) else Color(0xFF7B1FA2).copy(alpha = 0.32f),
                startAngle = (rot * 57f) % 360f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r * 0.50f),
                size = Size(r * 2f, r),
                style = Stroke(8f, cap = StrokeCap.Round)
            )
        }

        // Dynamic electric magenta lightning flashes
        if (sin(time * 9.5f) > 0.68f) {
            val lx = w * (0.26f + 0.48f * ((sin(time * 13f) + 1f) * 0.5f))
            val bolt = Path().apply {
                moveTo(lx, 0f)
                lineTo(lx - 26f, h * 0.22f)
                lineTo(lx + 18f, h * 0.38f)
                lineTo(lx - 14f, h * 0.64f)
            }
            drawPath(bolt, Color(0xAAE1BEE7), style = Stroke(8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(bolt, Color.White, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        if (progress < 0.45f) {
            val shakeX = sin(time * 54f) * 10f * (progress / 0.45f)
            drawSkyCrystal(cx + shakeX, cy, h * 0.165f, time * 2.8f, cracked = true)
        } else {
            val sp = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
            drawCircle(
                Color.White.copy(alpha = (1f - sp) * 0.90f),
                radius = sp * w * 0.68f,
                center = Offset(cx, cy),
                style = Stroke(16f * (1f - sp * 0.6f))
            )
            val shardColors = listOf(Color(0xFF56D63F), Color(0xFF40EAFF), Color(0xFFFFD166), Color(0xFFE040FB), Color(0xFFFFEE58))
            for (i in 0 until 5) {
                val ang = -PI * 0.90 + i * (PI * 0.80 / 4.0)
                val sx = cx + cos(ang).toFloat() * w * 0.44f * sp
                val sy = cy + sin(ang).toFloat() * h * 0.28f * sp + sp * h * 0.10f
                drawCircle(shardColors[i].copy(alpha = 0.58f), 28f, Offset(sx, sy))
                drawStarShape(sx, sy, 21f, 8.5f, shardColors[i], Color.White)
            }
        }
        drawFloatingMotes(w, h, time, Color(0xFFE1BEE7), count = 20)
    }

    // ============================================================================================
    // SCENE 4: EXPLORER COTTAGE & ANCIENT MAP DISCOVERY
    // ============================================================================================
    private fun DrawScope.drawExplorerHomeMap(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.explorerCottage,
            fallbackWorldId = WorldId.GREEN_FOREST,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.08f,
            tintColor = Color(0xFF281206),
            showRays = true,
            rayColor = Color(0xFFFFE082),
            focusY = 0.54f,
            driftScale = 0.008f
        )

        // Warm flickering hearth firelight bloom (far left fireplace)
        val fireFlicker = 0.72f + sin(time * 14f) * 0.20f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x66FF9800).copy(alpha = fireFlicker * 0.5f), Color.Transparent),
                Offset(w * 0.05f, h * 0.58f),
                h * 0.34f
            ),
            radius = h * 0.34f,
            center = Offset(w * 0.05f, h * 0.58f)
        )

        // Hanging lantern pulsing amber halo
        val lanternPulse = 0.80f + sin(time * 4.5f) * 0.16f
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x55FFD54F).copy(alpha = lanternPulse * 0.52f), Color.Transparent),
                Offset(w * 0.70f, h * 0.24f),
                h * 0.26f
            ),
            radius = h * 0.26f,
            center = Offset(w * 0.70f, h * 0.24f)
        )

        // Glowing magical map aura shimmering right over the carved oak table map!
        val mapCenter = Offset(w * 0.55f, h * 0.62f)
        val mapPulse = 0.55f + sin(time * 4.2f) * 0.35f
        drawCircle(
            Brush.radialGradient(
                listOf(CrystalCyan.copy(alpha = 0.55f * mapPulse * (0.4f + progress * 0.6f)), GoldHighlight.copy(alpha = 0.25f * mapPulse), Color.Transparent),
                mapCenter,
                h * 0.22f
            ),
            radius = h * 0.22f,
            center = mapCenter
        )
        // Floating glowing 5-island holo constellation hovering gently above the parchment map
        val pts = listOf(-0.08f to -0.02f, -0.04f to -0.07f, 0f to -0.09f, 0.04f to -0.07f, 0.08f to -0.02f)
        val cols = listOf(Color(0xFF56D63F), Color(0xFF40EAFF), GoldHighlight, Color(0xFFFFA726), Color(0xFFE040FB))
        pts.forEachIndexed { idx, (dx, dy) ->
            val p = Offset(mapCenter.x + w * dx, mapCenter.y + h * dy + sin(time * 3f + idx) * 3f)
            drawCircle(cols[idx].copy(alpha = 0.58f * mapPulse), 11f, p)
            drawCircle(Color.White, 3.8f, p)
            if (idx < pts.lastIndex) {
                val n = pts[idx + 1]
                val np = Offset(mapCenter.x + w * n.first, mapCenter.y + h * n.second + sin(time * 3f + idx + 1) * 3f)
                drawLine(GoldHighlight.copy(alpha = 0.65f * mapPulse), p, np, strokeWidth = 2f)
            }
        }

        drawFloatingMotes(w, h, time, Color(0xFFFFE082), count = 18)

        drawHeroGrounded(
            w * beat.explorerX,
            h * (beat.explorerY + 0.04f),
            (h / 235f).coerceIn(1.45f, 2.35f),
            beat.explorerAnim,
            time,
            skin,
            expression,
            rimColor = Color(0xFFFFD54F)
        )
    }

    // ============================================================================================
    // SCENE 5: CLIFF DEPARTURE TO GREEN FOREST
    // ============================================================================================
    private fun DrawScope.drawCliffDeparture(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[WorldId.GREEN_FOREST],
            fallbackWorldId = WorldId.GREEN_FOREST,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.18f,
            tintColor = Color(0xFF0A2444),
            showRays = true,
            rayColor = Color(0xFFCCFF90)
        )
        drawBirds(w, h, time)
        drawFloatingMotes(w, h, time, Color(0xFFB9F6CA), count = 18)

        // Distant floating Green Forest island medallion on the horizon
        drawPaintedFloatingIsland(
            worldId = WorldId.GREEN_FOREST,
            worldArt = art.worldArt,
            cx = w * 0.74f,
            cy = h * 0.43f,
            iw = w * 0.24f,
            ih = h * 0.28f,
            time = time,
            hasWaterfall = true,
            glowAlpha = 0.90f,
            borderColor = Color(0xFF9BFF78)
        )

        // Sculpted mossy departure cliff ledge with stone strata & wooden signpost
        val cliffY = h * 0.72f
        val cliff = Path().apply {
            moveTo(-24f, cliffY)
            lineTo(w * 0.42f, cliffY)
            lineTo(w * 0.37f, h * 0.89f)
            lineTo(w * 0.44f, h + 18f)
            lineTo(-24f, h + 18f)
            close()
        }
        drawPath(cliff, Brush.verticalGradient(listOf(Color(0xFF8A5A32), Color(0xFF4D2E15), ink)))
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFF6FE34F), Color(0xFF2E9C3C))),
            Offset(-24f, cliffY - 6f),
            Size(w * 0.44f, 24f),
            CornerRadius(12f)
        )
        drawLine(Color(0xFFD9FFA8), Offset(0f, cliffY - 2f), Offset(w * 0.40f, cliffY - 2f), strokeWidth = 3f)
        drawPath(cliff, ink, style = Stroke(3.2f, join = StrokeJoin.Round))

        // Wooden directional adventure signpost
        val sx = w * 0.08f
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF794A23), Color(0xFF4A2B11))), Offset(sx, cliffY - 82f), Size(12f, 78f))
        val arrow = Path().apply {
            moveTo(sx - 20f, cliffY - 70f)
            lineTo(sx + 48f, cliffY - 70f)
            lineTo(sx + 62f, cliffY - 58f)
            lineTo(sx + 48f, cliffY - 46f)
            lineTo(sx - 20f, cliffY - 46f)
            close()
        }
        drawPath(arrow, Brush.verticalGradient(listOf(Color(0xFFBE7B3E), Color(0xFF794A23))))
        drawPath(arrow, ink, style = Stroke(2.4f, join = StrokeJoin.Round))

        val walkX = w * (beat.explorerX + progress * 0.08f)
        drawHeroGrounded(
            walkX,
            cliffY,
            (h / 252f).coerceIn(1.35f, 2.25f),
            beat.explorerAnim,
            time,
            skin,
            expression
        )
    }

    // ============================================================================================
    // SCENE 6: WORLD ARRIVAL (ALL 5 WORLDS)
    // ============================================================================================
    private fun DrawScope.drawWorldArrival(
        w: Float,
        h: Float,
        time: Float,
        theme: WorldThemeConfig,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[beat.worldId],
            fallbackWorldId = beat.worldId,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.16f,
            showRays = true,
            rayColor = Color(theme.accentGlow)
        )
        drawFloatingMotes(w, h, time, Color(theme.accentGlow), count = 20)
        drawGroundedLedge(w, h, h * 0.72f, theme)

        // Foreground world accents (crystals in Crystal Caves / ice spikes in Frozen / etc.)
        if (beat.worldId == WorldId.CRYSTAL_CAVES) {
            drawCrystalCluster(w * 0.90f, h * 0.73f, Color(0xFFE040FB), 1.15f, time)
            drawCrystalCluster(w * 0.08f, h * 0.73f, CrystalCyan, 0.85f, time + 1.2f)
        } else if (beat.worldId == WorldId.FROZEN_KINGDOM) {
            drawCrystalCluster(w * 0.91f, h * 0.73f, Color(0xFF7BE8FF), 1.05f, time)
        }

        drawPaintedFloatingIsland(
            worldId = beat.worldId,
            worldArt = art.worldArt,
            cx = w * 0.75f,
            cy = h * 0.37f,
            iw = w * 0.20f,
            ih = h * 0.24f,
            time = time,
            hasWaterfall = beat.worldId != WorldId.LOST_DESERT,
            glowAlpha = 0.88f,
            borderColor = Color(theme.accentGlow)
        )

        drawHeroGrounded(
            w * beat.explorerX,
            h * beat.explorerY,
            (h / 252f).coerceIn(1.35f, 2.25f),
            beat.explorerAnim,
            time,
            skin,
            expression,
            rimColor = Color(theme.accentGlow)
        )
    }

    // ============================================================================================
    // SCENE 7: LEVEL SPOTLIGHT LANDMARKS (UPGRADED MODELS ACROSS ALL 5 WORLDS)
    // ============================================================================================
    private fun DrawScope.drawOrnateArchway(cx: Float, bottomY: Float, aw: Float, ah: Float, theme: WorldThemeConfig, time: Float) {
        val left = cx - aw * 0.5f
        val top = bottomY - ah
        // Stepped plinth base
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(theme.platformBody), Color(theme.platformBodyDark))),
            Offset(left - 18f, bottomY - 18f),
            Size(aw + 36f, 22f),
            CornerRadius(6f)
        )
        drawRoundRect(ink, Offset(left - 18f, bottomY - 18f), Size(aw + 36f, 22f), CornerRadius(6f), style = Stroke(2.6f))

        // Main carved stone facade
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(theme.platformBody), Color(theme.platformBodyDark))),
            Offset(left, top + 20f),
            Size(aw, ah - 32f),
            CornerRadius(16f)
        )
        // Twin flanking fluted pillars
        for (px in listOf(left + 12f, left + aw - 32f)) {
            drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent, Color.Black.copy(alpha = 0.35f))), Offset(px, top + 28f), Size(20f, ah - 46f))
            drawLine(GoldHighlight.copy(alpha = 0.8f), Offset(px - 2f, top + 34f), Offset(px + 22f, top + 34f), strokeWidth = 4f)
            drawLine(GoldHighlight.copy(alpha = 0.8f), Offset(px - 2f, bottomY - 26f), Offset(px + 22f, bottomY - 26f), strokeWidth = 4f)
        }

        // Grand glowing sanctuary doorway arch
        val door = Path().apply {
            moveTo(cx - aw * 0.25f, bottomY - 14f)
            lineTo(cx - aw * 0.25f, top + ah * 0.44f)
            quadraticTo(cx, top + ah * 0.16f, cx + aw * 0.25f, top + ah * 0.44f)
            lineTo(cx + aw * 0.25f, bottomY - 14f)
            close()
        }
        drawPath(door, Brush.verticalGradient(listOf(Color(0xFF0A245C), Color(theme.accentGlow).copy(alpha = 0.72f))))
        drawPath(door, Color(theme.accentGlow), style = Stroke(3.6f))
        drawRoundRect(ink, Offset(left, top + 20f), Size(aw, ah - 32f), CornerRadius(16f), style = Stroke(3.2f))

        // Flanking animated braziers & crowning keystone crystal
        drawTorch(left - 24f, bottomY - 40f, time, scale = 0.82f)
        drawTorch(left + aw + 24f, bottomY - 40f, time + 0.9f, scale = 0.82f)
        drawSkyCrystal(cx, top + 16f, 22f + sin(time * 3f) * 2f, time, cracked = false, pulseAlpha = 0.95f)
    }

    private fun DrawScope.drawMuralSlab(x: Float, y: Float, mw: Float, mh: Float, time: Float) {
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFFEBC28A), Color(0xFFB37133), Color(0xFF6B3C14))),
            Offset(x, y),
            Size(mw, mh),
            CornerRadius(14f)
        )
        drawRoundRect(GoldHighlight.copy(alpha = 0.78f), Offset(x + 12f, y + 12f), Size(mw - 24f, mh - 24f), CornerRadius(10f), style = Stroke(3f))
        drawRoundRect(ink, Offset(x, y), Size(mw, mh), CornerRadius(14f), style = Stroke(4.2f))
        drawCircle(Color(0xFF280D47).copy(alpha = 0.82f), mh * 0.23f, Offset(x + mw * 0.5f, y + mh * 0.62f))
        drawArc(
            color = Color(0xFFCE93D8).copy(alpha = 0.68f),
            startAngle = (time * 34f) % 360f,
            sweepAngle = 215f,
            useCenter = false,
            topLeft = Offset(x + mw * 0.5f - mh * 0.17f, y + mh * 0.62f - mh * 0.17f),
            size = Size(mh * 0.34f, mh * 0.34f),
            style = Stroke(3.2f, cap = StrokeCap.Round)
        )
        drawSkyCrystal(x + mw * 0.5f, y + mh * 0.34f, mh * 0.20f, time, cracked = false, pulseAlpha = 0.95f)
        drawTorch(x - 24f, y + mh * 0.54f, time, scale = 0.88f)
        drawTorch(x + mw + 24f, y + mh * 0.54f, time + 0.8f, scale = 0.88f)
    }

    private fun DrawScope.drawPortalGate(
        cx: Float,
        cy: Float,
        r: Float,
        time: Float,
        active: Float,
        art: CutsceneArtBundle
    ) {
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0xFFFFEE58).copy(alpha = 0.85f * active), Color(0xFFE040FB).copy(alpha = 0.55f * active), Color.Transparent),
                Offset(cx, cy), r * 2.05f
            ),
            radius = r * 2.05f, center = Offset(cx, cy)
        )
        val innerPath = Path().apply {
            addOval(Rect(cx - r * 0.92f, cy - r * 0.92f, cx + r * 0.92f, cy + r * 0.92f))
        }
        clipPath(innerPath) {
            val portalDest = art.fiveIslands ?: art.worldArt[WorldId.SKY_KINGDOM]
            if (portalDest != null) {
                drawCoverImage(portalDest, cx - r, cy - r, r * 2f, r * 2f, alpha = (0.40f + 0.60f * active))
            } else {
                drawCircle(Color(0xFF1A237E), r, Offset(cx, cy))
            }
            drawArc(
                color = CrystalCyan.copy(alpha = 0.82f * active),
                startAngle = (time * 95f) % 360f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.72f, cy - r * 0.72f),
                size = Size(r * 1.44f, r * 1.44f),
                style = Stroke(7f, cap = StrokeCap.Round)
            )
            drawArc(
                color = GoldHighlight.copy(alpha = 0.85f * active),
                startAngle = (-time * 135f) % 360f,
                sweepAngle = 190f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.48f, cy - r * 0.48f),
                size = Size(r * 0.96f, r * 0.96f),
                style = Stroke(5f, cap = StrokeCap.Round)
            )
        }
        // Sculpted stone portal arch ring with glowing runes
        drawCircle(Color(0xFF37474F), r * 1.07f, Offset(cx, cy), style = Stroke(24f))
        drawCircle(Color(0xFF90A4AE), r * 1.07f, Offset(cx, cy), style = Stroke(14f))
        drawCircle(ink, r * 1.19f, Offset(cx, cy), style = Stroke(3.2f))
        drawCircle(ink, r * 0.94f, Offset(cx, cy), style = Stroke(2.6f))
        for (i in 0 until 8) {
            val a = time * 0.45f + i * (PI / 4.0)
            val rx = cx + cos(a).toFloat() * r * 1.07f
            val ry = cy + sin(a).toFloat() * r * 1.07f
            drawCircle(if (i % 2 == 0) CrystalCyan else GoldHighlight, 5f, Offset(rx, ry))
        }
    }

    private fun DrawScope.drawLevelSpotlight(
        w: Float,
        h: Float,
        time: Float,
        theme: WorldThemeConfig,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[beat.worldId],
            fallbackWorldId = beat.worldId,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.22f,
            showRays = true,
            rayColor = Color(theme.accentGlow)
        )
        drawFloatingMotes(w, h, time, Color(theme.accentGlow), count = 18)
        drawGroundedLedge(w, h, h * 0.72f, theme)

        val lx = w * 0.71f
        val ly = h * 0.72f
        drawCircle(
            Brush.radialGradient(listOf(Color(theme.accentGlow).copy(alpha = 0.34f), Color.Transparent), Offset(lx, ly - 58f), h * 0.30f),
            radius = h * 0.30f, center = Offset(lx, ly - 58f)
        )
        drawContactShadow(lx, ly, 58f, alpha = 0.48f)

        when (beat.spotlightKind) {
            "creature" -> {
                val mob = EnemyState(EnemyDef("spot_mob", EnemyKind.MUSHROOM, lx - 28f, ly - 48f, lx, lx, 0f), width = 60f, height = 48f, animTime = time)
                with(GameRenderer) { drawEnemy(mob, time) }
            }
            "symbols" -> {
                // Carved stepped ancient runic obelisk
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF78909C), Color(0xFF37474F))), Offset(lx - 54f, ly - 18f), Size(108f, 20f), CornerRadius(6f))
                val obelisk = Path().apply {
                    moveTo(lx - 38f, ly - 14f)
                    lineTo(lx - 26f, ly - 142f)
                    lineTo(lx, ly - 172f)
                    lineTo(lx + 26f, ly - 142f)
                    lineTo(lx + 38f, ly - 14f)
                    close()
                }
                drawPath(obelisk, Brush.verticalGradient(listOf(Color(0xFF90A4AE), Color(0xFF455A64), Color(0xFF263238))))
                drawPath(obelisk, ink, style = Stroke(3.2f, join = StrokeJoin.Round))
                drawCircle(Color(theme.accentGlow).copy(alpha = 0.72f), 26f + sin(time * 4f) * 3f, Offset(lx, ly - 92f), style = Stroke(3.6f))
                drawStarShape(lx, ly - 92f, 18f, 7f, Color(theme.accentGlow), Color.White)
            }
            "bridge" -> {
                // Detailed suspension rope bridge with braided ropes & twin posts
                for (px in listOf(lx - 116f, lx + 104f)) {
                    drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF9E622C), Color(0xFF4D2B10))), Offset(px, ly - 78f), Size(14f, 78f), CornerRadius(4f))
                    drawCircle(GoldHighlight, 6f, Offset(px + 7f, ly - 78f))
                    drawRoundRect(ink, Offset(px, ly - 78f), Size(14f, 78f), CornerRadius(4f), style = Stroke(2.2f))
                }
                val rope = Path().apply {
                    moveTo(lx - 109f, ly - 66f)
                    quadraticTo(lx, ly - 24f, lx + 111f, ly - 66f)
                }
                drawPath(rope, Color(0xFFE7BC82), style = Stroke(4.5f, cap = StrokeCap.Round))
                for (i in 0..5) {
                    val px = lx - 104f + i * 38f
                    val gap = if (i == 2) 26f else 0f
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFFC27B3B), Color(0xFF633915))),
                        Offset(px, ly - 24f + gap),
                        Size(32f, 13f),
                        CornerRadius(4f)
                    )
                    drawRoundRect(ink, Offset(px, ly - 24f + gap), Size(32f, 13f), CornerRadius(4f), style = Stroke(2f))
                }
            }
            "portal" -> drawPortalGate(lx, ly - 80f, h * 0.165f, time, 1f, art)
            "mural" -> drawMuralSlab(lx - 74f, ly - 152f, 148f, 150f, time)
            "temple", "ice_castle", "ruins", "ice" -> drawOrnateArchway(lx, ly, 144f, 160f, theme, time)
        }

        drawHeroGrounded(
            w * beat.explorerX,
            h * beat.explorerY,
            (h / 252f).coerceIn(1.35f, 2.25f),
            beat.explorerAnim,
            time,
            skin,
            expression,
            rimColor = Color(theme.accentGlow)
        )
    }

    // ============================================================================================
    // SCENE 8: GUARDIAN CONFRONTATION (ALL 5 WORLDS)
    // ============================================================================================
    private fun DrawScope.drawGuardianConfrontation(
        w: Float,
        h: Float,
        time: Float,
        theme: WorldThemeConfig,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[beat.worldId],
            fallbackWorldId = beat.worldId,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.36f,
            tintColor = Color(0xFF0A0D24),
            showRays = false
        )
        drawFloatingMotes(w, h, time, Color(theme.accentGlow), count = 18)
        drawGroundedLedge(w, h, h * 0.72f, theme)

        drawHeroGrounded(
            w * beat.explorerX,
            h * beat.explorerY,
            (h / 248f).coerceIn(1.35f, 2.28f),
            beat.explorerAnim,
            time,
            skin,
            expression,
            rimColor = CrystalCyan
        )

        val kind = when (beat.worldId) {
            WorldId.GREEN_FOREST -> EnemyKind.CRYSTAL_GOLEM
            WorldId.FROZEN_KINGDOM -> EnemyKind.SKY_KNIGHT
            WorldId.LOST_DESERT -> EnemyKind.DESERT_GUARDIAN
            WorldId.CRYSTAL_CAVES -> EnemyKind.CRYSTAL_GOLEM
            WorldId.SKY_KINGDOM -> EnemyKind.BOSS_WARDEN
        }
        val gw = if (kind == EnemyKind.BOSS_WARDEN) 152f else 104f
        val gh = if (kind == EnemyKind.BOSS_WARDEN) 164f else 116f
        val gx = w * 0.66f
        val gy = h * 0.72f - gh
        val gCenter = Offset(gx + gw * 0.5f, gy + gh * 0.5f)

        // Epic Guardian arcane aura & dual counter-rotating rings
        drawContactShadow(gCenter.x, h * 0.72f, gw * 0.65f, alpha = 0.58f)
        drawCircle(
            Brush.radialGradient(listOf(Color(theme.accentGlow).copy(alpha = 0.58f), Color.Transparent), gCenter, gh * 1.18f),
            radius = gh * 1.18f, center = gCenter
        )
        drawArc(
            color = Color(theme.accentGlow).copy(alpha = 0.76f),
            startAngle = (time * 48f) % 360f,
            sweepAngle = 250f,
            useCenter = false,
            topLeft = Offset(gCenter.x - gh * 0.74f, gCenter.y - gh * 0.74f),
            size = Size(gh * 1.48f, gh * 1.48f),
            style = Stroke(4.2f, cap = StrokeCap.Round)
        )
        drawArc(
            color = GoldHighlight.copy(alpha = 0.55f),
            startAngle = (-time * 62f) % 360f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(gCenter.x - gh * 0.58f, gCenter.y - gh * 0.58f),
            size = Size(gh * 1.16f, gh * 1.16f),
            style = Stroke(2.8f, cap = StrokeCap.Round)
        )

        val gState = EnemyState(
            def = EnemyDef("guardian", kind, gx, gy, 0f, 0f, 0f),
            width = gw, height = gh, facingRight = false, animTime = time
        )
        with(GameRenderer) { drawEnemy(gState, time) }
    }

    // ============================================================================================
    // SCENE 9: LOST DESERT ANCIENT MURAL REVEAL
    // ============================================================================================
    private fun DrawScope.drawAncientMuralReveal(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.desertMural ?: art.worldArt[WorldId.LOST_DESERT],
            fallbackWorldId = WorldId.LOST_DESERT,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.10f,
            tintColor = Color(0xFF281203),
            showRays = true,
            rayColor = GoldHighlight,
            focusY = 0.50f,
            driftScale = 0.008f
        )

        // Flickering warm light blooms on the painted chamber wall torches
        val flick = 0.78f + sin(time * 14f) * 0.18f
        drawCircle(
            Brush.radialGradient(listOf(Color(0x55FFAB00).copy(alpha = flick * 0.55f), Color.Transparent), Offset(w * 0.90f, h * 0.45f), h * 0.28f),
            radius = h * 0.28f, center = Offset(w * 0.90f, h * 0.45f)
        )
        drawCircle(
            Brush.radialGradient(listOf(Color(0x44FFAB00).copy(alpha = flick * 0.5f), Color.Transparent), Offset(w * 0.10f, h * 0.46f), h * 0.24f),
            radius = h * 0.24f, center = Offset(w * 0.10f, h * 0.46f)
        )

        // Radiant mystic seal pulsing right over the central carved sun mural!
        val muralCenter = Offset(w * 0.60f, h * 0.43f)
        val glowStrength = (0.35f + progress * 0.65f)
        drawCircle(
            Brush.radialGradient(
                listOf(GoldHighlight.copy(alpha = 0.42f * glowStrength), CrystalCyan.copy(alpha = 0.20f * glowStrength), Color.Transparent),
                muralCenter, h * 0.34f
            ),
            radius = h * 0.34f, center = muralCenter
        )
        drawArc(
            color = GoldHighlight.copy(alpha = 0.75f * glowStrength),
            startAngle = (time * 36f) % 360f,
            sweepAngle = 220f,
            useCenter = false,
            topLeft = Offset(muralCenter.x - h * 0.14f, muralCenter.y - h * 0.14f),
            size = Size(h * 0.28f, h * 0.28f),
            style = Stroke(3.2f, cap = StrokeCap.Round)
        )

        drawFloatingMotes(w, h, time, GoldHighlight, count = 24)

        drawHeroGrounded(
            w * beat.explorerX,
            h * (beat.explorerY + 0.04f),
            (h / 245f).coerceIn(1.38f, 2.30f),
            PlayerAnimState.IDLE,
            time,
            skin,
            expression,
            rimColor = GoldHighlight
        )
    }

    // ============================================================================================
    // SCENE 10: CRYSTAL CAVES PORTAL ACTIVATION
    // ============================================================================================
    private fun DrawScope.drawPortalActivation(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[WorldId.CRYSTAL_CAVES],
            fallbackWorldId = WorldId.CRYSTAL_CAVES,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.22f,
            tintColor = Color(0xFF14062E),
            showRays = true,
            rayColor = Color(0xFFE040FB)
        )
        drawFloatingMotes(w, h, time, Color(0xFFE040FB), count = 24)
        drawGroundedLedge(w, h, h * 0.74f, WorldManager.config(WorldId.CRYSTAL_CAVES))
        drawCrystalCluster(w * 0.10f, h * 0.75f, CrystalCyan, 1.0f, time)
        drawCrystalCluster(w * 0.91f, h * 0.75f, Color(0xFFE040FB), 1.25f, time + 1.4f)

        val pcx = w * 0.65f
        val pcy = h * 0.44f
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFFE040FB).copy(alpha = 0.45f), Color.Transparent), Offset(pcx, h * 0.76f), w * 0.20f),
            radius = w * 0.20f, center = Offset(pcx, h * 0.76f)
        )
        drawPortalGate(pcx, pcy, h * 0.225f, time, progress.coerceIn(0.30f, 1f), art)

        drawHeroGrounded(
            w * beat.explorerX,
            h * beat.explorerY,
            (h / 252f).coerceIn(1.35f, 2.25f),
            PlayerAnimState.IDLE,
            time,
            skin,
            expression,
            rimColor = Color(0xFFE040FB)
        )
    }

    // ============================================================================================
    // SCENE 11: CRYSTAL FRAGMENT RECOVERY (ALL 5 WORLDS)
    // ============================================================================================
    private fun DrawScope.drawCrystalRecovery(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        theme: WorldThemeConfig,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.worldArt[beat.worldId],
            fallbackWorldId = beat.worldId,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.18f,
            showRays = true,
            rayColor = GoldHighlight
        )
        drawFloatingMotes(w, h, time, GoldHighlight, count = 26)
        val cx = w * 0.5f
        val floatY = h * (0.28f + progress * 0.16f) + sin(time * 3.8f) * 8f

        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.78f), Color(theme.accentGlow).copy(alpha = 0.48f), Color.Transparent), Offset(cx, floatY), h * 0.48f),
            radius = h * 0.48f, center = Offset(cx, floatY)
        )
        drawSkyCrystal(cx, floatY, h * 0.135f, time, cracked = false)
        for (i in 0 until 6) {
            val a = time * 2.4f + i * (PI.toFloat() / 3f)
            drawStarShape(cx + cos(a) * h * 0.22f, floatY + sin(a) * h * 0.14f, 13f, 5.5f, GoldHighlight, Color.White)
        }

        drawGroundedLedge(w, h, h * 0.74f, theme)
        drawCircle(
            Brush.radialGradient(listOf(Color(theme.accentGlow).copy(alpha = 0.48f), Color.Transparent), Offset(cx, h * 0.76f), w * 0.18f),
            radius = w * 0.18f, center = Offset(cx, h * 0.76f)
        )
        drawHeroGrounded(
            cx,
            h * beat.explorerY,
            (h / 244f).coerceIn(1.38f, 2.30f),
            PlayerAnimState.VICTORY,
            time,
            skin,
            expression,
            rimColor = GoldHighlight
        )
    }

    // ============================================================================================
    // SCENE 12: FINAL SKY CRYSTAL RESTORATION
    // ============================================================================================
    private fun DrawScope.drawFinalRestoration(
        w: Float,
        h: Float,
        time: Float,
        progress: Float,
        skin: SkinDef,
        expression: CharacterExpression,
        beat: CutsceneBeat,
        art: CutsceneArtBundle
    ) {
        drawBackdropArt(
            bitmap = art.fiveIslands ?: art.worldArt[WorldId.SKY_KINGDOM],
            fallbackWorldId = WorldId.SKY_KINGDOM,
            w = w,
            h = h,
            time = time,
            darkenAlpha = 0.12f,
            tintColor = Color(0xFF0A1D44),
            showRays = true,
            rayColor = GoldHighlight
        )
        drawFloatingMotes(w, h, time, GoldHighlight, count = 30)
        val cx = w * 0.5f
        val cy = h * 0.32f

        // Expanding concentric golden harmony shockwaves
        for (k in 0..1) {
            val waveR = ((time * 95f + k * w * 0.34f) % (w * 0.68f))
            drawCircle(GoldHighlight.copy(alpha = 0.45f * (1f - waveR / (w * 0.68f))), waveR, Offset(cx, cy), style = Stroke(8f))
        }

        drawSkyCrystal(cx, cy + sin(time * 2.4f) * 6f, h * 0.175f, time, cracked = false)

        // Radiant golden marble sanctuary platform for the victorious Explorer
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFFFFF6D1), GoldHighlight, Color(0xFFD9901A))),
            Offset(cx - w * 0.19f, h * 0.77f),
            Size(w * 0.38f, 26f),
            CornerRadius(14f)
        )
        drawRoundRect(ink, Offset(cx - w * 0.19f, h * 0.77f), Size(w * 0.38f, 26f), CornerRadius(14f), style = Stroke(3f))

        drawHeroGrounded(
            cx,
            h * beat.explorerY,
            (h / 248f).coerceIn(1.38f, 2.25f),
            PlayerAnimState.VICTORY,
            time,
            skin,
            expression,
            rimColor = GoldHighlight
        )
    }

    private fun DrawScope.drawStormAtmosphere(w: Float, h: Float, time: Float, isSnow: Boolean) {
        if (!isSnow) {
            drawRect(Color(0x36120524))
            for (i in 0 until 20) {
                val x = (w - ((time * 420f + i * 110f) % (w + 160f))) + 80f
                val y = (time * 180f + i * 73f) % h
                drawLine(Color(0x66E1BEE7), Offset(x, y), Offset(x - 44f, y + 18f), strokeWidth = 2.6f)
            }
        } else {
            for (i in 0 until 28) {
                val x = w - ((time * 145f + i * 97f) % w)
                val y = (time * 125f + i * 67f) % h
                drawCircle(Color(0xC2FFFFFF), (i % 3 + 2).toFloat(), Offset(x, y))
            }
        }
    }
}
