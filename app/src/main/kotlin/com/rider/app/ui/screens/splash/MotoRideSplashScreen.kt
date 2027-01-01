package com.rider.app.ui.screens.splash

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object SplashTokens {
  val MidnightNavy = Color(0xFF0B1224)
  val TwilightLavender = Color(0xFF2B325C)
  val PeachGoldHorizon = Color(0xFFE6C19C)
  val GoldBright = Color(0xFFFCE3A4)
  val GoldMid = Color(0xFFF2C97D)
  val GoldDeep = Color(0xFFC6923A)
  val GoldBronze = Color(0xFFB8863B)
  val SubtitleOffWhite = Color(0xFFE2E8F0)
  val StatusSilverBlue = Color(0xFF94A3B8)

  val HeroSize: Dp = 186.dp
  val BackingPlateSize: Dp = 194.dp
  val HeroCornerRadius: Dp = 30.dp
  val ProgressTrackHeight: Dp = 7.dp
  val ProgressTrackWidth: Dp = 240.dp
  val SlideUpOffsetDp = 12f

  val EaseOutExpo = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

  const val MinDisplayMs = 2200L
  const val SafeTimeoutMs = 4500L
  const val HeroRevealMs = 600
  const val GlassSettleMs = 800
  const val LockupRevealMs = 650
  const val SubtitleDelayMs = 150L
  const val ProgressToReadyMs = 1400
  const val ExitTransitionMs = 420
}

/**
 * Premium 60fps animated Splash Screen for MOTO RIDE.
 *
 * Ties the final 85% -> 100% progress bar completion to real [isSessionReady] initialization
 * with a minimum 2.2s display window and a safe timeout fallback so startup never stalls.
 * Respects system Reduce Motion (`ANIMATOR_DURATION_SCALE == 0f`).
 */
