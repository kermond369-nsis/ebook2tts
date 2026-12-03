package com.kermond.ebook2tts.engine

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 在线语速：客户端时域伸缩（变速不变调）。
 */
@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
class PcmSpeedStretcher(private val speed: Float) {

    private val processor = SonicAudioProcessor()
    private var inputBuf: ByteBuffer? = null
    private var configured = false
    private var dead = false

    fun process(pcm: ByteArray, sampleRate: Int, channels: Int = 1): ByteArray {
        if (dead || pcm.isEmpty() || isNoop(speed)) return pcm
        return try {
            ensureConfigured(sampleRate, channels)
            val existing = inputBuf
            val input = if (existing != null && existing.capacity() >= pcm.size) {
                existing.clear()
                existing
            } else {
                ByteBuffer.allocateDirect(pcm.size).order(ByteOrder.nativeOrder()).also { inputBuf = it }
            }
            input.put(pcm).flip()
            processor.queueInput(input)
            drain()
        } catch (t: Throwable) {
            dead = true
            RuntimeLog.w(TAG, "stretch failed, passthrough: ${t.javaClass.simpleName}: ${t.message}")
            pcm
        }
    }

    fun end(): ByteArray {
        if (dead || isNoop(speed) || !configured) return ByteArray(0)
        return try {
            processor.queueEndOfStream()
            val out = drain()
            configured = false
            out
        } catch (t: Throwable) {
            dead = true
            configured = false
            RuntimeLog.w(TAG, "stretch end failed: ${t.javaClass.simpleName}: ${t.message}")
            ByteArray(0)
        }
    }

    private fun ensureConfigured(sampleRate: Int, channels: Int) {
        if (configured) return
        processor.setSpeed(speed)
        processor.setOutputSampleRateHz(SonicAudioProcessor.SAMPLE_RATE_NO_CHANGE)
        processor.configure(AudioProcessor.AudioFormat(sampleRate, channels, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        configured = true
    }

    private fun drain(): ByteArray {
        val out = processor.getOutput()
        if (out.remaining() <= 0) return ByteArray(0)
        val bytes = ByteArray(out.remaining())
        out.get(bytes)
        return bytes
    }

    companion object {
        private const val TAG = "PcmSpeed"

        fun isNoop(speed: Float): Boolean = kotlin.math.abs(speed - 1f) < 0.001f

        fun durationRatio(speed: Float): Float = 1f / speed.coerceAtLeast(0.01f)
    }
}
