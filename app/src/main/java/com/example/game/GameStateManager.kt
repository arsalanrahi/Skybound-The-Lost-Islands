package com.example.game

import com.example.model.GameScreenState
import com.example.model.HudSnapshot
import com.example.model.SaveData
import com.example.model.WorldId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameStateManager(initialSave: SaveData) {
    private val _screen = MutableStateFlow(GameScreenState.MAIN_MENU)
    val screen: StateFlow<GameScreenState> = _screen.asStateFlow()

    private val _saveData = MutableStateFlow(initialSave)
    val saveData: StateFlow<SaveData> = _saveData.asStateFlow()

    private val _selectedWorld = MutableStateFlow(WorldId.GREEN_FOREST)
    val selectedWorld: StateFlow<WorldId> = _selectedWorld.asStateFlow()

    private val _selectedLevelNumber = MutableStateFlow(1)
    val selectedLevelNumber: StateFlow<Int> = _selectedLevelNumber.asStateFlow()

    private val _hud = MutableStateFlow(HudSnapshot())
    val hud: StateFlow<HudSnapshot> = _hud.asStateFlow()

    private var previousScreenBeforeSettings: GameScreenState = GameScreenState.MAIN_MENU

    fun setScreen(next: GameScreenState) {
        if (next == GameScreenState.SETTINGS && _screen.value != GameScreenState.SETTINGS) {
            previousScreenBeforeSettings = _screen.value
        }
        _screen.value = next
    }

    fun returnFromSettings() {
        _screen.value = previousScreenBeforeSettings
    }

    fun selectWorld(worldId: WorldId) {
        _selectedWorld.value = worldId
    }

    fun selectLevelNumber(number: Int) {
        _selectedLevelNumber.value = number.coerceIn(1, 20)
    }

    fun updateSave(newSave: SaveData) {
        _saveData.value = newSave
    }

    fun updateHud(snapshot: HudSnapshot) {
        _hud.value = snapshot
    }
}
