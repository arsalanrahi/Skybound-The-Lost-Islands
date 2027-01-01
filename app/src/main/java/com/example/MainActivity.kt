package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.audio.AudioManager
import com.example.audio.GeminiHindiVoiceService
import com.example.audio.HindiVoiceManager
import com.example.audio.SfxEvent
import com.example.data.LevelManager
import com.example.data.SkinCatalog
import com.example.data.WorldManager
import com.example.firebase.configureAppCheck
import com.example.game.GameEngine
import com.example.game.GameStateManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.model.CutsceneId
import com.example.model.GameScreenState
import com.example.model.LevelProgress
import com.example.model.MusicTheme
import com.example.model.WorldId
import com.example.storage.SaveManager
import com.example.story.StoryManager
import com.example.story.StoryProgressManager
import com.example.ui.screens.*
import com.example.ui.theme.SkyDeepBlue
import com.example.ui.theme.SkyboundTheme

class MainActivity : ComponentActivity() {
    private lateinit var saveManager: SaveManager
    private lateinit var audioManager: AudioManager
    private lateinit var hindiVoiceManager: HindiVoiceManager
    private lateinit var geminiVoiceService: GeminiHindiVoiceService
    private lateinit var stateManager: GameStateManager
    private lateinit var gameEngine: GameEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Step 1: Configure App Check with launch intent before UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        enableImmersiveFullscreen()

        saveManager = SaveManager(applicationContext)
        val initialSave = saveManager.load()

        audioManager = AudioManager(applicationContext).apply {
            musicVolume = initialSave.settings.musicVolume
            sfxVolume = initialSave.settings.sfxVolume
            vibrationEnabled = initialSave.settings.vibrationEnabled
            setCutsceneDucking(false)
            startMusicTheme(MusicTheme.OPENING)
        }
        hindiVoiceManager = HindiVoiceManager(applicationContext)
        geminiVoiceService = GeminiHindiVoiceService(applicationContext, hindiVoiceManager)
        val startupLines = if (StoryProgressManager.shouldPlayOpening(initialSave)) {
            listOf(
                CutsceneId.OPENING,
                CutsceneId.WORLD_1_INTRO,
                CutsceneId.WORLD_1_LEVEL_1
            )
        } else {
            val nextLevel = LevelManager.getLevel(initialSave.resumeGlobalLevel())
            listOf(StoryManager.worldIntroFor(nextLevel.worldId))
        }.flatMap { id -> StoryManager.getSequence(id).beats.flatMap { it.dialogue } }
        geminiVoiceService.prefetchLines(startupLines)

        stateManager = GameStateManager(initialSave)

