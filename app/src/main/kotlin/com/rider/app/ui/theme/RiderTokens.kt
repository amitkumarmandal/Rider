package com.rider.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.unit.dp

/**
 * 4dp / 8dp intentional spacing grid.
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
 * Consistent corner radius scale.
 */
object RiderRadii {
  val sm = 8.dp
  val md = 12.dp
  val lg = 16.dp
  val xl = 20.dp
  val pill = 999.dp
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
