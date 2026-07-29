package com.example.ui.gl

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.example.model.*
import com.example.ui.GbcPaletteMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/**
 * Modern OpenGL ES 3.0 Hardware-Accelerated Isometric Dungeon Engine Renderer.
 * Renders the 2.5D tactical level map, isometric walls, entities, lighting,
 * and weather effects directly via GLES 3.0 graphics pipeline.
 */
class CyberGLES3Renderer : GLSurfaceView.Renderer {

    @Volatile
    private var worldState: WorldState? = null
    @Volatile
    private var weatherState: WeatherState? = null
    @Volatile
    private var playerStats: PlayerStats? = null
    @Volatile
    private var lightMap: Array<FloatArray>? = null
    @Volatile
    private var gbcPalette: GbcPaletteMode = GbcPaletteMode.POCKET
    @Volatile
    private var is3xFovMode: Boolean = true
    @Volatile
    private var showLcdMatrix: Boolean = true
    @Volatile
    private var showGbcBezel: Boolean = false

    @Volatile
    private var appContext: Context? = null

    val camera = OrthographicCamera2D()
    private val shader = GridOrthoShader()
    private val spriteShader = SpriteShader()

    private var playerTextureId = 0

    private var viewportWidth = 800f
    private var viewportHeight = 600f

    companion object {
        private const val MAX_VERTICES = 120000
        private const val VERTEX_STRIDE_FLOATS = 7 // x, y, z, r, g, b, a
        private const val VERTEX_STRIDE_BYTES = VERTEX_STRIDE_FLOATS * 4

        private const val SPRITE_STRIDE_FLOATS = 9 // x, y, z, u, v, r, g, b, a
        private const val SPRITE_STRIDE_BYTES = SPRITE_STRIDE_FLOATS * 4
    }

    private val vertexData = FloatArray(MAX_VERTICES * VERTEX_STRIDE_FLOATS)
    private val lineData = FloatArray(MAX_VERTICES * VERTEX_STRIDE_FLOATS)
    private val spriteData = FloatArray(1000 * SPRITE_STRIDE_FLOATS)

