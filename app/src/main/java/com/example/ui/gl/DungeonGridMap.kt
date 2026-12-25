package com.example.ui.gl

import com.example.model.*

enum class GridTileType {
    WALL,
    ROOM_FLOOR,
    CORRIDOR_FLOOR,
    ROAD,
    WATER,
    FIRE_HAZARD,
    POISON_HAZARD,
    ELECTRIFIED_HAZARD,
    OIL_HAZARD,
    DOOR_CLOSED,
    DOOR_OPEN,
    LOOT_CHEST,
    EXIT_STAIRS
}

data class DungeonTile(
    val x: Int,
    val y: Int,
    val type: GridTileType,
    val roomType: RoomType? = null,
    val surfaceType: SurfaceType = SurfaceType.NONE,
    val isWall: Boolean = false,
    val isExplored: Boolean = true
)

/**
 * 2D Array Representation of the Procedural Dungeon Map.
 * Converts WorldState data structures into a contiguous 2D grid matrix
 * optimized for fast OpenGL ES 3.0 rendering loops.
 */
class DungeonGridMap(val width: Int, val height: Int) {

    val tiles: Array<Array<DungeonTile>> = Array(height) { y ->
        Array(width) { x ->
            DungeonTile(x, y, GridTileType.CORRIDOR_FLOOR)
        }
    }

    fun updateFromWorldState(worldState: WorldState) {
        for (y in 0 until height) {
            for (x in 0 until width) {
                val isWall = y in worldState.walls.indices && x in worldState.walls[y].indices && worldState.walls[y][x]
                val isRoad = y in worldState.roadTiles.indices && x in worldState.roadTiles[y].indices && worldState.roadTiles[y][x]
                val isWater = y in worldState.waterTiles.indices && x in worldState.waterTiles[y].indices && worldState.waterTiles[y][x]
                val isExplored = worldState.isExplored(x, y)

                val room = worldState.rooms.firstOrNull { it.contains(x, y) }
                val surface = worldState.surfaces[Pair(x, y)]?.type ?: SurfaceType.NONE
                val door = worldState.doors[Pair(x, y)]
                val loot = worldState.loot[Pair(x, y)]
                val isExit = x == worldState.exitPosition.first && y == worldState.exitPosition.second

                val tileType = when {
                    isWall -> GridTileType.WALL
                    isExit -> GridTileType.EXIT_STAIRS
                    door != null -> if (door.isOpen) GridTileType.DOOR_OPEN else GridTileType.DOOR_CLOSED
                    loot != null -> GridTileType.LOOT_CHEST
                    surface == SurfaceType.FIRE -> GridTileType.FIRE_HAZARD
                    surface == SurfaceType.POISON -> GridTileType.POISON_HAZARD
                    surface == SurfaceType.ELECTRIFIED_WATER -> GridTileType.ELECTRIFIED_HAZARD
                    surface == SurfaceType.OIL -> GridTileType.OIL_HAZARD
                    isWater -> GridTileType.WATER
                    isRoad -> GridTileType.ROAD
                    room != null -> GridTileType.ROOM_FLOOR
                    else -> GridTileType.CORRIDOR_FLOOR
                }

                val old = tiles[y][x]
                if (old.type != tileType || old.roomType != room?.type || old.surfaceType != surface || old.isWall != isWall || old.isExplored != isExplored) {
                    tiles[y][x] = DungeonTile(
                    x = x,
                    y = y,
                    type = tileType,
                    roomType = room?.type,
                    surfaceType = surface,
                    isWall = isWall,
                    isExplored = isExplored
                    )
                }
            }
        }
    }

    companion object {
        fun fromWorldState(worldState: WorldState): DungeonGridMap {
            val gridMap = DungeonGridMap(worldState.width, worldState.height)
            gridMap.updateFromWorldState(worldState)
            return gridMap
        }
    }

    operator fun get(x: Int, y: Int): DungeonTile? {
        if (y in 0 until height && x in 0 until width) {
            return tiles[y][x]
        }
        return null
    }
}
