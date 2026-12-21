package com.user.nothingisland

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.animation.Interpolator
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.TextView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.delay

/**
 * Langage de mouvement de Nothing Island, partagé par Island et par l'appli :
 *  - ressorts nets (un seul petit rebond), jamais de clignotement ;
 *  - le texte ne « fond » pas : il se décode, caractère par caractère, comme un afficheur à points ;
 *  - les éléments d'une carte entrent en cascade.
 */
object Motion {
    /** Décélération marquée : entrées, cascades. */
    val EMPH: Interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
    /** Courbe standard : changements d'état. */
    val STD: Interpolator = PathInterpolator(0.3f, 0f, 0.2f, 1f)
    /** Sorties : démarre doucement, finit net. */
    val EXIT: Interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
}

/** Ressort amorti : léger dépassement puis stabilisation (effet « île »). `cycles` = nombre d'oscillations. */
class SpringInterp(private val decay: Double = 6.5, private val cycles: Double = 1.25) : Interpolator {
    override fun getInterpolation(t: Float): Float =
        if (t >= 1f) 1f else (1.0 - Math.exp(-decay * t) * Math.cos(2.0 * Math.PI * cycles * t)).toFloat()
}

/** Les 4 styles d'expansion, partagés par l'île et son aperçu. 0 Fruit, 1 Robot, 2 Élastique, 3 Doux. */
object ExpandStyle {
    const val FRUIT = 0

    fun duration(style: Int): Float = when (style) { 1 -> 1.3f; 2 -> 1.8f; 3 -> 1.9f; else -> 1f }

    fun width(style: Int, bounce: Int, t: Float): Float = when (style) {
        1 -> notches(t / 0.5f)                       // Robot : la largeur d'abord…
        else -> ease(style, bounce, t)
    }

    fun height(style: Int, bounce: Int, t: Float): Float = when (style) {
        1 -> notches((t - 0.5f) / 0.5f)              // … puis la hauteur
        2 -> ease(style, bounce, (t - 0.18f) / 0.82f) // Élastique : la hauteur rebondit à contretemps
        3 -> ease(style, bounce, t)
        else -> ease(style, bounce, (t - 0.08f) / 0.92f)
    }

    /** Trois crans secs avec un arrêt entre chaque. */
    private fun notches(x: Float): Float {
        val s = x.coerceIn(0f, 1f) * 3f
        val i = s.toInt().coerceAtMost(2)
        return (i + ((s - i) / 0.4f).coerceIn(0f, 1f)) / 3f
    }

    private fun ease(style: Int, bounce: Int, x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return when {
            t >= 1f -> 1f
            style == 3 -> t * t * t * (t * (6f * t - 15f) + 10f)  // Doux : départ et arrivée très lents
            bounce == 0 -> 1f - (1f - t) * (1f - t) * (1f - t)
            style == 2 -> SpringInterp(when (bounce) { 1 -> 3.8; 2 -> 3.2; else -> 2.6 }, 2.5).getInterpolation(t)
            else -> SpringInterp(when (bounce) { 1 -> 6.5; 2 -> 4.5; else -> 3.0 }).getInterpolation(t)
        }
    }
}

/**
 * Texte « décodé » : les caractères sortent de glyphes aléatoires et se fixent de gauche à droite.
 * Le texte final est toujours déjà en place (caractères à venir transparents), donc la mise en page ne bouge pas.
 */
object Scramble {
    private const val POOL = "ABCDEFGHKLMNOPRSTUVXYZ0123456789#%*+=/"
    private val running = java.util.WeakHashMap<TextView, ValueAnimator>()
    private val targets = java.util.WeakHashMap<TextView, String>()
    private val rnd = java.util.Random()

    /** Écrit [text] (avec l'effet si [animate]). Ne fait rien si c'est déjà le texte affiché : pas de rejeu inutile. */
    fun set(tv: TextView, text: String, animate: Boolean = true, ms: Long = 460L, delay: Long = 0L) {
        if (targets[tv] == text) return
        targets[tv] = text
        if (animate && text.isNotBlank() && ms > 0L) run(tv, text, ms, delay) else { cancel(tv); tv.text = text }
    }

    /** Oublie le texte courant (le prochain `set` rejouera l'effet). */
    fun reset(tv: TextView) { cancel(tv); targets.remove(tv) }

    private fun cancel(tv: TextView) { running.remove(tv)?.cancel() }

