package com.example.engine

import com.example.model.CombatSkill
import com.example.model.CombatState
import com.example.model.CombatTurn
import com.example.model.Enemy
import com.example.model.EnemyArchetype
import com.example.model.EnemyStance
import com.example.model.PlayerStats
import com.example.model.StatusEffect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Represents an active status effect on a combatant.
 */
data class ActiveStatusEffect(
    val effect: StatusEffect,
    var durationTurns: Int,
    val damagePerTurn: Int = 5
)

/**
 * State of a single entity (player or enemy) participating in combat.
 */
data class CombatantState(
    val id: String,
    val name: String,
    val isPlayer: Boolean,
    var hp: Int,
    var maxHp: Int,
    var shield: Int,
    var maxShield: Int,
    val attack: Int,
    val defense: Int,
    var ap: Int,
    val maxAp: Int,
    var position: Pair<Int, Int>,
    val archetype: EnemyArchetype = EnemyArchetype.MELEE,
    val expValue: Int = 0,
    val creditValue: Int = 0,
    val statusEffects: MutableList<ActiveStatusEffect> = mutableListOf(),
    var isDefending: Boolean = false,
    var stance: EnemyStance = EnemyStance.TACTICAL
) {
    val isAlive: Boolean get() = hp > 0

    fun hasStatus(effect: StatusEffect): Boolean =
        statusEffects.any { it.effect == effect }
}

/**
 * Item types usable in combat.
 */
enum class CombatItemType(val displayName: String, val apCost: Int) {
    MEDKIT("Nanite Medkit", 2),
    SHIELD_CELL("Shield Battery", 2),
    STIM_PACK("Neuro-Stimulant", 1)
}

/**
 * Combat action types supported by the queue engine.
 */
sealed class CombatAction {
    abstract val actorId: String
    abstract val apCost: Int

    data class MoveAction(
        override val actorId: String,
        val targetPos: Pair<Int, Int>,
        override val apCost: Int = 2
    ) : CombatAction()

    data class MeleeAttackAction(
        override val actorId: String,
        val targetId: String,
        val baseDamage: Int = 15,
        override val apCost: Int = 2
    ) : CombatAction()

    data class SkillAction(
        override val actorId: String,
        val targetId: String?,
        val targetPos: Pair<Int, Int>?,
        val skill: CombatSkill,
        override val apCost: Int = skill.apCost
    ) : CombatAction()

    data class UseItemAction(
        override val actorId: String,
        val itemType: CombatItemType,
        override val apCost: Int = itemType.apCost
    ) : CombatAction()

    data class DefendAction(
        override val actorId: String,
        override val apCost: Int = 1
    ) : CombatAction()

    data class SkipTurnAction(
        override val actorId: String,
        override val apCost: Int = 0
    ) : CombatAction()
}

/**
 * Outcome of applying damage to a combatant.
 */
data class DamageResult(
    val targetId: String,
    val targetName: String,
    val rawDamage: Int,
    val shieldDamage: Int,
    val hpDamage: Int,
    val remainingShield: Int,
    val remainingHp: Int,
    val isCrit: Boolean,
    val statusApplied: StatusEffect?,
    val isKilled: Boolean
)

/**
 * Result of executing a queued combat action.
 */
data class ActionResult(
    val action: CombatAction,
    val success: Boolean,
    val logMessage: String,
    val damageResults: List<DamageResult> = emptyList(),
    val hpRestored: Int = 0,
    val shieldRestored: Int = 0,
    val apRestored: Int = 0
)

/**
 * Status check for overall combat session.
 */
enum class CombatOutcome {
    IN_PROGRESS,
    PLAYER_VICTORY,
    PLAYER_DEFEAT
}

/**
 * Turn-Based Combat System Engine.
 * Manages player/enemy combat states, HP/Shield tracking, initiative order,
 * status effects, action queuing, and turn-resolution steps.
 */
class TurnBasedCombatEngine {

    val combatants: MutableMap<String, CombatantState> = mutableMapOf()
    val actionQueue: ArrayDeque<CombatAction> = ArrayDeque()
    val turnOrder: MutableList<String> = mutableListOf()
    val combatLogs: MutableList<String> = mutableListOf()

