package com.user.nothingisland

import android.content.Context
import android.os.VibrationEffect
import android.os.VibratorManager

/** Vibrations de l'île. Intensité : 0 = aucune, 1 = légère, 2 = moyenne, 3 = forte. */
object Haptics {
    @Volatile private var vib: android.os.Vibrator? = null

    /** group : "open" (ouverture/fermeture), "gesture" (appuis, balayages), "app" (réglages de l'appli). */
    fun pulse(c: Context, group: String) {
        if (!Prefs.bool(c, "haptic_$group", true)) return
        play(c, Prefs.int(c, "haptic_level", 1))
    }

    /** Aperçu de l'intensité choisie (ignore les interrupteurs de groupe). */
    fun preview(c: Context, level: Int) = play(c, level)

    private fun play(c: Context, level: Int) {
        if (level <= 0) return
        val (ms, amp) = when (level) { 1 -> 12L to 60; 2 -> 20L to 130; else -> 32L to 255 }
        runCatching {
            val v = vib ?: c.applicationContext.getSystemService(VibratorManager::class.java).defaultVibrator.also { vib = it }
            v.vibrate(VibrationEffect.createOneShot(ms, amp))
        }
    }
}
