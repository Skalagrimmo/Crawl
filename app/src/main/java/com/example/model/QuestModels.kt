package com.example.model

import com.squareup.moshi.JsonClass

enum class QuestType(val displayName: String, val badgeColorHex: Long) {
    MAIN_OP("MAIN OPERATIVE", 0xFF00FFCC),
    BOUNTY("SECTOR BOUNTY", 0xFFFF3366),
    HACKING("DATA HARVEST", 0xFF3399FF),
    RECON("MAP RECON", 0xFFFFCC00),
    SURVIVAL("TACTICAL SURVIVAL", 0xFF9933FF)
}

enum class QuestStatus {
    ACTIVE,
    COMPLETED,
    CLAIMED
}

@JsonClass(generateAdapter = true)
data class Quest(
    val id: String,
    val title: String,
    val description: String,
    val questType: QuestType,
    val status: QuestStatus = QuestStatus.ACTIVE,
    val currentProgress: Int = 0,
    val targetProgress: Int = 1,
    val targetFloor: Int = 1,
    val rewardCredits: Int = 100,
    val rewardExp: Int = 50,
    val rewardItem: String? = null,
    val isMainStory: Boolean = false
) {
    val isComplete: Boolean
        get() = currentProgress >= targetProgress

    val progressRatio: Float
        get() = if (targetProgress > 0) (currentProgress.toFloat() / targetProgress.toFloat()).coerceIn(0f, 1f) else 1f
}

@JsonClass(generateAdapter = true)
data class QuestLogState(
    val activeQuests: List<Quest> = emptyList(),
    val completedQuests: List<Quest> = emptyList(),
    val totalCompletedCount: Int = 0,
    val currentChapterTitle: String = "CHAPTER I: NEON DESOLATION"
) {
    val unclaimedCount: Int
        get() = activeQuests.count { it.status == QuestStatus.COMPLETED }

    val primaryActiveQuest: Quest?
        get() = activeQuests.firstOrNull { it.isMainStory && it.status == QuestStatus.ACTIVE }
            ?: activeQuests.firstOrNull { it.status == QuestStatus.ACTIVE }
}

data class QuestReward(
    val credits: Int,
    val exp: Int,
    val item: String? = null
)
