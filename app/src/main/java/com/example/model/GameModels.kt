package com.example.model

enum class GameScreenState {
    MAIN_MENU,
    WORLD_SELECT,
    LEVEL_SELECT,
    CUSTOMIZATION,
    SETTINGS,
    CREDITS,
    LOADING,
    PLAYING,
    PAUSED,
    LEVEL_COMPLETE,
    GAME_OVER,
    STORY_ENDING,
    CUTSCENE,
    STORY_GALLERY
}

enum class WorldId(val index: Int) {
    GREEN_FOREST(0),
    FROZEN_KINGDOM(1),
    LOST_DESERT(2),
    CRYSTAL_CAVES(3),
    SKY_KINGDOM(4);

    companion object {
        fun fromIndex(index: Int): WorldId = entries.firstOrNull { it.index == index } ?: GREEN_FOREST
    }
}

enum class PlayerAnimState {
    IDLE,
    WALK,
    RUN,
    JUMP,
    FALL,
    LAND,
    INTERACT,
    DAMAGE,
    DEFEAT,
    VICTORY,
    DASH
}

enum class PowerUpType(
    val displayName: String,
    val shortLabel: String,
    val description: String,
    val colorHex: Long,
    val accentHex: Long,
    val isActiveButton: Boolean,
    val defaultDuration: Float = 0f,
    val defaultCharges: Int = 0
) {
    SKY_DASH(
        displayName = "Sky Dash",
        shortLabel = "DASH",
        description = "Burst forward & smash foes!",
        colorHex = 0xFF00E5FF,
        accentHex = 0xFFB2F9FF,
        isActiveButton = true,
        defaultCharges = 3
    ),
    WINGED_JUMP(
        displayName = "Cloud Wings",
        shortLabel = "GLIDE",
        description = "Extra air jump & float glide!",
        colorHex = 0xFFFFF59D,
        accentHex = 0xFFFFFFFF,
        isActiveButton = true,
        defaultDuration = 16f,
        defaultCharges = 1
    ),
    CRYSTAL_SHIELD(
        displayName = "Crystal Shield",
        shortLabel = "SHIELD",
        description = "Blocks the next hit!",
        colorHex = 0xFF40C4FF,
        accentHex = 0xFFE1F5FE,
        isActiveButton = false,
        defaultCharges = 1
    ),
    STAR_MAGNET(
        displayName = "Star Magnet",
        shortLabel = "MAGNET",
        description = "Pulls nearby coins & stars!",
        colorHex = 0xFFFFD54F,
        accentHex = 0xFFFF6F00,
        isActiveButton = false,
        defaultDuration = 12f
    ),
    SUNFIRE_BLASTER(
        displayName = "Sunfire Orb",
        shortLabel = "FIRE",
        description = "Launch energy orbs at foes!",
        colorHex = 0xFFFF7043,
        accentHex = 0xFFFFE082,
        isActiveButton = true,
        defaultCharges = 5
    ),
    CHRONO_SLOW(
        displayName = "Chrono Slow",
        shortLabel = "SLOW",
        description = "Slows enemies & hazards!",
        colorHex = 0xFFCE93D8,
        accentHex = 0xFFF3E5F5,
        isActiveButton = false,
        defaultDuration = 9f
    )
}

enum class PlatformKind {
    SOLID,
    ONE_WAY,
    ICE,
    MOVING,
    DISAPPEARING,
    BRIDGE,
    HIDDEN
}

enum class EnemyKind {
    MUSHROOM,
    FLYER,
    DESERT_GUARDIAN,
    CRYSTAL_GOLEM,
    SKY_KNIGHT,
    BOSS_WARDEN
}

enum class CollectibleKind {
    STAR,
    GEM,
    COIN,
    KEY,
    CRYSTAL_FRAGMENT
}

enum class HazardKind {
    SPIKES,
    FALLING_ROCK,
    SPINNING_BLADE,
    ICICLE
}

enum class ControlLayout(val label: String) {
    STANDARD("Standard"),
    COMPACT("Compact"),
    SWAPPED("Swapped")
}

enum class GraphicsQuality(val label: String, val particleMultiplier: Float) {
    HIGH("High", 1.0f),
    MEDIUM("Medium", 0.6f),
    LOW("Low", 0.3f)
}

