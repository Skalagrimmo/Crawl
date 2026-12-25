package com.example.engine

import com.example.model.*
import kotlin.math.abs

/**
 * Handles the turn-based combat cycle, initiative queue management, action point (AP) consumption,
 * enemy AI behavior, and entity state tracking within the grid system.
 */
class TurnManager {

    /**
     * Entity state tracker for tracking individual units in combat.
     */
    data class CombatEntity(
        val id: String,
        val isPlayer: Boolean,
        val name: String,
        var currentAp: Int,
        val maxAp: Int,
        var position: Pair<Int, Int>,
        var isAlive: Boolean = true,
        var statusEffect: StatusEffect? = null,
        var statusTurns: Int = 0
    )

    /**
     * Result of processing enemy turn cycles.
     */
    data class TurnStepResult(
        val updatedCombatState: CombatState,
        val updatedWorldState: WorldState,
        val updatedPlayerStats: PlayerStats,
        val logs: List<String>,
        val combatEnded: Boolean = false
    )

    /**
     * Initializes a combat session with the player and hostiles within tactical grid range.
     */
    fun startCombat(
        worldState: WorldState,
        initialEnemy: Enemy,
        tacticalRadius: Int = 8
    ): CombatState {
        val px = worldState.playerX
        val py = worldState.playerY

        // Find active hostiles within tactical grid distance
        val nearbyEnemies = worldState.enemies.values.filter { e ->
            val dist = maxOf(abs(e.position.first - px), abs(e.position.second - py))
            e.hp > 0 && (e.id == initialEnemy.id || (dist <= tacticalRadius && worldState.canSee(Pair(px, py), e.position)))
        }

        val turnQueue = mutableListOf<String>()
        turnQueue.add("PLAYER")
        nearbyEnemies.forEach { turnQueue.add(it.id) }

        val logs = listOf(
            "COMBAT_ENGAGED // Tactical Grid Combat Engaged!",
            "TACTICS // Action Points (AP) active: 6 AP per round.",
            "SURFACES // Fire, Poison, Electric Water & Oil surfaces react on grid!",
            "TARGET // ${initialEnemy.name} (${initialEnemy.archetype}) HP: ${initialEnemy.hp}/${initialEnemy.maxHp}"
        )

        return CombatState(
            inCombat = true,
            turn = CombatTurn.PLAYER,
            activeEnemy = initialEnemy,
            activeEnemyId = initialEnemy.id,
            turnQueue = turnQueue,
            activeEntityIndex = 0,
            playerAp = 6,
            playerMaxAp = 6,
            selectedSkill = CombatSkill.MELEE_STRIKE,
            selectedTargetPos = initialEnemy.position,
            roundNumber = 1,
            logs = logs
        )
    }

    /**
     * Checks if an entity has enough AP for a skill or movement action.
     */
    fun hasSufficientAp(currentAp: Int, apCost: Int): Boolean {
        return currentAp >= apCost
    }

    /**
     * Advances initiative queue to the next living entity in the turn sequence.
     */
    fun getNextEntityInQueue(
        currentQueue: List<String>,
        currentIndex: Int,
        activeEnemies: Map<Pair<Int, Int>, Enemy>
    ): Pair<Int, String?> {
        if (currentQueue.isEmpty()) return Pair(0, null)

        var nextIndex = (currentIndex + 1) % currentQueue.size
        var attempts = 0

        while (attempts < currentQueue.size) {
            val entityId = currentQueue[nextIndex]
            if (entityId == "PLAYER") {
                return Pair(nextIndex, "PLAYER")
            }
            val enemy = activeEnemies.values.find { it.id == entityId }
            if (enemy != null && enemy.hp > 0) {
                return Pair(nextIndex, entityId)
            }
            nextIndex = (nextIndex + 1) % currentQueue.size
            attempts++
        }

        return Pair(0, "PLAYER")
    }

