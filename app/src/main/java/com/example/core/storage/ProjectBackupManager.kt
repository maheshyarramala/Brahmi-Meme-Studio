package com.example.core.storage

import android.content.Context
import android.net.Uri
import com.example.data.local.AppDatabase
import com.example.data.local.CustomFontEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.UserTemplateEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupSummary(
    val projectsCount: Int,
    val templatesCount: Int,
    val fontsCount: Int,
    val mediaFilesCount: Int,
    val skippedLargeFilesCount: Int = 0
)

/**
 * Offline `.zip` backup and restore manager for Brahmi Meme Studio.
 * Exports Room projects, personal templates, custom font records, and ALL referenced local media
 * (including paths nested inside `documentJson`) without requiring internet or cloud accounts.
 */
object ProjectBackupManager {

    private const val MAX_JSON_BYTES = 20 * 1024 * 1024 // 20 MB cap for backup metadata JSON
    private const val MAX_MEDIA_BYTES = 100L * 1024L * 1024L // 100 MB safety cap per asset
    private const val MAX_TOTAL_EXTRACT_BYTES = 500L * 1024L * 1024L // 500 MB total extraction cap
    private const val ENTRY_DATA_JSON = "backup_data.json"
    private const val MEDIA_PREFIX = "media/"
    private const val COPY_BUFFER_SIZE = 16 * 1024

    private val MEDIA_PATH_KEYS = setOf(
        "baseImagePath",
        "imageUriOrPath",
        "imagePath",
        "backgroundImagePath",
        "mediaPath"
    )

