package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class BullionPalette(
    val goldAccent: Color,
    val goldContainer: Color,
    val goldOnContainer: Color,
    val silverAccent: Color,
    val silverContainer: Color,
    val silverOnContainer: Color,
    val profit: Color,
    val profitContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val tickerBackground: Color,
    val tickerSurface: Color,
    val tickerStroke: Color,
    val tickerTextPrimary: Color,
    val tickerTextSecondary: Color,
    val cardStroke: Color
)

val LocalBullionPalette = staticCompositionLocalOf {
    BullionPalette(
        goldAccent = GoldPrimary,
        goldContainer = GoldContainerLight,
        goldOnContainer = GoldOnContainerLight,
        silverAccent = SilverPrimary,
        silverContainer = SilverContainerLight,
        silverOnContainer = SilverOnContainerLight,
        profit = ProfitGreen,
        profitContainer = ProfitGreenLight,
        loss = LossRed,
        lossContainer = LossRedLight,
        warning = WarningAmber,
        warningContainer = WarningAmberLight,
        tickerBackground = ObsidianSurface,
        tickerSurface = ObsidianElevated,
        tickerStroke = ObsidianStroke,
        tickerTextPrimary = DarkTextPrimary,
        tickerTextSecondary = DarkTextSecondary,
        cardStroke = DividerLight
    )
}

private val LightColorScheme = lightColorScheme(
    primary = InkPrimary,
    onPrimary = IvoryBackground,
    primaryContainer = GoldContainerLight,
    onPrimaryContainer = GoldOnContainerLight,
    secondary = GoldPrimary,
    onSecondary = Color.White,
    secondaryContainer = SilverContainerLight,
    onSecondaryContainer = SilverOnContainerLight,
    tertiary = ProfitGreen,
    onTertiary = Color.White,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = SurfaceCardLight,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = InkSecondary,
    outline = DividerLight,
    outlineVariant = SurfaceChipLight,
    error = LossRed,
    onError = Color.White,
    errorContainer = LossRedLight,
    onErrorContainer = LossRed
)

private val DarkColorScheme = darkColorScheme(
    primary = GoldBright,
    onPrimary = ObsidianCanvas,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldBright,
    secondary = SilverBright,
    onSecondary = ObsidianCanvas,
    secondaryContainer = SilverContainerDark,
    onSecondaryContainer = SilverBright,
    tertiary = Color(0xFF4AD295),
    onTertiary = ObsidianCanvas,
    background = ObsidianCanvas,
    onBackground = DarkTextPrimary,
    surface = ObsidianSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = ObsidianStroke,
    outlineVariant = Color(0xFF232A35),
    error = Color(0xFFF27676),
    onError = ObsidianCanvas,
    errorContainer = LossRedDark,
    onErrorContainer = Color(0xFFF9B0B0)
)

private val BullionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BullionKhataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val palette = if (darkTheme) {
        BullionPalette(
            goldAccent = GoldBright,
            goldContainer = GoldContainerDark,
            goldOnContainer = GoldBright,
            silverAccent = SilverBright,
            silverContainer = SilverContainerDark,
            silverOnContainer = SilverBright,
            profit = Color(0xFF4AD295),
            profitContainer = ProfitGreenDark,
            loss = Color(0xFFF27676),
            lossContainer = LossRedDark,
            warning = Color(0xFFF5AD42),
            warningContainer = WarningAmberDark,
            tickerBackground = ObsidianElevated,
            tickerSurface = Color(0xFF242B36),
            tickerStroke = Color(0xFF343D4D),
            tickerTextPrimary = DarkTextPrimary,
            tickerTextSecondary = DarkTextSecondary,
            cardStroke = ObsidianStroke
        )
    } else {
        BullionPalette(
            goldAccent = GoldPrimary,
            goldContainer = GoldContainerLight,
            goldOnContainer = GoldOnContainerLight,
            silverAccent = SilverPrimary,
            silverContainer = SilverContainerLight,
            silverOnContainer = SilverOnContainerLight,
            profit = ProfitGreen,
            profitContainer = ProfitGreenLight,
            loss = LossRed,
            lossContainer = LossRedLight,
            warning = WarningAmber,
            warningContainer = WarningAmberLight,
            tickerBackground = ObsidianSurface,
            tickerSurface = ObsidianElevated,
            tickerStroke = ObsidianStroke,
            tickerTextPrimary = DarkTextPrimary,
            tickerTextSecondary = DarkTextSecondary,
            cardStroke = DividerLight
        )
    }

    CompositionLocalProvider(LocalBullionPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BullionTypography,
            shapes = BullionShapes,
            content = content
        )
    }
}
