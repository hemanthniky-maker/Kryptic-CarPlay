package com.example.util

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.util.Size
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class LocalVideoItem(
    val uri: Uri,
    val title: String,
    val fileName: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val dateAddedSec: Long,
    val savedPositionMs: Long = 0L,
    val savedSubtitleUri: String? = null,
    val lastPlayedAt: Long = 0L
) {
    val uriString: String get() = uri.toString()

    val formatLabel: String
        get() {
            val ext = fileName.substringAfterLast('.', "").uppercase(Locale.US)
            if (ext.isNotBlank() && ext.length <= 5) return ext
            return when {
                mimeType.contains("matroska", ignoreCase = true) -> "MKV"
                mimeType.contains("webm", ignoreCase = true) -> "WEBM"
                mimeType.contains("quicktime", ignoreCase = true) -> "MOV"
                mimeType.contains("mp4", ignoreCase = true) -> "MP4"
                else -> "VIDEO"
            }
        }

    val resolutionLabel: String?
        get() {
            val maxDim = maxOf(width, height)
            val minDim = minOf(width, height)
            return when {
                maxDim >= 3800 || minDim >= 2000 -> "4K"
                maxDim >= 2500 || minDim >= 1400 -> "2K"
                maxDim >= 1880 || minDim >= 1040 -> "1080p"
                maxDim >= 1240 || minDim >= 700 -> "720p"
                maxDim > 0 -> "SD"
                else -> null
            }
        }

    val progressFraction: Float
        get() {
            if (durationMs <= 0L || savedPositionMs <= 2_000L) return 0f
            return (savedPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }

    val hasResumePoint: Boolean
        get() = savedPositionMs > 3_000L && (durationMs <= 0L || savedPositionMs < durationMs - 10_000L)
}

object LocalVideoScanner {

    private val thumbnailCache = object : LruCache<String, Bitmap>(48) {}

    fun hasVideoScanPermission(context: Context): Boolean {
        val permission = requiredVideoPermission()
        return context.checkSelfPermission(permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    fun requiredVideoPermission(): String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        android.Manifest.permission.READ_MEDIA_VIDEO
    } else {
        android.Manifest.permission.READ_EXTERNAL_STORAGE
    }

    suspend fun scanDeviceVideos(context: Context): List<LocalVideoItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<LocalVideoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val displayName = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "Video $id"
                    val rawTitle = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val folder = cursor.getString(bucketCol)?.takeIf { it.isNotBlank() } ?: "Internal"
                    val duration = cursor.getLong(durCol).coerceAtLeast(0L)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val width = cursor.getInt(widthCol).coerceAtLeast(0)
                    val height = cursor.getInt(heightCol).coerceAtLeast(0)
                    val mime = cursor.getString(mimeCol) ?: "video/*"
                    val dateAdded = cursor.getLong(dateCol).coerceAtLeast(0L)

                    results.add(
                        LocalVideoItem(
                            uri = contentUri,
                            title = rawTitle,
                            fileName = displayName,
                            folderName = folder,
                            durationMs = duration,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            mimeType = mime,
                            dateAddedSec = dateAdded
                        )
                    )
                }
            }
        }
        results
    }

    suspend fun buildItemFromDocumentUri(context: Context, uri: Uri): LocalVideoItem = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
        val mime = context.contentResolver.getType(uri) ?: guessVideoMimeFromName(displayName)
        val title = displayName.substringBeforeLast('.').ifBlank { displayName }
        LocalVideoItem(
            uri = uri,
            title = title,
            fileName = displayName,
            folderName = "Picked",
            durationMs = 0L,
            sizeBytes = sizeBytes,
            width = 0,
            height = 0,
            mimeType = mime,
            dateAddedSec = System.currentTimeMillis() / 1000L
        )
    }

    suspend fun loadThumbnail(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val key = uri.toString()
        thumbnailCache.get(key)?.let { return@withContext it }
        val bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(uri, Size(420, 236), null)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    retriever.release()
                }
            }
        }.getOrNull()
        if (bitmap != null) {
            thumbnailCache.put(key, bitmap)
        }
        bitmap
    }

    fun canReadUri(context: Context, uri: Uri): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.read()
                true
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Attempts to auto-discover a readable sibling subtitle file (.srt, .ass, .ssa, .vtt) with the same base name
     * inside MediaStore.Files when available on the device. Skips URIs denied by scoped storage.
     */
    suspend fun findMatchingSidecarSubtitle(context: Context, videoFileName: String): Uri? =
        withContext(Dispatchers.IO) {
            val baseName = videoFileName.substringBeforeLast('.').trim()
            if (baseName.isBlank()) return@withContext null
            val candidateNames = listOf(
                "$baseName.srt",
                "$baseName.ass",
                "$baseName.ssa",
                "$baseName.vtt"
            )
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME)
            val placeholders = candidateNames.joinToString(",") { "?" }
            val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} IN ($placeholders)"
            runCatching {
                context.contentResolver.query(
                    collection,
                    projection,
                    selection,
                    candidateNames.toTypedArray(),
                    null
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    while (cursor.moveToNext()) {
                        val candidate = ContentUris.withAppendedId(collection, cursor.getLong(idIdx))
                        if (canReadUri(context, candidate)) {
                            return@withContext candidate
                        }
                    }
                }
            }
            null
        }

    fun resolveSubtitleMimeType(context: Context, uri: Uri): String {
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()

        val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "ass", "ssa" -> MimeTypes.TEXT_SSA
            "vtt" -> MimeTypes.TEXT_VTT
            "ttml", "xml" -> MimeTypes.APPLICATION_TTML
            else -> {
                val reported = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
                when {
                    reported.contains("subrip") || reported.contains("srt") -> MimeTypes.APPLICATION_SUBRIP
                    reported.contains("ssa") || reported.contains("ass") -> MimeTypes.TEXT_SSA
                    reported.contains("vtt") -> MimeTypes.TEXT_VTT
                    else -> MimeTypes.APPLICATION_SUBRIP
                }
            }
        }
    }

    private fun guessVideoMimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "m4v", "mp4" -> "video/mp4"
            "ts" -> "video/mp2t"
            else -> "video/*"
        }
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "--:--"
        val totalSec = durationMs / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.US, "%02d:%02d", m, s)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.0f MB", bytes / mb)
            else -> String.format(Locale.US, "%.0f KB", bytes / kb)
        }
    }
}
