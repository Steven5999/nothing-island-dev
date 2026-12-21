package com.user.nothingisland

import android.app.Notification
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Lit les sessions média + les notifications en cours (navigation, minuteur, enregistrement, progression…). */
class IslandNotificationListener : NotificationListenerService() {
    companion object { @Volatile var instance: IslandNotificationListener? = null }

    private var msm: MediaSessionManager? = null
    private var ctrls: List<MediaController> = emptyList()
    private val cn by lazy { ComponentName(this, IslandNotificationListener::class.java) }

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = pushMedia()
        override fun onMetadataChanged(metadata: MediaMetadata?) = pushMedia()
    }
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { setControllers(it.orEmpty()) }

    override fun onListenerConnected() {
        instance = this
        msm = getSystemService(MediaSessionManager::class.java)
        runCatching { msm?.addOnActiveSessionsChangedListener(sessionsListener, cn) }
        resync()
    }

    override fun onListenerDisconnected() {
        runCatching { msm?.removeOnActiveSessionsChangedListener(sessionsListener) }
        ctrls.forEach { it.unregisterCallback(cb) }
        ctrls = emptyList()
        keyInt.clear(); lastSig.clear()
        instance = null
    }

    fun resync() {
        lastSig.clear()
        runCatching { setControllers(msm?.getActiveSessions(cn).orEmpty()) }
        runCatching { activeNotifications?.forEach { handle(it, false) } }
    }

    private fun setControllers(list: List<MediaController>) {
        ctrls.forEach { it.unregisterCallback(cb) }
        ctrls = list
        ctrls.forEach { it.registerCallback(cb) }
        pushMedia()
    }

    private fun pushMedia() {
        val c = ctrls.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: ctrls.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED && it.metadata != null }
        if (c == null) { IslandBus.emit(Signal.Clear(Integration.MEDIA)); return }
        val st = c.playbackState
        val md = c.metadata
        val playing = st?.state == PlaybackState.STATE_PLAYING
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "LECTURE"
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val dur = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: -1L
        val upd = st?.lastPositionUpdateTime ?: 0L
        val ttl = if (playing) 0L else Prefs.int(this, "media_collapse", 30) * 1000L
        IslandBus.emit(Signal.Live(LiveItem(
            Integration.MEDIA, title, artist, ttlMs = ttl,
            actions = listOf(
                LiveAction("◀◀") { c.transportControls.skipToPrevious() },
                LiveAction("❚❚") { c.transportControls.pause() },
                LiveAction("▶▶") { c.transportControls.skipToNext() },
            ),
            open = { runCatching { c.sessionActivity?.send() } },
            art = art,
            controls = MediaControls(
                prev = { c.transportControls.skipToPrevious() },
                toggle = {
                    if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
                    else c.transportControls.play()
                },
                next = { c.transportControls.skipToNext() },
                seek = { ms -> c.transportControls.seekTo(ms) },
            ),
            posMs = st?.position ?: -1L,
            durMs = if (dur > 0) dur else -1L,
            playing = playing,
            stamp = if (upd > 0) upd else android.os.SystemClock.elapsedRealtime(),
            speed = st?.playbackSpeed ?: 1f,
        )))
    }

    private val sportPkgs = listOf("strava", "runkeeper", "nike", "garmin", "fitbit", "apps.fitness", "shealth", "runtastic", "adidas.running", "komoot")
    /** Distance dans un texte de guidage : « 250 m », « 1,2 km », « 0.5 mi »… */
    private val distRe = Regex("""\d+(?:[.,]\d+)?\s?(?:km|m|mi|ft|yd)\b""", RegexOption.IGNORE_CASE)
    private val navPkgs = setOf("com.google.android.apps.maps", "com.waze")
    private val deliveryPkgs = listOf("ubercab", "mtakso", "taxify", "deliveroo", "doordash", "lyft", "justeat", "heetch", "grofers", "glovo")

    private fun isGemini(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName.lowercase()
        if (pkg == "com.google.android.apps.bard") return true
        if (pkg != "com.google.android.googlequicksearchbox") return false
        val n = sbn.notification
        val e = n.extras
        val txt = listOf(n.channelId, sbn.tag, e.getCharSequence(Notification.EXTRA_TITLE),
            e.getCharSequence(Notification.EXTRA_TEXT), e.getCharSequence(Notification.EXTRA_SUB_TEXT))
            .joinToString(" ") { it?.toString() ?: "" }.lowercase()
        return "gemini" in txt || "bard" in txt
    }

    /** Mot qui annonce un code à usage unique (français / anglais). */
    private val codeWordRe = Regex("""(?:code|otp|v[ée]rification|verification|confirmation|connexion|s[ée]curit[ée]|mot de passe|password|passcode|one[- ]time|usage unique|login|sign[- ]?in)""", RegexOption.IGNORE_CASE)
    /** Le code lui-même : 4 à 8 chiffres, ou 3 + 3 chiffres séparés (« 123 456 », « 123-456 »). */
    private val codeRe = Regex("""(?<![\d.,])(\d{3}[ -]\d{3}|\d{4,8})(?![\d.,]|\s?(?:€|eur|%|h\b))""", RegexOption.IGNORE_CASE)

    private fun notifText(sbn: StatusBarNotification): String {
        val e = sbn.notification.extras
        return listOf(Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT)
            .mapNotNull { e.getCharSequence(it)?.toString() }.joinToString("\n")
    }

    /** Le code de connexion contenu dans la notification, ou null s'il n'y en a pas. */
    private fun extractCode(sbn: StatusBarNotification): String? {
        val t = notifText(sbn)
        if (t.length > 400 || !codeWordRe.containsMatchIn(t)) return null
        return codeRe.find(t)?.groupValues?.get(1)
    }

    private fun copyCode(code: String) {
        val cm = getSystemService(android.content.ClipboardManager::class.java) ?: return
        val clip = android.content.ClipData.newPlainText("Code", code.replace(" ", "").replace("-", ""))
        // Android 13+ : le code n'est pas montré dans l'aperçu du presse-papiers
        clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        runCatching { cm.setPrimaryClip(clip) }
    }

    private fun integrationFor(sbn: StatusBarNotification): Integration? {
        val pkg = sbn.packageName.lowercase()
        val n = sbn.notification
        val ongoing = n.flags and Notification.FLAG_ONGOING_EVENT != 0
        val summary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0
        return when {
            n.category == Notification.CATEGORY_CALL -> Integration.CALLS
            // Amazon (lié dans Applications > Trajets et livraisons) : seules les notifications de livraison passent
            Amazon.isAmazon(pkg) -> if (Prefs.bool(this, Amazon.KEY_ON, false) && Amazon.isDelivery(sbn)) Integration.DELIVERY else null
            // Appli de messagerie désactivée dans l'onglet Applications : ses messages n'apparaissent pas dans Island
            !ongoing && pkg in CompatApps.pkgs && !Prefs.compatOn(this, pkg) -> null
            "gravl" in pkg || (ongoing && sportPkgs.any { it in pkg }) -> Integration.GRAVL
            ongoing && pkg in navPkgs -> Integration.NAVIGATION
            ("deskclock" in pkg || pkg.endsWith(".clock")) && ongoing -> Integration.CLOCK
            "recorder" in pkg && ongoing -> Integration.VOICE
            // Gemini vit dans l'appli Google : ses notifications ne sont pas des scores sportifs
            ongoing && isGemini(sbn) -> null
            pkg == "com.google.android.googlequicksearchbox" && ongoing -> Integration.SPORTS
            ongoing && deliveryPkgs.any { it in pkg } -> Integration.DELIVERY
            n.category == Notification.CATEGORY_PROGRESS ||
                (ongoing && n.extras.getInt(Notification.EXTRA_PROGRESS_MAX) > 0) -> Integration.PROGRESS
            // Code de connexion reçu par SMS, e-mail ou autre appli : traité comme un message, avec un bouton Copier
            !ongoing && !summary && extractCode(sbn) != null -> Integration.MESSAGES
            (n.category == Notification.CATEGORY_MESSAGE || sbn.packageName in CompatApps.pkgs) && !ongoing && !summary -> Integration.MESSAGES
            !ongoing && (n.category == Notification.CATEGORY_REMINDER || n.category == Notification.CATEGORY_EVENT ||
                pkg == "com.google.android.calendar") -> Integration.REMINDERS
            else -> null
        }
    }

    /** Quelle intégration chaque notification affichée alimente (pour fermer l'île dès que la notification disparaît ou change de nature). */
    private val keyInt = HashMap<String, Integration>()
    /** Dernier contenu envoyé par intégration à mise à jour continue : on n'émet rien si rien n'a changé. */
    private val lastSig = HashMap<Integration, String>()
    private val labels = HashMap<String, String>()
    private val streaming = setOf(Integration.NAVIGATION, Integration.PROGRESS, Integration.CLOCK, Integration.GRAVL, Integration.DELIVERY)

    private fun clearInt(i: Integration) { lastSig.remove(i); IslandBus.emit(Signal.Clear(i)) }

    private fun handle(sbn: StatusBarNotification, removed: Boolean) {
        if (sbn.packageName == packageName) return
        if (!removed && sbn.packageName in CompatApps.pkgs) AppIcons.learn(this, sbn.packageName, sbn.notification)
        if (removed) {
            // On se fie à ce qui était affiché pour cette notification, pas à ses drapeaux au moment du retrait
            val i = keyInt.remove(sbn.key) ?: integrationFor(sbn) ?: return
            clearInt(i); return
        }
        val i = integrationFor(sbn)
        val before = keyInt[sbn.key]
        if (i == null) {
            // La notification a changé de nature (ex. fin de guidage : Maps la remplace par une notification non permanente)
            if (before != null) { keyInt.remove(sbn.key); if (keyInt.values.none { it == before }) clearInt(before) }
            return
        }
        if (before != null && before != i && keyInt.values.count { it == before } <= 1) clearInt(before)
        keyInt[sbn.key] = i
        // Au (re)démarrage du service, on ne ressort pas d'anciens messages ou rappels
        if ((i == Integration.MESSAGES || i == Integration.REMINDERS) && System.currentTimeMillis() - sbn.postTime > 15_000) return
        val n = sbn.notification
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: sbn.packageName
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX)
        val p = ex.getInt(Notification.EXTRA_PROGRESS)
        val pct = if (max > 0 && !ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)) p * 100 / max else null
        val app = labels.getOrPut(sbn.packageName) { appLabel(sbn.packageName).uppercase() }
        // Appel : boutons Répondre / Refuser repris de la notification
        val acts = if (i == Integration.CALLS) n.actions.orEmpty().take(2).mapNotNull { a ->
            a.title?.toString()?.takeIf { it.isNotBlank() }?.let { t -> LiveAction(t.uppercase()) { runCatching { a.actionIntent?.send() } } }
        } else emptyList()
        val incoming = ex.getInt(Notification.EXTRA_CALL_TYPE) == Notification.CallStyle.CALL_TYPE_INCOMING || n.fullScreenIntent != null
        val sub = if (i == Integration.CALLS) (if (incoming) "APPEL ENTRANT" else "EN APPEL") else text
        val code = if (i == Integration.MESSAGES && Prefs.bool(this, "code_on", true)) extractCode(sbn) else null
        if (code != null && Prefs.bool(this, "code_copy", false)) copyCode(code)
        val card = when (i) {
            // L'appel est une carte : libellé rouge, nom en grand, boutons en bas. Elle reste en Dynamic Island (qui sonne) et s'ouvre au clic.
            Integration.CALLS ->
                CardData(title.take(40), sub, app, GlyphView.PHONE, compact = title.take(18),
                    buttons = acts, stayOpen = true, ring = incoming)
            // Code de connexion : la carte s'ouvre toute seule avec le code en grand et un bouton Copier
            Integration.MESSAGES -> if (code != null)
                CardData(code, "CODE · $app", title, GlyphView.DOT, compact = code, autoOpen = Prefs.bool(this, "code_open", true), stayOpen = true,
                    buttons = listOf(
                        LiveAction("OUVRIR") { runCatching { n.contentIntent?.send() } },
                        LiveAction("COPIER") { copyCode(code); IslandBus.emit(Signal.Clear(Integration.MESSAGES)) },
                    ))
            else CardData(title, "MESSAGE", app, GlyphView.DOT, compact = title.take(18), body = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: text)
            Integration.REMINDERS ->
                CardData(title, "RAPPEL", app, GlyphView.HOURGLASS, compact = title.take(18), body = text)
            Integration.DELIVERY ->
                if (Amazon.isAmazon(sbn.packageName)) Amazon.card(this, title, text, Amazon.stops(sbn))
                else CardData(title, "EN COURS", app, GlyphView.BOLT, compact = title.take(18), body = text)
            Integration.NAVIGATION -> {
                // Maps et Waze n'ont pas le même format : on rassemble tous les champs texte de la notification
                val sub2 = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
                val info = ex.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()
                val big2 = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                val lines = listOfNotNull(text, big2, sub2, info).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                val dist = distRe.find(title)?.value ?: distRe.find(text.orEmpty())?.value
                val eta = lines.firstNotNullOfOrNull { Regex("\\d+\\s*(h(\\s*\\d+)?|min)").find(it)?.value }
                CardData(
                    big = (dist ?: title).take(34),
                    label = when { "waze" in sbn.packageName -> "WAZE"; "apps.maps" in sbn.packageName -> "GOOGLE MAPS"; else -> app },
                    sub = eta?.uppercase(),
                    icon = GlyphView.NAV,
                    compact = (dist ?: title).take(18),
                    body = if (dist != null && title.trim() == dist) text else title,
                    autoOpen = true,
                )
            }
            Integration.CLOCK, Integration.GRAVL ->
                CardData(text ?: title, title, null, GlyphView.HOURGLASS, compact = text ?: title.take(10))
            Integration.PROGRESS ->
                CardData(pct?.let { "$it %" } ?: title, title, text, GlyphView.BOLT, compact = pct?.let { "$it %" } ?: title.take(10))
            else ->
                CardData(title, i.title.uppercase(), text, GlyphView.DOT, compact = title.take(18))
        }
        // Messages et rappels s'effacent seuls ; appels et trajets restent tant que la notification existe
        val ttl = when (i) {
            Integration.MESSAGES -> if (code != null) 30000L else 8000L; Integration.REMINDERS -> 10000L
            // Une notification Amazon n'est pas permanente : la carte se replie seule au bout de 15 s
            Integration.DELIVERY -> if (Amazon.isAmazon(sbn.packageName)) 15000L else 0L
            else -> 0L
        }
        if (i in streaming) {
            val sig = "$title|$sub|$pct|${card.big}|${card.body}|${card.compact}"
            if (lastSig[i] == sig) return
            lastSig[i] = sig
        }
        IslandBus.emit(Signal.Live(LiveItem(i, if (code != null) code else title.take(40), sub, pct, ttlMs = ttl, actions = acts,
            urgent = i == Integration.MESSAGES || i == Integration.REMINDERS || i == Integration.CALLS,
            open = { runCatching { n.contentIntent?.send() } }, card = card,
            art = if (i == Integration.MESSAGES) AppIcons.bitmap(this, sbn.packageName, 96) else null)))
    }

    private fun appLabel(pkg: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg.substringAfterLast('.'))

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn, false)
    override fun onNotificationRemoved(sbn: StatusBarNotification) = handle(sbn, true)
}
