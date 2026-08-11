package com.example.engine

import com.example.model.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class EnhancedBSPGenerator {

    private class BSPNode(val x: Int, val y: Int, val w: Int, val h: Int) {
        var left: BSPNode? = null
        var right: BSPNode? = null
        var room: RoomData? = null

        fun split(minSize: Int, maxDepth: Int, currentDepth: Int, rng: Random): Boolean {
            if (currentDepth >= maxDepth) return false
            if (left != null || right != null) return false

            val splitH = if (w / h.toFloat() >= 1.25f) false
            else if (h / w.toFloat() >= 1.25f) true
            else rng.nextBoolean()

            val max = (if (splitH) h else w) - minSize
            if (max <= minSize) return false

            val splitPos = rng.nextInt(minSize, max)

            if (splitH) {
                left = BSPNode(x, y, w, splitPos)
                right = BSPNode(x, y + splitPos, w, h - splitPos)
            } else {
                left = BSPNode(x, y, splitPos, h)
                right = BSPNode(x + splitPos, y, w - splitPos, h)
            }
            return true
        }

        fun getLeaves(): List<BSPNode> {
            val list = mutableListOf<BSPNode>()
            if (left == null && right == null) {
                list.add(this)
            } else {
                left?.let { list.addAll(it.getLeaves()) }
                right?.let { list.addAll(it.getLeaves()) }
            }
            return list
        }
    }

    /**
     * Procedurally generates corporate server facility maps for building levels.
     */
    fun generateBuilding(params: GenerationParams): DungeonResult {
        val floorNum = params.floorNumber
        val rng = Random(floorNum * 31337L + params.weatherCondition.ordinal * 7919L + 1234567L)

        val width = (params.width + (floorNum % 3) * 2).coerceIn(42, 64)
        val height = (params.height + (floorNum % 3) * 2).coerceIn(42, 64)

        val root = BSPNode(1, 1, width - 2, height - 2)
        val maxDepth = params.maxDepth.coerceIn(4, 6)
        val minRoomSize = params.minRoomSize.coerceIn(5, 8)

        fun splitTree(node: BSPNode, depth: Int) {
            if (depth < maxDepth && node.split(minRoomSize + 2, maxDepth, depth, rng)) {
                node.left?.let { splitTree(it, depth + 1) }
                node.right?.let { splitTree(it, depth + 1) }
            }
        }
        splitTree(root, 0)

        val leaves = root.getLeaves()
        val walls = Array(height) { BooleanArray(width) { true } }

        val roomTypes = listOf(
            RoomType.SERVER_FARM,
            RoomType.SECURITY,
            RoomType.STORAGE,
            RoomType.OFFICE,
            RoomType.ARMORY,
            RoomType.MEDBAY
        )

        val rooms = mutableListOf<RoomData>()
        var roomIdCounter = 1

        for (leaf in leaves) {
            val roomW = rng.nextInt(minRoomSize, minOf(leaf.w - 1, params.maxRoomSize))
            val roomH = rng.nextInt(minRoomSize, minOf(leaf.h - 1, params.maxRoomSize))
            val roomX = leaf.x + rng.nextInt(0, maxOf(1, leaf.w - roomW))
            val roomY = leaf.y + rng.nextInt(0, maxOf(1, leaf.h - roomH))

            val type = roomTypes[rng.nextInt(roomTypes.size)]
            val isDanger = type == RoomType.SECURITY || type == RoomType.ARMORY

            val room = RoomData(
                id = roomIdCounter++,
                x = roomX,
                y = roomY,
                w = roomW,
                h = roomH,
                type = type,
                isDangerZone = isDanger
            )
            leaf.room = room
            rooms.add(room)

            for (rx in roomX until roomX + roomW) {
                for (ry in roomY until roomY + roomH) {
                    walls[ry][rx] = false
                }
            }
        }

        fun connectNodes(node1: BSPNode, node2: BSPNode) {
            val r1 = node1.room ?: return
            val r2 = node2.room ?: return

            var cx = r1.centerX
            var cy = r1.centerY
            val targetX = r2.centerX
            val targetY = r2.centerY

            while (cx != targetX) {
                walls[cy][cx] = false
                cx += if (targetX > cx) 1 else -1
            }
            while (cy != targetY) {
                walls[cy][cx] = false
                cy += if (targetY > cy) 1 else -1
            }
        }

        fun connectBSPTree(node: BSPNode) {
            val l = node.left
            val r = node.right
            if (l != null && r != null) {
                val lLeaves = l.getLeaves()
                val rLeaves = r.getLeaves()
                if (lLeaves.isNotEmpty() && rLeaves.isNotEmpty()) {
                    val lNode = lLeaves[rng.nextInt(lLeaves.size)]
                    val rNode = rLeaves[rng.nextInt(rLeaves.size)]
                    connectNodes(lNode, rNode)
                }
                connectBSPTree(l)
                connectBSPTree(r)
            }
        }
        connectBSPTree(root)

        val playerStart = Pair(rooms.first().centerX, rooms.first().centerY)
        val exitPosition = Pair(rooms.last().centerX, rooms.last().centerY)

        ensurePathConnectivity(walls, width, height, playerStart, exitPosition)

        val doors = mutableMapOf<Pair<Int, Int>, Door>()
        for (room in rooms) {
            for (x in room.x until room.x + room.w) {
                val topY = room.y - 1
                val bottomY = room.y + room.h
                if (topY in 0 until height && !walls[topY][x] && doors.size < 20) {
                    val isLocked = rng.nextFloat() < 0.35f
                    doors[Pair(x, room.y)] = Door(Pair(x, room.y), isLocked = isLocked)
                }
                if (bottomY in 0 until height && !walls[bottomY][x] && doors.size < 20) {
                    val isLocked = rng.nextFloat() < 0.35f
                    doors[Pair(x, room.y + room.h - 1)] = Door(Pair(x, room.y + room.h - 1), isLocked = isLocked)
                }
            }
        }

        val (enemies, loot, surfaces) = populateEnemiesAndLoot(rng, params, rooms, walls, playerStart, exitPosition, doors, width, height)

        return DungeonResult(
            width = width,
            height = height,
            playerStart = playerStart,
            exitPosition = exitPosition,
            walls = walls,
            rooms = rooms,
            doors = doors,
            enemies = enemies,
            loot = loot,
            surfaces = surfaces
        )
    }

    /**
     * Procedurally generates Cyber City street grid layouts.
     */
    fun generateCity(params: GenerationParams): DungeonResult {
        val rng = Random(params.floorNumber * 31337L + 9999L)
        val width = 70
        val height = 70

        val root = BSPNode(2, 2, width - 4, height - 4)
        fun splitTree(node: BSPNode, depth: Int) {
            if (depth < 4 && node.split(12, 4, depth, rng)) {
                node.left?.let { splitTree(it, depth + 1) }
                node.right?.let { splitTree(it, depth + 1) }
            }
        }
        splitTree(root, 0)

        val leaves = root.getLeaves()
        val walls = Array(height) { BooleanArray(width) }
        val roadTiles = Array(height) { BooleanArray(width) }
        val waterTiles = Array(height) { BooleanArray(width) }

        val cityTypes = listOf(
            RoomType.RESIDENTIAL,
            RoomType.COMMERCIAL,
            RoomType.INDUSTRIAL,
            RoomType.PARK,
            RoomType.WATER
        )

        val rooms = mutableListOf<RoomData>()
        var blockId = 1

        for (x in 0 until width) {
            for (y in 0 until height) {
                if (x == 0 || x == width - 1 || y == 0 || y == height - 1) {
                    walls[y][x] = true
                } else {
                    roadTiles[y][x] = true
                }
            }
        }

        val doors = mutableMapOf<Pair<Int, Int>, Door>()

        for (leaf in leaves) {
            val type = cityTypes[(blockId - 1) % cityTypes.size]
            val bx = leaf.x + 2
            val by = leaf.y + 2
            val bw = maxOf(6, leaf.w - 4)
            val bh = maxOf(6, leaf.h - 4)

            val room = RoomData(
                id = blockId++,
                x = bx,
                y = by,
                w = bw,
                h = bh,
                type = type
            )
            rooms.add(room)

            for (x in bx until (bx + bw)) {
                for (y in by until (by + bh)) {
                    roadTiles[y][x] = false

                    when (type) {
                        RoomType.PARK -> {
                            if ((x + y) % 5 == 0) {
                                waterTiles[y][x] = true
                            }
                        }
                        RoomType.WATER -> {
                            waterTiles[y][x] = true
                        }
                        else -> {
                            if (x == bx || x == bx + bw - 1 || y == by || y == by + bh - 1) {
                                walls[y][x] = true
                            }
                        }
                    }
                }
            }

            if (type != RoomType.PARK && type != RoomType.WATER) {
                val doorPos = Pair(bx + bw / 2, by + bh - 1)
                walls[doorPos.second][doorPos.first] = false
                doors[doorPos] = Door(
                    position = doorPos,
                    isOpen = false,
                    isLocked = false,
                    transitionZone = ZoneType.BUILDING,
                    transitionFloor = 2,
                    transitionTargetPos = Pair(25, 25)
                )
            }
        }

        val playerStart = Pair(rooms.first().centerX, rooms.first().centerY)
        val exitPosition = Pair(rooms.last().centerX, rooms.last().centerY)

        ensurePathConnectivity(walls, width, height, playerStart, exitPosition)

        val (enemies, loot, surfaces) = populateEnemiesAndLoot(rng, params, rooms, walls, playerStart, exitPosition, doors, width, height, isCity = true, roadTiles = roadTiles)

        return DungeonResult(
            width = width,
            height = height,
            playerStart = playerStart,
            exitPosition = exitPosition,
            walls = walls,
            roadTiles = roadTiles,
            waterTiles = waterTiles,
            rooms = rooms,
            doors = doors,
            enemies = enemies,
            loot = loot,
            surfaces = surfaces
        )
    }

    /**
     * Procedurally generates Sub-Level Matrix / Collectors maps (bio-hazard sewers, liquid coolant channels).
     */
    fun generateCollectors(params: GenerationParams): DungeonResult {
        val floorNum = params.floorNumber
        val rng = Random(floorNum * 54321L + params.weatherCondition.ordinal * 3333L + 777L)

        val width = (params.width + 5).coerceIn(45, 65)
        val height = (params.height + 5).coerceIn(45, 65)

        val walls = Array(height) { BooleanArray(width) { true } }
        val waterTiles = Array(height) { BooleanArray(width) }
        val rooms = mutableListOf<RoomData>()

        val roomCount = 8 + (floorNum % 4)
        var roomId = 1

        for (r in 0 until roomCount) {
            val rw = rng.nextInt(6, 11)
            val rh = rng.nextInt(6, 11)
            val rx = rng.nextInt(3, width - rw - 3)
            val ry = rng.nextInt(3, height - rh - 3)

            val room = RoomData(
                id = roomId++,
                x = rx,
                y = ry,
                w = rw,
                h = rh,
                type = if (r % 2 == 0) RoomType.INDUSTRIAL else RoomType.STORAGE,
                isDangerZone = r % 3 == 0
            )
            rooms.add(room)

            for (x in rx until rx + rw) {
                for (y in ry until ry + rh) {
                    walls[y][x] = false
                    if (rng.nextFloat() < 0.25f) {
                        waterTiles[y][x] = true
                    }
                }
            }
        }

        for (i in 0 until rooms.size - 1) {
            val r1 = rooms[i]
            val r2 = rooms[i + 1]
            var cx = r1.centerX
            var cy = r1.centerY
            while (cx != r2.centerX || cy != r2.centerY) {
                walls[cy][cx] = false
                if (rng.nextBoolean() && cx != r2.centerX) {
                    cx += if (r2.centerX > cx) 1 else -1
                } else if (cy != r2.centerY) {
                    cy += if (r2.centerY > cy) 1 else -1
                }
            }
        }

        val playerStart = Pair(rooms.first().centerX, rooms.first().centerY)
        val exitPosition = Pair(rooms.last().centerX, rooms.last().centerY)

        ensurePathConnectivity(walls, width, height, playerStart, exitPosition)

        val doors = mutableMapOf<Pair<Int, Int>, Door>()
        val (enemies, loot, surfaces) = populateEnemiesAndLoot(rng, params, rooms, walls, playerStart, exitPosition, doors, width, height)

        return DungeonResult(
            width = width,
            height = height,
            playerStart = playerStart,
            exitPosition = exitPosition,
            walls = walls,
            waterTiles = waterTiles,
            rooms = rooms,
            doors = doors,
            enemies = enemies,
            loot = loot,
            surfaces = surfaces
        )
    }

    /**
     * Ensures playerStart can reach exitPosition using Breadth-First Search (BFS).
     * If unreachable, carves a direct L-shaped fallback tunnel.
     */
    private fun ensurePathConnectivity(
        walls: Array<BooleanArray>,
        width: Int,
        height: Int,
        start: Pair<Int, Int>,
        exit: Pair<Int, Int>
    ) {
        val visited = Array(height) { BooleanArray(width) }
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(start)
        visited[start.second][start.first] = true

        var reachable = false
        val dx = intArrayOf(0, 0, 1, -1)
        val dy = intArrayOf(1, -1, 0, 0)

        while (queue.isNotEmpty()) {
            val (cx, cy) = queue.removeFirst()
            if (cx == exit.first && cy == exit.second) {
                reachable = true
                break
            }
            for (i in 0..3) {
                val nx = cx + dx[i]
                val ny = cy + dy[i]
                if (nx in 0 until width && ny in 0 until height && !walls[ny][nx] && !visited[ny][nx]) {
                    visited[ny][nx] = true
                    queue.add(Pair(nx, ny))
                }
            }
        }

        if (!reachable) {
            var cx = start.first
            var cy = start.second
            while (cx != exit.first) {
                walls[cy][cx] = false
                cx += if (exit.first > cx) 1 else -1
            }
            while (cy != exit.second) {
                walls[cy][cx] = false
                cy += if (exit.second > cy) 1 else -1
            }
            walls[exit.second][exit.first] = false
        }
    }

    /**
     * Randomly spawns loot items and enemies with level-scaled stats, archetypes, and tactical stances.
     */
    private fun populateEnemiesAndLoot(
        rng: Random,
        params: GenerationParams,
        rooms: List<RoomData>,
        walls: Array<BooleanArray>,
        playerStart: Pair<Int, Int>,
        exitPosition: Pair<Int, Int>,
        doors: Map<Pair<Int, Int>, Door>,
        width: Int,
        height: Int,
        isCity: Boolean = false,
        roadTiles: Array<BooleanArray>? = null
    ): Triple<Map<Pair<Int, Int>, Enemy>, Map<Pair<Int, Int>, LootType>, Map<Pair<Int, Int>, TileSurface>> {
        val enemies = mutableMapOf<Pair<Int, Int>, Enemy>()
        val loot = mutableMapOf<Pair<Int, Int>, LootType>()
        val surfaces = mutableMapOf<Pair<Int, Int>, TileSurface>()

        val floorNum = params.floorNumber

        val candidateTiles = mutableListOf<Pair<Int, Int>>()
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val pos = Pair(x, y)
                val isWall = walls[y][x]
                val distFromStart = abs(x - playerStart.first) + abs(y - playerStart.second)
                val isNearPlayer = distFromStart < 5
                val isExit = pos == exitPosition
                val isDoor = doors.containsKey(pos)

                if (!isWall && !isNearPlayer && !isExit && !isDoor) {
                    if (isCity && roadTiles != null) {
                        if (roadTiles[y][x]) candidateTiles.add(pos)
                    } else {
                        candidateTiles.add(pos)
                    }
                }
            }
        }

        candidateTiles.shuffle(rng)

        val weather = params.weatherCondition
        if (weather.mapHazardDensity > 0f) {
            val hazardCount = (candidateTiles.size * weather.mapHazardDensity * 0.15f).toInt().coerceAtLeast(2)
            for (h in 0 until hazardCount) {
                if (candidateTiles.isNotEmpty()) {
                    val pos = candidateTiles.removeAt(0)
                    val surfaceType = when (weather) {
                        WeatherCondition.LIGHT_RAIN, WeatherCondition.HEAVY_RAIN -> SurfaceType.POISON
                        WeatherCondition.FOG, WeatherCondition.ASH_SMOG -> SurfaceType.OIL
                        WeatherCondition.STORM, WeatherCondition.GLITCH_RAIN, WeatherCondition.DATA_STORM -> SurfaceType.ELECTRIFIED_WATER
                        else -> SurfaceType.WATER
                    }
                    surfaces[pos] = TileSurface(type = surfaceType, duration = 99)
                }
            }
        }

        for (room in rooms) {
            val roomValid = candidateTiles.filter { room.contains(it.first, it.second) }.toMutableList()
            if (roomValid.isNotEmpty()) {
                val lootCount = rng.nextInt(1, 3)
                for (l in 0 until lootCount) {
                    if (roomValid.isNotEmpty()) {
                        val pos = roomValid.removeAt(0)
                        candidateTiles.remove(pos)

                        val lootType = when (room.type) {
                            RoomType.SERVER_FARM -> if (l % 2 == 0) LootType.TERMINAL else LootType.DATA_STORE
                            RoomType.SECURITY -> if (l % 3 == 0) LootType.TURRET else if (l % 3 == 1) LootType.CAMERA else LootType.KEYCARD
                            RoomType.STORAGE -> if (l % 2 == 0) LootType.CREDITS else LootType.WEAPON_MOD
                            RoomType.ARMORY -> if (l % 2 == 0) LootType.TURRET else LootType.WEAPON_MOD
                            RoomType.MEDBAY -> if (l % 2 == 0) LootType.MEDKIT else LootType.HEALING_STATION
                            else -> if (l % 2 == 0) LootType.CREDITS else LootType.SHIELD_CELL
                        }
                        loot[pos] = lootType
                    }
                }
            }
        }

        val isBossFloor = floorNum % 5 == 0
        if (isBossFloor && candidateTiles.isNotEmpty()) {
            val bossPos = candidateTiles.minByOrNull { abs(it.first - exitPosition.first) + abs(it.second - exitPosition.second) }
                ?: candidateTiles.removeAt(0)

            candidateTiles.remove(bossPos)

            val bossName = when (params.zone) {
                ZoneType.CITY -> "Syndicate Warlord v$floorNum.0"
                ZoneType.COLLECTORS -> "Sub-Level Bio-Abomination"
                else -> "SECOPS MECH COMMANDER v$floorNum.0"
            }

            enemies[bossPos] = Enemy(
                id = "boss_$floorNum",
                name = bossName,
                hp = 120 + floorNum * 40,
                maxHp = 120 + floorNum * 40,
                shield = 50 + floorNum * 20,
                maxShield = 50 + floorNum * 20,
                attack = 18 + floorNum * 5,
                defense = 8 + floorNum * 3,
                expValue = 150 + floorNum * 50,
                creditValue = 200 + floorNum * 60,
                type = bossName,
                position = bossPos,
                ap = 8,
                maxAp = 8,
                archetype = EnemyArchetype.MELEE,
                stance = EnemyStance.SURGE
            )
        }

        val targetEnemyCount = (rooms.size * (0.7f + floorNum * 0.12f)).toInt().coerceIn(4, 16)
        var enemyIdCounter = 1

        for (e in 0 until targetEnemyCount) {
            if (candidateTiles.isEmpty()) break
            val pos = candidateTiles.removeAt(0)

            val hp = 25 + floorNum * 14
            val attack = 7 + floorNum * 3
            val defense = 2 + floorNum * 2
            val exp = 20 + floorNum * 12
            val credits = 30 + floorNum * 15

            val archetype = when (e % 4) {
                0 -> EnemyArchetype.MELEE
                1 -> EnemyArchetype.RANGED
                2 -> EnemyArchetype.PYRO
                else -> EnemyArchetype.TOXIC
            }

            val name = when (archetype) {
                EnemyArchetype.MELEE -> if (isCity) "Syndicate Thug" else "SecOps Enforcer v${floorNum}.0"
                EnemyArchetype.RANGED -> "Cyber Sniper Unit"
                EnemyArchetype.PYRO -> "Thermal Pyromancer"
                EnemyArchetype.TOXIC -> "Acid Scrapper Guard"
            }

            val initialStance = when (e % 4) {
                0 -> EnemyStance.AGGRESSIVE
                1 -> EnemyStance.TACTICAL
                2 -> EnemyStance.DEFENSIVE
                else -> EnemyStance.TACTICAL
            }

            enemies[pos] = Enemy(
                id = "enemy_${floorNum}_${enemyIdCounter++}",
                name = name,
                hp = hp,
                maxHp = hp,
                shield = 10 + floorNum * 8,
                maxShield = 10 + floorNum * 8,
                attack = attack,
                defense = defense,
                expValue = exp,
                creditValue = credits,
                type = name,
                position = pos,
                ap = 6,
                maxAp = 6,
                archetype = archetype,
                stance = initialStance
            )
        }

        return Triple(enemies, loot, surfaces)
    }
}
