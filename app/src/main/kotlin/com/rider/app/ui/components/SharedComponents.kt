package com.rider.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.model.ConnectionTier
import com.rider.app.core.model.LiveRiderBeacon
import com.rider.app.core.model.TourStatus
import com.rider.app.ui.theme.*
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun formatInr(amount: Int): String {
  val fmt = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
  return "₹${fmt.format(amount)}"
}

@Composable
fun RiderHairlineCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  enabled: Boolean = true,
  containerColor: Color = MaterialTheme.colorScheme.surface,
  borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f),
  radius: Dp = RiderRadii.xl,
  elevation: Dp = 2.dp,
  content: @Composable ColumnScope.() -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && onClick != null && enabled) RiderMotion.PressScale else 1f,
    animationSpec = tween(durationMillis = RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo),
    label = "cardScale",
  )

  val baseModifier = modifier
    .graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .clip(RoundedCornerShape(radius))

  if (onClick != null) {
    Surface(
      onClick = onClick,
      enabled = enabled,
      interactionSource = interactionSource,
      shape = RoundedCornerShape(radius),
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 0.dp,
      shadowElevation = elevation,
      modifier = baseModifier,
    ) {
      Column(content = content)
    }
  } else {
    Surface(
      shape = RoundedCornerShape(radius),
      color = containerColor,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 0.dp,
      shadowElevation = elevation,
      modifier = baseModifier,
    ) {
      Column(content = content)
    }
  }
}

@Composable
fun RiderSectionHeader(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).semantics { heading() }) {
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      if (!subtitle.isNullOrBlank()) {
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
    if (actionLabel != null && onAction != null) {
      TextButton(
        onClick = onAction,
        contentPadding = PaddingValues(horizontal = RiderSpacing.xs, vertical = RiderSpacing.xxs),
      ) {
        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun RiderEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
  ctaLabel: String? = null,
  onCtaClick: (() -> Unit)? = null,
) {
  RiderHairlineCard(
    modifier = modifier.fillMaxWidth(),
    containerColor = MaterialTheme.colorScheme.surface,
    elevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.xl, vertical = RiderSpacing.xxl),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
    ) {
      Box(
        modifier = Modifier
          .size(60.dp)
          .clip(CircleShape)
          .background(PrimaryIndigo.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = PrimaryIndigo, modifier = Modifier.size(30.dp))
      }
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (ctaLabel != null && onCtaClick != null) {
        Spacer(Modifier.height(RiderSpacing.xxs))
        Button(onClick = onCtaClick, shape = RoundedCornerShape(RiderRadii.pill)) {
          Text(ctaLabel)
        }
      }
    }
  }
}

@Composable
fun RiderSkeletonCard(
  modifier: Modifier = Modifier,
  height: Dp = 112.dp,
) {
  val transition = rememberInfiniteTransition(label = "skeleton")
  val alpha by transition.animateFloat(
    initialValue = 0.35f,
    targetValue = 0.75f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 850, easing = RiderMotion.EaseOutExpo),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "skeletonAlpha",
  )
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
      .graphicsLayer { this.alpha = alpha },
    shape = RoundedCornerShape(RiderRadii.xl),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
  ) {}
}

@Composable
fun RiderInlineError(
  message: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(RiderRadii.md),
    color = MaterialTheme.colorScheme.errorContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
  ) {
    Row(
      modifier = Modifier.padding(RiderSpacing.sm),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
    ) {
      Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
      Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
    }
  }
}

@Composable
fun RiderDivider(modifier: Modifier = Modifier) {
  HorizontalDivider(
    modifier = modifier,
    thickness = 1.dp,
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
  )
}