    private val vertexBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(MAX_VERTICES * VERTEX_STRIDE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private val lineBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(MAX_VERTICES * VERTEX_STRIDE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private val spriteBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(1000 * SPRITE_STRIDE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var triangleVertexCount = 0
    private var lineVertexCount = 0
    private var spriteVertexCount = 0

    @Volatile
    private var dungeonGridMap: DungeonGridMap? = null

    @Volatile
    private var weatherIntensity: Float = 1.0f

    fun setContext(context: Context) {
        this.appContext = context.applicationContext
    }

    fun updateState(
        worldState: WorldState,
        weatherState: WeatherState,
        playerStats: PlayerStats,
        lightMap: Array<FloatArray>,
        gbcPalette: GbcPaletteMode,
        is3xFovMode: Boolean,
        showLcdMatrix: Boolean,
        showGbcBezel: Boolean,
        weatherIntensity: Float = 1.0f
    ) {
        this.worldState = worldState
        this.weatherState = weatherState
        this.playerStats = playerStats
        this.lightMap = lightMap
        this.gbcPalette = gbcPalette
        this.is3xFovMode = is3xFovMode
        this.showLcdMatrix = showLcdMatrix
        this.showGbcBezel = showGbcBezel
        this.weatherIntensity = weatherIntensity
        this.dungeonGridMap = DungeonGridMap.fromWorldState(worldState)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.04f, 0.04f, 0.04f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shader.initialize()
        spriteShader.initialize()

        appContext?.let { ctx ->
            val resId = ctx.resources.getIdentifier("img_player_sprite_1785314778083", "drawable", ctx.packageName)
            if (resId != 0) {
                playerTextureId = SpriteShader.loadTexture(ctx, resId)
            }
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        viewportWidth = width.toFloat().coerceAtLeast(10f)
        viewportHeight = height.toFloat().coerceAtLeast(10f)

        // Set camera orthographic viewport
        camera.setViewport(viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val palette = gbcPalette
        val bgClr = palette.bg

        GLES30.glClearColor(bgClr.red, bgClr.green, bgClr.blue, 1.0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        if (shader.programHandle == 0) return
        val currentWorld = worldState ?: return
        val stats = playerStats ?: return

        val gridW = currentWorld.width
        val gridH = currentWorld.height
        val playerX = currentWorld.playerX.toFloat()
        val playerY = currentWorld.playerY.toFloat()

        val maxIsoSpan = gridW + gridH
        val fovSpanDivisor = if (is3xFovMode) 0.22f else 0.48f
        val minDimension = minOf(viewportWidth, viewportHeight)
        val baseIsoTileW = (minDimension / (maxIsoSpan * fovSpanDivisor)).coerceIn(
            if (is3xFovMode) 14f else 28f,
            if (is3xFovMode) 42f else 84f
        )
        val baseIsoTileH = baseIsoTileW * 0.5f
        val baseWallHeight = baseIsoTileH * 2.2f

        val centerX = viewportWidth / 2f
        val centerY = viewportHeight / 2f

        val playerIsoX = (playerX - playerY) * (baseIsoTileW / 2f)
        val playerIsoY = (playerX + playerY) * (baseIsoTileH / 2f)

        // Update Orthographic Camera target position & matrices
        camera.lookAt(playerIsoX, playerIsoY - baseIsoTileH * 0.5f)

        shader.use()
        shader.setOrthoMatrix(camera.mvpMatrix)

        triangleVertexCount = 0
        lineVertexCount = 0

        val camOffsetX = 0f
        val camOffsetY = 0f

        // 1. Draw Background Grid Canvas Rect
        addRect(0f, 0f, viewportWidth, viewportHeight, -90f, palette.bg)

        // 2. Procedural 2D Array Dungeon Grid Map Rendering Pass
        val currentLight = lightMap
        val gridMap = dungeonGridMap ?: DungeonGridMap.fromWorldState(currentWorld)
        val currentWeather = weatherState
        val visionPenalty = currentWeather?.condition?.visionModifier ?: 0

        for (y in 0 until gridH) {
            for (x in 0 until gridW) {
                val tile = gridMap[x, y] ?: continue

                val isoX = (x.toFloat() - y.toFloat()) * (baseIsoTileW / 2f)
                val isoY = (x.toFloat() + y.toFloat()) * (baseIsoTileH / 2f)

                // Culling off-screen tiles relative to camera center
                val cullingDx = abs(isoX - playerIsoX)
                val cullingDy = abs(isoY - playerIsoY)
                if (cullingDx > viewportWidth / 2f + baseIsoTileW * 2f ||
                    cullingDy > viewportHeight / 2f + baseWallHeight * 2.5f) {
                    continue
                }

                val depthZ = -50f + ((x + y).toFloat() / (gridW + gridH).toFloat()) * 40f
                var lightVal = if (currentLight != null && y in currentLight.indices && x in currentLight[y].indices) {
                    currentLight[y][x].coerceIn(0.15f, 1.0f)
                } else 0.8f

                // Apply Weather Low-Visibility Fog effect to grid map visuals
                val distToPlayer = sqrt((x - playerX).pow(2) + (y - playerY).pow(2))
                if (visionPenalty < 0) {
                    val fogStart = (5.5f + visionPenalty * 1.2f).coerceAtLeast(1.5f)
                    if (distToPlayer > fogStart) {
                        val fogFactor = (1.0f - (distToPlayer - fogStart) * 0.18f).coerceIn(0.12f, 1.0f)
                        lightVal *= fogFactor
                    }
                }

                val tX = isoX
                val tY = isoY - baseIsoTileH / 2f
                val rX = isoX + baseIsoTileW / 2f
                val rY = isoY
                val bX = isoX
                val bY = isoY + baseIsoTileH / 2f
                val lX = isoX - baseIsoTileW / 2f
                val lY = isoY

                if (tile.isWall) {
                    // Render 3D Isometric Wall Block
                    val topColor = multiplyColor(palette.mid, lightVal)
                    val leftColor = multiplyColor(palette.dark, lightVal * 0.75f)
                    val rightColor = multiplyColor(palette.dark, lightVal * 0.55f)

                    val topZ = depthZ + 5f
                    val wTY = tY - baseWallHeight
                    val wRY = rY - baseWallHeight
                    val wBY = bY - baseWallHeight
                    val wLY = lY - baseWallHeight

                    addDiamond(tX, wTY, rX, wRY, bX, wBY, lX, wLY, topZ, topColor)
                    addDiamondOutline(tX, wTY, rX, wRY, bX, wBY, lX, wLY, topZ + 0.1f, palette.light)

                    // Left Face
                    addQuad(
                        lX, lY, depthZ,
                        bX, bY, depthZ,
                        bX, wBY, topZ,
                        lX, wLY, topZ,
                        leftColor
                    )

                    // Right Face
                    addQuad(
                        bX, bY, depthZ,
                        rX, rY, depthZ,
                        rX, wRY, topZ,
                        bX, wBY, topZ,
                        rightColor
                    )
                } else {
                    // Render Floor Tile based on 2D Array Tile Type
                    var floorBaseColor = when (tile.type) {
                        GridTileType.WATER -> Color(0xFF0F3854)
                        GridTileType.ROAD -> Color(0xFF22252A)
                        GridTileType.FIRE_HAZARD -> Color(0xFFFF3300)
                        GridTileType.POISON_HAZARD -> Color(0xFF8800FF)
                        GridTileType.ELECTRIFIED_HAZARD -> Color(0xFF00E5FF)
                        GridTileType.OIL_HAZARD -> Color(0xFF443311)
                        GridTileType.ROOM_FLOOR -> when (tile.roomType) {
                            RoomType.SERVER_FARM -> Color(0xFF003B46)
                            RoomType.SECURITY -> Color(0xFF4A0E17)
                            RoomType.MEDBAY -> Color(0xFF07402F)
                            RoomType.ARMORY -> Color(0xFF522800)
                            RoomType.STORAGE -> Color(0xFF3B2F00)
                            RoomType.OFFICE -> Color(0xFF222A35)
                            else -> palette.dark
                        }
                        else -> palette.dark
                    }

                    // Apply Weather Atmospheric Floor Tinting
                    if (currentWeather != null) {
                        when (currentWeather.condition) {
                            WeatherCondition.LIGHT_RAIN, WeatherCondition.HEAVY_RAIN -> {
                                floorBaseColor = Color(
                                    (floorBaseColor.red * 0.8f).coerceIn(0f, 1f),
                                    (floorBaseColor.green * 1.15f).coerceIn(0f, 1f),
                                    (floorBaseColor.blue * 0.85f).coerceIn(0f, 1f),
                                    floorBaseColor.alpha
                                )
                            }
                            WeatherCondition.FOG -> {
                                floorBaseColor = Color(
                                    (floorBaseColor.red * 0.7f).coerceIn(0f, 1f),
                                    (floorBaseColor.green * 1.1f).coerceIn(0f, 1f),
                                    (floorBaseColor.blue * 1.25f).coerceIn(0f, 1f),
                                    floorBaseColor.alpha
                                )
                            }
                            WeatherCondition.ASH_SMOG -> {
                                floorBaseColor = Color(
                                    (floorBaseColor.red * 1.25f).coerceIn(0f, 1f),
                                    (floorBaseColor.green * 0.85f).coerceIn(0f, 1f),
                                    (floorBaseColor.blue * 0.65f).coerceIn(0f, 1f),
                                    floorBaseColor.alpha
                                )
                            }
                            WeatherCondition.STORM -> {
                                floorBaseColor = Color(
                                    (floorBaseColor.red * 0.7f).coerceIn(0f, 1f),
                                    (floorBaseColor.green * 0.9f).coerceIn(0f, 1f),
                                    (floorBaseColor.blue * 1.2f).coerceIn(0f, 1f),
                                    floorBaseColor.alpha
                                )
                            }
                            else -> {}
                        }
                    }

                    val litColor = multiplyColor(floorBaseColor, lightVal)
                    addDiamond(tX, tY, rX, rY, bX, bY, lX, lY, depthZ, litColor)

                    // Procedural Grid Line Accent
                    val outlineColor = when (tile.type) {
                        GridTileType.FIRE_HAZARD -> Color(0xFFFF9900)
                        GridTileType.POISON_HAZARD -> Color(0xFFCC00FF)
                        GridTileType.ELECTRIFIED_HAZARD -> Color(0xFF80F0FF)
                        GridTileType.ROOM_FLOOR -> multiplyColor(palette.light, lightVal * 0.35f)
                        else -> multiplyColor(palette.mid, lightVal * 0.3f)
                    }
                    addDiamondOutline(tX, tY, rX, rY, bX, bY, lX, lY, depthZ + 0.1f, outlineColor)
                }

                // Render Doors
                if (tile.type == GridTileType.DOOR_OPEN || tile.type == GridTileType.DOOR_CLOSED) {
                    val doorColor = if (tile.type == GridTileType.DOOR_OPEN) Color(0xFF4CAF50) else Color(0xFFFF9800)
                    addDiamond(tX, tY - 4f, rX - 4f, rY, bX, bY + 4f, lX + 4f, lY, depthZ + 1f, doorColor)
                }

                // Render Loot / Chests
                if (tile.type == GridTileType.LOOT_CHEST) {
                    val lootColor = Color(0xFFFFD700)
                    addDiamond(tX, tY - 8f, rX - 6f, rY, bX, bY + 6f, lX + 6f, lY, depthZ + 2f, lootColor)
                }

                // Render Exit / Stairs
                if (tile.type == GridTileType.EXIT_STAIRS) {
                    val exitColor = Color(0xFF00E676)
                    addDiamond(tX, tY - 12f, rX - 8f, rY, bX, bY + 8f, lX + 8f, lY, depthZ + 3f, exitColor)
                }
            }
        }

        // 3. Render Enemies
        for ((pos, enemy) in currentWorld.enemies) {
            val ex = pos.first.toFloat()
            val ey = pos.second.toFloat()
            val eIsoX = (ex - ey) * (baseIsoTileW / 2f)
            val eIsoY = (ex + ey) * (baseIsoTileH / 2f)

            val enemyColor = Color(0xFFFF5252)
            addCirclePoly(eIsoX, eIsoY - baseIsoTileH * 0.4f, 10f, baseIsoTileW * 0.35f, 8, enemyColor)
        }

        // 4. Render Player Character (2D Sprite & Distinct Cyberpunk Geometry)
        val pIsoX = playerIsoX
        val pIsoY = playerIsoY

        // 4a. Ground Shadow Base
        val shadowColor = Color(0x66000000)
        addDiamond(
            pIsoX, pIsoY - baseIsoTileH * 0.2f,
            pIsoX + baseIsoTileW * 0.35f, pIsoY,
            pIsoX, pIsoY + baseIsoTileH * 0.2f,
            pIsoX - baseIsoTileW * 0.35f, pIsoY,
            15f, shadowColor
        )

        // 4b. Pulsing Neon Cyberpunk Visor Aura Ring
        val pulse = (sin(System.currentTimeMillis() * 0.005f) * 0.5f + 0.5f)
        val visorGlowColor = if (stats.isNightVisionActive) Color(0xFF00FF66) else Color(0xFF00E5FF)
        addDiamondOutline(
            pIsoX, pIsoY - baseIsoTileH * 0.45f,
            pIsoX + baseIsoTileW * 0.45f, pIsoY,
            pIsoX, pIsoY + baseIsoTileH * 0.45f,
            pIsoX - baseIsoTileW * 0.45f, pIsoY,
            16f, visorGlowColor.copy(alpha = 0.5f + pulse * 0.5f)
        )

        // 4c. Directional Chevron Pointer
        val dir = currentWorld.playerDirection
        val dirDx = dir.first.toFloat()
        val dirDy = dir.second.toFloat()
        val pointerIsoX = pIsoX + (dirDx - dirDy) * (baseIsoTileW * 0.35f)
        val pointerIsoY = pIsoY + (dirDx + dirDy) * (baseIsoTileH * 0.35f)
        addCirclePoly(pointerIsoX, pointerIsoY, 17f, 6f, 6, Color(0xFFFFE500))

        // 4d. Humanoid Character Geometry (Legs, Torso, Armor, Shoulders, Head & Visor)
        val headY = pIsoY - baseIsoTileH * 1.6f
        val torsoY = pIsoY - baseIsoTileH * 1.0f
        val legsY = pIsoY - baseIsoTileH * 0.4f

        val armorBaseColor = Color(0xFF1E2230)
        val armorHighlight = Color(0xFF2E3448)
        val coreGlow = Color(0xFF00E5FF)

        // Legs (Left & Right Cyber Limbs)
        addRect(pIsoX - 6f, legsY - 8f, pIsoX - 2f, pIsoY - 2f, 18f, armorBaseColor)
        addRect(pIsoX + 2f, legsY - 8f, pIsoX + 6f, pIsoY - 2f, 18f, armorBaseColor)

        // Torso / Chest Armor
        addRect(pIsoX - 10f, headY + 12f, pIsoX + 10f, torsoY + 8f, 19f, armorHighlight)
        // Core Reactor Glow
        addCirclePoly(pIsoX, torsoY - 2f, 20f, 4f, 8, coreGlow)

        // Shoulders & Arms
        addRect(pIsoX - 15f, headY + 14f, pIsoX - 10f, headY + 28f, 19f, armorBaseColor)
        addRect(pIsoX + 10f, headY + 14f, pIsoX + 15f, headY + 28f, 19f, armorBaseColor)

        // Helmet / Head
        addCirclePoly(pIsoX, headY, 21f, 8f, 8, armorHighlight)

        // Cyber Visor
        val visorXOffset = (dirDx - dirDy) * 3f
        val visorYOffset = (dirDx + dirDy) * 2f
        addRect(
            pIsoX - 6f + visorXOffset, headY - 2f + visorYOffset,
            pIsoX + 6f + visorXOffset, headY + 3f + visorYOffset,
            22f, visorGlowColor
        )

        // 4e. Dynamic Weather Particle & Atmospheric Visual Pass
        renderWeatherEffects(currentWorld, weatherState)

        // Upload and execute world geometry draw calls
        drawTriangleBatch()
        drawLineBatch()
        drawSpriteBatch()

        // 5. Screen-Space LCD Matrix Grid Overlay Lines (GLES 3.0 Line Pass using Projection Matrix)
        if (showLcdMatrix) {
            shader.use()
            shader.setOrthoMatrix(camera.projectionMatrix)
            lineVertexCount = 0
            var lx = 0f
            val lcdStep = 6f
            while (lx < viewportWidth) {
                pushLineVertex(lx, 0f, 30f, 0f, 0f, 0f, 0.12f)
                pushLineVertex(lx, viewportHeight, 30f, 0f, 0f, 0f, 0.12f)
                lx += lcdStep
            }
            drawLineBatch()
        }
    }

    private fun drawTriangleBatch() {
        if (triangleVertexCount <= 0) return

        vertexBuffer.position(0)
        vertexBuffer.put(vertexData, 0, triangleVertexCount * VERTEX_STRIDE_FLOATS)

        vertexBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, vertexBuffer)

        vertexBuffer.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, vertexBuffer)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, triangleVertexCount)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun drawLineBatch() {
        if (lineVertexCount <= 0) return

        lineBuffer.position(0)
        lineBuffer.put(lineData, 0, lineVertexCount * VERTEX_STRIDE_FLOATS)

        lineBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, lineBuffer)

        lineBuffer.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, VERTEX_STRIDE_BYTES, lineBuffer)

        GLES30.glLineWidth(1.5f)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVertexCount)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
    }

    private fun drawSpriteBatch() {
        if (spriteVertexCount <= 0) return

        spriteShader.use()
        spriteShader.setOrthoMatrix(camera.mvpMatrix)

        if (playerTextureId != 0) {
            spriteShader.setUseTexture(true)
            spriteShader.bindTexture(playerTextureId)
        } else {
            spriteShader.setUseTexture(false)
        }

        spriteBuffer.position(0)
        spriteBuffer.put(spriteData, 0, spriteVertexCount * SPRITE_STRIDE_FLOATS)

        spriteBuffer.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, SPRITE_STRIDE_BYTES, spriteBuffer)

        spriteBuffer.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, SPRITE_STRIDE_BYTES, spriteBuffer)

