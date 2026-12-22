package com.user.nothingisland

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.OutlinedButton
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** Lien d'invitation Discord : à remplir quand le serveur sera créé. */
private const val DISCORD_URL = ""

private val NEWS = listOf(
    "Paysage : tous les réglages sont dans « Taille et position », avec un aperçu en direct",
    "Menus d'appui long : à la place et à la taille de la carte, nouveau design à icônes rouges",
    "Batterie faible : appui long pour le menu, avec barre de niveau et autonomie",
    "Allumage : la lueur animée en rouge",
    "Événements : logos rouges quand c'est connecté ou activé, blancs quand c'est déconnecté ou désactivé",
    "Cadenas de déverrouillage : plus d'espace entre la boucle et le corps",
    "« Déverrouillé » et les autres états s'affichent en entier",
    "Effets de message : rejoués au retour si le téléphone était verrouillé, mentions « envoyé avec l'effet… » reconnues",
    "Paysage : longueur jusqu'à 500 dp et taille propre de l'île agrandie",
    "Longueur max respectée par tous les événements",
    "Batteries : liquide rouge, orange ou vert selon le niveau",
    "Appli plus légère et animations optimisées",
)

/** Onglet Mise à jour : présentation de l'île, nouveautés de la version et liens du projet. */
@Composable
fun WhatsNewSection() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    fun open(url: String) {
        Sfx.play(ctx)
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    SectionTitle("Nouveautés ${BuildConfig.VERSION_NAME}")
    NCard {
        Column(Modifier.padding(vertical = 14.dp)) {
            NEWS.forEach { Text("• $it", color = NGray, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp)) }
        }
    }
    SectionTitle("Nothing Island")
    NCard {
        Column(Modifier.padding(vertical = 14.dp)) {
            CallMorphVisual()
            Text(
                "Une île dynamique autour de la caméra : appels, messages, musique, navigation et alertes, au style Nothing.",
                color = NGray, fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp),
            )
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { open("https://github.com/${BuildConfig.GITHUB_REPO}") }, shape = RoundedCornerShape(50)) {
                    Text("GITHUB", fontFamily = dotFont(), color = NWhite)
                }
                OutlinedButton(onClick = { open(DISCORD_URL) }, enabled = DISCORD_URL.isNotEmpty(), shape = RoundedCornerShape(50)) {
                    Text(if (DISCORD_URL.isEmpty()) "DISCORD (BIENTÔT)" else "DISCORD", fontFamily = dotFont(), color = if (DISCORD_URL.isEmpty()) NGray else NWhite)
                }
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
