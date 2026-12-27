package io.github.perso110.coins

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

@Composable
fun CoinTheme(dark: Boolean, content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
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
