package com.vibeledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.data.CategoryOverrideEntity
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionType
import com.vibeledger.data.displayLabel
import com.vibeledger.ui.CategoryBreakdownItem
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.PeriodFilter
import com.vibeledger.ui.components.EmptyLedgerCard
import com.vibeledger.ui.components.SectionPeriodSelector
import com.vibeledger.ui.components.TransactionRow
import com.vibeledger.ui.theme.LocalFinanceColors

@Composable
fun CategorySectionScreen(
    type: TransactionType,
    sectionPeriod: PeriodFilter,
    onSelectSectionPeriod: (PeriodFilter) -> Unit,
    onStepSectionPeriod: (Int) -> Unit,
    customCategories: List<CustomCategoryEntity>,
    categoryOverrides: List<CategoryOverrideEntity>,
    totalCents: Long,
    transactions: List<TransactionEntity>,
    breakdown: List<CategoryBreakdownItem>,
    selectedCategoryFilter: String?,
    onToggleCategoryFilter: (String?) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val isExpense = type == TransactionType.EXPENSE
    val accentColor = if (isExpense) financeColors.expense else financeColors.income
    val softContainer = if (isExpense) financeColors.expenseContainer else financeColors.incomeContainer

    val totalLabelRes = if (isExpense) R.string.total_expenses_label else R.string.total_income_label
    val historyTitleRes = if (isExpense) R.string.section_expense_history else R.string.section_income_history
    val emptyTitleRes = if (isExpense) R.string.empty_expenses_title else R.string.empty_income_title
    val emptySubtitleRes = if (isExpense) R.string.empty_expenses_subtitle else R.string.empty_income_subtitle

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "section_time_filters") {
            SectionPeriodSelector(
                selected = sectionPeriod,
                onSelect = onSelectSectionPeriod,
                onStep = onStepSectionPeriod,
                tagPrefix = "${type.name.lowercase()}_period",
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(bottom = 8.dp),
            )
        }

        item(key = "section_banner") {
            Surface(
                color = softContainer,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(bottom = 8.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(totalLabelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.formatCurrency(totalCents),
                        style = MaterialTheme.typography.displayMedium,
                        color = accentColor,
                        modifier = Modifier.testTag("section_total_${type.name.lowercase()}"),
                    )
                }
            }
        }

        if (breakdown.isNotEmpty()) {
            item(key = "category_breakdown_strip") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, financeColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .padding(bottom = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.section_breakdown),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedCategoryFilter == null,
                                onClick = { onToggleCategoryFilter(null) },
                                label = { Text(stringResource(R.string.filter_all_categories)) },
                                shape = RoundedCornerShape(12.dp),
                            )
                            breakdown.forEach { item ->
                                FilterChip(
                                    selected = selectedCategoryFilter == item.category.key,
                                    onClick = { onToggleCategoryFilter(item.category.key) },
                                    label = {
                                        Text(
                                            "${item.category.displayLabel()} (${Formatters.formatCategoryPercentage(item.percentage, item.totalCents)})",
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = item.category.color.copy(alpha = 0.18f),
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                )
                            }
                        }

                        breakdown.take(4).forEach { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = item.category.displayLabel(),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = Formatters.formatCurrency(item.totalCents),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { item.percentage },
                                    color = item.category.color,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "history_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(top = 4.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(historyTitleRes),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.entries_count, transactions.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (transactions.isEmpty()) {
            item(key = "empty_section") {
                EmptyLedgerCard(
                    title = stringResource(emptyTitleRes),
                    subtitle = stringResource(emptySubtitleRes),
                    showQuickActions = false,
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }
        } else {
            items(
                items = transactions,
                key = { it.id },
            ) { transaction ->
                TransactionRow(
                    transaction = transaction,
                    customCategories = customCategories,
                    categoryOverrides = categoryOverrides,
                    onClick = { onEditTransaction(transaction) },
                    onDelete = { onDeleteTransaction(transaction) },
                    modifier = Modifier.widthIn(max = 680.dp),
                )
            }
        }
    }
}