    var activeActorIndex: Int = 0
    var roundNumber: Int = 1
    var isCombatActive: Boolean = false
        private set

    val currentActorId: String?
        get() = if (turnOrder.isNotEmpty() && activeActorIndex in turnOrder.indices) {
            turnOrder[activeActorIndex]
        } else null

    val playerState: CombatantState?
        get() = combatants["PLAYER"]

    /**
     * Initializes a combat session between player stats and a list of enemies.
     */
    fun startCombatSession(
        playerStats: PlayerStats,
        playerPosition: Pair<Int, Int>,
        enemies: List<Enemy>
    ): TurnBasedCombatEngine {
        combatants.clear()
        actionQueue.clear()
        turnOrder.clear()
        combatLogs.clear()
        roundNumber = 1
        activeActorIndex = 0

        // Create player combatant
        val playerCombatant = CombatantState(
            id = "PLAYER",
            name = "Cyber-Operative",
            isPlayer = true,
            hp = playerStats.hp,
            maxHp = playerStats.maxHp,
            shield = playerStats.shield,
            maxShield = playerStats.maxShield,
            attack = playerStats.attack,
            defense = playerStats.defense,
            ap = 6,
            maxAp = 6,
            position = playerPosition
        )
        combatants["PLAYER"] = playerCombatant
        turnOrder.add("PLAYER")

        // Create enemy combatants
        enemies.filter { it.hp > 0 }.forEach { enemy ->
            val enemyCombatant = CombatantState(
                id = enemy.id,
                name = enemy.name,
                isPlayer = false,
                hp = enemy.hp,
                maxHp = enemy.maxHp,
                shield = enemy.shield,
                maxShield = enemy.maxShield,
                attack = enemy.attack,
                defense = enemy.defense,
                ap = enemy.ap,
                maxAp = enemy.maxAp,
                position = enemy.position,
                archetype = enemy.archetype,
                expValue = enemy.expValue,
                creditValue = enemy.creditValue
            )
            combatants[enemy.id] = enemyCombatant
            turnOrder.add(enemy.id)
        }

        isCombatActive = true
        logEvent("COMBAT_ENGAGED // Tactical Turn-Based Combat Initialized! (${enemies.size} hostiles)")
        logEvent("QUEUE // Combat action queue open. ${playerCombatant.name} turn.")
        
        return this
    }

    /**
     * Queues a combat action into the action queue.
     */
    fun enqueueAction(action: CombatAction): Boolean {
        val actor = combatants[action.actorId] ?: return false
        if (!actor.isAlive) {
            logEvent("ERROR // Cannot queue action for defeated combatant ${action.actorId}")
            return false
        }
        if (actor.ap < action.apCost) {
            logEvent("INSUFFICIENT_AP // ${actor.name} needs ${action.apCost} AP (Has: ${actor.ap} AP)")
            return false
        }

        actionQueue.addLast(action)
        logEvent("ACTION_QUEUED // ${actor.name} queued ${action::class.simpleName} (Cost: ${action.apCost} AP)")
        return true
    }

    /**
     * Queues multiple actions at once.
     */
    fun enqueueActions(actions: List<CombatAction>) {
        actions.forEach { enqueueAction(it) }
    }

    /**
     * Peeks at the next action in the queue without dequeuing it.
     */
    fun peekNextAction(): CombatAction? = actionQueue.firstOrNull()

    /**
     * Clears all pending actions from the queue.
     */
    fun clearActionQueue() {
        actionQueue.clear()
        logEvent("QUEUE_CLEARED // Action queue reset.")
    }

