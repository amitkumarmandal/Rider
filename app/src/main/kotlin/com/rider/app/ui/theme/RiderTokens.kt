package com.rider.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 4dp / 8dp intentional spacing grid aligned with my-planner design tokens.
 */
object RiderSpacing {
  val xxs = 4.dp
  val xs = 8.dp
  val sm = 12.dp
  val md = 16.dp
  val lg = 20.dp
  val xl = 24.dp
  val xxl = 32.dp
}

/**
 * Standardized 3-Value Corner Radius Tokens (8dp inputs/chips, 16dp surfaces, pill filters).
 */
object RiderRadii {
  val sm = 8.dp
  val lg = 16.dp
  val pill = 999.dp

  // Canonical aliases mapped to the 3-radius system
  val chip = sm
  val md = sm
  val xl = lg
  val modal = lg
}

/**
 * Centralized Slate Neutral Scale from my-planner.
 */
object RiderSlate {
  val s950 = Color(0xFF0F172A)
  val s800 = Color(0xFF1E293B)
  val s700 = Color(0xFF334155)
  val s600 = Color(0xFF475569)
  val s500 = Color(0xFF64748B)
  val s400 = Color(0xFF94A3B8)
  val s300 = Color(0xFFCBD5E1)
  val s200 = Color(0xFFE2E8F0)
  val s100 = Color(0xFFF1F5F9)
  val s50 = Color(0xFFF8FAFC)
}

/**
 * GPU-friendly motion tokens (150ms - 250ms with cubic-bezier(0.22, 1, 0.36, 1)).
 */
object RiderMotion {
  val EaseOutExpo: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
  const val FastMs = 150
  const val NormalMs = 220
  const val SlowMs = 250
  const val PressScale = 0.98f
}
