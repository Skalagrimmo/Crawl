package com.example.ui

import com.example.engine.*
import com.example.ui.gl.CyberGlesMapCanvas
import com.example.viewmodel.GameScreenState
import com.example.viewmodel.HackingMode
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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

    var gbcPalette by remember { mutableStateOf<GbcPaletteMode>(GbcPaletteMode.MSX1_VDP) }
    var is3xFovMode by remember { mutableStateOf(true) }
    var showLcdMatrix by remember { mutableStateOf(true) }
    var showGbcBezel by remember { mutableStateOf(false) }
    var showCrtShader by remember { mutableStateOf(true) }
    var showCrtFlicker by remember { mutableStateOf(true) }
    var weatherIntensity by remember { mutableFloatStateOf(1.0f) }
    var showSettingsOverlay by remember { mutableStateOf(false) }
    var showBestiaryOverlay by remember { mutableStateOf(false) }
    var showQuestLogOverlay by remember { mutableStateOf(false) }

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

    CrtTerminalOverlay(
        modifier = Modifier.fillMaxSize(),
        enabled = showCrtShader,
        flickerEnabled = showCrtFlicker
    ) {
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
                    viewModel = viewModel,
                    gbcPalette = gbcPalette,
                    onPaletteChange = { gbcPalette = it },
                    is3xFovMode = is3xFovMode,
                    onFovToggle = { is3xFovMode = it },
                    showLcdMatrix = showLcdMatrix,
                    onLcdMatrixToggle = { showLcdMatrix = it },
                    showGbcBezel = showGbcBezel,
                    onBezelToggle = { showGbcBezel = it },
                    showCrtShader = showCrtShader,
                    onCrtShaderToggle = { showCrtShader = it },
                    showCrtFlicker = showCrtFlicker,
                    onCrtFlickerToggle = { showCrtFlicker = it },
                    weatherIntensity = weatherIntensity,
                    onOpenSettings = { showSettingsOverlay = true },
                    onOpenBestiary = { showBestiaryOverlay = true },
                    onOpenQuestLog = { showQuestLogOverlay = true }
                )
            } else {
                TerminalPortraitLayout(
                    playerStats = playerStats,
                    worldState = worldState,
                    weatherState = weatherState,
                    lightMap = lightMap,
                    viewModel = viewModel,
                    gbcPalette = gbcPalette,
                    onPaletteChange = { gbcPalette = it },
                    is3xFovMode = is3xFovMode,
                    onFovToggle = { is3xFovMode = it },
                    showLcdMatrix = showLcdMatrix,
                    onLcdMatrixToggle = { showLcdMatrix = it },
                    showGbcBezel = showGbcBezel,
                    onBezelToggle = { showGbcBezel = it },
                    showCrtShader = showCrtShader,
                    onCrtShaderToggle = { showCrtShader = it },
                    showCrtFlicker = showCrtFlicker,
                    onCrtFlickerToggle = { showCrtFlicker = it },
                    weatherIntensity = weatherIntensity,
                    onOpenSettings = { showSettingsOverlay = true },
                    onOpenBestiary = { showBestiaryOverlay = true },
                    onOpenQuestLog = { showQuestLogOverlay = true }
                )
            }

            // --- Modals & Overlays ---
            if (showSettingsOverlay) {
                SettingsOverlay(
                    weatherIntensity = weatherIntensity,
                    onWeatherIntensityChange = { weatherIntensity = it },
                    gbcPalette = gbcPalette,
                    onPaletteChange = { gbcPalette = it },
                    is3xFovMode = is3xFovMode,
                    onFovToggle = { is3xFovMode = it },
                    showLcdMatrix = showLcdMatrix,
                    onLcdMatrixToggle = { showLcdMatrix = it },
                    showCrtShader = showCrtShader,
                    onCrtShaderToggle = { showCrtShader = it },
                    showCrtFlicker = showCrtFlicker,
                    onCrtFlickerToggle = { showCrtFlicker = it },
                    soundManager = viewModel.soundManager,
                    isLandscape = isLandscape,
                    onDismiss = { showSettingsOverlay = false }
                )
            }

            if (showBestiaryOverlay) {
                BestiaryDialogOverlay(onDismiss = { showBestiaryOverlay = false })
            }

            if (showQuestLogOverlay) {
                QuestLogDialogOverlay(
                    viewModel = viewModel,
                    onDismiss = { showQuestLogOverlay = false }
                )
            }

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
                PauseOverlay(
                    viewModel = viewModel,
                    isLandscape = isLandscape,
                    onOpenBestiary = { showBestiaryOverlay = true },
                    onOpenQuestLog = { showQuestLogOverlay = true }
                )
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
}

