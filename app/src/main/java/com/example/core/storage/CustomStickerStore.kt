package com.example.core.storage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Offline user sticker asset metadata stored alongside transparent PNG/WebP files.
 */
data class CustomStickerAsset(
    val id: String,
    val name: String,
    val filePath: String,
    val collection: String = "My Stickers",
    val isFavorite: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val fileSizeBytes: Long = 0L
)

/**
 * Dedicated offline Custom Sticker Asset Library backed by private app storage
 * (`filesDir/custom_stickers/` + `filesDir/custom_stickers_index.json`).
 * Preserves alpha transparency for PNG/WebP imports and works in both Image & Video studios.
 */
object CustomStickerStore {

    const val DEFAULT_COLLECTION = "My Stickers"

    fun stickerDir(filesDir: File): File = File(filesDir, "custom_stickers").apply { mkdirs() }
    fun indexFile(filesDir: File): File = File(filesDir, "custom_stickers_index.json")

    fun loadAll(filesDir: File): List<CustomStickerAsset> {
        val file = indexFile(filesDir)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("filePath")
                    if (path.isBlank() || !File(path).exists()) continue
                    add(
                        CustomStickerAsset(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            name = obj.optString("name", "Sticker").ifBlank { "Sticker" },
                            filePath = path,
                            collection = obj.optString("collection", DEFAULT_COLLECTION).ifBlank { DEFAULT_COLLECTION },
                            isFavorite = obj.optBoolean("isFavorite", false),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            widthPx = obj.optInt("widthPx", 0),
                            heightPx = obj.optInt("heightPx", 0),
                            fileSizeBytes = File(path).length()
                        )
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    private fun saveAll(filesDir: File, items: List<CustomStickerAsset>) {
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("filePath", s.filePath)
                    put("collection", s.collection)
                    put("isFavorite", s.isFavorite)
                    put("createdAtMs", s.createdAtMs)
                    put("widthPx", s.widthPx)
                    put("heightPx", s.heightPx)
                }
            )
        }
        val tmp = File(filesDir, "custom_stickers_index.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(indexFile(filesDir))
    }

    /**
     * Imports an existing local image file (PNG/WebP/JPG) into the sticker library,
     * preserving transparency and capping extreme dimensions at 1024px to save storage.
     */
    fun importFromFile(
        filesDir: File,
        sourceFile: File,
        name: String,
        collection: String = DEFAULT_COLLECTION,
        maxDimPx: Int = 1024
    ): CustomStickerAsset? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            val srcW = bounds.outWidth
            val srcH = bounds.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            val ext = sourceFile.extension.lowercase()
            val id = "cstk_${UUID.randomUUID().toString().take(8)}"
            val cleanCol = collection.trim().ifBlank { DEFAULT_COLLECTION }
            val cleanName = name.trim().ifBlank { "Sticker" }.take(36)

            val outFile: File
            val finalW: Int
            val finalH: Int
            if (ext == "webp" && maxOf(srcW, srcH) <= maxDimPx) {
                outFile = File(stickerDir(filesDir), "$id.webp")
                sourceFile.copyTo(outFile, overwrite = true)
                finalW = srcW
                finalH = srcH
            } else {
                var sample = 1
                while (maxOf(srcW / sample, srcH / sample) > maxDimPx * 2) sample *= 2
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, opts) ?: return@runCatching null
                val scale = minOf(1f, maxDimPx.toFloat() / maxOf(decoded.width, decoded.height).toFloat())
                val finalBmp = if (scale < 0.99f) {
                    Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * scale).toInt().coerceAtLeast(1),
                        (decoded.height * scale).toInt().coerceAtLeast(1),
                        true
                    ).also { if (it !== decoded) decoded.recycle() }
                } else decoded
                finalW = finalBmp.width
                finalH = finalBmp.height
                outFile = File(stickerDir(filesDir), "$id.png")
                FileOutputStream(outFile).use { stream ->
                    finalBmp.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                finalBmp.recycle()
            }

            val asset = CustomStickerAsset(
                id = id,
                name = cleanName,
                filePath = outFile.absolutePath,
                collection = cleanCol,
                isFavorite = false,
                createdAtMs = System.currentTimeMillis(),
                widthPx = finalW,
                heightPx = finalH,
                fileSizeBytes = outFile.length()
            )
            saveAll(filesDir, listOf(asset) + loadAll(filesDir))
            asset
        }.getOrNull()
    }

    /** Saves an in-memory transparent Bitmap (e.g. from Cutout Engine) directly as a reusable sticker. */
    fun importFromBitmap(
        filesDir: File,
        bitmap: Bitmap,
        name: String,
        collection: String = DEFAULT_COLLECTION
    ): CustomStickerAsset? {
        return runCatching {
            val id = "cstk_${UUID.randomUUID().toString().take(8)}"
            val outFile = File(stickerDir(filesDir), "$id.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            val asset = CustomStickerAsset(
                id = id,
                name = name.trim().ifBlank { "Cutout Sticker" }.take(36),
                filePath = outFile.absolutePath,
                collection = collection.trim().ifBlank { DEFAULT_COLLECTION },
                isFavorite = false,
                createdAtMs = System.currentTimeMillis(),
                widthPx = bitmap.width,
                heightPx = bitmap.height,
                fileSizeBytes = outFile.length()
            )
            saveAll(filesDir, listOf(asset) + loadAll(filesDir))
            asset
        }.getOrNull()
    }

    fun toggleFavorite(filesDir: File, id: String): List<CustomStickerAsset> {
        val updated = loadAll(filesDir).map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
        saveAll(filesDir, updated)
        return updated
    }

    fun rename(filesDir: File, id: String, newName: String): List<CustomStickerAsset> {
        val clean = newName.trim().take(36)
        if (clean.isEmpty()) return loadAll(filesDir)
        val updated = loadAll(filesDir).map { if (it.id == id) it.copy(name = clean) else it }
        saveAll(filesDir, updated)
        return updated
    }

    fun moveToCollection(filesDir: File, id: String, collection: String): List<CustomStickerAsset> {
        val clean = collection.trim().ifBlank { DEFAULT_COLLECTION }.take(28)
        val updated = loadAll(filesDir).map { if (it.id == id) it.copy(collection = clean) else it }
        saveAll(filesDir, updated)
        return updated
    }

    fun delete(filesDir: File, id: String): List<CustomStickerAsset> {
        val all = loadAll(filesDir)
        val target = all.find { it.id == id }
        if (target != null) {
            runCatching { File(target.filePath).delete() }
        }
        val remaining = all.filterNot { it.id == id }
        saveAll(filesDir, remaining)
        return remaining
    }

    fun collections(assets: List<CustomStickerAsset>): List<String> {
        val custom = assets.map { it.collection }.distinct().sorted()
        return listOf("All", "Favorites") + custom
    }

    fun filter(
        assets: List<CustomStickerAsset>,
        query: String,
        collection: String
    ): List<CustomStickerAsset> {
        val q = query.trim().lowercase()
        return assets.filter { item ->
            val colOk = when (collection) {
                "All", "" -> true
                "Favorites" -> item.isFavorite
                else -> item.collection.equals(collection, ignoreCase = true)
            }
            val qOk = q.isEmpty() || item.name.lowercase().contains(q) || item.collection.lowercase().contains(q)
            colOk && qOk
        }
    }

    fun totalStorageBytes(filesDir: File): Long =
        stickerDir(filesDir).listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
}
