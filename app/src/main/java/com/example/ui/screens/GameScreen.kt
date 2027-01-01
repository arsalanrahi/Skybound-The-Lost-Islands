package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.GameEngine
import com.example.game.GameLoop
import com.example.model.*
import com.example.rendering.CharacterRenderer
import com.example.rendering.GameRenderer
import com.example.ui.components.CircleNavButton
import com.example.ui.components.GemIconCanvas
import com.example.ui.components.StarIconCanvas
import com.example.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun GameScreen(
    engine: GameEngine,
    hud: HudSnapshot,
    settings: GameSettings,
    isPaused: Boolean,
    onPause: () -> Unit
) {
    BackHandler { onPause() }

    val context = LocalContext.current
    val backdropBitmap: ImageBitmap? = remember(hud.worldId, context) {
        val resId = when (hud.worldId) {
            WorldId.GREEN_FOREST -> R.drawable.img_world_forest_1798618135472
            WorldId.FROZEN_KINGDOM -> R.drawable.img_world_frozen_1798618136192
            WorldId.LOST_DESERT -> R.drawable.img_world_desert_1798618136062
            WorldId.CRYSTAL_CAVES -> R.drawable.img_world_crystal_1798618135559
            WorldId.SKY_KINGDOM -> R.drawable.img_world_sky_1798618136620
        }
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
        }.getOrNull()
    }

    val gameLoop = remember { GameLoop() }
    var frameTick by remember { mutableIntStateOf(0) }
    var showStoryToast by remember(hud.globalLevel) { mutableStateOf(true) }

    LaunchedEffect(hud.globalLevel) {
        showStoryToast = true
        delay(3400L)
        showStoryToast = false
    }

    // Active multi-touch button states
    var leftHeld by remember { mutableStateOf(false) }
    var rightHeld by remember { mutableStateOf(false) }

    // Update engine directional input smoothly whenever touch state changes
    LaunchedEffect(leftHeld, rightHeld, isPaused) {
        engine.moveInput = when {
            isPaused -> 0f
            leftHeld && !rightHeld -> -1f
            rightHeld && !leftHeld -> 1f
            else -> 0f
        }
    }

    // 60 FPS frame-synced game loop using Compose Choreographer callback
    LaunchedEffect(isPaused) {
        if (isPaused) {
            gameLoop.reset()
            return@LaunchedEffect
        }
        while (true) {
            withFrameNanos { frameTime ->
                val dt = gameLoop.computeDeltaSeconds(frameTime)
                engine.step(dt)
                frameTick++
            }
        }
    }

    val controlOpacity = settings.controlOpacity.coerceIn(0.35f, 1.0f)
    val isSwapped = settings.controlLayout == ControlLayout.SWAPPED
    val isCompact = settings.controlLayout == ControlLayout.COMPACT
    val btnSize = if (isCompact) 58.dp else 68.dp
    val jumpSize = if (isCompact) 66.dp else 76.dp

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Live full-bleed Painted Fantasy Game Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick to trigger efficient per-frame redraw
            @Suppress("UNUSED_EXPRESSION")
            frameTick
            GameRenderer.render(this, engine, backdropBitmap)
        }

        // 2. Top In-Game HUD matching the uploaded mockup!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left HUD pills: Explorer Portrait + Lives, Stars, Gems, Keys
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Explorer Portrait + Lives
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(22.dp))
                            .background(PanelNavy.copy(alpha = 0.85f))
                            .border(2.dp, PanelStroke, RoundedCornerShape(22.dp))
                            .padding(end = 10.dp, start = 4.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF42A5F5), Color(0xFF1565C0))
                                    )
                                )
                                .border(1.8.dp, Color.White, CircleShape)
                        ) {
                            CharacterRenderer.drawExplorerPortrait(
                                drawScope = this,
                                diameter = size.minDimension,
                                skin = engine.currentSkin
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "× ${hud.lives}",
                            color = Color.White,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    // Stars Pill
                    HudCounterPill(
                        icon = { StarIconCanvas(filled = true, modifier = Modifier.size(20.dp)) },
                        value = "${hud.starsCollected} / ${hud.totalStars}"
                    )

                    // Gems Pill
                    HudCounterPill(
                        icon = { GemIconCanvas(modifier = Modifier.size(19.dp)) },
                        value = "${hud.totalGemsBank}"
                    )

                    // Key Pill (when carrying a key)
                    if (hud.keysHeld > 0) {
                        HudCounterPill(
                            icon = { Icon(Icons.Default.VpnKey, contentDescription = "Keys", tint = StarGold, modifier = Modifier.size(18.dp)) },
                            value = "${hud.keysHeld}"
                        )
                    }
                }

                // Level Badge centered
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(PanelNavy.copy(alpha = 0.88f))
                        .border(2.dp, PanelStroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Level ${hud.worldId.index + 1}-${hud.levelNumber}",
                        color = Color.White,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }

                // Right Pause Circle Button
                CircleNavButton(
                    onClick = onPause,
                    icon = Icons.Default.Pause,
                    contentDescription = "Pause game",
                    tag = "hud_pause_button"
                )
            }

            // Active Timed Power-Up Buff Chips Row!
            if (hud.activeBuffs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    hud.activeBuffs.forEach { buff ->
                        val c = Color(buff.type.colorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(PanelNavy.copy(alpha = 0.85f))
                                .border(1.8.dp, c, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = powerUpIcon(buff.type),
                                contentDescription = buff.type.displayName,
                                tint = c,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when (buff.type) {
                                    PowerUpType.CRYSTAL_SHIELD -> "SHIELD"
                                    PowerUpType.WINGED_JUMP -> "WINGS ${buff.remainingSeconds.toInt()}s"
                                    else -> "${buff.type.shortLabel} ${buff.remainingSeconds.toInt()}s"
                                },
                                color = Color.White,
                                fontFamily = FredokaFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Boss Health Bar on Level 5-10!
            if (hud.bossName != null && hud.bossMaxHp > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = hud.bossName,
                        color = GoldHighlight,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    LinearProgressIndicator(
                        progress = { (hud.bossHp.toFloat() / hud.bossMaxHp).coerceIn(0f, 1f) },
                        color = Color(0xFFFF5252),
                        trackColor = Color(0x880B1A38),
                        modifier = Modifier
                            .width(240.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(1.5.dp, GoldMain, RoundedCornerShape(6.dp))
                    )
                }
            }
        }

        // 3. Portal locked / objective toast
        if (hud.portalLockedReason != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 62.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xDD9C27B0))
                    .border(2.dp, GoldHighlight, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(hud.portalLockedReason, color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        } else {
            AnimatedVisibility(
                visible = showStoryToast,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 56.dp)
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelNavy.copy(alpha = 0.86f))
                        .border(1.8.dp, GoldMain.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = hud.storyIntro,
                        color = GoldHighlight,
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 4. Bottom Multi-Touch Controls matching the mockup (adjustable opacity & layout!)
        val moveButtons: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TouchCircleButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Move left",
                    size = btnSize,
                    isActive = leftHeld,
                    onPressChange = { leftHeld = it },
                    tag = "control_left_button"
                )
                TouchCircleButton(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Move right",
                    size = btnSize,
                    isActive = rightHeld,
                    onPressChange = { rightHeld = it },
                    tag = "control_right_button"
                )
            }
        }

        val actionButtons: @Composable () -> Unit = {
            val activePu = hud.equippedPowerUp
            val hasInteract = hud.interactPrompt != null
            val actionAccent = when {
                hasInteract -> Color(0xFF4CFF88)
                activePu != null -> Color(activePu.colorHex)
                else -> Color(0xFF90A4AE)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                // Contextual Interact OR Power-Up Trigger Button (Lightning Bolt like mockup!)
                Box(contentAlignment = Alignment.Center) {
                    TouchCircleButton(
                        icon = when {
                            hasInteract -> Icons.Default.TouchApp
                            activePu != null -> powerUpIcon(activePu)
                            else -> Icons.Default.Bolt
                        },
                        contentDescription = hud.interactPrompt ?: activePu?.displayName ?: "Power-Up",
                        size = btnSize - 4.dp,
                        isActive = hasInteract || activePu != null,
                        tint = actionAccent,
                        onPressChange = { pressed ->
                            if (pressed) engine.pressActionOrPowerUp()
                        },
                        tag = "control_powerup_button"
                    )
                    // Charge count badge on power-up button
                    if (activePu != null && hud.equippedCharges > 0 && !hasInteract) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-2).dp, y = 2.dp)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0D234D))
                                .border(1.8.dp, actionAccent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${hud.equippedCharges}",
                                color = Color.White,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                    } else if (hasInteract) {
                        Text(
                            text = hud.interactPrompt ?: "",
                            color = Color(0xFF4CFF88),
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-14).dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xCC0D234D))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                // Primary Jump Button
                TouchCircleButton(
                    icon = Icons.Default.ArrowUpward,
                    contentDescription = "Jump",
                    size = jumpSize,
                    isActive = false,
                    onPressChange = { pressed ->
                        if (pressed) engine.pressJump() else engine.releaseJump()
                    },
                    tag = "control_jump_button"
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .alpha(controlOpacity)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            if (isSwapped) {
                actionButtons()
                moveButtons()
            } else {
                moveButtons()
                actionButtons()
            }
        }
    }
}

