package com.user.nothingisland

import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SportsScore
import androidx.compose.material.icons.rounded.PhoneInTalk
import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.*
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.TextUnit
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.launch

// ───────── Design Nothing : noir pur, blanc, rouge, police matricielle ─────────
val NRed = Color(0xFFD71921)
val NBlack = Color.Black
val NCard = Color(0xFF111111)
val NLine = Color(0xFF2B2B2B)
val NGray = Color(0xFF8E8E8E)
val NWhite = Color(0xFFF5F5F5)

@Composable
fun dotFont(): FontFamily {
    val ctx = LocalContext.current
    val id = remember { ctx.resources.getIdentifier("ndot", "font", ctx.packageName) }
    return remember(id) { if (id != 0) FontFamily(Font(id)) else FontFamily.Monospace }
}

@Composable
fun NTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = NRed, background = NBlack, surface = NCard, onSurface = NWhite, onBackground = NWhite),
    content = content,
)

@Composable
fun SectionTitle(t: String) = Row(Modifier.padding(start = 8.dp, top = 26.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(5.dp).clip(CircleShape).background(NRed))
    Spacer(Modifier.width(8.dp))
    ScrambleText(t.uppercase(), fontFamily = dotFont(), color = NGray, fontSize = 13.sp, letterSpacing = 1.5.sp, durationMs = 460)
}

/** Carte Nothing : fond noir doux, fin liseré, et entrée en fondu + glissement la première fois qu'elle apparaît. */
@Composable
fun NCard(content: @Composable ColumnScope.() -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(460, easing = FastOutSlowInEasing)) }
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 28.dp.toPx() }
            .clip(shape).background(NCard).border(1.dp, NLine, shape)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        content = content,
    )
}

/** Point rouge avec onde qui se propage (état « actif »). */
@Composable
fun PulseDot(size: Dp = 10.dp, color: Color = NRed, active: Boolean = true) {
    val t = rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(1f, 2.2f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "s")
    val a by t.animateFloat(0.55f, 0f, infiniteRepeatable(tween(1500), RepeatMode.Restart), label = "a")
    Box(Modifier.size(size * 2), contentAlignment = Alignment.Center) {
        if (active) Box(Modifier.size(size).graphicsLayer { scaleX = s; scaleY = s; alpha = a }.clip(CircleShape).background(color))
        Box(Modifier.size(size).clip(CircleShape).background(color))
    }
}

@Composable
fun NSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val src = remember { MutableInteractionSource() }
    Switch(
        checked, { Haptics.pulse(ctx, "app"); Sfx.play(ctx, if (it) R.raw.sfx_on else R.raw.sfx_off); onChange(it) },
        modifier = Modifier.pressScale(src, 0.86f), interactionSource = src,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White, checkedTrackColor = NRed, checkedBorderColor = NRed,
            uncheckedThumbColor = NGray, uncheckedTrackColor = Color(0xFF1E1E1E), uncheckedBorderColor = NLine,
        ),
    )
}

@Composable
fun DotDivider() = Canvas(Modifier.fillMaxWidth().height(3.dp)) {
    drawLine(NLine, Offset(0f, 1f), Offset(size.width, 1f), strokeWidth = 3f, cap = StrokeCap.Round,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 14f)))
}

/** Clic avec retour tactile : l'élément s'enfonce puis rebondit. */
@Composable
fun Modifier.bounceClick(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "bounce",
    )
    val ctx = LocalContext.current
    return this.graphicsLayer { scaleX = s; scaleY = s }
        .clickable(interactionSource = src, indication = null) { Sfx.play(ctx); onClick() }
}