    private fun run(tv: TextView, target: String, ms: Long, delay: Long) {
        cancel(tv)
        tv.text = hidden(target)
        var last = -1
        var cancelled = false
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = ms
        a.startDelay = delay
        a.interpolator = LinearInterpolator()
        a.addUpdateListener { va ->
            val t = va.animatedValue as Float
            val frame = (t * ms / 36f).toInt()   // les glyphes changent ~27 fois par seconde
            if (frame != last) { last = frame; tv.text = frameText(target, t) }
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationCancel(animation: Animator) { cancelled = true }
            override fun onAnimationEnd(animation: Animator) {
                if (cancelled) return
                if (running[tv] === animation) running.remove(tv)
                tv.text = target
            }
        })
        running[tv] = a
        a.start()
    }

    private fun hidden(target: String): CharSequence = SpannableString(target).apply {
        setSpan(ForegroundColorSpan(android.graphics.Color.TRANSPARENT), 0, target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    private fun frameText(target: String, t: Float): CharSequence {
        val n = target.length
        val k = minOf(n, (t / 0.85f * n).toInt())          // caractères déjà fixés
        val sb = StringBuilder(n)
        for (i in 0 until n) {
            val c = target[i]
            sb.append(if (i >= k && i < k + 3 && !c.isWhitespace()) POOL[rnd.nextInt(POOL.length)] else c)
        }
        val s = SpannableString(sb)
        val from = minOf(n, k + 3)
        if (from < n) s.setSpan(ForegroundColorSpan(android.graphics.Color.TRANSPARENT), from, n, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        return s
    }
}

// ───────── Compose : animations de texte de l'appli ─────────

private const val COMPOSE_POOL = "ABCDEFGHKLMNOPRSTUVXYZ0123456789#%*+=/"

/** t < 0 : tout masqué ; sinon les k premiers caractères sont fixés, les 3 suivants brouillés, le reste masqué. */
private fun scrambleFrame(text: String, t: Float, color: Color, rnd: java.util.Random): AnnotatedString {
    val n = text.length
    val k = if (t < 0f) -3 else minOf(n, (t / 0.85f * n).toInt())
    return buildAnnotatedString {
        for (i in 0 until n) {
            val c = text[i]
            when {
                c.isWhitespace() || (i < k) -> append(c)
                i < k + 3 -> withStyle(SpanStyle(color = color.copy(alpha = 0.55f))) { append(COMPOSE_POOL[rnd.nextInt(COMPOSE_POOL.length)]) }
                else -> withStyle(SpanStyle(color = Color.Transparent)) { append(c) }
            }
        }
    }
}

/**
 * Texte qui se décode quand il apparaît ou change (titres, statut, valeurs).
 * Respecte « Réduire les animations ».
 */
@Composable
fun ScrambleText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    durationMs: Int = 520,
    delayMs: Int = 0,
) {
    val ctx = LocalContext.current
    val instant = remember { Prefs.bool(ctx, "reduce_anim", false) }
    val rnd = remember { java.util.Random() }
    // Déjà décodé (ex. titre de section revenu à l'écran en défilant) : on affiche le texte tel quel, sans rejouer l'effet
    var done by rememberSaveable(text) { mutableStateOf(false) }
    var shown by remember { mutableStateOf(if (instant || done) AnnotatedString(text) else scrambleFrame(text, -1f, color, rnd)) }
    LaunchedEffect(text) {
        if (instant || done) { shown = AnnotatedString(text); return@LaunchedEffect }
        if (delayMs > 0) delay(delayMs.toLong())
        val steps = (durationMs / 34).coerceAtLeast(8)
        for (s in 0..steps) {
            shown = scrambleFrame(text, s / steps.toFloat(), color, rnd)
            delay(34)
        }
        shown = AnnotatedString(text)
        done = true
    }
    Text(
        shown, modifier = modifier, color = color, fontSize = fontSize, fontWeight = fontWeight,
        fontFamily = fontFamily, letterSpacing = letterSpacing, maxLines = maxLines,
    )
}

/** Valeur numérique qui défile : vers le haut quand elle monte, vers le bas quand elle descend. */
@Composable
fun RollText(
    value: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    color: Color = Color.White,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontFamily: FontFamily? = null,
) {
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(tween(190)) { if (up) it / 2 else -it / 2 } + fadeIn(tween(150))) togetherWith
                (slideOutVertically(tween(190)) { if (up) -it / 2 else it / 2 } + fadeOut(tween(90)))
        },
        modifier = modifier, label = "roll",
    ) { v -> Text("$v$suffix", color = color, fontSize = fontSize, fontFamily = fontFamily, maxLines = 1) }
}
