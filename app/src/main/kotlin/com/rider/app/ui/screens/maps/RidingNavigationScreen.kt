package com.rider.app.ui.screens.maps

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rider.app.core.model.ConnectionTier
import com.rider.app.core.model.LiveRiderBeacon
import com.rider.app.core.model.RoadMarkerType
import com.rider.app.core.model.TourLifecycleRules
import com.rider.app.core.model.TransitMode
import com.rider.app.core.platform.RoutePoint
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.location.RidingLocationService
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.ChampagnePearlCanvas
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
  val locationCfg by repository.locationConfig.collectAsState()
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

  fun toggleGpsSharing() {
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
  }

  LaunchedEffect(tour.id, tour.status, isOptedIn) {
    if (TourLifecycleRules.isReadOnly(tour.status) || !isOptedIn) {
      RidingLocationService.stop(context)
    }
  }

  var layerStyle by remember { mutableStateOf(MapLayerStyle.STANDARD) }
  var navMode by remember(tour.id) { mutableStateOf(tour.transitMode) }
  var showTraffic by remember(locationCfg.enableTrafficFlowOverlay) { mutableStateOf(locationCfg.enableTrafficFlowOverlay) }
  var follow3DCamera by remember { mutableStateOf(true) }
  var zoomLevel by remember { mutableFloatStateOf(1.1f) }
  var mapResetNonce by remember { mutableIntStateOf(0) }
  var followedBeaconId by remember { mutableStateOf<String?>(null) }
  var selectedPin by remember { mutableStateOf<MapPinData?>(null) }
  var showSosDialog by remember { mutableStateOf(false) }
  var showEndRideConfirm by remember { mutableStateOf(false) }
  var showDropMarkerDialog by remember { mutableStateOf(false) }
  var showBroadcastDialog by remember { mutableStateOf(false) }

  BackHandler {
    if (selectedPin != null) {
      selectedPin = null
    } else {
      showEndRideConfirm = true
    }
  }
  var aiRiderAdvice by remember { mutableStateOf("") }
  var liveRoutePoints by remember(tour.id) { mutableStateOf<List<RoutePoint>>(emptyList()) }
  var viaPins by remember(tour.id) { mutableStateOf<List<MapPinData>>(emptyList()) }
  var liveDistanceKm by remember(tour.id) { mutableIntStateOf(tour.distanceKm) }
  var liveDurationMins by remember(tour.id) { mutableIntStateOf(tour.estimatedTransitMinutes) }
  var trafficDelayMins by remember { mutableIntStateOf(0) }
  var routeSourceLabel by remember { mutableStateOf("Calculating...") }
  val tomTomKey = remember { repository.currentTomTomApiKey() }

  LaunchedEffect(tour.id, tour.destination, telemetry.speedKmh.toInt() / 15) {
    aiRiderAdvice = repository.fetchAiRidingAdvice(tour.destination, tour.weatherSummary, telemetry.speedKmh)
  }

  LaunchedEffect(tour.id, navMode, tour.viaStops, tour.spots) {
    val resolvedVia = tour.viaStops.mapIndexedNotNull { idx, stop ->
      val coords = repository.geocodeTourPlace(stop)
      if (coords != null) MapPinData("via_$idx", stop, "Highway Stop", coords.first, coords.second, MapPinKind.SPOT) else null
    }
    viaPins = resolvedVia
    val spotCoords = tour.spots.filter { it.lat != 0.0 || it.lng != 0.0 }.map { it.lat to it.lng }
    val waypoints = listOf(tour.originLat to tour.originLng) + resolvedVia.map { it.lat to it.lng } + spotCoords + listOf(tour.destinationLat to tour.destinationLng)
    val route = repository.calculateTourRoute(waypoints, navMode)
    liveRoutePoints = route.points
    liveDistanceKm = route.distanceKm
    liveDurationMins = route.durationMinutes
    trafficDelayMins = route.trafficDelayMinutes
    routeSourceLabel = route.source
  }

  val beacons = remember(tour, telemetry) {
    repository.buildLiveBeaconsForTour(
      tour = tour,
      selfLat = telemetry.lat,
      selfLng = telemetry.lng,
      selfSpeed = telemetry.speedKmh,
      selfHeading = telemetry.headingDeg,
      selfBattery = telemetry.batteryPercent,
      selfUpdatedAtEpochMs = telemetry.updatedAtEpochMs,
    )
  }

  LaunchedEffect(telemetry.updatedAtEpochMs, isOptedIn) {
    if (isOptedIn && telemetry.hasRealFix) {
      beacons.firstOrNull { it.memberId == currentUser?.id }?.let { repository.publishSelfLiveBeacon(it) }
    } else if (!isOptedIn) {
      repository.clearSelfLiveBeacon()
    }
  }

  val groupAlerts = tour.convoyAlerts.map { "${it.senderName}: ${it.message}" }

  val pins = remember(tour, viaPins) {
    buildList {
      add(MapPinData("o", tour.origin, "Origin", tour.originLat, tour.originLng, MapPinKind.ORIGIN))
      addAll(viaPins)
      tour.spots.filter { it.lat != 0.0 || it.lng != 0.0 }.forEach { spot ->
        add(MapPinData(spot.id, spot.name, "Day ${spot.assignedDay} Spot", spot.lat, spot.lng, MapPinKind.SPOT))
      }
      tour.roadMarkers.forEach { rm ->
        add(MapPinData(rm.id, "${rm.type.label}: ${rm.title}", "By ${rm.createdBy}", rm.lat, rm.lng, MapPinKind.SPOT))
      }
      add(MapPinData("d", tour.destination, "Destination", tour.destinationLat, tour.destinationLng, MapPinKind.DESTINATION))
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    ChampagnePearlCanvas()
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        Surface(color = Color.White.copy(alpha = 0.90f), contentColor = ChampagneGlassTokens.HeadingDark) {
          Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                  Box(
                    modifier = Modifier
                      .size(38.dp)
                      .clip(CircleShape)
                      .background(ChampagneGlassTokens.AmberPillBg),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = when (navMode) {
                        TransitMode.BIKE -> Icons.Default.TwoWheeler
                        TransitMode.CAR -> Icons.Default.DirectionsCar
                        TransitMode.BUS -> Icons.Default.DirectionsBus
                        TransitMode.TRAIN -> Icons.Default.Train
                        TransitMode.FLIGHT -> Icons.Default.Flight
                      },
                      contentDescription = "Travel Mode: ${navMode.displayName}",
                      tint = ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.size(22.dp),
                    )
                  }
                  Column {
                    Text(tour.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = ChampagneGlassTokens.HeadingDark)
                    Text(
                      "${tour.origin} → ${tour.destination} • ${navMode.displayName} Convoy",
                      style = MaterialTheme.typography.bodySmall,
                      color = ChampagneGlassTokens.MutedSlate,
                    )
                  }
                }
                Button(
                  onClick = { showEndRideConfirm = true },
                  colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson, contentColor = Color.White),
                  shape = RoundedCornerShape(50),
                ) { Text("End Ride", fontWeight = FontWeight.Bold) }
              }
              Spacer(Modifier.height(6.dp))
              MilestoneRouteStrip(
                origin = tour.origin,
                viaStops = tour.viaStops,
                destination = tour.destination,
                onDarkSurface = false,
              )
              Spacer(Modifier.height(6.dp))
              // Travel Mode Switcher & Bike Convoy Status
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                items(listOf(TransitMode.BIKE, TransitMode.CAR, TransitMode.BUS, TransitMode.TRAIN)) { mode ->
                  val sel = navMode == mode
                  FilterChip(
                    selected = sel,
                    onClick = { navMode = mode },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                      selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                      selectedLeadingIconColor = ChampagneGlassTokens.BronzeGold,
                      containerColor = ChampagneGlassTokens.CardBgStrong,
                      labelColor = ChampagneGlassTokens.MutedSlate,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = sel,
                      borderColor = ChampagneGlassTokens.GoldBorder,
                      selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                    ),
                    leadingIcon = {
                      Icon(
                        imageVector = when (mode) {
                          TransitMode.BIKE -> Icons.Default.TwoWheeler
                          TransitMode.CAR -> Icons.Default.DirectionsCar
                          TransitMode.BUS -> Icons.Default.DirectionsBus
                          TransitMode.TRAIN -> Icons.Default.Train
                          TransitMode.FLIGHT -> Icons.Default.Flight
                        },
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                      )
                    },
                    label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) },
                  )
                }
                if (navMode == TransitMode.BIKE) {
                  item {
                    BadgeChip(
                      label = "${tour.motorcycleCount} Bikes • Rest/${tour.bikePauseEveryKm}km (${tour.bikeRestMinutes}m)",
                      containerColor = ChampagneGlassTokens.AmberPillBg,
                      contentColor = ChampagneGlassTokens.BronzeGold,
                    )
                  }
                }
                item {
                  BadgeChip(
                    label = if (trafficDelayMins > 0) "$routeSourceLabel (+${trafficDelayMins}m)" else routeSourceLabel,
                    containerColor = if (trafficDelayMins > 0) RiderAmber.copy(alpha = 0.2f) else RiderTeal.copy(alpha = 0.14f),
                    contentColor = if (trafficDelayMins > 0) Color(0xFF92400E) else RiderTeal,
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                BadgeChip(
                  label = if (isOptedIn) "Sharing GPS (12s)" else "GPS Off • Opt-in Required",
                  containerColor = if (isOptedIn) RiderEmerald.copy(alpha = 0.16f) else ChampagneGlassTokens.CardFill,
                  contentColor = if (isOptedIn) Color(0xFF047857) else ChampagneGlassTokens.MutedSlate,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  TextButton(onClick = { showTraffic = !showTraffic }) {
                    Text(
                      if (showTraffic) "Traffic On" else "Traffic Off",
                      color = if (showTraffic) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate,
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                  TextButton(
                    onClick = { ShareIntents.openGoogleMapsDirections(context, tour.destinationLat, tour.destinationLng, tour.destination, navMode) },
                  ) { Text("Maps Nav", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
                  TextButton(
                    onClick = { toggleGpsSharing() },
                  ) { Text(if (isOptedIn) "Stop GPS" else "Share GPS", color = RiderTeal, fontWeight = FontWeight.SemiBold) }
                }
              }
              if (permissionDenied) {
                Text(
                  "Location permission denied. Enable location access to share live ride telemetry.",
                  color = Color(0xFF92400E),
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
            HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
          }
        }
      },
    ) { innerPadding ->
      Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        // Automated Group Alerts & AI Riding Advice Strip
        if (aiRiderAdvice.isNotBlank() || groupAlerts.isNotEmpty()) {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (aiRiderAdvice.isNotBlank()) {
              item {
                BadgeChip("AI Tip: $aiRiderAdvice", RiderTeal.copy(alpha = 0.16f), RiderTeal)
              }
            }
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
            routePoints = liveRoutePoints,
            layerStyle = layerStyle,
            transitMode = navMode,
            tomTomKey = tomTomKey,
            showTrafficOverlay = showTraffic,
            tilt3D = follow3DCamera,
            zoomMultiplier = zoomLevel,
            resetNonce = mapResetNonce,
            followedBeaconId = followedBeaconId,
            onPinSelected = { selectedPin = it },
            onBeaconSelected = { followedBeaconId = it.memberId },
            modifier = Modifier.fillMaxSize(),
          )

          // Speedometer + Compass + Travel Mode + ETA Telemetry HUD
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.88f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  if (telemetry.hasRealFix) "${telemetry.speedKmh.toInt()}" else "--",
                  color = Color.White,
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.ExtraBold,
                )
                Text("KM/H", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
              }
              Column {
                val compassLabel = if (telemetry.hasRealFix) {
                  val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                  val idx = (((telemetry.headingDeg % 360f) + 360f) % 360f / 45f).toInt() % 8
                  "${telemetry.headingDeg.toInt()}° ${dirs[idx]}"
                } else {
                  "Waiting for GPS"
                }
                Text(
                  "${navMode.displayName.uppercase()} • $compassLabel",
                  color = Color(0xFFFBBF24),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  "$liveDistanceKm km • ETA ${liveDurationMins / 60}h ${liveDurationMins % 60}m",
                  color = RiderEmerald,
                  style = MaterialTheme.typography.labelSmall,
                )
              }
            }
          }

        // Glove-friendly 56dp Ride Controls
        Column(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FloatingActionButton(
            onClick = { toggleGpsSharing() },
            containerColor = if (isOptedIn) RiderEmerald else Color.White.copy(alpha = 0.94f),
            contentColor = if (isOptedIn) Color.White else ChampagneGlassTokens.HeadingDark,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.GpsFixed, contentDescription = "Share My GPS") }
          FloatingActionButton(
            onClick = { follow3DCamera = !follow3DCamera },
            containerColor = if (follow3DCamera) ChampagneGlassTokens.AmberPillBg else Color.White.copy(alpha = 0.94f),
            contentColor = if (follow3DCamera) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.HeadingDark,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.Explore, contentDescription = if (follow3DCamera) "3D Chase On" else "2D Map") }
          FloatingActionButton(
            onClick = {
              layerStyle = if (layerStyle == MapLayerStyle.HYBRID) MapLayerStyle.STANDARD else MapLayerStyle.HYBRID
            },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.HeadingDark,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.Map, contentDescription = "Switch Map Layer") }
          FloatingActionButton(
            onClick = { zoomLevel = 1f; followedBeaconId = null; mapResetNonce++ },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.BronzeGold,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.ZoomOutMap, contentDescription = "Fit All Riders") }
          FloatingActionButton(
            onClick = { showDropMarkerDialog = true },
            containerColor = RiderTeal,
            contentColor = Color.White,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.AddLocationAlt, contentDescription = "Drop Road Marker") }
          FloatingActionButton(
            onClick = { showBroadcastDialog = true },
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.Campaign, contentDescription = "Broadcast Alert") }
          FloatingActionButton(
            onClick = { showSosDialog = true },
            containerColor = RiderCrimson,
            contentColor = Color.White,
            modifier = Modifier.size(56.dp),
          ) { Icon(Icons.Default.Sos, contentDescription = "Emergency SOS") }
        }

        selectedPin?.let { pin ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(pin.title, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text(pin.subtitle, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
              }
              Button(
                onClick = { ShareIntents.openGoogleMapsDirections(context, pin.lat, pin.lng, pin.title, navMode) },
                colors = ButtonDefaults.buttonColors(
                  containerColor = ChampagneGlassTokens.GoldAccent,
                  contentColor = ChampagneGlassTokens.HeadingDark,
                ),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
              ) { Text("Navigate", fontWeight = FontWeight.Bold) }
              IconButton(onClick = { selectedPin = null }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Dismiss pin", tint = ChampagneGlassTokens.MutedSlate)
              }
            }
          }
        }
      }

      // Rider Strip Drawer
      Surface(color = Color.White.copy(alpha = 0.92f)) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
          HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
          Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Convoy Riders (${beacons.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              BadgeChip(
                label = if (navMode == TransitMode.BIKE) "${tour.motorcycleCount} Bikes • $routeSourceLabel" else "${navMode.displayName} • $routeSourceLabel",
                containerColor = ChampagneGlassTokens.AmberPillBg,
                contentColor = ChampagneGlassTokens.BronzeGold,
              )
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(beacons, key = { it.memberId }) { b: LiveRiderBeacon ->
                val member = tour.members.firstOrNull { it.id == b.memberId }
                val bike = tour.bikeAssignments.firstOrNull { it.riderMemberId == b.memberId || it.pillionMemberId == b.memberId }
                val isStale = com.rider.app.core.model.LiveRideTelemetryRules.isBeaconStale(b.updatedAtEpochMs)
                OutlinedCard(
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  colors = CardDefaults.outlinedCardColors(containerColor = Color.White.copy(alpha = 0.85f)),
                  modifier = Modifier.width(245.dp),
                ) {
                  Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(b.memberName, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                      BadgeChip(
                        label = if (isStale) "Stale >60s" else "${b.tier.label} • ${b.source}",
                        containerColor = if (isStale) RiderAmber.copy(0.2f) else RiderTeal.copy(0.16f),
                        contentColor = if (isStale) RiderAmber else RiderTeal,
                      )
                    }
                    if (bike != null) {
                      Text("🏍️ ${bike.makeModel} (${bike.registrationNumber})", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${b.speedKmh.toInt()} km/h • +${"%.1f".format(b.distanceFromLeaderKm)} km • 🔋${b.batteryPercent}%", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                      TextButton(onClick = { followedBeaconId = b.memberId }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Follow") }
                      TextButton(onClick = { ShareIntents.dialPhone(context, member?.phone ?: "") }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Call") }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
    }
  }

  if (showEndRideConfirm) {
    AlertDialog(
      onDismissRequest = { showEndRideConfirm = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("End this ride?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = { Text("GPS tracking will stop for ${tour.title}.", color = ChampagneGlassTokens.MutedSlate) },
      confirmButton = {
        Button(
          onClick = {
            showEndRideConfirm = false
            repository.clearSelfLiveBeacon()
            RidingLocationService.stop(context)
            onEndRide()
          },
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
        ) { Text("End Ride", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showEndRideConfirm = false }) { Text("Keep Riding", color = ChampagneGlassTokens.MutedSlate) }
      },
    )
  }

  if (showSosDialog) {
    val hasFix = telemetry.hasRealFix
    val ageSec = if (hasFix) ((System.currentTimeMillis() - telemetry.updatedAtEpochMs) / 1000L).coerceAtLeast(0L) else -1L
    val emergencyPhone = currentUser?.emergencyContactPhone.orEmpty()
    AlertDialog(
      onDismissRequest = { showSosDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Emergency Rider SOS", color = RiderCrimson, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            if (hasFix) {
              "Latest GPS fix (${ageSec}s ago): ${"%.5f".format(telemetry.lat)}, ${"%.5f".format(telemetry.lng)}. Share your exact coordinates or dial India Emergency 112."
            } else {
              "No recent GPS fix available yet. Enable GPS sharing to acquire a real fix, or dial India Emergency 112 directly."
            },
          )
          if (emergencyPhone.isNotBlank()) {
            OutlinedButton(
              onClick = {
                ShareIntents.sendSosSms(
                  context = context,
                  phone = emergencyPhone,
                  tourTitle = tour.title,
                  lat = if (hasFix) telemetry.lat else null,
                  lng = if (hasFix) telemetry.lng else null,
                )
                showSosDialog = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("SMS Emergency Contact (${currentUser?.emergencyContactName?.ifBlank { emergencyPhone }})")
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = { ShareIntents.dialEmergency112(context); showSosDialog = false },
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson),
        ) { Text("Dial 112") }
      },
      dismissButton = {
        OutlinedButton(
          enabled = hasFix,
          onClick = { ShareIntents.shareSosCoordinates(context, tour.title, telemetry.lat, telemetry.lng); showSosDialog = false },
        ) {
          Text(if (hasFix) "Share Coordinates" else "No GPS Fix")
        }
      },
    )
  }

  if (showDropMarkerDialog) {
    var markerType by remember { mutableStateOf(RoadMarkerType.FUEL) }
    var markerTitle by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showDropMarkerDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Drop Convoy Road Marker", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(RoadMarkerType.entries) { rt ->
              val sel = markerType == rt
              FilterChip(
                selected = sel,
                onClick = { markerType = rt },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.MutedSlate,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = sel,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                ),
                label = { Text(rt.label) },
              )
            }
          }
          OutlinedTextField(
            value = markerTitle,
            onValueChange = { markerTitle = it },
            label = { Text("Note (e.g. HP Pump / Tea Stall)") },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = ChampagneGlassTokens.GoldAccent,
              unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
              focusedTextColor = ChampagneGlassTokens.HeadingDark,
              unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val lat = if (telemetry.hasRealFix) telemetry.lat else tour.destinationLat
            val lng = if (telemetry.hasRealFix) telemetry.lng else tour.destinationLng
            scope.launch { repository.addRoadMarker(tour.id, markerType, markerTitle, lat, lng) }
            showDropMarkerDialog = false
          },
        ) { Text("Drop Pin", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showDropMarkerDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showBroadcastDialog) {
    var alertMsg by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showBroadcastDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Convoy Broadcast Alert", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Fuel Stop Ahead", "Chai Break 10 min", "Road Work / Slow Down", "Regroup at Toll")) { quick ->
              AssistChip(onClick = { alertMsg = quick }, label = { Text(quick, color = ChampagneGlassTokens.HeadingDark) })
            }
          }
          OutlinedTextField(
            value = alertMsg,
            onValueChange = { alertMsg = it },
            label = { Text("Alert Message") },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = ChampagneGlassTokens.GoldAccent,
              unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
              focusedTextColor = ChampagneGlassTokens.HeadingDark,
              unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          enabled = alertMsg.isNotBlank(),
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch { repository.sendConvoyAlert(tour.id, alertMsg) }
            showBroadcastDialog = false
          },
        ) { Text("Send Alert", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showBroadcastDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}
