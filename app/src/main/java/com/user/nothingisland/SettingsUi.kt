package com.user.nothingisland

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ───────── Composants communs (inspirés des écrans de réglage de l'autre appli) ─────────

/** Écran secondaire : bouton retour + titre, et un bouton flottant optionnel en bas. */
@Composable
fun SubScreen(
    title: String,
    onBack: () -> Unit,
    bottom: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
        ) {
            item {
                Row(Modifier.padding(top = 20.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RoundBtn(Icons.AutoMirrored.Rounded.ArrowBack, NWhite, onBack)
                    Spacer(Modifier.width(14.dp))
                    ScrambleText(title, fontFamily = dotFont(), fontSize = 28.sp, color = NWhite, durationMs = 560)
                }
            }
            content()
        }
        if (bottom != null) {
            Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)) { bottom() }
        }
    }
}

@Composable
fun FloatingAction(text: String, icon: ImageVector, onClick: () -> Unit) = PressSource { src ->
    val ctx = LocalContext.current
    var taps by remember { mutableIntStateOf(0) }
    Button(
    onClick = { Sfx.play(ctx, R.raw.sfx_menu); taps++; onClick() }, shape = RoundedCornerShape(50),
    colors = ButtonDefaults.buttonColors(containerColor = NWhite, contentColor = Color.Black),
    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp), interactionSource = src, modifier = Modifier.pressScale(src)) {
    if (icon == Icons.Rounded.PlayArrow) PlayIcon(taps, Color.Black, 22.dp)
    else Icon(icon, null, modifier = Modifier.size(22.dp))
    Spacer(Modifier.width(10.dp))
    Text(text.uppercase(), fontFamily = dotFont(), fontSize = 14.sp)
} }

@Composable
fun NavRow(title: String, desc: String, icon: ImageVector, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().bounceClick(onClick).padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = NRed)
    }
    Spacer(Modifier.width(12.dp))
    TitleDesc(title, desc, Modifier.weight(1f))
    Icon(Icons.Rounded.ChevronRight, null, tint = NGray)
}

@Composable
fun Hint(text: String) = Text(
    text, color = NGray, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
)

@Composable
fun ResetButton(label: String = "Réinitialiser", onClick: () -> Unit) {
    val ctx = LocalContext.current
    TextButton(onClick = { Sfx.play(ctx); onClick() }) {
        Text(label.uppercase(), fontFamily = dotFont(), color = NGray, fontSize = 12.sp)
    }
}

/** Curseur avec boutons − / + , valeur affichée et action de remise à zéro (ex. « Centrer »). */
@Composable
fun NumberSlider(
    label: String, value: Int, min: Int, max: Int, unit: String = "", step: Int = 1,
    onChange: (Int) -> Unit, resetLabel: String? = null, onReset: (() -> Unit)? = null,
    minusIcon: ImageVector = Icons.Rounded.Remove, plusIcon: ImageVector = Icons.Rounded.Add,
) {
    val ctx = LocalContext.current
    Column(Modifier.padding(top = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = NWhite, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(10.dp))
            RollText(value, suffix = unit, color = NGray, fontSize = 15.sp, fontFamily = dotFont())
            Spacer(Modifier.weight(1f))
            if (resetLabel != null && onReset != null) {
                Text(
                    resetLabel.uppercase(), fontFamily = dotFont(), color = NRed, fontSize = 12.sp,
                    modifier = Modifier.clickable { Haptics.pulse(ctx, "app"); Sfx.play(ctx); onReset() }.padding(8.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundBtn(minusIcon, NWhite) { Haptics.pulse(ctx, "app"); onChange((value - step).coerceIn(min, max)) }
            Slider(
                value.toFloat(), { onChange((Math.round(it / step) * step).coerceIn(min, max)) },
                valueRange = min.toFloat()..max.toFloat(),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                colors = SliderDefaults.colors(thumbColor = NRed, activeTrackColor = NRed, inactiveTrackColor = NLine),
            )
            RoundBtn(plusIcon, NWhite) { Haptics.pulse(ctx, "app"); onChange((value + step).coerceIn(min, max)) }
        }
    }
}

/** NumberSlider relié à une préférence. `tick` force la relecture après une réinitialisation. */
@Composable
fun PrefSlider(
    label: String, key: String, def: Int, min: Int, max: Int, unit: String = "", step: Int = 1,
    resetLabel: String? = null, tick: Int = 0,
    minusIcon: ImageVector = Icons.Rounded.Remove, plusIcon: ImageVector = Icons.Rounded.Add,
    onValue: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    var v by remember(tick) { mutableIntStateOf(Prefs.int(ctx, key, def)) }
    fun set(n: Int) {
        v = n; Prefs.putInt(ctx, key, n); onValue(n)
        if (key == "adj_x" || key == "adj_y") IslandService.overlay?.reposition() else IslandService.overlay?.applyStyle()
    }
    NumberSlider(label, v, min, max, unit, step, { set(it) }, resetLabel, { set(def) }, minusIcon, plusIcon)
}

/** Sélecteur segmenté : la pastille rouge glisse (avec un léger rebond) vers l'option choisie. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val ctx = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF1A1A1A)).padding(4.dp)) {
        val seg = maxWidth / options.size
        val off by animateDpAsState(seg * selected, spring(dampingRatio = 0.72f, stiffness = 450f), label = "seg")
        Box(Modifier.offset(x = off).width(seg).height(46.dp).clip(RoundedCornerShape(20.dp)).background(NRed))
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, s ->
                val c by animateColorAsState(if (i == selected) Color.White else NGray, tween(200), label = "segC")
                Box(
                    Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(20.dp))
                        .bounceClick { if (i != selected) { Haptics.pulse(ctx, "app"); onSelect(i) } },
                    contentAlignment = Alignment.Center,
                ) { Text(s, fontFamily = dotFont(), fontSize = 13.sp, maxLines = 1, color = c) }
            }
        }
    }
}

@Composable
fun PrefSegmented(
    title: String, options: List<String>, key: String, def: Int, tick: Int = 0,
    onValue: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    var v by remember(tick) { mutableIntStateOf(Prefs.int(ctx, key, def)) }
    SectionTitle(title)
    Segmented(options, v) { v = it; Prefs.putInt(ctx, key, it); onValue(it); IslandService.overlay?.applyStyle() }
}

@Composable
fun PrefToggle(title: String, desc: String, key: String, def: Boolean, tick: Int = 0, onValue: (Boolean) -> Unit = {}) {
    val ctx = LocalContext.current
    var v by remember(tick) { mutableStateOf(Prefs.bool(ctx, key, def)) }
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TitleDesc(title, desc, Modifier.weight(1f))
        NSwitch(v) { v = it; Prefs.putBool(ctx, key, it); onValue(it); IslandService.overlay?.applyStyle() }
    }
}

fun resetPrefs(ctx: android.content.Context, keys: List<String>) {
    Prefs.reset(ctx, keys)
    IslandService.overlay?.applyStyle()
}

/** Aperçu statique : caméra seule (réduite) ou mini capsule. `reticle` montre le viseur de centrage. */
@Composable
fun IslandPreview(
    mini: Boolean, squircle: Boolean = false, scalePct: Int = 90, offsetX: Int = 0, offsetY: Int = 0, reticle: Boolean = false,
) {
    val k = scalePct / 90f
    val h = (30 * k).dp
    val w = (112 * k).dp
    Box(
        Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF262626)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.padding(top = 36.dp).offset(x = (offsetX / 2).dp, y = (offsetY / 2).dp), contentAlignment = Alignment.Center) {
            if (mini || reticle) {
                Box(Modifier.size(w, h).clip(if (squircle) RoundedCornerShape(11.dp) else RoundedCornerShape(50)).background(Color.Black))
            }
            if (reticle) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF3A3A3A)).border(1.5.dp, Color(0xFF8C8C8C), CircleShape), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(17.dp).clip(CircleShape).background(Color(0xFFE53935)).border(1.5.dp, Color.White, CircleShape))
                }
            } else {
                Box(Modifier.size(22.dp).clip(CircleShape).background(if (mini) Color(0xFF3A3A3A) else Color.Black))
            }
        }
    }
}

