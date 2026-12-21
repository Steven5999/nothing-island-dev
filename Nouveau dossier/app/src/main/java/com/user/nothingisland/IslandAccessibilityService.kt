package com.user.nothingisland

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat

/**
 * Sert uniquement à obtenir une fenêtre TYPE_ACCESSIBILITY_OVERLAY, qui se dessine AU-DESSUS
 * de la barre d'état (une fenêtre "overlay" classique passe dessous). Aucune donnée n'est lue.
 */
class IslandAccessibilityService : AccessibilityService() {
    companion object { @Volatile var instance: IslandAccessibilityService? = null }

    override fun onServiceConnected() {
        instance = this
        if (!Prefs.bool(this, "service_on", false)) return
        stopService(Intent(this, IslandService::class.java))   // passe de la notification au mode sans notification
        IslandCore.start(this)
        if (Prefs.bool(this, "updated_pending", false)) {
            Prefs.putBool(this, "updated_pending", false)
            Handler(Looper.getMainLooper()).postDelayed({ IslandBus.emit(Signal.Event(IslandEvent.APP_UPDATED)) }, 2500)
        }
    }

    /** Mémorise seulement le nom du paquet au premier plan (pour la visibilité par application). */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        val ov = IslandService.overlay ?: return
        val system = pkg == packageName || pkg == "com.android.systemui" || pkg == "android" ||
            pkg.contains("inputmethod") || pkg.contains("keyboard")
        if (system) ov.refresh() else ov.setForeground(pkg)
    }
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        IslandCore.stop()
        if (Prefs.bool(this, "service_on", false) && Settings.canDrawOverlays(this))
            runCatching { ContextCompat.startForegroundService(this, Intent(this, IslandService::class.java)) }
        return super.onUnbind(intent)
    }
}

fun a11yEnabled(c: Context): Boolean {
    val s = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    return s.contains("${c.packageName}/")
}
