package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.data.db.SongEntity
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

data class ScanResult(
    val songs: List<SongEntity>,
    val scannedCount: Int,
    val skippedCount: Int,
)

class LocalMusicScanner(private val context: Context) {

    private val artworkDir: File by lazy {
        File(context.filesDir, "album_art").apply { mkdirs() }
    }

    suspend fun scanDeviceMediaStore(): ScanResult = withContext(Dispatchers.IO) {
        val found = mutableListOf<SongEntity>()
        var skipped = 0

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }

                while (cursor.moveToNext()) {
                    val durationMs = cursor.getLong(durationCol)
                    val displayName = cursor.getString(displayNameCol) ?: ""
                    val mimeType = cursor.getString(mimeCol) ?: "audio/mpeg"
                    val ext = FormatUtils.inferExtension(displayName, mimeType)

                    if (durationMs < 1500L || (ext !in FormatUtils.SUPPORTED_EXTENSIONS && !mimeType.startsWith("audio/"))) {
                        skipped++
                        continue
                    }

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val title = rawTitle.ifEmpty {
                        displayName.substringBeforeLast('.').ifEmpty { "Untitled Track" }
                    }
                    val artist = cursor.getString(artistCol).orEmpty()
                        .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Unknown Artist"
                    val album = cursor.getString(albumCol).orEmpty()
                        .takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Unknown Album"
                    val albumId = cursor.getLong(albumIdCol)
                    val sizeBytes = cursor.getLong(sizeCol)
                    val dateAddedSec = cursor.getLong(dateAddedCol)
                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                    val folderPath = normalizeFolderPath(rawPath, Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    val folderName = folderPath.trimEnd('/').substringAfterLast('/').ifEmpty { "Music" }

                    val artUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else {
                        null
                    }

                    val approxBitrate = if (durationMs > 0L && sizeBytes > 0L) {
                        ((sizeBytes * 8L * 1000L) / durationMs).toInt()
                    } else {
                        0
                    }

                    found.add(
                        SongEntity(
                            contentUri = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            durationMs = durationMs,
                            folderPath = folderPath,
                            folderName = folderName,
                            mimeType = mimeType,
                            fileExtension = ext,
                            bitrateBps = approxBitrate,
                            sizeBytes = sizeBytes,
                            dateAdded = if (dateAddedSec > 0L) dateAddedSec * 1000L else System.currentTimeMillis(),
                            artworkUri = artUri,
                            sourceType = SongEntity.SOURCE_MEDIA_STORE,
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext ScanResult(emptyList(), 0, 0)
        } catch (_: Exception) {
            return@withContext ScanResult(found, found.size, skipped)
        }

        ScanResult(found, found.size, skipped)
    }

    suspend fun importDocumentUris(uris: List<Uri>): ScanResult = withContext(Dispatchers.IO) {
        val imported = mutableListOf<SongEntity>()
        var skipped = 0

        for (uri in uris) {
            takePersistableReadPermission(uri)
            val entity = extractSongFromUri(uri, fallbackFolderName = "Imported")
            if (entity != null) {
                imported.add(entity)
            } else {
                skipped++
            }
        }

        ScanResult(imported, imported.size, skipped)
    }

    suspend fun importFolderTree(treeUri: Uri): ScanResult = withContext(Dispatchers.IO) {
        takePersistableReadPermission(treeUri)
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ScanResult(emptyList(), 0, 0)

        val folderName = rootDoc.name ?: "Imported Folder"
        val imported = mutableListOf<SongEntity>()
        var skipped = 0

        fun walk(doc: DocumentFile, currentFolderPath: String, currentFolderName: String, depth: Int) {
            if (depth > 8) return
            val children = try {
                doc.listFiles()
            } catch (_: Exception) {
                emptyArray()
            }
            for (child in children) {
                if (child.isDirectory) {
                    val subName = child.name ?: continue
                    walk(child, "$currentFolderPath/$subName", subName, depth + 1)
                } else if (child.isFile) {
                    val name = child.name.orEmpty()
                    val mime = child.type.orEmpty()
                    val ext = name.substringAfterLast('.', "").uppercase(Locale.US)
                    val isSupported = ext in FormatUtils.SUPPORTED_EXTENSIONS || mime.startsWith("audio/")
                    if (!isSupported) {
                        skipped++
                        continue
                    }
                    val song = extractSongFromUri(
                        uri = child.uri,
                        fallbackName = name,
                        fallbackMime = mime.ifEmpty { "audio/mpeg" },
                        fallbackSize = child.length(),
                        fallbackFolderPath = currentFolderPath,
                        fallbackFolderName = currentFolderName,
                    )
                    if (song != null) imported.add(song) else skipped++
                }
            }
        }

        walk(rootDoc, "saf://$folderName", folderName, 0)
        ScanResult(imported, imported.size, skipped)
    }

    private fun extractSongFromUri(
        uri: Uri,
        fallbackName: String? = null,
        fallbackMime: String? = null,
        fallbackSize: Long = 0L,
        fallbackFolderPath: String = "saf://Imported",
        fallbackFolderName: String = "Imported",
    ): SongEntity? {
        var displayName = fallbackName
        var sizeBytes = fallbackSize

        if (displayName.isNullOrBlank() || sizeBytes <= 0L) {
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && displayName.isNullOrBlank()) {
                            displayName = cursor.getString(nameIdx)
                        }
                        if (sizeIdx >= 0 && sizeBytes <= 0L) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {
                // ignore provider restrictions
            }
        }

        val mimeType = fallbackMime
            ?: try {
                context.contentResolver.getType(uri)
            } catch (_: Exception) {
                null
            }
            ?: "audio/mpeg"

        val ext = FormatUtils.inferExtension(displayName, mimeType)

        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var durationMs = 0L
        var bitrateBps = 0
        var sampleRateHz = 0
        var artworkUri: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotEmpty() }
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotEmpty() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.trim()?.takeIf { it.isNotEmpty() }
            album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotEmpty() }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            sampleRateHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull() ?: 0
            } else {
                0
            }

            val embeddedPic = retriever.embeddedPicture
            if (embeddedPic != null && embeddedPic.isNotEmpty()) {
                artworkUri = cacheArtworkBytes(uri.toString(), embeddedPic)
            }
        } catch (_: Exception) {
            // Fall back to filename metadata if retriever cannot inspect this format
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        val cleanName = displayName?.substringBeforeLast('.')?.trim().orEmpty()
        val finalTitle = title ?: cleanName.ifEmpty { "Track" }
        val finalArtist = artist ?: "Unknown Artist"
        val finalAlbum = album ?: "Unknown Album"
        val finalBitrate = if (bitrateBps > 0) {
            bitrateBps
        } else if (durationMs > 0L && sizeBytes > 0L) {
            ((sizeBytes * 8L * 1000L) / durationMs).toInt()
        } else {
            0
        }

        return SongEntity(
            contentUri = uri.toString(),
            title = finalTitle,
            artist = finalArtist,
            album = finalAlbum,
            durationMs = durationMs,
            folderPath = fallbackFolderPath,
            folderName = fallbackFolderName,
            mimeType = mimeType,
            fileExtension = ext,
            bitrateBps = finalBitrate,
            sampleRateHz = sampleRateHz,
            sizeBytes = sizeBytes,
            dateAdded = System.currentTimeMillis(),
            artworkUri = artworkUri,
            sourceType = SongEntity.SOURCE_SAF_IMPORT,
        )
    }

    private fun cacheArtworkBytes(uriKey: String, bytes: ByteArray): String? {
        return try {
            val hash = MessageDigest.getInstance("SHA-256")
                .digest(uriKey.toByteArray())
                .joinToString("") { "%02x".format(it) }
                .take(24)
            val file = File(artworkDir, "art_$hash.jpg")
            if (!file.exists()) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                var sampleSize = 1
                val maxDim = 640
                while (options.outWidth / sampleSize > maxDim || options.outHeight / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                    ?: return null
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bitmap.recycle()
            }
            Uri.fromFile(file).toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun takePersistableReadPermission(uri: Uri) {
        try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            // Some temporary providers do not support persistable permissions
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun normalizeFolderPath(rawPath: String, isRelative: Boolean): String {
        if (rawPath.isBlank()) return "Music/"
        return if (isRelative) {
            rawPath.trim().trimStart('/').ifEmpty { "Music/" }
        } else {
            val parent = File(rawPath).parent ?: return "Music/"
            parent
        }
    }
}
