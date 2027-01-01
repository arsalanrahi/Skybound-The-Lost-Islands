package com.example.rendering

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.game.Player
import com.example.model.CharacterExpression
import com.example.model.HatStyle
import com.example.model.PlayerAnimState
import com.example.model.SkinDef
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object CharacterRenderer {

    /**
     * Renders a crisp, density-independent close-up portrait of the explorer's face, hair/hat,
     * and scarf collar centered inside a circular HUD badge or cutscene dialogue ring.
     */
    fun drawExplorerPortrait(
        drawScope: DrawScope,
        diameter: Float,
        skin: SkinDef,
        animTime: Float = 0f,
        expression: CharacterExpression = CharacterExpression.NEUTRAL
    ) {
        val s = diameter / 54f
        drawExplorer(
            drawScope = drawScope,
            centerX = diameter * 0.5f - 1f * s,
            feetY = diameter * 0.5f + 53.5f * s,
            scale = s,
            facingRight = true,
            animState = PlayerAnimState.IDLE,
            animTime = animTime,
            skin = skin,
            expression = expression
        )
    }

    /**
     * Dan-the-Man inspired crisp cel-shaded cartoon hero renderer!
     * Bold dark ink outlines, sharp rim highlights, two-tone shading, expressive eyebrows,
     * dynamic notched scarf tails, leather backpack buckles, thick shoe soles, and 16 distinct headgear styles.
     */
    fun drawExplorer(
        drawScope: DrawScope,
        centerX: Float,
        feetY: Float,
        scale: Float,
        facingRight: Boolean,
        animState: PlayerAnimState,
        animTime: Float,
        skin: SkinDef,
        squashX: Float = 1f,
        squashY: Float = 1f,
        hasShield: Boolean = false,
        hasWings: Boolean = false,
        hasMagnet: Boolean = false,
        isDashing: Boolean = false,
        hurtBlink: Boolean = false,
        expression: CharacterExpression = CharacterExpression.NEUTRAL
    ) = with(drawScope) {
        if (hurtBlink && ((animTime * 24f).toInt() % 2 == 0)) return@with

        val ink = Color(0xFF140D0A)
        val strokeW = 2.8f * scale

        fun shade(col: Long, factor: Float): Color {
            val c = Color(col)
            return Color(
                red = (c.red * factor).coerceIn(0f, 1f),
                green = (c.green * factor).coerceIn(0f, 1f),
                blue = (c.blue * factor).coerceIn(0f, 1f),
                alpha = c.alpha
            )
        }

        val tunicBase = Color(skin.tunicColor)
        val tunicDark = shade(skin.tunicColor, 0.68f)
        val tunicLight = shade(skin.tunicColor, 1.32f)
        val scarfBase = Color(skin.scarfColor)
        val scarfDark = shade(skin.scarfColor, 0.68f)
        val hairBase = Color(skin.hairColor)
        val hairDark = shade(skin.hairColor, 0.65f)
        val hairLight = shade(skin.hairColor, 1.35f)
        val skinBase = Color(skin.skinTone)
        val skinShadow = shade(skin.skinTone, 0.84f)
        val pantsBase = Color(skin.pantsColor)
        val pantsDark = shade(skin.pantsColor, 0.72f)
        val bootBase = Color(skin.bootColor)
        val bootDark = shade(skin.bootColor, 0.65f)

        // Cloud Wings aura behind explorer
        if (hasWings) {
            val flap = sin(animTime * 15f) * 11f * scale
            for (side in listOf(-1f, 1f)) {
                val wx = centerX + side * 14f * scale
                val wy = feetY - 34f * scale
                val p = Path().apply {
                    moveTo(wx, wy)
                    quadraticTo(wx + side * 28f * scale, wy - 24f * scale + flap, wx + side * 38f * scale, wy - 4f * scale + flap)
                    quadraticTo(wx + side * 24f * scale, wy + 2f * scale + flap * 0.4f, wx + side * 26f * scale, wy + 9f * scale)
                    quadraticTo(wx + side * 12f * scale, wy + 12f * scale, wx, wy + 8f * scale)
                    close()
                }
                drawPath(p, Color(0xFFFFF59D).copy(alpha = 0.6f))
                drawPath(p, Color.White)
                drawPath(p, ink, style = Stroke(width = 1.9f * scale, join = StrokeJoin.Round))
            }
        }

        // Punchy oval ground contact shadow
        drawOval(
            color = Color(0x48000000),
            topLeft = Offset(centerX - 19f * scale, feetY - 4.5f * scale),
            size = Size(38f * scale, 10f * scale)
        )

        val bob = when (animState) {
            PlayerAnimState.IDLE -> sin(animTime * 4.2f) * 1.9f
            PlayerAnimState.WALK -> abs(sin(animTime * 11f)) * -3.8f
            PlayerAnimState.RUN -> abs(sin(animTime * 15f)) * -5.4f
            PlayerAnimState.VICTORY -> abs(sin(animTime * 8.5f)) * -11.0f
            PlayerAnimState.DEFEAT -> 11f
            else -> 0f
        }

        val leanDeg = when (animState) {
            PlayerAnimState.RUN -> 9f
            PlayerAnimState.WALK -> 4f
            PlayerAnimState.DASH -> 20f
            PlayerAnimState.JUMP -> -5f
            PlayerAnimState.FALL -> 6f
            else -> 0f
        }

        val stride = when (animState) {
            PlayerAnimState.WALK -> sin(animTime * 11f) * 10f
            PlayerAnimState.RUN -> sin(animTime * 15f) * 14f
            PlayerAnimState.JUMP -> 10f
            PlayerAnimState.FALL -> -7f
            PlayerAnimState.DASH -> 15f
            else -> 0f
        }

        val armSwing = when (animState) {
            PlayerAnimState.WALK -> sin(animTime * 11f) * -11f
            PlayerAnimState.RUN -> sin(animTime * 15f) * -16f
            PlayerAnimState.JUMP -> -15f
            PlayerAnimState.VICTORY -> -25f
            PlayerAnimState.INTERACT -> -17f
            else -> sin(animTime * 4.2f) * 2.2f
        }

        val dir = if (facingRight) 1f else -1f

        withTransform({
            translate(left = centerX, top = feetY)
            scale(scaleX = dir * squashX, scaleY = squashY, pivot = Offset.Zero)
            if (leanDeg != 0f) rotate(degrees = leanDeg, pivot = Offset(0f, -24f * scale))
        }) {
            val s = scale
            val by = bob * s

            // 1. Dynamic Flowing Notched Scarf Tail (cel-shaded!)
            val wave1 = sin(animTime * 10f) * (3.5f + abs(stride) * 0.25f) * s
            val wave2 = cos(animTime * 8.5f) * (4.5f + abs(stride) * 0.30f) * s
            val scarfTail = Path().apply {
                moveTo(-4f * s, -31f * s + by)
                quadraticTo(-20f * s, -28f * s + by + wave1, -38f * s, -25f * s + by + wave2)
                lineTo(-30f * s, -20f * s + by + wave2)
                lineTo(-36f * s, -15f * s + by + wave2)
                quadraticTo(-18f * s, -19f * s + by + wave1 * 0.6f, -3f * s, -23f * s + by)
                close()
            }
            drawPath(scarfTail, scarfBase)
            drawLine(
                scarfDark,
                Offset(-6f * s, -24f * s + by),
                Offset(-33f * s, -17f * s + by + wave2),
                strokeWidth = 3.2f * s,
                cap = StrokeCap.Round
            )
            drawPath(scarfTail, ink, style = Stroke(width = strokeW * 0.9f, join = StrokeJoin.Round))

            // 2. Detailed Leather Backpack with Bedroll & Buckle
            drawRoundRect(Color(0xFF8D5524), Offset(-20f * s, -33f * s + by), Size(14f * s, 21f * s), CornerRadius(4.5f * s))
            drawRoundRect(Color(0xFF5D3310), Offset(-20f * s, -21f * s + by), Size(14f * s, 9f * s), CornerRadius(3f * s))
            // Bedroll on top
            drawRoundRect(Color(0xFFD7A86E), Offset(-19f * s, -37f * s + by), Size(12f * s, 5.5f * s), CornerRadius(3f * s))
            drawRoundRect(ink, Offset(-19f * s, -37f * s + by), Size(12f * s, 5.5f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.7f))
            // Gold buckle
            drawRoundRect(Color(0xFFFFD54F), Offset(-15f * s, -24f * s + by), Size(4.5f * s, 5f * s), CornerRadius(1f * s))
            drawRoundRect(ink, Offset(-20f * s, -33f * s + by), Size(14f * s, 21f * s), CornerRadius(4.5f * s), style = Stroke(strokeW * 0.85f))

            // 3. Back Arm (for depth & action energy)
            val backArmX = (6f - armSwing * 0.35f) * s
            val backArmY = (-19f - armSwing * 0.45f) * s + by
            drawLine(ink, Offset(2f * s, -29f * s + by), Offset(backArmX, backArmY), strokeWidth = 9f * s, cap = StrokeCap.Round)
            drawLine(tunicDark, Offset(2f * s, -29f * s + by), Offset(backArmX, backArmY), strokeWidth = 5.4f * s, cap = StrokeCap.Round)
            drawCircle(skinShadow, 3.8f * s, Offset(backArmX, backArmY))
            drawCircle(ink, 3.8f * s, Offset(backArmX, backArmY), style = Stroke(strokeW * 0.65f))

            // 4. Back Leg & Action Boot with Thick Rubber Sole
            val backLegX = (-5f - stride * 0.65f) * s
            val backLegY = if (animState == PlayerAnimState.DEFEAT) -10f * s else -14f * s + by * 0.4f
            drawRoundRect(pantsDark, Offset(backLegX - 4.5f * s, backLegY), Size(9.5f * s, 11f * s), CornerRadius(3f * s))
            drawRoundRect(ink, Offset(backLegX - 4.5f * s, backLegY), Size(9.5f * s, 11f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.7f))
            drawRoundRect(bootDark, Offset(backLegX - 5f * s, backLegY + 6f * s), Size(13f * s, 8.5f * s), CornerRadius(3.5f * s))
            drawRect(Color(0xFFD7CCC8), Offset(backLegX - 4.5f * s, backLegY + 12f * s), Size(12f * s, 2.5f * s))
            drawRoundRect(ink, Offset(backLegX - 5f * s, backLegY + 6f * s), Size(13f * s, 8.5f * s), CornerRadius(3.5f * s), style = Stroke(strokeW * 0.8f))

            // 5. Front Leg & Action Boot with Highlight & White Sole
            val frontLegX = (2.5f + stride * 0.65f) * s
            val frontLegY = if (animState == PlayerAnimState.DEFEAT) -10f * s else -14f * s + by * 0.4f
            drawRoundRect(pantsBase, Offset(frontLegX - 4.5f * s, frontLegY), Size(9.5f * s, 11f * s), CornerRadius(3f * s))
            drawRoundRect(ink, Offset(frontLegX - 4.5f * s, frontLegY), Size(9.5f * s, 11f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.75f))
            drawRoundRect(bootBase, Offset(frontLegX - 4f * s, frontLegY + 6f * s), Size(14f * s, 8.5f * s), CornerRadius(3.5f * s))
            drawRect(Color(0xFFF5F5F5), Offset(frontLegX - 3.5f * s, frontLegY + 12f * s), Size(13f * s, 2.5f * s))
            // Boot toe highlight
            drawOval(Color(0x44FFFFFF), Offset(frontLegX + 2f * s, frontLegY + 7.5f * s), Size(6f * s, 2.8f * s))
            drawRoundRect(ink, Offset(frontLegX - 4f * s, frontLegY + 6f * s), Size(14f * s, 8.5f * s), CornerRadius(3.5f * s), style = Stroke(strokeW * 0.8f))

            // 6. Torso (crisp cel-shaded jacket + white inner V-collar + backpack strap + belt buckle!)
            drawRoundRect(Color(skin.shirtColor), Offset(-10f * s, -32f * s + by), Size(21f * s, 21f * s), CornerRadius(6f * s))
            drawRoundRect(tunicBase, Offset(-11f * s, -32f * s + by), Size(10.5f * s, 20f * s), CornerRadius(4.5f * s))
            drawRoundRect(tunicBase, Offset(3.5f * s, -32f * s + by), Size(8.5f * s, 20f * s), CornerRadius(4.5f * s))
            // Cel rim highlight on jacket shoulder
            drawRoundRect(tunicLight, Offset(-9.5f * s, -30.5f * s + by), Size(4.5f * s, 13f * s), CornerRadius(2.5f * s))
            // Diagonal leather chest strap + brass buckle
            drawLine(Color(0xFF794318), Offset(-6f * s, -31f * s + by), Offset(7f * s, -16f * s + by), strokeWidth = 4.2f * s)
            drawRoundRect(Color(0xFFFFD54F), Offset(-1f * s, -25.5f * s + by), Size(4.8f * s, 4.8f * s), CornerRadius(1.2f * s))
            // Belt & shiny gold buckle
            drawRoundRect(Color(0xFF4E342E), Offset(-11f * s, -16.5f * s + by), Size(23f * s, 5.5f * s), CornerRadius(2.5f * s))
            drawRoundRect(Color(0xFFFFD54F), Offset(1f * s, -17f * s + by), Size(6f * s, 6.5f * s), CornerRadius(1.5f * s))
            drawRoundRect(ink, Offset(-11f * s, -32f * s + by), Size(23f * s, 21f * s), CornerRadius(6f * s), style = Stroke(strokeW * 0.9f))

            // 7. Front Arm with Cuff, Glove & Action Fist
            val armEndX = 11.5f * s + (if (animState == PlayerAnimState.VICTORY) 3f * s else 0f)
            val armEndY = -19.5f * s + by + armSwing * 0.65f * s
            drawLine(ink, Offset(2f * s, -28.5f * s + by), Offset(armEndX, armEndY), strokeWidth = 10.5f * s, cap = StrokeCap.Round)
            drawLine(tunicBase, Offset(2f * s, -28.5f * s + by), Offset(armEndX, armEndY), strokeWidth = 6.5f * s, cap = StrokeCap.Round)
            drawCircle(Color.White, 4.2f * s, Offset(armEndX * 0.85f, armEndY - 0.5f * s))
            drawCircle(skinBase, 4.5f * s, Offset(armEndX, armEndY))
            drawCircle(ink, 4.5f * s, Offset(armEndX, armEndY), style = Stroke(strokeW * 0.7f))

            // 8. Chunky Cel-Shaded Neck Scarf Collar
            drawRoundRect(scarfBase, Offset(-12f * s, -35f * s + by), Size(25f * s, 9f * s), CornerRadius(4.5f * s))
            drawRoundRect(scarfDark, Offset(-12f * s, -29.5f * s + by), Size(25f * s, 3.5f * s), CornerRadius(2f * s))
            drawRoundRect(ink, Offset(-12f * s, -35f * s + by), Size(25f * s, 9f * s), CornerRadius(4.5f * s), style = Stroke(strokeW * 0.9f))

            // 9. Expressive Head (Dan-the-Man bold cartoon proportions!)
            val headCenterY = if (animState == PlayerAnimState.DEFEAT) -41f * s + by else -49f * s + by
            val headTilt = if (animState == PlayerAnimState.DEFEAT) 18f else 0f
            withTransform({
                rotate(headTilt, pivot = Offset(0f, headCenterY + 12f * s))
            }) {
                // Back spiky hair silhouette
                val hairBack = Path().apply {
                    moveTo(-17f * s, headCenterY + 5f * s)
                    lineTo(-24f * s, headCenterY - 2f * s)
                    lineTo(-18f * s, headCenterY - 12f * s)
                    lineTo(-11f * s, headCenterY - 24f * s)
                    lineTo(-1f * s, headCenterY - 19f * s)
                    lineTo(10f * s, headCenterY - 24f * s)
                    lineTo(15f * s, headCenterY - 15f * s)
                    lineTo(22f * s, headCenterY - 10f * s)
                    lineTo(15f * s, headCenterY + 2f * s)
                    close()
                }
                if (skin.hatStyle == HatStyle.NONE || skin.hatStyle == HatStyle.EXPLORER_CAP || skin.hatStyle == HatStyle.BANDANA ||
                    skin.hatStyle == HatStyle.NINJA_HEADBAND || skin.hatStyle == HatStyle.ROYAL_CROWN || skin.hatStyle == HatStyle.AVIATOR_GOGGLES ||
                    skin.hatStyle == HatStyle.CYBER_VISOR
                ) {
                    drawPath(hairBack, hairDark)
                    drawPath(hairBack, hairBase)
                    drawPath(hairBack, ink, style = Stroke(strokeW * 0.9f, join = StrokeJoin.Round))
                }

                // Face with warm cel-shade jaw shadow
                drawCircle(skinBase, 15.2f * s, Offset(1f * s, headCenterY))
                drawArc(
                    color = skinShadow,
                    startAngle = 95f,
                    sweepAngle = 125f,
                    useCenter = true,
                    topLeft = Offset(-14.2f * s, headCenterY - 15.2f * s),
                    size = Size(30.4f * s, 30.4f * s)
                )
                drawCircle(ink, 15.2f * s, Offset(1f * s, headCenterY), style = Stroke(strokeW * 0.92f))

                // Ear detail
                drawCircle(skinBase, 4.2f * s, Offset(-13.5f * s, headCenterY + 2f * s))
                drawCircle(ink, 4.2f * s, Offset(-13.5f * s, headCenterY + 2f * s), style = Stroke(strokeW * 0.72f))

                // Rosy cheek blush
                drawOval(Color(0x70FF6B6B), Offset(2.5f * s, headCenterY + 2.5f * s), Size(6.8f * s, 3.8f * s))

                // Expressive Action Eyes + Eyebrows (Dan the Man energy!)
                if (animState == PlayerAnimState.DEFEAT || animState == PlayerAnimState.DAMAGE) {
                    drawLine(ink, Offset(3f * s, headCenterY - 2f * s), Offset(9.5f * s, headCenterY - 1f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                    drawLine(ink, Offset(-4.5f * s, headCenterY - 2f * s), Offset(0.5f * s, headCenterY - 1f * s), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                } else {
                    // White sclera
                    drawOval(Color.White, Offset(3.5f * s, headCenterY - 6.2f * s), Size(7f * s, 9.2f * s))
                    drawOval(Color.White, Offset(-4.8f * s, headCenterY - 5.8f * s), Size(5.2f * s, 8.2f * s))
                    // Sharp pupils
                    drawOval(Color(0xFF1F1612), Offset(5.2f * s, headCenterY - 5.2f * s), Size(4.6f * s, 7.6f * s))
                    drawOval(Color(0xFF1F1612), Offset(-3.2f * s, headCenterY - 4.8f * s), Size(3.6f * s, 6.6f * s))
                    // Bright glossy eye catchlights
                    drawCircle(Color.White, 2.0f * s, Offset(7.4f * s, headCenterY - 3.6f * s))
                    drawCircle(Color.White, 1.4f * s, Offset(-1.5f * s, headCenterY - 3.2f * s))
                    // Crisp dark eye outlines
                    drawOval(ink, Offset(3.5f * s, headCenterY - 6.2f * s), Size(7f * s, 9.2f * s), style = Stroke(1.3f * s))
                    // Expressive eyebrows driven by action or story expression!
                    val (browTiltL, browTiltR, browLift) = when (expression) {
                        CharacterExpression.SURPRISED -> Triple(-2.4f * s, -2.4f * s, -2.6f * s)
                        CharacterExpression.WORRIED -> Triple(-1.8f * s, 2.2f * s, -1.2f * s)
                        CharacterExpression.HAPPY, CharacterExpression.EXCITED -> Triple(0f, 0f, -1.4f * s)
                        CharacterExpression.DETERMINED -> Triple(2.4f * s, -0.8f * s, 0.5f * s)
                        CharacterExpression.NEUTRAL -> {
                            val bt = if (animState == PlayerAnimState.DASH || animState == PlayerAnimState.RUN) 2.2f * s else 1.1f * s
                            Triple(bt, -bt * 0.3f, 0f)
                        }
                    }
                    drawLine(hairDark, Offset(2.5f * s, headCenterY - 8.5f * s + browTiltL + browLift), Offset(11.5f * s, headCenterY - 8.8f * s + browLift), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                    drawLine(hairDark, Offset(-5.5f * s, headCenterY - 8.4f * s + browLift), Offset(1f * s, headCenterY - 8.2f * s + browTiltR + browLift), strokeWidth = 2.4f * s, cap = StrokeCap.Round)
                }

                // Confident cartoon grin / expressive mouth
                when {
                    animState == PlayerAnimState.DEFEAT -> {
                        drawArc(ink, 190f, 160f, false, Offset(2f * s, headCenterY + 6.5f * s), Size(7.5f * s, 5f * s), style = Stroke(2.2f * s))
                    }
                    expression == CharacterExpression.SURPRISED -> {
                        drawOval(Color(0xFF8B2E2E), Offset(3.5f * s, headCenterY + 5.2f * s), Size(5.4f * s, 6.4f * s))
                        drawOval(ink, Offset(3.5f * s, headCenterY + 5.2f * s), Size(5.4f * s, 6.4f * s), style = Stroke(1.8f * s))
                    }
                    expression == CharacterExpression.WORRIED -> {
                        drawArc(ink, 195f, 150f, false, Offset(2.2f * s, headCenterY + 6.8f * s), Size(7.4f * s, 4.5f * s), style = Stroke(2.1f * s))
                    }
                    animState == PlayerAnimState.VICTORY || expression == CharacterExpression.HAPPY || expression == CharacterExpression.EXCITED -> {
                        val mouth = Path().apply {
                            moveTo(1.5f * s, headCenterY + 5.5f * s)
                            quadraticTo(6f * s, headCenterY + 12.2f * s, 10.5f * s, headCenterY + 5.5f * s)
                            close()
                        }
                        drawPath(mouth, Color.White)
                        drawPath(mouth, ink, style = Stroke(1.8f * s))
                    }
                    expression == CharacterExpression.DETERMINED -> {
                        drawLine(ink, Offset(2.8f * s, headCenterY + 7.2f * s), Offset(9.8f * s, headCenterY + 6.2f * s), strokeWidth = 2.2f * s, cap = StrokeCap.Round)
                    }
                    else -> {
                        val grin = Path().apply {
                            moveTo(2.2f * s, headCenterY + 6.4f * s)
                            quadraticTo(6.5f * s, headCenterY + 10.2f * s, 10.2f * s, headCenterY + 5.6f * s)
                            close()
                        }
                        drawPath(grin, Color.White)
                        drawPath(grin, ink, style = Stroke(1.7f * s, join = StrokeJoin.Round))
                    }
                }

                // 10. Headgear & Hair Styles for ALL 20 Outfits!
                drawHeadgear(skin, headCenterY, s, ink, strokeW, hairBase, hairLight, animTime)
            }
        }

        // Active Star Magnet pulse ring
        if (hasMagnet) {
            val pulse = ((animTime * 2.4f) % 1f)
            drawCircle(
                color = Color(0xFFFFD54F).copy(alpha = (1f - pulse) * 0.62f),
                radius = (28f + pulse * 46f) * scale,
                center = Offset(centerX, feetY - 28f * scale),
                style = Stroke(width = 3.0f * scale)
            )
        }

        // Active Crystal Shield luminous barrier
        if (hasShield) {
            val cy = feetY - 30f * scale
            val r = 40f * scale + sin(animTime * 6f) * 2.5f * scale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x0D40C4FF), Color(0x5240C4FF)),
                    center = Offset(centerX, cy),
                    radius = r
                ),
                radius = r,
                center = Offset(centerX, cy)
            )
            drawCircle(Color(0xFFE1F5FE), r, Offset(centerX, cy), style = Stroke(width = 2.8f * scale))
            drawArc(Color.White, 210f, 65f, false, Offset(centerX - r * 0.82f, cy - r * 0.82f), Size(r * 1.64f, r * 1.64f), style = Stroke(2.6f * scale, cap = StrokeCap.Round))
        }
    }

    private fun DrawScope.drawHeadgear(
        skin: SkinDef,
        headCenterY: Float,
        s: Float,
        ink: Color,
        strokeW: Float,
        hairBase: Color,
        hairLight: Color,
        animTime: Float
    ) {
        val hatColor = Color(skin.hatColor)
        val accent = Color(skin.hatAccent)

        when (skin.hatStyle) {
            HatStyle.NONE -> {
                val bangs = Path().apply {
                    moveTo(-15f * s, headCenterY - 4f * s)
                    quadraticTo(-7f * s, headCenterY - 21f * s, 15f * s, headCenterY - 10f * s)
                    lineTo(22f * s, headCenterY - 15f * s)
                    lineTo(10f * s, headCenterY - 21f * s)
                    lineTo(3f * s, headCenterY - 15f * s)
                    lineTo(-6f * s, headCenterY - 23f * s)
                    lineTo(-15f * s, headCenterY - 13f * s)
                    close()
                }
                drawPath(bangs, hairBase)
                drawLine(hairLight, Offset(-4f * s, headCenterY - 16f * s), Offset(8f * s, headCenterY - 14f * s), strokeWidth = 2.6f * s, cap = StrokeCap.Round)
                drawPath(bangs, ink, style = Stroke(strokeW * 0.88f, join = StrokeJoin.Round))
            }
            HatStyle.EXPLORER_CAP -> {
                drawArc(hatColor, 180f, 180f, true, Offset(-16f * s, headCenterY - 24f * s), Size(32f * s, 26f * s))
                drawRoundRect(hatColor, Offset(4f * s, headCenterY - 13f * s), Size(19f * s, 5.5f * s), CornerRadius(3f * s))
                drawArc(ink, 180f, 180f, true, Offset(-16f * s, headCenterY - 24f * s), Size(32f * s, 26f * s), style = Stroke(strokeW * 0.85f))
                drawRoundRect(ink, Offset(4f * s, headCenterY - 13f * s), Size(19f * s, 5.5f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.7f))
                drawCircle(accent, 3.6f * s, Offset(1f * s, headCenterY - 17f * s))
            }
            HatStyle.BANDANA -> {
                drawRoundRect(hatColor, Offset(-16f * s, headCenterY - 15.5f * s), Size(32f * s, 6.5f * s), CornerRadius(3f * s))
                drawRoundRect(ink, Offset(-16f * s, headCenterY - 15.5f * s), Size(32f * s, 6.5f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.78f))
                val tailWave = sin(animTime * 11f) * 3.5f * s
                val tail = Path().apply {
                    moveTo(-15f * s, headCenterY - 13f * s)
                    lineTo(-27f * s, headCenterY - 16f * s + tailWave)
                    lineTo(-25f * s, headCenterY - 9f * s + tailWave)
                    close()
                }
                drawPath(tail, hatColor)
                drawPath(tail, ink, style = Stroke(strokeW * 0.65f, join = StrokeJoin.Round))
                drawCircle(accent, 2.8f * s, Offset(4f * s, headCenterY - 12.2f * s))
            }
            HatStyle.NINJA_HEADBAND -> {
                drawRoundRect(hatColor, Offset(-16f * s, headCenterY - 16f * s), Size(32f * s, 7f * s), CornerRadius(3f * s))
                drawRoundRect(Color(0xFFCFD8DC), Offset(-2f * s, headCenterY - 15.2f * s), Size(12f * s, 5.4f * s), CornerRadius(1.5f * s))
                drawRoundRect(ink, Offset(-2f * s, headCenterY - 15.2f * s), Size(12f * s, 5.4f * s), CornerRadius(1.5f * s), style = Stroke(strokeW * 0.55f))
                drawCircle(accent, 1.8f * s, Offset(4f * s, headCenterY - 12.5f * s))
                drawRoundRect(ink, Offset(-16f * s, headCenterY - 16f * s), Size(32f * s, 7f * s), CornerRadius(3f * s), style = Stroke(strokeW * 0.75f))
            }
            HatStyle.AVIATOR_GOGGLES -> {
                drawArc(hatColor, 180f, 180f, true, Offset(-16f * s, headCenterY - 22f * s), Size(32f * s, 22f * s))
                drawArc(ink, 180f, 180f, true, Offset(-16f * s, headCenterY - 22f * s), Size(32f * s, 22f * s), style = Stroke(strokeW * 0.8f))
                // Big chunky aviator lenses!
                drawRoundRect(Color(0xFF4E342E), Offset(-14f * s, headCenterY - 16f * s), Size(28f * s, 7.5f * s), CornerRadius(3.5f * s))
                drawCircle(accent, 4.8f * s, Offset(-3f * s, headCenterY - 12f * s))
                drawCircle(accent, 4.8f * s, Offset(7f * s, headCenterY - 12f * s))
                drawCircle(Color.White, 1.6f * s, Offset(-4.5f * s, headCenterY - 13.5f * s))
                drawCircle(Color.White, 1.6f * s, Offset(5.5f * s, headCenterY - 13.5f * s))
                drawCircle(ink, 4.8f * s, Offset(-3f * s, headCenterY - 12f * s), style = Stroke(strokeW * 0.65f))
                drawCircle(ink, 4.8f * s, Offset(7f * s, headCenterY - 12f * s), style = Stroke(strokeW * 0.65f))
            }
            HatStyle.KNIGHT_HELM -> {
                drawArc(hatColor, 165f, 210f, true, Offset(-16.5f * s, headCenterY - 23f * s), Size(33f * s, 30f * s))
                drawRoundRect(accent, Offset(-2.5f * s, headCenterY - 25f * s), Size(5.5f * s, 15f * s), CornerRadius(2f * s))
                drawArc(ink, 165f, 210f, true, Offset(-16.5f * s, headCenterY - 23f * s), Size(33f * s, 30f * s), style = Stroke(strokeW * 0.85f))
                drawOval(Color(skin.scarfColor), Offset(-22f * s, headCenterY - 23f * s), Size(14f * s, 8f * s))
                drawOval(ink, Offset(-22f * s, headCenterY - 23f * s), Size(14f * s, 8f * s), style = Stroke(strokeW * 0.7f))
            }
            HatStyle.SAMURAI_HELM -> {
                drawArc(hatColor, 175f, 190f, true, Offset(-17f * s, headCenterY - 22f * s), Size(34f * s, 26f * s))
                drawArc(ink, 175f, 190f, true, Offset(-17f * s, headCenterY - 22f * s), Size(34f * s, 26f * s), style = Stroke(strokeW * 0.85f))
                // Golden crescent crest!
                val crest = Path().apply {
                    moveTo(2f * s, headCenterY - 16f * s)
                    lineTo(-10f * s, headCenterY - 30f * s)
                    lineTo(2f * s, headCenterY - 22f * s)
                    lineTo(14f * s, headCenterY - 30f * s)
                    close()
                }
                drawPath(crest, accent)
                drawPath(crest, ink, style = Stroke(strokeW * 0.65f, join = StrokeJoin.Round))
            }
            HatStyle.VIKING_HELM -> {
                drawArc(hatColor, 180f, 180f, true, Offset(-16f * s, headCenterY - 23f * s), Size(32f * s, 24f * s))
                drawArc(ink, 180f, 180f, true, Offset(-16f * s, headCenterY - 23f * s), Size(32f * s, 24f * s), style = Stroke(strokeW * 0.85f))
                // Ivory Viking horns!
                val hornL = Path().apply {
                    moveTo(-13f * s, headCenterY - 14f * s)
                    quadraticTo(-25f * s, headCenterY - 22f * s, -21f * s, headCenterY - 32f * s)
                    quadraticTo(-15f * s, headCenterY - 24f * s, -8f * s, headCenterY - 17f * s)
                    close()
                }
                val hornR = Path().apply {
                    moveTo(13f * s, headCenterY - 14f * s)
                    quadraticTo(25f * s, headCenterY - 22f * s, 21f * s, headCenterY - 32f * s)
                    quadraticTo(15f * s, headCenterY - 24f * s, 8f * s, headCenterY - 17f * s)
                    close()
                }
                drawPath(hornL, accent); drawPath(hornL, ink, style = Stroke(strokeW * 0.7f))
                drawPath(hornR, accent); drawPath(hornR, ink, style = Stroke(strokeW * 0.7f))
            }
            HatStyle.WIZARD_HAT -> {
                drawOval(hatColor, Offset(-22f * s, headCenterY - 13f * s), Size(46f * s, 9.5f * s))
                drawOval(ink, Offset(-22f * s, headCenterY - 13f * s), Size(46f * s, 9.5f * s), style = Stroke(strokeW * 0.75f))
                val cone = Path().apply {
                    moveTo(-13f * s, headCenterY - 9f * s)
                    lineTo(-8f * s, headCenterY - 37f * s)
                    lineTo(14f * s, headCenterY - 9f * s)
                    close()
                }
                drawPath(cone, hatColor)
                drawPath(cone, ink, style = Stroke(strokeW * 0.85f, join = StrokeJoin.Round))
                drawCircle(accent, 3.6f * s, Offset(1f * s, headCenterY - 19f * s))
            }
            HatStyle.PIRATE_HAT -> {
                val tricorn = Path().apply {
                    moveTo(-22f * s, headCenterY - 8f * s)
                    quadraticTo(0f * s, headCenterY - 32f * s, 22f * s, headCenterY - 8f * s)
                    quadraticTo(0f * s, headCenterY - 4f * s, -22f * s, headCenterY - 8f * s)
                    close()
                }
                drawPath(tricorn, hatColor)
                drawPath(tricorn, ink, style = Stroke(strokeW * 0.85f))
                drawCircle(accent, 3.6f * s, Offset(1f * s, headCenterY - 15f * s))
            }
            HatStyle.RANGER_HOOD -> {
                val path = Path().apply {
                    moveTo(-17f * s, headCenterY + 6f * s)
                    quadraticTo(-21f * s, headCenterY - 23f * s, 4f * s, headCenterY - 22f * s)
                    quadraticTo(18f * s, headCenterY - 19f * s, 16f * s, headCenterY - 6f * s)
                    lineTo(-4f * s, headCenterY - 10f * s)
                    close()
                }
                drawPath(path, hatColor)
                drawPath(path, ink, style = Stroke(strokeW * 0.85f, join = StrokeJoin.Round))
                drawLine(accent, Offset(-14f * s, headCenterY - 14f * s), Offset(-23f * s, headCenterY - 25f * s), strokeWidth = 3.5f * s, cap = StrokeCap.Round)
            }
            HatStyle.ROYAL_CROWN -> {
                val crown = Path().apply {
                    moveTo(-13f * s, headCenterY - 12f * s)
                    lineTo(-15f * s, headCenterY - 29f * s)
                    lineTo(-6f * s, headCenterY - 20f * s)
                    lineTo(0f * s, headCenterY - 33f * s)
                    lineTo(6f * s, headCenterY - 20f * s)
                    lineTo(15f * s, headCenterY - 29f * s)
                    lineTo(13f * s, headCenterY - 12f * s)
                    close()
                }
                drawPath(crown, hatColor)
                drawPath(crown, ink, style = Stroke(strokeW * 0.82f, join = StrokeJoin.Round))
                drawCircle(accent, 2.8f * s, Offset(0f, headCenterY - 18f * s))
                drawCircle(Color(0xFFFF5252), 2.0f * s, Offset(-8f * s, headCenterY - 17f * s))
                drawCircle(Color(0xFF40C4FF), 2.0f * s, Offset(8f * s, headCenterY - 17f * s))
            }
            HatStyle.ASTRO_HELM -> {
                drawCircle(accent.copy(alpha = 0.25f), 19.5f * s, Offset(1f * s, headCenterY - 1f * s))
                drawCircle(Color.White.copy(alpha = 0.85f), 19.5f * s, Offset(1f * s, headCenterY - 1f * s), style = Stroke(2.6f * s))
                drawArc(Color.White, 210f, 55f, false, Offset(-15f * s, headCenterY - 17f * s), Size(32f * s, 32f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
            }
            HatStyle.CYBER_VISOR -> {
                drawRoundRect(accent.copy(alpha = 0.88f), Offset(-4f * s, headCenterY - 8f * s), Size(18f * s, 8.5f * s), CornerRadius(4f * s))
                drawRoundRect(Color.White, Offset(-4f * s, headCenterY - 8f * s), Size(18f * s, 8.5f * s), CornerRadius(4f * s), style = Stroke(1.8f * s))
                drawLine(Color.White, Offset(-1f * s, headCenterY - 5.5f * s), Offset(8f * s, headCenterY - 5.5f * s), strokeWidth = 1.6f * s)
            }
            HatStyle.DRAGON_HELM -> {
                drawArc(hatColor, 165f, 210f, true, Offset(-16.5f * s, headCenterY - 23f * s), Size(33f * s, 28f * s))
                drawArc(ink, 165f, 210f, true, Offset(-16.5f * s, headCenterY - 23f * s), Size(33f * s, 28f * s), style = Stroke(strokeW * 0.85f))
                val spine = Path().apply {
                    moveTo(-4f * s, headCenterY - 22f * s)
                    lineTo(-8f * s, headCenterY - 35f * s)
                    lineTo(4f * s, headCenterY - 24f * s)
                    lineTo(10f * s, headCenterY - 34f * s)
                    lineTo(12f * s, headCenterY - 19f * s)
                    close()
                }
                drawPath(spine, accent)
                drawPath(spine, ink, style = Stroke(strokeW * 0.65f, join = StrokeJoin.Round))
            }
            HatStyle.PHOENIX_HOOD -> {
                val hood = Path().apply {
                    moveTo(-18f * s, headCenterY + 5f * s)
                    quadraticTo(-24f * s, headCenterY - 25f * s, 0f * s, headCenterY - 32f * s)
                    lineTo(12f * s, headCenterY - 20f * s)
                    lineTo(18f * s, headCenterY - 10f * s)
                    lineTo(-4f * s, headCenterY - 10f * s)
                    close()
                }
                drawPath(hood, hatColor)
                drawPath(hood, ink, style = Stroke(strokeW * 0.82f, join = StrokeJoin.Round))
                // Glowing golden flame feather!
                val flame = Path().apply {
                    moveTo(-6f * s, headCenterY - 28f * s)
                    quadraticTo(-18f * s, headCenterY - 39f * s, -4f * s, headCenterY - 40f * s + sin(animTime * 9f) * 2f * s)
                    quadraticTo(4f * s, headCenterY - 36f * s, 2f * s, headCenterY - 26f * s)
                    close()
                }
                drawPath(flame, accent)
                drawPath(flame, ink, style = Stroke(strokeW * 0.55f))
            }
        }
    }

    fun drawInGamePlayer(drawScope: DrawScope, player: Player, skin: SkinDef) {
        drawExplorer(
            drawScope = drawScope,
            centerX = player.centerX,
            feetY = player.bottom,
            scale = 1.04f,
            facingRight = player.facingRight,
            animState = player.animState,
            animTime = player.animTime,
            skin = skin,
            squashX = player.squashX,
            squashY = player.squashY,
            hasShield = player.hasShield,
            hasWings = player.wingedJumpTimer > 0f,
            hasMagnet = player.magnetTimer > 0f,
            isDashing = player.dashTimer > 0f,
            hurtBlink = player.invulnerableTimer > 0.1f && player.dashTimer <= 0f
        )
    }
}