    /**
     * Determines whether all enemy hostiles in the current combat session are neutralized.
     */
    fun areAllEnemiesDefeated(
        turnQueue: List<String>,
        activeEnemies: Map<Pair<Int, Int>, Enemy>
    ): Boolean {
        if (activeEnemies.isEmpty()) return true
        val enemyIdsInQueue = turnQueue.filter { it != "PLAYER" }
        return enemyIdsInQueue.none { id ->
            val e = activeEnemies.values.find { it.id == id }
            e != null && e.hp > 0
        }
    }

    /**
     * Calculates single grid movement step from (ex, ey) towards target (tx, ty) avoiding walls and units.
     */
    fun getStepTowards(
        ex: Int, ey: Int, tx: Int, ty: Int,
        world: WorldState, enemies: Map<Pair<Int, Int>, Enemy>
    ): Pair<Int, Int> {
        val dx = (tx - ex).coerceIn(-1, 1)
        val dy = (ty - ey).coerceIn(-1, 1)

        val primaryTarget = Pair(ex + dx, ey + dy)
        if (isValidStep(primaryTarget, world, enemies) && (dx == 0 || dy == 0 || (world.isPassable(ex + dx, ey) && world.isPassable(ex, ey + dy)))) {
            return primaryTarget
        }

        // Try cardinal fallback steps
        val altX = Pair(ex + dx, ey)
        if (dx != 0 && isValidStep(altX, world, enemies)) {
            return altX
        }

        val altY = Pair(ex, ey + dy)
        if (dy != 0 && isValidStep(altY, world, enemies)) {
            return altY
        }

        return Pair(ex, ey)
    }

    private fun isValidStep(
        pos: Pair<Int, Int>,
        world: WorldState,
        enemies: Map<Pair<Int, Int>, Enemy>
    ): Boolean {
        val (x, y) = pos
        if (x !in 0 until world.width || y !in 0 until world.height) return false
        if (!world.isPassable(x, y)) return false
        if (enemies.containsKey(pos)) return false
        if (x == world.playerX && y == world.playerY) return false
        return true
    }

