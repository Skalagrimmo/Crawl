package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerSaveDao {
    @Query("SELECT * FROM player_saves WHERE slotId = :slotId")
    suspend fun getSaveBySlot(slotId: Int): PlayerSaveEntity?

    @Query("SELECT * FROM player_saves WHERE slotId = :slotId")
    fun getSaveFlowBySlot(slotId: Int): Flow<PlayerSaveEntity?>

    @Query("SELECT * FROM player_saves ORDER BY slotId ASC")
    fun getAllSavesFlow(): Flow<List<PlayerSaveEntity>>

    @Query("SELECT * FROM player_saves ORDER BY slotId ASC")
    suspend fun getAllSaves(): List<PlayerSaveEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSave(save: PlayerSaveEntity)

    @Query("DELETE FROM player_saves WHERE slotId = :slotId")
    suspend fun deleteSaveBySlot(slotId: Int)

    @Query("DELETE FROM player_saves")
    suspend fun deleteAllSaves()
}
