package com.vibeledger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_categories")
data class CustomCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val key: String,
    val type: TransactionType,
    val name: String,
    val iconKey: String,
    val colorArgb: Long,
    val createdAtMillis: Long = System.currentTimeMillis(),
)
