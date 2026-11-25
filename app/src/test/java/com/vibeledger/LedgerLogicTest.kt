package com.vibeledger

import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import com.vibeledger.data.CategoryOverrideEntity
import com.vibeledger.data.CustomCategoryEntity
import com.vibeledger.data.LedgerBackupCodec
import com.vibeledger.data.LedgerCategories
import com.vibeledger.data.LedgerTypeConverters
import com.vibeledger.data.TransactionType
import com.vibeledger.diagnostics.CrashLogStore
import com.vibeledger.i18n.AppLanguage
import com.vibeledger.security.AppLockManager
import com.vibeledger.security.BiometricAuthHelper
import com.vibeledger.ui.Formatters
import com.vibeledger.ui.LedgerSummary
import com.vibeledger.ui.PeriodFilter
import com.vibeledger.ui.components.resolveVerticalCalloutPositions
import com.vibeledger.ui.theme.AppTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.util.Calendar
import java.util.TimeZone
import javax.crypto.Cipher
import javax.crypto.KeyGenerator

/**
 * Local JVM unit tests covering formatting, period bounds, category configuration,
 * theme resolution, and pie chart callout layout.
 */
class LedgerLogicTest {
  @After
  fun resetLanguage() {
    Formatters.setLanguage(AppLanguage.ENGLISH)
  }

  @Test
  fun categoryPercentage_displaysLessThanOnePercentForSmallPositiveShares() {
    val healthCents = 36462_00L
    val realEstateCents = 23896_00L
    val smallCategoryCents = 236_00L
    val totalCents = healthCents + realEstateCents + smallCategoryCents

    assertEquals(
      "60%",
      Formatters.formatCategoryPercentage(healthCents.toFloat() / totalCents, healthCents),
    )
    assertEquals(
      "39%",
      Formatters.formatCategoryPercentage(realEstateCents.toFloat() / totalCents, realEstateCents),
    )
    assertEquals(
      "<1%",
      Formatters.formatCategoryPercentage(smallCategoryCents.toFloat() / totalCents, smallCategoryCents),
    )
    assertEquals("<1%", Formatters.formatCategoryPercentage(0.0001f, 1L))
    assertEquals("0%", Formatters.formatCategoryPercentage(0f, 0L))
  }

  @Test
  fun transactionDate_includesTimeAndPreservesComponentsWhenCombining() {
    val baseCal = Calendar.getInstance().apply {
      set(2026, Calendar.MAY, 14, 9, 45, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val formatted = Formatters.formatTransactionDate(baseCal.timeInMillis)
    assertTrue("Expected formatted date to include time 09:45, got: $formatted", formatted.contains("09:45"))

    val newTimeMillis = Formatters.combineTimePreservingDate(baseCal.timeInMillis, hourOfDay = 21, minute = 18)
    val timeCal = Calendar.getInstance().apply { timeInMillis = newTimeMillis }
    assertEquals(2026, timeCal.get(Calendar.YEAR))
    assertEquals(Calendar.MAY, timeCal.get(Calendar.MONTH))
    assertEquals(14, timeCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(21, timeCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(18, timeCal.get(Calendar.MINUTE))

    val utcTargetDate = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(2026, Calendar.AUGUST, 3, 0, 0, 0)
    }.timeInMillis
    val newDateMillis = Formatters.combineDatePreservingTime(utcTargetDate, newTimeMillis)
    val dateCal = Calendar.getInstance().apply { timeInMillis = newDateMillis }
    assertEquals(2026, dateCal.get(Calendar.YEAR))
    assertEquals(Calendar.AUGUST, dateCal.get(Calendar.MONTH))
    assertEquals(3, dateCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(21, dateCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(18, dateCal.get(Calendar.MINUTE))
  }

  @Test
  fun periodFilter_computesBoundsStepsAndRussianLabelsAccurately() {
    Formatters.setLanguage(AppLanguage.RUSSIAN)
    // Anchor: Sunday, Nov 22, 2026 at 12:30
    val anchorMillis = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, 22, 12, 30, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // Month bounds and stepping across year boundary
    val nov = PeriodFilter.Month(0)
    assertEquals("Ноябрь 2026", Formatters.formatPeriodLabel(nov, anchorMillis))
    val oct = nov.step(-1)
    assertEquals("Октябрь 2026", Formatters.formatPeriodLabel(oct, anchorMillis))
    val jan2027 = nov.step(2)
    assertEquals("Январь 2027", Formatters.formatPeriodLabel(jan2027, anchorMillis))

    val octBounds = Formatters.periodBounds(oct, anchorMillis)!!
    val octStart = Calendar.getInstance().apply { timeInMillis = octBounds.first }
    val octEnd = Calendar.getInstance().apply { timeInMillis = octBounds.last }
    assertEquals(Calendar.OCTOBER, octStart.get(Calendar.MONTH))
    assertEquals(1, octStart.get(Calendar.DAY_OF_MONTH))
    assertEquals(31, octEnd.get(Calendar.DAY_OF_MONTH))

    // Week bounds: Sunday Nov 22 belongs to Mon Nov 16 .. Sun Nov 22
    val thisWeekBounds = Formatters.periodBounds(PeriodFilter.Week(0), anchorMillis)!!
    val weekStart = Calendar.getInstance().apply { timeInMillis = thisWeekBounds.first }
    val weekEnd = Calendar.getInstance().apply { timeInMillis = thisWeekBounds.last }
    assertEquals(Calendar.MONDAY, weekStart.get(Calendar.DAY_OF_WEEK))
    assertEquals(16, weekStart.get(Calendar.DAY_OF_MONTH))
    assertEquals(Calendar.SUNDAY, weekEnd.get(Calendar.DAY_OF_WEEK))
    assertEquals(22, weekEnd.get(Calendar.DAY_OF_MONTH))

    // Day labels and stepping
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(0), anchorMillis).startsWith("Сегодня"))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(-1), anchorMillis).startsWith("Вчера"))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(1), anchorMillis).startsWith("Завтра"))

