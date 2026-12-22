package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val changelog: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long,
    val publishedAt: String,
) {
    val hasApkAsset: Boolean
        get() = !apkDownloadUrl.isNullOrBlank() &&
            apkDownloadUrl.startsWith("https://", ignoreCase = true)

    /** Guaranteed sanitized filename ending in .apk so Android never saves it as .bin. */
    val safeApkFileName: String
        get() {
            val raw = apkFileName?.trim().orEmpty()
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val base = when {
                raw.isBlank() -> "WooManager-v$versionName.apk"
                raw.lowercase(Locale.US).endsWith(".apk") -> raw
                else -> raw.substringBeforeLast('.') + ".apk"
            }
            return if (base.lowercase(Locale.US).endsWith(".apk")) base else "$base.apk"
        }

    val preferredDownloadUrl: String
        get() = apkDownloadUrl?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: htmlUrl

    val formattedApkSizeMb: String?
        get() = if (apkSizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", apkSizeBytes / (1024.0 * 1024.0))
        } else null
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data class Error(val messageFa: String, val messageEn: String) : UpdateCheckResult
}

@JsonClass(generateAdapter = true)
internal data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String? = null,
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String? = null,
    @Json(name = "published_at") val publishedAt: String? = null,
    val draft: Boolean? = false,
    val prerelease: Boolean? = false,
    val assets: List<GitHubAssetDto>? = null,
)

@JsonClass(generateAdapter = true)
internal data class GitHubAssetDto(
    val name: String? = null,
    val size: Long? = null,
    @Json(name = "browser_download_url") val browserDownloadUrl: String? = null,
    @Json(name = "content_type") val contentType: String? = null,
)

/**
 * Checks public GitHub Releases over HTTPS for newer WooManager versions that include a real .apk asset.
 * Strictly ignores .bin / non-APK assets.
 */
