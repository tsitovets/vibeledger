package com.vibeledger.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.TimeFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeFilterBar(
    selected: TimeFilter,
    onSelect: (TimeFilter) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "time_filter",
) {
    var showRangePicker by remember { mutableStateOf(false) }

    val customRangeLabel = if (selected is TimeFilter.CustomRange) {
        Formatters.formatDateRange(selected.startMillis, selected.endMillis)
    } else {
        stringResource(R.string.filter_custom_range)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selected is TimeFilter.ThisMonth,
            onClick = { onSelect(TimeFilter.ThisMonth) },
            label = { Text(stringResource(R.string.filter_this_month)) },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("${tagPrefix}_this_month"),
        )

        FilterChip(
            selected = selected is TimeFilter.ThisWeek,
            onClick = { onSelect(TimeFilter.ThisWeek) },
            label = { Text(stringResource(R.string.filter_this_week)) },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("${tagPrefix}_this_week"),
        )

        FilterChip(
            selected = selected is TimeFilter.All,
            onClick = { onSelect(TimeFilter.All) },
            label = { Text(stringResource(R.string.filter_all_time)) },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("${tagPrefix}_all"),
        )

        FilterChip(
            selected = selected is TimeFilter.CustomRange,
            onClick = { showRangePicker = true },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.DateRange,
                    contentDescription = stringResource(R.string.cd_custom_range),
                    modifier = Modifier.size(18.dp),
                )
            },
            label = { Text(customRangeLabel) },
            shape = RoundedCornerShape(12.dp),
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("${tagPrefix}_custom_range"),
        )
    }

    if (showRangePicker) {
        val initialStart = (selected as? TimeFilter.CustomRange)?.let {
            Formatters.localMillisToUtcMidnight(it.startMillis)
        }
        val initialEnd = (selected as? TimeFilter.CustomRange)?.let {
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
                            onSelect(TimeFilter.CustomRange(startLocal, endLocal))
                        }
                        showRangePicker = false
                    },
                    modifier = Modifier.testTag("date_range_apply_button"),
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRangePicker = false },
                    modifier = Modifier.testTag("date_range_cancel_button"),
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
