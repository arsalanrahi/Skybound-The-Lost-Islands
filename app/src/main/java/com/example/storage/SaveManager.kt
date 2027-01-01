package com.example.storage

import android.content.Context
import com.example.model.ControlLayout
import com.example.model.GameSettings
import com.example.model.GraphicsQuality
import com.example.model.LevelProgress
import com.example.model.SaveData
import com.example.model.StoryProgressData
import org.json.JSONArray
import org.json.JSONObject

class SaveManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): SaveData {
        val raw = prefs.getString(KEY_SAVE_JSON, null) ?: return SaveData()
        return runCatching { parseJson(raw) }.getOrDefault(SaveData())
    }

    fun save(data: SaveData) {
        prefs.edit().putString(KEY_SAVE_JSON, toJson(data)).apply()
    }

    fun reset(): SaveData {
        val fresh = SaveData()
        save(fresh)
        return fresh
    }

    private fun toJson(data: SaveData): String {
        val root = JSONObject()
        root.put("unlockedWorldIndex", data.unlockedWorldIndex)
        root.put("highestUnlockedGlobalLevel", data.highestUnlockedGlobalLevel)
        root.put("totalGems", data.totalGems)
        root.put("totalCoins", data.totalCoins)
        root.put("selectedSkinId", data.selectedSkinId)
        root.put("lastPlayedGlobalLevel", data.lastPlayedGlobalLevel)

        val progressObj = JSONObject()
        data.levelProgress.forEach { (lvl, prog) ->
            val p = JSONObject()
            p.put("completed", prog.completed)
            p.put("stars", prog.stars)
            p.put("bestTime", prog.bestTimeSeconds.toDouble())
            progressObj.put(lvl.toString(), p)
        }
        root.put("levelProgress", progressObj)

        val crystals = JSONArray()
        data.collectedCrystalWorlds.forEach { crystals.put(it) }
        root.put("collectedCrystalWorlds", crystals)

        val skins = JSONArray()
        data.unlockedSkins.forEach { skins.put(it) }
        root.put("unlockedSkins", skins)

        val s = JSONObject()
        s.put("musicVolume", data.settings.musicVolume.toDouble())
        s.put("sfxVolume", data.settings.sfxVolume.toDouble())
        s.put("vibrationEnabled", data.settings.vibrationEnabled)
        s.put("controlOpacity", data.settings.controlOpacity.toDouble())
        s.put("controlLayout", data.settings.controlLayout.name)
        s.put("graphicsQuality", data.settings.graphicsQuality.name)
        root.put("settings", s)

        val st = JSONObject()
        st.put("hasSeenOpening", data.storyProgress.hasSeenOpening)
        st.put("gameCompleted", data.storyProgress.gameCompleted)
        val completedArr = JSONArray()
        data.storyProgress.completedCutscenes.forEach { completedArr.put(it) }
        st.put("completedCutscenes", completedArr)
        val galleryArr = JSONArray()
        data.storyProgress.unlockedGalleryEntries.forEach { galleryArr.put(it) }
        st.put("unlockedGalleryEntries", galleryArr)
        val worldIntrosArr = JSONArray()
        data.storyProgress.seenWorldIntros.forEach { worldIntrosArr.put(it) }
        st.put("seenWorldIntros", worldIntrosArr)
        root.put("storyProgress", st)

        return root.toString()
    }

    private fun parseJson(raw: String): SaveData {
        val root = JSONObject(raw)
        val progressMap = mutableMapOf<Int, LevelProgress>()
        val progressObj = root.optJSONObject("levelProgress")
        if (progressObj != null) {
            val keys = progressObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val lvl = k.toIntOrNull() ?: continue
                val p = progressObj.optJSONObject(k) ?: continue
                progressMap[lvl] = LevelProgress(
                    completed = p.optBoolean("completed", false),
                    stars = p.optInt("stars", 0).coerceIn(0, 3),
                    bestTimeSeconds = p.optDouble("bestTime", 0.0).toFloat()
                )
            }
        }

        val crystals = mutableSetOf<Int>()
        val crystalsArr = root.optJSONArray("collectedCrystalWorlds")
        if (crystalsArr != null) {
            for (i in 0 until crystalsArr.length()) {
                crystals.add(crystalsArr.getInt(i))
            }
        }

        val skins = mutableSetOf("explorer")
        val skinsArr = root.optJSONArray("unlockedSkins")
        if (skinsArr != null) {
            for (i in 0 until skinsArr.length()) {
                skins.add(skinsArr.getString(i))
            }
        }

        val s = root.optJSONObject("settings")
        val settings = if (s != null) {
            GameSettings(
                musicVolume = s.optDouble("musicVolume", 0.7).toFloat().coerceIn(0f, 1f),
                sfxVolume = s.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                vibrationEnabled = s.optBoolean("vibrationEnabled", true),
                controlOpacity = s.optDouble("controlOpacity", 0.82).toFloat().coerceIn(0.3f, 1f),
                controlLayout = runCatching {
                    ControlLayout.valueOf(s.optString("controlLayout", ControlLayout.STANDARD.name))
                }.getOrDefault(ControlLayout.STANDARD),
                graphicsQuality = runCatching {
                    GraphicsQuality.valueOf(s.optString("graphicsQuality", GraphicsQuality.HIGH.name))
                }.getOrDefault(GraphicsQuality.HIGH)
            )
        } else GameSettings()

        val stObj = root.optJSONObject("storyProgress")
        val storyProgress = if (stObj != null) {
            val completedSet = mutableSetOf<String>()
            val cArr = stObj.optJSONArray("completedCutscenes")
            if (cArr != null) {
                for (i in 0 until cArr.length()) completedSet.add(cArr.getString(i))
            }
            val gallerySet = mutableSetOf<String>()
            val gArr = stObj.optJSONArray("unlockedGalleryEntries")
            if (gArr != null) {
                for (i in 0 until gArr.length()) gallerySet.add(gArr.getString(i))
            }
            val introsSet = mutableSetOf<Int>()
            val iArr = stObj.optJSONArray("seenWorldIntros")
            if (iArr != null) {
                for (i in 0 until iArr.length()) introsSet.add(iArr.getInt(i))
            }
            StoryProgressData(
                hasSeenOpening = stObj.optBoolean("hasSeenOpening", false),
                completedCutscenes = completedSet,
                unlockedGalleryEntries = gallerySet,
                seenWorldIntros = introsSet,
                gameCompleted = stObj.optBoolean("gameCompleted", false)
            )
        } else {
            // Preserve legacy players who already progressed past level 1
            val alreadyStarted = progressMap.isNotEmpty() || root.optInt("highestUnlockedGlobalLevel", 1) > 1
            StoryProgressData(hasSeenOpening = alreadyStarted)
        }

        return SaveData(
            unlockedWorldIndex = root.optInt("unlockedWorldIndex", 0).coerceIn(0, 4),
            highestUnlockedGlobalLevel = root.optInt("highestUnlockedGlobalLevel", 1).coerceIn(1, 100),
            totalGems = root.optInt("totalGems", 20).coerceAtLeast(0),
            totalCoins = root.optInt("totalCoins", 0).coerceAtLeast(0),
            levelProgress = progressMap,
            collectedCrystalWorlds = crystals,
            unlockedSkins = skins,
            selectedSkinId = root.optString("selectedSkinId", "explorer"),
            lastPlayedGlobalLevel = root.optInt("lastPlayedGlobalLevel", 1).coerceIn(1, 100),
            settings = settings,
            storyProgress = storyProgress
        )
    }

    companion object {
        private const val PREFS_NAME = "skybound_save_prefs"
        private const val KEY_SAVE_JSON = "save_state_v1"
    }
}