/**
 * Aperçu animé : rejoue en boucle l'apparition et la sortie de l'île avec EXACTEMENT les mêmes courbes, durées,
 * décalages (largeur d'abord à l'ouverture, hauteur d'abord à la fermeture) et effets que le vrai Island.
 */
@Composable
fun AnimPreview(
    mini: Boolean, squircle: Boolean, style: Int, bounce: Int, ms: Int, fx: Int, reduce: Boolean, press: Boolean, trigger: Int,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d = if (reduce) ms * 0.6f else ms.toFloat()
    val kind = if (reduce) ExpandStyle.FRUIT else style
    val rebound = if (reduce) 0 else bounce
    val durIn = (d * 1.4f * ExpandStyle.duration(kind)).toInt().coerceAtLeast(120)     // = Mode.IN du vrai Island
    val durOut = (d * 0.8f).toInt().coerceAtLeast(100)    // = Mode.OUT_IDLE
    val raw = remember { Animatable(0f) }
    var opening by remember { mutableStateOf(true) }
    var shownOnce by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf(false) }

    LaunchedEffect(trigger, mini, style, bounce, ms, fx, reduce) {
        open = false; shownOnce = false; opening = false; raw.snapTo(1f)
        delay(350)
        while (true) {
            opening = true; open = true; shownOnce = true
            raw.snapTo(0f); raw.animateTo(1f, tween(durIn, easing = LinearEasing))
            delay(1700)
            opening = false; open = false
            raw.snapTo(0f); raw.animateTo(1f, tween(durOut, easing = LinearEasing))
            delay(900)
        }
    }

    val emph = remember { CubicBezierEasing(0.2f, 0f, 0f, 1f) }
    val exitE = remember { CubicBezierEasing(0.4f, 0f, 0.2f, 1f) }
    fun prog(r: Float, lag: Float, ease: (Float) -> Float) = ease(((r - lag) / (1f - lag)).coerceIn(0f, 1f))

    val idleW = if (mini) 112f else 30f
    val idleH = 30f
    val openW = 236f
    val openH = 58f
    val r = raw.value
    // Ouverture : la largeur part en premier, la hauteur suit. Fermeture : l'inverse, sans ressort.
    val (w, h) = when {
        !shownOnce -> idleW to idleH
        opening -> (idleW + (openW - idleW) * ExpandStyle.width(kind, rebound, r)) to (idleH + (openH - idleH) * ExpandStyle.height(kind, rebound, r))
        else -> (openW + (idleW - openW) * prog(r, 0.08f, { exitE.transform(it) })) to
            (openH + (idleH - openH) * prog(r, 0f, { exitE.transform(it) }))
    }
    val closedIdle = !opening || !shownOnce
    val cornerDp = if (squircle && mini && closedIdle) h * 0.34f else minOf(h / 2f, 34f)

    // Le contenu entre depuis la caméra (ouverture) et s'efface en premier (fermeture)
    val (contentAlpha, shift) = when {
        !shownOnce -> 0f to 14f
        opening -> { val p = emph.transform(((r - 0.2f) / 0.5f).coerceIn(0f, 1f)); p to 14f * (1f - p) }
        else -> { val p = (r / 0.4f).coerceIn(0f, 1f); (1f - p) to 10f * p }
    }
    val inShown = shownOnce && (opening || r < 1f)

    val pop = remember { Animatable(1f) }
    val flash = remember { Animatable(0f) }
    val dotS = remember { Animatable(1f) }
    val pressS = remember { Animatable(1f) }
    val overshoot = remember { { k: Float -> Easing { t -> val u = t - 1f; u * u * ((k + 1f) * u + k) + 1f } } }
    val decel = remember { Easing { t -> 1f - (1f - t) * (1f - t) } }
    LaunchedEffect(open) {
        if (open && fx > 0 && !reduce) {
            val strong = fx >= 2
            launch { delay(120); flash.snapTo(1f); flash.animateTo(0f, tween(800, easing = decel)) }
            launch {
                dotS.snapTo(0f); delay((d * 200 / 380f).toLong())
                dotS.animateTo(1f, tween((d * 440 / 380f).toInt().coerceAtLeast(80), easing = overshoot(if (strong) 5f else 3.2f)))
            }
            if (strong) launch {
                delay(120); pop.animateTo(1.05f, tween(120, easing = decel))
                pop.animateTo(1f, tween(320, easing = overshoot(2.2f)))
            }
        } else { dotS.snapTo(1f) }
    }

    val shape = RoundedCornerShape(maxOf(cornerDp, 0f).dp)
    val flashW = if (fx >= 2) 3.dp else 2.dp
    Box(
        Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF262626)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            Modifier.padding(top = 24.dp)
                .graphicsLayer { val sc = pop.value * pressS.value; scaleX = sc; scaleY = sc }
                .size(maxOf(w, 1f).dp, maxOf(h, 1f).dp)
                .clip(shape).background(Color.Black)
                .then(if (flash.value > 0.02f) Modifier.border(flashW, NRed.copy(alpha = flash.value), shape) else Modifier)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    Sfx.play(ctx)
                    scope.launch {
                        if (press && !reduce) {
                            pressS.snapTo(1f); pressS.animateTo(0.95f, tween(70))
                            pressS.animateTo(1f, tween(260, easing = overshoot(3f)))
                        }
                    }
                },
        ) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(18.dp).clip(CircleShape).background(Color(0xFF3A3A3A)))
            Row(
                Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 14.dp).graphicsLayer { alpha = contentAlpha },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.graphicsLayer { translationX = shift * density }, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).graphicsLayer { scaleX = dotS.value; scaleY = dotS.value }.clip(CircleShape).background(NRed))
                    Spacer(Modifier.width(6.dp))
                    // Le texte se décode à chaque ouverture, comme sur le vrai Island
                    key(open) {
                        if (inShown) ScrambleText("BATTERIE", fontFamily = dotFont(), color = Color.White, fontSize = 9.sp, durationMs = (d * 460 / 380f).toInt(), delayMs = (d * 0.4f).toInt())
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.graphicsLayer { translationX = -shift * density }) {
                    key(open) {
                        if (inShown) ScrambleText("FAIBLE", fontFamily = dotFont(), color = NGray, fontSize = 9.sp, durationMs = (d * 460 / 380f).toInt(), delayMs = (d * 0.4f).toInt() + 60)
                    }
                }
            }
        }
    }
}