    // Year bounds and stepping
    val year2026 = PeriodFilter.Year(0)
    assertEquals("2026 год", Formatters.formatPeriodLabel(year2026, anchorMillis))
    assertEquals("2025 год", Formatters.formatPeriodLabel(year2026.step(-1), anchorMillis))

    // CustomRange stepping shifts by exact inclusive day span (3 days: Nov 10..Nov 12 -> Nov 7..Nov 9)
    val nov10Start = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, 10, 0, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val nov12End = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, 12, 23, 59, 59)
      set(Calendar.MILLISECOND, 999)
    }.timeInMillis
    val shiftedCustom = PeriodFilter.CustomRange(nov10Start, nov12End).step(-1) as PeriodFilter.CustomRange
    val shiftedStart = Calendar.getInstance().apply { timeInMillis = shiftedCustom.startMillis }
    val shiftedEnd = Calendar.getInstance().apply { timeInMillis = shiftedCustom.endMillis }
    assertEquals(7, shiftedStart.get(Calendar.DAY_OF_MONTH))
    assertEquals(9, shiftedEnd.get(Calendar.DAY_OF_MONTH))

    // All period has no bounds and does not step
    assertNull(Formatters.periodBounds(PeriodFilter.All, anchorMillis))
    assertFalse(PeriodFilter.All.canStep)
    assertEquals(PeriodFilter.All, PeriodFilter.All.step(-1))
  }

  @Test
  fun ledgerCategories_hasExpectedBuiltInDefaultsAndExtendedIconsAndColors() {
    assertEquals(listOf("exp_other"), LedgerCategories.expenseCategories.map { it.key })
    assertEquals(listOf("inc_other"), LedgerCategories.incomeCategories.map { it.key })

    assertEquals(17, LedgerCategories.customIconOptions.size)
    assertEquals(17, LedgerCategories.customIconOptions.map { it.key }.distinct().size)

    assertEquals(13, LedgerCategories.customColorOptions.size)
    assertEquals(13, LedgerCategories.customColorOptions.distinct().size)
  }

  @Test
  fun sanitizeNote_limitsLengthToThirtyCharacters() {
    assertEquals(30, Formatters.MAX_NOTE_LENGTH)
    assertEquals("Кофе", Formatters.sanitizeNote("  Кофе  "))
    val longNote = "12345678901234567890123456789012345"
    val sanitized = Formatters.sanitizeNote("  $longNote  ")
    assertEquals(30, sanitized.length)
    assertEquals("123456789012345678901234567890", sanitized)
  }

  @Test
  fun formatters_switchesPeriodAndRelativeDateLabelsBetweenRussianAndEnglish() {
    val anchorMillis = Calendar.getInstance().apply {
      set(2026, Calendar.NOVEMBER, 22, 12, 30, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    Formatters.setLanguage(AppLanguage.ENGLISH)
    assertEquals("November 2026", Formatters.formatPeriodLabel(PeriodFilter.Month(0), anchorMillis))
    assertEquals("2026", Formatters.formatPeriodLabel(PeriodFilter.Year(0), anchorMillis))
    assertEquals("All time", Formatters.formatPeriodLabel(PeriodFilter.All, anchorMillis))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(0), anchorMillis).startsWith("Today,"))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(-1), anchorMillis).startsWith("Yesterday,"))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(1), anchorMillis).startsWith("Tomorrow,"))

    Formatters.setLanguage(AppLanguage.RUSSIAN)
    assertEquals("Ноябрь 2026", Formatters.formatPeriodLabel(PeriodFilter.Month(0), anchorMillis))
    assertEquals("2026 год", Formatters.formatPeriodLabel(PeriodFilter.Year(0), anchorMillis))
    assertEquals("За всё время", Formatters.formatPeriodLabel(PeriodFilter.All, anchorMillis))
    assertTrue(Formatters.formatPeriodLabel(PeriodFilter.Day(0), anchorMillis).startsWith("Сегодня,"))
  }

  @Test
  fun appTheme_resolvesSavedCodesAndDefaultsToStandard() {
    assertEquals(AppTheme.STANDARD, AppTheme.fromCode(null))
    assertEquals(AppTheme.STANDARD, AppTheme.fromCode("unknown"))
    assertEquals(AppTheme.STANDARD, AppTheme.fromCode("standard"))
    assertEquals(AppTheme.SKY_ORANGE, AppTheme.fromCode("sky_orange"))
    assertEquals(AppTheme.SKY_ORANGE, AppTheme.fromCode("SKY_ORANGE"))
    assertEquals(AppTheme.OCEAN_BREEZE, AppTheme.fromCode("ocean_breeze"))
    assertEquals(AppTheme.OCEAN_BREEZE, AppTheme.fromCode("OCEAN_BREEZE"))
  }

  @Test
  fun pieCalloutLayout_separatesCrowdedLabelsAndStaysWithinBounds() {
    val resolved = resolveVerticalCalloutPositions(
      naturalYs = listOf(100f, 102f, 105f, 107f),
      minY = 20f,
      maxY = 220f,
      preferredGap = 20f,
    )
    assertEquals(4, resolved.size)
    for (i in 1 until resolved.size) {
      assertTrue(
        "Expected >= 20f gap between ${resolved[i - 1]} and ${resolved[i]}",
        resolved[i] - resolved[i - 1] >= 19.9f,
      )
    }
    assertTrue(resolved.first() >= 20f)
    assertTrue(resolved.last() <= 220f)
  }

  @Test
  fun backupCodec_enforcesFiftyMegabyteLimitAndBoundedUtf8StreamReading() {
    assertEquals(50L * 1024L * 1024L, LedgerBackupCodec.MAX_BACKUP_BYTES)

    val sampleJson = """{"app":"VibeLedger","note":"Кофе"}"""
    val utf8Bytes = sampleJson.toByteArray(Charsets.UTF_8)
    assertTrue(LedgerBackupCodec.isUtf8WithinLimit(sampleJson, utf8Bytes.size.toLong()))
    assertFalse(LedgerBackupCodec.isUtf8WithinLimit(sampleJson, (utf8Bytes.size - 1).toLong()))

    // Surrogate pair emoji (4 UTF-8 bytes)
    val emojiText = "😀"
    assertTrue(LedgerBackupCodec.isUtf8WithinLimit(emojiText, 4L))
    assertFalse(LedgerBackupCodec.isUtf8WithinLimit(emojiText, 3L))

    val validStream = ByteArrayInputStream(utf8Bytes)
    assertEquals(sampleJson, LedgerBackupCodec.readUtf8WithinLimit(validStream, maxBytes = utf8Bytes.size.toLong()))

    val oversizedStream = ByteArrayInputStream(utf8Bytes)
    val failed = runCatching {
      LedgerBackupCodec.readUtf8WithinLimit(oversizedStream, maxBytes = (utf8Bytes.size - 1).toLong())
    }
    assertTrue(failed.isFailure)
  }

  @Test
  fun biometricAuthHelper_allowsOnlyStrongBiometricsAndVerifiesCipherExecution() {
    assertEquals(BIOMETRIC_STRONG, BiometricAuthHelper.ALLOWED_BIOMETRICS)
    assertFalse(BiometricAuthHelper.verifyAuthenticatedCipher(null))

    val uninitializedCipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
    assertFalse(BiometricAuthHelper.verifyAuthenticatedCipher(uninitializedCipher))

    val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
    val key = keyGen.generateKey()
    val initializedCipher = Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
      init(Cipher.ENCRYPT_MODE, key)
    }
    assertTrue(BiometricAuthHelper.verifyAuthenticatedCipher(initializedCipher))
    assertEquals(60_000L, AppLockManager.DEFAULT_AUTO_LOCK_DELAY_MILLIS)
  }

  @Test
  fun crashLogStore_recordsErrorsRotatesWithinLimitAndClearsCleanly() {
    val tempDir = Files.createTempDirectory("vibeledger_crash_test").toFile()
    try {
      val logFile = java.io.File(tempDir, "error_log.txt")
      val firstException = IllegalArgumentException("First issue")
      val firstEntrySize = CrashLogStore(logFile).formatEntry("ERROR", "BackupImport", firstException)
        .toByteArray(Charsets.UTF_8).size.toLong()
      val secondException = IllegalStateException("Second crash")
      val secondEntrySize = CrashLogStore(logFile).formatEntry("CRASH", "UncaughtException[main]", secondException)
        .toByteArray(Charsets.UTF_8).size.toLong()
      val capBytes = maxOf(firstEntrySize, secondEntrySize) + 128L

      val store = CrashLogStore(
        logFile = logFile,
        maxBytes = capBytes,
        appVersionProvider = { "1.0 (1)" },
        deviceInfoProvider = { "Android 15 (API 35) · Pixel" },
        nowMillisProvider = { 1_700_000_000_000L },
      )

      assertFalse(store.hasLogs())
      assertEquals("", store.readAll())
      assertTrue(store.buildExportContent().contains("App version: 1.0 (1)"))
      assertTrue(store.buildExportContent().contains("No errors or crashes recorded."))

      store.appendError("BackupImport", firstException)
      assertTrue(store.hasLogs())
      assertTrue(store.readAll().contains("BackupImport"))
      assertTrue(store.readAll().contains("First issue"))

      store.appendCrash("main", secondException)
      val contentAfterRotation = store.readAll()
      assertFalse(contentAfterRotation.contains("First issue"))
      assertTrue(contentAfterRotation.contains("CRASH"))
      assertTrue(contentAfterRotation.contains("Second crash"))
      assertTrue(store.sizeBytes() <= capBytes)

      store.clear()
      assertFalse(store.hasLogs())
      assertEquals(0L, store.sizeBytes())
      assertEquals("", store.readAll())
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun formatCurrency_formatsAmountsWithoutCurrencyLabel() {
    Formatters.setLanguage(AppLanguage.ENGLISH)
    assertEquals("12.50", Formatters.formatCurrency(1250L))
    assertEquals("+12.50", Formatters.formatCurrency(1250L, showPlusSign = true))
    assertEquals("-45.50", Formatters.formatCurrency(-4550L))
    assertFalse(Formatters.formatCurrency(100_00L).contains("BYN"))

    Formatters.setLanguage(AppLanguage.RUSSIAN)
    val ruFormatted = Formatters.formatCurrency(1250L)
    assertFalse(ruFormatted.contains("BYN"))
    assertTrue(ruFormatted.contains("12") && ruFormatted.contains("50"))
  }

  @Test
  fun ledgerSummary_computesNetBalanceAndClampedSavingsRate() {
    val surplus = LedgerSummary(totalIncomeCents = 200_00L, totalExpenseCents = 50_00L)
    assertEquals(150_00L, surplus.netBalanceCents)
    assertEquals(75, surplus.savingsRatePercent)

    val noIncome = LedgerSummary(totalIncomeCents = 0L, totalExpenseCents = 100_00L)
    assertEquals(-100_00L, noIncome.netBalanceCents)
    assertEquals(0, noIncome.savingsRatePercent)

    val allSaved = LedgerSummary(totalIncomeCents = 100_00L, totalExpenseCents = 0L)
    assertEquals(100, allSaved.savingsRatePercent)

    val extremeDeficit = LedgerSummary(totalIncomeCents = 1_00L, totalExpenseCents = 50_00L)
    assertEquals(-999, extremeDeficit.savingsRatePercent)
  }

  @Test
  fun decimalInputAndAmountParsing_handlesCommasDotsLimitsAndInvalidValues() {
    assertEquals("", Formatters.sanitizeDecimalInput(""))
    assertEquals("0.5", Formatters.sanitizeDecimalInput(".5"))
    assertEquals("0.", Formatters.sanitizeDecimalInput(","))
    assertEquals("12.34", Formatters.sanitizeDecimalInput("abc12,3.49xyz"))
    assertEquals("123456789.12", Formatters.sanitizeDecimalInput("123456789012.123"))

    assertEquals(1250L, Formatters.parseAmountToCents(" 12,50 "))
    assertEquals(999_999_999_99L, Formatters.parseAmountToCents("999999999.99"))
    assertNull(Formatters.parseAmountToCents("1000000000.00"))
    assertNull(Formatters.parseAmountToCents("NaN"))
    assertNull(Formatters.parseAmountToCents("Infinity"))
    assertNull(Formatters.parseAmountToCents("abc"))

    assertEquals("0.00", Formatters.centsToInputString(0L))
    assertEquals("0.05", Formatters.centsToInputString(5L))
    assertEquals("123.45", Formatters.centsToInputString(12345L))

    assertEquals(500L, Formatters.signedAmountFor(TransactionType.INCOME, 500L))
    assertEquals(-500L, Formatters.signedAmountFor(TransactionType.EXPENSE, 500L))
  }

  @Test
  fun utcAndDateRangeHelpers_preserveCalendarDayBoundsAndFormatRanges() {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(2025, Calendar.MARCH, 15, 0, 0, 0)
    }
    val startOfDay = Formatters.utcMidnightToLocalStartOfDay(utcCal.timeInMillis)
    val endOfDay = Formatters.utcMidnightToLocalEndOfDay(utcCal.timeInMillis)

    val startCal = Calendar.getInstance().apply { timeInMillis = startOfDay }
    val endCal = Calendar.getInstance().apply { timeInMillis = endOfDay }
    assertEquals(2025, startCal.get(Calendar.YEAR))
    assertEquals(Calendar.MARCH, startCal.get(Calendar.MONTH))
    assertEquals(15, startCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(0, startCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(23, endCal.get(Calendar.HOUR_OF_DAY))
    assertEquals(59, endCal.get(Calendar.MINUTE))
    assertEquals(999, endCal.get(Calendar.MILLISECOND))

    assertEquals(utcCal.timeInMillis, Formatters.localMillisToUtcMidnight(startOfDay))

    val nextDayUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(2025, Calendar.MARCH, 17, 0, 0, 0)
    }.timeInMillis
    val rangeEnd = Formatters.utcMidnightToLocalEndOfDay(nextDayUtc)

    Formatters.setLanguage(AppLanguage.ENGLISH)
    val sameDayLabel = Formatters.formatDateRange(startOfDay, endOfDay)
    assertTrue(sameDayLabel.contains("2025"))
    val multiDayLabel = Formatters.formatDateRange(startOfDay, rangeEnd)
    assertTrue(multiDayLabel.contains("–"))

    // CustomRange zero delta returns identical bounds; positive delta shifts forward
    val unchanged = Formatters.shiftCustomRange(startOfDay, rangeEnd, delta = 0)
    assertEquals(startOfDay, unchanged.startMillis)
    assertEquals(rangeEnd, unchanged.endMillis)

    val forward = Formatters.shiftCustomRange(startOfDay, rangeEnd, delta = 1)
    assertTrue(forward.startMillis > rangeEnd)

    // Leap year February bounds
    val leapAnchor = Calendar.getInstance().apply {
      set(2024, Calendar.FEBRUARY, 10, 12, 0, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val febBounds = Formatters.periodBounds(PeriodFilter.Month(0), leapAnchor)!!
    val febEnd = Calendar.getInstance().apply { timeInMillis = febBounds.last }
    assertEquals(29, febEnd.get(Calendar.DAY_OF_MONTH))
  }

  @Test
  fun formatShortDate_formatsTodayYesterdayAndPastDatesInBothLanguages() {
    val now = System.currentTimeMillis()
    val yesterday = now - 24L * 60L * 60L * 1000L
    val olderYear = Calendar.getInstance().apply {
      set(2021, Calendar.JULY, 4, 15, 30, 0)
    }.timeInMillis

    Formatters.setLanguage(AppLanguage.ENGLISH)
    assertEquals("Today", Formatters.formatShortDate(now))
    assertEquals("Yesterday", Formatters.formatShortDate(yesterday))
    assertTrue(Formatters.formatShortDate(olderYear).contains("2021"))

    Formatters.setLanguage(AppLanguage.RUSSIAN)
    assertEquals("Сегодня", Formatters.formatShortDate(now))
    assertEquals("Вчера", Formatters.formatShortDate(yesterday))
    assertTrue(Formatters.formatShortDate(olderYear).contains("2021"))
  }

  @Test
  fun ledgerCategoriesAndLanguage_resolveIconsOverridesFallbacksAndCodes() {
    assertEquals(
      LedgerCategories.iconForKey("star"),
      LedgerCategories.iconForKey("non_existent_icon_key"),
    )
    assertEquals("exp_other", LedgerCategories.fallbackKeyFor(TransactionType.EXPENSE))
    assertEquals("inc_other", LedgerCategories.fallbackKeyFor(TransactionType.INCOME))

    val custom = CustomCategoryEntity(
      id = 7L,
      key = "custom_exp_coffee",
      type = TransactionType.EXPENSE,
      name = "Кофе",
      iconKey = "cafe",
      colorArgb = 0xFFD9822BL,
    )
    val overrides = listOf(
      CategoryOverrideEntity(
        key = "exp_other",
        type = TransactionType.EXPENSE,
        customName = "Прочее",
      ),
    )

    // Unknown or cross-type key falls back to protected category with override applied
    val fallback = LedgerCategories.findCategory(
      key = "unknown_key",
      type = TransactionType.EXPENSE,
      customCategories = listOf(custom),
      categoryOverrides = overrides,
    )
    assertEquals("exp_other", fallback.key)
    assertEquals("Прочее", fallback.customName)

    val foundCustom = LedgerCategories.findCategory(
      key = "custom_exp_coffee",
      type = TransactionType.EXPENSE,
      customCategories = listOf(custom),
      categoryOverrides = overrides,
    )
    assertTrue(foundCustom.isCustom)
    assertEquals("Кофе", foundCustom.customName)

    // AppLanguage code resolution
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode(null))
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("unknown"))
    assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromCode("ru"))
    assertEquals(AppLanguage.RUSSIAN, AppLanguage.fromCode("RU"))
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
    assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("EN"))

    // Room TypeConverter fallback
    val converters = LedgerTypeConverters()
    assertEquals("INCOME", converters.fromTransactionType(TransactionType.INCOME))
    assertEquals(TransactionType.INCOME, converters.toTransactionType("INCOME"))
    assertEquals(TransactionType.EXPENSE, converters.toTransactionType("UNKNOWN_TYPE"))
  }

  @Test
  fun crashLogStore_truncatesOversizedUtf8EntryAtHeadAndHandlesBlankMessages() {
    val tempDir = Files.createTempDirectory("vibeledger_utf8_crash_test").toFile()
    try {
      val logFile = java.io.File(tempDir, "error_log.txt")
      val maxBytes = 140L
      val store = CrashLogStore(
        logFile = logFile,
        maxBytes = maxBytes,
        appVersionProvider = { "1.0 (1)" },
        deviceInfoProvider = { "Pixel" },
        nowMillisProvider = { 1_700_000_000_000L },
      )

      val multiLineCyrillic = RuntimeException("Ошибка\nстрока два\rпривет мир кириллица текст")
      store.appendCrash("main", multiLineCyrillic)

      val stored = store.readAll()
      assertTrue(store.sizeBytes() <= maxBytes)
      assertTrue(stored.contains("CRASH"))
      assertFalse(stored.contains('\uFFFD'))

      store.clear()
      val nullMsgStore = CrashLogStore(
        logFile = logFile,
        maxBytes = CrashLogStore.DEFAULT_MAX_LOG_BYTES,
        appVersionProvider = { "1.0 (1)" },
        deviceInfoProvider = { "Pixel" },
        nowMillisProvider = { 1_700_000_000_000L },
      )
      nullMsgStore.appendError("BiometricAuth", IllegalStateException())
      val nullMsgEntry = nullMsgStore.readAll()
      assertTrue(nullMsgEntry.contains("Exception: java.lang.IllegalStateException"))
    } finally {
      tempDir.deleteRecursively()
    }
  }
}
