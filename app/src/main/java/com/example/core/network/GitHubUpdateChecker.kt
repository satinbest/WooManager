package com.example.core.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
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

    val hasOfficialApkAsset: Boolean
        get() = !apkDownloadUrl.isNullOrBlank() &&
            GitHubUpdateChecker.isOfficialAssetUrl(apkDownloadUrl) &&
            ReleaseIntegrity.isAssetUrlMatchingTag(apkDownloadUrl, tagName) &&
            GitHubUpdateChecker.isValidApkFileName(apkFileName) &&
            apkSizeBytes > 0L

    val isFromOfficialRepository: Boolean
        get() = GitHubUpdateChecker.isOfficialReleaseUrl(htmlUrl) &&
            (apkDownloadUrl.isNullOrBlank() || GitHubUpdateChecker.isOfficialAssetUrl(apkDownloadUrl))

    /** Guaranteed sanitized, bounded filename ending in .apk so Android never saves it as .bin. */
    val safeApkFileName: String
        get() = GitHubUpdateChecker.sanitizeApkFileName(apkFileName, versionName)

    val preferredDownloadUrl: String
        get() = apkDownloadUrl?.takeIf { it.startsWith("https://", ignoreCase = true) } ?: htmlUrl

    val formattedApkSizeMb: String?
        get() = if (apkSizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", apkSizeBytes / (1024.0 * 1024.0))
        } else null
}

enum class UpdateErrorKind {
    OFFLINE,
    RATE_LIMITED,
    NO_RELEASE,
    NO_APK_ASSET,
    NETWORK,
    HTTP,
    PARSE,
}

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String, val latestTag: String) : UpdateCheckResult
    data class Error(
        val messageFa: String,
        val messageEn: String,
        val kind: UpdateErrorKind = UpdateErrorKind.NETWORK,
        val httpCode: Int? = null,
        val releaseWithoutApk: GitHubReleaseInfo? = null,
    ) : UpdateCheckResult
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
 * Checks the official WooManager GitHub Releases over HTTPS for newer stable releases
 * containing an installable .apk asset.
 *
 * Security guarantees:
 * - Strictly bound to [OFFICIAL_UPDATE_REPOSITORY] (`satinbest/WooManager`).
 * - Rejects arbitrary repositories, non-HTTPS URLs, drafts, prereleases, and non-APK assets.
 * - Embeds zero GitHub tokens or credentials.
 */
object GitHubUpdateChecker {
    const val OFFICIAL_UPDATE_REPOSITORY = "satinbest/WooManager"
    const val OFFICIAL_UPDATE_REPO_URL = "https://github.com/satinbest/WooManager"
    const val OFFICIAL_RELEASES_URL = "https://github.com/satinbest/WooManager/releases"
    const val OFFICIAL_API_BASE_URL = "https://api.github.com"

    const val AUTO_CHECK_MIN_INTERVAL_MS: Long = 30L * 60L * 1000L // 30 min throttle on app launch
    const val MAX_APK_FILENAME_LENGTH = 100
    private const val MAX_CHANGELOG_LENGTH = 16_000

