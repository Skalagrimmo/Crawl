package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.GameEngine
import com.example.engine.LightingManager
import com.example.engine.SaveManager
import com.example.engine.QuestSystem
import com.example.engine.SoundManager
import com.example.engine.SoundType
import com.example.engine.TurnManager
import com.example.engine.WeatherSystem
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.random.Random

enum class GameScreenState {
    MAIN_MENU,
    IN_GAME,
    PAUSED
}

enum class SaveOverlayMode {
    NONE,
    SAVE_SELECT,
    LOAD_SELECT,
    MANUAL_HELP
}

enum class HackingMode {
    BREACH_PROTOCOL, PATTERN_MATCH
}

// Represents the state of our breach protocol & pattern matching hacking puzzles
data class HackingMinigameState(
    val active: Boolean = false,
    val targetDoorPos: Pair<Int, Int>? = null,
    val targetLootPos: Pair<Int, Int>? = null,
    val mode: HackingMode = HackingMode.BREACH_PROTOCOL,
    val matrix: List<List<String>> = emptyList(),
    val sequence: List<String> = emptyList(),
    val bonusSequence: List<String> = emptyList(),
    val buffer: List<String> = emptyList(),
    val maxBuffer: Int = 4,
    val isRowSelection: Boolean = true, // alternates between row and column
    val activeIndex: Int = 0, // row or column index currently allowed to click
    val solved: Boolean = false,
    val bonusSolved: Boolean = false,
    val failed: Boolean = false,
    val selectedCells: Set<Pair<Int, Int>> = emptySet(),
    val terminalTitle: String = "BREACH_PROTOCOL // CYBERDECK BYPASS",
    val logConsole: List<String> = emptyList(),
    val patternTargetSequence: List<String> = emptyList(),
    val patternCommandPool: List<String> = emptyList(),
    val patternUserSequence: List<String> = emptyList(),
    val patternAttemptsLeft: Int = 4,
    val patternMaxAttempts: Int = 4
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveManager = SaveManager(application)
    val soundManager = SoundManager(application)
    private val turnManager = TurnManager()
    val questSystem = QuestSystem()
    val questState: StateFlow<QuestLogState> = questSystem.questState

    private val _gameScreenState = MutableStateFlow(GameScreenState.MAIN_MENU)
    val gameScreenState: StateFlow<GameScreenState> = _gameScreenState.asStateFlow()

    private val _saveOverlayMode = MutableStateFlow(SaveOverlayMode.NONE)
    val saveOverlayMode: StateFlow<SaveOverlayMode> = _saveOverlayMode.asStateFlow()

    private val _slotMetadataMap = MutableStateFlow<Map<Int, SaveSlotMetadata?>>(emptyMap())
    val slotMetadataMap: StateFlow<Map<Int, SaveSlotMetadata?>> = _slotMetadataMap.asStateFlow()

    // --- State Split Flows ---
    private val _playerStats = MutableStateFlow(PlayerStats())
    val playerStats: StateFlow<PlayerStats> = _playerStats.asStateFlow()

    private val _worldState = MutableStateFlow(WorldState())
    val worldState: StateFlow<WorldState> = _worldState.asStateFlow()

    private val _combatState = MutableStateFlow(CombatState())
    val combatState: StateFlow<CombatState> = _combatState.asStateFlow()

    private val _weatherState = MutableStateFlow(WeatherState())
    val weatherState: StateFlow<WeatherState> = _weatherState.asStateFlow()

    private val _hackingState = MutableStateFlow(HackingMinigameState())
    val hackingState: StateFlow<HackingMinigameState> = _hackingState.asStateFlow()

    private val _shopActive = MutableStateFlow(false)
    val shopActive: StateFlow<Boolean> = _shopActive.asStateFlow()

    private val _augmentationActive = MutableStateFlow(false)
    val augmentationActive: StateFlow<Boolean> = _augmentationActive.asStateFlow()

    private val _terminalLogs = MutableStateFlow<List<String>>(emptyList())
    val terminalLogs: StateFlow<List<String>> = _terminalLogs.asStateFlow()

    private val lightingManager = LightingManager()
    private val weatherSystem = WeatherSystem()

    private val _lightMap = MutableStateFlow<Array<FloatArray>>(Array(0) { FloatArray(0) })
    val lightMap: StateFlow<Array<FloatArray>> = _lightMap.asStateFlow()

    private var lightJob: Job? = null
    private var enemyTurnJob: Job? = null

    fun updateLightMapAsync() {
        lightJob?.cancel()
        val currentWorld = _worldState.value
        val nvActive = _playerStats.value.isNightVisionActive
        lightJob = viewModelScope.launch {
            val calculated = withContext(Dispatchers.Default) {
                lightingManager.computeLightMap(currentWorld, nvActive)
            }
            _lightMap.value = calculated
        }
    }

    // --- Private Floor Cache (Lazy Loading) ---
    private val floorCache = mutableMapOf<Int, FloorData>()

    init {
        log("SYS_INIT // Booting sector crawler firmware...")
        log("DECK_SECURE // Cyberdeck online.")
        log("LOCAL_RESONANCE // Clear atmospheric static.")

        questSystem.setLogListener { msg -> log(msg) }

        weatherSystem.addListener { _, newState, _ ->
            _weatherState.value = newState
            log("WEATHER_SHIFT // Grid environment transitioned: ${newState.condition.displayName}")
            log("WEATHER_EFFECTS // Vision Mod: ${newState.condition.visionModifier} | Accuracy Mod: ${(newState.condition.accuracyModifier * 100).toInt()}% | DOT: ${newState.condition.dotDamagePerTurn} HP/turn")
            log("FORECAST // Predictive weather radar indicates next shift: ${newState.forecast.displayName}")
            updateLightMapAsync()
        }

        _weatherState.value = weatherSystem.currentState
        refreshSlotMetadata()
        soundManager.startBgm()
    }

    override fun onCleared() {
        super.onCleared()
        soundManager.release()
    }

    // --- Menu & Save/Load System (Manual Save Only - No Autosaves) ---
    fun refreshSlotMetadata() {
        val map = mutableMapOf<Int, SaveSlotMetadata?>()
        for (slotId in 1..3) {
            map[slotId] = saveManager.getSlotMetadata(slotId)
        }
        _slotMetadataMap.value = map
    }

    fun startNewGame() {
        enemyTurnJob?.cancel()
        questSystem.reset()
        weatherSystem.restoreState(WeatherSystem.generateInitialWeather())
        _weatherState.value = weatherSystem.currentState
        _playerStats.value = PlayerStats()
        _combatState.value = CombatState()
        _hackingState.value = HackingMinigameState()
        _shopActive.value = false
        _augmentationActive.value = false
        floorCache.clear()
        loadFloor(1)
        _gameScreenState.value = GameScreenState.IN_GAME
        log("NEW_CAMPAIGN // Operative deployed to Sector F-1.")
    }

    fun togglePause() {
        if (_gameScreenState.value == GameScreenState.IN_GAME) {
            _gameScreenState.value = GameScreenState.PAUSED
            log("SYS_PAUSE // Operation suspended.")
        } else if (_gameScreenState.value == GameScreenState.PAUSED) {
            _gameScreenState.value = GameScreenState.IN_GAME
            _saveOverlayMode.value = SaveOverlayMode.NONE
            log("SYS_RESUME // Operation resumed.")
        }
    }

    fun openSaveOverlay(mode: SaveOverlayMode) {
        refreshSlotMetadata()
        _saveOverlayMode.value = mode
    }

    fun closeSaveOverlay() {
        _saveOverlayMode.value = SaveOverlayMode.NONE
    }

    fun manualSaveToSlot(slotId: Int) {
        if (_combatState.value.inCombat || _hackingState.value.active) {
            log("SAVE_ERR // Finish the current encounter before saving.")
            return
        }
        val success = saveManager.saveGame(
            slotId = slotId,
            stats = _playerStats.value,
            world = _worldState.value,
            weather = _weatherState.value,
            questData = questSystem.serializeState()
        )
        if (success) {
            refreshSlotMetadata()
            log("MANUAL_SAVE_OK // Operational state written to Room Database Slot #$slotId.")
        } else {
            log("SAVE_ERR // Failed to write state to local memory.")
        }
    }

    fun manualLoadFromSlot(slotId: Int) {
        val saveData = saveManager.loadGame(slotId)
        if (saveData == null) {
            log("LOAD_ERR // No save file found in Slot #$slotId.")
            return
        }

        val worldData = saveData.worldStateData
        val w = worldData.width
        val h = worldData.height
        if (w !in 1..128 || h !in 1..128 || worldData.wallsFlat.size != w * h ||
            worldData.playerX !in 0 until w || worldData.playerY !in 0 until h ||
            worldData.exitPositionX !in 0 until w || worldData.exitPositionY !in 0 until h) {
            log("LOAD_ERR // Invalid map dimensions or coordinates.")
            return
        }
        enemyTurnJob?.cancel()

        val wallsArr = Array(h) { y -> BooleanArray(w) { x -> worldData.wallsFlat.getOrElse(y * w + x) { false } } }
        val expArr = Array(h) { y -> BooleanArray(w) { x -> worldData.exploredFlat.getOrElse(y * w + x) { false } } }
        val roadArr = Array(h) { y -> BooleanArray(w) { x -> worldData.roadFlat.getOrElse(y * w + x) { false } } }
        val waterArr = Array(h) { y -> BooleanArray(w) { x -> worldData.waterFlat.getOrElse(y * w + x) { false } } }

        val zoneEnum = try { ZoneType.valueOf(worldData.zone) } catch (e: Exception) { ZoneType.BUILDING }

        val restoredEnemies = worldData.enemiesList.associate { eData ->
            val archetypeEnum = try { EnemyArchetype.valueOf(eData.archetype) } catch(e: Exception) { EnemyArchetype.MELEE }
            val statusEnum = eData.statusEffect?.let { try { StatusEffect.valueOf(it) } catch(e: Exception) { null } }
            val pos = Pair(eData.x, eData.y)
            pos to Enemy(
                id = eData.id,
                name = eData.name,
                hp = eData.hp,
                maxHp = eData.maxHp,
                shield = eData.shield,
                maxShield = eData.maxShield,
                attack = eData.attack,
                defense = eData.defense,
                expValue = eData.expValue,
                creditValue = eData.creditValue,
                type = eData.type,
                position = pos,
                ap = eData.ap,
                maxAp = eData.maxAp,
                archetype = archetypeEnum,
                stance = runCatching { EnemyStance.valueOf(eData.stance) }.getOrDefault(EnemyStance.TACTICAL),
                statusEffect = statusEnum,
                statusTurns = eData.statusTurns
            )
        }

        val restoredDoors = worldData.doorsList.associate { dData ->
            val pos = Pair(dData.x, dData.y)
            val transZone = dData.transitionZone?.let { try { ZoneType.valueOf(it) } catch(e: Exception) { null } }
            val targetPos = if (dData.transitionTargetX != null && dData.transitionTargetY != null) Pair(dData.transitionTargetX!!, dData.transitionTargetY!!) else null
            pos to Door(
                position = pos,
                isLocked = dData.isLocked,
                isOpen = dData.isOpen,
                isHacked = dData.isHacked,
                transitionZone = transZone,
                transitionFloor = dData.transitionFloor,
                transitionTargetPos = targetPos
            )
        }

        val restoredSurfaces = worldData.surfacesList.associate { sData ->
            val pos = Pair(sData.x, sData.y)
            val sType = try { SurfaceType.valueOf(sData.type) } catch(e: Exception) { SurfaceType.NONE }
            pos to TileSurface(type = sType, duration = sData.duration)
        }

        val restoredWorld = WorldState(
            currentFloor = worldData.currentFloor,
            zone = zoneEnum,
            playerX = worldData.playerX,
            playerY = worldData.playerY,
            playerDirection = Pair(worldData.playerDirectionX, worldData.playerDirectionY),
            width = w,
            height = h,
            exitPosition = Pair(worldData.exitPositionX, worldData.exitPositionY),
            walls = wallsArr,
            roadTiles = roadArr,
            waterTiles = waterArr,
            rooms = worldData.rooms,
            enemies = restoredEnemies,
            loot = worldData.lootList.associate { Pair(it.x, it.y) to try { LootType.valueOf(it.lootType) } catch(e: Exception) { LootType.CREDITS } },
            doors = restoredDoors,
            explored = expArr,
            surfaces = restoredSurfaces
        )

        _playerStats.value = saveData.playerStats
        weatherSystem.restoreState(saveData.weatherState)
        _weatherState.value = saveData.weatherState
        _worldState.value = restoredWorld
        questSystem.reset()
        questSystem.restoreState(saveData.serializedQuestData)
        floorCache.clear()

        // Store in cache
        floorCache[worldData.currentFloor] = FloorData(
            floorNumber = worldData.currentFloor,
            zone = zoneEnum,
            width = w,
            height = h,
            playerStart = Pair(worldData.playerX, worldData.playerY),
            exitPosition = Pair(worldData.exitPositionX, worldData.exitPositionY),
            walls = wallsArr,
            roadTiles = roadArr,
            waterTiles = waterArr,
            rooms = worldData.rooms,
            enemies = restoredWorld.enemies,
            loot = restoredWorld.loot,
            doors = restoredWorld.doors,
            explored = expArr,
            surfaces = restoredWorld.surfaces
        )

        updateLightMapAsync()
        _gameScreenState.value = GameScreenState.IN_GAME
        _saveOverlayMode.value = SaveOverlayMode.NONE
        _combatState.value = CombatState()
        _hackingState.value = HackingMinigameState()
        _shopActive.value = false
        _augmentationActive.value = false

        log("LOAD_OK // Restored Sector F-${worldData.currentFloor} from Slot #$slotId. Welcome back, Operative.")
    }

    fun deleteSlot(slotId: Int) {
        saveManager.deleteSlot(slotId)
        refreshSlotMetadata()
        log("SLOT_PURGED // Slot #$slotId cleared.")
    }

    fun returnToMainMenu() {
        enemyTurnJob?.cancel()
        _gameScreenState.value = GameScreenState.MAIN_MENU
        _saveOverlayMode.value = SaveOverlayMode.NONE
        _combatState.value = CombatState()
        _hackingState.value = HackingMinigameState()
        _shopActive.value = false
        _augmentationActive.value = false
        log("MAIN_MENU // Returned to system terminal.")
    }

    // Exposes terminal logging
    fun log(message: String) {
        _terminalLogs.update { (it + message).takeLast(60) }
    }

    fun addLog(message: String) = log(message)

    // --- Lazy Floor Loading Implementation ---
    fun loadFloor(floorNumber: Int) {
        enemyTurnJob?.cancel()
        val floor = floorCache.getOrPut(floorNumber) {
            log("SECTOR_GEN // Mapping layer F-$floorNumber...")
            GameEngine.generateFloor(floorNumber, _weatherState.value.condition)
        }
        _worldState.value = floor.toWorldState()
        updateWeatherDescription()
        updateLightMapAsync()
    }

    // Saves current active world state into our private floor cache
    private fun cacheCurrentFloorState() {
        val state = _worldState.value
        val cached = floorCache[state.currentFloor]
        if (cached != null) {
            floorCache[state.currentFloor] = cached.copy(
                playerStart = Pair(state.playerX, state.playerY),
                enemies = state.enemies,
                loot = state.loot,
                doors = state.doors,
                explored = state.explored,
                surfaces = state.surfaces
            )
        }
    }

    // --- Turn-Based Movement & Exploring Grid ---
    fun movePlayer(dx: Int, dy: Int) {
        if (_gameScreenState.value != GameScreenState.IN_GAME || dx !in -1..1 || dy !in -1..1 || (dx == 0 && dy == 0)) return
        // If in combat, hacking, shop, or augmentation screen, freeze movement
        if (_combatState.value.inCombat || _hackingState.value.active || _shopActive.value || _augmentationActive.value) return

        soundManager.playSound(SoundType.TERMINAL_CLICK)

        val state = _worldState.value
        val targetX = state.playerX + dx
        val targetY = state.playerY + dy
        val targetCoord = Pair(targetX, targetY)

        // Direction facing update
        _worldState.update { it.copy(playerDirection = Pair(dx, dy)) }

        // Wall check
        if (targetX !in 0 until state.width || targetY !in 0 until state.height || state.walls[targetY][targetX]) {
            log("MOVE_ERR // Structural barrier detected at ($targetX, $targetY)")
            return
        }

        if (dx != 0 && dy != 0 && (!state.isPassable(state.playerX + dx, state.playerY) || !state.isPassable(state.playerX, state.playerY + dy))) return
        // Door interaction & transition check
        if (state.doors.containsKey(targetCoord)) {
            val door = state.doors[targetCoord]!!

            // Handle Metroid-style transition door (e.g. City building entrance or sector lift)
            if (door.transitionFloor != null) {
                val targetFloor = door.transitionFloor
                log("SEAMLESS_TRANSITION // Crossing threshold into Sector F-$targetFloor...")
                questSystem.onFloorCleared(state.currentFloor, state.zone.name)
                cacheCurrentFloorState()
                loadFloor(targetFloor)
                return
            }

            if (door.isLocked && !door.isHacked && !door.isOpen) {
                val stats = _playerStats.value
                if (stats.keycards > 0) {
                    _playerStats.update { it.copy(keycards = stats.keycards - 1) }
                    _worldState.update {
                        val newDoors = it.doors.toMutableMap()
                        newDoors[targetCoord] = door.copy(isLocked = false, isOpen = true, isHacked = true)
                        it.copy(doors = newDoors)
                    }
                    log("SEC_PASS // Unlocked portal using keycard.")
                } else {
                    log("SEC_BLOCK // Locked gateway encountered. Initializing BREACH_PROTOCOL...")
                    startHackingMinigame(targetCoord, null)
                    return
                }
            } else {
                // Open unlocked door
                _worldState.update {
                    val newDoors = it.doors.toMutableMap()
                    newDoors[targetCoord] = door.copy(isOpen = true)
                    it.copy(doors = newDoors)
                }
            }
        }

        state.enemies[targetCoord]?.let { startCombat(it); return }
        val explored = Array(state.height) { state.explored[it].clone() }
        GameEngine.revealArea(targetX, targetY, explored, state.width, state.height)
        soundManager.playSound(SoundType.FOOTSTEP)
        _worldState.update {
            it.copy(
                playerX = targetX,
                playerY = targetY,
                explored = explored
            )
        }
        updateLightMapAsync()

        // Check Weather effects in the City region
        if (applyTurnWeatherEffects()) return

        // Interaction checks on the new tile
        val finalCoord = Pair(targetX, targetY)
        val finalState = _worldState.value

        // Check Enemy Combat trigger
        if (finalState.enemies.containsKey(finalCoord)) {
            val enemy = finalState.enemies[finalCoord]!!
            startCombat(enemy)
            return
        }

        // Check Loot Chest
        if (finalState.loot.containsKey(finalCoord)) {
            val lootType = finalState.loot[finalCoord]!!
            collectLoot(lootType, finalCoord)
        }

        // Incremental Turn Operations (Weather turn down counter)
        advanceWeatherTurn()
    }

    // --- Dynamic Weather State Manager ---
    fun triggerWeatherShift(forcedCondition: WeatherCondition? = null) {
        val nextCondition = forcedCondition ?: _weatherState.value.forecast
        val newState = weatherSystem.forceWeather(nextCondition, _playerStats.value)
        _weatherState.value = newState
    }

    private fun advanceWeatherTurn() {
        val (newState, _) = weatherSystem.tickTurn(_playerStats.value)
        _weatherState.value = newState
    }

    private fun updateWeatherDescription() {
        val cond = _weatherState.value.condition
        _weatherState.update { it.copy(description = cond.description) }
    }

    // Toggle Cyberware Optics
    fun toggleNightVision() {
        _playerStats.update {
            val next = !it.isNightVisionActive
            log("CYBERWARE // Night Vision mode ${if (next) "ACTIVATED" else "DEACTIVATED"}")
            it.copy(isNightVisionActive = next)
        }
        updateLightMapAsync()
    }

    fun toggleThermalOptics() {
        _playerStats.update {
            val next = !it.isThermalActive
            log("CYBERWARE // Thermal Optics scanner ${if (next) "ONLINE" else "OFFLINE"}")
            it.copy(isThermalActive = next)
        }
    }

    private fun applyTurnWeatherEffects(): Boolean {
        val ws = _weatherState.value
        val cond = ws.condition
        val zone = _worldState.value.zone

        // 1. Acid Rain & Data Storm Damage Over Time
        if (cond.dotDamagePerTurn > 0) {
            val dot = cond.dotDamagePerTurn
            _playerStats.update {
                var currentShield = it.shield
                var currentHp = it.hp
                if (currentShield >= dot) {
                    currentShield -= dot
                } else {
                    val remainder = dot - currentShield
                    currentShield = 0
                    currentHp = maxOf(0, currentHp - remainder)
                }
                it.copy(shield = currentShield, hp = currentHp)
            }
            if (cond == WeatherCondition.DATA_STORM) {
                log("DATA_STORM_DOT // Neural overclock stream feedback caused $dot damage!")
            } else {
                log("ATMOSPHERIC_DOT // ${cond.displayName} corrosive atmospheric feedback siphoned $dot HP/Shield units!")
            }
            if (checkPlayerDeath()) return true
        }

        // 2. Neon Fog / Dense Smog Accuracy Warning
        if (cond == WeatherCondition.FOG) {
            if (Random.nextFloat() < 0.25f) {
                log("NEON_FOG // Thick toxic smog obscures local optical sensors [-30% Accuracy]!")
            }
        }

        // 3. Electromagnetic Storm / Glitch Static Hits
        if ((cond == WeatherCondition.STORM || cond == WeatherCondition.GLITCH_RAIN) && zone == ZoneType.CITY) {
            if (Random.nextFloat() < 0.30f) {
                val hazardDmg = 8
                _playerStats.update {
                    var currentShield = it.shield
                    var currentHp = it.hp
                    if (currentShield >= hazardDmg) {
                        currentShield -= hazardDmg
                    } else {
                        val remainder = hazardDmg - currentShield
                        currentShield = 0
                        currentHp = maxOf(0, currentHp - remainder)
                    }
                    it.copy(shield = currentShield, hp = currentHp)
                }
                log("STORM_HIT // High intensity electromagnetic static struck your systems! Suffered 8 HP/Shield damage.")
                if (checkPlayerDeath()) return true
            }
        }
        return false
    }

    // --- Loot & Object Collection ---
    private fun collectLoot(lootType: LootType, coord: Pair<Int, Int>) {
        soundManager.playSound(SoundType.ITEM_LOOT)
        if (lootType != LootType.TURRET) questSystem.onLootCollected()

        _worldState.update {
            val mutableLoot = it.loot.toMutableMap()
            if (lootType != LootType.TURRET) mutableLoot.remove(coord)
            it.copy(loot = mutableLoot)
        }

        when (lootType) {
            LootType.CREDITS -> {
                val amt = 40 + Random.nextInt(61)
                _playerStats.update { it.copy(credits = it.credits + amt) }
                log("JACK_IN // Found security bank core. Siphoned $amt Credits!")
            }
            LootType.MEDKIT -> {
                _playerStats.update { it.copy(medkits = it.medkits + 1) }
                log("CONTAINER // Acquired 1 Nanosuture Medkit.")
            }
            LootType.SHIELD_CELL -> {
                _playerStats.update { it.copy(shieldCells = it.shieldCells + 1) }
                log("CONTAINER // Acquired 1 Electro-Shield Core Cell.")
            }
            LootType.WEAPON_MOD -> {
                _playerStats.update { it.copy(weaponModMultiplier = it.weaponModMultiplier + 0.15f) }
                log("CHIP_SET // Embedded tactical weapon module. Physical damage boosted +15%!")
            }
            LootType.KEYCARD -> {
                _playerStats.update { it.copy(keycards = it.keycards + 1) }
                log("SECURITY_PASS // Acquired 1 Physical Gateway Override Keycard.")
            }
            LootType.TERMINAL -> {
                val amt = 75 + Random.nextInt(50)
                _playerStats.update { it.copy(credits = it.credits + amt, hackingSkill = it.hackingSkill + 2) }
                log("TERMINAL // Hacked mainframe terminal. Gained $amt Credits & +2 Cyber-Hacking skill!")
            }
            LootType.COMPUTER -> {
                _playerStats.update { it.copy(hackingSkill = it.hackingSkill + 3) }
                log("WORKSTATION // Extracted encryption keys. Cyber-Hacking skill +3!")
            }
            LootType.CAMERA -> {
                val ws = _worldState.value
                val newExplored = Array(ws.height) { r -> ws.explored[r].clone() }
                GameEngine.revealArea(coord.first, coord.second, newExplored, ws.width, ws.height)
                _worldState.update { it.copy(explored = newExplored) }
                updateLightMapAsync()
                log("SEC_CAM // Hacked security feeds! Area mapped.")
            }
            LootType.DATA_STORE -> {
                val amt = 100 + Random.nextInt(100)
                _playerStats.update { it.copy(credits = it.credits + amt) }
                log("DATA_CORE // Downloaded classified corporate vault data. Gained $amt Credits!")
            }
            LootType.HEALING_STATION -> {
                _playerStats.update { it.copy(hp = it.maxHp, shield = it.maxShield) }
                log("MEDBAY_STATION // Activated nanite regen pod. Full HP and Shield restored!")
            }
            LootType.TURRET -> {
                log("TURRET_ALERT // Automated Security Turret detected! Initializing BREACH_PROTOCOL / PATTERN_MATCH...")
                startHackingMinigame(null, coord)
                return
            }
        }
    }

    // --- Divinity: Original Sin-Style Turn-Based Tactical Grid Combat System Engine ---
    fun startCombat(initialEnemy: Enemy) {
        val newState = turnManager.startCombat(_worldState.value, initialEnemy)
        _combatState.value = newState
        val floorNum = _worldState.value.currentFloor
        BestiaryManager.recordEncounter(initialEnemy, floorNum)
        _worldState.value.enemies.values.forEach { e ->
            if (e.id in newState.turnQueue && e.hp > 0) {
                BestiaryManager.recordEncounter(e, floorNum)
            }
        }
        log("TACTICAL_COMBAT // Intercepted ${newState.turnQueue.size - 1} hostiles on local grid.")
    }

    fun selectCombatSkill(skill: CombatSkill) {
        _combatState.update { it.copy(selectedSkill = skill) }
        log("SKILL_READY // Ready: ${skill.displayName} (${skill.apCost} AP, Range: ${skill.range})")
    }

    fun selectTargetTile(x: Int, y: Int) {
        _combatState.update { it.copy(selectedTargetPos = Pair(x, y)) }
    }

    fun executeCombatAction(actionName: String) {
        val skill = when (actionName) {
            "QUICK_HACK" -> CombatSkill.POISON_DART
            "BRUTE_FORCE" -> CombatSkill.MELEE_STRIKE
            "SHIELD_BREAK" -> CombatSkill.SHOCK_PULSE
            "RANGED_SHOT" -> CombatSkill.RANGED_SHOT
            "FIREBALL" -> CombatSkill.FIREBALL
            "TELEPORT" -> CombatSkill.TELEPORT
            "SHIELD_REPAIR" -> CombatSkill.SHIELD_REPAIR
            else -> CombatSkill.MELEE_STRIKE
        }
        val target = _combatState.value.selectedTargetPos ?: _combatState.value.activeEnemy?.position ?: Pair(_worldState.value.playerX + 1, _worldState.value.playerY)
        executeSelectedSkillOnTarget(target.first, target.second, skill)
    }

    fun executeSelectedSkillOnTarget(targetX: Int, targetY: Int, overrideSkill: CombatSkill? = null) {
        val cs = _combatState.value
        if (_gameScreenState.value != GameScreenState.IN_GAME || !cs.inCombat || cs.turn != CombatTurn.PLAYER) return

        val skill = overrideSkill ?: cs.selectedSkill
        val apCost = skill.apCost
        if (cs.playerAp < apCost) {
            log("AP_ERR // Insufficient AP (${cs.playerAp}/$apCost needed) for ${skill.displayName}.")
            return
        }

        val world = _worldState.value
        val px = world.playerX
        val py = world.playerY
        val dist = maxOf(Math.abs(targetX - px), Math.abs(targetY - py))
        if (skill != CombatSkill.SHIELD_REPAIR && !world.canSee(Pair(px, py), Pair(targetX, targetY))) {
            log("TARGET_ERR // Target blocked or outside map.")
            return
        }

        if (skill.range > 0 && dist > skill.range) {
            log("RANGE_ERR // Target ($targetX, $targetY) out of range for ${skill.displayName} (Max ${skill.range} tiles).")
            return
        }

        val actionLog = mutableListOf<String>()
        val pStats = _playerStats.value
        var newPlayerAp = cs.playerAp - apCost
        val mutableEnemies = world.enemies.toMutableMap()
        val mutableSurfaces = world.surfaces.toMutableMap()
        val targetPos = Pair(targetX, targetY)
        val enemyAtTarget = mutableEnemies[targetPos]

        actionLog.add("EXECUTE // ${skill.displayName} discharged on ($targetX, $targetY). [-${apCost} AP]")

        // Weather Accuracy Modifier Check
        val weatherCondition = _weatherState.value.condition
        if (weatherCondition.accuracyModifier < 1.0f && skill.range > 1 && Random.nextFloat() > weatherCondition.accuracyModifier) {
            actionLog.add("ATMOSPHERIC_MISFIRE // ${weatherCondition.displayName} visibility interference caused ${skill.displayName} to miss target!")
            _combatState.update {
                it.copy(
                    playerAp = newPlayerAp,
                    logs = (it.logs + actionLog).takeLast(60)
                )
            }
            if (newPlayerAp <= 0) endPlayerTurn()
            return
        }

        when (skill) {
            CombatSkill.MELEE_STRIKE -> {
                soundManager.playSound(SoundType.COMBAT_HIT)
                if (enemyAtTarget != null) {
                    val baseDmg = (pStats.attack * pStats.weaponModMultiplier).toInt()
                    val variation = Random.nextInt(6) - 2
                    val dmg = maxOf(6, baseDmg + variation - enemyAtTarget.defense / 2)
                    actionLog.add("MELEE // Razor strike hit ${enemyAtTarget.name} for $dmg physical damage.")
                    applyDamageToEnemy(enemyAtTarget, dmg, mutableEnemies, actionLog)
                } else {
                    actionLog.add("MISS // Melee strike swung into open grid tile.")
                }
            }
            CombatSkill.RANGED_SHOT -> {
                soundManager.playSound(SoundType.COMBAT_HIT)
                if (enemyAtTarget != null) {
                    val baseDmg = pStats.attack + 8
                    val variation = Random.nextInt(8) - 3
                    val dmg = maxOf(8, baseDmg + variation)
                    actionLog.add("SNIPE // High-frequency laser shot struck ${enemyAtTarget.name} for $dmg damage.")
                    applyDamageToEnemy(enemyAtTarget, dmg, mutableEnemies, actionLog)
                } else {
                    actionLog.add("BEAM // Laser beam scorched open grid at ($targetX, $targetY).")
                }
            }
            CombatSkill.FIREBALL -> {
                soundManager.playSound(SoundType.COMBAT_HIT)
                actionLog.add("FIREBALL // Plasma explosion at ($targetX, $targetY)!")
                // Spawns 3x3 FIRE surface & checks elemental reactions!
                for (dx in -1..1) {
                    for (dy in -1..1) {
                        val sx = targetX + dx
                        val sy = targetY + dy
                        if (sx in 0 until world.width && sy in 0 until world.height && !world.walls[sy][sx]) {
                            val coord = Pair(sx, sy)
                            val existingSurf = mutableSurfaces[coord]?.type ?: SurfaceType.NONE

                            if (existingSurf == SurfaceType.POISON || existingSurf == SurfaceType.OIL) {
                                actionLog.add("EXPLOSION // Fire ignited ${existingSurf.name} at ($sx, $sy)! Massive detonation!")
                                mutableEnemies[coord]?.let { e ->
                                    applyDamageToEnemy(e, 25, mutableEnemies, actionLog)
                                }
                                if (sx == px && sy == py) {
                                    applyDamageToPlayer(20, actionLog)
                                }
                            }
                            mutableSurfaces[coord] = TileSurface(SurfaceType.FIRE, 3)
                        }
                    }
                }
                enemyAtTarget?.let { applyDamageToEnemy(it, 22, mutableEnemies, actionLog) }
            }
            CombatSkill.POISON_DART -> {
                soundManager.playSound(SoundType.COMBAT_HIT)
                actionLog.add("TOXIC // Acid canister burst at ($targetX, $targetY).")
                mutableSurfaces[targetPos] = TileSurface(SurfaceType.POISON, 4)
                enemyAtTarget?.let { applyDamageToEnemy(it, 16, mutableEnemies, actionLog) }
            }
            CombatSkill.SHOCK_PULSE -> {
                soundManager.playSound(SoundType.COMBAT_HIT)
                actionLog.add("SHOCK // High voltage discharge at ($targetX, $targetY).")
                val isWaterTile = world.isWater(targetX, targetY) || mutableSurfaces[targetPos]?.type == SurfaceType.WATER
                if (isWaterTile) {
                    actionLog.add("CONDUCT // Shock electrified water on tile ($targetX, $targetY)!")
                    mutableSurfaces[targetPos] = TileSurface(SurfaceType.ELECTRIFIED_WATER, 3)
                }
                enemyAtTarget?.let { applyDamageToEnemy(it, 18, mutableEnemies, actionLog) }
            }
            CombatSkill.TELEPORT -> {
                soundManager.playSound(SoundType.TERMINAL_CLICK)
                if (!world.walls[targetY][targetX] && !mutableEnemies.containsKey(targetPos)) {
                    val explored = Array(world.height) { world.explored[it].clone() }
                    GameEngine.revealArea(targetX, targetY, explored, world.width, world.height)
                    _worldState.update { it.copy(playerX = targetX, playerY = targetY, explored = explored) }
                    updateLightMapAsync()
                    actionLog.add("TELEPORT // Blink re-positioned chassis to ($targetX, $targetY).")
                } else {
                    actionLog.add("TELEPORT_ERR // Target cell occupied or obstructed.")
                }
            }
            CombatSkill.SHIELD_REPAIR -> {
                soundManager.playSound(SoundType.SHIELD_BLOCK)
                _playerStats.update { it.copy(shield = minOf(it.maxShield, it.shield + 30)) }
                actionLog.add("REPAIR // Nanite pulse restored +30 Shield!")
            }
        }

        // Save surfaces & enemies back to world
        _worldState.update {
            it.copy(
                enemies = mutableEnemies,
                surfaces = mutableSurfaces
            )
        }

        if (checkPlayerDeath()) return
        // Update combat state
        _combatState.update {
            it.copy(
                playerAp = newPlayerAp,
                logs = (it.logs + actionLog).takeLast(60)
            )
        }

        if (mutableEnemies.isEmpty() || checkAllCombatEnemiesDead(cs.turnQueue, mutableEnemies)) {
            log("TACTICAL_VICTORY // All local hostiles neutralized on grid!")
            _combatState.update { CombatState(inCombat = false) }
            return
        }

        refreshCombatTarget()
        if (newPlayerAp <= 0) {
            endPlayerTurn()
        }
    }

    fun movePlayerTacticalInCombat(dx: Int, dy: Int) {
        if (_gameScreenState.value != GameScreenState.IN_GAME || dx !in -1..1 || dy !in -1..1 || (dx == 0 && dy == 0)) return
        val cs = _combatState.value
        if (!cs.inCombat || cs.turn != CombatTurn.PLAYER) return

        val world = _worldState.value
        val nx = world.playerX + dx
        val ny = world.playerY + dy
        val targetPos = Pair(nx, ny)

        if (!world.isPassable(nx, ny) || (dx != 0 && dy != 0 && (!world.isPassable(world.playerX + dx, world.playerY) || !world.isPassable(world.playerX, world.playerY + dy)))) {
            return
        }
        if (world.enemies.containsKey(targetPos)) {
            log("TACTICAL // Cell occupied by hostile. Select an attack skill!")
            return
        }

        val surfaceOnTile = world.surfaces[targetPos]?.type ?: SurfaceType.NONE
        val apCost = if (surfaceOnTile == SurfaceType.OIL) 2 else 1

        if (cs.playerAp < apCost) {
            log("AP_ERR // Need $apCost AP to move onto this cell (AP: ${cs.playerAp}).")
            return
        }

        val actionLog = mutableListOf<String>()
        soundManager.playSound(SoundType.FOOTSTEP)
        val explored = Array(world.height) { world.explored[it].clone() }
        GameEngine.revealArea(nx, ny, explored, world.width, world.height)
        _worldState.update { it.copy(playerX = nx, playerY = ny, playerDirection = Pair(dx, dy), explored = explored) }
        updateLightMapAsync()
        val newAp = cs.playerAp - apCost
        actionLog.add("STEP // Moved to ($nx, $ny). [-$apCost AP]")

        when (surfaceOnTile) {
            SurfaceType.FIRE -> {
                actionLog.add("BURN // Stepped on Fire surface! Suffered 8 fire damage.")
                applyDamageToPlayer(8, actionLog)
            }
            SurfaceType.POISON -> {
                actionLog.add("ACID // Stepped on Toxic surface! Suffered 6 acid damage.")
                applyDamageToPlayer(6, actionLog)
            }
            SurfaceType.ELECTRIFIED_WATER -> {
                actionLog.add("SHOCK // Stepped on Electrified Water! Suffered 10 shock damage.")
                applyDamageToPlayer(10, actionLog)
            }
            else -> {}
        }

        _combatState.update {
            it.copy(
                playerAp = newAp,
                logs = it.logs + actionLog
            )
        }

        if (checkPlayerDeath()) return
        if (newAp <= 0) {
            endPlayerTurn()
        }
    }

    fun endPlayerTurn() {
        val cs = _combatState.value
        if (_gameScreenState.value != GameScreenState.IN_GAME || !cs.inCombat || cs.turn != CombatTurn.PLAYER) return

        log("TURN_END // Player turn completed. Passing initiative...")
        _combatState.update {
            it.copy(
                turn = CombatTurn.ENEMY,
                logs = it.logs + "--- ENEMY TURN ---"
            )
        }
        executeEnemyTurnQueue()
    }

    private fun executeEnemyTurnQueue() {
        val combat = _combatState.value
        val world = _worldState.value
        val stats = _playerStats.value
        enemyTurnJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                turnManager.processEnemyTurns(combat, world, stats)
            }
            if (!_combatState.value.inCombat || _combatState.value.turn != CombatTurn.ENEMY) return@launch
            _worldState.value = result.updatedWorldState
            if (result.updatedPlayerStats.hp < stats.hp || result.updatedPlayerStats.shield < stats.shield) {
                soundManager.playSound(if (stats.shield > 0) SoundType.SHIELD_BLOCK else SoundType.COMBAT_HIT)
            }
            _playerStats.value = result.updatedPlayerStats
            _combatState.value = result.updatedCombatState
            if (!checkPlayerDeath()) {
                refreshCombatTarget()
                updateLightMapAsync()
            }
        }
    }

    private fun refreshCombatTarget() {
        val cs = _combatState.value
        if (!cs.inCombat) return
        val enemies = _worldState.value.enemies
        val target = cs.selectedTargetPos?.let { enemies[it] }
            ?: enemies.values.firstOrNull { it.id == cs.activeEnemyId }
            ?: enemies.values.firstOrNull { it.id in cs.turnQueue }
        _combatState.update { it.copy(activeEnemy = target, activeEnemyId = target?.id, selectedTargetPos = target?.position) }
    }

    private fun getStepTowards(
        ex: Int, ey: Int, tx: Int, ty: Int,
        world: WorldState, enemies: Map<Pair<Int, Int>, Enemy>
    ): Pair<Int, Int> {
        return turnManager.getStepTowards(ex, ey, tx, ty, world, enemies)
    }

    private fun applyDamageToEnemy(
        target: Enemy,
        dmg: Int,
        mutableEnemies: MutableMap<Pair<Int, Int>, Enemy>,
        actionLog: MutableList<String>
    ) {
        val enemy = mutableEnemies[target.position]?.takeIf { it.id == target.id && it.hp > 0 } ?: return
        soundManager.playSound(SoundType.COMBAT_HIT)
        var shd = enemy.shield
        var hp = enemy.hp
        if (shd > 0) {
            if (shd >= dmg) {
                shd -= dmg
            } else {
                val rem = dmg - shd
                shd = 0
                hp = maxOf(0, hp - rem)
            }
        } else {
            hp = maxOf(0, hp - dmg)
        }

        if (hp <= 0) {
            soundManager.playSound(SoundType.ENEMY_DEFEAT)
            BestiaryManager.recordDefeat(enemy)
            questSystem.onEnemyDefeated(enemy.name, isBoss = enemy.id.startsWith("boss_") || enemy.maxHp >= 100)
            actionLog.add("NEUTRALIZED // ${enemy.name} destroyed! [+${enemy.expValue} EXP, +${enemy.creditValue} Credits]")
            mutableEnemies.remove(enemy.position)
            _playerStats.update { current ->
                val (newStats, addedPoints) = current.addExp(enemy.expValue)
                if (addedPoints > 0) {
                    actionLog.add("LEVEL_UP // Reached Level ${newStats.level}! +$addedPoints Attribute Points granted.")
                }
                newStats.copy(credits = newStats.credits + enemy.creditValue)
            }
        } else {
            mutableEnemies[enemy.position] = enemy.copy(hp = hp, shield = shd)
        }
    }

    private fun applyDamageToPlayer(dmg: Int, logs: MutableList<String>) {
        val currentShield = _playerStats.value.shield
        soundManager.playSound(if (currentShield > 0) SoundType.SHIELD_BLOCK else SoundType.COMBAT_HIT)
        _playerStats.update {
            var shd = it.shield
            var hp = it.hp
            if (shd > 0) {
                if (shd >= dmg) {
                    shd -= dmg
                    logs.add("SHIELD_ABSORB // Shield took $dmg damage.")
                } else {
                    val rem = dmg - shd
                    shd = 0
                    hp = maxOf(0, hp - rem)
                    logs.add("SHIELD_BREACH // Shield broke! Suffered $rem HP damage.")
                }
            } else {
                hp = maxOf(0, hp - dmg)
                logs.add("HULL_DAMAGE // Suffered $dmg HP damage directly.")
            }
            it.copy(shield = shd, hp = hp)
        }
    }

    private fun checkAllCombatEnemiesDead(turnQueue: List<String>, enemies: Map<Pair<Int, Int>, Enemy>): Boolean {
        return turnManager.areAllEnemiesDefeated(turnQueue, enemies)
    }

    private fun checkPlayerDeath(): Boolean {
        val stats = _playerStats.value
        if (stats.hp <= 0) {
            log("SYS_FAIL // Structural integrity failed. Initiating neural memory clone procedure...")
            // Respawn penalty: lose 25% credits
            val creditPenalty = (stats.credits * 0.25f).toInt()
            _playerStats.update {
                it.copy(
                    hp = it.maxHp,
                    shield = it.maxShield,
                    credits = maxOf(0, it.credits - creditPenalty)
                )
            }
            
            // Return to Floor 1 (or starting of floor)
            log("CLONE_REBORN // Reconstructed in safe grid base. System penalty: Deducted $creditPenalty Credits.")
            _combatState.update { CombatState(inCombat = false) }
            _hackingState.update { HackingMinigameState(active = false) }
            _shopActive.update { false }
            _augmentationActive.update { false }
            cacheCurrentFloorState()
            loadFloor(1)
            val world = _worldState.value
            val safe = (0 until world.height).asSequence().flatMap { y -> (0 until world.width).asSequence().map { x -> Pair(x, y) } }
                .filter { world.isPassable(it.first, it.second) && it !in world.enemies && it !in world.surfaces && it !in world.doors }
                .minByOrNull { p -> kotlin.math.abs(p.first - world.playerX) + kotlin.math.abs(p.second - world.playerY) + (if (world.enemies.keys.any { kotlin.math.abs(it.first-p.first) + kotlin.math.abs(it.second-p.second) < 5 }) 1000 else 0) }
            if (safe != null) {
                val explored = Array(world.height) { world.explored[it].clone() }
                GameEngine.revealArea(safe.first, safe.second, explored, world.width, world.height)
                _worldState.value = world.copy(playerX = safe.first, playerY = safe.second, explored = explored)
                updateLightMapAsync()
            }
            return true
        }
        return false
    }

    // --- Interactive Hacking Breach Protocol & Pattern Matching Minigame ---
    fun startHackingMinigame(doorPos: Pair<Int, Int>?, lootPos: Pair<Int, Int>?) {
        val stats = _playerStats.value
        val isTurret = lootPos != null && _worldState.value.loot[lootPos] == LootType.TURRET
        val initialMode = if (isTurret) HackingMode.PATTERN_MATCH else HackingMode.BREACH_PROTOCOL

        // Max buffer scales with hacking skill (Base 4, 5 if skill >= 25, 6 if skill >= 40)
        val maxBuffer = 4 + (if (stats.hackingSkill >= 25) 1 else 0) + (if (stats.hackingSkill >= 40) 1 else 0)

        // Code pool for Breach Protocol matrix
        val codePool = listOf("1C", "55", "E9", "7A", "BD", "1F")
        val matrix = List(4) { List(4) { codePool.random() } }

        val r0Col = Random.nextInt(4)
        val c0Row = Random.nextInt(1, 4)
        val r1Col = (r0Col + Random.nextInt(1, 4)) % 4

        val code1 = matrix[0][r0Col]
        val code2 = matrix[c0Row][r0Col]
        val code3 = matrix[c0Row][r1Col]

        val sequenceSize = 2 + Random.nextInt(2) // 2 or 3
        val sequence = if (sequenceSize == 2) listOf(code1, code2) else listOf(code1, code2, code3)
        val bonusSequence = listOf(codePool.random(), codePool.random())

        // Pattern matching sequence generation (e.g. for Security Turrets & Locked Doors)
        val allCmds = listOf(
            "SYSCALL", "OVERRIDE", "BUFFER", "BYPASS",
            "DECRYPT", "KERNEL", "INJECT", "VECTOR",
            "STACK_CLR", "FLUSH_RAM", "SPOOF_ID", "MEM_DUMP"
        ).shuffled(Random)
        val patternSeqLen = if (isTurret) 3 else 4
        val patternTarget = (1..patternSeqLen).map { allCmds.random(Random) }
        val patternPool = (patternTarget + allCmds).distinct().take(9).shuffled(Random)

        val title = when {
            isTurret -> "SECURITY_TURRET // FIREWALL OVERRIDE CIPHER"
            doorPos != null -> "PORTAL_GATEWAY // PATTERN & BREACH OVERRIDE"
            lootPos != null -> "DATA_BANK // ENCRYPTED CORE REPOSITORY"
            else -> "BREACH_PROTOCOL // CYBERDECK BYPASS"
        }

        _hackingState.update {
            HackingMinigameState(
                active = true,
                targetDoorPos = doorPos,
                targetLootPos = lootPos,
                mode = initialMode,
                matrix = matrix,
                sequence = sequence,
                bonusSequence = bonusSequence,
                buffer = emptyList(),
                maxBuffer = maxBuffer,
                isRowSelection = true,
                activeIndex = 0,
                solved = false,
                bonusSolved = false,
                failed = false,
                selectedCells = emptySet(),
                terminalTitle = title,
                logConsole = listOf(
                    "SYS_INIT // Security node engaged.",
                    if (isTurret) "MATCH COMMAND PATTERN SEQUENCE TO DISABLE TURRET..." else "SELECT ROW 1 NODE TO INJECT CODE..."
                ),
                patternTargetSequence = patternTarget,
                patternCommandPool = patternPool,
                patternUserSequence = emptyList(),
                patternAttemptsLeft = 4,
                patternMaxAttempts = 4
            )
        }
    }

    fun clickHackingCell(row: Int, col: Int) {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed) return

        // Verify selection is valid based on alternating Row/Col rules
        if (hs.isRowSelection) {
            if (row != hs.activeIndex) return
        } else {
            if (col != hs.activeIndex) return
        }

        val cell = Pair(row, col)
        if (hs.selectedCells.contains(cell)) return

        val selectedCode = hs.matrix[row][col]
        val newBuffer = hs.buffer + selectedCode
        val newSelectedCells = hs.selectedCells + cell

        soundManager.playSound(SoundType.TERMINAL_CLICK)

        // Helper to check sublist match
        fun isSubListMatch(seq: List<String>): Boolean {
            if (seq.isEmpty() || newBuffer.size < seq.size) return false
            for (i in 0..(newBuffer.size - seq.size)) {
                if (newBuffer.subList(i, i + seq.size) == seq) return true
            }
            return false
        }

        val isPrimarySolved = isSubListMatch(hs.sequence)
        val isBonusSolved = isSubListMatch(hs.bonusSequence)
        val isFailed = !isPrimarySolved && newBuffer.size >= hs.maxBuffer

        val nextConstraintText = if (hs.isRowSelection) "COL ${col + 1}" else "ROW ${row + 1}"
        val newLog = (hs.logConsole.takeLast(2) + "> HEX_INJECT [0x$selectedCode] -> BUF:${newBuffer.size}/${hs.maxBuffer} ($nextConstraintText)").takeLast(4)

        if (isPrimarySolved) {
            soundManager.playSound(SoundType.HACKING_SUCCESS)
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    solved = true,
                    bonusSolved = isBonusSolved || hs.bonusSolved,
                    logConsole = newLog + "> BREACH_SUCCESS // ICE Bypassed!"
                )
            }
            applyHackingSuccess()
        } else if (isFailed) {
            soundManager.playSound(SoundType.HACKING_ERROR)
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    failed = true,
                    logConsole = newLog + "! SEC_ALARM // Buffer overflow. ICE locked target."
                )
            }
            log("SEC_ALARM // Matrix breach failed. ICE locked target. Spend 20 Credits to reboot.")
        } else {
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    bonusSolved = isBonusSolved || hs.bonusSolved,
                    isRowSelection = !it.isRowSelection,
                    activeIndex = if (it.isRowSelection) col else row,
                    logConsole = newLog
                )
            }
        }
    }

    // Pattern Matching Hacking Actions
    fun clickPatternCommand(cmd: String) {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed) return
        if (hs.patternUserSequence.size < hs.patternTargetSequence.size) {
            val updated = hs.patternUserSequence + cmd
            soundManager.playSound(SoundType.TERMINAL_CLICK)

            if (updated.size == hs.patternTargetSequence.size) {
                if (updated == hs.patternTargetSequence) {
                    soundManager.playSound(SoundType.HACKING_SUCCESS)
                    _hackingState.update {
                        it.copy(
                            patternUserSequence = updated,
                            solved = true,
                            logConsole = (it.logConsole + "> PATTERN_MATCH_SUCCESS // Encryption Cipher Cracked!").takeLast(4)
                        )
                    }
                    applyHackingSuccess()
                } else {
                    val matches = updated.zip(hs.patternTargetSequence).count { it.first == it.second }
                    val attempts = hs.patternAttemptsLeft - 1
                    soundManager.playSound(SoundType.HACKING_ERROR)

                    if (attempts <= 0) {
                        _hackingState.update {
                            it.copy(
                                patternUserSequence = updated,
                                patternAttemptsLeft = attempts,
                                failed = true,
                                logConsole = (it.logConsole + "! PATTERN_DENIED // Attempts exhausted. Security lockdown.").takeLast(4)
                            )
                        }
                        log("SEC_LOCKDOWN // Pattern matching failed. Target terminal locked.")
                    } else {
                        _hackingState.update {
                            it.copy(
                                patternUserSequence = emptyList(),
                                patternAttemptsLeft = attempts,
                                logConsole = (it.logConsole + "! PATTERN_MISMATCH ($matches/${hs.patternTargetSequence.size} matches) // Retrying...").takeLast(4)
                            )
                        }
                    }
                }
            } else {
                _hackingState.update { it.copy(patternUserSequence = updated) }
            }
        }
    }

    fun removePatternCommand() {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed || hs.patternUserSequence.isEmpty()) return
        _hackingState.update { it.copy(patternUserSequence = it.patternUserSequence.dropLast(1)) }
    }

    fun resetPatternSequence() {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed) return
        _hackingState.update { it.copy(patternUserSequence = emptyList()) }
    }

    fun switchHackingMode(newMode: HackingMode) {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed) return
        _hackingState.update { it.copy(mode = newMode) }
    }

    fun autoBypassWithKeycard() {
        val hs = _hackingState.value
        if (!hs.active || hs.solved) return

        val stats = _playerStats.value
        if (stats.keycards > 0) {
            _playerStats.update { it.copy(keycards = it.keycards - 1) }
            log("KEYCARD_BYPASS // Expended 1 Keycard to force-override security ICE.")
            _hackingState.update {
                it.copy(
                    buffer = hs.sequence,
                    patternUserSequence = hs.patternTargetSequence,
                    solved = true,
                    logConsole = hs.logConsole + "> KEYCARD_OVERRIDE // Target forced open."
                )
            }
            applyHackingSuccess()
        } else if (stats.credits >= 30) {
            _playerStats.update { it.copy(credits = it.credits - 30) }
            log("HACK_CHIP // Expended 30 Credits for automated decryption chip override.")
            _hackingState.update {
                it.copy(
                    buffer = hs.sequence,
                    patternUserSequence = hs.patternTargetSequence,
                    solved = true,
                    logConsole = hs.logConsole + "> DECRYPT_CHIP // Target forced open."
                )
            }
            applyHackingSuccess()
        } else {
            log("BYPASS_DENIED // Requires 1 Keycard or 30 Credits for auto-bypass.")
        }
    }

    private fun applyHackingSuccess() {
        soundManager.playSound(SoundType.HACKING_SUCCESS)
        val hs = _hackingState.value
        val doorPos = hs.targetDoorPos
        val lootPos = hs.targetLootPos

        if (hs.bonusSolved) {
            val bonusCredits = 60
            _playerStats.update { it.copy(credits = it.credits + bonusCredits, hackingSkill = it.hackingSkill + 2) }
            log("DATAMINE_V1 // Secondary Daemon solved! Siphoned +60 Bonus Credits & +2 Hacking Skill!")
        }

        if (doorPos != null) {
            questSystem.onDoorHacked()
            _worldState.update {
                val newDoors = it.doors.toMutableMap()
                val oldDoor = newDoors[doorPos]
                if (oldDoor != null) {
                    newDoors[doorPos] = oldDoor.copy(isLocked = false, isHacked = true)
                }
                it.copy(doors = newDoors)
            }
            _playerStats.update { it.copy(exp = it.exp + 25, hackingSkill = it.hackingSkill + 2) }
            log("BREACH_SUCCESS // Security portal override complete. +25 EXP, +2 Hacking Skill.")
        } else if (lootPos != null) {
            val lootType = _worldState.value.loot[lootPos]
            if (lootType == LootType.TURRET) {
                _playerStats.update { it.copy(exp = it.exp + 45, credits = it.credits + 90, hackingSkill = it.hackingSkill + 3) }
                log("TURRET_DISABLED // Security Turret pattern override successful! Turret offline. +45 EXP, +90 Credits, +3 Hacking Skill.")
                _worldState.update { ws ->
                    val newLoot = ws.loot.toMutableMap()
                    newLoot.remove(lootPos)
                    ws.copy(loot = newLoot)
                }
            } else if (lootType != null) {
                collectLoot(lootType, lootPos)
            } else {
                val lootAmt = 80 + Random.nextInt(40)
                _playerStats.update { it.copy(credits = it.credits + lootAmt, exp = it.exp + 30, hackingSkill = it.hackingSkill + 3) }
                log("TERMINAL_BYPASS // Core mainframe drained! Siphoned $lootAmt Credits, +30 EXP, +3 Hacking Skill!")
            }
        }

        _hackingState.update { HackingMinigameState(active = false) }
        advanceWeatherTurn()
    }

    fun resetHackingMinigame() {
        val hs = _hackingState.value
        if (!hs.active) return
        
        // Spend minor credits to attempt reset or try for free
        val stats = _playerStats.value
        val resetCost = 20
        if (stats.credits >= resetCost) {
            _playerStats.update { it.copy(credits = it.credits - resetCost) }
            log("SYS_RESET // Expended $resetCost Credits to force-reboot target security buffer.")
            startHackingMinigame(hs.targetDoorPos, hs.targetLootPos)
        } else {
            log("RESET_DENIED // Insufficient credits to reboot. Needed $resetCost Credits.")
        }
    }

    fun cancelHacking() {
        _hackingState.update { HackingMinigameState(active = false) }
        log("BREACH_ABORT // Disconnected cyberdeck from portal. Target remains locked.")
    }

    // --- Inventory Consumables ---
    fun useMedkit() {
        if (_gameScreenState.value != GameScreenState.IN_GAME || _combatState.value.turn == CombatTurn.ENEMY) return
        val stats = _playerStats.value
        if (stats.medkits <= 0) {
            log("USE_ERR // No Nanosuture Medkits in deck slots.")
            return
        }
        if (stats.hp >= stats.maxHp) {
            log("USE_ERR // Bodily chassis operating at maximum peak integrity.")
            return
        }

        val healAmt = 50
        _playerStats.update {
            it.copy(
                medkits = it.medkits - 1,
                hp = minOf(it.maxHp, it.hp + healAmt)
            )
        }
        log("SYS_RESTORE // Injected nanite threader. Restored $healAmt HP.")
        
        // If in combat, utilizing a medkit can trigger enemy immediate reaction
        val currentCombat = _combatState.value
        if (currentCombat.inCombat && currentCombat.turn == CombatTurn.PLAYER) {
            _combatState.update { it.copy(logs = it.logs + "SYSTEM // Consumed item. Turn elapsed.") }
            endPlayerTurn()
        }
    }

    fun useShieldCell() {
        if (_gameScreenState.value != GameScreenState.IN_GAME || _combatState.value.turn == CombatTurn.ENEMY) return
        val stats = _playerStats.value
        if (stats.shieldCells <= 0) {
            log("USE_ERR // No Electro-Shield Cells in inventory.")
            return
        }
        if (stats.shield >= stats.maxShield) {
            log("USE_ERR // Shield capacitor is already fully saturated.")
            return
        }

        val shieldAmt = 40
        _playerStats.update {
            it.copy(
                shieldCells = it.shieldCells - 1,
                shield = minOf(it.maxShield, it.shield + shieldAmt)
            )
        }
        log("SYS_RESTORE // Recharged shield core. Siphoned $shieldAmt Shield units.")

        // If in combat, consuming a cell causes turn end
        val currentCombat = _combatState.value
        if (currentCombat.inCombat && currentCombat.turn == CombatTurn.PLAYER) {
            _combatState.update { it.copy(logs = it.logs + "SYSTEM // Recharged barrier. Turn elapsed.") }
            endPlayerTurn()
        }
    }

    // --- Black Market Shop (Comm-Link Tab) ---
    fun toggleShop(active: Boolean) {
        if (_combatState.value.inCombat || _hackingState.value.active) {
            log("SHOP_DENIED // Cannot establish Black Market link during active threats/hacks.")
            return
        }
        _shopActive.value = active
        if (active) {
            log("SHOP_LINK // Black Market proxy connection secured. Buy resources.")
        } else {
            log("SHOP_TERM // Link decoupled.")
        }
    }

    fun buyShopItem(itemName: String, cost: Int) {
        val stats = _playerStats.value
        if (stats.credits < cost) {
            log("BUY_DENIED // Insufficient credits. Needed $cost Credits.")
            return
        }

        _playerStats.update { current ->
            val updated = when (itemName) {
                "MEDKIT" -> current.copy(medkits = current.medkits + 1)
                "SHIELD_CELL" -> current.copy(shieldCells = current.shieldCells + 1)
                "WEAPON_UPGRADE" -> current.copy(
                    attack = current.attack + 4,
                    equippedWeapon = "Heuristics Overload Blade"
                )
                "DECK_CHIP" -> current.copy(hackingSkill = current.hackingSkill + 6)
                "KEYCARD" -> current.copy(keycards = current.keycards + 1)
                else -> current
            }
            updated.copy(credits = current.credits - cost)
        }
        
        val displayItem = when (itemName) {
            "MEDKIT" -> "Nanosuture Medkit"
            "SHIELD_CELL" -> "Shield Charger Cell"
            "WEAPON_UPGRADE" -> "Overload Blade Upgrade (+4 ATK)"
            "DECK_CHIP" -> "Cyber-Chip Hacker Up (+6 HACK)"
            "KEYCARD" -> "Gateway Bypass Keycard"
            else -> itemName
        }
        log("PURCHASED // Acquired $displayItem for $cost Credits.")
    }

    // --- Progression & Attribute Augmentation Engine ---
    fun toggleAugmentationScreen(active: Boolean) {
        if (_combatState.value.inCombat || _hackingState.value.active) {
            log("AUG_DENIED // Cyberware augmentation matrix locked during active combat/hacking.")
            return
        }
        _augmentationActive.value = active
        if (active) {
            log("AUG_CONSOLE // Accessed Neural Augmentation Core.")
        }
    }

    fun upgradeAttribute(attributeName: String) {
        val currentStats = _playerStats.value
        if (currentStats.attributePoints <= 0) {
            log("AUG_ERR // Insufficient attribute points. Defeat enemies to earn XP and level up!")
            return
        }

        _playerStats.update { it.upgradeAttribute(attributeName) }
        val updated = _playerStats.value
        val attrDisplay = when (attributeName.uppercase()) {
            "NEURAL", "NEURAL_PROCESSING" -> "Neural Processing [LVL ${updated.neuralProcessing}] (+5 HACK)"
            "PHYSICAL", "PHYSICAL_RESILIENCE" -> "Physical Resilience [LVL ${updated.physicalResilience}] (+15 HP, +10 SHD, +2 DEF)"
            "TACTICAL", "TACTICAL_REFLEXES" -> "Tactical Reflexes [LVL ${updated.tacticalReflexes}] (+3 ATK)"
            else -> attributeName
        }
        log("AUGMENTATION_INSTALLED // Installed $attrDisplay. Unspent Points: ${updated.attributePoints}")
    }

    // Transitioning Floors Manually / Lift Activation
    fun activateElevator() {
        if (_gameScreenState.value != GameScreenState.IN_GAME || _combatState.value.inCombat || _hackingState.value.active || _shopActive.value || _augmentationActive.value) return
        val state = _worldState.value
        if (state.playerX == state.exitPosition.first && state.playerY == state.exitPosition.second) {
            val nextFloor = state.currentFloor + 1
            log("SEC_PASS // Accessing lift core... Ascending to Sector F-$nextFloor")
            questSystem.onFloorCleared(state.currentFloor, state.zone.name)
            cacheCurrentFloorState()
            loadFloor(nextFloor)
        } else {
            log("USE_ERR // You are not situated on the elevator lift console (rendered as ⛛).")
        }
    }

    fun claimQuestReward(questId: String) {
        val reward = questSystem.claimReward(questId) ?: return
        soundManager.playSound(SoundType.ITEM_LOOT)
        if (reward.credits > 0) {
            _playerStats.update { it.copy(credits = it.credits + reward.credits) }
        }
        if (reward.exp > 0) {
            _playerStats.update { current ->
                val (newStats, addedPoints) = current.addExp(reward.exp)
                if (addedPoints > 0) {
                    log("LEVEL_UP // Reached Level ${newStats.level}! +$addedPoints Attribute Points granted.")
                }
                newStats
            }
        }
        if (reward.item != null) {
            when {
                reward.item.contains("Medkit", ignoreCase = true) -> {
                    _playerStats.update { it.copy(medkits = it.medkits + 1) }
                }
                reward.item.contains("Shield", ignoreCase = true) -> {
                    _playerStats.update { it.copy(shieldCells = it.shieldCells + 1) }
                }
                reward.item.contains("Mod", ignoreCase = true) -> {
                    _playerStats.update { it.copy(weaponModMultiplier = it.weaponModMultiplier + 0.15f) }
                }
                reward.item.contains("Keycard", ignoreCase = true) -> {
                    _playerStats.update { it.copy(keycards = it.keycards + 1) }
                }
            }
        }
    }
}
