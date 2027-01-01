package com.rider.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Glossy Pearl-White & Champagne-Gold theme tokens.
 */
object ChampagneGlassTokens {
  val BgTop = Color(0xFFFDFBF7)
  val BgBottom = Color(0xFFF5EFE6)
  val CardFill = Color.White.copy(alpha = 0.78f)
  val CardBgStrong = Color.White.copy(alpha = 0.90f)
  val GoldBorder = Color(0xFFD4AF6E).copy(alpha = 0.35f)
  val GoldBorderStrong = Color(0xFFD4AF6E).copy(alpha = 0.65f)
  val HeadingDark = Color(0xFF111827)
  val BronzeGold = Color(0xFFB47B2B)
  val GoldAccent = Color(0xFFD49B35)
  val GoldBright = Color(0xFFF7D08A)
  val GoldButtonEnd = Color(0xFFD99B38)
  val MutedSlate = Color(0xFF64748B)
  val ShadowAmbient = Color(0xFF0F172A).copy(alpha = 0.06f)
  val DangerBg = Color(0xFFFEF2F2)
  val DangerBorder = Color(0xFFFCA5A5)
  val DangerText = Color(0xFFDC2626)
  val AmberPillBg = Color(0xFFFEF3C7).copy(alpha = 0.80f)
}

@Composable
fun ChampagnePearlCanvas(modifier: Modifier = Modifier) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(ChampagneGlassTokens.BgTop, ChampagneGlassTokens.BgBottom))),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      val ribbon1 = Path().apply {
        moveTo(-w * 0.08f, h * 0.16f)
        cubicTo(w * 0.28f, h * 0.04f, w * 0.72f, h * 0.28f, w * 1.08f, h * 0.10f)
      }
      drawPath(
        path = ribbon1,
        brush = Brush.horizontalGradient(
          listOf(Color.White.copy(alpha = 0.55f), ChampagneGlassTokens.GoldBright.copy(alpha = 0.22f), Color.Transparent),
        ),
        style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round),
      )
      val ribbon2 = Path().apply {
        moveTo(-w * 0.06f, h * 0.72f)
        cubicTo(w * 0.30f, h * 0.55f, w * 0.72f, h * 0.86f, w * 1.10f, h * 0.42f)
      }
      drawPath(
        path = ribbon2,
        brush = Brush.horizontalGradient(
          listOf(ChampagneGlassTokens.GoldBright.copy(alpha = 0.18f), Color.White.copy(alpha = 0.50f), Color.Transparent),
        ),
        style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
      )
    }
  }
}

/**
 * AuraIOS Glossy Light Theme tokens extracted from:
 * AuraIOS/App/Theme/AuraColors.swift, AuraDesignSystem.swift, PremiumThemeEngine.swift
 */
object AuraLightTokens {
  val BaseBackground = Color(0xFFF6F4FF)
  val OrbLavender = Color(0xFFDDD6FE)
  val OrbIceBlue = Color(0xFFBAE6FD)
  val OrbPaleRose = Color(0xFFFBCFE8)
  val CardFill = Color.White.copy(alpha = 0.78f)
  val CardBorderTop = Color.White
  val CardBorderMid = Color.White.copy(alpha = 0.30f)
  val CardBorderBottom = Color.White.copy(alpha = 0.85f)
  val ShadowTint = Color(0xFF4C1D95).copy(alpha = 0.08f)

  val PrimaryIndigo = Color(0xFF4F46E5)
  val SecondaryViolet = Color(0xFF7C3AED)
  val AccentTeal = Color(0xFF0D9488)
  val SuccessEmerald = Color(0xFF059669)
  val WarningAmber = Color(0xFFD97706)
  val DangerRed = Color(0xFFDC2626)
  val TextPrimary = Color(0xFF0F172A)
  val TextSecondary = Color(0xFF475569)
  val TextMuted = Color(0xFF64748B)
}

val GlossyBackgroundBrush = Brush.linearGradient(
  colors = listOf(
    ChampagneGlassTokens.BgTop,
    Color(0xFFFAF6EE),
    ChampagneGlassTokens.BgBottom,
  ),
)

val GlossyButtonBrush = Brush.verticalGradient(
  colors = listOf(
    Color(0xFFFFE082),
    Color(0xFFF59E0B),
    Color(0xFFD97706),
  ),
)

@Composable
fun AuraPastelCanvas(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize().background(AuraLightTokens.BaseBackground)) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(AuraLightTokens.OrbLavender.copy(alpha = 0.72f), Color.Transparent),
          center = Offset(w * 0.12f, h * 0.08f),
          radius = w * 0.85f,
        ),
        center = Offset(w * 0.12f, h * 0.08f),
        radius = w * 0.85f,
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(AuraLightTokens.OrbIceBlue.copy(alpha = 0.68f), Color.Transparent),
          center = Offset(w * 0.85f, h * 0.45f),
          radius = w * 0.80f,
        ),
        center = Offset(w * 0.85f, h * 0.45f),
        radius = w * 0.80f,
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(AuraLightTokens.OrbPaleRose.copy(alpha = 0.70f), Color.Transparent),
          center = Offset(w * 0.15f, h * 0.88f),
          radius = w * 0.90f,
        ),
        center = Offset(w * 0.15f, h * 0.88f),
        radius = w * 0.90f,
      )
    }
  }
}

