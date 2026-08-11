package com.example.model

enum class WeatherCondition(
    val displayName: String,
    val description: String,
    val noiseReduction: Float, // 0.0 to 0.5 (masks footstep noise)
    val visionModifier: Int,    // tile vision penalty (-3 to +1)
    val concealmentBonus: Float, // 0.0 to 0.4
    val glitchDistortion: Boolean,
    val accuracyModifier: Float = 1.0f, // 0.50 to 1.0 (hit accuracy multiplier)
    val dotDamagePerTurn: Int = 0,      // Damage Over Time applied per turn
    val mapHazardDensity: Float = 0.0f, // Surface hazard spawn density during map gen
    val apCostModifier: Int = 0          // Extra AP penalty per move under heavy weather
) {
    CLEAR(
        displayName = "MSX VDP CLEAR",
        description = "TERMINAL OPTICS OPTIMAL // ZERO ATMOSPHERIC INTERFERENCE",
        noiseReduction = 0.0f,
        visionModifier = 0,
        concealmentBonus = 0.0f,
        glitchDistortion = false,
        accuracyModifier = 1.0f,
        dotDamagePerTurn = 0,
        mapHazardDensity = 0.0f,
        apCostModifier = 0
    ),
    LIGHT_RAIN(
        displayName = "ACID RAIN",
        description = "CORROSIVE PRECIPITATION // -5 SHIELD/HP DOT | ACCURACY -5%",
        noiseReduction = 0.25f,
        visionModifier = 0,
        concealmentBonus = 0.1f,
        glitchDistortion = false,
        accuracyModifier = 0.95f,
        dotDamagePerTurn = 5,
        mapHazardDensity = 0.15f,
        apCostModifier = 0
    ),
    HEAVY_RAIN(
        displayName = "CORROSIVE DOWNPOUR",
        description = "TORRENTIAL ACID RAIN // -10 SHIELD/HP DOT | VISION -1 | ACCURACY -15%",
        noiseReduction = 0.5f,
        visionModifier = -1,
        concealmentBonus = 0.25f,
        glitchDistortion = false,
        accuracyModifier = 0.85f,
        dotDamagePerTurn = 10,
        mapHazardDensity = 0.25f,
        apCostModifier = 0
    ),
    STORM(
        displayName = "ELECTROMAGNETIC STORM",
        description = "EMP TEMPEST // STATIC DISCHARGES (-6 HP) | VISION -2 | ACCURACY -20%",
        noiseReduction = 0.4f,
        visionModifier = -2,
        concealmentBonus = 0.3f,
        glitchDistortion = true,
        accuracyModifier = 0.80f,
        dotDamagePerTurn = 4,
        mapHazardDensity = 0.20f,
        apCostModifier = 1
    ),
    GLITCH_RAIN(
        displayName = "GLITCH CASCADE",
        description = "NEURAL SHADER CORRUPTION // CRT GLITCHES | ACCURACY -15% | STATIC TILES",
        noiseReduction = 0.1f,
        visionModifier = -1,
        concealmentBonus = 0.2f,
        glitchDistortion = true,
        accuracyModifier = 0.85f,
        dotDamagePerTurn = 3,
        mapHazardDensity = 0.15f,
        apCostModifier = 0
    ),
    FOG(
        displayName = "NEON FOG / DENSE SMOG",
        description = "PARTICLE SMOG // DENSE VISIBILITY PENALTY (-3 RANGE) | ACCURACY -30%",
        noiseReduction = 0.30f,
        visionModifier = -3,
        concealmentBonus = 0.45f,
        glitchDistortion = false,
        accuracyModifier = 0.70f,
        dotDamagePerTurn = 0,
        mapHazardDensity = 0.20f,
        apCostModifier = 0
    ),
    ASH_SMOG(
        displayName = "ASH TEMPEST",
        description = "PARTICULATE SMOG // STEALTH CONCEALMENT +40% | VISION -2 | ACCURACY -10%",
        noiseReduction = 0.35f,
        visionModifier = -2,
        concealmentBonus = 0.40f,
        glitchDistortion = false,
        accuracyModifier = 0.90f,
        dotDamagePerTurn = 2,
        mapHazardDensity = 0.10f,
        apCostModifier = 0
    ),
    DATA_STORM(
        displayName = "DATA STORM",
        description = "NEURAL OVERCLOCK STREAM // HACKING +8 | VISION -2 | ACCURACY -25% | -6 HP DOT",
        noiseReduction = 0.20f,
        visionModifier = -2,
        concealmentBonus = 0.25f,
        glitchDistortion = true,
        accuracyModifier = 0.75f,
        dotDamagePerTurn = 6,
        mapHazardDensity = 0.25f,
        apCostModifier = 1
    )
}

data class WeatherState(
    val condition: WeatherCondition = WeatherCondition.CLEAR,
    val turnsRemaining: Int = 15,
    val forecast: WeatherCondition = WeatherCondition.LIGHT_RAIN,
    val description: String = condition.description
)



