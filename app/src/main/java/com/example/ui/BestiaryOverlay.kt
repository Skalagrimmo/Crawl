package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun BestiaryDialogOverlay(
    onDismiss: () -> Unit
) {
    val bestiaryState by BestiaryManager.bestiaryState.collectAsState()
    val allEntries = remember(bestiaryState) { bestiaryState.entries.values.toList() }
    var selectedEntryId by remember(allEntries) {
        mutableStateOf(allEntries.firstOrNull { it.isDiscovered }?.id ?: allEntries.firstOrNull()?.id ?: "")
    }

    val selectedEntry = remember(selectedEntryId, bestiaryState) {
        bestiaryState.entries[selectedEntryId]
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, Color(0xFF00FFCC), RoundedCornerShape(12.dp))
                .testTag("bestiary_dialog_surface"),
            color = Color(0xFF0B120E)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "DATABASE // HOSTILE THREAT BESTIARY",
                            color = Color(0xFF00FFCC),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "TACTICAL THREAT ANALYSIS & DROP TABLES",
                            color = Color(0xFF00FFCC).copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    // Progress Pill
                    Surface(
                        color = Color(0xFF162B21),
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${bestiaryState.totalDiscoveredCount}/${bestiaryState.totalTypesCount} DISCOVERED (${bestiaryState.discoveryPercentage.toInt()}%)",
                            color = Color(0xFF00FF00),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Divider(color = Color(0xFF00FFCC).copy(alpha = 0.3f), thickness = 1.dp)

                Spacer(modifier = Modifier.height(12.dp))

                // Split Layout: Left List, Right Detail View
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Left Column: Enemy List
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.38f)
                            .fillMaxHeight()
                            .background(Color(0xFF060B08), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF00FFCC).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(allEntries) { entry ->
                            val isSelected = entry.id == selectedEntryId
                            val bgColor = when {
                                isSelected -> Color(0xFF1A3D2F)
                                entry.isDiscovered -> Color(0xFF0D1E16)
                                else -> Color(0xFF080C0A)
                            }
                            val borderColor = when {
                                isSelected -> Color(0xFF00FFCC)
                                entry.isDiscovered -> Color(0xFF00FFCC).copy(alpha = 0.3f)
                                else -> Color(0xFF333333)
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedEntryId = entry.id }
                                    .testTag("bestiary_item_${entry.id}"),
                                color = bgColor,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (entry.isDiscovered) entry.name else "??? [UNKNOWN TARGET]",
                                            color = if (entry.isDiscovered) Color.White else Color.Gray,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        if (entry.isDiscovered) {
                                            Text(
                                                text = "${entry.category} • ${entry.archetype}",
                                                color = Color(0xFF00FFCC).copy(alpha = 0.7f),
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                    }

                                    if (entry.isDiscovered) {
                                        Text(
                                            text = "x${entry.encounterCount}",
                                            color = Color(0xFF00FF00),
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right Column: Enemy Intel & Drop Table View
                    Box(
                        modifier = Modifier
                            .weight(0.62f)
                            .fillMaxHeight()
                            .background(Color(0xFF060B08), RoundedCornerShape(8.dp))
                            .border(1.dp, Color(0xFF00FFCC).copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                            .padding(12.dp)
                    ) {
                        if (selectedEntry != null && selectedEntry.isDiscovered) {
                            val entry = selectedEntry
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                            ) {
                                // Title and Badges
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.name.uppercase(),
                                        color = Color(0xFF00FFCC),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace
                                    )

                                    val threatColor = when (entry.threatLevel) {
                                        "Low" -> Color(0xFF00FF00)
                                        "Medium" -> Color(0xFFFFCC00)
                                        "High" -> Color(0xFFFF6600)
                                        else -> Color(0xFFFF0055)
                                    }

                                    Surface(
                                        color = threatColor.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, threatColor),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "THREAT: ${entry.threatLevel.uppercase()}",
                                            color = threatColor,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "CATEGORY: ${entry.category.uppercase()} | WEAKNESS: ${entry.weakness.uppercase()}",
                                    color = Color(0xFFFFFF99),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Description Box
                                Surface(
                                    color = Color(0xFF0D1E16),
                                    border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.3f)),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = entry.description,
                                        color = Color(0xFFD0F0E0),
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Stats Section
                                Text(
                                    text = "BASELINE COMBAT TELEMETRY",
                                    color = Color(0xFF00FFCC),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatBox(title = "HP", value = "${entry.stats.baseHp}", color = Color(0xFFFF5555), modifier = Modifier.weight(1f))
                                    StatBox(title = "SHIELD", value = "${entry.stats.baseShield}", color = Color(0xFF0099FF), modifier = Modifier.weight(1f))
                                    StatBox(title = "ATK", value = "${entry.stats.attack}", color = Color(0xFFFF9900), modifier = Modifier.weight(1f))
                                    StatBox(title = "DEF", value = "${entry.stats.defense}", color = Color(0xFF00FF66), modifier = Modifier.weight(1f))
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatBox(title = "EXP REWARD", value = "+${entry.stats.expValue}", color = Color(0xFFCC66FF), modifier = Modifier.weight(1f))
                                    StatBox(title = "CREDITS", value = "+${entry.stats.creditValue}", color = Color(0xFFFFFF00), modifier = Modifier.weight(1f))
                                    StatBox(title = "ENCOUNTERS", value = "${entry.encounterCount}", color = Color.White, modifier = Modifier.weight(1f))
                                    StatBox(title = "DEFEATED", value = "${entry.defeatCount}", color = Color(0xFF00FF00), modifier = Modifier.weight(1f))
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // AI Stance & Tactical Decision Profile Section
                                Text(
                                    text = "AI DECISION MATRIX & STANCE TRIGGERS",
                                    color = Color(0xFF00FFCC),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Surface(
                                    color = Color(0xFF121E18),
                                    border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "DEFAULT STANCE: ${entry.aiProfile.defaultStance.displayName}",
                                                color = Color(entry.aiProfile.defaultStance.colorHex),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = entry.aiProfile.stanceStrategy,
                                            color = Color(0xFFD0F0E0),
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Monospace
                                        )

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = Color(0xFFFF3366).copy(alpha = 0.15f),
                                                border = BorderStroke(1.dp, Color(0xFFFF3366).copy(alpha = 0.5f)),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(6.dp)) {
                                                    Text(
                                                        text = "AGGRESSIVE TRIGGER",
                                                        color = Color(0xFFFF3366),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                    Text(
                                                        text = entry.aiProfile.aggressiveCondition,
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                }
                                            }

                                            Surface(
                                                color = Color(0xFF33CCFF).copy(alpha = 0.15f),
                                                border = BorderStroke(1.dp, Color(0xFF33CCFF).copy(alpha = 0.5f)),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(modifier = Modifier.padding(6.dp)) {
                                                    Text(
                                                        text = "DEFENSIVE TRIGGER",
                                                        color = Color(0xFF33CCFF),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                    Text(
                                                        text = entry.aiProfile.defensiveCondition,
                                                        color = Color.White,
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Drop Table Section
                                Text(
                                    text = "ANALYZED DROP TABLE & RECOVERY RATES",
                                    color = Color(0xFF00FFCC),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    entry.dropTable.forEach { drop ->
                                        Surface(
                                            color = Color(0xFF0F241A),
                                            border = BorderStroke(1.dp, Color(0xFF00FFCC).copy(alpha = 0.25f)),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = drop.displayName,
                                                        color = Color.White,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                    Text(
                                                        text = drop.description,
                                                        color = Color(0xFFA0D0B0),
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Monospace
                                                    )
                                                }

                                                Surface(
                                                    color = Color(0xFF00FFCC).copy(alpha = 0.15f),
                                                    shape = RoundedCornerShape(4.dp)
                                                ) {
                                                    Text(
                                                        text = "${drop.dropRatePercent}% RATE",
                                                        color = Color(0xFF00FFCC),
                                                        fontSize = 11.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Undiscovered / Empty state
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "???",
                                    color = Color.Gray,
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "UNREGISTERED HOSTILE SPECIMEN",
                                    color = Color.Gray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "Encounter this enemy unit in grid combat to extract telemetry, threat level, weaknesses, and drop rates.",
                                    color = Color.DarkGray,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Footer Close Button
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00FFCC)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .testTag("bestiary_close_button")
                ) {
                    Text(
                        text = "CLOSE DATABASE OVERLAY",
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    title: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(4.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = color.copy(alpha = 0.8f),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = value,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
