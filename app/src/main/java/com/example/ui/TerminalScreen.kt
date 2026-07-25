package com.example.ui

import com.example.engine.*
import com.example.viewmodel.GameScreenState
import com.example.viewmodel.SaveOverlayMode
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.GameEngine
import com.example.model.*
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.HackingMinigameState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TerminalScreen(viewModel: GameViewModel) {
    val gameScreenState by viewModel.gameScreenState.collectAsState()
    val saveOverlayMode by viewModel.saveOverlayMode.collectAsState()
    val slotMetadataMap by viewModel.slotMetadataMap.collectAsState()

    val playerStats by viewModel.playerStats.collectAsState()
    val worldState by viewModel.worldState.collectAsState()
    val combatState by viewModel.combatState.collectAsState()
    val weatherState by viewModel.weatherState.collectAsState()
    val hackingState by viewModel.hackingState.collectAsState()
    val shopActive by viewModel.shopActive.collectAsState()
    val augmentationActive by viewModel.augmentationActive.collectAsState()
    val logs by viewModel.terminalLogs.collectAsState()
    val lightMap by viewModel.lightMap.collectAsState()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    if (gameScreenState == GameScreenState.MAIN_MENU) {
        MainMenuScreen(
            viewModel = viewModel,
            isLandscape = isLandscape,
            slotMetadataMap = slotMetadataMap
        )
        if (saveOverlayMode != SaveOverlayMode.NONE) {
            SaveLoadDialogOverlay(
                mode = saveOverlayMode,
                slotMetadataMap = slotMetadataMap,
                viewModel = viewModel,
                isLandscape = isLandscape
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBg)
    ) {
        // Aesthetic Grid Background with Scanlines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rows = size.height / 30f
            val cols = size.width / 30f
            for (i in 0..rows.toInt()) {
                drawLine(
                    color = Color(0xFF0F0F24),
                    start = Offset(0f, i * 30f),
                    end = Offset(size.width, i * 30f),
                    strokeWidth = 1f
                )
            }
            for (i in 0..cols.toInt()) {
                drawLine(
                    color = Color(0xFF0F0F24),
                    start = Offset(i * 30f, 0f),
                    end = Offset(i * 30f, size.height),
                    strokeWidth = 1f
                )
            }
            for (y in 0..size.height.toInt() step 8) {
                drawLine(
                    color = Color(0x04CEF7FF),
                    start = Offset(0f, y.toFloat()),
                    end = Offset(size.width, y.toFloat()),
                    strokeWidth = 2f
                )
            }
        }

        // Render Portrait or Landscape Layout dynamically
        if (isLandscape) {
            TerminalLandscapeLayout(
                playerStats = playerStats,
                worldState = worldState,
                weatherState = weatherState,
                lightMap = lightMap,
                viewModel = viewModel
            )
        } else {
            TerminalPortraitLayout(
                playerStats = playerStats,
                worldState = worldState,
                weatherState = weatherState,
                lightMap = lightMap,
                viewModel = viewModel
            )
        }

        // --- Modals & Overlays ---
        if (combatState.inCombat) {
            CombatOverlay(combatState, playerStats, viewModel, isLandscape)
        }

        if (hackingState.active) {
            HackingOverlay(hackingState, playerStats, viewModel, isLandscape)
        }

        if (shopActive) {
            ShopOverlay(playerStats, viewModel, isLandscape)
        }

        if (augmentationActive) {
            AugmentationOverlay(playerStats, viewModel, isLandscape)
        }

        if (gameScreenState == GameScreenState.PAUSED) {
            PauseOverlay(viewModel, isLandscape)
        }

        if (saveOverlayMode != SaveOverlayMode.NONE) {
            SaveLoadDialogOverlay(
                mode = saveOverlayMode,
                slotMetadataMap = slotMetadataMap,
                viewModel = viewModel,
                isLandscape = isLandscape
            )
        }
    }
}

