package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WorldManager
import com.example.model.SaveData
import com.example.model.WorldId
import com.example.ui.components.CircleNavButton
import com.example.ui.components.GemIconCanvas
import com.example.ui.components.StarIconCanvas
import com.example.ui.components.WoodRibbonBanner
import com.example.ui.components.WorldArtworkCanvas
import com.example.ui.theme.*

@Composable
fun WorldSelectScreen(
    saveData: SaveData,
    onSelectWorld: (WorldId) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_cutscene_five_islands_1798636471444),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x99051436), Color(0x88081C44), Color(0xBA040F29))
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar with Back, wooden Select World banner, and Star/Gem counters
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleNavButton(onClick = onBack, tag = "world_select_back")
                WoodRibbonBanner(text = "Select World", fontSize = 22.sp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelNavy.copy(alpha = 0.88f))
                        .border(2.dp, PanelStroke, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    StarIconCanvas(filled = true, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${saveData.totalStars()}", color = StarGold, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.width(10.dp))
                    GemIconCanvas(modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("${saveData.totalGems}", color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 5 side-by-side illustrated portrait World Cards matching the mockup!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorldId.entries.forEach { worldId ->
                    val cfg = WorldManager.config(worldId)
                    val unlocked = saveData.isWorldUnlocked(worldId)
                    val stars = saveData.worldStars(worldId)
                    val percent = saveData.worldCompletionPercent(worldId)
                    val hasCrystal = saveData.collectedCrystalWorlds.contains(worldId.index)
                    val cardShape = RoundedCornerShape(18.dp)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(0.92f)
                            .testTag("world_card_${worldId.index}")
                            .shadow(10.dp, cardShape)
                            .clip(cardShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(cfg.frameBorderColor).copy(alpha = 0.45f),
                                        PanelNavy.copy(alpha = 0.96f)
                                    )
                                )
                            )
                            .border(
                                width = 3.dp,
                                color = if (unlocked) Color(cfg.frameBorderColor) else Color(0xFF607D8B),
                                shape = cardShape
                            )
                            .clickable(enabled = unlocked) { onSelectWorld(worldId) }
                            .padding(6.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1.1f)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                WorldArtworkCanvas(worldId = worldId, modifier = Modifier.fillMaxSize())
                                if (!unlocked) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x4E061226)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Locked",
                                            tint = Color(0xFFFFE082),
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                } else if (hasCrystal) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xCC006064))
                                            .border(1.dp, CrystalCyan, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        Text("SHARD", color = CrystalCyan, fontFamily = FredokaFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = cfg.name,
                                color = Color.White,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                lineHeight = 15.sp
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            if (unlocked) {
                                Text(
                                    text = "$percent%",
                                    color = GoldHighlight,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StarIconCanvas(filled = true, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "$stars / 60",
                                        color = TextSkySoft,
                                        fontFamily = FredokaFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = cfg.unlockHint,
                                    color = TextMuted,
                                    fontFamily = NunitoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
            }
        }
    }
}
