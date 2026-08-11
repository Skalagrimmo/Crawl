package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.example.viewmodel.GameViewModel

@Composable
fun QuestLogDialogOverlay(
    viewModel: GameViewModel,
    onDismiss: () -> Unit
) {
    val questState by viewModel.questState.collectAsState()
    var selectedTab by remember { mutableStateOf(0) } // 0 = Active, 1 = Completed

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize(0.92f)
                .clip(RoundedCornerShape(12.dp))
                .border(2.dp, Color(0xFF00FFCC), RoundedCornerShape(12.dp))
                .testTag("quest_log_dialog_surface"),
            color = Color(0xFF0A0F0D)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // --- Header Bar ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Assignment,
                                contentDescription = "Quest Log Icon",
                                tint = Color(0xFF00FFCC),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "OPERATIVE MISSION LOG",
                                color = Color(0xFF00FFCC),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            text = questState.currentChapterTitle,
                            color = Color(0xFF80FFAA),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFF1E2D24), RoundedCornerShape(8.dp))
                            .testTag("close_quest_log_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color(0xFF00FFCC)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // --- Tabs ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111E18), RoundedCornerShape(8.dp))
                        .padding(4.dp)
                ) {
                    val activeCount = questState.activeQuests.size
                    val unclaimedCount = questState.unclaimedCount
                    val completedCount = questState.completedQuests.size

                    TabButton(
                        text = "ACTIVE ($activeCount)",
                        badgeCount = unclaimedCount,
                        isSelected = selectedTab == 0,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 },
                        testTag = "quest_tab_active"
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    TabButton(
                        text = "COMPLETED ($completedCount)",
                        badgeCount = 0,
                        isSelected = selectedTab == 1,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 },
                        testTag = "quest_tab_completed"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // --- Content List ---
                val displayQuests = if (selectedTab == 0) {
                    questState.activeQuests
                } else {
                    questState.completedQuests
                }

                if (displayQuests.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (selectedTab == 0) "// NO ACTIVE CONTRACTS ASSIGNED" else "// NO COMPLETED MISSIONS LOGGED YET",
                            color = Color(0xFF4A6B5D),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(displayQuests, key = { it.id }) { quest ->
                            QuestCard(
                                quest = quest,
                                onClaimReward = {
                                    viewModel.claimQuestReward(quest.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabButton(
    text: String,
    badgeCount: Int,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) Color(0xFF00FFCC) else Color.Transparent)
            .clickable { onClick() }
            .padding(vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                color = if (isSelected) Color(0xFF0A0F0D) else Color(0xFF8A9A92),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(Color(0xFFFF3366), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$badgeCount",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestCard(
    quest: Quest,
    onClaimReward: () -> Unit
) {
    val typeColor = Color(quest.questType.badgeColorHex)
    val isUnclaimed = quest.status == QuestStatus.COMPLETED

    val borderColor = when {
        isUnclaimed -> Color(0xFFFFCC00)
        quest.isMainStory -> Color(0xFF00FFCC)
        else -> Color(0xFF1E3A2E)
    }

    val cardBg = when {
        isUnclaimed -> Color(0xFF1E2818)
        else -> Color(0xFF101915)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(8.dp))
            .testTag("quest_card_${quest.id}"),
        colors = CardDefaults.cardColors(containerColor = cardBg)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // --- Top Row: Type Badge + Title ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(typeColor.copy(alpha = 0.2f))
                        .border(1.dp, typeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = quest.questType.displayName,
                        color = typeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                val statusText = when (quest.status) {
                    QuestStatus.ACTIVE -> if (quest.isComplete) "READY" else "IN PROGRESS"
                    QuestStatus.COMPLETED -> "UNCLAIMED REWARD"
                    QuestStatus.CLAIMED -> "RESOLVED"
                }

                val statusColor = when (quest.status) {
                    QuestStatus.ACTIVE -> Color(0xFF80FFAA)
                    QuestStatus.COMPLETED -> Color(0xFFFFCC00)
                    QuestStatus.CLAIMED -> Color(0xFF4A6B5D)
                }

                Text(
                    text = "[$statusText]",
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // --- Quest Title & Description ---
            Text(
                text = quest.title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = quest.description,
                color = Color(0xFFA0B5AC),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp)
            )

            // --- Progress Bar ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LinearProgressIndicator(
                    progress = { quest.progressRatio },
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isUnclaimed) Color(0xFFFFCC00) else typeColor,
                    trackColor = Color(0xFF08120D)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "${quest.currentProgress}/${quest.targetProgress}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // --- Bottom Row: Rewards & Action Button ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rewards Summary
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Reward",
                        tint = Color(0xFFFFCC00),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    val rewardsList = mutableListOf<String>()
                    if (quest.rewardCredits > 0) rewardsList.add("+${quest.rewardCredits} CR")
                    if (quest.rewardExp > 0) rewardsList.add("+${quest.rewardExp} EXP")
                    if (quest.rewardItem != null) rewardsList.add("+1 ${quest.rewardItem}")

                    Text(
                        text = rewardsList.joinToString(" | "),
                        color = Color(0xFFFFCC00),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Claim Button or Status Indicator
                if (quest.status == QuestStatus.COMPLETED) {
                    Button(
                        onClick = onClaimReward,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFFCC00),
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(6.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("claim_quest_btn_${quest.id}")
                    ) {
                        Text(
                            text = "CLAIM REWARD",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}
