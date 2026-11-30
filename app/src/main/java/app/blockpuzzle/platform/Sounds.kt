package app.blockpuzzle.platform

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The one sound of the game, made in code so there are no sound files: a soft click for every
 * accepted tap. A sound that cannot play is skipped.
 */
class Sounds {

    private val click by lazy { track(clickSamples()) }

    fun click() {
        val track = click ?: return
        try {
            // A static track stays "playing" at its end; rewind it before each use.
            track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: Exception) {
            Log.w(TAG, "Sound skipped: $e")
        }
    }

    fun release() {
        try {
            click?.release()
        } catch (_: Exception) {
        }
    }

    private fun track(samples: ShortArray): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
            .also { it.write(samples, 0, samples.size) }
    } catch (e: Exception) {
        Log.w(TAG, "Sound unavailable: $e")
        null
    }

    private companion object {
        const val TAG = "Sounds"
        const val RATE = 44_100

        /** A soft, low "tock", 45 ms long. */
        fun clickSamples(): ShortArray = ShortArray((0.045 * RATE).toInt()) { i ->
            val t = i.toDouble() / RATE
            val wave = 0.35 * sin(2 * PI * 520 * t) * exp(-t * 90) * min(1.0, t * 800)
            (wave.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
