package com.example.story

import com.example.model.CharacterExpression
import com.example.model.CutsceneBeat
import com.example.model.CutsceneId
import com.example.model.CutsceneSequence
import com.example.model.CutsceneVisualScene
import com.example.model.DialogueLine
import com.example.model.MusicTheme
import com.example.model.PlayerAnimState
import com.example.model.SpeakerRole
import com.example.model.WorldId

object StoryManager {

    private fun narrator(text: String, spokenHindi: String) = DialogueLine(
        speaker = SpeakerRole.NARRATOR,
        speakerTitle = "Narrator",
        text = text,
        expression = CharacterExpression.NEUTRAL,
        spokenHindi = spokenHindi
    )

    private fun hero(
        text: String,
        spokenHindi: String,
        expression: CharacterExpression = CharacterExpression.DETERMINED
    ) = DialogueLine(
        speaker = SpeakerRole.EXPLORER,
        speakerTitle = "Explorer",
        text = text,
        expression = expression,
        spokenHindi = spokenHindi
    )

    private fun guardian(
        role: SpeakerRole,
        title: String,
        text: String,
        spokenHindi: String
    ) = DialogueLine(
        speaker = role,
        speakerTitle = title,
        text = text,
        expression = CharacterExpression.SURPRISED,
        spokenHindi = spokenHindi
    )

