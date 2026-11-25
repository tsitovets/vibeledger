package com.vibeledger.ui

import com.vibeledger.data.CategoryOverrideEntity
import com.vibeledger.data.CategorySpec
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.LedgerCategories
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionType

enum class LedgerTab {
    OVERVIEW,
    EXPENSES,
    INCOME,
    CHARTS,
}

sealed interface TimeFilter {
    data object All : TimeFilter
    data object ThisMonth : TimeFilter
    data object ThisWeek : TimeFilter
    data class CustomRange(
        val startMillis: Long,
        val endMillis: Long,
    ) : TimeFilter
}

enum class PeriodGranularity {
    DAY,
    WEEK,
    MONTH,
    YEAR,
    CUSTOM,
    ALL,
}

sealed interface PeriodFilter {
    val granularity: PeriodGranularity
    val canStep: Boolean get() = true

    fun step(delta: Int): PeriodFilter

    data class Day(val offset: Int = 0) : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.DAY
        override fun step(delta: Int): PeriodFilter = copy(offset = offset + delta)
    }

    data class Week(val offset: Int = 0) : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.WEEK
        override fun step(delta: Int): PeriodFilter = copy(offset = offset + delta)
    }

    data class Month(val offset: Int = 0) : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.MONTH
        override fun step(delta: Int): PeriodFilter = copy(offset = offset + delta)
    }

    data class Year(val offset: Int = 0) : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.YEAR
        override fun step(delta: Int): PeriodFilter = copy(offset = offset + delta)
    }

    data class CustomRange(
        val startMillis: Long,
        val endMillis: Long,
    ) : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.CUSTOM
        override fun step(delta: Int): PeriodFilter =
            Formatters.shiftCustomRange(startMillis, endMillis, delta)
    }

    data object All : PeriodFilter {
        override val granularity: PeriodGranularity = PeriodGranularity.ALL
        override val canStep: Boolean = false
        override fun step(delta: Int): PeriodFilter = this
    }
}

data class CategoryBreakdownItem(
    val category: CategorySpec,
    val totalCents: Long,
    val percentage: Float,
    val count: Int,
)

data class LedgerSummary(
    val totalIncomeCents: Long = 0L,
    val totalExpenseCents: Long = 0L,
) {
    val netBalanceCents: Long
        get() = totalIncomeCents - totalExpenseCents

    val savingsRatePercent: Int
        get() = if (totalIncomeCents <= 0L) {
            0
        } else {
            (((totalIncomeCents - totalExpenseCents).toDouble() / totalIncomeCents.toDouble()) * 100.0)
                .toInt()
                .coerceIn(-999, 100)
        }
}

sealed interface EditorSheetState {
    data object Closed : EditorSheetState
    data class Add(val initialType: TransactionType) : EditorSheetState
    data class Edit(val transaction: TransactionEntity) : EditorSheetState
}

data class LedgerUiState(
    val selectedTab: LedgerTab = LedgerTab.OVERVIEW,
    val timeFilter: TimeFilter = TimeFilter.ThisMonth,
    val sectionPeriod: PeriodFilter = PeriodFilter.Month(0),
    val breakdownType: TransactionType = TransactionType.EXPENSE,
    val selectedExpenseCategoryFilter: String? = null,
    val selectedIncomeCategoryFilter: String? = null,
    val summary: LedgerSummary = LedgerSummary(),
    val sectionExpenseTotalCents: Long = 0L,
    val sectionIncomeTotalCents: Long = 0L,
    val filteredTransactions: List<TransactionEntity> = emptyList(),
    val expenseTransactions: List<TransactionEntity> = emptyList(),
    val incomeTransactions: List<TransactionEntity> = emptyList(),
    val expenseBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val incomeBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val sectionExpenseBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val sectionIncomeBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val customCategories: List<CustomCategoryEntity> = emptyList(),
    val categoryOverrides: List<CategoryOverrideEntity> = emptyList(),
    val expenseCategories: List<CategorySpec> = LedgerCategories.expenseCategories,
    val incomeCategories: List<CategorySpec> = LedgerCategories.incomeCategories,
    val editorSheetState: EditorSheetState = EditorSheetState.Closed,
    val totalStoredCount: Int = 0,
    val isLoaded: Boolean = false,
)
