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

// Core my-planner Brand & Accent Palette
val PrimaryIndigo = Color(0xFF4F46E5)
val SecondaryViolet = Color(0xFF7C3AED)
val AccentTeal = Color(0xFF0D9488)
val ActionOrange = Color(0xFFEA580C)

val RiderTeal = AccentTeal
val RiderTealDark = Color(0xFF0F172A)
val RiderAmber = Color(0xFFD97706)
val RiderEmerald = Color(0xFF047857)
val RiderCrimson = Color(0xFFDC2626)
val RiderIndigo = PrimaryIndigo

private val LightColors = lightColorScheme(
  primary = PrimaryIndigo,
  onPrimary = Color.White,
  primaryContainer = PrimaryIndigo.copy(alpha = 0.12f),
  onPrimaryContainer = PrimaryIndigo,
  secondary = SecondaryViolet,
  onSecondary = Color.White,
  secondaryContainer = SecondaryViolet.copy(alpha = 0.12f),
  onSecondaryContainer = SecondaryViolet,
  tertiary = AccentTeal,
  onTertiary = Color.White,
  background = RiderSlate.s50,
  onBackground = RiderSlate.s950,
  surface = Color.White,
  onSurface = RiderSlate.s950,
  surfaceVariant = RiderSlate.s100,
  onSurfaceVariant = RiderSlate.s600,
  outline = RiderSlate.s400,
  outlineVariant = RiderSlate.s200,
  error = RiderCrimson,
  onError = Color.White,
  errorContainer = Color(0xFFFEE2E2),
  onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
  primary = Color(0xFF818CF8),
  onPrimary = Color(0xFF1E1B4B),
  primaryContainer = PrimaryIndigo.copy(alpha = 0.24f),
  onPrimaryContainer = Color(0xFFE0E7FF),
  secondary = Color(0xFFA78BFA),
  onSecondary = Color(0xFF2E1065),
  secondaryContainer = SecondaryViolet.copy(alpha = 0.24f),
  onSecondaryContainer = Color(0xFFEDE9FE),
  tertiary = Color(0xFF2DD4BF),
  onTertiary = Color(0xFF042F2E),
  background = Color(0xFF0F172A),
  onBackground = Color(0xFFF8FAFC),
  surface = Color(0xFF1E293B),
  onSurface = Color(0xFFF8FAFC),
  surfaceVariant = Color(0xFF293548),
  onSurfaceVariant = Color(0xFFCBD5E1),
  outline = Color(0xFF64748B),
  outlineVariant = Color(0xFF334155),
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2),
)

val RiderTypography = Typography(
  displaySmall = TextStyle(
    fontSize = 26.sp,
    lineHeight = 32.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.5).sp,
  ),
  headlineMedium = TextStyle(
    fontSize = 22.sp,
    lineHeight = 28.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.4).sp,
  ),
  titleLarge = TextStyle(
    fontSize = 19.sp,
    lineHeight = 25.sp,
    fontWeight = FontWeight.Bold,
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
    lineHeight = 22.sp,
    fontWeight = FontWeight.Normal,
  ),
  bodyMedium = TextStyle(
    fontSize = 13.5.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.Normal,
  ),
  bodySmall = TextStyle(
    fontSize = 12.sp,
    lineHeight = 17.sp,
    fontWeight = FontWeight.Normal,
  ),
  labelLarge = TextStyle(
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
  ),
  labelMedium = TextStyle(
    fontSize = 11.5.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
  ),
  labelSmall = TextStyle(
    fontSize = 11.sp,
    lineHeight = 15.sp,
    fontWeight = FontWeight.Medium,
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
