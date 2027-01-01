package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.VoicePackState
import com.example.data.WorldManager
import com.example.model.CutsceneId
import com.example.model.SaveData
import com.example.story.StoryGalleryManager
import com.example.ui.components.CircleNavButton
import com.example.ui.components.WoodRibbonBanner
import com.example.ui.components.WorldArtworkCanvas
import com.example.ui.theme.*

@Composable
fun StoryGalleryScreen(
    saveData: SaveData,
    voicePackState: VoicePackState,
    onDownloadVoices: () -> Unit,
    onCancelDownload: () -> Unit,
    onTestVoice: () -> Unit,
    onReplayCutscene: (CutsceneId) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val unlockedCount = StoryGalleryManager.entries.count { StoryGalleryManager.isUnlocked(it, saveData.storyProgress) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A245C), Color(0xFF143C85), Color(0xFF071A42))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CircleNavButton(onClick = onBack, tag = "gallery_back_button")

                WoodRibbonBanner(text = "Story Gallery", fontSize = 20.sp)

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(PanelNavy.copy(alpha = 0.9f))
                        .border(2.dp, CrystalCyan, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Chapters $unlockedCount/${StoryGalleryManager.entries.size}",
                        color = GoldHighlight,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            StoryVoicePackBar(
                state = voicePackState,
                onDownload = onDownloadVoices,
                onCancel = onCancelDownload,
                onTest = onTestVoice
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(StoryGalleryManager.entries, key = { it.id }) { entry ->
                    val unlocked = StoryGalleryManager.isUnlocked(entry, saveData.storyProgress)
                    val theme = WorldManager.config(entry.worldId)
                    val cardShape = RoundedCornerShape(16.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .shadow(6.dp, cardShape)
                            .clip(cardShape)
                            .background(PanelNavy)
                            .border(
                                width = 2.5.dp,
                                color = if (unlocked) Color(theme.frameBorderColor) else Color(0xFF3E4E6E),
                                shape = cardShape
                            )
                            .clickable(enabled = unlocked) {
                                onReplayCutscene(entry.cutsceneId)
                            }
                            .testTag("gallery_card_${entry.id}")
                    ) {
                        WorldArtworkCanvas(
                            worldId = entry.worldId,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(if (unlocked) 0x3806142E else 0x8A0A1024))
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (unlocked) Color(0xAA0A2A66) else Color(0xAA1F2433))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (unlocked) Icons.Default.PlayArrow else Icons.Default.Lock,
                                    contentDescription = if (unlocked) "Replay ${entry.title}" else "Locked",
                                    tint = if (unlocked) GoldHighlight else Color(0xFF90A4AE),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = entry.title,
                                    color = if (unlocked) Color.White else Color(0xFFB0BEC5),
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (unlocked) entry.subtitle else entry.unlockHint,
                                    color = if (unlocked) GoldHighlight else Color(0xFF90A4AE),
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 10.sp,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoryVoicePackBar(
    state: VoicePackState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onTest: () -> Unit
) {
    val barShape = RoundedCornerShape(16.dp)
    val accentBorder = if (state.isComplete) Color(0xFF4ADE80) else CrystalCyan.copy(alpha = 0.85f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, barShape)
            .clip(barShape)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color(0xE80A1F4A),
                        Color(0xE813316B),
                        Color(0xE80A1F4A)
                    )
                )
            )
            .border(2.dp, accentBorder, barShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("voice_pack_card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (state.isComplete) Color(0xFF14532D) else Color(0xFF103A7E)
                )
                .border(1.5.dp, accentBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (state.isComplete) Icons.Default.CheckCircle else Icons.Default.RecordVoiceOver,
                contentDescription = "Story Voice Pack",
                tint = if (state.isComplete) Color(0xFF86EFAC) else GoldHighlight,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Story Voices (Offline)",
                    color = Color.White,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (state.isComplete) Color(0xAA14532D) else Color(0xAA0C2D66)
                        )
                        .border(
                            1.dp,
                            if (state.isComplete) Color(0xFF4ADE80) else CrystalCyan.copy(alpha = 0.7f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (state.totalCount > 0) "${state.downloadedCount}/${state.totalCount}" else "—",
                        color = if (state.isComplete) Color(0xFF86EFAC) else GoldHighlight,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            LinearProgressIndicator(
                progress = { state.progressFraction },
                color = if (state.isComplete) Color(0xFF4ADE80) else GoldHighlight,
                trackColor = Color(0x66FFFFFF),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
            )

            Text(
                text = state.statusMessage,
                color = if (state.lastError != null && !state.isDownloading) Color(0xFFFFD6A5) else Color(0xFFDCEBFF),
                fontFamily = NunitoFontFamily,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Test Voice Preview button (>=48.dp touch target)
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2B6CB0), Color(0xFF1A4380))))
                .border(1.5.dp, CrystalCyan, RoundedCornerShape(12.dp))
                .clickable { onTest() }
                .padding(horizontal = 12.dp)
                .testTag("voice_pack_test_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.VolumeUp,
                contentDescription = "Test Character Voice",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Test",
                color = Color.White,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        // Download / Cancel / Ready action button (>=48.dp touch target)
        when {
            state.isDownloading -> {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFC53030), Color(0xFF822727))))
                        .border(1.5.dp, Color(0xFFFC8181), RoundedCornerShape(12.dp))
                        .clickable { onCancel() }
                        .padding(horizontal = 12.dp)
                        .testTag("voice_pack_cancel_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cancel Voice Download",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Stop",
                        color = Color.White,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            state.isComplete -> {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF14532D))
                        .border(1.5.dp, Color(0xFF4ADE80), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp)
                        .testTag("voice_pack_ready_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Voices Ready Offline",
                        tint = Color(0xFF86EFAC),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Ready",
                        color = Color(0xFF86EFAC),
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFF59E0B))))
                        .border(1.5.dp, Color(0xFFFFF3C4), RoundedCornerShape(12.dp))
                        .clickable { onDownload() }
                        .padding(horizontal = 12.dp)
                        .testTag("voice_pack_download_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Story Voices for Offline Play",
                        tint = Color(0xFF2B1A00),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (state.downloadedCount > 0) "Retry" else "Download",
                        color = Color(0xFF2B1A00),
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