/** Aperçu des limites : écran réduit avec marges (zones rouges), largeur max (pointillés), île et carte bornées. */
@Composable
fun LimitsPreview(maxWPct: Int, edge: Int, cardW: Int, cardH: Int) {
    val sw = LocalConfiguration.current.screenWidthDp.coerceAtLeast(300)
    val maxW = minOf(sw - 2 * edge, sw * maxWPct / 100).coerceAtLeast(80)
    // La carte a sa propre largeur : elle ne dépend plus de la largeur max de l'île
    val cw = minOf(sw - 2 * edge, cardW).coerceAtLeast(80)
    val ch = minOf(cardH, 600)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val frameW = maxWidth * 0.6f
        val k = frameW.value / sw
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(
                Modifier.width(frameW).height(360.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xFF262626))
                    .border(1.dp, NLine, RoundedCornerShape(24.dp)),
            ) {
                Box(Modifier.align(Alignment.TopStart).fillMaxHeight().width((edge * k).dp).background(NRed.copy(alpha = 0.22f)))
                Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width((edge * k).dp).background(NRed.copy(alpha = 0.22f)))
                Canvas(Modifier.fillMaxSize()) {
                    val half = (maxW / 2f) * k * density
                    val fx = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                    listOf(size.width / 2 - half, size.width / 2 + half).forEach { x ->
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 2f, pathEffect = fx)
                    }
                }
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = (12 * k).dp).width((maxW * k).dp).height((34 * k).coerceAtLeast(14f).dp)
                        .clip(RoundedCornerShape(50)).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) { Text("$maxW dp", fontFamily = dotFont(), color = NGray, fontSize = 9.sp, maxLines = 1) }
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = (60 * k).dp).width((cw * k).dp).height((ch * k).dp)
                        .clip(RoundedCornerShape((28 * k).dp)).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) { Text("$cw × $ch dp", fontFamily = dotFont(), color = NGray, fontSize = 10.sp, maxLines = 1) }
            }
        }
    }
}

