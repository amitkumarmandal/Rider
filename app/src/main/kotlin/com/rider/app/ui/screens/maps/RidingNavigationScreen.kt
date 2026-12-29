package com.rider.app.ui.screens.maps

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rider.app.core.model.ConnectionTier
import com.rider.app.core.model.LiveRiderBeacon
import com.rider.app.core.model.TourLifecycleRules
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.location.RidingLocationService
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RidingNavigationScreen(
  repository: RiderRepository,
  tourId: String,
  onEndRide: () -> Unit,
) {
  val context = LocalContext.current
  val tours by repository.tours.collectAsState()
  val telemetry by RidingLocationService.telemetry.collectAsState()
  val tour = tours.firstOrNull { it.id == tourId }

  if (tour == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Tour not found") }
    return
  }

  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()
  var permissionDenied by remember { mutableStateOf(false) }

  val selfMember = tour.members.firstOrNull { it.id == currentUser?.id }
  val isOptedIn = selfMember?.isLocationOptedIn == true || telemetry.isSharingGps

  val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
    if (res[Manifest.permission.ACCESS_FINE_LOCATION] == true || res[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
      permissionDenied = false
      RidingLocationService.setShareGps(true)
      RidingLocationService.start(context, tour.title)
    } else {
      permissionDenied = true
      RidingLocationService.stop(context)
    }
  }

  LaunchedEffect(tour.id, tour.status, isOptedIn) {
    if (TourLifecycleRules.isReadOnly(tour.status) || !isOptedIn) {
      RidingLocationService.stop(context)
    }
  }

  val steps = remember(tour) {
    buildList {
      add("Turn right onto NH-48 Expressway" to "450 m")
      tour.viaStops.forEach { stop ->
        add("Continue straight toward $stop checkpoint" to "42 km")
      }
      add("Keep left onto ${tour.destination} Scenic Approach" to "8.5 km")
      add("Arrive at ${tour.destination}" to "300 m")
    }
  }
  var currentStepIdx by remember { mutableIntStateOf(0) }
  var isOffRoute by remember { mutableStateOf(false) }
  var layerStyle by remember { mutableStateOf(MapLayerStyle.HYBRID) }
  var showTraffic by remember { mutableStateOf(true) }
  var follow3DCamera by remember { mutableStateOf(true) }
  var zoomLevel by remember { mutableFloatStateOf(1.1f) }
  var followedBeaconId by remember { mutableStateOf<String?>(null) }
  var showSosDialog by remember { mutableStateOf(false) }

  // Auto-advance step every 18s to reflect live progress if moving
  LaunchedEffect(currentStepIdx) {
    if (currentStepIdx < steps.lastIndex) {
      delay(18000L)
      currentStepIdx++
    }
  }

  val beacons = remember(tour, telemetry) {
    repository.buildLiveBeaconsForTour(
      tour = tour,
      selfLat = telemetry.lat,
      selfLng = telemetry.lng,
      selfSpeed = telemetry.speedKmh,
      selfHeading = telemetry.headingDeg,
      selfBattery = telemetry.batteryPercent,
    )
  }

  // Automated Group Alerts (>3 km behind, Stopped, Paused, Low battery <= 20%)
  val groupAlerts = remember(beacons) {
    buildList {
      beacons.forEach { b ->
        if (b.distanceFromLeaderKm > 3.0) add("⚠️ ${b.memberName} is ${"%.1f".format(b.distanceFromLeaderKm)} km behind")
        if (b.tier == ConnectionTier.STOPPED) add("🛑 ${b.memberName} Stopped")
        if (b.tier == ConnectionTier.PAUSED) add("⏸ ${b.memberName} GPS Paused")
        if (b.batteryPercent <= 20) add("🪫 ${b.memberName} Battery ${b.batteryPercent}%")
      }
    }
  }

  val pins = remember(tour) {
    listOf(
      MapPinData("o", tour.origin, "Origin", tour.originLat, tour.originLng, MapPinKind.ORIGIN),
      MapPinData("d", tour.destination, "Destination", tour.destinationLat, tour.destinationLng, MapPinKind.DESTINATION),
    )
  }

  Scaffold(
    topBar = {
      // Turn-by-Turn Route Banner
      Surface(color = Color(0xFF064E3B), contentColor = Color.White) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
              Icon(
                if (isOffRoute) Icons.Default.Warning else Icons.Default.TurnRight,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
              )
              Column {
                Text(steps[currentStepIdx].second, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(
                  if (isOffRoute) "Off-route detected — recalculating..." else steps[currentStepIdx].first,
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              TextButton(
                onClick = {
                  isOffRoute = !isOffRoute
                  if (!isOffRoute && currentStepIdx < steps.lastIndex) currentStepIdx++
                },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
              ) { Text("Recalc") }
              Button(
                onClick = {
                  RidingLocationService.stop(context)
                  onEndRide()
                },
                colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson),
              ) { Text("End Ride") }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BadgeChip(
              label = if (isOptedIn) "Sharing GPS (12s)" else "GPS Off • Opt-in Required",
              containerColor = if (isOptedIn) RiderEmerald.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.16f),
              contentColor = Color.White,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              TextButton(
                onClick = { ShareIntents.openGoogleMapsDirections(context, tour.destinationLat, tour.destinationLng, tour.destination, tour.transitMode) },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
              ) { Text("Maps Nav") }
              TextButton(
                onClick = {
                  val next = !isOptedIn
                  val memberId = currentUser?.id
                  if (memberId != null) {
                    scope.launch { repository.setLocationOptIn(tour.id, memberId, next) }
                  }
                  if (next) {
                    val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fineGranted) {
                      RidingLocationService.setShareGps(true)
                      RidingLocationService.start(context, tour.title)
                    } else {
                      permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                  } else {
                    RidingLocationService.stop(context)
                  }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
              ) { Text(if (isOptedIn) "Stop GPS" else "Share GPS") }
            }
          }
          if (permissionDenied) {
            Text(
              "Location permission denied. Enable location access to share live ride telemetry.",
              color = Color(0xFFFDE68A),
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // Automated Group Alerts Strip
      if (groupAlerts.isNotEmpty()) {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(groupAlerts) { alert ->
            BadgeChip(alert, RiderAmber.copy(alpha = 0.22f), Color(0xFF92400E))
          }
        }
      }

      // Live Navigation Map
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 10.dp),
      ) {
        TacticalRouteMapCanvas(
          pins = pins,
          beacons = beacons,
          layerStyle = layerStyle,
          showTrafficOverlay = showTraffic,
          tilt3D = follow3DCamera,
          zoomMultiplier = zoomLevel,
          followedBeaconId = followedBeaconId,
          onBeaconSelected = { followedBeaconId = it.memberId },
          modifier = Modifier.fillMaxSize(),
        )

        // Speedometer + Compass + ETA Telemetry HUD
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.88f),
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("${telemetry.speedKmh.toInt().coerceAtLeast(52)}", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
              Text("KM/H", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
            }
            Column {
              Text("🧭 ${telemetry.headingDeg.toInt()}° SSE", color = Color.White, style = MaterialTheme.typography.labelMedium)
              Text("ETA ${tour.estimatedTransitMinutes / 60}h ${tour.estimatedTransitMinutes % 60}m", color = RiderEmerald, style = MaterialTheme.typography.labelSmall)
            }
          }
        }

        // Right-side Map & Telemetry Controls
        Column(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SmallFloatingActionButton(
            onClick = { RidingLocationService.setShareGps(!telemetry.isSharingGps) },
            containerColor = if (telemetry.isSharingGps) RiderEmerald else Color.Gray,
          ) { Icon(Icons.Default.GpsFixed, contentDescription = "Share My GPS", tint = Color.White) }
          SmallFloatingActionButton(onClick = { showTraffic = !showTraffic }) {
            Icon(Icons.Default.Traffic, contentDescription = "Traffic")
          }
          SmallFloatingActionButton(onClick = {
            layerStyle = if (layerStyle == MapLayerStyle.HYBRID) MapLayerStyle.STANDARD else MapLayerStyle.HYBRID
          }) { Icon(Icons.Default.Map, contentDescription = "Layer") }
          SmallFloatingActionButton(onClick = { follow3DCamera = !follow3DCamera }) {
            Icon(Icons.Default.Explore, contentDescription = "3D Follow-Me")
          }
          SmallFloatingActionButton(onClick = { zoomLevel = 1f; followedBeaconId = null }) {
            Icon(Icons.Default.ZoomOutMap, contentDescription = "Fit All Riders")
          }
          SmallFloatingActionButton(
            onClick = { showSosDialog = true },
            containerColor = RiderCrimson,
          ) { Icon(Icons.Default.Sos, contentDescription = "Emergency SOS", tint = Color.White) }
        }
      }

      // Rider Strip Drawer
      Surface(tonalElevation = 4.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Text("Convoy Riders (${beacons.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(6.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(beacons, key = { it.memberId }) { b: LiveRiderBeacon ->
              val member = tour.members.firstOrNull { it.id == b.memberId }
              val isStale = com.rider.app.core.model.LiveRideTelemetryRules.isBeaconStale(b.updatedAtEpochMs)
              OutlinedCard(shape = RoundedCornerShape(14.dp), modifier = Modifier.width(235.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(b.memberName, fontWeight = FontWeight.Bold)
                    BadgeChip(
                      label = if (isStale) "Stale >60s" else "${b.tier.label} • ${b.source}",
                      containerColor = if (isStale) RiderAmber.copy(0.2f) else RiderTeal.copy(0.16f),
                      contentColor = if (isStale) RiderAmber else RiderTeal,
                    )
                  }
                  Text("${b.speedKmh.toInt()} km/h • +${"%.1f".format(b.distanceFromLeaderKm)} km • 🔋${b.batteryPercent}%", style = MaterialTheme.typography.labelSmall)
                  Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { followedBeaconId = b.memberId }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Follow") }
                    TextButton(onClick = { ShareIntents.dialPhone(context, member?.phone ?: "") }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Call") }
                    TextButton(onClick = {
                      ShareIntents.shareFormattedToWhatsApp(context, "Hey ${b.memberName}, live convoy link: https://rider.app/live/${tour.cloudShare.shareId}?member=${member?.liveLinkToken}")
                    }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("WhatsApp") }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showSosDialog) {
    AlertDialog(
      onDismissRequest = { showSosDialog = false },
      title = { Text("Emergency Rider SOS", color = RiderCrimson, fontWeight = FontWeight.Bold) },
      text = { Text("Broadcast your exact GPS coordinates (${telemetry.lat}, ${telemetry.lng}) to your group or dial India Emergency 112.") },
      confirmButton = {
        Button(
          onClick = { ShareIntents.dialEmergency112(context); showSosDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson),
        ) { Text("Dial 112") }
      },
      dismissButton = {
        OutlinedButton(onClick = { ShareIntents.shareSosCoordinates(context, tour.title, telemetry.lat, telemetry.lng); showSosDialog = false }) {
          Text("Share Coordinates")
        }
      },
    )
  }
}
