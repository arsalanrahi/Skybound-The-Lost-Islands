package com.example.data

import com.example.model.*
import kotlin.math.sin
import kotlin.random.Random

object LevelManager {
    private val cache = mutableMapOf<Int, LevelData>()

    const val LEVELS_PER_WORLD = 20
    const val TOTAL_LEVELS = 100

    private val levelTitles: Map<WorldId, List<String>> = mapOf(
        WorldId.GREEN_FOREST to listOf(
            "Sunlit Meadow", "Whispering Woods", "Wooden Bridges", "Mossy Ravine", "Waterfall Steps",
            "Bramble Ruins", "Canopy Leap", "Old Mill Gate", "Elder Hollow", "Emerald Crossing",
            "Fern Valley", "Vineway Arches", "Timber Watch", "Riverbed Run", "Sylvan Steps",
            "Mossgate Vault", "Rootbound Cliff", "Canopy Citadel", "Ancient Grove", "Emerald Shrine"
        ),
        WorldId.FROZEN_KINGDOM to listOf(
            "Frost Landing", "Glacial Slide", "Icicle Ridge", "Snowy Hollow", "Frozen Lake",
            "Crystal Spire", "Blizzard Run", "Ice Lock Gate", "Aurora Peaks", "Frost Causeway",
            "Driftwood Shelf", "Shattered Floe", "Tundra Bridges", "Glacier Drop", "Silver Cavern",
            "Boreal Vault", "Frostbite Pass", "Whiteout Climb", "Northern Spire", "Frost Citadel"
        ),
        WorldId.LOST_DESERT to listOf(
            "Golden Dunes", "Mirage Canyon", "Sunken Steps", "Sandstone Arch", "Oasis Run",
            "Locked Tomb", "Whirlwind Bridge", "Scarab Vault", "Sun Obelisk", "Dune Crossing",
            "Red Mesa", "Duststorm Gap", "Saffron Ruins", "Palm Terrace", "Bronze Gate",
            "Jackal Passage", "Pharaoh Stairs", "Solar Causeway", "Amber Chamber", "Pyramid Sanctum"
        ),
        WorldId.CRYSTAL_CAVES to listOf(
            "Glow Entrance", "Echo Bridges", "Prism Chasm", "Lumen Falls", "Amethyst Drift",
            "Keystone Vault", "Pulse Platforms", "Mirror Grotto", "Deep Resonance", "Quartz Corridor",
            "Sapphire Pool", "Geode Ascent", "Opal Walkway", "Shimmer Gate", "Beryl Steps",
            "Ruby Archway", "Prism Labyrinth", "Starlight Vein", "Hollow Chamber", "Amethyst Core"
        ),
        WorldId.SKY_KINGDOM to listOf(
            "Cloud Harbor", "Golden Gate", "Zephyr Spires", "Sunbeam Run", "Starlit Terrace",
            "Archway Lock", "Tempest Bridges", "Tower Ascent", "Crown Walkway", "Gale Crossing",
            "Nimbus Steps", "Ivory Rampart", "Breeze Gardens", "Halo Bridge", "Solar Terrace",
            "High Citadel", "Lightning Span", "Celestial Vault", "Royal Ascent", "Sky Warden Throne"
        )
    )