    private val slugRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val safeTagRegex = Regex("^[A-Za-z0-9._+-]{1,64}$")

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)
    private val releaseInfoAdapter = moshi.adapter(GitHubReleaseInfo::class.java)
    private val releaseListType = Types.newParameterizedType(
        List::class.java,
        GitHubReleaseDto::class.java,
    )
    private val releaseListAdapter = moshi.adapter<List<GitHubReleaseDto>>(releaseListType)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .build()

    fun buildNotificationEventKey(tagName: String): String {
        val cleanTag = tagName.trim().take(64).ifBlank { "unknown" }
        return "app_update_available:$cleanTag"
    }

    fun isSafeTag(tagName: String): Boolean {
        val trimmed = tagName.trim()
        return trimmed.isNotEmpty() && !trimmed.contains("..") && safeTagRegex.matches(trimmed)
    }

    fun isOfficialReleaseUrl(url: String?): Boolean {
        val uri = parseSafeHttpsUri(url) ?: return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        if (host != "github.com") return false
        val path = uri.rawPath.orEmpty()
        return path.startsWith("/$OFFICIAL_UPDATE_REPOSITORY/", ignoreCase = true) &&
            !path.contains("..")
    }

    fun isOfficialAssetUrl(url: String?): Boolean {
        val uri = parseSafeHttpsUri(url) ?: return false
        val host = uri.host?.lowercase(Locale.US) ?: return false
        if (host != "github.com") return false
        val path = uri.rawPath.orEmpty()
        return path.startsWith("/$OFFICIAL_UPDATE_REPOSITORY/releases/download/", ignoreCase = true) &&
            !path.contains("..") &&
            path.lowercase(Locale.US).endsWith(".apk")
    }

    fun isValidApkFileName(name: String?): Boolean {
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.length > 160) return false
        if (trimmed.contains('/') || trimmed.contains('\\') || trimmed.contains("..")) return false
        val lower = trimmed.lowercase(Locale.US)
        return lower.endsWith(".apk") && !lower.endsWith(".bin")
    }

    fun sanitizeApkFileName(rawName: String?, versionName: String): String {
        val fallbackVer = versionName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_").take(24).ifBlank { "latest" }
        val cleaned = rawName?.trim().orEmpty()
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "_")
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('.', '_')
        val withExt = when {
            cleaned.isBlank() -> "WooManager-v$fallbackVer.apk"
            cleaned.lowercase(Locale.US).endsWith(".apk") -> cleaned
            else -> cleaned.substringBeforeLast('.') + ".apk"
        }
        return if (withExt.length <= MAX_APK_FILENAME_LENGTH) {
            withExt
        } else {
            val stem = withExt.removeSuffix(".apk").take(MAX_APK_FILENAME_LENGTH - 4).trimEnd('.', '_')
            "${stem.ifBlank { "WooManager" }}.apk"
        }
    }

    private fun parseSafeHttpsUri(raw: String?): URI? {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.isEmpty() || cleaned.any { it.isISOControl() || it.isWhitespace() }) return null
        val uri = runCatching { URI(cleaned) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.userInfo != null) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.port != -1 && uri.port != 443) return null
        return uri
    }

    /**
     * Serializes a verified official release for persistent display when offline or when a
     * later check fails. Rejects non-official URLs before encoding.
     */
    fun encodeCachedRelease(release: GitHubReleaseInfo): String? {
        if (!release.isFromOfficialRepository) return null
        return runCatching { releaseInfoAdapter.toJson(release) }.getOrNull()
    }

    fun decodeCachedRelease(json: String): GitHubReleaseInfo? {
        if (json.isBlank()) return null
        val parsed = runCatching { releaseInfoAdapter.fromJson(json) }.getOrNull() ?: return null
        return if (parsed.isFromOfficialRepository && isSafeTag(parsed.tagName)) parsed else null
    }

    /**
     * Legacy slug normalizer kept for existing utility unit tests.
     * Production update checks ignore user input and strictly use [OFFICIAL_UPDATE_REPOSITORY].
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
            lower.contains("://") -> return null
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

    fun isPrereleaseTag(rawTag: String): Boolean {
        val cleaned = rawTag.trim().removePrefix("v").removePrefix("V")
        val hyphenPart = cleaned.substringAfter('-', missingDelimiterValue = "")
        return hyphenPart.isNotBlank()
    }

    /**
     * Compares two semantic version strings (e.g., "v1.0.31" vs "1.0.2").
     * Returns > 0 if [latest] is newer than [current], 0 if equal, < 0 if older.
     * Rejects non-numeric/empty tags safely without downgrading.
     */
    fun compareVersions(latest: String, current: String): Int {
        fun parseParts(raw: String): List<Int> {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
            if (cleaned.isBlank()) return listOf(0)
            val segments = cleaned.split('.')
            val parsed = segments.map { seg -> seg.trim().toIntOrNull() }
            if (parsed.any { it == null || it < 0 }) return listOf(0)
            return parsed.filterNotNull().ifEmpty { listOf(0) }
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

    private fun dtoToReleaseInfo(
        dto: GitHubReleaseDto,
        enforceOfficialSource: Boolean,
    ): GitHubReleaseInfo? {
        if (dto.draft == true || dto.prerelease == true) return null
        val tag = dto.tagName?.trim().orEmpty()
        if (!isSafeTag(tag) || isPrereleaseTag(tag)) return null

        val htmlUrl = dto.htmlUrl?.trim().orEmpty()
        val htmlAllowed = if (enforceOfficialSource) {
            isOfficialReleaseUrl(htmlUrl)
        } else {
            htmlUrl.startsWith("https://", ignoreCase = true)
        }
        if (!htmlAllowed) return null

        // Strictly accept only genuine HTTPS .apk assets matching this exact tag with positive size (never .bin, .zip, or non-official URLs).
        val apkAsset = dto.assets.orEmpty().firstOrNull { asset ->
            val url = asset.browserDownloadUrl.orEmpty().trim()
            val name = asset.name.orEmpty().trim()
            val reportedSize = asset.size
            val validSize = reportedSize == null || reportedSize > 0L
            val validUrl = if (enforceOfficialSource) {
                ReleaseIntegrity.isAssetUrlMatchingTag(url, tag)
            } else {
                url.startsWith("https://", ignoreCase = true)
            }
            validUrl && validSize && isValidApkFileName(name)
        }

        val safeVersion = tag.removePrefix("v").removePrefix("V")
        val sanitizedTitle = dto.name?.trim().orEmpty().take(160).ifBlank { "WooManager $tag" }
        val sanitizedChangelog = dto.body?.trim().orEmpty().take(MAX_CHANGELOG_LENGTH)

        return GitHubReleaseInfo(
            tagName = tag,
            versionName = safeVersion,
            title = sanitizedTitle,
            changelog = sanitizedChangelog,
            htmlUrl = htmlUrl,
            apkDownloadUrl = apkAsset?.browserDownloadUrl?.trim(),
            apkFileName = apkAsset?.name?.trim(),
            apkSizeBytes = (apkAsset?.size ?: 0L).coerceAtLeast(0L),
            publishedAt = dto.publishedAt?.trim().orEmpty().take(64),
        )
    }

    internal fun parseReleaseJson(json: String): GitHubReleaseInfo? {
        val dto = runCatching { releaseAdapter.fromJson(json) }.getOrNull() ?: return null
        return dtoToReleaseInfo(dto, enforceOfficialSource = false)
    }

    internal fun parseOfficialReleaseJson(json: String): GitHubReleaseInfo? {
        val dto = runCatching { releaseAdapter.fromJson(json) }.getOrNull() ?: return null
        return dtoToReleaseInfo(dto, enforceOfficialSource = true)
    }

    internal fun parseReleaseListBestApk(json: String): GitHubReleaseInfo? {
        val list = runCatching { releaseListAdapter.fromJson(json) }.getOrNull().orEmpty()
        val candidates = list.mapNotNull { dtoToReleaseInfo(it, enforceOfficialSource = false) }
        return selectBestCandidate(candidates)
    }

    internal fun parseOfficialReleaseListBestApk(json: String): GitHubReleaseInfo? {
        val list = runCatching { releaseListAdapter.fromJson(json) }.getOrNull().orEmpty()
        val candidates = list.mapNotNull { dtoToReleaseInfo(it, enforceOfficialSource = true) }
        return selectBestCandidate(candidates)
    }

    private fun selectBestCandidate(candidates: List<GitHubReleaseInfo>): GitHubReleaseInfo? {
        if (candidates.isEmpty()) return null
        val withApk = candidates.filter { it.hasApkAsset }
        return withApk.maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
            ?: candidates.maxWithOrNull { a, b -> compareVersions(a.tagName, b.tagName) }
    }

    fun shouldRunLaunchAutoCheck(
        autoCheckEnabled: Boolean,
        isOnline: Boolean,
        lastCheckAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!autoCheckEnabled || !isOnline) return false
        if (lastCheckAtMs <= 0L) return true
        return (nowMs - lastCheckAtMs) >= AUTO_CHECK_MIN_INTERVAL_MS
    }

    /**
     * Checks the fixed official repository [OFFICIAL_UPDATE_REPOSITORY] for stable updates.
     * Supports injecting [apiBaseUrl] and [client] exclusively for deterministic unit tests (MockWebServer).
     */
    suspend fun checkLatestRelease(
        currentVersion: String,
        apiBaseUrl: String = OFFICIAL_API_BASE_URL,
        client: OkHttpClient = httpClient,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanBase = apiBaseUrl.trimEnd('/')
        val latestUrl = "$cleanBase/repos/$OFFICIAL_UPDATE_REPOSITORY/releases/latest"
        val latestReq = Request.Builder()
            .url(latestUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "WooManager-Android/$currentVersion")
            .build()

        try {
            var candidate: GitHubReleaseInfo? = null
            var lastHttpCode = 0
            var hadMalformedResponse = false

            client.newCall(latestReq).execute().use { response ->
                lastHttpCode = response.code
                val remaining = response.header("X-RateLimit-Remaining")
                val retryAfter = response.header("Retry-After")
                if (ReleaseIntegrity.isRateLimitResponse(response.code, remaining, retryAfter)) {
                    return@withContext UpdateCheckResult.Error(
                        messageFa = "محدودیت موقت درخواست به گیت‌هاب (Rate Limit). لطفاً چند دقیقه دیگر دوباره تلاش کنید.",
                        messageEn = "GitHub API rate limit reached. Please retry later.",
                        kind = UpdateErrorKind.RATE_LIMITED,
                        httpCode = response.code,
                    )
                }
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val parsed = parseOfficialReleaseJson(body)
                    if (parsed != null) {
                        candidate = parsed
                    } else if (body.isNotBlank()) {
                        hadMalformedResponse = true
                    }
                }
            }

            // Fallback to /releases list if /releases/latest returned 404, was a draft/prerelease, or lacked a valid APK
            val currentCandidate = candidate
            if (currentCandidate == null || !currentCandidate.hasOfficialApkAsset) {
                val listReq = Request.Builder()
                    .url("$cleanBase/repos/$OFFICIAL_UPDATE_REPOSITORY/releases?per_page=10")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "WooManager-Android/$currentVersion")
                    .build()
                client.newCall(listReq).execute().use { response ->
                    val remaining = response.header("X-RateLimit-Remaining")
                    val retryAfter = response.header("Retry-After")
                    if (ReleaseIntegrity.isRateLimitResponse(response.code, remaining, retryAfter)) {
                        return@withContext UpdateCheckResult.Error(
                            messageFa = "محدودیت موقت درخواست به گیت‌هاب (Rate Limit). لطفاً چند دقیقه دیگر دوباره تلاش کنید.",
                            messageEn = "GitHub API rate limit reached. Please retry later.",
                            kind = UpdateErrorKind.RATE_LIMITED,
                            httpCode = response.code,
                        )
                    }
                    if (response.isSuccessful) {
                        val listBody = response.body?.string().orEmpty()
                        val best = parseOfficialReleaseListBestApk(listBody)
                        if (best != null) {
                            candidate = when {
                                currentCandidate == null -> best
                                best.hasOfficialApkAsset && compareVersions(best.tagName, currentCandidate.tagName) >= 0 -> best
                                !currentCandidate.hasOfficialApkAsset && best.hasOfficialApkAsset -> best
                                else -> currentCandidate
                            }
                        } else if (currentCandidate == null && listBody.isNotBlank()) {
                            hadMalformedResponse = true
                        }
                    } else if (lastHttpCode == 0) {
                        lastHttpCode = response.code
                    }
                }
            }

            val release = candidate ?: return@withContext when {
                lastHttpCode == 404 -> UpdateCheckResult.Error(
                    messageFa = "هنوز هیچ نسخه پایداری در مخزن رسمی WooManager منتشر نشده است.",
                    messageEn = "No published stable release was found in the official WooManager repository.",
                    kind = UpdateErrorKind.NO_RELEASE,
                    httpCode = 404,
                )
                hadMalformedResponse -> UpdateCheckResult.Error(
                    messageFa = "پاسخ دریافتی از گیت‌هاب نامعتبر یا فاقد نسخه پایدار رسمی بود.",
                    messageEn = "Invalid or non-official release response from GitHub.",
                    kind = UpdateErrorKind.PARSE,
                )
                else -> UpdateCheckResult.Error(
                    messageFa = "خطا در دریافت اطلاعات بروزرسانی از گیت‌هاب (کد $lastHttpCode).",
                    messageEn = "Failed to fetch release info from GitHub (HTTP $lastHttpCode).",
                    kind = UpdateErrorKind.HTTP,
                    httpCode = lastHttpCode.takeIf { it > 0 },
                )
            }

            if (!isNewerVersion(release.tagName, currentVersion)) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, release.tagName)
            }

            if (!release.hasOfficialApkAsset) {
                return@withContext UpdateCheckResult.Error(
                    messageFa = "نسخه جدید ${release.tagName} منتشر شده، اما هنوز فایل APK رسمی به آن ضمیمه نشده است.",
                    messageEn = "Release ${release.tagName} is published, but no official .apk asset is attached yet.",
                    kind = UpdateErrorKind.NO_APK_ASSET,
                    releaseWithoutApk = release,
                )
            }

            UpdateCheckResult.UpdateAvailable(release)
        } catch (_: IOException) {
            UpdateCheckResult.Error(
                messageFa = "خطا در اتصال به گیت‌هاب. اتصال اینترنت را بررسی کنید.",
                messageEn = "Network error while contacting GitHub.",
                kind = UpdateErrorKind.NETWORK,
            )
        } catch (t: Exception) {
            UpdateCheckResult.Error(
                messageFa = t.localizedMessage ?: "خطای غیرمنتظره در بررسی بروزرسانی.",
                messageEn = t.localizedMessage ?: "Unexpected update check error.",
                kind = UpdateErrorKind.PARSE,
            )
        }
    }
}
