package com.user.nothingisland

import android.app.Activity
import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Window

/** Fréquence d'images demandée à l'écran pour l'appli et pour l'île (0 = automatique : la plus haute de l'écran). */
object Fps {
    private const val KEY = "fps_hz"

    private fun modes(c: Context): List<Float> {
        val d = c.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
        return d?.supportedModes?.map { it.refreshRate }.orEmpty()
    }

    /** Fréquences réellement proposées par cet écran, arrondies et sans doublon (ex. 60, 90, 120). */
    fun available(c: Context): List<Int> = modes(c).map { Math.round(it) }.distinct().sorted()

    fun saved(c: Context): Int = Prefs.int(c, KEY, 0)
    fun save(c: Context, hz: Int) = Prefs.putInt(c, KEY, hz)

    /** Fréquence à demander au système (le système reste libre de refuser). */
    fun target(c: Context): Float {
        val hz = saved(c)
        val m = modes(c)
        if (hz <= 0) return m.maxOrNull() ?: 0f
        return m.minByOrNull { Math.abs(it - hz) } ?: hz.toFloat()
    }

    fun apply(c: Context, w: Window) {
        val t = target(c)
        if (t > 0f) w.attributes = w.attributes.apply { preferredRefreshRate = t }
    }

    /** Applique le réglage tout de suite à la fenêtre de l'appli et à l'île. */
    fun applyNow(c: Context) {
        var ctx: Context? = c
        while (ctx is android.content.ContextWrapper && ctx !is Activity) ctx = ctx.baseContext
        (ctx as? Activity)?.let { apply(it, it.window) }
        IslandService.overlay?.applyFps()
    }
}
