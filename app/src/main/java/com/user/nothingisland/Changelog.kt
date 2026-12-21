package com.user.nothingisland

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Une nouveauté : un titre, une explication et (si possible) une petite animation qui la montre. */
private class News(val title: String, val desc: String, val visual: (@Composable () -> Unit)? = null)

private val NEWS: List<News> = listOf(
    News(
        "Cercle caméra, codes réglables et icônes rouges",
        "Un arc tourne autour de la caméra quand une carte est ouverte (désactivable dans Animations). Codes de connexion : afficher, copier tout seul et ouvrir la carte se règlent dans la roue de Messages. Les icônes d'événement sont rouges comme celles des appels et des messages. Les textes longs de notification se resserrent et passent sur plusieurs lignes. Les boutons gris, dont ▶, s'animent à l'appui.",
    ),
    News(
        "Raccourcis, sons et Gmail",
        "Un appui long sur Island ouvre un menu de raccourcis, à personnaliser dans Appui long. L'appli a désormais des petits sons et des boutons animés (réglage dans Sons et vibrations). Les e-mails Gmail apparaissent dans Island.",
    ),
    News(
        "Notifications instantanées et codes de connexion",
        "Une nouvelle notification (message, appel, rappel) s'affiche tout de suite, sans attendre la fin de l'événement en cours. Quand un code de connexion arrive par SMS ou une autre appli, une carte s'ouvre avec le code en grand et un bouton COPIER.",
    ),
    News(
        "Correctif Gemini",
        "Une notification Gemini n'affiche plus l'icône de sport dans l'île.",
    ),
    News(
        "Alerte de charge",
        "Island s'anime et vibre quand la batterie atteint 80 % ou 100 % pendant la charge. Choisis le niveau (ou désactive) dans Applications > Charge, via la roue de réglages.",
    ),
    News(
        "Nouvelle icône et capture qui vibre",
        "Le logo capsule devient l'icône de l'appli. La capture par double appui vibre même en silencieux. Animations de l'île allégées.",
    ),
    News(
        "Nouvelles animations et alerte de mise à jour",
        "Rappels, sport et livraisons ont leur icône animée dans l'île. Les 4 styles d'expansion sont bien différents. Luminosité auto animée. Vibration à la capture d'écran. Pop-up et notification quand une version sort. Lueur et anti-marquage sont dans Apparence.",
    ),
    News(
        "Nouveau logo et icônes",
        "Nouveau logo. Icônes trajet, sport et appel refaites. Point d'accès, rotation et profil sonore animés. Charge : rouge, orange puis vert. Les réglages musique et capsule sont dans Applications > lecteur multimédia. La barre d'état ouvre les réglages du téléphone.",
    ),
    News(
        "Icônes animées et nouveaux styles",
        "Lampe torche, sport, téléchargement, minuteur et navigation ont leur icône animée. La batterie faible s'anime toujours. Deux styles d'expansion en plus (Élastique, Doux). Roue de réglages sur le lecteur multimédia. Icônes Snapchat et TikTok redessinées. La mini capsule n'affiche plus de texte (réactivable dans Apparence).",
    ),
    News(
        "Cadenas, batterie et Amazon",
        "Le cadenas s'ouvre quand l'appareil est déverrouillé. La batterie passe du vert au rouge quand elle est faible, et du rouge au vert en charge selon le niveau. Amazon : dans Applications > Trajets et livraisons (icône réglages), lie l'appli, choisis à combien d'arrêts être prévenu et teste. Le visualiseur audio a maintenant sa couleur, à côté de « Lueur animée » (sans choix, il suit la pochette ou l'accent).",
    ),
    News(
        "Fréquence d'images et icônes Nothing",
        "Nouveau réglage « Fréquence d'images » pour l'appli et l'île. Les applications de messagerie se règlent maintenant depuis l'icône réglages de « Messages », et leurs icônes sont redessinées en matrice de points, aussi dans l'île à l'arrivée d'un message.",
    ),
    News(
        "Appel en Dynamic Island",
        "L'appel reste dans la capsule, qui vibre quand ça sonne. Touche-la : elle se transforme en carte avec Répondre / Refuser, puis redevient capsule sans jamais disparaître.",
    ) { CallMorphVisual() },
    News(
        "Gestes sur l'île",
        "Balaye à gauche ou à droite pour passer de la musique à la navigation. Double appui : capture d'écran. Les textes trop longs défilent au lieu d'être coupés.",
    ),
    News(
        "Des icônes à la place du texte",
        "Wi-Fi, Bluetooth, casque, batterie, mode avion… chaque événement s'affiche en icône avec ✓ ou ✕. Plus aucun texte coupé, même avec une petite capsule.",
    ) { EventIconsVisual() },
    News(
        "Nouveau logo et nouveau démarrage",
        "Le point rouge s'allume, la capsule s'ouvre autour et le logo apparaît avec sa lueur. C'est aussi l'icône de l'application.",
    ) { LogoVisual() },
    News(
        "Animations identiques partout",
        "L'aperçu de l'écran Animations rejoue exactement l'ouverture et la fermeture du vrai Island : mêmes courbes, mêmes durées, mêmes effets.",
    ),
    News(
        "Capsule toujours noire",
        "La protection anti-marquage est désactivée par défaut : la capsule ne grise plus au bout d'une minute et demie. Tu peux la réactiver dans les réglages.",
    ),
    News(
        "Logos plus grands",
        "L'égaliseur, la note ♪ et les icônes de cartes sont agrandis pour rester lisibles avec la taille globale à 75 %.",
    ),
    News(
        "Nouveaux réglages de base",
        "Island max 40 %, marge d'écran 24 dp, carte 310 × 160 dp, position Y 13, largeur 20, hauteur 16, taille 75 %, marge caméra 4 dp.",
    ) { ChipsVisual(listOf("40 %", "24 dp", "310×160", "75 %")) },
)

