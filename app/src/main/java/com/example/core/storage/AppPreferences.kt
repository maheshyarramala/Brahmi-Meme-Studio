package com.example.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.memeStudioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meme_studio_preferences"
)

enum class ThemeMode(val label: String) {
    DARK("Studio Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val autosaveEnabled: Boolean = true,
    val showSafeAreaByDefault: Boolean = false,
    val defaultImageFormat: String = "PNG",
    val defaultImageQuality: Int = 92,
    val defaultVideoResolution: String = "FHD_1080P",
    val defaultVideoFps: Int = 30,
    val saveExportsToGallery: Boolean = true,
    val favoriteTemplateIds: Set<String> = emptySet(),
    val recentTemplateIds: List<String> = emptyList(),
    val favoriteFontIds: Set<String> = setOf("anton", "noto_sans_telugu", "noto_sans_devanagari"),
    val recentFontIds: List<String> = listOf("anton", "bebas_neue", "oswald"),
    val preferredPreviewScript: String = "ENGLISH",
    val creatorHandle: String = "",
    val lastAutosaveProjectId: String? = null,
    val projectTags: Map<String, Set<String>> = emptyMap()
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val SAFE_AREA = booleanPreferencesKey("safe_area_default")
        val IMG_FORMAT = stringPreferencesKey("default_img_format")
        val IMG_QUALITY = intPreferencesKey("default_img_quality")
        val VID_RES = stringPreferencesKey("default_vid_res")
        val VID_FPS = intPreferencesKey("default_vid_fps")
        val SAVE_GALLERY = booleanPreferencesKey("save_to_gallery")
        val FAV_TEMPLATES = stringSetPreferencesKey("favorite_template_ids")
        val RECENT_TEMPLATES = stringPreferencesKey("recent_template_ids_csv")
        val FAV_FONTS = stringSetPreferencesKey("favorite_font_ids")
        val RECENT_FONTS = stringPreferencesKey("recent_font_ids_csv")
        val PREVIEW_SCRIPT = stringPreferencesKey("preferred_preview_script")
        val CREATOR_HANDLE = stringPreferencesKey("creator_handle")
        val LAST_AUTOSAVE = stringPreferencesKey("last_autosave_project_id")
        val PROJECT_TAGS_JSON = stringPreferencesKey("project_tags_json")
    }

