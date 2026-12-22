package com.user.nothingisland

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.TextView
import java.text.BreakIterator
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Effets façon iMessage appliqués aux messages reçus (SMS, WhatsApp…). */
enum class LetterFx(val title: String, val tag: String) {
    BIG("Grand", "grand"), SMALL("Petit", "petit"), SHAKE("Secousse", "secousse"), NOD("Hochement", "hochement"),
    EXPLODE("Explosion", "explosion"), RIPPLE("Vague", "vague"), BLOOM("Éclosion", "éclosion"), JITTER("Frémir", "frémir"),
    INK("Encre invisible", "encre"),
}

enum class ScreenFx(val title: String, val tag: String) {
    BALLOONS("Ballons", "ballons"), CONFETTI("Confettis", "confettis"), FIREWORKS("Feux d'artifice", "feux"),
    LASERS("Lasers", "lasers"), SPOTLIGHT("Projecteur", "projecteur"), ECHO("Écho", "écho"),
    LOVE("Amour", "amour"), CELEBRATION("Célébration", "célébration"),
}

class MessageFx(val letters: LetterFx?, val screen: ScreenFx?)

object MessageFxDetector {
    private fun r(p: String) = Regex("(?<![\\p{L}\\p{N}])(?:$p)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)

    // L'expéditeur peut demander un effet précis en écrivant #ballons, #vague, #encre…
    private val screenTags = listOf(
        ScreenFx.BALLOONS to r("#ballons?"), ScreenFx.CONFETTI to r("#confettis?"),
        ScreenFx.FIREWORKS to r("#feux?"), ScreenFx.LASERS to r("#lasers?"),
        ScreenFx.SPOTLIGHT to r("#projecteur"), ScreenFx.ECHO to r("#[eé]cho"),
        ScreenFx.LOVE to r("#amour"), ScreenFx.CELEBRATION to r("#c[eé]l[eé]bration"),
    )
    private val letterTags = listOf(
        LetterFx.BIG to r("#grand"), LetterFx.SMALL to r("#petit"), LetterFx.SHAKE to r("#secousse"),
        LetterFx.NOD to r("#hochement"), LetterFx.EXPLODE to r("#explosion"), LetterFx.RIPPLE to r("#vague"),
        LetterFx.BLOOM to r("#[eé]closion"), LetterFx.JITTER to r("#fr[eé]mir"), LetterFx.INK to r("#encre"),
    )

    // Déclenchements automatiques, comme sur iPhone
    private val screenWords = listOf(
        ScreenFx.BALLOONS to r("(joyeux|bon) +anniv(ersaire)?|happy birthday|joyeux anni"),
        ScreenFx.CONFETTI to r("f[eé]licitations?|f[eé]licit[eé]e?s?|bravo|congrat(s|ulations)"),
        ScreenFx.FIREWORKS to r("bonne ann[eé]e|happy new year"),
        ScreenFx.CELEBRATION to r("joyeux no[eë]l|joyeuses f[eê]tes|merry christmas"),
        ScreenFx.LASERS to r("pew pew"),
        ScreenFx.LOVE to r("je t['’]aime|i love you"),
    )
    private val letterWords = listOf(
        LetterFx.BLOOM to r("trop h[aâ]te"),
        LetterFx.EXPLODE to r("boum|boom"),
        LetterFx.SHAKE to r("au secours|urgent"),
        LetterFx.RIPPLE to r("coucou|salut"),
        LetterFx.JITTER to r("brr+|j['’]ai froid"),
    )

    // Mention ajoutée par l'iPhone quand l'effet ne passe pas : « (envoyé avec des ballons) », « (sent with Echo) »
    private val sentWith = Regex("\\((?:envoy[eé] avec|sent with)([^)]*)\\)", RegexOption.IGNORE_CASE)
    private val screenNames = listOf(
        ScreenFx.BALLOONS to r("ballons?|balloons?"), ScreenFx.CONFETTI to r("confettis?"),
        ScreenFx.FIREWORKS to r("feux? d['’]artifice|fireworks?"), ScreenFx.LASERS to r("lasers?"),
        ScreenFx.SPOTLIGHT to r("projecteur|spotlight"), ScreenFx.ECHO to r("[eé]cho"),
        ScreenFx.LOVE to r("amour|c(?:œ|oe)ur|love|heart"), ScreenFx.CELEBRATION to r("c[eé]l[eé]bration|celebration"),
    )
    private val letterNames = listOf(
        LetterFx.INK to r("encre invisible|invisible ink"), LetterFx.BIG to r("impact|fort|slam|loud"),
        LetterFx.SMALL to r("douceur|doux|gentle"),
    )
    private val screenEmojis = listOf(
        ScreenFx.BALLOONS to listOf("🎈", "🎂"), ScreenFx.CONFETTI to listOf("🎉", "🎊"),
        ScreenFx.FIREWORKS to listOf("🎆", "🎇"), ScreenFx.CELEBRATION to listOf("🎄"),
    )

    /** null = message ordinaire, sans effet. */
    fun detect(text: String): MessageFx? {
        val named = sentWith.find(text)?.groupValues?.get(1)
        val sTag = screenTags.firstOrNull { it.second.containsMatchIn(text) }?.first
            ?: named?.let { n -> screenNames.firstOrNull { it.second.containsMatchIn(n) }?.first }
        val lTag = letterTags.firstOrNull { it.second.containsMatchIn(text) }?.first
            ?: named?.let { n -> letterNames.firstOrNull { it.second.containsMatchIn(n) }?.first }
        // Une demande explicite remplace les déclenchements automatiques
        val fx = if (sTag != null || lTag != null) MessageFx(lTag, sTag) else MessageFx(
            letterWords.firstOrNull { it.second.containsMatchIn(text) }?.first,
            screenWords.firstOrNull { it.second.containsMatchIn(text) }?.first
                ?: screenEmojis.firstOrNull { e -> e.second.any { it in text } }?.first,
        )
        return fx.takeIf { it.letters != null || it.screen != null }
    }
}

/** Texte dont chaque lettre peut s'animer. Sans effet en cours, c'est un TextView normal. */
class FxTextView(ctx: Context) : TextView(ctx) {
    private var fx: LetterFx? = null
    private var t = 0f // secondes depuis le début
    private var anim: ValueAnimator? = null
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG)

