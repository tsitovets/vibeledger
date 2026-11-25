package com.vibeledger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionType
import com.vibeledger.ui.LedgerUiState
import com.vibeledger.ui.TimeFilter
import com.vibeledger.ui.components.BalanceHeroCard
import com.vibeledger.ui.components.BreakdownChartCard
import com.vibeledger.ui.components.EmptyLedgerCard
import com.vibeledger.ui.components.TimeFilterBar
import com.vibeledger.ui.components.TransactionRow

@Composable
fun OverviewScreen(
    uiState: LedgerUiState,
    onSelectTimeFilter: (TimeFilter) -> Unit,
    onSelectBreakdownType: (TransactionType) -> Unit,
    onOpenAddExpense: () -> Unit,
    onOpenAddIncome: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "time_filters") {
            TimeFilterBar(
                selected = uiState.timeFilter,
                onSelect = onSelectTimeFilter,
                tagPrefix = "time_filter",
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(bottom = 8.dp),
            )
        }

        item(key = "balance_hero") {
            BalanceHeroCard(
                summary = uiState.summary,
                onAddExpense = onOpenAddExpense,
                onAddIncome = onOpenAddIncome,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(bottom = 8.dp),
            )
        }

        item(key = "breakdown_chart") {
            BreakdownChartCard(
                selectedType = uiState.breakdownType,
                expenseBreakdown = uiState.expenseBreakdown,
                incomeBreakdown = uiState.incomeBreakdown,
                totalExpenseCents = uiState.summary.totalExpenseCents,
                totalIncomeCents = uiState.summary.totalIncomeCents,
                onSelectType = onSelectBreakdownType,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(bottom = 8.dp),
            )
        }

        item(key = "recent_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.section_recent_activity),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.entries_count, uiState.filteredTransactions.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (uiState.isLoaded && uiState.filteredTransactions.isEmpty()) {
            item(key = "empty_overview") {
                EmptyLedgerCard(
                    title = stringResource(R.string.empty_overview_title),
                    subtitle = stringResource(R.string.empty_overview_subtitle),
                    showQuickActions = true,
                    onAddExpense = onOpenAddExpense,
                    onAddIncome = onOpenAddIncome,
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }
        } else {
            items(
                items = uiState.filteredTransactions,
                key = { it.id },
            ) { transaction ->
                TransactionRow(
                    transaction = transaction,
                    customCategories = uiState.customCategories,
                    categoryOverrides = uiState.categoryOverrides,
                    onClick = { onEditTransaction(transaction) },
                    onDelete = { onDeleteTransaction(transaction) },
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }
        }
    }
}
