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

// Deliberate Primary Accent + Restrained Neutral Surfaces (WCAG AA contrast)
val RiderTeal = Color(0xFF0B6E8C)
val RiderTealDark = Color(0xFF072F3D)
val RiderAmber = Color(0xFFB45309)
val RiderEmerald = Color(0xFF047857)
val RiderCrimson = Color(0xFFB91C1C)
val RiderIndigo = Color(0xFF4338CA)

private val LightColors = lightColorScheme(
  primary = RiderTeal,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F4F8),
  onPrimaryContainer = Color(0xFF062E3B),
  secondary = Color(0xFF334155),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE2E8F0),
  onSecondaryContainer = Color(0xFF0F172A),
  tertiary = RiderIndigo,
  onTertiary = Color.White,
  background = Color(0xFFF8FAFC),
  onBackground = Color(0xFF0F172A),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFF1F5F9),
  onSurfaceVariant = Color(0xFF475569),
  outline = Color(0xFF64748B),
  outlineVariant = Color(0xFFCBD5E1),
  error = RiderCrimson,
  onError = Color.White,
  errorContainer = Color(0xFFFEE2E2),
  onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF22D3EE),
  onPrimary = Color(0xFF052B36),
  primaryContainer = Color(0xFF0E4A5C),
  onPrimaryContainer = Color(0xFFCFFAFE),
  secondary = Color(0xFFCBD5E1),
  onSecondary = Color(0xFF0F172A),
  secondaryContainer = Color(0xFF1E293B),
  onSecondaryContainer = Color(0xFFF1F5F9),
  tertiary = Color(0xFFA5B4FC),
  onTertiary = Color(0xFF1E1B4B),
  background = Color(0xFF090D16),
  onBackground = Color(0xFFF8FAFC),
  surface = Color(0xFF111827),
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = Color(0xFF172030),
  onSurfaceVariant = Color(0xFF94A3B8),
  outline = Color(0xFF64748B),
  outlineVariant = Color(0xFF263244),
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2),
)

val RiderTypography = Typography(
  displaySmall = TextStyle(
    fontSize = 28.sp,
    lineHeight = 34.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.6).sp,
  ),
  headlineMedium = TextStyle(
    fontSize = 24.sp,
    lineHeight = 30.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.45).sp,
  ),
  titleLarge = TextStyle(
    fontSize = 19.sp,
    lineHeight = 26.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.25).sp,
  ),
  titleMedium = TextStyle(
    fontSize = 16.sp,
    lineHeight = 22.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.1).sp,
  ),
  titleSmall = TextStyle(
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
  ),
  bodyLarge = TextStyle(
    fontSize = 15.sp,
    lineHeight = 23.sp,
    fontWeight = FontWeight.Normal,
  ),
  bodyMedium = TextStyle(
    fontSize = 14.sp,
    lineHeight = 21.sp,
    fontWeight = FontWeight.Normal,
  ),
  bodySmall = TextStyle(
    fontSize = 12.5.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.1.sp,
  ),
  labelLarge = TextStyle(
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
  ),
  labelMedium = TextStyle(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.2.sp,
    fontFeatureSettings = "tnum",
  ),
  labelSmall = TextStyle(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.3.sp,
    fontFeatureSettings = "tnum",
  ),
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
