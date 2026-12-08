package com.example.util

import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Log

object SoundNotifier {
    /**
     * Plays a distinct noise/notification sound when an alert is triggered.
     */
    fun playAlertSound(context: Context?) {
        try {
            if (context != null) {
                val notificationUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                val ringtone = RingtoneManager.getRingtone(context, notificationUri)
                if (ringtone != null) {
                    ringtone.play()
                    return
                }
            }
        } catch (e: Throwable) {
            Log.w("SoundNotifier", "Ringtone playback error: ${e.message}")
        }

        // Fallback tone generator for emulator / headless environments
        try {
            val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)
            toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
        } catch (e: Throwable) {
            Log.w("SoundNotifier", "ToneGenerator fallback error: ${e.message}")
        }
    }
}
