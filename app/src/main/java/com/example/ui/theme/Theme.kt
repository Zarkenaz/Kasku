package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
    val heroStart: Color,
    val heroEnd: Color,
    val heroAccent: Color,
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val cardBorder: Color
)

private val LightFinanceColors = FinanceColors(
    heroStart = Emerald900,
    heroEnd = Emerald950,
    heroAccent = Emerald400,
    income = IncomeGreen,
    incomeContainer = IncomeGreenSoft,
    expense = ExpenseCoral,
    expenseContainer = ExpenseCoralSoft,
    transfer = TransferBlue,
    transferContainer = TransferBlueSoft,
    warning = WarningAmber,
    warningContainer = WarningAmberSoft,
    cardBorder = SubtleOutlineVariant
)

private val DarkFinanceColors = FinanceColors(
    heroStart = Emerald800,
    heroEnd = Emerald950,
    heroAccent = Emerald300,
    income = IncomeGreenDark,
    incomeContainer = Color(0xFF0B3B2B),
    expense = ExpenseCoralDark,
    expenseContainer = Color(0xFF421521),
    transfer = TransferBlueDark,
    transferContainer = Color(0xFF132A4A),
    warning = WarningAmberDark,
    warningContainer = Color(0xFF3E2B0A),
    cardBorder = DarkOutline
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

private val LightColorScheme = lightColorScheme(
    primary = Emerald900,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald950,
    secondary = Teal700,
    onSecondary = Color.White,
    secondaryContainer = Teal100,
    onSecondaryContainer = Emerald950,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = Amber100,
    onTertiaryContainer = Color(0xFF451A03),
    error = ExpenseCoral,
    onError = Color.White,
    errorContainer = ExpenseCoralSoft,
    onErrorContainer = Color(0xFF881337),
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = PureSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = PureSurface,
    surfaceContainerLow = Color(0xFFF9FAF8),
    surfaceContainer = PureSurface,
    surfaceContainerHigh = SoftSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE2E7DF),
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = Emerald400,
    onPrimary = Emerald950,
    primaryContainer = Emerald800,
    onPrimaryContainer = Emerald100,
    secondary = Emerald300,
    onSecondary = Emerald950,
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Teal100,
    tertiary = Amber500,
    onTertiary = Color(0xFF2B1400),
    tertiaryContainer = Color(0xFF451A03),
    onTertiaryContainer = Amber100,
    error = ExpenseCoralDark,
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF881337),
    onErrorContainer = ExpenseCoralSoft,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceHigh,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = Color(0xFF070D0B),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = Color(0xFF23352D),
    outline = DarkOutline,
    outlineVariant = Color(0xFF1E2D26)
)

val KasKuShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KasKuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val financeColors = if (darkTheme) DarkFinanceColors else LightFinanceColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = KasKuShapes,
            content = content
        )
    }
}