/** Triangle « play » : à chaque appui, il bondit vers la droite et lance une onde. */
@Composable
fun PlayIcon(trigger: Int, tint: Color, size: Dp) {
    val ctx = LocalContext.current
    val t = remember { Animatable(1f) }
    LaunchedEffect(trigger) {
        if (trigger > 0 && !Prefs.bool(ctx, "reduce_anim", false)) {
            t.snapTo(0f); t.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        // L'onde dépasse de l'icône ; au repos (t = 1) elle est invisible
        Canvas(Modifier.fillMaxSize()) {
            if (t.value < 1f) drawCircle(tint.copy(alpha = 1f - t.value), this.size.minDimension * (0.4f + 0.6f * t.value), style = Stroke(2.dp.toPx()))
        }
        Icon(Icons.Rounded.PlayArrow, null, tint = tint, modifier = Modifier.fillMaxSize().graphicsLayer {
            val k = kotlin.math.sin(t.value * Math.PI.toFloat())
            scaleX = 1f + 0.45f * k; scaleY = 1f + 0.45f * k; translationX = 4.dp.toPx() * k
        })
    }
}

@Composable
fun RoundBtn(icon: ImageVector, tint: Color = NRed, onClick: () -> Unit) {
    // Bouton gris animé : il s'enfonce en ressort, vire au rouge sombre et l'icône (surtout « play ») gonfle
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val ctx = LocalContext.current
    val play = icon == Icons.Rounded.PlayArrow
    var taps by remember { mutableIntStateOf(0) }
    val sc by animateFloatAsState(if (pressed) 0.84f else 1f, spring(dampingRatio = 0.4f, stiffness = 520f), label = "rbScale")
    val bgc by animateColorAsState(if (pressed) Color(0xFF3A1417) else Color(0xFF1C1C1C), tween(140), label = "rbBg")
    val ic by animateFloatAsState(if (pressed) 1.15f else 1f, spring(dampingRatio = 0.35f, stiffness = 600f), label = "rbIcon")
    Box(
        Modifier.size(44.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(bgc)
            .clickable(interactionSource = src, indication = null) {
                Sfx.play(ctx, if (play) R.raw.sfx_menu else R.raw.sfx_tap); taps++; onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (play) PlayIcon(taps, tint, 22.dp)
        else Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = ic; scaleY = ic })
    }
}

@Composable
fun TitleDesc(title: String, desc: String, modifier: Modifier = Modifier) = Column(modifier) {
    Text(title, color = NWhite, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    Text(desc, color = NGray, fontSize = 13.sp)
}

@Composable
fun Screen(title: String, titleSize: TextUnit = 34.sp, content: LazyListScope.() -> Unit) = LazyColumn(
    Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp),
    contentPadding = PaddingValues(bottom = 24.dp),
) {
    item {
        Row(Modifier.padding(top = 24.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PulseDot(6.dp)
            Spacer(Modifier.width(6.dp))
            ScrambleText(title, fontFamily = dotFont(), fontSize = titleSize, color = NWhite, durationMs = 620)
        }
    }
    content()
}

fun Integration.icon(): ImageVector = when (this) {
    Integration.MEDIA -> Icons.Rounded.MusicNote
    Integration.GRAVL -> Icons.Rounded.FitnessCenter
    Integration.NAVIGATION -> Icons.Rounded.Route
    Integration.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    Integration.CLOCK -> Icons.Rounded.Timer
    Integration.CHARGING -> Icons.Rounded.Bolt
    Integration.SPORTS -> Icons.Rounded.SportsScore
    Integration.VOICE -> Icons.Rounded.Mic
    Integration.PROGRESS -> Icons.Rounded.CloudDownload
    Integration.CALLS -> Icons.Rounded.PhoneInTalk
    Integration.MESSAGES -> Icons.Rounded.Message
    Integration.REMINDERS -> Icons.Rounded.Event
    Integration.DELIVERY -> Icons.Rounded.DeliveryDining
}

// ───────── Tests ─────────
/** Lance le service si besoin, puis envoie le signal une fois l'île prête. */
fun whenIslandReady(ctx: Context, go: () -> Unit) {
    if (IslandService.running) { go(); return }
    if (!Settings.canDrawOverlays(ctx) && !a11yEnabled(ctx)) {
        Toast.makeText(ctx, "Autorise d'abord l'accessibilité ou « Affichage par-dessus » (onglet ISLAND)", Toast.LENGTH_LONG).show(); return
    }
    IslandControl.start(ctx)
    val h = Handler(Looper.getMainLooper())
    var tries = 0
    lateinit var poll: Runnable
    poll = Runnable {
        when {
            IslandService.running -> h.postDelayed(go, 150)
            ++tries < 20 -> h.postDelayed(poll, 100)
            else -> Toast.makeText(ctx, "Le service n'a pas démarré", Toast.LENGTH_SHORT).show()
        }
    }
    h.postDelayed(poll, 100)
}

fun testEvent(ctx: Context, e: IslandEvent) =
    whenIslandReady(ctx) { IslandBus.emit(Signal.Event(e, null, force = true)) }

/** Faux message reçu, pour voir un effet sans attendre qu'on t'écrive. */
fun testMessageFx(ctx: Context, tag: String) = whenIslandReady(ctx) {
    IslandBus.emit(Signal.Live(LiveItem(
        Integration.MESSAGES, "Léa $tag", "EXEMPLE", ttlMs = 8000, urgent = true,
        card = CardData("Léa", "MESSAGE", "MESSAGES", GlyphView.DOT, compact = "Léa", body = "Trop hâte de ce soir ! $tag"),
    ), force = true))
}

fun testIntegration(ctx: Context, i: Integration) = whenIslandReady(ctx) {
    if (i == Integration.MEDIA) {
        val bmp = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(bmp)
        cv.drawColor(0xFF2F5D8A.toInt())
        val pt = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        pt.color = 0xFFD71921.toInt(); cv.drawCircle(62f, 34f, 18f, pt)
        pt.color = 0xFF14263A.toInt(); cv.drawCircle(30f, 96f, 52f, pt)
        IslandBus.emit(Signal.Live(LiveItem(
            Integration.MEDIA, "Midnight Drive", "Sample artist", ttlMs = 6000,
            actions = listOf(LiveAction("◀◀") {}, LiveAction("❚❚") {}, LiveAction("▶▶") {}),
            art = bmp, controls = MediaControls({}, {}, {}, {}),
            posMs = 84000, durMs = 240000, playing = true, stamp = android.os.SystemClock.elapsedRealtime(),
        ), force = true))
        return@whenIslandReady
    }
    if (i == Integration.CALLS) {
        val buttons = listOf(LiveAction("REFUSER") {}, LiveAction("RÉPONDRE") {})
        IslandBus.emit(Signal.Live(LiveItem(
            i, "Maman", "APPEL ENTRANT", ttlMs = 8000, actions = buttons,
            card = CardData("Maman", "APPEL ENTRANT", "TÉLÉPHONE", GlyphView.PHONE, compact = "Maman",
                buttons = buttons, stayOpen = true, ring = true),
        ), force = true))
        return@whenIslandReady
    }
    val card = when (i) {
        Integration.MESSAGES -> CardData("Léa", "MESSAGE", "WHATSAPP", GlyphView.DOT, compact = "Léa", body = "On se retrouve à 19h devant le cinéma ?")
        Integration.REMINDERS -> CardData("Réunion d'équipe", "RAPPEL", "DANS 10 MIN", GlyphView.HOURGLASS, compact = "Réunion", body = "Salle 3 · 14:30")
        Integration.DELIVERY -> CardData("Ton livreur arrive", "LIVRAISON", "UBER EATS", GlyphView.BOLT, compact = "4 MIN", body = "Arrivée estimée dans 4 minutes")
        Integration.CLOCK, Integration.GRAVL -> CardData("00:45", "TEMPS DE REPOS", "EXEMPLE", GlyphView.HOURGLASS, compact = "00:45")
        Integration.FLASHLIGHT -> CardData("LAMPE TORCHE", "70 % INTENSITÉ", null, GlyphView.POWER, compact = "ON", level = 0.7f, onLevel = {}, action = {}, levelSuffix = "INTENSITÉ")
        Integration.CHARGING -> CardData("55 %", "EN CHARGE", "45 MIN RESTANTES", GlyphView.BOLT, compact = "55 %",
            stats = listOf("3,9 V", "24,0 W", "30,0 °C"), fill = 0.55f)
        Integration.PROGRESS -> CardData("60 %", "TÉLÉCHARGEMENT", "EXEMPLE", GlyphView.BOLT, compact = "60 %")
        else -> CardData(i.title.uppercase(), "EXEMPLE", null, GlyphView.DOT, compact = "EXEMPLE")
    }
    val art = if (i == Integration.MESSAGES) AppIcons.bitmap(ctx, "com.whatsapp", 96) else null
    IslandBus.emit(Signal.Live(LiveItem(i, i.title.uppercase(), "EXEMPLE", ttlMs = 6000, card = card, art = art), force = true))
}

// ───────── App ─────────
@Composable
fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    val close = { sub = null }
    // Au lancement : nouvelle version ? pop-up + notification
    val appCtx = LocalContext.current
    var update by remember { mutableStateOf<Release?>(null) }
    LaunchedEffect(Unit) { UpdateNotice.check()?.let { update = it; UpdateNotice.notify(appCtx, it) } }
    update?.let { r ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { update = null },
            containerColor = NCard,
            title = { Text("MISE À JOUR", fontFamily = dotFont(), color = NWhite) },
            text = { Text("La version ${r.version} de Nothing Island est disponible.", color = NGray) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { Sfx.play(appCtx); update = null; sub = null; tab = 3 }) { Text("Mettre à jour", color = NRed) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { Sfx.play(appCtx); update = null }) { Text("Plus tard", color = NGray) } },
        )
    }
    Scaffold(containerColor = NBlack, bottomBar = { if (sub == null) BottomBar(tab) { tab = it } }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            AnimatedContent(
                targetState = (sub ?: "") to tab,
                transitionSpec = {
                    // Ouvrir un sous-écran / changer d'onglet vers la droite : entre par la droite ; retour : par la gauche
                    val dir = when {
                        targetState.first.isNotEmpty() && initialState.first.isEmpty() -> 1
                        targetState.first.isEmpty() && initialState.first.isNotEmpty() -> -1
                        targetState.second >= initialState.second -> 1
                        else -> -1
                    }
                    (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { it / 6 * dir } + fadeIn(tween(280, delayMillis = 60))) togetherWith
                        (slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it / 10 * dir } + fadeOut(tween(160)))
                },
                modifier = Modifier.fillMaxSize(), label = "nav",
            ) { dest ->
                when (dest.first) {
                    "pos" -> SizePositionScreen(close)
                    "anim" -> AnimationsScreen(close)
                    "vibe" -> VibrationScreen(close)
                    "shortcuts" -> ShortcutsScreen(close)
                    "vis" -> VisibilityScreen(close)
                    "look" -> AppearanceScreen(close)
                    "fps" -> FramerateScreen(close)
                    else -> when (dest.second) {
                        0 -> HomeScreen { sub = it }
                        1 -> IntegrationsScreen()
                        2 -> EventsScreen()
                        else -> UpdateScreen()
                    }
                }
            }
        }
    }
}

