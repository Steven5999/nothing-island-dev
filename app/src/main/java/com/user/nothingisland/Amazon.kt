package com.user.nothingisland

import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification

/**
 * Livraison Amazon : Island lit les notifications de l'appli Amazon pour afficher les infos du livreur,
 * et prévient (carte ouverte) quand il est à N arrêts de chez toi.
 */
object Amazon {
    const val KEY_ON = "amz_on"
    const val KEY_STOPS = "amz_stops"
    const val DEFAULT_STOPS = 3
    /** Choix proposés dans le réglage « Prévenir à … arrêts ». */
    val STOP_CHOICES = listOf(1, 2, 3, 4, 5)

    private val stopsRe = Regex("""(\d+)\s*(?:arr[êe]ts?|stops?)""", RegexOption.IGNORE_CASE)
    private val keywords = listOf("livreur", "livraison", "colis", "delivery", "driver", "package", "arrêt", "arret", "stop")

    fun isAmazon(pkg: String) = "amazon.mshop" in pkg.lowercase()
    fun linked(c: Context) = Prefs.bool(c, KEY_ON, false)
    fun threshold(c: Context) = Prefs.int(c, KEY_STOPS, DEFAULT_STOPS)
    fun installed(c: Context) = runCatching {
        c.packageManager.getApplicationInfo("com.amazon.mShop.android.shopping", 0); true
    }.getOrDefault(false)

    /** Texte complet d'une notification Amazon (titre, texte, texte long, sous-texte). */
    private fun fullText(n: Notification): String {
        val ex = n.extras
        return listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT)
            .mapNotNull { ex.getCharSequence(it)?.toString() }.joinToString(" · ")
    }

    /** Seules les notifications de livraison d'Amazon passent dans Island (pas les offres ni les promos). */
    fun isDelivery(sbn: StatusBarNotification): Boolean {
        val t = fullText(sbn.notification).lowercase()
        return keywords.any { it in t }
    }

    /** Nombre d'arrêts avant toi, si la notification l'indique. */
    fun stops(sbn: StatusBarNotification): Int? =
        stopsRe.find(fullText(sbn.notification))?.groupValues?.get(1)?.toIntOrNull()

    fun card(c: Context, title: String, text: String?, stops: Int?): CardData {
        val near = stops != null && stops <= threshold(c)
        val big = when {
            stops == null -> title.take(34)
            stops <= 0 -> "ARRIVÉE"
            else -> "$stops ARRÊT" + if (stops > 1) "S" else ""
        }
        return CardData(
            big, "AMAZON", if (stops != null) title.take(40) else "LIVRAISON", GlyphView.PARCEL,
            compact = if (stops != null) big else title.take(12), body = text, autoOpen = near,
        )
    }

    /** Bouton « Tester » du réglage : simule un livreur à N arrêts avec le seuil choisi. */
    fun test(ctx: Context) = whenIslandReady(ctx) {
        val n = threshold(ctx)
        IslandBus.emit(Signal.Live(LiveItem(
            Integration.DELIVERY, "Ton livreur Amazon", "À $n arrêts", ttlMs = 9000,
            card = card(ctx, "Ton livreur Amazon", "Ton colis arrive : le livreur est à $n arrêts de chez toi.", n),
        ), force = true))
    }
}
