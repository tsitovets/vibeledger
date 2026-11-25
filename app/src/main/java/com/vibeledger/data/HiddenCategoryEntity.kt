package com.vibeledger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hidden_categories")
data class HiddenCategoryEntity(
    @PrimaryKey
    val key: String,
    val type: TransactionType,
)
