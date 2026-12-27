package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isFavorite = 1 ORDER BY updatedAtMs DESC")
    fun observeFavoriteProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isAutosaved = 1 ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getLatestAutosavedProject(): ProjectEntity?

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("UPDATE projects SET title = :title, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renameProject(id: String, title: String, updatedAtMs: Long)

    @Query("UPDATE projects SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

@Dao
interface CustomFontDao {
    @Query("SELECT * FROM custom_fonts ORDER BY addedAtMs DESC")
    fun observeCustomFonts(): Flow<List<CustomFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFont(font: CustomFontEntity)

    @Query("DELETE FROM custom_fonts WHERE id = :id")
    suspend fun deleteFontById(id: String)
}

@Dao
interface UserTemplateDao {
    @Query("SELECT * FROM user_templates ORDER BY createdAtMs DESC")
    fun observeUserTemplates(): Flow<List<UserTemplateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: UserTemplateEntity)

    @Query("DELETE FROM user_templates WHERE id = :id")
    suspend fun deleteTemplateById(id: String)
}

@Dao
interface ExportHistoryDao {
    @Query("SELECT * FROM export_history ORDER BY exportedAtMs DESC")
    fun observeHistory(): Flow<List<ExportHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: ExportHistoryEntity)

    @Query("DELETE FROM export_history WHERE id = :id")
    suspend fun deleteRecordById(id: String)

    @Query("DELETE FROM export_history")
    suspend fun clearAll()
}