enum class SkinRarity(val label: String, val badgeColorHex: Long) {
    DEFAULT("Starter", 0xFF64B5F6),
    COMMON("Common", 0xFF81C784),
    RARE("Rare", 0xFF40C4FF),
    EPIC("Epic", 0xFFCE93D8),
    LEGENDARY("Legend", 0xFFFFD54F)
}

data class SkinDef(
    val id: String,
    val name: String,
    val subtitle: String,
    val costGems: Int,
    val rarity: SkinRarity = SkinRarity.COMMON,
    val hairColor: Long,
    val tunicColor: Long,
    val shirtColor: Long,
    val scarfColor: Long,
    val pantsColor: Long,
    val bootColor: Long,
    val hatStyle: HatStyle,
    val hatColor: Long,
    val hatAccent: Long,
    val skinTone: Long = 0xFFFFD1A9
)

enum class HatStyle {
    NONE,
    EXPLORER_CAP,
    KNIGHT_HELM,
    WIZARD_HAT,
    PIRATE_HAT,
    RANGER_HOOD,
    NINJA_HEADBAND,
    SAMURAI_HELM,
    VIKING_HELM,
    ROYAL_CROWN,
    AVIATOR_GOGGLES,
    ASTRO_HELM,
    DRAGON_HELM,
    PHOENIX_HOOD,
    BANDANA,
    CYBER_VISOR
}

data class PlatformDef(
    val id: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val kind: PlatformKind = PlatformKind.SOLID,
    val moveEndX: Float = x,
    val moveEndY: Float = y,
    val moveSpeed: Float = 0f,
    val cycleDuration: Float = 3.2f,
    val phaseOffset: Float = 0f,
    val isSecretReveal: Boolean = false,
    val linkedSwitchId: String? = null,
    val hasWaterfall: Boolean = false
)

data class MovingPlatformState(
    val def: PlatformDef,
    var x: Float = def.x,
    var y: Float = def.y,
    var prevX: Float = def.x,
    var prevY: Float = def.y,
    var dx: Float = 0f,
    var dy: Float = 0f,
    var t: Float = def.phaseOffset,
    var isSolidNow: Boolean = !def.isSecretReveal,
    var alpha: Float = if (def.isSecretReveal) 0f else 1f
)

data class EnemyDef(
    val id: String,
    val kind: EnemyKind,
    val x: Float,
    val y: Float,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    val speed: Float = 85f,
    val amplitudeY: Float = 0f,
    val maxHp: Int = 1
)

data class EnemyState(
    val def: EnemyDef,
    var x: Float = def.x,
    var y: Float = def.y,
    var width: Float = when (def.kind) {
        EnemyKind.BOSS_WARDEN -> 96f
        EnemyKind.CRYSTAL_GOLEM -> 50f
        EnemyKind.DESERT_GUARDIAN -> 46f
        EnemyKind.SKY_KNIGHT -> 44f
        EnemyKind.FLYER -> 42f
        EnemyKind.MUSHROOM -> 40f
    },
    var height: Float = when (def.kind) {
        EnemyKind.BOSS_WARDEN -> 104f
        EnemyKind.CRYSTAL_GOLEM -> 54f
        EnemyKind.DESERT_GUARDIAN -> 50f
        EnemyKind.SKY_KNIGHT -> 54f
        EnemyKind.FLYER -> 34f
        EnemyKind.MUSHROOM -> 36f
    },
    var vx: Float = def.speed,
    var vy: Float = 0f,
    var facingRight: Boolean = true,
    var hp: Int = def.maxHp,
    var alive: Boolean = true,
    var defeatTimer: Float = 0f,
    var hurtFlash: Float = 0f,
    var animTime: Float = 0f,
    var baseY: Float = def.y,
    var attackCooldown: Float = 2.0f
)

data class CollectibleDef(
    val id: String,
    val kind: CollectibleKind,
    val x: Float,
    val y: Float,
    val value: Int = 1
)

data class CollectibleState(
    val def: CollectibleDef,
    var x: Float = def.x,
    var y: Float = def.y,
    var collected: Boolean = false,
    var bobOffset: Float = (def.x * 0.03f) % 6.28f
)

data class PowerUpPickupDef(
    val id: String,
    val type: PowerUpType,
    val x: Float,
    val y: Float
)

data class PowerUpPickupState(
    val def: PowerUpPickupDef,
    var collected: Boolean = false,
    var respawnTimer: Float = 0f,
    var bobOffset: Float = (def.x * 0.05f) % 6.28f
)

