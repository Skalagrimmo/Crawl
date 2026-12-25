package com.example.model

data class SaveSlotMetadata(
    val slotId: Int,
    val timestamp: Long,
    val formattedDate: String,
    val floorNumber: Int,
    val zoneName: String,
    val playerLevel: Int,
    val playerHp: Int,
    val playerMaxHp: Int,
    val playerWeapon: String
)

data class WorldSaveData(
    val currentFloor: Int,
    val zone: String,
    val playerX: Int,
    val playerY: Int,
    val width: Int,
    val height: Int,
    val exitPositionX: Int,
    val exitPositionY: Int,
    val enemiesList: List<EnemySaveData>,
    val lootList: List<LootSaveData>,
    val doorsList: List<DoorSaveData>,
    val surfacesList: List<SurfaceSaveData>,
    val exploredFlat: List<Boolean>,
    val wallsFlat: List<Boolean>,
    val roadFlat: List<Boolean>,
    val waterFlat: List<Boolean>,
    val rooms: List<RoomData> = emptyList(),
    val playerDirectionX: Int = 0,
    val playerDirectionY: Int = 1
)

data class EnemySaveData(
    val x: Int,
    val y: Int,
    val id: String,
    val name: String,
    val hp: Int,
    val maxHp: Int,
    val shield: Int,
    val maxShield: Int,
    val attack: Int,
    val defense: Int,
    val expValue: Int,
    val creditValue: Int,
    val type: String,
    val ap: Int = 6,
    val maxAp: Int = 6,
    val archetype: String = "MELEE",
    val statusEffect: String? = null,
    val statusTurns: Int = 0,
    val stance: String = "TACTICAL"
)

data class LootSaveData(
    val x: Int,
    val y: Int,
    val lootType: String
)

data class DoorSaveData(
    val x: Int,
    val y: Int,
    val isLocked: Boolean,
    val isOpen: Boolean,
    val isHacked: Boolean,
    val transitionZone: String? = null,
    val transitionFloor: Int? = null,
    val transitionTargetX: Int? = null,
    val transitionTargetY: Int? = null
)

data class SurfaceSaveData(
    val x: Int,
    val y: Int,
    val type: String,
    val duration: Int
)

data class GameSaveState(
    val metadata: SaveSlotMetadata,
    val playerStats: PlayerStats,
    val worldStateData: WorldSaveData,
    val weatherState: WeatherState,
    val serializedQuestData: String = ""
)
