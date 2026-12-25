package com.example.data

import com.example.engine.PairAdapter
import com.example.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*

class PlayerSaveRepository(private val playerSaveDao: PlayerSaveDao) {

    private val moshi: Moshi = Moshi.Builder()
        .add(PairAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val worldAdapter = moshi.adapter(WorldSaveData::class.java)
    private val weatherAdapter = moshi.adapter(WeatherState::class.java)

    val allSavesFlow: Flow<List<PlayerSaveEntity>> = playerSaveDao.getAllSavesFlow()

    suspend fun saveProgress(
        slotId: Int,
        stats: PlayerStats,
        world: WorldState,
        weather: WeatherState,
        questData: String = ""
    ): Boolean {
        return try {
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

            val worldSaveData = WorldSaveData(
                currentFloor = world.currentFloor,
                zone = world.zone.name,
                playerX = world.playerX,
                playerY = world.playerY,
                width = world.width,
                height = world.height,
                exitPositionX = world.exitPosition.first,
                exitPositionY = world.exitPosition.second,
                enemiesList = world.enemies.map { (pos, e) ->
                    EnemySaveData(
                        x = pos.first,
                        y = pos.second,
                        id = e.id,
                        name = e.name,
                        hp = e.hp,
                        maxHp = e.maxHp,
                        shield = e.shield,
                        maxShield = e.maxShield,
                        attack = e.attack,
                        defense = e.defense,
                        expValue = e.expValue,
                        creditValue = e.creditValue,
                        type = e.type,
                        ap = e.ap,
                        maxAp = e.maxAp,
                        archetype = e.archetype.name,
                        statusEffect = e.statusEffect?.name,
                        statusTurns = e.statusTurns,
                        stance = e.stance.name
                    )
                },
                lootList = world.loot.map { LootSaveData(it.key.first, it.key.second, it.value.name) },
                doorsList = world.doors.map { (pos, d) ->
                    DoorSaveData(
                        x = pos.first,
                        y = pos.second,
                        isLocked = d.isLocked,
                        isOpen = d.isOpen,
                        isHacked = d.isHacked,
                        transitionZone = d.transitionZone?.name,
                        transitionFloor = d.transitionFloor,
                        transitionTargetX = d.transitionTargetPos?.first,
                        transitionTargetY = d.transitionTargetPos?.second
                    )
                },
                surfacesList = world.surfaces.map { (pos, s) ->
                    SurfaceSaveData(
                        x = pos.first,
                        y = pos.second,
                        type = s.type.name,
                        duration = s.duration
                    )
                },
                exploredFlat = world.explored.flatMap { it.toList() },
                wallsFlat = world.walls.flatMap { it.toList() },
                roadFlat = world.roadTiles.flatMap { it.toList() },
                waterFlat = world.waterTiles.flatMap { it.toList() },
                rooms = world.rooms,
                playerDirectionX = world.playerDirection.first,
                playerDirectionY = world.playerDirection.second
            )

            val serializedWorld = worldAdapter.toJson(worldSaveData)
            val serializedWeather = weatherAdapter.toJson(weather)

            val entity = PlayerSaveEntity(
                slotId = slotId,
                timestamp = System.currentTimeMillis(),
                formattedDate = dateStr,
                currentFloor = world.currentFloor,
                zoneName = world.zone.name,
                playerX = world.playerX,
                playerY = world.playerY,
                hp = stats.hp,
                maxHp = stats.maxHp,
                shield = stats.shield,
                maxShield = stats.maxShield,
                exp = stats.exp,
                level = stats.level,
                attributePoints = stats.attributePoints,
                neuralProcessing = stats.neuralProcessing,
                physicalResilience = stats.physicalResilience,
                tacticalReflexes = stats.tacticalReflexes,
                attack = stats.attack,
                defense = stats.defense,
                hackingSkill = stats.hackingSkill,
                credits = stats.credits,
                medkits = stats.medkits,
                shieldCells = stats.shieldCells,
                keycards = stats.keycards,
                equippedWeapon = stats.equippedWeapon,
                weaponModMultiplier = stats.weaponModMultiplier,
                hasNightVision = stats.hasNightVision,
                isNightVisionActive = stats.isNightVisionActive,
                hasThermalOptics = stats.hasThermalOptics,
                isThermalActive = stats.isThermalActive,
                serializedWorldData = serializedWorld,
                serializedWeatherData = serializedWeather,
                serializedQuestData = questData
            )

            playerSaveDao.insertOrUpdateSave(entity)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun loadProgress(slotId: Int): GameSaveState? {
        val entity = playerSaveDao.getSaveBySlot(slotId) ?: return null
        return try {
            val worldSaveData = worldAdapter.fromJson(entity.serializedWorldData) ?: return null
            val weatherState = weatherAdapter.fromJson(entity.serializedWeatherData) ?: WeatherState()

            val metadata = SaveSlotMetadata(
                slotId = entity.slotId,
                timestamp = entity.timestamp,
                formattedDate = entity.formattedDate,
                floorNumber = entity.currentFloor,
                zoneName = entity.zoneName,
                playerLevel = entity.level,
                playerHp = entity.hp,
                playerMaxHp = entity.maxHp,
                playerWeapon = entity.equippedWeapon
            )

            val playerStats = PlayerStats(
                hp = entity.hp,
                maxHp = entity.maxHp,
                shield = entity.shield,
                maxShield = entity.maxShield,
                credits = entity.credits,
                exp = entity.exp,
                level = entity.level,
                attributePoints = entity.attributePoints,
                neuralProcessing = entity.neuralProcessing,
                physicalResilience = entity.physicalResilience,
                tacticalReflexes = entity.tacticalReflexes,
                attack = entity.attack,
                defense = entity.defense,
                hackingSkill = entity.hackingSkill,
                medkits = entity.medkits,
                shieldCells = entity.shieldCells,
                keycards = entity.keycards,
                hasNightVision = entity.hasNightVision,
                isNightVisionActive = entity.isNightVisionActive,
                hasThermalOptics = entity.hasThermalOptics,
                isThermalActive = entity.isThermalActive,
                equippedWeapon = entity.equippedWeapon,
                weaponModMultiplier = entity.weaponModMultiplier
            )

            GameSaveState(
                metadata = metadata,
                playerStats = playerStats,
                worldStateData = worldSaveData,
                weatherState = weatherState,
                serializedQuestData = entity.serializedQuestData
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getSlotMetadata(slotId: Int): SaveSlotMetadata? {
        val entity = playerSaveDao.getSaveBySlot(slotId) ?: return null
        return SaveSlotMetadata(
            slotId = entity.slotId,
            timestamp = entity.timestamp,
            formattedDate = entity.formattedDate,
            floorNumber = entity.currentFloor,
            zoneName = entity.zoneName,
            playerLevel = entity.level,
            playerHp = entity.hp,
            playerMaxHp = entity.maxHp,
            playerWeapon = entity.equippedWeapon
        )
    }

    suspend fun deleteSlot(slotId: Int) {
        playerSaveDao.deleteSaveBySlot(slotId)
    }
}