data class HazardDef(
    val id: String,
    val kind: HazardKind,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val triggerRange: Float = 180f,
    val spinSpeed: Float = 3.2f
)

data class HazardState(
    val def: HazardDef,
    var x: Float = def.x,
    var y: Float = def.y,
    var vy: Float = 0f,
    var triggered: Boolean = false,
    var resetTimer: Float = 0f,
    var angle: Float = 0f
)

data class SwitchDef(
    val id: String,
    val x: Float,
    val y: Float,
    val isCrystalSwitch: Boolean = false,
    val targetId: String,
    val isTimed: Boolean = false,
    val duration: Float = 7f
)

data class SwitchState(
    val def: SwitchDef,
    var activated: Boolean = false,
    var timer: Float = 0f
)

data class DoorDef(
    val id: String,
    val x: Float,
    val y: Float,
    val width: Float = 38f,
    val height: Float = 112f,
    val requiresKey: Boolean = false,
    val linkedSwitchId: String? = null
)

data class DoorState(
    val def: DoorDef,
    var isOpen: Boolean = false,
    var openProgress: Float = 0f
)

data class CrateDef(
    val id: String,
    val x: Float,
    val y: Float,
    val size: Float = 46f
)

data class CrateState(
    val def: CrateDef,
    var x: Float = def.x,
    var y: Float = def.y,
    var vx: Float = 0f,
    var vy: Float = 0f
)

data class CheckpointDef(
    val id: String,
    val x: Float,
    val y: Float
)

data class CheckpointState(
    val def: CheckpointDef,
    var activated: Boolean = false,
    var pulseTimer: Float = 0f
)

data class DecorProp(
    val kind: DecorKind,
    val x: Float,
    val y: Float,
    val scale: Float = 1f,
    val variant: Int = 0
)

enum class DecorKind {
    TREE,
    PINE_TREE,
    BUSH,
    FLOWER,
    SIGNPOST,
    PYRAMID,
    CRYSTAL_CLUSTER,
    COLUMN,
    CLOUD_ARCH,
    LANTERN,
    CACTUS,
    SNOWMAN
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    var life: Float,
    var maxLife: Float,
    var color: Long,
    var gravity: Float = 240f,
    var shape: ParticleShape = ParticleShape.CIRCLE
)

enum class ParticleShape {
    CIRCLE,
    STAR,
    SPARK,
    LEAF,
    SNOW
}

data class FloatingPopup(
    var x: Float,
    var y: Float,
    var text: String,
    var color: Long,
    var life: Float = 1.0f,
    var maxLife: Float = 1.0f
)

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float = 12f,
    var fromPlayer: Boolean = true,
    var life: Float = 2.4f,
    var bouncesLeft: Int = 2,
    var color: Long = 0xFFFF8F00
)

data class LevelData(
    val worldId: WorldId,
    val levelNumber: Int, // 1..20 inside world
    val globalIndex: Int, // 1..100
    val title: String,
    val objectiveText: String,
    val storyIntro: String,
    val worldWidth: Float,
    val worldHeight: Float,
    val spawnX: Float,
    val spawnY: Float,
    val portalX: Float,
    val portalY: Float,
    val hasCrystalFragment: Boolean,
    val isBossLevel: Boolean,
    val platforms: List<PlatformDef>,
    val enemies: List<EnemyDef>,
    val collectibles: List<CollectibleDef>,
    val powerUps: List<PowerUpPickupDef>,
    val hazards: List<HazardDef>,
    val switches: List<SwitchDef>,
    val doors: List<DoorDef>,
    val crates: List<CrateDef>,
    val checkpoints: List<CheckpointDef>,
    val decor: List<DecorProp>
)

data class LevelProgress(
    val completed: Boolean = false,
    val stars: Int = 0,
    val bestTimeSeconds: Float = 0f
)

data class GameSettings(
    val musicVolume: Float = 0.7f,
    val sfxVolume: Float = 0.85f,
    val vibrationEnabled: Boolean = true,
    val controlOpacity: Float = 0.82f,
    val controlLayout: ControlLayout = ControlLayout.STANDARD,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH
)

