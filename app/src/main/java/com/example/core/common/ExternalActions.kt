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
