package com.user.nothingisland

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class Release(val version: String, val notes: String, val apkUrl: String)

/** Mises à jour via GitHub Releases : cherche la dernière release, télécharge l'.apk, lance l'installation. */
object Updater {
    private const val UA = "NothingIsland-Updater"

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        // GitHub exige un User-Agent ; sans lui (ou avec le User-Agent par défaut d'Android) il peut répondre 403
        setRequestProperty("User-Agent", UA)
        connectTimeout = 10000; readTimeout = 15000
    }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val c = open("https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            when (c.responseCode) {
                200 -> return@withContext parse(JSONObject(c.inputStream.bufferedReader().readText()))
                404 -> return@withContext null
                // 403 / 429 : limite de requêtes de l'API GitHub (60 par heure sans compte) -> on passe par les pages web, sans limite
                403, 429 -> return@withContext latestFromWeb()
                else -> throw IllegalStateException("GitHub a répondu HTTP ${c.responseCode}")
            }
        } finally { c.disconnect() }
    }

    /** Plan B sans l'API : la page /releases/latest redirige vers le tag, puis la liste des fichiers de la release donne l'.apk. */
    private fun latestFromWeb(): Release? {
        val repo = BuildConfig.GITHUB_REPO
        val r = open("https://github.com/$repo/releases/latest").apply { instanceFollowRedirects = false }
        val tag = try {
            if (r.responseCode !in 300..399) return null
            r.getHeaderField("Location")?.substringAfterLast("/tag/")?.substringBefore("?") ?: return null
        } finally { r.disconnect() }
        val a = open("https://github.com/$repo/releases/expanded_assets/$tag")
        val html = try {
            if (a.responseCode != 200) throw IllegalStateException("GitHub a répondu HTTP ${a.responseCode} (trop de requêtes ? réessaie dans quelques minutes)")
            a.inputStream.bufferedReader().readText()
        } finally { a.disconnect() }
        val href = Regex("href=\"([^\"]+\\.apk)\"").find(html)?.groupValues?.get(1) ?: return null
        val url = if (href.startsWith("http")) href else "https://github.com$href"
        return Release(tag.removePrefix("v"), "", url)
    }

    private fun parse(j: JSONObject): Release? {
        val assets = j.getJSONArray("assets")
        var url: String? = null
        for (k in 0 until assets.length()) {
            val a = assets.getJSONObject(k)
            if (a.getString("name").endsWith(".apk")) { url = a.getString("browser_download_url"); break }
        }
        if (url == null) return null
        return Release(j.getString("tag_name").removePrefix("v"), j.optString("body"), url)
    }

    fun isNewer(remote: String, local: String): Boolean {
        val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val l = local.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }; val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    suspend fun download(ctx: Context, r: Release, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val out = File(dir, "NothingIsland-${r.version}.apk")
        val c = open(r.apkUrl)
        c.readTimeout = 30000
        if (c.responseCode != 200) throw IllegalStateException("Téléchargement impossible (HTTP ${c.responseCode})")
        val total = c.contentLengthLong
        c.inputStream.use { input ->
            out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var done = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    o.write(buf, 0, n); done += n
                    if (total > 0) onProgress((done * 100 / total).toInt())
                }
            }
        }
        out
    }

    /** Vérifie avant l'installation : signature identique et version plus récente. Renvoie un message d'erreur clair sinon. */
    @Suppress("DEPRECATION")
    private fun precheck(ctx: Context, apk: File): String? = runCatching {
        val pm = ctx.packageManager
        val flag = android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        val cand = pm.getPackageArchiveInfo(apk.path, flag) ?: return@runCatching "APK illisible ou corrompu."
        val cur = pm.getPackageInfo(ctx.packageName, flag)
        if (cand.longVersionCode <= cur.longVersionCode)
            return@runCatching "Cette version n'est pas plus récente que celle installée (code ${cand.longVersionCode} ≤ ${cur.longVersionCode}). Republie avec un numéro plus grand."
        val a = cand.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet()
        val b = cur.signingInfo?.apkContentsSigners?.map { it.toByteArray().contentHashCode() }?.toSet()
        if (a != null && b != null && a != b)
            "Signature différente : désinstalle Nothing Island puis installe l'APK de la release une seule fois."
        else null
    }.getOrNull()

    fun install(ctx: Context, apk: File) {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        precheck(ctx, apk)?.let { throw IllegalStateException(it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
