package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.GameEngine
import com.example.engine.LightingManager
import com.example.engine.SaveManager
import com.example.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

// Represents the state of our breach protocol style hacking puzzle
data class HackingMinigameState(
    val active: Boolean = false,
    val targetDoorPos: Pair<Int, Int>? = null,
    val targetLootPos: Pair<Int, Int>? = null,
    val matrix: List<List<String>> = emptyList(),
    val sequence: List<String> = emptyList(),
    val buffer: List<String> = emptyList(),
    val isRowSelection: Boolean = true, // alternates between row and column
    val activeIndex: Int = 0, // row or column index currently allowed to click
    val solved: Boolean = false,
    val failed: Boolean = false,
    val selectedCells: Set<Pair<Int, Int>> = emptySet()
)

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val saveManager = SaveManager(application)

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

    private val _lightMap = MutableStateFlow<Array<FloatArray>>(Array(0) { FloatArray(0) })
    val lightMap: StateFlow<Array<FloatArray>> = _lightMap.asStateFlow()

    private var lightJob: Job? = null

    fun updateLightMapAsync() {
        lightJob?.cancel()
        lightJob = viewModelScope.launch(Dispatchers.Default) {
            val currentWorld = _worldState.value
            val nvActive = _playerStats.value.isNightVisionActive
            val calculated = lightingManager.computeLightMap(currentWorld, nvActive)
            _lightMap.value = calculated
        }
    }

    // --- Private Floor Cache (Lazy Loading) ---
    private val floorCache = mutableMapOf<Int, FloorData>()

    init {
        log("SYS_INIT // Booting sector crawler firmware...")
        log("DECK_SECURE // Cyberdeck online.")
        log("LOCAL_RESONANCE // Clear atmospheric static.")
        refreshSlotMetadata()
        loadFloor(1)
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
        val success = saveManager.saveGame(
            slotId = slotId,
            stats = _playerStats.value,
            world = _worldState.value,
            weather = _weatherState.value
        )
        if (success) {
            refreshSlotMetadata()
            log("MANUAL_SAVE_OK // Operational state written to Local Memory Slot #$slotId.")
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
            width = w,
            height = h,
            exitPosition = Pair(worldData.exitPositionX, worldData.exitPositionY),
            walls = wallsArr,
            roadTiles = roadArr,
            waterTiles = waterArr,
            enemies = restoredEnemies,
            loot = worldData.lootList.associate { Pair(it.x, it.y) to try { LootType.valueOf(it.lootType) } catch(e: Exception) { LootType.CREDITS } },
            doors = restoredDoors,
            explored = expArr,
            surfaces = restoredSurfaces
        )

        _playerStats.value = saveData.playerStats
        _weatherState.value = saveData.weatherState
        _worldState.value = restoredWorld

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
        val cached = floorCache[floorNumber]
        if (cached != null) {
            log("CACHE_LOAD // Retrieving Sector F-$floorNumber data from local core.")
            _worldState.update {
                WorldState(
                    currentFloor = cached.floorNumber,
                    zone = cached.zone,
                    playerX = cached.playerStart.first,
                    playerY = cached.playerStart.second,
                    exitPosition = cached.exitPosition,
                    walls = cached.walls,
                    enemies = cached.enemies,
                    loot = cached.loot,
                    doors = cached.doors,
                    explored = cached.explored,
                    width = cached.width,
                    height = cached.height,
                    surfaces = cached.surfaces
                )
            }
        } else {
            log("SECTOR_GEN // Mapping unknown layer F-$floorNumber procedurally [Weather: ${_weatherState.value.condition.displayName}]...")
            val generated = GameEngine.generateFloor(floorNumber, _weatherState.value.condition)
            floorCache[floorNumber] = generated
            _worldState.update {
                WorldState(
                    currentFloor = generated.floorNumber,
                    zone = generated.zone,
                    playerX = generated.playerStart.first,
                    playerY = generated.playerStart.second,
                    exitPosition = generated.exitPosition,
                    walls = generated.walls,
                    enemies = generated.enemies,
                    loot = generated.loot,
                    doors = generated.doors,
                    explored = generated.explored,
                    width = generated.width,
                    height = generated.height,
                    surfaces = generated.surfaces
                )
            }
        }
        
        // Refresh weather description for the new zone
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
                explored = state.explored
            )
        }
    }

    // --- Turn-Based Movement & Exploring Grid ---
    fun movePlayer(dx: Int, dy: Int) {
        // If in combat, hacking, shop, or augmentation screen, freeze movement
        if (_combatState.value.inCombat || _hackingState.value.active || _shopActive.value || _augmentationActive.value) return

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

        // Door interaction & transition check
        if (state.doors.containsKey(targetCoord)) {
            val door = state.doors[targetCoord]!!

            // Handle Metroid-style transition door (e.g. City building entrance or sector lift)
            if (door.transitionFloor != null) {
                val targetFloor = door.transitionFloor
                log("SEAMLESS_TRANSITION // Crossing threshold into Sector F-$targetFloor...")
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

        // Perform Movement: Mutate explored in-place without copying 2D array
        GameEngine.revealArea(targetX, targetY, state.explored, state.width, state.height)
        _worldState.update {
            it.copy(
                playerX = targetX,
                playerY = targetY
            )
        }
        updateLightMapAsync()

        // Check Weather effects in the City region
        applyTurnWeatherEffects()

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
        val conditions = WeatherCondition.values()
        val nextCondition = forcedCondition ?: _weatherState.value.forecast
        val newForecast = conditions[Random.nextInt(conditions.size)]
        val nextTurns = 12 + Random.nextInt(15)

        _weatherState.update {
            it.copy(
                condition = nextCondition,
                turnsRemaining = nextTurns,
                forecast = newForecast,
                description = nextCondition.description
            )
        }
        log("WEATHER_SHIFT // Grid environment changed to: ${nextCondition.displayName}")
        log("WEATHER_EFFECTS // Accuracy Mod: ${(nextCondition.accuracyModifier * 100).toInt()}% | DOT: ${nextCondition.dotDamagePerTurn} HP/turn")
        log("FORECAST // Predictive sensor reports next shift: ${newForecast.displayName}")

        updateLightMapAsync()
    }

    private fun advanceWeatherTurn() {
        val ws = _weatherState.value
        val remaining = ws.turnsRemaining - 1
        if (remaining <= 0) {
            triggerWeatherShift()
        } else {
            _weatherState.update { it.copy(turnsRemaining = remaining) }
        }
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

    private fun applyTurnWeatherEffects() {
        val ws = _weatherState.value
        val cond = ws.condition
        val zone = _worldState.value.zone

        // 1. Acid Rain (LIGHT_RAIN / HEAVY_RAIN) Damage Over Time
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
            log("ACID_RAIN_DOT // Corrosive downpour siphoned $dot HP/Shield units!")
            checkPlayerDeath()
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
                checkPlayerDeath()
            }
        }
    }

    // --- Loot & Object Collection ---
    private fun collectLoot(lootType: LootType, coord: Pair<Int, Int>) {
        _worldState.update {
            val mutableLoot = it.loot.toMutableMap()
            mutableLoot.remove(coord)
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
        }
    }

    // --- Divinity: Original Sin-Style Turn-Based Tactical Grid Combat System Engine ---
    fun startCombat(initialEnemy: Enemy) {
        val world = _worldState.value
        val px = world.playerX
        val py = world.playerY

        // Find all active enemies within tactical combat radius (8 tiles)
        val nearbyEnemies = world.enemies.values.filter { e ->
            val dist = maxOf(Math.abs(e.position.first - px), Math.abs(e.position.second - py))
            dist <= 8
        }

        val queue = mutableListOf<String>()
        queue.add("PLAYER")
        nearbyEnemies.forEach { queue.add(it.id) }

        _combatState.value = CombatState(
            inCombat = true,
            turn = CombatTurn.PLAYER,
            activeEnemy = initialEnemy,
            activeEnemyId = initialEnemy.id,
            turnQueue = queue,
            activeEntityIndex = 0,
            playerAp = 6,
            playerMaxAp = 6,
            selectedSkill = CombatSkill.MELEE_STRIKE,
            selectedTargetPos = initialEnemy.position,
            roundNumber = 1,
            logs = listOf(
                "COMBAT_ENGAGED // Tactical Grid Combat Engaged!",
                "TACTICS // Action Points (AP) active: 6 AP per round.",
                "SURFACES // Fire, Poison, Electric Water & Oil surfaces react on grid!",
                "TARGET // ${initialEnemy.name} (${initialEnemy.archetype}) HP: ${initialEnemy.hp}/${initialEnemy.maxHp}"
            )
        )
        log("TACTICAL_COMBAT // Intercepted ${nearbyEnemies.size} hostiles on local grid.")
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
        if (!cs.inCombat || cs.turn != CombatTurn.PLAYER) return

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
        val enemyAtTarget = mutableEnemies[targetPos] ?: cs.activeEnemy

        actionLog.add("EXECUTE // ${skill.displayName} discharged on ($targetX, $targetY). [-${apCost} AP]")

        // Weather Accuracy Modifier Check
        val weatherCondition = _weatherState.value.condition
        if (weatherCondition.accuracyModifier < 1.0f && skill.range > 1 && Random.nextFloat() > weatherCondition.accuracyModifier) {
            actionLog.add("ATMOSPHERIC_MISFIRE // ${weatherCondition.displayName} visibility interference caused ${skill.displayName} to miss target!")
            _combatState.update {
                it.copy(
                    playerAp = newPlayerAp,
                    logs = it.logs + actionLog
                )
            }
            return
        }

        when (skill) {
            CombatSkill.MELEE_STRIKE -> {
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
                actionLog.add("TOXIC // Acid canister burst at ($targetX, $targetY).")
                mutableSurfaces[targetPos] = TileSurface(SurfaceType.POISON, 4)
                enemyAtTarget?.let { applyDamageToEnemy(it, 16, mutableEnemies, actionLog) }
            }
            CombatSkill.SHOCK_PULSE -> {
                actionLog.add("SHOCK // High voltage discharge at ($targetX, $targetY).")
                val isWaterTile = world.isWater(targetX, targetY) || mutableSurfaces[targetPos]?.type == SurfaceType.WATER
                if (isWaterTile) {
                    actionLog.add("CONDUCT // Shock electrified water on tile ($targetX, $targetY)!")
                    mutableSurfaces[targetPos] = TileSurface(SurfaceType.ELECTRIFIED_WATER, 3)
                }
                enemyAtTarget?.let { applyDamageToEnemy(it, 18, mutableEnemies, actionLog) }
            }
            CombatSkill.TELEPORT -> {
                if (!world.walls[targetY][targetX] && !mutableEnemies.containsKey(targetPos)) {
                    _worldState.update { it.copy(playerX = targetX, playerY = targetY) }
                    actionLog.add("TELEPORT // Blink re-positioned chassis to ($targetX, $targetY).")
                } else {
                    actionLog.add("TELEPORT_ERR // Target cell occupied or obstructed.")
                }
            }
            CombatSkill.SHIELD_REPAIR -> {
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

        // Update combat state
        _combatState.update {
            it.copy(
                playerAp = newPlayerAp,
                logs = it.logs + actionLog
            )
        }

        if (mutableEnemies.isEmpty() || checkAllCombatEnemiesDead(cs.turnQueue, mutableEnemies)) {
            log("TACTICAL_VICTORY // All local hostiles neutralized on grid!")
            _combatState.update { CombatState(inCombat = false) }
            return
        }

        if (newPlayerAp <= 0) {
            endPlayerTurn()
        }
    }

    fun movePlayerTacticalInCombat(dx: Int, dy: Int) {
        val cs = _combatState.value
        if (!cs.inCombat || cs.turn != CombatTurn.PLAYER) return

        val world = _worldState.value
        val nx = world.playerX + dx
        val ny = world.playerY + dy
        val targetPos = Pair(nx, ny)

        if (nx !in 0 until world.width || ny !in 0 until world.height || world.walls[ny][nx]) {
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
        _worldState.update { it.copy(playerX = nx, playerY = ny, playerDirection = Pair(dx, dy)) }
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

        if (newAp <= 0) {
            endPlayerTurn()
        }
    }

    fun endPlayerTurn() {
        val cs = _combatState.value
        if (!cs.inCombat) return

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
        viewModelScope.launch(Dispatchers.Default) {
            val cs = _combatState.value
            val world = _worldState.value
            var mutableEnemies = world.enemies.toMutableMap()
            var mutableSurfaces = world.surfaces.toMutableMap()
            val currentPx = world.playerX
            val currentPy = world.playerY

            val enemyLogs = mutableListOf<String>()

            for (enemyId in cs.turnQueue) {
                if (enemyId == "PLAYER") continue

                val enemy = mutableEnemies.values.find { it.id == enemyId } ?: continue
                var eAp = 6
                var ex = enemy.position.first
                var ey = enemy.position.second

                enemyLogs.add("HOSTILE // ${enemy.name} (${enemy.archetype}) taking turn... [AP: 6]")

                while (eAp > 0 && _playerStats.value.hp > 0) {
                    val dist = maxOf(Math.abs(ex - currentPx), Math.abs(ey - currentPy))

                    when (enemy.archetype) {
                        EnemyArchetype.PYRO -> {
                            if (dist <= 4 && eAp >= 3) {
                                enemyLogs.add("FIREBALL // ${enemy.name} launched Fireball at player!")
                                for (dx in -1..1) {
                                    for (dy in -1..1) {
                                        val sx = currentPx + dx
                                        val sy = currentPy + dy
                                        if (sx in 0 until world.width && sy in 0 until world.height) {
                                            mutableSurfaces[Pair(sx, sy)] = TileSurface(SurfaceType.FIRE, 3)
                                        }
                                    }
                                }
                                applyDamageToPlayer(18, enemyLogs)
                                eAp -= 3
                            } else if (dist > 1) {
                                val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, world, mutableEnemies)
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                enemyLogs.add("MOVE // ${enemy.name} moved to ($ex, $ey).")
                                eAp -= 1
                            } else {
                                eAp = 0
                            }
                        }
                        EnemyArchetype.TOXIC -> {
                            if (dist <= 4 && eAp >= 2) {
                                enemyLogs.add("TOXIC // ${enemy.name} fired Toxic Dart at player!")
                                mutableSurfaces[Pair(currentPx, currentPy)] = TileSurface(SurfaceType.POISON, 3)
                                applyDamageToPlayer(14, enemyLogs)
                                eAp -= 2
                            } else if (dist > 1) {
                                val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, world, mutableEnemies)
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                eAp -= 1
                            } else {
                                eAp = 0
                            }
                        }
                        EnemyArchetype.RANGED -> {
                            if (dist <= 5 && eAp >= 2) {
                                enemyLogs.add("SNIPE // ${enemy.name} shot laser at player!")
                                applyDamageToPlayer(16, enemyLogs)
                                eAp -= 2
                            } else {
                                val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, world, mutableEnemies)
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                eAp -= 1
                            }
                        }
                        EnemyArchetype.MELEE -> {
                            if (dist == 1 && eAp >= 2) {
                                enemyLogs.add("MELEE // ${enemy.name} struck player with power blade!")
                                applyDamageToPlayer(20, enemyLogs)
                                eAp -= 2
                            } else if (dist > 1) {
                                val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, world, mutableEnemies)
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                enemyLogs.add("MOVE // ${enemy.name} closed in to ($ex, $ey).")
                                eAp -= 1
                            } else {
                                eAp = 0
                            }
                        }
                    }
                }
            }

            // End of Round Surface Duration Tick & Player AP Recovery
            val updatedSurfaces = mutableMapOf<Pair<Int, Int>, TileSurface>()
            mutableSurfaces.forEach { (pos, surf) ->
                if (surf.duration > 1) {
                    updatedSurfaces[pos] = surf.copy(duration = surf.duration - 1)
                }
            }

            _worldState.update {
                it.copy(
                    enemies = mutableEnemies,
                    surfaces = updatedSurfaces
                )
            }

            val nextRound = cs.roundNumber + 1
            _combatState.update {
                it.copy(
                    turn = CombatTurn.PLAYER,
                    playerAp = 6,
                    roundNumber = nextRound,
                    logs = it.logs + enemyLogs + "--- ROUND $nextRound: YOUR TURN (6 AP) ---"
                )
            }

            checkPlayerDeath()
        }
    }

    private fun getStepTowards(
        ex: Int, ey: Int, tx: Int, ty: Int,
        world: WorldState, enemies: Map<Pair<Int, Int>, Enemy>
    ): Pair<Int, Int> {
        val dx = (tx - ex).coerceIn(-1, 1)
        val dy = (ty - ey).coerceIn(-1, 1)

        val tryX = ex + dx
        val tryY = ey + dy

        if (tryX in 0 until world.width && tryY in 0 until world.height &&
            !world.walls[tryY][tryX] && !enemies.containsKey(Pair(tryX, tryY))) {
            return Pair(tryX, tryY)
        }

        if (dx != 0 && ex + dx in 0 until world.width && !world.walls[ey][ex + dx] && !enemies.containsKey(Pair(ex + dx, ey))) {
            return Pair(ex + dx, ey)
        }

        if (dy != 0 && ey + dy in 0 until world.height && !world.walls[ey + dy][ex] && !enemies.containsKey(Pair(ex, ey + dy))) {
            return Pair(ex, ey + dy)
        }

        return Pair(ex, ey)
    }

    private fun applyDamageToEnemy(
        enemy: Enemy,
        dmg: Int,
        mutableEnemies: MutableMap<Pair<Int, Int>, Enemy>,
        actionLog: MutableList<String>
    ) {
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
        return turnQueue.none { id -> id != "PLAYER" && enemies.values.any { it.id == id } }
    }

    private fun checkPlayerDeath() {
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
            loadFloor(1)
        }
    }

    // --- Interactive Hacking Breach Protocol Minigame ---
    private fun startHackingMinigame(doorPos: Pair<Int, Int>?, lootPos: Pair<Int, Int>?) {
        // Generate a 4x4 matrix of codes
        val codePool = listOf("1C", "55", "E9", "7A", "BD")
        val matrix = List(4) { List(4) { codePool.random() } }
        
        // Target sequence of 2-3 items
        val sequenceSize = 2 + Random.nextInt(2) // 2 or 3
        val sequence = List(sequenceSize) { codePool.random() }

        _hackingState.update {
            HackingMinigameState(
                active = true,
                targetDoorPos = doorPos,
                targetLootPos = lootPos,
                matrix = matrix,
                sequence = sequence,
                buffer = emptyList(),
                isRowSelection = true, // start with choosing any cell in Row 0
                activeIndex = 0, // row 0 is active
                solved = false,
                failed = false,
                selectedCells = emptySet()
            )
        }
    }

    fun clickHackingCell(row: Int, col: Int) {
        val hs = _hackingState.value
        if (!hs.active || hs.solved || hs.failed) return

        // Verify if selection is valid based on alternating Row/Col selection rules
        if (hs.isRowSelection) {
            if (row != hs.activeIndex) return // must click within highlighted row
        } else {
            if (col != hs.activeIndex) return // must click within highlighted col
        }

        // Prevent clicking already selected cell
        val cell = Pair(row, col)
        if (hs.selectedCells.contains(cell)) return

        val selectedCode = hs.matrix[row][col]
        val newBuffer = hs.buffer + selectedCode
        val newSelectedCells = hs.selectedCells + cell

        // Check if buffer contains the target sequence in the correct continuous order
        var isSolved = false
        // A buffer matches if the target sequence is a contiguous sublist of the buffer
        if (newBuffer.size >= hs.sequence.size) {
            for (i in 0..(newBuffer.size - hs.sequence.size)) {
                val subList = newBuffer.subList(i, i + hs.sequence.size)
                if (subList == hs.sequence) {
                    isSolved = true
                    break
                }
            }
        }

        val isFailed = !isSolved && newBuffer.size >= 4 // max 4 buffer size

        if (isSolved) {
            // Success! Unlock door or give loot
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    solved = true
                )
            }
            applyHackingSuccess()
        } else if (isFailed) {
            // Failed
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    failed = true
                )
            }
            log("SEC_ALARM // Matrix breach failed. Intruders detected. Spend Credits or exit to try again.")
        } else {
            // Continue puzzle: Alternates the selection constraint
            _hackingState.update {
                it.copy(
                    buffer = newBuffer,
                    selectedCells = newSelectedCells,
                    isRowSelection = !it.isRowSelection,
                    activeIndex = if (it.isRowSelection) col else row // if row was chosen, next is column of selected cell
                )
            }
        }
    }

    private fun applyHackingSuccess() {
        val hs = _hackingState.value
        val doorPos = hs.targetDoorPos
        val lootPos = hs.targetLootPos

        if (doorPos != null) {
            _worldState.update {
                val newDoors = it.doors.toMutableMap()
                val oldDoor = newDoors[doorPos]
                if (oldDoor != null) {
                    newDoors[doorPos] = oldDoor.copy(isLocked = false, isHacked = true)
                }
                it.copy(doors = newDoors)
            }
            log("BREACH_SUCCESS // Portal safety lock overridden successfully. Path open.")
        }

        // Close minigame automatically after success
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
        log("BREACH_ABORT // Disconnected cyberdeck from portal. Gate remains locked.")
    }

    // --- Inventory Consumables ---
    fun useMedkit() {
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
        val state = _worldState.value
        if (state.playerX == state.exitPosition.first && state.playerY == state.exitPosition.second) {
            val nextFloor = state.currentFloor + 1
            log("SEC_PASS // Accessing lift core... Ascending to Sector F-$nextFloor")
            cacheCurrentFloorState()
            loadFloor(nextFloor)
        } else {
            log("USE_ERR // You are not situated on the elevator lift console (rendered as ⛛).")
        }
    }
}
