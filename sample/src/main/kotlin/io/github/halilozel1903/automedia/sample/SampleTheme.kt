package io.github.halilozel1903.automedia.sample

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** A sea blue theme with a coral accent for Tidewave. */
@Composable
fun SampleTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) {
        darkColorScheme(
            primary = Color(0xFF8BD0EF),
            onPrimary = Color(0xFF003547),
            primaryContainer = Color(0xFF004D66),
            onPrimaryContainer = Color(0xFFBFE9FF),
            secondary = Color(0xFFB4CAD6),
            onSecondary = Color(0xFF1F333C),
            secondaryContainer = Color(0xFF354A53),
            onSecondaryContainer = Color(0xFFD0E6F2),
            tertiary = Color(0xFFFFB59F),
            onTertiary = Color(0xFF5B1A08),
            tertiaryContainer = Color(0xFF7A2F1B),
            onTertiaryContainer = Color(0xFFFFDBD0),
            background = Color(0xFF0F1417),
            onBackground = Color(0xFFDEE3E7),
            surface = Color(0xFF0F1417),
            onSurface = Color(0xFFDEE3E7),
            surfaceVariant = Color(0xFF40484C),
            onSurfaceVariant = Color(0xFFC0C8CD),
            surfaceContainerLow = Color(0xFF171C20),
            surfaceContainer = Color(0xFF1B2024),
            surfaceContainerHigh = Color(0xFF252B2E),
            surfaceContainerHighest = Color(0xFF303539),
            outline = Color(0xFF8A9297),
            outlineVariant = Color(0xFF40484C),
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF00658A),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFC3E8FF),
            onPrimaryContainer = Color(0xFF001E2C),
            secondary = Color(0xFF4D616C),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD0E6F2),
            onSecondaryContainer = Color(0xFF081E27),
            tertiary = Color(0xFF9C4127),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFDBD0),
            onTertiaryContainer = Color(0xFF3A0B00),
            background = Color(0xFFF6FAFE),
            onBackground = Color(0xFF171C1F),
            surface = Color(0xFFF6FAFE),
            onSurface = Color(0xFF171C1F),
            surfaceVariant = Color(0xFFDCE3E9),
            onSurfaceVariant = Color(0xFF40484C),
            surfaceContainerLow = Color(0xFFF0F4F8),
            surfaceContainer = Color(0xFFEAEEF2),
            surfaceContainerHigh = Color(0xFFE4E9ED),
            surfaceContainerHighest = Color(0xFFDFE3E7),
            outline = Color(0xFF70787D),
            outlineVariant = Color(0xFFC0C8CD),
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
