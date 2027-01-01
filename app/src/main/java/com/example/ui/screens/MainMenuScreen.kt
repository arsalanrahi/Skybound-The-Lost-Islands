package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.SaveData
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.PillButtonStyle
import com.example.ui.components.SkyCrystalLogo
import com.example.ui.components.WoodRibbonBanner
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.GoldHighlight
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.PanelNavy
import com.example.ui.theme.PanelNavyLight
import com.example.ui.theme.PanelStroke
import com.example.ui.theme.TextSkySoft
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainMenuScreen(
    saveData: SaveData,
    onPlay: () -> Unit,
    onContinue: () -> Unit,
    onWorldSelection: () -> Unit,
    onCustomization: () -> Unit,
    onStoryGallery: () -> Unit,
    onSettings: () -> Unit,
    onCredits: () -> Unit,
    onStartFromBeginning: () -> Unit = onPlay
) {
    var showPlayChoice by remember { mutableStateOf(false) }
    val hasProgress = saveData.hasProgress()
    val resumeLevel = saveData.resumeGlobalLevel()
    val resumeLabel = saveData.formatLevelLabel(resumeLevel)

    val transition = rememberInfiniteTransition(label = "menu_anim")
    val animTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI * 10).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 62830, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "menu_time"
    )
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "menu_bg_breathe"
    )

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(id = R.drawable.img_menu_main_bg_1798697872626)
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed illustrated key art matching the exact reference main menu scene
        if (LocalInspectionMode.current) {
            Image(
                painter = painterResource(id = R.drawable.img_menu_main_bg_1798697872626),
                contentDescription = "Skybound main menu landscape",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.01f + breathe * 0.025f
                        scaleX = s
                        scaleY = s
                    }
            )
        } else {
            AsyncImage(
                model = R.drawable.img_menu_main_bg_1798697872626,
                contentDescription = "Skybound main menu landscape",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.01f + breathe * 0.025f
                        scaleX = s
                        scaleY = s
                    }
            )
        }

        // Subtle sparkling sky motes & castle glow shimmer (keeps sky bright and vivid!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            for (i in 0 until 14) {
                val seed = i * 2.13f
                val isCastleSide = i % 2 == 0
                val px = if (isCastleSide) {
                    w * (0.68f + 0.28f * (sin(seed * 2.7f + animTime * 0.14f) * 0.5f + 0.5f))
                } else {
                    w * (0.28f + 0.42f * (cos(seed * 1.9f + animTime * 0.08f) * 0.5f + 0.5f))
                }
                val py = h * (0.10f + 0.72f * (sin(seed * 1.7f + animTime * (0.07f + (i % 3) * 0.02f)) * 0.5f + 0.5f))
                val pulse = 0.25f + 0.75f * ((sin(animTime * 2.5f + seed * 3.5f) + 1f) * 0.5f)
                val r = (2f + (i % 3) * 1.3f) * (0.8f + 0.35f * pulse)
                val color = if (i % 3 == 0) Color(0xFFFFF59D) else Color(0xFFFFFFFF)
                drawCircle(color.copy(alpha = 0.22f * pulse), r * 2.6f, Offset(px, py))
                drawCircle(color.copy(alpha = 0.85f * pulse), r, Offset(px, py))
            }
        }

        // Top-right Story Gallery pill keeps the exact center stack clean like the screenshot
        GlossyPillButton(
            text = "Story",
            onClick = onStoryGallery,
            style = PillButtonStyle.PURPLE,
            icon = Icons.Default.AutoStories,
            height = 48.dp,
            fontSize = 13.sp,
            tag = "menu_story_button",
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 8.dp, end = 12.dp)
                .width(104.dp)
        )

        // Centered Logo + Clean Glossy Button Stack floating straight over the blue sky
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val isTall = maxHeight >= 420.dp
            val stackWidth = if (maxWidth >= 760.dp) 256.dp else 238.dp

            Column(
                modifier = Modifier.wrapContentHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SkyCrystalLogo(
                    compact = !isTall,
                    modifier = Modifier.graphicsLayer {
                        translationY = sin(animTime * 1.5f) * 3f
                    }
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isTall) 6.dp else 4.dp),
                    modifier = Modifier.width(stackWidth)
                ) {
                    GlossyPillButton(
                        text = "Play",
                        onClick = {
                            if (hasProgress) {
                                showPlayChoice = true
                            } else {
                                onPlay()
                            }
                        },
                        style = PillButtonStyle.GOLD,
                        icon = Icons.Default.PlayArrow,
                        height = 48.dp,
                        fontSize = if (isTall) 20.sp else 18.sp,
                        tag = "menu_play_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlossyPillButton(
                        text = if (hasProgress) "Continue $resumeLabel" else "Continue",
                        onClick = onContinue,
                        style = PillButtonStyle.BLUE,
                        icon = Icons.Default.PlayArrow,
                        height = 48.dp,
                        fontSize = 14.sp,
                        tag = "menu_continue_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlossyPillButton(
                        text = "World Selection",
                        onClick = onWorldSelection,
                        style = PillButtonStyle.BLUE,
                        icon = Icons.Default.Public,
                        height = 48.dp,
                        fontSize = 13.sp,
                        tag = "menu_worlds_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlossyPillButton(
                        text = "Character Customization",
                        onClick = onCustomization,
                        style = PillButtonStyle.BLUE,
                        icon = Icons.Default.Checkroom,
                        height = 48.dp,
                        fontSize = 12.sp,
                        tag = "menu_customization_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isTall) {
                        GlossyPillButton(
                            text = "Settings",
                            onClick = onSettings,
                            style = PillButtonStyle.BLUE,
                            icon = Icons.Default.Settings,
                            height = 48.dp,
                            fontSize = 13.sp,
                            tag = "menu_settings_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlossyPillButton(
                            text = "Credits",
                            onClick = onCredits,
                            style = PillButtonStyle.BLUE,
                            icon = Icons.Default.Info,
                            height = 48.dp,
                            fontSize = 13.sp,
                            tag = "menu_credits_button",
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            GlossyPillButton(
                                text = "Settings",
                                onClick = onSettings,
                                style = PillButtonStyle.BLUE,
                                icon = Icons.Default.Settings,
                                height = 48.dp,
                                fontSize = 12.sp,
                                tag = "menu_settings_button",
                                modifier = Modifier.weight(1f)
                            )
                            GlossyPillButton(
                                text = "Credits",
                                onClick = onCredits,
                                style = PillButtonStyle.BLUE,
                                icon = Icons.Default.Info,
                                height = 48.dp,
                                fontSize = 12.sp,
                                tag = "menu_credits_button",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Bottom-left outlined gold tagline matching the reference screenshot
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .safeDrawingPadding()
                .padding(start = 18.dp, bottom = 8.dp)
        ) {
            Text(
                text = "Explore • Jump • Collect • Restore",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color(0xFF1F1206),
                    drawStyle = Stroke(width = 5f, join = StrokeJoin.Round)
                )
            )
            Text(
                text = "Explore • Jump • Collect • Restore",
                style = TextStyle(
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = GoldHighlight
                )
            )
        }

        // Progress-safe Play choice dialog when player already has saved levels!
        if (showPlayChoice) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA041029)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .fillMaxWidth(0.86f)
                        .shadow(16.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(PanelNavyLight, PanelNavy)))
                        .border(3.dp, PanelStroke, RoundedCornerShape(24.dp))
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WoodRibbonBanner(text = "Your Progress", fontSize = 19.sp)
                    Text(
                        text = "Saved at Level $resumeLabel • ${saveData.completedCount()} / 100 Levels Completed\nYour saved stars & unlocked levels stay safe!",
                        color = TextSkySoft,
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    GlossyPillButton(
                        text = "Continue Level $resumeLabel",
                        onClick = {
                            showPlayChoice = false
                            onContinue()
                        },
                        style = PillButtonStyle.GOLD,
                        icon = Icons.Default.PlayArrow,
                        height = 48.dp,
                        fontSize = 15.sp,
                        tag = "play_choice_continue",
                        modifier = Modifier.fillMaxWidth()
                    )
                    GlossyPillButton(
                        text = "Start from Level 1-1",
                        onClick = {
                            showPlayChoice = false
                            onStartFromBeginning()
                        },
                        style = PillButtonStyle.BLUE,
                        icon = Icons.Default.Refresh,
                        height = 48.dp,
                        fontSize = 14.sp,
                        tag = "play_choice_restart",
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { showPlayChoice = false }) {
                        Text(
                            text = "Cancel",
                            color = Color.White,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
