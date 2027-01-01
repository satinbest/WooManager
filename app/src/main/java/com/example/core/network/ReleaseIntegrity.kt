package com.example.core.network

import java.net.URI
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure Kotlin release, package metadata, signing-certificate fingerprint, and updater integrity helpers.
 *
 * Security notes:
 * - Contains NO private keys, keystores, passwords, or secrets.
 * - All fingerprint comparisons are fail-closed (blank/malformed inputs always return false)
 *   and use constant-time byte equality via [MessageDigest.isEqual].
 * - These helpers validate metadata and fingerprints; cryptographic APK signature verification
 *   for published artifacts is executed by `apksigner` inside `scripts/verify_release_apk.sh`.
 */
object ReleaseIntegrity {
    const val EXPECTED_APPLICATION_ID = "com.aistudio.woomanager.xkrvqp"
    const val SHA256_HEX_LENGTH = 64

    private val strictSemverRegex = Regex("^(\\d+)\\.(\\d+)\\.(\\d+)$")
    private val hexOnlyRegex = Regex("^[0-9A-F]{64}$")

    /**
     * Normalizes a SHA-256 certificate fingerprint (with or without colons, dashes, or whitespace)
     * into an uppercase 64-character hex string. Returns null if malformed or wrong length.
     */
    fun normalizeCertFingerprint(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw
            .replace(":", "")
            .replace("-", "")
            .replace(" ", "")
            .replace("\t", "")
            .replace("\n", "")
            .replace("\r", "")
            .uppercase(Locale.US)
        return if (hexOnlyRegex.matches(cleaned)) cleaned else null
    }

    /**
     * Constant-time, fail-closed comparison of two SHA-256 certificate fingerprints.
     * Returns false if either input is null, blank, malformed, or does not match.
     */
    fun matchesExpectedCertFingerprint(actual: String?, expected: String?): Boolean {
        val normActual = normalizeCertFingerprint(actual) ?: return false
        val normExpected = normalizeCertFingerprint(expected) ?: return false
        return MessageDigest.isEqual(
            normActual.toByteArray(Charsets.US_ASCII),
            normExpected.toByteArray(Charsets.US_ASCII),
        )
    }

    /**
     * Validates a strict `MAJOR.MINOR.PATCH` release version (no leading `v`, no prerelease suffix).
     */
    fun isValidReleaseVersion(versionName: String?): Boolean {
        val trimmed = versionName?.trim().orEmpty()
        return strictSemverRegex.matches(trimmed)
    }

    /**
     * Confirms a GitHub release tag matches the APK `versionName` exactly (either `v<version>` or `<version>`).
     * Rejects mismatched tags, whitespace, path characters, or prerelease suffixes.
     */
    fun doesTagMatchVersion(tagName: String?, versionName: String?): Boolean {
        val tag = tagName?.trim().orEmpty()
        val version = versionName?.trim().orEmpty()
        if (!isValidReleaseVersion(version)) return false
        return tag == "v$version" || tag == version
    }

    /**
     * Ensures monotonic `versionCode` upgrade (strictly greater than previous/installed code).
     */
    fun isVersionCodeUpgrade(candidateVersionCode: Int, previousVersionCode: Int): Boolean {
        if (candidateVersionCode <= 0) return false
        if (previousVersionCode < 0) return false
        return candidateVersionCode > previousVersionCode
    }

    /**
     * Verifies that an official APK download URL belongs specifically to the given release [tagName]:
     * `https://github.com/satinbest/WooManager/releases/download/<tagName>/<file>.apk`
     */
    fun isAssetUrlMatchingTag(assetUrl: String?, tagName: String?): Boolean {
        val tag = tagName?.trim().orEmpty()
        if (tag.isEmpty() || !GitHubUpdateChecker.isSafeTag(tag)) return false
        if (!GitHubUpdateChecker.isOfficialAssetUrl(assetUrl)) return false
        val uri = runCatching { URI(assetUrl!!.trim()) }.getOrNull() ?: return false
        val rawPath = uri.rawPath.orEmpty()
        val expectedPrefix = "/${GitHubUpdateChecker.OFFICIAL_UPDATE_REPOSITORY}/releases/download/$tag/"
        if (!rawPath.startsWith(expectedPrefix, ignoreCase = true)) return false
        val remainder = rawPath.substring(expectedPrefix.length)
        // Must be a direct filename inside the release tag (no nested subpaths).
        return remainder.isNotEmpty() && !remainder.contains('/') && !remainder.contains("..") &&
            remainder.lowercase(Locale.US).endsWith(".apk")
    }

    /**
     * Consistent rate-limit classifier for both `/releases/latest` and `/releases` endpoints.
     * - HTTP 429 is always rate-limited.
     * - HTTP 403 is rate-limited when `X-RateLimit-Remaining == "0"` or `Retry-After` is present.
     */
    fun isRateLimitResponse(
        httpCode: Int,
        rateLimitRemaining: String?,
        retryAfterHeader: String? = null,
    ): Boolean {
        if (httpCode == 429) return true
        if (httpCode != 403) return false
        val remaining = rateLimitRemaining?.trim()
        val retryAfter = retryAfterHeader?.trim()
        return remaining == "0" || !retryAfter.isNullOrEmpty()
    }

    /**
     * Extracts the release-notes body matching `## <versionName>` or `## v<versionName>` from CHANGELOG.md.
     * Returns null if missing or empty.
     */
    fun extractChangelogSection(changelogMarkdown: String, versionName: String): String? {
        val version = versionName.trim().removePrefix("v").removePrefix("V")
        if (!isValidReleaseVersion(version)) return null
        val sections = changelogMarkdown.split(Regex("(?m)^(?=##\\s+)"))
        val headerPattern = Regex("^##\\s+v?${Regex.escape(version)}(?:\\s|$|\\()")
        val matched = sections.firstOrNull { sec ->
            headerPattern.containsMatchIn(sec.trimStart())
        } ?: return null
        val body = matched.lines().drop(1).joinToString("\n").trim()
        return body.takeIf { it.isNotEmpty() }
    }
}
