package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LevelManager
import com.example.data.WorldManager
import com.example.model.GraphicsQuality
import com.example.model.SaveData
import com.example.model.WorldId
import com.example.rendering.GameRenderer.drawWorldBackdrop
import com.example.ui.components.CircleNavButton
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.PillButtonStyle
import com.example.ui.components.StarIconCanvas
import com.example.ui.components.WoodRibbonBanner
import com.example.ui.components.WorldArtworkCanvas
import com.example.ui.theme.*

@Composable
fun LevelSelectScreen(
    worldId: WorldId,
    selectedLevelNumber: Int,
    saveData: SaveData,
    onSelectLevelNumber: (Int) -> Unit,
    onStartLevel: (Int) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val theme = WorldManager.config(worldId)
    val levels = LevelManager.getWorldLevels(worldId)
    val activeLevel = levels[(selectedLevelNumber - 1).coerceIn(0, levels.lastIndex)]
    val activeUnlocked = saveData.isLevelUnlocked(activeLevel.globalIndex)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawWorldBackdrop(
                theme = theme,
                time = 2.0f,
                cameraX = 60f,
                quality = GraphicsQuality.MEDIUM,
                w = size.width,
                h = size.height
            )
            drawRect(Color(0x6606183A))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleNavButton(onClick = onBack, tag = "level_select_back")
                WoodRibbonBanner(text = "Level Select – ${theme.name}", fontSize = 20.sp)
                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left panel: All 20 levels in a sleek 5 x 4 scrollable glossy tile grid!
                Box(
                    modifier = Modifier
                        .weight(1.42f)
                        .fillMaxHeight(0.95f)
                        .shadow(10.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(PanelNavy.copy(alpha = 0.90f))
                        .border(2.5.dp, PanelStroke.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
                        .padding(10.dp)
                ) {
                    val rowCount = (levels.size + 4) / 5
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (rowIdx in 0 until rowCount) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (colIdx in 0..4) {
                                    val idx = rowIdx * 5 + colIdx
                                    if (idx >= levels.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                        continue
                                    }
                                    val lvl = levels[idx]
                                    val unlocked = saveData.isLevelUnlocked(lvl.globalIndex)
                                    val prog = saveData.levelProgress[lvl.globalIndex]
                                    val stars = prog?.stars ?: 0
                                    val isSelected = lvl.levelNumber == selectedLevelNumber
                                    val tileShape = RoundedCornerShape(12.dp)

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .testTag("level_tile_${lvl.globalIndex}")
                                            .clip(tileShape)
                                            .background(
                                                when {
                                                    !unlocked -> Brush.verticalGradient(listOf(Color(0xFF5A6B7C), Color(0xFF334150)))
                                                    lvl.levelNumber == 20 -> Brush.verticalGradient(listOf(Color(0xFFFFB74D), Color(0xFFD84315)))
                                                    else -> Brush.verticalGradient(listOf(ButtonBlueTop, ButtonBlueBottom))
                                                }
                                            )
                                            .border(
                                                width = if (isSelected) 3.dp else 1.8.dp,
                                                color = if (isSelected) GoldHighlight else Color(0xFF0A2458),
                                                shape = tileShape
                                            )
                                            .clickable(enabled = unlocked) { onSelectLevelNumber(lvl.levelNumber) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "${worldId.index + 1}-${lvl.levelNumber}",
                                                color = Color.White,
                                                fontFamily = FredokaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            if (unlocked) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    for (s in 1..3) {
                                                        StarIconCanvas(
                                                            filled = s <= stars,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                    }
                                                }
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Locked",
                                                    tint = Color(0xFFCFD8DC),
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Right panel: Selected level preview artwork + goal + Play button!
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(0.95f)
                        .shadow(10.dp, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .background(PanelNavy.copy(alpha = 0.94f))
                        .border(2.5.dp, Color(theme.frameBorderColor), RoundedCornerShape(20.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    ) {
                        WorldArtworkCanvas(worldId = worldId, modifier = Modifier.fillMaxSize())
                        if (activeLevel.isBossLevel || activeLevel.hasCrystalFragment) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xDD6A1B9A))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (activeLevel.isBossLevel) "FINAL BOSS" else "CRYSTAL SHARD",
                                    color = GoldHighlight,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "${worldId.index + 1}-${activeLevel.levelNumber}: ${activeLevel.title}",
                        color = GoldHighlight,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Text(
                        text = activeLevel.storyIntro,
                        color = TextSkySoft,
                        fontFamily = NunitoFontFamily,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        lineHeight = 14.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    GlossyPillButton(
                        text = if (activeUnlocked) "Play" else "Locked",
                        onClick = { onStartLevel(activeLevel.globalIndex) },
                        style = PillButtonStyle.GOLD,
                        icon = Icons.Default.PlayArrow,
                        enabled = activeUnlocked,
                        height = 48.dp,
                        fontSize = 18.sp,
                        tag = "level_play_button",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
