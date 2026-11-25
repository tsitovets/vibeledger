package com.vibeledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vibeledger.data.CategoryOverrideEntity
import com.vibeledger.data.CategorySpec
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.LedgerBackupData
import com.vibeledger.data.LedgerCategories
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionRepository
import com.vibeledger.data.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private data class FilterControls(
    val selectedTab: LedgerTab = LedgerTab.OVERVIEW,
    val timeFilter: TimeFilter = TimeFilter.ThisMonth,
    val sectionPeriod: PeriodFilter = PeriodFilter.Month(0),
    val breakdownType: TransactionType = TransactionType.EXPENSE,
    val expenseCategoryFilter: String? = null,
    val incomeCategoryFilter: String? = null,
    val editorSheetState: EditorSheetState = EditorSheetState.Closed,
)

class LedgerViewModel(
    private val repository: TransactionRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(FilterControls())

    val uiState: StateFlow<LedgerUiState> = combine(
        repository.allTransactions,
        repository.allCustomCategories,
        repository.allHiddenCategories,
        repository.allCategoryOverrides,
        controls,
    ) { transactions, customCategories, hiddenCategories, categoryOverrides, ctrl ->
        val hiddenKeys = hiddenCategories.map { it.key }.toSet()
        val timeFiltered = when (val filter = ctrl.timeFilter) {
            TimeFilter.All -> transactions
            TimeFilter.ThisMonth -> {
                val start = Formatters.startOfCurrentMonthMillis()
                transactions.filter { it.timestampMillis >= start }
            }
            TimeFilter.ThisWeek -> {
                val start = Formatters.startOfCurrentWeekMillis()
                transactions.filter { it.timestampMillis >= start }
            }
            is TimeFilter.CustomRange -> {
                transactions.filter {
                    it.timestampMillis in filter.startMillis..filter.endMillis
                }
            }
        }

        val allExpenses = timeFiltered.filter { it.type == TransactionType.EXPENSE }
        val allIncome = timeFiltered.filter { it.type == TransactionType.INCOME }

        val totalExpenseCents = allExpenses.sumOf { it.amountCents }
        val totalIncomeCents = allIncome.sumOf { it.amountCents }

        val sectionBounds = Formatters.periodBounds(ctrl.sectionPeriod)
        val sectionFiltered = if (sectionBounds == null) {
            transactions
        } else {
            transactions.filter { it.timestampMillis in sectionBounds }
        }
        val sectionExpenses = sectionFiltered.filter { it.type == TransactionType.EXPENSE }
        val sectionIncome = sectionFiltered.filter { it.type == TransactionType.INCOME }
        val sectionExpenseTotalCents = sectionExpenses.sumOf { it.amountCents }
        val sectionIncomeTotalCents = sectionIncome.sumOf { it.amountCents }

        val visibleExpenses = if (ctrl.expenseCategoryFilter == null) {
            sectionExpenses
        } else {
            sectionExpenses.filter { it.categoryKey == ctrl.expenseCategoryFilter }
        }

        val visibleIncome = if (ctrl.incomeCategoryFilter == null) {
            sectionIncome
        } else {
            sectionIncome.filter { it.categoryKey == ctrl.incomeCategoryFilter }
        }

        LedgerUiState(
            selectedTab = ctrl.selectedTab,
            timeFilter = ctrl.timeFilter,
            sectionPeriod = ctrl.sectionPeriod,
            breakdownType = ctrl.breakdownType,
            selectedExpenseCategoryFilter = ctrl.expenseCategoryFilter,
            selectedIncomeCategoryFilter = ctrl.incomeCategoryFilter,
            summary = LedgerSummary(
                totalIncomeCents = totalIncomeCents,
                totalExpenseCents = totalExpenseCents,
            ),
            sectionExpenseTotalCents = sectionExpenseTotalCents,
            sectionIncomeTotalCents = sectionIncomeTotalCents,
            filteredTransactions = timeFiltered,
            expenseTransactions = visibleExpenses,
            incomeTransactions = visibleIncome,
            expenseBreakdown = buildBreakdown(
                items = allExpenses,
                type = TransactionType.EXPENSE,
                grandTotalCents = totalExpenseCents,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            ),
            incomeBreakdown = buildBreakdown(
                items = allIncome,
                type = TransactionType.INCOME,
                grandTotalCents = totalIncomeCents,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            ),
            sectionExpenseBreakdown = buildBreakdown(
                items = sectionExpenses,
                type = TransactionType.EXPENSE,
                grandTotalCents = sectionExpenseTotalCents,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            ),
            sectionIncomeBreakdown = buildBreakdown(
                items = sectionIncome,
                type = TransactionType.INCOME,
                grandTotalCents = sectionIncomeTotalCents,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            ),
            customCategories = customCategories,
            categoryOverrides = categoryOverrides,
            expenseCategories = LedgerCategories.categoriesFor(
                type = TransactionType.EXPENSE,
                customCategories = customCategories,
                hiddenBuiltInKeys = hiddenKeys,
                categoryOverrides = categoryOverrides,
            ),
            incomeCategories = LedgerCategories.categoriesFor(
                type = TransactionType.INCOME,
                customCategories = customCategories,
                hiddenBuiltInKeys = hiddenKeys,
                categoryOverrides = categoryOverrides,
            ),
            editorSheetState = ctrl.editorSheetState,
            totalStoredCount = transactions.size,
            isLoaded = true,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState(),
    )

    fun selectTab(tab: LedgerTab) {
        controls.update { it.copy(selectedTab = tab) }
    }

    fun setTimeFilter(filter: TimeFilter) {
        controls.update { it.copy(timeFilter = filter) }
    }

    fun setSectionPeriod(period: PeriodFilter) {
        controls.update {
            it.copy(
                sectionPeriod = period,
                expenseCategoryFilter = null,
                incomeCategoryFilter = null,
            )
        }
    }

    fun stepSectionPeriod(delta: Int) {
        controls.update { current ->
            val stepped = current.sectionPeriod.step(delta)
            if (stepped == current.sectionPeriod) {
                current
            } else {
                current.copy(
                    sectionPeriod = stepped,
                    expenseCategoryFilter = null,
                    incomeCategoryFilter = null,
                )
            }
        }
    }

    fun setBreakdownType(type: TransactionType) {
        controls.update { it.copy(breakdownType = type) }
    }

    fun toggleExpenseCategoryFilter(categoryKey: String?) {
        controls.update { current ->
            val next = if (current.expenseCategoryFilter == categoryKey) null else categoryKey
            current.copy(expenseCategoryFilter = next)
        }
    }

    fun toggleIncomeCategoryFilter(categoryKey: String?) {
        controls.update { current ->
            val next = if (current.incomeCategoryFilter == categoryKey) null else categoryKey
            current.copy(incomeCategoryFilter = next)
        }
    }

    fun openAddSheet(type: TransactionType) {
        controls.update { it.copy(editorSheetState = EditorSheetState.Add(type)) }
    }

    fun openEditSheet(transaction: TransactionEntity) {
        controls.update { it.copy(editorSheetState = EditorSheetState.Edit(transaction)) }
    }

    fun closeSheet() {
        controls.update { it.copy(editorSheetState = EditorSheetState.Closed) }
    }

    fun saveTransaction(
        existingId: Long? = null,
        type: TransactionType,
        categoryKey: String,
        amountCents: Long,
        note: String,
        timestampMillis: Long = System.currentTimeMillis(),
    ) {
        viewModelScope.launch {
            val entity = TransactionEntity(
                id = existingId ?: 0L,
                type = type,
                categoryKey = categoryKey,
                amountCents = amountCents,
                note = Formatters.sanitizeNote(note),
                timestampMillis = timestampMillis,
            )
            if (existingId != null && existingId > 0L) {
                repository.update(entity)
            } else {
                repository.insert(entity)
            }
            controls.update { it.copy(editorSheetState = EditorSheetState.Closed) }
        }
    }

    fun deleteTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.delete(transaction)
            controls.update { current ->
                val sheet = current.editorSheetState
                if (sheet is EditorSheetState.Edit && sheet.transaction.id == transaction.id) {
                    current.copy(editorSheetState = EditorSheetState.Closed)
                } else {
                    current
                }
            }
        }
    }

    fun restoreTransaction(transaction: TransactionEntity) {
        viewModelScope.launch {
            repository.insert(transaction)
        }
    }

    fun addCustomCategory(
        type: TransactionType,
        name: String,
        iconKey: String,
        colorArgb: Long,
        onCreated: (String) -> Unit = {},
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val key = "custom_${type.name.lowercase()}_${UUID.randomUUID().toString().take(8)}"
        viewModelScope.launch {
            repository.insertCustomCategory(
                CustomCategoryEntity(
                    key = key,
                    type = type,
                    name = trimmed,
                    iconKey = iconKey,
                    colorArgb = colorArgb,
                ),
            )
            onCreated(key)
        }
    }

    fun deleteCustomCategory(category: CustomCategoryEntity) {
        viewModelScope.launch {
            repository.deleteCustomCategory(category)
            controls.update { current ->
                current.copy(
                    expenseCategoryFilter = if (current.expenseCategoryFilter == category.key) null else current.expenseCategoryFilter,
                    incomeCategoryFilter = if (current.incomeCategoryFilter == category.key) null else current.incomeCategoryFilter,
                )
            }
        }
    }

    fun deleteCategory(category: CategorySpec): Boolean {
        if (LedgerCategories.isProtected(category.key, category.type)) {
            return false
        }
        viewModelScope.launch {
            val customId = category.customEntityId
            if (customId != null) {
                val entity = uiState.value.customCategories.firstOrNull { it.id == customId }
                if (entity != null) {
                    repository.deleteCustomCategory(entity)
                }
            } else {
                repository.hideBuiltInCategory(category.key, category.type)
            }
            controls.update { current ->
                current.copy(
                    expenseCategoryFilter = if (current.expenseCategoryFilter == category.key) null else current.expenseCategoryFilter,
                    incomeCategoryFilter = if (current.incomeCategoryFilter == category.key) null else current.incomeCategoryFilter,
                )
            }
        }
        return true
    }

    fun renameCategory(category: CategorySpec, newName: String): Boolean {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return false
        viewModelScope.launch {
            repository.renameCategory(category, trimmed)
        }
        return true
    }

    suspend fun buildBackupJson(): String = repository.exportBackupJson()

    fun restoreBackup(
        data: LedgerBackupData,
        onComplete: (Int) -> Unit,
    ) {
        viewModelScope.launch {
            repository.restoreBackup(data)
            onComplete(data.transactions.size)
        }
    }

    private fun buildBreakdown(
        items: List<TransactionEntity>,
        type: TransactionType,
        grandTotalCents: Long,
        customCategories: List<CustomCategoryEntity>,
        categoryOverrides: List<CategoryOverrideEntity>,
    ): List<CategoryBreakdownItem> {
        if (items.isEmpty() || grandTotalCents <= 0L) return emptyList()
        return items.groupBy { tx ->
            LedgerCategories.findCategory(
                key = tx.categoryKey,
                type = type,
                customCategories = customCategories,
                categoryOverrides = categoryOverrides,
            )
        }
            .map { (resolvedCategory, list) ->
                val sum = list.sumOf { it.amountCents }
                CategoryBreakdownItem(
                    category = resolvedCategory,
                    totalCents = sum,
                    percentage = (sum.toFloat() / grandTotalCents.toFloat()).coerceIn(0f, 1f),
                    count = list.size,
                )
            }
            .sortedByDescending { it.totalCents }
    }

    companion object {
        fun provideFactory(repository: TransactionRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LedgerViewModel(repository) as T
                }
            }
    }
}
