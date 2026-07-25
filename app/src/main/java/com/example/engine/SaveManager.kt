package com.example.engine

import android.content.Context
import android.content.SharedPreferences
import com.example.model.*
import com.squareup.moshi.FromJson
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.*

class PairAdapter {
    @ToJson
    fun toJson(pair: Pair<Int, Int>): String {
        return "${pair.first},${pair.second}"
    }

    @FromJson
    fun fromJson(json: String): Pair<Int, Int> {
        val parts = json.split(",")
        return Pair(parts[0].toInt(), parts[1].toInt())
    }
}

class SaveManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("cyber_dungeon_save_slots", Context.MODE_PRIVATE)
    private val moshi: Moshi = Moshi.Builder()
        .add(PairAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()
    
    private val jsonAdapter = moshi.adapter(GameSaveState::class.java)

    fun saveGame(slotId: Int, stats: PlayerStats, world: WorldState, weather: WeatherState): Boolean {
        return try {
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
            val metadata = SaveSlotMetadata(
                slotId = slotId,
                timestamp = System.currentTimeMillis(),
                formattedDate = dateStr,
                floorNumber = world.currentFloor,
                zoneName = world.zone.name,
                playerLevel = stats.level,
                playerHp = stats.hp,
                playerMaxHp = stats.maxHp,
                playerWeapon = stats.equippedWeapon
            )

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
                        statusTurns = e.statusTurns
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
                waterFlat = world.waterTiles.flatMap { it.toList() }
            )

            val saveState = GameSaveState(
                metadata = metadata,
                playerStats = stats,
                worldStateData = worldSaveData,
                weatherState = weather
            )

            val json = jsonAdapter.toJson(saveState)
            prefs.edit().putString("slot_$slotId", json).apply()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun loadGame(slotId: Int): GameSaveState? {
        val json = prefs.getString("slot_$slotId", null) ?: return null
        return try {
            jsonAdapter.fromJson(json)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun getSlotMetadata(slotId: Int): SaveSlotMetadata? {
        val json = prefs.getString("slot_$slotId", null) ?: return null
        return try {
            val saveState = jsonAdapter.fromJson(json)
            saveState?.metadata
        } catch (e: Exception) {
            null
        }
    }

    fun deleteSlot(slotId: Int) {
        prefs.edit().remove("slot_$slotId").apply()
    }
}
