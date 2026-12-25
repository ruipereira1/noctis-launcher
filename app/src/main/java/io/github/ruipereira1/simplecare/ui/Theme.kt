package io.github.ruipereira1.simplecare.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

// Contraste do texto sobre os fundos: 4,5:1 ou superior (WCAG AA).
private val Colors = lightColorScheme(
    primary = Color(0xFF1556C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FC),
    onPrimaryContainer = Color(0xFF0B2F6B),
    secondaryContainer = Color(0xFFDCE8FC),
    onSecondaryContainer = Color(0xFF0B2F6B),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF10213A),
    surface = Color.White,
    onSurface = Color(0xFF10213A),
    surfaceVariant = Color(0xFFE6ECF5),
    onSurfaceVariant = Color(0xFF46566E),
    outline = Color(0xFF6B7A90),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFCE4E2),
    onErrorContainer = Color(0xFF7A1610),
)

private val Rounded = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

/** [textScale] soma-se ao tamanho de letra que a pessoa já tenha no Android. */
@Composable
fun SimpleCareTheme(textScale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, (density.fontScale * textScale).coerceAtMost(2f)),
    ) {
        MaterialTheme(colorScheme = Colors, shapes = Rounded, content = content)
    }
}
