package com.user.nothingisland

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import android.graphics.Color as AColor

/** Raccourcis du menu « appui long ». Un identifiant est soit une action ci-dessous, soit « app:paquet ». */
object Shortcuts {
    const val MAX = 8
    private const val KEY = "shortcuts"

    val actions = linkedMapOf(
        "torch" to "Lampe", "shot" to "Capture", "camera" to "Photo", "lock" to "Verrouiller",
        "notifs" to "Notifs", "quick" to "Réglages", "island" to "Island",
    )

    fun list(c: Context): List<String> =
        Prefs.str(c, KEY)?.split(",")?.filter { it.isNotBlank() } ?: listOf("torch", "shot", "camera", "island")

    fun save(c: Context, l: List<String>) = Prefs.putStr(c, KEY, l.take(MAX).joinToString(","))

    fun label(c: Context, id: String): String = when {
        id == "open" -> "Ouvrir"
        id.startsWith("app:") -> runCatching {
            val pm = c.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(id.removePrefix("app:"), 0)).toString()
        }.getOrDefault("Appli")
        else -> actions[id] ?: id
    }

    /** Lance un raccourci. La capture d'écran est fournie par l'île (qui doit se cacher le temps de la prise). */
    fun run(c: Context, id: String, shot: () -> Unit) {
        fun toast(t: String) = Toast.makeText(c, t, Toast.LENGTH_SHORT).show()
        fun start(i: Intent?) {
            if (i == null || runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure)
                toast("Raccourci indisponible")
        }
        fun global(action: Int) {
            val svc = IslandAccessibilityService.instance
            if (svc == null) toast("Active l'accessibilité d'Island") else svc.performGlobalAction(action)
        }
        when {
            id.startsWith("app:") -> start(c.packageManager.getLaunchIntentForPackage(id.removePrefix("app:")))
            id == "torch" -> toggleTorch(c)
            id == "shot" -> shot()
            id == "camera" -> start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            id == "lock" -> global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            id == "notifs" -> global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            id == "quick" -> global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            id == "island" -> start(c.packageManager.getLaunchIntentForPackage(c.packageName))
        }
    }

    /** L'état actuel de la lampe est donné à l'inscription : on l'inverse puis on se désinscrit. */
    private fun toggleTorch(c: Context) {
        runCatching {
            val cm = c.getSystemService(CameraManager::class.java)
            val cam = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                private var done = false
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (done || cameraId != cam) return
                    done = true
                    cm.unregisterTorchCallback(this)
                    runCatching { cm.setTorchMode(cam, !enabled) }
                }
            }, Handler(Looper.getMainLooper()))
        }
    }

    private val grids = mapOf(
        "torch" to listOf("rrrrrrr..", ".#####...", ".#####...", "..###....", "..#r#....", "..#r#....", "..###....", "..###....", "........."),
        "shot" to listOf("###...###", "#.......#", "#.......#", ".........", "....r....", ".........", "#.......#", "#.......#", "###...###"),
        "camera" to listOf(".........", "...###...", "#########", "#.......#", "#..rrr..#", "#..rrr..#", "#.......#", "#########", "........."),
        "lock" to listOf("...###...", "..#...#..", "..#...#..", ".#######.", ".##.r.##.", ".##.r.##.", ".#######.", ".#######.", "........."),
        "notifs" to listOf("....#....", "...###...", "..#...#..", "..#...#..", "..#...#..", ".#.....#.", "#########", ".........", "....r...."),
        "quick" to listOf(".........", "##rr#####", "##rr#####", ".........", ".........", "#####rr##", "#####rr##", ".........", "........."),
        "island" to listOf(".........", ".........", ".#######.", "####.####", "###.r.###", "####.####", ".#######.", ".........", "........."),
        "open" to listOf(".........", "...rrrrr.", "......rr.", ".....r.r.", "#...r..r.", "#..r.....", "#.......#", "#.......#", "#########"),
    )

    private val cache = HashMap<String, Bitmap>()

    /** Icône en points (jamais de logo réel) : grille de l'action, icône maison de la messagerie, ou initiale de l'appli. */
    fun icon(c: Context, id: String, px: Int): Bitmap = cache.getOrPut("$id@$px") {
        val pkg = id.removePrefix("app:")
        if (id.startsWith("app:") && pkg in CompatApps.pkgs) return@getOrPut AppIcons.bitmap(pkg, px)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rows = grids[id]
        if (rows != null) {
            val cell = px / 9f
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch ->
                    if (ch != '.') {
                        p.color = if (ch == 'r') 0xFFD71921.toInt() else AColor.WHITE
                        cv.drawCircle(x * cell + cell / 2, y * cell + cell / 2, cell * 0.42f, p)
                    }
                }
            }
        } else {
            p.typeface = Fonts.dot(c); p.color = AColor.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = px * 0.9f
            cv.drawText(label(c, id).take(1).uppercase(), px / 2f, px / 2f - (p.ascent() + p.descent()) / 2f, p)
            p.color = 0xFFD71921.toInt()
            cv.drawCircle(px * 0.9f, px * 0.85f, px * 0.07f, p)
        }
        bmp
    }
}