    val openingSequence: CutsceneSequence = CutsceneSequence(
        id = CutsceneId.OPENING,
        title = "The Shattered Sky Crystal",
        musicTheme = MusicTheme.OPENING,
        worldId = WorldId.SKY_KINGDOM,
        canSkipAfterSec = 1.5f,
        galleryEntryId = "gallery_opening",
        beats = listOf(
            CutsceneBeat(
                id = "open_1_sky_world",
                durationSec = 13.5f,
                visualScene = CutsceneVisualScene.SKY_WORLD_AERIAL,
                worldId = WorldId.GREEN_FOREST,
                titleOverlay = "Long Ago...",
                camStartX = -110f,
                camEndX = 110f,
                camStartZoom = 1.0f,
                camEndZoom = 1.08f,
                fadeInSec = 1.1f,
                fadeOutSec = 0.6f,
                sfxName = "MAGIC_ENERGY",
                dialogue = listOf(
                    narrator(
                        "Long ago, five islands lived together in harmony. Their world was protected by one ancient power...",
                        "बहुत time पहले, पाँच floating islands एक साथ peace और harmony में रहते थे। उनकी पूरी world को एक ancient magical power protect करती थी।"
                    )
                )
            ),
            CutsceneBeat(
                id = "open_2_sky_crystal",
                durationSec = 13.0f,
                visualScene = CutsceneVisualScene.SKY_CRYSTAL_TEMPLE,
                worldId = WorldId.SKY_KINGDOM,
                titleOverlay = "The Sky Crystal",
                camStartZoom = 0.96f,
                camEndZoom = 1.18f,
                fadeInSec = 0.6f,
                fadeOutSec = 0.5f,
                sfxName = "MAGIC_ENERGY",
                dialogue = listOf(
                    narrator(
                        "The Sky Crystal was the heart of their world. As long as it remained whole, the islands would remain connected forever.",
                        "Sky Crystal इस world का heart था। जब तक यह crystal पूरा और safe था, पाँचों islands हमेशा एक दूसरे से connected रहते थे।"
                    )
                )
            ),
            CutsceneBeat(
                id = "open_3_disaster",
                durationSec = 14.5f,
                visualScene = CutsceneVisualScene.HOLLOW_WIND_DISASTER,
                worldId = WorldId.CRYSTAL_CAVES,
                titleOverlay = "The Hollow Wind",
                camStartZoom = 1.04f,
                camEndZoom = 1.22f,
                showStormOverlay = true,
                fadeInSec = 0.4f,
                fadeOutSec = 0.9f,
                sfxName = "CRYSTAL_SHATTER",
                dialogue = listOf(
                    narrator(
                        "But one day, a mysterious darkness appeared. The Sky Crystal shattered... And the five islands were lost.",
                        "लेकिन एक दिन, आसमान में एक mysterious dark storm आ गया। Sky Crystal टूट कर shatter हो गया... और पाँचों islands कहीं खो गए।"
                    )
                )
            ),
            CutsceneBeat(
                id = "open_4_explorer_home",
                durationSec = 14.0f,
                visualScene = CutsceneVisualScene.EXPLORER_HOME_MAP,
                worldId = WorldId.GREEN_FOREST,
                camStartX = -28f,
                camEndX = 14f,
                camStartZoom = 1.0f,
                camEndZoom = 1.10f,
                explorerX = 0.34f,
                explorerY = 0.72f,
                explorerAnim = PlayerAnimState.INTERACT,
                fadeInSec = 0.8f,
                fadeOutSec = 0.5f,
                sfxName = "STORY_REVEAL",
                dialogue = listOf(
                    hero(
                        "Five fragments... Five islands.",
                        "पाँच fragments... और पाँच lost islands!",
                        CharacterExpression.SURPRISED
                    ),
                    hero(
                        "Someone has to bring them back.",
                        "किसी को तो इन्हें वापस लाना ही होगा।",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            CutsceneBeat(
                id = "open_5_departure",
                durationSec = 13.0f,
                visualScene = CutsceneVisualScene.EXPLORER_CLIFF_DEPARTURE,
                worldId = WorldId.GREEN_FOREST,
                titleOverlay = "SKYBOUND – THE LOST ISLANDS",
                subtitleOverlay = "WORLD 1: GREEN FOREST • LEVEL 1: THE LOST PATH",
                camStartX = -40f,
                camEndX = 65f,
                camStartZoom = 1.0f,
                camEndZoom = 1.12f,
                explorerX = 0.28f,
                explorerY = 0.72f,
                explorerAnim = PlayerAnimState.WALK,
                fadeInSec = 0.5f,
                fadeOutSec = 0.9f,
                sfxName = "PORTAL_ACTIVATE",
                dialogue = listOf(
                    hero(
                        "My journey starts now!",
                        "मेरी journey अब start होती है!",
                        CharacterExpression.EXCITED
                    )
                )
            )
        )
    )

    private fun worldIntro(
        id: CutsceneId,
        worldId: WorldId,
        title: String,
        subtitle: String,
        theme: MusicTheme,
        line: String,
        spokenHindi: String,
        expression: CharacterExpression,
        galleryId: String,
        storm: Boolean = false
    ) = CutsceneSequence(
        id = id,
        title = title,
        musicTheme = theme,
        worldId = worldId,
        canSkipAfterSec = 0.8f,
        galleryEntryId = galleryId,
        beats = listOf(
            CutsceneBeat(
                id = "${id.name.lowercase()}_arrival",
                durationSec = 7.5f,
                visualScene = CutsceneVisualScene.WORLD_ARRIVAL,
                worldId = worldId,
                titleOverlay = title,
                subtitleOverlay = subtitle,
                camStartX = -65f,
                camEndX = 48f,
                camStartZoom = 1.0f,
                camEndZoom = 1.10f,
                explorerX = 0.25f,
                explorerY = 0.73f,
                explorerAnim = PlayerAnimState.WALK,
                showStormOverlay = storm,
                sfxName = "STORY_REVEAL",
                dialogue = listOf(hero(line, spokenHindi, expression))
            )
        )
    )

    private fun levelMoment(
        id: CutsceneId,
        worldId: WorldId,
        theme: MusicTheme,
        title: String,
        spotlight: String,
        line: String,
        spokenHindi: String,
        expression: CharacterExpression = CharacterExpression.SURPRISED,
        storm: Boolean = false
    ) = CutsceneSequence(
        id = id,
        title = title,
        musicTheme = theme,
        worldId = worldId,
        isShortMoment = true,
        canSkipAfterSec = 0.35f,
        beats = listOf(
            CutsceneBeat(
                id = "${id.name.lowercase()}_spot",
                durationSec = 4.8f,
                visualScene = CutsceneVisualScene.LEVEL_SPOTLIGHT,
                worldId = worldId,
                subtitleOverlay = title,
                camStartX = -32f,
                camEndX = 36f,
                camStartZoom = 1.0f,
                camEndZoom = 1.08f,
                explorerX = 0.26f,
                explorerY = 0.73f,
                explorerAnim = if (expression == CharacterExpression.EXCITED) PlayerAnimState.VICTORY else PlayerAnimState.IDLE,
                showStormOverlay = storm,
                spotlightKind = spotlight,
                sfxName = "MAGIC_ENERGY",
                dialogue = listOf(hero(line, spokenHindi, expression))
            )
        )
    )

    private fun storyChapter(
        id: CutsceneId,
        worldId: WorldId,
        theme: MusicTheme,
        scene: CutsceneVisualScene,
        title: String,
        subtitle: String,
        dialogue: List<DialogueLine>,
        spotlight: String = "",
        storm: Boolean = false,
        durationSec: Float = 8.5f
    ) = CutsceneSequence(
        id = id,
        title = title,
        musicTheme = theme,
        worldId = worldId,
        isShortMoment = true,
        canSkipAfterSec = 0.5f,
        beats = listOf(
            CutsceneBeat(
                id = "${id.name.lowercase()}_chapter",
                durationSec = durationSec,
                visualScene = scene,
                worldId = worldId,
                titleOverlay = title,
                subtitleOverlay = subtitle,
                camStartX = -40f,
                camEndX = 44f,
                camStartZoom = 1.0f,
                camEndZoom = 1.12f,
                explorerX = 0.27f,
                explorerY = 0.74f,
                explorerAnim = PlayerAnimState.IDLE,
                showStormOverlay = storm,
                spotlightKind = spotlight,
                sfxName = "STORY_REVEAL",
                dialogue = dialogue
            )
        )
    )

    private fun fragmentSequence(
        id: CutsceneId,
        worldId: WorldId,
        theme: MusicTheme,
        fragmentCount: Int,
        line: String,
        spokenHindi: String,
        bannerTitle: String,
        bannerSubtitle: String,
        galleryId: String
    ) = CutsceneSequence(
        id = id,
        title = bannerSubtitle,
        musicTheme = theme,
        worldId = worldId,
        canSkipAfterSec = 0.8f,
        galleryEntryId = galleryId,
        completeBannerTitle = bannerTitle,
        completeBannerSubtitle = bannerSubtitle,
        beats = listOf(
            CutsceneBeat(
                id = "${id.name.lowercase()}_recover",
                durationSec = 7.2f,
                visualScene = CutsceneVisualScene.CRYSTAL_RECOVERY,
                worldId = worldId,
                titleOverlay = bannerTitle,
                subtitleOverlay = bannerSubtitle,
                camStartZoom = 1.0f,
                camEndZoom = 1.16f,
                explorerX = 0.50f,
                explorerY = 0.75f,
                explorerAnim = PlayerAnimState.VICTORY,
                showCrystalCount = fragmentCount,
                sfxName = "CRYSTAL_FRAGMENT",
                dialogue = listOf(hero(line, spokenHindi, CharacterExpression.HAPPY))
            )
        )
    )

    val finalEndingSequence: CutsceneSequence = CutsceneSequence(
        id = CutsceneId.FINAL_ENDING,
        title = "The Sky Crystal Restored",
        musicTheme = MusicTheme.ENDING,
        worldId = WorldId.SKY_KINGDOM,
        canSkipAfterSec = 1.8f,
        galleryEntryId = "gallery_ending",
        completeBannerTitle = "THE SKY CRYSTAL HAS BEEN RESTORED",
        completeBannerSubtitle = "SKYBOUND – THE LOST ISLANDS • THE END",
        beats = listOf(
            CutsceneBeat(
                id = "ending_1_place_shards",
                durationSec = 10.5f,
                visualScene = CutsceneVisualScene.SKY_CRYSTAL_TEMPLE,
                worldId = WorldId.SKY_KINGDOM,
                titleOverlay = "All Five Fragments United",
                camStartZoom = 1.0f,
                camEndZoom = 1.16f,
                explorerX = 0.50f,
                explorerY = 0.76f,
                explorerAnim = PlayerAnimState.INTERACT,
                showCrystalCount = 5,
                fadeInSec = 0.9f,
                fadeOutSec = 0.5f,
                sfxName = "MAGIC_ENERGY",
                dialogue = listOf(
                    narrator(
                        "The five shattered fragments rise toward the ancient altar... and awaken as one!",
                        "पाँचों fragments ऊपर ancient altar की तरफ उठते हैं... और फिर से एक होकर shine करने लगते हैं!"
                    )
                )
            ),
            CutsceneBeat(
                id = "ending_2_restore",
                durationSec = 13.0f,
                visualScene = CutsceneVisualScene.FINAL_RESTORATION,
                worldId = WorldId.SKY_KINGDOM,
                titleOverlay = "THE SKY CRYSTAL HAS BEEN RESTORED",
                subtitleOverlay = "The Hollow Wind fades from the sky...",
                camStartZoom = 0.96f,
                camEndZoom = 1.08f,
                explorerX = 0.50f,
                explorerY = 0.78f,
                explorerAnim = PlayerAnimState.VICTORY,
                showCrystalCount = 5,
                fadeInSec = 0.4f,
                fadeOutSec = 0.6f,
                sfxName = "CRYSTAL_FRAGMENT",
                dialogue = listOf(
                    narrator(
                        "A wave of golden light restores Green Forest, calms Frozen Kingdom, illuminates Lost Desert, awakens Crystal Caves, and crowns Sky Kingdom.",
                        "एक golden light की wave पूरे Green Forest को restore कर देती है, Frozen Kingdom का storm शांत करती है, Lost Desert और Crystal Caves को चमकाती है, और Sky Kingdom को फिर से ज़िंदा कर देती है।"
                    )
                )
            ),
            CutsceneBeat(
                id = "ending_3_final_line",
                durationSec = 11.5f,
                visualScene = CutsceneVisualScene.FINAL_RESTORATION,
                worldId = WorldId.SKY_KINGDOM,
                titleOverlay = "SKYBOUND – THE LOST ISLANDS",
                subtitleOverlay = "THE END",
                camStartZoom = 1.02f,
                camEndZoom = 1.14f,
                explorerX = 0.50f,
                explorerY = 0.78f,
                explorerAnim = PlayerAnimState.VICTORY,
                showCrystalCount = 5,
                fadeInSec = 0.4f,
                fadeOutSec = 1.0f,
                sfxName = "STORY_REVEAL",
                dialogue = listOf(
                    hero(
                        "I thought I was just exploring the lost islands... But I was bringing an entire world back home.",
                        "मैंने सोचा था मैं बस lost islands explore कर रहा हूँ... लेकिन मैंने तो पूरी world को वापस जोड़ दिया!",
                        CharacterExpression.HAPPY
                    )
                )
            )
        )
    )

    private val sequenceMap: Map<CutsceneId, CutsceneSequence> by lazy {
        listOf(
            openingSequence,

            // World 1: Green Forest
            worldIntro(
                CutsceneId.WORLD_1_INTRO, WorldId.GREEN_FOREST,
                "WORLD 1: GREEN FOREST", "A fading paradise above the clouds",
                MusicTheme.GREEN_FOREST,
                "This place is beautiful... But something is terribly wrong.",
                "यह place कितनी beautiful है... लेकिन यहाँ कुछ बहुत गड़बड़ लग रहा है।",
                CharacterExpression.WORRIED, "gallery_world_1"
            ),
            levelMoment(
                CutsceneId.WORLD_1_LEVEL_1, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                "Level 1: The Lost Path", "ruins",
                "That old map says the fragment is somewhere beyond these ruins.",
                "उस पुराने map के हिसाब से fragment इन ruins के आगे कहीं है।",
                CharacterExpression.DETERMINED
            ),
            levelMoment(
                CutsceneId.WORLD_1_LEVEL_2, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                "Mysterious Forest Creature", "creature",
                "Whoa! A glowing forest creature! Looks like it's guarding the trail.",
                "ओह! एक glowing forest creature! लगता है यह इस रास्ते को guard कर रहा है।",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_1_LEVEL_3, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                "Ancient Glowing Symbols", "symbols",
                "These carved runes glow with Sky Crystal energy.",
                "ये ancient symbols Sky Crystal की energy से glow कर रहे हैं।",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_1_LEVEL_4, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                "The Broken Bridge", "bridge",
                "The bridge collapsed... There must be a hidden route higher up!",
                "bridge टूट चुका है... ऊपर जरूर कोई secret रास्ता होगा!",
                CharacterExpression.DETERMINED
            ),
            levelMoment(
                CutsceneId.WORLD_1_LEVEL_5, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                "The Forest Temple", "temple",
                "There it is — the entrance to the ancient forest temple!",
                "वो रहा — ancient Forest Temple का entrance!",
                CharacterExpression.EXCITED
            ),
            storyChapter(
                CutsceneId.WORLD_1_MID_ACT, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                CutsceneVisualScene.LEVEL_SPOTLIGHT,
                "Whispers of the Canopy", "Level 10 • Deep Inside Green Forest",
                spotlight = "symbols",
                dialogue = listOf(
                    narrator(
                        "Halfway through the forest, ancient roots hum softly around a forgotten lantern stone.",
                        "forest के बीच रास्ते में पुराने पेड़ों की roots एक glowing stone के चारों तरफ softly hum कर रही हैं।"
                    ),
                    hero(
                        "The trees remember the Sky Crystal... They're pointing me higher!",
                        "ये पेड़ आज भी Sky Crystal को याद रखते हैं... और मुझे आगे का रास्ता दिखा रहे हैं!",
                        CharacterExpression.SURPRISED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_1_DEEP_LORE, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                CutsceneVisualScene.ANCIENT_MURAL_REVEAL,
                "The First Oath", "Level 14 • Shrine of Roots",
                dialogue = listOf(
                    guardian(
                        SpeakerRole.FOREST_GUARDIAN,
                        "Forest Guardian",
                        "Long ago, five keepers swore to guard each island's light until the storm returned.",
                        "बहुत time पहले पाँच keepers ने promise किया था कि जब तक storm वापस आए, वे हर island की light बचाए रखेंगे।"
                    ),
                    hero(
                        "Then I won't let their promise fade away.",
                        "तो फिर मैं उनका यह promise कभी बेकार नहीं जाने दूँगा।",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_1_CLIMAX, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST,
                CutsceneVisualScene.WORLD_ARRIVAL,
                "The Heart of the Grove", "Level 18 • Before the Guardian",
                durationSec = 7.5f,
                dialogue = listOf(
                    hero(
                        "I can feel the first fragment pulsing just ahead... Time to face the guardian!",
                        "मुझे आगे पहले fragment की energy साफ feel हो रही है... अब Forest Guardian से मिलने का time आ गया!",
                        CharacterExpression.EXCITED
                    )
                )
            ),
            CutsceneSequence(
                id = CutsceneId.WORLD_1_GUARDIAN,
                title = "The Forest Guardian",
                musicTheme = MusicTheme.GREEN_FOREST,
                worldId = WorldId.GREEN_FOREST,
                canSkipAfterSec = 0.7f,
                galleryEntryId = "gallery_world_1",
                beats = listOf(
                    CutsceneBeat(
                        id = "w1_guardian_meet",
                        durationSec = 9.5f,
                        visualScene = CutsceneVisualScene.GUARDIAN_CONFRONTATION,
                        worldId = WorldId.GREEN_FOREST,
                        titleOverlay = "The Forest Guardian",
                        camStartZoom = 1.0f,
                        camEndZoom = 1.12f,
                        explorerX = 0.28f,
                        explorerY = 0.74f,
                        explorerAnim = PlayerAnimState.IDLE,
                        sfxName = "STORY_REVEAL",
                        dialogue = listOf(
                            guardian(
                                SpeakerRole.FOREST_GUARDIAN,
                                "Forest Guardian",
                                "Why have you come to this forgotten forest?",
                                "तुम इस forgotten forest में क्यों आए हो?"
                            ),
                            hero(
                                "I want to restore the islands. The world needs the Sky Crystal.",
                                "मैं इन islands को restore करना चाहता हूँ। पूरी world को Sky Crystal की जरूरत है।",
                                CharacterExpression.DETERMINED
                            )
                        )
                    )
                )
            ),
            fragmentSequence(
                CutsceneId.WORLD_1_FRAGMENT, WorldId.GREEN_FOREST, MusicTheme.GREEN_FOREST, 1,
                "One fragment recovered. Four more to go.",
                "एक fragment मिल गया! अभी चार और बाकी हैं।",
                "WORLD 1 COMPLETE", "GREEN FOREST RESTORED", "gallery_world_1"
            ),

            // World 2: Frozen Kingdom
            worldIntro(
                CutsceneId.WORLD_2_INTRO, WorldId.FROZEN_KINGDOM,
                "WORLD 2: FROZEN KINGDOM", "Trapped in endless winter storms",
                MusicTheme.FROZEN_KINGDOM,
                "The cold here is unlike anything I've ever seen.",
                "यहाँ कितनी ज़्यादा ठंड है... मैंने ऐसा पहले कभी नहीं देखा!",
                CharacterExpression.WORRIED, "gallery_world_2", storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_2_LEVEL_1, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                "The Frozen Edge", "ice_castle",
                "That frozen castle towers over the entire valley.",
                "वो frozen castle पूरी valley के ऊपर खड़ा है।",
                CharacterExpression.SURPRISED, storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_2_LEVEL_2, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                "Glacial Footing", "ice",
                "Watch out! These ice ledges are super slippery!",
                "ध्यान से! ये ice ledges बहुत slippery हैं!",
                CharacterExpression.WORRIED
            ),
            levelMoment(
                CutsceneId.WORLD_2_LEVEL_3, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                "Frozen Ruins", "symbols",
                "Even ancient banners are sealed solid inside the frost.",
                "ये पुराने banners भी बर्फ के अंदर पूरी तरह freeze हो गए हैं।",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_2_LEVEL_4, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                "Hidden Ice Passage", "bridge",
                "A secret frozen passage winds beneath the glaciers!",
                "इन glaciers के नीचे एक secret ice रास्ता जाता है!",
                CharacterExpression.EXCITED
            ),
            levelMoment(
                CutsceneId.WORLD_2_LEVEL_5, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                "The Ice Temple", "temple",
                "The Frost Shard must be resting right inside this temple.",
                "Frost Shard जरूर इसी temple के अंदर होगा।",
                CharacterExpression.DETERMINED
            ),
            storyChapter(
                CutsceneId.WORLD_2_MID_ACT, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                CutsceneVisualScene.LEVEL_SPOTLIGHT,
                "Bells Beneath the Snow", "Level 10 • Midpoint of the Glacier",
                spotlight = "ice_castle", storm = true,
                dialogue = listOf(
                    narrator(
                        "Deep under the howling wind, frozen watchtower bells begin to ring all by themselves.",
                        "तेज़ snow storm के बीच बर्फ में दबे watchtower की bells अचानक अपने आप बजने लगती हैं।"
                    ),
                    hero(
                        "They're waking up! The shard must be close to the summit!",
                        "ये bells फिर से जाग रही हैं! Frost Shard जरूर ऊपर summit के पास है!",
                        CharacterExpression.EXCITED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_2_DEEP_LORE, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                CutsceneVisualScene.ANCIENT_MURAL_REVEAL,
                "The Frozen Diary", "Level 14 • Echoes of Winter",
                storm = true,
                dialogue = listOf(
                    guardian(
                        SpeakerRole.FROZEN_GUARDIAN,
                        "Frozen Guardian",
                        "This kingdom wasn't always ice. When the Sky Crystal broke, summer froze in a single breath.",
                        "यह kingdom हमेशा से बर्फ का नहीं था। जिस दिन Sky Crystal टूटा, एक ही पल में पूरा summer freeze हो गया।"
                    ),
                    hero(
                        "Once I bring the fragments together, warmth will return here too.",
                        "जब मैं सारे fragments जोड़ दूँगा, तो यहाँ भी फिर से warmth और धूप लौट आएगी।",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_2_CLIMAX, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM,
                CutsceneVisualScene.WORLD_ARRIVAL,
                "Eye of the Blizzard", "Level 18 • Summit Approach",
                storm = true, durationSec = 7.5f,
                dialogue = listOf(
                    hero(
                        "The storm is strongest right here... Just two more stages to the Ice Citadel!",
                        "यहाँ snow storm सबसे तेज़ है... बस दो stages और, फिर Ice Citadel सामने होगा!",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            CutsceneSequence(
                id = CutsceneId.WORLD_2_GUARDIAN,
                title = "The Frozen Guardian",
                musicTheme = MusicTheme.FROZEN_KINGDOM,
                worldId = WorldId.FROZEN_KINGDOM,
                canSkipAfterSec = 0.7f,
                galleryEntryId = "gallery_world_2",
                beats = listOf(
                    CutsceneBeat(
                        id = "w2_guardian",
                        durationSec = 8.5f,
                        visualScene = CutsceneVisualScene.GUARDIAN_CONFRONTATION,
                        worldId = WorldId.FROZEN_KINGDOM,
                        titleOverlay = "The Frozen Guardian",
                        showStormOverlay = true,
                        sfxName = "HOLLOW_WIND",
                        dialogue = listOf(
                            guardian(
                                SpeakerRole.FROZEN_GUARDIAN,
                                "Frozen Guardian",
                                "The blizzard spares no traveler. Turn back!",
                                "यह snow storm किसी traveler को नहीं छोड़ता। वापस लौट जाओ!"
                            ),
                            hero(
                                "Not until the Frozen Kingdom sees the sun again!",
                                "तब तक नहीं, जब तक Frozen Kingdom में फिर से धूप नहीं आती!",
                                CharacterExpression.DETERMINED
                            )
                        )
                    )
                )
            ),
            fragmentSequence(
                CutsceneId.WORLD_2_FRAGMENT, WorldId.FROZEN_KINGDOM, MusicTheme.FROZEN_KINGDOM, 2,
                "Another fragment... The islands are waiting.",
                "एक और fragment मिल गया... सारे islands wait कर रहे हैं।",
                "WORLD 2 COMPLETE", "FROZEN KINGDOM RESTORED", "gallery_world_2"
            ),

            // World 3: Lost Desert
            worldIntro(
                CutsceneId.WORLD_3_INTRO, WorldId.LOST_DESERT,
                "WORLD 3: LOST DESERT", "Forgotten temples beneath golden sand",
                MusicTheme.LOST_DESERT,
                "This place has been forgotten for centuries. But the map led me here for a reason.",
                "यह place सदियों से खोया हुआ था। लेकिन मेरा map मुझे किसी reason से यहाँ लाया है।",
                CharacterExpression.DETERMINED, "gallery_world_3"
            ),
            levelMoment(
                CutsceneId.WORLD_3_LEVEL_1, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                "Golden Dunes", "ruins",
                "Enormous ancient temples rise right out of the dunes!",
                "इन golden dunes के बीच कितने बड़े ancient temples हैं!",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_3_LEVEL_2, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                "Temple Mechanisms", "symbols",
                "These switches open chambers hidden for a thousand years.",
                "ये switches उन secret rooms को खोलते हैं जो हजार साल से बंद थे।",
                CharacterExpression.EXCITED
            ),
            levelMoment(
                CutsceneId.WORLD_3_LEVEL_3, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                "Ancient Inscriptions", "symbols",
                "Strange carvings... They mention a storm called the Hollow Wind.",
                "अजीब carvings हैं... इनमें Hollow Wind नाम के storm की बात लिखी है।",
                CharacterExpression.WORRIED
            ),
            levelMoment(
                CutsceneId.WORLD_3_LEVEL_4, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                "Underground Temple", "temple",
                "A stairway plunges straight beneath the desert floor.",
                "ये सीढ़ियाँ सीधे desert के नीचे underground temple तक जाती हैं।",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_3_LEVEL_5, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                "The History Mural", "mural",
                "That painted wall shows the Sky Crystal before it shattered!",
                "इस wall painting में Sky Crystal के shatter होने से पहले की story है!",
                CharacterExpression.EXCITED
            ),
            storyChapter(
                CutsceneId.WORLD_3_MID_ACT, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                CutsceneVisualScene.LEVEL_SPOTLIGHT,
                "Mirage of the Old Sky", "Level 10 • Heart of the Dunes",
                spotlight = "ruins",
                dialogue = listOf(
                    narrator(
                        "Above the golden sands, shimmering light briefly paints a memory of all five islands flying as one.",
                        "golden sand के ऊपर एक shimmering light थोड़ी देर के लिए पाँचों islands को एक साथ उड़ते हुए दिखाती है।"
                    ),
                    hero(
                        "So that's what the world looked like before the Hollow Wind struck...",
                        "तो Hollow Wind के आने से पहले हमारी world ऐसी दिखती थी...",
                        CharacterExpression.SURPRISED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_3_DEEP_LORE, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                CutsceneVisualScene.ANCIENT_MURAL_REVEAL,
                "Voice of the Sands", "Level 14 • Forgotten Archive",
                dialogue = listOf(
                    guardian(
                        SpeakerRole.DESERT_GUARDIAN,
                        "Desert Guardian",
                        "Traveler, only courage binds what darkness tore apart. Read the mural with open eyes.",
                        "traveler, जो चीज़ darkness ने तोड़ दी है उसे सिर्फ courage ही फिर से जोड़ सकता है। आगे का mural ध्यान से देखना।"
                    ),
                    hero(
                        "I'm ready to learn the whole truth.",
                        "मैं पूरा truth जानने के लिए ready हूँ।",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_3_CLIMAX, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT,
                CutsceneVisualScene.WORLD_ARRIVAL,
                "Gates of the Sun Vault", "Level 18 • Final Dunes",
                durationSec = 7.5f,
                dialogue = listOf(
                    hero(
                        "The Sun Vault glows ahead. The third fragment and the ancient secret are right inside!",
                        "Sun Vault सामने glow कर रहा है। तीसरा fragment और सबसे बड़ा secret अंदर ही हैं!",
                        CharacterExpression.EXCITED
                    )
                )
            ),
            CutsceneSequence(
                id = CutsceneId.WORLD_3_MURAL,
                title = "The Secret of the Sky Crystal",
                musicTheme = MusicTheme.LOST_DESERT,
                worldId = WorldId.LOST_DESERT,
                canSkipAfterSec = 0.8f,
                galleryEntryId = "gallery_world_3",
                beats = listOf(
                    CutsceneBeat(
                        id = "w3_mural_reveal",
                        durationSec = 10.0f,
                        visualScene = CutsceneVisualScene.ANCIENT_MURAL_REVEAL,
                        worldId = WorldId.LOST_DESERT,
                        titleOverlay = "The Ancient Mural",
                        camStartZoom = 0.98f,
                        camEndZoom = 1.15f,
                        explorerX = 0.25f,
                        explorerY = 0.76f,
                        explorerAnim = PlayerAnimState.IDLE,
                        sfxName = "STORY_REVEAL",
                        dialogue = listOf(
                            narrator(
                                "The mural reveals that the Hollow Wind was once sealed away by the Sky Crystal.",
                                "यह ancient wall mural बताता है कि Hollow Wind को कभी Sky Crystal की power ने seal करके रखा था।"
                            ),
                            hero(
                                "Wait... The crystal wasn't just protecting the islands. It was keeping something else sealed away.",
                                "एक minute... Sky Crystal सिर्फ islands को protect नहीं कर रहा था। वो किसी खतरनाक power को भी बंद रखे हुए था!",
                                CharacterExpression.SURPRISED
                            )
                        )
                    )
                )
            ),
            fragmentSequence(
                CutsceneId.WORLD_3_FRAGMENT, WorldId.LOST_DESERT, MusicTheme.LOST_DESERT, 3,
                "Three shards found. Now I know what we're truly facing.",
                "तीन fragments मिल गए। अब मुझे असली secret समझ आ गया है।",
                "WORLD 3 COMPLETE", "THE SECRET REVEALED", "gallery_world_3"
            ),

            // World 4: Crystal Caves
            worldIntro(
                CutsceneId.WORLD_4_INTRO, WorldId.CRYSTAL_CAVES,
                "WORLD 4: CRYSTAL CAVES", "Deep tunnels humming with ancient light",
                MusicTheme.CRYSTAL_CAVES,
                "These caves... They're filled with the same energy as the Sky Crystal.",
                "ये caves... इनमें तो बिल्कुल Sky Crystal जैसी ही energy भरी है।",
                CharacterExpression.SURPRISED, "gallery_world_4"
            ),
            levelMoment(
                CutsceneId.WORLD_4_LEVEL_1, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                "Echoing Caverns", "symbols",
                "Every crystal down here answers to my backpack's map!",
                "यहाँ का हर crystal मेरे map की light के साथ glow कर रहा है!",
                CharacterExpression.EXCITED
            ),
            levelMoment(
                CutsceneId.WORLD_4_LEVEL_2, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                "Shifting Light", "symbols",
                "The crystal platforms fade in and out with the cave's pulse.",
                "ये crystal platforms cave की energy के साथ appear और fade होते हैं।",
                CharacterExpression.DETERMINED
            ),
            levelMoment(
                CutsceneId.WORLD_4_LEVEL_3, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                "Crystal Mechanisms", "ruins",
                "Ancient builders powered these caverns like clockwork.",
                "पुराने builders ने इन caves को किसी magical machine की तरह बनाया था।",
                CharacterExpression.SURPRISED
            ),
            levelMoment(
                CutsceneId.WORLD_4_LEVEL_4, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                "The Hidden Chamber", "temple",
                "A silent sanctum hidden behind the glowing veil!",
                "इस glowing light के पीछे एक secret chamber छुपा हुआ है!",
                CharacterExpression.EXCITED
            ),
            levelMoment(
                CutsceneId.WORLD_4_LEVEL_5, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                "Gateway to the Sky", "portal",
                "That dormant portal points straight up toward the Sky Kingdom!",
                "वो ancient portal सीधे Sky Kingdom की तरफ जाता है!",
                CharacterExpression.EXCITED
            ),
            storyChapter(
                CutsceneId.WORLD_4_MID_ACT, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                CutsceneVisualScene.LEVEL_SPOTLIGHT,
                "The Singing Caverns", "Level 10 • Crystal Depths",
                spotlight = "symbols",
                dialogue = listOf(
                    narrator(
                        "Every step makes the crystal walls chime like a quiet melody remembering the sky.",
                        "हर कदम पर ये crystal walls किसी प्यारी melody की तरह chime करती हैं, जैसे sky को याद कर रही हों।"
                    ),
                    hero(
                        "These three shards in my pack are answering the cave's song!",
                        "मेरे bag में रखे तीनों shards इस cave के song का जवाब दे रहे हैं!",
                        CharacterExpression.HAPPY
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_4_DEEP_LORE, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                CutsceneVisualScene.PORTAL_ACTIVATION,
                "Keeper of the Gate", "Level 14 • Resonance Core",
                dialogue = listOf(
                    guardian(
                        SpeakerRole.CRYSTAL_GUARDIAN,
                        "Crystal Guardian",
                        "Four shards awaken the bridge to the clouds. Beyond that gate waits the storm's own master.",
                        "चार shards clouds तक जाने वाला bridge खोल देंगे। लेकिन उस gate के उस पार storm का असली master wait कर रहा है।"
                    ),
                    hero(
                        "I've come too far to turn back now.",
                        "मैं इतनी दूर आ चुका हूँ, अब पीछे हटने का सवाल ही नहीं।",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_4_CLIMAX, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES,
                CutsceneVisualScene.PORTAL_ACTIVATION,
                "Power Rising", "Level 18 • Portal Threshold",
                durationSec = 7.5f,
                dialogue = listOf(
                    hero(
                        "The portal ring is spinning faster! One more push and I'll reach the Sky Kingdom!",
                        "portal ring और तेज़ घूमने लगा है! बस थोड़ा और, फिर मैं Sky Kingdom पहुँच जाऊँगा!",
                        CharacterExpression.EXCITED
                    )
                )
            ),
            CutsceneSequence(
                id = CutsceneId.WORLD_4_PORTAL,
                title = "Portal to Sky Kingdom",
                musicTheme = MusicTheme.CRYSTAL_CAVES,
                worldId = WorldId.CRYSTAL_CAVES,
                canSkipAfterSec = 0.8f,
                galleryEntryId = "gallery_world_4",
                beats = listOf(
                    CutsceneBeat(
                        id = "w4_portal_open",
                        durationSec = 9.0f,
                        visualScene = CutsceneVisualScene.PORTAL_ACTIVATION,
                        worldId = WorldId.CRYSTAL_CAVES,
                        titleOverlay = "The Portal Awakens",
                        camStartZoom = 0.98f,
                        camEndZoom = 1.15f,
                        explorerX = 0.25f,
                        explorerY = 0.74f,
                        explorerAnim = PlayerAnimState.IDLE,
                        sfxName = "PORTAL_ACTIVATE",
                        dialogue = listOf(
                            narrator(
                                "Crystal energy surges through the ancient ring, revealing the shining towers of the Sky Kingdom.",
                                "crystal energy उस ancient portal से flow करती है, और सामने Sky Kingdom के चमकते towers नज़र आने लगते हैं।"
                            ),
                            hero(
                                "The final fragment is there... It's time to finish this.",
                                "final fragment वहीं पर है... अब इसे finish करने का time आ गया है।",
                                CharacterExpression.DETERMINED
                            )
                        )
                    )
                )
            ),
            fragmentSequence(
                CutsceneId.WORLD_4_FRAGMENT, WorldId.CRYSTAL_CAVES, MusicTheme.CRYSTAL_CAVES, 4,
                "Four fragments recovered. The portal to Sky Kingdom is open!",
                "चार fragments मिल गए! Sky Kingdom का portal अब open है!",
                "WORLD 4 COMPLETE", "THE FINAL ISLAND AWAITS", "gallery_world_4"
            ),

            // World 5: Sky Kingdom
            worldIntro(
                CutsceneId.WORLD_5_INTRO, WorldId.SKY_KINGDOM,
                "WORLD 5: SKY KINGDOM", "The original home of the Sky Crystal",
                MusicTheme.SKY_KINGDOM,
                "This is where everything began.",
                "यही वो place है जहाँ से सब कुछ start हुआ था।",
                CharacterExpression.SURPRISED, "gallery_world_5", storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_5_LEVEL_1, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                "Golden Clouds", "ice_castle",
                "Abandoned spires drift silently through the golden storm.",
                "इस golden storm के बीच ये ancient towers हवा में तैर रहे हैं।",
                CharacterExpression.WORRIED, storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_5_LEVEL_2, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                "The Ancient Sky Temple", "temple",
                "The Sky Temple stands just ahead — surrounded by lightning!",
                "Sky Temple बिल्कुल सामने है — चारों तरफ lightning चमक रही है!",
                CharacterExpression.DETERMINED, storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_5_LEVEL_3, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                "The Final Chamber", "symbols",
                "I can feel the fifth fragment pulsing ahead!",
                "मुझे आगे पाँचवें fragment की energy feel हो रही है!",
                CharacterExpression.EXCITED, storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_5_LEVEL_4, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                "The Hollow Wind Rises", "storm",
                "The wind is fighting back... Hold on!",
                "Hollow Wind हमें रोकना चाहता है... संभल कर रहना!",
                CharacterExpression.WORRIED, storm = true
            ),
            levelMoment(
                CutsceneId.WORLD_5_LEVEL_5, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                "The Final Challenge", "temple",
                "Just beyond these gates waits the Sky Warden.",
                "इन gates के ठीक आगे Sky Warden हमारा wait कर रहा है।",
                CharacterExpression.DETERMINED, storm = true
            ),
            storyChapter(
                CutsceneId.WORLD_5_MID_ACT, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                CutsceneVisualScene.LEVEL_SPOTLIGHT,
                "Shattered Crowns", "Level 10 • Sky Kingdom Bridge",
                spotlight = "temple", storm = true,
                dialogue = listOf(
                    narrator(
                        "Halfway across the floating citadel, golden bridges gleam weakly beneath dark storm clouds.",
                        "इस floating citadel के बीच, dark clouds के नीचे golden bridges हल्के-हल्के चमक रहे हैं।"
                    ),
                    hero(
                        "All the islands are watching... I can almost hear them cheering me on.",
                        "सारे islands मुझे देख रहे हैं... ऐसा लग रहा है जैसे वे मेरा हौसला बढ़ा रहे हों।",
                        CharacterExpression.HAPPY
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_5_DEEP_LORE, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                CutsceneVisualScene.SKY_CRYSTAL_TEMPLE,
                "Memory of Harmony", "Level 14 • Altar Steps",
                storm = true,
                dialogue = listOf(
                    guardian(
                        SpeakerRole.SKY_WARDEN,
                        "Sky Warden",
                        "Why fight a storm older than kingdoms? Let the islands drift apart in silence!",
                        "एक ऐसे storm से क्यों लड़ते हो जो इन kingdoms से भी पुराना है? इन islands को चुपचाप अलग रहने दो!"
                    ),
                    hero(
                        "Because no island was meant to be alone. I'm restoring every single one!",
                        "क्योंकि कोई island अकेले रहने के लिए नहीं बना। मैं हर एक को फिर से जोड़ दूँगा!",
                        CharacterExpression.DETERMINED
                    )
                )
            ),
            storyChapter(
                CutsceneId.WORLD_5_CLIMAX, WorldId.SKY_KINGDOM, MusicTheme.SKY_KINGDOM,
                CutsceneVisualScene.HOLLOW_WIND_DISASTER,
                "The Final Ascent", "Level 18 • Storm's Edge",
                storm = true, durationSec = 7.5f,
                dialogue = listOf(
                    narrator(
                        "Lightning splits the heavens as the Explorer climbs the final stairs toward the Sky Crystal altar.",
                        "आसमान में बिजली चमकती है और Explorer आखिरी सीढ़ियाँ चढ़कर Sky Crystal altar की तरफ बढ़ता है।"
                    ),
                    hero(
                        "This is it... For all five islands!",
                        "अब आखिरी मुकाबला है... पाँचों islands के लिए!",
                        CharacterExpression.EXCITED
                    )
                )
            ),
            CutsceneSequence(
                id = CutsceneId.WORLD_5_FINALE_INTRO,
                title = "The Final Restoration",
                musicTheme = MusicTheme.SKY_KINGDOM,
                worldId = WorldId.SKY_KINGDOM,
                canSkipAfterSec = 0.8f,
                galleryEntryId = "gallery_world_5",
                beats = listOf(
                    CutsceneBeat(
                        id = "w5_warden",
                        durationSec = 9.5f,
                        visualScene = CutsceneVisualScene.GUARDIAN_CONFRONTATION,
                        worldId = WorldId.SKY_KINGDOM,
                        titleOverlay = "THE SKY WARDEN",
                        subtitleOverlay = "The Final Fragment Awaits",
                        showStormOverlay = true,
                        camStartZoom = 0.96f,
                        camEndZoom = 1.14f,
                        explorerX = 0.25f,
                        explorerY = 0.74f,
                        explorerAnim = PlayerAnimState.IDLE,
                        sfxName = "HOLLOW_WIND",
                        dialogue = listOf(
                            guardian(
                                SpeakerRole.SKY_WARDEN,
                                "Sky Warden",
                                "The Hollow Wind claimed this throne. You shall not restore the Crystal!",
                                "Hollow Wind ने इस throne पर कब्ज़ा कर लिया है। तुम Sky Crystal को वापस नहीं जोड़ सकते!"
                            ),
                            hero(
                                "The sky belongs to everyone — let's end this storm!",
                                "यह sky सबका है — चलो इस storm को हमेशा के लिए खत्म करते हैं!",
                                CharacterExpression.DETERMINED
                            )
                        )
                    )
                )
            ),
            finalEndingSequence
        ).associateBy { it.id }
    }

    fun getSequence(id: CutsceneId): CutsceneSequence = sequenceMap[id] ?: openingSequence

    fun worldIntroFor(worldId: WorldId): CutsceneId = when (worldId) {
        WorldId.GREEN_FOREST -> CutsceneId.WORLD_1_INTRO
        WorldId.FROZEN_KINGDOM -> CutsceneId.WORLD_2_INTRO
        WorldId.LOST_DESERT -> CutsceneId.WORLD_3_INTRO
        WorldId.CRYSTAL_CAVES -> CutsceneId.WORLD_4_INTRO
        WorldId.SKY_KINGDOM -> CutsceneId.WORLD_5_INTRO
    }

    fun levelMomentFor(worldId: WorldId, levelNumber: Int): CutsceneId? = when (worldId) {
        WorldId.GREEN_FOREST -> when (levelNumber) {
            1 -> CutsceneId.WORLD_1_LEVEL_1
            2 -> CutsceneId.WORLD_1_LEVEL_2
            3 -> CutsceneId.WORLD_1_LEVEL_3
            4 -> CutsceneId.WORLD_1_LEVEL_4
            5 -> CutsceneId.WORLD_1_LEVEL_5
            6, 20 -> CutsceneId.WORLD_1_GUARDIAN
            10 -> CutsceneId.WORLD_1_MID_ACT
            14 -> CutsceneId.WORLD_1_DEEP_LORE
            18 -> CutsceneId.WORLD_1_CLIMAX
            else -> null
        }
        WorldId.FROZEN_KINGDOM -> when (levelNumber) {
            1 -> CutsceneId.WORLD_2_LEVEL_1
            2 -> CutsceneId.WORLD_2_LEVEL_2
            3 -> CutsceneId.WORLD_2_LEVEL_3
            4 -> CutsceneId.WORLD_2_LEVEL_4
            5 -> CutsceneId.WORLD_2_LEVEL_5
            6, 20 -> CutsceneId.WORLD_2_GUARDIAN
            10 -> CutsceneId.WORLD_2_MID_ACT
            14 -> CutsceneId.WORLD_2_DEEP_LORE
            18 -> CutsceneId.WORLD_2_CLIMAX
            else -> null
        }
        WorldId.LOST_DESERT -> when (levelNumber) {
            1 -> CutsceneId.WORLD_3_LEVEL_1
            2 -> CutsceneId.WORLD_3_LEVEL_2
            3 -> CutsceneId.WORLD_3_LEVEL_3
            4 -> CutsceneId.WORLD_3_LEVEL_4
            5 -> CutsceneId.WORLD_3_LEVEL_5
            6, 20 -> CutsceneId.WORLD_3_MURAL
            10 -> CutsceneId.WORLD_3_MID_ACT
            14 -> CutsceneId.WORLD_3_DEEP_LORE
            18 -> CutsceneId.WORLD_3_CLIMAX
            else -> null
        }
        WorldId.CRYSTAL_CAVES -> when (levelNumber) {
            1 -> CutsceneId.WORLD_4_LEVEL_1
            2 -> CutsceneId.WORLD_4_LEVEL_2
            3 -> CutsceneId.WORLD_4_LEVEL_3
            4 -> CutsceneId.WORLD_4_LEVEL_4
            5 -> CutsceneId.WORLD_4_LEVEL_5
            6, 20 -> CutsceneId.WORLD_4_PORTAL
            10 -> CutsceneId.WORLD_4_MID_ACT
            14 -> CutsceneId.WORLD_4_DEEP_LORE
            18 -> CutsceneId.WORLD_4_CLIMAX
            else -> null
        }
        WorldId.SKY_KINGDOM -> when (levelNumber) {
            1 -> CutsceneId.WORLD_5_LEVEL_1
            2 -> CutsceneId.WORLD_5_LEVEL_2
            3 -> CutsceneId.WORLD_5_LEVEL_3
            4 -> CutsceneId.WORLD_5_LEVEL_4
            5 -> CutsceneId.WORLD_5_LEVEL_5
            6, 20 -> CutsceneId.WORLD_5_FINALE_INTRO
            10 -> CutsceneId.WORLD_5_MID_ACT
            14 -> CutsceneId.WORLD_5_DEEP_LORE
            18 -> CutsceneId.WORLD_5_CLIMAX
            else -> null
        }
    }

    fun fragmentCutsceneFor(worldId: WorldId): CutsceneId? = when (worldId) {
        WorldId.GREEN_FOREST -> CutsceneId.WORLD_1_FRAGMENT
        WorldId.FROZEN_KINGDOM -> CutsceneId.WORLD_2_FRAGMENT
        WorldId.LOST_DESERT -> CutsceneId.WORLD_3_FRAGMENT
        WorldId.CRYSTAL_CAVES -> CutsceneId.WORLD_4_FRAGMENT
        WorldId.SKY_KINGDOM -> null // World 5 goes directly to Final Ending once all 5 shards recovered
    }

    /**
     * Returns all distinct dialogue lines across the entire expanded story in narrative order,
     * used by the offline Story Voice Pack downloader inside Story Gallery.
     */
    fun allDialogueLines(): List<DialogueLine> =
        CutsceneId.entries
            .flatMap { getSequence(it).beats }
            .flatMap { it.dialogue }
            .distinctBy { line ->
                val text = line.spokenHindi.ifBlank { line.text }.trim()
                "${line.speaker.name}|${line.expression.name}|$text"
            }
}