    fun play(effect: LetterFx?) {
        stop()
        if (effect == null) return
        fx = effect
        // L'encre invisible cache le texte jusqu'au toucher (ou 7 s) ; les autres effets jouent 4 s
        val ms = if (effect == LetterFx.INK) 7000L else 4000L
        anim = ValueAnimator.ofFloat(0f, ms / 1000f).apply {
            duration = ms
            interpolator = LinearInterpolator()
            addUpdateListener {
                t = it.animatedValue as Float
                invalidate()
                if (t >= ms / 1000f) stop()
            }
            start()
        }
        if (effect == LetterFx.INK) setOnClickListener { stop() }
    }

    fun stop() {
        anim?.cancel(); anim = null
        if (fx == LetterFx.INK) { setOnClickListener(null); isClickable = false }
        fx = null
        invalidate()
    }

    override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        val effect = fx
        val l = layout
        if (effect == null || l == null) { super.onDraw(canvas); return }
        val s = text.toString()
        val p = paint
        p.color = currentTextColor
        val lines = minOf(l.lineCount, maxLines)
        canvas.save()
        canvas.translate(totalPaddingLeft.toFloat(), totalPaddingTop.toFloat())
        if (effect == LetterFx.INK) { drawInk(canvas, lines); canvas.restore(); return }
        val chars = BreakIterator.getCharacterInstance() // un emoji reste entier
        chars.setText(s)
        var index = 0
        for (line in 0 until lines) {
            var i = l.getLineStart(line)
            val end = l.getLineVisibleEnd(line)
            val base = l.getLineBaseline(line).toFloat()
            while (i < end) {
                val next = chars.following(i).let { if (it == BreakIterator.DONE || it > end) end else it }
                val x = l.getPrimaryHorizontal(i)
                drawLetter(canvas, effect, s.substring(i, next), x, base, index++)
                i = next
            }
        }
        canvas.restore()
    }

    private fun drawLetter(c: Canvas, effect: LetterFx, g: String, x: Float, y: Float, i: Int) {
        val p = paint
        val d = resources.displayMetrics.density
        val w = p.measureText(g)
        val cx = x + w / 2
        val cy = y - p.textSize * 0.35f
        // Impulsion 0 → 1 → 0 qui se répète toutes les [period] secondes, décalée lettre par lettre
        fun wave(period: Float, lag: Float = 0f): Float {
            val k = t - i * lag
            return if (k < 0f) 0f else sin((k % period) / period * PI).toFloat()
        }
        val seed = Random(i * 7919 + 13)
        val color = p.color
        c.save()
        when (effect) {
            LetterFx.BIG -> wave(1.4f).let { c.scale(1f + 0.45f * it, 1f + 0.45f * it, cx, cy) }
            LetterFx.SMALL -> wave(1.4f).let { c.scale(1f - 0.45f * it, 1f - 0.45f * it, cx, cy) }
            LetterFx.SHAKE -> sin(t * 2 * PI.toFloat() * 8f + i).let { c.translate(it * 2 * d, 0f); c.rotate(it * 7f, cx, cy) }
            LetterFx.NOD -> c.translate(0f, sin(t * 2 * PI.toFloat() * 1.5f) * 4 * d)
            LetterFx.EXPLODE -> wave(1.4f).let {
                c.translate((seed.nextFloat() - 0.5f) * 40 * d * it, (seed.nextFloat() - 0.5f) * 30 * d * it)
                c.rotate((seed.nextFloat() - 0.5f) * 200f * it, cx, cy)
                p.alpha = (255 * (1f - 0.8f * it)).toInt()
            }
            LetterFx.RIPPLE -> c.translate(0f, -wave(1.2f, 0.06f) * 7 * d)
            LetterFx.BLOOM -> wave(1.6f, 0.08f).let {
                c.scale(1f + 0.3f * it, 1f + 0.3f * it, cx, cy)
                if (it > 0.5f) { p.color = 0xFFD71921.toInt(); p.setShadowLayer(8 * d, 0f, 0f, p.color) }
            }
            LetterFx.JITTER -> {
                val k = sin(t * 2 * PI.toFloat() * 11f + i * 2.3f)
                c.translate(k * d, -k * d); c.rotate(k * 4f, cx, cy)
            }
            LetterFx.INK -> Unit
        }
        c.drawText(g, x, y, p)
        c.restore()
        p.clearShadowLayer()
        p.color = color
    }

    private fun drawInk(c: Canvas, lines: Int) {
        val d = resources.displayMetrics.density
        dots.color = currentTextColor
        val rnd = Random(42)
        for (line in 0 until lines) {
            val left = layout.getLineLeft(line)
            val width = layout.getLineRight(line) - left
            val top = layout.getLineTop(line).toFloat()
            val height = layout.getLineBottom(line) - top
            repeat((width * height / (14 * d * d)).toInt()) {
                val phase = rnd.nextFloat() * 6.28f
                val x = left + rnd.nextFloat() * width + sin(t * 2f + phase) * 2 * d
                val y = top + rnd.nextFloat() * height + cos(t * 1.7f + phase) * 2 * d
                dots.alpha = (80 + 175 * kotlin.math.abs(sin(t * 3f + phase))).toInt()
                c.drawCircle(x, y, 0.8f * d, dots)
            }
        }
    }
}

