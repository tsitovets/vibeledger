package com.vibeledger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val type: TransactionType,
    val categoryKey: String,
    val amountCents: Long,
    val note: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
)