object GitHubUpdateChecker {
    private val slugRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)
    private val releaseListType = com.squareup.moshi.Types.newParameterizedType(
        List::class.java,
        GitHubReleaseDto::class.java,
    )
    private val releaseListAdapter = moshi.adapter<List<GitHubReleaseDto>>(releaseListType)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    /**
     * Normalizes user input such as:
     * - "owner/repo"
     * - "https://github.com/owner/repo"
     * - "https://github.com/owner/repo/releases"
     * - "github.com/owner/repo.git"
     * Returns null if invalid or pointing to a non-GitHub host.
     */
    fun normalizeRepoSlug(rawInput: String): String? {
        var cleaned = rawInput.trim()
        if (cleaned.isBlank()) return null

        val lower = cleaned.lowercase(Locale.US)
        cleaned = when {
            lower.startsWith("https://github.com/") -> cleaned.substring("https://github.com/".length)
            lower.startsWith("http://github.com/") -> cleaned.substring("http://github.com/".length)
            lower.startsWith("github.com/") -> cleaned.substring("github.com/".length)
            lower.startsWith("www.github.com/") -> cleaned.substring("www.github.com/".length)
            lower.contains("://") -> return null // Reject non-GitHub URLs
            else -> cleaned
        }

        val segments = cleaned.trim('/')
            .split('/')
            .filter { it.isNotBlank() }
        if (segments.size < 2) return null

        val owner = segments[0].trim()
        val repo = segments[1].trim().removeSuffix(".git")
        val candidate = "$owner/$repo"
        return if (slugRegex.matches(candidate)) candidate else null
    }

    /**
     * Compares two semantic version strings (e.g., "v1.0.10" vs "1.0.2").
     * Returns > 0 if [latest] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compareVersions(latest: String, current: String): Int {
        fun parseParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            return cleaned.split('.')
                .mapNotNull { it.trim().toIntOrNull() }
                .ifEmpty { listOf(0) }
        }

        val a = parseParts(latest)
        val b = parseParts(current)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun isNewerVersion(latestTag: String, currentVersion: String): Boolean =
        compareVersions(latestTag, currentVersion) > 0

    private fun dtoToReleaseInfo(dto: GitHubReleaseDto): GitHubReleaseInfo? {
        if (dto.draft == true) return null
        val tag = dto.tagName?.trim().orEmpty()
        val htmlUrl = dto.htmlUrl?.trim().orEmpty()
        if (tag.isBlank() || !htmlUrl.startsWith("https://", ignoreCase = true)) return null

        // Strictly accept only genuine .apk files (never .bin, .zip, or unsigned/unknown binaries)
        val apkAsset = dto.assets.orEmpty().firstOrNull { asset ->
            val url = asset.browserDownloadUrl.orEmpty().trim()
            val name = asset.name.orEmpty().trim().lowercase(Locale.US)
            url.startsWith("https://", ignoreCase = true) &&
                name.endsWith(".apk") &&
                !name.endsWith(".bin")
        }

        return GitHubReleaseInfo(
            tagName = tag,
            versionName = tag.removePrefix("v").removePrefix("V"),
            title = dto.name?.trim().orEmpty().ifBlank { "WooManager $tag" },
            changelog = dto.body?.trim().orEmpty(),
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl?.trim(),
            apkFileName = apkAsset?.name?.trim(),
            apkSizeBytes = apkAsset?.size ?: 0L,
            publishedAt = dto.publishedAt?.trim().orEmpty(),
        )
    }

    internal fun parseReleaseJson(json: String): GitHubReleaseInfo? {
        val dto = runCatching { releaseAdapter.fromJson(json) }.getOrNull() ?: return null
        return dtoToReleaseInfo(dto)
    }

    internal fun parseReleaseListBestApk(json: String): GitHubReleaseInfo? {
        val list = runCatching { releaseListAdapter.fromJson(json) }.getOrNull().orEmpty()
        val candidates = list.mapNotNull { dtoToReleaseInfo(it) }
        return candidates
            .filter { it.hasApkAsset }
            .maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
            ?: candidates.maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
    }

    suspend fun checkLatestRelease(
        repoInput: String,
        currentVersion: String,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(repoInput)
            ?: return@withContext UpdateCheckResult.Error(
                messageFa = "آدرس مخزن گیت‌هاب معتبر نیست. مثال: username/WooManager",
                messageEn = "Invalid GitHub repository. Example: username/WooManager",
            )

        val apiUrl = "https://api.github.com/repos/$slug/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "WooManager-Android/$currentVersion")
            .build()

        try {
            var candidate: GitHubReleaseInfo? = null
            var lastHttpCode = 0

            // 1. Check /releases/latest first
            httpClient.newCall(request).execute().use { response ->
                lastHttpCode = response.code
                if (response.code == 403) {
                    return@withContext UpdateCheckResult.Error(
                        messageFa = "محدودیت موقت درخواست به گیت‌هاب (Rate Limit). چند دقیقه دیگر دوباره تلاش کنید.",
                        messageEn = "GitHub API rate limit reached. Please retry later.",
                    )
                }
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    candidate = parseReleaseJson(body)
                }
            }

            // 2. Fallback to /releases list if /releases/latest returned 404 or had no .apk asset
            if (candidate == null || !candidate!!.hasApkAsset) {
                val listReq = Request.Builder()
                    .url("https://api.github.com/repos/$slug/releases?per_page=10")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "WooManager-Android/$currentVersion")
                    .build()
                httpClient.newCall(listReq).execute().use { response ->
                    if (response.isSuccessful) {
                        val listBody = response.body?.string().orEmpty()
                        val best = parseReleaseListBestApk(listBody)
                        if (best != null && (candidate == null || best.hasApkAsset)) {
                            candidate = best
                        }
                    } else if (lastHttpCode == 0) {
                        lastHttpCode = response.code
                    }
                }
            }

            val release = candidate ?: return@withContext when (lastHttpCode) {
                404 -> UpdateCheckResult.Error(
                    messageFa = "هنوز هیچ Release حاوی فایل APK در این مخزن گیت‌هاب منتشر نشده است.",
                    messageEn = "No published release with an APK was found (404).",
                )
                else -> UpdateCheckResult.Error(
                    messageFa = "خطا در دریافت اطلاعات بروزرسانی از گیت‌هاب (کد $lastHttpCode).",
                    messageEn = "Failed to fetch release info (HTTP $lastHttpCode).",
                )
            }

            if (!isNewerVersion(release.tagName, currentVersion)) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, release.tagName)
            }

            if (!release.hasApkAsset) {
                return@withContext UpdateCheckResult.Error(
                    messageFa = "نسخه جدید ${release.tagName} در گیت‌هاب ثبت شده، اما فایل APK آن هنوز آماده نشده است (فایل .bin پذیرفته نمی‌شود).",
                    messageEn = "Release ${release.tagName} exists, but no .apk file is attached yet.",
                )
            }

            UpdateCheckResult.UpdateAvailable(release)
        } catch (_: IOException) {
            UpdateCheckResult.Error(
                messageFa = "خطا در اتصال به گیت‌هاب. اتصال اینترنت را بررسی کنید.",
                messageEn = "Network error while contacting GitHub.",
            )
        } catch (t: Exception) {
            UpdateCheckResult.Error(
                messageFa = t.localizedMessage ?: "خطای غیرمنتظره در بررسی بروزرسانی.",
                messageEn = t.localizedMessage ?: "Unexpected update check error.",
            )
        }
    }
}