        spriteBuffer.position(5)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, SPRITE_STRIDE_BYTES, spriteBuffer)

        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, spriteVertexCount)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
    }

    /**
     * Calculates half-texel inset UV coordinates for a 32x32 sprite frame in a spritesheet
     * to eliminate edge bleeding from adjacent pixels.
     */
    private fun calculateSpriteUVs(
        col: Int,
        row: Int,
        frameWidth: Float = 32.0f,
        frameHeight: Float = 32.0f,
        sheetWidth: Float = 96.0f,
        sheetHeight: Float = 128.0f
    ): FloatArray {
        val halfTexelU = 0.5f / sheetWidth
        val halfTexelV = 0.5f / sheetHeight

        val uMin = (col * frameWidth) / sheetWidth + halfTexelU
        val uMax = ((col + 1) * frameWidth) / sheetWidth - halfTexelU

        val vMin = (row * frameHeight) / sheetHeight + halfTexelV
        val vMax = ((row + 1) * frameHeight) / sheetHeight - halfTexelV

        return floatArrayOf(uMin, vMin, uMax, vMax)
    }

    private fun addSpriteQuad(
        left: Float, top: Float, right: Float, bottom: Float, z: Float,
        uMin: Float, vMin: Float, uMax: Float, vMax: Float,
        color: Color
    ) {
        pushSpriteVertex(left, top, z, uMin, vMin, color)
        pushSpriteVertex(right, top, z, uMax, vMin, color)
        pushSpriteVertex(left, bottom, z, uMin, vMax, color)

        pushSpriteVertex(right, top, z, uMax, vMin, color)
        pushSpriteVertex(right, bottom, z, uMax, vMax, color)
        pushSpriteVertex(left, bottom, z, uMin, vMax, color)
    }

    private fun pushSpriteVertex(x: Float, y: Float, z: Float, u: Float, v: Float, color: Color) {
        if (spriteVertexCount >= 1000) return
        val base = spriteVertexCount * SPRITE_STRIDE_FLOATS
        spriteData[base + 0] = x
        spriteData[base + 1] = y
        spriteData[base + 2] = z
        spriteData[base + 3] = u
        spriteData[base + 4] = v
        spriteData[base + 5] = color.red
        spriteData[base + 6] = color.green
        spriteData[base + 7] = color.blue
        spriteData[base + 8] = color.alpha
        spriteVertexCount++
    }

    private fun pushTriangleVertex(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        if (triangleVertexCount >= MAX_VERTICES) return
        val base = triangleVertexCount * VERTEX_STRIDE_FLOATS
        vertexData[base + 0] = x
        vertexData[base + 1] = y
        vertexData[base + 2] = z
        vertexData[base + 3] = r
        vertexData[base + 4] = g
        vertexData[base + 5] = b
        vertexData[base + 6] = a
        triangleVertexCount++
    }

    private fun pushLineVertex(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        if (lineVertexCount >= MAX_VERTICES) return
        val base = lineVertexCount * VERTEX_STRIDE_FLOATS
        lineData[base + 0] = x
        lineData[base + 1] = y
        lineData[base + 2] = z
        lineData[base + 3] = r
        lineData[base + 4] = g
        lineData[base + 5] = b
        lineData[base + 6] = a
        lineVertexCount++
    }

    private fun addDiamond(
        tX: Float, tY: Float, rX: Float, rY: Float, bX: Float, bY: Float, lX: Float, lY: Float,
        z: Float, color: Color
    ) {
        val r = color.red
        val g = color.green
        val b = color.blue
        val a = color.alpha
        // Tri 1: Top, Right, Bottom
        pushTriangleVertex(tX, tY, z, r, g, b, a)
        pushTriangleVertex(rX, rY, z, r, g, b, a)
        pushTriangleVertex(bX, bY, z, r, g, b, a)
        // Tri 2: Top, Bottom, Left
        pushTriangleVertex(tX, tY, z, r, g, b, a)
        pushTriangleVertex(bX, bY, z, r, g, b, a)
        pushTriangleVertex(lX, lY, z, r, g, b, a)
    }

    private fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        color: Color
    ) {
        val r = color.red
        val g = color.green
        val b = color.blue
        val a = color.alpha
        // Tri 1: 1, 2, 3
        pushTriangleVertex(x1, y1, z1, r, g, b, a)
        pushTriangleVertex(x2, y2, z2, r, g, b, a)
        pushTriangleVertex(x3, y3, z3, r, g, b, a)
        // Tri 2: 1, 3, 4
        pushTriangleVertex(x1, y1, z1, r, g, b, a)
        pushTriangleVertex(x3, y3, z3, r, g, b, a)
        pushTriangleVertex(x4, y4, z4, r, g, b, a)
    }

    private fun addDiamondOutline(
        tX: Float, tY: Float, rX: Float, rY: Float, bX: Float, bY: Float, lX: Float, lY: Float,
        z: Float, color: Color
    ) {
        val r = color.red
        val g = color.green
        val b = color.blue
        val a = color.alpha

        pushLineVertex(tX, tY, z, r, g, b, a)
        pushLineVertex(rX, rY, z, r, g, b, a)

        pushLineVertex(rX, rY, z, r, g, b, a)
        pushLineVertex(bX, bY, z, r, g, b, a)

        pushLineVertex(bX, bY, z, r, g, b, a)
        pushLineVertex(lX, lY, z, r, g, b, a)

        pushLineVertex(lX, lY, z, r, g, b, a)
        pushLineVertex(tX, tY, z, r, g, b, a)
    }

    private fun addRect(
        x: Float, y: Float, w: Float, h: Float, z: Float, color: Color
    ) {
        addQuad(
            x, y, z,
            x + w, y, z,
            x + w, y + h, z,
            x, y + h, z,
            color
        )
    }

    private fun addCirclePoly(
        cx: Float, cy: Float, z: Float, radius: Float, segments: Int, color: Color
    ) {
        val step = (2 * Math.PI / segments).toFloat()
        val r = color.red
        val g = color.green
        val b = color.blue
        val a = color.alpha

        for (i in 0 until segments) {
            val angle1 = i * step
            val angle2 = (i + 1) * step

            val x1 = cx + cos(angle1) * radius
            val y1 = cy + sin(angle1) * radius
            val x2 = cx + cos(angle2) * radius
            val y2 = cy + sin(angle2) * radius

            pushTriangleVertex(cx, cy, z, r, g, b, a)
            pushTriangleVertex(x1, y1, z, r, g, b, a)
            pushTriangleVertex(x2, y2, z, r, g, b, a)
        }
    }

    private fun renderWeatherEffects(world: WorldState, weather: WeatherState?) {
        if (weather == null || weatherIntensity <= 0.001f) return
        val condition = weather.condition
        val timeSec = (System.currentTimeMillis() % 1000000L) * 0.001f
        val intensity = weatherIntensity.coerceIn(0f, 2f)

        when (condition) {
            WeatherCondition.LIGHT_RAIN, WeatherCondition.HEAVY_RAIN -> {
                val isHeavy = condition == WeatherCondition.HEAVY_RAIN
                val baseCount = if (isHeavy) 260 else 130
                val count = (baseCount * intensity).toInt()
                val rainColor = if (isHeavy) Color(0xDD7FFF00) else Color(0xAA39FF14) // Acid Green / Corrosive Yellow-Green
                val speed = if (isHeavy) 620f else 420f
                val streakLen = if (isHeavy) 22f else 14f

                for (i in 0 until count) {
                    val seed = i * 1337
                    val startX = (seed % viewportWidth.toInt()).toFloat()
                    val startY = (seed * 31 % viewportHeight.toInt()).toFloat()

                    val currY = (startY + timeSec * speed) % (viewportHeight + 40f) - 20f
                    val currX = (startX - (timeSec * 120f) % viewportWidth + viewportWidth) % viewportWidth

                    pushLineVertex(currX, currY, 25f, rainColor.red, rainColor.green, rainColor.blue, rainColor.alpha)
                    pushLineVertex(currX - 4f, currY + streakLen, 25f, rainColor.red, rainColor.green, rainColor.blue, rainColor.alpha * 0.25f)
                }

                // Splashes on ground tiles for heavy acid rain
                if (isHeavy && intensity > 0.1f) {
                    val splashCount = (18 * intensity).toInt()
                    for (i in 0 until splashCount) {
                        val splashSeed = i * 997 + (timeSec * 8f).toInt()
                        val sx = ((splashSeed * 17) % viewportWidth.toInt()).toFloat()
                        val sy = ((splashSeed * 37) % viewportHeight.toInt()).toFloat()
                        val phase = (timeSec * 10f + i) % 1.0f
                        val splashRadius = phase * 12f
                        val splashAlpha = (1.0f - phase) * 0.6f * intensity.coerceAtMost(1f)
                        addDiamondOutline(
                            sx, sy - splashRadius * 0.5f,
                            sx + splashRadius, sy,
                            sx, sy + splashRadius * 0.5f,
                            sx - splashRadius, sy,
                            24f, Color(0xFF7FFF00).copy(alpha = splashAlpha)
                        )
                    }
                }
            }
            WeatherCondition.STORM -> {
                val count = (280 * intensity).toInt()
                val stormColor = Color(0xEE00E5FF) // Electric Cyan
                val speed = 750f

                for (i in 0 until count) {
                    val seed = i * 2039
                    val startX = (seed % viewportWidth.toInt()).toFloat()
                    val startY = (seed * 47 % viewportHeight.toInt()).toFloat()

                    val currY = (startY + timeSec * speed) % (viewportHeight + 50f) - 25f
                    val currX = (startX - (timeSec * 220f) % viewportWidth + viewportWidth) % viewportWidth

                    pushLineVertex(currX, currY, 25f, stormColor.red, stormColor.green, stormColor.blue, stormColor.alpha)
                    pushLineVertex(currX - 8f, currY + 28f, 25f, stormColor.red, stormColor.green, stormColor.blue, stormColor.alpha * 0.2f)
                }

                // Occasional EMP Lightning Flash based on continuous game time
                val flashCycle = sin(timeSec * 3.5f)
                if (flashCycle > 0.94f && intensity > 0.2f) {
                    val flashAlpha = (((flashCycle - 0.94f) / 0.06f) * 0.35f * intensity.coerceAtMost(1f)).coerceIn(0.0f, 0.4f)
                    addRect(0f, 0f, viewportWidth, viewportHeight, 28f, Color.White.copy(alpha = flashAlpha))
                }
            }
            WeatherCondition.GLITCH_RAIN -> {
                val count = (120 * intensity).toInt()
                val speed = 350f
                for (i in 0 until count) {
                    val seed = i * 777
                    val startX = (seed % viewportWidth.toInt()).toFloat()
                    val startY = (seed * 19 % viewportHeight.toInt()).toFloat()

                    val currY = (startY + timeSec * speed) % (viewportHeight + 30f) - 15f
                    val currX = (startX + sin(timeSec * 10f + i) * 15f) % viewportWidth

                    val glitchColor = when (i % 3) {
                        0 -> Color(0xFFFF007F) // Magenta
                        1 -> Color(0xFF00E5FF) // Neon Cyan
                        else -> Color(0xFFFFE500) // Electric Yellow
                    }

                    addRect(currX, currY, 4f, 8f, 26f, glitchColor.copy(alpha = 0.8f))
                }

                // Horizontal CRT scanline glitch bands
                val glitchBandCount = (3 * intensity).toInt()
                for (g in 0 until glitchBandCount) {
                    val bandY = ((timeSec * 150f + g * 180f) % viewportHeight)
                    val bandH = 3f + (g * 2f)
                    addRect(0f, bandY, viewportWidth, bandH, 27f, Color(0x44FF0055))
                }
            }
            WeatherCondition.FOG -> {
                // Neon Fog Volumetric Clouds drifting
                val cloudCount = (14 * intensity).toInt()
                for (c in 0 until cloudCount) {
                    val seed = c * 1543
                    val baseX = (seed % viewportWidth.toInt()).toFloat()
                    val baseY = (seed * 53 % viewportHeight.toInt()).toFloat()

                    val driftX = baseX + sin(timeSec * 0.4f + c.toFloat()) * 60f
                    val driftY = baseY + cos(timeSec * 0.3f + c.toFloat()) * 30f
                    val radius = 120f + (c % 5) * 45f

                    val fogColor = if (c % 2 == 0) Color(0x2200E5FF) else Color(0x1D9C27B0)
                    addCirclePoly(driftX, driftY, 26f, radius, 12, fogColor)
                }

                // Screen-wide atmospheric fog shroud
                val fogPulse = (0.20f + sin(timeSec * 0.8f) * 0.05f) * intensity.coerceAtMost(1f)
                addRect(0f, 0f, viewportWidth, viewportHeight, 27f, Color(0xFF00E5FF).copy(alpha = fogPulse))
            }
            WeatherCondition.ASH_SMOG -> {
                // Ash Ember Tempest
                val count = (100 * intensity).toInt()
                for (i in 0 until count) {
                    val seed = i * 311
                    val startX = (seed % viewportWidth.toInt()).toFloat()
                    val startY = (seed * 83 % viewportHeight.toInt()).toFloat()

                    val currY = (startY - timeSec * 60f + viewportHeight) % viewportHeight
                    val currX = (startX + sin(timeSec * 2f + i.toFloat()) * 25f) % viewportWidth

                    val emberColor = if (i % 2 == 0) Color(0xDDFF5500) else Color(0xCCFFBB00)
                    addCirclePoly(currX, currY, 26f, 2.5f + (i % 3), 6, emberColor)
                }

                val ashAlpha = (0.15f * intensity).coerceIn(0f, 0.4f)
                addRect(0f, 0f, viewportWidth, viewportHeight, 27f, Color(0x33331100).copy(alpha = ashAlpha))
            }
            WeatherCondition.CLEAR -> {
                // Heat shimmer / atmospheric dust motes
                val moteCount = (20 * intensity).toInt()
                for (m in 0 until moteCount) {
                    val seed = m * 431
                    val mx = (seed % viewportWidth.toInt()).toFloat() + sin(timeSec + m.toFloat()) * 10f
                    val my = (seed * 29 % viewportHeight.toInt()).toFloat() - (timeSec * 15f % viewportHeight)
                    val currY = (my + viewportHeight) % viewportHeight
                    addCirclePoly(mx, currY, 25f, 1.5f, 4, Color.White.copy(alpha = 0.15f))
                }
            }
        }
    }

    private fun multiplyColor(color: Color, factor: Float): Color {
        val f = factor.coerceIn(0.05f, 1.0f)
        return Color(
            red = (color.red * f).coerceIn(0f, 1f),
            green = (color.green * f).coerceIn(0f, 1f),
            blue = (color.blue * f).coerceIn(0f, 1f),
            alpha = color.alpha
        )
    }
}