/** Effet plein écran : une fenêtre qui laisse passer le toucher et se retire seule. */
object ScreenFxPlayer {
    private var current: View? = null

    /** [overlayType] : type de fenêtre de l'île. [originY] : bas de l'île, pour le projecteur et l'écho. */
    fun play(ctx: Context, wm: WindowManager, overlayType: Int, fx: ScreenFx, text: String, originY: Int) {
        stop(wm)
        val view = ScreenFxView(ctx, fx, text, originY) { stop(wm) }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        )
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        // Android 12+ bloque le toucher sous une fenêtre d'appli trop opaque
        if (overlayType == WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY) lp.alpha = 0.8f
        runCatching { wm.addView(view, lp); current = view }
    }

    fun stop(wm: WindowManager) {
        current?.let { v -> current = null; runCatching { wm.removeView(v) } }
    }
}

private class ScreenFxView(
    ctx: Context, private val fx: ScreenFx, private val message: String,
    private val originY: Int, private val onDone: () -> Unit,
) : View(ctx) {
    private val d = ctx.resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val seeds = List(120) { i -> Random(i * 31 + 5).let { r -> FloatArray(6) { r.nextFloat() } } }
    private var t = 0f
    private val total = 3.6f
    private val anim = ValueAnimator.ofFloat(0f, total).apply {
        duration = (total * 1000).toLong()
        interpolator = LinearInterpolator()
        addUpdateListener { t = it.animatedValue as Float; invalidate(); if (t >= total) post(onDone) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    private fun hsv(h: Float, s: Float = 0.85f) = Color.HSVToColor(floatArrayOf(h, s, 1f))
    /** Opacité d'ensemble : apparition puis disparition douces. */
    private fun fade() = minOf(1f, t / 0.3f, (total - t) / 0.5f).coerceAtLeast(0f)
    private fun a(v: Float) = (255 * v.coerceIn(0f, 1f)).toInt()

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        paint.shader = null
        paint.style = Paint.Style.FILL
        when (fx) {
            ScreenFx.BALLOONS -> seeds.take(16).forEach { s ->
                val k = (t - s[1] * 0.9f) / (2.2f + s[2] * 0.5f)
                if (k < 0f) return@forEach
                val r = (22 + 16 * s[3]) * d
                val x = s[0] * w + sin(k * 9f + s[4] * 6f) * 20 * d
                val y = h + r * 2 - k * (h + r * 8)
                paint.strokeWidth = d; paint.color = 0xFF888888.toInt()
                c.drawLine(x, y + r * 1.25f, x, y + r * 3f, paint)
                paint.color = hsv(s[5] * 360)
                c.drawOval(x - r, y - r * 1.25f, x + r, y + r * 1.25f, paint)
                paint.color = 0x88FFFFFF.toInt()
                c.drawCircle(x - r * 0.35f, y - r * 0.5f, r * 0.18f, paint)
            }
            ScreenFx.CONFETTI -> seeds.forEach { s ->
                val k = t - s[1] * 1.2f
                if (k < 0f) return@forEach
                val x = s[0] * w + sin(k * 3f + s[2] * 6f) * 30 * d
                val y = -20 * d + k * h * (0.35f + 0.25f * s[3])
                paint.color = hsv(s[4] * 360); paint.alpha = a(fade())
                c.save(); c.rotate(k * 360f * (s[5] - 0.5f) * 3f, x, y)
                c.drawRect(x - 4 * d, y - 7 * d, x + 4 * d, y + 7 * d, paint)
                c.restore()
            }
            ScreenFx.FIREWORKS, ScreenFx.CELEBRATION -> {
                val gold = fx == ScreenFx.CELEBRATION
                for (j in 0 until 5) {
                    val k = (t - j * 0.45f) / 1.2f
                    if (k !in 0f..1f) continue
                    val s = seeds[j]
                    val x = if (gold) w else s[0] * w
                    val y = if (gold) 0f else h * (0.1f + 0.5f * s[1])
                    for (i in 0 until 24) {
                        val q = seeds[(j * 24 + i) % seeds.size]
                        val angle = if (gold) 1.6f + q[0] * 1.5f else i / 24f * 6.283f
                        val dist = (if (gold) q[1] * w * 1.2f else 130 * d) * k
                        paint.color = if (gold) 0xFFFFD54A.toInt() else hsv(s[2] * 360)
                        paint.alpha = a(1f - k)
                        c.drawCircle(x + cos(angle) * dist, y + sin(angle) * dist + 60 * d * k * k, 3 * d, paint)
                    }
                }
            }
            ScreenFx.LASERS -> {
                paint.color = Color.BLACK; paint.alpha = a(0.8f * fade()); c.drawRect(0f, 0f, w, h, paint)
                val len = hypot(w, h)
                for (i in 0 until 14) {
                    val left = i % 2 == 0
                    val s = seeds[i]
                    val sweep = (sin(t * (1.5f + s[0] * 2f) + s[1] * 6f) + 1f) / 2f
                    val angle = Math.toRadians((if (left) -5.0 - 75 * sweep else 185.0 + 75 * sweep)).toFloat()
                    val x = if (left) 0f else w
                    val ex = x + cos(angle) * len
                    val ey = h * 0.85f + sin(angle) * len
                    paint.color = hsv(i * 26f, 1f)
                    paint.strokeWidth = 10 * d; paint.alpha = a(0.3f * fade()); c.drawLine(x, h * 0.85f, ex, ey, paint)
                    paint.strokeWidth = 2 * d; paint.alpha = a(fade()); c.drawLine(x, h * 0.85f, ex, ey, paint)
                }
            }
            ScreenFx.SPOTLIGHT -> {
                // Tout s'assombrit sauf la zone de la carte
                paint.shader = RadialGradient(w / 2, originY - 60 * d, 260 * d,
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, 0xEE000000.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                paint.alpha = a(fade()); c.drawRect(0f, 0f, w, h, paint); paint.shader = null
            }
            ScreenFx.ECHO -> {
                val label = if (message.length > 28) message.take(27) + "…" else message
                paint.textSize = 14 * d
                val tw = paint.measureText(label)
                seeds.take(30).forEach { s ->
                    val k = (t - s[0] * 1.2f) / 2.2f
                    if (k !in 0f..1f) return@forEach
                    val x = w / 2 + (s[1] * w - w / 2) * k - tw / 2
                    val y = originY + (s[2] * h - originY) * k
                    paint.color = 0xFF1C1C1E.toInt(); paint.alpha = a(1f - k)
                    c.drawRoundRect(x - 12 * d, y - 20 * d, x + tw + 12 * d, y + 10 * d, 15 * d, 15 * d, paint)
                    paint.color = Color.WHITE; paint.alpha = a(1f - k)
                    c.drawText(label, x, y, paint)
                }
            }
            ScreenFx.LOVE -> {
                val k = t / total
                paint.textSize = (30 + 130 * minOf(1f, k * 2f)) * d
                paint.textAlign = Paint.Align.CENTER
                paint.color = Color.WHITE; paint.alpha = a(fade())
                c.drawText("❤️", w / 2, h * 0.75f - k * k * h * 0.9f, paint)
                paint.textAlign = Paint.Align.LEFT
            }
        }
    }
}
