package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val EmpireLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = BoardMint,
    onPrimaryContainer = EmeraldDark,
    secondary = GoldAccent,
    onSecondary = Color(0xFF281D00),
    secondaryContainer = GoldSoft,
    onSecondaryContainer = Color(0xFF433000),
    tertiary = CrimsonAccent,
    onTertiary = Color.White,
    background = ParchmentCream,
    onBackground = InkDark,
    surface = ParchmentCream,
    onSurface = InkDark,
    surfaceVariant = WarmIvory,
    onSurfaceVariant = MutedOlive,
    surfaceContainerHighest = BoardMintCenter,
    outline = BoardBorder,
    error = CrimsonAccent,
    onError = Color.White
)

private val EmpireDarkColorScheme = darkColorScheme(
    primary = Color(0xFF56C288),
    onPrimary = Color(0xFF00381E),
    primaryContainer = EmeraldPrimary,
    onPrimaryContainer = Color(0xFFBDF2D2),
    secondary = Color(0xFFF0C44B),
    onSecondary = Color(0xFF3E2D00),
    secondaryContainer = Color(0xFF5B4300),
    onSecondaryContainer = GoldSoft,
    tertiary = Color(0xFFFF8A80),
    onTertiary = Color(0xFF5F0000),
    background = DarkBoardBg,
    onBackground = DarkParchmentText,
    surface = DarkSurface,
    onSurface = DarkParchmentText,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB3C7BA),
    surfaceContainerHighest = DarkSurfaceVariant,
    outline = Color(0xFF4D725B),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5F0000)
)

@Composable
fun EmpireTycoonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EmpireDarkColorScheme else EmpireLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}