        gameEngine = GameEngine(
            audio = audioManager,
            onLevelWon = { level, elapsed, stars, rewardGems, coins, gotCrystal ->
                val cur = stateManager.saveData.value
                val prev = cur.levelProgress[level.globalIndex]
                val bestStars = maxOf(prev?.stars ?: 0, stars)
                val bestTime = if (prev != null && prev.bestTimeSeconds > 0f) {
                    minOf(prev.bestTimeSeconds, elapsed)
                } else elapsed

                val newProgress = cur.levelProgress.toMutableMap().apply {
                    put(level.globalIndex, LevelProgress(completed = true, stars = bestStars, bestTimeSeconds = bestTime))
                }
                val newHighestLevel = maxOf(
                    cur.highestUnlockedGlobalLevel,
                    (level.globalIndex + 1).coerceAtMost(LevelManager.TOTAL_LEVELS)
                )
                val newUnlockedWorld = maxOf(
                    cur.unlockedWorldIndex,
                    ((newHighestLevel - 1) / LevelManager.LEVELS_PER_WORLD).coerceIn(0, 4)
                )
                val (saveAfterCrystal, newlyCollectedCrystal) = if (gotCrystal) {
                    StoryProgressManager.recordCrystalCollected(cur, level.worldId)
                } else cur to false

                val nextResumeLevel = maxOf(
                    cur.lastPlayedGlobalLevel,
                    (level.globalIndex + 1).coerceAtMost(LevelManager.TOTAL_LEVELS)
                )
                val updated = saveAfterCrystal.copy(
                    unlockedWorldIndex = newUnlockedWorld,
                    highestUnlockedGlobalLevel = newHighestLevel,
                    totalGems = cur.totalGems + rewardGems,
                    totalCoins = cur.totalCoins + coins,
                    levelProgress = newProgress,
                    lastPlayedGlobalLevel = nextResumeLevel
                )
                saveManager.save(updated)
                stateManager.updateSave(updated)

                val currentHud = stateManager.hud.value
                stateManager.updateHud(
                    currentHud.copy(
                        lastCompletedTime = elapsed,
                        lastCompletedStars = stars,
                        lastCompletedGems = rewardGems,
                        lastCompletedCoins = coins,
                        lastCrystalUnlocked = newlyCollectedCrystal
                    )
                )
                if (newlyCollectedCrystal && level.worldId == WorldId.SKY_KINGDOM && StoryProgressManager.canTriggerFinalEnding(updated)) {
                    audioManager.startMusicTheme(MusicTheme.ENDING)
                    triggerCutsceneQueue(listOf(CutsceneId.FINAL_ENDING), fromGallery = false) {
                        stateManager.setScreen(GameScreenState.STORY_ENDING)
                    }
                } else if (newlyCollectedCrystal) {
                    val fragId = StoryManager.fragmentCutsceneFor(level.worldId)
                    if (fragId != null) {
                        triggerCutsceneQueue(listOf(fragId), fromGallery = false) {
                            stateManager.setScreen(GameScreenState.LEVEL_COMPLETE)
                        }
                    } else {
                        stateManager.setScreen(GameScreenState.LEVEL_COMPLETE)
                    }
                } else {
                    stateManager.setScreen(GameScreenState.LEVEL_COMPLETE)
                }
            },
            onPlayerFailed = {
                audioManager.stopMusic()
                stateManager.setScreen(GameScreenState.GAME_OVER)
            },
            onHudUpdated = { snapshot ->
                stateManager.updateHud(snapshot)
            }
        )

