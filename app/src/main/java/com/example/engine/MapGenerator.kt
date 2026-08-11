package com.example.engine

import com.example.model.*
import kotlin.math.*
import kotlin.random.Random

/**
 * Represents a single ASCII-style voxel/tile fitting the terminal cyber aesthetic.
 */
data class AsciiTile(
    val symbol: Char,
    val name: String,
    val isSolid: Boolean,
    val colorHex: String = "#00FF66",
    val description: String = ""
) {
    companion object {
        val VOID = AsciiTile(' ', "Void", false, "#000000", "Empty space")
        val WALL = AsciiTile('#', "Cyber Wall", true, "#00FFCC", "Reinforced alloy wall")
        val FLOOR = AsciiTile('.', "Grid Floor", false, "#1A3322", "Polymer floor tile")
        val ROAD = AsciiTile('=', "Neon Highway", false, "#FF007F", "Paved cyber road")
        val WATER = AsciiTile('~', "Coolant Channel", false, "#0099FF", "Electrified coolant fluid")
        val PIPE = AsciiTile('|', "Data Conduit", true, "#FF9900", "High-voltage fiber pipe")
        val DOOR = AsciiTile('+', "Security Gate", true, "#FFFF00", "Encrypted blast door")
        val TERMINAL = AsciiTile('T', "Hacking Terminal", false, "#00FF00", "Interactive network node")
        val VENT = AsciiTile('^', "Ventilation Shaft", false, "#888888", "Maintenance crawlspace")
        val HAZARD = AsciiTile('!', "Acid Leak", false, "#FF3333", "Corrosive chemical puddle")
        val SERVER = AsciiTile('H', "Mainframe Server", true, "#AA00FF", "Data processing stack")
    }
}

/**
 * Node in the Sparse Voxel Directed Acyclic Graph (DAG).
 */
sealed interface DagNode {
    val id: Int
}

data class DagLeafNode(
    override val id: Int,
    val tile: AsciiTile
) : DagNode

data class DagInternalNode(
    override val id: Int,
    val children: List<Int> // 4 children for 2D Quad-DAG (NW, NE, SW, SE)
) : DagNode

/**
 * Memory-efficient Sparse Voxel Directed Acyclic Graph (DAG).
 * Deduplicates identical sub-grids across arbitrary map dimensions to optimize
 * storage, traversal, and rendering for massive open-world cyberpunk layouts.
 */
class SparseVoxelDAG(
    val rootSize: Int = 64
) {
    private var nextId = 1
    private val nodeTable = mutableMapOf<Int, DagNode>()
    private val leafLookup = mutableMapOf<AsciiTile, Int>()
    private val internalLookup = mutableMapOf<List<Int>, Int>()

    var rootId: Int = getOrCreateLeaf(AsciiTile.VOID)
        private set

    var totalDeduplicatedNodesSaved: Long = 0
        private set

    /**
     * Retrieve or instantiate a canonical leaf node for a given tile.
     */
    fun getOrCreateLeaf(tile: AsciiTile): Int {
        return leafLookup.getOrPut(tile) {
            val id = nextId++
            val node = DagLeafNode(id, tile)
            nodeTable[id] = node
            id
        }
    }

    /**
     * Retrieve or instantiate a canonical internal DAG node given 4 child node IDs.
     */
    fun getOrCreateInternal(children: List<Int>): Int {
        require(children.size == 4) { "DAG node must have 4 quadrant children" }
        return internalLookup.getOrPut(children) {
            val id = nextId++
            val node = DagInternalNode(id, children)
            nodeTable[id] = node
            id
        } ?: run {
            totalDeduplicatedNodesSaved++
            internalLookup[children]!!
        }
    }

    /**
     * Build or rebuild the DAG from a 2D tile array (must be square with size power of 2).
     */
    fun buildFromGrid(grid: Array<Array<AsciiTile>>) {
        val size = grid.size
        rootId = buildSubtree(grid, 0, 0, size)
    }

    private fun buildSubtree(grid: Array<Array<AsciiTile>>, x: Int, y: Int, size: Int): Int {
        if (size == 1) {
            val tile = if (y in grid.indices && x in grid[y].indices) grid[y][x] else AsciiTile.VOID
            return getOrCreateLeaf(tile)
        }

        val half = size / 2
        val nw = buildSubtree(grid, x, y, half)
        val ne = buildSubtree(grid, x + half, y, half)
        val sw = buildSubtree(grid, x, y + half, half)
        val se = buildSubtree(grid, x + half, y + half, half)

        return getOrCreateInternal(listOf(nw, ne, sw, se))
    }

    /**
     * Point query tile at (x, y) coordinates with O(log N) depth lookup.
     */
    fun getTileAt(x: Int, y: Int, size: Int = rootSize): AsciiTile {
        if (x !in 0 until size || y !in 0 until size) return AsciiTile.VOID
        return querySubtree(rootId, x, y, size)
    }

    private fun querySubtree(nodeId: Int, x: Int, y: Int, size: Int): AsciiTile {
        val node = nodeTable[nodeId] ?: return AsciiTile.VOID
        when (node) {
            is DagLeafNode -> return node.tile
            is DagInternalNode -> {
                val half = size / 2
                val isRight = x >= half
                val isBottom = y >= half

                val childIdx = when {
                    !isRight && !isBottom -> 0 // NW
                    isRight && !isBottom -> 1  // NE
                    !isRight && isBottom -> 2  // SW
                    else -> 3                  // SE
                }

                val nextX = if (isRight) x - half else x
                val nextY = if (isBottom) y - half else y

                return querySubtree(node.children[childIdx], nextX, nextY, half)
            }
        }
    }

    /**
     * Compute node compression ratio metrics.
     */
    fun getDagStats(): String {
        val uniqueNodes = nodeTable.size
        val leafCount = leafLookup.size
        val internalCount = internalLookup.size
        return "DAG Stats: $uniqueNodes Unique Nodes ($leafCount Leaves, $internalCount Branching Nodes) | Reused Duplicates Saved: $totalDeduplicatedNodesSaved"
    }
}

