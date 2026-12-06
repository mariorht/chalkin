package es.chalkin.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ChalkinColorScheme = lightColorScheme(
    primary = ChalkinOrange,
    onPrimary = ChalkinSurface,
    primaryContainer = ChalkinOrange.copy(alpha = 0.16f),
    onPrimaryContainer = ChalkinOrangeDark,
    secondary = ChalkinTeal,
    onSecondary = ChalkinSurface,
    secondaryContainer = ChalkinTeal.copy(alpha = 0.16f),
    onSecondaryContainer = ChalkinDark,
    tertiary = ChalkinDark,
    onTertiary = ChalkinSurface,
    background = ChalkinBackground,
    onBackground = ChalkinInk,
    surface = ChalkinSurface,
    onSurface = ChalkinInk,
    surfaceVariant = ChalkinSurfaceVariant,
    onSurfaceVariant = ChalkinMuted,
    outline = ChalkinBorder,
    outlineVariant = ChalkinBorder,
    error = ChalkinError,
    onError = ChalkinSurface,
    errorContainer = ChalkinError.copy(alpha = 0.12f),
    onErrorContainer = ChalkinError,
)

private val ChalkinShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun ChalkinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChalkinColorScheme,
        typography = ChalkinTypography,
        shapes = ChalkinShapes,
        content = content,
    )
}
