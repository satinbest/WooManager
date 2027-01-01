package com.example.core.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

object ExternalActions {
    fun dialPhone(context: Context, phone: String): Boolean {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned"))
        return launchSafely(context, intent)
    }

    fun sendSms(context: Context, phone: String, body: String = ""): Boolean {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return false
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")).apply {
            if (body.isNotBlank()) putExtra("sms_body", body)
        }
        return launchSafely(context, intent)
    }

    fun sendEmail(context: Context, email: String, subject: String = "", body: String = ""): Boolean {
        val cleaned = email.trim()
        if (cleaned.isEmpty()) return false
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$cleaned")).apply {
            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
        }
        return launchSafely(context, intent)
    }

    fun openHttpsUrl(context: Context, url: String): Boolean {
        val cleaned = url.trim()
        if (!cleaned.startsWith("https://", ignoreCase = true)) return false
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleaned)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return launchSafely(context, intent)
    }

    enum class DownloadStatus {
        NONE,
        PENDING,
        RUNNING,
        PAUSED,
        SUCCESSFUL,
        FAILED,
    }

    data class DownloadProgressSnapshot(
        val downloadId: Long = -1L,
        val status: DownloadStatus = DownloadStatus.NONE,
        val bytesDownloaded: Long = 0L,
        val totalBytes: Long = -1L,
        val reason: Int = 0,
        val integrityError: Boolean = false,
        val localUri: String? = null,
    ) {
        val progressFraction: Float?
            get() = if (totalBytes > 0L && bytesDownloaded >= 0L) {
                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else null

        val isActive: Boolean
            get() = status == DownloadStatus.PENDING ||
                status == DownloadStatus.RUNNING ||
                status == DownloadStatus.PAUSED
    }

    /**
     * Resolves a raw DownloadManager row into a safe [DownloadProgressSnapshot].
     * Never reports [DownloadStatus.SUCCESSFUL] for zero-byte, partial, or missing-URI downloads.
     */
    internal fun resolveDownloadSnapshot(
        downloadId: Long,
        rawStatus: Int,
        bytesDownloaded: Long,
        totalBytes: Long,
        reason: Int,
        localUri: String? = null,
        hasLocalUriColumn: Boolean = false,
    ): DownloadProgressSnapshot {
        val safeDownloaded = bytesDownloaded.coerceAtLeast(0L)
        val mappedStatus = when (rawStatus) {
            android.app.DownloadManager.STATUS_PENDING -> DownloadStatus.PENDING
            android.app.DownloadManager.STATUS_RUNNING -> DownloadStatus.RUNNING
            android.app.DownloadManager.STATUS_PAUSED -> DownloadStatus.PAUSED
            android.app.DownloadManager.STATUS_SUCCESSFUL -> DownloadStatus.SUCCESSFUL
            android.app.DownloadManager.STATUS_FAILED -> DownloadStatus.FAILED
            else -> DownloadStatus.NONE
        }
        val cleanUri = localUri?.trim()?.takeIf { it.isNotEmpty() }
        val isIncompleteSuccess = mappedStatus == DownloadStatus.SUCCESSFUL && (
            safeDownloaded <= 0L ||
                totalBytes == 0L ||
                (totalBytes > 0L && safeDownloaded != totalBytes) ||
                (hasLocalUriColumn && cleanUri == null)
            )
        return if (isIncompleteSuccess) {
            DownloadProgressSnapshot(
                downloadId = downloadId,
                status = DownloadStatus.FAILED,
                bytesDownloaded = safeDownloaded,
                totalBytes = totalBytes,
                reason = reason,
                integrityError = true,
                localUri = cleanUri,
            )
        } else {
            DownloadProgressSnapshot(
                downloadId = downloadId,
                status = mappedStatus,
                bytesDownloaded = safeDownloaded,
                totalBytes = totalBytes,
                reason = reason,
                integrityError = false,
                localUri = cleanUri,
            )
        }
    }

    /**
     * Downloads an APK strictly from the official WooManager GitHub Releases URL over HTTPS
     * using Android's system DownloadManager with the real APK MIME type.
     *
     * Uses ZERO prohibited package-install permissions (`REQUEST_INSTALL_PACKAGES` is NOT declared).
     * Returns the enqueued DownloadManager ID (> 0), or -1L if rejected or enqueue failed.
     */
    fun downloadOfficialApkViaSystemManager(
        context: Context,
        url: String,
        fileName: String,
        versionName: String,
        title: String,
        description: String,
    ): Long {
        val cleanedUrl = url.trim()
        if (!com.example.core.network.GitHubUpdateChecker.isOfficialAssetUrl(cleanedUrl)) {
            return -1L
        }
        val safeApkName = com.example.core.network.GitHubUpdateChecker.sanitizeApkFileName(
            rawName = fileName,
            versionName = versionName,
        )
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val request = android.app.DownloadManager.Request(Uri.parse(cleanedUrl))
                .setTitle(title.ifBlank { safeApkName })
                .setDescription(description)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, safeApkName)
            } else {
                request.setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, safeApkName)
            }

            dm.enqueue(request)
        }.getOrDefault(-1L)
    }

    fun queryDownloadStatus(context: Context, downloadId: Long): DownloadProgressSnapshot {
        if (downloadId <= 0L) return DownloadProgressSnapshot()
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val query = android.app.DownloadManager.Query().setFilterById(downloadId)
            dm.query(query)?.use { cursor ->
                if (!cursor.moveToFirst()) return DownloadProgressSnapshot(downloadId = downloadId)
                val statusCol = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS)
                val downloadedCol = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalCol = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val reasonCol = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_REASON)
                val uriCol = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_LOCAL_URI)
                val rawStatus = if (statusCol >= 0) cursor.getInt(statusCol) else -1
                val bytesDownloaded = if (downloadedCol >= 0) cursor.getLong(downloadedCol) else 0L
                val totalBytes = if (totalCol >= 0) cursor.getLong(totalCol) else -1L
                val reason = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0
                val localUri = if (uriCol >= 0) cursor.getString(uriCol) else null
                resolveDownloadSnapshot(
                    downloadId = downloadId,
                    rawStatus = rawStatus,
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes,
                    reason = reason,
                    localUri = localUri,
                    hasLocalUriColumn = uriCol >= 0,
                )
            } ?: DownloadProgressSnapshot(downloadId = downloadId)
        }.getOrDefault(DownloadProgressSnapshot(downloadId = downloadId))
    }

    fun openDownloadsApp(context: Context): Boolean {
        val intent = Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS)
        return launchSafely(context, intent)
    }

    /**
     * Downloads a verified official HTTPS .apk asset using Android's system DownloadManager with the
     * explicit APK MIME type and .apk filename so the OS never renames it to .bin.
     * Uses zero prohibited package-install permissions and refuses non-official URLs.
     */
    fun downloadApkViaSystemManager(
        context: Context,
        url: String,
        fileName: String,
        title: String,
        description: String,
    ): Boolean {
        val cleanedUrl = url.trim()
        if (!com.example.core.network.GitHubUpdateChecker.isOfficialAssetUrl(cleanedUrl)) return false

        val safeApkName = com.example.core.network.GitHubUpdateChecker.sanitizeApkFileName(
            rawName = fileName,
            versionName = "update",
        )

        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val request = android.app.DownloadManager.Request(Uri.parse(cleanedUrl))
                .setTitle(title.ifBlank { safeApkName })
                .setDescription(description)
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, safeApkName)
            } else {
                request.setDestinationInExternalFilesDir(context, android.os.Environment.DIRECTORY_DOWNLOADS, safeApkName)
            }

            dm.enqueue(request) > 0L
        }.getOrDefault(false)
    }

    fun shareText(context: Context, text: String, title: String = ""): Boolean {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return launchSafely(context, Intent.createChooser(intent, title))
    }

    fun exportAndShareCsv(
        context: Context,
        fileName: String,
        csvContent: String,
        title: String,
    ): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val file = File(dir, safeName)
            // UTF-8 BOM for clean Persian rendering in Excel
            file.writeText("\uFEFF$csvContent", Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
            true
        }.getOrDefault(false)
    }

    fun sharePdf(
        context: Context,
        pdfFile: File,
        title: String,
    ): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
            true
        }.getOrDefault(false)
    }

    fun openPdf(
        context: Context,
        pdfFile: File,
    ): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                pdfFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun copyFileToUri(
        context: Context,
        sourceFile: File,
        targetUri: Uri,
    ): Boolean {
        return runCatching {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    fun printPdf(
        context: Context,
        pdfFile: File,
        jobName: String,
    ): Boolean {
        return runCatching {
            val printManager = context.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager
                ?: return false
            val adapter = object : android.print.PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: android.print.PrintAttributes?,
                    newAttributes: android.print.PrintAttributes?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: LayoutResultCallback?,
                    extras: android.os.Bundle?,
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onLayoutCancelled()
                        return
                    }
                    val info = android.print.PrintDocumentInfo.Builder(pdfFile.name)
                        .setContentType(android.print.PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .setPageCount(android.print.PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                        .build()
                    callback?.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out android.print.PageRange>?,
                    destination: android.os.ParcelFileDescriptor?,
                    cancellationSignal: android.os.CancellationSignal?,
                    callback: WriteResultCallback?,
                ) {
                    if (destination == null) {
                        callback?.onWriteFailed("Destination missing")
                        return
                    }
                    try {
                        pdfFile.inputStream().use { input ->
                            java.io.FileOutputStream(destination.fileDescriptor).use { out ->
                                input.copyTo(out)
                            }
                        }
                        callback?.onWriteFinished(arrayOf(android.print.PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback?.onWriteFailed(e.message)
                    }
                }
            }
            val attrs = android.print.PrintAttributes.Builder()
                .setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4)
                .build()
            printManager.print(jobName, adapter, attrs)
            true
        }.getOrDefault(false)
    }

    fun createCameraOutputUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun compressImageToJpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
        quality: Int = 82,
    ): ByteArray? {
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var sampleSize = 1
            val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (longest / sampleSize > maxDimension) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bitmap.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