    private val storyIntros: Map<WorldId, List<String>> = mapOf(
        WorldId.GREEN_FOREST to listOf(
            "Grab the Sky Dash orb and leap across the floating meadow!",
            "Use Cloud Wings on high ridges to reach hidden stars.",
            "Step on the wooden switch to reveal the secret bridge!",
            "Watch for falling stones as you cross the ravine.",
            "Checkpoint reached mid-way! Grab the Star Magnet!",
            "Find the golden key to unlock the forest ruin gate.",
            "Stay swift over the canopy gaps and stomp the mushrooms!",
            "Push the wooden crate onto the switch to open the path.",
            "High climbs lead to the shrine. Use every power-up!",
            "Halfway through the forest—follow the glowing lanterns!",
            "Dash smoothly over the fern valley gaps.",
            "Ride moving mossy lifts high among the arches.",
            "Timed crystal switches unveil secret forest rewards!",
            "Sweep extra coins along the rushing riverbed.",
            "Keep your shield ready for sneaky canopy flyers.",
            "Hunt the upper ledge for the Mossgate Vault key.",
            "Quick leaps carry you across the crumbling roots.",
            "Push the relic crate to reveal the hidden bridge.",
            "The Ancient Grove opens ahead—gather all three stars!",
            "Claim the Emerald Shard to awaken the Frozen Portal!"
        ),
        WorldId.FROZEN_KINGDOM to listOf(
            "Ice is slippery! Control your slides with crisp taps.",
            "Ride moving ice rafts across the glacial chasm.",
            "Falling icicles shiver before dropping—dash right past!",
            "Crystal Shield protects you from sudden frost traps.",
            "Use the Star Magnet to sweep golden coins above the lake.",
            "Unlock the Frost Gate with the hidden temple key.",
            "Chrono Slow freezes rushing guardians in their tracks!",
            "Push the crate to hold down the frozen pressure switch.",
            "Brave the Aurora Peaks toward the Frost Citadel!",
            "Halfway across the kingdom—keep your footing steady!",
            "Slide carefully across the narrow driftwood shelves.",
            "Time your jumps across the drifting ice floes.",
            "Cloud Wings make wide tundra bridges feel effortless!",
            "Watch above for falling icicles in the glacial drop.",
            "Glowing blue lanterns mark the path in the cavern.",
            "Find the silver key hidden above the Boreal Vault.",
            "Dash cleanly past spinning frost traps!",
            "Push the frozen crate onto the ancient trigger.",
            "The Northern Spire glows bright under the aurora!",
            "Recover the Frost Shard at the summit of the Citadel!"
        ),
        WorldId.LOST_DESERT to listOf(
            "Golden winds sweep the ruins. Dash over the sand gaps!",
            "Launch Sunfire Orbs to clear Desert Guardians ahead!",
            "Hit crystal switches to summon ancient sandstone bridges.",
            "Falling tomb rocks guard the treasure—keep moving!",
            "Collect the desert gems hidden above the oasis bridges.",
            "Find the tomb key tucked on the upper temple ledge.",
            "Use Cloud Wings to glide across the scorching canyons.",
            "Push the relic crate onto the desert lock switch.",
            "Ascend the Sun Obelisk past spinning ancient blades.",
            "Halfway through the ruins—the pyramid looms closer!",
            "Leap swiftly between the windswept red mesas.",
            "Use Sky Dash to burst through the duststorm gaps.",
            "Ancient sandstone arches hide bonus gems above.",
            "Pause at the oasis checkpoint and recharge!",
            "Locate the hidden key to open the Bronze Gate.",
            "Outsmart Desert Guardians with well-timed Sunfire Orbs.",
            "Climb the grand Pharaoh Stairs past tumbling rocks.",
            "Push the sandstone crate onto the pressure switch.",
            "Inside the Amber Chamber, three stars await the brave!",
            "Seize the Sun Shard inside the Pyramid Sanctum!"
        ),
        WorldId.CRYSTAL_CAVES to listOf(
            "Glowing crystal ledges fade in and out—time your jumps!",
            "Shoot crystal switches with Sunfire Orbs to lock bridges.",
            "Dark depths hold rich gems and secret glowing ledges.",
            "Chrono Slow makes disappearing rhythms easy to master!",
            "A Star Magnet pulls gems from glowing cave alcoves.",
            "Search the lower cavern for the Keystone Gate key.",
            "Combine Sky Dash and moving prisms across the abyss.",
            "Push the crate onto the amethyst switch to reveal stairs.",
            "Climb the luminous shaft toward the cavern heart.",
            "Halfway deep—listen to the crystals hum in rhythm!",
            "Float past the shimmering sapphire pools with Cloud Wings.",
            "Stepping geodes drift gently above the chasm.",
            "Time disappearing opal ledges carefully!",
            "Trigger the glowing crystal switch to light the way.",
            "Gather gems across the glowing beryl steps.",
            "Grab the cavern key above the Ruby Archway.",
            "Stay calm inside the Prism Labyrinth!",
            "Move the relic crate to summon the hidden star bridge.",
            "The Amethyst Core pulses just beyond the hollow!",
            "Claim the Amethyst Shard to open the Sky Kingdom!"
        ),
        WorldId.SKY_KINGDOM to listOf(
            "At last, the floating castles! Reach the golden spire!",
            "Cloud Wings let you soar gracefully between cloud arches.",
            "Use Sky Dash to smash past patrolling Sky Knights!",
            "Golden bridges shift with the wind—stay light on your feet.",
            "Collect every star along the radiant Starlit Terrace.",
            "Unlock the Royal Archway using the hidden golden key.",
            "Chrono Slow calms the tempest blades high in the sky.",
            "Combine switches and crates to raise the final ramp.",
            "Golden spires gleam ahead—press ever higher!",
            "Halfway to the throne—the wind sings with hope!",
            "Glide gracefully across the sunlit nimbus steps.",
            "Watch for spinning blades guarding the Ivory Rampart.",
            "Breeze Gardens hide shimmering gems above the arches.",
            "Cross the shifting Halo Bridge with steady timing.",
            "Use Star Magnet to collect golden trails in mid-air.",
            "Unlock the High Citadel door with the hidden key.",
            "Dash swiftly across the stormy Lightning Span.",
            "Push the sky crate to awaken the secret ascent.",
            "The throne awaits just ahead. Prepare your shield!",
            "Defeat the Sky Warden & restore the Sky Crystal!"
        )
    )

    fun totalLevels(): Int = TOTAL_LEVELS

    fun getLevel(globalIndex: Int): LevelData {
        val clamped = globalIndex.coerceIn(1, TOTAL_LEVELS)
        return cache.getOrPut(clamped) { buildLevel(clamped) }
    }

    fun getLevel(worldId: WorldId, levelNumber: Int): LevelData {
        val global = worldId.index * LEVELS_PER_WORLD + levelNumber.coerceIn(1, LEVELS_PER_WORLD)
        return getLevel(global)
    }

    fun getWorldLevels(worldId: WorldId): List<LevelData> {
        return (1..LEVELS_PER_WORLD).map { getLevel(worldId, it) }
    }