    val settingsFlow: Flow<UserSettings> = context.memeStudioDataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val themeMode = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.DARK)
        val recentCsv = prefs[Keys.RECENT_FONTS] ?: "anton,bebas_neue,oswald"
        val tagsMap = runCatching {
            val raw = prefs[Keys.PROJECT_TAGS_JSON] ?: "{}"
            val obj = org.json.JSONObject(raw)
            buildMap<String, Set<String>> {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = obj.optJSONArray(k) ?: continue
                    val set = buildSet {
                        for (i in 0 until arr.length()) {
                            val t = arr.optString(i).trim()
                            if (t.isNotEmpty()) add(t)
                        }
                    }
                    if (set.isNotEmpty()) put(k, set)
                }
            }
        }.getOrDefault(emptyMap())
        UserSettings(
            themeMode = themeMode,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            showSafeAreaByDefault = prefs[Keys.SAFE_AREA] ?: false,
            defaultImageFormat = prefs[Keys.IMG_FORMAT] ?: "PNG",
            defaultImageQuality = prefs[Keys.IMG_QUALITY] ?: 92,
            defaultVideoResolution = prefs[Keys.VID_RES] ?: "FHD_1080P",
            defaultVideoFps = prefs[Keys.VID_FPS] ?: 30,
            saveExportsToGallery = prefs[Keys.SAVE_GALLERY] ?: true,
            favoriteTemplateIds = prefs[Keys.FAV_TEMPLATES] ?: emptySet(),
            recentTemplateIds = (prefs[Keys.RECENT_TEMPLATES] ?: "").split(",").filter { it.isNotBlank() },
            favoriteFontIds = prefs[Keys.FAV_FONTS]
                ?: setOf("anton", "noto_sans_telugu", "noto_sans_devanagari"),
            recentFontIds = recentCsv.split(",").filter { it.isNotBlank() },
            preferredPreviewScript = prefs[Keys.PREVIEW_SCRIPT] ?: "ENGLISH",
            creatorHandle = prefs[Keys.CREATOR_HANDLE] ?: "",
            lastAutosaveProjectId = prefs[Keys.LAST_AUTOSAVE],
            projectTags = tagsMap
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.memeStudioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAutosaveEnabled(enabled: Boolean) {
        context.memeStudioDataStore.edit { it[Keys.AUTOSAVE] = enabled }
    }

    suspend fun setShowSafeAreaByDefault(enabled: Boolean) {
        context.memeStudioDataStore.edit { it[Keys.SAFE_AREA] = enabled }
    }

    suspend fun setDefaultImageFormat(format: String) {
        context.memeStudioDataStore.edit { it[Keys.IMG_FORMAT] = format }
    }

    suspend fun setDefaultImageQuality(quality: Int) {
        context.memeStudioDataStore.edit { it[Keys.IMG_QUALITY] = quality.coerceIn(10, 100) }
    }

    suspend fun setDefaultVideoResolution(res: String) {
        context.memeStudioDataStore.edit { it[Keys.VID_RES] = res }
    }

    suspend fun setDefaultVideoFps(fps: Int) {
        context.memeStudioDataStore.edit { it[Keys.VID_FPS] = fps }
    }

    suspend fun setSaveExportsToGallery(enabled: Boolean) {
        context.memeStudioDataStore.edit { it[Keys.SAVE_GALLERY] = enabled }
    }

    suspend fun toggleFavoriteTemplate(templateId: String) {
        context.memeStudioDataStore.edit { prefs ->
            val current = prefs[Keys.FAV_TEMPLATES]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(templateId)) current.remove(templateId)
            prefs[Keys.FAV_TEMPLATES] = current
        }
    }

    suspend fun recordRecentTemplate(templateId: String) {
        context.memeStudioDataStore.edit { prefs ->
            val existing = (prefs[Keys.RECENT_TEMPLATES] ?: "")
                .split(",")
                .filter { it.isNotBlank() && it != templateId }
            val updated = (listOf(templateId) + existing).take(16)
            prefs[Keys.RECENT_TEMPLATES] = updated.joinToString(",")
        }
    }

    suspend fun toggleFavoriteFont(fontId: String) {
        context.memeStudioDataStore.edit { prefs ->
            val current = prefs[Keys.FAV_FONTS]?.toMutableSet()
                ?: mutableSetOf("anton", "noto_sans_telugu", "noto_sans_devanagari")
            if (!current.add(fontId)) current.remove(fontId)
            prefs[Keys.FAV_FONTS] = current
        }
    }

    suspend fun recordRecentFont(fontId: String) {
        context.memeStudioDataStore.edit { prefs ->
            val existing = (prefs[Keys.RECENT_FONTS] ?: "")
                .split(",")
                .filter { it.isNotBlank() && it != fontId }
            val updated = (listOf(fontId) + existing).take(10)
            prefs[Keys.RECENT_FONTS] = updated.joinToString(",")
        }
    }

    suspend fun setPreferredPreviewScript(script: String) {
        context.memeStudioDataStore.edit { it[Keys.PREVIEW_SCRIPT] = script }
    }

    suspend fun setCreatorHandle(handle: String) {
        context.memeStudioDataStore.edit { it[Keys.CREATOR_HANDLE] = handle.trim().take(36) }
    }

    suspend fun setLastAutosaveProjectId(projectId: String?) {
        context.memeStudioDataStore.edit { prefs ->
            if (projectId == null) prefs.remove(Keys.LAST_AUTOSAVE)
            else prefs[Keys.LAST_AUTOSAVE] = projectId
        }
    }

    suspend fun setProjectTags(projectId: String, tags: Set<String>) {
        context.memeStudioDataStore.edit { prefs ->
            val obj = runCatching { org.json.JSONObject(prefs[Keys.PROJECT_TAGS_JSON] ?: "{}") }
                .getOrDefault(org.json.JSONObject())
            val cleaned = tags.map { it.trim().take(20) }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
            if (cleaned.isEmpty()) {
                obj.remove(projectId)
            } else {
                obj.put(projectId, org.json.JSONArray(cleaned))
            }
            prefs[Keys.PROJECT_TAGS_JSON] = obj.toString()
        }
    }

    suspend fun removeProjectTags(projectIds: Set<String>) {
        if (projectIds.isEmpty()) return
        context.memeStudioDataStore.edit { prefs ->
            val obj = runCatching { org.json.JSONObject(prefs[Keys.PROJECT_TAGS_JSON] ?: "{}") }
                .getOrDefault(org.json.JSONObject())
            projectIds.forEach { obj.remove(it) }
            prefs[Keys.PROJECT_TAGS_JSON] = obj.toString()
        }
    }
}
