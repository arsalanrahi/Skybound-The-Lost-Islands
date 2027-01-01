package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SkinCatalog
import com.example.model.PlayerAnimState
import com.example.model.SaveData
import com.example.rendering.CharacterRenderer
import com.example.ui.components.CircleNavButton
import com.example.ui.components.GemIconCanvas
import com.example.ui.components.GlossyPillButton
import com.example.ui.components.PillButtonStyle
import com.example.ui.theme.*

@Composable
fun CustomizationScreen(
    saveData: SaveData,
    onUnlockSkin: (String) -> Unit,
    onEquipSkin: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val skins = SkinCatalog.allSkins
    var previewIndex by remember {
        mutableIntStateOf(skins.indexOfFirst { it.id == saveData.selectedSkinId }.coerceAtLeast(0))
    }
    val previewSkin = skins[previewIndex]
    val isUnlocked = saveData.unlockedSkins.contains(previewSkin.id)
    val isEquipped = saveData.selectedSkinId == previewSkin.id
    val canAfford = saveData.totalGems >= previewSkin.costGems
    val rarityColor = Color(previewSkin.rarity.badgeColorHex)

    val transition = rememberInfiniteTransition(label = "cust_anim")
    val animTime by transition.animateFloat(
        initialValue = 0f,
        targetValue = 62.83f,
        animationSpec = infiniteRepeatable(tween(62830, easing = LinearEasing)),
        label = "cust_time"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A245C), Color(0xFF0E3880), Color(0xFF071A42)))
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleNavButton(onClick = onBack, tag = "custom_back_button")

                Box(
                    modifier = Modifier
                        .shadow(8.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(ButtonBlueTop, PanelNavy)))
                        .border(2.5.dp, PanelStroke, RoundedCornerShape(16.dp))
                        .padding(horizontal = 22.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Outfits (${saveData.unlockedSkins.size}/${skins.size})",
                        color = Color.White,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                }

                // Gem bank badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelNavy.copy(alpha = 0.92f))
                        .border(2.dp, GemPurple, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    GemIconCanvas(modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${saveData.totalGems}",
                        color = Color.White,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Glowing cyan pedestal + live animated hero preview + cycle arrows
                Box(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width * 0.5f
                        val py = size.height * 0.76f
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.Transparent, rarityColor.copy(alpha = 0.25f), rarityColor.copy(alpha = 0.40f)),
                                startY = size.height * 0.10f,
                                endY = py
                            ),
                            topLeft = Offset(cx - 88f, size.height * 0.10f),
                            size = Size(176f, py - size.height * 0.10f)
                        )
                        drawOval(Color(0xFF007ACC), Offset(cx - 104f, py - 14f), Size(208f, 40f))
                        drawOval(rarityColor.copy(alpha = 0.92f), Offset(cx - 94f, py - 22f), Size(188f, 34f))
                        drawOval(Color.White, Offset(cx - 94f, py - 22f), Size(188f, 34f), style = Stroke(3f))

                        val scale = (size.height / 138f).coerceIn(1.75f, 2.85f)
                        CharacterRenderer.drawExplorer(
                            drawScope = this,
                            centerX = cx,
                            feetY = py - 4f,
                            scale = scale,
                            facingRight = true,
                            animState = if (isEquipped) PlayerAnimState.VICTORY else PlayerAnimState.IDLE,
                            animTime = animTime,
                            skin = previewSkin
                        )
                    }

                    // Rarity Pill above preview
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(rarityColor.copy(alpha = 0.24f))
                            .border(1.5.dp, rarityColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = previewSkin.rarity.label.uppercase(),
                            color = rarityColor,
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }

                    // Cycle arrows
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous outfit",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable { previewIndex = (previewIndex - 1 + skins.size) % skins.size }
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next outfit",
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clickable { previewIndex = (previewIndex + 1) % skins.size }
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 0.dp)
                    ) {
                        Text(previewSkin.name, color = GoldHighlight, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(previewSkin.subtitle, color = TextSkySoft, fontFamily = NunitoFontFamily, fontSize = 11.sp)
                    }
                }

                // Right: Scrollable 20-outfit portrait grid + Gem cost & Unlock/Equip button!
                Column(
                    modifier = Modifier
                        .weight(1.38f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(PanelNavy.copy(alpha = 0.88f))
                            .border(2.5.dp, PanelStroke, RoundedCornerShape(20.dp))
                            .padding(8.dp)
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            itemsIndexed(skins, key = { _, s -> s.id }) { idx, skin ->
                                val unlocked = saveData.unlockedSkins.contains(skin.id)
                                val equipped = saveData.selectedSkinId == skin.id
                                val selected = idx == previewIndex
                                val rColor = Color(skin.rarity.badgeColorHex)
                                val tileShape = RoundedCornerShape(14.dp)

                                Box(
                                    modifier = Modifier
                                        .aspectRatio(0.95f)
                                        .testTag("skin_tile_${skin.id}")
                                        .clip(tileShape)
                                        .background(
                                            if (selected) Color(0xFF1F54A8)
                                            else Color(0xFF102A5C)
                                        )
                                        .border(
                                            width = if (selected) 3.dp else 1.8.dp,
                                            color = when {
                                                selected -> GoldHighlight
                                                equipped -> Color(0xFF4CFF88)
                                                unlocked -> rColor
                                                else -> rColor.copy(alpha = 0.45f)
                                            },
                                            shape = tileShape
                                        )
                                        .clickable { previewIndex = idx }
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val s = (size.height / 76f).coerceIn(0.75f, 1.35f)
                                        CharacterRenderer.drawExplorer(
                                            drawScope = this,
                                            centerX = size.width * 0.5f,
                                            feetY = size.height * 0.90f,
                                            scale = s,
                                            facingRight = true,
                                            animState = PlayerAnimState.IDLE,
                                            animTime = animTime + idx * 0.4f,
                                            skin = skin
                                        )
                                    }
                                    if (equipped) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF2E7D32))
                                                .border(1.5.dp, Color.White, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = "Equipped", tint = Color.White, modifier = Modifier.size(13.dp))
                                        }
                                    } else if (!unlocked) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(3.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xDD0D1B38))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Lock, contentDescription = null, tint = rColor, modifier = Modifier.size(9.dp))
                                                Spacer(Modifier.width(2.dp))
                                                Text("${skin.costGems}", color = Color.White, fontFamily = FredokaFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Bottom cost + Unlock / Equip bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(PanelNavy.copy(alpha = 0.92f))
                                .border(2.dp, PanelStroke, RoundedCornerShape(14.dp))
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            GemIconCanvas(modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isUnlocked) "Owned" else "${previewSkin.costGems}",
                                color = if (isUnlocked) Color(0xFF69F0AE) else Color.White,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }

                        GlossyPillButton(
                            text = when {
                                isEquipped -> "Equipped"
                                isUnlocked -> "Equip"
                                canAfford -> "Unlock"
                                else -> "Need ${previewSkin.costGems - saveData.totalGems} more"
                            },
                            onClick = {
                                if (isUnlocked && !isEquipped) {
                                    onEquipSkin(previewSkin.id)
                                } else if (!isUnlocked && canAfford) {
                                    onUnlockSkin(previewSkin.id)
                                }
                            },
                            style = when {
                                isEquipped -> PillButtonStyle.GREEN
                                isUnlocked -> PillButtonStyle.BLUE
                                canAfford -> PillButtonStyle.GOLD
                                else -> PillButtonStyle.BLUE
                            },
                            enabled = !isEquipped && (isUnlocked || canAfford),
                            height = 48.dp,
                            fontSize = 15.sp,
                            tag = "skin_action_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