/** Section « Nouveautés » de l'onglet Mise à jour : une seule catégorie repliée, qu'on déplie d'une touche. */
@Composable
fun WhatsNewSection() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var open by remember { mutableStateOf(false) }
    SectionTitle("Nouveautés")
    NCard {
        Row(
            Modifier.fillMaxWidth().clickable { Sfx.play(ctx); open = !open }.padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Version ${BuildConfig.VERSION_NAME}", color = NWhite, fontSize = 16.sp)
                Text("${NEWS.size} nouveautés", color = NGray, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = NGray)
        }
    }
    AnimatedVisibility(open) {
        Column {
            Spacer(Modifier.height(10.dp))
            NEWS.forEachIndexed { i, n ->
                NCard {
                    Column(Modifier.padding(vertical = 14.dp)) {
                        n.visual?.let { v -> v(); Spacer(Modifier.height(14.dp)) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(NRed))
                            Spacer(Modifier.width(8.dp))
                            Text(n.title, color = NWhite, fontSize = 16.sp)
                        }
                        Text(n.desc, color = NGray, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                if (i < NEWS.lastIndex) Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/** Fond gris d'un écran de téléphone, avec l'île en haut. */
@Composable
private fun Stage(content: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF262626)),
        contentAlignment = Alignment.TopCenter,
    ) { Box(Modifier.padding(top = 14.dp), contentAlignment = Alignment.TopCenter) { content() } }
}

/** Appel : capsule → carte → capsule, en boucle. */
@Composable
private fun CallMorphVisual() {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) { delay(1600); open = true; delay(2600); open = false }
    }
    val w by animateDpAsState(if (open) 220.dp else 120.dp, spring(0.7f, Spring.StiffnessLow), label = "w")
    val h by animateDpAsState(if (open) 78.dp else 34.dp, spring(0.7f, Spring.StiffnessLow), label = "h")
    val cardA by animateFloatAsState(if (open) 1f else 0f, tween(if (open) 360 else 160, delayMillis = if (open) 160 else 0), label = "ca")
    val pillA by animateFloatAsState(if (open) 0f else 1f, tween(if (open) 120 else 320, delayMillis = if (open) 0 else 220), label = "pa")
    Stage {
        Box(
            Modifier.size(w, h).clip(RoundedCornerShape(minOf(h / 2, 26.dp))).background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp).graphicsLayer { alpha = pillA },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Call, null, tint = NRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Maman", color = NWhite, fontSize = 12.sp, fontFamily = dotFont())
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).graphicsLayer { alpha = cardA }) {
                Text("APPEL ENTRANT", color = NRed, fontSize = 9.sp, fontFamily = dotFont())
                Text("Maman", color = NWhite, fontSize = 18.sp, fontFamily = dotFont())
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(50)).background(Color(0xFF222222)), Alignment.Center) {
                        Text("REFUSER", color = NWhite, fontSize = 8.sp, fontFamily = dotFont())
                    }
                    Box(Modifier.weight(1f).height(20.dp).clip(RoundedCornerShape(50)).background(NRed), Alignment.Center) {
                        Text("RÉPONDRE", color = Color.White, fontSize = 8.sp, fontFamily = dotFont())
                    }
                }
            }
        }
    }
}