    /**
     * Resolves and executes the next queued action.
     */
    fun processNextAction(): ActionResult? {
        if (actionQueue.isEmpty()) return null

        val action = actionQueue.removeFirst()
        val actor = combatants[action.actorId] ?: return ActionResult(
            action = action,
            success = false,
            logMessage = "Target entity non-existent."
        )

        if (!actor.isAlive) {
            return ActionResult(
                action = action,
                success = false,
                logMessage = "${actor.name} is incapacitated."
            )
        }

        if (actor.ap < action.apCost) {
            return ActionResult(
                action = action,
                success = false,
                logMessage = "Insufficient AP for ${actor.name}."
            )
        }

        // Deduct AP
        actor.ap -= action.apCost

        return when (action) {
            is CombatAction.MoveAction -> executeMoveAction(actor, action)
            is CombatAction.MeleeAttackAction -> executeMeleeAttackAction(actor, action)
            is CombatAction.SkillAction -> executeSkillAction(actor, action)
            is CombatAction.UseItemAction -> executeUseItemAction(actor, action)
            is CombatAction.DefendAction -> executeDefendAction(actor, action)
            is CombatAction.SkipTurnAction -> executeSkipTurnAction(actor, action)
        }
    }

    /**
     * Resolves all currently queued actions in order.
     */
    fun processAllActions(): List<ActionResult> {
        val results = mutableListOf<ActionResult>()
        while (actionQueue.isNotEmpty()) {
            val res = processNextAction()
            if (res != null) {
                results.add(res)
            }
        }
        return results
    }

    // --- Action Implementation Routines ---

    private fun executeMoveAction(actor: CombatantState, action: CombatAction.MoveAction): ActionResult {
        actor.position = action.targetPos
        val msg = "MOVE // ${actor.name} moved to position (${action.targetPos.first}, ${action.targetPos.second})."
        logEvent(msg)
        return ActionResult(action, true, msg)
    }

    private fun executeMeleeAttackAction(actor: CombatantState, action: CombatAction.MeleeAttackAction): ActionResult {
        val target = combatants[action.targetId] ?: return ActionResult(action, false, "Target missing.")
        
        val isCrit = Random.nextFloat() < 0.15f
        val critMult = if (isCrit) 1.5f else 1.0f
        val rawDamage = ((actor.attack + action.baseDamage) * critMult).toInt()

        val damageRes = applyDamageToTarget(target, rawDamage, isCrit)
        val msg = "ATTACK // ${actor.name} hit ${target.name} for ${damageRes.hpDamage} HP (${damageRes.shieldDamage} Shield absorbed)${if (isCrit) " [CRITICAL!]" else ""}"
        logEvent(msg)

        return ActionResult(action, true, msg, listOf(damageRes))
    }

    private fun executeSkillAction(actor: CombatantState, action: CombatAction.SkillAction): ActionResult {
        val skill = action.skill
        val damageResults = mutableListOf<DamageResult>()
        var hpHealed = 0
        var shieldRestored = 0

        val msg = when (skill) {
            CombatSkill.MELEE_STRIKE -> {
                val target = combatants[action.targetId]
                if (target != null) {
                    val res = applyDamageToTarget(target, actor.attack + 18, Random.nextFloat() < 0.2f)
                    damageResults.add(res)
                    "SKILL [Melee Strike] // ${actor.name} strikes ${target.name} for ${res.hpDamage} HP."
                } else "Target lost."
            }
            CombatSkill.RANGED_SHOT -> {
                val target = combatants[action.targetId]
                if (target != null) {
                    val res = applyDamageToTarget(target, actor.attack + 12, Random.nextFloat() < 0.25f)
                    damageResults.add(res)
                    "SKILL [Ranged Blast] // ${actor.name} fires laser at ${target.name} dealing ${res.hpDamage} HP."
                } else "Target lost."
            }
            CombatSkill.FIREBALL -> {
                val target = combatants[action.targetId]
                if (target != null) {
                    val res = applyDamageToTarget(target, actor.attack + 25, false, StatusEffect.BURNING)
                    damageResults.add(res)
                    "SKILL [Ignite Fireball] // Explosive blast hits ${target.name} dealing ${res.hpDamage} HP (BURNING applied)!"
                } else "Fireball exploded in target area."
            }
            CombatSkill.POISON_DART -> {
                val target = combatants[action.targetId]
                if (target != null) {
                    val res = applyDamageToTarget(target, actor.attack + 10, false, StatusEffect.POISONED)
                    damageResults.add(res)
                    "SKILL [Toxic Dart] // Poison dart hits ${target.name} (POISONED applied)."
                } else "Target lost."
            }
            CombatSkill.SHOCK_PULSE -> {
                val target = combatants[action.targetId]
                if (target != null) {
                    val res = applyDamageToTarget(target, actor.attack + 14, false, StatusEffect.SHOCKED)
                    damageResults.add(res)
                    "SKILL [Shock Discharge] // Electric arc shocks ${target.name} (SHOCKED applied)."
                } else "Target lost."
            }
            CombatSkill.TELEPORT -> {
                if (action.targetPos != null) {
                    actor.position = action.targetPos
                    "SKILL [Tactical Dash] // ${actor.name} teleported to (${action.targetPos.first}, ${action.targetPos.second})."
                } else "Invalid dash target."
            }
            CombatSkill.SHIELD_REPAIR -> {
                shieldRestored = restoreShield(actor.id, 35)
                "SKILL [Nanite Shield] // ${actor.name} recharges $shieldRestored Shield."
            }
        }

        logEvent(msg)
        return ActionResult(
            action = action,
            success = true,
            logMessage = msg,
            damageResults = damageResults,
            hpRestored = hpHealed,
            shieldRestored = shieldRestored
        )
    }

