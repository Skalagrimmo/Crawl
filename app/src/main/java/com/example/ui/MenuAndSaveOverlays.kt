package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.engine.SoundManager
import com.example.model.SaveSlotMetadata
import com.example.ui.theme.*
import com.example.viewmodel.GameViewModel
import com.example.viewmodel.SaveOverlayMode

@Composable
fun MainMenuScreen(
    viewModel: GameViewModel,
    isLandscape: Boolean,
    slotMetadataMap: Map<Int, SaveSlotMetadata?>
) {
    val hasAnySaves = slotMetadataMap.values.any { it != null }

    CrtTerminalOverlay(
        modifier = Modifier.fillMaxSize(),
        enabled = true,
        flickerEnabled = true
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0A)),
            contentAlignment = Alignment.Center
        ) {
        // Grid background with animated scanlines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rows = size.height / 32f
            val cols = size.width / 32f
            for (i in 0..rows.toInt()) {
                drawLine(
                    color = Color(0xFF181818),
                    start = Offset(0f, i * 32f),
                    end = Offset(size.width, i * 32f),
                    strokeWidth = 1f
                )
            }
            for (i in 0..cols.toInt()) {
                drawLine(
                    color = Color(0xFF181818),
                    start = Offset(i * 32f, 0f),
                    end = Offset(i * 32f, size.height),
                    strokeWidth = 1f
                )
            }
            for (y in 0..size.height.toInt() step 6) {
                drawLine(
                    color = Color(0x08FFFFFF),
                    start = Offset(0f, y.toFloat()),
                    end = Offset(size.width, y.toFloat()),
                    strokeWidth = 1.5f
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(if (isLandscape) 0.75f else 0.92f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Main Title Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEE141414))
                    .border(2.dp, CyberPrimary, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "░ CYBER DUNGEON 2099 ░",

                        color = CyberPrimary,
                        fontSize = if (isLandscape) 22.sp else 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "░ TACTICAL BREACH & SECTOR CRAWLER ░",
                        color = CyberSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "SYSTEM FIRMWARE v3.2.0 // DECK STATUS: SECURE",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Menu Action Buttons
            Column(
                modifier = Modifier.fillMaxWidth(if (isLandscape) 0.7f else 0.95f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MenuBigButton(
                    text = "⚡ START NEW CAMPAIGN",
                    subtext = "Deploy fresh operative into Sector Floor 1",
                    color = CyberTertiary,
                    testTag = "main_menu_new_game_button",
                    onClick = { viewModel.startNewGame() }
                )

                val hasAnySaves = slotMetadataMap.values.any { it != null }
                MenuBigButton(
                    text = if (hasAnySaves) "💾 LOAD OPERATIVE DATA" else "📂 RESTORE SAVE (EMPTY)",
                    subtext = if (hasAnySaves) "Access local save memory slots" else "No saved operational sessions found",
                    color = if (hasAnySaves) CyberPrimary else Color.Gray,
                    testTag = "main_menu_load_game_button",
                    onClick = { viewModel.openSaveOverlay(SaveOverlayMode.LOAD_SELECT) }
                )

                MenuBigButton(
                    text = "⚙ MANUAL & FIELD GUIDE",
                    subtext = "Review mechanics, hacking, weather & controls",
                    color = CyberSecondary,
                    testTag = "main_menu_help_button",
                    onClick = { viewModel.openSaveOverlay(SaveOverlayMode.MANUAL_HELP) }
                )
            }

            // Quick Save Slots Summary Preview Card
            if (hasAnySaves) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC181818))
                        .border(1.dp, CyberPrimary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                    Text(
                        text = "💾 LOCAL SAVE SLOTS DETECTED:",
                        color = CyberPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    for (slotId in 1..3) {
                        val meta = slotMetadataMap[slotId]
                        if (meta != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.4f))
                                    .clickable { viewModel.manualLoadFromSlot(slotId) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "SLOT #$slotId // FLOOR F-${meta.floorNumber} [${meta.zoneName}]",
                                        color = CyberTertiary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = "LVL ${meta.playerLevel} | HP ${meta.playerHp}/${meta.playerMaxHp} | ${meta.formattedDate}",
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Text(
                                    text = "[LOAD ▶]",
                                    color = CyberPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun PauseOverlay(
    viewModel: GameViewModel,
    isLandscape: Boolean,
    onOpenBestiary: () -> Unit = {},
    onOpenQuestLog: () -> Unit = {}
) {
    Dialog(
        onDismissRequest = { viewModel.togglePause() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC80A0A0A)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.7f else 0.88f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEE141414))
                    .border(2.dp, CyberWarning, RoundedCornerShape(10.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Text(
                    text = "⏸ OPERATION SUSPENDED",
                    color = CyberWarning,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )

                Text(
                    text = "GAME PAUSED // OPERATIVE DATA HELD IN MEMORY",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )

                HorizontalDivider(color = CyberWarning.copy(alpha = 0.4f), thickness = 1.dp)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuBigButton(
                        text = "▶ RESUME OPERATION",
                        subtext = "Return to current mission session",
                        color = CyberPrimary,
                        testTag = "pause_resume_button",
                        onClick = { viewModel.togglePause() }
                    )

                    MenuBigButton(
                        text = "💾 SAVE GAME (MANUAL)",
                        subtext = "Commit progress to local device slot",
                        color = CyberTertiary,
                        testTag = "pause_save_button",
                        onClick = { viewModel.openSaveOverlay(SaveOverlayMode.SAVE_SELECT) }
                    )

                    MenuBigButton(
                        text = "📂 LOAD GAME",
                        subtext = "Restore state from local slot",
                        color = CyberSecondary,
                        testTag = "pause_load_button",
                        onClick = { viewModel.openSaveOverlay(SaveOverlayMode.LOAD_SELECT) }
                    )

                    MenuBigButton(
                        text = "📜 MISSION & QUEST LOG",
                        subtext = "Track operative objectives, contracts, and claim rewards",
                        color = Color(0xFF00FFCC),
                        testTag = "pause_quest_log_button",
                        onClick = {
                            viewModel.togglePause()
                            onOpenQuestLog()
                        }
                    )

                    MenuBigButton(
                        text = "👾 THREAT BESTIARY DATABASE",
                        subtext = "Review discovered enemy specs, stats, and drop tables",
                        color = Color(0xFF00FFCC),
                        testTag = "pause_bestiary_button",
                        onClick = {
                            viewModel.togglePause()
                            onOpenBestiary()
                        }
                    )

                    MenuBigButton(
                        text = "⚙ MANUAL & FIELD GUIDE",
                        subtext = "Review gameplay mechanics and weather",
                        color = Color.White.copy(alpha = 0.8f),
                        testTag = "pause_help_button",
                        onClick = { viewModel.openSaveOverlay(SaveOverlayMode.MANUAL_HELP) }
                    )

                    MenuBigButton(
                        text = "🚪 EXIT TO MAIN MENU",
                        subtext = "Return to main terminal screen",
                        color = CyberTertiary,
                        testTag = "pause_main_menu_button",
                        onClick = { viewModel.returnToMainMenu() }
                    )
                }
            }
        }
    }
}

@Composable
fun SaveLoadDialogOverlay(
    mode: SaveOverlayMode,
    slotMetadataMap: Map<Int, SaveSlotMetadata?>,
    viewModel: GameViewModel,
    isLandscape: Boolean
) {
    if (mode == SaveOverlayMode.NONE) return

    Dialog(
        onDismissRequest = { viewModel.closeSaveOverlay() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xD80A0A0A))
                .padding(if (isLandscape) 8.dp else 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.85f else 0.95f)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xEE141414))
                    .border(2.dp, if (mode == SaveOverlayMode.SAVE_SELECT) CyberTertiary else CyberPrimary, RoundedCornerShape(10.dp))
                    .padding(if (isLandscape) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                // Header
                val headerTitle = when (mode) {
                    SaveOverlayMode.SAVE_SELECT -> "💾 SELECT SAVE MEMORY SLOT"
                    SaveOverlayMode.LOAD_SELECT -> "📂 RESTORE LOCAL SAVE SLOT"
                    SaveOverlayMode.MANUAL_HELP -> "⚙ OPERATIVE FIELD MANUAL & CONTROLS"
                    else -> ""
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = headerTitle,
                        color = if (mode == SaveOverlayMode.SAVE_SELECT) CyberTertiary else CyberPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    Text(
                        text = "LOCAL DATA ONLY",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.4f), thickness = 1.dp)

                if (mode == SaveOverlayMode.MANUAL_HELP) {
                    // Render Game Manual Content
                    GameManualContent()
                } else {
                    // Render Save/Load Slots
                    Text(
                        text = "⚠️ SATORI STORAGE PROTOCOL: Game state is saved strictly when you tap SAVE. No automatic background saves occur.",
                        color = CyberWarning,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 11.sp
                    )

                    for (slotId in 1..3) {
                        val meta = slotMetadataMap[slotId]
                        SaveSlotCard(
                            slotId = slotId,
                            metadata = meta,
                            isSaveMode = mode == SaveOverlayMode.SAVE_SELECT,
                            onSave = { viewModel.manualSaveToSlot(slotId) },
                            onLoad = { viewModel.manualLoadFromSlot(slotId) },
                            onDelete = { viewModel.deleteSlot(slotId) }
                        )
                    }
                }

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.3f), thickness = 1.dp)

                Button(
                    onClick = { viewModel.closeSaveOverlay() },
                    colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary.copy(alpha = 0.2f)),
                    border = BorderStroke(1.dp, CyberPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_save_overlay_button")
                ) {
                    Text(
                        text = "CLOSE OVERLAY",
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
fun SaveSlotCard(
    slotId: Int,
    metadata: SaveSlotMetadata?,
    isSaveMode: Boolean,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .border(
                1.dp,
                if (metadata != null) CyberPrimary.copy(alpha = 0.6f) else Color.Gray.copy(alpha = 0.3f),
                RoundedCornerShape(6.dp)
            )
            .background(Color(0xFF0D1B2A))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "SLOT #$slotId ${if (metadata != null) "// SAVED" else "// EMPTY"}",
                color = if (metadata != null) CyberTertiary else Color.Gray,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            if (metadata != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "FLOOR F-${metadata.floorNumber} [${metadata.zoneName}]",
                    color = CyberPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "OPERATIVE LVL ${metadata.playerLevel} | HP ${metadata.playerHp}/${metadata.playerMaxHp} | WEAPON: ${metadata.playerWeapon}",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 8.5.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "DATE: ${metadata.formattedDate}",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            } else {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "░ NO OPERATIONAL DATA STORED ░",
                    color = Color.Gray,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSaveMode) {
                Button(
                    onClick = onSave,
                    colors = ButtonDefaults.buttonColors(containerColor = CyberTertiary.copy(alpha = 0.3f)),
                    border = BorderStroke(1.dp, CyberTertiary),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("save_slot_${slotId}_button")
                ) {
                    Text(
                        text = if (metadata != null) "OVERWRITE" else "SAVE",
                        color = CyberTertiary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                Button(
                    onClick = onLoad,
                    enabled = metadata != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberPrimary.copy(alpha = 0.3f),
                        disabledContainerColor = Color.DarkGray.copy(alpha = 0.2f)
                    ),
                    border = BorderStroke(1.dp, if (metadata != null) CyberPrimary else Color.Gray.copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("load_slot_${slotId}_button")
                ) {
                    Text(
                        text = "RESTORE",
                        color = if (metadata != null) CyberPrimary else Color.Gray,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (metadata != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(CyberTertiary.copy(alpha = 0.2f))
                        .border(0.8.dp, CyberTertiary, RoundedCornerShape(4.dp))
                        .testTag("delete_slot_${slotId}_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete Slot",
                        tint = CyberTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MenuBigButton(
    text: String,
    subtext: String,
    color: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.15f))
            .border(BorderStroke(1.2.dp, color.copy(alpha = 0.8f)), RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Column {
            Text(
                text = text,
                color = color,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun GameManualContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 350.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ManualSection(
            title = "🎮 MOVEMENT & D-PAD ERGONOMICS",
            content = "Use the on-screen Directional Pad (D-Pad) to navigate the pseudo-3D isometric sector tiles. Holding down any D-Pad arrow initiates high-speed smooth continuous stepping."
        )

        ManualSection(
            title = "⚔ TACTICAL GRID COMBAT & ABILITIES",
            content = "Enemies spawn across sectors. Approaching an aggressive hostile triggers turn-based combat. Spend Action Points (AP) to Attack, Heal with Medkits, Recharge Shield, or perform Cyber-Decryption."
        )

        ManualSection(
            title = "⚡ BREACH PROTOCOL HACKING",
            content = "Hack encrypted doors, terminals, and cyber-chests by solving the sequence matrix. Alternate between row and column selections to complete the target cyber-buffer."
        )

        ManualSection(
            title = "🌧 ATMOSPHERIC WEATHER HAZARDS",
            content = "Sectors experience shifting atmospheric weather: CLEAR, TOXIC FOG (hazard damage), EMP STORM (hacking disruption), CYBER RAIN (shield boost), ACID RAIN (armor degradation), and HEAVY FOG (range reduction)."
        )

        ManualSection(
            title = "🧬 AUGMENTATIONS & ATTRIBUTES",
            content = "Level up by destroying hostiles and earning EXP. Earn Attribute Points to augment Neural Processing (+Hack Skill), Physical Resilience (+HP, +Shield, +Def), or Tactical Reflexes (+Atk)."
        )

        ManualSection(
            title = "💾 MANUAL LOCAL SAVE SYSTEM",
            content = "You control when your game progress is stored! Autosave is strictly disabled. Tap the PAUSE [||] button in the top bar anytime during gameplay to save your state into Slot 1, Slot 2, or Slot 3."
        )
    }
}

@Composable
fun SettingsOverlay(
    weatherIntensity: Float,
    onWeatherIntensityChange: (Float) -> Unit,
    gbcPalette: GbcPaletteMode,
    onPaletteChange: (GbcPaletteMode) -> Unit,
    is3xFovMode: Boolean,
    onFovToggle: (Boolean) -> Unit,
    showLcdMatrix: Boolean,
    onLcdMatrixToggle: (Boolean) -> Unit,
    showCrtShader: Boolean,
    onCrtShaderToggle: (Boolean) -> Unit,
    showCrtFlicker: Boolean,
    onCrtFlickerToggle: (Boolean) -> Unit,
    soundManager: SoundManager? = null,
    isLandscape: Boolean = false,
    onDismiss: () -> Unit
) {
    var bgmActive by remember { mutableStateOf(soundManager?.isBgmPlaying ?: false) }
    var bgmVol by remember { mutableFloatStateOf(soundManager?.bgmVolume ?: 0.5f) }
    var sfxVol by remember { mutableFloatStateOf(soundManager?.sfxVolume ?: 0.8f) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.82f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.7f else 0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101018))
                    .border(BorderStroke(1.5.dp, CyberPrimary), RoundedCornerShape(12.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⚙️ AUDIO, DISPLAY & WEATHER SETTINGS",
                        color = CyberPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "✕",
                        color = CyberSecondary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("close_settings_button")
                    )
                }

                HorizontalDivider(color = CyberPrimary.copy(alpha = 0.3f), thickness = 1.dp)

                // 0. Audio & IDM Chiptune Synth Music Section
                if (soundManager != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF181824))
                            .border(1.dp, Color(0xFF2C2C40), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "🎵 AUDIO & IDM CHIPTUNE MUSIC",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )

                        // BGM Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎧 IDM Chiptune Synth BGM Track",
                                color = Color.White.copy(alpha = 0.9f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Switch(
                                checked = bgmActive,
                                onCheckedChange = { active ->
                                    bgmActive = active
                                    if (active) soundManager.startBgm() else soundManager.stopBgm()
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = CyberPrimary,
                                    checkedTrackColor = CyberPrimary.copy(alpha = 0.4f)
                                )
                            )
                        }

                        // BGM Volume Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🎼 Music Volume",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "${(bgmVol * 100).toInt()}%",
                                    color = CyberSecondary,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Slider(
                                value = bgmVol,
                                onValueChange = { v ->
                                    bgmVol = v
                                    soundManager.setBgmVolume(v)
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyberPrimary,
                                    activeTrackColor = CyberPrimary,
                                    inactiveTrackColor = Color(0xFF333344)
                                )
                            )
                        }

                        // SFX Volume Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "💥 SFX Volume (Footsteps & Combat Hits)",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "${(sfxVol * 100).toInt()}%",
                                    color = CyberSecondary,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Slider(
                                value = sfxVol,
                                onValueChange = { v ->
                                    sfxVol = v
                                    soundManager.setSfxVolume(v)
                                },
                                valueRange = 0f..1f,
                                colors = SliderDefaults.colors(
                                    thumbColor = CyberPrimary,
                                    activeTrackColor = CyberPrimary,
                                    inactiveTrackColor = Color(0xFF333344)
                                )
                            )
                        }
                    }
                }

                // 1. Weather Particle Intensity Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF181824))
                        .border(1.dp, Color(0xFF2C2C40), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🌧️ WEATHER PARTICLE INTENSITY",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = if (weatherIntensity <= 0f) "DISABLED (0%)" else "${(weatherIntensity * 100).toInt()}%",
                            color = if (weatherIntensity <= 0f) Color.Gray else CyberSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Weather intensity slider in Compose UI layer
                    Slider(
                        value = weatherIntensity,
                        onValueChange = onWeatherIntensityChange,
                        valueRange = 0f..2f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = CyberPrimary,
                            activeTrackColor = CyberPrimary,
                            inactiveTrackColor = Color(0xFF333344)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weather_intensity_slider")
                    )

                    // Quick Preset Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val presets = listOf(
                            "OFF" to 0f,
                            "50%" to 0.5f,
                            "100%" to 1.0f,
                            "150%" to 1.5f,
                            "MAX (200%)" to 2.0f
                        )
                        presets.forEach { (label, valFloat) ->
                            val isSelected = Math.abs(weatherIntensity - valFloat) < 0.05f
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isSelected) CyberPrimary else Color(0xFF222233))
                                    .border(1.dp, if (isSelected) CyberPrimary else Color(0xFF444455), RoundedCornerShape(4.dp))
                                    .clickable { onWeatherIntensityChange(valFloat) }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.Black else Color.White,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                // 2. Palette Selection
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF181824))
                        .border(1.dp, Color(0xFF2C2C40), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "🎨 COLOR PALETTE MODE",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GbcPaletteMode.values().toList().chunked(2).forEach { rowModes ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowModes.forEach { mode ->
                                    val isSelected = gbcPalette == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (isSelected) mode.dark else Color(0xFF121F17))
                                            .border(1.dp, if (isSelected) mode.light else Color(0xFF224430), RoundedCornerShape(6.dp))
                                            .clickable { onPaletteChange(mode) }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.displayName,
                                            color = if (isSelected) mode.light else Color(0xFF80C098),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = FontFamily.Monospace,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Camera FOV & Post-Processing Effects
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF181824))
                        .border(1.dp, Color(0xFF2C2C40), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📺 RENDERER & CAMERA SETTINGS",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    // 3x FOV
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔍 Expanded 3X FOV Mode",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Switch(
                            checked = is3xFovMode,
                            onCheckedChange = onFovToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CyberPrimary,
                                checkedTrackColor = CyberPrimary.copy(alpha = 0.4f)
                            )
                        )
                    }

                    // LCD Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📱 LCD Matrix Grid Overlay",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Switch(
                            checked = showLcdMatrix,
                            onCheckedChange = onLcdMatrixToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CyberPrimary,
                                checkedTrackColor = CyberPrimary.copy(alpha = 0.4f)
                            )
                        )
                    }

                    // CRT Shader
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ CRT Scanline Shader",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Switch(
                            checked = showCrtShader,
                            onCheckedChange = onCrtShaderToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CyberPrimary,
                                checkedTrackColor = CyberPrimary.copy(alpha = 0.4f)
                            )
                        )
                    }

                    // CRT Flicker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📺 CRT Atmospheric Flicker",
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Switch(
                            checked = showCrtFlicker,
                            onCheckedChange = onCrtFlickerToggle,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CyberPrimary,
                                checkedTrackColor = CyberPrimary.copy(alpha = 0.4f)
                            )
                        )
                    }
                }

                // Apply / Close Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(CyberPrimary)
                        .clickable { onDismiss() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "APPLY & CLOSE [✓]",
                        color = Color.Black,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun ManualSection(title: String, content: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.4f))
            .border(0.8.dp, CyberPrimary.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
            .padding(8.dp)
    ) {
        Text(text = title, color = CyberPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = content, color = Color.White.copy(alpha = 0.8f), fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, lineHeight = 11.sp)
    }
}
