package com.vibeledger.ui.components

import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.vibeledger.R
import com.vibeledger.data.CategorySpec
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionType
import com.vibeledger.ui.EditorSheetState
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.theme.LocalFinanceColors

@Composable
fun TransactionEditorSheet(
    state: EditorSheetState,
    expenseCategories: List<CategorySpec>,
    incomeCategories: List<CategorySpec>,
    customCategories: List<CustomCategoryEntity>,
    onCreateCustomCategory: (
        type: TransactionType,
        name: String,
        iconKey: String,
        colorArgb: Long,
        onCreated: (String) -> Unit,
    ) -> Unit,
    onDeleteCustomCategory: (CustomCategoryEntity) -> Unit,
    onRenameCategory: (CategorySpec, String) -> Unit,
    onDeleteCategory: (CategorySpec) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        type: TransactionType,
        categoryKey: String,
        amountCents: Long,
        note: String,
        timestampMillis: Long,
    ) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
) {
    if (state is EditorSheetState.Closed) return

    val financeColors = LocalFinanceColors.current
    val editingTransaction = (state as? EditorSheetState.Edit)?.transaction

    var selectedType by remember(state) {
        mutableStateOf(
            when (state) {
                is EditorSheetState.Add -> state.initialType
                is EditorSheetState.Edit -> state.transaction.type
                EditorSheetState.Closed -> TransactionType.EXPENSE
            },
        )
    }

    val categories = if (selectedType == TransactionType.EXPENSE) {
        expenseCategories
    } else {
        incomeCategories
    }

    var selectedCategoryKey by remember(state, selectedType) {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.type == selectedType) {
                editingTransaction.categoryKey
            } else {
                categories.first().key
            },
        )
    }

    LaunchedEffect(categories) {
        if (categories.none { it.key == selectedCategoryKey }) {
            selectedCategoryKey = categories.first().key
        }
    }

    var amountText by remember(state) {
        mutableStateOf(
            if (editingTransaction != null) {
                Formatters.centsToInputString(editingTransaction.amountCents)
            } else {
                ""
            },
        )
    }
    var noteText by remember(state) {
        mutableStateOf(editingTransaction?.note?.take(Formatters.MAX_NOTE_LENGTH) ?: "")
    }
    var timestampMillis by remember(state) {
        mutableLongStateOf(editingTransaction?.timestampMillis ?: System.currentTimeMillis())
    }
    var showAmountError by remember(state) { mutableStateOf(false) }
    var createCategoryInitialType by remember { mutableStateOf<TransactionType?>(null) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }

    val accentColor = if (selectedType == TransactionType.EXPENSE) {
        financeColors.expense
    } else {
        financeColors.income
    }

    val sheetTitle = when {
        editingTransaction != null -> stringResource(R.string.sheet_title_edit)
        selectedType == TransactionType.EXPENSE -> stringResource(R.string.sheet_title_add_expense)
        else -> stringResource(R.string.sheet_title_add_income)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val view = LocalView.current
        val surfaceColor = MaterialTheme.colorScheme.surface
        val useDarkSystemIcons = surfaceColor.luminance() > 0.5f
        SideEffect {
            val dialogWindow = (view.parent as? DialogWindowProvider)?.window
            if (dialogWindow != null) {
                dialogWindow.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                )
                dialogWindow.setDimAmount(0f)
                WindowCompat.getInsetsController(dialogWindow, view).apply {
                    isAppearanceLightStatusBars = useDarkSystemIcons
                    isAppearanceLightNavigationBars = useDarkSystemIcons
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = surfaceColor,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {

                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth(),
                    ) {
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
                                modifier = Modifier.testTag("sheet_type_${type.name.lowercase()}"),
                            ) {
                                Text(label)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = Formatters.sanitizeDecimalInput(it)
                            if (showAmountError) showAmountError = false
                        },
                        label = { Text(stringResource(R.string.field_amount)) },
                        placeholder = { Text(stringResource(R.string.field_amount_placeholder)) },
                        isError = showAmountError,
                        supportingText = if (showAmountError) {
                            { Text(stringResource(R.string.error_invalid_amount)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_amount_input"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.field_select_category),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { showManageCategoriesDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sheet_manage_categories_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.action_manage_categories),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    CategoryChipSelector(
                        categories = categories,
                        selectedKey = selectedCategoryKey,
                        onSelectCategory = { selectedCategoryKey = it },
                        onAddCustomCategory = { createCategoryInitialType = selectedType },
                    )

                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(Formatters.MAX_NOTE_LENGTH) },
                        label = { Text(stringResource(R.string.field_note)) },
                        placeholder = { Text(stringResource(R.string.field_note_placeholder)) },
                        supportingText = {
                            androidx.compose.foundation.layout.Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                Text(
                                    text = "${noteText.length}/${Formatters.MAX_NOTE_LENGTH}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_note_input"),
                    )

                    // Date & time selectors
                    DateTimePickerRow(
                        timestampMillis = timestampMillis,
                        onTimestampChange = { timestampMillis = it },
                        tagPrefix = "sheet",
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                Row(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (editingTransaction != null) {
                        OutlinedButton(
                            onClick = { onDelete(editingTransaction) },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("sheet_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_transaction),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete))
                        }
                    }

                    Button(
                        onClick = {
                            val cents = Formatters.parseAmountToCents(amountText)
                            if (cents == null) {
                                showAmountError = true
                            } else {
                                onSave(
                                    editingTransaction?.id,
                                    selectedType,
                                    selectedCategoryKey,
                                    cents,
                                    noteText,
                                    timestampMillis,
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("sheet_save_button"),
                    ) {
                        Text(
                            text = if (editingTransaction != null) {
                                stringResource(R.string.action_update)
                            } else {
                                stringResource(R.string.action_save)
                            },
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }

    if (showManageCategoriesDialog) {
        ManageCategoriesDialog(
            initialType = selectedType,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            onRenameCategory = onRenameCategory,
            onDeleteCategory = onDeleteCategory,
            onOpenCreateCategory = { targetType ->
                showManageCategoriesDialog = false
                createCategoryInitialType = targetType
            },
            onDismiss = { showManageCategoriesDialog = false },
        )
    }

    createCategoryInitialType?.let { initialType ->
        CreateCategoryDialog(
            initialType = initialType,
            existingCustomCategories = customCategories,
            onDismiss = { createCategoryInitialType = null },
            onCreate = { createdType, name, iconKey, colorArgb ->
                onCreateCustomCategory(createdType, name, iconKey, colorArgb) { newKey ->
                    selectedType = createdType
                    selectedCategoryKey = newKey
                    createCategoryInitialType = null
                }
            },
            onDeleteCustomCategory = onDeleteCustomCategory,
        )
    }
}
