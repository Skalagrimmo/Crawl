package com.example.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/**
 * Data class representing a combatant's stats and state during a turn-based encounter.
 */
data class CharacterState(
    val id: String,
    val name: String,
    var hp: Int,
    val maxHp: Int,
    val attack: Int,
    val defense: Int,
    val isPlayer: Boolean = false,
    var isDefending: Boolean = false
) {
    val isAlive: Boolean get() = hp > 0
}

/**
 * Combat actions available during turn resolution.
 */
sealed class CharacterAction {
    abstract val actorId: String
    abstract val targetId: String

    data class Attack(
        override val actorId: String,
        override val targetId: String,
        val bonusDamage: Int = 0
    ) : CharacterAction()

    data class Defend(
        override val actorId: String,
        override val targetId: String = actorId
    ) : CharacterAction()

    data class Heal(
        override val actorId: String,
        val healAmount: Int = 25,
        override val targetId: String = actorId
    ) : CharacterAction()

    data class SpecialAbility(
        override val actorId: String,
        override val targetId: String,
        val abilityName: String,
        val multiplier: Float = 1.5f
    ) : CharacterAction()
}

/**
 * Log entry produced after action resolution.
 */
data class CombatEventLog(
    val actorName: String,
    val actionName: String,
    val targetName: String,
    val damageDealt: Int = 0,
    val hpHealed: Int = 0,
    val isCritical: Boolean = false,
    val description: String
)

/**
 * Engine managing turn-based combat encounters, character state tracking,
 * action queues, and AI turn generation.
 */
class CombatEngine(
    val player: CharacterState,
    val enemy: CharacterState
) {
    private val actionQueue: ArrayDeque<CharacterAction> = ArrayDeque()
    val combatLogs: MutableList<CombatEventLog> = mutableListOf()

    val combatantsMap: Map<String, CharacterState> = mapOf(
        player.id to player,
        enemy.id to enemy
    )

    /**
     * Enqueues an action for execution.
     */
    fun enqueueAction(action: CharacterAction) {
        actionQueue.addLast(action)
    }

    /**
     * Retrieves current action queue size.
     */
    fun getQueueSize(): Int = actionQueue.size

    /**
     * Clears all pending actions in queue.
     */
    fun clearQueue() {
        actionQueue.clear()
    }

    /**
     * Executes the next action in the queue and updates character states.
     */
    fun processNextAction(): CombatEventLog? {
        if (actionQueue.isEmpty()) return null

        val action = actionQueue.removeFirst()
        val actor = combatantsMap[action.actorId] ?: return null
        val target = combatantsMap[action.targetId] ?: return null

        if (!actor.isAlive) {
            val log = CombatEventLog(
                actorName = actor.name,
                actionName = "NONE",
                targetName = target.name,
                description = "${actor.name} is incapacitated and cannot act."
            )
            combatlogsAdd(log)
            return log
        }

        return when (action) {
            is CharacterAction.Attack -> handleAttack(actor, target, action.bonusDamage)
            is CharacterAction.Defend -> handleDefend(actor)
            is CharacterAction.Heal -> handleHeal(actor, action.healAmount)
            is CharacterAction.SpecialAbility -> handleSpecial(actor, target, action.abilityName, action.multiplier)
        }
    }

    /**
     * Processes all queued actions until empty.
     */
    fun processAllQueuedActions(): List<CombatEventLog> {
        val results = mutableListOf<CombatEventLog>()
        while (actionQueue.isNotEmpty()) {
            val log = processNextAction()
            if (log != null) results.add(log)
        }
        return results
    }

    /**
     * Generates an automated AI decision for the enemy character.
     */
    fun generateAiTurn(): CharacterAction {
        if (!enemy.isAlive) return CharacterAction.Defend(enemy.id)

        val healthRatio = enemy.hp.toFloat() / enemy.maxHp.toFloat()

        return when {
            healthRatio < 0.3f && Random.nextFloat() < 0.4f -> {
                CharacterAction.Heal(enemy.id, healAmount = 20)
            }
            Random.nextFloat() < 0.25f -> {
                CharacterAction.SpecialAbility(enemy.id, player.id, "Plasma Strike", multiplier = 1.4f)
            }
            Random.nextFloat() < 0.2f -> {
                CharacterAction.Defend(enemy.id)
            }
            else -> {
                CharacterAction.Attack(enemy.id, player.id)
            }
        }
    }

    /**
     * Checks if combat is completed.
     */
    fun isCombatOver(): Boolean = !player.isAlive || !enemy.isAlive

    /**
     * Returns the winning character state, or null if combat is ongoing or tied.
     */
    fun getWinner(): CharacterState? {
        return when {
            player.isAlive && !enemy.isAlive -> player
            enemy.isAlive && !player.isAlive -> enemy
            else -> null
        }
    }

    private fun handleAttack(actor: CharacterState, target: CharacterState, bonusDamage: Int): CombatEventLog {
        val isCrit = Random.nextFloat() < 0.15f
        val critMult = if (isCrit) 1.5f else 1.0f
        val rawDmg = ((actor.attack + bonusDamage) * critMult).toInt()

        val defBonus = if (target.isDefending) target.defense * 2 else target.defense
        val netDamage = max(1, rawDmg - defBonus)

        target.hp = max(0, target.hp - netDamage)
        target.isDefending = false // Consume defense stance

        val critText = if (isCrit) " [CRITICAL HIT!]" else ""
        val log = CombatEventLog(
            actorName = actor.name,
            actionName = "Attack",
            targetName = target.name,
            damageDealt = netDamage,
            isCritical = isCrit,
            description = "${actor.name} attacked ${target.name} dealing $netDamage damage.$critText"
        )
        combatlogsAdd(log)
        return log
    }

    private fun handleDefend(actor: CharacterState): CombatEventLog {
        actor.isDefending = true
        val log = CombatEventLog(
            actorName = actor.name,
            actionName = "Defend",
            targetName = actor.name,
            description = "${actor.name} adopted a defensive stance (+100% Armor next turn)."
        )
        combatlogsAdd(log)
        return log
    }

    private fun handleHeal(actor: CharacterState, amount: Int): CombatEventLog {
        val prevHp = actor.hp
        actor.hp = min(actor.maxHp, actor.hp + amount)
        val restored = actor.hp - prevHp

        val log = CombatEventLog(
            actorName = actor.name,
            actionName = "Heal",
            targetName = actor.name,
            hpHealed = restored,
            description = "${actor.name} healed for $restored HP."
        )
        combatlogsAdd(log)
        return log
    }

    private fun handleSpecial(
        actor: CharacterState,
        target: CharacterState,
        abilityName: String,
        multiplier: Float
    ): CombatEventLog {
        val rawDmg = (actor.attack * multiplier).toInt()
        val defBonus = if (target.isDefending) target.defense * 2 else target.defense
        val netDamage = max(1, rawDmg - defBonus)

        target.hp = max(0, target.hp - netDamage)
        target.isDefending = false

        val log = CombatEventLog(
            actorName = actor.name,
            actionName = abilityName,
            targetName = target.name,
            damageDealt = netDamage,
            description = "${actor.name} unleashed $abilityName on ${target.name} dealing $netDamage damage!"
        )
        combatlogsAdd(log)
        return log
    }

    private fun combatlogsAdd(log: CombatEventLog) {
        combatLogs.add(log)
        if (combatLogs.size > 50) {
            combatLogs.removeAt(0)
        }
    }
}
