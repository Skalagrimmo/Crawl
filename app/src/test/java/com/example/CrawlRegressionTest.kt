package com.example

import com.example.engine.GameEngine
import com.example.engine.TurnManager
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class CrawlRegressionTest {
    private fun enemy(id: String, x: Int, y: Int, archetype: EnemyArchetype = EnemyArchetype.RANGED) =
        Enemy(id, id, 30, 30, 0, 0, 10, 0, 5, 5, "test", Pair(x,y), archetype = archetype)

    private fun world(vararg enemies: Enemy): WorldState = WorldState(
        playerX = 2, playerY = 2, width = 10, height = 10,
        walls = Array(10) { BooleanArray(10) },
        roadTiles = Array(10) { BooleanArray(10) },
        waterTiles = Array(10) { BooleanArray(10) },
        explored = Array(10) { BooleanArray(10) },
        enemies = enemies.associateBy { it.position }
    )

    @Test fun generatedFloorPreservesTerrainAndRoomData() {
        for (floor in listOf(1, 2, 7, 12)) {
            val data = GameEngine.generateFloor(floor)
            val state = data.toWorldState()
            assertEquals(data.width, state.width)
            assertEquals(data.height, state.height)
            assertSame(data.roadTiles, state.roadTiles)
            assertSame(data.waterTiles, state.waterTiles)
            assertSame(data.rooms, state.rooms)
            assertSame(data.surfaces, state.surfaces)
            assertEquals(data.playerStart, Pair(state.playerX,state.playerY))
            assertEquals(data.exitPosition, state.exitPosition)
            assertFalse(state.isWall(state.playerX, state.playerY))
            assertFalse(state.isWall(state.exitPosition.first, state.exitPosition.second))
        }
    }

    @Test fun lockedDoorsAndWallsBlockSightAndMovement() {
        val door = Door(Pair(3, 2), isLocked = true)
        val map = world().copy(doors = mapOf(door.position to door))
        assertFalse(map.canSee(Pair(2,2), Pair(4,2)))
        assertFalse(map.isPassable(3,2))
        assertFalse(map.isPassable(-1,2))
        val open = map.copy(doors = mapOf(door.position to door.copy(isOpen = true)))
        assertTrue(open.canSee(Pair(2,2), Pair(4,2)))
        map.walls[2][3] = true
        assertFalse(open.canSee(Pair(2,2), Pair(4,2)))
    }

    @Test fun onlyLocalVisibleEnemiesJoinEncounter() {
        val initial = enemy("initial", 3, 2)
        val hidden = enemy("hidden", 5, 2)
        val far = enemy("far", 9, 9)
        val map = world(initial, hidden, far)
        map.walls[2][4] = true
        val combat = TurnManager().startCombat(map, initial, tacticalRadius = 4)
        assertEquals(listOf("PLAYER", "initial"), combat.turnQueue)
    }

    @Test fun enemyTurnStopsAtPlayerDeathAndDoesNotMutateInput() {
        val first = enemy("first", 3, 2)
        val second = enemy("second", 2, 3)
        val map = world(first, second)
        val manager = TurnManager()
        val combat = manager.startCombat(map, first).copy(turn = CombatTurn.ENEMY)
        val player = PlayerStats(hp = 5, shield = 4)
        val result = manager.processEnemyTurns(combat, map, player)
        assertEquals(0, result.updatedPlayerStats.hp)
        assertEquals(0, result.updatedPlayerStats.shield)
        assertEquals(5, player.hp)
        assertEquals(1, result.logs.count { it.startsWith("SNIPE") })
        assertEquals(CombatTurn.PLAYER, result.updatedCombatState.turn)
        assertEquals(6, result.updatedCombatState.playerAp)
    }

    @Test fun weatherStateAndSurfaceMetadataSurviveConversion() {
        val data = GameEngine.generateFloor(1)
        val withSurface = data.copy(surfaces = mapOf(data.playerStart to TileSurface(SurfaceType.OIL, 5)))
        assertEquals(TileSurface(SurfaceType.OIL, 5), withSurface.toWorldState().surfaces[data.playerStart])
    }
}