/** Réglages du paysage, avec l'aperçu qui suit chaque changement. */
@Composable
private fun LandscapeSection(tick: Int, cardW: Int, cardH: Int) {
    val ctx = LocalContext.current
    val baseScale = Prefs.int(ctx, "size_pct", Defaults.SIZE_PCT)
    val baseLen = Prefs.int(ctx, "len_adj", Defaults.LEN_ADJ)
    val baseH = Prefs.int(ctx, "h_adj", Defaults.H_ADJ)
    val baseCorner = Prefs.int(ctx, "corner_dp", 34)
    val defMode = if (Prefs.bool(ctx, "hide_landscape", true)) 0 else 2
    var mode by remember { mutableIntStateOf(Prefs.int(ctx, "land_mode", defMode)) }
    var scale by remember { mutableIntStateOf(Prefs.int(ctx, "land_size_pct", baseScale)) }
    var len by remember { mutableIntStateOf(Prefs.int(ctx, "land_len_adj", baseLen)) }
    var hAdj by remember { mutableIntStateOf(Prefs.int(ctx, "land_h_adj", baseH)) }
    var corner by remember { mutableIntStateOf(Prefs.int(ctx, "land_corner_dp", baseCorner)) }
    var posY by remember { mutableIntStateOf(Prefs.int(ctx, "land_adj_y", 0)) }
    var open by remember { mutableStateOf(false) }
    var landW by remember { mutableIntStateOf(Prefs.int(ctx, "land_max_card_w", cardW)) }
    var landH by remember { mutableIntStateOf(Prefs.int(ctx, "land_max_card_h", cardH)) }

    LandscapePreview(mode, open, scale, len, hAdj, corner, posY, landW, landH)
    Hint("Aperçu de ton écran tourné : il change en même temps que les curseurs (proportions approchées).")
    Segmented(listOf("Au repos", "Agrandie"), if (open) 1 else 0) { open = it == 1 }
    Spacer(Modifier.height(10.dp))
    NCard {
        PrefSegmented("Affichage", listOf("Masquer", "Notifs", "Toujours"), "land_mode", defMode, tick) { mode = it }
        DotDivider()
        PrefSlider("Position verticale", "land_adj_y", 0, -8, 60, " dp", resetLabel = "Réinitialiser", tick = tick,
            minusIcon = Icons.Rounded.KeyboardArrowUp, plusIcon = Icons.Rounded.KeyboardArrowDown) { posY = it }
        PrefSlider("Longueur", "land_len_adj", baseLen, -30, 500, " dp", resetLabel = "Réinitialiser", tick = tick) { len = it }
        PrefSlider("Hauteur", "land_h_adj", baseH, -8, 16, " dp", resetLabel = "Réinitialiser", tick = tick) { hAdj = it }
        PrefSlider("Taille globale", "land_size_pct", baseScale, 60, 140, " %", step = 5, resetLabel = "Réinitialiser", tick = tick) { scale = it }
        PrefSlider("Arrondi (Island agrandi)", "land_corner_dp", baseCorner, 8, 40, " dp", resetLabel = "Réinitialiser", tick = tick) { corner = it }
        DotDivider()
        PrefSlider("Largeur agrandie", "land_max_card_w", cardW, 240, 720, " dp", step = 4, resetLabel = "Réinitialiser", tick = tick) { landW = it; open = true }
        PrefSlider("Hauteur max agrandie", "land_max_card_h", cardH, 100, 400, " dp", step = 10, resetLabel = "Réinitialiser", tick = tick) { landH = it; open = true }
        Spacer(Modifier.height(8.dp))
    }
}

/** Écran en paysage réduit : l'île (ou la carte) à l'échelle, caméra sur le côté. */
@Composable
private fun LandscapePreview(mode: Int, open: Boolean, scalePct: Int, len: Int, hAdj: Int, corner: Int, posY: Int, cardW: Int, cardH: Int) {
    val cfg = LocalConfiguration.current
    val long = maxOf(cfg.screenWidthDp, cfg.screenHeightDp).coerceAtLeast(600)
    val short = minOf(cfg.screenWidthDp, cfg.screenHeightDp).coerceAtLeast(300)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val k = maxWidth.value / long
        val top = maxOf(0, 8 + posY)
        val w = if (open) minOf(cardW, long - 24) else maxOf(28, minOf(28 + len, long - 16))
        val h = if (open) minOf(cardH, short - top - 8) else maxOf((32 * scalePct / 100) + hAdj, 30)
        val radius = if (open) minOf(corner, h / 2) else h / 2
        Box(
            Modifier.fillMaxWidth().height((short * k).dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF262626))
                .border(1.dp, NLine, RoundedCornerShape(18.dp)),
        ) {
            Box(Modifier.align(Alignment.CenterStart).padding(start = 6.dp).size(9.dp).clip(CircleShape).background(Color.Black))
            if (mode == 0) Text("Masquée en paysage", color = NGray, fontSize = 12.sp, modifier = Modifier.align(Alignment.Center))
            else {
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = (top * k).dp).size((w * k).dp, (h * k).dp)
                        .clip(RoundedCornerShape((radius * k).dp)).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) { Box(Modifier.size(5.dp).clip(CircleShape).background(NRed)) }
                if (mode == 1) Text("Visible seulement pour les notifications", color = NGray, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
            }
        }
    }
}

