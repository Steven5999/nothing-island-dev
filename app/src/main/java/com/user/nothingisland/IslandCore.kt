package com.user.nothingisland

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

/**
 * Fait tourner l'île DANS le service d'accessibilité : aucun service au premier plan,
 * donc aucune notification permanente. Sans accessibilité, on retombe sur IslandService (notification imposée par Android).
 */
object IslandCore {
    private var scope: CoroutineScope? = null
    private var watchers: Watchers? = null
    @Volatile var active = false

    fun start(host: IslandAccessibilityService) {
        if (active) return
        active = true
        val sc = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = sc
        val ov = IslandOverlay(host, host)
        ov.attach()
        IslandService.overlay = ov
        sc.launch(start = CoroutineStart.UNDISPATCHED) { IslandBus.flow.collect { IslandService.overlay?.handle(it) } }
        watchers = Watchers(host).also { it.start() }
        IslandService.running = true
        IslandNotificationListener.instance?.resync()
    }

    fun stop() {
        if (!active) return
        active = false
        watchers?.stop(); watchers = null
        scope?.cancel(); scope = null
        IslandService.overlay?.detach()
        IslandService.overlay = null
        IslandService.running = false
    }
}

object IslandControl {
    /** Démarre l'île : via l'accessibilité si connectée (sans notification), sinon service au premier plan. */
    fun start(ctx: Context) {
        Prefs.putBool(ctx, "service_on", true)
        val a = IslandAccessibilityService.instance
        if (a != null) { IslandCore.start(a); return }
        ContextCompat.startForegroundService(ctx, Intent(ctx, IslandService::class.java))
    }

    fun stop(ctx: Context) {
        Prefs.putBool(ctx, "service_on", false)
        IslandCore.stop()
        ctx.stopService(Intent(ctx, IslandService::class.java))
    }
}