// --- PORTRAIT LAYOUT ---
@Composable
fun TerminalPortraitLayout(
    playerStats: PlayerStats,
    worldState: WorldState,
    weatherState: WeatherState,
    lightMap: Array<FloatArray>,
    viewModel: GameViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Atmospheric Weather & Status HUD Bar
        TopStatusBar(playerStats, weatherState, worldState, lightMap, viewModel)

        Spacer(modifier = Modifier.height(4.dp))

        // 2. Main Game Viewport: 2.5D Isometric Tactical Map Engine
        Box(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxWidth()
                .border(BorderStroke(1.5.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.85f))
                .mapSwipeControls { dx, dy -> viewModel.movePlayer(dx, dy) }
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Cyber2DMapCanvas(
                worldState = worldState,
                weatherState = weatherState,
                playerStats = playerStats,
                lightMap = lightMap,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 3. Compact Horizontal Status Strip
        val expRatio = playerStats.exp.toFloat() / playerStats.expToNextLevel.toFloat()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.3f)), RoundedCornerShape(8.dp))
                .background(CyberSurface)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LVL:${playerStats.level} | ⛀:${playerStats.credits} | ${playerStats.equippedWeapon} | ATK:${playerStats.attack}",
                    color = CyberText,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "EXP",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Box(
                        modifier = Modifier
                            .width(50.dp)
                            .height(5.dp)
                            .background(Color(0xFF14142B))
                            .border(0.5.dp, Color.Gray.copy(alpha = 0.3f), RoundedCornerShape(1.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(expRatio.coerceIn(0f, 1f))
                                .background(CyberSecondary)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // 4. Compact Control Console
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .border(BorderStroke(1.2.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                .background(CyberSurface)
                .padding(vertical = 8.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left Inventory Utilities
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Button(
                        onClick = { viewModel.useMedkit() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, CyberTertiary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("medkit_button")
                    ) {
                        Text("MEDKIT (${playerStats.medkits})", fontSize = 9.sp, color = CyberTertiary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Button(
                        onClick = { viewModel.useShieldCell() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, CyberPrimary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("shield_cell_button")
                    ) {
                        Text("SHIELD (${playerStats.shieldCells})", fontSize = 9.sp, color = CyberPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Button(
                        onClick = { viewModel.toggleShop(true) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, CyberSecondary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("BLACK_MKT", fontSize = 9.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }

                // Center Ergonomic Continuous D-Pad (Up, Down, Left, Right identical 38.dp size)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    DPadButton("▲", "move_up", buttonSize = 38.dp) { viewModel.movePlayer(0, -1) }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DPadButton("◀", "move_left", buttonSize = 38.dp) { viewModel.movePlayer(-1, 0) }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(CyberSecondary.copy(alpha = 0.2f))
                                .border(BorderStroke(1.2.dp, CyberSecondary), RoundedCornerShape(6.dp))
                                .clickable { viewModel.activateElevator() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("LIFT", fontSize = 9.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        DPadButton("▶", "move_right", buttonSize = 38.dp) { viewModel.movePlayer(1, 0) }
                    }
                    DPadButton("▼", "move_down", buttonSize = 38.dp) { viewModel.movePlayer(0, 1) }
                }

                // Right Quick Actions & Status Info
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Button(
                        onClick = { viewModel.activateElevator() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, CyberSecondary),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("ELEVATOR ⛛", fontSize = 9.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.3f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("KEYS: ${playerStats.keycards}", fontSize = 9.sp, color = CyberPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.3f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("HACK: ${playerStats.hackingSkill}", fontSize = 9.sp, color = CyberPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

// --- LANDSCAPE LAYOUT ---
@Composable
fun TerminalLandscapeLayout(
    playerStats: PlayerStats,
    worldState: WorldState,
    weatherState: WeatherState,
    lightMap: Array<FloatArray>,
    viewModel: GameViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Compact Status Header for Landscape
        TopStatusBar(playerStats, weatherState, worldState, lightMap, viewModel)

        Spacer(modifier = Modifier.height(4.dp))

        // Main Widescreen Split: Left Map, Right Info & Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // LEFT COLUMN: 2D Level Graphical Map Engine Viewport with Touch Swipe
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .border(BorderStroke(1.5.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .mapSwipeControls { dx, dy -> viewModel.movePlayer(dx, dy) }
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Cyber2DMapCanvas(
                    worldState = worldState,
                    weatherState = weatherState,
                    playerStats = playerStats,
                    lightMap = lightMap,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // RIGHT COLUMN: Dedicated Controls & D-Pad Console Panel
            Column(
                modifier = Modifier
                    .weight(1.0f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Top: Compact Status & Vitals Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.35f)), RoundedCornerShape(8.dp))
                        .background(CyberSurface)
                        .padding(6.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "░ DECK CHIP LVL ${playerStats.level} ░",
                                color = CyberPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "${playerStats.credits} ⛀",
                                color = CyberSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        ProgressBar("HP", playerStats.hp, playerStats.maxHp, CyberTertiary)
                        ProgressBar("SHD", playerStats.shield, playerStats.maxShield, CyberPrimary)
                    }
                }

                // Bottom: Full Dual Thumb Touch Controls Panel
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.35f)), RoundedCornerShape(8.dp))
                        .background(CyberSurface)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Thumb: Quick Utility Action Buttons
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Button(
                            onClick = { viewModel.useMedkit() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary.copy(alpha = 0.15f)),
                            border = BorderStroke(1.dp, CyberTertiary),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("medkit_button")
                        ) {
                            Text("MEDKIT (${playerStats.medkits})", fontSize = 8.sp, color = CyberTertiary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Button(
                            onClick = { viewModel.useShieldCell() },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary.copy(alpha = 0.15f)),
                            border = BorderStroke(1.dp, CyberPrimary),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("shield_cell_button")
                        ) {
                            Text("SHIELD (${playerStats.shieldCells})", fontSize = 8.sp, color = CyberPrimary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        Button(
                            onClick = { viewModel.toggleShop(true) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary.copy(alpha = 0.15f)),
                            border = BorderStroke(1.dp, CyberSecondary),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Text("BLACK_MKT", fontSize = 8.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }

                    // Right Thumb: Ergonomic Continuous D-Pad + LIFT
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        DPadButton("▲", "move_up", buttonSize = 36.dp) { viewModel.movePlayer(0, -1) }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            DPadButton("◀", "move_left", buttonSize = 36.dp) { viewModel.movePlayer(-1, 0) }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CyberSecondary.copy(alpha = 0.15f))
                                    .border(BorderStroke(1.dp, CyberSecondary), RoundedCornerShape(6.dp))
                                    .clickable { viewModel.activateElevator() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("LIFT", fontSize = 8.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                            }
                            DPadButton("▶", "move_right", buttonSize = 36.dp) { viewModel.movePlayer(1, 0) }
                        }
                        DPadButton("▼", "move_down", buttonSize = 36.dp) { viewModel.movePlayer(0, 1) }
                    }
                }
            }
        }
    }
}

// Map Swipe Control Modifier Helper
fun Modifier.mapSwipeControls(onSwipe: (dx: Int, dy: Int) -> Unit): Modifier = this.pointerInput(Unit) {
    var totalDx = 0f
    var totalDy = 0f
    val swipeThreshold = 20.dp.toPx()

    detectDragGestures(
        onDragStart = {
            totalDx = 0f
            totalDy = 0f
        },
        onDrag = { change, dragAmount ->
            change.consume()
            totalDx += dragAmount.x
            totalDy += dragAmount.y

            if (kotlin.math.abs(totalDx) > swipeThreshold || kotlin.math.abs(totalDy) > swipeThreshold) {
                if (kotlin.math.abs(totalDx) > kotlin.math.abs(totalDy)) {
                    if (totalDx > 0) onSwipe(1, 0) else onSwipe(-1, 0)
                } else {
                    if (totalDy > 0) onSwipe(0, 1) else onSwipe(0, -1)
                }
                totalDx = 0f
                totalDy = 0f
            }
        }
    )
}

// Custom D-Pad continuous tactile button helper (Hold down to step continuously)
@Composable
fun DPadButton(
    label: String,
    testTag: String,
    buttonSize: androidx.compose.ui.unit.Dp = 42.dp,
    onClick: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            onClick()
            delay(140) // Ergonomic initial hold delay
            while (isPressed) {
                onClick()
                delay(85) // Fast continuous movement interval
            }
        }
    }

    val btnBgAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.45f else 0.15f,
        animationSpec = tween(durationMillis = 60, easing = LinearEasing),
        label = "dpad_alpha"
    )
    val btnBorderAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1.0f else 0.6f,
        animationSpec = tween(durationMillis = 60, easing = LinearEasing),
        label = "dpad_border_alpha"
    )

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(RoundedCornerShape(6.dp))
            .background(if (isPressed) CyberPrimary.copy(alpha = 0.45f) else CyberPrimary.copy(alpha = btnBgAlpha))
            .border(
                BorderStroke(
                    1.4.dp,
                    if (isPressed) Color.White else CyberPrimary.copy(alpha = btnBorderAlpha)
                ),
                RoundedCornerShape(6.dp)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            awaitRelease()
                        } finally {
                            isPressed = false
                        }
                    }
                )
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isPressed) Color.White else CyberPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// Custom status bars
@Composable
fun TopStatusBar(
    stats: PlayerStats,
    ws: WeatherState,
    world: WorldState,
    lightMap: Array<FloatArray>,
    viewModel: GameViewModel
) {
    val zoneName = when (world.zone) {
        ZoneType.BUILDING -> "BLDG_0${world.currentFloor}"
        ZoneType.COLLECTORS -> "COLL_0${world.currentFloor}"
        ZoneType.CITY -> "CITY_0${world.currentFloor}"
    }

    val lightingManager = remember { LightingManager() }
    val lightLevel = lightingManager.getPlayerLightExposure(Pair(world.playerX, world.playerY), lightMap)
    val stealthMult = lightingManager.getEnemyDetectionMultiplier(Pair(world.playerX, world.playerY), lightMap, ws.condition)

    val weatherIcon = when (ws.condition) {
        WeatherCondition.CLEAR -> "☀"
        WeatherCondition.LIGHT_RAIN -> "🌧"
        WeatherCondition.HEAVY_RAIN -> "🌧⚡"
        WeatherCondition.STORM -> "⛈"
        WeatherCondition.GLITCH_RAIN -> "⚡"
        WeatherCondition.FOG -> "🌫"
        WeatherCondition.NEON_HAZE -> "🌆"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0A0F))
            .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.25f)), RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Vitals & Stealth
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(modifier = Modifier.size(5.dp).background(CyberTertiary, RoundedCornerShape(1.dp)))
                Text(
                    text = "${stats.hp} HP",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Box(modifier = Modifier.size(5.dp).background(CyberPrimary, RoundedCornerShape(1.dp)))
                Text(
                    text = "${stats.shield} EN",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            val expColor = if (lightLevel < 0.35f) CyberSecondary else if (lightLevel > 0.7f) CyberTertiary else CyberPrimary
            Text(
                text = "LGT:${(lightLevel * 100).toInt()}% DET:${(stealthMult * 100).toInt()}%",
                fontSize = 8.sp,
                color = expColor,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        // Right side: Cyberware Optics & Weather
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (stats.isNightVisionActive) Color(0xFF00FF66).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
                    .border(BorderStroke(0.8.dp, if (stats.isNightVisionActive) Color(0xFF00FF66) else Color.White.copy(alpha = 0.2f)), RoundedCornerShape(4.dp))
                    .clickable { viewModel.toggleNightVision() }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "NV ${if (stats.isNightVisionActive) "ON" else "OFF"}",
                    fontSize = 7.5.sp,
                    color = if (stats.isNightVisionActive) Color(0xFF00FF66) else Color.White.copy(alpha = 0.6f),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (stats.isThermalActive) Color(0xFFFF5500).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.05f))
                    .border(BorderStroke(0.8.dp, if (stats.isThermalActive) Color(0xFFFF5500) else Color.White.copy(alpha = 0.2f)), RoundedCornerShape(4.dp))
                    .clickable { viewModel.toggleThermalOptics() }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "TH ${if (stats.isThermalActive) "ON" else "OFF"}",
                    fontSize = 7.5.sp,
                    color = if (stats.isThermalActive) Color(0xFFFF5500) else Color.White.copy(alpha = 0.6f),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(CyberWarning.copy(alpha = 0.25f))
                    .border(BorderStroke(0.8.dp, CyberWarning), RoundedCornerShape(4.dp))
                    .clickable { viewModel.togglePause() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("top_status_pause_button")
            ) {
                Text(
                    text = "⏸ PAUSE",
                    fontSize = 7.5.sp,
                    color = CyberWarning,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (stats.attributePoints > 0) CyberTertiary.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.05f))
                    .border(BorderStroke(0.8.dp, if (stats.attributePoints > 0) CyberTertiary else Color.White.copy(alpha = 0.2f)), RoundedCornerShape(4.dp))
                    .clickable { viewModel.toggleAugmentationScreen(true) }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("top_status_augment_button")
            ) {
                Text(
                    text = if (stats.attributePoints > 0) "⚡ PTS: ${stats.attributePoints}" else "⚙ AUG",
                    fontSize = 7.5.sp,
                    color = if (stats.attributePoints > 0) CyberTertiary else Color.White.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(CyberSurface)
                    .border(BorderStroke(0.8.dp, CyberPrimary.copy(alpha = 0.5f)), RoundedCornerShape(4.dp))
                    .clickable { viewModel.triggerWeatherShift() }
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$zoneName $weatherIcon ${ws.condition.displayName} [ACC:${(ws.condition.accuracyModifier * 100).toInt()}% DOT:${ws.condition.dotDamagePerTurn}] (${ws.turnsRemaining}T)",
                    color = if (ws.condition.dotDamagePerTurn > 0) CyberTertiary else if (ws.condition.accuracyModifier < 1.0f) CyberWarning else CyberSecondary,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// Horizontal standard progress bars
@Composable
fun ProgressBar(label: String, valNow: Int, valMax: Int, barColor: Color) {
    val ratio = if (valMax > 0) valNow.toFloat() / valMax.toFloat() else 0f
    val ratioClamped = ratio.coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, fontSize = 9.sp, color = CyberText, fontFamily = FontFamily.Monospace)
            Text(text = "$valNow/$valMax", fontSize = 9.sp, color = Color.White, fontFamily = FontFamily.Monospace)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .background(Color(0xFF14142B))
                .border(0.5.dp, Color.Gray, RoundedCornerShape(1.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratioClamped)
                    .background(barColor)
            )
        }
    }
}

fun getZoneMapColor(zone: ZoneType): Color {
    return when (zone) {
        ZoneType.BUILDING -> CyberPrimary
        ZoneType.COLLECTORS -> CyberWarning
        ZoneType.CITY -> CyberTertiary
    }
}

fun getLogColor(msg: String): Color {
    return when {
        msg.startsWith("WARNING") || msg.startsWith("STORM") -> CyberTertiary
        msg.startsWith("SYS_FAIL") -> CyberTertiary
        msg.startsWith("VICTORY") || msg.startsWith("SUCCESS") || msg.startsWith("SEC_PASS") -> CyberSecondary
        msg.startsWith("JACK_IN") || msg.startsWith("PURCHASED") -> CyberSecondary
        msg.startsWith("MOVE_ERR") || msg.startsWith("SEC_BLOCK") || msg.startsWith("USE_ERR") -> CyberWarning
        else -> CyberText
    }
}
@Composable
fun CombatOverlay(cs: CombatState, stats: PlayerStats, viewModel: GameViewModel, isLandscape: Boolean = false) {
    val enemy = cs.activeEnemy
    val consoleListState = rememberLazyListState()

    LaunchedEffect(cs.logs.size) {
        if (cs.logs.isNotEmpty()) {
            consoleListState.scrollToItem(cs.logs.size - 1)
        }
    }

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB804040A))
                .padding(if (isLandscape) 6.dp else 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.90f else 0.98f)
                    .verticalScroll(rememberScrollState())
                    .border(1.5.dp, CyberTertiary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .background(Color(0xEC090E1A))
                    .padding(if (isLandscape) 8.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header & Turn / AP Info
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚔ TACTICAL GRID COMBAT ⚔",
                        color = CyberTertiary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "ROUND ${cs.roundNumber} // ${cs.turn.name}",
                        color = if (cs.turn == CombatTurn.PLAYER) CyberSecondary else CyberWarning,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Action Point (AP) Economy Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F1522))
                        .border(1.dp, CyberPrimary, RoundedCornerShape(4.dp))
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTION POINTS (AP):",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 1..cs.playerMaxAp) {
                            val isActive = i <= cs.playerAp
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(
                                        if (isActive) CyberSecondary else Color(0xFF222233),
                                        RoundedCornerShape(3.dp)
                                    )
                                    .border(1.dp, if (isActive) Color.White else Color.Gray, RoundedCornerShape(3.dp))
                            )
                        }
                    }
                    Text(
                        text = "${cs.playerAp} / ${cs.playerMaxAp} AP",
                        color = CyberSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Hostile Info Bar
                if (enemy != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CyberWarning, RoundedCornerShape(4.dp))
                            .background(CyberGridBg)
                            .padding(6.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "TARGET: ${enemy.name} [${enemy.archetype}]",
                                    color = CyberWarning,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "HP: ${enemy.hp}/${enemy.maxHp}",
                                    color = CyberTertiary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            ProgressBar("HOSTILE HP", enemy.hp, enemy.maxHp, CyberTertiary)
                            ProgressBar("HOSTILE SHIELD", enemy.shield, enemy.maxShield, CyberPrimary)
                        }
                    }
                }

                // Combat Console Log
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isLandscape) 60.dp else 85.dp)
                        .border(1.dp, CyberPrimary, RoundedCornerShape(4.dp))
                        .background(CyberBg)
                        .padding(4.dp)
                ) {
                    LazyColumn(state = consoleListState, modifier = Modifier.fillMaxSize()) {
                        items(cs.logs) { log ->
                            Text(
                                text = "» $log",
                                color = getLogColor(log),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Player Health / Shield Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "CHASSIS HP: ${stats.hp}/${stats.maxHp}", color = CyberTertiary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "SHIELD: ${stats.shield}/${stats.maxShield}", color = CyberPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }

                if (cs.turn == CombatTurn.PLAYER) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SELECT ELEMENTAL / TACTICAL SKILL:",
                            color = Color.LightGray,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )

                        // Skill Grid Selection Buttons
                        val skills = CombatSkill.values().toList()
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(skills) { skill ->
                                val isSelected = cs.selectedSkill == skill
                                Button(
                                    onClick = { viewModel.selectCombatSkill(skill) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) CyberSecondary else Color(0xFF1E2230)
                                    ),
                                    shape = RoundedCornerShape(4.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${skill.displayName} (${skill.apCost} AP)",
                                        fontSize = 9.sp,
                                        color = if (isSelected) CyberBg else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Execute Skill & Grid Step Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val target = cs.selectedTargetPos ?: enemy?.position ?: Pair(0, 0)
                                    viewModel.executeSelectedSkillOnTarget(target.first, target.second)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1.2f).testTag("fire_skill_btn")
                            ) {
                                Text(
                                    text = "CAST ${cs.selectedSkill.displayName} [${cs.selectedSkill.apCost} AP]",
                                    fontSize = 10.sp,
                                    color = CyberBg,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = { viewModel.endPlayerTurn() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF553311)),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(0.8f).testTag("end_turn_btn")
                            ) {
                                Text("PASS TURN", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }

                        // Tactical Movement D-Pad on Grid during combat
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MOVE (1 AP/tile):",
                                color = CyberPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = { viewModel.movePlayerTacticalInCombat(0, -1) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                                    contentPadding = PaddingValues(1.dp),
                                    modifier = Modifier.size(32.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("▲", fontSize = 10.sp, color = CyberBg) }
                                Button(
                                    onClick = { viewModel.movePlayerTacticalInCombat(0, 1) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                                    contentPadding = PaddingValues(1.dp),
                                    modifier = Modifier.size(32.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("▼", fontSize = 10.sp, color = CyberBg) }
                                Button(
                                    onClick = { viewModel.movePlayerTacticalInCombat(-1, 0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                                    contentPadding = PaddingValues(1.dp),
                                    modifier = Modifier.size(32.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("◄", fontSize = 10.sp, color = CyberBg) }
                                Button(
                                    onClick = { viewModel.movePlayerTacticalInCombat(1, 0) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                                    contentPadding = PaddingValues(1.dp),
                                    modifier = Modifier.size(32.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("►", fontSize = 10.sp, color = CyberBg) }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = { viewModel.useMedkit() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF882222)),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("HEAL (${stats.medkits})", fontSize = 8.sp, color = Color.White) }
                                Button(
                                    onClick = { viewModel.useShieldCell() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF224488)),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(4.dp)
                                ) { Text("SHD (${stats.shieldCells})", fontSize = 8.sp, color = Color.White) }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .background(Color(0xFF161622)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "░ EXECUTING ENEMY TURN TACTICS ░",
                            color = CyberWarning,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

// --- Breach Protocol Interactive Hacking Puzzle Overlay (Landscape-aware) ---
@Composable
fun HackingOverlay(hs: HackingMinigameState, stats: PlayerStats, viewModel: GameViewModel, isLandscape: Boolean = false) {
    Dialog(
        onDismissRequest = { viewModel.cancelHacking() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB804040A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(1.5.dp, CyberPrimary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .background(Color(0xEC090E1A))
                    .padding(if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "💾 BREACH_PROTOCOL // CRYPTO BYPASS",
                        color = CyberPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "BUFFER: ${hs.buffer.size}/4",
                        color = CyberSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HorizontalDivider(color = CyberPrimary, thickness = 1.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberGridBg)
                        .border(0.5.dp, CyberPrimary, RoundedCornerShape(2.dp))
                        .padding(6.dp)
                ) {
                    Text(
                        text = "TARGET CHIP COMPILER SEQUENCE:",
                        color = CyberPrimary,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        hs.sequence.forEach { code ->
                            Box(
                                modifier = Modifier
                                    .border(1.dp, CyberSecondary, RoundedCornerShape(2.dp))
                                    .background(Color(0xFF0C1D0F))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = code,
                                    color = CyberSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // Interactive Matrix
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberPrimary, RoundedCornerShape(4.dp))
                        .background(CyberGridBg)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (r in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (c in 0 until 4) {
                                val cellVal = hs.matrix[r][c]
                                val cellPos = Pair(r, c)
                                val isSelected = hs.selectedCells.contains(cellPos)
                                val isCellSelectable = if (hs.isRowSelection) {
                                    r == hs.activeIndex
                                } else {
                                    c == hs.activeIndex
                                } && !isSelected

                                val borderStrokeColor = when {
                                    isSelected -> Color.Transparent
                                    isCellSelectable -> CyberSecondary
                                    else -> Color(0xFF1E1E3A)
                                }

                                val bgColour = when {
                                    isSelected -> CyberDarkMuted
                                    isCellSelectable -> Color(0xFF0F2414)
                                    else -> CyberBg
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(bgColour)
                                        .border(1.dp, borderStrokeColor, RoundedCornerShape(4.dp))
                                        .clickable(enabled = isCellSelectable) {
                                            viewModel.clickHackingCell(r, c)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cellVal,
                                        color = if (isCellSelectable) CyberSecondary else CyberText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.resetHackingMinigame() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberWarning),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("REBOOT (20 ⛀)", color = CyberBg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.cancelHacking() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ABORT BYPASS", color = CyberBg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// --- Black Market Shop (Proxy Console Dialog) (Landscape-aware) ---
@Composable
fun ShopOverlay(stats: PlayerStats, viewModel: GameViewModel, isLandscape: Boolean = false) {
    val items = listOf(
        Triple("MEDKIT", "Nanosuture Injector (+50 HP)", 30),
        Triple("SHIELD_CELL", "Electro Shield Cell (+40 EN)", 25),
        Triple("WEAPON_UPGRADE", "Overload Blade (+4 ATK)", 80),
        Triple("DECK_CHIP", "A.I. Chipset (+6 Hack)", 90),
        Triple("KEYCARD", "Gateway Override Keycard", 50)
    )

    Dialog(
        onDismissRequest = { viewModel.toggleShop(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB804040A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(1.5.dp, CyberSecondary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .background(Color(0xEC090E1A))
                    .padding(if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🛒 BLACK_MARKET // COMM-LINK",
                        color = CyberSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "CREDITS: ${stats.credits} ⛀",
                        color = CyberSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HorizontalDivider(color = CyberSecondary, thickness = 1.dp)

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items.forEach { (id, desc, cost) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, Color(0xFF264C30), RoundedCornerShape(4.dp))
                                .background(CyberGridBg)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = id,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = desc,
                                    color = CyberText,
                                    fontSize = 8.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Button(
                                onClick = { viewModel.buyShopItem(id, cost) },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary),
                                shape = RoundedCornerShape(4.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(26.dp)
                            ) {
                                Text("$cost ⛀", color = CyberBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Button(
                    onClick = { viewModel.toggleShop(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("DECOUPLE SHOP LINK", color = CyberBg, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }
}

// --- Character Attribute Progression & Augmentation Overlay ---
@Composable
fun AugmentationOverlay(stats: PlayerStats, viewModel: GameViewModel, isLandscape: Boolean = false) {
    Dialog(
        onDismissRequest = { viewModel.toggleAugmentationScreen(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB804040A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(1.5.dp, CyberPrimary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                    .background(Color(0xEC090E1A))
                    .padding(if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "⚡ CYBERWARE AUGMENTATION CORE",
                            color = CyberPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "LEVEL ${stats.level} OPERATIVE // EXP: ${stats.exp}/${stats.expToNextLevel}",
                            color = CyberText,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (stats.attributePoints > 0) CyberTertiary.copy(alpha = 0.2f) else CyberSurface)
                            .border(BorderStroke(1.dp, if (stats.attributePoints > 0) CyberTertiary else Color.Gray.copy(alpha = 0.4f)), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "UNSPENT PTS: ${stats.attributePoints}",
                            color = if (stats.attributePoints > 0) CyberTertiary else Color.Gray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.5f), thickness = 1.dp)

                // Attributes List
                AttributeUpgradeCard(
                    title = "NEURAL PROCESSING",
                    level = stats.neuralProcessing,
                    description = "Enhances Cyberdeck processing speeds and decryption bandwidth. Adds +5 Cyber-Hacking Skill per level.",
                    attrKey = "NEURAL",
                    canUpgrade = stats.attributePoints > 0,
                    accentColor = CyberSecondary,
                    onUpgrade = { viewModel.upgradeAttribute("NEURAL") }
                )

                AttributeUpgradeCard(
                    title = "PHYSICAL RESILIENCE",
                    level = stats.physicalResilience,
                    description = "Fortifies bio-synthetic chassis and shielding matrix. Adds +15 Max HP, +10 Max Shield, and +2 Defense per level.",
                    attrKey = "PHYSICAL",
                    canUpgrade = stats.attributePoints > 0,
                    accentColor = CyberTertiary,
                    onUpgrade = { viewModel.upgradeAttribute("PHYSICAL") }
                )

                AttributeUpgradeCard(
                    title = "TACTICAL REFLEXES",
                    level = stats.tacticalReflexes,
                    description = "Calibrates targeting servos and kinetic weapon strike force. Adds +3 Base Physical Attack per level.",
                    attrKey = "TACTICAL",
                    canUpgrade = stats.attributePoints > 0,
                    accentColor = CyberWarning,
                    onUpgrade = { viewModel.upgradeAttribute("TACTICAL") }
                )

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.3f), thickness = 1.dp)

                // Derived Attributes Grid Summary
                Text(
                    text = "░ CURRENT CHASSIS DERIVED STATS ░",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatSummaryBadge("MAX HP", "${stats.hp}/${stats.maxHp}", CyberTertiary)
                    StatSummaryBadge("SHIELD", "${stats.shield}/${stats.maxShield}", CyberPrimary)
                    StatSummaryBadge("ATTACK", "${stats.attack}", CyberWarning)
                    StatSummaryBadge("DEFENSE", "${stats.defense}", Color.Cyan)
                    StatSummaryBadge("HACKING", "${stats.hackingSkill}", CyberSecondary)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = { viewModel.toggleAugmentationScreen(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary.copy(alpha = 0.2f)),
                    border = BorderStroke(1.dp, CyberPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_augmentation_button")
                ) {
                    Text(
                        text = "CLOSE AUGMENTATION MATRIX",
                        color = CyberPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@Composable
fun AttributeUpgradeCard(
    title: String,
    level: Int,
    description: String,
    attrKey: String,
    canUpgrade: Boolean,
    accentColor: Color,
    onUpgrade: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .background(CyberGridBg)
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    color = accentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "[LVL $level]",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace,
                lineHeight = 11.sp
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Button(
            onClick = onUpgrade,
            enabled = canUpgrade,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (canUpgrade) accentColor.copy(alpha = 0.25f) else Color.DarkGray.copy(alpha = 0.2f),
                disabledContainerColor = Color.DarkGray.copy(alpha = 0.1f)
            ),
            border = BorderStroke(1.dp, if (canUpgrade) accentColor else Color.Gray.copy(alpha = 0.3f)),
            shape = RoundedCornerShape(4.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.testTag("upgrade_${attrKey.lowercase()}_button")
        ) {
            Text(
                text = "+ AUGMENT",
                fontSize = 9.sp,
                color = if (canUpgrade) accentColor else Color.Gray,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun StatSummaryBadge(label: String, value: String, color: Color) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .border(0.5.dp, color.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.4f))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(text = label, fontSize = 7.5.sp, color = color, fontFamily = FontFamily.Monospace)
        Text(text = value, fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}


// --- Cyberpunk Pseudo-3D Isometric Level Map Canvas Engine ---
@Composable
fun Cyber2DMapCanvas(
    worldState: WorldState,
    weatherState: WeatherState,
    playerStats: PlayerStats,
    lightMap: Array<FloatArray>,
    modifier: Modifier = Modifier
) {
    val lightingManager = remember { LightingManager() }
    val lightSources = remember(worldState.playerX, worldState.playerY, worldState.enemies.size, worldState.rooms.size) {
        lightingManager.generateLightSources(worldState)
    }

    val gridW = worldState.width
    val gridH = worldState.height

    val roomTypeArray = remember(worldState.rooms, gridW, gridH) {
        val arr = Array<RoomType?>(gridW * gridH) { null }
        for (room in worldState.rooms) {
            for (rx in room.x until (room.x + room.w)) {
                for (ry in room.y until (room.y + room.h)) {
                    val idx = rx + ry * gridW
                    if (idx in arr.indices) arr[idx] = room.type
                }
            }
        }
        arr
    }

    val currentRoom = remember(worldState.playerX, worldState.playerY, worldState.rooms) {
        worldState.rooms.find { it.contains(worldState.playerX, worldState.playerY) }
    }

    // Reusable graphics path to avoid GC churn
    val reusablePath = remember { androidx.compose.ui.graphics.Path() }
    val weatherAsciiPaint = remember { Paint().apply { isAntiAlias = true; typeface = Typeface.MONOSPACE; textSize = 24f } }

    // Fast linear movement interpolation optimized for 30 FPS frame target (33ms single-frame budget)
    val animatedPlayerX by animateFloatAsState(
        targetValue = worldState.playerX.toFloat(),
        animationSpec = tween(durationMillis = 33, easing = LinearEasing),
        label = "player_x"
    )
    val animatedPlayerY by animateFloatAsState(
        targetValue = worldState.playerY.toFloat(),
        animationSpec = tween(durationMillis = 33, easing = LinearEasing),
        label = "player_y"
    )

    // Fast alpha-fade transition for night vision / atmospheric overlay state (33ms budget)
    val nightVisionAlphaFade by animateFloatAsState(
        targetValue = if (playerStats.isNightVisionActive) 0.85f else 0.0f,
        animationSpec = tween(durationMillis = 33, easing = LinearEasing),
        label = "nv_fade"
    )

    // Static turn-based pulse & step seed (eliminates continuous 60fps infinite re-renders on low-RAM devices)
    val turnSeed = (worldState.playerX * 13 + worldState.playerY * 19).toFloat()
    val pulseAnim = 0.85f
    val rotateAnim = turnSeed

    val zoneThemeColor = when (worldState.zone) {
        ZoneType.BUILDING -> CyberPrimary
        ZoneType.COLLECTORS -> CyberWarning
        ZoneType.CITY -> CyberSecondary
    }

    // Wall Occlusion Logic with direct 2D array lookups
    val playerTileX = animatedPlayerX.toInt()
    val playerTileY = animatedPlayerY.toInt()
    var isPlayerBehindWall = false
    val playerDepth = playerTileX + playerTileY
    val playerDiff = playerTileX - playerTileY

    for (d in 1..3) {
        val targetDepth = playerDepth + d
        val minX = maxOf(0, targetDepth - (gridH - 1))
        val maxX = minOf(gridW - 1, targetDepth)
        for (wx in minX..maxX) {
            val wy = targetDepth - wx
            if (kotlin.math.abs((wx - wy) - playerDiff) <= 2) {
                if (wy in worldState.walls.indices && wx in worldState.walls[wy].indices && worldState.walls[wy][wx]) {
                    isPlayerBehindWall = true
                    break
                }
            }
        }
        if (isPlayerBehindWall) break
    }
    val heroAlpha = if (isPlayerBehindWall) 0.6f else 1.0f

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Base isometric tile dimensions
            val maxIsoSpan = gridW + gridH
            val baseIsoTileW = (size.width / (maxIsoSpan * 0.55f)).coerceIn(32f, 60f)
            val baseIsoTileH = baseIsoTileW * 0.5f
            val baseWallHeight = baseIsoTileH * 2.2f

            val centerX = size.width / 2f
            val centerY = size.height / 2f

            val playerIsoX = (animatedPlayerX - animatedPlayerY) * (baseIsoTileW / 2f)
            val playerIsoY = (animatedPlayerX + animatedPlayerY) * (baseIsoTileH / 2f)
            
            val camOffsetX = centerX - playerIsoX
            val camOffsetY = centerY - playerIsoY + baseIsoTileH * 1.5f

            // Background Grid Lines
            val bgRows = (size.height / 32f).toInt()
            val bgCols = (size.width / 32f).toInt()
            for (r in 0..bgRows) {
                drawLine(
                    color = Color(0x0A00FFCC),
                    start = Offset(0f, r * 32f),
                    end = Offset(size.width, r * 32f),
                    strokeWidth = 1f
                )
            }
            for (c in 0..bgCols) {
                drawLine(
                    color = Color(0x0A00FFCC),
                    start = Offset(c * 32f, 0f),
                    end = Offset(c * 32f, size.height),
                    strokeWidth = 1f
                )
            }

            // Allocation-free diamond helper
            fun drawDiamond(
                tX: Float, tY: Float, rX: Float, rY: Float, bX: Float, bY: Float, lX: Float, lY: Float,
                fillColor: Color, borderColor: Color? = null, borderWidth: Float = 1f
            ) {
                reusablePath.reset()
                reusablePath.moveTo(tX, tY)
                reusablePath.lineTo(rX, rY)
                reusablePath.lineTo(bX, bY)
                reusablePath.lineTo(lX, lY)
                reusablePath.close()
                drawPath(path = reusablePath, color = fillColor)
                if (borderColor != null) {
                    drawPath(path = reusablePath, color = borderColor, style = Stroke(width = borderWidth))
                }
            }

            // Allocation-free quad helper
            fun drawQuad(
                x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, x4: Float, y4: Float,
                fillColor: Color, borderColor: Color? = null, borderWidth: Float = 1f
            ) {
                reusablePath.reset()
                reusablePath.moveTo(x1, y1)
                reusablePath.lineTo(x2, y2)
                reusablePath.lineTo(x3, y3)
                reusablePath.lineTo(x4, y4)
                reusablePath.close()
                drawPath(path = reusablePath, color = fillColor)
                if (borderColor != null) {
                    drawPath(path = reusablePath, color = borderColor, style = Stroke(width = borderWidth))
                }
            }

            // Hero character sprite rendering
            fun drawHeroUnit(hBx: Float, hBy: Float, hIsoW: Float, hIsoH: Float, alphaFactor: Float) {
                val heroH = hIsoH * 1.9f
                val perspDx = (hBx - centerX) * 0.06f
                val perspDy = (hBy - centerY) * 0.04f
                val heroCenter = Offset(hBx + perspDx, hBy - heroH + perspDy)

                drawOval(
                    color = Color.Black.copy(alpha = 0.65f * alphaFactor),
                    topLeft = Offset(hBx - hIsoW * 0.4f, hBy - hIsoH * 0.25f),
                    size = androidx.compose.ui.geometry.Size(hIsoW * 0.8f, hIsoH * 0.5f)
                )

                val heroMainColor = if (playerStats.isNightVisionActive) Color(0xFF00FF66) else CyberPrimary
                drawCircle(
                    color = heroMainColor.copy(alpha = (0.3f + 0.3f * pulseAnim) * alphaFactor),
                    radius = hIsoW * 0.5f,
                    center = Offset(hBx, hBy),
                    style = Stroke(width = 2f)
                )

                drawDiamond(
                    heroCenter.x, heroCenter.y - hIsoH * 0.45f,
                    heroCenter.x + hIsoW * 0.28f, heroCenter.y,
                    heroCenter.x, heroCenter.y + hIsoH * 0.45f,
                    heroCenter.x - hIsoW * 0.28f, heroCenter.y,
                    heroMainColor.copy(alpha = alphaFactor), CyberSecondary.copy(alpha = alphaFactor), 2f
                )

                drawCircle(CyberSecondary.copy(alpha = alphaFactor), hIsoW * 0.16f, heroCenter)
                drawCircle(Color.White.copy(alpha = alphaFactor), hIsoW * 0.07f, heroCenter)

                val dx = worldState.playerDirection.first
                val dy = worldState.playerDirection.second
                if (dx != 0 || dy != 0) {
                    val aimIsoX = (dx - dy) * (hIsoW * 1.2f)
                    val aimIsoY = (dx + dy) * (hIsoH * 1.2f)
                    val coneColor = if (playerStats.isNightVisionActive) Color(0xFF00FF66) else Color.White

                    reusablePath.reset()
                    reusablePath.moveTo(heroCenter.x, heroCenter.y)
                    reusablePath.lineTo(heroCenter.x + aimIsoX - aimIsoY * 0.5f, heroCenter.y + aimIsoY + aimIsoX * 0.5f)
                    reusablePath.lineTo(heroCenter.x + aimIsoX + aimIsoY * 0.5f, heroCenter.y + aimIsoY - aimIsoX * 0.5f)
                    reusablePath.close()
                    drawPath(reusablePath, coneColor.copy(alpha = 0.22f * alphaFactor))

                    drawLine(
                        color = coneColor.copy(alpha = alphaFactor),
                        start = heroCenter,
                        end = Offset(heroCenter.x + aimIsoX, heroCenter.y + aimIsoY),
                        strokeWidth = 3f
                    )
                }
            }

            val heroBx = camOffsetX + (animatedPlayerX - animatedPlayerY) * (baseIsoTileW / 2f)
            val heroBy = camOffsetY + (animatedPlayerX + animatedPlayerY) * (baseIsoTileH / 2f)
            val heroDepthSum = (animatedPlayerX + animatedPlayerY).toInt()

            // Light Source Pools
            lightSources.forEach { source ->
                val sx = source.position.first
                val sy = source.position.second
                if (sy in worldState.explored.indices && sx in worldState.explored[sy].indices && worldState.explored[sy][sx]) {
                    val sbx = camOffsetX + (sx - sy) * (baseIsoTileW / 2f)
                    val sby = camOffsetY + (sx + sy) * (baseIsoTileH / 2f)

                    if (sbx >= -100f && sbx <= size.width + 100f && sby >= -100f && sby <= size.height + 100f) {
                        val lightRadius = baseIsoTileW * source.radius.toFloat() * 0.45f
                        val lightColor = Color(source.colorHex)
                        drawCircle(
                            color = lightColor.copy(alpha = 0.22f * source.intensity),
                            radius = lightRadius,
                            center = Offset(sbx, sby)
                        )
                        drawCircle(
                            color = lightColor.copy(alpha = 0.45f * source.intensity),
                            radius = lightRadius * 0.4f,
                            center = Offset(sbx, sby)
                        )
                    }
                }
            }

            // Room Outlines
            for (room in worldState.rooms) {
                val rx = room.x
                val ry = room.y
                val rw = room.w
                val rh = room.h

                val tX = camOffsetX + (rx - ry) * (baseIsoTileW / 2f)
                val tY = camOffsetY + (rx + ry) * (baseIsoTileH / 2f) - baseIsoTileH / 2f
                val rX = camOffsetX + (rx + rw - ry) * (baseIsoTileW / 2f)
                val rY = camOffsetY + (rx + rw + ry) * (baseIsoTileH / 2f)
                val bX = camOffsetX + (rx + rw - (ry + rh)) * (baseIsoTileW / 2f)
                val bY = camOffsetY + (rx + rw + ry + rh) * (baseIsoTileH / 2f) + baseIsoTileH / 2f
                val lX = camOffsetX + (rx - (ry + rh)) * (baseIsoTileW / 2f)
                val lY = camOffsetY + (rx + ry + rh) * (baseIsoTileH / 2f)

                val highlightColor = if (room.isDangerZone) Color.Red.copy(alpha = 0.45f) else CyberPrimary.copy(alpha = 0.35f)
                drawDiamond(tX, tY, rX, rY, bX, bY, lX, lY, highlightColor.copy(alpha = 0.05f), highlightColor, 2f)
            }

            // Camera Viewport Culling calculations
            val pX = animatedPlayerX.toInt()
            val pY = animatedPlayerY.toInt()
            val playerSum = pX + pY
            val playerDiff = pX - pY

            val maxDiffRange = (size.width / (baseIsoTileW * 0.7f)).toInt() + 4
            val maxSumRange = (size.height / (baseIsoTileH * 0.7f)).toInt() + 6

            val minSum = (playerSum - maxSumRange).coerceAtLeast(0)
            val maxSum = (playerSum + maxSumRange).coerceAtMost(gridW + gridH - 2)

            for (sum in minSum..maxSum) {
                if (sum == heroDepthSum) {
                    val heroForeshortening = (1.0f + ((heroBy - centerY) * 0.0015f)).coerceIn(0.85f, 1.25f)
                    drawHeroUnit(heroBx, heroBy, baseIsoTileW * heroForeshortening, baseIsoTileH * heroForeshortening, heroAlpha)
                }

                val minX = maxOf(0, sum - (gridH - 1))
                val maxX = minOf(gridW - 1, sum)

                for (x in minX..maxX) {
                    val y = sum - x
                    val diff = x - y
                    if (kotlin.math.abs(diff - playerDiff) > maxDiffRange) continue

                    val isExplored = y in worldState.explored.indices && x in worldState.explored[y].indices && worldState.explored[y][x]

                    val bx = camOffsetX + (x - y) * (baseIsoTileW / 2f)
                    val by = camOffsetY + (x + y) * (baseIsoTileH / 2f)

                    val foreshorteningScale = (1.0f + ((by - centerY) * 0.0015f)).coerceIn(0.85f, 1.25f)
                    val isoTileW = baseIsoTileW * foreshorteningScale
                    val isoTileH = baseIsoTileH * foreshorteningScale
                    val wallHeight = baseWallHeight * foreshorteningScale

                    val pTopX = bx
                    val pTopY = by - isoTileH / 2f
                    val pRightX = bx + isoTileW / 2f
                    val pRightY = by
                    val pBottomX = bx
                    val pBottomY = by + isoTileH / 2f
                    val pLeftX = bx - isoTileW / 2f
                    val pLeftY = by

                    if (!isExplored) {
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, Color(0xFF030308), Color(0x1000FFCC), 0.5f)
                        continue
                    }

                    val isWall = y in worldState.walls.indices && x in worldState.walls[y].indices && worldState.walls[y][x]
                    val isRoad = y in worldState.roadTiles.indices && x in worldState.roadTiles[y].indices && worldState.roadTiles[y][x]
                    val isWater = y in worldState.waterTiles.indices && x in worldState.waterTiles[y].indices && worldState.waterTiles[y][x]
                    val tileLight = if (y in lightMap.indices && x in lightMap[y].indices) lightMap[y][x] else 0.35f
                    val idx = x + y * gridW

                    val perspDx = (bx - centerX) * 0.06f
                    val perspDy = (by - centerY) * 0.04f

                    if (isWall) {
                        val isFrontCutawayWall = currentRoom != null && (
                            x in (currentRoom.x - 1)..(currentRoom.x + currentRoom.w) &&
                            y in (currentRoom.y - 1)..(currentRoom.y + currentRoom.h) &&
                            (x + y >= currentRoom.centerX + currentRoom.centerY)
                        )

                        val effectiveWallH = if (isFrontCutawayWall) wallHeight * 0.3f else wallHeight
                        val wallAlpha = if (isFrontCutawayWall) 0.4f else 1.0f

                        val rTopX = pTopX + perspDx
                        val rTopY = pTopY - effectiveWallH + perspDy
                        val rRightX = pRightX + perspDx
                        val rRightY = pRightY - effectiveWallH + perspDy
                        val rBottomX = pBottomX + perspDx
                        val rBottomY = pBottomY - effectiveWallH + perspDy
                        val rLeftX = pLeftX + perspDx
                        val rLeftY = pLeftY - effectiveWallH + perspDy

                        val wallBaseColor = if (playerStats.isNightVisionActive) Color(0xFF003311) else Color(0xFF0F172A)
                        val roofBaseColor = if (playerStats.isNightVisionActive) Color(0xFF00551A) else Color(0xFF0D1B2A)
                        val borderWallColor = if (playerStats.isNightVisionActive) Color(0xFF00FF66) else zoneThemeColor.copy(alpha = (0.2f + 0.5f * tileLight))

                        // Left-Front Wall Quad Face
                        drawQuad(pLeftX, pLeftY, pBottomX, pBottomY, rBottomX, rBottomY, rLeftX, rLeftY, wallBaseColor.copy(alpha = wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1f)
                        
                        // Illuminated Windows on Left Facade
                        if (!isFrontCutawayWall && (x * 7 + y * 13) % 2 == 0) {
                            val winColor = if ((x + y) % 3 == 0) Color(0xFF00E5FF) else Color(0xFFFFB700)
                            val w1X = pLeftX * 0.55f + pBottomX * 0.45f
                            val w1Y = (pLeftY * 0.55f + pBottomY * 0.45f) - effectiveWallH * 0.45f
                            drawCircle(winColor.copy(alpha = 0.8f * tileLight), 2.5.dp.toPx(), Offset(w1X, w1Y))
                        }

                        // Right-Front Wall Quad Face
                        drawQuad(pBottomX, pBottomY, pRightX, pRightY, rRightX, rRightY, rBottomX, rBottomY, wallBaseColor.copy(alpha = 0.9f * wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1f)

                        // Illuminated Windows on Right Facade
                        if (!isFrontCutawayWall && (x * 11 + y * 5) % 2 == 0) {
                            val winColor = if ((x * y) % 2 == 0) Color(0xFF00FF66) else Color(0xFFFF0077)
                            val w1X = pBottomX * 0.55f + pRightX * 0.45f
                            val w1Y = (pBottomY * 0.55f + pRightY * 0.45f) - effectiveWallH * 0.45f
                            drawCircle(winColor.copy(alpha = 0.8f * tileLight), 2.5.dp.toPx(), Offset(w1X, w1Y))
                        }

                        // Horizontal Facade Trim Line
                        val midLeftX = (pLeftX + rLeftX) / 2f
                        val midLeftY = (pLeftY + rLeftY) / 2f
                        val midBottomX = (pBottomX + rBottomX) / 2f
                        val midBottomY = (pBottomY + rBottomY) / 2f
                        val midRightX = (pRightX + rRightX) / 2f
                        val midRightY = (pRightY + rRightY) / 2f
                        drawLine(borderWallColor.copy(alpha = 0.5f * wallAlpha), Offset(midLeftX, midLeftY), Offset(midBottomX, midBottomY), strokeWidth = 1f)
                        drawLine(borderWallColor.copy(alpha = 0.5f * wallAlpha), Offset(midBottomX, midBottomY), Offset(midRightX, midRightY), strokeWidth = 1f)

                        // Top Roof Face
                        drawDiamond(rTopX, rTopY, rRightX, rRightY, rBottomX, rBottomY, rLeftX, rLeftY, roofBaseColor.copy(alpha = wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1.5f)

                        // Roof Inset
                        drawDiamond(
                            rTopX, rTopY + isoTileH * 0.15f,
                            rRightX - isoTileW * 0.15f, rRightY,
                            rBottomX, rBottomY - isoTileH * 0.15f,
                            rLeftX + isoTileW * 0.15f, rLeftY,
                            roofBaseColor.copy(alpha = wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1f
                        )

                        // Rooftop HVAC or Antenna Mast Architecture
                        if (!isFrontCutawayWall) {
                            if ((x * 13 + y * 17) % 7 == 0) {
                                val hvacW = isoTileW * 0.28f
                                val hvacH = isoTileH * 0.28f
                                val rCenterX = (rTopX + rBottomX) / 2f
                                val rCenterY = (rTopY + rBottomY) / 2f
                                drawRect(
                                    color = Color(0xFF1E293B),
                                    topLeft = Offset(rCenterX - hvacW / 2f, rCenterY - hvacH / 2f),
                                    size = androidx.compose.ui.geometry.Size(hvacW, hvacH)
                                )
                                drawRect(
                                    color = CyberSecondary.copy(alpha = 0.8f),
                                    topLeft = Offset(rCenterX - hvacW / 2f, rCenterY - hvacH / 2f),
                                    size = androidx.compose.ui.geometry.Size(hvacW, hvacH),
                                    style = Stroke(width = 1f)
                                )
                            } else if ((x * 7 + y * 23) % 11 == 0) {
                                val rCenterX = (rTopX + rBottomX) / 2f
                                val rCenterY = (rTopY + rBottomY) / 2f
                                val tipY = rCenterY - isoTileH * 1.2f
                                drawLine(CyberPrimary, Offset(rCenterX, rCenterY), Offset(rCenterX, tipY), strokeWidth = 1.5f)
                                drawCircle(Color.Red.copy(alpha = 0.5f + 0.5f * pulseAnim), 3.dp.toPx(), Offset(rCenterX, tipY))
                            }
                        }

                        drawLine(Color.White.copy(alpha = 0.35f * tileLight * wallAlpha), Offset(pBottomX, pBottomY), Offset(rBottomX, rBottomY), strokeWidth = 2f)
                        drawLine(borderWallColor.copy(alpha = wallAlpha), Offset(rLeftX, rLeftY), Offset(rBottomX, rBottomY), strokeWidth = 1.5f)
                        drawLine(borderWallColor.copy(alpha = wallAlpha), Offset(rBottomX, rBottomY), Offset(rRightX, rRightY), strokeWidth = 1.5f)

                    } else if (isWater) {
                        val waterColor = if (playerStats.isNightVisionActive) Color(0xFF004411) else Color(0xFF0369A1)
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, waterColor, Color.Cyan, 1.5f)
                        drawCircle(Color.Cyan.copy(alpha = 0.4f * tileLight), isoTileW * 0.25f, Offset(bx, by))
                    } else if (isRoad) {
                        val roadColor = if (playerStats.isNightVisionActive) Color(0xFF002208) else Color(0xFF1E293B)
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, roadColor, Color(0xFF334155), 1f)
                        drawLine(Color.Yellow.copy(alpha = 0.5f * tileLight), Offset(pLeftX, pLeftY), Offset(pRightX, pRightY), strokeWidth = 1.5f)
                    } else {
                        val roomType = roomTypeArray[idx]
                        
                        val (floorFill, floorBorder) = when {
                            playerStats.isNightVisionActive -> Pair(Color(0xFF001A08), Color(0xFF00FF66).copy(alpha = 0.4f))
                            roomType == RoomType.SERVER_FARM -> Pair(Color(0xFF081020), Color(0xFF00E5FF).copy(alpha = 0.4f))
                            roomType == RoomType.SECURITY -> Pair(Color(0xFF200810), Color(0xFFFF0055).copy(alpha = 0.4f))
                            roomType == RoomType.ARMORY -> Pair(Color(0xFF1E1608), Color(0xFFFFB700).copy(alpha = 0.4f))
                            roomType == RoomType.MEDBAY -> Pair(Color(0xFF061B18), Color(0xFF00FFCC).copy(alpha = 0.4f))
                            roomType == RoomType.STORAGE -> Pair(Color(0xFF18120A), Color(0xFFF97316).copy(alpha = 0.4f))
                            roomType == RoomType.OFFICE -> Pair(Color(0xFF120C1F), Color(0xFFA855F7).copy(alpha = 0.4f))
                            roomType == RoomType.COMMERCIAL -> Pair(Color(0xFF1C0A20), Color(0xFFEC4899).copy(alpha = 0.4f))
                            roomType == RoomType.PARK -> Pair(Color(0xFF081C0E), Color(0xFF22C55E).copy(alpha = 0.4f))
                            else -> Pair(Color(0xFF080C16), Color(0xFF1E293B))
                        }

                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, floorFill, floorBorder, 1f)

                        if (!playerStats.isNightVisionActive && tileLight < 0.65f) {
                            val shadowAlpha = (0.65f - tileLight).coerceIn(0f, 0.65f)
                            drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, Color.Black.copy(alpha = shadowAlpha))
                        }

                        when (roomType) {
                            RoomType.SERVER_FARM -> {
                                drawLine(Color(0xFF00E5FF).copy(alpha = 0.25f * tileLight), Offset(pLeftX, pLeftY), Offset(pRightX, pRightY), strokeWidth = 1f)
                                drawLine(Color(0xFF00E5FF).copy(alpha = 0.25f * tileLight), Offset(pTopX, pTopY), Offset(pBottomX, pBottomY), strokeWidth = 1f)
                                drawCircle(Color(0xFF00E5FF).copy(alpha = 0.4f * tileLight), isoTileW * 0.06f, Offset(bx, by))
                            }
                            RoomType.SECURITY -> {
                                drawLine(Color.Red.copy(alpha = 0.35f * tileLight * pulseAnim), Offset(pLeftX, pLeftY), Offset(pRightX, pRightY), strokeWidth = 1.2f)
                            }
                            RoomType.ARMORY -> {
                                drawLine(Color(0xFFFFB700).copy(alpha = 0.3f * tileLight), Offset(bx - isoTileW * 0.2f, by), Offset(bx, by - isoTileH * 0.2f), strokeWidth = 1.5f)
                                drawLine(Color(0xFFFFB700).copy(alpha = 0.3f * tileLight), Offset(bx, by + isoTileH * 0.2f), Offset(bx + isoTileW * 0.2f, by), strokeWidth = 1.5f)
                            }
                            RoomType.MEDBAY -> {
                                if (x % 3 == 0 && y % 3 == 0) {
                                    val crossSize = isoTileW * 0.18f
                                    drawLine(Color(0xFF00FF99).copy(alpha = 0.6f * tileLight), Offset(bx - crossSize, by), Offset(bx + crossSize, by), strokeWidth = 2f)
                                    drawLine(Color(0xFF00FF99).copy(alpha = 0.6f * tileLight), Offset(bx, by - crossSize * 0.5f), Offset(bx, by + crossSize * 0.5f), strokeWidth = 2f)
                                }
                            }
                            RoomType.STORAGE -> {
                                drawCircle(Color(0xFFF97316).copy(alpha = 0.35f * tileLight), isoTileW * 0.08f, Offset(bx, by))
                            }
                            RoomType.PARK -> {
                                drawCircle(Color(0xFF22C55E).copy(alpha = 0.35f * tileLight), isoTileW * 0.08f, Offset(bx - 3f, by - 2f))
                                drawCircle(Color(0xFF22C55E).copy(alpha = 0.35f * tileLight), isoTileW * 0.08f, Offset(bx + 3f, by + 2f))
                            }
                            else -> {
                                drawCircle(
                                    color = zoneThemeColor.copy(alpha = 0.2f * tileLight),
                                    radius = isoTileW * 0.08f,
                                    center = Offset(bx, by)
                                )
                            }
                        }

                        val pos = Pair(x, y)

                        // Elevator Portal
                        if (pos == worldState.exitPosition) {
                            val beamHeight = isoTileH * 2.5f
                            val topCenter = Offset(bx + perspDx, by - beamHeight + perspDy)
                            
                            drawCircle(CyberSecondary.copy(alpha = 0.25f * pulseAnim), isoTileW * 0.45f, Offset(bx, by))
                            drawCircle(CyberSecondary, isoTileW * 0.35f, Offset(bx, by), style = Stroke(width = 2f))

                            drawLine(CyberSecondary.copy(alpha = 0.8f), Offset(bx - isoTileW * 0.25f, by), Offset(topCenter.x - isoTileW * 0.25f, topCenter.y), strokeWidth = 2f)
                            drawLine(CyberSecondary.copy(alpha = 0.8f), Offset(bx + isoTileW * 0.25f, by), Offset(topCenter.x + isoTileW * 0.25f, topCenter.y), strokeWidth = 2f)

                            drawCircle(CyberSecondary, isoTileW * 0.35f, topCenter, style = Stroke(width = 2f))
                            drawCircle(CyberSecondary.copy(alpha = 0.3f), isoTileW * 0.45f, topCenter)
                        }

                        // Doors
                        worldState.doors[pos]?.let { door ->
                            val doorHeight = isoTileH * 1.8f
                            val doorTopLeftX = pLeftX + perspDx
                            val doorTopLeftY = pLeftY - doorHeight + perspDy
                            val doorTopRightX = pRightX + perspDx
                            val doorTopRightY = pRightY - doorHeight + perspDy

                            val doorColor = if (playerStats.isThermalActive) Color(0xFFFF5500) else if (door.isLocked) CyberTertiary else CyberSecondary
                            if (door.isLocked) {
                                drawQuad(pLeftX, pLeftY, pRightX, pRightY, doorTopRightX, doorTopRightY, doorTopLeftX, doorTopLeftY, doorColor.copy(alpha = 0.4f * pulseAnim), doorColor, 2f)
                                drawLine(doorColor, Offset(pLeftX, pLeftY), Offset(doorTopLeftX, doorTopLeftY), strokeWidth = 3f)
                                drawLine(doorColor, Offset(pRightX, pRightY), Offset(doorTopRightX, doorTopRightY), strokeWidth = 3f)
                            } else {
                                drawLine(doorColor, Offset(pLeftX, pLeftY), Offset(doorTopLeftX, doorTopLeftY), strokeWidth = 2.5f)
                                drawLine(doorColor, Offset(pRightX, pRightY), Offset(doorTopRightX, doorTopRightY), strokeWidth = 2.5f)
                                drawLine(doorColor, Offset(doorTopLeftX, doorTopLeftY), Offset(doorTopRightX, doorTopRightY), strokeWidth = 1.5f)
                            }
                        }

                        // Loot Chests
                        worldState.loot[pos]?.let { lootType ->
                            val lootColor = when (lootType) {
                                LootType.CREDITS -> Color(0xFFFFD700)
                                LootType.MEDKIT -> CyberTertiary
                                LootType.SHIELD_CELL -> CyberPrimary
                                LootType.WEAPON_MOD -> CyberWarning
                                LootType.KEYCARD -> Color(0xFFA855F7)
                                LootType.TERMINAL -> Color(0xFF06B6D4)
                                LootType.COMPUTER -> Color(0xFF3B82F6)
                                LootType.CAMERA -> Color(0xFFEF4444)
                                LootType.DATA_STORE -> Color(0xFF8B5CF6)
                                LootType.HEALING_STATION -> Color(0xFF10B981)
                            }

                            val hoverY = sin((rotateAnim * 0.05f).toDouble()).toFloat() * 4f
                            val chestH = isoTileH * 0.8f
                            val lootCenterX = bx + perspDx
                            val lootCenterY = by - chestH - hoverY + perspDy

                            drawOval(
                                color = Color.Black.copy(alpha = 0.5f),
                                topLeft = Offset(bx - isoTileW * 0.25f, by - isoTileH * 0.15f),
                                size = androidx.compose.ui.geometry.Size(isoTileW * 0.5f, isoTileH * 0.3f)
                            )

                            drawDiamond(
                                lootCenterX, lootCenterY - isoTileH * 0.3f,
                                lootCenterX + isoTileW * 0.2f, lootCenterY,
                                lootCenterX, lootCenterY + isoTileH * 0.3f,
                                lootCenterX - isoTileW * 0.2f, lootCenterY,
                                lootColor, Color.White, 1.5f
                            )
                            drawCircle(lootColor.copy(alpha = 0.3f * pulseAnim), isoTileW * 0.35f, Offset(lootCenterX, lootCenterY))
                        }

                        // Enemy Mechs
                        worldState.enemies[pos]?.let { enemy ->
                            val mechH = isoTileH * 1.6f
                            val enemyCenterX = bx + perspDx
                            val enemyCenterY = by - mechH + perspDy

                            drawOval(
                                color = Color.Black.copy(alpha = 0.6f),
                                topLeft = Offset(bx - isoTileW * 0.35f, by - isoTileH * 0.2f),
                                size = androidx.compose.ui.geometry.Size(isoTileW * 0.7f, isoTileH * 0.4f)
                            )

                            val enemyFill = if (playerStats.isThermalActive) Color(0xFFFF2200) else CyberTertiary

                            drawDiamond(
                                enemyCenterX, enemyCenterY - isoTileH * 0.4f,
                                enemyCenterX + isoTileW * 0.25f, enemyCenterY,
                                enemyCenterX, enemyCenterY + isoTileH * 0.4f,
                                enemyCenterX - isoTileW * 0.25f, enemyCenterY,
                                enemyFill, Color.White, 1.5f
                            )

                            if (playerStats.isThermalActive) {
                                drawCircle(Color(0xFFFF3300).copy(alpha = 0.5f * pulseAnim), isoTileW * 0.65f, Offset(enemyCenterX, enemyCenterY), style = Stroke(width = 3f))
                            }
                            
                            drawCircle(Color.Red, isoTileW * 0.12f, Offset(enemyCenterX, enemyCenterY))
                            drawCircle(Color.Yellow, isoTileW * 0.05f, Offset(enemyCenterX, enemyCenterY))

                            val hpRatio = (enemy.hp.toFloat() / enemy.maxHp.toFloat()).coerceIn(0f, 1f)
                            val barW = isoTileW * 0.8f
                            val barH = 4.dp.toPx()
                            val barLeft = enemyCenterX - barW / 2f
                            val barTop = enemyCenterY - isoTileH * 0.6f

                            drawRect(Color.Black, Offset(barLeft, barTop), androidx.compose.ui.geometry.Size(barW, barH))
                            drawRect(
                                color = if (hpRatio > 0.5f) CyberSecondary else CyberTertiary,
                                topLeft = Offset(barLeft, barTop),
                                size = androidx.compose.ui.geometry.Size(barW * hpRatio, barH)
                            )
                        }
                    }
                }
            }

            // Hero translucent ghost overlay if behind wall
            if (isPlayerBehindWall) {
                val heroForeshortening = (1.0f + ((heroBy - centerY) * 0.0015f)).coerceIn(0.85f, 1.25f)
                drawHeroUnit(heroBx, heroBy, baseIsoTileW * heroForeshortening, baseIsoTileH * heroForeshortening, 0.6f)
            }

            // Dynamic Weather ASCII & Low-Res Particle Overlay System
            val cWidth = size.width
            val cHeight = size.height

            if (cWidth > 0f && cHeight > 0f) {
                val nativeCanvas = drawContext.canvas.nativeCanvas

                when (weatherState.condition) {
                    WeatherCondition.LIGHT_RAIN -> {
                        // Acid Rain (Light) - Subtle toxic green ASCII rain & ground ripples
                        val rainCount = 24
                        val glyphs = arrayOf("│", "┆", "/", "╏", "i", ",", "′")
                        for (i in 0 until rainCount) {
                            val speed = 8f + (i % 5) * 2f
                            val seed = i * 79 + (rotateAnim * speed).toInt()
                            val rx = (seed % cWidth.toInt()).toFloat()
                            val ry = ((seed * 13) % cHeight.toInt()).toFloat()
                            val glyph = glyphs[i % glyphs.size]

                            weatherAsciiPaint.color = if (i % 3 == 0) 0xAA00FF66.toInt() else if (i % 2 == 0) 0x88ADFF2F.toInt() else 0x9900E5FF.toInt()
                            weatherAsciiPaint.textSize = 20f + (i % 4) * 4f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)

                            if (i % 2 == 0) {
                                weatherAsciiPaint.color = 0x5500FF66.toInt()
                                weatherAsciiPaint.textSize = 14f
                                nativeCanvas.drawText("°", rx + 4f, (ry + 20f) % cHeight, weatherAsciiPaint)
                            }
                        }
                        drawRect(Color(0x1200FF66), Offset.Zero, size)
                    }

                    WeatherCondition.HEAVY_RAIN -> {
                        // Heavy Downpour Acid Rain - Torrential ASCII rain & splashes
                        val rainCount = 40
                        val glyphs = arrayOf("║", "│", "/", "\\", "╏", "╎")
                        val windDx = -12f

                        for (i in 0 until rainCount) {
                            val speed = 14f + (i % 6) * 3f
                            val seed = i * 113 + (rotateAnim * speed).toInt()
                            val rx = (seed % (cWidth + 200).toInt()).toFloat() - 100f
                            val ry = ((seed * 17) % cHeight.toInt()).toFloat()
                            val glyph = glyphs[i % glyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xCCCEF7FF.toInt() else 0x9900FF88.toInt()
                            weatherAsciiPaint.textSize = 24f + (i % 3) * 6f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)

                            if (i % 3 == 0) {
                                val splashX = rx + windDx
                                val splashY = (ry + 30f) % cHeight
                                weatherAsciiPaint.color = 0x7700FFCC.toInt()
                                weatherAsciiPaint.textSize = 16f
                                nativeCanvas.drawText("¤", splashX, splashY, weatherAsciiPaint)
                            }
                        }

                        for (b in 0..3) {
                            val bandY = ((b * 160 + rotateAnim * 5) % cHeight.toInt()).toFloat()
                            drawRect(
                                color = Color(0x1800FFCC),
                                topLeft = Offset(0f, bandY),
                                size = androidx.compose.ui.geometry.Size(cWidth, 8.dp.toPx())
                            )
                        }
                        drawRect(Color(0x18021024), Offset.Zero, size)
                    }

                    WeatherCondition.STORM -> {
                        // Electromagnetic Data Storm - Chaotic ASCII particles & bolt flashes
                        val stormParticleCount = 36
                        val stormGlyphs = arrayOf("⚡", "Ø", "1", "0", "▲", "§", "*", "x", "+", "¤")

                        for (i in 0 until stormParticleCount) {
                            val speed = 10f + (i % 7) * 4f
                            val seed = i * 97 + (rotateAnim * speed).toInt()
                            val rx = (seed % cWidth.toInt()).toFloat()
                            val ry = ((seed * 23) % cHeight.toInt()).toFloat()
                            val glyph = stormGlyphs[i % stormGlyphs.size]

                            weatherAsciiPaint.color = when (i % 4) {
                                0 -> 0xEEA855F7.toInt()
                                1 -> 0xEE00E5FF.toInt()
                                2 -> 0xEEEE00FF.toInt()
                                else -> 0xEEFFFFFF.toInt()
                            }
                            weatherAsciiPaint.textSize = 22f + (i % 5) * 5f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)
                        }

                        if ((rotateAnim.toInt() + (worldState.playerX + worldState.playerY)) % 3 == 0) {
                            val boltX = ((rotateAnim * 137) % cWidth.toInt()).toFloat()
                            weatherAsciiPaint.color = 0xFFFF00FF.toInt()
                            weatherAsciiPaint.textSize = 32f
                            nativeCanvas.drawText("⚡", boltX, 60f, weatherAsciiPaint)
                            nativeCanvas.drawText("⚡", boltX - 20f, 120f, weatherAsciiPaint)
                            drawRect(Color(0x22A855F7), Offset.Zero, size)
                        }
                        drawRect(Color(0x202E0854), Offset.Zero, size)
                    }

                    WeatherCondition.GLITCH_RAIN -> {
                        // Neural Shader Glitch Cascade - Corrupted ASCII blocks & chromatic artifacts
                        val glitchCount = 30
                        val glitchGlyphs = arrayOf("█", "▓", "▒", "░", "═", "≡", "ERR", "0x", "FF", "░▒")

                        for (i in 0 until glitchCount) {
                            val seed = i * 131 + (rotateAnim * 12).toInt()
                            val gx = (seed % cWidth.toInt()).toFloat()
                            val gy = ((seed * 19) % cHeight.toInt()).toFloat()
                            val glyph = glitchGlyphs[i % glitchGlyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xDDFF00FF.toInt() else 0xDD00FFFF.toInt()
                            weatherAsciiPaint.textSize = 18f + (i % 4) * 6f
                            nativeCanvas.drawText(glyph, gx, gy, weatherAsciiPaint)
                        }

                        for (s in 0..4) {
                            val stripY = ((s * 120 + rotateAnim * 9) % cHeight.toInt()).toFloat()
                            val stripH = 6f + (s % 3) * 4f
                            val shiftX = if (s % 2 == 0) 12f else -12f

                            drawRect(
                                color = Color(0x40FF00FF),
                                topLeft = Offset(shiftX, stripY),
                                size = androidx.compose.ui.geometry.Size(cWidth, stripH)
                            )
                            drawRect(
                                color = Color(0x4000FFFF),
                                topLeft = Offset(-shiftX, stripY + 2f),
                                size = androidx.compose.ui.geometry.Size(cWidth, stripH)
                            )
                        }
                        drawRect(Color(0x1500F0FF), Offset.Zero, size)
                    }

                    WeatherCondition.FOG -> {
                        // Industrial Toxic Smog / Dense Fog - Layered ASCII fog density & smog clouds
                        val fogBandCount = 18
                        val fogGlyphs = arrayOf("░░░░", "▒▒▒", "░▒░", "▓▓", "≈≈", "~~")

                        for (i in 0 until fogBandCount) {
                            val speed = 2f + (i % 3)
                            val seed = i * 163 + (rotateAnim * speed).toInt()
                            val fx = (seed % (cWidth + 100).toInt()).toFloat() - 50f
                            val fy = (i * (cHeight / fogBandCount) + sin((rotateAnim * 0.1f + i).toDouble()).toFloat() * 15f)
                            val glyph = fogGlyphs[i % fogGlyphs.size]

                            weatherAsciiPaint.color = 0x4494A3B8.toInt()
                            weatherAsciiPaint.textSize = 28f + (i % 3) * 8f
                            nativeCanvas.drawText(glyph, fx, fy, weatherAsciiPaint)

                            if (i % 2 == 0) {
                                drawOval(
                                    color = Color(0x1E64748B),
                                    topLeft = Offset(fx - 40f, fy - 15f),
                                    size = androidx.compose.ui.geometry.Size(160f, 45f)
                                )
                            }
                        }
                        drawRect(Color(0x22334155), Offset.Zero, size)
                    }

                    WeatherCondition.NEON_HAZE -> {
                        // Atmospheric Neon Haze - Glowing ASCII dust motes & neon fog waves
                        val hazeMoteCount = 28
                        val hazeGlyphs = arrayOf("•", "*", "°", "¤", "+", "░▒")

                        for (i in 0 until hazeMoteCount) {
                            val speed = 3f + (i % 4)
                            val seed = i * 83 + (rotateAnim * speed).toInt()
                            val hx = (seed % cWidth.toInt()).toFloat()
                            val hy = ((seed * 29 - rotateAnim * 2) % cHeight.toInt()).toFloat()
                            val glyph = hazeGlyphs[i % hazeGlyphs.size]

                            val moteColor = when (i % 3) {
                                0 -> 0xCCFF00AA.toInt()
                                1 -> 0xCC00E5FF.toInt()
                                else -> 0xCCFFB700.toInt()
                            }

                            weatherAsciiPaint.color = moteColor
                            weatherAsciiPaint.textSize = 20f + (i % 4) * 6f
                            nativeCanvas.drawText(glyph, hx, hy, weatherAsciiPaint)

                            val auraColor = if (i % 2 == 0) Color(0x25FF00AA) else Color(0x2500E5FF)
                            drawCircle(auraColor, 18f, Offset(hx + 8f, hy - 6f))
                        }

                        for (w in 0..2) {
                            val waveY = ((w * 220 + rotateAnim * 3) % cHeight.toInt()).toFloat()
                            drawOval(
                                color = if (w % 2 == 0) Color(0x18FF00AA) else Color(0x1800E5FF),
                                topLeft = Offset(-50f, waveY),
                                size = androidx.compose.ui.geometry.Size(cWidth + 100f, 70f)
                            )
                        }
                        drawRect(Color(0x1A4C0519), Offset.Zero, size)
                    }

                    WeatherCondition.CLEAR -> {
                        // Clear Sky - Subtle floating cyber grid dust specks
                        val dustCount = 12
                        val dustGlyphs = arrayOf("·", ".", "°", "+")

                        for (i in 0 until dustCount) {
                            val seed = i * 109 + (rotateAnim * 2).toInt()
                            val cx = (seed % cWidth.toInt()).toFloat()
                            val cy = ((seed * 31 - rotateAnim) % cHeight.toInt()).toFloat()
                            val glyph = dustGlyphs[i % dustGlyphs.size]

                            weatherAsciiPaint.color = 0x6600FFCC.toInt()
                            weatherAsciiPaint.textSize = 16f
                            nativeCanvas.drawText(glyph, cx, cy, weatherAsciiPaint)
                        }
                        drawRect(Color(0x0A020817), Offset.Zero, size)
                    }
                }
            }

            // Cyberware Vision Overlay Tint
            if (playerStats.isNightVisionActive) {
                drawRect(Color(0x1500FF66), Offset.Zero, size)
            }
        }

        // Fast Allocation-Free High-FPS Micro Tactical Radar Minimap
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .border(BorderStroke(1.dp, CyberTertiary.copy(alpha = 0.5f)), RoundedCornerShape(6.dp))
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "RADAR",
                    color = CyberTertiary,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(bottom = 2.dp),
                    letterSpacing = 0.5.sp
                )
                Canvas(
                    modifier = Modifier.size(46.dp)
                ) {
                    val mSize = minOf(size.width, size.height)
                    val mTile = mSize / gridW

                    // 1. Draw dark radar canvas background
                    drawRect(Color(0xFF080812), Offset.Zero, size)

                    // 2. Draw explored wall tiles efficiently
                    for (x in 0 until gridW) {
                        for (y in 0 until gridH) {
                            if (y in worldState.explored.indices && x in worldState.explored[y].indices && worldState.explored[y][x] &&
                                y in worldState.walls.indices && x in worldState.walls[y].indices && worldState.walls[y][x]) {
                                drawRect(
                                    color = Color(0xFF20223A),
                                    topLeft = Offset(x * mTile, y * mTile),
                                    size = androidx.compose.ui.geometry.Size(mTile, mTile)
                                )
                            }
                        }
                    }

                    // 3. Exit Portal
                    val ex = worldState.exitPosition.first
                    val ey = worldState.exitPosition.second
                    drawCircle(
                        color = CyberSecondary,
                        radius = 2.5f,
                        center = Offset(ex * mTile + mTile / 2f, ey * mTile + mTile / 2f)
                    )

                    // 4. Enemy markers
                    for ((ePos, _) in worldState.enemies) {
                        val exPos = ePos.first
                        val eyPos = ePos.second
                        if (eyPos in worldState.explored.indices && exPos in worldState.explored[eyPos].indices && worldState.explored[eyPos][exPos]) {
                            drawCircle(
                                color = CyberTertiary,
                                radius = 2.0f,
                                center = Offset(exPos * mTile + mTile / 2f, eyPos * mTile + mTile / 2f)
                            )
                        }
                    }

                    // 5. Player location beacon
                    val px = worldState.playerX
                    val py = worldState.playerY
                    drawCircle(
                        color = CyberPrimary,
                        radius = 3.0f,
                        center = Offset(px * mTile + mTile / 2f, py * mTile + mTile / 2f)
                    )
                }
            }
        }
    }
}






