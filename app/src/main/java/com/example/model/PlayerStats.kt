package com.example.model

data class PlayerStats(
    val hp: Int = 100,
    val maxHp: Int = 100,
    val shield: Int = 50,
    val maxShield: Int = 50,
    val credits: Int = 150, // Nuyen / Credits
    val exp: Int = 0,
    val level: Int = 1,
    val attributePoints: Int = 0,
    val neuralProcessing: Int = 1,  // Hacking, quick hack power
    val physicalResilience: Int = 1, // Max HP, Max Shield, Defense
    val tacticalReflexes: Int = 1,   // Attack, Crit, AP
    val attack: Int = 12,
    val defense: Int = 5,
    val hackingSkill: Int = 15,
    val medkits: Int = 2,
    val shieldCells: Int = 2,
    val keycards: Int = 0,
    val hasNightVision: Boolean = true,
    val isNightVisionActive: Boolean = false,
    val hasThermalOptics: Boolean = true,
    val isThermalActive: Boolean = false,
    val equippedWeapon: String = "Mono-Wire Razor",
    val weaponModMultiplier: Float = 1.0f
) {
    val expToNextLevel: Int
        get() = level * 100

    fun addExp(amount: Int): Pair<PlayerStats, Int> {
        var currentExp = exp + amount
        var newLevel = level
        var addedPoints = 0
        
        while (currentExp >= newLevel * 100) {
            currentExp -= newLevel * 100
            newLevel++
            addedPoints += 3
        }
        
        val newStats = if (newLevel > level) {
            // Level up triggered!
            val updatedHp = maxHp
            val updatedShield = maxShield
            copy(
                exp = currentExp,
                level = newLevel,
                attributePoints = attributePoints + addedPoints,
                hp = updatedHp,
                shield = updatedShield
            )
        } else {
            copy(exp = currentExp)
        }

        return Pair(newStats, addedPoints)
    }

    fun upgradeAttribute(attributeName: String): PlayerStats {
        if (attributePoints <= 0) return this

        return when (attributeName.uppercase()) {
            "NEURAL", "NEURAL_PROCESSING", "HACKING" -> {
                val newNeural = neuralProcessing + 1
                val newHacking = 15 + (newNeural - 1) * 5
                copy(
                    neuralProcessing = newNeural,
                    hackingSkill = newHacking,
                    attributePoints = attributePoints - 1
                )
            }
            "PHYSICAL", "PHYSICAL_RESILIENCE", "RESILIENCE" -> {
                val newResilience = physicalResilience + 1
                val newMaxHp = 100 + (newResilience - 1) * 15 + (level - 1) * 10
                val newMaxShield = 50 + (newResilience - 1) * 10 + (level - 1) * 5
                val newDef = 5 + (newResilience - 1) * 2
                copy(
                    physicalResilience = newResilience,
                    maxHp = newMaxHp,
                    maxShield = newMaxShield,
                    hp = minOf(hp + 15, newMaxHp),
                    shield = minOf(shield + 10, newMaxShield),
                    defense = newDef,
                    attributePoints = attributePoints - 1
                )
            }
            "TACTICAL", "TACTICAL_REFLEXES", "REFLEXES" -> {
                val newReflexes = tacticalReflexes + 1
                val newAtk = 12 + (newReflexes - 1) * 3
                copy(
                    tacticalReflexes = newReflexes,
                    attack = newAtk,
                    attributePoints = attributePoints - 1
                )
            }
            else -> this
        }
    }
}

