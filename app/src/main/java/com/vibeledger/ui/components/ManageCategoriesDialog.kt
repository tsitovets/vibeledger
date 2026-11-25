package com.vibeledger.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vibeledger.R
import com.vibeledger.data.CategorySpec
import com.vibeledger.data.LedgerCategories
import com.vibeledger.data.TransactionType
import com.vibeledger.data.displayLabel
import com.vibeledger.ui.theme.LocalFinanceColors

@Composable
fun ManageCategoriesDialog(
    initialType: TransactionType,
    expenseCategories: List<CategorySpec>,
    incomeCategories: List<CategorySpec>,
    onRenameCategory: (CategorySpec, String) -> Unit,
    onDeleteCategory: (CategorySpec) -> Unit,
    onOpenCreateCategory: (TransactionType) -> Unit,
    onDismiss: () -> Unit,
) {
    val financeColors = LocalFinanceColors.current
    var selectedType by remember(initialType) { mutableStateOf(initialType) }
    var renamingCategory by remember { mutableStateOf<CategorySpec?>(null) }

    val activeCategories = if (selectedType == TransactionType.EXPENSE) {
        expenseCategories
    } else {
        incomeCategories
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.dialog_manage_categories_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    TransactionType.entries.forEachIndexed { index, type ->
                        val label = if (type == TransactionType.EXPENSE) {
                            stringResource(R.string.nav_expenses)
                        } else {
                            stringResource(R.string.nav_income)
                        }
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = TransactionType.entries.size,
                            ),
                            modifier = Modifier.testTag("manage_cat_type_${type.name.lowercase()}"),
                        ) {
                            Text(label)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { onOpenCreateCategory(selectedType) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("manage_cat_add_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.dialog_custom_category_title))
                }

                Text(
                    text = stringResource(
                        if (selectedType == TransactionType.EXPENSE) {
                            R.string.hint_category_delete_expense
                        } else {
                            R.string.hint_category_delete_income
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = activeCategories,
                        key = { "${it.type.name}_${it.key}" },
                    ) { category ->
                        val isProtected = LedgerCategories.isProtected(category.key, category.type)
                        val subtitleRes = when {
                            isProtected -> R.string.label_category_protected
                            category.isCustom -> R.string.label_category_custom
                            else -> R.string.label_category_standard
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, financeColors.cardBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(category.color.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = category.icon,
                                        contentDescription = null,
                                        tint = category.color,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = category.displayLabel(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(subtitleRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isProtected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                IconButton(
                                    onClick = { renamingCategory = category },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("manage_rename_cat_${category.key}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.cd_rename_category),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }

                                if (isProtected) {
                                    Box(
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = stringResource(R.string.cd_protected_category),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = { onDeleteCategory(category) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("manage_delete_cat_${category.key}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.cd_delete_category),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_done))
            }
        },
    )

    renamingCategory?.let { targetCategory ->
        RenameCategoryDialog(
            category = targetCategory,
            onDismiss = { renamingCategory = null },
            onConfirm = { newName ->
                onRenameCategory(targetCategory, newName)
                renamingCategory = null
            },
        )
    }
}

@Composable
private fun RenameCategoryDialog(
    category: CategorySpec,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val initialName = category.displayLabel()
    var name by remember(category.key, initialName) { mutableStateOf(initialName) }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.dialog_rename_category_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 28) {
                        name = it
                        if (showError) showError = false
                    }
                },
                label = { Text(stringResource(R.string.field_category_name)) },
                isError = showError,
                supportingText = if (showError) {
                    { Text(stringResource(R.string.error_empty_category_name)) }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_category_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        showError = true
                    } else {
                        onConfirm(trimmed)
                    }
                },
                modifier = Modifier.testTag("rename_category_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
