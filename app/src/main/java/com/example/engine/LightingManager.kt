package com.example.engine

import com.example.model.*
import kotlin.math.abs
import kotlin.math.sqrt

enum class LightType {
    STREET, NEON, WINDOW, PLAYER, ENEMY
}

data class LightSource(
    val position: Pair<Int, Int>,
    val radius: Float,
    val intensity: Float, // 0.0 to 1.0
    val colorHex: Long,  // ARGB monochrome color hex
    val type: LightType,
    val direction: Pair<Int, Int>? = null // Direction for cones (player/enemy)
)

class LightingManager {

    fun generateLightSources(worldState: WorldState, weather: WeatherCondition = WeatherCondition.CLEAR): List<LightSource> {
        val sources = mutableListOf<LightSource>()

        // 1. Streetlights & Neon Terminals (Matrix & 13th Floor Cyberpunk VDP light sources)
        for ((pos, _) in worldState.doors) {
            sources.add(
                LightSource(
                    position = pos,
                    radius = 13.5f,
                    intensity = 0.85f,
                    colorHex = 0xFF00FF66, // Matrix Green Phosphor Glow
                    type = LightType.NEON
                )
            )
        }

        for (room in worldState.rooms) {
            val center = Pair(room.centerX, room.centerY)
            when (room.type) {
                RoomType.COMMERCIAL, RoomType.OFFICE -> {
                    sources.add(
                        LightSource(
                            position = center,
                            radius = 18.0f,
                            intensity = 0.8f,
                            colorHex = 0xFF00E5FF, // 13th Floor VR Cyan Glow
                            type = LightType.NEON
                        )
                    )
                }
                RoomType.SECURITY, RoomType.ARMORY -> {
                    sources.add(
                        LightSource(
                            position = center,
                            radius = 15.0f,
                            intensity = 0.9f,
                            colorHex = 0xFFFF0055, // Laser Crimson Red Glow
                            type = LightType.NEON
                        )
                    )
                }
                RoomType.SERVER_FARM -> {
                    sources.add(
                        LightSource(
                            position = center,
                            radius = 16.5f,
                            intensity = 0.75f,
                            colorHex = 0xFF42EBFA, // MSX VDP Cyan Server Glow
                            type = LightType.NEON
                        )
                    )
                }
                RoomType.RESIDENTIAL, RoomType.MEDBAY -> {
                    sources.add(
                        LightSource(
                            position = center,
                            radius = 15.0f,
                            intensity = 0.7f,
                            colorHex = 0xFFFFB000, // 13th Floor Gold Amber Window
                            type = LightType.WINDOW
                        )
                    )
                }
                else -> {
                    sources.add(
                        LightSource(
                            position = center,
                            radius = 12.0f,
                            intensity = 0.6f,
                            colorHex = 0xFF21C842, // MSX Medium Green
                            type = LightType.STREET
                        )
                    )
                }
            }
        }

        // Streetlights along road tiles
        for (y in 0 until worldState.height) {
            for (x in 0 until worldState.width) {
                if (worldState.roadTiles[y][x] && (x % 7 == 0) && (y % 7 == 0)) {
                    sources.add(
                        LightSource(
                            position = Pair(x, y),
                            radius = 15.0f,
                            intensity = 0.85f,
                            colorHex = 0xFF00E5FF, // Neon Cyber Streetlight
                            type = LightType.STREET
                        )
                    )
                }
            }
        }

        // 2. Player Flashlight (Radius modified by weather vision modifier)
        val playerPos = Pair(worldState.playerX, worldState.playerY)
        val baseRadius = 16.5f + (weather.visionModifier * 3.0f)
        val adjustedRadius = baseRadius.coerceAtLeast(6.0f)

        sources.add(
            LightSource(
                position = playerPos,
                radius = adjustedRadius,
                intensity = 0.95f,
                colorHex = 0xFFD0FFDF, // Matrix Phosphor Green Flashlight
                type = LightType.PLAYER,
                direction = worldState.playerDirection
            )
        )

        // 3. Enemy Searchlights
        for ((enemyPos, _) in worldState.enemies) {
            sources.add(
                LightSource(
                    position = enemyPos,
                    radius = 12.0f,
                    intensity = 0.85f,
                    colorHex = 0xFFFF3366, // Crimson Laser Search Cone
                    type = LightType.ENEMY
                )
            )
        }

        return sources
    }

    fun computeLightMap(
        worldState: WorldState,
        nightVisionActive: Boolean = false,
        weather: WeatherCondition = WeatherCondition.CLEAR
    ): Array<FloatArray> {
        val w = worldState.width
        val h = worldState.height
        val map = Array(h) { FloatArray(w) { 0.35f } }
        if (w == 0 || h == 0) return map

        // Weather vision modifier dims ambient light in heavy fog or storms
        val baseAmbient = ((if (worldState.zone == ZoneType.CITY) 0.25f else 0.35f) + (weather.visionModifier * 0.05f)).coerceIn(0.12f, 0.5f)
        val sources = generateLightSources(worldState, weather)

        // Compute light intensity for explored tiles
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (worldState.explored[y][x]) {
                    var brightness = baseAmbient

                    if (nightVisionActive) {
                        brightness = maxOf(brightness, 0.85f)
                    } else {
                        for (source in sources) {
                            val dx = (x - source.position.first).toFloat()
                            val dy = (y - source.position.second).toFloat()
                            val dist = sqrt(dx * dx + dy * dy)

                            if (dist <= source.radius) {
                                val falloff = (1.0f - dist / source.radius).coerceIn(0.0f, 1.0f)
                                
                                // Check cone direction if source is directional (e.g. Flashlight)
                                var directionBonus = 1.0f
                                if (source.direction != null && source.direction != Pair(0, 0)) {
                                    val dot = (dx * source.direction.first + dy * source.direction.second) / (dist.coerceAtLeast(0.1f))
                                    directionBonus = if (dot > 0.3f) 1.4f else 0.3f
                                }

                                brightness += source.intensity * falloff * directionBonus
                            }
                        }
                    }

                    map[y][x] = brightness.coerceIn(0.0f, 1.0f)
                }
            }
        }

        return map
    }

    fun getPlayerLightExposure(
        playerPos: Pair<Int, Int>,
        lightMap: Array<FloatArray>
    ): Float {
        val x = playerPos.first
        val y = playerPos.second
        return if (y in lightMap.indices && x in lightMap[y].indices) lightMap[y][x] else 0.35f
    }

    fun getEnemyDetectionMultiplier(
        playerPos: Pair<Int, Int>,
        lightMap: Array<FloatArray>,
        weather: WeatherCondition
    ): Float {
        val lightLevel = getPlayerLightExposure(playerPos, lightMap)
        
        val lightMult = when {
            lightLevel < 0.35f -> 0.70f
            lightLevel > 0.70f -> 1.30f
            else -> 1.0f
        }

        val finalMult = (lightMult - weather.concealmentBonus).coerceIn(0.3f, 1.6f)
        return finalMult
    }
}

