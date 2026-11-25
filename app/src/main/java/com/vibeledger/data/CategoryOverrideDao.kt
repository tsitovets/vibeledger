package com.vibeledger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryOverrideDao {
    @Query("SELECT * FROM category_overrides")
    fun observeAllOverrides(): Flow<List<CategoryOverrideEntity>>

    @Query("SELECT * FROM category_overrides")
    suspend fun getAllOverridesSnapshot(): List<CategoryOverrideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOverride(overrideEntity: CategoryOverrideEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllOverrides(overrides: List<CategoryOverrideEntity>)

    @Query("DELETE FROM category_overrides WHERE `key` = :key")
    suspend fun deleteOverrideByKey(key: String)

    @Query("DELETE FROM category_overrides")
    suspend fun deleteAllOverrides()
}
