package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SkinCatalog
import com.example.data.WorldManager
import com.example.model.*
import com.example.rendering.CharacterRenderer
import com.example.rendering.GameRenderer.drawStarShape
import com.example.rendering.GameRenderer.drawWorldBackdrop
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PauseOverlay(
    worldName: String,
    levelLabel: String,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onWorldSelect: () -> Unit,
    onMainMenu: () -> Unit
) {
    BackHandler { onResume() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99061229)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .shadow(16.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(PanelNavyLight, PanelNavy)))
                .border(3.dp, PanelStroke, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WoodRibbonBanner(text = "Paused", fontSize = 21.sp)
            Text(
                text = "$worldName • $levelLabel",
                color = TextSkySoft,
                fontFamily = FredokaFontFamily,
                fontSize = 13.sp
            )
            GlossyPillButton("Resume", onResume, style = PillButtonStyle.GOLD, icon = Icons.Default.PlayArrow, tag = "pause_resume", modifier = Modifier.fillMaxWidth())
            GlossyPillButton("Restart Level", onRestart, style = PillButtonStyle.BLUE, icon = Icons.Default.Refresh, tag = "pause_restart", modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlossyPillButton("Settings", onSettings, style = PillButtonStyle.PURPLE, icon = Icons.Default.Settings, fontSize = 13.sp, tag = "pause_settings", modifier = Modifier.weight(1f))
                GlossyPillButton("Worlds", onWorldSelect, style = PillButtonStyle.GREEN, icon = Icons.Default.Public, fontSize = 13.sp, tag = "pause_worlds", modifier = Modifier.weight(1f))
            }
            GlossyPillButton("Main Menu", onMainMenu, style = PillButtonStyle.RED, icon = Icons.Default.Home, fontSize = 14.sp, tag = "pause_main_menu", modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun LevelCompleteScreen(
    hud: HudSnapshot,
    saveData: SaveData,
    hasNextLevel: Boolean,
    onNextLevel: () -> Unit,
    onReplay: () -> Unit,
    onWorldMap: () -> Unit
) {
    val skin = SkinCatalog.byId(saveData.selectedSkinId)
    val transition = rememberInfiniteTransition(label = "win_anim")
    val animTime by transition.animateFloat(0f, 62.83f, infiniteRepeatable(tween(62830, easing = LinearEasing)), label = "win_t")

    val mins = (hud.lastCompletedTime / 60f).toInt()
    val secs = (hud.lastCompletedTime % 60f).toInt()
    val timeText = "%02d:%02d".format(mins, secs)

    Box(modifier = Modifier.fillMaxSize()) {
        // Radiant sunburst blue backdrop matching mockup
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF28A4FF), Color(0xFF0E3F8A), Color(0xFF071D48))))
            val cx = size.width * 0.5f
            val cy = size.height * 0.45f
            val r = size.width * 0.8f
            for (i in 0 until 12) {
                val a1 = animTime * 0.2f + i * (Math.PI / 6.0)
                val a2 = a1 + Math.PI / 16.0
                val p = Path().apply {
                    moveTo(cx, cy)
                    lineTo(cx + cos(a1).toFloat() * r, cy + sin(a1).toFloat() * r)
                    lineTo(cx + cos(a2).toFloat() * r, cy + sin(a2).toFloat() * r)
                    close()
                }
                drawPath(p, Color(0x18FFFFFF))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            WoodRibbonBanner(text = "Level Complete!", fontSize = 26.sp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Cheering explorer on the left (matching mockup!)
                Canvas(modifier = Modifier.size(width = 160.dp, height = 180.dp)) {
                    CharacterRenderer.drawExplorer(
                        drawScope = this,
                        centerX = size.width * 0.5f,
                        feetY = size.height * 0.90f,
                        scale = 2.15f,
                        facingRight = true,
                        animState = PlayerAnimState.VICTORY,
                        animTime = animTime,
                        skin = skin
                    )
                }

                // Stars + Stats Panel
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .width(290.dp)
                        .shadow(12.dp, RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .background(PanelNavy.copy(alpha = 0.92f))
                        .border(2.5.dp, GoldMain, RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (s in 1..3) {
                            StarIconCanvas(
                                filled = s <= hud.lastCompletedStars,
                                modifier = Modifier.size(if (s == 2) 52.dp else 44.dp)
                            )
                        }
                    }
                    StatLine(Icons.Default.Schedule, "Time", timeText, Color(0xFFFFE082))
                    StatLine(Icons.Default.Star, "Stars", "${hud.lastCompletedStars} / 3", StarGold)
                    StatLine(Icons.Default.Diamond, "Gems", "+${hud.lastCompletedGems}", GemPink)
                    if (hud.lastCrystalUnlocked) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF006064))
                                .border(1.5.dp, CrystalCyan, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("CRYSTAL SHARD RECOVERED!", color = CrystalCyan, fontFamily = FredokaFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Bottom action buttons matching mockup: Next Level (Blue), Replay (Purple), World Map (Green)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(0.84f)
            ) {
                GlossyPillButton(
                    text = if (hasNextLevel) "Next Level" else "Ending",
                    onClick = onNextLevel,
                    style = PillButtonStyle.BLUE,
                    icon = Icons.AutoMirrored.Filled.ArrowForward,
                    tag = "complete_next_button",
                    modifier = Modifier.weight(1f)
                )
                GlossyPillButton(
                    text = "Replay",
                    onClick = onReplay,
                    style = PillButtonStyle.PURPLE,
                    icon = Icons.Default.Refresh,
                    tag = "complete_replay_button",
                    modifier = Modifier.weight(1f)
                )
                GlossyPillButton(
                    text = "World Map",
                    onClick = onWorldMap,
                    style = PillButtonStyle.GREEN,
                    icon = Icons.Default.Public,
                    tag = "complete_map_button",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, tint: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(0.88f),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = TextSkySoft, fontFamily = FredokaFontFamily, fontSize = 14.sp)
        }
        Text(value, color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun GameOverScreen(
    saveData: SaveData,
    onRetry: () -> Unit,
    onMainMenu: () -> Unit
) {
    val skin = SkinCatalog.byId(saveData.selectedSkinId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1438), Color(0xFF1A2254), Color(0xFF080E26))))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Twinkling night stars
            for (i in 0 until 24) {
                val sx = (i * 137f) % size.width
                val sy = (i * 73f) % (size.height * 0.7f)
                drawCircle(Color(0x88FFFFFF), if (i % 3 == 0) 2.8f else 1.6f, Offset(sx, sy))
            }
            // Cliff ledge with kneeling sad explorer
            drawOval(Color(0xFF1E2942), Offset(size.width * 0.04f, size.height * 0.72f), androidx.compose.ui.geometry.Size(size.width * 0.42f, size.height * 0.45f))
            CharacterRenderer.drawExplorer(
                drawScope = this,
                centerX = size.width * 0.25f,
                feetY = size.height * 0.78f,
                scale = 2.2f,
                facingRight = true,
                animState = PlayerAnimState.DEFEAT,
                animTime = 0f,
                skin = skin
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .safeDrawingPadding()
                .padding(end = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Game Over",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 46.sp,
                    brush = Brush.verticalGradient(listOf(Color(0xFFFF7A7A), Color(0xFFD50000))),
                    shadow = Shadow(Color(0xFF330000), Offset(0f, 5f), 4f)
                )
            )
            Text(
                text = "Try Again?",
                color = Color.White,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            GlossyPillButton(
                text = "Retry",
                onClick = onRetry,
                style = PillButtonStyle.BLUE,
                icon = Icons.Default.Refresh,
                height = 52.dp,
                fontSize = 18.sp,
                tag = "gameover_retry_button",
                modifier = Modifier.width(210.dp)
            )
            GlossyPillButton(
                text = "Main Menu",
                onClick = onMainMenu,
                style = PillButtonStyle.PURPLE,
                icon = Icons.Default.Home,
                height = 50.dp,
                fontSize = 16.sp,
                tag = "gameover_menu_button",
                modifier = Modifier.width(210.dp)
            )
        }
    }
}

