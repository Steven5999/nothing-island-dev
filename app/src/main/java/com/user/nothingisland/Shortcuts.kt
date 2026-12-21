package com.user.nothingisland

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SmartButton
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath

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

    private const val RED = 0xFFD71921.toInt()

    private val vectors: Map<String, ImageVector> by lazy {
        mapOf(
            "torch" to Icons.Rounded.FlashlightOn, "shot" to Icons.Rounded.Screenshot,
            "camera" to Icons.Rounded.PhotoCamera, "lock" to Icons.Rounded.Lock,
            "notifs" to Icons.Rounded.Notifications, "quick" to Icons.Rounded.Tune,
            "island" to Icons.Rounded.SmartButton, "open" to Icons.AutoMirrored.Rounded.OpenInNew,
        )
    }

    private val cache = HashMap<String, Bitmap>()

    /** Pictogramme rouge de l'action ou de l'appli (sans fond : la tuile est dessinée par le menu). */
    fun icon(c: Context, id: String, px: Int): Bitmap {
        val pkg = id.removePrefix("app:")
        // Pas de cache ici pour les messageries : AppIcons en a un, renouvelé quand il apprend un meilleur logo
        if (id.startsWith("app:") && pkg in CompatApps.pkgs) return AppIcons.bitmap(c, pkg, px, tile = false)
        return cache.getOrPut("$id@$px") {
            vectors[id]?.let { raster(it, px) } ?: appGlyph(c, pkg, px) ?: initial(c, id, px)
        }
    }

    /** Dessine une icône Material (la même famille que celles des réglages) dans une image. */
    private fun raster(v: ImageVector, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(px / v.viewportWidth, px / v.viewportHeight)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RED }
        fun draw(group: VectorGroup) {
            for (node in group) when (node) {
                is VectorGroup -> draw(node)
                is VectorPath -> {
                    val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                    path.fillType = if (node.pathFillType == PathFillType.EvenOdd) Path.FillType.EVEN_ODD else Path.FillType.WINDING
                    cv.drawPath(path, p)
                }
            }
        }
        draw(v.root)
        return bmp
    }

    /** Icône monochrome de l'appli, si elle en fournit une. */
    private fun appGlyph(c: Context, pkg: String, px: Int): Bitmap? {
        val icon = runCatching { c.packageManager.getApplicationIcon(pkg) }.getOrNull() ?: return null
        val (src, box) = AppIcons.monochrome(icon, px) ?: return null
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val k = px.toFloat() / maxOf(box.width(), box.height())
        val w = box.width() * k; val h = box.height() * k
        Canvas(bmp).drawBitmap(src, box, RectF((px - w) / 2f, (px - h) / 2f, (px + w) / 2f, (px + h) / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
        return bmp
    }

    private fun initial(c: Context, id: String, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED; textAlign = Paint.Align.CENTER; textSize = px * 0.95f; typeface = Typeface.DEFAULT_BOLD
        }
        Canvas(bmp).drawText(label(c, id).take(1).uppercase(), px / 2f, px / 2f - (p.ascent() + p.descent()) / 2f, p)
        return bmp
    }
}
