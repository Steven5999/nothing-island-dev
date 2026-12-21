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
        "Sons de l'application",
        "De petits bips façon afficheur à points sur les boutons, les onglets et les interrupteurs, uniquement dans l'appli (jamais dans l'île). Activables ou non dans Animations > Autre.",
    ),
    News(
        "Boutons animés",
        "Chaque bouton s'enfonce et s'atténue quand tu appuies, puis rebondit. Même effet sur « Animer » et « Réinitialiser ». Désactivé avec « Réduire les animations ».",
    ),
    News(
        "Appli plus fluide",
        "Les cartes et les titres ne rejouent plus leur animation quand tu remontes dans une liste, ce qui rend le défilement plus souple.",
    ),
)


/** Section « Nouveautés » de l'onglet Mise à jour : une seule catégorie repliée, qu'on déplie d'une touche. */
@Composable
fun WhatsNewSection() {
    var open by remember { mutableStateOf(false) }
    SectionTitle("Nouveautés")
    NCard {
        Row(
            Modifier.fillMaxWidth().bounceClick { open = !open }.padding(vertical = 14.dp),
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
