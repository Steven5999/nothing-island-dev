package com.user.nothingisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

class IslandService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watchers: Watchers? = null
    private var myOverlay: IslandOverlay? = null

    companion object {
        @Volatile var running = false
        @Volatile var startGlow = false
        var overlay: IslandOverlay? = null
        @Volatile var instance: IslandService? = null
    }

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("island", "Nothing Island", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "island")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Nothing Island actif")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)

        instance = this
        Prefs.migrate(this)
        buildOverlay(resync = false)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { IslandBus.flow.collect { overlay?.handle(it) } }
        watchers = Watchers(this).also { it.start() }
        running = true
        // Cherche une mise à jour même sans ouvrir l'appli (toutes les 6 h)
        scope.launch {
            while (true) {
                UpdateNotice.check()?.let { UpdateNotice.notify(this@IslandService, it) }
                delay(6 * 60 * 60 * 1000L)
            }
        }
        IslandNotificationListener.instance?.resync()
    }

    /** (Re)crée l'île : par-dessus la barre d'état si l'accessibilité est active, sinon overlay classique. */
    fun buildOverlay(resync: Boolean = true) {
        myOverlay?.detach()
        val ov = IslandOverlay(this, IslandAccessibilityService.instance)
        ov.attach()
        if (startGlow) { startGlow = false; ov.flashGlow() }
        myOverlay = ov
        overlay = ov
        if (resync) IslandNotificationListener.instance?.resync()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra("app_updated", false) == true) {
            scope.launch { delay(2500); IslandBus.emit(Signal.Event(IslandEvent.APP_UPDATED)) }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        instance = null
        watchers?.stop()
        myOverlay?.detach()
        if (overlay === myOverlay) { overlay = null; running = false }
        myOverlay = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
