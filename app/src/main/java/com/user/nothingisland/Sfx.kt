package com.user.nothingisland

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

/** Petits sons de l'application (réglage « sfx »). Muets si le téléphone est en silencieux ou en vibreur. */
object Sfx {
    private var pool: SoundPool? = null
    private val ids = HashMap<Int, Int>()

    /** Charge les sons à l'avance, pour que le premier appui soit déjà sonore. */
    fun load(c: Context) {
        if (pool != null) return
        val p = SoundPool.Builder().setMaxStreams(3).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
        ).build()
        listOf(R.raw.sfx_tap, R.raw.sfx_on, R.raw.sfx_off, R.raw.sfx_menu).forEach { ids[it] = p.load(c.applicationContext, it, 1) }
        pool = p
    }

    fun play(c: Context, res: Int = R.raw.sfx_tap) {
        if (!Prefs.bool(c, "sfx", true)) return
        if (c.getSystemService(AudioManager::class.java)?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        load(c)
        ids[res]?.let { pool?.play(it, 0.7f, 0.7f, 1, 0, 1f) }
    }
}

/** Animation d'appui pour les boutons Material : s'enfonce puis rebondit (coupée si « Réduire les animations »). */
@Composable
fun Modifier.pressScale(src: InteractionSource, to: Float = 0.9f): Modifier {
    val ctx = LocalContext.current
    val reduced = remember { Prefs.bool(ctx, "reduce_anim", false) }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed && !reduced) to else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return this.graphicsLayer { scaleX = s; scaleY = s }
}

/** Fournit à un bouton la source d'interactions que [pressScale] observe. */
@Composable
fun PressSource(content: @Composable (MutableInteractionSource) -> Unit) = content(remember { MutableInteractionSource() })
