package com.user.nothingisland

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Sons de l'interface (uniquement dans l'appli, jamais dans l'île).
 * Les sons sont de petits « bips » façon afficheur à points, générés ici : aucun fichier audio dans le dépôt.
 * Réglage : « sfx_app » (activé par défaut).
 */
object Sfx {
    const val TAP = 0      // appui sur un bouton
    const val ON = 1       // interrupteur activé
    const val OFF = 2      // interrupteur désactivé

    private const val RATE = 22050
    private const val VOLUME = 0.55f

    private var pool: SoundPool? = null
    private val ids = IntArray(3)

    /** Prépare les sons (à appeler hors du thread principal au démarrage). Sans effet si déjà prêt. */
    @Synchronized
    fun warm(c: Context) {
        if (pool != null) return
        runCatching {
            val sp = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                ).build()
            val dir = File(c.applicationContext.cacheDir, "sfx").apply { mkdirs() }
            fun load(i: Int, name: String, wav: ByteArray) {
                val f = File(dir, "$name.wav").apply { writeBytes(wav) }
                ids[i] = sp.load(f.absolutePath, 1)
            }
            load(TAP, "tap", blips(listOf(Blip(1900.0, 26, 0.34)), decay = 130.0))
            load(ON, "on", blips(listOf(Blip(1400.0, 30, 0.30), Blip(2100.0, 38, 0.34)), decay = 110.0))
            load(OFF, "off", blips(listOf(Blip(2100.0, 30, 0.30), Blip(1400.0, 38, 0.34)), decay = 110.0))
            pool = sp
        }
    }

    /** Joue un son si les sons de l'appli sont activés. Ne plante jamais. */
    fun play(c: Context, kind: Int) {
        if (!Prefs.bool(c, "sfx_app", true)) return
        runCatching {
            if (pool == null) warm(c)
            val id = ids.getOrNull(kind) ?: return
            if (id != 0) pool?.play(id, VOLUME, VOLUME, 1, 0, 1f)
        }
    }

    /** Aperçu (ignore l'interrupteur), utilisé quand on réactive les sons. */
    fun preview(c: Context) {
        runCatching {
            if (pool == null) warm(c)
            val id = ids[ON]
            if (id != 0) pool?.play(id, VOLUME, VOLUME, 1, 0, 1f)
        }
    }

    private class Blip(val hz: Double, val ms: Int, val amp: Double)

    /** Suite de bips sinusoïdaux à décroissance exponentielle, encodée en WAV 16 bits mono. */
    private fun blips(list: List<Blip>, decay: Double): ByteArray {
        val pcm = ByteArrayOutputStream()
        for (b in list) {
            val n = RATE * b.ms / 1000
            for (i in 0 until n) {
                val t = i / RATE.toDouble()
                val attack = (i / 60.0).coerceAtMost(1.0)            // évite le « clic » de départ
                val v = sin(2 * PI * b.hz * t) * exp(-decay * t) * attack * b.amp
                val s = (v * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767)
                pcm.write(s and 0xFF); pcm.write((s shr 8) and 0xFF)
            }
        }
        val data = pcm.toByteArray()
        val out = ByteArrayOutputStream(44 + data.size)
        fun int(v: Int) { for (k in 0..3) out.write((v shr (8 * k)) and 0xFF) }
        fun short(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
        out.write("RIFF".toByteArray()); int(36 + data.size); out.write("WAVE".toByteArray())
        out.write("fmt ".toByteArray()); int(16); short(1); short(1); int(RATE); int(RATE * 2); short(2); short(16)
        out.write("data".toByteArray()); int(data.size); out.write(data)
        return out.toByteArray()
    }
}
