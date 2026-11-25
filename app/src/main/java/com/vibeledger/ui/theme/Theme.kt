package com.vibeledger.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class FinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val neutralBadge: Color,
    val cardBorder: Color,
    val goldAccent: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color,
    val heroBorder: Color,
)

val LocalFinanceColors = staticCompositionLocalOf {
    FinanceColors(
        income = IncomeGreenLight,
        incomeContainer = IncomeSoftBgLight,
        expense = ExpenseCoralLight,
        expenseContainer = ExpenseSoftBgLight,
        neutralBadge = SlateSecondary,
        cardBorder = SubtleOutline,
        goldAccent = GoldTertiary,
        heroStart = HeroWhiteStart,
        heroMid = HeroMintMid,
        heroEnd = HeroMintEnd,
        heroBorder = HeroMintBorder,
    )
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = SlateOnContainer,
    tertiary = GoldTertiary,
    onTertiary = GoldOnTertiary,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = GoldOnContainer,
    error = CoralError,
    onError = CoralOnError,
    errorContainer = CoralContainer,
    onErrorContainer = CoralOnContainer,
    background = AlabasterBackground,
    onBackground = InkOnSurface,
    surface = AlabasterSurface,
    onSurface = InkOnSurface,
    surfaceVariant = AlabasterSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = SubtleOutline,
    outlineVariant = SubtleOutline,
)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimaryDark,
    onPrimary = MintOnPrimaryDark,
    primaryContainer = MintContainerDark,
    onPrimaryContainer = MintOnContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateContainerDark,
    onSecondaryContainer = SlateOnContainerDark,
    tertiary = GoldTertiaryDark,
    onTertiary = GoldOnTertiaryDark,
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = GoldOnContainerDark,
    error = CoralErrorDark,
    onError = CoralOnErrorDark,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
    background = ObsidianBackground,
    onBackground = MistOnSurface,
    surface = ObsidianSurface,
    onSurface = MistOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = MistMuted,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutline,
)

private val SkyOrangeLightColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = SkyOnPrimary,
    primaryContainer = SkyContainer,
    onPrimaryContainer = SkyOnContainer,
    secondary = AzureSecondary,
    onSecondary = AzureOnSecondary,
    secondaryContainer = AzureContainer,
    onSecondaryContainer = AzureOnContainer,
    tertiary = OrangeTertiary,
    onTertiary = OrangeOnTertiary,
    tertiaryContainer = OrangeContainer,
    onTertiaryContainer = OrangeOnContainer,
    error = SkyError,
    onError = SkyOnError,
    errorContainer = SkyErrorContainer,
    onErrorContainer = SkyOnErrorContainer,
    background = SkyBackground,
    onBackground = SkyInkOnSurface,
    surface = SkySurface,
    onSurface = SkyInkOnSurface,
    surfaceVariant = SkySurfaceVariant,
    onSurfaceVariant = SkyInkMuted,
    outline = SkyOutline,
    outlineVariant = SkyOutline,
)

private val OceanBreezeLightColorScheme = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = OceanOnPrimary,
    primaryContainer = OceanContainer,
    onPrimaryContainer = OceanOnContainer,
    secondary = OceanSecondary,
    onSecondary = OceanOnSecondary,
    secondaryContainer = OceanSecondaryContainer,
    onSecondaryContainer = OceanOnSecondaryContainer,
    tertiary = OceanTertiary,
    onTertiary = OceanOnTertiary,
    tertiaryContainer = OceanTertiaryContainer,
    onTertiaryContainer = OceanOnTertiaryContainer,
    error = OceanError,
    onError = OceanOnError,
    errorContainer = OceanErrorContainer,
    onErrorContainer = OceanOnErrorContainer,
    background = OceanBackground,
    onBackground = OceanInkOnSurface,
    surface = OceanSurface,
    onSurface = OceanInkOnSurface,
    surfaceVariant = OceanSurfaceVariant,
    onSurfaceVariant = OceanInkMuted,
    outline = OceanOutline,
    outlineVariant = OceanOutline,
)

private val VibeLedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VibeLedgerTheme(
    appTheme: AppTheme = AppTheme.STANDARD,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        appTheme == AppTheme.SKY_ORANGE -> SkyOrangeLightColorScheme
        appTheme == AppTheme.OCEAN_BREEZE -> OceanBreezeLightColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val financeColors = when {
        appTheme == AppTheme.SKY_ORANGE -> FinanceColors(
            income = SkyIncomeBlue,
            incomeContainer = SkyIncomeSoftBg,
            expense = OrangeExpense,
            expenseContainer = OrangeExpenseSoftBg,
            neutralBadge = AzureSecondary,
            cardBorder = SkyOutline,
            goldAccent = OrangeTertiary,
            heroStart = HeroWhiteStart,
            heroMid = HeroSkyMid,
            heroEnd = HeroSkyOrangeEnd,
            heroBorder = HeroSkyBorder,
        )
        appTheme == AppTheme.OCEAN_BREEZE -> FinanceColors(
            income = OceanIncomeTeal,
            incomeContainer = OceanIncomeSoftBg,
            expense = OceanExpenseCoral,
            expenseContainer = OceanExpenseSoftBg,
            neutralBadge = OceanPrimary,
            cardBorder = OceanOutline,
            goldAccent = OceanPrimary,
            heroStart = HeroWhiteStart,
            heroMid = HeroOceanMid,
            heroEnd = HeroOceanEnd,
            heroBorder = HeroOceanBorder,
        )
        darkTheme -> FinanceColors(
            income = IncomeGreenDark,
            incomeContainer = IncomeSoftBgDark,
            expense = ExpenseCoralDark,
            expenseContainer = ExpenseSoftBgDark,
            neutralBadge = SlateSecondaryDark,
            cardBorder = ObsidianOutline,
            goldAccent = GoldTertiaryDark,
            heroStart = ObsidianSurface,
            heroMid = ObsidianSurfaceVariant,
            heroEnd = ObsidianSurface,
            heroBorder = ObsidianOutline,
        )
        else -> FinanceColors(
            income = IncomeGreenLight,
            incomeContainer = IncomeSoftBgLight,
            expense = ExpenseCoralLight,
            expenseContainer = ExpenseSoftBgLight,
            neutralBadge = SlateSecondary,
            cardBorder = SubtleOutline,
            goldAccent = GoldTertiary,
            heroStart = HeroWhiteStart,
            heroMid = HeroMintMid,
            heroEnd = HeroMintEnd,
            heroBorder = HeroMintBorder,
        )
    }

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = VibeLedgerShapes,
            content = content,
        )
    }
}
