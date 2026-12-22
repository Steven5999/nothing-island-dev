package com.user.nothingisland

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.animation.ArgbEvaluator
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Shader
import android.view.WindowInsets
import android.graphics.Outline
import android.graphics.Path
import android.graphics.SweepGradient
import android.os.SystemClock
import android.widget.ImageView
import androidx.core.graphics.ColorUtils
import android.content.Context
import androidx.core.content.ContextCompat
import android.content.IntentFilter
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Display
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.Surface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat

object Fonts {
    /** Si tu ajoutes res/font/ndot.ttf (Ndot 57 / Doto), il est utilisé automatiquement. */
    fun dot(c: Context): Typeface {
        val id = c.resources.getIdentifier("ndot", "font", c.packageName)
        return if (id != 0) (ResourcesCompat.getFont(c, id) ?: Typeface.MONOSPACE) else Typeface.MONOSPACE
    }
}

/** Lueur qui voyage autour de la capsule (style "Travelling glow"). */
class GlowView(ctx: Context) : View(ctx) {
    var color = 0xFFD71921.toInt()
    var radius = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private val m = Matrix()
    private var shader: SweepGradient? = null
    private var angle = 0f
    private val loop = Loop(2600) { angle = it * 360f; invalidate() }

    fun setRunning(on: Boolean) {
        visibility = if (on) View.VISIBLE else View.GONE
        if (on) loop.start() else loop.stop()
    }

    fun rebuild() { shader = null; invalidate() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { shader = null }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val sh = shader ?: SweepGradient(w / 2f, h / 2f, intArrayOf(0x00000000, color, 0x00000000), floatArrayOf(0f, 0.12f, 0.3f)).also { shader = it }
        m.setRotate(angle, w / 2f, h / 2f); sh.setLocalMatrix(m)
        val sp = resources.displayMetrics.density * 2.5f
        paint.strokeWidth = sp; paint.shader = sh
        rect.set(sp / 2, sp / 2, w - sp / 2, h - sp / 2)
        c.drawRoundRect(rect, radius, radius, paint)
    }

    override fun onDetachedFromWindow() { loop.stop(); super.onDetachedFromWindow() }
}

/** Icônes dessinées à la main : transport, sablier, power, éclair, point. */
class GlyphView(ctx: Context, var kind: Int) : View(ctx) {
    /** Icône d'application : remplace le glyphe quand elle est fournie. */
    var image: android.graphics.Bitmap? = null
    companion object {
        const val PREV = 0; const val NEXT = 1; const val PLAY = 2; const val PAUSE = 3
        const val HOURGLASS = 4; const val POWER = 5; const val BOLT = 6; const val DOT = 7
        // Icônes d'événements (remplacent le texte dans la capsule)
        const val BATTERY = 8; const val LOCK = 9; const val UPDATE = 10; const val WIFI = 11; const val HEADPHONES = 12
        const val BLUETOOTH = 13; const val PLANE = 14; const val HOTSPOT = 15; const val SHIELD = 16; const val MOON = 17
        const val SUN = 18; const val CONTRAST = 19; const val ROTATE = 20; const val BELL = 21; const val USB = 22
        const val CHECK = 23; const val CROSS = 24; const val VIBRATE = 25; const val PHONE = 26; const val NAV = 27
        const val PARCEL = 28; const val TORCH = 29; const val SPORT = 30; const val DOWNLOAD = 31; const val CLOCK = 32
        const val REMINDER = 33; const val GYM = 34; const val SCOOTER = 35

        /** Couleur d'une batterie selon son niveau : rouge quand elle est faible, vert quand elle est bien remplie. */
        fun batteryColor(level: Float): Int =
            if (level <= 0.2f) 0xFFD71921.toInt() else if (level < 0.6f) 0xFFFF9F0A.toInt() else 0xFF30D158.toInt()

        /** Icône de la capsule pour chaque événement. */
        fun forEvent(e: IslandEvent): Int = when (e) {
            IslandEvent.LOW_BATTERY -> BATTERY
            IslandEvent.DEVICE_UNLOCKED -> LOCK
            IslandEvent.APP_UPDATED -> UPDATE
            IslandEvent.WIFI_ON, IslandEvent.WIFI_OFF -> WIFI
            IslandEvent.HEADPHONES_ON, IslandEvent.HEADPHONES_OFF -> HEADPHONES
            IslandEvent.BT_ON, IslandEvent.BT_OFF -> BLUETOOTH
            IslandEvent.AIRPLANE_ON, IslandEvent.AIRPLANE_OFF -> PLANE
            IslandEvent.HOTSPOT_ON, IslandEvent.HOTSPOT_OFF -> HOTSPOT
            IslandEvent.VPN_ON, IslandEvent.VPN_OFF -> SHIELD
            IslandEvent.DND_ON, IslandEvent.DND_OFF -> MOON
            IslandEvent.ADAPTIVE_ON, IslandEvent.ADAPTIVE_OFF -> SUN
            IslandEvent.DARK_ON, IslandEvent.DARK_OFF -> CONTRAST
            IslandEvent.ROTATE_ON, IslandEvent.ROTATE_OFF -> ROTATE
            IslandEvent.SOUND_PROFILE -> BELL
            IslandEvent.USB_ON, IslandEvent.USB_OFF -> USB
        }
    }
    var tint = Color.WHITE
    /** Événement « désactivé » : l'animation est jouée à l'envers. */
    var reversed = false
    private var reduced = false
    override fun onAttachedToWindow() { super.onAttachedToWindow(); reduced = Prefs.bool(context, "reduce_anim", false) }
    /** Cadenas : 0 = fermé, 1 = ouvert. */
    var open = 0f
    /** Batterie : niveau affiché (0..1), la couleur du remplissage suit le niveau. -1 = pastille fixe. */
    var level = -1f
    var alarm = false
    private var fxAnim: ValueAnimator? = null

