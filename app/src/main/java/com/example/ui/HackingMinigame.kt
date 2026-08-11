package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Data model for security door hacking challenges.
 */
data class HackingChallenge(
    val nodeName: String = "GATE-0x89 DECRYPTOR",
    val securityLevel: Int = 1,
    val targetSequence: List<String>,
    val commandPool: List<String>,
    val maxAttempts: Int = 4,
    val timeLimitSeconds: Int = 40
)

/**
 * State representing active minigame session.
 */
class HackingMinigameEngine(
    val challenge: HackingChallenge = generateRandomChallenge(securityLevel = 2)
) {
    var userSequence by mutableStateOf<List<String>>(emptyList())
        private set

    var attemptsLeft by mutableIntStateOf(challenge.maxAttempts)
        private set

    var remainingTime by mutableIntStateOf(challenge.timeLimitSeconds)
        private set

    var isHacked by mutableStateOf(false)
        private set

    var isLockedOut by mutableStateOf(false)
        private set

    var terminalLogs by mutableStateOf<List<String>>(
        listOf("SYS_INIT: SECURITY DOOR NODE ENGAGED", "MATCH COMMAND SEQUENCE TO BYPASS CIPHER")
    )
        private set

    fun addCommand(cmd: String) {
        if (isHacked || isLockedOut) return

        if (userSequence.size < challenge.targetSequence.size) {
            val updated = userSequence + cmd
            userSequence = updated

            // Check if full sequence reached
            if (updated.size == challenge.targetSequence.size) {
                verifySequence()
            }
        }
    }

    fun removeLastCommand() {
        if (isHacked || isLockedOut || userSequence.isEmpty()) return
        userSequence = userSequence.dropLast(1)
    }

    fun resetSequence() {
        if (isHacked || isLockedOut) return
        userSequence = emptyList()
    }

    fun tickTimer() {
        if (isHacked || isLockedOut) return
        if (remainingTime > 0) {
            remainingTime -= 1
            if (remainingTime == 0) {
                isLockedOut = true
                addLog("CRITICAL ERROR: SECURITY TIMEOUT! LOCKDOWN TRIGGERED.")
            }
        }
    }

    private fun verifySequence() {
        if (userSequence == challenge.targetSequence) {
            isHacked = true
            addLog("SUCCESS: CIPHER BYPASSED! ACCESS GRANTED TO SECURITY DOOR.")
        } else {
            attemptsLeft -= 1
            val matches = userSequence.zip(challenge.targetSequence).count { it.first == it.second }
            addLog("DENIED: INVALID COMMAND PATTERN ($matches/${challenge.targetSequence.size} MATCHES)")

            if (attemptsLeft <= 0) {
                isLockedOut = true
                addLog("CRITICAL: ATTEMPTS EXHAUSTED! TERMINAL LOCKED OUT.")
            } else {
                userSequence = emptyList()
            }
        }
    }

    private fun addLog(msg: String) {
        terminalLogs = (terminalLogs + msg).takeLast(6)
    }

    companion object {
        val ALL_COMMANDS = listOf(
            "SYSCALL", "OVERRIDE", "BUFFER", "BYPASS",
            "DECRYPT", "KERNEL", "INJECT", "VECTOR",
            "STACK_CLR", "FLUSH_RAM", "SPOOF_ID", "MEM_DUMP",
            "0x7F_NOP", "DAEMON", "SIGNAL", "PROXY"
        )

        fun generateRandomChallenge(securityLevel: Int = 1): HackingChallenge {
            val seqLength = (2 + securityLevel).coerceIn(3, 6)
            val poolSize = (seqLength * 2 + 2).coerceIn(8, 16)
            val selectedPool = ALL_COMMANDS.shuffled(Random).take(poolSize)
            val target = (1..seqLength).map { selectedPool.random(Random) }

            return HackingChallenge(
                nodeName = "SEC-DOOR-0x${Random.nextInt(100, 999)}",
                securityLevel = securityLevel,
                targetSequence = target,
                commandPool = selectedPool.shuffled(),
                maxAttempts = (5 - securityLevel).coerceAtLeast(3),
                timeLimitSeconds = (45 - securityLevel * 5).coerceAtLeast(20)
            )
        }
    }
}

/**
 * Terminal-style pattern matching minigame overlay.
 */
