package com.user.nothingisland

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.Color as AColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp

/**
 * Icônes des applications de messagerie : l'icône normale de l'appli installée sur le téléphone,
 * repassée en rouge Nothing (les parties blanches restent blanches).
 * Appli non installée : pastille rouge avec son initiale.
 */
object AppIcons {
    private const val RED = 0xFFD71921.toInt()
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun bitmap(c: Context, pkg: String, px: Int): Bitmap {
        cache["$pkg@$px"]?.let { return it }
        val icon = listOf(pkg, CompatApps.main(pkg)).firstNotNullOfOrNull {
            runCatching { c.packageManager.getApplicationIcon(it) }.getOrNull()
        }
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        // Pas mise en cache : l'appli peut être installée plus tard
        if (icon == null) return bmp.also { letter(cv, pkg, px) }
        icon.setBounds(0, 0, px, px)
        icon.draw(cv)
        tintRed(bmp)
        cache["$pkg@$px"] = bmp
        return bmp
    }

    /** Couleurs et noir deviennent rouges, le blanc reste blanc, avec une transition douce sur les bords. */
    private fun tintRed(bmp: Bitmap) {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val p = px[i]
            if (AColor.alpha(p) == 0) continue
            val white = minOf(AColor.red(p), AColor.green(p), AColor.blue(p)) / 255f
            val k = ((white - 0.45f) / 0.4f).coerceIn(0f, 1f)
            val t = k * k * (3f - 2f * k)
            fun mix(from: Int) = (from + (255 - from) * t).toInt()
            px[i] = AColor.argb(AColor.alpha(p), mix(AColor.red(RED)), mix(AColor.green(RED)), mix(AColor.blue(RED)))
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun letter(cv: Canvas, pkg: String, px: Int) {
        val name = CompatApps.all.firstOrNull { it.pkg == CompatApps.main(pkg) }?.name ?: "?"
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RED }
        cv.drawCircle(px / 2f, px / 2f, px / 2f, p)
        p.color = AColor.WHITE; p.textAlign = Paint.Align.CENTER
        p.textSize = px * 0.55f; p.typeface = Typeface.DEFAULT_BOLD
        cv.drawText(name.take(1), px / 2f, px / 2f - (p.ascent() + p.descent()) / 2f, p)
    }
}

/** Icône d'une appli de messagerie, à utiliser dans l'interface. */
@Composable
fun AppIconImage(pkg: String, size: Dp, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val img = remember(pkg) { AppIcons.bitmap(ctx, pkg, 192).asImageBitmap() }
    Image(img, null, modifier.size(size))
}
