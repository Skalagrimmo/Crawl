package com.example.model

enum class ZoneType {
    BUILDING, COLLECTORS, CITY
}

enum class RoomType {
    SERVER_FARM,
    SECURITY,
    STORAGE,
    OFFICE,
    ARMORY,
    MEDBAY,
    RESIDENTIAL,
    COMMERCIAL,
    INDUSTRIAL,
    PARK,
    WATER
}

enum class LootType {
    CREDITS, MEDKIT, SHIELD_CELL, WEAPON_MOD, KEYCARD, TERMINAL, COMPUTER, CAMERA, DATA_STORE, HEALING_STATION, TURRET
}

data class RoomData(
    val id: Int,
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val type: RoomType,
    val isDangerZone: Boolean = false,
    val name: String = type.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
) {
    val centerX: Int get() = x + w / 2
    val centerY: Int get() = y + h / 2
    fun contains(px: Int, py: Int): Boolean = px >= x && px < x + w && py >= y && py < y + h
}

enum class SurfaceType {
    NONE, FIRE, POISON, WATER, ELECTRIFIED_WATER, OIL
}

data class TileSurface(
    val type: SurfaceType,
    val duration: Int = 3
)

data class Enemy(
    val id: String,
    val name: String,
    val hp: Int,
    val maxHp: Int,
    val shield: Int,
    val maxShield: Int,
    val attack: Int,
    val defense: Int,
    val expValue: Int,
    val creditValue: Int,
    val type: String,
    val position: Pair<Int, Int>,
    val ap: Int = 6,
    val maxAp: Int = 6,
    val archetype: EnemyArchetype = EnemyArchetype.MELEE,
    val stance: EnemyStance = EnemyStance.TACTICAL,
    val statusEffect: StatusEffect? = null,
    val statusTurns: Int = 0
)

data class Door(
    val position: Pair<Int, Int>,
    val isLocked: Boolean = false,
    val isOpen: Boolean = false,
    val isHacked: Boolean = false,
    val transitionZone: ZoneType? = null,
    val transitionFloor: Int? = null,
    val transitionTargetPos: Pair<Int, Int>? = null
)

data class GenerationParams(
    val floorNumber: Int,
    val zone: ZoneType,
    val width: Int = 50,
    val height: Int = 50,
    val maxDepth: Int = 5,
    val minRoomSize: Int = 6,
    val maxRoomSize: Int = 12,
    val targetRoomCount: Int = 12,
    val weatherCondition: WeatherCondition = WeatherCondition.CLEAR
)

data class DungeonResult(
    val width: Int,
    val height: Int,
    val playerStart: Pair<Int, Int>,
    val exitPosition: Pair<Int, Int>,
    val walls: Array<BooleanArray>,
    val roadTiles: Array<BooleanArray> = Array(height) { BooleanArray(width) },
    val waterTiles: Array<BooleanArray> = Array(height) { BooleanArray(width) },
    val rooms: List<RoomData> = emptyList(),
    val doors: Map<Pair<Int, Int>, Door> = emptyMap(),
    val enemies: Map<Pair<Int, Int>, Enemy> = emptyMap(),
    val loot: Map<Pair<Int, Int>, LootType> = emptyMap(),
    val surfaces: Map<Pair<Int, Int>, TileSurface> = emptyMap()
)

data class FloorData(
    val floorNumber: Int,
    val zone: ZoneType,
    val width: Int,
    val height: Int,
    val playerStart: Pair<Int, Int>,
    val exitPosition: Pair<Int, Int>,
    val walls: Array<BooleanArray>,
    val roadTiles: Array<BooleanArray> = Array(height) { BooleanArray(width) },
    val waterTiles: Array<BooleanArray> = Array(height) { BooleanArray(width) },
    val rooms: List<RoomData> = emptyList(),
    val enemies: Map<Pair<Int, Int>, Enemy>,
    val loot: Map<Pair<Int, Int>, LootType>,
    val doors: Map<Pair<Int, Int>, Door>,
    val explored: Array<BooleanArray> = Array(height) { BooleanArray(width) },
    val surfaces: Map<Pair<Int, Int>, TileSurface> = emptyMap()
)

data class WorldState(
    val currentFloor: Int = 1,
    val zone: ZoneType = ZoneType.CITY,
    val playerX: Int = 1,
    val playerY: Int = 1,
    val playerDirection: Pair<Int, Int> = Pair(0, 1), // facing Down initially
    val width: Int = 70,
    val height: Int = 70,
    val exitPosition: Pair<Int, Int> = Pair(65, 65),
    val walls: Array<BooleanArray> = Array(70) { BooleanArray(70) },
    val roadTiles: Array<BooleanArray> = Array(70) { BooleanArray(70) },
    val waterTiles: Array<BooleanArray> = Array(70) { BooleanArray(70) },
    val rooms: List<RoomData> = emptyList(),
    val enemies: Map<Pair<Int, Int>, Enemy> = emptyMap(),
    val loot: Map<Pair<Int, Int>, LootType> = emptyMap(),
    val doors: Map<Pair<Int, Int>, Door> = emptyMap(),
    val explored: Array<BooleanArray> = Array(70) { BooleanArray(70) },
    val surfaces: Map<Pair<Int, Int>, TileSurface> = emptyMap()
) {
    fun isExplored(x: Int, y: Int): Boolean = y in explored.indices && x in explored[y].indices && explored[y][x]
    fun isWall(x: Int, y: Int): Boolean = y in walls.indices && x in walls[y].indices && walls[y][x]
    fun isRoad(x: Int, y: Int): Boolean = y in roadTiles.indices && x in roadTiles[y].indices && roadTiles[y][x]
    fun isWater(x: Int, y: Int): Boolean = y in waterTiles.indices && x in waterTiles[y].indices && waterTiles[y][x]
}


fun FloorData.toWorldState(): WorldState = WorldState(
    currentFloor = floorNumber, zone = zone, width = width, height = height,
    playerX = playerStart.first, playerY = playerStart.second, exitPosition = exitPosition,
    walls = walls, roadTiles = roadTiles, waterTiles = waterTiles, rooms = rooms,
    enemies = enemies, loot = loot, doors = doors, explored = explored, surfaces = surfaces
)

fun WorldState.isPassable(x: Int, y: Int): Boolean {
    if (x !in 0 until width || y !in 0 until height || isWall(x, y)) return false
    val door = doors[Pair(x, y)]
    return door == null || !door.isLocked || door.isOpen || door.isHacked
}

// Grid line of sight; blocked cells and diagonal gaps between walls stop attacks.
fun WorldState.canSee(from: Pair<Int, Int>, to: Pair<Int, Int>): Boolean {
    var (x, y) = from
    val (tx, ty) = to
    if (!isPassable(x, y) || !isPassable(tx, ty)) return false
    val dx = kotlin.math.abs(tx - x)
    val dy = -kotlin.math.abs(ty - y)
    val sx = if (x < tx) 1 else -1
    val sy = if (y < ty) 1 else -1
    var err = dx + dy
    while (x != tx || y != ty) {
        val oldX = x
        val oldY = y
        val twice = 2 * err
        if (twice >= dy) { err += dy; x += sx }
        if (twice <= dx) { err += dx; y += sy }
        if (!isPassable(x, y)) return false
        if (oldX != x && oldY != y && !isPassable(oldX, y) && !isPassable(x, oldY)) return false
    }
    return true
}
