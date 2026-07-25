package com.example.model

enum class WeatherCondition(
    val displayName: String,
    val description: String,
    val noiseReduction: Float, // 0.0 to 0.5 (masks footstep noise)
    val visionModifier: Int,    // tile vision penalty
    val concealmentBonus: Float, // 0.0 to 0.4
    val glitchDistortion: Boolean,
    val accuracyModifier: Float = 1.0f, // 0.50 to 1.0 (hit accuracy multiplier)
    val dotDamagePerTurn: Int = 0,      // Damage Over Time applied per turn
    val mapHazardDensity: Float = 0.0f  // Surface hazard spawn density during map gen
) {
    CLEAR(
        displayName = "CLEAR SKY",
        description = "GRID CORES OPERATING NORMALLY // STATIC CLEAR",
        noiseReduction = 0.0f,
        visionModifier = 0,
        concealmentBonus = 0.0f,
        glitchDistortion = false,
        accuracyModifier = 1.0f,
        dotDamagePerTurn = 0,
        mapHazardDensity = 0.0f
    ),
    LIGHT_RAIN(
        displayName = "ACID RAIN (LIGHT)",
        description = "CORROSIVE DRIZZLE // 5 HP DOT & 15% HAZARDS",
        noiseReduction = 0.25f,
        visionModifier = 0,
        concealmentBonus = 0.1f,
        glitchDistortion = false,
        accuracyModifier = 0.95f,
        dotDamagePerTurn = 5,
        mapHazardDensity = 0.15f
    ),
    HEAVY_RAIN(
        displayName = "ACID DOWNPOUR",
        description = "TORRENTIAL ACID DOWNPOUR // 10 HP DOT & 25% HAZARDS",
        noiseReduction = 0.5f,
        visionModifier = -1,
        concealmentBonus = 0.25f,
        glitchDistortion = false,
        accuracyModifier = 0.85f,
        dotDamagePerTurn = 10,
        mapHazardDensity = 0.25f
    ),
    STORM(
        displayName = "DATA STORM",
        description = "ELECTROMAGNETIC TEMPEST // VOLTAGE DISCHARGES & -20% ACCURACY",
        noiseReduction = 0.4f,
        visionModifier = -2,
        concealmentBonus = 0.3f,
        glitchDistortion = true,
        accuracyModifier = 0.80f,
        dotDamagePerTurn = 4,
        mapHazardDensity = 0.15f
    ),
    GLITCH_RAIN(
        displayName = "GLITCH CASCADE",
        description = "NEURAL SHADER CORRUPTION // VISUAL ARTIFACTS & UNSTABLE TILES",
        noiseReduction = 0.1f,
        visionModifier = -1,
        concealmentBonus = 0.2f,
        glitchDistortion = true,
        accuracyModifier = 0.85f,
        dotDamagePerTurn = 3,
        mapHazardDensity = 0.15f
    ),
    FOG(
        displayName = "NEON FOG / DENSE SMOG",
        description = "TOXIC NEON FOG // REDUCED ACCURACY (-30%) & DENSE MIST HAZARDS",
        noiseReduction = 0.15f,
        visionModifier = -2,
        concealmentBonus = 0.4f,
        glitchDistortion = false,
        accuracyModifier = 0.70f,
        dotDamagePerTurn = 0,
        mapHazardDensity = 0.20f
    ),
    NEON_HAZE(
        displayName = "NEON HAZE",
        description = "ATMOSPHERIC NEON PARTICLES // LIGHT ILLUMINATION & -10% ACCURACY",
        noiseReduction = 0.0f,
        visionModifier = 1,
        concealmentBonus = 0.05f,
        glitchDistortion = false,
        accuracyModifier = 0.90f,
        dotDamagePerTurn = 0,
        mapHazardDensity = 0.10f
    )
}

data class WeatherState(
    val condition: WeatherCondition = WeatherCondition.CLEAR,
    val turnsRemaining: Int = 15,
    val forecast: WeatherCondition = WeatherCondition.LIGHT_RAIN,
    val description: String = condition.description
)


