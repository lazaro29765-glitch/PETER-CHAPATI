package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Log
import java.util.concurrent.Executors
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
  private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "SoundFeedbackAudioExecutor").apply { isDaemon = true }
  }

  fun playVerifiedBell(context: Context) {
    val appContext = context.applicationContext
    audioExecutor.execute {
      val playedSynthBell = tryPlayTwoToneBellTrack()
      if (!playedSynthBell) {
        tryPlayToneGeneratorFallback(appContext, ToneGenerator.TONE_PROP_ACK)
      }
    }
  }

  fun playQrAlreadyUsedWarning(context: Context) {
    val appContext = context.applicationContext
    audioExecutor.execute {
      val playedSynthWarning = tryPlayAlreadyUsedBuzzTrack()
      if (!playedSynthWarning) {
        tryPlayToneGeneratorFallback(appContext, ToneGenerator.TONE_PROP_NACK)
      }
    }
  }

  private fun tryPlayAlreadyUsedBuzzTrack(): Boolean {
    var track: AudioTrack? = null
    return try {
      val durationSec = 0.46
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val pcm = ShortArray(sampleCount)

      // Distinct low descending double warning alert: A4/A3 (0..150ms) -> pause -> Eb4/Eb3 (200..440ms)
      val pulse1End = (SAMPLE_RATE * 0.15).toInt()
      val pulse2Start = (SAMPLE_RATE * 0.20).toInt()
      val fadeSamples = (SAMPLE_RATE * 0.008).coerceAtLeast(1.0)

      for (i in 0 until sampleCount) {
        val sample = when {
          i < pulse1End -> {
            val t = i.toDouble() / SAMPLE_RATE
            val env = (i / fadeSamples).coerceAtMost(1.0) * exp(-7.5 * t)
            (0.60 * sin(2.0 * PI * 440.0 * t) + 0.40 * sin(2.0 * PI * 220.0 * t)) * env * 0.72
          }
          i >= pulse2Start -> {
            val localIdx = i - pulse2Start
            val t = localIdx.toDouble() / SAMPLE_RATE
            val env = (localIdx / fadeSamples).coerceAtMost(1.0) * exp(-6.5 * t)
            (0.60 * sin(2.0 * PI * 311.13 * t) + 0.40 * sin(2.0 * PI * 155.56 * t)) * env * 0.76
          }
          else -> 0.0
        }
        pcm[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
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
      Thread.sleep(490L)
      true
    } catch (t: Throwable) {
      Log.d(TAG, "AudioTrack warning unavailable, trying fallback: ${t.message}")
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

  private fun tryPlayTwoToneBellTrack(): Boolean {
    var track: AudioTrack? = null
    return try {
      val durationSec = 0.52
      val sampleCount = (SAMPLE_RATE * durationSec).toInt()
      val pcm = ShortArray(sampleCount)

      // Smooth, uplifting 3-chime verification bell: E5 (0ms) -> G#5 (110ms) -> B5 (220ms)
      val chime2Start = (SAMPLE_RATE * 0.11).toInt()
      val chime3Start = (SAMPLE_RATE * 0.22).toInt()
      val fadeSamples = (SAMPLE_RATE * 0.008).coerceAtLeast(1.0)
      for (i in 0 until sampleCount) {
        val t1 = i.toDouble() / SAMPLE_RATE
        val env1 = (i / fadeSamples).coerceAtMost(1.0) * exp(-14.0 * t1)
        val note1 = (0.65 * sin(2.0 * PI * 659.25 * t1) + 0.35 * sin(2.0 * PI * 1318.51 * t1)) * env1

        val note2 = if (i >= chime2Start) {
          val localIdx = i - chime2Start
          val t2 = localIdx.toDouble() / SAMPLE_RATE
          val env2 = (localIdx / fadeSamples).coerceAtMost(1.0) * exp(-13.0 * t2)
          (0.65 * sin(2.0 * PI * 830.61 * t2) + 0.35 * sin(2.0 * PI * 1661.22 * t2)) * env2
        } else {
          0.0
        }

        val note3 = if (i >= chime3Start) {
          val localIdx = i - chime3Start
          val t3 = localIdx.toDouble() / SAMPLE_RATE
          val env3 = (localIdx / fadeSamples).coerceAtMost(1.0) * exp(-8.5 * t3)
          (0.68 * sin(2.0 * PI * 987.77 * t3) + 0.32 * sin(2.0 * PI * 1975.53 * t3)) * env3
        } else {
          0.0
        }

        val mixed = ((note1 * 0.45 + note2 * 0.5 + note3 * 0.7) * 0.72).coerceIn(-1.0, 1.0)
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
      Thread.sleep(560L)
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

  private fun tryPlayToneGeneratorFallback(
    context: Context,
    toneType: Int = ToneGenerator.TONE_PROP_ACK
  ) {
    var toneGen: ToneGenerator? = null
    try {
      toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 95)
      toneGen.startTone(toneType, 260)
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