@Immutable
data class RiderSemanticColors(
  val primaryAction: Color,
  val onPrimaryAction: Color,
  val warningText: Color,
  val successText: Color,
  val dangerText: Color,
  val selection: Color,
  val surface: Color,
  val background: Color,
  val onSurface: Color,
)

private val LightSemanticColors = RiderSemanticColors(
  primaryAction = ChampagneGlassTokens.GoldButtonEnd,
  onPrimaryAction = ChampagneGlassTokens.HeadingDark,
  warningText = AuraLightTokens.WarningAmber,
  successText = AuraLightTokens.SuccessEmerald,
  dangerText = AuraLightTokens.DangerRed,
  selection = ChampagneGlassTokens.BronzeGold,
  surface = Color.White,
  background = ChampagneGlassTokens.BgTop,
  onSurface = ChampagneGlassTokens.HeadingDark,
)

private val DarkSemanticColors = RiderSemanticColors(
  primaryAction = Color(0xFFF2B705),
  onPrimaryAction = Color(0xFF14171A),
  warningText = Color(0xFFF2B705),
  successText = Color(0xFF34D399),
  dangerText = Color(0xFFF87171),
  selection = Color(0xFFF4F5F3),
  surface = Color(0xFF1E2226),
  background = Color(0xFF14171A),
  onSurface = Color(0xFFF4F5F3),
)

val LocalRiderColors = staticCompositionLocalOf { LightSemanticColors }

object RiderThemeTokens {
  val colors: RiderSemanticColors
    @Composable
    @ReadOnlyComposable
    get() = LocalRiderColors.current
}

// AuraIOS Glossy Light Theme Palette (Cupertino Indigo, Violet, Pastel Lavender-Ice-Rose)
val MilestoneAsphalt = AuraLightTokens.TextPrimary
val MilestoneConcrete = AuraLightTokens.BaseBackground
val MilestoneYellow = Color(0xFFF59E0B)
val HighwayGreen = AuraLightTokens.PrimaryIndigo
val SignalRed = AuraLightTokens.DangerRed

val PrimaryIndigo = ChampagneGlassTokens.BronzeGold
val SecondaryViolet = ChampagneGlassTokens.GoldAccent
val AccentTeal = AuraLightTokens.AccentTeal
val ActionOrange = ChampagneGlassTokens.GoldAccent

val RiderTeal = AuraLightTokens.AccentTeal
val RiderTealDark = AuraLightTokens.TextPrimary
val RiderAmber = AuraLightTokens.WarningAmber
val RiderEmerald = Color(0xFF10B981)
val RiderCrimson = AuraLightTokens.DangerRed
val RiderIndigo = ChampagneGlassTokens.BronzeGold

private val LightColors = lightColorScheme(
  primary = ChampagneGlassTokens.BronzeGold,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFFEF3C7),
  onPrimaryContainer = ChampagneGlassTokens.HeadingDark,
  secondary = ChampagneGlassTokens.GoldAccent,
  onSecondary = ChampagneGlassTokens.HeadingDark,
  secondaryContainer = Color(0xFFFAF0D7),
  onSecondaryContainer = ChampagneGlassTokens.HeadingDark,
  tertiary = AuraLightTokens.AccentTeal,
  onTertiary = Color.White,
  background = ChampagneGlassTokens.BgTop,
  onBackground = ChampagneGlassTokens.HeadingDark,
  surface = Color.White,
  onSurface = ChampagneGlassTokens.HeadingDark,
  surfaceVariant = Color(0xFFFAF6EE),
  onSurfaceVariant = ChampagneGlassTokens.MutedSlate,
  outline = ChampagneGlassTokens.GoldBorderStrong,
  outlineVariant = ChampagneGlassTokens.GoldBorder,
  error = AuraLightTokens.DangerRed,
  onError = Color.White,
  errorContainer = ChampagneGlassTokens.DangerBg,
  onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkColors = darkColorScheme(
  primary = MilestoneYellow,
  onPrimary = MilestoneAsphalt,
  primaryContainer = MilestoneYellow.copy(alpha = 0.22f),
  onPrimaryContainer = Color(0xFFFEF3C7),
  secondary = HighwayGreen,
  onSecondary = Color.White,
  secondaryContainer = HighwayGreen.copy(alpha = 0.28f),
  onSecondaryContainer = Color(0xFFD1FAE5),
  tertiary = Color(0xFF34D399),
  onTertiary = MilestoneAsphalt,
  background = MilestoneAsphalt,
  onBackground = Color(0xFFF4F5F3),
  surface = Color(0xFF1E2226),
  onSurface = Color(0xFFF4F5F3),
  surfaceVariant = Color(0xFF2A3036),
  onSurfaceVariant = Color(0xFFCBD5E1),
  outline = Color(0xFF64748B),
  outlineVariant = Color(0xFF333940),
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
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
  ),
  labelSmall = TextStyle(
    fontSize = 12.sp,
    lineHeight = 16.sp,
    fontWeight = FontWeight.Medium,
    fontFeatureSettings = "tnum",
  ),
)

@Composable
fun RiderTheme(
  darkTheme: Boolean = false,
  content: @Composable () -> Unit,
) {
  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
  CompositionLocalProvider(LocalRiderColors provides semanticColors) {
    MaterialTheme(
      colorScheme = if (darkTheme) DarkColors else LightColors,
      typography = RiderTypography,
      content = content,
    )
  }
}
