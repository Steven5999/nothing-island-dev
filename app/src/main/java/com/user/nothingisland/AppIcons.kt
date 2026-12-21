package com.user.nothingisland

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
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
 * Icônes des applications de messagerie, dans le style des réglages : pictogramme plein rouge
 * sur une tuile sombre arrondie. Le pictogramme vient de l'appli installée sur le téléphone
 * (icône monochrome si elle en fournit une, sinon les parties blanches de son icône).
 * Appli non installée : son initiale en rouge sur la même tuile.
 */
object AppIcons {
    private const val RED = 0xFFD71921.toInt()
    private const val TILE = 0xFF1E1E1E.toInt()
    /** Part de la tuile occupée par le pictogramme. */
    private const val GLYPH = 0.6f
    private val cache = HashMap<String, Bitmap>()

    @Synchronized
    fun bitmap(c: Context, pkg: String, px: Int): Bitmap {
        cache["$pkg@$px"]?.let { return it }
        val icon = listOf(pkg, CompatApps.main(pkg)).firstNotNullOfOrNull {
            runCatching { c.packageManager.getApplicationIcon(it) }.getOrNull()
        }
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = TILE }
        cv.drawRoundRect(0f, 0f, px.toFloat(), px.toFloat(), px * 0.3f, px * 0.3f, p)
        val glyph = icon?.let { monochrome(it, px) ?: whiteParts(it, px) }
        if (glyph == null) {
            letter(cv, pkg, px)
            // Pas mise en cache si l'appli est absente : elle peut être installée plus tard
            if (icon == null) return bmp
        } else {
            val (src, box) = glyph
            val k = px * GLYPH / maxOf(box.width(), box.height())
            val w = box.width() * k; val h = box.height() * k
            cv.drawBitmap(src, box, RectF((px - w) / 2f, (px - h) / 2f, (px + w) / 2f, (px + h) / 2f), p)
        }
        cache["$pkg@$px"] = bmp
        return bmp
    }

    /** Icône monochrome fournie par l'appli (Android 13 et plus), peinte en rouge. */
    private fun monochrome(icon: Drawable, px: Int): Pair<Bitmap, Rect>? {
        if (Build.VERSION.SDK_INT < 33) return null
        val mono = (icon as? AdaptiveIconDrawable)?.monochrome?.mutate() ?: return null
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        mono.setTint(RED)
        // Les calques adaptatifs débordent de la zone visible : on les dessine entiers, puis on recadre
        mono.setBounds(0, 0, px, px)
        mono.draw(Canvas(bmp))
        return trim(bmp)
    }

    /**
     * Sans icône monochrome : les parties blanches de l'icône (bulle, téléphone, fantôme, appareil photo)
     * deviennent le pictogramme. Si l'icône a un fond blanc, ce sont les parties colorées.
     */
    private fun whiteParts(icon: Drawable, px: Int): Pair<Bitmap, Rect>? {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, px, px)
        icon.draw(Canvas(bmp))
        val src = IntArray(px * px)
        bmp.getPixels(src, 0, px, 0, 0, px, px)
        fun white(p: Int): Float {
            val k = ((minOf(AColor.red(p), AColor.green(p), AColor.blue(p)) / 255f - 0.6f) / 0.3f).coerceIn(0f, 1f)
            return k * k * (3f - 2f * k)
        }
        var seen = 0; var light = 0f
        for (p in src) if (AColor.alpha(p) > 128) { seen++; light += white(p) }
        if (seen == 0) return null
        val whiteBackground = light / seen > 0.55f
        for (i in src.indices) {
            val w = white(src[i])
            val a = (AColor.alpha(src[i]) * if (whiteBackground) 1f - w else w).toInt()
            src[i] = (a shl 24) or (RED and 0x00FFFFFF)
        }
        bmp.setPixels(src, 0, px, 0, 0, px, px)
        return trim(bmp)
    }

    /** Rectangle réellement dessiné, pour que tous les pictogrammes aient la même taille. */
    private fun trim(bmp: Bitmap): Pair<Bitmap, Rect>? {
        val w = bmp.width; val h = bmp.height
        val a = IntArray(w * h)
        bmp.getPixels(a, 0, w, 0, 0, w, h)
        val box = Rect(w, h, 0, 0)
        for (y in 0 until h) for (x in 0 until w) if (AColor.alpha(a[y * w + x]) > 40) {
            box.left = minOf(box.left, x); box.top = minOf(box.top, y)
            box.right = maxOf(box.right, x + 1); box.bottom = maxOf(box.bottom, y + 1)
        }
        // Presque rien à montrer : on préfère l'initiale
        return if (box.width() < w / 8 || box.height() < h / 8) null else bmp to box
    }

    private fun letter(cv: Canvas, pkg: String, px: Int) {
        val name = CompatApps.all.firstOrNull { it.pkg == CompatApps.main(pkg) }?.name ?: "?"
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RED; textAlign = Paint.Align.CENTER; textSize = px * 0.55f; typeface = Typeface.DEFAULT_BOLD
        }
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
