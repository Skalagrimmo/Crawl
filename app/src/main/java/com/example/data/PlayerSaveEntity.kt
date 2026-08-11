package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_saves")
data class PlayerSaveEntity(
    @PrimaryKey val slotId: Int, // 1, 2, 3 for save slots, 0 for auto-save/latest progress
    val timestamp: Long,
    val formattedDate: String,
    
    // Player Map Position & Floor
    val currentFloor: Int,
    val zoneName: String,
    val playerX: Int,
    val playerY: Int,

    // Character Stats
    val hp: Int,
    val maxHp: Int,
    val shield: Int,
    val maxShield: Int,
    val exp: Int,
    val level: Int,
    val attributePoints: Int,
    val neuralProcessing: Int,
    val physicalResilience: Int,
    val tacticalReflexes: Int,
    val attack: Int,
    val defense: Int,
    val hackingSkill: Int,

    // Inventory & Equipment State
    val credits: Int,
    val medkits: Int,
    val shieldCells: Int,
    val keycards: Int,
    val equippedWeapon: String,
    val weaponModMultiplier: Float,
    val hasNightVision: Boolean,
    val isNightVisionActive: Boolean,
    val hasThermalOptics: Boolean,
    val isThermalActive: Boolean,

    // Full Serialized World, Weather & Quest State
    val serializedWorldData: String,
    val serializedWeatherData: String,
    val serializedQuestData: String = ""
)
