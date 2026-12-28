package com.rider.app.ui.screens.wizard

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.domain.TourPlanningEngine.computeBudgetSummary
import com.rider.app.core.domain.TourPlanningEngine.computeDaysNights
import com.rider.app.core.model.*
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.location.RidingLocationService
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.LiveMetricsBar
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderMotion
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourWizardScreen(
  repository: RiderRepository,
  prefillOrigin: String? = null,
  prefillDestination: String? = null,
  prefillStartIso: String? = null,
  prefillEndIso: String? = null,
  onCancel: () -> Unit,
  onTourSaved: (String) -> Unit,
) {
  val context = LocalContext.current
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()

  val defaultStart = prefillStartIso ?: LocalDate.now().plusDays(10).toString()
  val defaultEnd = prefillEndIso ?: LocalDate.now().plusDays(12).toString()
  val initialOrigin = prefillOrigin ?: (currentUser?.homeCity ?: "Pune")
  val initialDest = prefillDestination ?: "Goa"

  var currentStep by remember { mutableIntStateOf(0) }
  var hasManualTitleEdit by remember { mutableStateOf(false) }
  var showDiscardDialog by remember { mutableStateOf(false) }
  var showDateRangeDialog by remember { mutableStateOf(false) }
  var showRefinementSheet by remember { mutableStateOf(false) }
  var isGeneratingPlan by remember { mutableStateOf(false) }
  var aiJob by remember { mutableStateOf<Job?>(null) }
  var viaStopInput by remember { mutableStateOf("") }
  var reviewSubTab by remember { mutableIntStateOf(0) }
  var showAddMemberDialog by remember { mutableStateOf(false) }
  var stepValidationError by remember { mutableStateOf<String?>(null) }
  var savedDraftPrompt by remember { mutableStateOf<Pair<Int, Tour>?>(null) }

  LaunchedEffect(Unit) {
    if (prefillDestination == null && prefillStartIso == null) {
      savedDraftPrompt = repository.loadWizardDraft()
    }
  }

  var draft by remember {
    val seedMember = currentUser?.let {
      TourMember(it.id, it.name, it.phone, MemberRole.LEADER, 5000, "trk_${it.id}", dlNumber = it.dlNumber, dlExpiryIso = it.dlExpiryIso)
    } ?: TourMember("u_admin", "Amit Deshmukh", "+91 98230 11223", MemberRole.LEADER, 5000, "trk_amit")

    val base = Tour(
      id = "tour_${UUID.randomUUID().toString().take(8)}",
      title = TourPlanningEngine.suggestInstantTitle(initialDest, TourTheme.ADVENTURE, TripStyle.ADVENTURE_RIDE),
      origin = initialOrigin,
      destination = initialDest,
      startDateIso = defaultStart,
      endDateIso = defaultEnd,
      capacity = 4,
      roomCount = 2,
      members = listOf(seedMember),
      motorcycleCount = 2,
      bikeAssignments = listOf(
        BikeAssignment("b1", "MH12TR4501", "RE Himalayan 450", seedMember.id, null),
      ),
    )
    mutableStateOf(TourPlanningEngine.generateOrRefinePlan(base, useAiEnrichment = false))
  }

  // Async AI-style title refinement when destination/theme/style changes unless manually edited
  LaunchedEffect(draft.destination, draft.theme, draft.tripStyle) {
    if (!hasManualTitleEdit && draft.destination.isNotBlank()) {
      val instant = TourPlanningEngine.suggestInstantTitle(draft.destination, draft.theme, draft.tripStyle)
      draft = draft.copy(title = instant)
      delay(450L)
      if (!hasManualTitleEdit) {
        draft = draft.copy(title = "$instant • ${draft.theme.displayName}")
      }
    }
  }

  val contactPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
    if (uri != null) {
      ShareIntents.parsePickedContact(context, uri)?.let { (name, phone) ->
        val m = TourMember(
          id = "m_${UUID.randomUUID().toString().take(6)}",
          name = name,
          phone = phone,
          role = MemberRole.MEMBER,
          liveLinkToken = "trk_${UUID.randomUUID().toString().take(5)}",
        )
        draft = draft.copy(members = draft.members + m)
      }
    }
  }

  val locationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
    if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true || granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
      scope.launch {
        val city = RidingLocationService.detectCurrentCity(context)
        draft = draft.copy(origin = city)
      }
    }
  }

  BackHandler { showDiscardDialog = true }

  val (days, nights) = computeDaysNights(draft.startDateIso, draft.endDateIso)
  val budget = computeBudgetSummary(draft)
  val stepLabels = listOf("Basics", "Dates", "Transit", "Stays", "AI Plan")

  Scaffold(
    topBar = {
      Column(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
        TopAppBar(
          title = { Text("Create Tour (Step ${currentStep + 1}/5)") },
          navigationIcon = {
            IconButton(onClick = { showDiscardDialog = true }) {
              Icon(Icons.Default.Close, contentDescription = "Discard")
            }
          },
          actions = {
            if (currentStep == 4) {
              TextButton(
                onClick = {
                  scope.launch {
                    val saved = repository.saveTour(draft, deduplicate = true)
                    repository.clearWizardDraft()
                    onTourSaved(saved.id)
                  }
                },
              ) { Text("Save Tour", fontWeight = FontWeight.Bold) }
            }
          },
        )
        // Tappable Step Indicators
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          stepLabels.forEachIndexed { idx, label ->
            val selected = currentStep == idx
            FilterChip(
              selected = selected,
              onClick = { currentStep = idx },
              label = { Text("${idx + 1}. $label", maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.weight(1f),
            )
          }
        }
        LiveMetricsBar(
          days = days,
          nights = nights,
          pax = draft.members.size.coerceAtLeast(draft.capacity),
          transitLabel = draft.transitMode.displayName,
          perPersonRateInr = budget.perPersonInr,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
      }
    },
    bottomBar = {
      Column {
        RiderDivider()
        Surface(color = MaterialTheme.colorScheme.surface) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            OutlinedButton(
              onClick = { if (currentStep > 0) currentStep-- else showDiscardDialog = true },
              shape = RoundedCornerShape(RiderRadii.pill),
            ) {
              Text(if (currentStep == 0) "Discard" else "Previous")
            }
            if (currentStep < 4) {
              Button(
                onClick = {
                  if (currentStep == 0 && (draft.origin.isBlank() || draft.destination.isBlank())) {
                    stepValidationError = "Please enter both an origin and destination city before continuing."
                  } else {
                    stepValidationError = null
                    currentStep++
                  }
                },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Text("Next: ${stepLabels[currentStep + 1]}")
              }
            } else {
              Button(
                onClick = {
                  scope.launch {
                    val saved = repository.saveTour(draft, deduplicate = true)
                    repository.clearWizardDraft()
                    onTourSaved(saved.id)
                  }
                },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save & Launch")
              }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    AnimatedContent(
      targetState = currentStep,
      transitionSpec = {
        fadeIn(tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo)) togetherWith
          fadeOut(tween(RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo))
      },
      label = "wizardStep",
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) { step ->
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(RiderSpacing.md),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
      ) {
        stepValidationError?.let { err ->
          item { RiderInlineError(err) }
        }
        savedDraftPrompt?.let { (savedStep, savedTour) ->
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Saved Local Draft Found", style = MaterialTheme.typography.titleSmall)
                  Text("${savedTour.title} (Step ${savedStep + 1})", style = MaterialTheme.typography.bodySmall)
                }
                Row {
                  TextButton(onClick = {
                    draft = savedTour
                    currentStep = savedStep.coerceIn(0, 4)
                    savedDraftPrompt = null
                  }) { Text("Resume") }
                  TextButton(onClick = {
                    scope.launch { repository.clearWizardDraft() }
                    savedDraftPrompt = null
                  }) { Text("Dismiss") }
                }
              }
            }
          }
        }
        when (step) {
        0 -> {
          item {
            Text("Step 0 — Tour Basics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = draft.origin,
                onValueChange = { draft = draft.copy(origin = it) },
                label = { Text("Origin City") },
                modifier = Modifier.weight(1f),
              )
              FilledTonalIconButton(
                onClick = {
                  val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                  if (hasFine) {
                    scope.launch { draft = draft.copy(origin = RidingLocationService.detectCurrentCity(context)) }
                  } else {
                    locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                  }
                },
              ) { Icon(Icons.Default.MyLocation, contentDescription = "GPS Auto-detect") }
            }
            val originMatches = TourPlanningEngine.searchCities(draft.origin)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(originMatches) { city ->
                AssistChip(onClick = { draft = draft.copy(origin = city.name) }, label = { Text(city.name) })
              }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = draft.destination,
              onValueChange = { draft = draft.copy(destination = it) },
              label = { Text("Destination City") },
              modifier = Modifier.fillMaxWidth(),
            )
            val destMatches = TourPlanningEngine.searchCities(draft.destination)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(destMatches) { city ->
                AssistChip(onClick = { draft = draft.copy(destination = city.name) }, label = { Text("${city.name} (${city.state})") })
              }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = draft.title,
              onValueChange = {
                hasManualTitleEdit = true
                draft = draft.copy(title = it)
              },
              label = { Text("Tour Title (Auto-suggested, editable)") },
              trailingIcon = {
                if (hasManualTitleEdit) {
                  IconButton(onClick = { hasManualTitleEdit = false }) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Re-enable AI title")
                  }
                }
              },
              modifier = Modifier.fillMaxWidth(),
            )
          }
          item {
            Text("Theme / Category (8)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRowChips(TourTheme.entries, draft.theme, { it.displayName }) {
              draft = draft.copy(theme = it)
            }
          }
          item {
            Text("Trip Style / Vibe (8)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            FlowRowChips(TripStyle.entries, draft.tripStyle, { it.displayName }) {
              draft = draft.copy(tripStyle = it)
            }
          }
        }

        1 -> {
          item {
            Text("Step 1 — Dates & Travellers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            OutlinedCard(onClick = { showDateRangeDialog = true }, modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Schedule Range", style = MaterialTheme.typography.labelSmall)
                  Text("${draft.startDateIso}  →  ${draft.endDateIso} (${days}D / ${nights}N)", fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Default.DateRange, contentDescription = "Pick Dates")
              }
            }
            Spacer(Modifier.height(8.dp))
            Text("Quick Duration Presets", style = MaterialTheme.typography.labelMedium)
            val presets = listOf("2D/1N" to 2, "3D/2N" to 3, "4D" to 4, "5D" to 5, "7D" to 7, "10D" to 10, "14D" to 14)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(presets) { (label, dCount) ->
                FilterChip(
                  selected = days == dCount,
                  onClick = {
                    val start = runCatching { LocalDate.parse(draft.startDateIso) }.getOrElse { LocalDate.now().plusDays(7) }
                    draft = draft.copy(endDateIso = start.plusDays((dCount - 1).toLong()).toString())
                  },
                  label = { Text(label) },
                )
              }
            }
          }
          item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StepperRow("Traveler Capacity (1–30)", draft.capacity, 1, 30) { cap ->
                  val suggestedRooms = ceil(cap / 2.0).toInt().coerceIn(1, 15)
                  draft = draft.copy(capacity = cap, roomCount = suggestedRooms)
                }
                StepperRow("Room Count (1–15, suggested 2/room)", draft.roomCount, 1, 15) { rooms ->
                  draft = draft.copy(roomCount = rooms)
                }
                val ratio = (draft.members.size.toFloat() / draft.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
                Text("Slot Availability: ${draft.members.size} / ${draft.capacity} joined", style = MaterialTheme.typography.labelSmall)
                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth().height(8.dp))
              }
            }
          }
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Companions & Trip Leader", fontWeight = FontWeight.Bold)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { contactPickerLauncher.launch(null) }) { Text("Contacts") }
                FilledTonalButton(onClick = { showAddMemberDialog = true }) { Text("+ Add") }
              }
            }
          }
          items(draft.members, key = { it.id }) { member ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(member.name, fontWeight = FontWeight.Bold)
                  Text("${member.phone.ifBlank { "No phone" }} • ${member.role.displayName}", style = MaterialTheme.typography.bodySmall)
                }
                Row {
                  TextButton(
                    onClick = {
                      val updated = draft.members.map {
                        it.copy(role = if (it.id == member.id) MemberRole.LEADER else MemberRole.MEMBER)
                      }
                      draft = draft.copy(members = updated)
                    },
                  ) { Text(if (member.role == MemberRole.LEADER) "Leader ✓" else "Make Leader") }
                  if (draft.members.size > 1) {
                    IconButton(onClick = { draft = draft.copy(members = draft.members.filterNot { it.id == member.id }) }) {
                      Icon(Icons.Default.Delete, contentDescription = "Remove")
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          val originMeta = TourPlanningEngine.findCity(draft.origin)
          val destMeta = TourPlanningEngine.findCity(draft.destination)
          val distKm = TourPlanningEngine.haversineKm(originMeta.lat, originMeta.lng, destMeta.lat, destMeta.lng)
          val etaMins = TourPlanningEngine.estimateTransitDurationMinutes(distKm, draft.transitMode, draft.bikePauseEveryKm, draft.bikeRestMinutes)

          item {
            Text("Step 2 — Transit & Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))) {
              Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                  Text("${originMeta.name} → ${destMeta.name}", fontWeight = FontWeight.Bold)
                  Text("Est. $distKm km • ${etaMins / 60}h ${etaMins % 60}m", style = MaterialTheme.typography.bodySmall)
                }
                BadgeChip(if (draft.isRoundTrip) "ROUND TRIP" else "ONE WAY", RiderTeal, Color.White)
              }
            }
          }
          item {
            Text("Primary Transit Mode (5)", fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(TransitMode.entries) { mode ->
                val (available, reason) = TourPlanningEngine.isTransitModeAvailable(mode, draft.origin, draft.destination)
                FilterChip(
                  selected = draft.transitMode == mode,
                  enabled = available,
                  onClick = {
                    val classes = TourPlanningEngine.travelClassesForMode(mode)
                    draft = draft.copy(transitMode = mode, travelClass = classes.first())
                  },
                  label = { Text(if (available) mode.displayName else "${mode.displayName} (N/A)") },
                )
              }
            }
            val (_, disabledReason) = TourPlanningEngine.isTransitModeAvailable(TransitMode.FLIGHT, draft.origin, draft.destination)
            if (disabledReason != null) {
              Text("Note: $disabledReason", style = MaterialTheme.typography.labelSmall, color = RiderAmber)
            }
            Spacer(Modifier.height(8.dp))
            Text("Travel Class", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(TourPlanningEngine.travelClassesForMode(draft.transitMode)) { cls ->
                FilterChip(selected = draft.travelClass == cls, onClick = { draft = draft.copy(travelClass = cls) }, label = { Text(cls) })
              }
            }
          }
          item {
            OutlinedTextField(
              value = draft.boardingPoint,
              onValueChange = { draft = draft.copy(boardingPoint = it) },
              label = { Text("Boarding Station / Airport / Meet Point") },
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = viaStopInput,
                onValueChange = { viaStopInput = it },
                label = { Text("Add Intermediate Via Stop") },
                modifier = Modifier.weight(1f),
              )
              Button(
                onClick = {
                  if (viaStopInput.isNotBlank()) {
                    draft = draft.copy(viaStops = draft.viaStops + viaStopInput.trim())
                    viaStopInput = ""
                  }
                },
              ) { Text("Add") }
            }
            if (draft.viaStops.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(draft.viaStops) { stop ->
                  InputChip(
                    selected = true,
                    onClick = { draft = draft.copy(viaStops = draft.viaStops - stop) },
                    label = { Text("$stop ✕") },
                  )
                }
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Round Trip")
              Switch(checked = draft.isRoundTrip, onCheckedChange = { draft = draft.copy(isRoundTrip = it) })
            }
            Text("Local Commute Preference", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(LocalCommuteType.entries) { lc ->
                FilterChip(selected = draft.localCommute == lc, onClick = { draft = draft.copy(localCommute = lc) }, label = { Text(lc.displayName) })
              }
            }
          }
          if (draft.transitMode == TransitMode.BIKE) {
            item {
              Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Bike Ride Specifics", fontWeight = FontWeight.Bold)
                  Text("Pause Frequency (km)", style = MaterialTheme.typography.labelMedium)
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50, 80, 100, 150).forEach { km ->
                      FilterChip(selected = draft.bikePauseEveryKm == km, onClick = { draft = draft.copy(bikePauseEveryKm = km) }, label = { Text("$km km") })
                    }
                  }
                  Text("Rest Duration (min)", style = MaterialTheme.typography.labelMedium)
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 20, 30, 45).forEach { min ->
                      FilterChip(selected = draft.bikeRestMinutes == min, onClick = { draft = draft.copy(bikeRestMinutes = min) }, label = { Text("$min min") })
                    }
                  }
                  StepperRow("Motorcycles", draft.motorcycleCount, 1, 15) { count ->
                    val current = draft.bikeAssignments.toMutableList()
                    while (current.size < count) {
                      current.add(BikeAssignment(UUID.randomUUID().toString(), "MH12XX000${current.size + 1}", "Adventure Bike", draft.members.firstOrNull()?.id ?: "", null))
                    }
                    while (current.size > count) {
                      current.removeAt(current.lastIndex)
                    }
                    draft = draft.copy(motorcycleCount = count, bikeAssignments = current)
                  }
                  draft.bikeAssignments.forEachIndexed { idx, bike ->
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Bike #${idx + 1}", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                          value = bike.registrationNumber,
                          onValueChange = { reg ->
                            draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(registrationNumber = reg) else it })
                          },
                          label = { Text("Registration No.") },
                          modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                          value = bike.makeModel,
                          onValueChange = { model ->
                            draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(makeModel = model) else it })
                          },
                          label = { Text("Make / Model") },
                          modifier = Modifier.fillMaxWidth(),
                        )
                        val riderName = draft.members.firstOrNull { it.id == bike.riderMemberId }?.name ?: "Tap to cycle Rider"
                        val pillionName = draft.members.firstOrNull { it.id == bike.pillionMemberId }?.name ?: "None"
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                          AssistChip(
                            onClick = {
                              if (draft.members.isNotEmpty()) {
                                val nextIdx = (draft.members.indexOfFirst { it.id == bike.riderMemberId } + 1) % draft.members.size
                                draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(riderMemberId = draft.members[nextIdx].id) else it })
                              }
                            },
                            label = { Text("Rider: $riderName") },
                          )
                          AssistChip(
                            onClick = {
                              val options = listOf<String?>(null) + draft.members.map { it.id }
                              val nextIdx = (options.indexOf(bike.pillionMemberId) + 1) % options.size
                              draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(pillionMemberId = options[nextIdx]) else it })
                            },
                            label = { Text("Pillion: $pillionName") },
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }

        3 -> {
          item {
            Text("Step 3 — Stays & Dining", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Lodging Category", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(LodgingCategory.entries) { cat ->
                FilterChip(
                  selected = draft.lodgingCategory == cat,
                  onClick = { draft = draft.copy(lodgingCategory = cat, nightlyRateInr = cat.defaultNightlyRateInr) },
                  label = { Text("${cat.displayName} (${formatInr(cat.defaultNightlyRateInr)})") },
                )
              }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = draft.preferredHotelName,
              onValueChange = { draft = draft.copy(preferredHotelName = it) },
              label = { Text("Preferred Hotel / Stay Name") },
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text("Booking Status", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(BookingStatus.NOT_BOOKED, BookingStatus.ALREADY_BOOKED, BookingStatus.RESERVED).forEach { bs ->
                FilterChip(selected = draft.lodgingBookingStatus == bs, onClick = { draft = draft.copy(lodgingBookingStatus = bs) }, label = { Text(bs.displayName) })
              }
            }
            Text("Room Type", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(RoomType.entries) { rt ->
                FilterChip(selected = draft.roomType == rt, onClick = { draft = draft.copy(roomType = rt) }, label = { Text(rt.displayName) })
              }
            }
            StepperRow("Rooms", draft.roomCount, 1, 15) { draft = draft.copy(roomCount = it) }
            Text("Hotel Meal Plan", fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(MealPlan.entries) { mp ->
                FilterChip(selected = draft.mealPlan == mp, onClick = { draft = draft.copy(mealPlan = mp) }, label = { Text(mp.displayName) })
              }
            }
            OutlinedTextField(
              value = draft.nightlyRateInr.toString(),
              onValueChange = { v -> draft = draft.copy(nightlyRateInr = v.toIntOrNull() ?: draft.nightlyRateInr) },
              label = { Text("Nightly Rate (₹)") },
              modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(1500, 2800, 4500, 8000).forEach { p ->
                AssistChip(onClick = { draft = draft.copy(nightlyRateInr = p) }, label = { Text(formatInr(p)) })
              }
            }
          }

          item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text("Dining & Meals", fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(DietaryPreference.entries) { dp ->
                FilterChip(selected = draft.dietaryPreference == dp, onClick = { draft = draft.copy(dietaryPreference = dp) }, label = { Text(dp.displayName) })
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(DiningStyle.entries) { ds ->
                FilterChip(
                  selected = draft.diningStyle == ds,
                  onClick = { draft = draft.copy(diningStyle = ds, dailyMealBudgetPerPersonInr = ds.defaultMealDayBudgetInr) },
                  label = { Text(ds.displayName) },
                )
              }
            }
            Text("Per-Person Daily Meal Budget: ${formatInr(draft.dailyMealBudgetPerPersonInr)}", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(550, 900, 1200, 2000).forEach { b ->
                AssistChip(onClick = { draft = draft.copy(dailyMealBudgetPerPersonInr = b) }, label = { Text(formatInr(b)) })
              }
            }
            Spacer(Modifier.height(6.dp))
            // 4 Meal Cards honoring hotel meal plan coverage
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              MealCoverageCard("Breakfast", draft.mealPlan.coversBreakfast, Modifier.weight(1f))
              MealCoverageCard("Lunch", draft.mealPlan.coversLunch, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              MealCoverageCard("Tea & Snacks", false, Modifier.weight(1f))
              MealCoverageCard("Dinner", draft.mealPlan.coversDinner, Modifier.weight(1f))
            }
          }
        }

        4 -> {
          item {
            Text("Step 4 — AI Plan & Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Planning Engine", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  items(listOf("Gemini 2.5 Flash", "Gemini 2.5 Pro", "Gemini Flash Lite")) { model ->
                    FilterChip(selected = draft.aiModelName == model, onClick = { draft = draft.copy(aiModelName = model) }, label = { Text(model) })
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text("Backup-Model Fallback Toggle")
                  Switch(checked = draft.backupModelFallback, onCheckedChange = { draft = draft.copy(backupModelFallback = it) })
                }
                if (isGeneratingPlan) {
                  LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                  Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Synthesizing route, stays & spots with ${draft.aiModelName}...")
                    TextButton(onClick = { aiJob?.cancel(); isGeneratingPlan = false }) { Text("Cancel") }
                  }
                } else {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = {
                        isGeneratingPlan = true
                        aiJob = scope.launch {
                          delay(900L)
                          draft = TourPlanningEngine.generateOrRefinePlan(draft, useAiEnrichment = true)
                          isGeneratingPlan = false
                        }
                      },
                      modifier = Modifier.weight(1f),
                    ) { Text("Generate AI Plan") }
                    OutlinedButton(
                      onClick = {
                        draft = TourPlanningEngine.generateOrRefinePlan(draft, useAiEnrichment = false)
                      },
                      modifier = Modifier.weight(1f),
                    ) { Text("Skip AI (Manual)") }
                  }
                }
                OutlinedButton(
                  onClick = { showRefinementSheet = true },
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Icon(Icons.Default.AutoFixHigh, null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("AI Prompt Refinement Sheet")
                }
              }
            }
          }

          item {
            val subTabs = listOf("Overview", "Travel", "Hotels", "Meals", "Spots", "Itinerary", "Tips")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(subTabs.indices.toList()) { idx ->
                FilterChip(selected = reviewSubTab == idx, onClick = { reviewSubTab = idx }, label = { Text(subTabs[idx]) })
              }
            }
          }

          when (reviewSubTab) {
            0 -> item {
              Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Overview Narrative", fontWeight = FontWeight.Bold)
                  Text(draft.overviewNarrative)
                  Text("Cost Breakdown", fontWeight = FontWeight.Bold)
                  Text("Lodging: ${formatInr(budget.lodgingInr)} (${budget.lodgingPct}%) • Food: ${formatInr(budget.foodInr)} (${budget.foodPct}%)")
                  Text("Travel: ${formatInr(budget.travelInr)} (${budget.travelPct}%) • Other: ${formatInr(budget.otherInr)} (${budget.otherPct}%)")
                  LinearProgressIndicator(progress = { (budget.lodgingPct / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                }
              }
            }

            1 -> {
              items(draft.travelLegs, key = { it.id }) { leg ->
                ReviewEditableItemCard(
                  title = "${leg.from} → ${leg.to} (${leg.mode.displayName})",
                  subtitle = "${leg.distanceKm} km • ${leg.travelClass}",
                  priceInr = leg.fareInr,
                  included = leg.isIncluded,
                  onToggleInclude = { inc ->
                    draft = draft.copy(travelLegs = draft.travelLegs.map { if (it.id == leg.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                  },
                  onPriceChange = { newPrice ->
                    draft = draft.copy(travelLegs = draft.travelLegs.map { if (it.id == leg.id) it.copy(fareInr = newPrice, isUserModified = true) else it })
                  },
                  onDelete = { draft = draft.copy(travelLegs = draft.travelLegs.filterNot { it.id == leg.id }) },
                )
              }
              item {
                OutlinedButton(
                  onClick = {
                    val custom = TravelLeg(UUID.randomUUID().toString(), draft.origin, draft.destination, draft.transitMode, draft.travelClass, 50, 60, 500, isUserModified = true)
                    draft = draft.copy(travelLegs = draft.travelLegs + custom)
                  },
                ) { Text("+ Add Custom Travel Leg") }
              }
            }

            2 -> {
              items(draft.hotels, key = { it.id }) { hotel ->
                ReviewEditableItemCard(
                  title = hotel.hotelName,
                  subtitle = "${hotel.nights}N x ${hotel.roomCount} rooms • ${hotel.mealPlan.code}",
                  priceInr = hotel.nightlyRateInr,
                  included = hotel.isIncluded,
                  onToggleInclude = { inc ->
                    draft = draft.copy(hotels = draft.hotels.map { if (it.id == hotel.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                  },
                  onPriceChange = { rate ->
                    draft = draft.copy(hotels = draft.hotels.map { if (it.id == hotel.id) it.copy(nightlyRateInr = rate, isUserModified = true) else it })
                  },
                  onDelete = { draft = draft.copy(hotels = draft.hotels.filterNot { it.id == hotel.id }) },
                )
              }
              item {
                OutlinedButton(
                  onClick = {
                    val custom = HotelStay(UUID.randomUUID().toString(), "Custom Stay (${draft.destination})", draft.lodgingCategory, draft.roomType, draft.roomCount, 1, draft.nightlyRateInr, draft.mealPlan, draft.destination, draft.destinationLat, draft.destinationLng, isUserModified = true)
                    draft = draft.copy(hotels = draft.hotels + custom)
                  },
                ) { Text("+ Add Custom Stay") }
              }
            }

            3 -> {
              items(draft.meals, key = { it.id }) { meal ->
                ReviewEditableItemCard(
                  title = "Day ${meal.dayNumber} • ${meal.slot.displayName}",
                  subtitle = meal.venueOrNotes,
                  priceInr = meal.costInr,
                  included = meal.isIncluded,
                  onToggleInclude = { inc ->
                    draft = draft.copy(meals = draft.meals.map { if (it.id == meal.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                  },
                  onPriceChange = { cost ->
                    draft = draft.copy(meals = draft.meals.map { if (it.id == meal.id) it.copy(costInr = cost, isUserModified = true) else it })
                  },
                  onDelete = { draft = draft.copy(meals = draft.meals.filterNot { it.id == meal.id }) },
                )
              }
            }

            4 -> {
              items(draft.spots, key = { it.id }) { spot ->
                ReviewEditableItemCard(
                  title = "${spot.name} (Day ${spot.assignedDay})",
                  subtitle = "★${spot.rating} • ${spot.description}",
                  priceInr = spot.ticketPriceInr,
                  included = spot.isIncluded,
                  onToggleInclude = { inc ->
                    draft = draft.copy(spots = draft.spots.map { if (it.id == spot.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                  },
                  onPriceChange = { ticket ->
                    draft = draft.copy(spots = draft.spots.map { if (it.id == spot.id) it.copy(ticketPriceInr = ticket, isUserModified = true) else it })
                  },
                  onDelete = { draft = draft.copy(spots = draft.spots.filterNot { it.id == spot.id }) },
                )
              }
              item {
                OutlinedButton(
                  onClick = {
                    val custom = SightseeingSpot(UUID.randomUUID().toString(), "Custom Scenic Point", "Added manually", 4.5, 0, 1, draft.destinationLat, draft.destinationLng, isUserModified = true)
                    draft = draft.copy(spots = draft.spots + custom)
                  },
                ) { Text("+ Add Custom Spot") }
              }
            }

            5 -> {
              items(draft.itinerary, key = { it.id }) { act ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Checkbox(
                      checked = act.isIncluded,
                      onCheckedChange = { inc ->
                        draft = draft.copy(itinerary = draft.itinerary.map { if (it.id == act.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                      },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Day ${act.dayNumber} • ${act.timeSlot} — ${act.title}", fontWeight = FontWeight.SemiBold)
                      Text(act.category.displayName, style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { draft = draft.copy(itinerary = draft.itinerary.filterNot { it.id == act.id }) }) {
                      Icon(Icons.Default.Delete, null)
                    }
                  }
                }
              }
              item {
                OutlinedButton(
                  onClick = {
                    val custom = ItineraryActivity(UUID.randomUUID().toString(), 1, "05:00 PM", "Custom Group Meetup", ActivityCategory.REST, isUserModified = true)
                    draft = draft.copy(itinerary = draft.itinerary + custom)
                  },
                ) { Text("+ Add Custom Activity") }
              }
            }

            6 -> {
              items(draft.tips) { tip ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                  Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("• $tip", modifier = Modifier.weight(1f))
                    IconButton(onClick = { draft = draft.copy(tips = draft.tips - tip) }) {
                      Icon(Icons.Default.Delete, null)
                    }
                  }
                }
              }
              item {
                OutlinedButton(
                  onClick = { draft = draft.copy(tips = draft.tips + "Keep emergency cash & offline maps downloaded.") },
                ) { Text("+ Add Custom Tip") }
              }
            }
          }
        }
      }
    }
    }
  }

  // Auto-save draft locally in Room (700ms debounce)
  LaunchedEffect(draft, currentStep) {
    delay(700L)
    repository.saveWizardDraft(currentStep, draft)
  }

  if (showDiscardDialog) {
    AlertDialog(
      onDismissRequest = { showDiscardDialog = false },
      title = { Text("Discard Tour Draft?") },
      text = { Text("Unsaved changes in this 5-step wizard will be removed from local draft storage.") },
      confirmButton = {
        Button(onClick = {
          scope.launch { repository.clearWizardDraft() }
          showDiscardDialog = false
          onCancel()
        }) { Text("Discard") }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing") }
      },
    )
  }

  if (showDateRangeDialog) {
    val dateRangeState = rememberDateRangePickerState()
    DatePickerDialog(
      onDismissRequest = { showDateRangeDialog = false },
      confirmButton = {
        TextButton(
          onClick = {
            val s = dateRangeState.selectedStartDateMillis
            val e = dateRangeState.selectedEndDateMillis ?: s
            if (s != null && e != null) {
              val sDate = Instant.ofEpochMilli(s).atZone(ZoneId.systemDefault()).toLocalDate()
              val eDate = Instant.ofEpochMilli(e).atZone(ZoneId.systemDefault()).toLocalDate()
              draft = draft.copy(startDateIso = sDate.toString(), endDateIso = eDate.toString())
            }
            showDateRangeDialog = false
          },
        ) { Text("Apply") }
      },
      dismissButton = { TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") } },
    ) {
      DateRangePicker(state = dateRangeState, modifier = Modifier.height(420.dp))
    }
  }

  if (showAddMemberDialog) {
    var mName by remember { mutableStateOf("") }
    var mPhone by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddMemberDialog = false },
      title = { Text("Add Companion") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("Member Name") })
          OutlinedTextField(value = mPhone, onValueChange = { mPhone = it }, label = { Text("Phone Number") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (mName.isNotBlank()) {
              val m = TourMember("m_${UUID.randomUUID().toString().take(6)}", mName.trim(), mPhone.trim(), MemberRole.MEMBER, liveLinkToken = "trk_${UUID.randomUUID().toString().take(5)}")
              draft = draft.copy(members = draft.members + m)
              showAddMemberDialog = false
            }
          },
        ) { Text("Add") }
      },
      dismissButton = { TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel") } },
    )
  }

  if (showRefinementSheet) {
    var customPrompt by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showRefinementSheet = false }) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AI Prompt Refinement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("Quick chips or custom prompt — preserves your manually edited items.", style = MaterialTheme.typography.bodySmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf("Lower Budget", "More Adventure", "Relaxed Pace", "Hidden Spots", "Luxury Upgrade")) { chip ->
            AssistChip(onClick = { customPrompt = chip }, label = { Text(chip) })
          }
        }
        OutlinedTextField(value = customPrompt, onValueChange = { customPrompt = it }, label = { Text("Custom Refinement Prompt") }, modifier = Modifier.fillMaxWidth())
        Button(
          onClick = {
            draft = TourPlanningEngine.generateOrRefinePlan(draft, useAiEnrichment = true, refinePrompt = customPrompt)
            showRefinementSheet = false
          },
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Apply Refinement") }
      }
    }
  }
}

@Composable
private fun <T> FlowRowChips(
  items: List<T>,
  selected: T,
  labelOf: (T) -> String,
  onSelect: (T) -> Unit,
) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    items(items) { item ->
      FilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(labelOf(item)) })
    }
  }
}