    /** Le cadenas s'ouvre : l'anse se soulève et pivote. */
    fun animateOpen(animate: Boolean, delayMs: Long = 220L, ms: Long = 520L) {
        fxAnim?.cancel(); fxAnim = null
        if (!animate) { open = 1f; invalidate(); return }
        open = 0f; invalidate()
        fxAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = delayMs; duration = ms; interpolator = OvershootInterpolator(2.2f)
            addUpdateListener { open = (it.animatedValue as Float).coerceAtLeast(0f); invalidate() }
            start()
        }
    }

    /** La batterie se remplit ou se vide d'un niveau à l'autre, et sa couleur passe de rouge à vert (ou l'inverse). */
    fun animateLevel(from: Float, to: Float, animate: Boolean) {
        fxAnim?.cancel(); fxAnim = null
        if (!animate) { level = to; invalidate(); return }
        level = from; invalidate()
        fxAnim = ValueAnimator.ofFloat(from, to).apply {
            startDelay = 180; duration = 1100; interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { level = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun clearFx() { fxAnim?.cancel(); fxAnim = null; open = 0f; level = -1f }

    override fun onDetachedFromWindow() { fxAnim?.cancel(); fxAnim = null; super.onDetachedFromWindow() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val rect = RectF()
    private val bitmapP = Paint(Paint.FILTER_BITMAP_FLAG)
    private val measure = android.graphics.PathMeasure()
    private val moon = Path()
    private var moonW = 0f
    private val pos = FloatArray(2)

    override fun onDraw(c: Canvas) {
        image?.let { rect.set(0f, 0f, width.toFloat(), height.toFloat()); c.drawBitmap(it, null, rect, bitmapP); return }
        val w = width.toFloat(); val h = height.toFloat()
        paint.color = tint; strokeP.color = tint; path.reset()
        val r = w * 0.03f
        // Icônes d'activité animées en boucle (t va de 0 à 1)
        val move = !reduced
        val dir = if (reversed) -1f else 1f
        val t = if (move) (android.os.SystemClock.uptimeMillis() % 1400L) / 1400f else 0f
        val wave = kotlin.math.sin(t * 2f * Math.PI.toFloat())
        if (move && isShown && (kind == NAV || kind == PHONE || kind == HOURGLASS || kind == HOTSPOT || kind == ROTATE || kind == BELL || kind == VIBRATE || kind in TORCH..SCOOTER)) postInvalidateDelayed(if (Loop.paused) 1000L else 40L)
        c.save()
        when (kind) {
            ROTATE -> c.rotate(dir * t * 360f, w / 2f, h / 2f)
            BELL -> c.rotate(16f * wave, w / 2f, h * .16f)
            PHONE -> c.rotate(9f * wave, w / 2f, h / 2f)
            VIBRATE -> c.translate(w * .06f * kotlin.math.sin(t * 16f * Math.PI.toFloat()), 0f)
        }
        when (kind) {
            PLAY -> { path.moveTo(w * .37f, h * .27f); path.lineTo(w * .37f, h * .73f); path.lineTo(w * .75f, h * .5f); path.close(); c.drawPath(path, paint) }
            PAUSE -> {
                c.drawRoundRect(w * .31f, h * .27f, w * .44f, h * .73f, r, r, paint)
                c.drawRoundRect(w * .56f, h * .27f, w * .69f, h * .73f, r, r, paint)
            }
            NEXT -> {
                path.moveTo(w * .30f, h * .30f); path.lineTo(w * .30f, h * .70f); path.lineTo(w * .60f, h * .5f); path.close()
                c.drawPath(path, paint)
                c.drawRoundRect(w * .64f, h * .30f, w * .71f, h * .70f, r, r, paint)
            }
            HOURGLASS -> {
                c.drawRoundRect(w * .24f, h * .12f, w * .76f, h * .20f, r, r, paint)
                c.drawRoundRect(w * .24f, h * .80f, w * .76f, h * .88f, r, r, paint)
                path.moveTo(w * .30f, h * .22f); path.lineTo(w * .70f, h * .22f); path.lineTo(w * .53f, h * .50f)
                path.lineTo(w * .70f, h * .78f); path.lineTo(w * .30f, h * .78f); path.lineTo(w * .47f, h * .50f); path.close()
                c.drawPath(path, paint)
            }
            POWER -> {
                strokeP.strokeWidth = w * 0.09f
                rect.set(w * .27f, h * .27f, w * .73f, h * .73f)
                c.drawArc(rect, -60f, 300f, false, strokeP)
                c.drawLine(w * .5f, h * .18f, w * .5f, h * .5f, strokeP)
            }
            BOLT -> {
                path.moveTo(w * .58f, h * .10f); path.lineTo(w * .28f, h * .55f); path.lineTo(w * .47f, h * .55f)
                path.lineTo(w * .40f, h * .90f); path.lineTo(w * .72f, h * .43f); path.lineTo(w * .53f, h * .43f); path.close()
                c.drawPath(path, paint)
            }
            DOT -> c.drawCircle(w / 2f, h / 2f, w * .22f, paint)
            BATTERY -> {
                strokeP.strokeWidth = w * .08f
                c.drawRoundRect(w * .14f, h * .30f, w * .78f, h * .70f, w * .08f, w * .08f, strokeP)
                c.drawRoundRect(w * .81f, h * .43f, w * .88f, h * .57f, r, r, paint)
                if (level < 0f) c.drawRoundRect(w * .22f, h * .38f, w * .40f, h * .62f, r, r, paint)
                else {
                    val lv = level.coerceIn(0f, 1f)
                    paint.color = batteryColor(lv)
                    c.drawRoundRect(w * .22f, h * .38f, w * (.22f + .48f * lv).coerceAtLeast(if (alarm) .40f else .28f), h * .62f, r, r, paint)
                    paint.color = tint
                }
            }
            LOCK -> {
                c.drawRoundRect(w * .24f, h * .46f, w * .76f, h * .86f, w * .07f, w * .07f, paint)
                strokeP.strokeWidth = w * .09f
                // La jambe gauche reste plantée dans le corps ; à l'ouverture l'anse monte et la droite sort
                val lift = h * .08f * open
                path.moveTo(w * .36f, h * .52f); path.lineTo(w * .36f, h * .34f - lift)
                rect.set(w * .36f, h * .20f - lift, w * .64f, h * .48f - lift)
                path.arcTo(rect, 180f, 180f)
                path.lineTo(w * .64f, h * (.52f - .20f * open))
                c.drawPath(path, strokeP)
            }
            PARCEL -> {
                strokeP.strokeWidth = w * .08f; strokeP.strokeJoin = Paint.Join.ROUND
                c.drawRoundRect(w * .18f, h * .28f, w * .82f, h * .80f, w * .06f, w * .06f, strokeP)
                c.drawLine(w * .18f, h * .46f, w * .82f, h * .46f, strokeP)
                c.drawRect(w * .44f, h * .28f, w * .56f, h * .46f, paint)
            }
            UPDATE -> {
                strokeP.strokeWidth = w * .10f; strokeP.strokeJoin = Paint.Join.ROUND
                c.drawLine(w * .5f, h * .80f, w * .5f, h * .26f, strokeP)
                path.moveTo(w * .26f, h * .48f); path.lineTo(w * .5f, h * .24f); path.lineTo(w * .74f, h * .48f)
                c.drawPath(path, strokeP)
            }
            WIFI -> {
                strokeP.strokeWidth = w * .09f
                for (k in 1..3) {
                    val rr = w * (.14f + .15f * k)
                    rect.set(w * .5f - rr, h * .76f - rr, w * .5f + rr, h * .76f + rr)
                    c.drawArc(rect, -135f, 90f, false, strokeP)
                }
                c.drawCircle(w * .5f, h * .76f, w * .06f, paint)
            }
            HEADPHONES -> {
                strokeP.strokeWidth = w * .09f
                rect.set(w * .20f, h * .18f, w * .80f, h * .78f)
                c.drawArc(rect, 180f, 180f, false, strokeP)
                c.drawLine(w * .20f, h * .48f, w * .20f, h * .60f, strokeP); c.drawLine(w * .80f, h * .48f, w * .80f, h * .60f, strokeP)
                c.drawRoundRect(w * .14f, h * .56f, w * .30f, h * .82f, w * .05f, w * .05f, paint)
                c.drawRoundRect(w * .70f, h * .56f, w * .86f, h * .82f, w * .05f, w * .05f, paint)
            }
            BLUETOOTH -> {
                strokeP.strokeWidth = w * .08f; strokeP.strokeJoin = Paint.Join.ROUND
                path.moveTo(w * .28f, h * .34f); path.lineTo(w * .72f, h * .68f); path.lineTo(w * .50f, h * .86f)
                path.lineTo(w * .50f, h * .14f); path.lineTo(w * .72f, h * .32f); path.lineTo(w * .28f, h * .66f)
                c.drawPath(path, strokeP)
            }
            PLANE -> {
                path.moveTo(w * .50f, h * .10f); path.lineTo(w * .58f, h * .40f); path.lineTo(w * .88f, h * .58f); path.lineTo(w * .88f, h * .66f)
                path.lineTo(w * .58f, h * .58f); path.lineTo(w * .55f, h * .80f); path.lineTo(w * .66f, h * .88f); path.lineTo(w * .66f, h * .92f)
                path.lineTo(w * .50f, h * .88f); path.lineTo(w * .34f, h * .92f); path.lineTo(w * .34f, h * .88f); path.lineTo(w * .45f, h * .80f)
                path.lineTo(w * .42f, h * .58f); path.lineTo(w * .12f, h * .66f); path.lineTo(w * .12f, h * .58f); path.lineTo(w * .42f, h * .40f)
                path.close(); c.drawPath(path, paint)
            }
            HOTSPOT -> {
                strokeP.strokeWidth = w * .08f
                c.drawCircle(w * .5f, h * .5f, w * .08f, paint)
                for (k in 1..2) {
                    strokeP.alpha = (150 + 105 * kotlin.math.sin((dir * t - k * .25f) * 2f * Math.PI.toFloat())).toInt()
                    val rr = w * (.12f + .13f * k)
                    rect.set(w * .5f - rr, h * .5f - rr, w * .5f + rr, h * .5f + rr)
                    c.drawArc(rect, 135f, 90f, false, strokeP); c.drawArc(rect, -45f, 90f, false, strokeP)
                }
                strokeP.alpha = 255
            }
            SHIELD -> {
                strokeP.strokeWidth = w * .09f; strokeP.strokeJoin = Paint.Join.ROUND
                path.moveTo(w * .50f, h * .12f); path.lineTo(w * .80f, h * .24f); path.lineTo(w * .80f, h * .52f)
                path.lineTo(w * .50f, h * .88f); path.lineTo(w * .20f, h * .52f); path.lineTo(w * .20f, h * .24f); path.close()
                c.drawPath(path, strokeP)
            }
            MOON -> {
                if (moonW != w) {
                    moonW = w
                    moon.reset(); moon.addCircle(w * .5f, h * .5f, w * .34f, Path.Direction.CW)
                    val bite = Path().apply { addCircle(w * .66f, h * .38f, w * .28f, Path.Direction.CW) }
                    moon.op(bite, Path.Op.DIFFERENCE)
                }
                c.drawPath(moon, paint)
            }
            SUN -> {
                // Luminosité auto : activée, le soleil grandit et ses rayons sortent en tournant ; désactivée, ils se rétractent
                val p = (if (reversed) 1f - open else open).coerceIn(0f, 1.15f)
                strokeP.strokeWidth = w * .08f
                c.drawCircle(w * .5f, h * .5f, w * (.11f + .08f * p), paint)
                c.save(); c.rotate(135f * p, w / 2f, h / 2f)
                for (k in 0 until 8) {
                    c.drawLine(w * .5f, h * (.5f - .27f), w * .5f, h * (.5f - .27f - .15f * p), strokeP)
                    c.rotate(45f, w / 2f, h / 2f)
                }
                c.restore()
            }
            CONTRAST -> {
                strokeP.strokeWidth = w * .08f
                rect.set(w * .18f, h * .18f, w * .82f, h * .82f)
                c.drawArc(rect, 90f, 180f, true, paint)
                c.drawCircle(w * .5f, h * .5f, w * .32f, strokeP)
            }
            ROTATE -> {
                strokeP.strokeWidth = w * .09f
                rect.set(w * .22f, h * .22f, w * .78f, h * .78f)
                c.drawArc(rect, 20f, 280f, false, strokeP)
                path.moveTo(w * .86f, h * .34f); path.lineTo(w * .66f, h * .36f); path.lineTo(w * .80f, h * .52f); path.close()
                c.drawPath(path, paint)
            }
            BELL -> {
                path.moveTo(w * .20f, h * .72f); path.lineTo(w * .30f, h * .62f); path.lineTo(w * .30f, h * .44f)
                rect.set(w * .30f, h * .16f, w * .70f, h * .56f)
                path.arcTo(rect, 180f, 180f)
                path.lineTo(w * .70f, h * .62f); path.lineTo(w * .80f, h * .72f); path.close()
                c.drawPath(path, paint)
                c.drawCircle(w * .5f, h * .83f, w * .06f, paint)
            }
            USB -> {
                strokeP.strokeWidth = w * .07f
                c.drawLine(w * .5f, h * .22f, w * .5f, h * .82f, strokeP)
                path.moveTo(w * .40f, h * .24f); path.lineTo(w * .60f, h * .24f); path.lineTo(w * .5f, h * .08f); path.close()
                c.drawPath(path, paint)
                c.drawLine(w * .5f, h * .62f, w * .28f, h * .46f, strokeP); c.drawCircle(w * .26f, h * .44f, w * .06f, paint)
                c.drawLine(w * .5f, h * .50f, w * .72f, h * .36f, strokeP); c.drawRect(w * .68f, h * .26f, w * .80f, h * .38f, paint)
                c.drawCircle(w * .5f, h * .86f, w * .08f, paint)
            }
            CHECK -> {
                strokeP.strokeWidth = w * .11f; strokeP.strokeJoin = Paint.Join.ROUND
                path.moveTo(w * .22f, h * .54f); path.lineTo(w * .42f, h * .72f); path.lineTo(w * .78f, h * .30f)
                c.drawPath(path, strokeP)
            }
            CROSS -> {
                strokeP.strokeWidth = w * .11f
                c.drawLine(w * .28f, h * .28f, w * .72f, h * .72f, strokeP); c.drawLine(w * .72f, h * .28f, w * .28f, h * .72f, strokeP)
            }
            VIBRATE -> {
                strokeP.strokeWidth = w * .08f
                c.drawRoundRect(w * .36f, h * .22f, w * .64f, h * .78f, w * .06f, w * .06f, strokeP)
                c.drawLine(w * .22f, h * .38f, w * .22f, h * .62f, strokeP); c.drawLine(w * .78f, h * .38f, w * .78f, h * .62f, strokeP)
                c.drawLine(w * .10f, h * .44f, w * .10f, h * .56f, strokeP); c.drawLine(w * .90f, h * .44f, w * .90f, h * .56f, strokeP)
            }
            TORCH -> {
                c.drawRoundRect(w * .40f, h * .48f, w * .60f, h * .90f, r, r, paint)
                path.moveTo(w * .28f, h * .32f); path.lineTo(w * .72f, h * .32f); path.lineTo(w * .60f, h * .48f); path.lineTo(w * .40f, h * .48f); path.close()
                c.drawPath(path, paint)
                strokeP.strokeWidth = w * .07f; strokeP.alpha = (160 + 95 * wave).toInt()
                c.drawLine(w * .50f, h * .08f, w * .50f, h * .22f, strokeP)
                c.drawLine(w * .24f, h * .12f, w * .33f, h * .23f, strokeP); c.drawLine(w * .76f, h * .12f, w * .67f, h * .23f, strokeP)
                strokeP.alpha = 255
            }
            SPORT -> {
                c.save(); c.rotate(t * 360f, w / 2f, h / 2f)
                c.drawCircle(w / 2f, h / 2f, w * .44f, paint)
                paint.color = Color.BLACK
                fun penta(cx: Float, cy: Float, rad: Float, rot: Float) {
                    path.reset()
                    for (k in 0 until 5) {
                        val a = Math.toRadians((rot + k * 72).toDouble())
                        val x = cx + rad * kotlin.math.cos(a).toFloat(); val y = cy + rad * kotlin.math.sin(a).toFloat()
                        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close(); c.drawPath(path, paint)
                }
                penta(w / 2f, h / 2f, w * .16f, -90f)
                strokeP.color = Color.BLACK; strokeP.strokeWidth = w * .045f
                for (k in 0 until 5) {
                    c.drawLine(w / 2f, h * .36f, w / 2f, h * .18f, strokeP)
                    penta(w / 2f, h * .12f, w * .10f, 90f)
                    c.rotate(72f, w / 2f, h / 2f)
                }
                strokeP.color = tint; paint.color = tint
                c.restore()
            }
            DOWNLOAD -> {
                strokeP.strokeWidth = w * .09f
                c.drawLine(w * .20f, h * .86f, w * .80f, h * .86f, strokeP)
                c.save(); c.translate(0f, h * .10f * wave)
                c.drawLine(w * .50f, h * .18f, w * .50f, h * .62f, strokeP)
                c.drawLine(w * .30f, h * .44f, w * .50f, h * .64f, strokeP); c.drawLine(w * .70f, h * .44f, w * .50f, h * .64f, strokeP)
                c.restore()
            }
            CLOCK -> {
                strokeP.strokeWidth = w * .08f
                c.drawCircle(w / 2f, h / 2f, w * .38f, strokeP)
                c.drawLine(w / 2f, h / 2f, w * .66f, h * .50f, strokeP)
                c.save(); c.rotate(t * 360f, w / 2f, h / 2f); c.drawLine(w / 2f, h / 2f, w / 2f, h * .22f, strokeP); c.restore()
            }
            NAV -> {
                // Trajet : départ, itinéraire et arrivée ; un point rouge parcourt le chemin
                strokeP.strokeWidth = w * .09f
                path.moveTo(w * .24f, h * .80f); path.cubicTo(w * .95f, h * .80f, w * .05f, h * .22f, w * .74f, h * .22f)
                c.drawPath(path, strokeP)
                c.drawCircle(w * .22f, h * .80f, w * .11f, paint); c.drawCircle(w * .76f, h * .22f, w * .13f, paint)
                measure.setPath(path, false); measure.getPosTan(measure.length * t, pos, null)
                paint.color = 0xFFD71921.toInt(); c.drawCircle(pos[0], pos[1], w * .11f, paint); paint.color = tint
            }
            REMINDER -> {
                // Calendrier qui se balance comme une alarme, un jour qui clignote
                c.save(); if (t < .5f) c.rotate(11f * kotlin.math.sin(t * 8f * Math.PI.toFloat()), w / 2f, h * .18f)
                strokeP.strokeWidth = w * .08f
                c.drawRoundRect(w * .15f, h * .20f, w * .85f, h * .86f, w * .12f, w * .12f, strokeP)
                c.drawLine(w * .15f, h * .40f, w * .85f, h * .40f, strokeP)
                c.drawLine(w * .33f, h * .10f, w * .33f, h * .26f, strokeP); c.drawLine(w * .67f, h * .10f, w * .67f, h * .26f, strokeP)
                for (x in listOf(.33f, .50f, .67f)) c.drawCircle(w * x, h * .56f, w * .05f, paint)
                c.drawCircle(w * .33f, h * .72f, w * .05f, paint)
                paint.color = Color.WHITE; c.drawCircle(w * .60f, h * .71f, w * (.08f + .03f * wave), paint); paint.color = tint
                c.restore()
            }
            GYM -> {
                // Haltère soulevé puis reposé
                c.save(); c.translate(0f, h * .16f * wave); c.rotate(-8f * wave, w / 2f, h / 2f)
                c.drawRoundRect(w * .24f, h * .45f, w * .76f, h * .55f, r, r, paint)
                for (x in listOf(.17f, .72f)) c.drawRoundRect(w * x, h * .26f, w * (x + .11f), h * .74f, w * .04f, w * .04f, paint)
                for (x in listOf(.05f, .85f)) c.drawRoundRect(w * x, h * .36f, w * (x + .10f), h * .64f, w * .04f, w * .04f, paint)
                c.restore()
            }
            SCOOTER -> {
                // Scooter de livraison : roues qui tournent, lignes de vitesse qui défilent
                strokeP.strokeWidth = w * .06f
                for (k in 0 until 2) {
                    val p = (t * 2f + k * .5f) % 1f
                    strokeP.alpha = (255 * (1f - p)).toInt()
                    val y = h * (.36f + .20f * k); c.drawLine(w * (.20f - .16f * p), y, w * (.30f - .16f * p), y, strokeP)
                }
                strokeP.alpha = 255
                c.save(); c.translate(0f, h * .025f * kotlin.math.sin(t * 8f * Math.PI.toFloat()))
                c.drawRoundRect(w * .20f, h * .24f, w * .46f, h * .52f, r, r, paint)
                path.moveTo(w * .22f, h * .64f); path.lineTo(w * .66f, h * .64f); path.lineTo(w * .74f, h * .30f); path.lineTo(w * .88f, h * .28f)
                path.moveTo(w * .74f, h * .30f); path.lineTo(w * .84f, h * .66f)
                c.drawPath(path, strokeP)
                c.restore()
                for (x in listOf(.25f, .80f)) {
                    c.drawCircle(w * x, h * .76f, w * .12f, strokeP)
                    c.save(); c.rotate(t * 720f, w * x, h * .76f); c.drawLine(w * (x - .11f), h * .76f, w * (x + .11f), h * .76f, strokeP); c.restore()
                }
            }
            PHONE -> {
                path.moveTo(w * .26f, h * .14f); path.lineTo(w * .40f, h * .14f); path.lineTo(w * .46f, h * .34f); path.lineTo(w * .36f, h * .43f)
                path.quadTo(w * .43f, h * .58f, w * .58f, h * .65f); path.lineTo(w * .67f, h * .55f); path.lineTo(w * .86f, h * .61f)
                path.lineTo(w * .86f, h * .76f); path.quadTo(w * .84f, h * .87f, w * .72f, h * .86f)
                path.cubicTo(w * .40f, h * .83f, w * .17f, h * .58f, w * .15f, h * .27f); path.quadTo(w * .15f, h * .15f, w * .26f, h * .14f); path.close()
                c.drawPath(path, paint)
            }
            else -> {
                path.moveTo(w * .70f, h * .30f); path.lineTo(w * .70f, h * .70f); path.lineTo(w * .40f, h * .5f); path.close()
                c.drawPath(path, paint)
                c.drawRoundRect(w * .29f, h * .30f, w * .36f, h * .70f, r, r, paint)
            }
        }
        c.restore()
    }
}

/** Liquide qui monte avec une surface ondulée (carte de charge). */
class LiquidView(ctx: Context) : View(ctx) {
    var fill = -1f
    private var fillAnim: ValueAnimator? = null

    /** Fait monter / descendre le niveau en douceur au lieu de sauter. */
    fun fillTo(target: Float, animate: Boolean) {
        fillAnim?.cancel(); fillAnim = null
        if (!animate || target <= 0f) { fill = target; invalidate(); return }
        fillAnim = ValueAnimator.ofFloat(fill.coerceAtLeast(0f), target).apply {
            duration = 900; interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { fill = it.animatedValue as Float; invalidate() }
            start()
        }
    }
    var color = Color.RED
    /** Charge : la couleur passe du rouge au vert selon le niveau. */
    var byLevel = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private var phase = 0f
    private var gradCol = 0
    private var gradBase = -1f
    private var gradH = -1f
    private val loop = Loop(3200) { phase = it; invalidate() }

    fun setRunning(on: Boolean) {
        visibility = if (on) View.VISIBLE else View.GONE
        if (on) loop.start() else loop.stop()
    }

    override fun onDraw(c: Canvas) {
        if (fill <= 0f) return
        val w = width.toFloat(); val h = height.toFloat(); val d = resources.displayMetrics.density
        val base = h * (1f - fill.coerceIn(0f, 1f))
        path.reset(); path.moveTo(0f, h); path.lineTo(0f, base)
        var x = 0f
        while (x <= w) {
            path.lineTo(x, base + 4f * d * Math.sin(2.0 * Math.PI * (x / (w * 0.6f) - phase)).toFloat())
            x += 6f * d
        }
        path.lineTo(w, h); path.close()
        val col = if (byLevel) GlyphView.batteryColor(fill) else color
        // Le dégradé n'est recréé que si le niveau, la taille ou la couleur changent (pas à chaque vague)
        if (col != gradCol || base != gradBase || h != gradH) {
            gradCol = col; gradBase = base; gradH = h
            paint.shader = LinearGradient(0f, base, 0f, h, ColorUtils.setAlphaComponent(col, if (byLevel) 95 else 235), ColorUtils.setAlphaComponent(col, if (byLevel) 95 else 110), Shader.TileMode.CLAMP)
        }
        c.drawPath(path, paint)
    }

    override fun onDetachedFromWindow() { loop.stop(); fillAnim?.cancel(); fillAnim = null; super.onDetachedFromWindow() }
}

/**
 * Curseur Nothing : barre rouge pleine et arrondie, poignée verticale, piste grise qui finit par un point rouge.
 * Même dessin que les curseurs des réglages. Pas de vague. Accepte le glissé (lampe : intensité, musique : position).
 */
class NSliderView(ctx: Context) : View(ctx) {
    var color = 0xFFD71921.toInt()
        set(v) { field = v; invalidate() }
    /** Appelé quand on relâche. */
    var onSeek: ((Float) -> Unit)? = null
    /** Appelé en direct pendant le glissé. */
    var onDrag: ((Float) -> Unit)? = null
    var dragging = false
        private set
    /** Valeur 0..1. Quand elle change hors glissé, la poignée glisse en douceur vers la nouvelle valeur. */
    var fraction: Float
        get() = target
        set(v) { applyFraction(v) }

    private var target = 0f
    private var shown = 0f
    private var grow = 0f
    private var anim: ValueAnimator? = null
    private var growAnim: ValueAnimator? = null
    private val d = resources.displayMetrics.density
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    private fun applyFraction(v: Float) {
        val f = v.coerceIn(0f, 1f)
        target = f
        if (dragging) return
        anim?.cancel(); anim = null
        if (!isAttachedToWindow || width == 0 || Math.abs(f - shown) < 0.002f) { shown = f; invalidate(); return }
        anim = ValueAnimator.ofFloat(shown, f).apply {
            duration = 320; interpolator = Motion.EMPH
            addUpdateListener { shown = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun press(on: Boolean) {
        growAnim?.cancel()
        growAnim = ValueAnimator.ofFloat(grow, if (on) 1f else 0f).apply {
            duration = 180; interpolator = Motion.STD
            addUpdateListener { grow = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    private fun move(x: Float) {
        val pad = 6f * d
        shown = ((x - pad) / (width - 2 * pad).coerceAtLeast(1f)).coerceIn(0f, 1f)
        target = shown
        onDrag?.invoke(shown)
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); val cy = h / 2f
        val th = 8f * d; val gap = 4f * d
        val tw = (3f + grow) * d
        val thH = minOf(h, (17f + 5f * grow) * d)
        val pad = 6f * d
        val px = pad + (w - 2 * pad) * shown
        // Partie pleine
        val fr = px - tw / 2f - gap
        if (fr > 1f) {
            val rad = minOf(th / 2f, fr / 2f)
            p.color = color; r.set(0f, cy - th / 2f, fr, cy + th / 2f); c.drawRoundRect(r, rad, rad, p)
        }
        // Piste restante + point rouge au bout
        val rl = px + tw / 2f + gap
        if (w - rl > 1f) {
            val rad = minOf(th / 2f, (w - rl) / 2f)
            p.color = 0xFF2A2A2A.toInt(); r.set(rl, cy - th / 2f, w, cy + th / 2f); c.drawRoundRect(r, rad, rad, p)
            if (w - rl > 14f * d) { p.color = color; c.drawCircle(w - 5f * d, cy, 1.4f * d, p) }
        }
        // Poignée
        p.color = color; r.set(px - tw / 2f, cy - thH / 2f, px + tw / 2f, cy + thH / 2f); c.drawRoundRect(r, tw / 2f, tw / 2f, p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { dragging = true; anim?.cancel(); parent?.requestDisallowInterceptTouchEvent(true); press(true); move(e.x) }
            MotionEvent.ACTION_MOVE -> if (dragging) move(e.x)
            MotionEvent.ACTION_UP -> if (dragging) { dragging = false; press(false); onSeek?.invoke(shown) }
            MotionEvent.ACTION_CANCEL -> if (dragging) { dragging = false; press(false); shown = target; invalidate() }
        }
        return true
    }

    override fun onDetachedFromWindow() { anim?.cancel(); growAnim?.cancel(); super.onDetachedFromWindow() }
}

/** Viseur de centrage : disque gris cerclé + rond rouge. Le rouge doit disparaître derrière le trou de la caméra. */
/** Arc qui tourne autour de la caméra quand la carte est ouverte (dans sa propre fenêtre, fixée sur la caméra). */
class CamRingView(ctx: Context) : View(ctx) {
    var color = 0xFFD71921.toInt()
        set(v) { if (field != v) { field = v; shader = null; invalidate() } }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val arc = RectF()
    var stroke = 0f
        set(v) { if (field != v) { field = v; invalidate() } }
    private var shader: SweepGradient? = null
    private var angle = 0f
    private val loop = Loop(1500) { angle = it * 360f; invalidate() }

    fun spin(on: Boolean) { if (on) loop.start() else loop.stop() }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { shader = null }

    override fun onDetachedFromWindow() { loop.stop(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val sw = stroke
        val r = minOf(width, height) / 2f - sw
        val cx = width / 2f; val cy = height / 2f
        p.strokeWidth = sw
        p.shader = shader ?: SweepGradient(cx, cy, intArrayOf(0x00000000, color, 0x00000000), floatArrayOf(0f, 0.28f, 0.3f)).also { shader = it }
        arc.set(cx - r, cy - r, cx + r, cy + r)
        c.save(); c.rotate(angle, cx, cy)
        c.drawArc(arc, 0f, 360f, false, p)
        c.restore()
    }
}

class ReticleView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = minOf(width, height) / 2f - d
        p.style = Paint.Style.FILL; p.color = 0xFF3A3A3A.toInt(); c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d * 1.5f; p.color = 0xFF8C8C8C.toInt(); c.drawCircle(cx, cy, r, p)
        val ri = r * 0.78f
        p.style = Paint.Style.FILL; p.color = 0xFFE53935.toInt(); c.drawCircle(cx, cy, ri, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = d * 1.5f; p.color = Color.WHITE; c.drawCircle(cx, cy, ri, p)
    }
}

/**
 * Visuel des limites max, dessiné directement sur l'écran, à l'emplacement réel de l'île :
 * bandes rouges = marge d'écran, pointillés blancs = île à sa largeur max, pointillés rouges = carte à sa taille max.
 */
class LimitsGuideView(ctx: Context) : View(ctx) {
    var cx = 0f; var islandTop = 0f; var islandH = 0f; var islandW = 0f
    var cardTop = 0f; var cardW = 0f; var cardH = 0f
    var edge = 0f; var corner = 0f
    var islandLabel = ""; var cardLabel = ""
    var accent = 0xFFD71921.toInt()
    private val d = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.dot(ctx); textSize = 11f * d }
    private val dash = android.graphics.DashPathEffect(floatArrayOf(8f * d, 6f * d), 0f)
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val bottom = cardTop + cardH
        // Marge d'écran
        fill.color = (accent and 0x00FFFFFF) or (0x40 shl 24)
        c.drawRect(0f, 0f, edge, bottom, fill)
        c.drawRect(w - edge, 0f, w, bottom, fill)
        line.pathEffect = dash; line.strokeWidth = 1.5f * d
        // Carte à sa taille max
        r.set(cx - cardW / 2f, cardTop, cx + cardW / 2f, bottom)
        val cr = minOf(corner, cardH / 2f, cardW / 2f)
        fill.color = 0x14FFFFFF; c.drawRoundRect(r, cr, cr, fill)
        line.color = accent; c.drawRoundRect(r, cr, cr, line)
        txt.color = accent; txt.textAlign = Paint.Align.LEFT
        c.drawText(cardLabel, r.left + 14f * d, r.bottom - 12f * d, txt)
        // Île à sa largeur max
        r.set(cx - islandW / 2f, islandTop, cx + islandW / 2f, islandTop + islandH)
        val ir = minOf(corner, islandH / 2f)
        fill.color = 0x33FFFFFF; c.drawRoundRect(r, ir, ir, fill)
        line.color = Color.WHITE; c.drawRoundRect(r, ir, ir, line)
        txt.color = Color.WHITE; txt.textAlign = Paint.Align.CENTER
        c.drawText(islandLabel, cx, r.bottom + 16f * d, txt)
    }
}

/** Égaliseur en points (4 colonnes) : les colonnes montent et descendent quand la musique joue. */
class EqView(ctx: Context) : View(ctx) {
    var color = Color.RED
        set(v) { field = v; invalidate() }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private var playing = false
    private val loop = Loop(1100, 66L) { phase = it; invalidate() }

    fun start() { playing = true; loop.start() }

    fun stop() { playing = false; loop.stop(); invalidate() }

    override fun onDraw(c: Canvas) {
        val cols = 4; val rows = 4
        val cw = width / cols.toFloat(); val rh = height / rows.toFloat()
        val r = minOf(cw, rh) * 0.36f
        for (i in 0 until cols) {
            val lit = if (!playing) 1 else {
                val a = Math.sin(2.0 * Math.PI * (phase + i * 0.27)) * 0.5 + 0.5
                val b = Math.sin(2.0 * Math.PI * (phase * 2 + i * 0.13)) * 0.5 + 0.5
                Math.round((a * 0.6 + b * 0.4) * rows).toInt().coerceIn(1, rows)
            }
            for (j in 0 until rows) {
                paint.color = if (j < lit) color else ColorUtils.setAlphaComponent(color, 46)
                c.drawCircle(cw * (i + 0.5f), height - rh * (j + 0.5f), r, paint)
            }
        }
    }

    override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }
}

/**
 * Île en 3 zones : [ gauche ] [ trou de la caméra ] [ droite ].
 * Le texte n'est JAMAIS sous la caméra : la zone centrale est vide et fait la taille exacte du trou.
 * La position et la taille du trou sont détectées automatiquement (DisplayCutout).
 */
class IslandOverlay(private val ctx: Context, private val a11y: android.accessibilityservice.AccessibilityService? = null) {
    private val wm = (a11y ?: ctx).getSystemService(WindowManager::class.java)
    private val h = Handler(Looper.getMainLooper())
    private val d = ctx.resources.displayMetrics.density
    private fun dp(v: Int) = (v * d).toInt()
    private var accent = 0xFFD71921.toInt()
    private var scale = 1f
    private var cornerPx = 0f
    private var squircle = false
    private var edgePx = 0
    private var maxWPct = 100
    private var minContentW = 0   // largeur sous laquelle pochette / icônes seraient coupées (seul le texte se tronque)
    private var cardWPx = 0
    private var cardHPx = 0
    private var fxLevel = 1
    private var pressFx = true
    private fun cacheStyle() {
        cornerPx = dp(sized("corner_dp", 34)).toFloat()
        squircle = Prefs.int(ctx, "idle_shape", 0) == 1
        edgePx = dp(Prefs.int(ctx, "edge_margin", Defaults.EDGE_MARGIN))
        maxWPct = Prefs.int(ctx, "max_w_pct", Defaults.MAX_W_PCT)
        cardWPx = dp(sized("max_card_w", Defaults.MAX_CARD_W))
        cardHPx = dp(sized("max_card_h", Defaults.MAX_CARD_H))
        fxLevel = Prefs.int(ctx, "fx_level", 1)
        pressFx = Prefs.bool(ctx, "press_fx", true)
    }
    private var idleMode = false
    private var pendingIn = false
    private var lastKey: Any? = null
    private enum class Mode { MORPH, IN, OUT_IDLE, OUT_HIDE }
    private val eq = EqView(ctx).apply { visibility = View.GONE }
    private var landscape = false
    private val dispMgr = ctx.getSystemService(DisplayManager::class.java)
    private fun screenW() = wm.currentWindowMetrics.bounds.width()
    // Paysage : 0 = masquée, 1 = notifications seulement, 2 = toujours (repris de l'ancien réglage « Masquer en paysage »)
    private fun landMode() = Prefs.int(ctx, "land_mode", if (Prefs.bool(ctx, "hide_landscape", true)) 0 else 2)
    private fun landNotif() = landscape && landMode() == 1
    private fun hiddenByOrientation() = landscape && landMode() == 0
    /** Réglage de taille : en paysage, la valeur « land_ » remplace celle du portrait si elle existe. */
    private fun sized(key: String, def: Int): Int {
        val v = Prefs.int(ctx, key, def)
        return if (landscape) Prefs.int(ctx, "land_$key", v) else v
    }

    // Visibilité : par application (via le service d'accessibilité) et sur l'écran de verrouillage
    @Volatile private var fgPkg: String? = null
    private var userHidden = false
    private fun hiddenByApp(): Boolean {
        val p = fgPkg ?: return false
        return !Prefs.bool(ctx, "app_vis_$p", true)
    }
    private fun hiddenByLock(): Boolean =
        !Prefs.bool(ctx, "lock_vis", true) &&
            ctx.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true
    private fun hiddenByUser() = hiddenByOrientation() || hiddenByApp() || hiddenByLock()

    fun setForeground(pkg: String) { fgPkg = pkg; refresh() }
    fun refresh() {
        h.post {
            val now = hiddenByUser()
            if (now != userHidden) { userHidden = now; render() }
        }
    }
    private val dispListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {}
        override fun onDisplayRemoved(displayId: Int) {}
        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) return
            val rot = dispMgr.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            val l = rot == Surface.ROTATION_90 || rot == Surface.ROTATION_270
            if (l != landscape) {
                landscape = l; expanded = false; detectCutout(); applyStyle()
                // Android met un instant à mettre à jour la caméra et l'écran après une rotation : on revérifie
                h.postDelayed({ detectCutout(); applyStyle() }, 600)
            }
        }
    }
    private var camD = 0
    private var baseCw = 0
    private var baseCh = 0
    private var baseCx = 0f
    private var baseCy = 0f
    private val font = Fonts.dot(ctx)

    // Géométrie détectée
    private var gapW = 0     // largeur de la zone vide au centre (trou caméra + marge)
    private var topH = 0     // hauteur de la ligne principale
    private var autoX = 0    // décalage horizontal pour centrer sur la caméra
    private var autoY = 0    // position Y du haut de l'île

    private val live = LinkedHashMap<Integration, LiveItem>()
    // Tests (bouton ▶ des onglets APPS / ÉVÉN.) : un seul à la fois, toujours visible, courte durée
    private val testKeys = mutableSetOf<Integration>()
    private var pinned: Integration? = null
    private var menuOpen = false
    private val history = ArrayList<LiveItem>() // dernières notifications, la plus récente à la fin
    private var replay: Runnable? = null
    private var lastTapAt = 0L
    private var tapToggled = false
    private var tapPrevExpanded = false
    private var pendingOpen: Runnable? = null
    private val testTtlMs = 6000L
    private var targetW = 0
    private var targetH = 0
    private var limitsView: LimitsGuideView? = null
    private val hideLimitsRun = Runnable { hideLimits() }
    private val queue = ArrayDeque<Signal.Event>()
    private var current: Signal.Event? = null
    private var expanded = false
    private var animator: ValueAnimator? = null
    private lateinit var params: WindowManager.LayoutParams
    private var attached = false

    private val bg = GradientDrawable().apply { setColor(Color.BLACK) }

    private val dot = View(ctx).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) }
    }
    private val titleTv = MarqueeTv(ctx).apply {
        typeface = font; setTextColor(Color.WHITE); textSize = 12f; letterSpacing = 0.06f
        maxLines = 1; maxWidth = dp(140)
    }
    private val subTv = MarqueeTv(ctx).apply {
        typeface = font; setTextColor(0xFFB0B0B0.toInt()); textSize = 12f; letterSpacing = 0.06f
        maxLines = 1; maxWidth = dp(120)
    }
    private val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 100
        progressTintList = ColorStateList.valueOf(accent)
        progressBackgroundTintList = ColorStateList.valueOf(0xFF2A2A2A.toInt())
    }
    private val actionsRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }

    private val leftBox = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.START or Gravity.CENTER_VERTICAL
        setPadding(dp(16), 0, dp(6), 0)
    }
    private val rightBox = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END or Gravity.CENTER_VERTICAL
        setPadding(dp(6), 0, dp(16), 0)
    }
    private val gap = View(ctx)
    private val topRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
    private val below = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
        setPadding(0, 0, 0, 0)
    }
    private val content = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val pill = FrameLayout(ctx).apply {
        background = bg; clipToOutline = true; outlineProvider = ViewOutlineProvider.BACKGROUND
    }
    private val ring = ReticleView(ctx)
    private val camRing = CamRingView(ctx)
    private var camRingAdded = false
    private var ringWanted = false
    @Volatile private var guideOn = false

    private var flashing = false

    /** Lueur rouge pendant 3 s à l'allumage. */
    fun flashGlow() {
        h.postDelayed({
            flashing = true
            glow.color = 0xFFD71921.toInt(); glow.rebuild()
            render()
            h.postDelayed({ flashing = false; applyStyle(); render() }, 3000)
        }, 400)
    }

    /** Affiche le viseur de centrage (uniquement pendant l'écran « Taille et position »). */
    fun setGuide(on: Boolean) { guideOn = on; h.post { applyStyle(); if (on) showLimits(4000) else hideLimits() } }
    private lateinit var gd: GestureDetector
    private val root = object : FrameLayout(ctx) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            gd.onTouchEvent(ev)
            return super.dispatchTouchEvent(ev)
        }
    }
    private var suppressedKey: Any? = null
    private val shortcutMenu = ShortcutMenu(a11y ?: ctx, wm)
    private val batteryMenu = BatteryMenu(a11y ?: ctx, wm)

    // ── Style "Expressive" : pochette ronde, carte musique, lueur ──
    private var userBg = Color.BLACK
    private var curBg = Color.BLACK
    private var bgAnim: ValueAnimator? = null
    private var mediaItem: LiveItem? = null
    private var lastArt: Bitmap? = null
    private var artDom = 0
    private val spinLoop = Loop(9000, 40L) { artIv.rotation = it * 360f }

    private val artIv = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setOval(0, 0, v.width, v.height) }
        }
    }
    private val glow = GlowView(ctx).apply { visibility = View.GONE }
    /** Style commun de toutes les cartes : petit libellé rouge en majuscules (police points). */
    private fun cardLabelStyle(tv: TextView) = tv.apply {
        typeface = font; textSize = 10.5f; letterSpacing = 0.14f; maxLines = 1
        ellipsize = TextUtils.TruncateAt.END; setTextColor(accent)
    }
    private val mLabel = cardLabelStyle(TextView(ctx))
    private val mTitle = MarqueeTv(ctx).apply {
        typeface = Typeface.create(font, Typeface.BOLD); setTextColor(Color.WHITE); textSize = 17f; letterSpacing = 0.02f
        maxLines = 1
    }
    private val mArtist = MarqueeTv(ctx).apply {
        typeface = font; setTextColor(0xB0FFFFFF.toInt()); textSize = 11f; letterSpacing = 0.04f
        maxLines = 1
    }
    private val mSlider = NSliderView(ctx)
    private val mDot = View(ctx).apply { background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(accent) } }
    private val eqCard = EqView(ctx)
    private val tLeft = TextView(ctx).apply { typeface = font; textSize = 10f; setTextColor(0xB0FFFFFF.toInt()); maxLines = 1; gravity = Gravity.START }
    private val tRight = TextView(ctx).apply { typeface = font; textSize = 10f; setTextColor(0xB0FFFFFF.toInt()); gravity = Gravity.END; maxLines = 1 }
    /** Ligne de progression : temps écoulé · onde · temps restant. */
    private val timesRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun glyphBtn(kind: Int, bgCol: Int, tint: Int): FrameLayout = FrameLayout(ctx).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bgCol) }
        addView(GlyphView(ctx, kind).apply { this.tint = tint }, FrameLayout.LayoutParams(-1, -1))
    }
    private val prevBtn = glyphBtn(GlyphView.PREV, 0xFF1C1C1C.toInt(), Color.WHITE)
    private val playBtn = glyphBtn(GlyphView.PAUSE, 0xFFD71921.toInt(), Color.WHITE)
    private val nextBtn = glyphBtn(GlyphView.NEXT, 0xFF1C1C1C.toInt(), Color.WHITE)
    private val ctrlRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
    private val mediaPanel = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE; setPadding(dp(18), dp(12), dp(18), dp(10)) }
    private val ticker = Runnable { updateMediaProgress() }
    private var inCard = false
    private var cardItem: LiveItem? = null
    private val capIcon = GlyphView(ctx, GlyphView.DOT).apply { visibility = View.GONE }
    /** Petite icône d'état à droite de la capsule (✓ activé, ✕ désactivé) à la place du texte. */
    private val stateIcon = GlyphView(ctx, GlyphView.CHECK).apply { visibility = View.GONE }
    private val cardArt = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; setBackgroundColor(0x22FFFFFF); clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(10).toFloat()) }
        }
    }
    private val mediaHeadRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val mediaHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val mediaText = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val liquid = LiquidView(ctx).apply { visibility = View.GONE }
    private val cBig = MarqueeTv(ctx).apply {
        typeface = Typeface.create(font, Typeface.BOLD); setTextColor(Color.WHITE); textSize = 34f; letterSpacing = 0.02f
        maxLines = 1
    }
    private val cLabel = cardLabelStyle(TextView(ctx))
    private val cSub = MarqueeTv(ctx).apply {
        typeface = font; textSize = 10.5f; letterSpacing = 0.06f; setTextColor(0xB0FFFFFF.toInt())
        maxLines = 1; gravity = Gravity.END
    }
    private val cStats = TextView(ctx).apply { typeface = font; textSize = 11f; setTextColor(0xB0FFFFFF.toInt()); gravity = Gravity.END; setLineSpacing(0f, 1.1f) }
    private val cBody = FxTextView(ctx).apply {
        typeface = font; textSize = 12f; setTextColor(0xB0FFFFFF.toInt()); maxLines = 4
        ellipsize = TextUtils.TruncateAt.END; visibility = View.GONE
    }
    private val cIcon = GlyphView(ctx, GlyphView.HOURGLASS)
    private val cPower = glyphBtn(GlyphView.POWER, 0xFFD71921.toInt(), Color.WHITE)
    private val cSlider = NSliderView(ctx).apply { visibility = View.GONE }
    /** Boutons d'action de la carte (appel : Refuser / Répondre). */
    private val cButtons = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; visibility = View.GONE }
    /** En-tête commun : icône + libellé rouge à gauche, info grise à droite. */
    private val cHead = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val cRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val cardContent = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(14), dp(18), dp(14)) }
    private val cardPanel = FrameLayout(ctx).apply { visibility = View.GONE; minimumHeight = dp(120) }
    private val dimRun = Runnable { root.animate().alpha(0.55f).setDuration(4000).start() }

    private val endEvent = Runnable { if (suppressedKey === current) suppressedKey = null; current = null; next() }
    private val collapse = Runnable { expanded = false; render() }

    init {
        gd = GestureDetector(ctx, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                val dy = e2.y - (e1?.y ?: e2.y)
                if (Math.abs(dy) > dp(18) && Math.abs(vy) > Math.abs(vx)) {
                    if (dy < 0) swipeUp() else swipeDown()
                    return true
                }
                val dx = e2.x - (e1?.x ?: e2.x)
                if (Math.abs(dx) > dp(24) && Math.abs(vx) > Math.abs(vy)) {
                    swipeSide(dx < 0)
                    return true
                }
                return false
            }
        })
        root.setPadding(dp(12), 0, dp(12), dp(8))
        detectCutout()
        computeGeometry()
        val mp = ViewGroup.LayoutParams.MATCH_PARENT
        val wc = ViewGroup.LayoutParams.WRAP_CONTENT

        leftBox.addView(artIv, LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) })
        leftBox.addView(capIcon, LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(8) })
        leftBox.addView(dot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(8) })
        leftBox.addView(titleTv)
        rightBox.addView(subTv)
        rightBox.addView(eq, LinearLayout.LayoutParams(dp(30), dp(22)))
        rightBox.addView(stateIcon, LinearLayout.LayoutParams(dp(22), dp(22)))
        topRow.addView(leftBox, LinearLayout.LayoutParams(0, topH, 1f))
        topRow.addView(gap, LinearLayout.LayoutParams(gapW, topH))
        topRow.addView(rightBox, LinearLayout.LayoutParams(0, topH, 1f))

        below.addView(bar, LinearLayout.LayoutParams(mp, dp(3)).apply { marginStart = dp(18); marginEnd = dp(18) })
        below.addView(actionsRow, LinearLayout.LayoutParams(wc, wc).apply { topMargin = dp(8); bottomMargin = dp(12) })
        // Carte musique, même mise en page que les autres cartes : en-tête rouge, gros titre, curseur, boutons
        mediaHeadRow.addView(mDot, LinearLayout.LayoutParams(dp(7), dp(7)).apply { marginEnd = dp(8) })
        mediaHeadRow.addView(mLabel, LinearLayout.LayoutParams(0, wc, 1f))
        mediaHeadRow.addView(eqCard, LinearLayout.LayoutParams(dp(20), dp(12)))
        mediaPanel.addView(mediaHeadRow, LinearLayout.LayoutParams(mp, wc))
        mediaText.addView(mTitle, LinearLayout.LayoutParams(mp, wc))
        mediaText.addView(mArtist, LinearLayout.LayoutParams(mp, wc))
        mediaHead.addView(cardArt, LinearLayout.LayoutParams(dp(40), dp(40)))
        mediaHead.addView(mediaText, LinearLayout.LayoutParams(0, wc, 1f).apply { marginStart = dp(12) })
        mediaPanel.addView(mediaHead, LinearLayout.LayoutParams(mp, wc).apply { topMargin = dp(8) })
        timesRow.addView(tLeft, LinearLayout.LayoutParams(dp(36), wc))
        timesRow.addView(mSlider, LinearLayout.LayoutParams(0, dp(20), 1f))
        timesRow.addView(tRight, LinearLayout.LayoutParams(dp(36), wc))
        mediaPanel.addView(timesRow, LinearLayout.LayoutParams(mp, dp(20)).apply { topMargin = dp(4) })
        ctrlRow.addView(prevBtn, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(16) })
        ctrlRow.addView(playBtn, LinearLayout.LayoutParams(dp(42), dp(42)))
        ctrlRow.addView(nextBtn, LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginStart = dp(16) })
        mediaPanel.addView(ctrlRow, LinearLayout.LayoutParams(mp, wc).apply { topMargin = dp(2) })
        listOf(prevBtn, nextBtn).forEach { (it.background as GradientDrawable).setStroke(dp(1), 0xFF2B2B2B.toInt()) }
        below.addView(mediaPanel, LinearLayout.LayoutParams(mp, wc))
        cHead.addView(cIcon, LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(8) })
        cHead.addView(cLabel, LinearLayout.LayoutParams(0, wc, 1f))
        cHead.addView(cSub, LinearLayout.LayoutParams(wc, wc).apply { marginStart = dp(8) })
        cRow.addView(cBig, LinearLayout.LayoutParams(0, wc, 1f))
        cRow.addView(cStats, LinearLayout.LayoutParams(wc, wc).apply { marginStart = dp(8) })
        cRow.addView(cPower, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginStart = dp(10) })
        cardContent.addView(cHead, LinearLayout.LayoutParams(mp, wc))
        cardContent.addView(cRow, LinearLayout.LayoutParams(mp, wc).apply { topMargin = dp(8) })
        cardContent.addView(cBody, LinearLayout.LayoutParams(mp, wc).apply { topMargin = dp(6) })
        cardContent.addView(cSlider, LinearLayout.LayoutParams(mp, dp(24)).apply { topMargin = dp(8) })
        cardContent.addView(cButtons, LinearLayout.LayoutParams(mp, dp(42)).apply { topMargin = dp(10) })
        cardPanel.addView(liquid, FrameLayout.LayoutParams(mp, mp))
        cardPanel.addView(cardContent, FrameLayout.LayoutParams(mp, wc, Gravity.CENTER_VERTICAL))
        below.addView(cardPanel, LinearLayout.LayoutParams(mp, wc))
        listOf(prevBtn, playBtn, nextBtn, cPower).forEach { addPress(it) }
        cPower.setOnClickListener { cardItem?.card?.action?.invoke(); keepExpanded() }
        cSlider.onSeek = { f -> cardItem?.card?.onLevel?.invoke(f); keepExpanded() }
        cSlider.onDrag = { f ->
            // Le libellé suit le doigt (« 70 % INTENSITÉ »)
            cardItem?.card?.levelSuffix?.let { suf -> Scramble.set(cLabel, "${(f * 100).toInt()} % $suf", animate = false) }
        }
        prevBtn.setOnClickListener { mediaItem?.controls?.prev?.invoke(); keepExpanded() }
        playBtn.setOnClickListener { mediaItem?.controls?.toggle?.invoke(); keepExpanded() }
        nextBtn.setOnClickListener { mediaItem?.controls?.next?.invoke(); keepExpanded() }
        mSlider.onSeek = { f ->
            val m = mediaItem
            if (m != null && m.durMs > 0) m.controls?.seek?.invoke((f * m.durMs).toLong())
            keepExpanded()
        }
        content.addView(topRow, LinearLayout.LayoutParams(mp, topH))
        content.addView(below, LinearLayout.LayoutParams(mp, wc))
        pill.addView(content, FrameLayout.LayoutParams(mp, wc, Gravity.TOP))
        pill.addView(glow, FrameLayout.LayoutParams(mp, mp))
        pill.addView(ring, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        root.addView(pill, FrameLayout.LayoutParams(gapW + dp(40), topH))
        bg.cornerRadius = topH / 2f
        applyStyle()
        root.visibility = View.INVISIBLE

        pill.setOnClickListener {
            val dblOn = Prefs.bool(ctx, "dbl_shot", true)
            val dblMs = android.view.ViewConfiguration.getDoubleTapTimeout().toLong()
            val now = SystemClock.uptimeMillis()
            if (dblOn && now - lastTapAt <= dblMs) {
                // Double appui : on annule l'effet du premier appui, puis capture d'écran
                lastTapAt = 0L
                pendingOpen?.let { r -> h.removeCallbacks(r) }; pendingOpen = null
                if (tapToggled) { expanded = tapPrevExpanded; h.removeCallbacks(collapse); tapToggled = false; render() }
                takeScreenshot()
                return@setOnClickListener
            }
            lastTapAt = now
            tapToggled = false
            val item = topLive()
            if (current != null || item == null || item.integration == suppressedKey) return@setOnClickListener
            Haptics.pulse(ctx, "gesture")
            press()
            if (item.actions.isNotEmpty() || item.card != null) {
                tapPrevExpanded = expanded; tapToggled = true
                expanded = !expanded
                h.removeCallbacks(collapse)
                if (expanded && item.card?.stayOpen != true) h.postDelayed(collapse, 10000)
                render()
            } else {
                val open = item.open
                if (open != null) {
                    // On attend la fin du délai de double appui avant d'ouvrir l'application
                    if (dblOn) { val r = Runnable { open() }; pendingOpen = r; h.postDelayed(r, dblMs) } else open()
                }
            }
        }
        pill.setOnLongClickListener {
            if (current?.type == IslandEvent.LOW_BATTERY) openBatteryMenu()
            else if (!Prefs.bool(ctx, "long_menu", true)) topLive()?.open?.invoke() else openShortcutMenu()
            true
        }
    }

    /** Place et taille des menus d'appui long : exactement celles de la carte (réglages « max de la carte »). */
    private fun menuFrame(): MenuFrame {
        val y = cardTop()
        val room = wm.currentWindowMetrics.bounds.height() - y - dp(8)
        return MenuFrame(baseX(), y, maxCardW(), minOf(cardHPx, room), cornerPx)
    }

    private fun openBatteryMenu() {
        Haptics.pulse(ctx, "gesture")
        Sfx.play(ctx, R.raw.sfx_menu)
        press()
        batteryMenu.onClose = { menuOpen = false; root.visibility = View.VISIBLE; render(); updateCamRing() }
        batteryMenu.open(params.type, menuFrame())
        if (batteryMenu.isOpen) { menuOpen = true; root.visibility = View.INVISIBLE; updateCamRing() }
    }

    private fun openShortcutMenu() {
        val open = if (current == null) topLive()?.takeIf { it.integration != suppressedKey }?.open else null
        val ids = (if (open != null) listOf("open") else emptyList()) + Shortcuts.list(ctx)
        if (ids.isEmpty()) return
        Haptics.pulse(ctx, "gesture")
        Sfx.play(ctx, R.raw.sfx_menu)
        press()
        shortcutMenu.onClose = { menuOpen = false; root.visibility = View.VISIBLE; render(); updateCamRing() }
        shortcutMenu.open(ids, params.type, menuFrame()) { id ->
            if (id == "open") open?.invoke() else Shortcuts.run(ctx, id) { takeScreenshot() }
        }
        // Menu ouvert : l'île disparaît, seul le cercle rouge reste autour de la caméra
        if (shortcutMenu.isOpen) { menuOpen = true; root.visibility = View.INVISIBLE; updateCamRing() }
    }

    // Dernière mesure valide du trou de la caméra en portrait : sert de secours si Android renvoie
    // une valeur vide ou transitoire (juste après une rotation, par exemple).
    private var goodCw = 0
    private var goodCh = 0
    private var goodCx = 0f
    private var goodCy = 0f

    // Centre et diamètre réels du trou (pour le cercle)
    private var holeX = 0f
    private var holeY = 0f
    private var holeD = 0

    private fun detectHole() {
        if (landscape) return
        val path = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.cutout?.cutoutPath
        val b = RectF()
        path?.computeBounds(b, true)
        if (!b.isEmpty && b.width() < screenW() / 2f && b.top < dp(80)) {
            holeD = minOf(b.width(), b.height()).toInt()
            holeX = b.centerX()
            // Certains téléphones déclarent un rectangle qui part du bord haut : le trou est tout en bas
            holeY = if (b.height() > b.width() * 1.15f) b.bottom - b.width() / 2f else b.centerY()
        } else {
            holeD = minOf(baseCw, baseCh); holeX = baseCx; holeY = baseCy
        }
    }

    /** Lit la taille et la position brutes du trou de la caméra. */
    private fun detectCutout() {
        val disp = ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
        val r = disp?.cutout?.boundingRectTop
        if (r != null && !r.isEmpty) {
            baseCw = r.width(); baseCh = r.height()
            baseCx = r.exactCenterX(); baseCy = r.top + minOf(r.height(), dp(30)) / 2f
            if (!landscape) { goodCw = baseCw; goodCh = baseCh; goodCx = baseCx; goodCy = baseCy }
        } else if (!landscape && goodCw > 0) {
            baseCw = goodCw; baseCh = goodCh; baseCx = goodCx; baseCy = goodCy
        } else {
            baseCw = dp(26); baseCh = dp(26); baseCx = screenW() / 2f; baseCy = dp(24).toFloat()
        }
    }

    /** Géométrie finale : trou caméra (borné) + réglages de taille de l'utilisateur. */
    private fun computeGeometry() {
        cacheStyle()
        detectHole()
        scale = sized("size_pct", Defaults.SIZE_PCT) / 100f
        val cw = baseCw.coerceIn(dp(8), dp(44))
        val ch = baseCh.coerceIn(dp(8), dp(30))
        camD = cw + dp(4)
        // En paysage la caméra est sur le côté : pas besoin de réserver sa place au milieu de l'île
        gapW = if (landscape) dp(12) else cw + dp(6 + Prefs.int(ctx, "gap_adj", Defaults.GAP_ADJ))
        topH = maxOf((dp(32) * scale).toInt() + dp(sized("h_adj", Defaults.H_ADJ)), ch + dp(4))
        autoX = if (landscape) 0 else (baseCx - screenW() / 2f).toInt()
        autoY = if (landscape) dp(8) else (baseCy - topH / 2f).toInt()
    }

    /** Couleur du visualiseur audio : le choix de l'utilisateur, sinon la couleur par défaut (pochette ou accent). */
    private fun eqColor(default: Int): Int = Prefs.int(ctx, "c_eq", 0).let { if (it != 0) it else default }

    /** Applique couleurs, contour, tailles. Appelée aussi en direct depuis les réglages. */
    fun applyStyle() {
        computeGeometry()
        accent = Prefs.int(ctx, "c_accent", 0xFFD71921.toInt())
        val text = Prefs.int(ctx, "c_text", Color.WHITE)
        val sub = (text and 0x00FFFFFF) or (0xB0 shl 24)
        titleTv.setTextColor(text); titleTv.textSize = maxOf(8f, 12f * scale)
        subTv.setTextColor(sub); subTv.textSize = maxOf(8f, 12f * scale)
        val tmax = (dp(84) * scale.coerceAtLeast(0.8f)).toInt()
        titleTv.maxWidth = tmax; subTv.maxWidth = tmax
        (dot.background as GradientDrawable).setColor(accent)
        (dot.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = (dp(7) * scale).toInt().coerceAtLeast(dp(4)); it.height = it.width }
        bar.progressTintList = ColorStateList.valueOf(accent)
        eq.color = eqColor(accent)
        if (!flashing) glow.color = Prefs.int(ctx, "c_glow", 0xFFD71921.toInt()); glow.rebuild()
        mTitle.setTextColor(text); mArtist.setTextColor(sub); tLeft.setTextColor(sub); tRight.setTextColor(sub)
        (mDot.background as GradientDrawable).setColor(accent); eqCard.color = eqColor(accent); mSlider.color = accent
        (prevBtn.getChildAt(0) as GlyphView).tint = text; (nextBtn.getChildAt(0) as GlyphView).tint = text
        (playBtn.background as GradientDrawable).setColor(accent)
        cLabel.setTextColor(accent); mLabel.setTextColor(accent)
        cBig.setTextColor(text); cSub.setTextColor(sub); cStats.setTextColor(sub); cBody.setTextColor(sub)
        val artSz = (topH * 0.62f).toInt().coerceIn(dp(14), dp(32))
        // Icônes et égaliseur suivent la hauteur de l'île : jamais trop grands ni trop petits quand on change l'échelle
        val ic = (topH * 0.6f).toInt().coerceIn(dp(14), dp(28))
        (capIcon.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = ic; it.height = ic }
        (stateIcon.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = (ic * 0.92f).toInt(); it.height = it.width }
        (eq.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = (ic * 1.25f).toInt(); it.height = (ic * 0.92f).toInt() }
        (artIv.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = artSz; it.height = artSz }
        userBg = Prefs.int(ctx, "c_bg", Color.BLACK)
        setBg(targetBg(), false)
        bg.setStroke(dp(Prefs.int(ctx, "outline_w", 0)), Prefs.int(ctx, "c_outline", Color.WHITE))
        (leftBox.layoutParams as? LinearLayout.LayoutParams)?.height = topH
        (rightBox.layoutParams as? LinearLayout.LayoutParams)?.height = topH
        (gap.layoutParams as? LinearLayout.LayoutParams)?.let { it.width = gapW; it.height = topH }
        (topRow.layoutParams as? LinearLayout.LayoutParams)?.height = topH
        (ring.layoutParams as FrameLayout.LayoutParams).let {
            it.width = camD; it.height = camD; it.topMargin = ((topH - camD) / 2).coerceAtLeast(0)
        }
        ring.visibility = if (guideOn && !inCard) View.VISIBLE else View.GONE
        ring.requestLayout()
        camRing.color = accent
        topRow.requestLayout()
        if (attached) { applyOffsets(); runCatching { wm.updateViewLayout(root, params) }; render() }
        updateLimits()
        updateCamRing()
    }

    private fun setCamRing(on: Boolean) {
        ringWanted = on
        updateCamRing()
    }

    /**
     * Le cercle a sa propre fenêtre, placée sur le trou de la caméra en coordonnées écran :
     * il ne suit donc plus la carte quand elle descend. La fenêtre n'existe que lorsqu'il est affiché.
     */
    private fun updateCamRing() {
        val preview = guideOn && Prefs.bool(ctx, "cam_ring", true)
        if (!(ringWanted || menuOpen || preview) || landscape || userHidden || !attached || Loop.paused) {
            camRing.spin(false)
            if (camRingAdded) { runCatching { wm.removeViewImmediate(camRing) }; camRingAdded = false }
            return
        }
        val diameter = (holeD + dp(8 + Prefs.int(ctx, "ring_size", Defaults.RING_SIZE))).coerceAtLeast(dp(10))
        val stroke = d * Prefs.int(ctx, "ring_w", Defaults.RING_W)
        camRing.stroke = stroke
        val size = diameter + (stroke * 2f).toInt()
        val lp = WindowManager.LayoutParams(
            size, size,
            if (a11y != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        lp.x = Math.round(holeX - size / 2f) + dp(Prefs.int(ctx, "ring_x", Defaults.RING_X))
        lp.y = Math.round(holeY - size / 2f) + dp(Prefs.int(ctx, "ring_y", Defaults.RING_Y))
        // Sans cela, Android bloque les touchers qui traversent une fenêtre superposée classique
        if (a11y == null) lp.alpha = 0.8f
        if (camRingAdded) runCatching { wm.updateViewLayout(camRing, lp) }
        else camRingAdded = runCatching { wm.addView(camRing, lp) }.isSuccess
        camRing.spin(!reduceAnim())
    }

    /** Réapplique la fréquence d'images choisie, sans recréer l'île. */
    fun applyFps() {
        if (!::params.isInitialized) return
        params.preferredRefreshRate = refreshRate()
        if (attached) runCatching { wm.updateViewLayout(root, params) }
    }

    private fun refreshRate() = if (Fps.saved(ctx) > 0) Fps.target(ctx) else 0f

    private val power = ctx.getSystemService(android.os.PowerManager::class.java)
    private var powerSave = false
    private val powerRx = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            powerSave = power.isPowerSaveMode
            Loop.saving = powerSave
            val off = !power.isInteractive
            if (!off) h.postDelayed({ replayPendingFx() }, 600)
            if (off == Loop.paused) return
            Loop.paused = off
            if (off) h.removeCallbacks(ticker) else updateMediaProgress()
            updateCamRing()
        }
    }

    fun attach() {
        if (IslandService.startGlow) { IslandService.startGlow = false; flashGlow() }
        powerSave = power.isPowerSaveMode
        Loop.saving = powerSave
        Loop.paused = !power.isInteractive
        ContextCompat.registerReceiver(ctx, powerRx, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
            addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            if (a11y != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        // Automatique : on n'impose rien, l'écran peut redescendre en fréquence (batterie)
        lp.preferredRefreshRate = refreshRate()
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        params = lp
        val rot = dispMgr.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        landscape = rot == Surface.ROTATION_90 || rot == Surface.ROTATION_270
        if (landscape) detectCutout()
        dispMgr.registerDisplayListener(dispListener, h)
        computeGeometry()
        applyOffsets()
        ensureAttached()
        render()
    }

    /** Ajoute la fenêtre si elle n'y est pas (et le dit dans logcat si ça échoue). */
    private fun ensureAttached(): Boolean {
        if (root.isAttachedToWindow || attached) return true
        return runCatching { wm.addView(root, params); attached = true }
            .onFailure { android.util.Log.e("NothingIsland", "addView overlay a échoué", it) }
            .isSuccess
    }

    /** Décalage horizontal de l'île par rapport au centre de l'écran (hors secousse). */
    private fun baseX(): Int {
        val lim = (screenW() / 2 - dp(24)).coerceAtLeast(0)
        return (autoX + if (landscape) 0 else dp(Prefs.int(ctx, "adj_x", Defaults.ADJ_X))).coerceIn(-lim, lim)
    }
    private fun baseY() = maxOf(0, autoY + dp(if (landscape) Prefs.int(ctx, "land_adj_y", 0) else Prefs.int(ctx, "adj_y", Defaults.ADJ_Y)))

    private fun applyOffsets() {
        params.x = baseX()
        params.y = baseY()
    }

    /**
     * Largeur max réelle de l'île : on respecte la marge d'écran des DEUX côtés
     * (l'île est centrée sur la caméra, pas forcément sur l'écran) et le % max choisi.
     */
    private fun maxIslandW(): Int {
        val sw = screenW()
        val cx = sw / 2 + baseX()
        val room = 2 * (minOf(cx, sw - cx) - edgePx)
        // Le réglage « Largeur » (len_adj) élargit aussi le plafond : sinon, dès que l'île a du contenu,
        // elle est déjà au plafond (% max) et le curseur ne change plus rien.
        val extra = dp(sized("len_adj", Defaults.LEN_ADJ)).coerceAtLeast(0)
        val pct = if (maxWPct < 100) sw * maxWPct / 100 + extra else Int.MAX_VALUE
        return maxOf(minOf(room, pct), gapW + dp(24), minContentW)
    }

    /**
     * Largeur max réelle de la CARTE : indépendante de la « largeur max de l'île » (%).
     * Seules la marge d'écran (des deux côtés de la caméra) et le réglage « Largeur max de la carte » la limitent.
     */
    private fun maxCardW(): Int {
        val sw = screenW()
        val cx = sw / 2 + baseX()
        val room = 2 * (minOf(cx, sw - cx) - edgePx)
        return maxOf(minOf(room, cardWPx), dp(160))
    }

    // ───────── Visuel des limites (directement sur l'île) ─────────
    fun showLimits(ms: Long = 3500) {
        h.post {
            if (!attached) return@post
            if (limitsView == null) {
                val v = LimitsGuideView(ctx)
                val lp = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    if (a11y != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT,
                )
                lp.gravity = Gravity.TOP or Gravity.START
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                if (runCatching { wm.addView(v, lp) }.isSuccess) limitsView = v else return@post
            }
            updateLimits()
            h.removeCallbacks(hideLimitsRun)
            if (!Prefs.bool(ctx, "limits_live", false)) h.postDelayed(hideLimitsRun, ms)
        }
    }

    fun hideLimits() {
        h.removeCallbacks(hideLimitsRun)
        limitsView?.let { v -> runCatching { wm.removeView(v) } }
        limitsView = null
    }

    private fun updateLimits() {
        val v = limitsView ?: return
        val sw = screenW().toFloat()
        val iw = maxIslandW()
        val cw = maxCardW()
        v.cx = sw / 2f + baseX()
        v.islandTop = baseY().toFloat(); v.islandH = topH.toFloat(); v.islandW = iw.toFloat()
        v.cardTop = cardTop().toFloat(); v.cardW = cw.toFloat(); v.cardH = cardHPx.toFloat()
        v.edge = edgePx.toFloat(); v.corner = cornerPx; v.accent = accent
        v.islandLabel = "ISLAND MAX " + (iw / d).toInt() + " dp" + if (maxWPct < 100) " · $maxWPct %" else ""
        v.cardLabel = "CARTE MAX " + (cw / d).toInt() + " × " + (cardHPx / d).toInt() + " dp"
        v.invalidate()
    }

    fun reposition() {
        applyOffsets()
        if (attached) runCatching { wm.updateViewLayout(root, params) }
    }

    fun detach() {
        runCatching { dispMgr.unregisterDisplayListener(dispListener) }
        runCatching { ctx.unregisterReceiver(powerRx) }
        guideOn = false
        setCamRing(false)
        listOf(breatheLoop, wiggleLoop, iconLoop).forEach { it.stop() }
        spinLoop.stop(); eq.stop(); eqCard.stop(); glow.setRunning(false); liquid.setRunning(false)
        hideLimits()
        shortcutMenu.close()
        batteryMenu.close()
        h.removeCallbacksAndMessages(null)
        animator?.cancel()
        ScreenFxPlayer.stop(wm)
        runCatching { wm.removeView(root) }
        attached = false
    }

    // ───────── Signaux ─────────
    fun handle(s: Signal) {
        when (s) {
            is Signal.Event -> {
                if (!s.force && landNotif()) return
                if (!s.force && (!Prefs.bool(ctx, "events_master") || !Prefs.eventOn(ctx, s.type))) return
                if (s.force) {
                    // Test : remplace tout de suite ce qui est affiché au lieu de s'empiler derrière
                    h.removeCallbacks(endEvent); queue.clear(); current = null
                    suppressedKey = null; expanded = false; h.removeCallbacks(collapse)
                }
                queue.addLast(s)
                if (current == null) next()
            }
            is Signal.Live -> {
                val it = s.item
                if (!s.force && (!Prefs.bool(ctx, "integrations_master") || !Prefs.integrationOn(ctx, it.integration))) return
                var ttl = it.ttlMs
                if (s.force) {
                    // Test : on retire le test précédent, on prend la place, et ça disparaît vite
                    testKeys.filter { k -> k != it.integration }.forEach { k -> live.remove(k) }
                    testKeys.clear(); testKeys.add(it.integration)
                    pinned = it.integration
                    h.removeCallbacks(endEvent); queue.clear(); current = null
                    suppressedKey = null; expanded = false; h.removeCallbacks(collapse)
                    ttl = if (ttl > 0) minOf(ttl, testTtlMs) else testTtlMs
                }
                // Nouvelle notification (message, appel, rappel, code) : elle passe devant l'événement affiché au lieu d'attendre sa fin
                if (it.urgent && !s.force && testKeys.isEmpty()) {
                    if (current != null) { h.removeCallbacks(endEvent); queue.clear(); current = null }
                    pinned = it.integration
                }
                if (it.urgent && it.integration != Integration.CALLS) {
                    history.removeAll { old -> old.title == it.title && old.subtitle == it.subtitle }
                    history.add(it)
                    if (history.size > 10) history.removeAt(0)
                }
                val prev = live[it.integration]
                live[it.integration] = it
                // Mise à jour identique à ce qui est déjà affiché (la navigation en envoie en continu) : rien à redessiner
                if (!s.force && prev != null && ttl == 0L && sameVisual(prev, it)) return
                // Appel entrant : la carte s'ouvre toute seule (une fois par état : entrant, puis en cours)
                val cd = it.card
                if (cd != null && cd.autoOpen && !landNotif() && it.integration != suppressedKey && (prev == null || prev.card?.label != cd.label)) {
                    expanded = true; h.removeCallbacks(collapse)
                    // Navigation : la carte se replie seule, le guidage continue dans la capsule
                    if (it.integration == Integration.NAVIGATION) h.postDelayed(collapse, 6000)
                }
                if (ttl > 0) h.postDelayed({
                    if (live[it.integration] === it) {
                        live.remove(it.integration); testKeys.remove(it.integration)
                        if (pinned == it.integration) pinned = null
                        if (suppressedKey == it.integration) suppressedKey = null
                        if (live.isEmpty()) expanded = false
                        render()
                    }
                }, ttl)
                if (current == null) render()
                // Effets façon iPhone : seulement pour un nouveau message réellement affiché
                if (it.integration == Integration.MESSAGES && (s.force || prev == null || prev.title != it.title || prev.card?.body != cd?.body)) playMessageFx(it)
            }
            is Signal.Clear -> {
                if (s.integration == Integration.MESSAGES) pendingFx = null
                live.remove(s.integration); testKeys.remove(s.integration)
                if (pinned == s.integration) pinned = null
                if (suppressedKey == s.integration) suppressedKey = null
                if (live.isEmpty()) expanded = false
                if (current == null) render()
            }
        }
    }

    // Message à effet arrivé écran éteint ou verrouillé : on le rejoue au retour sur le téléphone
    private var pendingFx: LiveItem? = null
    private var pendingFxAt = 0L

    private fun screenLocked() = ctx.getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked

    private fun replayPendingFx() {
        val item = pendingFx ?: return
        if (!power.isInteractive || (screenLocked() && hiddenByLock())) return
        pendingFx = null
        if (android.os.SystemClock.elapsedRealtime() - pendingFxAt > 10 * 60_000L) return
        // prev == null dans handle() : le message s'affiche à nouveau et joue son effet
        live.remove(Integration.MESSAGES)
        handle(Signal.Live(item))
    }

    private fun playMessageFx(item: LiveItem) {
        cBody.stop()
        if (!Prefs.bool(ctx, "msg_fx", true) || reduceAnim()) return
        pendingFx = null
        if (!power.isInteractive || (screenLocked() && hiddenByLock())) {
            val text = item.card?.body
            if (item.card?.buttons?.isEmpty() == true && text != null && MessageFxDetector.detect(text) != null) {
                pendingFx = item; pendingFxAt = android.os.SystemClock.elapsedRealtime()
            }
            return
        }
        if (hiddenByUser() || landNotif()) return
        if (current != null || cardItem !== item && topLive() !== item) return
        val card = item.card ?: return
        val body = card.body ?: return
        // Les codes de connexion ont des boutons : pas d'effet dessus
        if (card.buttons.isNotEmpty()) return
        val fx = MessageFxDetector.detect(body) ?: return
        // La carte s'ouvre pour montrer le message, puis se replie
        expanded = true; h.removeCallbacks(collapse)
        render()
        h.postDelayed(collapse, 7000)
        h.postDelayed({
            if (live[Integration.MESSAGES] !== item || !inCard) return@postDelayed
            cBody.play(fx.letters)
            fx.screen?.let {
                val type = if (a11y != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                ScreenFxPlayer.play(a11y ?: ctx, wm, type, it, body, cardTop() + dp(160))
            }
        }, animMs() + 200)
    }

    private fun sameVisual(a: LiveItem, b: LiveItem): Boolean {
        if (a.integration == Integration.MEDIA || a.integration != b.integration) return false
        if (a.title != b.title || a.subtitle != b.subtitle || a.progress != b.progress || a.art !== b.art) return false
        if (a.actions.size != b.actions.size || a.actions.indices.any { i -> a.actions[i].label != b.actions[i].label }) return false
        val x = a.card; val y = b.card
        if (x == null || y == null) return x == null && y == null
        return x.big == y.big && x.label == y.label && x.sub == y.sub && x.compact == y.compact && x.body == y.body &&
            x.icon == y.icon && x.fill == y.fill && x.level == y.level && x.stats == y.stats && x.ring == y.ring &&
            x.buttons.size == y.buttons.size && x.buttons.indices.all { i -> x.buttons[i].label == y.buttons[i].label }
    }

    private fun next() {
        h.removeCallbacks(endEvent)
        val e = queue.removeFirstOrNull()
        current = e
        render()
        if (e != null) h.postDelayed(endEvent, Prefs.int(ctx, "display_sec", 5) * 1000L)
    }

    /** Vraie notification : message, code, rappel, ou appel tant qu'il sonne. */
    private fun isNotif(i: LiveItem) = i.urgent && (i.integration != Integration.CALLS || i.card?.ring == true)

    private fun topLive(): LiveItem? {
        pinned?.let { p -> live[p]?.takeIf { !landNotif() || isNotif(it) }?.let { return it } }
        val order = Prefs.order(ctx)
        return live.values.filter { Prefs.integrationOn(ctx, it.integration) && (!landNotif() || isNotif(it)) }.minByOrNull { order.indexOf(it.integration) }
    }

    // ───────── Rendu ─────────
    private fun render() {
        if (hiddenByUser()) { shortcutMenu.close(); batteryMenu.close(); hide(); return }
        if (menuOpen) return
        var ev = current.takeUnless { landNotif() }
        var item = if (ev == null) topLive() else null
        if ((ev ?: item?.integration).let { it != null && it == suppressedKey }) { ev = null; item = null }
        val nowIdle = ev == null && item == null
        if (nowIdle && (landNotif() || !Prefs.bool(ctx, "idle_pill", true)) && !guideOn && !flashing) { hide(); return }

        val wantCard = !nowIdle && expanded && item != null && (item.integration == Integration.MEDIA || item.card != null)
        if (wantCard && exitingCard) cancelExitCard()
        if (wantCard && !inCard) enterCard() else if (!wantCard && inCard) { if (!exitingCard) exitCard(); return }

        val wasIdle = idleMode
        idleMode = nowIdle
        val key: Any? = ev ?: item?.integration
        var swap = false
        if (!nowIdle && key != lastKey) {
            // Déjà visible (autre notification) : on glisse d'un contenu à l'autre ; sinon, apparition complète
            if (!wasIdle && !inCard && root.visibility == View.VISIBLE && root.alpha > 0.05f) swap = true else pendingIn = true
        }
        lastKey = key
        val closing = nowIdle && !wasIdle && root.visibility == View.VISIBLE

        // Le texte se décode une fois la capsule assez ouverte pour qu'on le voie
        textDelay = if (morphFromCard) animMs() * 7 / 10 else if (swap) 60L else if (pendingIn || root.visibility != View.VISIBLE || root.alpha < 0.05f) animMs() * 4 / 10 else 40L
        if (nowIdle) { setBg(userBg, true); if (!closing) clearContent() } else fillContent(ev, item)
        glow.setRunning(flashing || nowIdle && Prefs.bool(ctx, "glow", false))
        glow.radius = bg.cornerRadius
        show()
        scheduleDim()
        resize(closing)
        if (swap) { Haptics.pulse(ctx, "open"); swapFx(); appearFx() }
    }

    private fun clearContent() {
        listOf(titleTv, subTv, mLabel, mTitle, mArtist, cLabel, cBig).forEach { Scramble.reset(it) }
        titleTv.text = ""; subTv.text = ""; subTv.visibility = View.GONE; titleTv.visibility = View.VISIBLE
        eqCard.stop(); ringWiggle(false); pulseIcon(false); cButtons.removeAllViews(); cButtons.visibility = View.GONE
        dot.scaleX = 1f; dot.scaleY = 1f
        dot.visibility = View.GONE
        artIv.visibility = View.GONE; updateSpin(false)
        eq.visibility = View.GONE; eq.stop()
        bar.visibility = View.GONE; actionsRow.visibility = View.GONE
        mediaPanel.visibility = View.GONE; mediaItem = null; h.removeCallbacks(ticker)
        setCamRing(false)
        cardPanel.visibility = View.GONE; cardItem = null; liquid.setRunning(false); capIcon.visibility = View.GONE; stateIcon.visibility = View.GONE
        if (inCard) leaveCardState()
        below.visibility = View.GONE
        breathe(false); countAnim?.cancel(); countAnim = null; bigTarget = ""
        resetContentFx()
    }

    private fun resetContentFx() {
        content.animate().cancel(); leftBox.animate().cancel(); rightBox.animate().cancel()
        content.alpha = 1f; leftBox.translationX = 0f; rightBox.translationX = 0f
    }

    private fun keepExpanded() {
        h.removeCallbacks(collapse)
        h.postDelayed(collapse, 10000)
    }

    private fun setBg(target: Int, animate: Boolean) {
        bgAnim?.cancel()
        val from = curBg
        if (!animate || from == target) { curBg = target; bg.setColor(target); return }
        bgAnim = ValueAnimator.ofObject(ArgbEvaluator(), from, target).apply {
            duration = 350
            addUpdateListener { curBg = it.animatedValue as Int; bg.setColor(curBg) }
            start()
        }
    }

    /** Fond de la carte musique : couleur de la pochette assombrie (si activé), sinon la couleur choisie. */
    private fun targetBg(): Int =
        if (mediaPanel.visibility == View.VISIBLE && artDom != 0 && Prefs.bool(ctx, "dynamic_color", Defaults.DYNAMIC_COLOR))
            ColorUtils.blendARGB(artDom, Color.BLACK, 0.68f)
        else userBg

    private fun dominant(bm: Bitmap): Int = runCatching {
        Bitmap.createScaledBitmap(bm, 1, 1, true).getPixel(0, 0) or (0xFF shl 24)
    }.getOrDefault(0)

    private fun updateSpin(playing: Boolean) {
        if (playing && !powerSave && Prefs.bool(ctx, "spin_art", true)) {
            spinLoop.start()
        } else {
            spinLoop.stop()
            // Plus de rotation (réglage coupé ou pause) : la pochette est remise bien droite
            val r = ((artIv.rotation % 360f) + 360f) % 360f
            if (r != 0f) {
                artIv.animate().cancel()
                if (reduceAnim()) artIv.rotation = 0f
                else artIv.animate().setStartDelay(0).rotation(if (r > 180f) 360f else 0f).setDuration(260)
                    .withEndAction { artIv.rotation = 0f }.start()
            }
        }
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).toInt()
        return "%d:%02d".format(s / 60, s % 60)
    }

    private fun updateMediaProgress() {
        val m = mediaItem ?: return
        if (mediaPanel.visibility != View.VISIBLE) return
        if (m.durMs > 0 && m.posMs >= 0) {
            var pos = m.posMs
            if (m.playing) pos += ((SystemClock.elapsedRealtime() - m.stamp) * m.speed).toLong()
            pos = pos.coerceIn(0L, m.durMs)
            if (!mSlider.dragging) mSlider.fraction = pos.toFloat() / m.durMs
            tLeft.text = fmt(pos); tRight.text = "-" + fmt(m.durMs - pos)
        } else { mSlider.fraction = 0f; tLeft.text = ""; tRight.text = "" }
        mSlider.invalidate()
        h.removeCallbacks(ticker)
        if (m.playing && !Loop.paused) h.postDelayed(ticker, 1000)
    }

    private fun scheduleDim() {
        h.removeCallbacks(dimRun)
        if (Prefs.bool(ctx, "burnin", false)) h.postDelayed(dimRun, 90_000)
    }

    private fun fillContent(ev: Signal.Event?, item: LiveItem?) {
        var showBar = false
        var showActions = false
        var showMedia = false
        var showCard = false
        val isMedia = item?.integration == Integration.MEDIA
        val cd = item?.card
        val mediaWasShown = mediaPanel.visibility == View.VISIBLE
        val cardWasShown = cardPanel.visibility == View.VISIBLE
        (dot.background as GradientDrawable).setColor(tone(ev?.type))
        val cap = textCap()
        titleTv.maxWidth = cap; subTv.maxWidth = cap
        subTv.textSize = maxOf(8f, 12f * scale)
        subTv.setTextColor((Prefs.int(ctx, "c_text", Color.WHITE) and 0x00FFFFFF) or (0xB0 shl 24))
        titleTv.visibility = View.VISIBLE
        titleTv.textSize = maxOf(8f, 12f * scale)
        artIv.visibility = View.GONE
        capIcon.visibility = View.GONE; capIcon.clearFx(); cIcon.clearFx()
        dot.visibility = View.VISIBLE
        eq.visibility = View.GONE
        eq.color = eqColor(accent)
        mediaItem = if (isMedia) item else null
        cardItem = if (cd != null) item else null
        if (!isMedia) updateSpin(false)
        liquid.setRunning(false)
        stateIcon.visibility = View.GONE
        if (ev != null) {
            // Icône blanche à gauche, état ou appareil à droite
            val off = ev.type.name.endsWith("_OFF")
            type(titleTv, ""); titleTv.visibility = View.GONE
            dot.visibility = View.GONE
            capIcon.image = null; capIcon.kind = GlyphView.forEvent(ev.type)
            capIcon.alarm = false; capIcon.tint = tone(ev.type); capIcon.reversed = off
            capIcon.visibility = View.VISIBLE; capIcon.invalidate()
            val d = ev.detail
            when (ev.type) {
                // Le cadenas s'ouvre
                IslandEvent.DEVICE_UNLOCKED -> capIcon.animateOpen(!reduceAnim())
                IslandEvent.ADAPTIVE_ON, IslandEvent.ADAPTIVE_OFF -> capIcon.animateOpen(!reduceAnim(), ms = 900L)
                // Batterie faible : le remplissage descend et passe du vert au rouge
                IslandEvent.LOW_BATTERY -> (d?.filter { it.isDigit() }?.toIntOrNull() ?: 15).let { pct ->
                    val to = (pct / 100f).coerceIn(0.02f, 1f)
                    capIcon.alarm = true
                    capIcon.animateLevel((to + 0.45f).coerceAtMost(1f), to, !reduceAnim())
                }
                else -> {}
            }
            subTv.setTextColor(tone(ev.type))
            eventWord = d ?: ev.type.detail
            setSub(eventWord)
        } else if (item != null && isMedia) {
            val art = item.art
            if (art != null) {
                if (art !== lastArt) {
                    val firstArt = lastArt == null
                    lastArt = art; artIv.setImageBitmap(art); cardArt.setImageBitmap(art); artDom = dominant(art)
                    if (!firstArt || mediaWasShown) { popIn(cardArt); popIn(artIv) }
                }
            } else { lastArt = null; artDom = 0; cardArt.setImageDrawable(null) }
            val light = if (artDom != 0 && Prefs.bool(ctx, "dynamic_color", Defaults.DYNAMIC_COLOR)) ColorUtils.blendARGB(artDom, Color.WHITE, 0.6f) else accent
            eq.color = eqColor(light); eqCard.color = eqColor(light); mSlider.color = light; mLabel.setTextColor(light)
            (mDot.background as GradientDrawable).setColor(light)
            dot.visibility = View.GONE
            if (expanded) {
                showMedia = true
                titleTv.visibility = View.GONE
                val lead = if (!mediaWasShown) fxDur(260) else 0L
                type(mLabel, if (item.playing) "EN LECTURE" else "EN PAUSE", lead, 360L)
                type(mTitle, item.title, lead + 50L, 520L)
                type(mArtist, item.subtitle ?: "", lead + 110L)
                mArtist.visibility = if (item.subtitle.isNullOrBlank()) View.GONE else View.VISIBLE
                (playBtn.getChildAt(0) as GlyphView).let {
                    val k = if (item.playing) GlyphView.PAUSE else GlyphView.PLAY
                    if (it.kind != k) { it.kind = k; it.invalidate(); if (mediaWasShown) popIn(playBtn, 0.75f, false) }
                }
                if (item.playing) eqCard.start() else eqCard.stop()
            } else {
                setSub(null)
                if (art != null) artIv.visibility = View.VISIBLE
                type(titleTv, item.title)
                eq.visibility = View.VISIBLE
                if (item.playing) eq.start() else eq.stop()
            }
            updateSpin(item.playing && art != null && !expanded)
        } else if (item != null && cd != null) {
            dot.visibility = View.GONE
            if (expanded) {
                showCard = true
                val lead = if (!cardWasShown) fxDur(240) else 0L
                setBig(cd.big, !cardWasShown)
                type(cLabel, cd.label ?: "", lead, 400L); cLabel.setTextColor(accent)
                cLabel.visibility = if (cd.label.isNullOrBlank()) View.GONE else View.VISIBLE
                cSub.text = cd.sub ?: ""
                cSub.visibility = if (cd.sub.isNullOrBlank()) View.GONE else View.VISIBLE
                // Texte adaptatif : plus le message est long, plus la police se resserre et plus il a de lignes
                val bl = cd.body?.length ?: 0
                cBody.textSize = when { bl <= 60 -> 12f; bl <= 120 -> 11f; bl <= 200 -> 10f; else -> 9f }
                cBody.maxLines = if (bl <= 60) 3 else 5
                cBody.text = cd.body ?: ""
                cBody.visibility = if (cd.body.isNullOrBlank()) View.GONE else View.VISIBLE
                cStats.text = cd.stats.joinToString("\n")
                cStats.visibility = if (cd.stats.isEmpty()) View.GONE else View.VISIBLE
                // Le bouton power est déjà à droite : l'icône d'en-tête devient alors un simple point
                val own = activityIcon(item?.integration, -1)
                cIcon.kind = if (own >= 0) own else if (cd.icon == GlyphView.POWER) GlyphView.DOT else cd.icon
                cIcon.tint = accent; cIcon.image = if (own >= 0 && own != GlyphView.NAV) null else item?.art; cIcon.invalidate(); cIcon.visibility = View.VISIBLE
                // Charge : batterie dont le remplissage monte et passe du rouge au vert selon le niveau
                val charging = item?.integration == Integration.CHARGING && cd.fill >= 0f
                if (charging) {
                    cIcon.kind = GlyphView.BOLT; cIcon.image = null
                }
                liquid.byLevel = cd.fill >= 0f
                cPower.visibility = if (cd.action != null) View.VISIBLE else View.GONE
                (cPower.background as GradientDrawable).setColor(accent)
                cSlider.visibility = if (cd.level >= 0f) View.VISIBLE else View.GONE
                cSlider.fraction = cd.level.coerceAtLeast(0f); cSlider.color = accent
                fillButtons(cd)
                ringWiggle(cd.ring); pulseIcon(cd.ring)
                liquid.color = accent; liquid.setRunning(cd.fill >= 0f)
                if (!cardWasShown) liquid.fill = 0f
                liquid.fillTo(cd.fill, !reduceAnim())
            } else {
                val own = activityIcon(item?.integration, -1)
                capIcon.alarm = false
                capIcon.reversed = false
                capIcon.kind = if (own >= 0) own else cd.icon; capIcon.image = if (own >= 0 && own != GlyphView.NAV) null else item?.art; capIcon.tint = accent; capIcon.visibility = View.VISIBLE; capIcon.invalidate()
                if (item?.integration == Integration.CHARGING && cd.fill >= 0f) {
                    capIcon.kind = GlyphView.BATTERY; capIcon.animateLevel(0f, cd.fill, !reduceAnim())
                }
                // Qui appelle, qui écrit, distance du guidage, minuteur… : toujours écrit à côté de l'icône
                type(titleTv, ""); titleTv.visibility = View.GONE
                setSub(cd.compact ?: cd.big)
            }
        } else if (item != null) {
            type(titleTv, item.title)
            setSub(item.subtitle)
            if (item.progress != null) { bar.setProgress(item.progress, true); showBar = true }
            actionsRow.removeAllViews()
            if (expanded && item.actions.isNotEmpty()) {
                showActions = true
                item.actions.forEach { a ->
                    actionsRow.addView(TextView(ctx).apply {
                        text = a.label; typeface = font; textSize = 13f; setTextColor(Color.WHITE)
                        gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(8))
                        background = GradientDrawable().apply { setColor(0xFF1F1F1F.toInt()); cornerRadius = dp(18).toFloat(); setStroke(dp(1), 0x33FFFFFF) }
                        addPress(this)
                        setOnClickListener { a.run() }
                    }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(4); marginEnd = dp(4) })
                }
            }
        }
        if (eq.visibility != View.VISIBLE) eq.stop()
        if (!showMedia) eqCard.stop()
        // En Dynamic Island, l'appel entrant fait vibrer la capsule ; la carte, elle, anime aussi son point
        if (!showCard) { ringWiggle(cd?.ring == true && !expanded); pulseIcon(false); cButtons.visibility = View.GONE }
        bar.visibility = if (showBar) View.VISIBLE else View.GONE
        actionsRow.visibility = if (showActions) View.VISIBLE else View.GONE
        mediaPanel.visibility = if (showMedia) View.VISIBLE else View.GONE
        cardPanel.visibility = if (showCard) View.VISIBLE else View.GONE
        if (showMedia && !mediaWasShown) staggerIn(listOf(mediaHeadRow, mediaHead, timesRow, ctrlRow))
        if (showCard && !cardWasShown) staggerIn(listOf(cHead, cRow, cBody, cSlider, cButtons))
        // Carte ouverte : un arc tourne autour de la caméra
        setCamRing((showCard || showMedia) && expanded && Prefs.bool(ctx, "cam_ring", true) && !reduceAnim())
        if (!showCard) { bigTarget = ""; countAnim?.cancel(); countAnim = null }
        breathe(ev == null && item != null && dot.visibility == View.VISIBLE)
        below.visibility = if (showBar || showActions || showMedia || showCard) View.VISIBLE else View.GONE
        if (showMedia) updateMediaProgress() else h.removeCallbacks(ticker)
        setBg(targetBg(), true)
    }

    // ── Carte "sous la barre d'état" : petit rectangle noir qui s'élargit en carte ──
    private fun smallW() = maxOf((screenW() * 0.3f).toInt(), dp(110))
    private fun smallH() = dp(44)

    private fun cardTop(): Int {
        val top = runCatching {
            wm.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        }.getOrDefault(dp(28))
        return top + dp(6)
    }

    // ── Île ⇄ carte : la capsule se transforme en carte (et inversement), sans jamais disparaître ──
    private var exitingCard = false
    private var morphFromCard = false
    private var yAnim: ValueAnimator? = null
    private val finishExit = Runnable { finishExitCard() }

    /** Déplace la fenêtre verticalement (l'île est collée en haut, la carte juste sous la barre d'état). */
    private fun animateWindowY(from: Int, to: Int, ms: Long, ease: android.view.animation.Interpolator) {
        yAnim?.cancel(); yAnim = null
        if (from == to || ms <= 0L || !attached) { params.y = to; if (attached) runCatching { wm.updateViewLayout(root, params) }; return }
        yAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms; interpolator = ease
            addUpdateListener {
                params.y = (from + (to - from) * (it.animatedValue as Float)).toInt()
                runCatching { wm.updateViewLayout(root, params) }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    params.y = to; runCatching { wm.updateViewLayout(root, params) }
                }
            })
            start()
        }
    }

    private fun enterCard() {
        cancelExitCard()
        val visible = root.visibility == View.VISIBLE && root.alpha > 0.05f && !idleMode
        val fromY = params.y
        inCard = true
        topRow.visibility = View.GONE
        ring.visibility = View.GONE; setCamRing(false)
        glow.setRunning(false)
        animator?.cancel()
        cancelRootAnim()
        ringWiggle(false)
        if (visible && !reduceAnim()) {
            // L'île est déjà là : elle s'ouvre en carte et descend sous la barre d'état
            animateWindowY(fromY, cardTop(), animMs() * 13 / 10, Motion.EMPH)
        } else {
            root.alpha = 0f
            yAnim?.cancel(); params.y = cardTop()
            if (attached) runCatching { wm.updateViewLayout(root, params) }
        }
        lastKey = null
    }

    /** Phase 1 : le contenu de la carte s'efface. Phase 2 (finishExitCard) : la carte se resserre en capsule. */
    private fun exitCard() {
        exitingCard = true
        setCamRing(false)
        cancelRootAnim()
        animator?.cancel()
        val fade = if (reduceAnim()) 0L else fxDur(90)
        if (fade > 0L) content.animate().setStartDelay(0).alpha(0f).setDuration(fade).setInterpolator(Motion.STD).start()
        else content.alpha = 0f
        h.removeCallbacks(finishExit)
        h.postDelayed(finishExit, fade)
    }

    private fun cancelExitCard() {
        if (!exitingCard) return
        exitingCard = false
        h.removeCallbacks(finishExit)
        content.animate().cancel(); content.animate().setStartDelay(0)
        content.alpha = 1f
    }

    private fun finishExitCard() {
        if (!exitingCard) return
        exitingCard = false
        val fromY = params.y
        content.animate().cancel(); content.animate().setStartDelay(0)
        leaveCardState()                 // contenu de capsule remis, fenêtre replacée en haut
        val toY = params.y
        params.y = fromY
        if (attached) runCatching { wm.updateViewLayout(root, params) }
        morphFromCard = true
        animateWindowY(fromY, toY, animMs(), Motion.EXIT)
        render()                         // la capsule se resserre depuis la taille de la carte
        morphFromCard = false
    }

    private fun leaveCardState() {
        inCard = false
        setCamRing(false)
        topRow.visibility = View.VISIBLE
        ring.visibility = if (guideOn) View.VISIBLE else View.GONE
        applyOffsets()
        if (attached) runCatching { wm.updateViewLayout(root, params) }
    }

    private fun leaveCard() {
        leaveCardState()
        root.alpha = 0f
        idleMode = true
        lastKey = null
        render()
    }

    /** Swipe vers le haut : range la notification, l'île revient en mode normal. */
    private fun swipeUp() {
        val ev = current
        val item = if (ev == null) topLive() else null
        val key: Any = ev ?: item?.integration ?: return
        if (key == suppressedKey) return
        Haptics.pulse(ctx, "gesture")
        suppressedKey = key
        expanded = false
        h.removeCallbacks(collapse)
        nudge(-dp(8))
        render()
    }

    /** Balayage gauche/droite : passe à l'intégration active suivante / précédente (musique, navigation…). */
    private fun swipeSide(toNext: Boolean) {
        if (current != null || inCard || !Prefs.bool(ctx, "swipe_switch", true)) return
        val at = history.indexOfFirst { it === topLive() }
        if (at >= 0 && history.size > 1) {
            showPast(history[(at + if (toNext) history.size - 1 else 1) % history.size])
            return
        }
        val order = Prefs.order(ctx)
        val items = live.values.filter { Prefs.integrationOn(ctx, it.integration) }.sortedBy { order.indexOf(it.integration) }
        if (items.size < 2) return
        val cur = topLive()
        val i = items.indexOfFirst { it.integration == cur?.integration }.coerceAtLeast(0)
        val n = items[(i + if (toNext) 1 else items.size - 1) % items.size]
        Haptics.pulse(ctx, "gesture")
        pinned = n.integration
        suppressedKey = null
        expanded = false
        h.removeCallbacks(collapse)
        render()
    }

    /** Capture d'écran (via le service d'accessibilité) ; l'île se cache le temps de la prise. */
    private fun takeScreenshot() {
        val svc = IslandAccessibilityService.instance
        if (svc == null) {
            android.widget.Toast.makeText(ctx, "Capture : active l'accessibilité d'Island", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        Haptics.shot(ctx)
        root.animate().cancel()
        val a = root.alpha
        root.alpha = 0f
        h.postDelayed({ svc.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) }, 250)
        h.postDelayed({ root.alpha = a }, 1000)
    }

    /** Réaffiche une ancienne notification pendant 8 s. */
    private fun showPast(item: LiveItem) {
        replay?.let { h.removeCallbacks(it) }
        Haptics.pulse(ctx, "gesture")
        live[item.integration] = item
        pinned = item.integration
        suppressedKey = null
        expanded = false
        val r = Runnable {
            if (live[item.integration] === item) {
                live.remove(item.integration)
                if (pinned == item.integration) pinned = null
                if (live.isEmpty()) expanded = false
                render()
            }
        }
        replay = r
        h.postDelayed(r, 8000L)
        render()
    }

    /** Swipe vers le bas : ressort la notification masquée, sinon la dernière reçue. */
    private fun swipeDown() {
        val key = suppressedKey ?: run {
            val last = history.lastOrNull()
            if (current == null && last != null) showPast(last) else {
                nudge(dp(6))
                android.widget.Toast.makeText(ctx, "Aucune notification récente", android.widget.Toast.LENGTH_SHORT).show()
            }
            return
        }
        suppressedKey = null
        val stillThere = key === current || (key is Integration && live.containsKey(key))
        if (stillThere) { Haptics.pulse(ctx, "gesture"); render(); return }
        history.lastOrNull()?.let { showPast(it) }
    }

    private fun setSub(t: String?) {
        type(subTv, t.orEmpty(), 60L)
        subTv.visibility = if (t.isNullOrBlank()) View.GONE else View.VISIBLE
    }

    /** Annule l'animation de la fenêtre ET remet le délai à 0 (il persistait après une annulation). */
    private fun cancelRootAnim() { root.animate().cancel(); root.animate().setStartDelay(0) }

    private fun reduceAnim() = powerSave || Prefs.bool(ctx, "reduce_anim", false)
    private fun animMs(): Long {
        val ms = Prefs.int(ctx, "anim_ms", 380)
        return (if (reduceAnim()) ms * 0.6f else ms.toFloat()).toLong()
    }

    // ───────── Animations ─────────
    // Langage Nothing : ressorts nets, texte « décodé » comme un afficheur à points, cartes qui entrent en cascade.
    private val breatheLoop = Loop(2400, 66L) {
        val t = if (it < 0.5f) it * 2f else 2f - it * 2f
        dot.alpha = 1f - 0.7f * Motion.STD.getInterpolation(t)
    }
    private val wiggleLoop = Loop(2000) { t ->
        val k = (t / 0.3f).coerceIn(0f, 1f)
        pill.translationX = if (t < 0.3f) (Math.sin(k * Math.PI * 8) * (1.0 - k) * 2.5 * d).toFloat() else 0f
    }
    private val iconLoop = Loop(1100) {
        val t = Motion.EMPH.getInterpolation(it)
        cIcon.scaleX = 1f + 0.45f * t; cIcon.scaleY = 1f + 0.45f * t; cIcon.alpha = 1f - 0.7f * t
    }
    private var countAnim: ValueAnimator? = null
    private var bigTarget = ""
    /** Délai avant le décodage du texte (on attend que la capsule soit assez ouverte). */
    private var textDelay = 40L

    /** Durée d'une micro-animation, qui suit le réglage « Durée de l'animation ». */
    private fun fxDur(base: Long): Long = (base * animMs() / 380f).toLong().coerceAtLeast(80L)

    /** Écrit un texte avec l'effet « décodage » (instantané si les animations sont réduites). Ne rejoue pas si le texte n'a pas changé. */
    private fun type(tv: TextView, text: String, extraDelay: Long = 0L, ms: Long = 460L) {
        Scramble.set(tv, text, animate = !reduceAnim() && text.isNotBlank(), ms = fxDur(ms), delay = textDelay + extraDelay)
    }

    /** Couleur d'un événement : l'accent (rouge) pour une activation, blanc pour une désactivation. */
    private fun tone(t: IslandEvent?): Int = if (t != null && t.name.endsWith("_OFF")) Color.WHITE else accent

    /** Bouton qui s'enfonce au toucher puis revient en ressort. */
    private fun addPress(v: View) {
        v.setOnTouchListener { view, e ->
            if (pressFx && !reduceAnim()) when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> view.animate().setStartDelay(0).scaleX(0.88f).scaleY(0.88f)
                    .setDuration(90).setInterpolator(Motion.STD).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().setStartDelay(0).scaleX(1f).scaleY(1f)
                    .setDuration(420).setInterpolator(SpringInterp(7.0, 1.5)).start()
            }
            false
        }
    }

    /** Apparition « pop » d'une vue (pochette, bouton lecture/pause) : part plus petite et se pose avec un ressort. */
    private fun popIn(v: View, from: Float = 0.8f, fade: Boolean = true) {
        if (reduceAnim()) return
        v.animate().cancel()
        v.scaleX = from; v.scaleY = from
        if (fade) v.alpha = 0f
        v.animate().setStartDelay(0).scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(fxDur(380)).setInterpolator(OvershootInterpolator(2.4f)).start()
    }

    /** Les éléments d'une carte entrent l'un après l'autre : montée, léger agrandissement, fondu. */
    private fun staggerIn(vs: List<View>) {
        vs.forEach { it.animate().cancel() }
        if (reduceAnim()) { vs.forEach { it.alpha = 1f; it.translationY = 0f; it.scaleX = 1f; it.scaleY = 1f }; return }
        vs.forEachIndexed { i, v ->
            v.alpha = 0f; v.translationY = dp(16).toFloat(); v.scaleX = 0.96f; v.scaleY = 0.96f
            v.animate().setStartDelay(fxDur(120) + i * 55L).alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(fxDur(420)).setInterpolator(Motion.EMPH).start()
        }
    }

    /** Passage d'une notification à une autre : le contenu ressort de la caméra, sans repasser par le noir. */
    private fun swapFx() {
        if (reduceAnim()) return
        val d = fxDur(300)
        content.animate().cancel(); leftBox.animate().cancel(); rightBox.animate().cancel()
        content.alpha = 0f
        leftBox.translationX = dp(10).toFloat(); rightBox.translationX = -dp(10).toFloat()
        content.animate().setStartDelay(d / 8).alpha(1f).setDuration(d).setInterpolator(Motion.STD).start()
        leftBox.animate().setStartDelay(0).translationX(0f).setDuration(d + 80).setInterpolator(Motion.EMPH).start()
        rightBox.animate().setStartDelay(0).translationX(0f).setDuration(d + 80).setInterpolator(Motion.EMPH).start()
    }

    /** Le point « respire » tant qu'une activité en direct est affichée. */
    private fun breathe(on: Boolean) {
        if (on && !reduceAnim() && fxLevel > 0) breatheLoop.start()
        else { breatheLoop.stop(); dot.alpha = 1f }
    }

    /** Appel entrant : la capsule vibre brièvement comme un téléphone qui sonne, puis marque une pause. En boucle. */
    private fun ringWiggle(on: Boolean) {
        if (on && !reduceAnim()) wiggleLoop.start()
        else { wiggleLoop.stop(); pill.translationX = 0f }
    }

    /** Le point de l'en-tête d'une carte qui sonne pulse (grossit en s'estompant). */
    private fun pulseIcon(on: Boolean) {
        if (on && !reduceAnim()) iconLoop.start()
        else { iconLoop.stop(); cIcon.scaleX = 1f; cIcon.scaleY = 1f; cIcon.alpha = 1f }
    }

    /** Boutons d'action de la carte : le dernier (Répondre, Raccrocher…) est rouge, les autres sont sombres. */
    private fun fillButtons(cd: CardData) {
        cButtons.removeAllViews()
        cButtons.visibility = if (cd.buttons.isEmpty()) View.GONE else View.VISIBLE
        cd.buttons.forEachIndexed { i, a ->
            val primary = i == cd.buttons.lastIndex
            cButtons.addView(TextView(ctx).apply {
                text = a.label; typeface = font; textSize = 12.5f; letterSpacing = 0.1f
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); setPadding(dp(8), 0, dp(8), 0)
                background = GradientDrawable().apply {
                    cornerRadius = dp(21).toFloat()
                    if (primary) setColor(accent) else { setColor(0xFF1C1C1C.toInt()); setStroke(dp(1), 0xFF2B2B2B.toInt()) }
                }
                addPress(this)
                setOnClickListener { Haptics.pulse(ctx, "gesture"); a.run() }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply { if (i > 0) marginStart = dp(10) })
        }
    }

    /** Les pourcentages de la carte comptent de 0 à la valeur ; les autres textes se décodent. */
    private fun setBig(text: String, animate: Boolean) {
        if (text == bigTarget) return
        bigTarget = text
        cBig.textSize = when { text.length <= 6 -> 34f; text.length <= 9 -> 28f; text.length <= 12 -> 22f; text.length <= 18 -> 17f; else -> 14f }
        countAnim?.cancel(); countAnim = null
        Scramble.reset(cBig)
        val m = Regex("^(\\d{1,3})(\\s?%.*)$").find(text)
        if (!animate || reduceAnim()) { cBig.text = text; return }
        if (m == null) { type(cBig, text, fxDur(240) + 60L, 520L); return }
        val n = m.groupValues[1].toInt(); val rest = m.groupValues[2]
        cBig.text = "0$rest"
        countAnim = ValueAnimator.ofInt(0, n).apply {
            duration = fxDur(800); startDelay = fxDur(160); interpolator = Motion.EMPH
            addUpdateListener { cBig.text = "${it.animatedValue}$rest" }
            start()
        }
    }

    /** Petit rebond vertical (glisser vers le haut / le bas). */
    private fun nudge(dy: Int) {
        if (reduceAnim()) return
        pill.animate().cancel()
        pill.animate().setStartDelay(0).translationY(dy.toFloat()).setDuration(90).setInterpolator(Motion.STD)
            .withEndAction {
                pill.animate().setStartDelay(0).translationY(0f).setDuration(380).setInterpolator(SpringInterp(7.0, 1.5)).start()
            }.start()
    }

    /** Célébration (mise à jour de l'appli) : pop, lueur qui tourne, double éclat. */
    private fun celebrate() {
        pop()
        glow.radius = bg.cornerRadius; glow.rebuild(); glow.setRunning(true)
        h.postDelayed({ flash(true) }, 650)
        h.postDelayed({ glow.setRunning(idleMode && Prefs.bool(ctx, "glow", false)) }, 2600)
    }

    private fun activityIcon(i: Integration?, fallback: Int): Int = when (i) {
        Integration.FLASHLIGHT -> GlyphView.TORCH
        Integration.SPORTS -> GlyphView.SPORT
        Integration.PROGRESS -> GlyphView.DOWNLOAD
        Integration.CLOCK -> GlyphView.CLOCK
        Integration.NAVIGATION -> GlyphView.NAV
        Integration.REMINDERS -> GlyphView.REMINDER
        Integration.GRAVL -> GlyphView.GYM
        Integration.DELIVERY -> GlyphView.SCOOTER
        else -> fallback
    }

    /** Apparition : la pilule repart de la caméra puis s'ouvre en ressort. */
    private fun show() {
        ensureAttached()
        cancelRootAnim()
        if (root.visibility != View.VISIBLE || root.alpha < 0.05f) {
            animator?.cancel()
            val lp = pill.layoutParams
            if (inCard) { lp.width = smallW(); lp.height = smallH() } else { lp.width = gapW; lp.height = (topH * 0.55f).toInt() }
            pill.layoutParams = lp
            content.alpha = 0f
            pendingIn = true
            root.alpha = 0f; root.visibility = View.VISIBLE
            root.animate().alpha(1f).setDuration(animMs() / 3).start()
        } else root.alpha = 1f
    }

    /** Disparition complète : le contenu s'efface, la pilule rétrécit vers la caméra puis fond. */
    private fun hide() {
        setCamRing(false)
        if (root.visibility != View.VISIBLE) return
        lastKey = null
        glow.setRunning(false)
        root.animate().cancel()
        animateTo(gapW, (topH * 0.55f).toInt(), Mode.OUT_HIDE)
        val d = animMs()
        root.animate().alpha(0f).setStartDelay(d * 4 / 10).setDuration(d * 4 / 10).withEndAction {
            root.animate().setStartDelay(0)
            if (hiddenByUser() || (current == null && topLive() == null)) { root.visibility = View.INVISIBLE; clearContent() }
        }.start()
    }

    private fun resize(closing: Boolean = false) {
        val sw = screenW()
        val unspec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        leftBox.measure(unspec, unspec)
        rightBox.measure(unspec, unspec)
        // Côtés égaux => la caméra reste pile au centre de l'île
        val side = if (idleMode) dp(8) else maxOf(leftBox.measuredWidth, rightBox.measuredWidth, dp(24))
        var tw = 2 * side + gapW
        if (!idleMode && actionsRow.visibility == View.VISIBLE) {
            actionsRow.measure(unspec, unspec)
            tw = maxOf(tw, actionsRow.measuredWidth + dp(36))
        }
        minContentW = if (idleMode || inCard) 0 else {
            val lf = leftBox.measuredWidth - maxOf(0, if (titleTv.visibility == View.VISIBLE) titleTv.measuredWidth - dp(12) else 0)
            val rf = rightBox.measuredWidth - maxOf(0, if (subTv.visibility == View.VISIBLE) subTv.measuredWidth - dp(12) else 0)
            2 * maxOf(lf, rf, dp(24)) + gapW
        }
        val maxW = if (inCard) maxCardW() else maxIslandW()
        if (inCard) tw = maxW else tw += dp(sized("len_adj", Defaults.LEN_ADJ))
        tw = maxOf(tw, minContentW)
        tw = maxOf(minOf(tw, maxW), gapW + dp(if (idleMode) 16 else 24))
        tw = minOf(tw, maxW)
        if (!idleMode && !inCard) fitText(tw)
        var th = if (inCard) 0 else topH
        if (!idleMode && below.visibility == View.VISIBLE) {
            below.measure(View.MeasureSpec.makeMeasureSpec(tw, View.MeasureSpec.EXACTLY), unspec)
            th += below.measuredHeight
        }
        if (inCard) th = minOf(th, cardHPx)
        val mode = when {
            closing -> Mode.OUT_IDLE
            pendingIn -> Mode.IN
            else -> Mode.MORPH
        }
        pendingIn = false
        if (mode == Mode.IN || mode == Mode.OUT_IDLE) Haptics.pulse(ctx, "open")
        animateTo(tw, th, mode, if (closing) { { clearContent() } } else null)
        if (mode == Mode.IN && !idleMode) appearFx()
    }

    private var eventWord: String? = null

    private fun textCap() =
        if (current != null) dp(160) else (dp(92) * scale.coerceAtLeast(0.85f)).toInt()

    /** Le texte ne déborde jamais de l'île : s'il y a moins de place que prévu, il est tronqué (…). */
    private fun fitText(tw: Int) {
        val unspec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val cap = textCap()
        titleTv.maxWidth = cap; subTv.maxWidth = cap
        leftBox.measure(unspec, unspec); rightBox.measure(unspec, unspec)
        val avail = ((tw - gapW) / 2).coerceAtLeast(0)
        if (titleTv.visibility == View.VISIBLE) {
            val over = leftBox.measuredWidth - titleTv.measuredWidth
            titleTv.maxWidth = minOf(cap, avail - over).coerceAtLeast(dp(12))
        }
        if (subTv.visibility == View.VISIBLE) {
            val over = rightBox.measuredWidth - subTv.measuredWidth
            // Événement : « DÉVERROUILLÉ » rétrécit (7 sp au minimum) avant de devoir défiler
            val word = if (current != null) eventWord else null
            if (word != null) {
                var size = maxOf(8f, 12f * scale)
                subTv.textSize = size
                while (size > 7f && subTv.paint.measureText(word) > avail - over) { size -= 0.5f; subTv.textSize = size }
            }
            subTv.maxWidth = minOf(cap, avail - over).coerceAtLeast(dp(12))
        }
    }

    /** Facteur d'agrandissement (pop) borné pour ne jamais dépasser les tailles max. */
    private fun safeScale(want: Float): Float {
        var s = minOf(want, (if (inCard) maxCardW() else maxIslandW()).toFloat() / targetW.coerceAtLeast(1))
        if (inCard) s = minOf(s, cardHPx.toFloat() / targetH.coerceAtLeast(1))
        return s.coerceAtLeast(1f)
    }

    /** Effets d'accent à l'apparition : le point éclot avec un ressort, éclat du contour, pop si effets intenses, secousse si alerte. */
    private fun appearFx() {
        dot.animate().cancel(); capIcon.animate().cancel(); stateIcon.animate().cancel()
        capIcon.scaleX = 1f; capIcon.scaleY = 1f; stateIcon.scaleX = 1f; stateIcon.scaleY = 1f
        if (reduceAnim() || fxLevel == 0) { dot.scaleX = 1f; dot.scaleY = 1f; return }
        val strong = fxLevel >= 2
        listOf(capIcon, stateIcon).filter { it.visibility == View.VISIBLE }.forEachIndexed { i, v ->
            v.scaleX = 0f; v.scaleY = 0f
            v.animate().setStartDelay(fxDur(180) + i * 70L).scaleX(1f).scaleY(1f).setDuration(fxDur(440))
                .setInterpolator(OvershootInterpolator(if (strong) 4f else 2.6f)).start()
        }
        dot.scaleX = 0f; dot.scaleY = 0f
        dot.animate().setStartDelay(fxDur(200)).scaleX(1f).scaleY(1f).setDuration(fxDur(440))
            .setInterpolator(OvershootInterpolator(if (strong) 5f else 3.2f)).start()
        flash(strong)
        if (strong) pop()
        if (current?.type == IslandEvent.LOW_BATTERY) shake()
        if (current?.type == IslandEvent.APP_UPDATED) celebrate()
    }

    /** Petit « pop » élastique de la capsule à l'apparition (effets intenses). */
    private fun pop() {
        pill.animate().cancel()
        val sc = safeScale(1.05f)
        pill.animate().setStartDelay(120).setInterpolator(DecelerateInterpolator()).scaleX(sc).scaleY(sc).setDuration(120).withEndAction {
            pill.animate().setStartDelay(0).setInterpolator(android.view.animation.OvershootInterpolator(2.2f))
                .scaleX(1f).scaleY(1f).setDuration(320).start()
        }.start()
    }

    /** Retour tactile : la capsule s'enfonce puis revient en rebondissant. */
    private fun press() {
        if (!pressFx || reduceAnim()) return
        pill.animate().cancel()
        pill.animate().setStartDelay(0).setInterpolator(DecelerateInterpolator()).scaleX(0.95f).scaleY(0.95f).setDuration(70).withEndAction {
            pill.animate().setInterpolator(android.view.animation.OvershootInterpolator(3f))
                .scaleX(1f).scaleY(1f).setDuration(260).start()
        }.start()
    }

    private fun flash(strong: Boolean = false) {
        if (Prefs.int(ctx, "outline_w", 0) > 0) return
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 800; startDelay = 120; interpolator = DecelerateInterpolator()
            addUpdateListener {
                val a = it.animatedValue as Float
                bg.setStroke(dp(if (strong) 3 else 2), (tone(current?.type) and 0x00FFFFFF) or ((a * (if (strong) 255 else 200)).toInt() shl 24))
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { bg.setStroke(0, 0) }
            })
            start()
        }
    }

    private fun shake() {
        if (!attached) return
        val base = params.x
        // La secousse ne doit pas pousser l'île dans la marge d'écran
        val room = (screenW() / 2 - edgePx - Math.abs(base) - targetW / 2).coerceAtLeast(0)
        val amp = minOf(dp(5), room)
        if (amp <= 0) return
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 450; startDelay = 250
            addUpdateListener {
                val t = it.animatedValue as Float
                params.x = base + (Math.sin(t * Math.PI * 6) * amp * (1f - t)).toInt()
                runCatching { wm.updateViewLayout(root, params) }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { params.x = base; runCatching { wm.updateViewLayout(root, params) } }
            })
            start()
        }
    }

    /**
     * Morphing de la capsule. La largeur s'ouvre en premier et la hauteur suit (l'inverse quand ça se referme),
     * ce qui donne un geste plus organique qu'un simple agrandissement. Le contenu entre depuis la caméra.
     */
    private fun animateTo(tw: Int, th: Int, mode: Mode = Mode.MORPH, onEnd: (() -> Unit)? = null) {
        val lp = pill.layoutParams
        val fw = lp.width
        val fh = lp.height
        val d = animMs()
        var dur = when (mode) { Mode.IN -> d * 14 / 10; Mode.MORPH -> if (morphFromCard) d * 12 / 10 else d * 13 / 10; Mode.OUT_IDLE -> d * 8 / 10; Mode.OUT_HIDE -> d * 7 / 10 }
        val startAlpha = content.alpha
        targetW = tw; targetH = th
        animator?.cancel()
        // Carte → capsule : le contenu de la capsule n'apparaît qu'une fois la carte bien resserrée
        val fromCard = morphFromCard && mode != Mode.IN
        val shrinking = mode == Mode.MORPH && tw <= fw && th <= fh
        when (mode) {
            Mode.IN -> { content.alpha = 0f; leftBox.translationX = dp(14).toFloat(); rightBox.translationX = -dp(14).toFloat() }
            Mode.MORPH -> if (fromCard) {
                content.animate().cancel()
                content.alpha = 0f; leftBox.translationX = dp(14).toFloat(); rightBox.translationX = -dp(14).toFloat()
            } else resetContentFx()
            else -> {}
        }
        val grow = (mode == Mode.IN || mode == Mode.MORPH) && !shrinking
        // En se resserrant, jamais de ressort : il ferait passer la capsule sous sa taille cible
        val style = if (reduceAnim()) ExpandStyle.FRUIT else Prefs.int(ctx, "anim_style", 0)
        val bounce = if (reduceAnim()) 0 else Prefs.int(ctx, "bounce", 1)
        if (grow && !reduceAnim()) dur = (dur * ExpandStyle.duration(style)).toLong()
        val heightLeads = th < fh                      // on rétrécit : la hauteur part en premier
        fun exit(raw: Float, lag: Float) = Motion.EXIT.getInterpolation(((raw - lag) / (1f - lag)).coerceIn(0f, 1f))
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = dur
            interpolator = LinearInterpolator()
            addUpdateListener {
                val raw = it.animatedFraction
                val tW = if (grow) ExpandStyle.width(style, bounce, raw) else exit(raw, if (heightLeads) 0.08f else 0f)
                val tH = if (grow) ExpandStyle.height(style, bounce, raw) else exit(raw, 0f)
                // Le ressort dépasse la cible (rebond) : on plafonne pour ne JAMAIS franchir les tailles max
                // Pendant la fermeture d'une carte (OUT_HIDE), on garde la largeur de carte pour éviter un saut
                val capW = when {
                    inCard -> maxCardW()
                    mode == Mode.OUT_HIDE || fromCard -> maxOf(maxIslandW(), maxCardW())
                    else -> maxIslandW()
                }
                lp.width = (fw + (tw - fw) * tW).toInt().coerceIn(1, maxOf(capW, 1))
                lp.height = (fh + (th - fh) * tH).toInt().coerceAtLeast(1).let { hh -> if (inCard) minOf(hh, cardHPx) else hh }
                bg.cornerRadius = if (idleMode && !inCard && squircle) lp.height * 0.34f else minOf(lp.height / 2f, cornerPx)
                glow.radius = bg.cornerRadius
                when (mode) {
                    Mode.IN -> {
                        val p = Motion.EMPH.getInterpolation(((raw - 0.2f) / 0.5f).coerceIn(0f, 1f))
                        content.alpha = p
                        leftBox.translationX = dp(14) * (1f - p); rightBox.translationX = -dp(14) * (1f - p)
                    }
                    Mode.OUT_IDLE, Mode.OUT_HIDE -> {
                        val p = (raw / 0.4f).coerceIn(0f, 1f)
                        content.alpha = startAlpha * (1f - p)
                        leftBox.translationX = dp(10) * p; rightBox.translationX = -dp(10) * p
                    }
                    Mode.MORPH -> if (fromCard) {
                        val p = Motion.EMPH.getInterpolation(((raw - 0.45f) / 0.45f).coerceIn(0f, 1f))
                        content.alpha = p
                        leftBox.translationX = dp(14) * (1f - p); rightBox.translationX = -dp(14) * (1f - p)
                    }
                }
                pill.layoutParams = lp
                pill.invalidateOutline()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(animation: Animator) { cancelled = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (cancelled) return
                    if (mode == Mode.IN || mode == Mode.OUT_IDLE || fromCard) resetContentFx()
                    onEnd?.invoke()
                }
            })
            start()
        }
    }
}

/** Texte sur une ligne qui défile (marquee) quand il est trop long ; marche aussi dans une fenêtre qui ne prend jamais le focus. */
class MarqueeTv(c: android.content.Context) : TextView(c) {
    init {
        ellipsize = TextUtils.TruncateAt.MARQUEE
        marqueeRepeatLimit = -1 // défile en boucle tant que le texte est affiché
        setHorizontallyScrolling(true)
        isSelected = true
    }
    override fun isFocused(): Boolean = true
    // La fenêtre de l'île ne garde pas le focus : sa perte ne doit pas arrêter le défilement
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (hasWindowFocus) super.onWindowFocusChanged(true)
    }
}
