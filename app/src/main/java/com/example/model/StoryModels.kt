package com.example.model

enum class CharacterExpression {
    NEUTRAL,
    HAPPY,
    SURPRISED,
    WORRIED,
    DETERMINED,
    EXCITED
}

enum class SpeakerRole {
    NARRATOR,
    EXPLORER,
    FOREST_GUARDIAN,
    FROZEN_GUARDIAN,
    DESERT_GUARDIAN,
    CRYSTAL_GUARDIAN,
    SKY_WARDEN,
    ANCIENT_MURAL
}

enum class MusicTheme {
    OPENING,
    GREEN_FOREST,
    FROZEN_KINGDOM,
    LOST_DESERT,
    CRYSTAL_CAVES,
    SKY_KINGDOM,
    ENDING
}

enum class StoryEventType {
    NEW_GAME_STARTED,
    WORLD_ENTERED,
    LEVEL_STARTED,
    LEVEL_COMPLETED,
    CRYSTAL_FRAGMENT_COLLECTED,
    WORLD_COMPLETED,
    FINAL_LEVEL_COMPLETED,
    GAME_COMPLETED
}

enum class CutsceneId {
    OPENING,
    WORLD_1_INTRO,
    WORLD_1_LEVEL_1,
    WORLD_1_LEVEL_2,
    WORLD_1_LEVEL_3,
    WORLD_1_LEVEL_4,
    WORLD_1_LEVEL_5,
    WORLD_1_MID_ACT,
    WORLD_1_DEEP_LORE,
    WORLD_1_CLIMAX,
    WORLD_1_GUARDIAN,
    WORLD_1_FRAGMENT,
    WORLD_2_INTRO,
    WORLD_2_LEVEL_1,
    WORLD_2_LEVEL_2,
    WORLD_2_LEVEL_3,
    WORLD_2_LEVEL_4,
    WORLD_2_LEVEL_5,
    WORLD_2_MID_ACT,
    WORLD_2_DEEP_LORE,
    WORLD_2_CLIMAX,
    WORLD_2_GUARDIAN,
    WORLD_2_FRAGMENT,
    WORLD_3_INTRO,
    WORLD_3_LEVEL_1,
    WORLD_3_LEVEL_2,
    WORLD_3_LEVEL_3,
    WORLD_3_LEVEL_4,
    WORLD_3_LEVEL_5,
    WORLD_3_MID_ACT,
    WORLD_3_DEEP_LORE,
    WORLD_3_CLIMAX,
    WORLD_3_MURAL,
    WORLD_3_FRAGMENT,
    WORLD_4_INTRO,
    WORLD_4_LEVEL_1,
    WORLD_4_LEVEL_2,
    WORLD_4_LEVEL_3,
    WORLD_4_LEVEL_4,
    WORLD_4_LEVEL_5,
    WORLD_4_MID_ACT,
    WORLD_4_DEEP_LORE,
    WORLD_4_CLIMAX,
    WORLD_4_PORTAL,
    WORLD_4_FRAGMENT,
    WORLD_5_INTRO,
    WORLD_5_LEVEL_1,
    WORLD_5_LEVEL_2,
    WORLD_5_LEVEL_3,
    WORLD_5_LEVEL_4,
    WORLD_5_LEVEL_5,
    WORLD_5_MID_ACT,
    WORLD_5_DEEP_LORE,
    WORLD_5_CLIMAX,
    WORLD_5_FINALE_INTRO,
    FINAL_ENDING
}

enum class CutsceneVisualScene {
    SKY_WORLD_AERIAL,
    SKY_CRYSTAL_TEMPLE,
    HOLLOW_WIND_DISASTER,
    EXPLORER_HOME_MAP,
    EXPLORER_CLIFF_DEPARTURE,
    WORLD_ARRIVAL,
    LEVEL_SPOTLIGHT,
    GUARDIAN_CONFRONTATION,
    ANCIENT_MURAL_REVEAL,
    PORTAL_ACTIVATION,
    CRYSTAL_RECOVERY,
    FINAL_RESTORATION
}

data class DialogueLine(
    val speaker: SpeakerRole,
    val speakerTitle: String,
    val text: String,
    val expression: CharacterExpression = CharacterExpression.NEUTRAL,
    val spokenHindi: String = text
)

data class CutsceneBeat(
    val id: String,
    val durationSec: Float,
    val visualScene: CutsceneVisualScene,
    val worldId: WorldId = WorldId.GREEN_FOREST,
    val titleOverlay: String? = null,
    val subtitleOverlay: String? = null,
    val camStartX: Float = 0f,
    val camStartY: Float = 0f,
    val camEndX: Float = 0f,
    val camEndY: Float = 0f,
    val camStartZoom: Float = 1f,
    val camEndZoom: Float = 1.06f,
    val dialogue: List<DialogueLine> = emptyList(),
    val sfxName: String? = null,
    val fadeInSec: Float = 0.5f,
    val fadeOutSec: Float = 0.5f,
    val explorerX: Float = 0.30f,
    val explorerY: Float = 0.72f,
    val explorerAnim: PlayerAnimState = PlayerAnimState.IDLE,
    val explorerFacingRight: Boolean = true,
    val showStormOverlay: Boolean = false,
    val showCrystalCount: Int = 0,
    val spotlightKind: String = ""
)

data class CutsceneSequence(
    val id: CutsceneId,
    val title: String,
    val musicTheme: MusicTheme,
    val worldId: WorldId,
    val beats: List<CutsceneBeat>,
    val isShortMoment: Boolean = false,
    val canSkipAfterSec: Float = 1.2f,
    val galleryEntryId: String? = null,
    val completeBannerTitle: String? = null,
    val completeBannerSubtitle: String? = null
)

data class StoryGalleryEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val worldId: WorldId,
    val cutsceneId: CutsceneId,
    val unlockHint: String
)

data class StoryProgressData(
    val hasSeenOpening: Boolean = false,
    val completedCutscenes: Set<String> = emptySet(),
    val unlockedGalleryEntries: Set<String> = emptySet(),
    val seenWorldIntros: Set<Int> = emptySet(),
    val gameCompleted: Boolean = false
)
