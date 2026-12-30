package com.example.core.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Handles all local app-private file storage, SAF URI copying,
 * camera capture temp files, MediaStore gallery saving, and FileProvider sharing.
 */
class MediaFileManager(private val context: Context) {

    val importsDir: File get() = File(context.filesDir, "imports").apply { mkdirs() }
    val fontsDir: File get() = File(context.filesDir, "custom_fonts").apply { mkdirs() }
    val exportsDir: File get() = File(context.filesDir, "exports").apply { mkdirs() }
    val thumbnailsDir: File get() = File(context.filesDir, "thumbnails").apply { mkdirs() }
    val builtInSfxDir: File get() = File(context.filesDir, "builtin_sfx").apply { mkdirs() }
    val restoredMediaDir: File get() = File(context.filesDir, "restored_media").apply { mkdirs() }
    val cutoutsDir: File get() = File(context.filesDir, "cutouts").apply { mkdirs() }
    val customStickersDir: File get() = File(context.filesDir, "custom_stickers").apply { mkdirs() }
    val watermarksDir: File get() = File(context.filesDir, "watermarks").apply { mkdirs() }
    val cameraDir: File get() = File(context.cacheDir, "camera").apply { mkdirs() }
    val shareCacheDir: File get() = File(context.cacheDir, "exports").apply { mkdirs() }

    private fun uniqueToken(): String = "${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"

    /** Copies any content URI picked via Photo Picker / SAF into app-private storage. */
    suspend fun copyUriToPrivateStorage(
        uri: Uri,
        targetDir: File = importsDir,
        defaultExtension: String = "bin"
    ): Pair<File, String> = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(uri) ?: "media_${uniqueToken()}.$defaultExtension"
        val safeBase = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val uniqueName = "${uniqueToken()}_$safeBase"
        val outFile = File(targetDir, uniqueName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("Unable to open selected file")
        outFile to displayName
    }

    /** Creates a temporary File + content URI for camera capture via TakePicture(). */
    fun createCameraCaptureUri(): Pair<File, Uri> {
        val file = File(cameraDir, "capture_${uniqueToken()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return file to uri
    }

    /** Saves a project thumbnail bitmap in app-private storage. */
    suspend fun saveThumbnail(projectId: String, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val outFile = File(thumbnailsDir, "${projectId}.jpg")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
        outFile.absolutePath
    }

    /** Creates a new output file in private exports directory with Brahmi Meme Studio prefix. */
    fun createExportFile(baseTitle: String, extension: String): File {
        val safe = baseTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "meme" }
        return File(exportsDir, "brahmi_${safe}_${uniqueToken()}.$extension")
    }

    /** Copies an exported file to the device Gallery (Pictures/BrahmiMemeStudio or Movies/BrahmiMemeStudio) via MediaStore. */
    suspend fun saveFileToGallery(
        sourceFile: File,
        mimeType: String,
        displayName: String
    ): String? = withContext(Dispatchers.IO) {
        val isVideo = mimeType.startsWith("video/")
        val collection = if (isVideo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val baseDir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$baseDir/BrahmiMemeStudio")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val insertedUri = resolver.insert(collection, values) ?: return@withContext null
        try {
            resolver.openOutputStream(insertedUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(insertedUri, done, null, null)
            }
            insertedUri.toString()
        } catch (_: Exception) {
            resolver.delete(insertedUri, null, null)
            null
        }
    }

    /** Creates an Android Share intent for an exported image or video file. */
    fun shareExportedFile(filePath: String, mimeType: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val shareable = if (file.absolutePath.startsWith(exportsDir.absolutePath)) {
            file
        } else {
            File(shareCacheDir, file.name).also { copy ->
                file.copyTo(copy, overwrite = true)
            }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareable
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share from Brahmi Meme Studio").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    data class StorageBreakdown(
        val exportsBytes: Long = 0L,
        val importsBytes: Long = 0L,
        val cutoutsBytes: Long = 0L,
        val thumbnailsBytes: Long = 0L,
        val otherBytes: Long = 0L
    ) {
        val totalBytes: Long get() = exportsBytes + importsBytes + cutoutsBytes + thumbnailsBytes + otherBytes
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun getStorageBreakdown(): StorageBreakdown = StorageBreakdown(
        exportsBytes = dirSize(exportsDir),
        importsBytes = dirSize(importsDir),
        cutoutsBytes = dirSize(cutoutsDir),
        thumbnailsBytes = dirSize(thumbnailsDir),
        otherBytes = dirSize(fontsDir) + dirSize(builtInSfxDir) + dirSize(restoredMediaDir) + dirSize(customStickersDir)
    )

    fun getAppStorageUsageBytes(): Long = getStorageBreakdown().totalBytes

    fun clearExports() {
        exportsDir.listFiles()?.forEach { it.delete() }
    }

    fun clearThumbnails() {
        thumbnailsDir.listFiles()?.forEach { it.delete() }
    }

    fun clearExportCache() {
        shareCacheDir.listFiles()?.forEach { it.delete() }
        cameraDir.listFiles()?.forEach { it.delete() }
        context.cacheDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.startsWith("silence_") && file.name.endsWith(".wav") ||
                    file.name.startsWith("overlay_gap_") && file.name.endsWith(".png") ||
                    file.name.startsWith("freeze_") && file.name.endsWith(".jpg") ||
                    file.name.startsWith("reverse_") ||
                    file.name.startsWith("chromakey_"))) {
                file.delete()
            }
        }
    }
}
