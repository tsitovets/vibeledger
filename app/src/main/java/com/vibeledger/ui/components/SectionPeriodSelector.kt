package com.vibeledger.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.PeriodFilter
import com.vibeledger.ui.PeriodGranularity
import com.vibeledger.ui.theme.LocalFinanceColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SectionPeriodSelector(
    selected: PeriodFilter,
    onSelect: (PeriodFilter) -> Unit,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "section_period",
) {
    val financeColors = LocalFinanceColors.current
    var showRangePicker by remember { mutableStateOf(false) }

    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    )

    val periodLabel = remember(selected) {
        Formatters.formatPeriodLabel(selected)
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, financeColors.cardBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                FilterChip(
                    selected = selected.granularity == PeriodGranularity.DAY,
                    onClick = { onSelect(PeriodFilter.Day(0)) },
                    label = { Text(stringResource(R.string.period_day)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_day"),
                )

                FilterChip(
                    selected = selected.granularity == PeriodGranularity.WEEK,
                    onClick = { onSelect(PeriodFilter.Week(0)) },
                    label = { Text(stringResource(R.string.period_week)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_week"),
                )

                FilterChip(
                    selected = selected.granularity == PeriodGranularity.MONTH,
                    onClick = { onSelect(PeriodFilter.Month(0)) },
                    label = { Text(stringResource(R.string.period_month)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_month"),
                )

                FilterChip(
                    selected = selected.granularity == PeriodGranularity.YEAR,
                    onClick = { onSelect(PeriodFilter.Year(0)) },
                    label = { Text(stringResource(R.string.period_year)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_year"),
                )

                FilterChip(
                    selected = selected.granularity == PeriodGranularity.CUSTOM,
                    onClick = { showRangePicker = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = stringResource(R.string.cd_custom_range),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(stringResource(R.string.period_custom)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_custom"),
                )

                FilterChip(
                    selected = selected.granularity == PeriodGranularity.ALL,
                    onClick = { onSelect(PeriodFilter.All) },
                    label = { Text(stringResource(R.string.period_all)) },
                    shape = RoundedCornerShape(12.dp),
                    colors = chipColors,
                    modifier = Modifier.testTag("${tagPrefix}_all"),
                )
            }

            HorizontalDivider(color = financeColors.cardBorder)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { onStep(-1) },
                    enabled = selected.canStep,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_prev"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_previous_period),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (selected is PeriodFilter.CustomRange) {
                                Modifier.clickable { showRangePicker = true }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("${tagPrefix}_label"),
                    )
                }

                IconButton(
                    onClick = { onStep(1) },
                    enabled = selected.canStep,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${tagPrefix}_next"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_period),
                    )
                }
            }
        }
    }

    if (showRangePicker) {
        val initialStart = (selected as? PeriodFilter.CustomRange)?.let {
            Formatters.localMillisToUtcMidnight(it.startMillis)
        }
        val initialEnd = (selected as? PeriodFilter.CustomRange)?.let {
            Formatters.localMillisToUtcMidnight(it.endMillis)
        }
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = initialStart,
            initialSelectedEndDateMillis = initialEnd,
        )

        DatePickerDialog(
            onDismissRequest = { showRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = rangeState.selectedStartDateMillis != null,
                    onClick = {
                        val startUtc = rangeState.selectedStartDateMillis
                        if (startUtc != null) {
                            val endUtc = rangeState.selectedEndDateMillis ?: startUtc
                            val startLocal = Formatters.utcMidnightToLocalStartOfDay(startUtc)
                            val endLocal = Formatters.utcMidnightToLocalEndOfDay(endUtc)
                            onSelect(PeriodFilter.CustomRange(startLocal, endLocal))
                        }
                        showRangePicker = false
                    },
                    modifier = Modifier.testTag("${tagPrefix}_range_apply"),
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRangePicker = false },
                    modifier = Modifier.testTag("${tagPrefix}_range_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DateRangePicker(
                state = rangeState,
                title = {
                    Text(
                        text = stringResource(R.string.dialog_date_range_title),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
                showModeToggle = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(460.dp),
            )
        }
    }
}