/** Événements : une icône à gauche, ✓ / ✕ à droite. */
@Composable
private fun EventIconsVisual() {
    val items = remember {
        listOf<Triple<ImageVector, Boolean, String?>>(
            Triple(Icons.Rounded.Wifi, true, null), Triple(Icons.Rounded.Bluetooth, true, null),
            Triple(Icons.Rounded.Headphones, false, null), Triple(Icons.Rounded.BatteryAlert, true, "20 %"),
            Triple(Icons.Rounded.AirplanemodeActive, true, null), Triple(Icons.Rounded.DarkMode, false, null),
        )
    }
    var idx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1500); idx = (idx + 1) % items.size } }
    Stage {
        Box(Modifier.size(150.dp, 34.dp).clip(RoundedCornerShape(50)).background(Color.Black), Alignment.Center) {
            AnimatedContent(
                targetState = idx,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(320), 0.6f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), 0.8f)) },
                label = "ev",
            ) { i ->
                val (icon, on, text) = items[i]
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = if (on) Color.White else Color(0xFFB0B0B0), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.weight(1f))
                    if (text != null) Text(text, color = NRed, fontSize = 11.sp, fontFamily = dotFont())
                    else Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Close, null, tint = if (on) NRed else Color(0xFFB0B0B0), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Logo : le point rouge, puis la capsule blanche qui s'ouvre avec sa lueur. */
@Composable
private fun LogoVisual() {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { while (true) { on = false; delay(500); on = true; delay(3200) } }
    val p by animateFloatAsState(if (on) 1f else 0f, spring(0.6f, Spring.StiffnessLow), label = "logo")
    Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black), Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(104.dp)) {
            val d = density
            val cx = size.width / 2f; val cy = size.height / 2f
            val lw = 110f * d; val lh = lw * 0.4375f
            val r = lh * 0.355f; val pad = lh * 0.164f
            val w = 2 * r + (lw - 2 * r) * p
            val h = 2 * r + (lh - 2 * r) * p.coerceIn(0f, 1.1f)
            val tl = Offset(cx - w / 2, cy - h / 2)
            val g = p.coerceIn(0f, 1f)
            for (i in 1..8) {
                val inf = i * 3.5f * d
                drawRoundRect(Color.White.copy(alpha = 0.09f * g * (1f - i / 9f)), Offset(tl.x - inf, tl.y - inf), Size(w + 2 * inf, h + 2 * inf), CornerRadius((h + 2 * inf) / 2))
            }
            drawRoundRect(Color.White, tl, Size(w, h), CornerRadius(h / 2))
            drawCircle(Color(0xFFFF3131), r, Offset(cx + (w / 2 - r - pad * p), cy))
        }
    }
}

@Composable
private fun ChipsVisual(values: List<String>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF1C1C1C)).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(it, color = NWhite, fontSize = 12.sp, fontFamily = dotFont())
            }
        }
    }
}
