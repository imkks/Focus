package com.focus.app.core.media

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.focus.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline SoundPool + Vibrator sound-effects & tactile haptics engine using verified
 * Regain audio assets and sound_manifest.json vibration timings.
 */
@Singleton
class FocusSoundEffectsManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: SharedPreferences,
) {
    private val soundPool: SoundPool by lazy {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
    }

    private val loadedIds = mutableMapOf<Int, Int>()

    private fun isSfxEnabled(): Boolean {
        return prefs.getBoolean("focus_sfx_enabled", true)
    }

    private fun playRaw(rawResId: Int, volume: Float = 0.85f) {
        if (!isSfxEnabled()) return
        runCatching {
            val soundId = loadedIds.getOrPut(rawResId) {
                soundPool.load(context, rawResId, 1)
            }
            val streamId = soundPool.play(soundId, volume, volume, 1, 0, 1.0f)
            if (streamId == 0) {
                // Async load may still be finishing on first play; use setOnLoadCompleteListener once
                soundPool.setOnLoadCompleteListener { sp, sampleId, status ->
                    if (status == 0 && sampleId == soundId) {
                        sp.play(sampleId, volume, volume, 1, 0, 1.0f)
                    }
                }
            }
        }
    }

    fun playSessionStart() {
        playRaw(R.raw.focus_session_start)
        vibratePulse(longArrayOf(0L, 18L, 45L, 28L))
    }

    fun playSessionEnd() {
        playRaw(R.raw.focus_timer_end)
        vibratePulse(longArrayOf(0L, 25L, 50L, 45L, 50L, 80L))
    }

    fun playBreakStart() {
        playRaw(R.raw.focus_break_start)
        vibratePulse(longArrayOf(0L, 22L))
    }

    fun playScheduleAlarm() {
        playRaw(R.raw.focus_schedule_start_sound, volume = 1.0f)
        vibratePulse(longArrayOf(0L, 120L, 90L, 160L))
    }

    fun playStreakMilestone(streakDays: Int = 1) {
        val raw = if (streakDays >= 7) {
            R.raw.study_streak_sfx_kinetic_1_d7
        } else {
            R.raw.study_streak_sfx_kinetic_1_d1
        }
        playRaw(raw)
        // Kinetic waveform aligned with sound_manifest.json
        vibratePulse(longArrayOf(0L, 12L, 65L, 12L, 65L, 12L, 65L, 160L))
    }

    fun playFreezeAtRisk() {
        playRaw(R.raw.study_streak_sfx_freeze_at_risk)
        vibratePulse(longArrayOf(0L, 20L, 220L, 14L))
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse(timingsMs: LongArray) {
        if (!isSfxEnabled()) return
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createWaveform(timingsMs, -1))
            } else {
                vibrator.vibrate(timingsMs, -1)
            }
        }
    }
}