@Composable
private fun StepperRow(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalIconButton(onClick = { if (value > min) onChange(value - 1) }) { Text("-") }
      Text("$value", fontWeight = FontWeight.Bold)
      FilledTonalIconButton(onClick = { if (value < max) onChange(value + 1) }) { Text("+") }
    }
  }
}

@Composable
private fun MealCoverageCard(title: String, coveredByStay: Boolean, modifier: Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = if (coveredByStay) RiderEmerald.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(title, fontWeight = FontWeight.Bold)
      Text(
        if (coveredByStay) "Covered by Hotel Plan" else "Separate Meal Budget",
        style = MaterialTheme.typography.labelSmall,
        color = if (coveredByStay) RiderEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun ReviewEditableItemCard(
  title: String,
  subtitle: String,
  priceInr: Int,
  included: Boolean,
  onToggleInclude: (Boolean) -> Unit,
  onPriceChange: (Int) -> Unit,
  onDelete: () -> Unit,
) {
  var priceText by remember(priceInr) { mutableStateOf(priceInr.toString()) }
  OutlinedCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Checkbox(checked = included, onCheckedChange = onToggleInclude)
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      OutlinedTextField(
        value = priceText,
        onValueChange = {
          priceText = it
          it.toIntOrNull()?.let(onPriceChange)
        },
        label = { Text("₹") },
        modifier = Modifier.width(88.dp),
        singleLine = true,
      )
      IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
    }
  }
}
