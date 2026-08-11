package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sin

enum class SoundType {
    TERMINAL_CLICK,
    FOOTSTEP,
    COMBAT_HIT,
    ENEMY_DEFEAT,
    HACKING_SUCCESS,
    HACKING_ERROR,
    SHIELD_BLOCK,
    ITEM_LOOT
}

class SoundManager(context: Context) {

    private val sampleRate = 22050
    private val soundPool: SoundPool
    private val soundMap = mutableMapOf<SoundType, Int>()

    private var bgmAudioTrack: AudioTrack? = null
    var isBgmPlaying: Boolean = false
        private set
    var bgmVolume: Float = 0.5f
        private set
    var sfxVolume: Float = 0.8f
        private set

    private val appContext: Context = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        context.applicationContext.createAttributionContext("default")
    } else {
        context.applicationContext
    }

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attributes)
            .build()

        try {
            loadSound(appContext, SoundType.TERMINAL_CLICK, generateTerminalClick())
            loadSound(appContext, SoundType.FOOTSTEP, generateFootstep())
            loadSound(appContext, SoundType.COMBAT_HIT, generateCombatHit())
            loadSound(appContext, SoundType.ENEMY_DEFEAT, generateEnemyDefeat())
            loadSound(appContext, SoundType.HACKING_SUCCESS, generateHackingSuccess())
            loadSound(appContext, SoundType.HACKING_ERROR, generateHackingError())
            loadSound(appContext, SoundType.SHIELD_BLOCK, generateShieldBlock())
            loadSound(appContext, SoundType.ITEM_LOOT, generateItemLoot())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun playSound(type: SoundType) {
        val soundId = soundMap[type] ?: return
        try {
            soundPool.play(soundId, sfxVolume, sfxVolume, 1, 0, 1.0f)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun startBgm() {
        try {
            if (bgmAudioTrack == null) {
                val pcmData = generateIdmChiptuneBgm()
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                val audioFormat = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val track = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    AudioTrack.Builder()
                        .setContext(appContext)
                        .setAudioAttributes(audioAttributes)
                        .setAudioFormat(audioFormat)
                        .setBufferSizeInBytes(pcmData.size)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
                        .build()
                } else if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    AudioTrack.Builder()
                        .setAudioAttributes(audioAttributes)
                        .setAudioFormat(audioFormat)
                        .setBufferSizeInBytes(pcmData.size)
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setSessionId(AudioManager.AUDIO_SESSION_ID_GENERATE)
                        .build()
                } else {
                    AudioTrack(
                        audioAttributes,
                        audioFormat,
                        pcmData.size,
                        AudioTrack.MODE_STATIC,
                        AudioManager.AUDIO_SESSION_ID_GENERATE
                    )
                }
                track.write(pcmData, 0, pcmData.size)
                track.setLoopPoints(0, pcmData.size / 2, -1)
                track.setVolume(bgmVolume)
                bgmAudioTrack = track
            }
            bgmAudioTrack?.play()
            isBgmPlaying = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopBgm() {
        try {
            bgmAudioTrack?.pause()
            isBgmPlaying = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun toggleBgm(): Boolean {
        if (isBgmPlaying) {
            stopBgm()
        } else {
            startBgm()
        }
        return isBgmPlaying
    }

    fun setBgmVolume(volume: Float) {
        bgmVolume = volume.coerceIn(0f, 1f)
        bgmAudioTrack?.setVolume(bgmVolume)
    }

    fun setSfxVolume(volume: Float) {
        sfxVolume = volume.coerceIn(0f, 1f)
    }

    fun release() {
        try {
            bgmAudioTrack?.stop()
            bgmAudioTrack?.release()
            bgmAudioTrack = null
            soundPool.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadSound(context: Context, type: SoundType, pcmData: ByteArray) {
        val wavData = addWavHeader(pcmData, sampleRate, 1, 16)
        val file = File(context.cacheDir, "snd_${type.name}.wav")
        FileOutputStream(file).use { fos ->
            fos.write(wavData)
        }
        val id = soundPool.load(file.absolutePath, 1)
        soundMap[type] = id
    }

    private fun addWavHeader(pcmData: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val buffer = ByteBuffer.allocate(44 + pcmData.size)
        buffer.order(ByteOrder.LITTLE_ENDIAN)

        // RIFF header
        buffer.put("RIFF".toByteArray())
        buffer.putInt(totalDataLen)
        buffer.put("WAVE".toByteArray())

        // fmt chunk
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16) // Subchunk1Size for PCM
        buffer.putShort(1.toShort()) // AudioFormat 1 = PCM
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort((channels * bitsPerSample / 8).toShort()) // BlockAlign
        buffer.putShort(bitsPerSample.toShort())

        // data chunk
        buffer.put("data".toByteArray())
        buffer.putInt(pcmData.size)
        buffer.put(pcmData)

        return buffer.array()
    }

    private fun generateTerminalClick(): ByteArray {
        val durationMs = 25
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)
        val freq = 1400.0

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = exp(-t * 150.0)
            val sample = (sin(2.0 * Math.PI * freq * t) * envelope * 0.4 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateFootstep(): ByteArray {
        val durationMs = 45
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 80.0)
            val thudFreq = 80.0 * (1.0 - (i.toDouble() / numSamples) * 0.5)
            val thud = sin(2.0 * Math.PI * thudFreq * t) * 0.6
            val click = if (t < 0.005) (sin(2.0 * Math.PI * 1800.0 * t) * 0.4) else 0.0
            val noise = (Math.random() * 2.0 - 1.0) * 0.15 * exp(-t * 120.0)
            val sample = ((thud + click + noise) * env * 0.5 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateCombatHit(): ByteArray {
        val durationMs = 120
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / numSamples
            val freq = 320.0 * (1.0 - progress * 0.8)
            val noise = (Math.random() * 2.0 - 1.0) * 0.3
            val tone = sin(2.0 * Math.PI * freq * t) * 0.7
            val envelope = exp(-t * 30.0)
            val sample = ((tone + noise) * envelope * 0.7 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateEnemyDefeat(): ByteArray {
        val durationMs = 350
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / numSamples
            val env = exp(-t * 7.0)
            val sweepFreq = 600.0 * (1.0 - progress) * (1.0 - progress) + 60.0
            val square = if (sin(2.0 * Math.PI * sweepFreq * t) >= 0) 0.5 else -0.5
            val noise = (Math.random() * 2.0 - 1.0) * 0.5 * (1.0 - progress * 0.7)
            val sample = ((square + noise) * env * 0.6 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateHackingSuccess(): ByteArray {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50)
        val noteDur = 40
        val totalMs = notes.size * noteDur
        val numSamples = sampleRate * totalMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val noteIdx = (i * notes.size / numSamples).coerceIn(0, notes.size - 1)
            val freq = notes[noteIdx]
            val noteT = (i % (sampleRate * noteDur / 1000)).toDouble() / sampleRate
            val envelope = exp(-noteT * 25.0)
            val sample = (sin(2.0 * Math.PI * freq * t) * envelope * 0.5 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateHackingError(): ByteArray {
        val durationMs = 150
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val freq = if (t < 0.075) 160.0 else 100.0
            val square = if (sin(2.0 * Math.PI * freq * t) >= 0) 0.4 else -0.4
            val envelope = exp(-t * 15.0)
            val sample = (square * envelope * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateShieldBlock(): ByteArray {
        val durationMs = 80
        val numSamples = sampleRate * durationMs / 1000
        val buffer = ByteArray(numSamples * 2)
        val freq = 2200.0

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val envelope = exp(-t * 60.0)
            val sample = (sin(2.0 * Math.PI * freq * t) * envelope * 0.5 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateItemLoot(): ByteArray {
        val notes = listOf(600.0, 1200.0)
        val noteDur = 35
        val totalMs = notes.size * noteDur
        val numSamples = sampleRate * totalMs / 1000
        val buffer = ByteArray(numSamples * 2)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val noteIdx = (i * notes.size / numSamples).coerceIn(0, notes.size - 1)
            val freq = notes[noteIdx]
            val envelope = exp(-t * 30.0)
            val sample = (sin(2.0 * Math.PI * freq * t) * envelope * 0.4 * 32767).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2] = (sample.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((sample.toInt() shr 8) and 0xFF).toByte()
        }
        return buffer
    }

    private fun generateIdmChiptuneBgm(): ByteArray {
        val totalSteps = 64
        val samplesPerStep = (sampleRate * 0.115).toInt() // ~115ms per step (~130 BPM 16th notes)
        val totalSamples = totalSteps * samplesPerStep
        val buffer = ByteArray(totalSamples * 2)

        // C Minor Cyber Scale Frequencies
        val c2 = 65.41; val eb2 = 77.78; val f2 = 87.31; val bb1 = 58.27
        val c4 = 261.63; val eb4 = 311.13; val f4 = 349.23; val g4 = 392.00
        val ab4 = 415.30; val bb4 = 466.16; val c5 = 523.25; val eb5 = 622.25; val f5 = 698.46

        val leadNotes = arrayOf(
            c4, eb4, g4, c5, f4, g4, eb5, c5,
            bb4, g4, eb4, c4, f4, ab4, g4, eb4,
            c4, g4, c5, eb5, f4, bb4, g4, c5,
            eb4, f4, g4, bb4, c5, eb5, c5, g4,
            c4, eb4, g4, c5, f4, g4, eb5, c5,
            bb4, g4, eb4, c4, f4, ab4, g4, eb4,
            c5, bb4, g4, f4, eb4, c4, eb4, g4,
            f4, g4, bb4, c5, eb5, f5, c5, g4
        )

        val bassNotesPerBar = arrayOf(c2, eb2, f2, bb1)

        val kickSteps = setOf(0, 10, 16, 26, 32, 42, 48, 58)
        val snareSteps = setOf(8, 24, 40, 56, 60)
        val hatSteps = setOf(2, 4, 6, 12, 14, 18, 20, 22, 28, 30, 34, 36, 38, 44, 46, 50, 52, 54, 62)

        for (i in 0 until totalSamples) {
            val step = (i / samplesPerStep) % totalSteps
            val stepSample = i % samplesPerStep
            val stepT = stepSample.toDouble() / sampleRate
            val globalT = i.toDouble() / sampleRate

            // 1. Sub Bass
            val barIdx = step / 16
            val bassFreq = bassNotesPerBar[barIdx]
            val bassEnv = exp(-stepT * 18.0)
            val bassSample = (if (sin(2.0 * Math.PI * bassFreq * globalT) >= 0.0) 0.35 else -0.35) * bassEnv

            // 2. Chiptune Lead / Arpeggiator
            val leadFreq = leadNotes[step]
            val leadEnv = exp(-stepT * 22.0)
            val duty = if (step % 2 == 0) 0.5 else 0.25
            val leadPulse = if ((sin(2.0 * Math.PI * leadFreq * globalT) + 1.0) / 2.0 >= duty) 0.25 else -0.25
            val leadSample = leadPulse * leadEnv

            // 3. IDM Drums & Glitch FX
            var drumSample = 0.0

            if (kickSteps.contains(step)) {
                val kickT = stepT
                val kickEnv = exp(-kickT * 35.0)
                val kickFreq = 140.0 * exp(-kickT * 50.0) + 35.0
                drumSample += sin(2.0 * Math.PI * kickFreq * kickT) * kickEnv * 0.45
            }

            if (snareSteps.contains(step)) {
                val snareT = stepT
                val snareEnv = exp(-snareT * 25.0)
                val noise = (Math.random() * 2.0 - 1.0) * 0.35
                val tone = (if (sin(2.0 * Math.PI * 180.0 * snareT) >= 0) 0.15 else -0.15)
                drumSample += (noise + tone) * snareEnv
            }

            if (hatSteps.contains(step)) {
                val hatT = stepT
                val hatEnv = exp(-hatT * 90.0)
                val hatNoise = (Math.random() * 2.0 - 1.0) * 0.18
                drumSample += hatNoise * hatEnv
            }

            if (step % 7 == 3 && stepSample < samplesPerStep / 3) {
                val glitchFreq = 1200.0 + (step * 80)
                drumSample += sin(2.0 * Math.PI * glitchFreq * stepT) * 0.08 * exp(-stepT * 150.0)
            }

            val totalSignal = (bassSample + leadSample + drumSample) * 0.7
            val pcm16 = (totalSignal * 32767.0).toInt().coerceIn(-32768, 32767).toShort()

            buffer[i * 2] = (pcm16.toInt() and 0xFF).toByte()
            buffer[i * 2 + 1] = ((pcm16.toInt() shr 8) and 0xFF).toByte()
        }

        return buffer
    }
}
