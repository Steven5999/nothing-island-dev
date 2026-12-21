package com.user.nothingisland

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * Masque / réaffiche des icônes de la barre d'état (réglage système « icon_blacklist »).
 * Il faut l'autorisation WRITE_SECURE_SETTINGS, donnée une fois par adb.
 */
object StatusBarIcons {
    const val GRANT_CMD = "adb shell pm grant com.user.nothingisland android.permission.WRITE_SECURE_SETTINGS"
    private const val KEY = "icon_blacklist"
    private val HIDDEN = listOf("bluetooth", "headset", "volume", "alarm_clock", "airplane", "nfc", "rotate", "zen", "hotspot")

    fun canWrite(c: Context) = c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    fun isHidden(c: Context): Boolean {
        val cur = Settings.Secure.getString(c.contentResolver, KEY).orEmpty().split(",")
        return HIDDEN.all { it in cur }
    }

    /** Bannières Android (« heads-up ») : coupées, seule Island annonce les notifications. */
    fun popupsHidden(c: Context) = Settings.Global.getInt(c.contentResolver, "heads_up_notifications_enabled", 1) == 0

    fun setPopupsHidden(c: Context, hide: Boolean): Boolean = canWrite(c) &&
        runCatching { Settings.Global.putInt(c.contentResolver, "heads_up_notifications_enabled", if (hide) 0 else 1) }.getOrDefault(false)

    fun set(c: Context, hide: Boolean) {
        if (!canWrite(c)) return
        runCatching {
            val cur = Settings.Secure.getString(c.contentResolver, KEY).orEmpty()
            val list = cur.split(",").filter { it.isNotBlank() }
            val out = if (hide) (list + HIDDEN).distinct() else list.filter { it !in HIDDEN }
            Settings.Secure.putString(c.contentResolver, KEY, out.joinToString(","))
        }
    }
}