    suspend fun exportBackupToUri(
        context: Context,
        targetUri: Uri,
        database: AppDatabase,
        projectIds: Set<String>? = null
    ): BackupSummary = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(targetUri)
            ?: error("Could not open backup destination")
        out.use { exportBackupToStream(context, it, database, projectIds) }
    }

    suspend fun importBackupFromUri(
        context: Context,
        sourceUri: Uri,
        database: AppDatabase
    ): BackupSummary = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(sourceUri)
            ?: error("Could not open backup archive")
        input.use { importBackupFromStream(context, it, database) }
    }

    suspend fun exportBackupToStream(
        context: Context,
        outputStream: OutputStream,
        database: AppDatabase,
        projectIds: Set<String>? = null
    ): BackupSummary = withContext(Dispatchers.IO) {
        val allProjects = database.projectDao().observeAllProjects().first()
        val projects = if (projectIds != null) allProjects.filter { it.id in projectIds } else allProjects
        val templates = if (projectIds != null) emptyList() else database.userTemplateDao().observeUserTemplates().first()
        val fonts = if (projectIds != null) emptyList() else database.customFontDao().observeCustomFonts().first()

        val entryFiles = linkedMapOf<String, File>()
        val pathToEntryName = linkedMapOf<String, String>()
        val skippedPaths = linkedSetOf<String>()

        fun collectIfLocal(path: String?) {
            if (path.isNullOrBlank() || path == "null" || path.startsWith("content://")) return
            if (pathToEntryName.containsKey(path)) return
            val f = File(path)
            if (!f.exists() || !f.isFile) return
            val len = f.length()
            if (len <= 0L) return
            if (len > MAX_MEDIA_BYTES) {
                skippedPaths.add(path)
                return
            }
            val safeName = sanitizeEntryName(f.name)
            if (safeName.isBlank()) return
            val canonical = runCatching { f.canonicalPath }.getOrDefault(f.absolutePath)
            val hash = shortPathHash(canonical)
            var uniqueKey = "${hash}_$safeName"
            var counter = 1
            while (entryFiles.containsKey(uniqueKey) && runCatching { entryFiles[uniqueKey]?.canonicalPath }.getOrNull() != canonical) {
                uniqueKey = "${hash}_${counter}_$safeName"
                counter++
            }
            entryFiles[uniqueKey] = f
            pathToEntryName[path] = uniqueKey
        }

        fun collectMediaFromJson(rawJson: String) {
            if (rawJson.isBlank()) return
            runCatching {
                val parsed = JSONObject(rawJson)
                walkJsonForMediaPaths(parsed) { collectIfLocal(it) }
            }
        }

        val projectsArr = JSONArray()
        projects.forEach { p ->
            collectIfLocal(p.thumbnailPath)
            collectMediaFromJson(p.documentJson)
            projectsArr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("type", p.type)
                put("canvasPresetId", p.canvasPresetId)
                put("widthPx", p.widthPx)
                put("heightPx", p.heightPx)
                put("durationMs", p.durationMs)
                put("thumbnailPath", p.thumbnailPath ?: JSONObject.NULL)
                put("isFavorite", p.isFavorite)
                put("isAutosaved", p.isAutosaved)
                put("schemaVersion", p.schemaVersion)
                put("documentJson", p.documentJson)
                put("createdAtMs", p.createdAtMs)
                put("updatedAtMs", p.updatedAtMs)
            })
        }

        val templatesArr = JSONArray()
        templates.forEach { t ->
            collectMediaFromJson(t.documentJson)
            templatesArr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("category", t.category)
                put("tagsCsv", t.tagsCsv)
                put("languageHint", t.languageHint)
                put("canvasPresetId", t.canvasPresetId)
                put("documentJson", t.documentJson)
                put("createdAtMs", t.createdAtMs)
            })
        }

        val fontsArr = JSONArray()
        fonts.forEach { f ->
            collectIfLocal(f.filePath)
            fontsArr.put(JSONObject().apply {
                put("id", f.id)
                put("displayName", f.displayName)
                put("filePath", f.filePath)
                put("category", f.category)
                put("supportsTelugu", f.supportsTelugu)
                put("supportsHindi", f.supportsHindi)
                put("addedAtMs", f.addedAtMs)
            })
        }

        val manifestJson = JSONObject()
        pathToEntryName.forEach { (origPath, entryName) ->
            manifestJson.put(origPath, entryName)
        }

        val root = JSONObject().apply {
            put("app", "Brahmi Meme Studio")
            put("formatVersion", 2)
            put("exportedAtMs", System.currentTimeMillis())
            put("mediaManifest", manifestJson)
            put("projects", projectsArr)
            put("userTemplates", templatesArr)
            put("customFonts", fontsArr)
        }

        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
            zip.putNextEntry(ZipEntry(ENTRY_DATA_JSON))
            zip.write(root.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            entryFiles.forEach { (entryKey, file) ->
                zip.putNextEntry(ZipEntry("$MEDIA_PREFIX$entryKey"))
                FileInputStream(file).use { fis -> fis.copyTo(zip) }
                zip.closeEntry()
            }
        }

        BackupSummary(
            projectsCount = projects.size,
            templatesCount = templates.size,
            fontsCount = fonts.size,
            mediaFilesCount = entryFiles.size,
            skippedLargeFilesCount = skippedPaths.size
        )
    }

    suspend fun importBackupFromStream(
        context: Context,
        inputStream: InputStream,
        database: AppDatabase
    ): BackupSummary = withContext(Dispatchers.IO) {
        val restoredMediaDir = File(context.filesDir, "restored_media").apply { mkdirs() }
        val canonicalMediaDir = restoredMediaDir.canonicalFile
        var jsonPayload: String? = null
        val restoredFilesByName = mutableMapOf<String, String>()
        var totalExtractedBytes = 0L

        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (!entry.isDirectory && isSafeEntryName(entryName)) {
                    when {
                        entryName == ENTRY_DATA_JSON -> {
                            val bytes = readLimitedBytes(zip, MAX_JSON_BYTES)
                            totalExtractedBytes += bytes.size
                            if (totalExtractedBytes > MAX_TOTAL_EXTRACT_BYTES) {
                                error("Backup archive exceeds maximum safe extraction size")
                            }
                            jsonPayload = bytes.toString(Charsets.UTF_8)
                        }
                        entryName.startsWith(MEDIA_PREFIX) -> {
                            val rawName = entryName.removePrefix(MEDIA_PREFIX)
                            val baseName = sanitizeEntryName(rawName)
                            if (baseName.isNotBlank()) {
                                val outFile = File(canonicalMediaDir, baseName).canonicalFile
                                if (outFile.path.startsWith(canonicalMediaDir.path + File.separator)) {
                                    val written = copyLimited(
                                        input = zip,
                                        outputFile = outFile,
                                        maxFileBytes = MAX_MEDIA_BYTES,
                                        remainingArchiveBytes = (MAX_TOTAL_EXTRACT_BYTES - totalExtractedBytes).coerceAtLeast(0L)
                                    )
                                    totalExtractedBytes += written
                                    restoredFilesByName[baseName] = outFile.absolutePath
                                }
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val payload = jsonPayload ?: error("Archive is missing $ENTRY_DATA_JSON")
        val root = JSONObject(payload)
        val manifestObj = root.optJSONObject("mediaManifest")

        fun resolveRestoredPath(origPath: String): String {
            if (origPath.isBlank() || origPath == "null" || origPath.startsWith("content://")) return origPath
            // 1. Exact v2 manifest mapping takes precedence so same-basename files map accurately
            val manifestEntry = manifestObj?.optString(origPath)?.takeIf { it.isNotBlank() }
            if (manifestEntry != null) {
                restoredFilesByName[sanitizeEntryName(manifestEntry)]?.let { return it }
            }
            // 2. If file already exists on this device (e.g., in-place restore), keep it
            if (File(origPath).exists()) return origPath
            // 3. Fallback for v1 backups without mediaManifest
            val fallbackName = sanitizeEntryName(File(origPath).name)
            return restoredFilesByName[fallbackName] ?: origPath
        }

        fun rewriteDocumentJson(rawJson: String): String {
            if (rawJson.isBlank()) return rawJson
            return runCatching {
                val parsed = JSONObject(rawJson)
                rewriteJsonMediaPaths(parsed) { resolveRestoredPath(it) }
                parsed.toString()
            }.getOrDefault(rawJson)
        }

        var projectsCount = 0
        val projectsArr = root.optJSONArray("projects")
        if (projectsArr != null) {
            for (i in 0 until projectsArr.length()) {
                val o = projectsArr.optJSONObject(i) ?: continue
                val origThumb = o.optString("thumbnailPath").takeIf { it.isNotBlank() && it != "null" }
                val mappedThumb = origThumb?.let { resolveRestoredPath(it) }
                val mappedDocJson = rewriteDocumentJson(o.optString("documentJson", "{}"))
                database.projectDao().upsertProject(
                    ProjectEntity(
                        id = o.optString("id"),
                        title = o.optString("title", "Restored Project"),
                        type = o.optString("type", "IMAGE"),
                        canvasPresetId = o.optString("canvasPresetId", "ig_square"),
                        widthPx = o.optInt("widthPx", 1080),
                        heightPx = o.optInt("heightPx", 1080),
                        durationMs = o.optLong("durationMs", 0L),
                        thumbnailPath = mappedThumb,
                        isFavorite = o.optBoolean("isFavorite", false),
                        isAutosaved = o.optBoolean("isAutosaved", false),
                        schemaVersion = o.optInt("schemaVersion", 1),
                        documentJson = mappedDocJson,
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                        updatedAtMs = o.optLong("updatedAtMs", System.currentTimeMillis())
                    )
                )
                projectsCount++
            }
        }

        var templatesCount = 0
        val templatesArr = root.optJSONArray("userTemplates")
        if (templatesArr != null) {
            for (i in 0 until templatesArr.length()) {
                val o = templatesArr.optJSONObject(i) ?: continue
                val mappedDocJson = rewriteDocumentJson(o.optString("documentJson", "{}"))
                database.userTemplateDao().upsertTemplate(
                    UserTemplateEntity(
                        id = o.optString("id"),
                        title = o.optString("title", "Restored Template"),
                        category = o.optString("category", "SOCIAL_MEDIA"),
                        tagsCsv = o.optString("tagsCsv", ""),
                        languageHint = o.optString("languageHint", "EN"),
                        canvasPresetId = o.optString("canvasPresetId", "ig_square"),
                        documentJson = mappedDocJson,
                        createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                    )
                )
                templatesCount++
            }
        }

        var fontsCount = 0
        val fontsArr = root.optJSONArray("customFonts")
        if (fontsArr != null) {
            for (i in 0 until fontsArr.length()) {
                val o = fontsArr.optJSONObject(i) ?: continue
                val origPath = o.optString("filePath", "")
                val mappedPath = resolveRestoredPath(origPath)
                database.customFontDao().upsertFont(
                    CustomFontEntity(
                        id = o.optString("id"),
                        displayName = o.optString("displayName", "Custom Font"),
                        filePath = mappedPath,
                        category = o.optString("category", "CUSTOM"),
                        supportsTelugu = o.optBoolean("supportsTelugu", false),
                        supportsHindi = o.optBoolean("supportsHindi", false),
                        addedAtMs = o.optLong("addedAtMs", System.currentTimeMillis())
                    )
                )
                fontsCount++
            }
        }

        BackupSummary(
            projectsCount = projectsCount,
            templatesCount = templatesCount,
            fontsCount = fontsCount,
            mediaFilesCount = restoredFilesByName.size
        )
    }

    private fun walkJsonForMediaPaths(node: Any?, onPath: (String) -> Unit) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = node.opt(key)
                    if (key in MEDIA_PATH_KEYS && value is String && value.isNotBlank() && value != "null") {
                        onPath(value)
                    } else if (value is JSONObject || value is JSONArray) {
                        walkJsonForMediaPaths(value, onPath)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    walkJsonForMediaPaths(node.opt(i), onPath)
                }
            }
        }
    }

    private fun rewriteJsonMediaPaths(node: Any?, mapper: (String) -> String) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys().asSequence().toList()
                for (key in keys) {
                    val value = node.opt(key)
                    if (key in MEDIA_PATH_KEYS && value is String && value.isNotBlank() && value != "null") {
                        val mapped = mapper(value)
                        if (mapped != value) node.put(key, mapped)
                    } else if (value is JSONObject || value is JSONArray) {
                        rewriteJsonMediaPaths(value, mapper)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    rewriteJsonMediaPaths(node.opt(i), mapper)
                }
            }
        }
    }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(COPY_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Backup metadata JSON exceeds safe size limit")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun copyLimited(
        input: InputStream,
        outputFile: File,
        maxFileBytes: Long,
        remainingArchiveBytes: Long
    ): Long {
        val limit = minOf(maxFileBytes, remainingArchiveBytes)
        val buf = ByteArray(COPY_BUFFER_SIZE)
        var total = 0L
        try {
            FileOutputStream(outputFile).use { out ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > limit) {
                        error("Backup media entry exceeds safe size limit")
                    }
                    out.write(buf, 0, read)
                }
            }
        } catch (e: Exception) {
            outputFile.delete()
            throw e
        }
        return total
    }

    private fun shortPathHash(input: String): String {
        val crc = CRC32().apply { update(input.toByteArray(Charsets.UTF_8)) }
        return java.lang.Long.toHexString(crc.value).padStart(8, '0')
    }

    internal fun isSafeEntryName(name: String): Boolean {
        if (name.isBlank() || name.startsWith("/") || name.startsWith("\\")) return false
        val normalized = name.replace('\\', '/')
        if (normalized.split('/').any { it == ".." }) return false
        return true
    }

    private fun sanitizeEntryName(name: String): String =
        File(name).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
}
