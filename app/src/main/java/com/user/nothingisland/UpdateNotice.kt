package com.user.nothingisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/** Prévient qu'une nouvelle version est publiée (la recherche et l'installation restent dans Updater). */
object UpdateNotice {
    suspend fun check(): Release? =
        runCatching { Updater.latest()?.takeIf { Updater.isNewer(it.version, BuildConfig.VERSION_NAME) } }.getOrNull()

    /** Une seule notification par version. */
    fun notify(c: Context, r: Release) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (!nm.areNotificationsEnabled() || Prefs.int(c, "update_notified", 0) == r.version.hashCode()) return
        nm.createNotificationChannel(NotificationChannel("updates", "Mises à jour", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(2, Notification.Builder(c, "updates")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Nouvelle version ${r.version}")
            .setContentText("Touche pour mettre à jour Nothing Island")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
        Prefs.putInt(c, "update_notified", r.version.hashCode())
    }
}