// ───────── Écrans ─────────

@Composable
fun SizePositionScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var x by remember { mutableIntStateOf(Prefs.int(ctx, "adj_x", Defaults.ADJ_X)) }
    var y by remember { mutableIntStateOf(Prefs.int(ctx, "adj_y", Defaults.ADJ_Y)) }
    var mw by remember { mutableIntStateOf(Prefs.int(ctx, "max_w_pct", Defaults.MAX_W_PCT)) }
    var edge by remember { mutableIntStateOf(Prefs.int(ctx, "edge_margin", Defaults.EDGE_MARGIN)) }
    var cardW by remember { mutableIntStateOf(Prefs.int(ctx, "max_card_w", Defaults.MAX_CARD_W)) }
    var cardH by remember { mutableIntStateOf(Prefs.int(ctx, "max_card_h", Defaults.MAX_CARD_H)) }

    // Le viseur n'existe que sur cet écran (et seulement quand l'appli est au premier plan)
    LifecycleResumeEffect(Unit) {
        whenIslandReady(ctx) { IslandService.overlay?.setGuide(true) }
        onPauseOrDispose { IslandService.overlay?.setGuide(false) }
    }

    SubScreen("Taille et position", onBack) {
        item {
            Spacer(Modifier.height(16.dp)); SectionTitle("Viseur de centrage")
            IslandPreview(mini = true, offsetX = x, offsetY = y, reticle = true)
            Hint("Place le rond rouge pile sous la caméra avec Position X/Y : il doit disparaître derrière le trou, il ne reste qu'un fin liseré. Le viseur s'affiche sur ton écran uniquement ici.")
        }
        item {
            key(tick) {
                NCard {
                    PrefSlider("Position X", "adj_x", Defaults.ADJ_X, -80, 80, " dp", resetLabel = "Centrer", tick = tick,
                        minusIcon = Icons.Rounded.ChevronLeft, plusIcon = Icons.Rounded.ChevronRight) { x = it }
                    PrefSlider("Position Y", "adj_y", Defaults.ADJ_Y, -40, 40, " dp", resetLabel = "Centrer", tick = tick,
                        minusIcon = Icons.Rounded.KeyboardArrowUp, plusIcon = Icons.Rounded.KeyboardArrowDown) { y = it }
                    PrefSlider("Largeur", "len_adj", Defaults.LEN_ADJ, -30, 150, " dp", resetLabel = "Réinitialiser", tick = tick)
                    PrefSlider("Hauteur", "h_adj", Defaults.H_ADJ, -8, 16, " dp", resetLabel = "Réinitialiser", tick = tick)
                    PrefSlider("Taille globale", "size_pct", Defaults.SIZE_PCT, 60, 140, " %", step = 5, resetLabel = "Réinitialiser", tick = tick)
                    PrefSlider("Marge autour de la caméra", "gap_adj", Defaults.GAP_ADJ, -6, 24, " dp", resetLabel = "Réinitialiser", tick = tick)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Hint("La position et la taille du trou de la caméra sont détectées automatiquement. Ajuste seulement si Island est décalé.")
            SectionTitle("Cercle autour de la caméra")
            key(tick) {
                NCard {
                    PrefSlider("Position X du cercle", "ring_x", Defaults.RING_X, -30, 30, " dp", resetLabel = "Centrer", tick = tick,
                        minusIcon = Icons.Rounded.ChevronLeft, plusIcon = Icons.Rounded.ChevronRight)
                    PrefSlider("Position Y du cercle", "ring_y", Defaults.RING_Y, -30, 30, " dp", resetLabel = "Centrer", tick = tick,
                        minusIcon = Icons.Rounded.KeyboardArrowUp, plusIcon = Icons.Rounded.KeyboardArrowDown)
                    PrefSlider("Taille du cercle", "ring_size", Defaults.RING_SIZE, -8, 70, " dp", resetLabel = "Réinitialiser", tick = tick)
                    PrefSlider("Épaisseur du cercle", "ring_w", Defaults.RING_W, 1, 8, " dp", resetLabel = "Réinitialiser", tick = tick)
                    Spacer(Modifier.height(8.dp))
                }
            }
            Hint("Le cercle s'affiche en direct sur la caméra tant que tu es sur cet écran (s'il est activé dans les animations).")
            SectionTitle("Limites (anti-débordement)")
            LimitsPreview(mw, edge, cardW, cardH)
            Hint("Zones rouges : marge d'écran. Pointillés : largeur max d'Island (un texte trop long défile ou est coupé). Noir : Island (contenu long) et la carte, chacun à sa propre taille limite (la carte ne dépend pas de la largeur d'Island). Le même visuel s'affiche en vrai sur ton écran quand tu bouges un curseur.")
            Spacer(Modifier.height(8.dp))
            key(tick) {
                NCard {
                    PrefSlider("Largeur max d'Island", "max_w_pct", Defaults.MAX_W_PCT, 20, 100, " %", step = 5, resetLabel = "Réinitialiser", tick = tick) { mw = it; IslandService.overlay?.showLimits() }
                    PrefSlider("Marge d'écran", "edge_margin", Defaults.EDGE_MARGIN, 4, 64, " dp", resetLabel = "Réinitialiser", tick = tick) { edge = it; IslandService.overlay?.showLimits() }
                    PrefSlider("Largeur max de la carte", "max_card_w", Defaults.MAX_CARD_W, 240, 480, " dp", step = 4, resetLabel = "Réinitialiser", tick = tick) { cardW = it; IslandService.overlay?.showLimits() }
                    PrefSlider("Hauteur max de la carte", "max_card_h", Defaults.MAX_CARD_H, 160, 600, " dp", step = 10, resetLabel = "Réinitialiser", tick = tick) { cardH = it; IslandService.overlay?.showLimits() }
                    DotDivider()
                    PrefToggle("Visuel sur Island", "Affiche les limites directement sur ton écran, à la place réelle d'Island. Sinon, seulement quand tu règles un curseur.", "limits_live", false, tick) { IslandService.overlay?.showLimits() }
                }
            }
            Hint("Island et les cartes ne dépassent jamais ces tailles, quel que soit le contenu. Carte par défaut : 310 × 160 dp. La position est aussi bornée pour rester dans l'écran.")
            SectionTitle("En paysage")
            key(tick) { LandscapeSection(tick, cardW, cardH) }
            ResetButton("Tout réinitialiser") {
                resetPrefs(ctx, listOf("hide_landscape", "land_mode", "land_size_pct", "land_len_adj", "land_h_adj", "land_corner_dp", "land_adj_y", "land_max_card_w", "land_max_card_h", "adj_x", "adj_y", "len_adj", "h_adj", "size_pct", "gap_adj", "max_w_pct", "edge_margin", "max_card_w", "max_card_h", "ring_x", "ring_y", "ring_size", "ring_w"))
                x = Defaults.ADJ_X; y = Defaults.ADJ_Y; mw = Defaults.MAX_W_PCT; edge = Defaults.EDGE_MARGIN
                cardW = Defaults.MAX_CARD_W; cardH = Defaults.MAX_CARD_H; tick++
            }
        }
    }
}

@Composable
fun AnimationsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var trigger by remember { mutableIntStateOf(0) }
    var mini by remember { mutableStateOf(true) }
    var ms by remember(tick) { mutableIntStateOf(Prefs.int(ctx, "anim_ms", 380)) }
    var style by remember { mutableIntStateOf(Prefs.int(ctx, "anim_style", 0)) }
    var bounce by remember { mutableIntStateOf(Prefs.int(ctx, "bounce", 1)) }
    var fx by remember { mutableIntStateOf(Prefs.int(ctx, "fx_level", 1)) }
    var reduce by remember { mutableStateOf(Prefs.bool(ctx, "reduce_anim", false)) }
    var press by remember { mutableStateOf(Prefs.bool(ctx, "press_fx", true)) }
    SubScreen("Animations", onBack, bottom = {
        FloatingAction("Animer", Icons.Rounded.PlayArrow) { trigger++; testEvent(ctx, IslandEvent.APP_UPDATED) }
    }) {
        item {
            Spacer(Modifier.height(16.dp))
            AnimPreview(mini, Prefs.int(ctx, "idle_shape", 0) == 1, style, bounce, ms, fx, reduce, press, trigger)
            Hint("Aperçu en boucle avec tes réglages. Touche la capsule pour tester l'effet au toucher. « Animer » rejoue aussi sur le vrai Island.")
            SectionTitle("État de l'aperçu")
            Segmented(listOf("Réduite", "Mini"), if (mini) 1 else 0) { mini = it == 1 }
            key(tick) {
                PrefSegmented("Style d'animation d'expansion", listOf("Fruit", "Robot", "Élastique", "Doux"), "anim_style", 0, tick) { style = it }
                PrefSegmented("Intensité du rebond", listOf("Aucun", "Normal", "Élevé", "Max"), "bounce", 1, tick) { bounce = it }
                Hint("Le rebond agit sur les styles Fruit et Élastique. Robot avance par crans, Doux glisse lentement.")
                SectionTitle("Durée de l'animation")
                NCard {
                    NumberSlider("Durée", ms * 100 / 380, 40, 210, " %", step = 10, onChange = {
                        ms = it * 380 / 100; Prefs.putInt(ctx, "anim_ms", ms)
                    }, resetLabel = "Réinitialiser", onReset = { ms = 380; Prefs.putInt(ctx, "anim_ms", 380) })
                    Spacer(Modifier.height(8.dp))
                }
                PrefSegmented("Intensité des effets", listOf("Aucun", "Normal", "Intense"), "fx_level", 1, tick) { fx = it }
                Hint("Normal : éclat du contour et pulsation du point. Intense : en plus, pop élastique de la capsule.")
                SectionTitle("Autre")
                NCard {
                    PrefToggle("Effet au toucher", "La capsule s'enfonce puis rebondit quand tu appuies dessus", "press_fx", true, tick) { press = it }
                    DotDivider()
                    PrefToggle("Cercle autour de la caméra", "Un arc tourne autour de la caméra quand la carte est ouverte", "cam_ring", true, tick)
                    DotDivider()
                    PrefToggle("Effets sur les messages", "Comme sur iPhone : « joyeux anniversaire », « bravo » ou #vague, #ballons… animent le message reçu", "msg_fx", true, tick)
                    DotDivider()
                    PrefToggle("Réduire les animations", "Plus court, sans rebond ni effets. Utile si le mouvement gêne.", "reduce_anim", false, tick) { reduce = it }
                }
            }
            SectionTitle("Essayer un effet de message")
            NCard {
                val samples = LetterFx.values().map { it.title to "#" + it.tag } + ScreenFx.values().map { it.title to "#" + it.tag }
                samples.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween) {
                        row.forEach { (name, tag) ->
                            androidx.compose.material3.TextButton(onClick = { testMessageFx(ctx, tag) }) { Text(name, color = NWhite) }
                        }
                    }
                }
            }
            ResetButton {
                resetPrefs(ctx, listOf("anim_ms", "bounce", "anim_style", "reduce_anim", "fx_level", "press_fx", "cam_ring", "msg_fx"))
                ms = 380; style = 0; bounce = 1; fx = 1; reduce = false; press = true; tick++
            }
        }
    }
}

