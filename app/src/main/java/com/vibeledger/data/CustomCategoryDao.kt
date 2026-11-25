package com.vibeledger.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomCategoryDao {
    @Query("SELECT * FROM custom_categories ORDER BY createdAtMillis ASC, id ASC")
    fun observeAllCustomCategories(): Flow<List<CustomCategoryEntity>>

    @Query("SELECT * FROM custom_categories ORDER BY createdAtMillis ASC, id ASC")
    suspend fun getAllCustomCategoriesSnapshot(): List<CustomCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomCategory(category: CustomCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCustomCategories(categories: List<CustomCategoryEntity>)

    @Query("UPDATE custom_categories SET name = :newName WHERE id = :id")
    suspend fun renameCustomCategory(id: Long, newName: String)

    @Delete
    suspend fun deleteCustomCategory(category: CustomCategoryEntity)

    @Query("DELETE FROM custom_categories")
    suspend fun deleteAllCustomCategories()
}