@Composable
fun TourCategoryChip(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(20.dp))
      .background(if (selected) ActionOrange else MaterialTheme.colorScheme.surfaceVariant)
      .border(
        1.dp,
        if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
        RoundedCornerShape(20.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
      Icon(
        icon,
        contentDescription = null,
        tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(13.dp),
      )
      Text(
        label,
        fontSize = 11.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

/**
 * Organic multi-lobe pebble action button matching my-planner FluidBlobButton.
 */
enum class FluidBlobTheme {
  WHATSAPP_GREEN,
  BLUE_OCEAN,
  SUNSET_EXPENSE,
  CRIMSON_RED,
  TEAL_SHARE,
  NAV_INDIGO,
}

private data class FluidThemeColors(
  val pebbleGradient: List<Color>,
  val halo1Color: Color,
  val halo2Color: Color,
  val halo3Color: Color,
)

@Composable
fun FluidBlobButton(
  icon: ImageVector,
  contentDescription: String,
  theme: FluidBlobTheme = FluidBlobTheme.BLUE_OCEAN,
  size: Dp = 44.dp,
  onClick: () -> Unit,
) {
  val colors = when (theme) {
    FluidBlobTheme.WHATSAPP_GREEN -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFF00E676), Color(0xFF00C853), Color(0xFF00796B), Color(0xFF004D40)),
      halo1Color = Color(0xFF69F0AE).copy(alpha = 0.55f),
      halo2Color = Color(0xFF00E676).copy(alpha = 0.50f),
      halo3Color = Color(0xFF004D40).copy(alpha = 0.45f),
    )
    FluidBlobTheme.BLUE_OCEAN -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFF00E5FF), Color(0xFF1E88E5), Color(0xFF0D47A1), Color(0xFF1A237E)),
      halo1Color = Color(0xFF80D8FF).copy(alpha = 0.55f),
      halo2Color = Color(0xFF2979FF).copy(alpha = 0.50f),
      halo3Color = Color(0xFF1A237E).copy(alpha = 0.45f),
    )
    FluidBlobTheme.SUNSET_EXPENSE -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFFFFB300), Color(0xFFFF4081), Color(0xFFD81B60), Color(0xFF6A1B9A)),
      halo1Color = Color(0xFFFFD54F).copy(alpha = 0.55f),
      halo2Color = Color(0xFFBA68C8).copy(alpha = 0.50f),
      halo3Color = Color(0xFF7B1FA2).copy(alpha = 0.45f),
    )
    FluidBlobTheme.CRIMSON_RED -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFFFF6D00), Color(0xFFFF1744), Color(0xFFD50000), Color(0xFF880E4F)),
      halo1Color = Color(0xFFFFAB91).copy(alpha = 0.55f),
      halo2Color = Color(0xFFFF1744).copy(alpha = 0.50f),
      halo3Color = Color(0xFF880E4F).copy(alpha = 0.45f),
    )
    FluidBlobTheme.TEAL_SHARE -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFF00E5FF), Color(0xFF00B4D8), Color(0xFF0077B6), Color(0xFF004D40)),
      halo1Color = Color(0xFF80DEEA).copy(alpha = 0.55f),
      halo2Color = Color(0xFF00B4D8).copy(alpha = 0.50f),
      halo3Color = Color(0xFF004D40).copy(alpha = 0.45f),
    )
    FluidBlobTheme.NAV_INDIGO -> FluidThemeColors(
      pebbleGradient = listOf(Color(0xFF7C4DFF), Color(0xFF651FFF), Color(0xFF3D5AFE), Color(0xFF1A237E)),
      halo1Color = Color(0xFFB388FF).copy(alpha = 0.55f),
      halo2Color = Color(0xFF7C4DFF).copy(alpha = 0.50f),
      halo3Color = Color(0xFF1A237E).copy(alpha = 0.45f),
    )
  }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.92f else 1f,
    animationSpec = tween(RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo),
    label = "blobScale",
  )

  Box(
    modifier = Modifier
      .size(size)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .clickable(
        onClick = onClick,
        indication = null,
        interactionSource = interactionSource,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = this.size.width
      val h = this.size.height

      val halo1Path = Path().apply {
        moveTo(w * 0.10f, h * 0.40f)
        cubicTo(w * -0.02f, h * 0.58f, w * 0.05f, h * 0.85f, w * 0.28f, h * 0.94f)
        cubicTo(w * 0.48f, h * 0.98f, w * 0.62f, h * 0.82f, w * 0.50f, h * 0.60f)
        cubicTo(w * 0.40f, h * 0.44f, w * 0.22f, h * 0.28f, w * 0.10f, h * 0.40f)
        close()
      }
      drawPath(path = halo1Path, color = colors.halo1Color)

      val halo2Path = Path().apply {
        moveTo(w * 0.35f, h * 0.06f)
        cubicTo(w * 0.60f, h * -0.02f, w * 0.92f, h * 0.08f, w * 0.96f, h * 0.35f)
        cubicTo(w * 0.98f, h * 0.55f, w * 0.80f, h * 0.70f, w * 0.62f, h * 0.52f)
        cubicTo(w * 0.48f, h * 0.38f, w * 0.20f, h * 0.18f, w * 0.35f, h * 0.06f)
        close()
      }
      drawPath(path = halo2Path, color = colors.halo2Color)

      val halo3Path = Path().apply {
        moveTo(w * 0.58f, h * 0.48f)
        cubicTo(w * 0.78f, h * 0.42f, w * 0.98f, h * 0.62f, w * 0.92f, h * 0.84f)
        cubicTo(w * 0.86f, h * 0.98f, w * 0.60f, h * 0.98f, w * 0.42f, h * 0.86f)
        cubicTo(w * 0.30f, h * 0.76f, w * 0.42f, h * 0.54f, w * 0.58f, h * 0.48f)
        close()
      }
      drawPath(path = halo3Path, color = colors.halo3Color)

      val pebblePath = Path().apply {
        moveTo(w * 0.42f, h * 0.12f)
        cubicTo(w * 0.52f, h * 0.06f, w * 0.64f, h * 0.08f, w * 0.74f, h * 0.18f)
        cubicTo(w * 0.88f, h * 0.34f, w * 0.94f, h * 0.56f, w * 0.90f, h * 0.74f)
        cubicTo(w * 0.86f, h * 0.86f, w * 0.74f, h * 0.90f, w * 0.60f, h * 0.86f)
        cubicTo(w * 0.44f, h * 0.82f, w * 0.28f, h * 0.78f, w * 0.18f, h * 0.70f)
        cubicTo(w * 0.10f, h * 0.62f, w * 0.12f, h * 0.48f, w * 0.18f, h * 0.36f)
        cubicTo(w * 0.24f, h * 0.24f, w * 0.34f, h * 0.16f, w * 0.42f, h * 0.12f)
        close()
      }
      drawPath(
        path = pebblePath,
        brush = Brush.radialGradient(
          colors = listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent),
          center = Offset(w * 0.52f, h * 0.54f),
          radius = w * 0.52f,
        ),
      )
      drawPath(
        path = pebblePath,
        brush = Brush.linearGradient(
          colors = colors.pebbleGradient,
          start = Offset(w * 0.15f, h * 0.85f),
          end = Offset(w * 0.85f, h * 0.15f),
        ),
      )
    }

    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White,
      modifier = Modifier.size(size * 0.46f),
    )
  }
}

