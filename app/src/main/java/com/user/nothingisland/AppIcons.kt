package com.user.nothingisland

import android.app.Notification
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.PorterDuff
import java.io.File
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

    private fun notifFile(c: Context, pkg: String) = File(c.filesDir, "logo_$pkg.png")

    /**
     * Garde l'icône de notification de l'appli : c'est son logo en silhouette, dessiné par son éditeur,
     * bien plus net que ce qu'on peut extraire de son icône.
     */
    @Synchronized
    fun learn(c: Context, pkg: String, n: Notification) {
        // Les variantes (ex. Threads) ont leur propre logo : on ne retient que celui de l'appli principale
        if (pkg != CompatApps.main(pkg) || notifFile(c, pkg).exists()) return
        // Les notifications permanentes (connexion, envoi…) ont souvent une autre icône que le logo
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 || n.category != Notification.CATEGORY_MESSAGE) return
        runCatching {
            val d = n.smallIcon?.loadDrawable(c) ?: return
            val bmp = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, 192, 192)
            d.draw(Canvas(bmp))
            notifFile(c, pkg).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            cache.keys.removeAll { it.startsWith("$pkg@") }
        }
    }

    /** Gardent leur vraie icône (forme et dessin), repassée en rouge et blanc. */
    private val twoTone = setOf("org.telegram.messenger", "org.thoughtcrime.securesms")

    private fun redAndWhite(icon: Drawable, px: Int): Pair<Bitmap, Rect>? {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, px, px)
        icon.draw(Canvas(bmp))
        val src = IntArray(px * px)
        bmp.getPixels(src, 0, px, 0, 0, px, px)
        for (i in src.indices) {
            val w = white(src[i])
            fun mix(from: Int) = (from + (255 - from) * w).toInt()
            src[i] = AColor.argb(AColor.alpha(src[i]), mix(AColor.red(RED)), mix(AColor.green(RED)), mix(AColor.blue(RED)))
        }
        bmp.setPixels(src, 0, px, 0, 0, px, px)
        return trim(bmp)
    }

    /** 1 pour un pixel blanc, 0 pour un pixel coloré, avec un bord adouci. */
    private fun white(p: Int): Float {
        val k = ((minOf(AColor.red(p), AColor.green(p), AColor.blue(p)) / 255f - 0.6f) / 0.3f).coerceIn(0f, 1f)
        return k * k * (3f - 2f * k)
    }

    private fun fromNotification(c: Context, pkg: String): Pair<Bitmap, Rect>? {
        val file = notifFile(c, CompatApps.main(pkg))
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inMutable = true }) ?: return null
        return silhouette(bmp)
    }

    /** Peint une silhouette en rouge et la recadre. */
    private fun silhouette(bmp: Bitmap): Pair<Bitmap, Rect>? {
        Canvas(bmp).drawColor(RED, PorterDuff.Mode.SRC_IN)
        val (_, box) = trim(bmp) ?: return null
        // Un carré plein n'est pas une silhouette : on passe à la méthode suivante
        var solid = 0
        for (y in box.top until box.bottom) for (x in box.left until box.right) if (AColor.alpha(bmp.getPixel(x, y)) > 128) solid++
        return if (solid > box.width() * box.height() * 0.92f) null else bmp to box
    }

    /** [tile] : avec la tuile sombre derrière, ou le pictogramme seul (menu rapide, qui a déjà sa tuile). */
    @Synchronized
    fun bitmap(c: Context, pkg: String, px: Int, tile: Boolean = true): Bitmap {
        cache["$pkg@$px@$tile"]?.let { return it }
        val icon = listOf(pkg, CompatApps.main(pkg)).firstNotNullOfOrNull {
            runCatching { c.packageManager.getApplicationIcon(it) }.getOrNull()
        }
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = TILE }
        if (tile) cv.drawRoundRect(0f, 0f, px.toFloat(), px.toFloat(), px * 0.3f, px * 0.3f, p)
        val main = CompatApps.main(pkg)
        fun fromIcon() = icon?.let { monochrome(it, px) ?: whiteParts(it, px) }
        val glyph = when {
            main in twoTone -> icon?.let { redAndWhite(it, px) }
            // Instagram : l'appareil photo de sa vraie icône, pas celui de la notification
            main == "com.instagram.android" -> fromIcon()
            else -> fromNotification(c, pkg) ?: fromIcon()
        }
        if (glyph == null) {
            letter(cv, pkg, px)
            // Pas mise en cache si l'appli est absente : elle peut être installée plus tard
            if (icon == null) return bmp
        } else {
            val (src, box) = glyph
            val k = px * (if (tile) GLYPH else 1f) / maxOf(box.width(), box.height())
            val w = box.width() * k; val h = box.height() * k
            cv.drawBitmap(src, box, RectF((px - w) / 2f, (px - h) / 2f, (px + w) / 2f, (px + h) / 2f), p)
        }
        cache["$pkg@$px@$tile"] = bmp
        return bmp
    }

    /** Icône monochrome fournie par l'appli (Android 13 et plus), peinte en rouge. */
    fun monochrome(icon: Drawable, px: Int): Pair<Bitmap, Rect>? {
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
