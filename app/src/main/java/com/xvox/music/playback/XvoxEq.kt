package com.xvox.music.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/* =====================================================================
   XVOX EQ — custom biquad AudioProcessor chain (RBJ cookbook).
   Device-independent parametric EQ: bell / low shelf / high shelf /
   HPF / LPF + preamp + soft-clip safety. Runs on decoder PCM.
   ===================================================================== */

object XvoxEq {
    const val TYPE_BELL = 0
    const val TYPE_LOW_SHELF = 1
    const val TYPE_HIGH_SHELF = 2
    const val TYPE_HPF = 3
    const val TYPE_LPF = 4

    data class Band(
        val freq: Float,
        val gainDb: Float,
        val q: Float,
        val type: Int
    )

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var preampDb: Float = 0f

    @Volatile
    var bands: List<Band> = emptyList()

    @Volatile
    var version: Int = 0
        private set

    fun update(newBands: List<Band>, preamp: Float = preampDb, on: Boolean = enabled) {
        bands = newBands
        preampDb = preamp
        enabled = on
        version++
    }
}

/* ---- file-private DSP helpers ---- */

private class Coefs(val b0: Float, val b1: Float, val b2: Float, val a1: Float, val a2: Float) {
    fun norm(a0: Float): Coefs = Coefs(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
}

private class Biquad(c: Coefs) {
    private val b0 = c.b0
    private val b1 = c.b1
    private val b2 = c.b2
    private val a1 = c.a1
    private val a2 = c.a2
    private val x1 = FloatArray(8)
    private val x2 = FloatArray(8)
    private val y1 = FloatArray(8)
    private val y2 = FloatArray(8)

    fun process(ch: Int, x: Float): Float {
        val y = b0 * x + b1 * x1[ch] + b2 * x2[ch] - a1 * y1[ch] - a2 * y2[ch]
        x2[ch] = x1[ch]; x1[ch] = x
        y2[ch] = y1[ch]; y1[ch] = y
        return y
    }
}

private fun designBand(b: XvoxEq.Band, fs: Float): Coefs? {
    val f = b.freq.coerceIn(10f, fs * 0.45f)
    val w0 = 2f * PI.toFloat() * f / fs
    val cosW = cos(w0)
    val a = 10f.pow(b.gainDb / 40f)
    return when (b.type) {
        XvoxEq.TYPE_BELL -> {
            val alpha = sin(w0) / (2f * b.q.coerceIn(0.05f, 20f))
            Coefs(1f + alpha * a, -2f * cosW, 1f - alpha * a, -2f * cosW, 1f - alpha * a)
                .norm(1f + alpha / a)
        }
        XvoxEq.TYPE_LOW_SHELF -> {
            val alpha = sin(w0) / 2f * sqrt(2f)
            val beta = 2f * sqrt(a) * alpha
            Coefs(
                a * ((a + 1f) - (a - 1f) * cosW + beta),
                2f * a * ((a - 1f) - (a + 1f) * cosW),
                a * ((a + 1f) - (a - 1f) * cosW - beta),
                -2f * ((a - 1f) + (a + 1f) * cosW),
                (a + 1f) + (a - 1f) * cosW - beta
            ).norm((a + 1f) + (a - 1f) * cosW + beta)
        }
        XvoxEq.TYPE_HIGH_SHELF -> {
            val alpha = sin(w0) / 2f * sqrt(2f)
            val beta = 2f * sqrt(a) * alpha
            Coefs(
                a * ((a + 1f) + (a - 1f) * cosW + beta),
                -2f * a * ((a - 1f) + (a + 1f) * cosW),
                a * ((a + 1f) + (a - 1f) * cosW - beta),
                2f * ((a - 1f) - (a + 1f) * cosW),
                (a + 1f) - (a - 1f) * cosW - beta
            ).norm((a + 1f) - (a - 1f) * cosW + beta)
        }
        XvoxEq.TYPE_HPF -> {
            val alpha = sin(w0) / (2f * b.q.coerceIn(0.05f, 20f))
            Coefs((1f + cosW) / 2f, -(1f + cosW), (1f + cosW) / 2f, -2f * cosW, 1f - alpha)
                .norm(1f + alpha)
        }
        XvoxEq.TYPE_LPF -> {
            val alpha = sin(w0) / (2f * b.q.coerceIn(0.05f, 20f))
            Coefs((1f - cosW) / 2f, 1f - cosW, (1f - cosW) / 2f, -2f * cosW, 1f - alpha)
                .norm(1f + alpha)
        }
        else -> null
    }
}

private fun buildChain(fs: Float): Array<Biquad> {
    val out = ArrayList<Biquad>()
    for (b in XvoxEq.bands) {
        val isFilter = b.type == XvoxEq.TYPE_HPF || b.type == XvoxEq.TYPE_LPF
        if (!isFilter && abs(b.gainDb) < 0.01f) continue
        designBand(if (isFilter) b.copy(gainDb = 0f) else b, fs)?.let { out.add(Biquad(it)) }
    }
    return out.toTypedArray()
}

@OptIn(UnstableApi::class)
class XvoxEqProcessor : BaseAudioProcessor() {

    private var chain: Array<Biquad>? = null
    private var builtVersion = -1
    private var builtFs = -1f
    private var channels = 2

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        channels = inputAudioFormat.channelCount
        builtFs = inputAudioFormat.sampleRate.toFloat()
        builtVersion = -1
        return AudioProcessor.AudioFormat(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, enc)
    }

    private fun chainFor(fs: Float): Array<Biquad> {
        val v = XvoxEq.version
        var c = chain
        if (c == null || v != builtVersion || fs != builtFs) {
            c = buildChain(fs)
            chain = c
            builtVersion = v
            builtFs = fs
        }
        return c
    }

    override fun onQueueInput(inputBuffer: ByteBuffer): ByteBuffer {
        val out = inputBuffer
        if (!XvoxEq.enabled) return out
        val fs = builtFs
        if (fs <= 0f) return out
        val chainNow = chainFor(fs)
        val preamp = 10f.pow(XvoxEq.preampDb / 20f)
        val chs = channels

        if (inputBuffer.order() != ByteOrder.LITTLE_ENDIAN) {
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        }

        val encoding = inputAudioFormat.encoding
        if (encoding == C.ENCODING_PCM_FLOAT) {
            val fb = inputBuffer.asFloatBuffer()
            var i = 0
            val n = fb.limit()
            while (i < n) {
                val ch = i % chs
                var v = fb.get(i) * preamp
                for (b in chainNow) v = b.process(ch, v)
                fb.put(i, tanh(v))
                i++
            }
        } else {
            val sb = inputBuffer.asShortBuffer()
            var i = 0
            val n = sb.limit()
            while (i < n) {
                val ch = i % chs
                var v = sb.get(i) / 32768f * preamp
                for (b in chainNow) v = b.process(ch, v)
                val s = (tanh(v) * 32767f).toInt().coerceIn(-32768, 32767)
                sb.put(i, s.toShort())
                i++
            }
        }
        return out
    }
}