@Composable
fun SettingsScreen(
    settings: GameSettings,
    onUpdateSettings: (GameSettings) -> Unit,
    onResetProgress: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var showResetConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A245C), Color(0xFF0E3880), Color(0xFF081B45)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.92f)
                .shadow(16.dp, RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(PanelNavyLight, PanelNavy)))
                .border(3.dp, PanelStroke, RoundedCornerShape(24.dp))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleNavButton(onClick = onBack, tag = "settings_back_button")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Settings", color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                }
                Spacer(Modifier.size(48.dp))
            }

            SettingsSliderRow(
                icon = Icons.Default.MusicNote,
                label = "Music Volume",
                value = settings.musicVolume,
                onChange = { onUpdateSettings(settings.copy(musicVolume = it)) }
            )
            SettingsSliderRow(
                icon = Icons.Default.VolumeUp,
                label = "SFX Volume",
                value = settings.sfxVolume,
                onChange = { onUpdateSettings(settings.copy(sfxVolume = it)) }
            )
            SettingsSliderRow(
                icon = Icons.Default.TouchApp,
                label = "Control Opacity",
                value = settings.controlOpacity,
                range = 0.35f..1.0f,
                onChange = { onUpdateSettings(settings.copy(controlOpacity = it)) }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Vibration, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Vibration", color = Color.White, fontFamily = FredokaFontFamily, fontSize = 15.sp)
                }
                Switch(
                    checked = settings.vibrationEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(vibrationEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF2E9E47))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Graphics Quality selector
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Graphics", color = TextSkySoft, fontFamily = FredokaFontFamily, fontSize = 14.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A1F4A))
                            .border(1.8.dp, PanelStroke, RoundedCornerShape(10.dp))
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val next = GraphicsQuality.entries[(settings.graphicsQuality.ordinal + 1) % GraphicsQuality.entries.size]
                                onUpdateSettings(settings.copy(graphicsQuality = next))
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(settings.graphicsQuality.label, color = GoldHighlight, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                // Control Layout selector
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Controls", color = TextSkySoft, fontFamily = FredokaFontFamily, fontSize = 14.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0A1F4A))
                            .border(1.8.dp, PanelStroke, RoundedCornerShape(10.dp))
                            .minimumInteractiveComponentSize()
                            .clickable {
                                val next = ControlLayout.entries[(settings.controlLayout.ordinal + 1) % ControlLayout.entries.size]
                                onUpdateSettings(settings.copy(controlLayout = next))
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(settings.controlLayout.label, color = CrystalCyan, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                GlossyPillButton(
                    text = "Reset Progress",
                    onClick = { showResetConfirm = true },
                    style = PillButtonStyle.RED,
                    icon = Icons.Default.Warning,
                    height = 48.dp,
                    fontSize = 14.sp,
                    tag = "settings_reset_button",
                    modifier = Modifier.width(220.dp)
                )
            }
        }

        if (showResetConfirm) {
            AlertDialog(
                onDismissRequest = { showResetConfirm = false },
                containerColor = PanelNavy,
                title = { Text("Reset All Progress?", color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
                text = { Text("This clears all unlocked levels, stars, crystal shards, gems, and outfits.", color = TextSkySoft, fontFamily = NunitoFontFamily) },
                confirmButton = {
                    TextButton(onClick = {
                        showResetConfirm = false
                        onResetProgress()
                    }) {
                        Text("Reset", color = ButtonRedTop, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetConfirm = false }) {
                        Text("Cancel", color = Color.White, fontFamily = FredokaFontFamily)
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float> = 0f..1f,
    onChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White, fontFamily = FredokaFontFamily, fontSize = 14.sp, modifier = Modifier.width(125.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ButtonBlueTop,
                activeTrackColor = CrystalCyan,
                inactiveTrackColor = Color(0xFF0B204A)
            ),
            modifier = Modifier.weight(1f)
        )
        Text("${(value * 100).toInt()}%", color = TextSkySoft, fontFamily = FredokaFontFamily, fontSize = 12.sp, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
    }
}

@Composable
fun CreditsScreen(onBack: () -> Unit) {
    BackHandler { onBack() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E3F8A), Color(0xFF082252)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(PanelNavy.copy(alpha = 0.94f))
                .border(3.dp, GoldMain, RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WoodRibbonBanner(text = "Credits", fontSize = 22.sp)
            Text("Skybound – The Lost Islands", color = GoldHighlight, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("5 Floating Worlds • 100 Unique Levels • 6 Power-Ups\nOffline Adventure Platformer", color = TextSkySoft, fontFamily = NunitoFontFamily, fontSize = 13.sp, textAlign = TextAlign.Center)
            Text("Designed & Built with Kotlin, Jetpack Compose,\nCustom 2D Canvas Engine & Procedural Audio", color = Color.White, fontFamily = NunitoFontFamily, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            GlossyPillButton("Back to Menu", onBack, style = PillButtonStyle.GOLD, icon = Icons.Default.Home, tag = "credits_back_button", modifier = Modifier.width(200.dp))
        }
    }
}

@Composable
fun StoryEndingScreen(
    saveData: SaveData,
    onCredits: () -> Unit,
    onBackToMenu: () -> Unit
) {
    BackHandler { onBackToMenu() }
    val transition = rememberInfiniteTransition(label = "ending_anim")
    val animTime by transition.animateFloat(0f, 62.83f, infiniteRepeatable(tween(62830, easing = LinearEasing)), label = "end_t")
    val levelsDone = saveData.levelProgress.values.count { it.completed }
    val worldsDone = saveData.collectedCrystalWorlds.size

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawWorldBackdrop(WorldManager.config(WorldId.SKY_KINGDOM), animTime, 0f, GraphicsQuality.HIGH, w, h, showCastle = false)

            val cx = w * 0.5f
            val cy = h * 0.30f
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0x9928F0FF), Color.Transparent), Offset(cx, cy), h * 0.42f),
                radius = h * 0.42f,
                center = Offset(cx, cy)
            )

            val islandColors = listOf(Color(0xFF56D63F), Color(0xFF80E8FF), Color(0xFFFFD166), Color(0xFFE040FB), Color(0xFFFFEE58))
            for (i in 0 until 5) {
                val angle = -Math.PI + (i + 0.5) * (Math.PI / 5.0)
                val ix = cx + cos(angle).toFloat() * w * 0.34f
                val iy = cy + sin(angle).toFloat() * h * 0.18f + h * 0.14f + sin(animTime * 2f + i) * 5f
                drawLine(Color(0xCCFFFFFF), Offset(cx, cy), Offset(ix, iy), strokeWidth = 3f)
                drawCircle(islandColors[i], 20f, Offset(ix, iy))
                drawCircle(Color.White, 20f, Offset(ix, iy), style = Stroke(2.5f))
            }

            val floatY = cy + sin(animTime * 3f) * 7f
            val crystal = Path().apply {
                moveTo(cx, floatY - 58f)
                lineTo(cx + 38f, floatY)
                lineTo(cx, floatY + 58f)
                lineTo(cx - 38f, floatY)
                close()
            }
            drawPath(crystal, Brush.verticalGradient(listOf(Color.White, CrystalCyan, CrystalBlue)))
            drawPath(crystal, Color.White, style = Stroke(3.5f))
            drawStarShape(cx + 46f, floatY - 40f, 12f, 5f, GoldHighlight, Color.Transparent)
            drawStarShape(cx - 48f, floatY - 18f, 9f, 4f, Color.White, Color.Transparent)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 12.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "THE SKY CRYSTAL IS RESTORED",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 25.sp,
                    color = Color.White,
                    shadow = Shadow(Color(0xFF0A245C), Offset(0f, 4f), 6f)
                ),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Skybound – The Lost Islands • The End",
                color = GoldHighlight,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )

            // Stats Card
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelNavy.copy(alpha = 0.88f))
                    .border(2.dp, GoldMain, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                EndingStat("Levels", "$levelsDone / 100", Icons.Default.Flag)
                EndingStat("Stars", "${saveData.totalStars()}", Icons.Default.Star)
                EndingStat("Gems", "${saveData.totalGems}", Icons.Default.Diamond)
                EndingStat("Worlds", "$worldsDone / 5", Icons.Default.Public)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlossyPillButton(
                    text = "Credits",
                    onClick = onCredits,
                    style = PillButtonStyle.BLUE,
                    icon = Icons.Default.Info,
                    height = 48.dp,
                    fontSize = 15.sp,
                    tag = "ending_credits_button",
                    modifier = Modifier.width(160.dp)
                )
                GlossyPillButton(
                    text = "Main Menu",
                    onClick = onBackToMenu,
                    style = PillButtonStyle.GOLD,
                    icon = Icons.Default.Home,
                    height = 48.dp,
                    fontSize = 16.sp,
                    tag = "ending_menu_button",
                    modifier = Modifier.width(190.dp)
                )
            }
        }
    }
}

@Composable
private fun EndingStat(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = GoldHighlight, modifier = Modifier.size(18.dp))
        Text(value, color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(label, color = TextSkySoft, fontFamily = NunitoFontFamily, fontSize = 10.sp)
    }
}