        setContent {
            SkyboundTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = SkyDeepBlue) {
                    val screen by stateManager.screen.collectAsState()
                    val saveData by stateManager.saveData.collectAsState()
                    val selectedWorld by stateManager.selectedWorld.collectAsState()
                    val selectedLevelNumber by stateManager.selectedLevelNumber.collectAsState()
                    val hud by stateManager.hud.collectAsState()
                    val voicePackState by geminiVoiceService.voicePackState.collectAsState()
                    val allStoryLines = remember { StoryManager.allDialogueLines() }

                    var activeCutsceneId by remember { mutableStateOf<CutsceneId?>(null) }
                    var cutsceneQueue by remember { mutableStateOf<List<CutsceneId>>(emptyList()) }
                    var cutsceneFromGallery by remember { mutableStateOf(false) }
                    var afterCutsceneAction by remember { mutableStateOf<(() -> Unit)?>(null) }

                    // Wire class-level callback so onLevelWon can launch story cutscenes safely
                    onTriggerCutsceneCallback = { ids, fromGallery, onDone ->
                        if (ids.isEmpty()) {
                            audioManager.setCutsceneDucking(false)
                            onDone()
                        } else {
                            cutsceneFromGallery = fromGallery
                            afterCutsceneAction = onDone
                            val firstSeq = StoryManager.getSequence(ids.first())
                            activeCutsceneId = ids.first()
                            cutsceneQueue = ids.drop(1)
                            // Prefetch Gemini Hindi TTS audio for smooth natural narration
                            geminiVoiceService.prefetchLines(ids.flatMap { id ->
                                StoryManager.getSequence(id).beats.flatMap { it.dialogue }
                            })
                            audioManager.setCutsceneDucking(true)
                            audioManager.startMusicTheme(firstSeq.musicTheme)
                            stateManager.setScreen(GameScreenState.CUTSCENE)
                        }
                    }

                    fun launchLevel(globalIndex: Int, skipStory: Boolean = false, preserveLastPlayed: Boolean = false) {
                        val lvl = LevelManager.getLevel(globalIndex)
                        val curSave = stateManager.saveData.value
                        val updatedSave = if (preserveLastPlayed) {
                            curSave
                        } else {
                            curSave.copy(lastPlayedGlobalLevel = maxOf(curSave.lastPlayedGlobalLevel, globalIndex))
                        }
                        if (!preserveLastPlayed) {
                            saveManager.save(updatedSave)
                            stateManager.updateSave(updatedSave)
                        }
                        stateManager.selectWorld(lvl.worldId)
                        stateManager.selectLevelNumber(lvl.levelNumber)

                        val startGameplay = {
                            val latestSave = stateManager.saveData.value
                            gameEngine.loadLevel(
                                level = lvl,
                                skin = SkinCatalog.byId(latestSave.selectedSkinId),
                                quality = latestSave.settings.graphicsQuality,
                                gemsBank = latestSave.totalGems
                            )
                            audioManager.setCutsceneDucking(false)
                            audioManager.startMusic(lvl.worldId)
                            stateManager.setScreen(GameScreenState.PLAYING)
                        }

                        if (!skipStory) {
                            val queue = StoryProgressManager.buildLevelStartQueue(updatedSave, lvl.worldId, lvl.levelNumber)
                            if (queue.isNotEmpty()) {
                                triggerCutsceneQueue(queue, fromGallery = false, onDone = startGameplay)
                                return
                            }
                        }
                        startGameplay()
                    }

                    when (screen) {
                        GameScreenState.MAIN_MENU -> MainMenuScreen(
                            saveData = saveData,
                            onPlay = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                if (StoryProgressManager.shouldPlayOpening(saveData)) {
                                    triggerCutsceneQueue(listOf(CutsceneId.OPENING), fromGallery = false) {
                                        launchLevel(1)
                                    }
                                } else {
                                    launchLevel(saveData.resumeGlobalLevel())
                                }
                            },
                            onContinue = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                if (StoryProgressManager.shouldPlayOpening(saveData)) {
                                    triggerCutsceneQueue(listOf(CutsceneId.OPENING), fromGallery = false) {
                                        launchLevel(1)
                                    }
                                } else {
                                    launchLevel(saveData.resumeGlobalLevel())
                                }
                            },
                            onStartFromBeginning = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                // Replay from 1-1 while keeping saved stars, unlocks & resume frontier intact!
                                launchLevel(1, skipStory = true, preserveLastPlayed = true)
                            },
                            onWorldSelection = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.WORLD_SELECT)
                            },
                            onCustomization = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.CUSTOMIZATION)
                            },
                            onStoryGallery = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                geminiVoiceService.refreshVoicePackStatus(allStoryLines)
                                stateManager.setScreen(GameScreenState.STORY_GALLERY)
                            },
                            onSettings = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.SETTINGS)
                            },
                            onCredits = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.CREDITS)
                            }
                        )

                        GameScreenState.WORLD_SELECT -> WorldSelectScreen(
                            saveData = saveData,
                            onSelectWorld = { worldId ->
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.selectWorld(worldId)
                                val firstInWorld = worldId.index * LevelManager.LEVELS_PER_WORLD + 1
                                val firstIncomplete = (0 until LevelManager.LEVELS_PER_WORLD)
                                    .firstOrNull { offset ->
                                        val g = firstInWorld + offset
                                        saveData.isLevelUnlocked(g) && saveData.levelProgress[g]?.completed != true
                                    }
                                val defaultNum = ((firstIncomplete ?: 0) + 1).coerceIn(1, LevelManager.LEVELS_PER_WORLD)
                                stateManager.selectLevelNumber(defaultNum)
                                stateManager.setScreen(GameScreenState.LEVEL_SELECT)
                            },
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.LEVEL_SELECT -> LevelSelectScreen(
                            worldId = selectedWorld,
                            selectedLevelNumber = selectedLevelNumber,
                            saveData = saveData,
                            onSelectLevelNumber = { num ->
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.selectLevelNumber(num)
                            },
                            onStartLevel = { globalIdx ->
                                audioManager.playSfx(SfxEvent.BUTTON)
                                launchLevel(globalIdx)
                            },
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.WORLD_SELECT)
                            }
                        )

                        GameScreenState.CUSTOMIZATION -> CustomizationScreen(
                            saveData = saveData,
                            onUnlockSkin = { skinId ->
                                val skin = SkinCatalog.byId(skinId)
                                if (saveData.totalGems >= skin.costGems && !saveData.unlockedSkins.contains(skinId)) {
                                    audioManager.playSfx(SfxEvent.POWER_UP)
                                    val updated = saveData.copy(
                                        totalGems = saveData.totalGems - skin.costGems,
                                        unlockedSkins = saveData.unlockedSkins + skinId,
                                        selectedSkinId = skinId
                                    )
                                    saveManager.save(updated)
                                    stateManager.updateSave(updated)
                                }
                            },
                            onEquipSkin = { skinId ->
                                audioManager.playSfx(SfxEvent.BUTTON)
                                val updated = saveData.copy(selectedSkinId = skinId)
                                saveManager.save(updated)
                                stateManager.updateSave(updated)
                            },
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.SETTINGS -> SettingsScreen(
                            settings = saveData.settings,
                            onUpdateSettings = { newSettings ->
                                audioManager.musicVolume = newSettings.musicVolume
                                audioManager.sfxVolume = newSettings.sfxVolume
                                audioManager.vibrationEnabled = newSettings.vibrationEnabled
                                gameEngine.graphicsQuality = newSettings.graphicsQuality
                                val updated = saveData.copy(settings = newSettings)
                                saveManager.save(updated)
                                stateManager.updateSave(updated)
                            },
                            onResetProgress = {
                                audioManager.playSfx(SfxEvent.SHIELD_BREAK)
                                val fresh = saveManager.reset()
                                audioManager.musicVolume = fresh.settings.musicVolume
                                audioManager.sfxVolume = fresh.settings.sfxVolume
                                audioManager.vibrationEnabled = fresh.settings.vibrationEnabled
                                stateManager.updateSave(fresh)
                            },
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.returnFromSettings()
                            }
                        )

                        GameScreenState.CREDITS -> CreditsScreen(
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.LOADING, GameScreenState.PLAYING -> GameScreen(
                            engine = gameEngine,
                            hud = hud,
                            settings = saveData.settings,
                            isPaused = false,
                            onPause = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.PAUSED)
                            }
                        )

                        GameScreenState.PAUSED -> {
                            GameScreen(
                                engine = gameEngine,
                                hud = hud,
                                settings = saveData.settings,
                                isPaused = true,
                                onPause = { stateManager.setScreen(GameScreenState.PLAYING) }
                            )
                            PauseOverlay(
                                worldName = WorldManager.config(hud.worldId).name,
                                levelLabel = "Level ${hud.worldId.index + 1}-${hud.levelNumber}",
                                onResume = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    stateManager.setScreen(GameScreenState.PLAYING)
                                },
                                onRestart = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    launchLevel(hud.globalLevel)
                                },
                                onSettings = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    stateManager.setScreen(GameScreenState.SETTINGS)
                                },
                                onWorldSelect = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    audioManager.startMusic(WorldId.GREEN_FOREST)
                                    stateManager.setScreen(GameScreenState.WORLD_SELECT)
                                },
                                onMainMenu = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    audioManager.startMusic(WorldId.GREEN_FOREST)
                                    stateManager.setScreen(GameScreenState.MAIN_MENU)
                                }
                            )
                        }

                        GameScreenState.LEVEL_COMPLETE -> {
                            val hasNext = hud.globalLevel < LevelManager.TOTAL_LEVELS
                            LevelCompleteScreen(
                                hud = hud,
                                saveData = saveData,
                                hasNextLevel = hasNext,
                                onNextLevel = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    if (hasNext) {
                                        launchLevel(hud.globalLevel + 1)
                                    } else if (StoryProgressManager.canTriggerFinalEnding(saveData)) {
                                        triggerCutsceneQueue(listOf(CutsceneId.FINAL_ENDING), fromGallery = false) {
                                            audioManager.startMusicTheme(MusicTheme.ENDING)
                                            stateManager.setScreen(GameScreenState.STORY_ENDING)
                                        }
                                    } else {
                                        audioManager.startMusicTheme(MusicTheme.OPENING)
                                        stateManager.setScreen(GameScreenState.WORLD_SELECT)
                                    }
                                },
                                onReplay = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    launchLevel(hud.globalLevel, skipStory = true)
                                },
                                onWorldMap = {
                                    audioManager.playSfx(SfxEvent.BUTTON)
                                    audioManager.startMusicTheme(MusicTheme.OPENING)
                                    stateManager.setScreen(GameScreenState.WORLD_SELECT)
                                }
                            )
                        }

                        GameScreenState.GAME_OVER -> GameOverScreen(
                            saveData = saveData,
                            onRetry = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                launchLevel(hud.globalLevel, skipStory = true)
                            },
                            onMainMenu = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                audioManager.startMusicTheme(MusicTheme.OPENING)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.STORY_ENDING -> StoryEndingScreen(
                            saveData = saveData,
                            onCredits = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                stateManager.setScreen(GameScreenState.CREDITS)
                            },
                            onBackToMenu = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                audioManager.startMusicTheme(MusicTheme.OPENING)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.STORY_GALLERY -> StoryGalleryScreen(
                            saveData = saveData,
                            voicePackState = voicePackState,
                            onDownloadVoices = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                geminiVoiceService.downloadAllStoryVoices(allStoryLines)
                            },
                            onCancelDownload = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                geminiVoiceService.cancelVoicePackDownload()
                            },
                            onTestVoice = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                geminiVoiceService.playVoicePreview(allStoryLines)
                            },
                            onReplayCutscene = { id ->
                                audioManager.playSfx(SfxEvent.BUTTON)
                                triggerCutsceneQueue(listOf(id), fromGallery = true) {
                                    audioManager.startMusicTheme(MusicTheme.OPENING)
                                    stateManager.setScreen(GameScreenState.STORY_GALLERY)
                                }
                            },
                            onBack = {
                                audioManager.playSfx(SfxEvent.BUTTON)
                                geminiVoiceService.stop("voice_pack_preview")
                                audioManager.startMusicTheme(MusicTheme.OPENING)
                                stateManager.setScreen(GameScreenState.MAIN_MENU)
                            }
                        )

                        GameScreenState.CUTSCENE -> {
                            val seqId = activeCutsceneId ?: CutsceneId.OPENING
                            val sequence = StoryManager.getSequence(seqId)
                            CutsceneScreen(
                                sequence = sequence,
                                selectedSkinId = saveData.selectedSkinId,
                                fromGallery = cutsceneFromGallery,
                                onPlaySfx = { ev -> audioManager.playSfx(ev) },
                                onSpeakLine = { line, sessionId, onFinished ->
                                    geminiVoiceService.speak(line, sessionId, onFinished)
                                },
                                onStopVoice = { sessionId -> geminiVoiceService.stop(sessionId) },
                                onComplete = { _ ->
                                    if (!cutsceneFromGallery) {
                                        val latest = stateManager.saveData.value
                                        val updated = StoryProgressManager.markCutsceneCompleted(latest, sequence)
                                        saveManager.save(updated)
                                        stateManager.updateSave(updated)
                                    }
                                    val remaining = cutsceneQueue
                                    if (remaining.isNotEmpty()) {
                                        val nextId = remaining.first()
                                        cutsceneQueue = remaining.drop(1)
                                        activeCutsceneId = nextId
                                        val nextSeq = StoryManager.getSequence(nextId)
                                        geminiVoiceService.prefetchLines(nextSeq.beats.flatMap { it.dialogue })
                                        audioManager.setCutsceneDucking(true)
                                        audioManager.startMusicTheme(nextSeq.musicTheme)
                                    } else {
                                        activeCutsceneId = null
                                        audioManager.setCutsceneDucking(false)
                                        val action = afterCutsceneAction
                                        afterCutsceneAction = null
                                        action?.invoke() ?: stateManager.setScreen(GameScreenState.MAIN_MENU)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private var onTriggerCutsceneCallback: ((List<CutsceneId>, Boolean, () -> Unit) -> Unit)? = null

    private fun triggerCutsceneQueue(ids: List<CutsceneId>, fromGallery: Boolean, onDone: () -> Unit) {
        val cb = onTriggerCutsceneCallback
        if (cb != null) {
            cb(ids, fromGallery, onDone)
        } else {
            onDone()
        }
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onPause() {
        super.onPause()
        if (::geminiVoiceService.isInitialized) {
            geminiVoiceService.stop()
        }
        audioManager.pause()
        if (::stateManager.isInitialized && stateManager.screen.value == GameScreenState.PLAYING) {
            stateManager.setScreen(GameScreenState.PAUSED)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveFullscreen()
        audioManager.resume()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::geminiVoiceService.isInitialized) {
            geminiVoiceService.release()
        }
        if (::hindiVoiceManager.isInitialized) {
            hindiVoiceManager.release()
        }
        if (::audioManager.isInitialized) {
            audioManager.release()
        }
    }
}
