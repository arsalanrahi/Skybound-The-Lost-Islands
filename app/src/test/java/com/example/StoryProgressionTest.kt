package com.example

import com.example.model.CutsceneId
import com.example.model.SaveData
import com.example.model.WorldId
import com.example.story.CameraSequenceController
import com.example.story.CutsceneManager
import com.example.story.DialogueManager
import com.example.story.StoryGalleryManager
import com.example.story.StoryManager
import com.example.story.StoryProgressManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryProgressionTest {

    @Test
    fun openingCinematicHasFiveScenesAnd60To90SecondDuration() {
        val opening = StoryManager.openingSequence
        assertEquals(5, opening.beats.size)
        val totalSec = opening.beats.sumOf { it.durationSec.toDouble() }
        assertTrue("Expected opening 60..90s but was $totalSec", totalSec in 60.0..90.0)
        assertTrue(opening.beats.first().dialogue.first().text.contains("five islands"))
    }

    @Test
    fun openingDoesNotReplayAfterCompletionOrSkip() {
        val fresh = SaveData()
        assertTrue(StoryProgressManager.shouldPlayOpening(fresh))

        val controller = CutsceneManager(StoryManager.openingSequence)
        controller.advanceTime(2.0f)
        assertTrue(controller.canSkip)
        controller.skip()
        assertTrue(controller.finished)

        val updated = StoryProgressManager.markCutsceneCompleted(fresh, controller.sequence)
        assertFalse(StoryProgressManager.shouldPlayOpening(updated))
        assertTrue(updated.storyProgress.unlockedGalleryEntries.contains("gallery_opening"))
    }

    @Test
    fun worldIntroAndLevelMomentsTriggerOnceAndDoNotRepeat() {
        val fresh = SaveData()
        val firstQueue = StoryProgressManager.buildLevelStartQueue(fresh, WorldId.GREEN_FOREST, 1)
        assertEquals(listOf(CutsceneId.WORLD_1_INTRO, CutsceneId.WORLD_1_LEVEL_1), firstQueue)

        var save = fresh
        for (id in firstQueue) {
            save = StoryProgressManager.markCutsceneCompleted(save, StoryManager.getSequence(id))
        }
        val secondQueue = StoryProgressManager.buildLevelStartQueue(save, WorldId.GREEN_FOREST, 1)
        assertTrue(secondQueue.isEmpty())
    }

    @Test
    fun duplicateCrystalCollectionIsPreventedAndEndingRequiresAllFive() {
        var save = SaveData()
        assertFalse(StoryProgressManager.canTriggerFinalEnding(save))

        val (afterFirst, addedFirst) = StoryProgressManager.recordCrystalCollected(save, WorldId.GREEN_FOREST)
        assertTrue(addedFirst)
        save = afterFirst

        val (afterDup, addedDup) = StoryProgressManager.recordCrystalCollected(save, WorldId.GREEN_FOREST)
        assertFalse(addedDup)
        assertEquals(1, afterDup.collectedCrystalWorlds.size)

        listOf(
            WorldId.FROZEN_KINGDOM,
            WorldId.LOST_DESERT,
            WorldId.CRYSTAL_CAVES
        ).forEach { w ->
            assertFalse(StoryProgressManager.canTriggerFinalEnding(save))
            save = StoryProgressManager.recordCrystalCollected(save, w).first
        }
        assertFalse(StoryProgressManager.canTriggerFinalEnding(save))

        save = StoryProgressManager.recordCrystalCollected(save, WorldId.SKY_KINGDOM).first
        assertTrue(StoryProgressManager.canTriggerFinalEnding(save))
    }

    @Test
    fun storyGalleryHasSevenChaptersAndStartsLocked() {
        val fresh = SaveData()
        assertEquals(7, StoryGalleryManager.entries.size)
        StoryGalleryManager.entries.forEach { entry ->
            assertFalse(StoryGalleryManager.isUnlocked(entry, fresh.storyProgress))
        }

        val afterFinal = StoryProgressManager.markCutsceneCompleted(fresh, StoryManager.finalEndingSequence)
        assertTrue(afterFinal.storyProgress.gameCompleted)
        val endingEntry = StoryGalleryManager.entries.first { it.id == "gallery_ending" }
        assertTrue(StoryGalleryManager.isUnlocked(endingEntry, afterFinal.storyProgress))
    }

    @Test
    fun cameraInterpolationAndTypewriterDialogueWorkSmoothly() {
        val beat = StoryManager.openingSequence.beats.first()
        val startCam = CameraSequenceController.sample(beat, 0f)
        val midCam = CameraSequenceController.sample(beat, 0.5f)
        val endCam = CameraSequenceController.sample(beat, 1f)
        assertEquals(beat.camStartX, startCam.offsetX, 0.01f)
        assertEquals(beat.camEndX, endCam.offsetX, 0.01f)
        assertEquals((beat.camStartX + beat.camEndX) / 2f, midCam.offsetX, 0.5f)

        val partial = DialogueManager.revealedText(beat, 0, 0.5f)
        val full = DialogueManager.revealedText(beat, 0, beat.durationSec)
        assertTrue(partial.length in 1 until full.length)
        assertEquals(beat.dialogue.first().text, full)
    }

    @Test
    fun allFiveWorldsHaveIntroAndFragmentOrEndingSequences() {
        WorldId.entries.forEach { world ->
            val intro = StoryManager.getSequence(StoryManager.worldIntroFor(world))
            assertTrue(intro.beats.isNotEmpty())
            assertEquals(world, intro.worldId)
            if (world != WorldId.SKY_KINGDOM) {
                val fragId = StoryManager.fragmentCutsceneFor(world)!!
                val frag = StoryManager.getSequence(fragId)
                assertTrue(frag.beats.isNotEmpty())
                assertTrue(frag.completeBannerTitle != null)
            }
        }
    }

    @Test
    fun expandedStoryCoversMidActLoreAndClimaxForAllWorlds() {
        WorldId.entries.forEach { world ->
            listOf(10, 14, 18).forEach { lvl ->
                val id = StoryManager.levelMomentFor(world, lvl)
                assertTrue("Expected story beat for $world level $lvl", id != null)
                val seq = StoryManager.getSequence(id!!)
                assertTrue("Sequence $id should have beats", seq.beats.isNotEmpty())
                assertEquals(world, seq.worldId)
            }
        }
        val allLines = StoryManager.allDialogueLines()
        assertTrue("Expected many unique dialogue lines, got ${allLines.size}", allLines.size >= 40)
        assertTrue(allLines.any { it.speaker == com.example.model.SpeakerRole.NARRATOR })
        assertTrue(allLines.any { it.speaker == com.example.model.SpeakerRole.EXPLORER })
        assertTrue(allLines.any {
            it.speaker != com.example.model.SpeakerRole.NARRATOR &&
                it.speaker != com.example.model.SpeakerRole.EXPLORER
        })
    }
}

