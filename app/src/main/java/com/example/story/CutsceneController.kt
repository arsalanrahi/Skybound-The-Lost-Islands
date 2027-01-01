package com.example.story

import com.example.model.CutsceneBeat
import com.example.model.CutsceneId
import com.example.model.CutsceneSequence
import com.example.model.SaveData
import com.example.model.StoryGalleryEntry
import com.example.model.StoryProgressData
import com.example.model.WorldId

data class CameraTransform(
    val offsetX: Float,
    val offsetY: Float,
    val zoom: Float
)

object CameraSequenceController {
    private fun easeInOut(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    fun sample(beat: CutsceneBeat, beatProgress: Float): CameraTransform {
        val e = easeInOut(beatProgress)
        return CameraTransform(
            offsetX = beat.camStartX + (beat.camEndX - beat.camStartX) * e,
            offsetY = beat.camStartY + (beat.camEndY - beat.camStartY) * e,
            zoom = beat.camStartZoom + (beat.camEndZoom - beat.camStartZoom) * e
        )
    }

    fun computeFadeAlpha(beat: CutsceneBeat, beatElapsed: Float): Float {
        val fadeIn = if (beat.fadeInSec > 0.01f && beatElapsed < beat.fadeInSec) {
            1f - (beatElapsed / beat.fadeInSec).coerceIn(0f, 1f)
        } else 0f
        val remaining = beat.durationSec - beatElapsed
        val fadeOut = if (beat.fadeOutSec > 0.01f && remaining < beat.fadeOutSec) {
            1f - (remaining / beat.fadeOutSec).coerceIn(0f, 1f)
        } else 0f
        return maxOf(fadeIn, fadeOut).coerceIn(0f, 1f)
    }
}

object DialogueManager {
    fun currentLineIndex(beat: CutsceneBeat, beatElapsed: Float): Int {
        if (beat.dialogue.isEmpty()) return -1
        val slot = beat.durationSec / beat.dialogue.size.toFloat()
        return (beatElapsed / slot).toInt().coerceIn(0, beat.dialogue.lastIndex)
    }

    fun revealedText(beat: CutsceneBeat, lineIndex: Int, beatElapsed: Float): String {
        if (lineIndex < 0 || lineIndex >= beat.dialogue.size) return ""
        val full = beat.dialogue[lineIndex].text
        val slot = beat.durationSec / beat.dialogue.size.toFloat()
        val lineElapsed = (beatElapsed - lineIndex * slot).coerceAtLeast(0f)
        val charsPerSec = 42f
        val count = (lineElapsed * charsPerSec).toInt().coerceIn(0, full.length)
        return full.substring(0, count)
    }
}

object StoryGalleryManager {
    val entries: List<StoryGalleryEntry> = listOf(
        StoryGalleryEntry(
            id = "gallery_opening",
            title = "Opening Story",
            subtitle = "The Shattered Sky Crystal",
            worldId = WorldId.SKY_KINGDOM,
            cutsceneId = CutsceneId.OPENING,
            unlockHint = "Start a new adventure"
        ),
        StoryGalleryEntry(
            id = "gallery_world_1",
            title = "Green Forest Story",
            subtitle = "The Whispering Temple",
            worldId = WorldId.GREEN_FOREST,
            cutsceneId = CutsceneId.WORLD_1_INTRO,
            unlockHint = "Enter World 1"
        ),
        StoryGalleryEntry(
            id = "gallery_world_2",
            title = "Frozen Kingdom Story",
            subtitle = "The Endless Storm",
            worldId = WorldId.FROZEN_KINGDOM,
            cutsceneId = CutsceneId.WORLD_2_INTRO,
            unlockHint = "Enter World 2"
        ),
        StoryGalleryEntry(
            id = "gallery_world_3",
            title = "Lost Desert Story",
            subtitle = "The Secret Revealed",
            worldId = WorldId.LOST_DESERT,
            cutsceneId = CutsceneId.WORLD_3_MURAL,
            unlockHint = "Discover the desert mural"
        ),
        StoryGalleryEntry(
            id = "gallery_world_4",
            title = "Crystal Caves Story",
            subtitle = "The Awakening Portal",
            worldId = WorldId.CRYSTAL_CAVES,
            cutsceneId = CutsceneId.WORLD_4_PORTAL,
            unlockHint = "Awaken the crystal portal"
        ),
        StoryGalleryEntry(
            id = "gallery_world_5",
            title = "Sky Kingdom Story",
            subtitle = "The Sky Warden",
            worldId = WorldId.SKY_KINGDOM,
            cutsceneId = CutsceneId.WORLD_5_INTRO,
            unlockHint = "Enter World 5"
        ),
        StoryGalleryEntry(
            id = "gallery_ending",
            title = "Final Ending",
            subtitle = "Sky Crystal Restored",
            worldId = WorldId.SKY_KINGDOM,
            cutsceneId = CutsceneId.FINAL_ENDING,
            unlockHint = "Recover all 5 fragments"
        )
    )

    fun isUnlocked(entry: StoryGalleryEntry, progress: StoryProgressData): Boolean {
        return progress.unlockedGalleryEntries.contains(entry.id)
    }
}

object StoryProgressManager {

