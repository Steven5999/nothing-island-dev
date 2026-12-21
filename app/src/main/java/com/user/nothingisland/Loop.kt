package com.user.nothingisland

import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Animation en boucle économe : une image toutes les [frameMs] ms (au lieu de chaque rafraîchissement
 * de l'écran), et arrêt complet quand l'écran est éteint.
 */
class Loop(private val periodMs: Long, private val frameMs: Long = 50L, private val onFrame: (Float) -> Unit) : Runnable {
    private var t0 = 0L
    private var running = false

    fun start() {
        if (running) return
        running = true
        t0 = SystemClock.uptimeMillis()
        active += this
        if (!paused) h.post(this)
    }

    fun stop() {
        running = false
        active -= this
        h.removeCallbacks(this)
    }

    override fun run() {
        if (!running || paused) return
        onFrame((SystemClock.uptimeMillis() - t0) % periodMs / periodMs.toFloat())
        h.postDelayed(this, if (saving) frameMs * 2 else frameMs)
    }

    companion object {
        private val h = Handler(Looper.getMainLooper())
        private val active = HashSet<Loop>()
        var saving = false // économiseur de batterie : deux fois moins d'images
        var paused = false
            set(v) {
                if (field == v) return
                field = v
                active.forEach { h.removeCallbacks(it); if (!v) h.post(it) }
            }
    }
}
