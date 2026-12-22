package com.user.nothingisland

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableSharedFlow

enum class IslandEvent(val title: String, val desc: String, val label: String, val detail: String) {
    LOW_BATTERY("Batterie faible", "Se déclenche à 20 %, 10 % et 5 %", "BATTERIE", "FAIBLE"),
    DEVICE_UNLOCKED("Appareil déverrouillé", "Mot de passe, schéma ou biométrie", "ÉCRAN", "DÉVERROUILLÉ"),
    APP_UPDATED("Application mise à jour", "Célébration quand Nothing Island se met à jour", "ISLAND", "MIS À JOUR"),
    WIFI_ON("Wi-Fi connecté", "Connexion à un réseau Wi-Fi", "WI-FI", "CONNECTÉ"),
    WIFI_OFF("Wi-Fi déconnecté", "Perte de la connexion Wi-Fi", "WI-FI", "DÉCONNECTÉ"),
    HEADPHONES_ON("Casque connecté", "Casque filaire ou Bluetooth", "CASQUE", "CONNECTÉ"),
    HEADPHONES_OFF("Casque déconnecté", "Casque déconnecté", "CASQUE", "DÉCONNECTÉ"),
    BT_ON("Bluetooth connecté", "Un appareil Bluetooth se connecte", "BLUETOOTH", "CONNECTÉ"),
    BT_OFF("Bluetooth déconnecté", "Un appareil Bluetooth se déconnecte", "BLUETOOTH", "DÉCONNECTÉ"),
    AIRPLANE_ON("Mode avion activé", "Mode avion activé", "MODE AVION", "ACTIVÉ"),
    AIRPLANE_OFF("Mode avion désactivé", "Mode avion désactivé", "MODE AVION", "DÉSACTIVÉ"),
    HOTSPOT_ON("Point d'accès activé", "Partage de connexion Wi-Fi activé", "PARTAGE", "ACTIVÉ"),
    HOTSPOT_OFF("Point d'accès désactivé", "Partage de connexion Wi-Fi désactivé", "PARTAGE", "DÉSACTIVÉ"),
    VPN_ON("VPN activé", "Une connexion VPN devient active", "VPN", "ACTIVÉ"),
    VPN_OFF("VPN désactivé", "La connexion VPN est coupée", "VPN", "DÉSACTIVÉ"),
    DND_ON("Ne pas déranger activé", "Nécessite l'accès Ne pas déranger", "NE PAS DÉRANGER", "ACTIVÉ"),
    DND_OFF("Ne pas déranger désactivé", "Nécessite l'accès Ne pas déranger", "NE PAS DÉRANGER", "DÉSACTIVÉ"),
    ADAPTIVE_ON("Luminosité adaptative activée", "Luminosité adaptative activée", "LUMINOSITÉ AUTO", "ACTIVÉE"),
    ADAPTIVE_OFF("Luminosité adaptative désactivée", "Luminosité adaptative désactivée", "LUMINOSITÉ AUTO", "DÉSACTIVÉE"),
    DARK_ON("Thème sombre activé", "Le thème sombre système est activé", "THÈME SOMBRE", "ACTIVÉ"),
    DARK_OFF("Thème sombre désactivé", "Le thème sombre système est désactivé", "THÈME SOMBRE", "DÉSACTIVÉ"),
    ROTATE_ON("Rotation auto activée", "Rotation automatique activée", "ROTATION AUTO", "ACTIVÉE"),
    ROTATE_OFF("Rotation auto désactivée", "Rotation automatique désactivée", "ROTATION AUTO", "DÉSACTIVÉE"),
    SOUND_PROFILE("Profil sonore modifié", "Silencieux, vibreur ou sonnerie", "SON", "PROFIL"),
    USB_ON("USB connecté", "Un appareil USB est branché", "USB", "CONNECTÉ"),
    USB_OFF("USB déconnecté", "Un appareil USB est débranché", "USB", "DÉCONNECTÉ"),
}

enum class Integration(val title: String, val desc: String) {
    CALLS("Appels", "Appel entrant et appel en cours, avec Répondre / Refuser"),
    MESSAGES("Messages", "SMS, WhatsApp, Messenger, Snapchat, Instagram, Gmail, Telegram, Signal…"),
    MEDIA("Lecteur multimédia", "Musique, podcasts et livres audio"),
    GRAVL("Sport", "Séances et minuteurs de repos (Gravl, Strava, Garmin…)"),
    NAVIGATION("Navigation", "Guidage Google Maps et Waze"),
    FLASHLIGHT("Lampe torche", "Contrôle de la luminosité"),
    CLOCK("Horloge", "Minuteurs et chronomètres"),
    CHARGING("Charge", "Niveau et état de charge"),
    SPORTS("Scores sportifs", "Scores et matchs en direct"),
    VOICE("Enregistrement vocal", "Activité de Google Recorder"),
    PROGRESS("Progression", "Progression en direct"),
    REMINDERS("Rappels", "Agenda et rappels (Google Agenda, tâches)"),
    DELIVERY("Trajets et livraisons", "Uber, Bolt, Deliveroo, Uber Eats…"),
}