@Composable
fun MotoRideSplashScreen(
  isSessionReady: Boolean,
  onSplashFinished: () -> Unit,
) {
  val context = LocalContext.current
  val reduceMotion = remember(context) {
    runCatching {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
  }

  val atmosphereAlpha = remember { Animatable(0f) }
  val heroAlpha = remember { Animatable(0f) }
  val heroScale = remember { Animatable(if (reduceMotion) 1f else 0.90f) }
  val glassPlateProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val orbitalAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
  val titleAlpha = remember { Animatable(0f) }
  val titleSlideY = remember { Animatable(if (reduceMotion) 0f else SplashTokens.SlideUpOffsetDp) }
  val subtitleAlpha = remember { Animatable(0f) }
  val progressValue = remember { Animatable(0f) }
  val statusAlpha = remember { Animatable(0f) }
  val exitScale = remember { Animatable(1f) }
  val exitAlpha = remember { Animatable(1f) }

  var minTimeElapsed by remember { mutableStateOf(false) }
  var timedOut by remember { mutableStateOf(false) }
  var exitStarted by remember { mutableStateOf(false) }

  // Infinite subtle animations (paused completely when Reduce Motion is active)
  val starTwinkle: Float
  val orbitalSweep: Float
  val statusBreath: Float
  if (reduceMotion) {
    starTwinkle = 0.65f
    orbitalSweep = 0f
    statusBreath = 1.0f
  } else {
    val infiniteTransition = rememberInfiniteTransition(label = "splashInfinite")
    starTwinkle = infiniteTransition.animateFloat(
      initialValue = 0.35f,
      targetValue = 0.95f,
      animationSpec = infiniteRepeatable(
        animation = tween(1800, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "starTwinkle",
    ).value
    orbitalSweep = infiniteTransition.animateFloat(
      initialValue = -3f,
      targetValue = 4f,
      animationSpec = infiniteRepeatable(
        animation = tween(2400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "orbitalSweep",
    ).value
    statusBreath = infiniteTransition.animateFloat(
      initialValue = 0.65f,
      targetValue = 1.0f,
      animationSpec = infiniteRepeatable(
        animation = tween(1100, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "statusBreath",
    ).value
  }

  // Choreographed entrance sequence
  LaunchedEffect(reduceMotion) {
    if (reduceMotion) {
      atmosphereAlpha.snapTo(1f)
      heroAlpha.animateTo(1f, tween(350))
      titleAlpha.animateTo(1f, tween(300))
      subtitleAlpha.animateTo(1f, tween(250))
      statusAlpha.animateTo(1f, tween(250))
      progressValue.animateTo(0.85f, tween(900))
    } else {
      // 0.0s - 0.6s: Atmosphere + Hero Squircle reveal
      launch { atmosphereAlpha.animateTo(1f, tween(SplashTokens.HeroRevealMs, easing = SplashTokens.EaseOutExpo)) }
      launch { heroAlpha.animateTo(1f, tween(SplashTokens.HeroRevealMs, easing = SplashTokens.EaseOutExpo)) }
      launch { heroScale.animateTo(1f, tween(SplashTokens.HeroRevealMs, easing = SplashTokens.EaseOutExpo)) }

      // 0.4s - 1.2s: Glass backing plates & Orbital glow
      launch {
        delay(400L)
        launch { glassPlateProgress.animateTo(1f, tween(SplashTokens.GlassSettleMs, easing = SplashTokens.EaseOutExpo)) }
        launch { orbitalAlpha.animateTo(1f, tween(SplashTokens.GlassSettleMs, easing = SplashTokens.EaseOutExpo)) }
      }

      // 0.8s - 1.5s: Brand lockup + 150ms staggered subtitle
      launch {
        delay(800L)
        launch { titleAlpha.animateTo(1f, tween(SplashTokens.LockupRevealMs, easing = SplashTokens.EaseOutExpo)) }
        launch { titleSlideY.animateTo(0f, tween(SplashTokens.LockupRevealMs, easing = SplashTokens.EaseOutExpo)) }
        delay(SplashTokens.SubtitleDelayMs)
        subtitleAlpha.animateTo(1f, tween(550, easing = SplashTokens.EaseOutExpo))
      }

      // 1.0s - 2.4s: Loading bar 0% -> 85% + status reveal
      launch {
        delay(1000L)
        launch { statusAlpha.animateTo(1f, tween(450, easing = SplashTokens.EaseOutExpo)) }
        progressValue.animateTo(0.85f, tween(SplashTokens.ProgressToReadyMs, easing = SplashTokens.EaseOutExpo))
      }
    }
  }

  // Minimum display window + safe timeout fallback
  LaunchedEffect(Unit) {
    launch {
      delay(SplashTokens.MinDisplayMs)
      minTimeElapsed = true
    }
    launch {
      delay(SplashTokens.SafeTimeoutMs)
      timedOut = true
    }
  }

  // Final 85% -> 100% completion + Exit Transition
  LaunchedEffect(minTimeElapsed, isSessionReady, timedOut) {
    if (!exitStarted && minTimeElapsed && (isSessionReady || timedOut)) {
      exitStarted = true
      progressValue.animateTo(1f, tween(320, easing = SplashTokens.EaseOutExpo))
      delay(120L)
      if (!reduceMotion) {
        launch { exitScale.animateTo(1.05f, tween(SplashTokens.ExitTransitionMs, easing = SplashTokens.EaseOutExpo)) }
      }
      exitAlpha.animateTo(0f, tween(SplashTokens.ExitTransitionMs, easing = SplashTokens.EaseOutExpo))
      onSplashFinished()
    }
  }

  val starAlpha = if (reduceMotion) 0.65f else starTwinkle
  val orbitalAngle = if (reduceMotion) 0f else orbitalSweep
  val statusBreathingAlpha = if (reduceMotion) statusAlpha.value else statusAlpha.value * statusBreath

  Box(
    modifier = Modifier
      .fillMaxSize()
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
          }
        }
      }
      .graphicsLayer {
        alpha = exitAlpha.value
        scaleX = exitScale.value
        scaleY = exitScale.value
      }
      .background(SplashTokens.MidnightNavy)
      .background(
        Brush.verticalGradient(
          0.0f to SplashTokens.MidnightNavy,
          0.28f to SplashTokens.TwilightLavender,
          0.46f to SplashTokens.PeachGoldHorizon.copy(alpha = 0.72f),
          0.66f to SplashTokens.TwilightLavender.copy(alpha = 0.88f),
          1.0f to SplashTokens.MidnightNavy,
        ),
      ),
  ) {
    // Full-bleed Atmospheric Canvas: Stars, Horizon Glow, Mountain Silhouettes, Highway Lines, Corner Gold Arcs
    Canvas(modifier = Modifier.fillMaxSize().alpha(atmosphereAlpha.value)) {
      val w = size.width
      val h = size.height

      // Horizon radial peach-gold glow behind centerpiece
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            SplashTokens.PeachGoldHorizon.copy(alpha = 0.48f),
            SplashTokens.TwilightLavender.copy(alpha = 0.16f),
            Color.Transparent,
          ),
          center = Offset(w * 0.52f, h * 0.42f),
          radius = w * 0.72f,
        ),
        center = Offset(w * 0.52f, h * 0.42f),
        radius = w * 0.72f,
      )

      // Twinkling star particles in upper sky
      val stars = listOf(
        Triple(0.14f, 0.11f, 2.2f),
        Triple(0.28f, 0.08f, 1.8f),
        Triple(0.45f, 0.14f, 2.6f),
        Triple(0.68f, 0.09f, 2.0f),
        Triple(0.84f, 0.15f, 2.4f),
        Triple(0.21f, 0.21f, 1.6f),
        Triple(0.76f, 0.22f, 1.9f),
        Triple(0.91f, 0.26f, 1.5f),
      )
      stars.forEachIndexed { idx, (sx, sy, r) ->
        val localAlpha = if (idx % 2 == 0) starAlpha else (1.15f - starAlpha).coerceIn(0.25f, 0.9f)
        drawCircle(
          color = Color.White.copy(alpha = localAlpha * 0.75f),
          radius = r.dp.toPx(),
          center = Offset(w * sx, h * sy),
        )
      }

      // Subtle low-opacity mountain silhouettes across horizon
      val mountainPath = Path().apply {
        moveTo(0f, h * 0.56f)
        lineTo(w * 0.16f, h * 0.48f)
        lineTo(w * 0.34f, h * 0.53f)
        lineTo(w * 0.52f, h * 0.46f)
        lineTo(w * 0.74f, h * 0.52f)
        lineTo(w * 0.90f, h * 0.47f)
        lineTo(w, h * 0.54f)
        lineTo(w, h * 0.68f)
        lineTo(0f, h * 0.68f)
        close()
      }
      drawPath(
        path = mountainPath,
        color = SplashTokens.MidnightNavy.copy(alpha = 0.28f),
      )

      // Faint highway perspective lines below centerpiece
      val horizonY = h * 0.56f
      val bottomY = h * 0.98f
      val centerX = w * 0.5f
      listOf(-0.46f, -0.22f, 0.22f, 0.46f).forEach { spread ->
        drawLine(
          brush = Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.14f)),
            startY = horizonY,
            endY = bottomY,
          ),
          start = Offset(centerX + w * (spread * 0.15f), horizonY),
          end = Offset(centerX + w * spread, bottomY),
          strokeWidth = 1.2.dp.toPx(),
        )
      }

      // Decorative gold light-arc curves in top-left and bottom-right corners
      drawArc(
        brush = Brush.linearGradient(
          colors = listOf(SplashTokens.GoldBright.copy(alpha = 0.55f), SplashTokens.GoldBronze.copy(alpha = 0.15f)),
        ),
        startAngle = 20f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(-w * 0.28f, -h * 0.06f),
        size = Size(w * 0.75f, h * 0.24f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )
      drawArc(
        brush = Brush.linearGradient(
          colors = listOf(SplashTokens.GoldBronze.copy(alpha = 0.15f), SplashTokens.GoldBright.copy(alpha = 0.60f)),
        ),
        startAngle = 190f,
        sweepAngle = 105f,
        useCenter = false,
        topLeft = Offset(w * 0.52f, h * 0.80f),
        size = Size(w * 0.72f, h * 0.26f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    // Foreground Content inside System Safe Insets
    Column(
      modifier = Modifier
        .fillMaxSize()
        .systemBarsPadding()
        .padding(horizontal = 24.dp, vertical = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Spacer(Modifier.height(24.dp))

      // Hero Centerpiece + Typography Lockup
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(22.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(250.dp)
            .graphicsLayer {
              alpha = heroAlpha.value
              scaleX = heroScale.value
              scaleY = heroScale.value
            },
        ) {
          // Frosted-glass backing plate 1 (top-right offset)
          Surface(
            shape = RoundedCornerShape(SplashTokens.HeroCornerRadius),
            color = Color.White.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.32f)),
            modifier = Modifier
              .size(SplashTokens.BackingPlateSize)
              .graphicsLayer {
                alpha = glassPlateProgress.value
                translationX = 10.dp.toPx() * glassPlateProgress.value
                translationY = -8.dp.toPx() * glassPlateProgress.value
                rotationZ = 8f * glassPlateProgress.value
              },
          ) {}

          // Frosted-glass backing plate 2 (bottom-left offset)
          Surface(
            shape = RoundedCornerShape(SplashTokens.HeroCornerRadius),
            color = Color.White.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, SplashTokens.GoldMid.copy(alpha = 0.32f)),
            modifier = Modifier
              .size(SplashTokens.BackingPlateSize)
              .graphicsLayer {
                alpha = glassPlateProgress.value
                translationX = -10.dp.toPx() * glassPlateProgress.value
                translationY = 8.dp.toPx() * glassPlateProgress.value
                rotationZ = -7f * glassPlateProgress.value
              },
          ) {}

          // Hero Rounded-Square Artwork Frame
          Box(
            modifier = Modifier
              .size(SplashTokens.HeroSize)
              .clip(RoundedCornerShape(SplashTokens.HeroCornerRadius))
              .border(
                width = 1.6.dp,
                brush = Brush.linearGradient(
                  colors = listOf(SplashTokens.GoldBright, SplashTokens.GoldBronze, Color.White.copy(alpha = 0.85f)),
                ),
                shape = RoundedCornerShape(SplashTokens.HeroCornerRadius),
              ),
          ) {
            Image(
              painter = painterResource(id = R.drawable.rider_brand_logo),
              contentDescription = "Moto Ride Hero",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          }

          // Sleek Metallic Gold 3D Orbital Ring tilted diagonally around the frame
          Canvas(
            modifier = Modifier
              .fillMaxSize()
              .alpha(orbitalAlpha.value),
          ) {
            rotate(degrees = -26f + orbitalAngle) {
              val ovalW = size.width * 0.98f
              val ovalH = size.height * 0.36f
              val topLeft = Offset((size.width - ovalW) / 2f, (size.height - ovalH) / 2f)
              drawOval(
                brush = Brush.linearGradient(
                  colors = listOf(
                    SplashTokens.GoldBright,
                    SplashTokens.GoldMid,
                    SplashTokens.GoldBronze,
                    SplashTokens.GoldBright,
                  ),
                ),
                topLeft = topLeft,
                size = Size(ovalW, ovalH),
                style = Stroke(width = 4.dp.toPx()),
              )
              // Soft specular glints on ring edges
              drawCircle(
                brush = Brush.radialGradient(listOf(Color.White, Color.Transparent)),
                radius = 7.dp.toPx(),
                center = Offset(topLeft.x + 6.dp.toPx(), topLeft.y + ovalH * 0.55f),
              )
              drawCircle(
                brush = Brush.radialGradient(listOf(SplashTokens.GoldBright, Color.Transparent)),
                radius = 6.dp.toPx(),
                center = Offset(topLeft.x + ovalW - 6.dp.toPx(), topLeft.y + ovalH * 0.45f),
              )
            }
          }
        }

        // Brand Typography Lockup
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.graphicsLayer {
              alpha = titleAlpha.value
              translationY = titleSlideY.value.dp.toPx()
            },
          ) {
            GoldWingAccent(isLeft = true)
            Text(
              text = buildAnnotatedString {
                withStyle(SpanStyle(color = Color.White)) {
                  append("MOTO ")
                }
                withStyle(
                  SpanStyle(
                    brush = Brush.linearGradient(
                      colors = listOf(SplashTokens.GoldBright, SplashTokens.GoldDeep),
                    ),
                  ),
                ) {
                  append("RIDE")
                }
              },
              fontSize = 32.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 3.sp,
            )
            GoldWingAccent(isLeft = false)
          }

          Text(
            text = "Plan • Explore • Create Memories",
            color = SplashTokens.SubtitleOffWhite,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
            modifier = Modifier.alpha(subtitleAlpha.value),
          )
        }
      }

      // Bottom Progress Track & Status
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(bottom = 12.dp),
      ) {
        Box(
          modifier = Modifier
            .width(SplashTokens.ProgressTrackWidth)
            .height(SplashTokens.ProgressTrackHeight)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape),
          contentAlignment = Alignment.CenterStart,
        ) {
          val fraction = progressValue.value.coerceIn(0f, 1f)
          if (fraction > 0.01f) {
            Box(
              modifier = Modifier
                .fillMaxWidth(fraction)
                .height(SplashTokens.ProgressTrackHeight)
                .clip(CircleShape)
                .background(
                  Brush.horizontalGradient(
                    colors = listOf(SplashTokens.GoldBronze, SplashTokens.GoldMid, Color.White),
                  ),
                ),
            )
            // Bright flare spark at leading tip
            val flareOffset = (SplashTokens.ProgressTrackWidth * fraction - 5.5.dp)
              .coerceIn(0.dp, SplashTokens.ProgressTrackWidth - 11.dp)
            Box(
              modifier = Modifier
                .offset(x = flareOffset)
                .size(11.dp)
                .clip(CircleShape)
                .background(
                  Brush.radialGradient(
                    colors = listOf(Color.White, SplashTokens.GoldBright.copy(alpha = 0.7f), Color.Transparent),
                  ),
                ),
            )
          }
        }

        Text(
          text = "Igniting your journey...",
          color = SplashTokens.StatusSilverBlue,
          fontSize = 12.5.sp,
          fontWeight = FontWeight.Medium,
          letterSpacing = 0.4.sp,
          modifier = Modifier.alpha(statusBreathingAlpha),
        )
      }
    }
  }
}

@Composable
private fun GoldWingAccent(isLeft: Boolean) {
  Canvas(modifier = Modifier.size(width = 22.dp, height = 14.dp)) {
    val startX = if (isLeft) size.width else 0f
    val endX = if (isLeft) 0f else size.width
    listOf(0.2f to 1f, 0.5f to 0.75f, 0.8f to 0.5f).forEach { (yFrac, lenFrac) ->
      val y = size.height * yFrac
      val targetX = startX + (endX - startX) * lenFrac
      drawLine(
        brush = Brush.horizontalGradient(
          colors = if (isLeft) {
            listOf(Color.Transparent, SplashTokens.GoldBright)
          } else {
            listOf(SplashTokens.GoldBright, Color.Transparent)
          },
        ),
        start = Offset(startX, y),
        end = Offset(targetX, y + 1.5.dp.toPx()),
        strokeWidth = 1.4.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
  }
}
