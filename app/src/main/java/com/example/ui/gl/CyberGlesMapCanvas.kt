package com.example.ui.gl

import android.opengl.GLSurfaceView
import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.model.PlayerStats
import com.example.model.WeatherState
import com.example.model.WorldState
import com.example.ui.GbcPaletteMode

/**
 * OpenGL ES 3.0 Hardware-Accelerated Dungeon Map Viewport Composable.
 * Renders the game level and world graphics using native GLES 3.0 via GLSurfaceView,
 * while handling keyboard input (WASD / Arrow Keys) and passing state to the renderer.
 */
@Composable
fun CyberGlesMapCanvas(
    worldState: WorldState,
    weatherState: WeatherState,
    playerStats: PlayerStats,
    lightMap: Array<FloatArray>,
    gbcPalette: GbcPaletteMode = GbcPaletteMode.MSX1_VDP,
    is3xFovMode: Boolean = true,
    showLcdMatrix: Boolean = true,
    showGbcBezel: Boolean = false,
    weatherIntensity: Float = 1.0f,
    onMove: ((Int, Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember {
        CyberGLES3Renderer().apply {
            setContext(context)
        }
    }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(worldState, weatherState, playerStats, lightMap, gbcPalette, is3xFovMode, showLcdMatrix, showGbcBezel, weatherIntensity) {
        renderer.updateState(
            worldState = worldState,
            weatherState = weatherState,
            playerStats = playerStats,
            lightMap = lightMap,
            gbcPalette = gbcPalette,
            is3xFovMode = is3xFovMode,
            showLcdMatrix = showLcdMatrix,
            showGbcBezel = showGbcBezel,
            weatherIntensity = weatherIntensity
        )
    }

    AndroidView(
        factory = { ctx ->
            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(3)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        },
        update = { glSurfaceView ->
            renderer.updateState(
                worldState = worldState,
                weatherState = weatherState,
                playerStats = playerStats,
                lightMap = lightMap,
                gbcPalette = gbcPalette,
                is3xFovMode = is3xFovMode,
                showLcdMatrix = showLcdMatrix,
                showGbcBezel = showGbcBezel,
                weatherIntensity = weatherIntensity
            )
            glSurfaceView.requestRender()
        },
        modifier = modifier
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.W, Key.DirectionUp, Key.NumPad8 -> {
                            onMove?.invoke(0, -1)
                            true
                        }
                        Key.S, Key.DirectionDown, Key.NumPad2 -> {
                            onMove?.invoke(0, 1)
                            true
                        }
                        Key.A, Key.DirectionLeft, Key.NumPad4 -> {
                            onMove?.invoke(-1, 0)
                            true
                        }
                        Key.D, Key.DirectionRight, Key.NumPad6 -> {
                            onMove?.invoke(1, 0)
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    )
}