    fun shouldPlayOpening(save: SaveData): Boolean {
        return !save.storyProgress.hasSeenOpening
    }

    fun buildLevelStartQueue(save: SaveData, worldId: WorldId, levelNumber: Int): List<CutsceneId> {
        val queue = mutableListOf<CutsceneId>()
        val progress = save.storyProgress
        if (!progress.seenWorldIntros.contains(worldId.index) && levelNumber == 1) {
            queue.add(StoryManager.worldIntroFor(worldId))
        }
        val moment = StoryManager.levelMomentFor(worldId, levelNumber)
        if (moment != null && !progress.completedCutscenes.contains(moment.name)) {
            queue.add(moment)
        }
        return queue
    }

    fun canTriggerFinalEnding(save: SaveData): Boolean {
        return (0..4).all { save.collectedCrystalWorlds.contains(it) }
    }

    fun markCutsceneCompleted(save: SaveData, sequence: CutsceneSequence): SaveData {
        val cur = save.storyProgress
        val newCompleted = cur.completedCutscenes + sequence.id.name
        val newGallery = if (sequence.galleryEntryId != null) {
            cur.unlockedGalleryEntries + sequence.galleryEntryId
        } else cur.unlockedGalleryEntries

        val isOpening = sequence.id == CutsceneId.OPENING
        val isFinal = sequence.id == CutsceneId.FINAL_ENDING
        val worldIntroIdx = when (sequence.id) {
            CutsceneId.WORLD_1_INTRO -> 0
            CutsceneId.WORLD_2_INTRO -> 1
            CutsceneId.WORLD_3_INTRO -> 2
            CutsceneId.WORLD_4_INTRO -> 3
            CutsceneId.WORLD_5_INTRO -> 4
            else -> null
        }
        val newSeenWorldIntros = if (worldIntroIdx != null) {
            cur.seenWorldIntros + worldIntroIdx
        } else cur.seenWorldIntros

        return save.copy(
            storyProgress = cur.copy(
                hasSeenOpening = cur.hasSeenOpening || isOpening,
                completedCutscenes = newCompleted,
                unlockedGalleryEntries = newGallery,
                seenWorldIntros = newSeenWorldIntros,
                gameCompleted = cur.gameCompleted || isFinal
            )
        )
    }

    fun recordCrystalCollected(save: SaveData, worldId: WorldId): Pair<SaveData, Boolean> {
        val alreadyCollected = save.collectedCrystalWorlds.contains(worldId.index)
        if (alreadyCollected) {
            return save to false
        }
        val updated = save.copy(collectedCrystalWorlds = save.collectedCrystalWorlds + worldId.index)
        return updated to true
    }
}

class CutsceneManager(
    val sequence: CutsceneSequence,
    val fromGallery: Boolean = false
) {
    var beatIndex: Int = 0
        private set
    var beatElapsed: Float = 0f
        private set
    var totalElapsed: Float = 0f
        private set
    var finished: Boolean = false
        private set

    val currentBeat: CutsceneBeat
        get() = sequence.beats[beatIndex.coerceIn(0, sequence.beats.lastIndex)]

    val canSkip: Boolean
        get() = totalElapsed >= sequence.canSkipAfterSec

    val beatProgress: Float
        get() = (beatElapsed / currentBeat.durationSec).coerceIn(0f, 1f)

    fun advanceTime(dt: Float): CutsceneBeat? {
        if (finished) return null
        val prevBeatIndex = beatIndex
        beatElapsed += dt
        totalElapsed += dt
        if (beatElapsed >= currentBeat.durationSec) {
            beatElapsed = 0f
            beatIndex++
            if (beatIndex >= sequence.beats.size) {
                finished = true
                return null
            }
        }
        return if (beatIndex != prevBeatIndex) currentBeat else null
    }

    fun tapAdvance(): Boolean {
        if (finished) return true
        val lineIdx = DialogueManager.currentLineIndex(currentBeat, beatElapsed)
        val slot = if (currentBeat.dialogue.isEmpty()) currentBeat.durationSec
        else currentBeat.durationSec / currentBeat.dialogue.size.toFloat()

        // If typing current line, jump to end of current line text; otherwise advance to next line or beat
        val lineElapsed = (beatElapsed - lineIdx.coerceAtLeast(0) * slot).coerceAtLeast(0f)
        val fullLen = if (lineIdx in currentBeat.dialogue.indices) currentBeat.dialogue[lineIdx].text.length else 0
        val revealedCount = (lineElapsed * 42f).toInt()

        if (fullLen > 0 && revealedCount < fullLen) {
            beatElapsed = (lineIdx * slot + (fullLen / 42f) + 0.05f).coerceAtMost(currentBeat.durationSec - 0.1f)
            return false
        }

        if (lineIdx >= 0 && lineIdx < currentBeat.dialogue.lastIndex) {
            beatElapsed = ((lineIdx + 1) * slot) + 0.02f
            return false
        }

        beatElapsed = 0f
        beatIndex++
        if (beatIndex >= sequence.beats.size) {
            finished = true
            return true
        }
        return false
    }

    fun skip() {
        finished = true
    }
}
