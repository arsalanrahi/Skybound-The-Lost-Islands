package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SfxEvent
import com.example.data.SkinCatalog
import com.example.model.CharacterExpression
import com.example.model.CutsceneSequence
import com.example.model.DialogueLine
import com.example.model.PlayerAnimState
import com.example.model.SpeakerRole
import com.example.model.WorldId
import com.example.rendering.CharacterRenderer
import com.example.rendering.CutsceneArtBundle
import com.example.rendering.CutsceneRenderer
import com.example.story.CameraSequenceController
import com.example.story.CutsceneManager
import com.example.story.DialogueManager
import com.example.ui.theme.*
import kotlinx.coroutines.isActive

@Composable
fun CutsceneScreen(
    sequence: CutsceneSequence,
    selectedSkinId: String,
    fromGallery: Boolean,
    onPlaySfx: (SfxEvent) -> Unit,
    onSpeakLine: (DialogueLine, String, () -> Unit) -> Unit,
    onStopVoice: (String) -> Unit,
    onComplete: (wasSkipped: Boolean) -> Unit
) {
    val context = LocalContext.current
    val artBundle = remember(context) {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        fun decode(resId: Int): ImageBitmap? = runCatching {
            BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
        }.getOrNull()

        val worldMap = mapOf(
            WorldId.GREEN_FOREST to R.drawable.img_world_forest_1798618135472,
            WorldId.FROZEN_KINGDOM to R.drawable.img_world_frozen_1798618136192,
            WorldId.LOST_DESERT to R.drawable.img_world_desert_1798618136062,
            WorldId.CRYSTAL_CAVES to R.drawable.img_world_crystal_1798618135559,
            WorldId.SKY_KINGDOM to R.drawable.img_world_sky_1798618136620
        ).mapNotNull { (worldId, resId) ->
            decode(resId)?.let { worldId to it }
        }.toMap()

        CutsceneArtBundle(
            worldArt = worldMap,
            fiveIslands = decode(R.drawable.img_cutscene_five_islands_1798636471444),
            crystalTemple = decode(R.drawable.img_cutscene_crystal_temple_1798636471865),
            hollowWind = decode(R.drawable.img_cutscene_hollow_wind_1798636472468),
            explorerCottage = decode(R.drawable.img_cutscene_explorer_cottage_1798636472056),
            desertMural = decode(R.drawable.img_cutscene_desert_mural_1798636472187)
        )
    }
    val skin = remember(selectedSkinId) { SkinCatalog.byId(selectedSkinId) }
    val sessionId = remember(sequence.id) { java.util.UUID.randomUUID().toString() }
    val controller = remember(sequence.id) { CutsceneManager(sequence, fromGallery) }
    var frameTick by remember { mutableIntStateOf(0) }
    var globalTime by remember { mutableFloatStateOf(0f) }
    var lastPlayedBeatId by remember { mutableStateOf<String?>(null) }
    var hasCompleted by remember(sequence.id) { mutableStateOf(false) }

    // Track actual voice completion per dialogue line so narration is NEVER cut off mid-sentence
    var activeVoiceKey by remember(sequence.id) { mutableStateOf<String?>(null) }
    var completedVoiceKey by remember(sequence.id) { mutableStateOf<String?>(null) }
    var lineHoldTimer by remember(sequence.id) { mutableFloatStateOf(0f) }
    var postVoicePauseTimer by remember(sequence.id) { mutableFloatStateOf(0f) }

    fun finish(skipped: Boolean) {
        if (!hasCompleted) {
            hasCompleted = true
            onStopVoice(sessionId)
            onComplete(skipped)
        }
    }

    DisposableEffect(sessionId) {
        onDispose { onStopVoice(sessionId) }
    }

    // Intercept Back gracefully: skip only after skip delay (or return from gallery)
    BackHandler {
        if (fromGallery || controller.canSkip) {
            controller.skip()
            finish(skipped = true)
        }
    }

    LaunchedEffect(sequence.id) {
        var lastNanos = 0L
        while (isActive && !controller.finished) {
            withFrameNanos { nanos ->
                val dt = if (lastNanos == 0L) 0.016f else ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = nanos
                globalTime += dt

                val beat = controller.currentBeat
                if (lastPlayedBeatId != beat.id) {
                    lastPlayedBeatId = beat.id
                    triggerBeatSfx(beat.sfxName, onPlaySfx)
                }

                val curLineIdx = DialogueManager.currentLineIndex(beat, controller.beatElapsed)
                val curLine = beat.dialogue.getOrNull(curLineIdx)
                val lineKey = if (curLine != null) "${beat.id}#$curLineIdx" else null

                if (lineKey != null && lineKey == activeVoiceKey) {
                    lineHoldTimer += dt
                    if (completedVoiceKey == lineKey) {
                        postVoicePauseTimer += dt
                    }
                } else {
                    lineHoldTimer = 0f
                    postVoicePauseTimer = 0f
                }

                val slot = if (beat.dialogue.isEmpty()) beat.durationSec
                else beat.durationSec / beat.dialogue.size.toFloat()
                val slotEnd = if (curLine != null) ((curLineIdx + 1) * slot) else beat.durationSec

                val wordCount = curLine?.spokenHindi?.ifBlank { curLine.text }
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.size ?: 0
                val maxVoiceWaitSec = maxOf(slot + 10f, wordCount * 0.90f + 7f)
                val voiceStillPending = curLine != null &&
                    lineKey != null &&
                    completedVoiceKey != lineKey &&
                    lineHoldTimer < maxVoiceWaitSec
                val waitingPostBreath = curLine != null &&
                    lineKey != null &&
                    completedVoiceKey == lineKey &&
                    postVoicePauseTimer < 0.40f

                val nextBeatElapsed = controller.beatElapsed + dt
                val wouldCrossBoundary = nextBeatElapsed >= (slotEnd - 0.06f)

                if (wouldCrossBoundary && (voiceStillPending || waitingPostBreath)) {
                    // Hold right before the line/beat transition so caption, fade, and full voice finish together!
                    frameTick++
                } else {
                    controller.advanceTime(dt)
                    frameTick++
                    if (controller.finished) {
                        finish(skipped = false)
                    }
                }
            }
        }
    }

    // Read snapshot tied to frameTick
    val currentTick = frameTick
    val beat = controller.currentBeat
    val lineIndex = remember(currentTick, beat.id) { DialogueManager.currentLineIndex(beat, controller.beatElapsed) }
    val currentLine = beat.dialogue.getOrNull(lineIndex)
    val currentVoiceKey = if (currentLine != null) "${beat.id}#$lineIndex" else null
    val revealedText = remember(currentTick, beat.id, lineIndex) {
        DialogueManager.revealedText(beat, lineIndex, controller.beatElapsed)
    }
    val activeExpression = currentLine?.expression ?: CharacterExpression.NEUTRAL
    val fadeAlpha = if (currentVoiceKey != null && completedVoiceKey != currentVoiceKey && controller.beatElapsed > beat.durationSec - beat.fadeOutSec - 0.1f) {
        0f
    } else {
        CameraSequenceController.computeFadeAlpha(beat, controller.beatElapsed)
    }
    val canSkip = fromGallery || controller.canSkip

    LaunchedEffect(sessionId, currentVoiceKey) {
        if (!hasCompleted) {
            if (currentLine != null && currentVoiceKey != null) {
                activeVoiceKey = currentVoiceKey
                completedVoiceKey = null
                lineHoldTimer = 0f
                postVoicePauseTimer = 0f
                val expectedKey = currentVoiceKey
                onSpeakLine(currentLine, sessionId) {
                    if (activeVoiceKey == expectedKey) {
                        completedVoiceKey = expectedKey
                    }
                }
            } else {
                activeVoiceKey = null
                completedVoiceKey = null
                onStopVoice(sessionId)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (controller.tapAdvance()) {
                    finish(skipped = false)
                } else {
                    frameTick++
                }
            }
            .testTag("cutscene_root")
    ) {
        // 60 FPS animated Canvas cutscene world
        Canvas(modifier = Modifier.fillMaxSize()) {
            // touch frameTick so Compose redraws smoothly
            @Suppress("UNUSED_EXPRESSION")
            currentTick
            CutsceneRenderer.drawBeat(
                scope = this,
                beat = beat,
                beatElapsed = controller.beatElapsed,
                beatProgress = controller.beatProgress,
                globalTime = globalTime,
                skin = skin,
                expression = activeExpression,
                art = artBundle
            )
        }

        // Subtle cinematic letterbox bars
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (sequence.isShortMoment) 16.dp else 30.dp)
                .background(Color(0xD8040B1A))
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (sequence.isShortMoment) 14.dp else 24.dp)
                .background(Color(0xD8040B1A))
                .align(Alignment.BottomCenter)
        )

        // Centered Title / Chapter Banner Overlay
        if (beat.titleOverlay != null || beat.subtitleOverlay != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = if (sequence.isShortMoment) 18.dp else 34.dp, start = 24.dp, end = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                beat.titleOverlay?.let { title ->
                    Text(
                        text = title,
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (title.length > 22) 22.sp else 28.sp,
                            color = GoldHighlight,
                            shadow = Shadow(Color(0xEE000000), Offset(0f, 3f), 6f)
                        ),
                        textAlign = TextAlign.Center
                    )
                }
                beat.subtitleOverlay?.let { sub ->
                    Text(
                        text = sub,
                        style = TextStyle(
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = Color.White,
                            shadow = Shadow(Color(0xDD000000), Offset(0f, 2f), 4f)
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Small delayed SKIP button (accessible 48.dp touch target)
        AnimatedVisibility(
            visible = canSkip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 6.dp, end = 14.dp)
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xBB0A1F4A))
                    .border(1.5.dp, PanelStroke, RoundedCornerShape(14.dp))
                    .clickable {
                        onPlaySfx(SfxEvent.BUTTON)
                        controller.skip()
                        finish(skipped = true)
                    }
                    .padding(horizontal = 14.dp)
                    .testTag("cutscene_skip_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("SKIP", color = Color.White, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Icon(Icons.Default.FastForward, contentDescription = "Skip cutscene", tint = GoldHighlight, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Dialogue box with live character expression portrait
        if (currentLine != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = 26.dp)
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xEE143269), Color(0xF208193B))))
                    .border(2.5.dp, if (currentLine.speaker == SpeakerRole.NARRATOR) CrystalCyan else GoldMain, RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live portrait badge matching exact hero outfit & current emotion
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            when (currentLine.speaker) {
                                SpeakerRole.EXPLORER -> Color(0xFF1D4D9C)
                                SpeakerRole.NARRATOR -> Color(0xFF281948)
                                else -> Color(0xFF4A148C)
                            }
                        )
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    when (currentLine.speaker) {
                        SpeakerRole.EXPLORER -> Canvas(modifier = Modifier.fillMaxSize()) {
                            clipRect {
                                CharacterRenderer.drawExplorerPortrait(
                                    drawScope = this,
                                    diameter = size.minDimension,
                                    skin = skin,
                                    animTime = globalTime,
                                    expression = activeExpression
                                )
                            }
                        }
                        SpeakerRole.NARRATOR -> Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "Narrator",
                            tint = CrystalCyan,
                            modifier = Modifier.size(28.dp)
                        )
                        else -> Icon(
                            Icons.Default.Shield,
                            contentDescription = currentLine.speakerTitle,
                            tint = GoldHighlight,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentLine.speakerTitle.uppercase(),
                        color = if (currentLine.speaker == SpeakerRole.NARRATOR) CrystalCyan else GoldHighlight,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = revealedText,
                        color = Color.White,
                        fontFamily = NunitoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        lineHeight = 18.sp
                    )
                }

                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Continue dialogue",
                    tint = GoldHighlight.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Smooth fade-in / fade-out veil
        if (fadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = fadeAlpha))
            )
        }
    }
}

private fun triggerBeatSfx(name: String?, onPlaySfx: (SfxEvent) -> Unit) {
    val ev = when (name) {
        "CRYSTAL_SHATTER" -> SfxEvent.CRYSTAL_SHATTER
        "MAGIC_ENERGY" -> SfxEvent.MAGIC_ENERGY
        "HOLLOW_WIND" -> SfxEvent.HOLLOW_WIND
        "PORTAL_ACTIVATE" -> SfxEvent.PORTAL_ACTIVATE
        "CRYSTAL_FRAGMENT" -> SfxEvent.CRYSTAL_FRAGMENT
        "STORY_REVEAL" -> SfxEvent.STORY_REVEAL
        else -> null
    }
    if (ev != null) onPlaySfx(ev)
}