// --- PORTRAIT LAYOUT ---
@Composable
fun TerminalPortraitLayout(
    playerStats: PlayerStats,
    worldState: WorldState,
    weatherState: WeatherState,
    lightMap: Array<FloatArray>,
    viewModel: GameViewModel,
    gbcPalette: GbcPaletteMode,
    onPaletteChange: (GbcPaletteMode) -> Unit,
    is3xFovMode: Boolean,
    onFovToggle: (Boolean) -> Unit,
    showLcdMatrix: Boolean,
    onLcdMatrixToggle: (Boolean) -> Unit,
    showGbcBezel: Boolean,
    onBezelToggle: (Boolean) -> Unit,
    showCrtShader: Boolean = true,
    onCrtShaderToggle: (Boolean) -> Unit = {},
    showCrtFlicker: Boolean = true,
    onCrtFlickerToggle: (Boolean) -> Unit = {},
    weatherIntensity: Float = 1.0f,
    onOpenSettings: (() -> Unit)? = null,
    onOpenBestiary: (() -> Unit)? = null,
    onOpenQuestLog: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // 1. Top Atmospheric Weather & Status HUD Bar
        TopStatusBar(
            stats = playerStats,
            ws = weatherState,
            world = worldState,
            lightMap = lightMap,
            viewModel = viewModel,
            onOpenSettings = onOpenSettings,
            onOpenBestiary = onOpenBestiary,
            onOpenQuestLog = onOpenQuestLog
        )

        Spacer(modifier = Modifier.height(2.dp))

        // GBC Graphic Quality & FOV Control Strip Header
        GbcControlStrip(
            gbcPalette = gbcPalette,
            onPaletteChange = onPaletteChange,
            is3xFovMode = is3xFovMode,
            onFovToggle = onFovToggle,
            showLcdMatrix = showLcdMatrix,
            onLcdMatrixToggle = onLcdMatrixToggle,
            showGbcBezel = showGbcBezel,
            onBezelToggle = onBezelToggle,
            showCrtShader = showCrtShader,
            onCrtShaderToggle = onCrtShaderToggle,
            showCrtFlicker = showCrtFlicker,
            onCrtFlickerToggle = onCrtFlickerToggle,
            weatherIntensity = weatherIntensity,
            onOpenSettings = onOpenSettings
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Active Mission HUD Banner
        if (onOpenQuestLog != null) {
            ActiveQuestHudWidget(viewModel = viewModel, onOpenQuestLog = onOpenQuestLog)
            Spacer(modifier = Modifier.height(2.dp))
        }

        // 2. Main Game Viewport: 2.5D Isometric Tactical Map Engine with GBC Rendering & 3x FOV
        Box(
            modifier = Modifier
                .weight(1.0f)
                .fillMaxWidth()
                .border(BorderStroke(1.5.dp, gbcPalette.mid), RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.85f))
                .mapSwipeControls { dx, dy -> viewModel.movePlayer(dx, dy) }
                .padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            CyberGlesMapCanvas(
                worldState = worldState,
                weatherState = weatherState,
                playerStats = playerStats,
                lightMap = lightMap,
                gbcPalette = gbcPalette,
                is3xFovMode = is3xFovMode,
                showLcdMatrix = showLcdMatrix,
                showGbcBezel = showGbcBezel,
                weatherIntensity = weatherIntensity,
                onMove = { dx, dy -> viewModel.movePlayer(dx, dy) },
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
    viewModel: GameViewModel,
    gbcPalette: GbcPaletteMode,
    onPaletteChange: (GbcPaletteMode) -> Unit,
    is3xFovMode: Boolean,
    onFovToggle: (Boolean) -> Unit,
    showLcdMatrix: Boolean,
    onLcdMatrixToggle: (Boolean) -> Unit,
    showGbcBezel: Boolean,
    onBezelToggle: (Boolean) -> Unit,
    showCrtShader: Boolean = true,
    onCrtShaderToggle: (Boolean) -> Unit = {},
    showCrtFlicker: Boolean = true,
    onCrtFlickerToggle: (Boolean) -> Unit = {},
    weatherIntensity: Float = 1.0f,
    onOpenSettings: (() -> Unit)? = null,
    onOpenBestiary: (() -> Unit)? = null,
    onOpenQuestLog: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Compact Status Header for Landscape
        TopStatusBar(
            stats = playerStats,
            ws = weatherState,
            world = worldState,
            lightMap = lightMap,
            viewModel = viewModel,
            onOpenSettings = onOpenSettings,
            onOpenBestiary = onOpenBestiary,
            onOpenQuestLog = onOpenQuestLog
        )

        Spacer(modifier = Modifier.height(2.dp))

        // GBC Graphic Quality & FOV Control Strip Header
        GbcControlStrip(
            gbcPalette = gbcPalette,
            onPaletteChange = onPaletteChange,
            is3xFovMode = is3xFovMode,
            onFovToggle = onFovToggle,
            showLcdMatrix = showLcdMatrix,
            onLcdMatrixToggle = onLcdMatrixToggle,
            showGbcBezel = showGbcBezel,
            onBezelToggle = onBezelToggle,
            showCrtShader = showCrtShader,
            onCrtShaderToggle = onCrtShaderToggle,
            showCrtFlicker = showCrtFlicker,
            onCrtFlickerToggle = onCrtFlickerToggle,
            weatherIntensity = weatherIntensity,
            onOpenSettings = onOpenSettings
        )

        Spacer(modifier = Modifier.height(2.dp))

        // Main Widescreen Split: Left Map, Right Info & Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // LEFT COLUMN: 2D Level Graphical Map Engine Viewport with Touch Swipe & GBC 3x FOV
            Box(
                modifier = Modifier
                    .weight(1.25f)
                    .fillMaxHeight()
                    .border(BorderStroke(1.5.dp, gbcPalette.mid), RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .mapSwipeControls { dx, dy -> viewModel.movePlayer(dx, dy) }
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                CyberGlesMapCanvas(
                    worldState = worldState,
                    weatherState = weatherState,
                    playerStats = playerStats,
                    lightMap = lightMap,
                    gbcPalette = gbcPalette,
                    is3xFovMode = is3xFovMode,
                    showLcdMatrix = showLcdMatrix,
                    showGbcBezel = showGbcBezel,
                    weatherIntensity = weatherIntensity,
                    onMove = { dx, dy -> viewModel.movePlayer(dx, dy) },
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
    viewModel: GameViewModel,
    onOpenSettings: (() -> Unit)? = null,
    onOpenBestiary: (() -> Unit)? = null,
    onOpenQuestLog: (() -> Unit)? = null
) {
    val zoneName = when (world.zone) {
        ZoneType.BUILDING -> "F${world.currentFloor} BLDG"
        ZoneType.COLLECTORS -> "F${world.currentFloor} COLL"
        ZoneType.CITY -> "F${world.currentFloor} CITY"
    }

    val weatherIcon = when (ws.condition) {
        WeatherCondition.CLEAR -> "☀"
        WeatherCondition.LIGHT_RAIN -> "🌧"
        WeatherCondition.HEAVY_RAIN -> "🌧⚡"
        WeatherCondition.STORM -> "⛈"
        WeatherCondition.GLITCH_RAIN -> "⚡"
        WeatherCondition.FOG -> "🌫"
        WeatherCondition.ASH_SMOG -> "🌫"
        WeatherCondition.DATA_STORM -> "⚡📡"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xEE0A0A0A))
            .border(BorderStroke(1.dp, CyberPrimary.copy(alpha = 0.3f)), RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left side: Essential HUD info (Zone, HP, Shield, Weather)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Zone / Floor Tag
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(CyberPrimary.copy(alpha = 0.15f))
                    .border(BorderStroke(0.6.dp, CyberPrimary.copy(alpha = 0.5f)), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = zoneName,
                    color = CyberPrimary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // HP
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(modifier = Modifier.size(4.dp).background(CyberTertiary, RoundedCornerShape(1.dp)))
                Text(
                    text = "${stats.hp} HP",
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Shield / EN
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(modifier = Modifier.size(4.dp).background(CyberSecondary, RoundedCornerShape(1.dp)))
                Text(
                    text = "${stats.shield} EN",
                    color = Color.White,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Weather & Dynamic Countdown Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(CyberDarkMuted.copy(alpha = 0.6f))
                    .border(BorderStroke(0.5.dp, CyberSecondary.copy(alpha = 0.6f)), RoundedCornerShape(3.dp))
                    .clickable { viewModel.triggerWeatherShift() }
                    .padding(horizontal = 4.dp, vertical = 1.dp)
                    .testTag("weather_shift_badge")
            ) {
                Text(
                    text = "$weatherIcon ${ws.condition.displayName} [${ws.turnsRemaining}T]",
                    color = CyberSecondary,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }


        // Right side: Optional Augment Alert & Pause Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (stats.attributePoints > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(CyberTertiary.copy(alpha = 0.35f))
                        .border(BorderStroke(0.8.dp, CyberTertiary), RoundedCornerShape(4.dp))
                        .clickable { viewModel.toggleAugmentationScreen(true) }
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("top_status_augment_button")
                ) {
                    Text(
                        text = "⚡ PTS:${stats.attributePoints}",
                        fontSize = 7.5.sp,
                        color = CyberTertiary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Pause Button
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 44.dp, minHeight = 24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CyberWarning.copy(alpha = 0.25f))
                    .border(BorderStroke(0.8.dp, CyberWarning), RoundedCornerShape(4.dp))
                    .clickable { viewModel.togglePause() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("top_status_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⏸ PAUSE",
                    fontSize = 8.sp,
                    color = CyberWarning,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Bestiary Button
            if (onOpenBestiary != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF00FFCC).copy(alpha = 0.25f))
                        .border(BorderStroke(0.8.dp, Color(0xFF00FFCC)), RoundedCornerShape(4.dp))
                        .clickable { onOpenBestiary() }
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("top_status_bestiary_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "👾",
                        fontSize = 9.sp,
                        color = Color(0xFF00FFCC),
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Quest Log Button
            if (onOpenQuestLog != null) {
                val questState by viewModel.questState.collectAsState()
                val unclaimedCount = questState.unclaimedCount
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (unclaimedCount > 0) Color(0xFFFFCC00).copy(alpha = 0.35f) else Color(0xFF80FFAA).copy(alpha = 0.25f))
                        .border(BorderStroke(0.8.dp, if (unclaimedCount > 0) Color(0xFFFFCC00) else Color(0xFF80FFAA)), RoundedCornerShape(4.dp))
                        .clickable { onOpenQuestLog() }
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("top_status_quest_log_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "📜",
                            fontSize = 9.sp,
                            color = Color(0xFF80FFAA),
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (unclaimedCount > 0) {
                            Text(
                                text = " ! ",
                                fontSize = 9.sp,
                                color = Color(0xFFFFCC00),
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            // Settings Button
            if (onOpenSettings != null) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(CyberPrimary.copy(alpha = 0.25f))
                        .border(BorderStroke(0.8.dp, CyberPrimary), RoundedCornerShape(4.dp))
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                        .testTag("top_status_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⚙️",
                        fontSize = 9.sp,
                        color = CyberPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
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
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TARGET: ${enemy.name} [${enemy.archetype}]",
                                    color = CyberWarning,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = Color(enemy.stance.colorHex).copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, Color(enemy.stance.colorHex)),
                                        shape = RoundedCornerShape(3.dp)
                                    ) {
                                        Text(
                                            text = enemy.stance.displayName,
                                            color = Color(enemy.stance.colorHex),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = "HP: ${enemy.hp}/${enemy.maxHp}",
                                        color = CyberTertiary,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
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

// --- Breach Protocol & Pattern-Matching Interactive Hacking Overlay (Landscape-aware) ---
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
                    .padding(if (isLandscape) 10.dp else 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "💾 ${hs.terminalTitle}",
                        color = CyberPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "HACKING_SKILL: ${stats.hackingSkill}",
                        color = CyberSecondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.5f), thickness = 1.dp)

                // Mode Selector Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = hs.mode == HackingMode.PATTERN_MATCH,
                        onClick = { viewModel.switchHackingMode(HackingMode.PATTERN_MATCH) },
                        label = { Text("PATTERN CIPHER", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberSecondary,
                            selectedLabelColor = Color.Black
                        ),
                        modifier = Modifier.testTag("hacking_mode_pattern")
                    )
                    FilterChip(
                        selected = hs.mode == HackingMode.BREACH_PROTOCOL,
                        onClick = { viewModel.switchHackingMode(HackingMode.BREACH_PROTOCOL) },
                        label = { Text("BREACH MATRIX", fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyberPrimary,
                            selectedLabelColor = Color.Black
                        ),
                        modifier = Modifier.testTag("hacking_mode_breach")
                    )
                }

                if (hs.mode == HackingMode.PATTERN_MATCH) {
                    // Pattern-Matching Challenge UI Component
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyberGridBg)
                            .border(1.dp, CyberSecondary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PATTERN SEQUENCE BUFFER (${hs.patternUserSequence.size}/${hs.patternTargetSequence.size})",
                                color = CyberSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "ATTEMPTS: ${hs.patternAttemptsLeft}/${hs.patternMaxAttempts}",
                                color = if (hs.patternAttemptsLeft <= 1) CyberWarning else CyberPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Pattern Slots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until hs.patternTargetSequence.size) {
                                val cmd = hs.patternUserSequence.getOrNull(i)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(32.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (cmd != null) CyberSecondary.copy(alpha = 0.2f) else Color(0xFF090E1A))
                                        .border(
                                            1.dp,
                                            if (cmd != null) CyberSecondary else CyberDarkMuted,
                                            RoundedCornerShape(4.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cmd ?: "___",
                                        color = if (cmd != null) CyberSecondary else Color.White.copy(alpha = 0.3f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Command Pool Grid
                        Text(
                            text = "COMMAND BUFFER INJECTION POOL:",
                            color = CyberPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 130.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(hs.patternCommandPool) { cmd ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF0E1626))
                                        .border(1.dp, CyberSecondary.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                                        .clickable { viewModel.clickPatternCommand(cmd) }
                                        .testTag("hacking_pattern_cmd_${cmd.lowercase()}")
                                        .padding(vertical = 8.dp, horizontal = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cmd,
                                        color = CyberText,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { viewModel.removePatternCommand() },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberDarkMuted),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hacking_pattern_undo")
                            ) {
                                Text("UNDO", color = CyberSecondary, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                            Button(
                                onClick = { viewModel.resetPatternSequence() },
                                colors = ButtonDefaults.buttonColors(containerColor = CyberDarkMuted),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hacking_pattern_clear")
                            ) {
                                Text("CLEAR", color = CyberWarning, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                } else {
                    // Buffer Slots Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF070B14))
                            .border(0.8.dp, CyberPrimary.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CYBERDECK BUFFER (${hs.buffer.size}/${hs.maxBuffer}):",
                            color = CyberPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (i in 0 until hs.maxBuffer) {
                                val code = hs.buffer.getOrNull(i)
                                Box(
                                    modifier = Modifier
                                        .size(width = 28.dp, height = 22.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (code != null) Color(0xFF0D2818) else Color(0xFF0B101D))
                                        .border(
                                            1.dp,
                                            if (code != null) CyberSecondary else Color(0xFF1E283E),
                                            RoundedCornerShape(3.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = code ?: "--",
                                        color = if (code != null) CyberSecondary else Color.White.copy(alpha = 0.3f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                    }

                    // Target Sequences / Daemons Panel
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CyberGridBg)
                            .border(0.8.dp, CyberPrimary.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Primary Sequence
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "PRIMARY ICE:",
                                    color = CyberPrimary,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    hs.sequence.forEach { code ->
                                        Box(
                                            modifier = Modifier
                                                .border(1.dp, CyberSecondary, RoundedCornerShape(2.dp))
                                                .background(Color(0xFF0C1D0F))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = code,
                                                color = CyberSecondary,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = if (hs.solved) "✓ BYPASSED" else "PENDING",
                                color = if (hs.solved) CyberSecondary else CyberWarning,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        // Bonus Sequence
                        if (hs.bonusSequence.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "DATAMINE V1 (+60 ⛀):",
                                        color = CyberTertiary,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        hs.bonusSequence.forEach { code ->
                                            Box(
                                                modifier = Modifier
                                                    .border(1.dp, CyberTertiary.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                                                    .background(Color(0xFF261010))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = code,
                                                    color = CyberTertiary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = if (hs.bonusSolved) "✓ SIPHONED" else "OPTIONAL",
                                    color = if (hs.bonusSolved) CyberTertiary else Color.White.copy(alpha = 0.5f),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    // Selection Constraint Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (hs.isRowSelection) CyberSecondary.copy(alpha = 0.15f) else CyberPrimary.copy(alpha = 0.15f))
                            .border(
                                1.dp,
                                if (hs.isRowSelection) CyberSecondary else CyberPrimary,
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val constraintMsg = if (hs.isRowSelection) {
                            "► ACTIVE CONSTRAINT: SELECT ANY CELL IN ROW ${hs.activeIndex + 1}"
                        } else {
                            "▼ ACTIVE CONSTRAINT: SELECT ANY CELL IN COLUMN ${hs.activeIndex + 1}"
                        }
                        Text(
                            text = constraintMsg,
                            color = if (hs.isRowSelection) CyberSecondary else CyberPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Interactive Matrix Grid
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CyberPrimary.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                            .background(CyberGridBg)
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (r in 0 until 4) {
                            val isRowHighlighted = hs.isRowSelection && r == hs.activeIndex
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isRowHighlighted) CyberSecondary.copy(alpha = 0.1f) else Color.Transparent)
                                    .padding(vertical = 1.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (c in 0 until 4) {
                                    val cellVal = hs.matrix[r][c]
                                    val cellPos = Pair(r, c)
                                    val isSelected = hs.selectedCells.contains(cellPos)
                                    val isColHighlighted = !hs.isRowSelection && c == hs.activeIndex
                                    val isCellSelectable = (if (hs.isRowSelection) r == hs.activeIndex else c == hs.activeIndex) && !isSelected

                                    val borderStrokeColor = when {
                                        isSelected -> Color.Transparent
                                        isCellSelectable -> CyberSecondary
                                        isRowHighlighted || isColHighlighted -> CyberSecondary.copy(alpha = 0.4f)
                                        else -> Color(0xFF1E1E3A)
                                    }

                                    val bgColour = when {
                                        isSelected -> CyberDarkMuted
                                        isCellSelectable -> Color(0xFF0F2C18)
                                        isRowHighlighted || isColHighlighted -> Color(0xFF10192A)
                                        else -> CyberBg
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 36.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(bgColour)
                                            .border(1.dp, borderStrokeColor, RoundedCornerShape(4.dp))
                                            .clickable(enabled = isCellSelectable) {
                                                viewModel.clickHackingCell(r, c)
                                            }
                                            .testTag("hacking_cell_${r}_${c}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (isSelected) "✓" else cellVal,
                                            color = when {
                                                isSelected -> Color.White.copy(alpha = 0.3f)
                                                isCellSelectable -> CyberSecondary
                                                else -> CyberText.copy(alpha = 0.6f)
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Mini Console Output
                if (hs.logConsole.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF050810))
                            .border(0.5.dp, CyberPrimary.copy(alpha = 0.3f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        hs.logConsole.takeLast(2).forEach { logLine ->
                            Text(
                                text = logLine,
                                color = if (logLine.contains("BREACH_SUCCESS") || logLine.contains("PATTERN_MATCH_SUCCESS")) CyberSecondary else if (logLine.contains("SEC_ALARM") || logLine.contains("PATTERN_DENIED")) CyberTertiary else CyberText,
                                fontSize = 8.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                // Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = { viewModel.resetHackingMinigame() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberWarning),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hacking_reboot_button")
                    ) {
                        Text("REBOOT (20 ⛀)", color = CyberBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.autoBypassWithKeycard() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberSecondary),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("hacking_auto_bypass_button")
                    ) {
                        val bypassText = if (stats.keycards > 0) "BYPASS (1 🔑)" else "BYPASS (30 ⛀)"
                        Text(bypassText, color = CyberBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { viewModel.cancelHacking() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hacking_abort_button")
                    ) {
                        Text("ABORT", color = CyberBg, fontSize = 9.sp, fontWeight = FontWeight.Bold)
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


// --- MSX1 VDP & Cyberpunk Matrix / 13th Floor Color Engine ---
enum class GbcPaletteMode(
    val displayName: String,
    val bg: Color,
    val dark: Color,
    val mid: Color,
    val light: Color
) {
    MSX1_VDP("MSX1 VDP 16-COLOR", Color(0xFF000000), Color(0xFF21B03B), Color(0xFF21C842), Color(0xFF42EBFA)),
    MATRIX_GLITCH("MATRIX GREEN RAIN", Color(0xFF030A05), Color(0xFF003B15), Color(0xFF00FF66), Color(0xFFD0FFDF)),
    THIRTEENTH_FLOOR("13TH FLOOR VR", Color(0xFF080810), Color(0xFF1B003A), Color(0xFFFFB000), Color(0xFF00E5FF)),
    NEON_CYBER_VDP("NEON CYBER VDP", Color(0xFF0D001A), Color(0xFF4A0080), Color(0xFFFF007F), Color(0xFF00FFFF))
}


@Composable
fun GbcControlStrip(
    gbcPalette: GbcPaletteMode,
    onPaletteChange: (GbcPaletteMode) -> Unit,
    is3xFovMode: Boolean,
    onFovToggle: (Boolean) -> Unit,
    showLcdMatrix: Boolean,
    onLcdMatrixToggle: (Boolean) -> Unit,
    showGbcBezel: Boolean,
    onBezelToggle: (Boolean) -> Unit,
    showCrtShader: Boolean = true,
    onCrtShaderToggle: (Boolean) -> Unit = {},
    showCrtFlicker: Boolean = true,
    onCrtFlickerToggle: (Boolean) -> Unit = {},
    weatherIntensity: Float = 1.0f,
    onOpenSettings: (() -> Unit)? = null
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(gbcPalette.bg.copy(alpha = 0.92f))
            .border(BorderStroke(1.dp, gbcPalette.mid), RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onOpenSettings != null) {
            item {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(gbcPalette.light)
                        .border(BorderStroke(1.dp, gbcPalette.dark), RoundedCornerShape(4.dp))
                        .clickable { onOpenSettings() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("gbc_strip_settings_button")
                ) {
                    Text(
                        text = "⚙️ SETTINGS (${(weatherIntensity * 100).toInt()}%)",
                        color = gbcPalette.bg,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        item {
            val nextIdx = (gbcPalette.ordinal + 1) % GbcPaletteMode.values().size
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(gbcPalette.dark)
                    .border(BorderStroke(1.dp, gbcPalette.light), RoundedCornerShape(4.dp))
                    .clickable { onPaletteChange(GbcPaletteMode.values()[nextIdx]) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("palette_toggle")
            ) {
                Text(
                    text = "🎨 ${gbcPalette.displayName}",
                    color = gbcPalette.light,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (showCrtShader) gbcPalette.dark else Color.Black)
                    .border(BorderStroke(1.dp, if (showCrtShader) gbcPalette.light else gbcPalette.mid), RoundedCornerShape(4.dp))
                    .clickable { onCrtShaderToggle(!showCrtShader) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("crt_shader_toggle")
            ) {
                Text(
                    text = if (showCrtShader) "⚡ CRT SHADER: ON" else "⚡ CRT SHADER: OFF",
                    color = if (showCrtShader) gbcPalette.light else gbcPalette.mid,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (showCrtFlicker) gbcPalette.dark else Color.Black)
                    .border(BorderStroke(1.dp, if (showCrtFlicker) gbcPalette.light else gbcPalette.mid), RoundedCornerShape(4.dp))
                    .clickable { onCrtFlickerToggle(!showCrtFlicker) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("crt_flicker_toggle")
            ) {
                Text(
                    text = if (showCrtFlicker) "📺 FLICKER: ON" else "📺 FLICKER: OFF",
                    color = if (showCrtFlicker) gbcPalette.light else gbcPalette.mid,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (is3xFovMode) gbcPalette.dark else Color.Black)
                    .border(BorderStroke(1.dp, if (is3xFovMode) gbcPalette.light else gbcPalette.mid), RoundedCornerShape(4.dp))
                    .clickable { onFovToggle(!is3xFovMode) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("fov_toggle")
            ) {
                Text(
                    text = if (is3xFovMode) "🔍 FOV: 3X EXPANDED" else "🔍 FOV: 1X ZOOM",
                    color = if (is3xFovMode) gbcPalette.light else gbcPalette.mid,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (showLcdMatrix) gbcPalette.dark else Color.Black)
                    .border(BorderStroke(1.dp, if (showLcdMatrix) gbcPalette.light else gbcPalette.mid), RoundedCornerShape(4.dp))
                    .clickable { onLcdMatrixToggle(!showLcdMatrix) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("lcd_grid_toggle")
            ) {
                Text(
                    text = if (showLcdMatrix) "📺 LCD GRID: ON" else "📺 LCD GRID: OFF",
                    color = if (showLcdMatrix) gbcPalette.light else gbcPalette.mid,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
        item {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (showGbcBezel) gbcPalette.dark else Color.Black)
                    .border(BorderStroke(1.dp, if (showGbcBezel) gbcPalette.light else gbcPalette.mid), RoundedCornerShape(4.dp))
                    .clickable { onBezelToggle(!showGbcBezel) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("bezel_toggle")
            ) {
                Text(
                    text = if (showGbcBezel) "🕹️ GBC FRAME: ON" else "🕹️ GBC FRAME: OFF",
                    color = if (showGbcBezel) gbcPalette.light else gbcPalette.mid,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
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
    lightMap: Array<FloatArray>,
    gbcPalette: GbcPaletteMode = GbcPaletteMode.MSX1_VDP,
    is3xFovMode: Boolean = true,
    showLcdMatrix: Boolean = true,
    showGbcBezel: Boolean = false,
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
            // Base isometric tile dimensions tuned for 3x FOV vs 1x
            val maxIsoSpan = gridW + gridH
            val fovSpanDivisor = if (is3xFovMode) 0.20f else 0.55f
            val baseIsoTileW = (size.width / (maxIsoSpan * fovSpanDivisor)).coerceIn(if (is3xFovMode) 12f else 28f, if (is3xFovMode) 28f else 60f)
            val baseIsoTileH = baseIsoTileW * 0.5f
            val baseWallHeight = baseIsoTileH * 2.2f

            val centerX = size.width / 2f
            val centerY = size.height / 2f

            val playerIsoX = (animatedPlayerX - animatedPlayerY) * (baseIsoTileW / 2f)
            val playerIsoY = (animatedPlayerX + animatedPlayerY) * (baseIsoTileH / 2f)
            
            val camOffsetX = centerX - playerIsoX
            val camOffsetY = centerY - playerIsoY + baseIsoTileH * 1.5f

            // GBC Background Grid Canvas fill
            drawRect(color = gbcPalette.bg)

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

            // Hero character unit rendering
            fun drawHeroUnit(hBx: Float, hBy: Float, hIsoW: Float, hIsoH: Float, alphaFactor: Float) {
                val heroH = hIsoH * 1.9f
                val perspDx = (hBx - centerX) * 0.04f
                val perspDy = (hBy - centerY) * 0.03f
                val heroCenter = Offset(hBx + perspDx, hBy - heroH + perspDy)

                drawOval(
                    color = gbcPalette.dark.copy(alpha = 0.8f * alphaFactor),
                    topLeft = Offset(hBx - hIsoW * 0.4f, hBy - hIsoH * 0.25f),
                    size = androidx.compose.ui.geometry.Size(hIsoW * 0.8f, hIsoH * 0.5f)
                )

                drawCircle(
                    color = gbcPalette.light.copy(alpha = (0.3f + 0.3f * pulseAnim) * alphaFactor),
                    radius = hIsoW * 0.45f,
                    center = Offset(hBx, hBy),
                    style = Stroke(width = 2f)
                )

                drawDiamond(
                    heroCenter.x, heroCenter.y - hIsoH * 0.45f,
                    heroCenter.x + hIsoW * 0.28f, heroCenter.y,
                    heroCenter.x, heroCenter.y + hIsoH * 0.45f,
                    heroCenter.x - hIsoW * 0.28f, heroCenter.y,
                    gbcPalette.light.copy(alpha = alphaFactor), gbcPalette.dark.copy(alpha = alphaFactor), 2f
                )

                drawCircle(gbcPalette.mid.copy(alpha = alphaFactor), hIsoW * 0.16f, heroCenter)
                drawCircle(gbcPalette.bg.copy(alpha = alphaFactor), hIsoW * 0.07f, heroCenter)

                val dx = worldState.playerDirection.first
                val dy = worldState.playerDirection.second
                if (dx != 0 || dy != 0) {
                    val aimIsoX = (dx - dy) * (hIsoW * 0.6f)
                    val aimIsoY = (dx + dy) * (hIsoH * 0.6f)
                    val len = kotlin.math.sqrt(aimIsoX * aimIsoX + aimIsoY * aimIsoY)
                    if (len > 0.001f) {
                        val arrowW = hIsoW * 0.15f
                        val nx = -aimIsoY / len * arrowW
                        val ny = aimIsoX / len * arrowW
                        val baseX = heroCenter.x + aimIsoX * 0.5f
                        val baseY = heroCenter.y + aimIsoY * 0.5f
                        val tipX = heroCenter.x + aimIsoX
                        val tipY = heroCenter.y + aimIsoY

                        reusablePath.reset()
                        reusablePath.moveTo(baseX + nx, baseY + ny)
                        reusablePath.lineTo(tipX, tipY)
                        reusablePath.lineTo(baseX - nx, baseY - ny)
                        reusablePath.close()
                        drawPath(reusablePath, gbcPalette.light.copy(alpha = 0.4f * alphaFactor))

                        drawLine(
                            color = gbcPalette.light.copy(alpha = alphaFactor),
                            start = heroCenter,
                            end = Offset(tipX, tipY),
                            strokeWidth = 2.5f
                        )
                    }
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
                        drawCircle(
                            color = gbcPalette.light.copy(alpha = 0.18f * source.intensity),
                            radius = lightRadius,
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

                drawDiamond(tX, tY, rX, rY, bX, bY, lX, lY, gbcPalette.mid.copy(alpha = 0.05f), gbcPalette.mid, 1.5f)
            }

            // Camera Viewport Culling calculations for 3x FOV
            val pX = animatedPlayerX.toInt()
            val pY = animatedPlayerY.toInt()
            val playerSum = pX + pY
            val playerDiff = pX - pY

            val maxDiffRange = (size.width / (baseIsoTileW * 0.45f)).toInt() + (if (is3xFovMode) 14 else 4)
            val maxSumRange = (size.height / (baseIsoTileH * 0.45f)).toInt() + (if (is3xFovMode) 18 else 6)

            val minSum = (playerSum - maxSumRange).coerceAtLeast(0)
            val maxSum = (playerSum + maxSumRange).coerceAtMost(gridW + gridH - 2)

            for (sum in minSum..maxSum) {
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
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, gbcPalette.bg, gbcPalette.dark, 0.5f)
                        continue
                    }

                    val isWall = y in worldState.walls.indices && x in worldState.walls[y].indices && worldState.walls[y][x]
                    val isRoad = y in worldState.roadTiles.indices && x in worldState.roadTiles[y].indices && worldState.roadTiles[y][x]
                    val isWater = y in worldState.waterTiles.indices && x in worldState.waterTiles[y].indices && worldState.waterTiles[y][x]
                    val tileLight = if (y in lightMap.indices && x in lightMap[y].indices) lightMap[y][x] else 0.35f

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

                        val wallBaseColor = gbcPalette.dark
                        val roofBaseColor = gbcPalette.mid
                        val borderWallColor = gbcPalette.light

                        // Left-Front Wall Quad Face
                        drawQuad(pLeftX, pLeftY, pBottomX, pBottomY, rBottomX, rBottomY, rLeftX, rLeftY, wallBaseColor.copy(alpha = wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1f)
                        
                        // Right-Front Wall Quad Face
                        drawQuad(pBottomX, pBottomY, pRightX, pRightY, rRightX, rRightY, rBottomX, rBottomY, wallBaseColor.copy(alpha = 0.9f * wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1f)

                        // Top Roof Face
                        drawDiamond(rTopX, rTopY, rRightX, rRightY, rBottomX, rBottomY, rLeftX, rLeftY, roofBaseColor.copy(alpha = wallAlpha), borderWallColor.copy(alpha = wallAlpha), 1.2f)

                        drawLine(borderWallColor.copy(alpha = wallAlpha), Offset(rLeftX, rLeftY), Offset(rBottomX, rBottomY), strokeWidth = 1.2f)
                        drawLine(borderWallColor.copy(alpha = wallAlpha), Offset(rBottomX, rBottomY), Offset(rRightX, rRightY), strokeWidth = 1.2f)

                    } else if (isWater) {
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, gbcPalette.dark, gbcPalette.mid, 1.2f)
                        drawCircle(gbcPalette.light.copy(alpha = 0.4f * tileLight), isoTileW * 0.2f, Offset(bx, by))
                    } else if (isRoad) {
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, gbcPalette.bg, gbcPalette.dark, 1f)
                        drawLine(gbcPalette.light.copy(alpha = 0.6f * tileLight), Offset(pLeftX, pLeftY), Offset(pRightX, pRightY), strokeWidth = 1.2f)
                    } else {
                        drawDiamond(pTopX, pTopY, pRightX, pRightY, pBottomX, pBottomY, pLeftX, pLeftY, gbcPalette.dark, gbcPalette.mid.copy(alpha = 0.4f), 0.8f)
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
                                LootType.TURRET -> Color(0xFFFF3366)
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

                    if (sum == heroDepthSum && !isPlayerBehindWall) {
                        val heroForeshortening = (1.0f + ((heroBy - centerY) * 0.0015f)).coerceIn(0.85f, 1.25f)
                        drawHeroUnit(heroBx, heroBy, baseIsoTileW * heroForeshortening, baseIsoTileH * heroForeshortening, 1.0f)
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
                        // Matrix Green Acid Rain - High-intensity phosphor green digital precipitation
                        val rainCount = 28
                        val glyphs = arrayOf("│", "┆", "/", "╏", "i", "0", "1", "λ", "ξ", "0x")
                        for (i in 0 until rainCount) {
                            val speed = 8f + (i % 5) * 2f
                            val seed = i * 79 + (rotateAnim * speed).toInt()
                            val rx = (seed % cWidth.toInt()).toFloat()
                            val ry = ((seed * 13) % cHeight.toInt()).toFloat()
                            val glyph = glyphs[i % glyphs.size]

                            weatherAsciiPaint.color = if (i % 3 == 0) 0xFF00FF66.toInt() else if (i % 2 == 0) 0xFF42EBFA.toInt() else 0xFF21C842.toInt()
                            weatherAsciiPaint.textSize = 20f + (i % 4) * 4f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)

                            if (i % 2 == 0) {
                                weatherAsciiPaint.color = 0xAA00FF66.toInt()
                                weatherAsciiPaint.textSize = 14f
                                nativeCanvas.drawText("°", rx + 4f, (ry + 20f) % cHeight, weatherAsciiPaint)
                            }
                        }
                        drawRect(Color(0x1000FF66), Offset.Zero, size)
                    }

                    WeatherCondition.HEAVY_RAIN -> {
                        // Matrix Digital Rain Cascade - Heavy green phosphor code drop & 13th floor cyan splashes
                        val rainCount = 42
                        val glyphs = arrayOf("║", "│", "/", "\\", "╏", "0", "1", "Ψ", "Δ", "Ω")
                        val windDx = -12f

                        for (i in 0 until rainCount) {
                            val speed = 14f + (i % 6) * 3f
                            val seed = i * 113 + (rotateAnim * speed).toInt()
                            val rx = (seed % (cWidth + 200).toInt()).toFloat() - 100f
                            val ry = ((seed * 17) % cHeight.toInt()).toFloat()
                            val glyph = glyphs[i % glyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xFF00FF66.toInt() else 0xFF00E5FF.toInt()
                            weatherAsciiPaint.textSize = 24f + (i % 3) * 6f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)

                            if (i % 3 == 0) {
                                val splashX = rx + windDx
                                val splashY = (ry + 30f) % cHeight
                                weatherAsciiPaint.color = 0xAA00E5FF.toInt()
                                weatherAsciiPaint.textSize = 16f
                                nativeCanvas.drawText("¤", splashX, splashY, weatherAsciiPaint)
                            }
                        }

                        for (b in 0..3) {
                            val bandY = ((b * 160 + rotateAnim * 5) % cHeight.toInt()).toFloat()
                            drawRect(
                                color = Color(0x1A00FF66),
                                topLeft = Offset(0f, bandY),
                                size = androidx.compose.ui.geometry.Size(cWidth, 8.dp.toPx())
                            )
                        }
                        drawRect(Color(0x18030A05), Offset.Zero, size)
                    }

                    WeatherCondition.STORM -> {
                        // Electromagnetic EMP Storm - 13th Floor Gold Amber & MSX Cyan EMP flashes
                        val stormParticleCount = 38
                        val stormGlyphs = arrayOf("⚡", "Ø", "1", "0", "▲", "§", "*", "x", "+", "¤")

                        for (i in 0 until stormParticleCount) {
                            val speed = 10f + (i % 7) * 4f
                            val seed = i * 97 + (rotateAnim * speed).toInt()
                            val rx = (seed % cWidth.toInt()).toFloat()
                            val ry = ((seed * 23) % cHeight.toInt()).toFloat()
                            val glyph = stormGlyphs[i % stormGlyphs.size]

                            weatherAsciiPaint.color = when (i % 3) {
                                0 -> 0xFFFFB000.toInt() // 13th Floor Gold Amber
                                1 -> 0xFF00E5FF.toInt() // Cyber Cyan
                                else -> 0xFFFF0055.toInt() // Crimson
                            }
                            weatherAsciiPaint.textSize = 22f + (i % 5) * 5f
                            nativeCanvas.drawText(glyph, rx, ry, weatherAsciiPaint)
                        }

                        if ((rotateAnim.toInt() + (worldState.playerX + worldState.playerY)) % 3 == 0) {
                            val boltX = ((rotateAnim * 137) % cWidth.toInt()).toFloat()
                            weatherAsciiPaint.color = 0xFF00E5FF.toInt()
                            weatherAsciiPaint.textSize = 34f
                            nativeCanvas.drawText("⚡", boltX, 60f, weatherAsciiPaint)
                            nativeCanvas.drawText("⚡", boltX - 20f, 120f, weatherAsciiPaint)
                            drawRect(Color(0x3000E5FF), Offset.Zero, size)
                        }
                        drawRect(Color(0x20080810), Offset.Zero, size)
                    }

                    WeatherCondition.GLITCH_RAIN -> {
                        // Neural Shader Glitch Cascade - MSX VDP Magenta / Cyan CRT corruption strips
                        val glitchCount = 32
                        val glitchGlyphs = arrayOf("█", "▓", "▒", "░", "═", "≡", "ERR", "0x", "FF", "░▒")

                        for (i in 0 until glitchCount) {
                            val seed = i * 131 + (rotateAnim * 12).toInt()
                            val gx = (seed % cWidth.toInt()).toFloat()
                            val gy = ((seed * 19) % cHeight.toInt()).toFloat()
                            val glyph = glitchGlyphs[i % glitchGlyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xFFC95BBA.toInt() else 0xFF42EBFA.toInt()
                            weatherAsciiPaint.textSize = 18f + (i % 4) * 6f
                            nativeCanvas.drawText(glyph, gx, gy, weatherAsciiPaint)
                        }

                        for (s in 0..4) {
                            val stripY = ((s * 120 + rotateAnim * 9) % cHeight.toInt()).toFloat()
                            val stripH = 6f + (s % 3) * 4f
                            val shiftX = if (s % 2 == 0) 12f else -12f

                            drawRect(
                                color = Color(0x35FF007F),
                                topLeft = Offset(shiftX, stripY),
                                size = androidx.compose.ui.geometry.Size(cWidth, stripH)
                            )
                            drawRect(
                                color = Color(0x3500E5FF),
                                topLeft = Offset(-shiftX, stripY + 2f),
                                size = androidx.compose.ui.geometry.Size(cWidth, stripH)
                            )
                        }
                        drawRect(Color(0x12FF0055), Offset.Zero, size)
                    }

                    WeatherCondition.FOG -> {
                        // 13th Floor Neon Fog - Layered Cyan & Amber VR simulation density mist clouds
                        val fogBandCount = 20
                        val fogGlyphs = arrayOf("░░░░", "▒▒▒", "░▒░", "▓▓", "≈≈", "~~")

                        for (i in 0 until fogBandCount) {
                            val speed = 2f + (i % 3)
                            val seed = i * 163 + (rotateAnim * speed).toInt()
                            val fx = (seed % (cWidth + 100).toInt()).toFloat() - 50f
                            val fy = (i * (cHeight / fogBandCount) + sin((rotateAnim * 0.1f + i).toDouble()).toFloat() * 15f)
                            val glyph = fogGlyphs[i % fogGlyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0x6600E5FF.toInt() else 0x66FFB000.toInt()
                            weatherAsciiPaint.textSize = 28f + (i % 3) * 8f
                            nativeCanvas.drawText(glyph, fx, fy, weatherAsciiPaint)

                            if (i % 2 == 0) {
                                drawOval(
                                    color = Color(0x2800E5FF),
                                    topLeft = Offset(fx - 40f, fy - 15f),
                                    size = androidx.compose.ui.geometry.Size(160f, 45f)
                                )
                            }
                        }
                        drawRect(Color(0x220A1F13), Offset.Zero, size)
                    }

                    WeatherCondition.ASH_SMOG -> {
                        // 13th Floor Ash Tempest - Crimson & Amber floating simulation ember particulates
                        val ashCount = 30
                        val ashGlyphs = arrayOf("•", "*", "°", "¤", "+", "▒")

                        for (i in 0 until ashCount) {
                            val speed = 3f + (i % 4)
                            val seed = i * 83 + (rotateAnim * speed).toInt()
                            val ax = (seed % cWidth.toInt()).toFloat()
                            val ay = ((seed * 29 - rotateAnim * 2) % cHeight.toInt()).toFloat()
                            val glyph = ashGlyphs[i % ashGlyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xFFFFB000.toInt() else 0xFFFF0055.toInt()
                            weatherAsciiPaint.textSize = 20f + (i % 4) * 6f
                            nativeCanvas.drawText(glyph, ax, ay, weatherAsciiPaint)

                            drawCircle(Color(0x1A888888), 16f, Offset(ax + 8f, ay - 6f))
                        }

                        drawRect(Color(0x18333333), Offset.Zero, size)
                    }

                    WeatherCondition.DATA_STORM -> {
                        // High-density Cyber Data Storm - Neon Cyan & Purple stream packets
                        val packetCount = 36
                        val streamGlyphs = arrayOf("01", "FF", "0x", "SYS", "NET", "⚡", "D3", "A9", ">>", "::")

                        for (i in 0 until packetCount) {
                            val speed = 12f + (i % 6) * 3f
                            val seed = i * 101 + (rotateAnim * speed).toInt()
                            val px = (seed % cWidth.toInt()).toFloat()
                            val py = ((seed * 17) % cHeight.toInt()).toFloat()
                            val glyph = streamGlyphs[i % streamGlyphs.size]

                            weatherAsciiPaint.color = if (i % 2 == 0) 0xFF00E5FF.toInt() else 0xFF8B5CF6.toInt()
                            weatherAsciiPaint.textSize = 20f + (i % 4) * 4f
                            nativeCanvas.drawText(glyph, px, py, weatherAsciiPaint)
                        }

                        // Vertical scanning data streams
                        for (s in 0..3) {
                            val streamX = ((s * 180 + rotateAnim * 12) % cWidth.toInt()).toFloat()
                            drawRect(
                                color = Color(0x2500E5FF),
                                topLeft = Offset(streamX, 0f),
                                size = androidx.compose.ui.geometry.Size(12.dp.toPx(), cHeight)
                            )
                        }
                        drawRect(Color(0x1800E5FF), Offset.Zero, size)
                    }

                    WeatherCondition.CLEAR -> {
                        // Clear Sky - Subtle floating monochrome dust motes
                        val dustCount = 12
                        val dustGlyphs = arrayOf("·", ".", "°", "+")

                        for (i in 0 until dustCount) {
                            val seed = i * 109 + (rotateAnim * 2).toInt()
                            val cx = (seed % cWidth.toInt()).toFloat()
                            val cy = ((seed * 31 - rotateAnim) % cHeight.toInt()).toFloat()
                            val glyph = dustGlyphs[i % dustGlyphs.size]

                            weatherAsciiPaint.color = 0x66FFFFFF.toInt()
                            weatherAsciiPaint.textSize = 16f
                            nativeCanvas.drawText(glyph, cx, cy, weatherAsciiPaint)
                        }
                        drawRect(Color(0x0A000000), Offset.Zero, size)
                    }
                }

            }

            // GBC Subpixel TFT Screen Matrix Filter
            if (showLcdMatrix) {
                val matrixStep = 3.dp.toPx()
                val lineCol = Color.Black.copy(alpha = 0.15f)
                var lx = 0f
                while (lx < size.width) {
                    drawLine(lineCol, Offset(lx, 0f), Offset(lx, size.height), strokeWidth = 0.5f)
                    lx += matrixStep
                }
                var ly = 0f
                while (ly < size.height) {
                    drawLine(lineCol, Offset(0f, ly), Offset(size.width, ly), strokeWidth = 0.5f)
                    ly += matrixStep
                }
            }

            // GBC Handheld Bezel Frame Overlay
            if (showGbcBezel) {
                val framePad = 12.dp.toPx()
                drawRect(color = Color(0xFF1E102E), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(size.width, framePad))
                drawRect(color = Color(0xFF1E102E), topLeft = Offset(0f, size.height - framePad), size = androidx.compose.ui.geometry.Size(size.width, framePad))
                drawRect(color = Color(0xFF1E102E), topLeft = Offset.Zero, size = androidx.compose.ui.geometry.Size(framePad, size.height))
                drawRect(color = Color(0xFF1E102E), topLeft = Offset(size.width - framePad, 0f), size = androidx.compose.ui.geometry.Size(framePad, size.height))
                
                val ledColor = if (playerStats.hp > 30) gbcPalette.light else Color.Red
                drawCircle(ledColor, 4.dp.toPx(), Offset(framePad * 0.6f, framePad * 0.6f))
            }
        }

        // Fast Allocation-Free High-FPS Micro Tactical Radar Minimap
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(gbcPalette.bg.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .border(BorderStroke(1.dp, gbcPalette.mid), RoundedCornerShape(6.dp))
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "RADAR",
                    color = gbcPalette.light,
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
                    drawRect(gbcPalette.bg, Offset.Zero, size)

                    // 2. Draw explored wall tiles efficiently
                    for (x in 0 until gridW) {
                        for (y in 0 until gridH) {
                            if (y in worldState.explored.indices && x in worldState.explored[y].indices && worldState.explored[y][x] &&
                                y in worldState.walls.indices && x in worldState.walls[y].indices && worldState.walls[y][x]) {
                                drawRect(
                                    color = gbcPalette.dark,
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
                        color = gbcPalette.mid,
                        radius = 2.5f,
                        center = Offset(ex * mTile + mTile / 2f, ey * mTile + mTile / 2f)
                    )

                    // 4. Enemy markers
                    for ((ePos, _) in worldState.enemies) {
                        val exPos = ePos.first
                        val eyPos = ePos.second
                        if (eyPos in worldState.explored.indices && exPos in worldState.explored[eyPos].indices && worldState.explored[eyPos][exPos]) {
                            drawCircle(
                                color = gbcPalette.mid,
                                radius = 2.0f,
                                center = Offset(exPos * mTile + mTile / 2f, eyPos * mTile + mTile / 2f)
                            )
                        }
                    }

                    // 5. Player location beacon
                    val px = worldState.playerX
                    val py = worldState.playerY
                    drawCircle(
                        color = gbcPalette.light,
                        radius = 3.0f,
                        center = Offset(px * mTile + mTile / 2f, py * mTile + mTile / 2f)
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveQuestHudWidget(
    viewModel: GameViewModel,
    onOpenQuestLog: () -> Unit
) {
    val questState by viewModel.questState.collectAsState()
    val activeMain = questState.activeQuests.firstOrNull { it.isMainStory } ?: questState.activeQuests.firstOrNull()

    if (activeMain != null) {
        val unclaimedCount = questState.unclaimedCount
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xCC0D1712))
                .border(
                    BorderStroke(
                        0.8.dp,
                        if (unclaimedCount > 0) Color(0xFFFFCC00) else Color(0xFF00FFCC).copy(alpha = 0.5f)
                    ),
                    RoundedCornerShape(4.dp)
                )
                .clickable { onOpenQuestLog() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("hud_active_quest_widget")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "🎯 OBJ: ",
                        color = Color(0xFF00FFCC),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${activeMain.title} (${activeMain.currentProgress}/${activeMain.targetProgress})",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1
                    )
                }

                if (unclaimedCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFFFFCC00))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "CLAIM REWARD ($unclaimedCount)",
                            color = Color.Black,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    Text(
                        text = "[📜 QUEST LOG]",
                        color = Color(0xFF80FFAA),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}






