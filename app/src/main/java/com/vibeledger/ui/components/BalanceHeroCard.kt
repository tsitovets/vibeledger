package com.vibeledger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.LedgerSummary
import com.vibeledger.ui.theme.LocalFinanceColors

@Composable
fun BalanceHeroCard(
    summary: LedgerSummary,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val financeColors = LocalFinanceColors.current
    val netBalance = summary.netBalanceCents
    val totalFlow = (summary.totalIncomeCents + summary.totalExpenseCents).coerceAtLeast(1L)
    val targetIncomeRatio = if (summary.totalIncomeCents == 0L && summary.totalExpenseCents == 0L) {
        0.5f
    } else {
        (summary.totalIncomeCents.toFloat() / totalFlow.toFloat()).coerceIn(0f, 1f)
    }
    val animatedIncomeRatio by animateFloatAsState(
        targetValue = targetIncomeRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "income_ratio",
    )

    val statusText = when {
        netBalance > 0L -> stringResource(R.string.status_surplus)
        netBalance < 0L -> stringResource(R.string.status_deficit)
        else -> stringResource(R.string.status_balanced)
    }

    val statusBg = when {
        netBalance > 0L -> financeColors.incomeContainer
        netBalance < 0L -> financeColors.expenseContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusContentColor = when {
        netBalance > 0L -> financeColors.income
        netBalance < 0L -> financeColors.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, financeColors.heroBorder),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                financeColors.heroStart,
                                financeColors.heroMid,
                                financeColors.heroEnd,
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height),
                        ),
                    )
                    drawCircle(
                        color = financeColors.income.copy(alpha = 0.06f),
                        radius = size.minDimension * 0.58f,
                        center = Offset(size.width * 0.92f, size.height * 0.14f),
                    )
                    drawCircle(
                        color = financeColors.income.copy(alpha = 0.10f),
                        radius = size.minDimension * 0.36f,
                        center = Offset(size.width * 0.88f, size.height * 0.22f),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
                .padding(24.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.net_balance_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Formatters.formatCurrency(
                            cents = netBalance,
                            showPlusSign = netBalance > 0L,
                        ),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("balance_net_amount"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = statusBg,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = statusContentColor,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("balance_status_badge"),
                            )
                        }
                        if (summary.totalIncomeCents > 0L) {
                            Text(
                                text = stringResource(
                                    R.string.savings_rate_label,
                                    summary.savingsRatePercent,
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = financeColors.goldAccent,
                                modifier = Modifier.testTag("balance_savings_rate"),
                            )
                        }
                    }
                }

                // Visual Income vs Expense Ratio Bar
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp),
                ) {
                    val strokeHeight = size.height
                    val radius = strokeHeight / 2f
                    drawLine(
                        color = financeColors.expense.copy(
                            alpha = if (summary.totalExpenseCents == 0L && summary.totalIncomeCents == 0L) 0.22f else 0.85f,
                        ),
                        start = Offset(radius, strokeHeight / 2f),
                        end = Offset(size.width - radius, strokeHeight / 2f),
                        strokeWidth = strokeHeight,
                        cap = StrokeCap.Round,
                    )
                    if (animatedIncomeRatio > 0.01f) {
                        val incomeEnd = (size.width * animatedIncomeRatio).coerceIn(radius, size.width - radius)
                        drawLine(
                            color = financeColors.income.copy(
                                alpha = if (summary.totalIncomeCents == 0L && summary.totalExpenseCents == 0L) 0.30f else 1f,
                            ),
                            start = Offset(radius, strokeHeight / 2f),
                            end = Offset(incomeEnd, strokeHeight / 2f),
                            strokeWidth = strokeHeight,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Side-by-side Income & Expense Summary Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BalanceSubStat(
                        label = stringResource(R.string.total_income_label),
                        amountText = Formatters.formatCurrency(summary.totalIncomeCents),
                        icon = Icons.Rounded.ArrowDownward,
                        accentColor = financeColors.income,
                        borderColor = financeColors.cardBorder,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("balance_total_income"),
                    )
                    BalanceSubStat(
                        label = stringResource(R.string.total_expenses_label),
                        amountText = Formatters.formatCurrency(summary.totalExpenseCents),
                        icon = Icons.Rounded.ArrowUpward,
                        accentColor = financeColors.expense,
                        borderColor = financeColors.cardBorder,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("balance_total_expenses"),
                    )
                }

                // Quick Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HeroActionButton(
                        contentDescription = stringResource(R.string.action_add_income),
                        signIcon = Icons.Rounded.Add,
                        featureIcon = Icons.Rounded.TrendingUp,
                        containerColor = financeColors.income,
                        contentColor = Color.White,
                        badgeBackground = Color.White.copy(alpha = 0.22f),
                        borderColor = financeColors.income,
                        onClick = onAddIncome,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_add_income_button"),
                    )
                    HeroActionButton(
                        contentDescription = stringResource(R.string.action_add_expense),
                        signIcon = Icons.Rounded.Remove,
                        featureIcon = Icons.Rounded.TrendingDown,
                        containerColor = financeColors.expenseContainer,
                        contentColor = financeColors.expense,
                        badgeBackground = financeColors.expense.copy(alpha = 0.14f),
                        borderColor = financeColors.expense.copy(alpha = 0.25f),
                        onClick = onAddExpense,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_add_expense_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun BalanceSubStat(
    label: String,
    amountText: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.92f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HeroActionButton(
    contentDescription: String,
    signIcon: androidx.compose.ui.graphics.vector.ImageVector,
    featureIcon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    badgeBackground: Color,
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = signIcon,
                    contentDescription = contentDescription,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = featureIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
