package com.vibeledger.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.LedgerUiState
import com.vibeledger.ui.PeriodFilter
import com.vibeledger.ui.components.CategoryPieChartCard
import com.vibeledger.ui.components.EmptyLedgerCard
import com.vibeledger.ui.components.SectionPeriodSelector
import com.vibeledger.ui.theme.LocalFinanceColors

@Composable
fun ChartsScreen(
    uiState: LedgerUiState,
    onSelectSectionPeriod: (PeriodFilter) -> Unit,
    onStepSectionPeriod: (Int) -> Unit,
    onOpenAddExpense: () -> Unit,
    onOpenAddIncome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expenseBreakdown = uiState.sectionExpenseBreakdown
    val incomeBreakdown = uiState.sectionIncomeBreakdown
    val totalExpenseCents = uiState.sectionExpenseTotalCents
    val totalIncomeCents = uiState.sectionIncomeTotalCents
    val netBalanceCents = totalIncomeCents - totalExpenseCents

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "charts_time_filters") {
            SectionPeriodSelector(
                selected = uiState.sectionPeriod,
                onSelect = onSelectSectionPeriod,
                onStep = onStepSectionPeriod,
                tagPrefix = "charts_period",
                modifier = Modifier.widthIn(max = 680.dp),
            )
        }

        if (expenseBreakdown.isEmpty() && incomeBreakdown.isEmpty()) {
            item(key = "charts_empty") {
                EmptyLedgerCard(
                    title = stringResource(R.string.charts_empty_title),
                    subtitle = stringResource(R.string.charts_empty_subtitle),
                    showQuickActions = true,
                    onAddExpense = onOpenAddExpense,
                    onAddIncome = onOpenAddIncome,
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }
        } else {
            if (expenseBreakdown.isNotEmpty()) {
                item(key = "expense_pie_chart") {
                    CategoryPieChartCard(
                        title = stringResource(R.string.charts_expense_pie_title),
                        subtitle = stringResource(R.string.charts_expense_pie_subtitle),
                        totalLabel = stringResource(R.string.charts_total_spent),
                        totalCents = totalExpenseCents,
                        items = expenseBreakdown,
                        modifier = Modifier.widthIn(max = 680.dp),
                    )
                }
            } else {
                item(key = "expense_pie_empty") {
                    EmptyLedgerCard(
                        title = stringResource(R.string.charts_empty_title),
                        subtitle = stringResource(R.string.charts_empty_subtitle),
                        showQuickActions = true,
                        onAddExpense = onOpenAddExpense,
                        onAddIncome = onOpenAddIncome,
                        modifier = Modifier.widthIn(max = 680.dp),
                    )
                }
            }

            item(key = "cash_flow_comparison") {
                CashFlowComparisonCard(
                    totalIncomeCents = totalIncomeCents,
                    totalExpenseCents = totalExpenseCents,
                    netBalanceCents = netBalanceCents,
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }

            if (incomeBreakdown.isNotEmpty()) {
                item(key = "income_pie_chart") {
                    CategoryPieChartCard(
                        title = stringResource(R.string.charts_income_pie_title),
                        subtitle = stringResource(R.string.total_income_label),
                        totalLabel = stringResource(R.string.total_income_label),
                        totalCents = totalIncomeCents,
                        items = incomeBreakdown,
                        modifier = Modifier.widthIn(max = 680.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CashFlowComparisonCard(
    totalIncomeCents: Long,
    totalExpenseCents: Long,
    netBalanceCents: Long,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val maxValue = maxOf(totalIncomeCents, totalExpenseCents, 1L).toFloat()
    val incomeProgress by animateFloatAsState(
        targetValue = (totalIncomeCents.toFloat() / maxValue).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cashflow_income_bar",
    )
    val expenseProgress by animateFloatAsState(
        targetValue = (totalExpenseCents.toFloat() / maxValue).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cashflow_expense_bar",
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, financeColors.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.charts_cash_flow_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = Formatters.formatCurrency(
                        cents = netBalanceCents,
                        showPlusSign = netBalanceCents > 0L,
                    ),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (netBalanceCents >= 0L) financeColors.income else financeColors.expense,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.total_income_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.formatCurrency(totalIncomeCents),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = financeColors.income,
                    )
                }
                LinearProgressIndicator(
                    progress = { incomeProgress },
                    color = financeColors.income,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.total_expenses_label),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.formatCurrency(totalExpenseCents),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = financeColors.expense,
                    )
                }
                LinearProgressIndicator(
                    progress = { expenseProgress },
                    color = financeColors.expense,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape),
                )
            }
        }
    }
}