data class SaveData(
    val unlockedWorldIndex: Int = 0,
    val highestUnlockedGlobalLevel: Int = 1,
    val totalGems: Int = 20,
    val totalCoins: Int = 0,
    val levelProgress: Map<Int, LevelProgress> = emptyMap(),
    val collectedCrystalWorlds: Set<Int> = emptySet(),
    val unlockedSkins: Set<String> = setOf("explorer"),
    val selectedSkinId: String = "explorer",
    val lastPlayedGlobalLevel: Int = 1,
    val settings: GameSettings = GameSettings(),
    val storyProgress: StoryProgressData = StoryProgressData()
) {
    fun worldStars(worldId: WorldId): Int {
        val start = worldId.index * LEVELS_PER_WORLD + 1
        return (start until start + LEVELS_PER_WORLD).sumOf { levelProgress[it]?.stars ?: 0 }
    }

    fun worldCompletedCount(worldId: WorldId): Int {
        val start = worldId.index * LEVELS_PER_WORLD + 1
        return (start until start + LEVELS_PER_WORLD).count { levelProgress[it]?.completed == true }
    }

    fun worldCompletionPercent(worldId: WorldId): Int {
        return (worldCompletedCount(worldId) * 100) / LEVELS_PER_WORLD
    }

    fun isWorldUnlocked(worldId: WorldId): Boolean {
        return worldId.index <= unlockedWorldIndex
    }

    fun isLevelUnlocked(globalLevel: Int): Boolean {
        if (globalLevel <= highestUnlockedGlobalLevel) return true
        // Preserve access to already-unlocked world entrances when upgrading older 50-level saves
        val wIdx = (globalLevel - 1) / LEVELS_PER_WORLD
        val numInWorld = ((globalLevel - 1) % LEVELS_PER_WORLD) + 1
        return wIdx <= unlockedWorldIndex && numInWorld == 1
    }

    fun hasProgress(): Boolean {
        return levelProgress.values.any { it.completed } || highestUnlockedGlobalLevel > 1
    }

    fun completedCount(): Int = levelProgress.values.count { it.completed }

    fun resumeGlobalLevel(): Int {
        val maxUnlock = highestUnlockedGlobalLevel.coerceIn(1, TOTAL_LEVELS)
        val last = lastPlayedGlobalLevel.coerceIn(1, TOTAL_LEVELS)
        val lastCompleted = levelProgress[last]?.completed == true
        // If player tapped Level 1 accidentally (or finished their last level), resume at their frontier!
        return when {
            last in 2..maxUnlock && !lastCompleted && isLevelUnlocked(last) -> last
            else -> maxUnlock
        }
    }

    fun formatLevelLabel(globalLevel: Int): String {
        val clamped = globalLevel.coerceIn(1, TOTAL_LEVELS)
        val w = ((clamped - 1) / LEVELS_PER_WORLD) + 1
        val n = ((clamped - 1) % LEVELS_PER_WORLD) + 1
        return "$w-$n"
    }

    fun totalStars(): Int = levelProgress.values.sumOf { it.stars }

    companion object {
        const val LEVELS_PER_WORLD = 20
        const val TOTAL_LEVELS = 100
    }
}

data class ActiveBuffInfo(
    val type: PowerUpType,
    val remainingSeconds: Float,
    val maxSeconds: Float,
    val charges: Int
)

data class HudSnapshot(
    val worldId: WorldId = WorldId.GREEN_FOREST,
    val levelNumber: Int = 1,
    val globalLevel: Int = 1,
    val levelTitle: String = "Sunlit Meadow",
    val objectiveText: String = "Collect stars and reach the portal!",
    val storyIntro: String = "",
    val lives: Int = 3,
    val maxLives: Int = 3,
    val starsCollected: Int = 0,
    val totalStars: Int = 3,
    val gemsCollected: Int = 0,
    val totalGemsBank: Int = 0,
    val coinsCollected: Int = 0,
    val keysHeld: Int = 0,
    val elapsedSeconds: Float = 0f,
    val equippedPowerUp: PowerUpType? = null,
    val equippedCharges: Int = 0,
    val hasShield: Boolean = false,
    val activeBuffs: List<ActiveBuffInfo> = emptyList(),
    val interactPrompt: String? = null,
    val bossName: String? = null,
    val bossHp: Int = 0,
    val bossMaxHp: Int = 0,
    val crystalFragmentCollected: Boolean = false,
    val portalLockedReason: String? = null,
    val lastCompletedTime: Float = 0f,
    val lastCompletedStars: Int = 0,
    val lastCompletedGems: Int = 0,
    val lastCompletedCoins: Int = 0,
    val lastCrystalUnlocked: Boolean = false
)
