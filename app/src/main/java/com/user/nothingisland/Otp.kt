package com.user.nothingisland

import android.app.Notification
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import android.widget.Toast

/**
 * Codes de connexion : détecte un code de vérification (SMS, appli) dans une notification,
 * l'affiche dans Island avec un bouton COPIER, et peut le copier tout seul.
 */
object Otp {
    const val KEY_COPY = "otp_copy"
    const val KEY_SEC = "otp_sec"
    const val KEY_AUTO_OPEN = "otp_open"
    val SEC_CHOICES = listOf(10, 20, 30, 60)

    private val keywords = listOf(
        "code", "vérification", "verification", "connexion", "otp", "one-time", "password", "mot de passe",
        "sécurité", "security", "confirmation", "authentification", "authentication", "pin", "2fa",
    )
    private val codeRe = Regex("""(?<![\d+])(\d{3}[ -]?\d{3}|\d{4,8})(?!\d)""")

    private fun fullText(n: Notification): String {
        val ex = n.extras
        return listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
            .mapNotNull { ex.getCharSequence(it)?.toString() }.joinToString(" · ")
    }

    /** Le code trouvé (chiffres seulement), ou null si la notification n'en contient pas. */
    fun extract(n: Notification): String? {
        val t = fullText(n)
        val low = t.lowercase()
        if (keywords.none { it in low }) return null
        val code = codeRe.find(t)?.value?.filter { it.isDigit() } ?: return null
        return code.takeIf { it.length in 4..8 }
    }

    fun copy(ctx: Context, code: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Code de connexion", code)
        // Marque le contenu comme sensible pour qu'Android masque l'aperçu du presse-papiers
        clip.description.extras = PersistableBundle().apply { putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true) }
        cm.setPrimaryClip(clip)
        Toast.makeText(ctx, "Code copié", Toast.LENGTH_SHORT).show()
    }

    fun card(ctx: Context, title: String, text: String?, app: String?, code: String): CardData {
        if (Prefs.bool(ctx, KEY_COPY, false)) copy(ctx, code)
        val spaced = if (code.length == 6) code.chunked(3).joinToString(" ") else code
        return CardData(
            spaced, "CODE DE CONNEXION", app ?: title.take(24), GlyphView.LOCK, compact = code, body = text,
            buttons = listOf(LiveAction("COPIER") { copy(ctx, code) }),
            autoOpen = Prefs.bool(ctx, KEY_AUTO_OPEN, true),
        )
    }
}
