package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Log
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays crisp audio feedback for key staff actions (e.g. verified customer QR scan bell).
 * Safe on headless environments and emulators lacking hardware audio or notification ringtones.
 */
object SoundFeedbackHelper {
  private const val TAG = "SoundFeedbackHelper"
  private const val SAMPLE_RATE = 22050

  fun playVerifiedBell(context: Context) {
    val appContext = context.applicationContext
    Thread(
      {
        val playedSynthBell = tryPlayTwoToneBellTrack()
        if (!playedSynthBell) {
          tryPlayToneGeneratorFallback(appContext)
        }
      },
      "VerifiedBellAudioThread"
    ).apply {
      isDaemon = true
      start()
    }
  }

  private fun tryPlayTwoToneBellTrack(): Boolean {
    var track: AudioTrack? = null
    return try {
      val durationSec = 0.42
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val pcm = ShortArray(sampleCount)

      // Crisp two-chime service bell: chime 1 at 0ms (A5 + E6 harmonic), chime 2 at 140ms (E6 + B6 harmonic)
      val secondStartSample = (SAMPLE_RATE * 0.14).toInt()
      for (i in 0 until sampleCount) {
        val t1 = i.toDouble() / SAMPLE_RATE
        val note1 = if (i < secondStartSample) {
          val env1 = exp(-12.0 * t1)
          (0.65 * sin(2.0 * PI * 880.0 * t1) + 0.35 * sin(2.0 * PI * 1760.0 * t1)) * env1
        } else {
          0.0
        }

        val note2 = if (i >= secondStartSample) {
          val t2 = (i - secondStartSample).toDouble() / SAMPLE_RATE
          val env2 = exp(-9.5 * t2)
          (0.65 * sin(2.0 * PI * 1318.51 * t2) + 0.35 * sin(2.0 * PI * 2637.02 * t2)) * env2
        } else {
          0.0
        }

        val mixed = ((note1 + note2) * 0.65).coerceIn(-1.0, 1.0)
        pcm[i] = (mixed * Short.MAX_VALUE).toInt().toShort()
      }

      val bufferBytes = pcm.size * 2
      track = AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        )
        .setBufferSizeInBytes(bufferBytes)
        .setTransferMode(AudioTrack.MODE_STATIC)
        .build()

      if (track.state != AudioTrack.STATE_INITIALIZED) {
        return false
      }

      track.write(pcm, 0, pcm.size)
      track.play()
      Thread.sleep(460L)
      true
    } catch (t: Throwable) {
      Log.d(TAG, "AudioTrack bell unavailable, trying fallback: ${t.message}")
      false
    } finally {
      try {
        track?.stop()
      } catch (_: Throwable) {
      }
      try {
        track?.release()
      } catch (_: Throwable) {
      }
    }
  }

  private fun tryPlayToneGeneratorFallback(context: Context) {
    var toneGen: ToneGenerator? = null
    try {
      toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
      toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 260)
      Thread.sleep(280L)
    } catch (_: Throwable) {
      try {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        if (uri != null) {
          RingtoneManager.getRingtone(context, uri)?.play()
        }
      } catch (_: Throwable) {
      }
    } finally {
      try {
        toneGen?.release()
      } catch (_: Throwable) {
      }
    }
  }
}