@Composable
fun HackingMinigameOverlay(
    securityLevel: Int = 2,
    onSuccess: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val engine = remember(securityLevel) {
        HackingMinigameEngine(HackingMinigameEngine.generateRandomChallenge(securityLevel))
    }

    LaunchedEffect(engine.isHacked, engine.isLockedOut) {
        while (!engine.isHacked && !engine.isLockedOut) {
            delay(1000L)
            engine.tickTimer()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Reverse),
        label = "alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CyberBg.copy(alpha = 0.95f))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .border(2.dp, if (engine.isHacked) CyberPrimary else if (engine.isLockedOut) CyberWarning else CyberSecondary, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(containerColor = CyberSurface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "/// MATRIX SECURITY TERMINAL",
                            color = CyberSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = engine.challenge.nodeName,
                            color = CyberPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (engine.remainingTime < 10) CyberWarning.copy(alpha = 0.2f) else CyberDarkMuted)
                            .border(1.dp, if (engine.remainingTime < 10) CyberWarning else CyberSecondary, RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "TIME: ${engine.remainingTime}s",
                            color = if (engine.remainingTime < 10) CyberWarning else CyberPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Divider(color = CyberDarkMuted, thickness = 1.dp)

                // Sequence Buffer Preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CyberGridBg)
                        .border(1.dp, CyberDarkMuted, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "CIPHER PATTERN SEQUENCE (${engine.userSequence.size}/${engine.challenge.targetSequence.size})",
                        color = CyberTertiary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until engine.challenge.targetSequence.size) {
                            val cmd = engine.userSequence.getOrNull(i)
                            Box(
                                modifier = Modifier
                                    .size(width = 80.dp, height = 36.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (cmd != null) CyberPrimary.copy(alpha = 0.15f) else CyberSurface)
                                    .border(
                                        1.dp,
                                        if (cmd != null) CyberPrimary else CyberSecondary.copy(alpha = 0.3f),
                                        RoundedCornerShape(6.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cmd ?: "___",
                                    color = if (cmd != null) CyberPrimary else CyberText.copy(alpha = 0.4f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Attempts & Log Screen
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SECURITY LEVEL: [${engine.challenge.securityLevel}]",
                        color = CyberTertiary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "ATTEMPTS REMAINING: ${engine.attemptsLeft}/${engine.challenge.maxAttempts}",
                        color = if (engine.attemptsLeft <= 1) CyberWarning else CyberPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Console Logs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.dp, CyberDarkMuted, RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    engine.terminalLogs.forEach { log ->
                        Text(
                            text = "> $log",
                            color = if (log.contains("SUCCESS")) CyberPrimary else if (log.contains("DENIED") || log.contains("CRITICAL")) CyberWarning else CyberText,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Command Pool Grid
                if (!engine.isHacked && !engine.isLockedOut) {
                    Text(
                        text = "SELECT COMMAND BUFFER",
                        color = CyberSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(engine.challenge.commandPool) { cmd ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CyberDarkMuted)
                                    .border(1.dp, CyberSecondary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .clickable { engine.addCommand(cmd) }
                                    .testTag("hacking_cmd_${cmd.lowercase()}")
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cmd,
                                    color = CyberText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { engine.removeLastCommand() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hacking_undo_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberDarkMuted),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("UNDO", color = CyberSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }

                        Button(
                            onClick = { engine.resetSequence() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hacking_clear_btn"),
                            colors = ButtonDefaults.buttonColors(containerColor = CyberDarkMuted),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text("CLEAR", color = CyberWarning, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }

                // Outcome Banners
                if (engine.isHacked) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "SECURITY DOOR UNLOCKED!",
                            color = CyberPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("hacking_success_text")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onSuccess,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberPrimary),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hacking_proceed_btn")
                        ) {
                            Text("PROCEED THROUGH DOOR", color = Color.Black, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                } else if (engine.isLockedOut) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "TERMINAL LOCKDOWN ACTIVATED",
                            color = CyberWarning,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.testTag("hacking_failed_text")
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onClose,
                            colors = ButtonDefaults.buttonColors(containerColor = CyberWarning),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hacking_abort_btn")
                        ) {
                            Text("ABORT BYPASS", color = Color.White, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        }
                    }
                } else {
                    TextButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("hacking_cancel_btn")
                    ) {
                        Text("CANCEL TERMINAL SESSION", color = CyberTertiary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}
