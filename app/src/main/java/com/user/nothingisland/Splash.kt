package com.user.nothingisland

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val SPLASH_POOL = "ABCDEFGHKLMNOPRSTUVXYZ0123456789#%*+=/"

/**
 * Animation de démarrage : un point rouge (la caméra) s'allume au centre, une onde fait apparaître une grille de points
 * matricielle, le point s'ouvre en île, puis le nom s'écrit lettre par lettre. Toucher l'écran passe l'animation.
 */
@Composable
fun SplashScreen(onReveal: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { typeface = Fonts.dot(ctx) } }
    val grid = remember { Animatable(0f) }
    val pill = remember { Animatable(0f) }
    val dotIn = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var skipped by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val intro = launch {
            coroutineScope {
                launch { grid.animateTo(1f, tween(1300, easing = LinearOutSlowInEasing)) }
                launch { delay(250); dotIn.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
                launch { delay(800); pill.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow)) }
                launch { delay(1350); ring.animateTo(1f, tween(800, easing = LinearOutSlowInEasing)) }
                launch { delay(1300); text.animateTo(1f, tween(800, easing = LinearEasing)) }
            }
            delay(350)
        }
        val skip = launch { snapshotFlow { skipped }.first { it }; intro.cancel() }
        intro.join()
        skip.cancel()
        onReveal()
        exit.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        onDone()
    }

    val title = "NOTHING ISLAND"
    val sub = "ISLAND DYNAMIQUE  ·  V" + BuildConfig.VERSION_NAME
    val red = Color(0xFFD71921)
    Canvas(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = 1f - exit.value; scaleX = 1f + 0.06f * exit.value; scaleY = 1f + 0.06f * exit.value }
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { skipped = true },
    ) {
        val d = density
        val cx = size.width / 2f
        val cy = size.height * 0.42f
        val step = 16f * d
        val maxR = hypot(max(cx, size.width - cx), max(cy, size.height - cy))

        // Onde de points
        val front = grid.value * 1.3f
        val dim = 1f - 0.65f * pill.value.coerceIn(0f, 1f)
        var y = step / 2f
        while (y < size.height) {
            var x = step / 2f
            while (x < size.width) {
                val r = hypot(x - cx, y - cy) / maxR
                val k = (front - r).coerceIn(0f, 1f)
                if (k > 0f) {
                    val edge = (1f - abs(front - r - 0.08f) * 7f).coerceIn(0f, 1f)
                    val a = ((0.22f + 0.7f * edge) * min(1f, k * 6f) * dim).coerceIn(0f, 1f)
                    drawCircle(Color.White.copy(alpha = a), radius = (1.4f + 1.3f * edge) * d, center = Offset(x, y))
                }
                x += step
            }
            y += step
        }

        // Logo : un point rouge apparaît, la capsule blanche s'ouvre autour et le point glisse à droite
        val p = pill.value
        val logoW = 156f * d
        val logoH = logoW * 0.4375f
        val rDot = logoH * 0.355f
        val padR = logoH * 0.164f
        val w = 2f * rDot + (logoW - 2f * rDot) * p
        val h = 2f * rDot + (logoH - 2f * rDot) * p.coerceIn(0f, 1.1f)
        val tl = Offset(cx - w / 2f, cy - h / 2f)
        val sz = Size(w, h)
        val dotX = cx + (w / 2f - rDot - padR * p)
        val dIn = dotIn.value.coerceAtLeast(0f)

        // Halo blanc (lueur du logo)
        val glow = (p * 1.2f).coerceIn(0f, 1f)
        if (glow > 0f) for (i in 1..9) {
            val inf = i * 4.5f * d
            drawRoundRect(
                Color.White.copy(alpha = 0.085f * glow * (1f - i / 10f)), Offset(tl.x - inf, tl.y - inf),
                Size(w + 2 * inf, h + 2 * inf), CornerRadius((h + 2 * inf) / 2f),
            )
        }
        // Onde de choc autour du logo
        val rg = ring.value
        if (rg > 0f && rg < 1f) {
            val inf = rg * 40f * d
            drawRoundRect(
                Color.White.copy(alpha = 0.45f * (1f - rg)), Offset(tl.x - inf, tl.y - inf), Size(w + 2 * inf, h + 2 * inf),
                CornerRadius((h + 2 * inf) / 2f), Stroke(2f * d),
            )
        }
        // Capsule blanche (n'apparaît qu'avec le point rouge)
        if (dIn > 0.02f) {
            drawRoundRect(Color.White.copy(alpha = (p * 6f).coerceIn(0f, 1f)), tl, sz, CornerRadius(h / 2f))
            // Ombre douce sous le point
            for (i in 1..5) drawCircle(Color.Black.copy(alpha = 0.05f * (p * 4f).coerceIn(0f, 1f)), rDot * dIn + i * 2.4f * d, Offset(dotX, cy + 2.5f * d))
            drawCircle(Color(0xFFFF3131), rDot * dIn, Offset(dotX, cy))
        }

        // Titre, lettre par lettre
        val t = text.value
        drawIntoCanvas { c ->
            paint.textSize = 24f * d
            val spacing = 5f * d
            val widths = title.map { paint.measureText(it.toString()) }
            val total = widths.sum() + spacing * (title.length - 1)
            var x0 = cx - total / 2f
            val baseY = cy + 100f * d
            title.forEachIndexed { i, ch ->
                val a = (t * (title.length + 4) - i).coerceIn(0f, 1f)
                // Le glyphe se décode : quelques caractères au hasard avant de se fixer
                val shown = if (a > 0f && a < 0.85f && !ch.isWhitespace()) SPLASH_POOL[((t * 90).toInt() + i * 7) % SPLASH_POOL.length] else ch
                paint.color = android.graphics.Color.WHITE
                paint.alpha = (a.coerceAtLeast(if (a > 0f) 0.5f else 0f) * 255).toInt()
                c.nativeCanvas.drawText(shown.toString(), x0, baseY + (1f - a) * 12f * d, paint)
                x0 += widths[i] + spacing
            }
            paint.textSize = 11f * d
            paint.color = 0xFF8E8E8E.toInt()
            paint.alpha = (t * 255).toInt()
            val sw = paint.measureText(sub)
            c.nativeCanvas.drawText(sub, cx - sw / 2f, baseY + 30f * d, paint)
        }
    }
}
