package com.rider.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RiderTeal = Color(0xFF0E7490)
val RiderTealDark = Color(0xFF083344)
val RiderAmber = Color(0xFFD97706)
val RiderEmerald = Color(0xFF059669)
val RiderCrimson = Color(0xFFDC2626)
val RiderIndigo = Color(0xFF4F46E5)

private val LightColors = lightColorScheme(
  primary = RiderTeal,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFCFFAFE),
  onPrimaryContainer = Color(0xFF083344),
  secondary = RiderAmber,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFFEF3C7),
  onSecondaryContainer = Color(0xFF78350F),
  tertiary = RiderIndigo,
  onTertiary = Color.White,
  background = Color(0xFFF8FAFC),
  onBackground = Color(0xFF0F172A),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFE2E8F0),
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFF94A3B8),
  error = RiderCrimson,
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF22D3EE),
  onPrimary = Color(0xFF083344),
  primaryContainer = Color(0xFF155E75),
  onPrimaryContainer = Color(0xFFCFFAFE),
  secondary = Color(0xFFFBBF24),
  onSecondary = Color(0xFF451A03),
  secondaryContainer = Color(0xFF78350F),
  onSecondaryContainer = Color(0xFFFEF3C7),
  tertiary = Color(0xFFA5B4FC),
  onTertiary = Color(0xFF1E1B4B),
  background = Color(0xFF0B1120),
  onBackground = Color(0xFFF1F5F9),
  surface = Color(0xFF111827),
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = Color(0xFF1E293B),
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = Color(0xFF475569),
  error = Color(0xFFF87171),
)

val RiderTypography = Typography(
  headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
  titleLarge = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
  titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
  bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
  labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun RiderTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) DarkColors else LightColors,
    typography = RiderTypography,
    content = content,
  )
}