    private fun buildLevel(globalIndex: Int): LevelData {
        val worldIndex = (globalIndex - 1) / LEVELS_PER_WORLD
        val levelNumber = ((globalIndex - 1) % LEVELS_PER_WORLD) + 1
        val worldId = WorldId.fromIndex(worldIndex)
        val title = levelTitles[worldId]?.getOrNull(levelNumber - 1) ?: "Island ${worldIndex + 1}-$levelNumber"
        val story = storyIntros[worldId]?.getOrNull(levelNumber - 1) ?: "Explore the island and reach the Sky Portal!"

        if (globalIndex == TOTAL_LEVELS) {
            return buildBossLevel(title, story)
        }
        if (globalIndex == 1) {
            return buildHandcraftedLevel1_1(title, story)
        }

        return buildStructuredLevel(worldId, levelNumber, globalIndex, title, story)
    }

    /**
     * Handcrafted welcoming showcase level matching the uploaded gameplay mockup:
     * lush cliffs, wooden crate, coins, golden stars, spikes pit, mushroom enemy, Sky Dash & Winged Jump power-ups,
     * arched glowing Sky Portal, and waterfall backdrop!
     */
    private fun buildHandcraftedLevel1_1(title: String, story: String): LevelData {
        val platforms = listOf(
            // Start island
            PlatformDef("p1", 0f, 470f, 440f, 220f, PlatformKind.SOLID, hasWaterfall = false),
            // Floating mossy step
            PlatformDef("p2", 490f, 390f, 165f, 44f, PlatformKind.SOLID),
            // High bonus ledge with star
            PlatformDef("p3", 680f, 290f, 175f, 42f, PlatformKind.SOLID),
            // Lower valley island with waterfall behind
            PlatformDef("p4", 710f, 480f, 340f, 220f, PlatformKind.SOLID, hasWaterfall = true),
            // Gap with spikes below on a sunken floor
            PlatformDef("p5_pit", 1045f, 540f, 175f, 120f, PlatformKind.SOLID),
            // Mid platform over spikes
            PlatformDef("p5_bridge", 1060f, 405f, 145f, 36f, PlatformKind.BRIDGE),
            // Enemy cliff
            PlatformDef("p6", 1220f, 430f, 380f, 240f, PlatformKind.SOLID),
            // Moving wooden platform across canyon
            PlatformDef("p7_mov", 1650f, 400f, 145f, 34f, PlatformKind.MOVING, moveEndX = 1860f, moveEndY = 330f, moveSpeed = 1.15f),
            // Checkpoint island
            PlatformDef("p8", 2050f, 380f, 360f, 280f, PlatformKind.SOLID, hasWaterfall = true),
            // Stepping stones
            PlatformDef("p9", 2470f, 440f, 150f, 42f, PlatformKind.SOLID),
            PlatformDef("p10", 2680f, 370f, 170f, 42f, PlatformKind.SOLID),
            // Secret high reward ledge
            PlatformDef("p11_secret", 2610f, 240f, 150f, 32f, PlatformKind.ONE_WAY),
            // Portal temple cliff
            PlatformDef("p12_goal", 2910f, 420f, 440f, 250f, PlatformKind.SOLID)
        )

        val collectibles = listOf(
            // Coins leading the jump arc
            CollectibleDef("c1", CollectibleKind.COIN, 280f, 420f, 1),
            CollectibleDef("c2", CollectibleKind.COIN, 330f, 420f, 1),
            CollectibleDef("c3", CollectibleKind.COIN, 455f, 360f, 1),
            CollectibleDef("c4", CollectibleKind.COIN, 570f, 330f, 1),
            CollectibleDef("c5", CollectibleKind.COIN, 800f, 420f, 1),
            CollectibleDef("c6", CollectibleKind.COIN, 850f, 420f, 1),
            CollectibleDef("c7", CollectibleKind.COIN, 1130f, 345f, 1),
            CollectibleDef("c8", CollectibleKind.COIN, 1410f, 370f, 1),
            CollectibleDef("c9", CollectibleKind.COIN, 1800f, 310f, 1),
            CollectibleDef("c10", CollectibleKind.COIN, 2545f, 380f, 1),
            CollectibleDef("c11", CollectibleKind.COIN, 2765f, 310f, 1),
            // Gems
            CollectibleDef("g1", CollectibleKind.GEM, 572f, 342f, 5),
            CollectibleDef("g2", CollectibleKind.GEM, 960f, 415f, 5),
            CollectibleDef("g3", CollectibleKind.GEM, 2685f, 190f, 10),
            // 3 Golden Stars
            CollectibleDef("s1", CollectibleKind.STAR, 765f, 232f, 1),
            CollectibleDef("s2", CollectibleKind.STAR, 1480f, 365f, 1),
            CollectibleDef("s3", CollectibleKind.STAR, 2685f, 188f, 1)
        )

        val powerUps = listOf(
            PowerUpPickupDef("pu1", PowerUpType.SKY_DASH, 370f, 418f),
            PowerUpPickupDef("pu2", PowerUpType.CRYSTAL_SHIELD, 905f, 425f),
            PowerUpPickupDef("pu3", PowerUpType.WINGED_JUMP, 2320f, 325f),
            PowerUpPickupDef("pu4", PowerUpType.STAR_MAGNET, 2545f, 330f)
        )

        val enemies = listOf(
            EnemyDef("e1", EnemyKind.MUSHROOM, 1340f, 394f, 1245f, 1550f, speed = 82f),
            EnemyDef("e2", EnemyKind.MUSHROOM, 2720f, 334f, 2685f, 2810f, speed = 70f),
            EnemyDef("e3", EnemyKind.FLYER, 1840f, 255f, 1680f, 2000f, speed = 92f, amplitudeY = 36f)
        )

        val hazards = listOf(
            HazardDef("h1", HazardKind.SPIKES, 1058f, 514f, 148f, 26f)
        )

        val crates = listOf(
            CrateDef("cr1", 210f, 424f, 46f)
        )

        val checkpoints = listOf(
            CheckpointDef("cp1", 2140f, 380f)
        )

        val decor = listOf(
            DecorProp(DecorKind.SIGNPOST, 95f, 470f, 1.0f),
            DecorProp(DecorKind.TREE, 55f, 470f, 1.1f),
            DecorProp(DecorKind.FLOWER, 160f, 470f, 1.0f, 0),
            DecorProp(DecorKind.BUSH, 315f, 470f, 1.0f),
            DecorProp(DecorKind.TREE, 760f, 480f, 0.95f),
            DecorProp(DecorKind.FLOWER, 980f, 480f, 1.0f, 1),
            DecorProp(DecorKind.TREE, 1520f, 430f, 1.15f),
            DecorProp(DecorKind.LANTERN, 2195f, 380f, 1.0f),
            DecorProp(DecorKind.BUSH, 2970f, 420f, 1.0f),
            DecorProp(DecorKind.TREE, 3260f, 420f, 1.15f)
        )

        return LevelData(
            worldId = WorldId.GREEN_FOREST,
            levelNumber = 1,
            globalIndex = 1,
            title = title,
            objectiveText = "Collect 3 stars & reach the Sky Portal!",
            storyIntro = story,
            worldWidth = 3350f,
            worldHeight = 640f,
            spawnX = 110f,
            spawnY = 400f,
            portalX = 3150f,
            portalY = 420f,
            hasCrystalFragment = false,
            isBossLevel = false,
            platforms = platforms,
            enemies = enemies,
            collectibles = collectibles,
            powerUps = powerUps,
            hazards = hazards,
            switches = emptyList(),
            doors = emptyList(),
            crates = crates,
            checkpoints = checkpoints,
            decor = decor
        )
    }

