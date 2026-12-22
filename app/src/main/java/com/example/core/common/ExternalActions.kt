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

    /**
     * Downloads a verified HTTPS .apk asset using Android's system DownloadManager with the
     * explicit APK MIME type and .apk filename so the OS never renames it to .bin.
     * Uses zero prohibited package-install permissions.
     */
    fun downloadApkViaSystemManager(
        context: Context,
        url: String,
        fileName: String,
        title: String,
        description: String,
    ): Boolean {
        val cleanedUrl = url.trim()
        if (!cleanedUrl.startsWith("https://", ignoreCase = true)) return false

        val safeBase = fileName.trim().replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safeApkName = when {
            safeBase.isBlank() -> "WooManager-update.apk"
            safeBase.lowercase().endsWith(".apk") -> safeBase
            else -> safeBase.substringBeforeLast('.') + ".apk"
        }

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
            true
        }.getOrElse {
            openHttpsUrl(context, cleanedUrl)
        }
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