@Composable
fun VibrationScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    SubScreen("Sons et vibrations", onBack) {
        item {
            Spacer(Modifier.height(16.dp))
            NCard {
                Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = NRed)
                    Spacer(Modifier.width(14.dp))
                    TitleDesc("Astuce", "Les boutons des cartes (lecteur, lampe…) n'ont pas de vibration séparée : ils suivent « Gestes ».")
                }
            }
            SectionTitle("Sons")
            NCard {
                PrefToggle("Sons de l'application", "Petits effets sur les boutons, les interrupteurs et le menu. Muets en silencieux et vibreur.", "sfx", true, tick)
            }
            key(tick) {
                PrefSegmented("Intensité", listOf("Non", "Légère", "Moyenne", "Forte"), "haptic_level", 1, tick) { Haptics.preview(ctx, it) }
                SectionTitle("Ce qui vibre")
                NCard {
                    PrefToggle("Ouverture et fermeture", "Quand la capsule se déploie, se réduit ou se replie", "haptic_open", true, tick)
                    DotDivider()
                    PrefToggle("Gestes", "Appuis et balayages sur la capsule, changement de carte", "haptic_gesture", true, tick)
                    DotDivider()
                    PrefToggle("Dans l'application", "Interrupteurs, curseurs et boutons dans les réglages", "haptic_app", true, tick)
                }
            }
            ResetButton { resetPrefs(ctx, listOf("haptic_level", "haptic_open", "haptic_gesture", "haptic_app", "sfx")); tick++ }
        }
    }
}

