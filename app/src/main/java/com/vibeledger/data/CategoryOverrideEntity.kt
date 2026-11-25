package com.vibeledger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "category_overrides")
data class CategoryOverrideEntity(
    @PrimaryKey
    val key: String,
    val type: TransactionType,
    val customName: String,
)