@Composable
private fun HudCounterPill(
    icon: @Composable () -> Unit,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PanelNavy.copy(alpha = 0.85f))
            .border(1.8.dp, PanelStroke.copy(alpha = 0.85f), RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        icon()
        Spacer(Modifier.width(5.dp))
        Text(
            text = value,
            color = Color.White,
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun TouchCircleButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    isActive: Boolean,
    tint: Color = Color.White,
    onPressChange: (Boolean) -> Unit,
    tag: String
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .testTag(tag)
            .size(size)
            .shadow(if (pressed) 2.dp else 6.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    if (pressed || isActive) {
                        listOf(Color(0xCCFFFFFF).copy(alpha = 0.45f), Color(0xBB1553A8))
                    } else {
                        listOf(Color(0x883DA6FF), Color(0xAA0E2C66))
                    }
                )
            )
            .border(
                width = if (pressed || isActive) 3.dp else 2.2.dp,
                color = if (isActive) tint else Color.White.copy(alpha = 0.85f),
                shape = CircleShape
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) tint else Color.White,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

private fun powerUpIcon(type: PowerUpType): ImageVector = when (type) {
    PowerUpType.SKY_DASH -> Icons.Default.Bolt
    PowerUpType.WINGED_JUMP -> Icons.Default.Air
    PowerUpType.CRYSTAL_SHIELD -> Icons.Default.Shield
    PowerUpType.STAR_MAGNET -> Icons.Default.Attractions
    PowerUpType.SUNFIRE_BLASTER -> Icons.Default.LocalFireDepartment
    PowerUpType.CHRONO_SLOW -> Icons.Default.HourglassBottom
}