/** Application de messagerie compatible (affichée sur l'accueil, et reconnue par son nom de paquet). */
class CompatApp(val name: String, val pkg: String)

object CompatApps {
    val all = listOf(
        CompatApp("Messenger", "com.facebook.orca"),
        CompatApp("Snapchat", "com.snapchat.android"),
        CompatApp("Instagram", "com.instagram.android"),
        CompatApp("WhatsApp", "com.whatsapp"),
        CompatApp("Telegram", "org.telegram.messenger"),
        CompatApp("Signal", "org.thoughtcrime.securesms"),
        CompatApp("Discord", "com.discord"),
        CompatApp("TikTok", "com.zhiliaoapp.musically"),
        CompatApp("Messages", "com.google.android.apps.messaging"),
        CompatApp("X", "com.twitter.android"),
        CompatApp("Gmail", "com.google.android.gm"),
    )
    /** Variantes d'une même appli (ex. WhatsApp Business) rattachées à l'appli principale, pour partager le même réglage. */
    private val aliases = mapOf(
        "com.whatsapp.w4b" to "com.whatsapp", "com.ss.android.ugc.trill" to "com.zhiliaoapp.musically",
        "com.facebook.mlite" to "com.facebook.orca", "com.instagram.barcelona" to "com.instagram.android",
    )
    val pkgs: Set<String> = all.map { it.pkg }.toSet() + aliases.keys
    fun main(pkg: String): String = aliases[pkg] ?: pkg
}

class LiveAction(val label: String, val run: () -> Unit)

/** Données d'une carte agrandie (minuteur, lampe, charge, etc.). */
class CardData(
    val big: String,
    val label: String?,
    val sub: String?,
    val icon: Int,
    val compact: String? = null,
    val stats: List<String> = emptyList(),
    val fill: Float = -1f,
    val level: Float = -1f,
    val onLevel: ((Float) -> Unit)? = null,
    val action: (() -> Unit)? = null,
    /** Texte libre sous la valeur (aperçu d'un message, détail d'un rappel). */
    val body: String? = null,
    /** Boutons d'action en bas de la carte (appel : Refuser / Répondre). Le dernier est mis en avant en rouge. */
    val buttons: List<LiveAction> = emptyList(),
    /** La carte s'ouvre toute seule dès l'arrivée du signal. */
    val autoOpen: Boolean = false,
    /** Une fois ouverte (par un clic), la carte ne se replie pas au bout de 10 s (appel). */
    val stayOpen: Boolean = false,
    /** Anime la carte comme un téléphone qui sonne. */
    val ring: Boolean = false,
    /** Texte après le pourcentage du curseur (ex. « INTENSITÉ »), mis à jour en direct quand on glisse. */
    val levelSuffix: String? = null,
)

class MediaControls(
    val prev: () -> Unit,
    val toggle: () -> Unit,
    val next: () -> Unit,
    val seek: ((Long) -> Unit)? = null,
)

class LiveItem(
    val integration: Integration,
    val title: String,
    val subtitle: String? = null,
    val progress: Int? = null,
    val ttlMs: Long = 0,
    val actions: List<LiveAction> = emptyList(),
    val open: (() -> Unit)? = null,
    val art: Bitmap? = null,
    val controls: MediaControls? = null,
    val posMs: Long = -1,
    val durMs: Long = -1,
    val playing: Boolean = true,
    val stamp: Long = 0,
    val speed: Float = 1f,
    val card: CardData? = null,
    /** Nouvelle notification : s'affiche tout de suite, sans attendre la fin de l'événement en cours. */
    val urgent: Boolean = false,
)

sealed interface Signal {
    class Event(val type: IslandEvent, val detail: String? = null, val force: Boolean = false) : Signal
    class Live(val item: LiveItem, val force: Boolean = false) : Signal
    class Clear(val integration: Integration) : Signal
}

object IslandBus {
    val flow = MutableSharedFlow<Signal>(extraBufferCapacity = 64)
    fun emit(s: Signal) { flow.tryEmit(s) }
}