    private fun executeUseItemAction(actor: CombatantState, action: CombatAction.UseItemAction): ActionResult {
        var hpHealed = 0
        var shieldRestored = 0
        var apRestored = 0

        val msg = when (action.itemType) {
            CombatItemType.MEDKIT -> {
                hpHealed = healCombatant(actor.id, 50)
                "ITEM [Medkit] // ${actor.name} restores $hpHealed HP."
            }
            CombatItemType.SHIELD_CELL -> {
                shieldRestored = restoreShield(actor.id, 40)
                "ITEM [Shield Battery] // ${actor.name} recharges $shieldRestored Shield."
            }
            CombatItemType.STIM_PACK -> {
                actor.ap = min(actor.maxAp, actor.ap + 3)
                apRestored = 3
                "ITEM [Stim Pack] // ${actor.name} gains +3 AP."
            }
        }

        logEvent(msg)
        return ActionResult(action, true, msg, hpRestored = hpHealed, shieldRestored = shieldRestored, apRestored = apRestored)
    }

    private fun executeDefendAction(actor: CombatantState, action: CombatAction.DefendAction): ActionResult {
        actor.isDefending = true
        val msg = "DEFEND // ${actor.name} adopts a defensive brace stance (+50% Defense next hit)."
        logEvent(msg)
        return ActionResult(action, true, msg)
    }

    private fun executeSkipTurnAction(actor: CombatantState, action: CombatAction.SkipTurnAction): ActionResult {
        val msg = "PASS // ${actor.name} skipped remaining actions."
        logEvent(msg)
        return ActionResult(action, true, msg)
    }

    // --- Damage & Healing Core Engine ---

    /**
     * Calculates damage absorption (Shield first, then HP) with defense modifiers.
     */
    fun applyDamageToTarget(
        target: CombatantState,
        rawDamage: Int,
        isCrit: Boolean = false,
        statusToApply: StatusEffect? = null
    ): DamageResult {
        val defMult = if (target.isDefending) 1.5f else 1.0f
        val netDefense = (target.defense * defMult).toInt()
        val damageAfterArmor = max(1, rawDamage - netDefense)

        var currentShield = target.shield
        var currentHp = target.hp

        val shieldAbsorbed = min(currentShield, damageAfterArmor)
        val hpDamage = max(0, damageAfterArmor - shieldAbsorbed)

        target.shield = max(0, currentShield - shieldAbsorbed)
        target.hp = max(0, currentHp - hpDamage)
        target.isDefending = false // Consume defend stance

        if (statusToApply != null && target.isAlive) {
            applyStatusEffect(target.id, statusToApply, 2, 8)
        }

        return DamageResult(
            targetId = target.id,
            targetName = target.name,
            rawDamage = rawDamage,
            shieldDamage = shieldAbsorbed,
            hpDamage = hpDamage,
            remainingShield = target.shield,
            remainingHp = target.hp,
            isCrit = isCrit,
            statusApplied = statusToApply,
            isKilled = !target.isAlive
        )
    }

