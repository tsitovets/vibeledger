package com.vibeledger.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Description
import androidx.compose.runtime.LaunchedEffect
import com.vibeledger.BuildConfig
import com.vibeledger.R
import com.vibeledger.data.CategorySpec
import com.vibeledger.data.LedgerBackupCodec
import com.vibeledger.data.LedgerBackupData
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionType
import com.vibeledger.diagnostics.OfflineErrorLogger
import com.vibeledger.i18n.AppLanguage
import com.vibeledger.security.AppLockManager
import com.vibeledger.security.BiometricAvailability
import com.vibeledger.ui.components.AppLockScreen
import com.vibeledger.ui.components.ErrorLogDialog
import com.vibeledger.ui.components.RemovePasswordDialog
import com.vibeledger.ui.components.SetPasswordDialog
import com.vibeledger.ui.components.TransactionEditorSheet
import com.vibeledger.ui.screens.CategorySectionScreen
import com.vibeledger.ui.screens.ChartsScreen
import com.vibeledger.ui.screens.OverviewScreen
import com.vibeledger.ui.theme.AppTheme
import com.vibeledger.ui.theme.EmeraldPrimary
import com.vibeledger.ui.theme.GoldTertiary
import com.vibeledger.ui.theme.OceanPrimary
import com.vibeledger.ui.theme.OceanSecondary
import com.vibeledger.ui.theme.OrangeTertiary
import com.vibeledger.ui.theme.SkyPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class NavDestinationItem(
    val tab: LedgerTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VibeLedgerApp(
    viewModel: LedgerViewModel,
    appLockManager: AppLockManager,
    biometricAvailability: BiometricAvailability,
    biometricStatusMessage: String?,
    onRequestBiometricPrompt: () -> Unit,
    currentLanguage: AppLanguage = AppLanguage.ENGLISH,
    onChangeLanguage: (AppLanguage) -> Unit = {},
    currentTheme: AppTheme = AppTheme.STANDARD,
    onChangeTheme: (AppTheme) -> Unit = {},
) {
    val lockState by appLockManager.state.collectAsStateWithLifecycle()
    val biometricAvailable = biometricAvailability == BiometricAvailability.AVAILABLE

    if (lockState.isPasswordSet && !lockState.isUnlocked) {
        AppLockScreen(
            biometricEnabled = lockState.isBiometricEnabled,
            biometricAvailable = biometricAvailable,
            biometricStatusMessage = biometricStatusMessage,
            onUnlockWithPassword = appLockManager::verifyAndUnlock,
            onRequestBiometricPrompt = onRequestBiometricPrompt,
        )
        return
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val editorSnackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var pendingImportData by remember { mutableStateOf<LedgerBackupData?>(null) }
    var showSetPasswordDialog by remember { mutableStateOf(false) }
    var isChangingPassword by remember { mutableStateOf(false) }
    var showRemovePasswordDialog by remember { mutableStateOf(false) }
    var showErrorLogDialog by remember { mutableStateOf(false) }
    var errorLogText by remember { mutableStateOf("") }
    var hasErrorLogs by remember { mutableStateOf(false) }
    var errorLogSizeBytes by remember { mutableStateOf(0L) }

    val refreshDiagnosticsSnapshot: suspend () -> Unit = {
        val (text, exists, size) = withContext(Dispatchers.IO) {
            Triple(
                OfflineErrorLogger.readLog(context),
                OfflineErrorLogger.hasLogs(context),
                OfflineErrorLogger.getLogSizeBytes(context),
            )
        }
        errorLogText = text
        hasErrorLogs = exists
        errorLogSizeBytes = size
    }

    LaunchedEffect(drawerState.isOpen, showErrorLogDialog) {
        if (drawerState.isOpen || showErrorLogDialog) {
            refreshDiagnosticsSnapshot()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val jsonContent = withContext(Dispatchers.IO) {
                        viewModel.buildBackupJson()
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }
                result.onFailure { error ->
                    withContext(Dispatchers.IO) {
                        OfflineErrorLogger.logError(context, "BackupExport", error)
                    }
                    refreshDiagnosticsSnapshot()
                }

                snackbarHostState.showSnackbar(
                    message = context.getString(
                        if (result.isSuccess) R.string.msg_export_success else R.string.msg_export_error,
                    ),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val parsedResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                            LedgerBackupCodec.readUtf8WithinLimit(stream)
                        } ?: error("Cannot open input stream")
                        LedgerBackupCodec.decode(raw).getOrThrow()
                    }
                }
                parsedResult
                    .onSuccess { data ->
                        pendingImportData = data
                    }
                    .onFailure { error ->
                        withContext(Dispatchers.IO) {
                            OfflineErrorLogger.logError(context, "BackupImport", error)
                        }
                        refreshDiagnosticsSnapshot()
                        snackbarHostState.showSnackbar(
                            message = context.getString(R.string.msg_import_invalid),
                            duration = SnackbarDuration.Short,
                        )
                    }
            }
        }
    }

    val exportErrorLogLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = runCatching {
                    val reportText = withContext(Dispatchers.IO) {
                        OfflineErrorLogger.buildExportText(context)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(reportText.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }
                result.onFailure { error ->
                    withContext(Dispatchers.IO) {
                        OfflineErrorLogger.logError(context, "LogExport", error)
                    }
                    refreshDiagnosticsSnapshot()
                }

                snackbarHostState.showSnackbar(
                    message = context.getString(
                        if (result.isSuccess) R.string.msg_log_exported else R.string.msg_log_export_error,
                    ),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(
                tab = LedgerTab.OVERVIEW,
                labelRes = R.string.nav_overview,
                selectedIcon = Icons.Rounded.AccountBalanceWallet,
                unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                testTag = "nav_overview",
            ),
            NavDestinationItem(
                tab = LedgerTab.EXPENSES,
                labelRes = R.string.nav_expenses,
                selectedIcon = Icons.Rounded.ArrowUpward,
                unselectedIcon = Icons.Outlined.ArrowUpward,
                testTag = "nav_expenses",
            ),
            NavDestinationItem(
                tab = LedgerTab.INCOME,
                labelRes = R.string.nav_income,
                selectedIcon = Icons.Rounded.ArrowDownward,
                unselectedIcon = Icons.Outlined.ArrowDownward,
                testTag = "nav_income",
            ),
            NavDestinationItem(
                tab = LedgerTab.CHARTS,
                labelRes = R.string.nav_charts,
                selectedIcon = Icons.Rounded.PieChart,
                unselectedIcon = Icons.Outlined.PieChart,
                testTag = "nav_charts",
            ),
        )
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    if (!drawerState.isOpen && uiState.selectedTab != LedgerTab.OVERVIEW) {
        BackHandler {
            viewModel.selectTab(LedgerTab.OVERVIEW)
        }
    }

    val handleDeleteWithUndo: (TransactionEntity) -> Unit = { tx ->
        viewModel.deleteTransaction(tx)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.msg_transaction_deleted),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreTransaction(tx)
            }
        }
    }

    val showSavedFeedback: () -> Unit = {
        scope.launch {
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.msg_transaction_saved),
                duration = SnackbarDuration.Short,
            )
        }
    }

    val handleDeleteCategory: (CategorySpec) -> Unit = { category ->
        if (viewModel.deleteCategory(category)) {
            scope.launch {
                val messageRes = if (category.type == TransactionType.EXPENSE) {
                    R.string.msg_category_deleted_expense
                } else {
                    R.string.msg_category_deleted_income
                }
                editorSnackbarHostState.showSnackbar(
                    message = context.getString(messageRes),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    val handleRenameCategory: (CategorySpec, String) -> Unit = { category, newName ->
        if (viewModel.renameCategory(category, newName)) {
            scope.launch {
                editorSnackbarHostState.showSnackbar(
                    message = context.getString(R.string.msg_category_renamed),
                    duration = SnackbarDuration.Short,
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = uiState.editorSheetState is EditorSheetState.Closed,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .width(300.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.menu_version_badge,
                                        BuildConfig.VERSION_NAME,
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("menu_app_version"),
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.menu_subtitle_local, uiState.totalStoredCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.menu_title_data),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )

                    NavigationDrawerItem(
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.menu_export_db),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.menu_export_db_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.FileUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            appLockManager.suppressNextAutoLock()
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportLauncher.launch("vibeledger_backup_$dateStamp.json")
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("menu_export_db"),
                    )

                    NavigationDrawerItem(
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.menu_import_db),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.menu_import_db_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            appLockManager.suppressNextAutoLock()
                            importLauncher.launch(arrayOf("*/*"))
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("menu_import_db"),
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.menu_title_security),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )

                    if (!lockState.isPasswordSet) {
                        NavigationDrawerItem(
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.menu_set_password),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_set_password_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                isChangingPassword = false
                                showSetPasswordDialog = true
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                unselectedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("menu_set_password"),
                        )
                    } else {
                        if (biometricAvailable) {
                            NavigationDrawerItem(
                                label = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.menu_biometric_login),
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            Text(
                                                text = stringResource(R.string.menu_biometric_login_sub),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = lockState.isBiometricEnabled,
                                            onCheckedChange = { enabled ->
                                                appLockManager.setBiometricEnabled(enabled)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        message = context.getString(
                                                            if (enabled) {
                                                                R.string.msg_biometric_enabled
                                                            } else {
                                                                R.string.msg_biometric_disabled
                                                            },
                                                        ),
                                                        duration = SnackbarDuration.Short,
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("menu_biometric_switch"),
                                        )
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Fingerprint,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                },
                                selected = false,
                                onClick = {
                                    val next = !lockState.isBiometricEnabled
                                    appLockManager.setBiometricEnabled(next)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = context.getString(
                                                if (next) {
                                                    R.string.msg_biometric_enabled
                                                } else {
                                                    R.string.msg_biometric_disabled
                                                },
                                            ),
                                            duration = SnackbarDuration.Short,
                                        )
                                    }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    unselectedContainerColor = MaterialTheme.colorScheme.surface,
                                ),
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .testTag("menu_biometric_item"),
                            )
                        }

                        NavigationDrawerItem(
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.menu_change_password),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_change_password_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                isChangingPassword = true
                                showSetPasswordDialog = true
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                unselectedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("menu_change_password"),
                        )

                        NavigationDrawerItem(
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.menu_remove_password),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_remove_password_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.LockOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showRemovePasswordDialog = true
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                unselectedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("menu_remove_password"),
                        )

                        NavigationDrawerItem(
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.menu_lock_now),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = stringResource(R.string.menu_lock_now_sub),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch {
                                    drawerState.close()
                                    appLockManager.lockNow()
                                }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                unselectedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                                .testTag("menu_lock_now"),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Palette,
                            contentDescription = stringResource(R.string.cd_app_theme),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.menu_title_theme),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeOptionCard(
                            title = stringResource(R.string.theme_standard),
                            subtitle = stringResource(R.string.theme_standard_sub),
                            primarySwatch = EmeraldPrimary,
                            secondarySwatch = GoldTertiary,
                            selected = currentTheme == AppTheme.STANDARD,
                            onClick = { onChangeTheme(AppTheme.STANDARD) },
                            modifier = Modifier.testTag("menu_theme_standard"),
                        )
                        ThemeOptionCard(
                            title = stringResource(R.string.theme_sky_orange),
                            subtitle = stringResource(R.string.theme_sky_orange_sub),
                            primarySwatch = SkyPrimary,
                            secondarySwatch = OrangeTertiary,
                            selected = currentTheme == AppTheme.SKY_ORANGE,
                            onClick = { onChangeTheme(AppTheme.SKY_ORANGE) },
                            modifier = Modifier.testTag("menu_theme_sky_orange"),
                        )
                        ThemeOptionCard(
                            title = stringResource(R.string.theme_ocean_breeze),
                            subtitle = stringResource(R.string.theme_ocean_breeze_sub),
                            primarySwatch = OceanPrimary,
                            secondarySwatch = OceanSecondary,
                            selected = currentTheme == AppTheme.OCEAN_BREEZE,
                            onClick = { onChangeTheme(AppTheme.OCEAN_BREEZE) },
                            modifier = Modifier.testTag("menu_theme_ocean_breeze"),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.menu_title_language),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Language,
                                contentDescription = stringResource(R.string.cd_app_language),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.menu_app_language),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }

                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            val languages = AppLanguage.entries
                            languages.forEachIndexed { index, language ->
                                val labelRes = when (language) {
                                    AppLanguage.RUSSIAN -> R.string.lang_russian
                                    AppLanguage.ENGLISH -> R.string.lang_english
                                }
                                val tag = when (language) {
                                    AppLanguage.RUSSIAN -> "menu_lang_ru"
                                    AppLanguage.ENGLISH -> "menu_lang_en"
                                }
                                SegmentedButton(
                                    selected = currentLanguage == language,
                                    onClick = {
                                        if (currentLanguage != language) {
                                            onChangeLanguage(language)
                                        }
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = index,
                                        count = languages.size,
                                    ),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                        inactiveContentColor = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(tag),
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = stringResource(R.string.menu_title_diagnostics),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    )

                    val errorLogSubtitle = if (hasErrorLogs) {
                        stringResource(
                            R.string.menu_error_log_size_sub,
                            Formatter.formatShortFileSize(context, errorLogSizeBytes),
                        )
                    } else {
                        stringResource(R.string.menu_error_log_empty_sub)
                    }

                    NavigationDrawerItem(
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.menu_error_log),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = errorLogSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasErrorLogs) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.BugReport,
                                contentDescription = null,
                                tint = if (hasErrorLogs) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch {
                                refreshDiagnosticsSnapshot()
                                drawerState.close()
                                showErrorLogDialog = true
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("menu_error_log"),
                    )

                    NavigationDrawerItem(
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.menu_export_log),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.menu_export_log_sub),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            appLockManager.suppressNextAutoLock()
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportErrorLogLauncher.launch("vibeledger_errors_$dateStamp.txt")
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("menu_export_error_log"),
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            },
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        CenterAlignedTopAppBar(
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("menu_drawer_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = stringResource(R.string.cd_open_menu),
                                    )
                                }
                            },
                            title = {
                                val titleText = when (uiState.selectedTab) {
                                    LedgerTab.OVERVIEW -> stringResource(R.string.app_name)
                                    LedgerTab.EXPENSES -> stringResource(R.string.nav_expenses)
                                    LedgerTab.INCOME -> stringResource(R.string.nav_income)
                                    LedgerTab.CHARTS -> stringResource(R.string.nav_charts)
                                }
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            Column {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                ) {
                                    navItems.forEach { item ->
                                        val selected = uiState.selectedTab == item.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(item.tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                    contentDescription = stringResource(item.labelRes),
                                                )
                                            },
                                            label = { Text(stringResource(item.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            ),
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight(),
                            ) {
                                navItems.forEach { item ->
                                    val selected = uiState.selectedTab == item.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(item.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = stringResource(item.labelRes),
                                            )
                                        },
                                        label = { Text(stringResource(item.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        ),
                                        modifier = Modifier.testTag(item.testTag),
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (uiState.selectedTab) {
                                LedgerTab.OVERVIEW -> OverviewScreen(
                                    uiState = uiState,
                                    onSelectTimeFilter = viewModel::setTimeFilter,
                                    onSelectBreakdownType = viewModel::setBreakdownType,
                                    onOpenAddTransaction = { viewModel.openAddSheet(TransactionType.EXPENSE) },
                                    onEditTransaction = viewModel::openEditSheet,
                                    onDeleteTransaction = handleDeleteWithUndo,
                                )

                                LedgerTab.EXPENSES -> CategorySectionScreen(
                                    type = TransactionType.EXPENSE,
                                    sectionPeriod = uiState.sectionPeriod,
                                    onSelectSectionPeriod = viewModel::setSectionPeriod,
                                    onStepSectionPeriod = viewModel::stepSectionPeriod,
                                    customCategories = uiState.customCategories,
                                    categoryOverrides = uiState.categoryOverrides,
                                    totalCents = uiState.sectionExpenseTotalCents,
                                    transactions = uiState.expenseTransactions,
                                    breakdown = uiState.sectionExpenseBreakdown,
                                    selectedCategoryFilter = uiState.selectedExpenseCategoryFilter,
                                    onToggleCategoryFilter = viewModel::toggleExpenseCategoryFilter,
                                    onEditTransaction = viewModel::openEditSheet,
                                    onDeleteTransaction = handleDeleteWithUndo,
                                )

                                LedgerTab.INCOME -> CategorySectionScreen(
                                    type = TransactionType.INCOME,
                                    sectionPeriod = uiState.sectionPeriod,
                                    onSelectSectionPeriod = viewModel::setSectionPeriod,
                                    onStepSectionPeriod = viewModel::stepSectionPeriod,
                                    customCategories = uiState.customCategories,
                                    categoryOverrides = uiState.categoryOverrides,
                                    totalCents = uiState.sectionIncomeTotalCents,
                                    transactions = uiState.incomeTransactions,
                                    breakdown = uiState.sectionIncomeBreakdown,
                                    selectedCategoryFilter = uiState.selectedIncomeCategoryFilter,
                                    onToggleCategoryFilter = viewModel::toggleIncomeCategoryFilter,
                                    onEditTransaction = viewModel::openEditSheet,
                                    onDeleteTransaction = handleDeleteWithUndo,
                                )

                                LedgerTab.CHARTS -> ChartsScreen(
                                    uiState = uiState,
                                    onSelectSectionPeriod = viewModel::setSectionPeriod,
                                    onStepSectionPeriod = viewModel::stepSectionPeriod,
                                    onOpenAddTransaction = { viewModel.openAddSheet(TransactionType.EXPENSE) },
                                )
                            }
                        }
                    }
                }

                pendingImportData?.let { importData ->
                    AlertDialog(
                        onDismissRequest = { pendingImportData = null },
                        containerColor = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(24.dp),
                        title = {
                            Text(
                                text = stringResource(R.string.dialog_import_title),
                                style = MaterialTheme.typography.headlineMedium,
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(
                                    R.string.dialog_import_summary,
                                    importData.transactions.size,
                                    importData.customCategories.size,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    viewModel.restoreBackup(importData) { count ->
                                        pendingImportData = null
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = context.getString(R.string.msg_import_success, count),
                                                duration = SnackbarDuration.Short,
                                            )
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("import_replace_button"),
                            ) {
                                Text(stringResource(R.string.action_import_replace))
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { pendingImportData = null },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Text(stringResource(R.string.action_cancel))
                            }
                        },
                    )
                }

                if (showSetPasswordDialog) {
                    SetPasswordDialog(
                        isChangingExisting = isChangingPassword,
                        initialBiometricEnabled = lockState.isBiometricEnabled,
                        biometricAvailability = biometricAvailability,
                        onVerifyCurrentPassword = appLockManager::verifyPassword,
                        onDismiss = { showSetPasswordDialog = false },
                        onSavePassword = { newPassword, enableBiometric ->
                            val wasChanging = isChangingPassword
                            if (appLockManager.setPassword(newPassword, enableBiometric)) {
                                showSetPasswordDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = context.getString(
                                            if (wasChanging) {
                                                R.string.msg_password_changed
                                            } else {
                                                R.string.msg_password_set
                                            },
                                        ),
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            }
                        },
                    )
                }

                if (showRemovePasswordDialog) {
                    RemovePasswordDialog(
                        onDismiss = { showRemovePasswordDialog = false },
                        onConfirmRemove = { currentPassword ->
                            val removed = appLockManager.removePassword(currentPassword)
                            if (removed) {
                                showRemovePasswordDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar(
                                        message = context.getString(R.string.msg_password_removed),
                                        duration = SnackbarDuration.Short,
                                    )
                                }
                            }
                            removed
                        },
                    )
                }

                if (showErrorLogDialog) {
                    ErrorLogDialog(
                        logText = errorLogText,
                        hasLogs = hasErrorLogs,
                        onCopy = {
                            scope.launch {
                                val exportText = withContext(Dispatchers.IO) {
                                    OfflineErrorLogger.buildExportText(context)
                                }
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText("VibeLedger error log", exportText),
                                )
                                snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.msg_log_copied),
                                    duration = SnackbarDuration.Short,
                                )
                            }
                        },
                        onExport = {
                            appLockManager.suppressNextAutoLock()
                            val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                            exportErrorLogLauncher.launch("vibeledger_errors_$dateStamp.txt")
                        },
                        onClear = {
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    OfflineErrorLogger.clearLogs(context)
                                }
                                refreshDiagnosticsSnapshot()
                                snackbarHostState.showSnackbar(
                                    message = context.getString(R.string.msg_log_cleared),
                                    duration = SnackbarDuration.Short,
                                )
                            }
                        },
                        onDismiss = { showErrorLogDialog = false },
                    )
                }
            }
        }

        TransactionEditorSheet(
            state = uiState.editorSheetState,
            expenseCategories = uiState.expenseCategories,
            incomeCategories = uiState.incomeCategories,
            customCategories = uiState.customCategories,
            onCreateCustomCategory = { type, name, iconKey, colorArgb, onCreated ->
                viewModel.addCustomCategory(type, name, iconKey, colorArgb) { newKey ->
                    onCreated(newKey)
                    scope.launch {
                        editorSnackbarHostState.showSnackbar(
                            message = context.getString(R.string.msg_category_created),
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            },
            onDeleteCustomCategory = viewModel::deleteCustomCategory,
            onRenameCategory = handleRenameCategory,
            onDeleteCategory = handleDeleteCategory,
            onDismiss = viewModel::closeSheet,
            onSave = { existingId, type, categoryKey, amountCents, note, timestampMillis ->
                viewModel.saveTransaction(
                    existingId = existingId,
                    type = type,
                    categoryKey = categoryKey,
                    amountCents = amountCents,
                    note = note,
                    timestampMillis = timestampMillis,
                )
                showSavedFeedback()
            },
            onDelete = handleDeleteWithUndo,
            snackbarHostState = editorSnackbarHostState,
        )
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    subtitle: String,
    primarySwatch: Color,
    secondarySwatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.width(34.dp).height(24.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(primarySwatch),
                )
                Box(
                    modifier = Modifier
                        .offset(x = 12.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(secondarySwatch),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

