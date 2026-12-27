package io.github.perso110.coins

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF8A6508), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE9B0), onPrimaryContainer = Color(0xFF2A1E00),
    secondaryContainer = Color(0xFFF3E6C4), onSecondaryContainer = Color(0xFF2A1E00),
    background = Color(0xFFF2F2F7), surface = Color(0xFFF2F2F7), surfaceVariant = Color(0xFFE5E5EA),
    surfaceContainer = Color.White, surfaceContainerHighest = Color.White, surfaceContainerHigh = Color.White,
)
private val Dark = darkColorScheme(
    primary = Color(0xFFE8C468), onPrimary = Color(0xFF2A1E00),
    primaryContainer = Color(0xFF574100), onPrimaryContainer = Color(0xFFFFE9B0),
    secondaryContainer = Color(0xFF4A3B12), onSecondaryContainer = Color(0xFFFFE9B0),
    background = Color.Black, surface = Color.Black, surfaceVariant = Color(0xFF2C2C2E),
    surfaceContainer = Color(0xFF1C1C1E), surfaceContainerHighest = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF242426),
)

/** Primary, container and on-container shades for light mode, then for dark mode. */
class Accent(val name: String, val light: Color, val lightContainer: Color, val onLight: Color,
             val dark: Color, val darkContainer: Color, val onDark: Color)

val ACCENTS = listOf(
    Accent("Gold", Color(0xFF8A6508), Color(0xFFFFE9B0), Color(0xFF2A1E00),
        Color(0xFFE8C468), Color(0xFF4A3B12), Color(0xFFFFE9B0)),
    Accent("Blue", Color(0xFF0062CC), Color(0xFFD6E7FF), Color(0xFF001B3D),
        Color(0xFF7AB6FF), Color(0xFF0F3A66), Color(0xFFD6E7FF)),
    Accent("Green", Color(0xFF1B6E3C), Color(0xFFCDF2D8), Color(0xFF00210E),
        Color(0xFF6FD695), Color(0xFF14492A), Color(0xFFCDF2D8)),
    Accent("Red", Color(0xFFB3261E), Color(0xFFFFDAD6), Color(0xFF410002),
        Color(0xFFFF8A80), Color(0xFF6B1F1A), Color(0xFFFFDAD6)),
    Accent("Purple", Color(0xFF6B3FB5), Color(0xFFEADDFF), Color(0xFF22005D),
        Color(0xFFC3A6FF), Color(0xFF43297A), Color(0xFFEADDFF)),
)

@Composable
private fun smooth(color: Color) = animateColorAsState(color, tween(350), label = "accent").value

@Composable
fun CoinTheme(dark: Boolean, accentName: String, content: @Composable () -> Unit) {
    val accent = ACCENTS.find { it.name == accentName } ?: ACCENTS.first()
    val primary = smooth(if (dark) accent.dark else accent.light)
    val container = smooth(if (dark) accent.darkContainer else accent.lightContainer)
    val onContainer = if (dark) accent.onDark else accent.onLight
    val colors = (if (dark) Dark else Light).copy(
        primary = primary, onPrimary = if (dark) Color(0xFF111111) else Color.White,
        primaryContainer = container, onPrimaryContainer = onContainer,
        secondaryContainer = container, onSecondaryContainer = onContainer,
    )
    val base = Typography()
    MaterialTheme(
        colorScheme = colors,
        typography = base.copy(
            headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
            headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        ),
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(24.dp)),
        content = content,
    )
}
