package com.example.model

enum class CombatTurn {
    PLAYER, ENEMY
}

enum class EnemyArchetype {
    MELEE, RANGED, PYRO, TOXIC
}

enum class StatusEffect {
    BURNING, POISONED, SHOCKED, STUNNED
}

enum class CombatSkill(
    val displayName: String,
    val apCost: Int,
    val range: Int,
    val isArea: Boolean = false,
    val description: String
) {
    MELEE_STRIKE("Melee Strike", 2, 1, false, "Close-quarters physical attack (2 AP)"),
    RANGED_SHOT("Ranged Blast", 2, 5, false, "Precision laser shot in line of sight (2 AP)"),
    FIREBALL("Ignite Fireball", 3, 4, true, "Creates 3x3 Fire surface & ignites gas/oil (3 AP)"),
    POISON_DART("Toxic Dart", 2, 4, false, "Deals poison damage & creates Toxic surface (2 AP)"),
    SHOCK_PULSE("Shock Discharge", 2, 4, false, "Electric blast; electrifies water tiles (2 AP)"),
    TELEPORT("Tactical Dash", 2, 4, false, "Teleport to an empty tile (2 AP)"),
    SHIELD_REPAIR("Nanite Shield", 2, 0, false, "Recharges 30 Shield (2 AP)")
}

data class CombatState(
    val inCombat: Boolean = false,
    val turn: CombatTurn = CombatTurn.PLAYER,
    val activeEnemy: Enemy? = null,
    val activeEnemyId: String? = null,
    val turnQueue: List<String> = emptyList(), // e.g. ["PLAYER", "enemy_id_1", ...]
    val activeEntityIndex: Int = 0,
    val playerAp: Int = 6,
    val playerMaxAp: Int = 6,
    val selectedSkill: CombatSkill = CombatSkill.MELEE_STRIKE,
    val selectedTargetPos: Pair<Int, Int>? = null,
    val roundNumber: Int = 1,
    val logs: List<String> = emptyList()
)

