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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class ProSalesSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val heroStart: Color,
    val heroMid: Color,
    val heroEnd: Color
)

val LocalProSalesColors = staticCompositionLocalOf {
    ProSalesSemanticColors(
        success = SuccessMint,
        successContainer = SuccessMintBg,
        warning = WarningAmber,
        warningContainer = WarningAmberBg,
        danger = DangerRose,
        dangerContainer = DangerRoseBg,
        heroStart = RoyalBlueDeep,
        heroMid = SapphirePrimary,
        heroEnd = ElectricSkyAccent
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SapphirePrimary,
    onPrimary = SapphireOnPrimary,
    primaryContainer = IceBlueContainer,
    onPrimaryContainer = IceBlueOnContainer,
    secondary = MintTealSecondary,
    onSecondary = MintTealOnSecondary,
    secondaryContainer = MintTealContainer,
    onSecondaryContainer = MintTealOnContainer,
    tertiary = VioletTertiary,
    tertiaryContainer = VioletContainer,
    background = PorcelainBackground,
    onBackground = InkSlateText,
    surface = CrispWhiteSurface,
    onSurface = InkSlateText,
    surfaceVariant = SoftSlateSurfaceVariant,
    onSurfaceVariant = CoolSlateText,
    outline = CrispHairlineOutline,
    outlineVariant = CrispHairlineOutline,
    error = DangerRose,
    errorContainer = DangerRoseBg
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSkyPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkSapphireContainer,
    onPrimaryContainer = DarkOnContainer,
    secondary = DarkMintAccent,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkMintContainer,
    onSecondaryContainer = DarkInkText,
    background = DarkMidnightBackground,
    onBackground = DarkInkText,
    surface = DarkNavySurface,
    onSurface = DarkInkText,
    surfaceVariant = DarkNavySurfaceVariant,
    onSurfaceVariant = DarkMutedSlateText,
    outline = DarkNavyOutline,
    outlineVariant = DarkNavyOutline,
    error = DarkDangerRose,
    errorContainer = DarkDangerRoseBg
)

private val ProSalesShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ProSalesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        ProSalesSemanticColors(
            success = DarkSuccessMint,
            successContainer = DarkSuccessMintBg,
            warning = DarkWarningAmber,
            warningContainer = DarkWarningAmberBg,
            danger = DarkDangerRose,
            dangerContainer = DarkDangerRoseBg,
            heroStart = DarkSapphireContainer,
            heroMid = SapphirePrimary,
            heroEnd = MintTealSecondary
        )
    } else {
        ProSalesSemanticColors(
            success = SuccessMint,
            successContainer = SuccessMintBg,
            warning = WarningAmber,
            warningContainer = WarningAmberBg,
            danger = DangerRose,
            dangerContainer = DangerRoseBg,
            heroStart = RoyalBlueDeep,
            heroMid = SapphirePrimary,
            heroEnd = ElectricSkyAccent
        )
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalProSalesColors provides semanticColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ProSalesTypography,
            shapes = ProSalesShapes,
            content = content
        )
    }
}