/** Réglages de base (captures de référence) : position, taille et limites d'Island. */
object Defaults {
    const val ADJ_X = 0
    const val ADJ_Y = 13
    const val LEN_ADJ = 20
    const val H_ADJ = 16
    const val SIZE_PCT = 75
    const val GAP_ADJ = 4
    const val RING_X = 0
    const val RING_Y = -1
    const val RING_SIZE = -2
    const val RING_W = 3
    const val MAX_W_PCT = 30
    const val EDGE_MARGIN = 24
    const val MAX_CARD_W = 310
    const val MAX_CARD_H = 160
    /** Style Nothing : carte musique noire à accent rouge (la couleur de pochette reste un choix). */
    const val DYNAMIC_COLOR = false
}

object Prefs {
    // Une seule instance gardée en mémoire : plus de recherche dans le système à chaque lecture de réglage
    @Volatile private var cached: android.content.SharedPreferences? = null
    private fun sp(c: Context): android.content.SharedPreferences =
        cached ?: c.applicationContext.getSharedPreferences("island", Context.MODE_PRIVATE).also { cached = it }

    /** Migrations ponctuelles des réglages (une seule fois par installation). */
    fun migrate(c: Context) {
        if (!bool(c, "mw30_applied", false)) { putInt(c, "max_w_pct", 30); putBool(c, "mw30_applied", true) }
    }
    fun bool(c: Context, k: String, d: Boolean = true) = sp(c).getBoolean(k, d)
    fun putBool(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()
    fun int(c: Context, k: String, d: Int) = sp(c).getInt(k, d)
    fun putInt(c: Context, k: String, v: Int) = sp(c).edit().putInt(k, v).apply()
    fun str(c: Context, k: String): String? = sp(c).getString(k, null)
    fun putStr(c: Context, k: String, v: String) = sp(c).edit().putString(k, v).apply()
    fun eventOn(c: Context, e: IslandEvent) = bool(c, "ev_${e.name}")
    fun putEventOn(c: Context, e: IslandEvent, v: Boolean) = putBool(c, "ev_${e.name}", v)
    fun compatOn(c: Context, pkg: String) = bool(c, "compat_${CompatApps.main(pkg)}")
    fun putCompatOn(c: Context, pkg: String, v: Boolean) = putBool(c, "compat_${CompatApps.main(pkg)}", v)
    fun integrationOn(c: Context, i: Integration) = bool(c, "in_${i.name}")
    fun putIntegrationOn(c: Context, i: Integration, v: Boolean) = putBool(c, "in_${i.name}", v)
    fun reset(c: Context, keys: List<String>) = sp(c).edit().apply { keys.forEach { remove(it) } }.apply()
    val STYLE_KEYS = listOf("size_pct", "gap_adj", "corner_dp", "outline_w", "c_bg", "c_text", "c_accent", "c_outline", "idle_pill", "len_adj", "anim_ms", "center_guide", "hide_landscape", "land_mode", "land_size_pct", "land_len_adj", "land_h_adj", "land_corner_dp", "land_adj_y", "land_max_card_w", "land_max_card_h", "glow", "c_glow", "c_eq", "cam_ring", "ring_x", "ring_y", "ring_size", "ring_w", "h_adj", "dynamic_color", "spin_art", "burnin", "media_collapse", "adj_x", "adj_y", "bounce", "anim_style", "reduce_anim", "idle_shape", "fx_level", "press_fx", "max_w_pct", "edge_margin", "max_card_w", "max_card_h")
    val PALETTE = listOf(0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF, 0xFFD71921, 0xFF0A84FF, 0xFF30D158, 0xFFBF5AF2, 0xFFFF9F0A).map { it.toInt() }
    private var orderRaw: String? = null
    private var orderVal: List<Integration> = emptyList()
    fun order(c: Context): List<Integration> {
        val raw = sp(c).getString("order", "") ?: ""
        // Résultat mémorisé tant que l'ordre enregistré ne change pas (appelé à chaque rendu de l'île)
        if (raw == orderRaw) return orderVal
        val saved = raw.split(",").mapNotNull { runCatching { Integration.valueOf(it) }.getOrNull() }
        // Les nouvelles intégrations arrivent en tête (appels et messages d'abord), puis l'ordre choisi est respecté
        return (Integration.values().filter { it !in saved } + saved).also { orderRaw = raw; orderVal = it }
    }
    fun setOrder(c: Context, l: List<Integration>) =
        sp(c).edit().putString("order", l.joinToString(",") { it.name }).apply()
}