data class ScrollableCurveNode(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val targetTab: Int? = null,
)

/**
 * Curved neon-cyan-to-blue parabolic arch with scrollable Hexagon metric nodes
 * matching my-planner TourHeaderSection.
 */
@Composable
fun ScrollableCurveInfographicCard(
  options: List<ScrollableCurveNode>,
  onNodeClick: (ScrollableCurveNode) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(152.dp),
    contentAlignment = Alignment.Center,
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val viewportWidth = maxWidth
      val viewportWidthPx = with(LocalDensity.current) { viewportWidth.toPx() }
      val viewportHeightPx = with(LocalDensity.current) { maxHeight.toPx() }

      val archApexY = viewportHeightPx * 0.06f
      val archBaseY = viewportHeightPx * 0.36f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val fillPath = Path().apply {
          moveTo(0f, archBaseY)
          cubicTo(
            viewportWidthPx * 0.28f, archApexY,
            viewportWidthPx * 0.72f, archApexY,
            viewportWidthPx, archBaseY,
          )
          lineTo(viewportWidthPx, viewportHeightPx)
          lineTo(0f, viewportHeightPx)
          close()
        }
        drawPath(
          path = fillPath,
          brush = Brush.verticalGradient(
            colors = listOf(
              Color(0xFFE3F0FF).copy(alpha = 0.50f),
              Color(0xFFF0F7FF).copy(alpha = 0.25f),
              Color.Transparent,
            ),
            startY = archApexY,
            endY = viewportHeightPx,
          ),
        )

        val archPath = Path().apply {
          moveTo(0f, archBaseY)
          cubicTo(
            viewportWidthPx * 0.28f, archApexY,
            viewportWidthPx * 0.72f, archApexY,
            viewportWidthPx, archBaseY,
          )
        }

        drawPath(
          path = archPath,
          brush = Brush.horizontalGradient(
            listOf(Color(0x0000E5FF), Color(0x6600E5FF), Color(0xAA0072FF), Color(0x6600E5FF), Color(0x0000E5FF)),
          ),
          style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
          path = archPath,
          brush = Brush.horizontalGradient(
            listOf(Color(0x3300E5FF), Color(0xEE00E5FF), Color(0xFF0066FF), Color(0xEE00E5FF), Color(0x3300E5FF)),
          ),
          style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
          path = archPath,
          brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.6f), Color.White, Color.White.copy(alpha = 0.6f), Color.Transparent),
          ),
          style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      val scrollState = rememberScrollState()
      val contentPaddingHorizontalDp = 8.dp
      val contentPaddingPx = with(LocalDensity.current) { contentPaddingHorizontalDp.toPx() }
      val itemWidthDp = (viewportWidth - contentPaddingHorizontalDp * 2) / 3f
      val itemWidthPx = with(LocalDensity.current) { itemWidthDp.toPx() }
      val deltaYPx = archBaseY - archApexY

      Row(
        modifier = Modifier
          .fillMaxSize()
          .horizontalScroll(scrollState)
          .padding(horizontal = contentPaddingHorizontalDp),
        verticalAlignment = Alignment.Top,
      ) {
        options.forEachIndexed { index, option ->
          Column(
            modifier = Modifier
              .width(itemWidthDp)
              .offset {
                val itemScreenCenterX = contentPaddingPx + (index + 0.5f) * itemWidthPx - scrollState.value
                val normX = ((itemScreenCenterX - viewportWidthPx / 2f) / (viewportWidthPx / 2f)).coerceIn(-1.5f, 1.5f)
                val dynamicYOffset = (normX * normX * deltaYPx).roundToInt()
                IntOffset(x = 0, y = dynamicYOffset)
              }
              .clickable { onNodeClick(option) }
              .padding(horizontal = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Spacer(modifier = Modifier.height(4.dp))
            Box(
              modifier = Modifier.size(50.dp),
              contentAlignment = Alignment.Center,
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val glowRadius = 24.dp.toPx()
                val outerRadius = 22.dp.toPx()
                val innerRadius = 18.dp.toPx()

                fun createHexagon(radius: Float): Path = Path().apply {
                  for (i in 0 until 6) {
                    val angleRad = (i * 60.0 - 30.0) * (Math.PI / 180.0)
                    val x = (center.x + radius * cos(angleRad)).toFloat()
                    val y = (center.y + radius * sin(angleRad)).toFloat()
                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                  }
                  close()
                }

                val glowHex = createHexagon(glowRadius)
                val outerHex = createHexagon(outerRadius)
                val innerHex = createHexagon(innerRadius)

                drawPath(path = glowHex, color = Color(0xFF00E5FF).copy(alpha = 0.12f), style = Stroke(width = 4.dp.toPx()))
                drawPath(
                  path = outerHex,
                  brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF00E5FF), Color(0xFF0066FF)),
                    start = Offset(center.x - outerRadius, center.y - outerRadius),
                    end = Offset(center.x + outerRadius, center.y + outerRadius),
                  ),
                  style = Stroke(width = 2.2.dp.toPx()),
                )
                drawPath(path = outerHex, color = Color(0xFF00E5FF).copy(alpha = 0.18f))
                drawPath(
                  path = innerHex,
                  brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF00D4FF), Color(0xFF0055FF)),
                    startY = center.y - innerRadius,
                    endY = center.y + innerRadius,
                  ),
                )
              }
              Icon(
                imageVector = option.icon,
                contentDescription = option.title,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text = option.title,
              fontSize = 11.5.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color(0xFF0277BD),
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = option.subtitle,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
              maxLines = 2,
              lineHeight = 13.sp,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CurrencyMaskText(
  amountInr: Int,
  isMasked: Boolean,
  modifier: Modifier = Modifier,
  style: TextStyle = MaterialTheme.typography.titleMedium,
  color: Color = MaterialTheme.colorScheme.onSurface,
) {
  Text(
    text = if (isMasked) "₹••••••" else formatInr(amountInr),
    style = style,
    color = color,
    fontWeight = FontWeight.Bold,
    modifier = modifier,
  )
}

@Composable
fun StatusPill(status: TourStatus, modifier: Modifier = Modifier) {
  val (bg, fg) = when (status) {
    TourStatus.DRAFT -> Color.White.copy(alpha = 0.95f) to Color(0xFF64748B)
    TourStatus.REGISTERED -> Color.White.copy(alpha = 0.95f) to Color(0xFF4F46E5)
    TourStatus.PLANNING -> Color.White.copy(alpha = 0.95f) to Color(0xFF0284C7)
    TourStatus.READY -> Color.White.copy(alpha = 0.95f) to Color(0xFF0D9488)
    TourStatus.ACTIVE -> Color.White.copy(alpha = 0.95f) to Color(0xFFD97706)
    TourStatus.COMPLETED -> Color.White.copy(alpha = 0.95f) to Color(0xFF16A34A)
    TourStatus.CLOSED -> Color.White.copy(alpha = 0.95f) to Color(0xFF475569)
    TourStatus.CANCELLED -> Color.White.copy(alpha = 0.95f) to Color(0xFFDC2626)
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(bg)
      .padding(horizontal = 9.dp, vertical = 4.dp),
  ) {
    Text(status.displayName, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
  }
}

@Composable
fun BadgeChip(
  label: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(RiderRadii.pill))
      .background(containerColor)
      .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(label, color = contentColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
fun LiveMetricsBar(
  days: Int,
  nights: Int,
  pax: Int,
  transitLabel: String,
  perPersonRateInr: Int,
  modifier: Modifier = Modifier,
) {
  RiderHairlineCard(
    modifier = modifier.fillMaxWidth(),
    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    radius = RiderRadii.md,
    elevation = 0.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.sm, vertical = RiderSpacing.sm),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MetricCell("Days", "$days")
      MetricDivider()
      MetricCell("Nights", "$nights")
      MetricDivider()
      MetricCell("Pax", "$pax")
      MetricDivider()
      MetricCell("Transit", transitLabel)
      MetricDivider()
      MetricCell("Rate", formatInr(perPersonRateInr))
    }
  }
}

@Composable
private fun MetricDivider() {
  Box(
    modifier = Modifier
      .width(1.dp)
      .height(22.dp)
      .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
  )
}

@Composable
private fun MetricCell(label: String, value: String) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

enum class MapLayerStyle(val label: String) {
  STANDARD("Standard"),
  SATELLITE("Satellite"),
  HYBRID("Hybrid"),
}

data class MapPinData(
  val id: String,
  val title: String,
  val subtitle: String,
  val lat: Double,
  val lng: Double,
  val kind: MapPinKind,
)

enum class MapPinKind(val label: String, val color: Color) {
  ORIGIN("Origin", Color(0xFF047857)),
  DESTINATION("Dest", Color(0xFFB91C1C)),
  HOTEL("Stay", Color(0xFF6D28D9)),
  FOOD("Food", Color(0xFFB45309)),
  SPOT("Spot", Color(0xFF0B6E8C)),
}

@Composable
fun TacticalRouteMapCanvas(
  pins: List<MapPinData>,
  beacons: List<LiveRiderBeacon> = emptyList(),
  layerStyle: MapLayerStyle = MapLayerStyle.STANDARD,
  showTrafficOverlay: Boolean = false,
  tilt3D: Boolean = false,
  zoomMultiplier: Float = 1f,
  followedBeaconId: String? = null,
  onPinSelected: (MapPinData) -> Unit = {},
  onBeaconSelected: (LiveRiderBeacon) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var panOffset by remember { mutableStateOf(Offset.Zero) }
  var userZoom by remember { mutableFloatStateOf(1f) }
  val effectiveZoom = (userZoom * zoomMultiplier).coerceIn(0.6f, 4.5f)

  val allLats = pins.map { it.lat } + beacons.map { it.lat }
  val allLngs = pins.map { it.lng } + beacons.map { it.lng }
  val minLat = (allLats.minOrNull() ?: 15.0) - 0.15
  val maxLat = (allLats.maxOrNull() ?: 19.0) + 0.15
  val minLng = (allLngs.minOrNull() ?: 73.5) - 0.15
  val maxLng = (allLngs.maxOrNull() ?: 74.5) + 0.15

  val bgColors = when (layerStyle) {
    MapLayerStyle.STANDARD -> listOf(Color(0xFFE2E8F0), Color(0xFFF1F5F9))
    MapLayerStyle.SATELLITE -> listOf(Color(0xFF0B252B), Color(0xFF17312A))
    MapLayerStyle.HYBRID -> listOf(Color(0xFF0F172A), Color(0xFF1E293B))
  }
  val gridColor = if (layerStyle == MapLayerStyle.STANDARD) Color(0xFFCBD5E1) else Color(0xFF334155)

  BoxWithConstraints(
    modifier = modifier
      .clip(RoundedCornerShape(RiderRadii.lg))
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(RiderRadii.lg))
      .background(Brush.linearGradient(bgColors))
      .pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ ->
          panOffset += pan
          userZoom = (userZoom * zoom).coerceIn(0.6f, 4.0f)
        }
      },
  ) {
    val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
    val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

    fun project(lat: Double, lng: Double): Offset {
      val normX = ((lng - minLng) / (maxLng - minLng).coerceAtLeast(0.01)).toFloat()
      val normY = (1.0 - ((lat - minLat) / (maxLat - minLat).coerceAtLeast(0.01))).toFloat()
      val cx = widthPx * 0.5f
      val cy = heightPx * 0.5f
      val rawX = (normX * widthPx * 0.8f + widthPx * 0.1f)
      val rawY = (normY * heightPx * 0.78f + heightPx * 0.11f)
      val tiltedY = if (tilt3D) cy + (rawY - cy) * 0.76f else rawY
      return Offset(
        x = cx + (rawX - cx) * effectiveZoom + panOffset.x,
        y = cy + (tiltedY - cy) * effectiveZoom + panOffset.y,
      )
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
      val step = 56f
      var x = 0f
      while (x < size.width) {
        drawLine(gridColor.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
      }
      var y = 0f
      while (y < size.height) {
        drawLine(gridColor.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
      }

      if (pins.size >= 2) {
        val routePath = Path()
        pins.forEachIndexed { idx, pin ->
          val pt = project(pin.lat, pin.lng)
          if (idx == 0) routePath.moveTo(pt.x, pt.y) else routePath.lineTo(pt.x, pt.y)
        }
        drawPath(
          path = routePath,
          color = if (showTrafficOverlay) RiderAmber else PrimaryIndigo,
          style = Stroke(width = 8f, cap = StrokeCap.Round),
        )
        drawPath(
          path = routePath,
          color = Color.White.copy(alpha = 0.65f),
          style = Stroke(
            width = 2.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 14f)),
          ),
        )
      }

      beacons.forEach { beacon ->
        val pt = project(beacon.lat, beacon.lng)
        val tierColor = when (beacon.tier) {
          ConnectionTier.LIVE -> RiderEmerald
          ConnectionTier.DELAYED -> RiderAmber
          ConnectionTier.PAUSED -> RiderIndigo
          ConnectionTier.STOPPED -> RiderCrimson
          ConnectionTier.NO_FIX -> Color.Gray
          ConnectionTier.NOT_OPENED -> Color.LightGray
        }
        drawCircle(
          color = tierColor.copy(alpha = 0.16f),
          radius = (beacon.accuracyMeters.coerceIn(10f, 60f) * 0.7f),
          center = pt,
        )
        rotate(degrees = beacon.headingDeg, pivot = pt) {
          val arrow = Path().apply {
            moveTo(pt.x, pt.y - 18f)
            lineTo(pt.x - 10f, pt.y + 10f)
            lineTo(pt.x, pt.y + 4f)
            lineTo(pt.x + 10f, pt.y + 10f)
            close()
          }
          drawPath(arrow, color = tierColor)
        }
        if (followedBeaconId == beacon.memberId) {
          drawCircle(
            color = Color.White,
            radius = 24f,
            center = pt,
            style = Stroke(width = 3f),
          )
        }
      }
    }

    pins.forEach { pin ->
      val pt = project(pin.lat, pin.lng)
      if (pt.x in -30f..(widthPx + 30f) && pt.y in -30f..(heightPx + 30f)) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .offset { IntOffset((pt.x - 28f).toInt(), (pt.y - 28f).toInt()) }
            .clickable(role = Role.Button) { onPinSelected(pin) },
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(pin.kind.color)
              .border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Text(pin.kind.label.take(1), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
          }
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Black.copy(alpha = 0.78f),
          ) {
            Text(
              pin.title,
              color = Color.White,
              fontSize = 9.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }
      }
    }

    beacons.forEach { beacon ->
      val pt = project(beacon.lat, beacon.lng)
      val inside = pt.x in 20f..(widthPx - 20f) && pt.y in 20f..(heightPx - 20f)
      if (inside) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.9f),
          modifier = Modifier
            .offset { IntOffset((pt.x - 36f).toInt(), (pt.y + 18f).toInt()) }
            .clickable(role = Role.Button) { onBeaconSelected(beacon) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(beacon.memberName.substringBefore(" "), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text(beacon.source, color = Color(0xFFFBBF24), fontSize = 9.sp, fontWeight = FontWeight.Bold)
          }
        }
      } else {
        val clampedX = pt.x.coerceIn(24f, widthPx - 110f)
        val clampedY = pt.y.coerceIn(24f, heightPx - 40f)
        Surface(
          shape = RoundedCornerShape(50),
          color = RiderCrimson.copy(alpha = 0.92f),
          modifier = Modifier
            .offset { IntOffset(clampedX.toInt(), clampedY.toInt()) }
            .clickable(role = Role.Button) { onBeaconSelected(beacon) },
        ) {
          Text(
            "↗ ${beacon.memberName.substringBefore(" ")} ${"%.1f".format(beacon.distanceFromLeaderKm)}km",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