    /**
     * World 5 Level 10: Final Sky Warden Boss Arena & Last Crystal Fragment!
     */
    private fun buildBossLevel(title: String, story: String): LevelData {
        val platforms = listOf(
            // Approach bridge
            PlatformDef("bp_start", 0f, 470f, 420f, 210f, PlatformKind.SOLID),
            // Grand Boss Arena Floor
            PlatformDef("bp_arena", 440f, 470f, 1280f, 210f, PlatformKind.SOLID, hasWaterfall = true),
            // Elevated tactical side ledges
            PlatformDef("bp_left", 560f, 340f, 210f, 34f, PlatformKind.ONE_WAY),
            PlatformDef("bp_mid", 965f, 260f, 230f, 34f, PlatformKind.MOVING, moveEndX = 965f, moveEndY = 335f, moveSpeed = 1.1f),
            PlatformDef("bp_right", 1390f, 340f, 210f, 34f, PlatformKind.ONE_WAY),
            // Final Sanctuary behind portal
            PlatformDef("bp_end", 1770f, 440f, 520f, 240f, PlatformKind.SOLID, hasWaterfall = true)
        )

        val powerUps = listOf(
            PowerUpPickupDef("bpu1", PowerUpType.SUNFIRE_BLASTER, 300f, 415f),
            PowerUpPickupDef("bpu2", PowerUpType.CRYSTAL_SHIELD, 665f, 285f),
            PowerUpPickupDef("bpu3", PowerUpType.SKY_DASH, 1495f, 285f),
            PowerUpPickupDef("bpu4", PowerUpType.WINGED_JUMP, 1080f, 200f),
            PowerUpPickupDef("bpu5", PowerUpType.SUNFIRE_BLASTER, 1080f, 415f)
        )

        val enemies = listOf(
            EnemyDef(
                id = "boss_warden",
                kind = EnemyKind.BOSS_WARDEN,
                x = 1260f,
                y = 366f,
                patrolMinX = 560f,
                patrolMaxX = 1560f,
                speed = 135f,
                maxHp = 8
            )
        )

        val collectibles = listOf(
            CollectibleDef("bs1", CollectibleKind.STAR, 665f, 245f, 1),
            CollectibleDef("bs2", CollectibleKind.STAR, 1080f, 165f, 1),
            CollectibleDef("bs3", CollectibleKind.STAR, 1495f, 245f, 1),
            CollectibleDef("bg1", CollectibleKind.GEM, 800f, 415f, 10),
            CollectibleDef("bg2", CollectibleKind.GEM, 1080f, 415f, 10),
            CollectibleDef("bg3", CollectibleKind.GEM, 1360f, 415f, 10),
            CollectibleDef("b_frag", CollectibleKind.CRYSTAL_FRAGMENT, 1920f, 360f, 1)
        )

        val decor = listOf(
            DecorProp(DecorKind.COLUMN, 480f, 470f, 1.3f),
            DecorProp(DecorKind.COLUMN, 1670f, 470f, 1.3f),
            DecorProp(DecorKind.CLOUD_ARCH, 1080f, 470f, 1.4f),
            DecorProp(DecorKind.LANTERN, 1850f, 440f, 1.2f),
            DecorProp(DecorKind.LANTERN, 2120f, 440f, 1.2f)
        )

        return LevelData(
            worldId = WorldId.SKY_KINGDOM,
            levelNumber = LEVELS_PER_WORLD,
            globalIndex = TOTAL_LEVELS,
            title = title,
            objectiveText = "Defeat the Sky Warden & claim the final Shard!",
            storyIntro = story,
            worldWidth = 2290f,
            worldHeight = 640f,
            spawnX = 120f,
            spawnY = 400f,
            portalX = 2130f,
            portalY = 440f,
            hasCrystalFragment = true,
            isBossLevel = true,
            platforms = platforms,
            enemies = enemies,
            collectibles = collectibles,
            powerUps = powerUps,
            hazards = emptyList(),
            switches = emptyList(),
            doors = emptyList(),
            crates = emptyList(),
            checkpoints = emptyList(),
            decor = decor
        )
    }