private class AppEntry(val label: String, val pkg: String, val icon: ImageBitmap)

private fun loadApps(ctx: android.content.Context): List<AppEntry> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(intent, 0)
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName != ctx.packageName }
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName, it.loadIcon(pm).toBitmap(96, 96).asImageBitmap()) }
        .sortedBy { it.label.lowercase() }
}

@Composable
fun VisibilityScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState<List<AppEntry>>(emptyList()) { value = withContext(Dispatchers.Default) { runCatching { loadApps(ctx) }.getOrDefault(emptyList()) } }
    val a11y = remember { a11yEnabled(ctx) }
    SubScreen("Visibilité de la capsule", onBack) {
        item {
            SectionTitle("Visibilité globale")
            NCard {
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Lock, null, tint = NWhite)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        PrefToggle("Island sur l'écran de verrouillage", "Selon le système ou le firmware, elle peut ne pas s'afficher correctement.", "lock_vis", true)
                    }
                }
            }
            SectionTitle("Visibilité dans les applications")
            if (!a11y) Hint("Nécessite le service d'accessibilité (onglet ISLAND) pour détecter l'application au premier plan.")
            Spacer(Modifier.height(8.dp))
        }
        items(apps, key = { it.pkg }) { e ->
            var on by remember(e.pkg) { mutableStateOf(Prefs.bool(ctx, "app_vis_${e.pkg}", true)) }
            Row(
                Modifier.padding(bottom = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(NCard).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(e.icon, null, Modifier.size(44.dp).clip(CircleShape))
                Spacer(Modifier.width(12.dp))
                TitleDesc(e.label, e.pkg, Modifier.weight(1f))
                NSwitch(on) {
                    on = it; Prefs.putBool(ctx, "app_vis_${e.pkg}", it); Haptics.pulse(ctx, "app")
                    IslandService.overlay?.refresh()
                }
            }
        }
    }
}

