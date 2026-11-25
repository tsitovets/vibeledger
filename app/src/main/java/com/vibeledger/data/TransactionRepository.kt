package com.vibeledger.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

class TransactionRepository(
    private val transactionDao: TransactionDao,
    private val customCategoryDao: CustomCategoryDao? = null,
    private val hiddenCategoryDao: HiddenCategoryDao? = null,
    private val categoryOverrideDao: CategoryOverrideDao? = null,
    private val database: LedgerDatabase? = null,
) {
    val allTransactions: Flow<List<TransactionEntity>> =
        transactionDao.observeAllTransactions()

    val allCustomCategories: Flow<List<CustomCategoryEntity>> =
        customCategoryDao?.observeAllCustomCategories() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    val allHiddenCategories: Flow<List<HiddenCategoryEntity>> =
        hiddenCategoryDao?.observeAllHiddenCategories() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    val allCategoryOverrides: Flow<List<CategoryOverrideEntity>> =
        categoryOverrideDao?.observeAllOverrides() ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun insert(transaction: TransactionEntity): Long =
        transactionDao.insertTransaction(transaction)

    suspend fun update(transaction: TransactionEntity) =
        transactionDao.updateTransaction(transaction)

    suspend fun delete(transaction: TransactionEntity) =
        transactionDao.deleteTransaction(transaction)

    suspend fun insertCustomCategory(category: CustomCategoryEntity): Long =
        customCategoryDao?.insertCustomCategory(category) ?: 0L

    suspend fun deleteCustomCategory(category: CustomCategoryEntity) {
        val targetKey = LedgerCategories.fallbackKeyFor(category.type)
        val executeDelete: suspend () -> Unit = {
            transactionDao.reassignCategory(
                type = category.type,
                sourceKey = category.key,
                targetKey = targetKey,
            )
            customCategoryDao?.deleteCustomCategory(category)
        }
        if (database != null) {
            database.withTransaction { executeDelete() }
        } else {
            executeDelete()
        }
    }

    suspend fun renameCategory(category: CategorySpec, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val customId = category.customEntityId
        if (customId != null) {
            customCategoryDao?.renameCustomCategory(customId, trimmed)
        } else {
            categoryOverrideDao?.upsertOverride(
                CategoryOverrideEntity(
                    key = category.key,
                    type = category.type,
                    customName = trimmed,
                ),
            )
        }
    }

    suspend fun hideBuiltInCategory(key: String, type: TransactionType) {
        if (LedgerCategories.isProtected(key, type)) return
        val targetKey = LedgerCategories.fallbackKeyFor(type)
        val executeHide: suspend () -> Unit = {
            transactionDao.reassignCategory(
                type = type,
                sourceKey = key,
                targetKey = targetKey,
            )
            categoryOverrideDao?.deleteOverrideByKey(key)
            hiddenCategoryDao?.insertHiddenCategory(HiddenCategoryEntity(key = key, type = type))
        }
        if (database != null) {
            database.withTransaction { executeHide() }
        } else {
            executeHide()
        }
    }

    suspend fun exportBackupJson(): String {
        val transactions = transactionDao.getAllTransactionsSnapshot()
        val categories = customCategoryDao?.getAllCustomCategoriesSnapshot() ?: emptyList()
        val hiddenCategories = hiddenCategoryDao?.getAllHiddenCategoriesSnapshot() ?: emptyList()
        val categoryOverrides = categoryOverrideDao?.getAllOverridesSnapshot() ?: emptyList()
        return LedgerBackupCodec.encode(
            transactions = transactions,
            customCategories = categories,
            hiddenCategories = hiddenCategories,
            categoryOverrides = categoryOverrides,
        )
    }

    suspend fun restoreBackup(data: LedgerBackupData) {
        val executeRestore: suspend () -> Unit = {
            transactionDao.deleteAllTransactions()
            customCategoryDao?.deleteAllCustomCategories()
            hiddenCategoryDao?.deleteAllHiddenCategories()
            categoryOverrideDao?.deleteAllOverrides()
            if (data.customCategories.isNotEmpty()) {
                customCategoryDao?.insertAllCustomCategories(data.customCategories)
            }
            if (data.hiddenCategories.isNotEmpty()) {
                hiddenCategoryDao?.insertAllHiddenCategories(data.hiddenCategories)
            }
            if (data.categoryOverrides.isNotEmpty()) {
                categoryOverrideDao?.upsertAllOverrides(data.categoryOverrides)
            }
            if (data.transactions.isNotEmpty()) {
                transactionDao.insertAllTransactions(data.transactions)
            }
        }

        if (database != null) {
            database.withTransaction { executeRestore() }
        } else {
            executeRestore()
        }
    }
}
