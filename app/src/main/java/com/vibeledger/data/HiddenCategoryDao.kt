package com.vibeledger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HiddenCategoryDao {
    @Query("SELECT * FROM hidden_categories")
    fun observeAllHiddenCategories(): Flow<List<HiddenCategoryEntity>>

    @Query("SELECT * FROM hidden_categories")
    suspend fun getAllHiddenCategoriesSnapshot(): List<HiddenCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHiddenCategory(category: HiddenCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllHiddenCategories(categories: List<HiddenCategoryEntity>)

    @Query("DELETE FROM hidden_categories WHERE `key` = :key")
    suspend fun deleteHiddenCategoryByKey(key: String)

    @Query("DELETE FROM hidden_categories")
    suspend fun deleteAllHiddenCategories()
}