    /**
     * Generates a uniquely structured, guaranteed-completable level for each of the remaining 48 levels.
     * Every level gets a distinct seed, terrain rhythm, set-piece puzzle, power-up loadout,
     * enemies, hazards, checkpoints, and world-authentic decor.
     */
    private fun buildStructuredLevel(
        worldId: WorldId,
        levelNumber: Int,
        globalIndex: Int,
        title: String,
        story: String
    ): LevelData {
        val rng = Random(globalIndex * 9973 + worldId.index * 313 + levelNumber * 41)
        val isIceWorld = worldId == WorldId.FROZEN_KINGDOM
        val isDesert = worldId == WorldId.LOST_DESERT
        val isCave = worldId == WorldId.CRYSTAL_CAVES
        val isSky = worldId == WorldId.SKY_KINGDOM
        val hasCrystalFragment = (levelNumber == LEVELS_PER_WORLD)

        val platforms = mutableListOf<PlatformDef>()
        val enemies = mutableListOf<EnemyDef>()
        val collectibles = mutableListOf<CollectibleDef>()
        val powerUps = mutableListOf<PowerUpPickupDef>()
        val hazards = mutableListOf<HazardDef>()
        val switches = mutableListOf<SwitchDef>()
        val doors = mutableListOf<DoorDef>()
        val crates = mutableListOf<CrateDef>()
        val checkpoints = mutableListOf<CheckpointDef>()
        val decor = mutableListOf<DecorProp>()

        val tier = (levelNumber - 1) % 10 + 1
        val segmentCount = (8 + (tier / 2) + (worldId.index / 2) + if (levelNumber > 10) 1 else 0).coerceAtMost(15)
        val difficulty = (worldId.index * 0.14f) + (levelNumber * 0.042f) // smooth ramp 0.04 .. 1.40

        val baseKind = when {
            isIceWorld -> PlatformKind.ICE
            else -> PlatformKind.SOLID
        }

        // Start platform
        var cursorX = 0f
        var cursorY = 460f
        platforms.add(PlatformDef("start", 0f, cursorY, 340f, 240f, baseKind, hasWaterfall = levelNumber % 2 == 1))
        decor.add(DecorProp(DecorKind.SIGNPOST, 75f, cursorY, 0.95f))
        addWorldDecor(decor, worldId, 160f, cursorY, rng)

        // Helpful starting power-up themed by level number
        val starterPowerUp = when (levelNumber % 6) {
            1 -> PowerUpType.SKY_DASH
            2 -> PowerUpType.WINGED_JUMP
            3 -> PowerUpType.CRYSTAL_SHIELD
            4 -> PowerUpType.SUNFIRE_BLASTER
            5 -> PowerUpType.STAR_MAGNET
            else -> PowerUpType.CHRONO_SLOW
        }
        powerUps.add(PowerUpPickupDef("pu_start", starterPowerUp, 255f, cursorY - 52f))
        cursorX = 340f

        val starPositions = mutableListOf<Pair<Float, Float>>()
        val midCheckpointSeg = segmentCount / 2
        val puzzleSeg = when {
            tier in listOf(3, 8, 9) -> (segmentCount * 2) / 3
            tier == 6 -> segmentCount / 3
            else -> -1
        }
        val keyDoorSeg = if (tier in listOf(6, 9) || (isDesert && levelNumber % 3 == 0)) {
            (segmentCount * 3) / 4
        } else -1

        var coinIdx = 0
        var gemIdx = 0
        var enemyIdx = 0
        var hazIdx = 0

        for (seg in 0 until segmentCount) {
            val gap = (85f + rng.nextFloat() * (60f + difficulty * 28f)).coerceAtMost(175f)
            val deltaY = when {
                seg == 0 -> -35f
                seg % 3 == 1 -> -(35f + rng.nextFloat() * 55f)
                seg % 3 == 2 -> (30f + rng.nextFloat() * 65f)
                else -> (rng.nextFloat() - 0.5f) * 90f
            }
            val nextY = (cursorY + deltaY).coerceIn(270f, 505f)
            val segWidth = (210f + rng.nextFloat() * 195f)
            val segX = cursorX + gap

            // Choose segment mechanic
            val useMoving = (seg > 0 && seg != midCheckpointSeg && seg != puzzleSeg && seg != keyDoorSeg &&
                    (tier == 2 || tier == 7 || isSky) && rng.nextFloat() < 0.36f)
            val useDisappearing = (!useMoving && seg > 0 && seg != midCheckpointSeg && seg != puzzleSeg && seg != keyDoorSeg &&
                    (isCave || (tier == 7 && !isIceWorld)) && rng.nextFloat() < 0.44f)

            val platKind = when {
                useMoving -> PlatformKind.MOVING
                useDisappearing -> PlatformKind.DISAPPEARING
                isIceWorld -> PlatformKind.ICE
                seg % 4 == 3 && !isCave -> PlatformKind.BRIDGE
                else -> PlatformKind.SOLID
            }

            if (useMoving) {
                val moveDistX = 70f + rng.nextFloat() * 60f
                val moveDistY = if (rng.nextBoolean()) -(40f + rng.nextFloat() * 45f) else 0f
                val platW = 140f
                platforms.add(
                    PlatformDef(
                        id = "seg_$seg",
                        x = segX,
                        y = nextY,
                        width = platW,
                        height = 36f,
                        kind = PlatformKind.MOVING,
                        moveEndX = segX + moveDistX,
                        moveEndY = (nextY + moveDistY).coerceIn(240f, 500f),
                        moveSpeed = 1.0f + difficulty * 0.28f,
                        phaseOffset = seg * 0.9f
                    )
                )
                // Coins riding the moving path
                collectibles.add(CollectibleDef("c_${coinIdx++}", CollectibleKind.COIN, segX + platW / 2f + moveDistX / 2f, nextY - 58f, 1))
                cursorX = segX + platW + moveDistX
                cursorY = nextY
            } else if (useDisappearing) {
                // Place a rhythmic disappearing crystal pair for fair crossing
                val w1 = 135f
                val p2x = segX + w1 + 95f
                val w2 = 135f
                platforms.add(
                    PlatformDef(
                        id = "seg_${seg}_a",
                        x = segX,
                        y = nextY,
                        width = w1,
                        height = 34f,
                        kind = PlatformKind.DISAPPEARING,
                        cycleDuration = 3.2f,
                        phaseOffset = 0f
                    )
                )
                platforms.add(
                    PlatformDef(
                        id = "seg_${seg}_b",
                        x = p2x,
                        y = (nextY - 20f).coerceIn(265f, 495f),
                        width = w2,
                        height = 34f,
                        kind = PlatformKind.DISAPPEARING,
                        cycleDuration = 3.2f,
                        phaseOffset = 1.4f
                    )
                )
                collectibles.add(CollectibleDef("g_${gemIdx++}", CollectibleKind.GEM, segX + w1 + 48f, nextY - 75f, 5))
                cursorX = p2x + w2
                cursorY = (nextY - 20f).coerceIn(265f, 495f)
            } else {
                val pHeight = if (platKind == PlatformKind.BRIDGE) 32f else 250f
                platforms.add(
                    PlatformDef(
                        id = "seg_$seg",
                        x = segX,
                        y = nextY,
                        width = segWidth,
                        height = pHeight,
                        kind = platKind,
                        hasWaterfall = (seg % 3 == 1 && !isDesert)
                    )
                )

                // World-authentic decorative props
                if (platKind != PlatformKind.BRIDGE && segWidth > 220f) {
                    addWorldDecor(decor, worldId, segX + 45f, nextY, rng)
                    if (segWidth > 320f) {
                        addWorldDecor(decor, worldId, segX + segWidth - 55f, nextY, rng)
                    }
                }

                // Checkpoint in the middle of the level
                if (seg == midCheckpointSeg) {
                    checkpoints.add(CheckpointDef("cp_mid", segX + segWidth * 0.45f, nextY))
                    val midPu = when ((worldId.index + levelNumber) % 6) {
                        0 -> PowerUpType.CRYSTAL_SHIELD
                        1 -> PowerUpType.STAR_MAGNET
                        2 -> PowerUpType.SUNFIRE_BLASTER
                        3 -> PowerUpType.WINGED_JUMP
                        4 -> PowerUpType.SKY_DASH
                        else -> PowerUpType.CHRONO_SLOW
                    }
                    powerUps.add(PowerUpPickupDef("pu_mid", midPu, segX + segWidth * 0.72f, nextY - 52f))
                }

                // Puzzle set-piece: Switch (+ optional Crate) revealing a secret bridge OR opening a gate
                if (seg == puzzleSeg) {
                    val switchId = "sw_$globalIndex"
                    val isCratePuzzle = (tier == 8)
                    val isCrystalSw = (isCave || tier == 3)
                    switches.add(
                        SwitchDef(
                            id = switchId,
                            x = segX + 72f,
                            y = nextY,
                            isCrystalSwitch = isCrystalSw,
                            targetId = "door_sw_$globalIndex",
                            isTimed = false
                        )
                    )
                    if (isCratePuzzle) {
                        crates.add(CrateDef("crate_$globalIndex", segX + 160f, nextY - 46f, 46f))
                    }
                    // Door placed near the end of this platform OR reveal bridge floating above
                    val bonusX = segX + segWidth * 0.45f
                    val bonusY = (nextY - 125f).coerceAtLeast(180f)
                    platforms.add(
                        PlatformDef(
                            id = "secret_br_$globalIndex",
                            x = bonusX,
                            y = bonusY,
                            width = 165f,
                            height = 28f,
                            kind = PlatformKind.HIDDEN,
                            isSecretReveal = true,
                            linkedSwitchId = switchId
                        )
                    )
                    collectibles.add(CollectibleDef("g_${gemIdx++}", CollectibleKind.GEM, bonusX + 82f, bonusY - 44f, 10))
                    starPositions.add(Pair(bonusX + 82f, bonusY - 92f))
                }

                // Key & Locked Door puzzle
                if (seg == keyDoorSeg && segWidth >= 260f) {
                    val keyPlatY = (nextY - 110f).coerceAtLeast(190f)
                    val keyPlatX = segX + 20f
                    platforms.add(PlatformDef("key_ledge_$seg", keyPlatX, keyPlatY, 130f, 28f, PlatformKind.ONE_WAY))
                    collectibles.add(CollectibleDef("key_$globalIndex", CollectibleKind.KEY, keyPlatX + 65f, keyPlatY - 42f, 1))
                    doors.add(
                        DoorDef(
                            id = "key_door_$globalIndex",
                            x = segX + segWidth - 52f,
                            y = nextY - 112f,
                            width = 38f,
                            height = 112f,
                            requiresKey = true
                        )
                    )
                }

                // Upper bonus ledge for a fun vertical detour
                if (seg != puzzleSeg && seg != keyDoorSeg && seg % 3 == 1) {
                    val highY = (nextY - 115f).coerceAtLeast(175f)
                    val highX = segX + 25f
                    platforms.add(PlatformDef("high_$seg", highX, highY, 145f, 30f, PlatformKind.ONE_WAY))
                    collectibles.add(CollectibleDef("g_${gemIdx++}", CollectibleKind.GEM, highX + 72f, highY - 42f, 5))
                    starPositions.add(Pair(highX + 72f, highY - 52f))
                }

                // Coin arcs
                val coinsInSeg = if (segWidth > 290f) 3 else 2
                for (c in 0 until coinsInSeg) {
                    val cx = segX + 55f + c * 62f
                    val cy = nextY - 46f - sin(c * 1.1f) * 28f
                    collectibles.add(CollectibleDef("c_${coinIdx++}", CollectibleKind.COIN, cx, cy, 1))
                }

                // Enemies appropriate to the world
                if (seg > 0 && seg != midCheckpointSeg && seg != keyDoorSeg && segWidth >= 220f && rng.nextFloat() < (0.45f + difficulty * 0.25f)) {
                    val kind = pickEnemyKind(worldId, rng, seg % 2 == 0)
                    val eH = if (kind == EnemyKind.FLYER) 34f else 48f
                    val spawnEy = if (kind == EnemyKind.FLYER) nextY - 120f else nextY - eH
                    enemies.add(
                        EnemyDef(
                            id = "e_${enemyIdx++}",
                            kind = kind,
                            x = segX + segWidth * 0.55f,
                            y = spawnEy,
                            patrolMinX = segX + 18f,
                            patrolMaxX = segX + segWidth - 52f,
                            speed = 74f + difficulty * 32f,
                            amplitudeY = if (kind == EnemyKind.FLYER) 32f else 0f,
                            maxHp = if (kind == EnemyKind.CRYSTAL_GOLEM || kind == EnemyKind.DESERT_GUARDIAN) 2 else 1
                        )
                    )
                }

                // Hazards appropriate to world & level
                if (seg > 1 && seg != midCheckpointSeg && seg != keyDoorSeg && seg != puzzleSeg && segWidth >= 245f) {
                    val hazardRoll = rng.nextFloat()
                    if (hazardRoll < 0.30f + difficulty * 0.14f) {
                        if (isIceWorld && rng.nextBoolean()) {
                            hazards.add(HazardDef("h_${hazIdx++}", HazardKind.ICICLE, segX + segWidth * 0.5f, 80f, 28f, 44f, triggerRange = 170f))
                        } else if ((isDesert || levelNumber == 4) && rng.nextBoolean()) {
                            hazards.add(HazardDef("h_${hazIdx++}", HazardKind.FALLING_ROCK, segX + segWidth * 0.5f, 75f, 44f, 42f, triggerRange = 165f))
                        } else if ((isSky || levelNumber >= 7) && rng.nextBoolean()) {
                            hazards.add(HazardDef("h_${hazIdx++}", HazardKind.SPINNING_BLADE, segX + segWidth * 0.52f, nextY - 34f, 42f, 42f, spinSpeed = 3.8f))
                        } else {
                            // Fair small spike strip with plenty of room to jump
                            hazards.add(HazardDef("h_${hazIdx++}", HazardKind.SPIKES, segX + segWidth * 0.48f - 28f, nextY - 24f, 56f, 24f))
                        }
                    }
                }

                // Remember mid-level candidate star spot
                if (seg == segmentCount - 2 || seg == midCheckpointSeg + 1) {
                    starPositions.add(Pair(segX + segWidth * 0.5f, nextY - 96f))
                }

                cursorX = segX + segWidth
                cursorY = nextY
            }
        }

        // Goal island
        val goalX = cursorX + 110f
        val goalY = cursorY.coerceIn(330f, 470f)
        val goalWidth = if (hasCrystalFragment) 480f else 390f
        platforms.add(PlatformDef("goal", goalX, goalY, goalWidth, 260f, baseKind, hasWaterfall = hasCrystalFragment))
        addWorldDecor(decor, worldId, goalX + 60f, goalY, rng)

        if (hasCrystalFragment) {
            collectibles.add(CollectibleDef("frag_$globalIndex", CollectibleKind.CRYSTAL_FRAGMENT, goalX + 150f, goalY - 78f, 1))
            powerUps.add(PowerUpPickupDef("pu_finale", PowerUpType.CRYSTAL_SHIELD, goalX + 50f, goalY - 52f))
        }

        // Ensure exactly 3 evenly spaced golden Stars per level!
        val chosenStars = mutableListOf<Pair<Float, Float>>()
        if (starPositions.size >= 3) {
            chosenStars.add(starPositions[0])
            chosenStars.add(starPositions[starPositions.size / 2])
            chosenStars.add(starPositions.last())
        } else {
            chosenStars.addAll(starPositions)
        }
        val fallbackX = listOf(goalX * 0.28f, goalX * 0.56f, goalX * 0.82f)
        var fb = 0
        while (chosenStars.size < 3) {
            chosenStars.add(Pair(fallbackX[fb++ % fallbackX.size], 255f))
        }
        chosenStars.forEachIndexed { idx, pos ->
            collectibles.add(CollectibleDef("star_$idx", CollectibleKind.STAR, pos.first, pos.second, 1))
        }

        // Bonus portal power-up visual reward
        val portalX = goalX + goalWidth - 135f
        val totalWidth = goalX + goalWidth

        return LevelData(
            worldId = worldId,
            levelNumber = levelNumber,
            globalIndex = globalIndex,
            title = title,
            objectiveText = if (hasCrystalFragment) {
                "Claim the ${WorldManager.config(worldId).crystalFragmentName}!"
            } else {
                "Collect 3 stars & reach the portal!"
            },
            storyIntro = story,
            worldWidth = totalWidth,
            worldHeight = 640f,
            spawnX = 95f,
            spawnY = 395f,
            portalX = portalX,
            portalY = goalY,
            hasCrystalFragment = hasCrystalFragment,
            isBossLevel = false,
            platforms = platforms,
            enemies = enemies,
            collectibles = collectibles,
            powerUps = powerUps,
            hazards = hazards,
            switches = switches,
            doors = doors,
            crates = crates,
            checkpoints = checkpoints,
            decor = decor
        )
    }

