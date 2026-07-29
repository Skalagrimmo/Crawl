package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sin

enum class SoundType {
    TERMINAL_CLICK,
    COMBAT_HIT,
    HACKING_SUCCESS,
    HACKING_ERROR,
    SHIELD_BLOCK,
    ITEM_LOOT
}

class SoundManager(context: Context) {

    private val sampleRate = 22050
    private val soundPool: SoundPool
    private val soundMap = mutableMapOf<SoundType, Int>()

    init {
        val appContext = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            context.applicationContext.createAttributionContext("default")
        } else {
            context.applicationContext
        }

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
            loadSound(appContext, SoundType.COMBAT_HIT, generateCombatHit())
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
        soundPool.play(soundId, 0.8f, 0.8f, 1, 0, 1.0f)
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
}