    /**
     * Processes full enemy turn cycle for all hostiles in the turn queue.
     */
    fun processEnemyTurns(
        combatState: CombatState,
        worldState: WorldState,
        playerStats: PlayerStats
    ): TurnStepResult {
        val mutableEnemies = worldState.enemies.toMutableMap()
        val mutableSurfaces = worldState.surfaces.toMutableMap()
        val currentPx = worldState.playerX
        val currentPy = worldState.playerY
        val enemyLogs = mutableListOf<String>()
        var currentPlayer = playerStats
        fun applyDamageToPlayer(dmg: Int, logs: MutableList<String>) {
            val absorbed = minOf(currentPlayer.shield, dmg)
            val harm = dmg - absorbed
            currentPlayer = currentPlayer.copy(shield = currentPlayer.shield - absorbed, hp = maxOf(0, currentPlayer.hp - harm))
            if (absorbed > 0) logs.add("SHIELD_ABSORB // Shield took $absorbed damage.")
            if (harm > 0) logs.add("HULL_DAMAGE // Suffered $harm HP damage.")
        }

        for (enemyId in combatState.turnQueue) {
            if (currentPlayer.hp <= 0) break
            if (enemyId == "PLAYER") continue

            val enemy = mutableEnemies.values.find { it.id == enemyId } ?: continue
            if (enemy.hp <= 0) continue

            var eAp = enemy.maxAp
            var ex = enemy.position.first
            var ey = enemy.position.second

            // Handle stunned status effect
            if (enemy.statusEffect == StatusEffect.STUNNED) {
                enemyLogs.add("STUN // ${enemy.name} is stunned and skips turn!")
                mutableEnemies[enemy.position] = enemy.copy(statusTurns = maxOf(0, enemy.statusTurns - 1), statusEffect = if (enemy.statusTurns <= 1) null else enemy.statusEffect)
                continue
            }

            enemyLogs.add("HOSTILE // ${enemy.name} (${enemy.archetype}) taking turn... [AP: $eAp]")

            while (eAp > 0 && currentPlayer.hp > 0) {
                val dist = maxOf(abs(ex - currentPx), abs(ey - currentPy))
                val visible = worldState.canSee(Pair(ex, ey), Pair(currentPx, currentPy))

                when (enemy.archetype) {
                    EnemyArchetype.PYRO -> {
                        if (dist <= 4 && eAp >= 3 && visible) {
                            enemyLogs.add("FIREBALL // ${enemy.name} launched Fireball at player!")
                            for (dx in -1..1) {
                                for (dy in -1..1) {
                                    val sx = currentPx + dx
                                    val sy = currentPy + dy
                                    if (sx in 0 until worldState.width && sy in 0 until worldState.height) {
                                        mutableSurfaces[Pair(sx, sy)] = TileSurface(SurfaceType.FIRE, 3)
                                    }
                                }
                            }
                            applyDamageToPlayer(18, enemyLogs)
                            eAp -= 3
                        } else if (dist > 1) {
                            val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, worldState, mutableEnemies)
                            if (nx != ex || ny != ey) {
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                enemyLogs.add("MOVE // ${enemy.name} moved to ($ex, $ey).")
                            }
                            eAp -= 1
                        } else {
                            eAp = 0
                        }
                    }
                    EnemyArchetype.TOXIC -> {
                        if (dist <= 4 && eAp >= 2 && visible) {
                            enemyLogs.add("TOXIC // ${enemy.name} fired Toxic Dart at player!")
                            mutableSurfaces[Pair(currentPx, currentPy)] = TileSurface(SurfaceType.POISON, 3)
                            applyDamageToPlayer(14, enemyLogs)
                            eAp -= 2
                        } else if (dist > 1) {
                            val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, worldState, mutableEnemies)
                            if (nx != ex || ny != ey) {
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                            }
                            eAp -= 1
                        } else {
                            eAp = 0
                        }
                    }
                    EnemyArchetype.RANGED -> {
                        if (dist <= 5 && eAp >= 2 && visible) {
                            enemyLogs.add("SNIPE // ${enemy.name} shot laser at player!")
                            applyDamageToPlayer(16, enemyLogs)
                            eAp -= 2
                        } else {
                            val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, worldState, mutableEnemies)
                            if (nx != ex || ny != ey) {
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                            }
                            eAp -= 1
                        }
                    }
                    EnemyArchetype.MELEE -> {
                        if (dist == 1 && eAp >= 2 && visible) {
                            enemyLogs.add("MELEE // ${enemy.name} struck player with power blade!")
                            applyDamageToPlayer(20, enemyLogs)
                            eAp -= 2
                        } else if (dist > 1) {
                            val (nx, ny) = getStepTowards(ex, ey, currentPx, currentPy, worldState, mutableEnemies)
                            if (nx != ex || ny != ey) {
                                mutableEnemies.remove(Pair(ex, ey))
                                ex = nx
                                ey = ny
                                mutableEnemies[Pair(ex, ey)] = enemy.copy(position = Pair(ex, ey))
                                enemyLogs.add("MOVE // ${enemy.name} closed in to ($ex, $ey).")
                            }
                            eAp -= 1
                        } else {
                            eAp = 0
                        }
                    }
                }
            }
        }

        // End of round surface duration tick
        val updatedSurfaces = mutableMapOf<Pair<Int, Int>, TileSurface>()
        mutableSurfaces.forEach { (pos, surf) ->
            if (surf.duration > 1) {
                updatedSurfaces[pos] = surf.copy(duration = surf.duration - 1)
            }
        }

        val updatedWorld = worldState.copy(
            enemies = mutableEnemies,
            surfaces = updatedSurfaces
        )

        val nextRound = combatState.roundNumber + 1
        val updatedCombat = combatState.copy(
            turn = CombatTurn.PLAYER,
            playerAp = 6,
            roundNumber = nextRound,
            logs = (combatState.logs + enemyLogs + "--- ROUND $nextRound: YOUR TURN (6 AP) ---").takeLast(60)
        )

        return TurnStepResult(
            updatedCombatState = updatedCombat,
            updatedWorldState = updatedWorld,
            updatedPlayerStats = currentPlayer,
            logs = enemyLogs
        )
    }
}