    /**
     * Restores HP for a combatant, bounded by maxHp.
     */
    fun healCombatant(targetId: String, amount: Int): Int {
        val target = combatants[targetId] ?: return 0
        val previousHp = target.hp
        target.hp = min(target.maxHp, target.hp + amount)
        return target.hp - previousHp
    }

    /**
     * Restores Shield for a combatant, bounded by maxShield.
     */
    fun restoreShield(targetId: String, amount: Int): Int {
        val target = combatants[targetId] ?: return 0
        val previousShield = target.shield
        target.shield = min(target.maxShield, target.shield + amount)
        return target.shield - previousShield
    }

    /**
     * Applies a status effect (BURNING, POISONED, SHOCKED, STUNNED) to a target.
     */
    fun applyStatusEffect(targetId: String, effect: StatusEffect, duration: Int = 2, dpt: Int = 6) {
        val target = combatants[targetId] ?: return
        val existing = target.statusEffects.firstOrNull { it.effect == effect }
        if (existing != null) {
            existing.durationTurns = max(existing.durationTurns, duration)
        } else {
            target.statusEffects.add(ActiveStatusEffect(effect, duration, dpt))
        }
    }

    // --- Turn & Round Life-Cycle Management ---

    /**
     * Processes start of turn logic for the current entity (AP reset, status ticks).
     */
    fun processTurnStart(actorId: String): List<String> {
        val actor = combatants[actorId] ?: return emptyList()
        if (!actor.isAlive) return emptyList()

        val logs = mutableListOf<String>()

        // Reset AP
        actor.ap = actor.maxAp
        actor.isDefending = false

        // Process status effects
        val iterator = actor.statusEffects.iterator()
        while (iterator.hasNext()) {
            val status = iterator.next()
            when (status.effect) {
                StatusEffect.BURNING -> {
                    val dmg = applyDamageToTarget(actor, status.damagePerTurn)
                    logs.add("STATUS [BURNING] // ${actor.name} takes ${dmg.hpDamage} fire damage!")
                }
                StatusEffect.POISONED -> {
                    val dmg = applyDamageToTarget(actor, status.damagePerTurn)
                    logs.add("STATUS [POISONED] // ${actor.name} takes ${dmg.hpDamage} poison damage!")
                }
                StatusEffect.SHOCKED -> {
                    actor.ap = max(0, actor.ap - 2)
                    logs.add("STATUS [SHOCKED] // ${actor.name} loses 2 AP from EMP discharge.")
                }
                StatusEffect.STUNNED -> {
                    actor.ap = 0
                    logs.add("STATUS [STUNNED] // ${actor.name} is incapacitated this turn.")
                }
            }
            status.durationTurns -= 1
            if (status.durationTurns <= 0) {
                iterator.remove()
                logs.add("STATUS_EXPIRED // ${status.effect} on ${actor.name} has dissipated.")
            }
        }

        logs.forEach { logEvent(it) }
        return logs
    }

    /**
     * Advances turn to the next living combatant in turnOrder queue.
     */
    fun endTurn(): String {
        if (turnOrder.isEmpty()) return "Combat empty."

        // Remove dead non-player combatants from initiative queue
        turnOrder.removeAll { id -> id != "PLAYER" && combatants[id]?.isAlive == false }

        var nextIndex = (activeActorIndex + 1) % turnOrder.size
        if (nextIndex == 0) {
            roundNumber++
            logEvent("ROUND_ADVANCE // Entering Tactical Round #$roundNumber")
        }
        activeActorIndex = nextIndex

        val nextActorId = turnOrder[activeActorIndex]
        processTurnStart(nextActorId)

        val nextActor = combatants[nextActorId]
        val name = nextActor?.name ?: "Unknown"
        val log = "TURN // Shifted turn initiative to $name ($nextActorId)"
        logEvent(log)
        return log
    }