@Composable
fun BottomBar(sel: Int, onSel: (Int) -> Unit) {
    val ctx = LocalContext.current
    // Barre du bas : icônes uniquement (le nom complet sert de description d'accessibilité)
    val items = listOf("Accueil" to Icons.Rounded.Home, "Applications" to Icons.Rounded.Apps, "Événements" to Icons.Rounded.Bolt, "Mise à jour" to Icons.Rounded.SystemUpdate)
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().background(NBlack).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(66.dp).clip(shape).background(NCard).border(1.dp, NLine, shape).padding(5.dp)) {
            val seg = maxWidth / items.size
            // Pastille rouge qui glisse d'un onglet à l'autre
            val off by animateDpAsState(seg * sel, spring(dampingRatio = 0.72f, stiffness = 420f), label = "tab")
            Box(Modifier.offset(x = off).width(seg).fillMaxHeight().clip(RoundedCornerShape(26.dp)).background(NRed))
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, (label, icon) ->
                    val on = i == sel
                    val c by animateColorAsState(if (on) Color.White else NGray, tween(220), label = "tabC")
                    val sc by animateFloatAsState(if (on) 1.14f else 1f, spring(dampingRatio = 0.5f, stiffness = 400f), label = "tabS")
                    Column(
                        Modifier.weight(1f).fillMaxHeight().bounceClick { if (!on) { Haptics.pulse(ctx, "app"); onSel(i) } },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(icon, label, tint = c, modifier = Modifier.size(28.dp).graphicsLayer { scaleX = sc; scaleY = sc })
                    }
                }
            }
        }
    }
}

