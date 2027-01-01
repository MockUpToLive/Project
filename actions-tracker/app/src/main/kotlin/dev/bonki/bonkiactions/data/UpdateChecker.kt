package dev.bonki.bonkiactions.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/** Latest public GitActions release, read from github.com HTML (no API limit, no token). */
data class UpdateInfo(
    val version: String,
    val tag: String,
    val apkUrl: String?,
    val releaseUrl: String,
)

object UpdateChecker {
    private const val REPO = "MockUpToLive/Project"
    private val ApkRegex = Regex("""href="(/MockUpToLive/Project/releases/download/[^"]+?\.apk)"""")

    suspend fun latest(): UpdateInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val conn =
                    (URL("https://github.com/$REPO/releases/latest").openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 8_000
                        readTimeout = 10_000
                        setRequestProperty("User-Agent", "GitActions")
                        setRequestProperty("Accept", "text/html")
                    }
                val finalUrl = conn.url.toString()
                conn.inputStream.use { it.readBytes() }
                conn.disconnect()
                val tag = finalUrl.substringAfter("/tag/", "").substringBefore("?").ifBlank { null }
                    ?: return@runCatching null
                val assets = fetch("https://github.com/$REPO/releases/expanded_assets/$tag").orEmpty()
                val apk =
                    ApkRegex.find(assets)?.groupValues?.get(1)?.replace("&amp;", "&")
                UpdateInfo(
                    version = versionOf(tag),
                    tag = tag,
                    apkUrl = apk?.let { "https://github.com$it" },
                    releaseUrl = "https://github.com/$REPO/releases/tag/$tag",
                )
            }.getOrNull()
        }

    private fun fetch(url: String): String? {
        val conn =
            (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "GitActions")
                setRequestProperty("Accept", "text/html")
            }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** "gitactions-v1.2.0" or "v1.2.0" gives "1.2.0". */
    fun versionOf(tag: String): String {
        val cut = tag.substringAfterLast("-v", "")
        val raw = cut.ifBlank { tag }
        return raw.substringAfterLast("v").trim().ifBlank { raw }
    }

    /** True when [latest] is newer than [current]. Compares number parts, for example 1.10.0 > 1.9.0. */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split(".", "-").mapNotNull { it.toIntOrNull() }
        val b = current.split(".", "-").mapNotNull { it.toIntOrNull() }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