    /**
     * AI Decision Generator for hostile entities with dynamic stance selection.
     */
    fun generateEnemyAiAction(enemyId: String): CombatAction? {
        val enemy = combatants[enemyId] ?: return null
        val player = combatants["PLAYER"] ?: return null
        if (!enemy.isAlive || enemy.ap < 1) return null

        val dist = maxOf(abs(enemy.position.first - player.position.first), abs(enemy.position.second - player.position.second))
        val playerHpRatio = player.hp.toFloat() / max(1, player.maxHp).toFloat()
        val enemyHpRatio = enemy.hp.toFloat() / max(1, enemy.maxHp).toFloat()
        val playerShield = player.shield

        // Evaluate and switch Stance based on combat state & player health
        val targetStance = when {
            playerHpRatio <= 0.30f -> EnemyStance.SURGE
            playerHpRatio <= 0.55f || playerShield == 0 -> EnemyStance.AGGRESSIVE
            enemyHpRatio <= 0.35f || (playerHpRatio >= 0.75f && enemy.shield < enemy.maxShield / 2) -> EnemyStance.DEFENSIVE
            else -> EnemyStance.TACTICAL
        }

        if (enemy.stance != targetStance) {
            val oldStance = enemy.stance
            enemy.stance = targetStance
            logEvent("AI STANCE SHIFT // ${enemy.name} shifted stance: ${oldStance.displayName} ➔ ${targetStance.displayName}")
        }

        // Stance-driven Decision Matrix
        return when (enemy.stance) {
            EnemyStance.DEFENSIVE -> {
                if (enemy.shield < enemy.maxShield / 2 && enemy.ap >= 2) {
                    CombatAction.SkillAction(enemyId, enemyId, enemy.position, CombatSkill.SHIELD_REPAIR)
                } else if (dist <= 1 && (enemy.archetype == EnemyArchetype.RANGED || enemy.archetype == EnemyArchetype.TOXIC)) {
                    // Try stepping back to maintain distance
                    val dx = (enemy.position.first - player.position.first).coerceIn(-1, 1)
                    val dy = (enemy.position.second - player.position.second).coerceIn(-1, 1)
                    val retreatPos = Pair(enemy.position.first + dx, enemy.position.second + dy)
                    CombatAction.MoveAction(enemyId, retreatPos)
                } else if (enemy.ap >= 1) {
                    CombatAction.DefendAction(enemyId)
                } else {
                    CombatAction.SkipTurnAction(enemyId)
                }
            }

            EnemyStance.AGGRESSIVE, EnemyStance.SURGE -> {
                val bonusDmg = if (enemy.stance == EnemyStance.SURGE) (enemy.attack * 0.35f).toInt() else (enemy.attack * 0.15f).toInt()
                when (enemy.archetype) {
                    EnemyArchetype.MELEE -> {
                        if (dist <= 1) {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack + bonusDmg)
                        } else {
                            val dx = (player.position.first - enemy.position.first).coerceIn(-1, 1)
                            val dy = (player.position.second - enemy.position.second).coerceIn(-1, 1)
                            CombatAction.MoveAction(enemyId, Pair(enemy.position.first + dx, enemy.position.second + dy))
                        }
                    }
                    EnemyArchetype.RANGED -> {
                        if (dist <= 6) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.RANGED_SHOT)
                        } else {
                            val dx = (player.position.first - enemy.position.first).coerceIn(-1, 1)
                            val dy = (player.position.second - enemy.position.second).coerceIn(-1, 1)
                            CombatAction.MoveAction(enemyId, Pair(enemy.position.first + dx, enemy.position.second + dy))
                        }
                    }
                    EnemyArchetype.PYRO -> {
                        if (dist <= 5 && enemy.ap >= 3) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.FIREBALL)
                        } else {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack + bonusDmg)
                        }
                    }
                    EnemyArchetype.TOXIC -> {
                        if (dist <= 4 && enemy.ap >= 2) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.POISON_DART)
                        } else {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack + bonusDmg)
                        }
                    }
                }
            }

            EnemyStance.TACTICAL -> {
                when (enemy.archetype) {
                    EnemyArchetype.MELEE -> {
                        if (dist <= 1) {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack)
                        } else {
                            val dx = (player.position.first - enemy.position.first).coerceIn(-1, 1)
                            val dy = (player.position.second - enemy.position.second).coerceIn(-1, 1)
                            CombatAction.MoveAction(enemyId, Pair(enemy.position.first + dx, enemy.position.second + dy))
                        }
                    }
                    EnemyArchetype.RANGED -> {
                        if (dist <= 5) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.RANGED_SHOT)
                        } else {
                            val dx = (player.position.first - enemy.position.first).coerceIn(-1, 1)
                            val dy = (player.position.second - enemy.position.second).coerceIn(-1, 1)
                            CombatAction.MoveAction(enemyId, Pair(enemy.position.first + dx, enemy.position.second + dy))
                        }
                    }
                    EnemyArchetype.PYRO -> {
                        if (dist <= 4 && enemy.ap >= 3) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.FIREBALL)
                        } else {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack)
                        }
                    }
                    EnemyArchetype.TOXIC -> {
                        if (dist <= 4) {
                            CombatAction.SkillAction(enemyId, "PLAYER", player.position, CombatSkill.POISON_DART)
                        } else {
                            CombatAction.MeleeAttackAction(enemyId, "PLAYER", baseDamage = enemy.attack)
                        }
                    }
                }
            }
        }
    }

    /**
     * Checks if player has won or been defeated.
     */
    fun checkCombatOutcome(): CombatOutcome {
        val player = combatants["PLAYER"]
        if (player == null || !player.isAlive) {
            isCombatActive = false
            logEvent("COMBAT_ENDED // Player incapacitated. DEFEAT!")
            return CombatOutcome.PLAYER_DEFEAT
        }

        val livingEnemies = combatants.values.filter { !it.isPlayer && it.isAlive }
        if (livingEnemies.isEmpty()) {
            isCombatActive = false
            logEvent("COMBAT_ENDED // All hostiles neutralized. VICTORY!")
            return CombatOutcome.PLAYER_VICTORY
        }

        return CombatOutcome.IN_PROGRESS
    }

    /**
     * Exports the engine state to the application's `CombatState` view model data model.
     */
    fun toCombatState(): CombatState {
        val activeId = currentActorId
        val activeEnemyState = if (activeId != null && activeId != "PLAYER") combatants[activeId] else combatants.values.firstOrNull { !it.isPlayer && it.isAlive }
        
        val activeEnemyModel = activeEnemyState?.let {
            Enemy(
                id = it.id,
                name = it.name,
                hp = it.hp,
                maxHp = it.maxHp,
                shield = it.shield,
                maxShield = it.maxShield,
                attack = it.attack,
                defense = it.defense,
                expValue = it.expValue,
                creditValue = it.creditValue,
                type = it.name,
                position = it.position,
                ap = it.ap,
                maxAp = it.maxAp,
                archetype = it.archetype,
                stance = it.stance,
                statusEffect = it.statusEffects.firstOrNull()?.effect,
                statusTurns = it.statusEffects.firstOrNull()?.durationTurns ?: 0
            )
        }

        val player = playerState
        val isPlayerTurn = activeId == "PLAYER"

        return CombatState(
            inCombat = isCombatActive,
            turn = if (isPlayerTurn) CombatTurn.PLAYER else CombatTurn.ENEMY,
            activeEnemy = activeEnemyModel,
            activeEnemyId = activeEnemyState?.id,
            turnQueue = turnOrder,
            activeEntityIndex = activeActorIndex,
            playerAp = player?.ap ?: 6,
            playerMaxAp = player?.maxAp ?: 6,
            selectedSkill = CombatSkill.MELEE_STRIKE,
            selectedTargetPos = activeEnemyState?.position,
            roundNumber = roundNumber,
            logs = combatLogs.toList()
        )
    }

    /**
     * Updates an external PlayerStats object with the current HP and Shield after combat.
     */
    fun syncPlayerStats(playerStats: PlayerStats): PlayerStats {
        val player = playerState ?: return playerStats
        return playerStats.copy(
            hp = player.hp,
            shield = player.shield
        )
    }

    private fun logEvent(msg: String) {
        combatLogs.add(msg)
        if (combatLogs.size > 100) {
            combatLogs.removeAt(0)
        }
    }
}