// ───────── Personnalisation ─────────
@Composable
fun StyleSlider(label: String, key: String, def: Int, min: Int, max: Int, suffix: String = "") {
    val ctx = LocalContext.current
    var v by remember { mutableFloatStateOf(Prefs.int(ctx, key, def).toFloat()) }
    Text("$label : ${v.toInt()}$suffix", color = NWhite, modifier = Modifier.padding(top = 8.dp))
    Slider(v, { v = it; Prefs.putInt(ctx, key, it.toInt()); IslandService.overlay?.applyStyle() },
        valueRange = min.toFloat()..max.toFloat(),
        colors = SliderDefaults.colors(thumbColor = NRed, activeTrackColor = NRed, inactiveTrackColor = NLine))
}

@Composable
fun PrefSwitch(title: String, desc: String, key: String, def: Boolean) {
    val ctx = LocalContext.current
    var v by remember { mutableStateOf(Prefs.bool(ctx, key, def)) }
    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        TitleDesc(title, desc, Modifier.weight(1f))
        NSwitch(v) { v = it; Prefs.putBool(ctx, key, it); IslandService.overlay?.applyStyle() }
    }
}

@Composable
fun ColorRow(label: String, key: String, def: Int) {
    val ctx = LocalContext.current
    var sel by remember { mutableIntStateOf(Prefs.int(ctx, key, def)) }
    Text(label, color = NWhite, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Prefs.PALETTE.forEach { c ->
            val sc by animateFloatAsState(if (c == sel) 1.2f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "col")
            Box(Modifier.size(32.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(Color(c))
                .border(if (c == sel) 2.dp else 1.dp, if (c == sel) NWhite else NLine, CircleShape)
                .clickable { Sfx.play(ctx); if (sel != c) Haptics.pulse(ctx, "app"); sel = c; Prefs.putInt(ctx, key, c); IslandService.overlay?.applyStyle() })
        }
    }
}

// ───────── Onglet ISLAND ─────────
@Composable
fun PermRow(name: String, desc: String, ok: Boolean, onGrant: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    TitleDesc(name, desc, Modifier.weight(1f))
    if (ok) Text("OK", fontFamily = dotFont(), color = NGray, fontSize = 16.sp)
    else PressSource { src -> val ctx = LocalContext.current; Button(onClick = { Sfx.play(ctx); onGrant() }, shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(containerColor = NRed, contentColor = Color.White), interactionSource = src, modifier = Modifier.pressScale(src)) {
        Text("ACCORDER", fontFamily = dotFont(), fontSize = 12.sp)
    } }
}

/** Carte d'état : gros statut en police matricielle + bouton power. */
@Composable
fun HeroCard(running: Boolean, onToggle: () -> Unit) {
    val btn by animateColorAsState(if (running) NRed else Color(0xFF1E1E1E), tween(350), label = "heroBtn")
    val ico by animateColorAsState(if (running) Color.White else NGray, tween(350), label = "heroIco")
    NCard {
        Row(Modifier.padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("STATUT", fontFamily = dotFont(), color = NGray, fontSize = 12.sp, letterSpacing = 1.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulseDot(6.dp, if (running) NRed else NGray, running)
                    Spacer(Modifier.width(2.dp))
                    ScrambleText(if (running) "ACTIF" else "ARRÊTÉ", fontFamily = dotFont(), color = NWhite, fontSize = 36.sp, durationMs = 560)
                }
                ScrambleText(
                    if (running) "Island est affiché sur ton écran" else "Touche le bouton pour l'afficher",
                    color = NGray, fontSize = 13.sp, durationMs = 640, delayMs = 120, maxLines = 2,
                )
            }
            Box(
                Modifier.size(72.dp).bounceClick(onToggle).clip(CircleShape).background(btn)
                    .border(1.dp, if (running) NRed else NLine, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PowerSettingsNew, null, tint = ico, modifier = Modifier.size(32.dp)) }
        }
    }
}

/** Raccourci carré (tester, position, animations). */
@Composable
fun QuickChip(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    var taps by remember { mutableIntStateOf(0) }
    Column(
        modifier.bounceClick { taps++; onClick() }.clip(shape).background(NCard).border(1.dp, NLine, shape).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon == Icons.Rounded.PlayArrow) PlayIcon(taps, NRed, 24.dp)
        else Icon(icon, null, tint = NRed, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, fontFamily = dotFont(), color = NWhite, fontSize = 11.sp, letterSpacing = 1.sp, maxLines = 1)
    }
}

