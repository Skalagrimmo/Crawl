package com.example.ui

import com.example.engine.*
import android.content.res.Configuration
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
    val playerStats by viewModel.playerStats.collectAsState()
    val worldState by viewModel.worldState.collectAsState()
    val combatState by viewModel.combatState.collectAsState()
    val weatherState by viewModel.weatherState.collectAsState()
    val hackingState by viewModel.hackingState.collectAsState()
    val shopActive by viewModel.shopActive.collectAsState()
    val logs by viewModel.terminalLogs.collectAsState()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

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
                viewModel = viewModel
            )
        } else {
            TerminalPortraitLayout(
                playerStats = playerStats,
                worldState = worldState,
                weatherState = weatherState,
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
    }
}

// --- PORTRAIT LAYOUT ---
@Composable
fun TerminalPortraitLayout(
    playerStats: PlayerStats,
    worldState: WorldState,
    weatherState: WeatherState,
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
        TopStatusBar(playerStats, weatherState, worldState, viewModel)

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
                .height(148.dp)
                .border(BorderStroke(1.2.dp, CyberPrimary.copy(alpha = 0.4f)), RoundedCornerShape(12.dp))
                .background(CyberSurface)
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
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

                // Center Ergonomic Continuous D-Pad
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    DPadButton("▲", "move_up", buttonSize = 40.dp) { viewModel.movePlayer(0, -1) }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DPadButton("◀", "move_left", buttonSize = 40.dp) { viewModel.movePlayer(-1, 0) }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(CyberSecondary.copy(alpha = 0.2f))
                                .border(BorderStroke(1.2.dp, CyberSecondary), RoundedCornerShape(6.dp))
                                .clickable { viewModel.activateElevator() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("LIFT", fontSize = 9.sp, color = CyberSecondary, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                        DPadButton("▶", "move_right", buttonSize = 40.dp) { viewModel.movePlayer(1, 0) }
                    }
                    DPadButton("▼", "move_down", buttonSize = 40.dp) { viewModel.movePlayer(0, 1) }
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
        TopStatusBar(playerStats, weatherState, worldState, viewModel)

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
    buttonSize: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit
) {
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isPressed) {
        if (isPressed) {
            onClick()
            delay(180) // Initial hold delay
            while (isPressed) {
                onClick()
                delay(110) // Continuous movement interval
            }
        }
    }

    val btnBgAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.35f else 0.10f,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "dpad_alpha"
    )
    val btnBorderAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1.0f else 0.5f,
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "dpad_border_alpha"
    )

    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(RoundedCornerShape(6.dp))
            .background(CyberPrimary.copy(alpha = btnBgAlpha))
            .border(
                BorderStroke(
                    1.2.dp,
                    CyberPrimary.copy(alpha = btnBorderAlpha)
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
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// Custom status bars
@Composable
fun TopStatusBar(stats: PlayerStats, ws: WeatherState, world: WorldState, viewModel: GameViewModel) {
    val zoneName = when (world.zone) {
        ZoneType.BUILDING -> "BLDG_0${world.currentFloor}"
        ZoneType.COLLECTORS -> "COLL_0${world.currentFloor}"
        ZoneType.CITY -> "CITY_0${world.currentFloor}"
    }

    val lightingManager = remember { LightingManager() }
    val lightMap = remember(world.playerX, world.playerY, world.explored, stats.isNightVisionActive, world.enemies.size) {
        lightingManager.computeLightMap(world, stats.isNightVisionActive)
    }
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
                    .background(CyberSurface)
                    .border(BorderStroke(0.8.dp, CyberPrimary.copy(alpha = 0.3f)), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "$zoneName $weatherIcon (${ws.turnsRemaining}T)",
                    color = CyberPrimary,
                    fontSize = 8.sp,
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

// --- Combat Holographic Overlay (Landscape-aware) ---
@Composable
fun CombatOverlay(cs: CombatState, stats: PlayerStats, viewModel: GameViewModel, isLandscape: Boolean = false) {
    val enemy = cs.activeEnemy ?: return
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
                .background(Color(0xEE04040A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(2.dp, CyberTertiary, RoundedCornerShape(8.dp))
                    .background(CyberSurface)
                    .padding(if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚔ SECURITY ENGAGEMENT CONSOLE ⚔",
                        color = CyberTertiary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "TURN: ${cs.turn.name}",
                        color = if (cs.turn == CombatTurn.PLAYER) CyberSecondary else CyberWarning,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HorizontalDivider(color = CyberTertiary, thickness = 1.dp)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CyberWarning, RoundedCornerShape(4.dp))
                        .background(CyberGridBg)
                        .padding(8.dp)
                ) {
                    Column {
                        Text(
                            text = "HOSTILE CODES: ${enemy.name}",
                            color = CyberWarning,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        ProgressBar("HOSTILE HP", enemy.hp, enemy.maxHp, CyberTertiary)
                        ProgressBar("HOSTILE SHIELD", enemy.shield, enemy.maxShield, CyberPrimary)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isLandscape) 70.dp else 110.dp)
                        .border(1.dp, CyberPrimary, RoundedCornerShape(4.dp))
                        .background(CyberBg)
                        .padding(6.dp)
                ) {
                    LazyColumn(state = consoleListState, modifier = Modifier.fillMaxSize()) {
                        items(cs.logs) { log ->
                            Text(
                                text = "» $log",
                                color = getLogColor(log),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "DECK_HP: ${stats.hp}/${stats.maxHp}", color = CyberTertiary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "DECK_SHD: ${stats.shield}/${stats.maxShield}", color = CyberPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                }

                if (cs.turn == CombatTurn.PLAYER) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.executeCombatAction("QUICK_HACK") },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f).testTag("quick_hack")
                            ) {
                                Text("QUICK HACK", fontSize = 11.sp, color = CyberBg, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { viewModel.executeCombatAction("BRUTE_FORCE") },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f).testTag("brute_force")
                            ) {
                                Text("BRUTE FORCE", fontSize = 11.sp, color = CyberBg, fontWeight = FontWeight.Bold)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { viewModel.executeCombatAction("SHIELD_BREAK") },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f).testTag("shield_break")
                            ) {
                                Text("PULSE EMP", fontSize = 11.sp, color = CyberBg, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.useMedkit() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF882222)),
                                    contentPadding = PaddingValues(1.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("HEAL (${stats.medkits})", fontSize = 9.sp, color = Color.White)
                                }
                                Button(
                                    onClick = { viewModel.useShieldCell() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF224488)),
                                    contentPadding = PaddingValues(1.dp),
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("SHD (${stats.shieldCells})", fontSize = 9.sp, color = Color.White)
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .background(Color(0xFF161622)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "░ PROCESSING HOSTILE ACTION CYCLE ░",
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
                .background(Color(0xF0040409))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(2.dp, CyberPrimary, RoundedCornerShape(8.dp))
                    .background(CyberSurface)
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
                .background(Color(0xEE04040A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .border(2.dp, CyberSecondary, RoundedCornerShape(8.dp))
                    .background(CyberSurface)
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


// --- Cyberpunk Pseudo-3D Isometric Level Map Canvas Engine ---
@Composable
fun Cyber2DMapCanvas(
    worldState: WorldState,
    weatherState: WeatherState,
    playerStats: PlayerStats,
    modifier: Modifier = Modifier
) {
    val lightingManager = remember { LightingManager() }
    val lightMap = remember(worldState.playerX, worldState.playerY, worldState.explored, playerStats.isNightVisionActive, worldState.enemies.size) {
        lightingManager.computeLightMap(worldState, playerStats.isNightVisionActive)
    }
    val lightSources = remember(worldState.playerX, worldState.playerY, worldState.enemies.size, worldState.rooms.size) {
        lightingManager.generateLightSources(worldState)
    }

    // 1. Fast primitive boolean/float array lookup caches (0 allocation per frame)
    val gridW = worldState.width
    val gridH = worldState.height
    val totalTiles = gridW * gridH

    val exploredArray = remember(worldState.explored, gridW, gridH) {
        val arr = BooleanArray(totalTiles)
        for (p in worldState.explored) {
            val idx = p.first + p.second * gridW
            if (idx in 0 until totalTiles) arr[idx] = true
        }
        arr
    }

    val wallsArray = remember(worldState.walls, gridW, gridH) {
        val arr = BooleanArray(totalTiles)
        for (p in worldState.walls) {
            val idx = p.first + p.second * gridW
            if (idx in 0 until totalTiles) arr[idx] = true
        }
        arr
    }

    val roadArray = remember(worldState.roadTiles, gridW, gridH) {
        val arr = BooleanArray(totalTiles)
        for (p in worldState.roadTiles) {
            val idx = p.first + p.second * gridW
            if (idx in 0 until totalTiles) arr[idx] = true
        }
        arr
    }

    val waterArray = remember(worldState.waterTiles, gridW, gridH) {
        val arr = BooleanArray(totalTiles)
        for (p in worldState.waterTiles) {
            val idx = p.first + p.second * gridW
            if (idx in 0 until totalTiles) arr[idx] = true
        }
        arr
    }

    val lightArray = remember(lightMap, gridW, gridH) {
        val arr = FloatArray(totalTiles) { 0.35f }
        for ((p, light) in lightMap) {
            val idx = p.first + p.second * gridW
            if (idx in 0 until totalTiles) arr[idx] = light
        }
        arr
    }

    val roomTypeArray = remember(worldState.rooms, gridW, gridH) {
        val arr = Array<RoomType?>(totalTiles) { null }
        for (room in worldState.rooms) {
            for (rx in room.x until (room.x + room.w)) {
                for (ry in room.y until (room.y + room.h)) {
                    val idx = rx + ry * gridW
                    if (idx in 0 until totalTiles) arr[idx] = room.type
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

    // Low-cost fast linear movement interpolation (80ms)
    val animatedPlayerX by animateFloatAsState(
        targetValue = worldState.playerX.toFloat(),
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "player_x"
    )
    val animatedPlayerY by animateFloatAsState(
        targetValue = worldState.playerY.toFloat(),
        animationSpec = tween(durationMillis = 80, easing = LinearEasing),
        label = "player_y"
    )

    // Low-cost alpha-fade transition for night vision / atmospheric overlay state
    val nightVisionAlphaFade by animateFloatAsState(
        targetValue = if (playerStats.isNightVisionActive) 0.85f else 0.0f,
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "nv_fade"
    )

    // Static turn-based pulse & step seed (eliminates continuous 60fps infinite re-renders on low-RAM devices)
    val turnSeed = (worldState.playerX * 13 + worldState.playerY * 19 + worldState.explored.size).toFloat()
    val pulseAnim = 0.85f
    val rotateAnim = turnSeed

    val zoneThemeColor = when (worldState.zone) {
        ZoneType.BUILDING -> CyberPrimary
        ZoneType.COLLECTORS -> CyberWarning
        ZoneType.CITY -> CyberSecondary
    }

    // Wall Occlusion Logic
    val playerTileX = animatedPlayerX.toInt()
    val playerTileY = animatedPlayerY.toInt()
    val isPlayerBehindWall = worldState.walls.any { (wx, wy) ->
        val wallDepth = wx + wy
        val playerDepth = playerTileX + playerTileY
        wallDepth > playerDepth &&
        (wallDepth - playerDepth) <= 3 &&
        kotlin.math.abs((wx - wy) - (playerTileX - playerTileY)) <= 2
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
                val sIdx = source.position.first + source.position.second * gridW
                if (sIdx in 0 until totalTiles && exploredArray[sIdx]) {
                    val sx = source.position.first
                    val sy = source.position.second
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

                    val idx = x + y * gridW
                    val isExplored = exploredArray[idx]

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

                    val isWall = wallsArray[idx]
                    val isRoad = roadArray[idx]
                    val isWater = waterArray[idx]
                    val tileLight = lightArray[idx]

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

            // Dynamic Weather Particles System
            when (weatherState.condition) {
                WeatherCondition.LIGHT_RAIN, WeatherCondition.HEAVY_RAIN, WeatherCondition.STORM -> {
                    val count = if (weatherState.condition == WeatherCondition.STORM) 30 else if (weatherState.condition == WeatherCondition.HEAVY_RAIN) 20 else 10
                    val rainColor = if (weatherState.condition == WeatherCondition.STORM) Color(0x60E0E7FF) else Color(0x40CEF7FF)
                    val windDx = if (weatherState.condition == WeatherCondition.STORM) -16f else -8f

                    for (i in 0 until count) {
                        val rx = ((i * 79 + (rotateAnim * 6).toInt()) % size.width.toInt()).toFloat()
                        val ry = ((i * 47 + (rotateAnim * 12).toInt()) % size.height.toInt()).toFloat()
                        drawLine(
                            color = rainColor,
                            start = Offset(rx, ry),
                            end = Offset(rx + windDx, ry + 24f),
                            strokeWidth = 1.5f
                        )
                    }

                    if (weatherState.condition == WeatherCondition.STORM && pulseAnim > 0.90f) {
                        drawRect(Color(0x25A855F7), Offset.Zero, size)
                    }
                }
                WeatherCondition.GLITCH_RAIN -> {
                    for (i in 0..12) {
                        val gx = ((i * 113 + (rotateAnim * 8).toInt()) % size.width.toInt()).toFloat()
                        val gy = ((i * 61 + (rotateAnim * 5).toInt()) % size.height.toInt()).toFloat()
                        val glColor = if (i % 2 == 0) Color(0x60FF00FF) else Color(0x6000FFFF)
                        drawRect(
                            color = glColor,
                            topLeft = Offset(gx, gy),
                            size = androidx.compose.ui.geometry.Size(10f, 3f)
                        )
                    }
                }
                WeatherCondition.FOG -> {
                    for (i in 0..5) {
                        val fx = ((i * 140 + (rotateAnim * 2).toInt()) % size.width.toInt()).toFloat()
                        val fy = (i * 80 % size.height.toInt()).toFloat()
                        drawOval(
                            color = Color(0x2594A3B8),
                            topLeft = Offset(fx - 50f, fy - 20f),
                            size = androidx.compose.ui.geometry.Size(140f, 50f)
                        )
                    }
                }
                WeatherCondition.NEON_HAZE -> {
                    for (i in 0..8) {
                        val hx = ((i * 95 + (rotateAnim * 3).toInt()) % size.width.toInt()).toFloat()
                        val hy = ((i * 53 - (rotateAnim * 2).toInt()) % size.height.toInt()).toFloat()
                        val hColor = if (i % 2 == 0) Color(0x35FF00AA) else Color(0x3500E5FF)
                        drawCircle(hColor, 14f, Offset(hx, hy))
                    }
                }
                WeatherCondition.CLEAR -> {
                    for (i in 0..4) {
                        val cx = ((i * 120 + (rotateAnim).toInt()) % size.width.toInt()).toFloat()
                        val cy = ((i * 90).toInt() % size.height.toInt()).toFloat()
                        drawCircle(Color(0x2000FFCC), 2.dp.toPx(), Offset(cx, cy))
                    }
                }
            }

            // Weather & Cyberware Overlay
            val tintColor = when {
                playerStats.isNightVisionActive -> Color(0x1500FF66)
                weatherState.condition == WeatherCondition.STORM -> Color(0x203B0764)
                weatherState.condition == WeatherCondition.GLITCH_RAIN -> Color(0x1500F0FF)
                weatherState.condition == WeatherCondition.NEON_HAZE -> Color(0x18FF0077)
                weatherState.condition == WeatherCondition.FOG -> Color(0x20334155)
                else -> Color(0x10020817)
            }
            drawRect(tintColor, Offset.Zero, size)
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
                            val idx = x + y * gridW
                            if (exploredArray[idx] && wallsArray[idx]) {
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
                        val eIdx = ePos.first + ePos.second * gridW
                        if (eIdx in 0 until totalTiles && exploredArray[eIdx]) {
                            drawCircle(
                                color = CyberTertiary,
                                radius = 2.0f,
                                center = Offset(ePos.first * mTile + mTile / 2f, ePos.second * mTile + mTile / 2f)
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






