package com.rider.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.model.ConnectionTier
import com.rider.app.core.model.LiveRiderBeacon
import com.rider.app.core.model.TourStatus
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderIndigo
import com.rider.app.ui.theme.RiderTeal
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

fun formatInr(amount: Int): String {
  val fmt = NumberFormat.getNumberInstance(Locale("en", "IN"))
  return "₹${fmt.format(amount)}"
}

@Composable
fun CurrencyMaskText(
  amountInr: Int,
  isMasked: Boolean,
  modifier: Modifier = Modifier,
  style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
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
    TourStatus.ACTIVE -> Color(0xFFDCFCE7) to Color(0xFF166534)
    TourStatus.PLANNING -> Color(0xFFFEF3C7) to Color(0xFF92400E)
    TourStatus.COMPLETED -> Color(0xFFE0F2FE) to Color(0xFF075985)
    TourStatus.CANCELLED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
  }
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(50))
      .background(bg)
      .padding(horizontal = 10.dp, vertical = 4.dp)
  ) {
    Text(status.displayName, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
      .clip(RoundedCornerShape(50))
      .background(containerColor)
      .padding(horizontal = 8.dp, vertical = 3.dp)
  ) {
    Text(label, color = contentColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    tonalElevation = 1.dp,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MetricCell("Days", "$days")
      MetricCell("Nights", "$nights")
      MetricCell("Pax", "$pax")
      MetricCell("Transit", transitLabel)
      MetricCell("Rate", formatInr(perPersonRateInr))
    }
  }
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
  ORIGIN("Origin", Color(0xFF059669)),
  DESTINATION("Dest", Color(0xFFDC2626)),
  HOTEL("Stay", Color(0xFF7C3AED)),
  FOOD("Food", Color(0xFFD97706)),
  SPOT("Spot", Color(0xFF0284C7)),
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
    MapLayerStyle.SATELLITE -> listOf(Color(0xFF0F292E), Color(0xFF1E3A2F))
    MapLayerStyle.HYBRID -> listOf(Color(0xFF111827), Color(0xFF1E293B))
  }
  val gridColor = if (layerStyle == MapLayerStyle.STANDARD) Color(0xFFCBD5E1) else Color(0xFF334155)

  BoxWithConstraints(
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .background(Brush.linearGradient(bgColors))
      .pointerInput(Unit) {
        detectTransformGestures { _, pan, zoom, _ ->
          panOffset += pan
          userZoom = (userZoom * zoom).coerceIn(0.6f, 4.0f)
        }
      }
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
      // Tactical map grid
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

      // Draw route polyline connecting pins
      if (pins.size >= 2) {
        val routePath = Path()
        pins.forEachIndexed { idx, pin ->
          val pt = project(pin.lat, pin.lng)
          if (idx == 0) routePath.moveTo(pt.x, pt.y) else routePath.lineTo(pt.x, pt.y)
        }
        drawPath(
          path = routePath,
          color = if (showTrafficOverlay) RiderAmber else RiderTeal,
          style = Stroke(width = 8f, cap = StrokeCap.Round),
        )
        drawPath(
          path = routePath,
          color = Color.White.copy(alpha = 0.6f),
          style = Stroke(
            width = 2.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 14f)),
          ),
        )
      }

      // Draw accuracy rings & heading arrows for live rider beacons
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

    // Interactive Pin Labels
    pins.forEach { pin ->
      val pt = project(pin.lat, pin.lng)
      if (pt.x in -30f..(widthPx + 30f) && pt.y in -30f..(heightPx + 30f)) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier
            .offset { androidx.compose.ui.unit.IntOffset((pt.x - 28f).toInt(), (pt.y - 28f).toInt()) }
            .clickable { onPinSelected(pin) },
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
            color = Color.Black.copy(alpha = 0.72f),
          ) {
            Text(
              pin.title,
              color = Color.White,
              fontSize = 9.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        }
      }
    }

    // Live Rider Beacon Badges + Off-screen Edge Pointers
    beacons.forEach { beacon ->
      val pt = project(beacon.lat, beacon.lng)
      val inside = pt.x in 20f..(widthPx - 20f) && pt.y in 20f..(heightPx - 20f)
      if (inside) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.88f),
          modifier = Modifier
            .offset { androidx.compose.ui.unit.IntOffset((pt.x - 36f).toInt(), (pt.y + 18f).toInt()) }
            .clickable { onBeaconSelected(beacon) },
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(beacon.memberName.substringBefore(" "), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            Text(beacon.source, color = RiderAmber, fontSize = 9.sp, fontWeight = FontWeight.Bold)
          }
        }
      } else {
        // Off-screen edge pointer showing rider + distance from leader
        val clampedX = pt.x.coerceIn(24f, widthPx - 110f)
        val clampedY = pt.y.coerceIn(24f, heightPx - 40f)
        Surface(
          shape = RoundedCornerShape(50),
          color = RiderCrimson.copy(alpha = 0.9f),
          modifier = Modifier
            .offset { androidx.compose.ui.unit.IntOffset(clampedX.toInt(), clampedY.toInt()) }
            .clickable { onBeaconSelected(beacon) },
        ) {
          Text(
            "↗ ${beacon.memberName.substringBefore(" ")} ${"%.1f".format(beacon.distanceFromLeaderKm)}km",
            color = Color.White,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
          )
        }
      }
    }
  }
}