/**
 * Result data class for MapGenerator output.
 */
data class GeneratedMapData(
    val width: Int,
    val height: Int,
    val asciiRender: String,
    val tiles: Array<Array<AsciiTile>>,
    val dag: SparseVoxelDAG,
    val rooms: List<RoomData>,
    val playerStart: Pair<Int, Int>,
    val exitPos: Pair<Int, Int>
)

/**
 * Procedural Map Generator fitting the terminal cyber aesthetic, powered by
 * a Sparse Voxel DAG representation for memory efficiency across large openworld maps.
 */
class MapGenerator(
    private val seed: Long = System.currentTimeMillis()
) {
    private val random = Random(seed)

    /**
     * Generates a procedurally random grid map with ASCII tiles and builds a Sparse Voxel DAG.
     */
    fun generateMap(
        width: Int = 64,
        height: Int = 64,
        zoneType: ZoneType = ZoneType.CITY
    ): GeneratedMapData {
        // Enforce power-of-2 size for Quadtree DAG root compatibility
        val dim = maxOf(32, maxOf(width, height)).let { nextPowerOfTwo(it) }
        val tiles = Array(dim) { Array(dim) { AsciiTile.WALL } }
        val rooms = mutableListOf<RoomData>()

        when (zoneType) {
            ZoneType.CITY -> generateCyberCity(tiles, dim, rooms)
            ZoneType.BUILDING -> generateServerFacility(tiles, dim, rooms)
            ZoneType.COLLECTORS -> generateSubLevelMatrix(tiles, dim, rooms)
        }

        // Place Player Start and Exit
        val startPos = rooms.firstOrNull()?.let { Pair(it.centerX, it.centerY) } ?: Pair(2, 2)
        val exitPos = rooms.lastOrNull()?.let { Pair(it.centerX, it.centerY) } ?: Pair(dim - 3, dim - 3)

        tiles[startPos.second][startPos.first] = AsciiTile.FLOOR
        tiles[exitPos.second][exitPos.first] = AsciiTile.TERMINAL

        // Build Sparse Voxel DAG
        val dag = SparseVoxelDAG(dim)
        dag.buildFromGrid(tiles)

        // Render ASCII text display
        val asciiText = renderAsciiGrid(tiles, dim, dim)

        return GeneratedMapData(
            width = dim,
            height = dim,
            asciiRender = asciiText,
            tiles = tiles,
            dag = dag,
            rooms = rooms,
            playerStart = startPos,
            exitPos = exitPos
        )
    }

    private fun generateCyberCity(tiles: Array<Array<AsciiTile>>, dim: Int, rooms: MutableList<RoomData>) {
        // Fill base with floor
        for (y in 0 until dim) {
            for (x in 0 until dim) {
                tiles[y][x] = AsciiTile.FLOOR
            }
        }

        // Carve grid roads
        val roadInterval = 10
        for (y in 0 until dim) {
            for (x in 0 until dim) {
                if (x % roadInterval == 0 || y % roadInterval == 0) {
                    tiles[y][x] = AsciiTile.ROAD
                } else if ((x % roadInterval == 1 || y % roadInterval == 1) && random.nextFloat() < 0.15f) {
                    tiles[y][x] = AsciiTile.WATER // Coolant canals
                }
            }
        }

        // Populate building blocks inside road grids
        var roomId = 1
        for (ry in 1 until dim - roadInterval step roadInterval) {
            for (rx in 1 until dim - roadInterval step roadInterval) {
                val blockW = roadInterval - 2
                val blockH = roadInterval - 2

                if (random.nextFloat() < 0.8f) {
                    // Create building outline
                    for (by in 0 until blockH) {
                        for (bx in 0 until blockW) {
                            val tx = rx + bx
                            val ty = ry + by
                            if (bx == 0 || bx == blockW - 1 || by == 0 || by == blockH - 1) {
                                tiles[ty][tx] = AsciiTile.WALL
                            } else {
                                tiles[ty][tx] = if (random.nextFloat() < 0.1f) AsciiTile.SERVER else AsciiTile.FLOOR
                            }
                        }
                    }

                    // Add door facing road
                    tiles[ry + blockH / 2][rx] = AsciiTile.DOOR

                    rooms.add(
                        RoomData(
                            id = roomId++,
                            x = rx,
                            y = ry,
                            w = blockW,
                            h = blockH,
                            type = RoomType.OFFICE
                        )
                    )
                }
            }
        }
    }

    private fun generateServerFacility(tiles: Array<Array<AsciiTile>>, dim: Int, rooms: MutableList<RoomData>) {
        // Default all walls
        for (y in 0 until dim) {
            for (x in 0 until dim) {
                tiles[y][x] = AsciiTile.WALL
            }
        }

        // Carve server rooms and corridors
        val roomCount = random.nextInt(8, 14)
        var roomId = 1

        for (i in 0 until roomCount) {
            val rw = random.nextInt(6, 12)
            val rh = random.nextInt(6, 12)
            val rx = random.nextInt(2, dim - rw - 2)
            val ry = random.nextInt(2, dim - rh - 2)

            val room = RoomData(
                id = roomId++,
                x = rx,
                y = ry,
                w = rw,
                h = rh,
                type = if (i % 2 == 0) RoomType.SERVER_FARM else RoomType.SECURITY
            )

            // Carve interior
            for (y in ry until ry + rh) {
                for (x in rx until rx + rw) {
                    if (y == ry || y == ry + rh - 1 || x == rx || x == rx + rw - 1) {
                        tiles[y][x] = AsciiTile.WALL
                    } else {
                        tiles[y][x] = if ((x + y) % 3 == 0) AsciiTile.SERVER else AsciiTile.FLOOR
                    }
                }
            }

            // Door
            tiles[ry + rh / 2][rx] = AsciiTile.DOOR

            // Connect corridor to previous room
            if (rooms.isNotEmpty()) {
                val prev = rooms.last()
                carveCorridor(tiles, prev.centerX, prev.centerY, room.centerX, room.centerY)
            }

            rooms.add(room)
        }
    }

    private fun generateSubLevelMatrix(tiles: Array<Array<AsciiTile>>, dim: Int, rooms: MutableList<RoomData>) {
        // Cellular automata matrix tunnel generation
        val chanceToStartAlive = 0.45f
        var map = Array(dim) { BooleanArray(dim) { random.nextFloat() < chanceToStartAlive } }

        // Cellular automata smoothing
        for (step in 0..4) {
            val nextMap = Array(dim) { BooleanArray(dim) }
            for (y in 0 until dim) {
                for (x in 0 until dim) {
                    val nbs = countAliveNeighbors(map, x, y, dim)
                    nextMap[y][x] = if (map[y][x]) nbs >= 4 else nbs >= 5
                }
            }
            map = nextMap
        }

        // Convert boolean map to ASCII tiles
        for (y in 0 until dim) {
            for (x in 0 until dim) {
                if (x == 0 || x == dim - 1 || y == 0 || y == dim - 1 || map[y][x]) {
                    tiles[y][x] = AsciiTile.WALL
                } else {
                    val randVal = random.nextFloat()
                    tiles[y][x] = when {
                        randVal < 0.05f -> AsciiTile.HAZARD
                        randVal < 0.10f -> AsciiTile.WATER
                        randVal < 0.15f -> AsciiTile.PIPE
                        randVal < 0.20f -> AsciiTile.VENT
                        else -> AsciiTile.FLOOR
                    }
                }
            }
        }
    }

    private fun carveCorridor(tiles: Array<Array<AsciiTile>>, x1: Int, y1: Int, x2: Int, y2: Int) {
        var cx = x1
        var cy = y1

        while (cx != x2) {
            tiles[cy][cx] = AsciiTile.FLOOR
            cx += if (x2 > cx) 1 else -1
        }
        while (cy != y2) {
            tiles[cy][cx] = AsciiTile.FLOOR
            cy += if (y2 > cy) 1 else -1
        }
    }

    private fun countAliveNeighbors(map: Array<BooleanArray>, x: Int, y: Int, dim: Int): Int {
        var count = 0
        for (i in -1..1) {
            for (j in -1..1) {
                if (i == 0 && j == 0) continue
                val nx = x + i
                val ny = y + j
                if (nx < 0 || ny < 0 || nx >= dim || ny >= dim || map[ny][nx]) {
                    count++
                }
            }
        }
        return count
    }

    /**
     * Renders a 2D tile grid into a clean terminal ASCII string display.
     */
    fun renderAsciiGrid(tiles: Array<Array<AsciiTile>>, width: Int, height: Int): String {
        val sb = StringBuilder()
        sb.append("┌").append("─".repeat(width)).append("┐\n")

        for (y in 0 until height) {
            sb.append("│")
            for (x in 0 until width) {
                sb.append(tiles[y][x].symbol)
            }
            sb.append("│\n")
        }

        sb.append("└").append("─".repeat(width)).append("┘")
        return sb.toString()
    }

    private fun nextPowerOfTwo(n: Int): Int {
        var count = 0
        var v = n
        if (v > 0 && (v and (v - 1)) == 0) return v
        while (v != 0) {
            v = v shr 1
            count++
        }
        return 1 shl count
    }
}
