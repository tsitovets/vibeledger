package com.vibeledger

import android.content.Context
import androidx.activity.result.contract.ActivityResultContracts
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.LedgerBackupCodec
import com.vibeledger.data.LedgerCategories
import com.vibeledger.data.LedgerDatabase
import com.vibeledger.data.TransactionEntity
import com.vibeledger.data.TransactionRepository
import com.vibeledger.data.TransactionType
import com.vibeledger.diagnostics.OfflineErrorLogger
import com.vibeledger.i18n.AppLanguage
import com.vibeledger.i18n.AppLanguageManager
import com.vibeledger.security.AppLockManager
import com.vibeledger.ui.EditorSheetState
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.LedgerTab
import com.vibeledger.ui.LedgerSummary
import com.vibeledger.ui.LedgerViewModel
import com.vibeledger.ui.PeriodFilter
import com.vibeledger.ui.TimeFilter
import com.vibeledger.ui.theme.AppTheme
import com.vibeledger.ui.theme.AppThemeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Integration tests covering Room persistence, backup serialization, ViewModel
 * period filtering, localization resources, and app lock security.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerIntegrationTest {

    private lateinit var database: LedgerDatabase
    private lateinit var repository: TransactionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TransactionRepository(
            transactionDao = database.transactionDao(),
            customCategoryDao = database.customCategoryDao(),
            hiddenCategoryDao = database.hiddenCategoryDao(),
            categoryOverrideDao = database.categoryOverrideDao(),
            database = database,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app name matches VibeLedger`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("VibeLedger", appName)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `default standard categories contain only exp_other for expenses and inc_other labeled Другое for income`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(listOf("exp_other"), LedgerCategories.expenseCategories.map { it.key })
        assertEquals(listOf("inc_other"), LedgerCategories.incomeCategories.map { it.key })
        assertEquals("Другое", context.getString(R.string.cat_exp_other))
        assertEquals("Другое", context.getString(R.string.cat_inc_other))
    }

    @Test
    fun `local storage persists income and expenses and computes net balance`() = runTest {
        repository.insert(
            TransactionEntity(
                type = TransactionType.INCOME,
                categoryKey = "inc_other",
                amountCents = 2500_00L,
                note = "Paycheck",
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "health",
                amountCents = 45_50L,
                note = "Pharmacy",
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "exp_other",
                amountCents = 18_25L,
                note = "Other",
            ),
        )

        val stored = repository.allTransactions.first()
        assertEquals(3, stored.size)

        val totalIncome = stored.filter { it.type == TransactionType.INCOME }.sumOf { it.amountCents }
        val totalExpense = stored.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
        val summary = LedgerSummary(totalIncomeCents = totalIncome, totalExpenseCents = totalExpense)

        assertEquals(2500_00L, summary.totalIncomeCents)
        assertEquals(63_75L, summary.totalExpenseCents)
        assertEquals(2436_25L, summary.netBalanceCents)
    }

    @Test
    fun `amount parser validates positive decimals and rejects invalid input`() {
        assertEquals(1250L, Formatters.parseAmountToCents("12.50"))
        assertEquals(99L, Formatters.parseAmountToCents("0.99"))
        assertNull(Formatters.parseAmountToCents("0"))
        assertNull(Formatters.parseAmountToCents("-5.00"))
        assertNull(Formatters.parseAmountToCents(""))
    }

    @Test
    fun `expense breakdown computes accurate category shares for pie chart`() = runTest {
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "health",
                amountCents = 75_00L,
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "exp_other",
                amountCents = 25_00L,
            ),
        )

        val expenses = repository.allTransactions.first()
        val total = expenses.sumOf { it.amountCents }
        val byCategory = expenses.groupBy { it.categoryKey }
        val healthShare = byCategory["health"]!!.sumOf { it.amountCents }.toFloat() / total.toFloat()
        val otherShare = byCategory["exp_other"]!!.sumOf { it.amountCents }.toFloat() / total.toFloat()

        assertEquals(0.75f, healthShare, 0.001f)
        assertEquals(0.25f, otherShare, 0.001f)
    }

    @Test
    fun `amount formatter outputs signed values without currency code`() {
        val positive = Formatters.formatCurrency(1250L)
        val signedPositive = Formatters.formatCurrency(1250L, showPlusSign = true)
        val negative = Formatters.formatCurrency(-4550L)

        assert(!positive.contains("BYN")) { "Expected no BYN suffix, got $positive" }
        assert(!positive.startsWith("+") && !positive.startsWith("-")) {
            "Expected unsigned amount, got $positive"
        }
        assert(signedPositive.startsWith("+") && !signedPositive.contains("BYN")) {
            "Expected +... without BYN, got $signedPositive"
        }
        assert(negative.startsWith("-") && !negative.contains("BYN")) {
            "Expected -... without BYN, got $negative"
        }
    }

    @Test
    fun `custom calendar range filters transactions inclusively by local day bounds`() = runTest {
        val day1StartUtc = 1_700_000_000_000L
        val day3EndUtc = day1StartUtc + 2L * 24L * 60L * 60L * 1000L
        val localStart = Formatters.utcMidnightToLocalStartOfDay(day1StartUtc)
        val localEnd = Formatters.utcMidnightToLocalEndOfDay(day3EndUtc)

        val insideTs = localStart + 10L * 60L * 60L * 1000L
        val outsideBeforeTs = localStart - 60_000L
        val outsideAfterTs = localEnd + 60_000L

        repository.insert(TransactionEntity(type = TransactionType.EXPENSE, categoryKey = "health", amountCents = 1000L, timestampMillis = insideTs))
        repository.insert(TransactionEntity(type = TransactionType.EXPENSE, categoryKey = "health", amountCents = 2000L, timestampMillis = outsideBeforeTs))
        repository.insert(TransactionEntity(type = TransactionType.EXPENSE, categoryKey = "health", amountCents = 3000L, timestampMillis = outsideAfterTs))

        val filtered = repository.allTransactions.first()
            .filter { it.timestampMillis in localStart..localEnd }

        assertEquals(1, filtered.size)
        assertEquals(1000L, filtered.first().amountCents)
    }

    @Test
    fun `custom categories persist for expense and income and resolve cleanly`() = runTest {
        val customExpense = CustomCategoryEntity(
            key = "custom_expense_pets",
            type = TransactionType.EXPENSE,
            name = "Питомцы",
            iconKey = "pets",
            colorArgb = 0xFFD9822BL,
        )
        val customIncome = CustomCategoryEntity(
            key = "custom_income_cashback",
            type = TransactionType.INCOME,
            name = "Кэшбэк",
            iconKey = "sparkles",
            colorArgb = 0xFF0D7C5DL,
        )
        repository.insertCustomCategory(customExpense)
        repository.insertCustomCategory(customIncome)

        val storedCategories = repository.allCustomCategories.first()
        assertEquals(2, storedCategories.size)

        val resolvedExpense = LedgerCategories.findCategory(
            key = "custom_expense_pets",
            type = TransactionType.EXPENSE,
            customCategories = storedCategories,
        )
        val resolvedIncome = LedgerCategories.findCategory(
            key = "custom_income_cashback",
            type = TransactionType.INCOME,
            customCategories = storedCategories,
        )

        assertEquals("Питомцы", resolvedExpense.customName)
        assertEquals("Кэшбэк", resolvedIncome.customName)
    }

    @Test
    @Config(qualifiers = "ru")
    fun `russian localization strings are present`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Обзор", context.getString(R.string.nav_overview))
        assertEquals("Расходы", context.getString(R.string.nav_expenses))
        assertEquals("Доходы", context.getString(R.string.nav_income))
        assertEquals("Графики", context.getString(R.string.nav_charts))
        assertEquals("Баланс", context.getString(R.string.net_balance_label))
    }

    @Test
    fun `default time filter is ThisMonth`() {
        val viewModel = LedgerViewModel(repository)
        assertEquals(TimeFilter.ThisMonth, viewModel.uiState.value.timeFilter)
    }

    @Test
    fun `database export and import restores transactions and custom categories losslessly`() = runTest {
        repository.insertCustomCategory(
            CustomCategoryEntity(
                key = "custom_exp_pets",
                type = TransactionType.EXPENSE,
                name = "Питомцы",
                iconKey = "pets",
                colorArgb = 0xFFD9822BL,
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "custom_exp_pets",
                amountCents = 3450L,
                note = "Корм",
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.INCOME,
                categoryKey = "inc_other",
                amountCents = 1500_00L,
                note = "Аванс",
            ),
        )

        val backupJson = repository.exportBackupJson()
        val decoded = LedgerBackupCodec.decode(backupJson).getOrThrow()

        assertEquals(2, decoded.transactions.size)
        assertEquals(1, decoded.customCategories.size)

        // Add an extra entry that should be replaced by full restore
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "health",
                amountCents = 500L,
                note = "Лишнее",
            ),
        )
        assertEquals(3, repository.allTransactions.first().size)

        repository.restoreBackup(decoded)

        val restoredTransactions = repository.allTransactions.first()
        val restoredCategories = repository.allCustomCategories.first()
        assertEquals(2, restoredTransactions.size)
        assertEquals(1, restoredCategories.size)
        assertEquals("Питомцы", restoredCategories.first().name)
    }

    @Test
    fun `protected default categories cannot be hidden`() = runTest {
        assertTrue(LedgerCategories.isProtected("exp_other", TransactionType.EXPENSE))
        assertTrue(LedgerCategories.isProtected("inc_other", TransactionType.INCOME))

        repository.hideBuiltInCategory("exp_other", TransactionType.EXPENSE)
        repository.hideBuiltInCategory("inc_other", TransactionType.INCOME)

        val hiddenKeys = repository.allHiddenCategories.first().map { it.key }.toSet()
        assertFalse("exp_other" in hiddenKeys)
        assertFalse("inc_other" in hiddenKeys)

        val visibleExpenses = LedgerCategories.categoriesFor(
            type = TransactionType.EXPENSE,
            hiddenBuiltInKeys = hiddenKeys,
        ).map { it.key }
        val visibleIncome = LedgerCategories.categoriesFor(
            type = TransactionType.INCOME,
            hiddenBuiltInKeys = hiddenKeys,
        ).map { it.key }

        assertTrue("exp_other" in visibleExpenses)
        assertTrue("inc_other" in visibleIncome)
    }

    @Test
    fun `custom categories can be deleted and hidden entries persist across backup restore`() = runTest {
        val customCat = CustomCategoryEntity(
            key = "custom_exp_gym",
            type = TransactionType.EXPENSE,
            name = "Спорт",
            iconKey = "fitness",
            colorArgb = 0xFF0D7C5DL,
        )
        repository.insertCustomCategory(customCat)
        val insertedCustom = repository.allCustomCategories.first().first()
        repository.deleteCustomCategory(insertedCustom)
        assertEquals(0, repository.allCustomCategories.first().size)

        database.hiddenCategoryDao().insertHiddenCategory(
            com.vibeledger.data.HiddenCategoryEntity(key = "legacy_cat", type = TransactionType.EXPENSE),
        )

        val json = repository.exportBackupJson()
        val decoded = LedgerBackupCodec.decode(json).getOrThrow()
        assertEquals(1, decoded.hiddenCategories.size)

        database.hiddenCategoryDao().deleteAllHiddenCategories()
        assertEquals(0, repository.allHiddenCategories.first().size)

        repository.restoreBackup(decoded)
        val restoredHiddenKeys = repository.allHiddenCategories.first().map { it.key }.toSet()
        assertEquals(setOf("legacy_cat"), restoredHiddenKeys)
    }

    @Test
    fun `deleting expense category reassigns all its transactions and balance to exp_other`() = runTest {
        val customExpense = CustomCategoryEntity(
            key = "custom_exp_sport",
            type = TransactionType.EXPENSE,
            name = "Спорт",
            iconKey = "fitness",
            colorArgb = 0xFF0D7C5DL,
        )
        repository.insertCustomCategory(customExpense)
        val insertedCustom = repository.allCustomCategories.first().first()

        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = insertedCustom.key,
                amountCents = 450_00L,
                note = "Абонемент",
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = insertedCustom.key,
                amountCents = 50_00L,
                note = "Вода",
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                categoryKey = "exp_other",
                amountCents = 25_00L,
                note = "Мелочи",
            ),
        )

        repository.deleteCustomCategory(insertedCustom)

        val expenses = repository.allTransactions.first().filter { it.type == TransactionType.EXPENSE }
        assertEquals(0, expenses.count { it.categoryKey == insertedCustom.key })
        assertEquals(3, expenses.count { it.categoryKey == "exp_other" })
        assertEquals(525_00L, expenses.filter { it.categoryKey == "exp_other" }.sumOf { it.amountCents })
    }

    @Test
    fun `deleting income category reassigns all its transactions and balance to inc_other`() = runTest {
        val customIncome = CustomCategoryEntity(
            key = "custom_income_cashback",
            type = TransactionType.INCOME,
            name = "Кэшбэк",
            iconKey = "sparkles",
            colorArgb = 0xFF0D7C5DL,
        )
        repository.insertCustomCategory(customIncome)
        val insertedCustom = repository.allCustomCategories.first().first()

        repository.insert(
            TransactionEntity(
                type = TransactionType.INCOME,
                categoryKey = "inc_other",
                amountCents = 2000_00L,
            ),
        )
        repository.insert(
            TransactionEntity(
                type = TransactionType.INCOME,
                categoryKey = insertedCustom.key,
                amountCents = 40_00L,
            ),
        )

        repository.deleteCustomCategory(insertedCustom)

        val income = repository.allTransactions.first().filter { it.type == TransactionType.INCOME }
        assertEquals(0, income.count { it.categoryKey == insertedCustom.key })
        assertEquals(2, income.count { it.categoryKey == "inc_other" })
        assertEquals(2040_00L, income.filter { it.categoryKey == "inc_other" }.sumOf { it.amountCents })
    }

    @Test
    fun `renaming standard and custom categories updates resolved names and backup`() = runTest {
        repository.insertCustomCategory(
            CustomCategoryEntity(
                key = "custom_exp_pets",
                type = TransactionType.EXPENSE,
                name = "Питомцы",
                iconKey = "pets",
                colorArgb = 0xFFD9822BL,
            ),
        )
        val customSpec = LedgerCategories.fromCustomEntity(repository.allCustomCategories.first().first())
        val standardSpec = LedgerCategories.expenseCategories.first { it.key == "exp_other" }

        repository.renameCategory(standardSpec, "Прочее")
        repository.renameCategory(customSpec, "Коты и собаки")

        val overrides = repository.allCategoryOverrides.first()
        val customCategories = repository.allCustomCategories.first()
        val resolvedExpenses = LedgerCategories.categoriesFor(
            type = TransactionType.EXPENSE,
            customCategories = customCategories,
            categoryOverrides = overrides,
        )

        val renamedOther = resolvedExpenses.first { it.key == "exp_other" }
        assertEquals("Прочее", renamedOther.customName)
        assertFalse(renamedOther.isCustom)

        val renamedCustom = resolvedExpenses.first { it.key == "custom_exp_pets" }
        assertEquals("Коты и собаки", renamedCustom.customName)
        assertTrue(renamedCustom.isCustom)

        val resolvedViaFind = LedgerCategories.findCategory(
            key = "exp_other",
            type = TransactionType.EXPENSE,
            customCategories = customCategories,
            categoryOverrides = overrides,
        )
        assertEquals("Прочее", resolvedViaFind.customName)

        // Verify backup & restore preserves renamed standard categories
        val json = repository.exportBackupJson()
        val decoded = LedgerBackupCodec.decode(json).getOrThrow()
        assertEquals(1, decoded.categoryOverrides.size)

        database.categoryOverrideDao().deleteAllOverrides()
        repository.restoreBackup(decoded)
        assertEquals("Прочее", repository.allCategoryOverrides.first().first().customName)
    }

    @Test
    fun `app lock hashes password with random salt and never stores plaintext`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        val manager = AppLockManager(context)
        assertFalse(manager.hasPassword())
        assertTrue(manager.state.value.isUnlocked)

        assertFalse(manager.setPassword("123", enableBiometric = false))
        assertTrue(manager.setPassword("mySecret99", enableBiometric = true))

        val prefs = context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE)
        val storedHash = prefs.getString(AppLockManager.KEY_PASSWORD_HASH, null)
        assertTrue(!storedHash.isNullOrBlank())
        assertFalse(storedHash!!.contains("mySecret99"))
        assertTrue(storedHash.contains(":"))
        assertTrue(manager.verifyPassword("mySecret99"))
        assertFalse(manager.verifyPassword("wrongPass"))
    }

    @Test
    fun `app lock starts locked on cold start when password is set and unlocks on valid password`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        val firstSession = AppLockManager(context)
        assertTrue(firstSession.setPassword("pass2026", enableBiometric = false))
        assertTrue(firstSession.state.value.isUnlocked)

        val coldStartSession = AppLockManager(context)
        assertTrue(coldStartSession.state.value.isPasswordSet)
        assertFalse(coldStartSession.state.value.isUnlocked)

        assertFalse(coldStartSession.verifyAndUnlock("wrong"))
        assertFalse(coldStartSession.state.value.isUnlocked)

        assertTrue(coldStartSession.verifyAndUnlock("pass2026"))
        assertTrue(coldStartSession.state.value.isUnlocked)
    }

    @Test
    fun `biometric unlock works when enabled and removing password disables protection`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        val manager = AppLockManager(context)
        assertTrue(manager.setPassword("vault42", enableBiometric = true))
        manager.lockNow()
        assertFalse(manager.state.value.isUnlocked)

        manager.unlockWithBiometrics()
        assertTrue(manager.state.value.isUnlocked)

        assertFalse(manager.removePassword("bad_current_password"))
        assertTrue(manager.hasPassword())

        assertTrue(manager.removePassword("vault42"))
        assertFalse(manager.hasPassword())
        assertFalse(manager.state.value.isPasswordSet)
        assertFalse(manager.state.value.isBiometricEnabled)
        assertTrue(manager.state.value.isUnlocked)
    }

    @Test
    fun `auto lock suppression skips picker transition then locks on next background`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        val manager = AppLockManager(context)
        assertTrue(manager.setPassword("pin1234", enableBiometric = false))

        manager.suppressNextAutoLock()
        manager.lockOnBackgroundIfNeeded()
        assertTrue(manager.state.value.isUnlocked)

        manager.lockOnBackgroundIfNeeded()
        assertFalse(manager.state.value.isUnlocked)
    }

    @Test
    fun `MainActivity launches CreateDocument and OpenDocument without 16-bit requestCode crash`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()

        val exportLauncher = activity.activityResultRegistry.register(
            "test_export",
            ActivityResultContracts.CreateDocument("application/json"),
        ) { }
        val importLauncher = activity.activityResultRegistry.register(
            "test_import",
            ActivityResultContracts.OpenDocument(),
        ) { }

        exportLauncher.launch("vibeledger_backup_test.json")
        importLauncher.launch(arrayOf("*/*"))

        val startedExport = org.robolectric.Shadows.shadowOf(activity).nextStartedActivityForResult
        val startedImport = org.robolectric.Shadows.shadowOf(activity).nextStartedActivityForResult
        assertTrue(startedExport != null)
        assertTrue(startedImport != null)
        controller.pause().stop().destroy()
    }

    @Test
    fun `category percentage formatter displays less than 1 percent instead of 0 percent for non-zero amounts`() {
        val healthCents = 36462_00L
        val realEstateCents = 23896_00L
        val smallCategoryCents = 236_00L
        val totalCents = healthCents + realEstateCents + smallCategoryCents

        val healthPct = healthCents.toFloat() / totalCents.toFloat()
        val realEstatePct = realEstateCents.toFloat() / totalCents.toFloat()
        val smallPct = smallCategoryCents.toFloat() / totalCents.toFloat()

        assertEquals("60%", Formatters.formatCategoryPercentage(healthPct, healthCents))
        assertEquals("39%", Formatters.formatCategoryPercentage(realEstatePct, realEstateCents))
        assertEquals("<1%", Formatters.formatCategoryPercentage(smallPct, smallCategoryCents))
        assertEquals("<1%", Formatters.formatCategoryPercentage(0.0001f, 1L))
        assertEquals("0%", Formatters.formatCategoryPercentage(0f, 0L))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `section period defaults to current month and steps backward and forward`() = runTest {
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        val viewModel = LedgerViewModel(repository)
        val collectJob = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }
        try {
            assertEquals(PeriodFilter.Month(0), viewModel.uiState.first { it.isLoaded }.sectionPeriod)

            viewModel.stepSectionPeriod(-1)
            assertEquals(
                PeriodFilter.Month(-1),
                viewModel.uiState.first { it.sectionPeriod == PeriodFilter.Month(-1) }.sectionPeriod,
            )

            viewModel.stepSectionPeriod(1)
            assertEquals(
                PeriodFilter.Month(0),
                viewModel.uiState.first { it.sectionPeriod == PeriodFilter.Month(0) }.sectionPeriod,
            )

            viewModel.setSectionPeriod(PeriodFilter.Year(0))
            viewModel.stepSectionPeriod(-1)
            assertEquals(
                PeriodFilter.Year(-1),
                viewModel.uiState.first { it.sectionPeriod == PeriodFilter.Year(-1) }.sectionPeriod,
            )

            viewModel.setSectionPeriod(PeriodFilter.All)
            assertEquals(
                PeriodFilter.All,
                viewModel.uiState.first { it.sectionPeriod == PeriodFilter.All }.sectionPeriod,
            )
            viewModel.stepSectionPeriod(-1)
            assertEquals(PeriodFilter.All, viewModel.uiState.value.sectionPeriod)
        } finally {
            collectJob.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `backup decode truncates long note and category names, deduplicates categories, and normalizes invalid icons`() {
        val longName = "ОченьДлинноеНазваниеКатегорииСверхЛимита"
        val longNote = "Очень длинная заметка превышающая тридцать символов"
        val rawJson = """
            {
              "app": "VibeLedger",
              "version": 3,
              "customCategories": [
                {
                  "key": "custom_exp_travel",
                  "type": "EXPENSE",
                  "name": "  $longName  ",
                  "iconKey": "unknown_icon_key",
                  "colorArgb": 4279073885
                },
                {
                  "key": "custom_exp_travel",
                  "type": "EXPENSE",
                  "name": "Дубликат",
                  "iconKey": "star",
                  "colorArgb": 4279073885
                }
              ],
              "categoryOverrides": [
                {
                  "key": "exp_other",
                  "type": "EXPENSE",
                  "customName": "  $longName  "
                }
              ],
              "transactions": [
                {
                  "type": "EXPENSE",
                  "categoryKey": "custom_exp_travel",
                  "amountCents": 1500,
                  "note": "  $longNote  ",
                  "timestampMillis": 1700000000000
                }
              ]
            }
        """.trimIndent()

        val decoded = LedgerBackupCodec.decode(rawJson).getOrThrow()
        assertEquals(1, decoded.customCategories.size)
        val cat = decoded.customCategories.first()
        assertEquals(LedgerBackupCodec.MAX_CATEGORY_NAME_LENGTH, cat.name.length)
        assertEquals("star", cat.iconKey)

        assertEquals(1, decoded.categoryOverrides.size)
        assertEquals(LedgerBackupCodec.MAX_CATEGORY_NAME_LENGTH, decoded.categoryOverrides.first().customName.length)

        assertEquals(1, decoded.transactions.size)
        assertEquals(Formatters.MAX_NOTE_LENGTH, decoded.transactions.first().note.length)
        assertEquals("custom_exp_travel", decoded.transactions.first().categoryKey)
    }

    @Test
    fun `backup decode normalizes unknown or cross-type categoryKey to fallback and rejects empty categoryKey`() {
        val rawJson = """
            {
              "app": "VibeLedger",
              "version": 3,
              "customCategories": [
                {
                  "key": "custom_exp_only",
                  "type": "EXPENSE",
                  "name": "Только расход",
                  "iconKey": "star",
                  "colorArgb": 4279073885
                }
              ],
              "transactions": [
                {
                  "type": "EXPENSE",
                  "categoryKey": "nonexistent_legacy_key",
                  "amountCents": 1200,
                  "note": "Старая категория",
                  "timestampMillis": 1700000000000
                },
                {
                  "type": "INCOME",
                  "categoryKey": "custom_exp_only",
                  "amountCents": 5000,
                  "note": "Чужой тип",
                  "timestampMillis": 1700000001000
                }
              ]
            }
        """.trimIndent()

        val decoded = LedgerBackupCodec.decode(rawJson).getOrThrow()
        assertEquals(2, decoded.transactions.size)
        assertEquals("exp_other", decoded.transactions[0].categoryKey)
        assertEquals("inc_other", decoded.transactions[1].categoryKey)

        val emptyKeyJson = """
            {
              "app": "VibeLedger",
              "version": 3,
              "transactions": [
                {
                  "type": "EXPENSE",
                  "categoryKey": "   ",
                  "amountCents": 1200,
                  "note": "Без ключа"
                }
              ]
            }
        """.trimIndent()
        assertTrue(LedgerBackupCodec.decode(emptyKeyJson).isFailure)
    }

    @Test
    fun `backup decode rejects oversized payload, excessive array lengths, and out-of-range amounts`() {
        val baseJson = """
            {
              "app": "VibeLedger",
              "version": 3,
              "transactions": [
                {"type": "EXPENSE", "categoryKey": "exp_other", "amountCents": 100},
                {"type": "EXPENSE", "categoryKey": "exp_other", "amountCents": 200}
              ]
            }
        """.trimIndent()

        assertTrue(LedgerBackupCodec.decode(baseJson, maxBytes = 10L).isFailure)
        assertTrue(LedgerBackupCodec.decode(baseJson, maxTransactions = 1).isFailure)

        val tooLargeAmountJson = """
            {
              "app": "VibeLedger",
              "version": 3,
              "transactions": [
                {
                  "type": "EXPENSE",
                  "categoryKey": "exp_other",
                  "amountCents": ${LedgerBackupCodec.MAX_AMOUNT_CENTS + 1L}
                }
              ]
            }
        """.trimIndent()
        assertTrue(LedgerBackupCodec.decode(tooLargeAmountJson).isFailure)
    }

    @Test
    fun `background auto lock waits one minute before locking while lockNow locks immediately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        var nowMillis = 10_000L
        val manager = AppLockManager(
            context = context,
            clockMillis = { nowMillis },
        )
        assertTrue(manager.setPassword("calc1234", enableBiometric = false))
        assertTrue(manager.state.value.isUnlocked)

        // Quick switch to Calculator (< 1 minute): stays unlocked
        manager.onAppBackgrounded()
        nowMillis += 59_999L
        manager.onAppForegrounded()
        assertTrue(manager.state.value.isUnlocked)

        // Longer absence (>= 1 minute): locks on return
        manager.onAppBackgrounded()
        nowMillis += 60_000L
        manager.onAppForegrounded()
        assertFalse(manager.state.value.isUnlocked)

        // Unlock, suppress next lock (e.g., file picker / language switch) -> stays unlocked even after > 1 min
        assertTrue(manager.verifyAndUnlock("calc1234"))
        manager.suppressNextAutoLock()
        manager.onAppBackgrounded()
        nowMillis += 120_000L
        manager.onAppForegrounded()
        assertTrue(manager.state.value.isUnlocked)

        // Manual "Lock now" locks immediately without waiting
        manager.lockNow()
        assertFalse(manager.state.value.isUnlocked)
    }

    @Test
    fun `offline error logger stores local errors, builds export text with version, and clears`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        OfflineErrorLogger.clearLogs(context)
        assertFalse(OfflineErrorLogger.hasLogs(context))

        OfflineErrorLogger.logError(context, "BackupImport", IllegalArgumentException("Bad JSON"))
        assertTrue(OfflineErrorLogger.hasLogs(context))
        assertTrue(OfflineErrorLogger.getLogSizeBytes(context) > 0L)

        val logText = OfflineErrorLogger.readLog(context)
        assertTrue(logText.contains("BackupImport"))
        assertTrue(logText.contains("Bad JSON"))

        val exported = OfflineErrorLogger.buildExportText(context)
        assertTrue(exported.contains("App version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"))
        assertTrue(exported.contains("Bad JSON"))

        OfflineErrorLogger.clearLogs(context)
        assertFalse(OfflineErrorLogger.hasLogs(context))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `viewModel handles CRUD, undo restore, filters, breakdown, categories, and backup`() = runTest {
        val testDispatcher = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(testDispatcher)
        val viewModel = LedgerViewModel(repository)
        val collectJob = backgroundScope.launch(testDispatcher) {
            viewModel.uiState.collect {}
        }
        try {
            assertEquals(LedgerTab.OVERVIEW, viewModel.uiState.first { it.isLoaded }.selectedTab)

            // Tab, sheet, and breakdown switching
            viewModel.selectTab(LedgerTab.CHARTS)
            viewModel.setBreakdownType(TransactionType.INCOME)
            viewModel.openAddSheet(TransactionType.EXPENSE)
            val sheetOpened = viewModel.uiState.first {
                it.selectedTab == LedgerTab.CHARTS &&
                    it.breakdownType == TransactionType.INCOME &&
                    it.editorSheetState is EditorSheetState.Add
            }
            assertEquals(EditorSheetState.Add(TransactionType.EXPENSE), sheetOpened.editorSheetState)
            viewModel.closeSheet()

            // Create custom expense category and reject blank name
            var createdKey: String? = null
            viewModel.addCustomCategory(TransactionType.EXPENSE, "   ", "star", 0xFF0D7C5DL) {
                createdKey = it
            }
            assertNull(createdKey)

            viewModel.addCustomCategory(TransactionType.EXPENSE, "  Кофе  ", "cafe", 0xFFD9822BL) {
                createdKey = it
            }
            val customSpec = viewModel.uiState.first { state ->
                state.expenseCategories.any { it.key == createdKey }
            }.expenseCategories.first { it.key == createdKey }
            assertEquals("Кофе", customSpec.customName)

            // Protected category cannot be deleted, custom category can be renamed
            val protectedOther = viewModel.uiState.value.expenseCategories.first { it.key == "exp_other" }
            assertFalse(viewModel.deleteCategory(protectedOther))
            assertFalse(viewModel.renameCategory(customSpec, "   "))
            assertTrue(viewModel.renameCategory(customSpec, "Кофейни"))

            // Save two transactions (current month + old month)
            val nowMillis = System.currentTimeMillis()
            val oldMillis = 1_600_000_000_000L
            viewModel.saveTransaction(
                type = TransactionType.EXPENSE,
                categoryKey = customSpec.key,
                amountCents = 450_00L,
                note = "  Латте  ",
                timestampMillis = nowMillis,
            )
            viewModel.saveTransaction(
                type = TransactionType.INCOME,
                categoryKey = "inc_other",
                amountCents = 1_000_00L,
                note = "Старый доход",
                timestampMillis = oldMillis,
            )

            val thisMonthState = viewModel.uiState.first { it.totalStoredCount == 2 }
            // Default filter is ThisMonth, so old income is excluded from overview summary
            assertEquals(450_00L, thisMonthState.summary.totalExpenseCents)
            assertEquals(0L, thisMonthState.summary.totalIncomeCents)

            // Switch to All time -> both appear in summary & breakdown
            viewModel.setTimeFilter(TimeFilter.All)
            val allTimeState = viewModel.uiState.first {
                it.timeFilter == TimeFilter.All && it.summary.totalIncomeCents == 1_000_00L
            }
            assertEquals(550_00L, allTimeState.summary.netBalanceCents)
            assertEquals("Латте", allTimeState.filteredTransactions.first { it.type == TransactionType.EXPENSE }.note)

            // Category filter toggling & clearing when sectionPeriod changes
            viewModel.toggleExpenseCategoryFilter(customSpec.key)
            val filteredExpenseState = viewModel.uiState.first {
                it.selectedExpenseCategoryFilter == customSpec.key
            }
            assertEquals(1, filteredExpenseState.expenseTransactions.size)

            viewModel.toggleExpenseCategoryFilter(customSpec.key)
            assertNull(
                viewModel.uiState.first { it.selectedExpenseCategoryFilter == null }
                    .selectedExpenseCategoryFilter,
            )

            // Edit & delete currently edited transaction -> sheet closes automatically, restore works
            val targetTx = allTimeState.filteredTransactions.first { it.type == TransactionType.EXPENSE }
            viewModel.openEditSheet(targetTx)
            viewModel.uiState.first { it.editorSheetState is EditorSheetState.Edit }

            viewModel.deleteTransaction(targetTx)
            val afterDelete = viewModel.uiState.first {
                it.totalStoredCount == 1 && it.editorSheetState == EditorSheetState.Closed
            }
            assertEquals(0L, afterDelete.summary.totalExpenseCents)

            viewModel.restoreTransaction(targetTx.copy(id = 0L))
            viewModel.uiState.first { it.totalStoredCount == 2 }

            // Delete custom category while filter is active -> filter clears and balance moves to exp_other
            viewModel.toggleExpenseCategoryFilter(customSpec.key)
            viewModel.uiState.first { it.selectedExpenseCategoryFilter == customSpec.key }
            assertTrue(viewModel.deleteCategory(customSpec))
            val afterCatDelete = viewModel.uiState.first { state ->
                state.selectedExpenseCategoryFilter == null &&
                    state.expenseCategories.none { cat -> cat.key == customSpec.key } &&
                    state.filteredTransactions.firstOrNull { tx -> tx.type == TransactionType.EXPENSE }?.categoryKey == "exp_other"
            }
            assertEquals("exp_other", afterCatDelete.filteredTransactions.first { it.type == TransactionType.EXPENSE }.categoryKey)

            // Backup export & restore via ViewModel
            val exportedJson = viewModel.buildBackupJson()
            val decoded = LedgerBackupCodec.decode(exportedJson).getOrThrow()
            var restoredCount = -1
            viewModel.restoreBackup(decoded) { restoredCount = it }
            val finalState = viewModel.uiState.first { restoredCount == 2 && it.totalStoredCount == 2 }
            assertEquals(2, finalState.totalStoredCount)
        } finally {
            collectJob.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `theme and language managers persist settings and wrapContext switches resource locale`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppThemeManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences(AppLanguageManager.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()

        assertEquals(AppTheme.STANDARD, AppThemeManager.getTheme(context))
        AppThemeManager.setTheme(context, AppTheme.OCEAN_BREEZE)
        assertEquals(AppTheme.OCEAN_BREEZE, AppThemeManager.getTheme(context))
        AppThemeManager.setTheme(context, AppTheme.SKY_ORANGE)
        assertEquals(AppTheme.SKY_ORANGE, AppThemeManager.getTheme(context))

        assertEquals(AppLanguage.ENGLISH, AppLanguageManager.getLanguage(context))
        val defaultWrapped = AppLanguageManager.wrapContext(context)
        assertEquals("Overview", defaultWrapped.getString(R.string.nav_overview))

        AppLanguageManager.setLanguage(context, AppLanguage.RUSSIAN)
        assertEquals(AppLanguage.RUSSIAN, AppLanguageManager.getLanguage(context))
        assertEquals(AppLanguage.RUSSIAN, Formatters.getLanguage())
        val ruWrapped = AppLanguageManager.wrapContext(context)
        assertEquals("Обзор", ruWrapped.getString(R.string.nav_overview))

        AppLanguageManager.setLanguage(context, AppLanguage.ENGLISH)
        assertEquals(AppLanguage.ENGLISH, Formatters.getLanguage())
        val enWrapped = AppLanguageManager.wrapContext(context)
        assertEquals("Overview", enWrapped.getString(R.string.nav_overview))
    }

    @Test
    fun `app lock rejects malformed hashes and ignores biometric actions when disabled or unset`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(AppLockManager.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val manager = AppLockManager(context)
        // Without password, biometric toggle is ignored
        manager.setBiometricEnabled(true)
        assertFalse(manager.state.value.isBiometricEnabled)

        assertTrue(manager.setPassword("pass1234", enableBiometric = false))
        manager.lockNow()
        assertFalse(manager.state.value.isUnlocked)
        // Biometrics disabled -> unlockWithBiometrics is a no-op
        manager.unlockWithBiometrics()
        assertFalse(manager.state.value.isUnlocked)

        // Enabling biometrics later updates state and allows biometric unlock
        assertTrue(manager.verifyAndUnlock("pass1234"))
        manager.setBiometricEnabled(true)
        assertTrue(manager.state.value.isBiometricEnabled)
        manager.lockNow()
        manager.unlockWithBiometrics()
        assertTrue(manager.state.value.isUnlocked)

        // clearAutoLockSuppression cancels prior suppressNextAutoLock
        manager.suppressNextAutoLock()
        manager.clearAutoLockSuppression()
        manager.lockOnBackgroundIfNeeded()
        assertFalse(manager.state.value.isUnlocked)

        // Malformed stored hashes never authenticate
        prefs.edit().putString(AppLockManager.KEY_PASSWORD_HASH, "no_delimiter").commit()
        assertFalse(manager.verifyPassword("pass1234"))
        prefs.edit().putString(AppLockManager.KEY_PASSWORD_HASH, "%%%:%%%").commit()
        assertFalse(manager.verifyPassword("pass1234"))
    }

    @Test
    fun `backup codec rejects invalid app, empty JSON, bad types, non-positive amounts, and strips protected hidden keys`() {
        assertTrue(LedgerBackupCodec.decode("").isFailure)
        assertTrue(LedgerBackupCodec.decode("""{"app":"OtherApp","transactions":[]}""").isFailure)
        assertTrue(
            LedgerBackupCodec.decode(
                """{"app":"VibeLedger","transactions":[{"type":"EXPENSE","categoryKey":"exp_other","amountCents":0}]}""",
            ).isFailure,
        )
        assertTrue(
            LedgerBackupCodec.decode(
                """{"app":"VibeLedger","transactions":[{"type":"TRANSFER","categoryKey":"exp_other","amountCents":100}]}""",
            ).isFailure,
        )
        assertTrue(
            LedgerBackupCodec.decode(
                """{"app":"VibeLedger","customCategories":[{"key":"","type":"EXPENSE","name":"Test"}],"transactions":[]}""",
            ).isFailure,
        )

        // Optional arrays omitted and protected hidden keys ignored
        val minimalValid = """
            {
              "app": "VibeLedger",
              "hiddenCategories": [
                {"key": "exp_other", "type": "EXPENSE"},
                {"key": "inc_other", "type": "INCOME"},
                {"key": "old_hidden", "type": "EXPENSE"}
              ],
              "transactions": [
                {"type": "INCOME", "categoryKey": "inc_other", "amountCents": 2500}
              ]
            }
        """.trimIndent()
        val decoded = LedgerBackupCodec.decode(minimalValid).getOrThrow()
        assertEquals(1, decoded.transactions.size)
        assertEquals(listOf("old_hidden"), decoded.hiddenCategories.map { it.key })
    }

    @Test
    fun `database migrations from v1 through v5 create tables, preserve transactions, and migrate legacy income key`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_ledger.db"
        context.deleteDatabase(dbName)

        val v1OpenHelper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS transactions (
                                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    type TEXT NOT NULL,
                                    categoryKey TEXT NOT NULL,
                                    amountCents INTEGER NOT NULL,
                                    note TEXT NOT NULL,
                                    timestampMillis INTEGER NOT NULL
                                )
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO transactions (type, categoryKey, amountCents, note, timestampMillis)
                                VALUES ('EXPENSE', 'exp_other', 9900, 'Migrated', 1700000000000)
                                """.trimIndent(),
                            )
                            db.execSQL(
                                """
                                INSERT INTO transactions (type, categoryKey, amountCents, note, timestampMillis)
                                VALUES ('INCOME', 'salary', 5000, 'Legacy income', 1700000001000)
                                """.trimIndent(),
                            )
                        }

                        override fun onUpgrade(
                            db: androidx.sqlite.db.SupportSQLiteDatabase,
                            oldVersion: Int,
                            newVersion: Int,
                        ) = Unit
                    },
                )
                .build(),
        )
        v1OpenHelper.writableDatabase.close()
        v1OpenHelper.close()

        val migratedDb = Room.databaseBuilder(context, LedgerDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .addMigrations(
                LedgerDatabase.MIGRATION_1_2,
                LedgerDatabase.MIGRATION_2_3,
                LedgerDatabase.MIGRATION_3_4,
                LedgerDatabase.MIGRATION_4_5,
            )
            .build()
        try {
            runTest {
                val txList = migratedDb.transactionDao().getAllTransactionsSnapshot()
                assertEquals(2, txList.size)
                val migratedExpense = txList.first { it.type == TransactionType.EXPENSE }
                val migratedIncome = txList.first { it.type == TransactionType.INCOME }
                assertEquals("Migrated", migratedExpense.note)
                assertEquals(9900L, migratedExpense.amountCents)
                assertEquals("inc_other", migratedIncome.categoryKey)
                assertEquals(0, migratedDb.customCategoryDao().getAllCustomCategoriesSnapshot().size)
                assertEquals(0, migratedDb.hiddenCategoryDao().getAllHiddenCategoriesSnapshot().size)
                assertEquals(0, migratedDb.categoryOverrideDao().getAllOverridesSnapshot().size)
            }
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }
}
