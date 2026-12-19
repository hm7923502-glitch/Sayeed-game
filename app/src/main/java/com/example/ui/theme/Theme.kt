package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KuroganeDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = VoidObsidian,
    primaryContainer = CyanTint,
    onPrimaryContainer = ElectricCyan,
    secondary = CrimsonSignal,
    onSecondary = TextPrimary,
    secondaryContainer = CrimsonTint,
    onSecondaryContainer = CrimsonSignal,
    tertiary = AmberGold,
    onTertiary = VoidObsidian,
    tertiaryContainer = AmberTint,
    onTertiaryContainer = AmberGold,
    background = VoidObsidian,
    onBackground = TextPrimary,
    surface = TacticalSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = TextSecondary,
    outline = SteelBorder,
    outlineVariant = DeepCyan,
    error = CrimsonSignal,
    onError = TextPrimary
)

val KuroganeShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun KuroganeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = KuroganeDarkColorScheme,
        typography = KuroganeTypography,
        shapes = KuroganeShapes,
        content = content
    )
}