/** Apparence : mini capsule + forme et contour + couleurs + style musique, regroupés sur un seul écran. */
@Composable
fun AppearanceScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var shape by remember(tick) { mutableIntStateOf(Prefs.int(ctx, "idle_shape", 0)) }
    var scale by remember(tick) { mutableIntStateOf(Prefs.int(ctx, "size_pct", Defaults.SIZE_PCT)) }
    SubScreen("Apparence", onBack) {
        item {
            Spacer(Modifier.height(16.dp))
            IslandPreview(mini = true, squircle = shape == 1, scalePct = scale)
            key(tick) {
                PrefSegmented("Forme", listOf("Ronde", "Squircle"), "idle_shape", 0, tick) { shape = it }
                Spacer(Modifier.height(10.dp))
                NCard {
                    PrefToggle("Island au repos", "Petite pilule toujours visible autour de la caméra", "idle_pill", true, tick)
                    DotDivider()
                    PrefSlider("Échelle", "size_pct", Defaults.SIZE_PCT, 60, 140, " %", step = 5, resetLabel = "Réinitialiser", tick = tick) { scale = it }
                    PrefSlider("Marge autour de la caméra", "gap_adj", Defaults.GAP_ADJ, -6, 24, " dp", resetLabel = "Réinitialiser", tick = tick)
                    Spacer(Modifier.height(8.dp))
                }
                SectionTitle("Forme et contour")
                NCard {
                    StyleSlider("Arrondi (Island agrandi)", "corner_dp", 34, 8, 40, " dp")
                    StyleSlider("Épaisseur du contour", "outline_w", 0, 0, 4, " dp")
                }
                SectionTitle("Couleurs")
                NCard {
                    ColorRow("Couleur de fond", "c_bg", 0xFF000000.toInt())
                    ColorRow("Couleur du texte", "c_text", 0xFFFFFFFF.toInt())
                    ColorRow("Couleur d'accent (point, barre)", "c_accent", 0xFFD71921.toInt())
                    ColorRow("Couleur du contour", "c_outline", 0xFFFFFFFF.toInt())
                }
                SectionTitle("Lueur et écran")
                NCard {
                    PrefSwitch("Lueur animée", "Une lumière tourne autour de la capsule au repos", "glow", false)
                    ColorRow("Couleur de la lueur", "c_glow", 0xFFD71921.toInt())
                    DotDivider()
                    PrefSwitch("Protection anti-marquage", "Atténue peu à peu Island quand il reste affiché (écran OLED)", "burnin", false)
                }
                SectionTitle("Barre d'état")
                StatusBarCard()
                SectionTitle("Gestes")
                NCard {
                    PrefSwitch("Balayer pour changer", "Glisse l'île à gauche ou à droite pour passer de la musique à la navigation (ou autre élément actif)", "swipe_switch", true)
                    DotDivider()
                    PrefSwitch("Double appui : capture d'écran", "Double appui sur l'île = capture d'écran (nécessite l'accessibilité)", "dbl_shot", true)
                }
            }
            ResetButton("Réinitialiser l'apparence") {
                resetPrefs(ctx, listOf("idle_shape", "idle_pill", "mini_text", "size_pct", "gap_adj", "corner_dp", "outline_w", "c_bg", "c_text", "c_accent", "c_outline", "glow", "c_glow", "c_eq", "dynamic_color", "spin_art", "burnin", "media_collapse")); tick++
            }
        }
    }
}

/** Raccourci : masque dans la barre d'état les icônes qu'Island affiche déjà (autorisation à donner une fois depuis le PC). */
@Composable
fun StatusBarCard() {
    val ctx = LocalContext.current
    // Rétablit les icônes masquées par l'ancienne option
    LaunchedEffect(Unit) { if (StatusBarIcons.canWrite(ctx) && StatusBarIcons.isHidden(ctx)) StatusBarIcons.set(ctx, false) }
    var only by remember { mutableStateOf(StatusBarIcons.popupsHidden(ctx)) }
    NCard {
        Row(Modifier.padding(vertical = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            TitleDesc("Notifications : Island seulement",
                if (StatusBarIcons.canWrite(ctx)) "Masque les bannières Android (elles restent dans le volet)"
                else "Autorisation à donner une fois depuis le PC : " + StatusBarIcons.GRANT_CMD,
                Modifier.weight(1f))
            NSwitch(only) { if (StatusBarIcons.setPopupsHidden(ctx, it)) only = it }
        }
        Text("Mise en place (une seule fois) :\n1. Téléphone : Paramètres > À propos, touche 7 fois « Numéro de build ».\n2. Options pour les développeurs : active « Débogage USB ».\n3. Branche le téléphone au PC et accepte la demande.\n4. Sur le PC (adb installé), lance la commande copiée ci-dessous.\n5. Reviens ici et active l'option.", color = NWhite, modifier = Modifier.padding(vertical = 8.dp))
        NavRow("Copier la commande", StatusBarIcons.GRANT_CMD, Icons.Rounded.Settings) {
            ctx.getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(android.content.ClipData.newPlainText("adb", StatusBarIcons.GRANT_CMD))
        }
        DotDivider()
        NavRow("Barre d'état du téléphone", "Ouvre les réglages Android", Icons.Rounded.Settings) {
            // Aucune page officielle : on essaie la page barre d'état, sinon Affichage, sinon les réglages
            listOf("com.android.settings.STATUS_BAR_SETTINGS", android.provider.Settings.ACTION_DISPLAY_SETTINGS, android.provider.Settings.ACTION_SETTINGS)
                .firstOrNull { runCatching { ctx.startActivity(android.content.Intent(it)) }.isSuccess }
        }
    }
}


@Composable
fun FramerateScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val rates = remember { Fps.available(ctx) }
    val labels = remember(rates) { listOf("Auto") + rates.map { "$it Hz" } }
    var sel by remember {
        val saved = Fps.saved(ctx)
        mutableIntStateOf(if (saved <= 0) 0 else (rates.indexOf(saved).takeIf { it >= 0 }?.plus(1) ?: 0))
    }
    SubScreen("Fréquence d'images", onBack) {
        item {
            Spacer(Modifier.height(16.dp))
            NCard {
                Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Speed, null, tint = NRed)
                    Spacer(Modifier.width(14.dp))
                    TitleDesc("Fluidité", "Une fréquence élevée rend les animations plus fluides ; une fréquence basse économise la batterie.")
                }
            }
            SectionTitle("Fréquence")
            Segmented(labels, sel) {
                sel = it
                Fps.save(ctx, if (it == 0) 0 else rates[it - 1])
                Fps.applyNow(ctx)
            }
            Hint(if (rates.size <= 1) "Cet écran ne propose qu'une seule fréquence."
                 else "Auto : l'appli utilise jusqu'à ${rates.last()} Hz, l'île laisse le téléphone choisir pour économiser la batterie.")
            ResetButton { Fps.save(ctx, 0); sel = 0; Fps.applyNow(ctx) }
        }
    }
}