/** Applications dont les notifications s'affichent dans Island (logo réel si l'appli est installée, grisé sinon). */
/** Seules les applis présentes sur le téléphone sont proposées. */
private fun installedApps(c: android.content.Context) = CompatApps.all.filter { app ->
    CompatApps.pkgs.any { CompatApps.main(it) == app.pkg && runCatching { c.packageManager.getApplicationInfo(it, 0) }.isSuccess }
}

@Composable
fun CompatAppsSection() {
    val ctx = LocalContext.current
    val apps = remember { installedApps(ctx) }
    if (apps.isEmpty()) return
    SectionTitle("Applications compatibles")
    NCard {
        Text("Les messages de ces applications apparaissent dans Island.", color = NGray, fontSize = 13.sp,
            modifier = Modifier.padding(top = 14.dp, bottom = 12.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            apps.forEach { app ->
                Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                        AppIconImage(app.pkg, 40.dp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(app.name, fontFamily = dotFont(), color = NWhite, fontSize = 10.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    val overlayOk = remember(tick) { Settings.canDrawOverlays(ctx) }
    val a11yOk = remember(tick) { a11yEnabled(ctx) }
    val listenerOk = remember(tick) { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) }
    val btOk = remember(tick) { ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED }
    val notifOk = remember(tick) { ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED }
    val dndOk = remember(tick) { ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted }
    var running by remember(tick) { mutableStateOf(IslandService.running) }

    fun toggle() {
        Haptics.pulse(ctx, "app")
        if (!running) {
            if (!overlayOk && !a11yOk) ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            else { IslandService.startGlow = true; IslandControl.start(ctx); running = true }
        } else { IslandControl.stop(ctx); running = false }
    }

    // Parcours de configuration : étapes faites / à faire, et la prochaine action
    val steps = listOf(a11yOk, listenerOk, notifOk, btOk, dndOk)
    val done = steps.count { it }
    val next: Pair<String, () -> Unit>? = when {
        !a11yOk -> "Accessibilité (Island au-dessus de la barre d'état)" to { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        !listenerOk -> "Accès aux notifications (média, minuteurs)" to { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        !notifOk -> "Notifications" to { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        !btOk -> "Bluetooth (nom des appareils)" to { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
        !dndOk -> "Ne pas déranger" to { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
        else -> null
    }

    Screen("Nothing Island", titleSize = 30.sp) {
        item {
            Spacer(Modifier.height(20.dp))
            HeroCard(running) { toggle() }
        }
        item {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickChip(Icons.Rounded.PlayArrow, "TESTER", Modifier.weight(1f)) { testEvent(ctx, IslandEvent.APP_UPDATED) }
                QuickChip(Icons.Rounded.OpenWith, "POSITION", Modifier.weight(1f)) { onOpen("pos") }
                QuickChip(Icons.Rounded.Animation, "ANIMATIONS", Modifier.weight(1f)) { onOpen("anim") }
            }
            if (!a11yOk) Hint("Sans le service d'accessibilité, Android impose une notification permanente. Active-le pour la supprimer.")
        }
        item { CompatAppsSection() }
        if (done < steps.size) item {
            Spacer(Modifier.height(16.dp))
            NCard {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("CONFIGURATION", fontFamily = dotFont(), color = NGray, fontSize = 12.sp, letterSpacing = 1.5.sp)
                        Spacer(Modifier.weight(1f))
                        Text("$done/${steps.size}", fontFamily = dotFont(), color = NWhite, fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        steps.forEach { ok ->
                            val c by animateColorAsState(if (ok) NRed else NLine, tween(300), label = "step")
                            Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(c))
                        }
                    }
                    next?.let { (label, go) ->
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, color = NWhite, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            PressSource { src -> Button(onClick = { Sfx.play(ctx); go() }, shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = NRed, contentColor = Color.White), interactionSource = src, modifier = Modifier.pressScale(src)) {
                                Text("ACCORDER", fontFamily = dotFont(), fontSize = 12.sp)
                            } }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Autorisations")
            val allOk = done == steps.size
            var open by rememberSaveable { mutableStateOf(false) }
            val shown = !allOk || open
            NCard {
                if (allOk) {
                    // Tout est autorisé : la catégorie est réduite, on la déplie d'un toucher
                    val rot by animateFloatAsState(if (open) 180f else 0f, tween(250), label = "permArrow")
                    Row(
                        Modifier.fillMaxWidth().bounceClick { Haptics.pulse(ctx, "app"); open = !open }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TitleDesc("Tout est autorisé", "${steps.size}/${steps.size} autorisations accordées", Modifier.weight(1f))
                        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = NGray, modifier = Modifier.size(28.dp).rotate(rot))
                    }
                }
                AnimatedVisibility(shown, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Column {
                        if (allOk) DotDivider()
                        PermRow("Accessibilité", "Recommandé : affiche Island AU-DESSUS de la barre d'état (heure, icônes)", a11yOk) {
                            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        DotDivider()
                        PermRow("Affichage par-dessus", "Alternative : Island passe sous la barre d'état", overlayOk) {
                            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                        }
                        DotDivider()
                        PermRow("Accès aux notifications", "Média, navigation, minuteurs, progression", listenerOk) {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                        DotDivider()
                        PermRow("Notifications", "Notification du service", notifOk) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        DotDivider()
                        PermRow("Bluetooth", "Nom des appareils connectés", btOk) { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                        DotDivider()
                        PermRow("Ne pas déranger", "Pour les événements Ne pas déranger", dndOk) {
                            ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("Réglages")
            NCard {
                NavRow("Taille et position", "Position X/Y, largeur, hauteur, centrage", Icons.Rounded.OpenWith) { onOpen("pos") }
                DotDivider()
                NavRow("Animations", "Style, rebond, durée", Icons.Rounded.Animation) { onOpen("anim") }
                DotDivider()
                NavRow("Appui long", "Menu de raccourcis personnalisable", Icons.Rounded.Apps) { onOpen("shortcuts") }
                DotDivider()
                NavRow("Sons et vibrations", "Effets sonores, intensité, ce qui vibre", Icons.Rounded.Vibration) { onOpen("vibe") }
                DotDivider()
                NavRow("Visibilité", "Écran de verrouillage, par application", Icons.Rounded.Visibility) { onOpen("vis") }
                DotDivider()
                NavRow("Apparence", "Mini capsule, forme, contour, couleurs, musique", Icons.Rounded.Palette) { onOpen("look") }
                DotDivider()
                NavRow("Fréquence d'images", "Fluidité de l'appli et de l'île (Hz)", Icons.Rounded.Speed) { onOpen("fps") }
            }
        }
    }
}

/** Liste des applications de messagerie : se déplie sous la ligne « Messages » (icône réglages). */
@Composable
fun MessagingAppsPanel(open: Boolean) {
    val ctx = LocalContext.current
    val pm = ctx.packageManager
    val apps = remember {
        installedApps(ctx).map { a -> a to true }
    }
    AnimatedVisibility(open, enter = expandVertically(tween(260)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220)) + fadeOut(tween(120))) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Text("Codes de connexion", color = NWhite, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp))
            PrefSwitch("Afficher les codes", "Un code de vérification reçu s'affiche en grand avec un bouton Copier", "code_on", true)
            DotDivider()
            PrefSwitch("Copier automatiquement", "Le code est copié dans le presse-papiers dès qu'il arrive", "code_copy", false)
            DotDivider()
            PrefSwitch("Ouvrir la carte tout seul", "Sinon seule l'icône apparaît dans la capsule", "code_open", true)
            DotDivider()
            Text("Applications de messagerie qui peuvent afficher leurs messages dans Island.", color = NGray, fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            apps.forEachIndexed { idx, (app, installed) ->
                var on by remember(app.pkg) { mutableStateOf(Prefs.compatOn(ctx, app.pkg)) }
                val dimA by animateFloatAsState(if (on) 1f else 0.4f, tween(250), label = "dim")
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).graphicsLayer { alpha = dimA }.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                        AppIconImage(app.pkg, 34.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    TitleDesc(app.name, if (installed) "Installée" else "Non installée", Modifier.weight(1f).graphicsLayer { alpha = dimA })
                    NSwitch(on) { on = it; Prefs.putCompatOn(ctx, app.pkg, it) }
                }
                if (idx < apps.lastIndex) DotDivider()
            }
        }
    }
}

/** Réglages Amazon (catégorie Trajets et livraisons) : lier l'appli, seuil d'arrêts, test. */
@Composable
fun AmazonPanel(open: Boolean) {
    val ctx = LocalContext.current
    val installed = remember { Amazon.installed(ctx) }
    var on by remember { mutableStateOf(Amazon.linked(ctx)) }
    var stops by remember { mutableIntStateOf(Amazon.threshold(ctx)) }
    AnimatedVisibility(open, enter = expandVertically(tween(260)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220)) + fadeOut(tween(120))) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Inventory2, null, tint = if (on) NRed else NWhite)
                }
                Spacer(Modifier.width(12.dp))
                TitleDesc(
                    "Lier l'application Amazon",
                    if (installed) "Island lit les notifications de livraison d'Amazon pour afficher les infos du livreur" else "Amazon n'est pas installée sur ce téléphone",
                    Modifier.weight(1f),
                )
                NSwitch(on) { on = it; Prefs.putBool(ctx, Amazon.KEY_ON, it) }
            }
            if (on) {
                Text("Prévenir quand le livreur est à", color = NWhite, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
                Text("La carte s'ouvre toute seule dès que le livreur est à ce nombre d'arrêts de chez toi (ou moins).", color = NGray, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
                Segmented(Amazon.STOP_CHOICES.map { if (it == 1) "1 arrêt" else "$it arrêts" }, Amazon.STOP_CHOICES.indexOf(stops).coerceAtLeast(0)) {
                    stops = Amazon.STOP_CHOICES[it]; Prefs.putInt(ctx, Amazon.KEY_STOPS, stops)
                }
                Row(Modifier.padding(top = 12.dp)) {
                    PressSource { src -> OutlinedButton(onClick = { Sfx.play(ctx); Amazon.test(ctx) }, shape = RoundedCornerShape(50), interactionSource = src, modifier = Modifier.pressScale(src)) { Text("TESTER", color = NWhite, fontFamily = dotFont()) } }
                }
            }
        }
    }
}

@Composable
fun ChargePanel(open: Boolean) {
    val ctx = LocalContext.current
    var mode by remember { mutableIntStateOf(Prefs.int(ctx, "charge_alert", 0)) }
    AnimatedVisibility(open, enter = expandVertically(tween(260)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220)) + fadeOut(tween(120))) {
        Column(Modifier.padding(bottom = 8.dp)) {
            Text("Alerte de charge", color = NWhite, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            Text("Une animation et une vibration quand la batterie atteint ce niveau pendant la charge.", color = NGray, fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            Segmented(listOf("Non", "80 %", "100 %"), mode) { mode = it; Prefs.putInt(ctx, "charge_alert", it) }
        }
    }
}

// ───────── Onglet APPLICATIONS (intégrations & ordre) ─────────
@Composable
fun IntegrationsScreen() {
    val ctx = LocalContext.current
    var master by remember { mutableStateOf(Prefs.bool(ctx, "integrations_master")) }
    var order by remember { mutableStateOf(Prefs.order(ctx)) }
    var msgOpen by remember { mutableStateOf(false) }
    var mediaOpen by remember { mutableStateOf(false) }
    var amzOpen by remember { mutableStateOf(false) }
    var chargeOpen by remember { mutableStateOf(false) }

    fun move(i: Int, dir: Int) {
        val j = i + dir
        if (j !in order.indices) return
        order = order.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t }
        Prefs.setOrder(ctx, order)
    }

    Screen("APPLICATIONS") {
        item {
            Spacer(Modifier.height(20.dp))
            NCard {
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TitleDesc("Tout activer / désactiver", "Interrupteur général des intégrations", Modifier.weight(1f))
                    NSwitch(master) { master = it; Prefs.putBool(ctx, "integrations_master", it) }
                }
            }
        }
        item {
            SectionTitle("Intégrations et ordre")
            Text("Choisis quelles applications peuvent apparaître dans Island et leur ordre.", color = NGray, fontSize = 13.sp,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp))
            NCard {
                order.forEachIndexed { idx, i ->
                    var on by remember(i) { mutableStateOf(Prefs.integrationOn(ctx, i)) }
                    val dimA by animateFloatAsState(if (on) 1f else 0.4f, tween(250), label = "dim")
                    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).graphicsLayer { alpha = dimA }.clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                            Icon(i.icon(), null, tint = if (on) NRed else NWhite)
                        }
                        Spacer(Modifier.width(12.dp))
                        TitleDesc(i.title, i.desc, Modifier.weight(1f).graphicsLayer { alpha = dimA })
                        if (i == Integration.MESSAGES) {
                            RoundBtn(Icons.Rounded.Settings, if (msgOpen) NWhite else NRed) { msgOpen = !msgOpen }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (i == Integration.DELIVERY) {
                            RoundBtn(Icons.Rounded.Settings, if (amzOpen) NWhite else NRed) { amzOpen = !amzOpen }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (i == Integration.CHARGING) {
                            RoundBtn(Icons.Rounded.Settings, if (chargeOpen) NWhite else NRed) { chargeOpen = !chargeOpen }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (i == Integration.MEDIA) {
                            RoundBtn(Icons.Rounded.Settings, if (mediaOpen) NWhite else NRed) { mediaOpen = !mediaOpen }
                            Spacer(Modifier.width(6.dp))
                        }
                        RoundBtn(Icons.Rounded.PlayArrow) { testIntegration(ctx, i) }
                        Spacer(Modifier.width(6.dp))
                        NSwitch(on) { on = it; Prefs.putIntegrationOn(ctx, i, it) }
                        Column {
                            Icon(Icons.Rounded.KeyboardArrowUp, null, tint = if (idx > 0) NWhite else NLine,
                                modifier = Modifier.size(32.dp).bounceClick { Haptics.pulse(ctx, "app"); move(idx, -1) })
                            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = if (idx < order.lastIndex) NWhite else NLine,
                                modifier = Modifier.size(32.dp).bounceClick { Haptics.pulse(ctx, "app"); move(idx, 1) })
                        }
                    }
                    if (i == Integration.MEDIA) AnimatedVisibility(mediaOpen) {
                        NCard {
                    PrefSwitch("Couleurs dynamiques", "La carte musique prend la couleur de la pochette (sinon : noir et rouge Nothing)", "dynamic_color", Defaults.DYNAMIC_COLOR)
                    DotDivider()
                    PrefSwitch("Pochette qui tourne", "Fait tourner la pochette pendant la lecture", "spin_art", true)
                    DotDivider()
                    ColorRow("Couleur du visualiseur audio", "c_eq", 0)
                    Hint("Sans choix, il suit la pochette ou la couleur d'accent. Pour revenir à ce mode, utilise « Réinitialiser l'apparence ».")
                    DotDivider()
                    StyleSlider("Réduction de la musique en pause", "media_collapse", 30, 5, 120, " s")
                }
                    }
                    if (i == Integration.MESSAGES) MessagingAppsPanel(msgOpen)
                    if (i == Integration.DELIVERY) AmazonPanel(amzOpen)
                    if (i == Integration.CHARGING) ChargePanel(chargeOpen)
                    if (idx < order.lastIndex) DotDivider()
                }
            }
        }
    }
}

// ───────── Onglet ÉVÉNEMENTS ─────────
@Composable
fun EventsScreen() {
    val ctx = LocalContext.current
    var sec by remember { mutableIntStateOf(Prefs.int(ctx, "display_sec", 5)) }
    var master by remember { mutableStateOf(Prefs.bool(ctx, "events_master")) }

    Screen("ÉVÉNEMENTS") {
        item {
            SectionTitle("Durée d'affichage")
            NCard {
                Text("Temps d'affichage", color = NWhite, fontSize = 17.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp))
                Text("Durée pendant laquelle une pastille d'événement reste visible.", color = NGray, fontSize = 13.sp)
                val secs = listOf(2, 5, 10, 20, 30)
                Spacer(Modifier.height(14.dp))
                Segmented(secs.map { "$it s" }, secs.indexOf(sec).coerceAtLeast(0)) { sec = secs[it]; Prefs.putInt(ctx, "display_sec", secs[it]) }
                Spacer(Modifier.height(14.dp))
            }
        }
        item {
            Spacer(Modifier.height(16.dp))
            NCard {
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    TitleDesc("Tout activer / désactiver", "Interrupteur général des événements de capsule", Modifier.weight(1f))
                    NSwitch(master) { master = it; Prefs.putBool(ctx, "events_master", it) }
                }
            }
        }
        item {
            SectionTitle("Événements individuels")
            NCard {
                val all = IslandEvent.values()
                all.forEachIndexed { idx, e ->
                    var on by remember(e) { mutableStateOf(Prefs.eventOn(ctx, e)) }
                    val dimA by animateFloatAsState(if (on) 1f else 0.4f, tween(250), label = "dim")
                    Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TitleDesc(e.title, e.desc, Modifier.weight(1f).graphicsLayer { alpha = dimA })
                        RoundBtn(Icons.Rounded.PlayArrow) { testEvent(ctx, e) }
                        Spacer(Modifier.width(8.dp))
                        NSwitch(on) { on = it; Prefs.putEventOn(ctx, e, it) }
                    }
                    if (idx < all.lastIndex) DotDivider()
                }
            }
        }
    }
}

// ───────── Onglet MISE À JOUR (GitHub) ─────────
@Composable
fun UpdateScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pct by remember { mutableIntStateOf(-1) }

    fun check() {
        scope.launch {
            busy = true; status = "Recherche…"
            try {
                val r = Updater.latest()
                if (r == null) { release = null; status = "Aucune release (avec .apk) trouvée sur GitHub." }
                else if (Updater.isNewer(r.version, BuildConfig.VERSION_NAME)) { release = r; status = "Version ${r.version} disponible" }
                else { release = null; status = "Tu es à jour." }
            } catch (e: Exception) { status = "Erreur : ${e.message}" }
            busy = false
        }
    }
    LaunchedEffect(Unit) { check() }

    Screen("MISE À JOUR") {
        item {
            Spacer(Modifier.height(20.dp))
            NCard {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Text("VERSION ACTUELLE", fontFamily = dotFont(), color = NGray, fontSize = 12.sp)
                    ScrambleText(BuildConfig.VERSION_NAME, fontFamily = dotFont(), color = NWhite, fontSize = 40.sp, durationMs = 700)
                    Text("github.com/${BuildConfig.GITHUB_REPO}", color = NGray, fontSize = 13.sp)
                }
            }
        }
        item {
            SectionTitle("Dernière version")
            NCard {
                Column(Modifier.padding(vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (busy) { PulseDot(4.dp); Spacer(Modifier.width(6.dp)) }
                        ScrambleText(status, color = NWhite, fontSize = 16.sp, durationMs = 520)
                    }
                    release?.let { r ->
                        if (r.notes.isNotBlank()) Text(r.notes.take(400), color = NGray, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    }
                    if (pct in 0..100) {
                        val shown by animateFloatAsState(pct / 100f, tween(300), label = "dl")
                        LinearProgressIndicator(progress = { shown }, color = NRed, trackColor = NLine,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
                    }
                    Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PressSource { src -> OutlinedButton(onClick = { Sfx.play(ctx); check() }, enabled = !busy, shape = RoundedCornerShape(50), interactionSource = src, modifier = Modifier.pressScale(src)) {
                            Text("VÉRIFIER", fontFamily = dotFont(), color = NWhite)
                        } }
                        release?.let { r ->
                            PressSource { src -> Button(
                                onClick = {
                                    Sfx.play(ctx)
                                    scope.launch {
                                        busy = true
                                        try {
                                            val f = Updater.download(ctx, r) { pct = it }
                                            pct = -1
                                            Updater.install(ctx, f)
                                        } catch (e: Exception) { status = "Erreur : ${e.message}" }
                                        busy = false
                                    }
                                },
                                enabled = !busy, shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = NRed, contentColor = Color.White), interactionSource = src, modifier = Modifier.pressScale(src)) { Text("INSTALLER", fontFamily = dotFont()) } }
                        }
                    }
                }
            }
        }
        item { WhatsNewSection() }
    }
}
