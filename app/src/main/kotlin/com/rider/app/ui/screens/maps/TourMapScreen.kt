package com.rider.app.ui.screens.maps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.SightseeingSpot
import com.rider.app.core.model.TransitMode
import java.util.UUID
import com.rider.app.core.platform.PlaceSuggestion
import com.rider.app.core.platform.RoutePoint
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.location.RidingLocationService
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.ChampagnePearlCanvas
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourMapScreen(
  repository: RiderRepository,
  tourId: String,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val tours by repository.tours.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val locationCfg by repository.locationConfig.collectAsState()
  val canManageTour = GroupPermissions.isGroupAdmin(currentUser, activeGroup)
  val telemetry by RidingLocationService.telemetry.collectAsState()
  val tour = tours.firstOrNull { it.id == tourId }

  if (tour == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Tour not found") }
    return
  }

  val scope = rememberCoroutineScope()
  val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  var selectedDay by remember { mutableStateOf<Int?>(null) } // null = All Days
  var placeSearch by remember { mutableStateOf("") }
  var remoteSuggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
  var layerStyle by remember { mutableStateOf(MapLayerStyle.STANDARD) }
  var isFullscreen by remember { mutableStateOf(false) }
  var zoomLevel by remember { mutableFloatStateOf(1f) }
  var mapResetNonce by remember { mutableIntStateOf(0) }
  var selectedPin by remember { mutableStateOf<MapPinData?>(null) }
  var showDirectionsSheet by remember { mutableStateOf(false) }
  var navMode by remember { mutableStateOf(tour.transitMode) }
  var showTraffic by remember(locationCfg.enableTrafficFlowOverlay) { mutableStateOf(locationCfg.enableTrafficFlowOverlay) }
  var routeInfoLabel by remember { mutableStateOf("Calculating route...") }
  var liveDistanceKm by remember(tour.id) { mutableIntStateOf(tour.distanceKm) }
  var liveDurationMins by remember(tour.id) { mutableIntStateOf(tour.estimatedTransitMinutes) }
  var trafficDelayMins by remember { mutableIntStateOf(0) }
  var liveRoutePoints by remember(tour.id) { mutableStateOf<List<RoutePoint>>(emptyList()) }
  var liveRouteSteps by remember(tour.id) { mutableStateOf<List<String>>(emptyList()) }
  var viaPins by remember(tour.id) { mutableStateOf<List<MapPinData>>(emptyList()) }
  val tomTomKey = remember { repository.currentTomTomApiKey() }
  var optimizeBanner by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(placeSearch) {
    if (placeSearch.trim().length >= 3) {
      delay(350L)
      remoteSuggestions = repository.searchPlacesRemote(placeSearch)
    } else {
      remoteSuggestions = emptyList()
    }
  }

  val pins = remember(tour, selectedDay, placeSearch, viaPins) {
    buildList {
      add(MapPinData("origin", tour.origin, "Departure Point", tour.originLat, tour.originLng, MapPinKind.ORIGIN))
      if (selectedDay == null) {
        addAll(viaPins)
      }
      tour.hotels.forEach { h ->
        add(MapPinData(h.id, h.hotelName, "${h.nights}N Stay (${h.bookingStatus.displayName})", h.lat, h.lng, MapPinKind.HOTEL))
      }
      tour.meals
        .filter { selectedDay == null || it.dayNumber == selectedDay }
        .distinctBy { it.dayNumber to it.slot }
        .take(4)
        .forEach { m ->
          add(MapPinData(m.id, "D${m.dayNumber} ${m.slot.displayName}", m.venueOrNotes, m.lat, m.lng, MapPinKind.FOOD))
        }
      tour.spots
        .filter { selectedDay == null || it.assignedDay == selectedDay }
        .forEach { s ->
          add(MapPinData(s.id, s.name, "Day ${s.assignedDay} • ★${s.rating}", s.lat, s.lng, MapPinKind.SPOT))
        }
      add(MapPinData("dest", tour.destination, "Destination Hub", tour.destinationLat, tour.destinationLng, MapPinKind.DESTINATION))
    }.filter {
      placeSearch.isBlank() || it.title.contains(placeSearch, ignoreCase = true) || it.subtitle.contains(placeSearch, ignoreCase = true)
    }
  }

  val beacons = remember(tour, telemetry) {
    repository.buildLiveBeaconsForTour(tour, telemetry.lat, telemetry.lng, telemetry.speedKmh, telemetry.headingDeg, telemetry.batteryPercent)
  }

  LaunchedEffect(tour.id, selectedDay, navMode, tour.spots, tour.viaStops) {
    val resolvedVia = if (selectedDay == null) {
      tour.viaStops.mapIndexedNotNull { idx, stop ->
        val coords = repository.geocodeTourPlace(stop)
        if (coords != null) {
          MapPinData("via_$idx", stop, "Highway Stop", coords.first, coords.second, MapPinKind.SPOT)
        } else {
          null
        }
      }
    } else {
      emptyList()
    }
    viaPins = resolvedVia
    val activeSpots = tour.spots
      .filter { (selectedDay == null || it.assignedDay == selectedDay) && (it.lat != 0.0 || it.lng != 0.0) }
      .map { it.lat to it.lng }
    val viaCoords = resolvedVia.map { it.lat to it.lng }
    val waypoints = listOf(tour.originLat to tour.originLng) + viaCoords + activeSpots + listOf(tour.destinationLat to tour.destinationLng)
    val route = repository.calculateTourRoute(waypoints, navMode)
    liveRoutePoints = route.points
    liveRouteSteps = route.steps
    liveDistanceKm = route.distanceKm
    liveDurationMins = route.durationMinutes
    trafficDelayMins = route.trafficDelayMinutes
    routeInfoLabel = route.source
  }

  val dayDistKm = liveDistanceKm
  val dayEtaMins = liveDurationMins

  Box(modifier = Modifier.fillMaxSize()) {
    ChampagnePearlCanvas()
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        if (!isFullscreen) {
          Column {
            TopAppBar(
              colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White.copy(alpha = 0.88f)),
              title = { Text("Tour Map • ${tour.destination}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
              navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChampagneGlassTokens.HeadingDark) } },
              actions = {
                IconButton(onClick = {
                  scope.launch {
                    repository.optimizeTourSpots(tour).onSuccess {
                      optimizeBanner = "Optimized ${tour.spots.size} stops via TomTom / 2-opt TSP."
                    }
                  }
                }) {
                  Icon(Icons.Default.AutoFixHigh, contentDescription = "Optimize Stop Order", tint = ChampagneGlassTokens.BronzeGold)
                }
                IconButton(onClick = { showDirectionsSheet = true }) {
                  Icon(Icons.Default.Directions, contentDescription = "Directions Sheet", tint = ChampagneGlassTokens.BronzeGold)
                }
              },
            )
            HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
          }
        }
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding(),
      ) {
        // Frosted Search + Day Filter Strip
        if (!isFullscreen) {
          Surface(color = Color.White.copy(alpha = 0.78f), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = placeSearch,
            onValueChange = { placeSearch = it },
            placeholder = { Text("Search hotels, spots, TomTom places...") },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = ChampagneGlassTokens.BronzeGold) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = ChampagneGlassTokens.GoldAccent,
              unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
              focusedContainerColor = Color.White,
              unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
              focusedTextColor = ChampagneGlassTokens.HeadingDark,
              unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          if (remoteSuggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(remoteSuggestions) { sg ->
                AssistChip(
                  onClick = {
                    selectedPin = MapPinData("sg_${sg.title}", sg.title, "${sg.subtitle} (${sg.source})", sg.lat, sg.lng, MapPinKind.SPOT)
                    remoteSuggestions = emptyList()
                  },
                  label = { Text("${sg.title} • ${sg.source}", color = ChampagneGlassTokens.HeadingDark) },
                )
              }
            }
          }
          optimizeBanner?.let { msg ->
            BadgeChip(msg, RiderEmerald.copy(alpha = 0.16f), RiderEmerald)
          }
          val mapChipColors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
            selectedLabelColor = ChampagneGlassTokens.BronzeGold,
            selectedLeadingIconColor = ChampagneGlassTokens.BronzeGold,
            containerColor = ChampagneGlassTokens.CardBgStrong,
            labelColor = ChampagneGlassTokens.MutedSlate,
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf(TransitMode.BIKE, TransitMode.CAR, TransitMode.BUS, TransitMode.TRAIN)) { mode ->
              val sel = navMode == mode
              FilterChip(
                selected = sel,
                onClick = { navMode = mode },
                colors = mapChipColors,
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
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(mode.displayName) },
              )
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              val sel = selectedDay == null
              FilterChip(
                selected = sel,
                onClick = { selectedDay = null },
                colors = mapChipColors,
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = sel,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                ),
                label = { Text("All Days") },
              )
            }
            items((1..days).toList()) { d ->
              val sel = selectedDay == d
              FilterChip(
                selected = sel,
                onClick = { selectedDay = d },
                colors = mapChipColors,
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = sel,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                ),
                label = { Text("Day $d") },
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "${if (selectedDay == null) "Full Route" else "Day $selectedDay"}: $dayDistKm km • ETA ${dayEtaMins / 60}h ${dayEtaMins % 60}m • ${pins.size} pins",
              style = MaterialTheme.typography.labelSmall,
              color = RiderTeal,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              if (navMode == TransitMode.BIKE) {
                BadgeChip(
                  label = "${tour.motorcycleCount} Bikes • Rest/${tour.bikePauseEveryKm}km",
                  containerColor = ChampagneGlassTokens.AmberPillBg,
                  contentColor = ChampagneGlassTokens.BronzeGold,
                )
              }
              BadgeChip(
                label = if (trafficDelayMins > 0) "$routeInfoLabel (+${trafficDelayMins}m)" else routeInfoLabel,
                containerColor = if (trafficDelayMins > 0) RiderAmber.copy(alpha = 0.18f) else RiderTeal.copy(alpha = 0.14f),
                contentColor = if (trafficDelayMins > 0) RiderAmber else RiderTeal,
              )
            }
          }
        }
        }
        HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
        Spacer(Modifier.height(6.dp))
      }

      // Interactive Map + Floating Controls
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .weight(if (isFullscreen) 1f else 0.56f)
          .padding(horizontal = 12.dp),
      ) {
        TacticalRouteMapCanvas(
          pins = pins,
          beacons = beacons,
          routePoints = liveRoutePoints,
          layerStyle = layerStyle,
          transitMode = navMode,
          tomTomKey = tomTomKey,
          showTrafficOverlay = showTraffic,
          zoomMultiplier = zoomLevel,
          resetNonce = mapResetNonce,
          onPinSelected = { selectedPin = it },
          modifier = Modifier.fillMaxSize(),
        )

        // Travel Mode & Tile Source Pill
        Surface(
          shape = RoundedCornerShape(50),
          color = Color(0xFF0F172A).copy(alpha = 0.86f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = when (navMode) {
                TransitMode.BIKE -> Icons.Default.TwoWheeler
                TransitMode.CAR -> Icons.Default.DirectionsCar
                TransitMode.BUS -> Icons.Default.DirectionsBus
                TransitMode.TRAIN -> Icons.Default.Train
                TransitMode.FLIGHT -> Icons.Default.Flight
              },
              contentDescription = null,
              tint = Color(0xFFFBBF24),
              modifier = Modifier.size(16.dp),
            )
            Text(
              "${navMode.displayName.uppercase()} MODE • ${if (tomTomKey.isNotBlank()) "TomTom" else "OSM"} ${layerStyle.label}",
              color = Color.White,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        // Floating Tools Column
        Column(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SmallFloatingActionButton(
            onClick = {
              layerStyle = MapLayerStyle.entries[(layerStyle.ordinal + 1) % MapLayerStyle.entries.size]
            },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.HeadingDark,
          ) { Icon(Icons.Default.Layers, contentDescription = "Layer: ${layerStyle.label}") }
          SmallFloatingActionButton(
            onClick = { showTraffic = !showTraffic },
            containerColor = if (showTraffic) ChampagneGlassTokens.AmberPillBg else Color.White.copy(alpha = 0.94f),
            contentColor = if (showTraffic) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate,
          ) { Icon(Icons.Default.Traffic, contentDescription = "Toggle Traffic") }
          SmallFloatingActionButton(
            onClick = { zoomLevel = (zoomLevel + 0.3f).coerceAtMost(3.0f) },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.HeadingDark,
          ) {
            Icon(Icons.Default.Add, contentDescription = "Zoom In")
          }
          SmallFloatingActionButton(
            onClick = { zoomLevel = (zoomLevel - 0.3f).coerceAtLeast(0.7f) },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.HeadingDark,
          ) {
            Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
          }
          SmallFloatingActionButton(
            onClick = {
              zoomLevel = 1f
              mapResetNonce++
            },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.BronzeGold,
          ) {
            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Fit Route")
          }
          SmallFloatingActionButton(
            onClick = { isFullscreen = !isFullscreen },
            containerColor = Color.White.copy(alpha = 0.94f),
            contentColor = ChampagneGlassTokens.HeadingDark,
          ) {
            Icon(if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, contentDescription = "Fullscreen")
          }
        }

        // Pin Detail Callout
        selectedPin?.let { pin ->
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BadgeChip(pin.kind.label, pin.kind.color.copy(0.2f), pin.kind.color)
                Text(pin.title, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text(pin.subtitle, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pin.id.startsWith("sg_") && canManageTour) {
                  OutlinedButton(
                    onClick = {
                      val spot = SightseeingSpot(
                        id = "sp_${UUID.randomUUID().toString().take(8)}",
                        name = pin.title,
                        description = pin.subtitle,
                        assignedDay = selectedDay ?: 1,
                        lat = pin.lat,
                        lng = pin.lng,
                        isUserModified = true,
                      )
                      scope.launch {
                        repository.updateTour(tour.id) { t -> t.copy(spots = t.spots + spot) }
                        optimizeBanner = "Saved '${pin.title}' to Day ${spot.assignedDay}."
                        selectedPin = null
                      }
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  ) { Text("+ Spot", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold) }
                }
                Button(
                  onClick = {
                    ShareIntents.openGoogleMapsDirections(context, pin.lat, pin.lng, pin.title, navMode)
                  },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGlassTokens.GoldAccent,
                    contentColor = ChampagneGlassTokens.HeadingDark,
                  ),
                  shape = RoundedCornerShape(999.dp),
                  contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) { Text("Go", fontWeight = FontWeight.Bold) }
                IconButton(onClick = { selectedPin = null }, modifier = Modifier.size(28.dp)) {
                  Icon(Icons.Default.Close, contentDescription = "Close pin details", tint = ChampagneGlassTokens.MutedSlate)
                }
              }
            }
          }
        }
      }

      // Interactive Tour Schedule Timeline
      if (!isFullscreen) {
        val visibleTimeline = tour.itinerary.filter { selectedDay == null || it.dayNumber == selectedDay }
        Text(
          "Tour Schedule Timeline (${visibleTimeline.size})",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
        LazyColumn(
          modifier = Modifier.weight(0.44f),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(visibleTimeline, key = { it.id }) { act ->
            Surface(
              onClick = {
                val matchingSpot = tour.spots.firstOrNull { it.id == act.spotId }
                if (matchingSpot != null) {
                  selectedPin = MapPinData(matchingSpot.id, matchingSpot.name, matchingSpot.description, matchingSpot.lat, matchingSpot.lng, MapPinKind.SPOT)
                }
              },
              shape = RoundedCornerShape(14.dp),
              color = Color.White.copy(alpha = 0.85f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("Day ${act.dayNumber} • ${act.timeSlot} — ${act.title}", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                  Text(act.category.displayName, style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                }
                if (act.isCompleted) Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF059669))
              }
            }
          }
        }
      }
    }
    }
  }

  if (showDirectionsSheet) {
    ModalBottomSheet(
      onDismissRequest = { showDirectionsSheet = false },
      containerColor = ChampagneGlassTokens.BgTop,
      scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
    ) {
      val dirChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
        selectedLabelColor = ChampagneGlassTokens.BronzeGold,
        containerColor = ChampagneGlassTokens.CardBgStrong,
        labelColor = ChampagneGlassTokens.MutedSlate,
      )
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 540.dp)
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("Turn-by-Turn Directions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf(TransitMode.BIKE, TransitMode.CAR, TransitMode.BUS, TransitMode.TRAIN)) { m ->
            val sel = navMode == m
            FilterChip(
              selected = sel,
              onClick = { navMode = m },
              colors = dirChipColors,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = sel,
                borderColor = ChampagneGlassTokens.GoldBorder,
                selectedBorderColor = ChampagneGlassTokens.GoldAccent,
              ),
              label = { Text(m.displayName) },
            )
          }
        }
        if (liveRouteSteps.isNotEmpty()) {
          liveRouteSteps.forEachIndexed { i, step ->
            Text("${i + 1}. $step", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.HeadingDark)
          }
        } else {
          Text("1. Head out from ${tour.origin} via ${tour.boardingPoint.ifBlank { "Main Highway" }}", color = ChampagneGlassTokens.HeadingDark)
          tour.viaStops.forEachIndexed { i, stop ->
            Text("${i + 2}. Continue via $stop (${dayDistKm / (tour.viaStops.size + 1)} km leg)", color = ChampagneGlassTokens.HeadingDark)
          }
          Text("${tour.viaStops.size + 2}. Arrive at ${tour.destination} ($dayDistKm km total)", color = ChampagneGlassTokens.HeadingDark)
        }
        Button(
          onClick = {
            ShareIntents.openGoogleMapsDirections(context, tour.destinationLat, tour.destinationLng, tour.destination, navMode)
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Navigation, null)
          Spacer(Modifier.width(6.dp))
          Text("Launch Google Maps Navigation", fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
