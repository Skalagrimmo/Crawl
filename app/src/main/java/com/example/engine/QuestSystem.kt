package com.example.engine

import com.example.model.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

class QuestSystem {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val questStateAdapter = moshi.adapter(QuestLogState::class.java)

    private val _questState = MutableStateFlow(createInitialQuestState())
    val questState: StateFlow<QuestLogState> = _questState.asStateFlow()

    private var onLogCallback: ((String) -> Unit)? = null

    fun setLogListener(listener: (String) -> Unit) {
        onLogCallback = listener
    }

    private fun log(message: String) {
        onLogCallback?.invoke(message)
    }

    fun getQuestState(): QuestLogState = _questState.value

    fun reset() { _questState.value = createInitialQuestState() }

    fun restoreState(serializedJson: String?) {
        if (serializedJson.isNull_or_Empty_or_Blank()) return
        try {
            val restored = questStateAdapter.fromJson(serializedJson)
            if (restored != null) {
                _questState.value = restored
                log("QUEST_RESTORE // Mission log loaded from encrypted core (${restored.activeQuests.size} active, ${restored.completedQuests.size} completed).")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun String?.isNull_or_Empty_or_Blank(): Boolean {
        return this == null || this.isEmpty() || this.trim().isEmpty()
    }

    fun serializeState(): String {
        return try {
            questStateAdapter.toJson(_questState.value)
        } catch (e: Exception) {
            ""
        }
    }

    private fun createInitialQuestState(): QuestLogState {
        val mainQuest1 = Quest(
            id = "main_q1",
            title = "CHAPTER I: GRID DESCENT",
            description = "Clear Sector F-1 and locate the central elevator lift console to descend into lower sectors.",
            questType = QuestType.MAIN_OP,
            status = QuestStatus.ACTIVE,
            currentProgress = 0,
            targetProgress = 1,
            targetFloor = 1,
            rewardCredits = 200,
            rewardExp = 120,
            rewardItem = "Nanosuture Medkit",
            isMainStory = true
        )

        val sideQuest1 = Quest(
            id = "side_bounty_1",
            title = "CONTRACT: SENTINEL PURGE",
            description = "Neutralize rogue cybernetic security sentinels patrolling grid corridors.",
            questType = QuestType.BOUNTY,
            status = QuestStatus.ACTIVE,
            currentProgress = 0,
            targetProgress = 3,
            rewardCredits = 150,
            rewardExp = 80,
            rewardItem = null,
            isMainStory = false
        )

        val sideQuest2 = Quest(
            id = "side_hack_1",
            title = "HARVEST: TERMINAL OVERRIDE",
            description = "Bypass locked security doors or consoles using neural hacking software.",
            questType = QuestType.HACKING,
            status = QuestStatus.ACTIVE,
            currentProgress = 0,
            targetProgress = 2,
            rewardCredits = 180,
            rewardExp = 100,
            rewardItem = "Shield Cell",
            isMainStory = false
        )

        return QuestLogState(
            activeQuests = listOf(mainQuest1, sideQuest1, sideQuest2),
            completedQuests = emptyList(),
            totalCompletedCount = 0,
            currentChapterTitle = "CHAPTER I: NEON DESOLATION"
        )
    }

    // --- Quest Progress Triggers ---

    fun onFloorCleared(clearedFloor: Int, zoneName: String) {
        var updatedAny = false
        _questState.update { state ->
            val updatedActive = state.activeQuests.map { quest ->
                if (quest.status == QuestStatus.ACTIVE && quest.questType == QuestType.MAIN_OP) {
                    if (clearedFloor >= quest.targetFloor) {
                        updatedAny = true
                        quest.copy(
                            currentProgress = quest.targetProgress,
                            status = QuestStatus.COMPLETED
                        )
                    } else {
                        val newProgress = quest.currentProgress + 1
                        if (newProgress != quest.currentProgress) updatedAny = true
                        quest.copy(
                            currentProgress = newProgress.coerceAtMost(quest.targetProgress),
                            status = if (newProgress >= quest.targetProgress) QuestStatus.COMPLETED else QuestStatus.ACTIVE
                        )
                    }
                } else quest
            }

            // Update Chapter title based on depth
            val newChapterTitle = when {
                clearedFloor >= 10 -> "CHAPTER IV: CORE ABYSS"
                clearedFloor >= 6 -> "CHAPTER III: MAINFRAME SPIRE"
                clearedFloor >= 3 -> "CHAPTER II: INDUSTRIAL CORE"
                else -> "CHAPTER I: NEON DESOLATION"
            }

            state.copy(
                activeQuests = updatedActive,
                currentChapterTitle = newChapterTitle
            )
        }

        if (updatedAny) {
            log("QUEST_UPDATE // Main Operative sector objective updated for Sector F-$clearedFloor!")
        }

        // Generate next main story mission if needed
        checkAndAdvanceMainStory(clearedFloor)
    }

    fun onEnemyDefeated(enemyName: String, isBoss: Boolean = false) {
        _questState.update { state ->
            var updatedLog = false
            val updatedList = state.activeQuests.map { quest ->
                if (quest.status == QuestStatus.ACTIVE && (quest.questType == QuestType.BOUNTY || quest.questType == QuestType.SURVIVAL)) {
                    val nextProg = quest.currentProgress + 1
                    updatedLog = true
                    val isNowComplete = nextProg >= quest.targetProgress
                    if (isNowComplete) {
                        log("MISSION_COMPLETE // Objective accomplished: [${quest.title}]! Claim reward in Quest Log.")
                    } else {
                        log("MISSION_PROGRESS // [${quest.title}] -> $nextProg/${quest.targetProgress} Hostiles Neutralized.")
                    }
                    quest.copy(
                        currentProgress = nextProg.coerceAtMost(quest.targetProgress),
                        status = if (isNowComplete) QuestStatus.COMPLETED else QuestStatus.ACTIVE
                    )
                } else quest
            }
            state.copy(activeQuests = updatedList)
        }
    }

    fun onDoorHacked() {
        _questState.update { state ->
            val updatedList = state.activeQuests.map { quest ->
                if (quest.status == QuestStatus.ACTIVE && quest.questType == QuestType.HACKING) {
                    val nextProg = quest.currentProgress + 1
                    val isNowComplete = nextProg >= quest.targetProgress
                    if (isNowComplete) {
                        log("MISSION_COMPLETE // Objective accomplished: [${quest.title}]! Claim reward in Quest Log.")
                    } else {
                        log("MISSION_PROGRESS // [${quest.title}] -> $nextProg/${quest.targetProgress} Systems Hacked.")
                    }
                    quest.copy(
                        currentProgress = nextProg.coerceAtMost(quest.targetProgress),
                        status = if (isNowComplete) QuestStatus.COMPLETED else QuestStatus.ACTIVE
                    )
                } else quest
            }
            state.copy(activeQuests = updatedList)
        }
    }

    fun onLootCollected() {
        _questState.update { state ->
            val updatedList = state.activeQuests.map { quest ->
                if (quest.status == QuestStatus.ACTIVE && quest.questType == QuestType.RECON) {
                    val nextProg = quest.currentProgress + 1
                    val isNowComplete = nextProg >= quest.targetProgress
                    if (isNowComplete) {
                        log("MISSION_COMPLETE // Objective accomplished: [${quest.title}]! Claim reward in Quest Log.")
                    } else {
                        log("MISSION_PROGRESS // [${quest.title}] -> $nextProg/${quest.targetProgress} Caches Recovered.")
                    }
                    quest.copy(
                        currentProgress = nextProg.coerceAtMost(quest.targetProgress),
                        status = if (isNowComplete) QuestStatus.COMPLETED else QuestStatus.ACTIVE
                    )
                } else quest
            }
            state.copy(activeQuests = updatedList)
        }
    }

    // --- Claim Reward ---

    fun claimReward(questId: String): QuestReward? {
        var rewardToGrant: QuestReward? = null

        _questState.update { state ->
            val questToClaim = state.activeQuests.firstOrNull { it.id == questId && it.status == QuestStatus.COMPLETED }
            if (questToClaim == null) return@update state

            rewardToGrant = QuestReward(
                credits = questToClaim.rewardCredits,
                exp = questToClaim.rewardExp,
                item = questToClaim.rewardItem
            )

            val claimedQuest = questToClaim.copy(status = QuestStatus.CLAIMED)
            val newActive = state.activeQuests.filter { it.id != questId }
            val newCompleted = state.completedQuests + claimedQuest

            log("REWARD_CLAIMED // Received +${questToClaim.rewardCredits} Credits, +${questToClaim.rewardExp} EXP${if (questToClaim.rewardItem != null) ", +1 ${questToClaim.rewardItem}" else ""} for [${questToClaim.title}]!")

            // Replenish side contract if a side quest was claimed
            val remainingSideQuests = newActive.count { !it.isMainStory }
            val updatedActiveQuests = if (remainingSideQuests < 2) {
                newActive + generateProceduralContract(state.currentChapterTitle, questToClaim.targetFloor + 1)
            } else {
                newActive
            }

            state.copy(
                activeQuests = updatedActiveQuests,
                completedQuests = newCompleted,
                totalCompletedCount = state.totalCompletedCount + 1
            )
        }

        return rewardToGrant
    }

    private fun checkAndAdvanceMainStory(currentFloor: Int) {
        _questState.update { state ->
            val hasActiveMain = state.activeQuests.any { it.isMainStory && it.status != QuestStatus.CLAIMED }
            if (hasActiveMain) return@update state

            val nextTargetFloor = currentFloor + 2
            val nextMainId = "main_story_f$nextTargetFloor"

            val nextMainQuest = Quest(
                id = nextMainId,
                title = when {
                    nextTargetFloor >= 10 -> "FINAL OP: DESTRUCTION OF THE CORE"
                    nextTargetFloor >= 6 -> "MAINFRAME OP: INFILTRATE SPIRE"
                    nextTargetFloor >= 3 -> "CHAPTER II OP: PURGE INDUSTRIAL GRID"
                    else -> "SECTOR OP: DEEP DESCENT"
                },
                description = "Infiltrate and clear down to Sector F-$nextTargetFloor to secure core data nodes.",
                questType = QuestType.MAIN_OP,
                status = QuestStatus.ACTIVE,
                currentProgress = 0,
                targetProgress = nextTargetFloor,
                targetFloor = nextTargetFloor,
                rewardCredits = 300 + nextTargetFloor * 100,
                rewardExp = 200 + nextTargetFloor * 70,
                rewardItem = if (nextTargetFloor % 2 == 0) "Weapon Mod (+15%)" else "Shield Cell",
                isMainStory = true
            )

            log("NEW_MISSION // Primary Operative Mission Assigned: [${nextMainQuest.title}]")
            state.copy(activeQuests = state.activeQuests + nextMainQuest)
        }
    }

    private fun generateProceduralContract(chapterTitle: String, floorLevel: Int): Quest {
        val contractId = "side_proc_${System.currentTimeMillis()}_${Random.nextInt(1000)}"
        val types = listOf(QuestType.BOUNTY, QuestType.HACKING, QuestType.RECON, QuestType.SURVIVAL)
        val selectedType = types[Random.nextInt(types.size)]

        val targetCount = when (selectedType) {
            QuestType.BOUNTY -> 3 + Random.nextInt(4)
            QuestType.HACKING -> 2 + Random.nextInt(2)
            QuestType.RECON -> 3 + Random.nextInt(3)
            QuestType.SURVIVAL -> 4 + Random.nextInt(5)
            else -> 3
        }

        val titles = mapOf(
            QuestType.BOUNTY to listOf("BOUNTY: ELIMINATE ENFORCERS", "BOUNTY: PURGE CYBER DRONES", "BOUNTY: HUNT OVERCLOCK HUNTERS"),
            QuestType.HACKING to listOf("DATA HARVEST: DECRYPT TERMINALS", "DATA HARVEST: BYPASS FIREWALLS", "DATA HARVEST: NEURAL CIPHERS"),
            QuestType.RECON to listOf("RECON: RECOVER STORAGE VAULTS", "RECON: SALVAGE NETWORK DROPS", "RECON: COLLECT TECH SCRAP"),
            QuestType.SURVIVAL to listOf("SURVIVAL: SECTOR CLEARANCE", "SURVIVAL: CORRIDOR LOCKDOWN", "SURVIVAL: RESIST PATROLS")
        )

        val selectedTitle = titles[selectedType]?.let { it[Random.nextInt(it.size)] } ?: "CONTRACT: SECTOR TASK"

        return Quest(
            id = contractId,
            title = selectedTitle,
            description = "Execute tactical objectives in active sector layer to earn corporate bounty credits.",
            questType = selectedType,
            status = QuestStatus.ACTIVE,
            currentProgress = 0,
            targetProgress = targetCount,
            targetFloor = floorLevel,
            rewardCredits = 150 + targetCount * 30 + floorLevel * 20,
            rewardExp = 90 + targetCount * 20 + floorLevel * 15,
            rewardItem = if (Random.nextFloat() > 0.5f) "Nanosuture Medkit" else "Shield Cell",
            isMainStory = false
        )
    }
}