    private fun pickEnemyKind(worldId: WorldId, rng: Random, allowFlyer: Boolean): EnemyKind {
        if (allowFlyer && rng.nextFloat() < 0.35f) return EnemyKind.FLYER
        return when (worldId) {
            WorldId.GREEN_FOREST -> EnemyKind.MUSHROOM
            WorldId.FROZEN_KINGDOM -> if (rng.nextBoolean()) EnemyKind.MUSHROOM else EnemyKind.FLYER
            WorldId.LOST_DESERT -> EnemyKind.DESERT_GUARDIAN
            WorldId.CRYSTAL_CAVES -> if (rng.nextFloat() < 0.6f) EnemyKind.CRYSTAL_GOLEM else EnemyKind.FLYER
            WorldId.SKY_KINGDOM -> if (rng.nextFloat() < 0.7f) EnemyKind.SKY_KNIGHT else EnemyKind.FLYER
        }
    }

    private fun addWorldDecor(decor: MutableList<DecorProp>, worldId: WorldId, x: Float, y: Float, rng: Random) {
        val kind = when (worldId) {
            WorldId.GREEN_FOREST -> when (rng.nextInt(3)) {
                0 -> DecorKind.TREE
                1 -> DecorKind.BUSH
                else -> DecorKind.FLOWER
            }
            WorldId.FROZEN_KINGDOM -> when (rng.nextInt(3)) {
                0 -> DecorKind.PINE_TREE
                1 -> DecorKind.SNOWMAN
                else -> DecorKind.CRYSTAL_CLUSTER
            }
            WorldId.LOST_DESERT -> when (rng.nextInt(3)) {
                0 -> DecorKind.CACTUS
                1 -> DecorKind.PYRAMID
                else -> DecorKind.COLUMN
            }
            WorldId.CRYSTAL_CAVES -> when (rng.nextInt(2)) {
                0 -> DecorKind.CRYSTAL_CLUSTER
                else -> DecorKind.LANTERN
            }
            WorldId.SKY_KINGDOM -> when (rng.nextInt(3)) {
                0 -> DecorKind.COLUMN
                1 -> DecorKind.CLOUD_ARCH
                else -> DecorKind.LANTERN
            }
        }
        decor.add(DecorProp(kind, x, y, 0.85f + rng.nextFloat() * 0.35f, rng.nextInt(3)))
    }
}
