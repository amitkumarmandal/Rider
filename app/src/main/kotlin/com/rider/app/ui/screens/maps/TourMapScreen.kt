package com.rider.app.ui.screens.maps

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.rider.app.core.model.TransitMode
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.location.RidingLocationService
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.RiderTeal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourMapScreen(
  repository: RiderRepository,
  tourId: String,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val tours by repository.tours.collectAsState()
  val telemetry by RidingLocationService.telemetry.collectAsState()
  val tour = tours.firstOrNull { it.id == tourId }

  if (tour == null) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Tour not found") }
    return
  }

  val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  var selectedDay by remember { mutableStateOf<Int?>(null) } // null = All Days
  var placeSearch by remember { mutableStateOf("") }
  var layerStyle by remember { mutableStateOf(MapLayerStyle.STANDARD) }
  var isFullscreen by remember { mutableStateOf(false) }
  var zoomLevel by remember { mutableFloatStateOf(1f) }
  var selectedPin by remember { mutableStateOf<MapPinData?>(null) }
  var showDirectionsSheet by remember { mutableStateOf(false) }
  var navMode by remember { mutableStateOf(tour.transitMode) }

  val pins = remember(tour, selectedDay, placeSearch) {
    buildList {
      add(MapPinData("origin", tour.origin, "Departure Point", tour.originLat, tour.originLng, MapPinKind.ORIGIN))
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

  val dayDistKm = if (selectedDay == null) tour.distanceKm else (tour.distanceKm / days.coerceAtLeast(1)).coerceAtLeast(35)
  val dayEtaMins = if (selectedDay == null) tour.estimatedTransitMinutes else (tour.estimatedTransitMinutes / days.coerceAtLeast(1)).coerceAtLeast(45)

  Scaffold(
    topBar = {
      if (!isFullscreen) {
        TopAppBar(
          title = { Text("Tour Map • ${tour.destination}", fontWeight = FontWeight.Bold) },
          navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
          actions = {
            IconButton(onClick = { showDirectionsSheet = true }) {
              Icon(Icons.Default.Directions, contentDescription = "Directions Sheet")
            }
          },
        )
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Search + All Days / Day 1..N Filter Pills
      if (!isFullscreen) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = placeSearch,
            onValueChange = { placeSearch = it },
            placeholder = { Text("Search hotels, spots, food stops...") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(selected = selectedDay == null, onClick = { selectedDay = null }, label = { Text("All Days") })
            }
            items((1..days).toList()) { d ->
              FilterChip(selected = selectedDay == d, onClick = { selectedDay = d }, label = { Text("Day $d") })
            }
          }
          Text(
            "${if (selectedDay == null) "Full Route" else "Day $selectedDay"}: $dayDistKm km • ETA ${dayEtaMins / 60}h ${dayEtaMins % 60}m • ${pins.size} pins • ${beacons.size} live members",
            style = MaterialTheme.typography.labelSmall,
            color = RiderTeal,
            fontWeight = FontWeight.SemiBold,
          )
        }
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
          layerStyle = layerStyle,
          zoomMultiplier = zoomLevel,
          onPinSelected = { selectedPin = it },
          modifier = Modifier.fillMaxSize(),
        )

        // Floating Tools Column
        Column(
          modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          SmallFloatingActionButton(onClick = {
            layerStyle = MapLayerStyle.entries[(layerStyle.ordinal + 1) % MapLayerStyle.entries.size]
          }) { Icon(Icons.Default.Layers, contentDescription = "Layer: ${layerStyle.label}") }
          SmallFloatingActionButton(onClick = { zoomLevel = (zoomLevel + 0.3f).coerceAtMost(3.0f) }) {
            Icon(Icons.Default.Add, contentDescription = "Zoom In")
          }
          SmallFloatingActionButton(onClick = { zoomLevel = (zoomLevel - 0.3f).coerceAtLeast(0.7f) }) {
            Icon(Icons.Default.Remove, contentDescription = "Zoom Out")
          }
          SmallFloatingActionButton(onClick = { zoomLevel = 1f }) {
            Icon(Icons.Default.CenterFocusStrong, contentDescription = "Fit Route")
          }
          SmallFloatingActionButton(onClick = { isFullscreen = !isFullscreen }) {
            Icon(if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, contentDescription = "Fullscreen")
          }
        }

        // Pin Detail Callout
        selectedPin?.let { pin ->
          Card(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                BadgeChip(pin.kind.label, pin.kind.color.copy(0.2f), pin.kind.color)
                Text(pin.title, fontWeight = FontWeight.Bold)
                Text(pin.subtitle, style = MaterialTheme.typography.bodySmall)
              }
              Button(onClick = {
                ShareIntents.openGoogleMapsDirections(context, pin.lat, pin.lng, pin.title, navMode)
              }) { Text("Go") }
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
            OutlinedCard(
              onClick = {
                val matchingSpot = tour.spots.firstOrNull { it.id == act.spotId }
                if (matchingSpot != null) {
                  selectedPin = MapPinData(matchingSpot.id, matchingSpot.name, matchingSpot.description, matchingSpot.lat, matchingSpot.lng, MapPinKind.SPOT)
                }
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("Day ${act.dayNumber} • ${act.timeSlot} — ${act.title}", fontWeight = FontWeight.SemiBold)
                  Text(act.category.displayName, style = MaterialTheme.typography.labelSmall)
                }
                if (act.isCompleted) Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF059669))
              }
            }
          }
        }
      }
    }
  }

  if (showDirectionsSheet) {
    ModalBottomSheet(onDismissRequest = { showDirectionsSheet = false }) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Turn-by-Turn Directions", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf(TransitMode.BIKE, TransitMode.CAR, TransitMode.BUS, TransitMode.TRAIN)) { m ->
            FilterChip(selected = navMode == m, onClick = { navMode = m }, label = { Text(m.displayName) })
          }
        }
        Text("1. Head out from ${tour.origin} via ${tour.boardingPoint.ifBlank { "Main Highway" }}")
        tour.viaStops.forEachIndexed { i, stop ->
          Text("${i + 2}. Continue via $stop (${dayDistKm / (tour.viaStops.size + 1)} km leg)")
        }
        Text("${tour.viaStops.size + 2}. Arrive at ${tour.destination} ($dayDistKm km total)")
        Button(
          onClick = {
            ShareIntents.openGoogleMapsDirections(context, tour.destinationLat, tour.destinationLng, tour.destination, navMode)
          },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Navigation, null)
          Spacer(Modifier.width(6.dp))
          Text("Launch Google Maps Navigation")
        }
      }
    }
  }
}
