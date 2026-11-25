package com.vibeledger.ui

import com.vibeledger.data.TransactionType
import com.vibeledger.i18n.AppLanguage
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object Formatters {
    const val MAX_NOTE_LENGTH = 30

    @Volatile
    private var currentLanguage: AppLanguage = AppLanguage.ENGLISH

    fun setLanguage(language: AppLanguage) {
        currentLanguage = language
    }

    fun getLanguage(): AppLanguage = currentLanguage

    private fun activeLocale(): Locale = currentLanguage.locale

    private fun isEnglish(): Boolean = currentLanguage == AppLanguage.ENGLISH

    fun sanitizeNote(raw: String): String =
        raw.trim().take(MAX_NOTE_LENGTH)

    private val russianNominativeMonths = arrayOf(
        "Январь",
        "Февраль",
        "Март",
        "Апрель",
        "Май",
        "Июнь",
        "Июль",
        "Август",
        "Сентябрь",
        "Октябрь",
        "Ноябрь",
        "Декабрь",
    )

    private val englishNominativeMonths = arrayOf(
        "January",
        "February",
        "March",
        "April",
        "May",
        "June",
        "July",
        "August",
        "September",
        "October",
        "November",
        "December",
    )

    fun formatCurrency(cents: Long, showPlusSign: Boolean = false): String {
        val numberFormatter = NumberFormat.getNumberInstance(activeLocale()).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        val absUnits = abs(cents) / 100.0
        val formattedNumber = numberFormatter.format(absUnits)
        val sign = when {
            cents < 0L -> "-"
            cents > 0L && showPlusSign -> "+"
            else -> ""
        }
        return "$sign$formattedNumber"
    }

    fun formatCategoryPercentage(percentage: Float, totalCents: Long = 0L): String {
        val rounded = (percentage * 100f).roundToInt()
        return if (rounded == 0 && (totalCents > 0L || percentage > 0f)) {
            "<1%"
        } else {
            "$rounded%"
        }
    }

    fun centsToInputString(cents: Long): String {
        val whole = cents / 100L
        val remainder = abs(cents % 100L)
        return String.format(Locale.US, "%d.%02d", whole, remainder)
    }

    fun parseAmountToCents(input: String): Long? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed.isNaN() || parsed.isInfinite() || parsed <= 0.0) return null
        val cents = (parsed * 100.0).roundToLong()
        return if (cents > 0L && cents <= 999_999_999_99L) cents else null
    }

    fun sanitizeDecimalInput(raw: String): String {
        val builder = StringBuilder()
        var hasDecimal = false
        var decimalsAfterDot = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> {
                    if (hasDecimal) {
                        if (decimalsAfterDot < 2) {
                            builder.append(ch)
                            decimalsAfterDot++
                        }
                    } else if (builder.length < 9) {
                        builder.append(ch)
                    }
                }
                (ch == '.' || ch == ',') && !hasDecimal -> {
                    if (builder.isEmpty()) {
                        builder.append('0')
                    }
                    builder.append('.')
                    hasDecimal = true
                }
            }
        }
        return builder.toString()
    }

    fun formatTransactionDate(timestampMillis: Long): String =
        "${formatShortDate(timestampMillis)}, ${formatTime(timestampMillis)}"

    fun formatShortDate(timestampMillis: Long): String {
        val locale = activeLocale()
        val target = Calendar.getInstance(locale).apply { timeInMillis = timestampMillis }
        val today = Calendar.getInstance(locale)
        val yesterday = Calendar.getInstance(locale).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val en = isEnglish()

        return when {
            isSameDay(target, today) -> if (en) "Today" else "Сегодня"
            isSameDay(target, yesterday) -> if (en) "Yesterday" else "Вчера"
            target.get(Calendar.YEAR) == today.get(Calendar.YEAR) ->
                SimpleDateFormat(if (en) "MMM d" else "d MMM", locale).format(Date(timestampMillis))
            else ->
                SimpleDateFormat(if (en) "MMM d, yyyy" else "d MMM yyyy", locale).format(Date(timestampMillis))
        }
    }

    fun formatTime(timestampMillis: Long): String =
        SimpleDateFormat("HH:mm", activeLocale()).format(Date(timestampMillis))

    fun formatFullDate(timestampMillis: Long): String =
        SimpleDateFormat(if (isEnglish()) "EEE, MMM d, yyyy" else "EEE, d MMM yyyy", activeLocale())
            .format(Date(timestampMillis))

    fun combineDatePreservingTime(selectedUtcMidnight: Long, currentTimestampMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = selectedUtcMidnight
        }
        return Calendar.getInstance().apply {
            timeInMillis = currentTimestampMillis
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    fun combineTimePreservingDate(currentTimestampMillis: Long, hourOfDay: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            timeInMillis = currentTimestampMillis
            set(Calendar.HOUR_OF_DAY, hourOfDay)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun formatDateRange(startMillis: Long, endMillis: Long): String {
        val locale = activeLocale()
        val en = isEnglish()
        val startCal = Calendar.getInstance(locale).apply { timeInMillis = startMillis }
        val endCal = Calendar.getInstance(locale).apply { timeInMillis = endMillis }
        val currentYear = Calendar.getInstance(locale).get(Calendar.YEAR)

        if (isSameDay(startCal, endCal)) {
            val pattern = if (startCal.get(Calendar.YEAR) == currentYear) {
                if (en) "MMM d" else "d MMM"
            } else {
                if (en) "MMM d, yyyy" else "d MMM yyyy"
            }
            return SimpleDateFormat(pattern, locale).format(Date(startMillis))
        }

        val sameYear = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR)
        val shortPattern = if (en) "MMM d" else "d MMM"
        val fullPattern = if (en) "MMM d, yyyy" else "d MMM yyyy"
        val startPattern = if (sameYear && startCal.get(Calendar.YEAR) == currentYear) shortPattern else fullPattern
        val endPattern = if (endCal.get(Calendar.YEAR) == currentYear && sameYear) shortPattern else fullPattern

        val startFmt = SimpleDateFormat(startPattern, locale).format(Date(startMillis))
        val endFmt = SimpleDateFormat(endPattern, locale).format(Date(endMillis))
        return "$startFmt – $endFmt"
    }

    fun utcMidnightToLocalStartOfDay(utcMidnightMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMidnightMillis
        }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun utcMidnightToLocalEndOfDay(utcMidnightMillis: Long): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMidnightMillis
        }
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun localMillisToUtcMidnight(localMillis: Long): Long {
        val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, localCal.get(Calendar.YEAR))
            set(Calendar.MONTH, localCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, localCal.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    fun startOfCurrentMonthMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun startOfCurrentWeekMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun periodBounds(
        period: PeriodFilter,
        nowMillis: Long = System.currentTimeMillis(),
    ): LongRange? {
        val locale = activeLocale()
        return when (period) {
            PeriodFilter.All -> null
            is PeriodFilter.CustomRange -> period.startMillis..period.endMillis
            is PeriodFilter.Day -> {
                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, period.offset)
                    setToStartOfDay()
                }
                val endCal = (startCal.clone() as Calendar).apply { setToEndOfDay() }
                startCal.timeInMillis..endCal.timeInMillis
            }
            is PeriodFilter.Week -> {
                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    firstDayOfWeek = Calendar.MONDAY
                    add(Calendar.WEEK_OF_YEAR, period.offset)
                    val daysFromMonday = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
                    add(Calendar.DAY_OF_YEAR, -daysFromMonday)
                    setToStartOfDay()
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 6)
                    setToEndOfDay()
                }
                startCal.timeInMillis..endCal.timeInMillis
            }
            is PeriodFilter.Month -> {
                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, period.offset)
                    setToStartOfDay()
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    setToEndOfDay()
                }
                startCal.timeInMillis..endCal.timeInMillis
            }
            is PeriodFilter.Year -> {
                val startCal = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    add(Calendar.YEAR, period.offset)
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    setToStartOfDay()
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                    setToEndOfDay()
                }
                startCal.timeInMillis..endCal.timeInMillis
            }
        }
    }

    fun shiftCustomRange(
        startMillis: Long,
        endMillis: Long,
        delta: Int,
    ): PeriodFilter.CustomRange {
        if (delta == 0) return PeriodFilter.CustomRange(startMillis, endMillis)
        val locale = activeLocale()
        val utcStart = localMillisToUtcMidnight(startMillis)
        val utcEnd = localMillisToUtcMidnight(endMillis)
        val spanDays = (((utcEnd - utcStart) / 86_400_000L).toInt() + 1).coerceAtLeast(1)
        val shiftDays = delta * spanDays

        val newStart = Calendar.getInstance(locale).apply {
            timeInMillis = startMillis
            add(Calendar.DAY_OF_YEAR, shiftDays)
            setToStartOfDay()
        }.timeInMillis

        val newEnd = Calendar.getInstance(locale).apply {
            timeInMillis = endMillis
            add(Calendar.DAY_OF_YEAR, shiftDays)
            setToEndOfDay()
        }.timeInMillis

        return PeriodFilter.CustomRange(newStart, newEnd)
    }

    fun formatPeriodLabel(
        period: PeriodFilter,
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        val locale = activeLocale()
        val en = isEnglish()
        return when (period) {
            PeriodFilter.All -> if (en) "All time" else "За всё время"
            is PeriodFilter.CustomRange -> formatDateRange(period.startMillis, period.endMillis)
            is PeriodFilter.Day -> {
                val bounds = periodBounds(period, nowMillis)!!
                val target = Calendar.getInstance(locale).apply { timeInMillis = bounds.first }
                val today = Calendar.getInstance(locale).apply { timeInMillis = nowMillis }
                val yesterday = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -1)
                }
                val tomorrow = Calendar.getInstance(locale).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                val sameYear = target.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                val shortPat = if (en) "MMM d" else "d MMM"
                val fullPat = if (en) "MMM d, yyyy" else "d MMM yyyy"
                val datePart = SimpleDateFormat(if (sameYear) shortPat else fullPat, locale)
                    .format(Date(bounds.first))
                when {
                    isSameDay(target, today) -> if (en) "Today, $datePart" else "Сегодня, $datePart"
                    isSameDay(target, yesterday) -> if (en) "Yesterday, $datePart" else "Вчера, $datePart"
                    isSameDay(target, tomorrow) -> if (en) "Tomorrow, $datePart" else "Завтра, $datePart"
                    else -> SimpleDateFormat(fullPat, locale).format(Date(bounds.first))
                }
            }
            is PeriodFilter.Week -> {
                val bounds = periodBounds(period, nowMillis)!!
                formatDateRange(bounds.first, bounds.last)
            }
            is PeriodFilter.Month -> {
                val bounds = periodBounds(period, nowMillis)!!
                val cal = Calendar.getInstance(locale).apply { timeInMillis = bounds.first }
                val months = if (en) englishNominativeMonths else russianNominativeMonths
                val monthName = months[cal.get(Calendar.MONTH)]
                "$monthName ${cal.get(Calendar.YEAR)}"
            }
            is PeriodFilter.Year -> {
                val bounds = periodBounds(period, nowMillis)!!
                val cal = Calendar.getInstance(locale).apply { timeInMillis = bounds.first }
                if (en) "${cal.get(Calendar.YEAR)}" else "${cal.get(Calendar.YEAR)} год"
            }
        }
    }

    private fun Calendar.setToStartOfDay() {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun Calendar.setToEndOfDay() {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    fun signedAmountFor(type: TransactionType, amountCents: Long): Long =
        when (type) {
            TransactionType.INCOME -> amountCents
            TransactionType.EXPENSE -> -amountCents
        }
}
