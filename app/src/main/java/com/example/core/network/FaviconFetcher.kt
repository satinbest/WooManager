package com.example.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Safely discovers a WooCommerce / WordPress store's HTTPS favicon or WordPress Site Icon URL.
 * Uses an isolated unauthenticated OkHttpClient (NO Authorization header is ever sent).
 */
object FaviconFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun discoverFaviconUrl(storeBaseUrl: String): String {
        val normalized = storeBaseUrl.trimEnd('/') + "/"
        if (!normalized.startsWith("https://", ignoreCase = true)) return ""

        // 1. Official WordPress discovery endpoint: /wp-json/ exposes high-res "site_icon_url"
        fetchWpSiteIcon(normalized)?.let { if (isValidHttpsImageUrl(it)) return it }

        // 2. HTML <link rel="icon" | "shortcut icon" | "apple-touch-icon">
        fetchHtmlFavicon(normalized)?.let { if (isValidHttpsImageUrl(it)) return it }

        // 3. Conventional /favicon.ico check
        val fallback = "${normalized}favicon.ico"
        if (verifyImageEndpoint(fallback)) return fallback

        return ""
    }

    private fun fetchWpSiteIcon(baseUrl: String): String? = runCatching {
        val req = Request.Builder()
            .url("${baseUrl}wp-json/")
            .header("Accept", "application/json")
            .header("User-Agent", "WooManager-Android/1.0")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            val body = res.body?.string()?.take(200_000) ?: return@use null
            val match = Regex("\"site_icon_url\"\\s*:\\s*\"([^\"]+)\"").find(body)
            val raw = match?.groupValues?.getOrNull(1)?.replace("\\/", "/")?.trim()
            raw?.takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun fetchHtmlFavicon(baseUrl: String): String? = runCatching {
        val req = Request.Builder()
            .url(baseUrl)
            .header("Accept", "text/html")
            .header("User-Agent", "WooManager-Android/1.0")
            .build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            val html = res.body?.source()?.let { src ->
                src.request(120_000)
                src.buffer.readUtf8(minOf(src.buffer.size, 120_000))
            } ?: return@use null

            val linkTags = Regex("<link\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html)
            var bestUrl: String? = null
            var bestPriority = 0
            for (tagMatch in linkTags) {
                val tag = tagMatch.value
                val rel = Regex("rel\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    .find(tag)?.groupValues?.getOrNull(1)?.lowercase() ?: continue
                val priority = when {
                    "apple-touch-icon" in rel -> 3
                    rel == "icon" -> 2
                    "shortcut icon" in rel -> 1
                    else -> 0
                }
                if (priority <= bestPriority) continue
                val href = Regex("href\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                    .find(tag)?.groupValues?.getOrNull(1)?.trim() ?: continue
                val resolved = resolveUrl(baseUrl, href) ?: continue
                if (resolved.startsWith("https://", ignoreCase = true)) {
                    bestUrl = resolved
                    bestPriority = priority
                }
            }
            bestUrl
        }
    }.getOrNull()

    private fun verifyImageEndpoint(url: String): Boolean = runCatching {
        val req = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", "WooManager-Android/1.0")
            .build()
        client.newCall(req).execute().use { res ->
            val ct = res.header("Content-Type").orEmpty().lowercase()
            res.isSuccessful && ("image" in ct || "icon" in ct || ct.isEmpty())
        }
    }.getOrDefault(false)

    private fun resolveUrl(baseUrl: String, href: String): String? = runCatching {
        when {
            href.startsWith("data:", ignoreCase = true) -> null
            href.startsWith("//") -> "https:$href"
            else -> URI(baseUrl).resolve(href).toString()
        }
    }.getOrNull()

    private fun isValidHttpsImageUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) && !url.contains(" ")
}
