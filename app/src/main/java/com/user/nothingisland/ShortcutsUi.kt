package com.user.nothingisland

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun ShortcutIcon(id: String) {
    val ctx = LocalContext.current
    val img = remember(id) { Shortcuts.icon(ctx, id, 96).asImageBitmap() }
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1E1E1E)), contentAlignment = Alignment.Center) {
        Image(img, null, Modifier.size(24.dp))
    }
}

/** Réglage du menu « appui long » : choix des raccourcis et de leur ordre. */
@Composable
fun ShortcutsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var chosen by remember { mutableStateOf(Shortcuts.list(ctx)) }
    val apps by produceState<List<String>>(emptyList()) {
        value = withContext(Dispatchers.Default) {
            val pm = ctx.packageManager
            val i = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(i, 0).map { it.activityInfo.packageName }.distinct()
                .filter { it != ctx.packageName }.map { "app:$it" }.sortedBy { Shortcuts.label(ctx, it).lowercase() }
        }
    }
    fun update(l: List<String>) { chosen = l.take(Shortcuts.MAX); Shortcuts.save(ctx, chosen) }
    fun move(i: Int, by: Int) {
        val j = i + by
        if (j in chosen.indices) update(chosen.toMutableList().also { java.util.Collections.swap(it, i, j) })
    }
    SubScreen("Appui long", onBack) {
        item {
            Spacer(Modifier.height(16.dp))
            NCard {
                PrefToggle("Menu de raccourcis", "Appui long sur Island. Désactivé : l'appui long ouvre l'application en cours.", "long_menu", true)
            }
            SectionTitle("Dans le menu (${chosen.size}/${Shortcuts.MAX})")
            NCard {
                if (chosen.isEmpty()) Hint("Ajoute un raccourci ci-dessous.")
                chosen.forEachIndexed { i, id ->
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        key(id) { ShortcutIcon(id) }
                        Spacer(Modifier.width(12.dp))
                        TitleDesc(Shortcuts.label(ctx, id), "Position ${i + 1}", Modifier.weight(1f))
                        RoundBtn(Icons.Rounded.KeyboardArrowUp, Color.White) { move(i, -1) }
                        RoundBtn(Icons.Rounded.KeyboardArrowDown, Color.White) { move(i, 1) }
                        RoundBtn(Icons.Rounded.Close) { update(chosen - id) }
                    }
                }
            }
            SectionTitle("Ajouter")
        }
        items((Shortcuts.actions.keys.toList() + apps).filter { it !in chosen }, key = { it }) { id ->
            Row(Modifier.padding(vertical = 6.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                ShortcutIcon(id)
                Spacer(Modifier.width(12.dp))
                TitleDesc(Shortcuts.label(ctx, id), if (id.startsWith("app:")) "Application" else "Action", Modifier.weight(1f))
                NSwitch(false) { if (chosen.size < Shortcuts.MAX) update(chosen + id) }
            }
        }
    }
}
