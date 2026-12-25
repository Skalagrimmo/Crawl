package com.example.engine

import com.example.model.PlayerStats
import com.example.model.WeatherCondition
import com.example.model.WeatherState
import kotlin.random.Random

/**
 * Listener interface to receive weather transition updates and stat impacts.
 */
fun interface WeatherStateListener {
    fun onWeatherChanged(oldState: WeatherState, newState: WeatherState, effectiveStats: PlayerStats)
}

/**
 * Cyberpunk Weather System that manages atmospheric conditions,
 * generates random weather cycles (Acid Rain, Neon Fog, EMP Storms, Glitch Cascades),
 * and calculates dynamic player stat modifications based on active weather conditions.
 */
class WeatherSystem(
    initialState: WeatherState = generateInitialWeather()
) {
    var currentState: WeatherState = initialState
        private set

    private val listeners = mutableListOf<WeatherStateListener>()

    fun restoreState(state: WeatherState) { currentState = state }

    fun addListener(listener: WeatherStateListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: WeatherStateListener) {
        listeners.remove(listener)
    }

    /**
     * Advance weather turn counter. When duration expires, transition to forecasted weather.
     */
    fun tickTurn(currentStats: PlayerStats): Pair<WeatherState, PlayerStats> {
        val oldState = currentState
        val remaining = currentState.turnsRemaining - 1

        val updatedState = if (remaining <= 0) {
            val nextCondition = currentState.forecast
            val newForecast = selectRandomWeatherCondition(exclude = nextCondition)
            val duration = Random.nextInt(10, 25)
            WeatherState(
                condition = nextCondition,
                turnsRemaining = duration,
                forecast = newForecast,
                description = nextCondition.description
            )
        } else {
            currentState.copy(turnsRemaining = remaining)
        }

        currentState = updatedState
        val modifiedStats = calculateEffectiveStats(currentStats, updatedState.condition)

        if (oldState.condition != updatedState.condition || remaining <= 0) {
            notifyListeners(oldState, updatedState, modifiedStats)
        }

        return Pair(updatedState, modifiedStats)
    }

    /**
     * Force a specific weather condition (e.g. triggered by environmental hack or zone transition).
     */
    fun forceWeather(condition: WeatherCondition, currentStats: PlayerStats, durationTurns: Int = 15): WeatherState {
        val oldState = currentState
        val newForecast = selectRandomWeatherCondition(exclude = condition)
        currentState = WeatherState(
            condition = condition,
            turnsRemaining = durationTurns,
            forecast = newForecast,
            description = condition.description
        )
        val modifiedStats = calculateEffectiveStats(currentStats, condition)
        notifyListeners(oldState, currentState, modifiedStats)
        return currentState
    }

    /**
     * Calculates effective player stats modified by active cyberpunk weather conditions.
     */
    fun calculateEffectiveStats(stats: PlayerStats, condition: WeatherCondition): PlayerStats {
        return when (condition) {
            WeatherCondition.CLEAR -> stats

            WeatherCondition.LIGHT_RAIN -> {
                // Acid Rain: Corrosive precipitation slightly reduces defense & shield effectiveness
                val newDefense = (stats.defense - 1).coerceAtLeast(1)
                val newShield = (stats.shield - condition.dotDamagePerTurn).coerceAtLeast(0)
                stats.copy(
                    defense = newDefense,
                    shield = newShield
                )
            }

            WeatherCondition.HEAVY_RAIN -> {
                // Corrosive Downpour: Heavier acid rain reduces defense, attack precision, and shield
                val newDefense = (stats.defense - 2).coerceAtLeast(0)
                val newAttack = (stats.attack * condition.accuracyModifier).toInt().coerceAtLeast(1)
                val newShield = (stats.shield - condition.dotDamagePerTurn).coerceAtLeast(0)
                stats.copy(
                    defense = newDefense,
                    attack = newAttack,
                    shield = newShield
                )
            }

            WeatherCondition.STORM -> {
                // Electromagnetic Storm: EMP interferes with neural cyberware & tactical reflexes
                val modifiedReflexes = (stats.tacticalReflexes - 1).coerceAtLeast(1)
                val modifiedNeural = (stats.neuralProcessing - 1).coerceAtLeast(1)
                val newAttack = (stats.attack * condition.accuracyModifier).toInt().coerceAtLeast(1)
                val newHacking = (stats.hackingSkill - 5).coerceAtLeast(1)
                stats.copy(
                    tacticalReflexes = modifiedReflexes,
                    neuralProcessing = modifiedNeural,
                    attack = newAttack,
                    hackingSkill = newHacking
                )
            }

            WeatherCondition.GLITCH_RAIN -> {
                // Glitch Cascade: Neural shader corruption temporarily boosts hacking skill while introducing stat volatility
                val boostedHacking = stats.hackingSkill + 5
                val reducedDefense = (stats.defense - 1).coerceAtLeast(0)
                stats.copy(
                    hackingSkill = boostedHacking,
                    defense = reducedDefense
                )
            }

            WeatherCondition.FOG -> {
                // Neon Fog / Dense Smog: Drastically degrades ranged accuracy & physical visibility, but provides stealth evasion
                val reducedAttack = (stats.attack * condition.accuracyModifier).toInt().coerceAtLeast(1)
                val boostedDefense = stats.defense + 2 // Concealment bonus turns into defense
                stats.copy(
                    attack = reducedAttack,
                    defense = boostedDefense
                )
            }

            WeatherCondition.ASH_SMOG -> {
                // Ash Tempest: Particulate smog reduces physical resilience while masking noise
                val reducedResilience = (stats.physicalResilience - 1).coerceAtLeast(1)
                val reducedAttack = (stats.attack * condition.accuracyModifier).toInt().coerceAtLeast(1)
                stats.copy(
                    physicalResilience = reducedResilience,
                    attack = reducedAttack
                )
            }

            WeatherCondition.DATA_STORM -> {
                // Data Storm: Electromagnetic data stream overload boosts hacking capacity while inflicting neural feedback DOT and accuracy reduction
                val boostedHacking = stats.hackingSkill + 8
                val reducedAttack = (stats.attack * condition.accuracyModifier).toInt().coerceAtLeast(1)
                val reducedDefense = (stats.defense - 1).coerceAtLeast(0)
                stats.copy(
                    hackingSkill = boostedHacking,
                    attack = reducedAttack,
                    defense = reducedDefense
                )
            }
        }
    }

    private fun notifyListeners(oldState: WeatherState, newState: WeatherState, effectiveStats: PlayerStats) {
        listeners.toList().forEach { listener ->
            listener.onWeatherChanged(oldState, newState, effectiveStats)
        }
    }

    companion object {
        fun generateInitialWeather(): WeatherState {
            val cond = selectRandomWeatherCondition()
            val forecast = selectRandomWeatherCondition(exclude = cond)
            return WeatherState(
                condition = cond,
                turnsRemaining = Random.nextInt(10, 20),
                forecast = forecast,
                description = cond.description
            )
        }

        fun selectRandomWeatherCondition(exclude: WeatherCondition? = null): WeatherCondition {
            val choices = WeatherCondition.entries.filter { it != exclude }
            return choices.random(Random)
        }
    }
}
