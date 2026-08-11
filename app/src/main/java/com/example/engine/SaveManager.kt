package com.example.engine

import android.content.Context
import com.example.data.GameRoomDatabase
import com.example.data.PlayerSaveRepository
import com.example.model.*
import com.squareup.moshi.FromJson
import com.squareup.moshi.ToJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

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
    private val database = GameRoomDatabase.getDatabase(context)
    val repository = PlayerSaveRepository(database.playerSaveDao())

    fun saveGame(slotId: Int, stats: PlayerStats, world: WorldState, weather: WeatherState, questData: String = ""): Boolean {
        return runBlocking(Dispatchers.IO) {
            repository.saveProgress(slotId, stats, world, weather, questData)
        }
    }

    fun loadGame(slotId: Int): GameSaveState? {
        return runBlocking(Dispatchers.IO) {
            repository.loadProgress(slotId)
        }
    }

    fun getSlotMetadata(slotId: Int): SaveSlotMetadata? {
        return runBlocking(Dispatchers.IO) {
            repository.getSlotMetadata(slotId)
        }
    }

    fun deleteSlot(slotId: Int) {
        runBlocking(Dispatchers.IO) {
            repository.deleteSlot(slotId)
        }
    }
}

