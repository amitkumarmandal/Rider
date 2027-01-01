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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.domain.TourPlanningEngine.computeBudgetSummary
import com.rider.app.core.domain.TourPlanningEngine.computeDaysNights
import com.rider.app.core.model.*
import com.rider.app.core.platform.PlaceSuggestion
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.LiveMetricsBar
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.ChampagnePearlCanvas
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
  val activeGroup by repository.activeGroup.collectAsState()
  val allUsers by repository.users.collectAsState()
  val aiConfig by repository.aiConfig.collectAsState()
  val scope = rememberCoroutineScope()

  val groupMembersList = remember(allUsers, activeGroup) {
    val g = activeGroup
    val base = if (g != null) {
      val ids = (g.memberIds + g.allAdminIds()).toSet()
      allUsers.filter { it.id in ids }
    } else {
      allUsers
    }
    base.filter { it.status == RegistrationStatus.APPROVED }
  }

  val defaultStart = prefillStartIso ?: LocalDate.now().plusDays(10).toString()
  val defaultEnd = prefillEndIso ?: LocalDate.now().plusDays(12).toString()
  val initialOrigin = prefillOrigin ?: (currentUser?.homeCity?.takeIf { it.isNotBlank() } ?: activeGroup?.defaultLocation.orEmpty())
  val initialDest = prefillDestination.orEmpty()

  var currentStep by remember { mutableIntStateOf(0) }
  var hasManualTitleEdit by remember { mutableStateOf(false) }
  var showDiscardDialog by remember { mutableStateOf(false) }
  var showDateRangeDialog by remember { mutableStateOf(false) }
  var showRefinementSheet by remember { mutableStateOf(false) }
  var isGeneratingPlan by remember { mutableStateOf(false) }
  var isSavingTour by remember { mutableStateOf(false) }
  var isDetectingGps by remember { mutableStateOf(false) }
  var aiStatusMessage by remember { mutableStateOf<String?>(null) }
  var lastPlannedSignature by remember { mutableStateOf("") }
  var routeSourceLabel by remember { mutableStateOf("Ready for route lookup") }
  var trafficDelayMins by remember { mutableIntStateOf(0) }
  var originSuggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
  var destSuggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
  var viaSuggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
  var hotelSuggestions by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
  var isSearchingOrigin by remember { mutableStateOf(false) }
  var isSearchingDest by remember { mutableStateOf(false) }
  var isSearchingVia by remember { mutableStateOf(false) }
  var isSearchingHotel by remember { mutableStateOf(false) }
  var suppressOriginSearch by remember { mutableStateOf(initialOrigin.isNotBlank()) }
  var suppressDestSearch by remember { mutableStateOf(initialDest.isNotBlank()) }
  var suppressViaSearch by remember { mutableStateOf(false) }
  var suppressHotelSearch by remember { mutableStateOf(false) }
  var aiJob by remember { mutableStateOf<Job?>(null) }
  var viaStopInput by remember { mutableStateOf("") }
  var reviewSubTab by remember { mutableIntStateOf(0) }
  var showAddMemberDialog by remember { mutableStateOf(false) }
  var showAddSpotDialog by remember { mutableStateOf(false) }
  var stepValidationError by remember { mutableStateOf<String?>(null) }
  var savedDraftPrompt by remember { mutableStateOf<Pair<Int, Tour>?>(null) }

  var draft by remember {
    val seedMember = currentUser?.let {
      TourMember(it.id, it.name, it.phone, MemberRole.LEADER, 0, "trk_${it.id}", dlNumber = it.dlNumber, dlExpiryIso = it.dlExpiryIso)
    }
    val initialBikes = if (currentUser != null) {
      listOf(
        BikeAssignment(
          id = "b_${UUID.randomUUID().toString().take(6)}",
          registrationNumber = currentUser!!.defaultBikeReg,
          makeModel = currentUser!!.defaultBikeModel,
          riderMemberId = currentUser!!.id,
          pillionMemberId = null,
        ),
      )
    } else emptyList()

    mutableStateOf(
      Tour(
        id = "tour_${UUID.randomUUID().toString().take(8)}",
        title = if (initialDest.isNotBlank()) TourPlanningEngine.suggestInstantTitle(initialDest, TourTheme.ADVENTURE, TripStyle.ADVENTURE_RIDE) else "",
        origin = initialOrigin,
        destination = initialDest,
        startDateIso = defaultStart,
        endDateIso = defaultEnd,
        capacity = (groupMembersList.size.coerceAtLeast(2)).coerceAtMost(12),
        roomCount = 1,
        members = listOfNotNull(seedMember),
        motorcycleCount = initialBikes.size.coerceAtLeast(1),
        bikeAssignments = initialBikes,
      ),
    )
  }

  LaunchedEffect(Unit) {
    if (prefillDestination == null && prefillStartIso == null) {
      savedDraftPrompt = repository.loadWizardDraft()
    }
    repository.loadMealPreferences()?.let { (diet, style) ->
      draft = draft.copy(
        dietaryPreference = diet,
        diningStyle = style,
        dailyMealBudgetPerPersonInr = style.defaultMealDayBudgetInr,
      )
    }
    if (draft.origin.isNotBlank() && draft.originLat == 0.0 && draft.originLng == 0.0) {
      repository.geocodeTourPlace(draft.origin)?.let { (lat, lng) ->
        draft = draft.copy(originLat = lat, originLng = lng)
      }
    }
  }

  // Keep instant default title synced with real destination until user or AI edits title
  LaunchedEffect(draft.destination, draft.theme, draft.tripStyle) {
    if (!hasManualTitleEdit && draft.destination.isNotBlank()) {
      val instant = TourPlanningEngine.suggestInstantTitle(draft.destination, draft.theme, draft.tripStyle)
      draft = draft.copy(title = instant)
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
      isDetectingGps = true
      scope.launch {
        val detected = repository.detectCurrentOriginPlace(context)
        isDetectingGps = false
        if (detected != null) {
          suppressOriginSearch = true
          originSuggestions = emptyList()
          draft = draft.copy(origin = detected.title, originLat = detected.lat, originLng = detected.lng)
        } else {
          stepValidationError = "Unable to get GPS fix. Type your origin city to search."
        }
      }
    }
  }

  BackHandler { showDiscardDialog = true }

  val (days, nights) = computeDaysNights(draft.startDateIso, draft.endDateIso)
  val budget = computeBudgetSummary(draft)
  val stepLabels = listOf("Basics", "Dates", "Transit", "Stays", "Plan")

  LaunchedEffect(draft.origin) {
    if (suppressOriginSearch) {
      suppressOriginSearch = false
      originSuggestions = emptyList()
      isSearchingOrigin = false
      return@LaunchedEffect
    }
    if (draft.origin.trim().length < 2) {
      originSuggestions = emptyList()
      isSearchingOrigin = false
      return@LaunchedEffect
    }
    isSearchingOrigin = true
    delay(320L)
    originSuggestions = repository.searchPlacesRemote(draft.origin)
    isSearchingOrigin = false
  }

  LaunchedEffect(draft.destination) {
    if (suppressDestSearch) {
      suppressDestSearch = false
      destSuggestions = emptyList()
      isSearchingDest = false
      return@LaunchedEffect
    }
    if (draft.destination.trim().length < 2) {
      destSuggestions = emptyList()
      isSearchingDest = false
      return@LaunchedEffect
    }
    isSearchingDest = true
    delay(320L)
    destSuggestions = repository.searchPlacesRemote(draft.destination)
    isSearchingDest = false
  }

  LaunchedEffect(viaStopInput) {
    if (suppressViaSearch) {
      suppressViaSearch = false
      viaSuggestions = emptyList()
      isSearchingVia = false
      return@LaunchedEffect
    }
    if (viaStopInput.trim().length < 2) {
      viaSuggestions = emptyList()
      isSearchingVia = false
      return@LaunchedEffect
    }
    isSearchingVia = true
    delay(320L)
    viaSuggestions = repository.searchPlacesRemote(viaStopInput)
    isSearchingVia = false
  }

  LaunchedEffect(draft.preferredHotelName, draft.destinationLat, draft.destinationLng, currentStep) {
    if (currentStep != 3) return@LaunchedEffect
    if (suppressHotelSearch) {
      suppressHotelSearch = false
      hotelSuggestions = emptyList()
      isSearchingHotel = false
      return@LaunchedEffect
    }
    val q = draft.preferredHotelName.trim()
    if (q.length < 2 && draft.destination.isBlank()) {
      hotelSuggestions = emptyList()
      isSearchingHotel = false
      return@LaunchedEffect
    }
    isSearchingHotel = true
    delay(350L)
    val dCoords = if (draft.destinationLat != 0.0 || draft.destinationLng != 0.0) {
      draft.destinationLat to draft.destinationLng
    } else {
      repository.geocodeTourPlace(draft.destination) ?: (0.0 to 0.0)
    }
    hotelSuggestions = repository.searchStaysOrSpotsNear(
      query = q.ifBlank { "${draft.destination} ${draft.lodgingCategory.displayName}" },
      nearLat = dCoords.first,
      nearLng = dCoords.second,
      isHotel = true,
    )
    isSearchingHotel = false
  }

  LaunchedEffect(currentStep, draft.origin, draft.destination, draft.viaStops, draft.transitMode) {
    if (currentStep >= 2 && draft.origin.isNotBlank() && draft.destination.isNotBlank()) {
      val originCoords = if (draft.originLat != 0.0 || draft.originLng != 0.0) {
        draft.originLat to draft.originLng
      } else {
        repository.geocodeTourPlace(draft.origin)
      }
      val destCoords = if (draft.destinationLat != 0.0 || draft.destinationLng != 0.0) {
        draft.destinationLat to draft.destinationLng
      } else {
        repository.geocodeTourPlace(draft.destination)
      }
      if (originCoords != null && destCoords != null) {
        val stopPoints = draft.viaStops.mapNotNull { stopName -> repository.geocodeTourPlace(stopName) }
        val waypoints = listOf(originCoords) + stopPoints + listOf(destCoords)
        val route = repository.calculateTourRoute(waypoints, draft.transitMode)
        routeSourceLabel = route.source
        trafficDelayMins = route.trafficDelayMinutes
        draft = draft.copy(
          originLat = originCoords.first,
          originLng = originCoords.second,
          destinationLat = destCoords.first,
          destinationLng = destCoords.second,
          distanceKm = route.distanceKm,
          estimatedTransitMinutes = route.durationMinutes,
        )
      }
    }
  }

  val stepPlanSignature = "${draft.origin.trim()}|${draft.destination.trim()}|${draft.startDateIso}|${draft.endDateIso}|${draft.transitMode}|${draft.lodgingCategory}|${draft.diningStyle}"
  LaunchedEffect(currentStep, stepPlanSignature) {
    if (currentStep == 4 &&
      draft.origin.isNotBlank() &&
      draft.destination.isNotBlank() &&
      !isGeneratingPlan &&
      (draft.spots.isEmpty() || draft.itinerary.isEmpty() || lastPlannedSignature != stepPlanSignature)
    ) {
      isGeneratingPlan = true
      val (generated, info) = repository.generateTourPlanWithAi(draft, null)
      draft = generated
      aiStatusMessage = info
      lastPlannedSignature = stepPlanSignature
      isGeneratingPlan = false
    }
  }

  suspend fun saveWizardTour() {
    if (isSavingTour) return
    isSavingTour = true
    val resolvedOrigin = if (draft.originLat == 0.0 && draft.originLng == 0.0) {
      repository.geocodeTourPlace(draft.origin)
    } else null
    val resolvedDest = if (draft.destinationLat == 0.0 && draft.destinationLng == 0.0) {
      repository.geocodeTourPlace(draft.destination)
    } else null
    val resolvedSpots = draft.spots.map { sp ->
      if (sp.lat == 0.0 && sp.lng == 0.0) {
        val pt = repository.geocodeTourPlace("${sp.name}, ${draft.destination}")
        if (pt != null) sp.copy(lat = pt.first, lng = pt.second) else sp
      } else sp
    }
    val finalTour = draft.copy(
      originLat = resolvedOrigin?.first ?: draft.originLat,
      originLng = resolvedOrigin?.second ?: draft.originLng,
      destinationLat = resolvedDest?.first ?: draft.destinationLat,
      destinationLng = resolvedDest?.second ?: draft.destinationLng,
      spots = resolvedSpots,
    )
    val saved = repository.saveTour(finalTour, deduplicate = true)
    repository.clearWizardDraft()
    isSavingTour = false
    onTourSaved(saved.id)
  }

  Box(modifier = Modifier.fillMaxSize()) {
    ChampagnePearlCanvas()
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        Column(modifier = Modifier.background(Color.White.copy(alpha = 0.88f))) {
          // Pearl-White & Champagne-Gold Header
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .padding(horizontal = RiderSpacing.md, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Surface(
                onClick = { showDiscardDialog = true },
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                shadowElevation = 3.dp,
                modifier = Modifier.size(38.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.Close, contentDescription = "Discard", tint = ChampagneGlassTokens.HeadingDark, modifier = Modifier.size(18.dp))
                }
              }
              Column {
                Text(
                  text = "Create Tour • Step ${currentStep + 1}/5",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = ChampagneGlassTokens.HeadingDark,
                )
                Text(
                  text = draft.title.ifBlank { "${draft.origin} → ${draft.destination}" },
                  style = MaterialTheme.typography.labelSmall,
                  color = ChampagneGlassTokens.BronzeGold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            if (currentStep == 4) {
              Button(
                enabled = !isSavingTour,
                onClick = { scope.launch { saveWizardTour() } },
                colors = ButtonDefaults.buttonColors(
                  containerColor = ChampagneGlassTokens.GoldButtonEnd,
                  contentColor = Color(0xFF0F172A),
                ),
                shape = RoundedCornerShape(RiderRadii.pill),
              ) { Text(if (isSavingTour) "Saving..." else "Save Tour", fontWeight = FontWeight.Bold) }
            }
          }
          // Angled Chevron Breadcrumb Tab Bar
          RiderWizardChevronBar(
            activeStep = currentStep,
            stepLabels = stepLabels,
            onStepSelected = { currentStep = it },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
          LiveMetricsBar(
            days = days,
            nights = nights,
            pax = draft.members.size.coerceAtLeast(draft.capacity),
            transitLabel = draft.transitMode.displayName,
            perPersonRateInr = budget.perPersonInr,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
          HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
        }
      },
      bottomBar = {
        Surface(color = Color.White.copy(alpha = 0.90f)) {
          Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              OutlinedButton(
                onClick = { if (currentStep > 0) currentStep-- else showDiscardDialog = true },
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Text(if (currentStep == 0) "Discard" else "Previous", color = ChampagneGlassTokens.HeadingDark)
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
                  colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGlassTokens.GoldButtonEnd,
                    contentColor = Color(0xFF0F172A),
                  ),
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) {
                  Text("Next: ${stepLabels[currentStep + 1]}", fontWeight = FontWeight.Bold)
                }
              } else {
                Button(
                  enabled = !isSavingTour,
                  onClick = { scope.launch { saveWizardTour() } },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGlassTokens.GoldButtonEnd,
                    contentColor = Color(0xFF0F172A),
                  ),
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) {
                  Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(if (isSavingTour) "Saving..." else "Save & Launch", fontWeight = FontWeight.Bold)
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
            Card(
              shape = RoundedCornerShape(16.dp),
              colors = wizardCardColors(0.92f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Saved Local Draft Found", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text("${savedTour.title} (Step ${savedStep + 1})", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                }
                Row {
                  TextButton(onClick = {
                    draft = savedTour
                    currentStep = savedStep.coerceIn(0, 4)
                    savedDraftPrompt = null
                  }) { Text("Resume", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold) }
                  TextButton(onClick = {
                    scope.launch { repository.clearWizardDraft() }
                    savedDraftPrompt = null
                  }) { Text("Dismiss", color = ChampagneGlassTokens.MutedSlate) }
                }
              }
            }
          }
        }
        when (step) {
        0 -> {
          item {
            Text("Step 0 — Tour Basics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(8.dp))
            PlaceAutocompleteField(
              value = draft.origin,
              onValueChange = {
                suppressOriginSearch = false
                draft = draft.copy(origin = it, originLat = 0.0, originLng = 0.0, distanceKm = 0, estimatedTransitMinutes = 0)
              },
              label = "Origin City (TomTom / GPS)",
              suggestions = originSuggestions,
              isSearching = isSearchingOrigin,
              onSelectSuggestion = { s ->
                suppressOriginSearch = true
                originSuggestions = emptyList()
                draft = draft.copy(origin = s.title, originLat = s.lat, originLng = s.lng, distanceKm = 0, estimatedTransitMinutes = 0)
              },
              trailingContent = {
                FilledTonalIconButton(
                  enabled = !isDetectingGps,
                  colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = ChampagneGlassTokens.AmberPillBg,
                    contentColor = ChampagneGlassTokens.BronzeGold,
                  ),
                  onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (hasFine) {
                      isDetectingGps = true
                      scope.launch {
                        val detected = repository.detectCurrentOriginPlace(context)
                        isDetectingGps = false
                        if (detected != null) {
                          suppressOriginSearch = true
                          originSuggestions = emptyList()
                          draft = draft.copy(origin = detected.title, originLat = detected.lat, originLng = detected.lng)
                        } else {
                          stepValidationError = "Unable to get GPS fix. Type your origin city to search."
                        }
                      }
                    } else {
                      locationPermissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                  },
                ) {
                  if (isDetectingGps) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Default.MyLocation, contentDescription = "GPS Auto-detect")
                  }
                }
              },
            )
            Spacer(Modifier.height(10.dp))
            PlaceAutocompleteField(
              value = draft.destination,
              onValueChange = {
                suppressDestSearch = false
                draft = draft.copy(
                  destination = it,
                  destinationLat = 0.0,
                  destinationLng = 0.0,
                  distanceKm = 0,
                  estimatedTransitMinutes = 0,
                  spots = draft.spots.filter { sp -> sp.isUserModified },
                  itinerary = draft.itinerary.filter { it.isUserModified },
                )
              },
              label = "Destination City (TomTom / Nominatim Search)",
              suggestions = destSuggestions,
              isSearching = isSearchingDest,
              onSelectSuggestion = { s ->
                suppressDestSearch = true
                destSuggestions = emptyList()
                draft = draft.copy(
                  destination = s.title,
                  destinationLat = s.lat,
                  destinationLng = s.lng,
                  distanceKm = 0,
                  estimatedTransitMinutes = 0,
                  spots = draft.spots.filter { sp -> sp.isUserModified },
                  itinerary = draft.itinerary.filter { it.isUserModified },
                )
              },
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
              value = draft.title,
              onValueChange = {
                hasManualTitleEdit = true
                draft = draft.copy(title = it)
              },
              label = { Text("Tour Title (Auto-suggested, editable)") },
              colors = wizardFieldColors(),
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
            Text("Theme / Category (8)", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(6.dp))
            FlowRowChips(TourTheme.entries, draft.theme, { it.displayName }) {
              draft = draft.copy(theme = it)
            }
          }
          item {
            Text("Trip Style / Vibe (8)", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(6.dp))
            FlowRowChips(TripStyle.entries, draft.tripStyle, { it.displayName }) {
              draft = draft.copy(tripStyle = it)
            }
          }
        }

        1 -> {
          item {
            Text("Step 1 — Dates & Travellers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(8.dp))
            OutlinedCard(
              onClick = { showDateRangeDialog = true },
              shape = RoundedCornerShape(16.dp),
              colors = wizardCardColors(0.86f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Schedule Range", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                  Text("${draft.startDateIso}  →  ${draft.endDateIso} (${days}D / ${nights}N)", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                }
                Icon(Icons.Default.DateRange, contentDescription = "Pick Dates", tint = ChampagneGlassTokens.BronzeGold)
              }
            }
            Spacer(Modifier.height(8.dp))
            Text("Quick Duration Presets", style = MaterialTheme.typography.labelMedium, color = ChampagneGlassTokens.HeadingDark)
            val presets = listOf("2D/1N" to 2, "3D/2N" to 3, "4D" to 4, "5D" to 5, "7D" to 7, "10D" to 10, "14D" to 14)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(presets) { (label, dCount) ->
                FilterChip(
                  selected = days == dCount,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(days == dCount),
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
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = wizardCardColors(0.86f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StepperRow("Traveler Capacity (1–30)", draft.capacity, 1, 30) { cap ->
                  val suggestedRooms = ceil(cap / 2.0).toInt().coerceIn(1, 15)
                  draft = draft.copy(capacity = cap, roomCount = suggestedRooms)
                }
                StepperRow("Room Count (1–15, suggested 2/room)", draft.roomCount, 1, 15) { rooms ->
                  draft = draft.copy(roomCount = rooms)
                }
                val ratio = (draft.members.size.toFloat() / draft.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
                Text("Slot Availability: ${draft.members.size} / ${draft.capacity} joined", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                LinearProgressIndicator(
                  progress = { ratio },
                  color = ChampagneGlassTokens.GoldButtonEnd,
                  trackColor = ChampagneGlassTokens.GoldBorder,
                  modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                )
              }
            }
          }
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Companions & Trip Leader", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(
                    onClick = { contactPickerLauncher.launch(null) },
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("Contacts", color = ChampagneGlassTokens.HeadingDark) }
                  Button(
                    onClick = { showAddMemberDialog = true },
                    colors = ButtonDefaults.buttonColors(
                      containerColor = ChampagneGlassTokens.GoldButtonEnd,
                      contentColor = Color(0xFF0F172A),
                    ),
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("+ Add", fontWeight = FontWeight.Bold) }
                }
              }
              val availableGroupRiders = groupMembersList.filter { gu -> draft.members.none { it.id == gu.id } }
              if (availableGroupRiders.isNotEmpty()) {
                Text(
                  "Add from ${activeGroup?.name ?: "Group"}:",
                  style = MaterialTheme.typography.labelSmall,
                  color = ChampagneGlassTokens.MutedSlate,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  items(availableGroupRiders, key = { it.id }) { gu ->
                    AssistChip(
                      colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                        containerColor = Color.White.copy(alpha = 0.85f),
                        labelColor = ChampagneGlassTokens.HeadingDark,
                      ),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                      onClick = {
                        val nextMembers = draft.members + TourMember(
                          id = gu.id,
                          name = gu.name,
                          phone = gu.phone,
                          role = MemberRole.MEMBER,
                          liveLinkToken = "trk_${gu.id}",
                          dlNumber = gu.dlNumber,
                          dlExpiryIso = gu.dlExpiryIso,
                        )
                        val updatedBikes = if (gu.defaultBikeReg.isNotBlank() || gu.defaultBikeModel.isNotBlank()) {
                          draft.bikeAssignments + BikeAssignment(
                            id = "b_${UUID.randomUUID().toString().take(6)}",
                            registrationNumber = gu.defaultBikeReg,
                            makeModel = gu.defaultBikeModel,
                            riderMemberId = gu.id,
                            pillionMemberId = null,
                          )
                        } else draft.bikeAssignments
                        draft = draft.copy(
                          members = nextMembers,
                          bikeAssignments = updatedBikes,
                          motorcycleCount = updatedBikes.size.coerceAtLeast(draft.motorcycleCount),
                        )
                      },
                      label = {
                        val bikeSuffix = gu.defaultBikeModel.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                        Text("+ ${gu.name}$bikeSuffix")
                      },
                    )
                  }
                }
              }
            }
          }
          items(draft.members, key = { it.id }) { member ->
            OutlinedCard(
              shape = RoundedCornerShape(16.dp),
              colors = wizardCardColors(0.84f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(member.name, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text("${member.phone.ifBlank { "No phone" }} • ${member.role.displayName}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                }
                Row {
                  TextButton(
                    onClick = {
                      val updated = draft.members.map {
                        it.copy(role = if (it.id == member.id) MemberRole.LEADER else MemberRole.MEMBER)
                      }
                      draft = draft.copy(members = updated)
                    },
                  ) { Text(if (member.role == MemberRole.LEADER) "Leader ✓" else "Make Leader", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
                  if (draft.members.size > 1) {
                    IconButton(onClick = { draft = draft.copy(members = draft.members.filterNot { it.id == member.id }) }) {
                      Icon(Icons.Default.Delete, contentDescription = "Remove", tint = Color(0xFFC8261B))
                    }
                  }
                }
              }
            }
          }
        }

        2 -> {
          val originMeta = TourPlanningEngine.findCityOrNull(draft.origin)
          val destMeta = TourPlanningEngine.findCityOrNull(draft.destination)
          val oLat = if (draft.originLat != 0.0) draft.originLat else (originMeta?.lat ?: 0.0)
          val oLng = if (draft.originLng != 0.0) draft.originLng else (originMeta?.lng ?: 0.0)
          val dLat = if (draft.destinationLat != 0.0) draft.destinationLat else (destMeta?.lat ?: 0.0)
          val dLng = if (draft.destinationLng != 0.0) draft.destinationLng else (destMeta?.lng ?: 0.0)
          val distKm = when {
            draft.distanceKm > 0 -> draft.distanceKm
            (oLat != 0.0 || oLng != 0.0) && (dLat != 0.0 || dLng != 0.0) -> TourPlanningEngine.haversineKm(oLat, oLng, dLat, dLng)
            else -> 0
          }
          val etaMins = if (draft.estimatedTransitMinutes > 0) {
            draft.estimatedTransitMinutes
          } else if (distKm > 0) {
            TourPlanningEngine.estimateTransitDurationMinutes(distKm, draft.transitMode, draft.bikePauseEveryKm, draft.bikeRestMinutes)
          } else 0

          item {
            Text("Step 2 — Transit & Route", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(6.dp))
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = wizardCardColors(0.88f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            ) {
              Row(modifier = Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${draft.origin} → ${draft.destination}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text(
                    "$distKm km • ${etaMins / 60}h ${etaMins % 60}m • $routeSourceLabel" +
                      if (trafficDelayMins > 0) " (+${trafficDelayMins}m traffic)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGlassTokens.MutedSlate,
                  )
                }
                BadgeChip(if (draft.isRoundTrip) "ROUND TRIP" else "ONE WAY", ChampagneGlassTokens.BronzeGold, Color.White)
              }
            }
          }
          item {
            Text("Primary Transit Mode (5)", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(TransitMode.entries) { mode ->
                val (available, reason) = TourPlanningEngine.isTransitModeAvailable(mode, draft.origin, draft.destination)
                FilterChip(
                  selected = draft.transitMode == mode,
                  enabled = available,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.transitMode == mode),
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
              Text("Note: $disabledReason", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.BronzeGold)
            }
            Spacer(Modifier.height(8.dp))
            Text("Travel Class", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(TourPlanningEngine.travelClassesForMode(draft.transitMode)) { cls ->
                FilterChip(
                  selected = draft.travelClass == cls,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.travelClass == cls),
                  onClick = { draft = draft.copy(travelClass = cls) },
                  label = { Text(cls) },
                )
              }
            }
          }
          item {
            OutlinedTextField(
              value = draft.boardingPoint,
              onValueChange = { draft = draft.copy(boardingPoint = it) },
              label = { Text("Boarding Station / Airport / Meet Point") },
              colors = wizardFieldColors(),
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            PlaceAutocompleteField(
              value = viaStopInput,
              onValueChange = {
                suppressViaSearch = false
                viaStopInput = it
              },
              label = "Add Intermediate Via Stop (TomTom / Search)",
              suggestions = viaSuggestions,
              isSearching = isSearchingVia,
              onSelectSuggestion = { sg ->
                suppressViaSearch = true
                viaSuggestions = emptyList()
                if (sg.title !in draft.viaStops) {
                  draft = draft.copy(viaStops = draft.viaStops + sg.title)
                }
                viaStopInput = ""
              },
              trailingContent = {
                Button(
                  onClick = {
                    if (viaStopInput.isNotBlank()) {
                      draft = draft.copy(viaStops = (draft.viaStops + viaStopInput.trim()).distinct())
                      viaStopInput = ""
                      viaSuggestions = emptyList()
                    }
                  },
                ) { Text("Add") }
              },
            )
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
            Text("Local Commute Preference", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(LocalCommuteType.entries) { lc ->
                FilterChip(
                  selected = draft.localCommute == lc,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.localCommute == lc),
                  onClick = { draft = draft.copy(localCommute = lc) },
                  label = { Text(lc.displayName) },
                )
              }
            }
          }
          if (draft.transitMode == TransitMode.BIKE) {
            item {
              Card(
                shape = RoundedCornerShape(18.dp),
                colors = wizardCardColors(0.86f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Bike Ride Specifics", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text("Pause Frequency (km)", style = MaterialTheme.typography.labelMedium, color = ChampagneGlassTokens.MutedSlate)
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50, 80, 100, 150).forEach { km ->
                      FilterChip(
                        selected = draft.bikePauseEveryKm == km,
                        colors = wizardChipColors(),
                        border = wizardChipBorder(draft.bikePauseEveryKm == km),
                        onClick = { draft = draft.copy(bikePauseEveryKm = km) },
                        label = { Text("$km km") },
                      )
                    }
                  }
                  Text("Rest Duration (min)", style = MaterialTheme.typography.labelMedium, color = ChampagneGlassTokens.MutedSlate)
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 20, 30, 45).forEach { min ->
                      FilterChip(
                        selected = draft.bikeRestMinutes == min,
                        colors = wizardChipColors(),
                        border = wizardChipBorder(draft.bikeRestMinutes == min),
                        onClick = { draft = draft.copy(bikeRestMinutes = min) },
                        label = { Text("$min min") },
                      )
                    }
                  }
                  StepperRow("Motorcycles", draft.motorcycleCount, 1, 15) { count ->
                    val current = draft.bikeAssignments.toMutableList()
                    while (current.size < count) {
                      val nextMember = draft.members.getOrNull(current.size) ?: draft.members.firstOrNull()
                      val realUser = allUsers.firstOrNull { it.id == nextMember?.id }
                      current.add(
                        BikeAssignment(
                          id = UUID.randomUUID().toString(),
                          registrationNumber = realUser?.defaultBikeReg.orEmpty(),
                          makeModel = realUser?.defaultBikeModel.orEmpty(),
                          riderMemberId = nextMember?.id.orEmpty(),
                          pillionMemberId = null,
                        ),
                      )
                    }
                    while (current.size > count) {
                      current.removeAt(current.lastIndex)
                    }
                    draft = draft.copy(motorcycleCount = count, bikeAssignments = current)
                  }
                  draft.bikeAssignments.forEachIndexed { idx, bike ->
                    OutlinedCard(
                      shape = RoundedCornerShape(14.dp),
                      colors = wizardCardColors(0.92f),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Bike #${idx + 1}", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.BronzeGold)
                        OutlinedTextField(
                          value = bike.registrationNumber,
                          onValueChange = { reg ->
                            draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(registrationNumber = reg) else it })
                          },
                          label = { Text("Registration No.") },
                          colors = wizardFieldColors(),
                          modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                          value = bike.makeModel,
                          onValueChange = { model ->
                            draft = draft.copy(bikeAssignments = draft.bikeAssignments.map { if (it.id == bike.id) it.copy(makeModel = model) else it })
                          },
                          label = { Text("Make / Model") },
                          colors = wizardFieldColors(),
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
            Text("Step 3 — Stays & Dining", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(6.dp))
            Text("Lodging Category", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(LodgingCategory.entries) { cat ->
                FilterChip(
                  selected = draft.lodgingCategory == cat,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.lodgingCategory == cat),
                  onClick = { draft = draft.copy(lodgingCategory = cat, nightlyRateInr = cat.defaultNightlyRateInr) },
                  label = { Text("${cat.displayName} (${formatInr(cat.defaultNightlyRateInr)})") },
                )
              }
            }
            Spacer(Modifier.height(8.dp))
            PlaceAutocompleteField(
              value = draft.preferredHotelName,
              onValueChange = {
                suppressHotelSearch = false
                draft = draft.copy(preferredHotelName = it)
              },
              label = "Preferred Hotel / Stay (TomTom / Search)",
              suggestions = hotelSuggestions,
              isSearching = isSearchingHotel,
              onSelectSuggestion = { sg ->
                suppressHotelSearch = true
                hotelSuggestions = emptyList()
                draft = draft.copy(preferredHotelName = sg.title)
              },
            )
            Spacer(Modifier.height(8.dp))
            Text("Booking Status", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(BookingStatus.NOT_BOOKED, BookingStatus.ALREADY_BOOKED, BookingStatus.RESERVED).forEach { bs ->
                FilterChip(
                  selected = draft.lodgingBookingStatus == bs,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.lodgingBookingStatus == bs),
                  onClick = { draft = draft.copy(lodgingBookingStatus = bs) },
                  label = { Text(bs.displayName) },
                )
              }
            }
            Text("Room Type", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(RoomType.entries) { rt ->
                FilterChip(
                  selected = draft.roomType == rt,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.roomType == rt),
                  onClick = { draft = draft.copy(roomType = rt) },
                  label = { Text(rt.displayName) },
                )
              }
            }
            StepperRow("Rooms", draft.roomCount, 1, 15) { draft = draft.copy(roomCount = it) }
            Text("Hotel Meal Plan", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(MealPlan.entries) { mp ->
                FilterChip(
                  selected = draft.mealPlan == mp,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.mealPlan == mp),
                  onClick = { draft = draft.copy(mealPlan = mp) },
                  label = { Text(mp.displayName) },
                )
              }
            }
            OutlinedTextField(
              value = draft.nightlyRateInr.toString(),
              onValueChange = { v -> draft = draft.copy(nightlyRateInr = v.toIntOrNull() ?: draft.nightlyRateInr) },
              label = { Text("Nightly Rate (₹)") },
              colors = wizardFieldColors(),
              modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(1500, 2800, 4500, 8000).forEach { p ->
                AssistChip(
                  colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                    containerColor = Color.White.copy(alpha = 0.85f),
                    labelColor = ChampagneGlassTokens.HeadingDark,
                  ),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  onClick = { draft = draft.copy(nightlyRateInr = p) },
                  label = { Text(formatInr(p)) },
                )
              }
            }
          }

          item {
            HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
            Spacer(Modifier.height(6.dp))
            Text("Dining & Meals", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(DietaryPreference.entries) { dp ->
                FilterChip(
                  selected = draft.dietaryPreference == dp,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.dietaryPreference == dp),
                  onClick = {
                    draft = draft.copy(dietaryPreference = dp)
                    scope.launch { repository.saveMealPreferences(dp, draft.diningStyle) }
                  },
                  label = { Text(dp.displayName) },
                )
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(DiningStyle.entries) { ds ->
                FilterChip(
                  selected = draft.diningStyle == ds,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(draft.diningStyle == ds),
                  onClick = {
                    draft = draft.copy(diningStyle = ds, dailyMealBudgetPerPersonInr = ds.defaultMealDayBudgetInr)
                    scope.launch { repository.saveMealPreferences(draft.dietaryPreference, ds) }
                  },
                  label = { Text(ds.displayName) },
                )
              }
            }
            Text("Per-Person Daily Meal Budget: ${formatInr(draft.dailyMealBudgetPerPersonInr)}", style = MaterialTheme.typography.labelMedium, color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf(550, 900, 1200, 2000).forEach { b ->
                AssistChip(
                  colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                    containerColor = Color.White.copy(alpha = 0.85f),
                    labelColor = ChampagneGlassTokens.HeadingDark,
                  ),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  onClick = { draft = draft.copy(dailyMealBudgetPerPersonInr = b) },
                  label = { Text(formatInr(b)) },
                )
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
            Text("Step 4 — AI Plan & Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            Spacer(Modifier.height(8.dp))
            Card(
              shape = RoundedCornerShape(18.dp),
              colors = wizardCardColors(0.88f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val activeAiLabel = "${aiConfig.activeProvider.displayName} (${aiConfig.settingsFor(aiConfig.activeProvider).selectedModel})"
                Text("AI Planning Engine", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text("Configured Primary: $activeAiLabel", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                aiStatusMessage?.let { msg ->
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = RiderEmerald.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = RiderEmerald, modifier = Modifier.padding(10.dp))
                  }
                }
                if (isGeneratingPlan) {
                  LinearProgressIndicator(
                    color = ChampagneGlassTokens.GoldButtonEnd,
                    trackColor = ChampagneGlassTokens.GoldBorder,
                    modifier = Modifier.fillMaxWidth(),
                  )
                  Text("Analyzing route, stays, sightseeing & convoy stops...", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    enabled = !isGeneratingPlan,
                    onClick = {
                      aiJob?.cancel()
                      isGeneratingPlan = true
                      aiJob = scope.launch {
                        val (generated, info) = repository.generateTourPlanWithAi(draft, null)
                        draft = generated
                        aiStatusMessage = info
                        isGeneratingPlan = false
                      }
                    },
                    shape = RoundedCornerShape(RiderRadii.pill),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isGeneratingPlan) "Planning..." else "Build AI Plan")
                  }
                  OutlinedButton(
                    enabled = !isGeneratingPlan,
                    onClick = { showRefinementSheet = true },
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) {
                    Text("Refine")
                  }
                }
              }
            }
          }

          item {
            val subTabs = listOf("Overview", "Travel", "Hotels", "Meals", "Spots", "Itinerary", "Tips")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(subTabs.indices.toList()) { idx ->
                FilterChip(
                  selected = reviewSubTab == idx,
                  colors = wizardChipColors(),
                  border = wizardChipBorder(reviewSubTab == idx),
                  onClick = { reviewSubTab = idx },
                  label = { Text(subTabs[idx]) },
                )
              }
            }
          }

          when (reviewSubTab) {
            0 -> item {
              Card(
                shape = RoundedCornerShape(18.dp),
                colors = wizardCardColors(0.86f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("Overview Narrative", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text(draft.overviewNarrative.ifBlank { "Tap Build AI Plan to generate real route narrative." }, color = ChampagneGlassTokens.MutedSlate)
                  if (draft.weatherSummary.isNotBlank()) {
                    BadgeChip("Weather: ${draft.weatherSummary}", ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
                  }
                  Text("Cost Breakdown", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text("Lodging: ${formatInr(budget.lodgingInr)} (${budget.lodgingPct}%) • Food: ${formatInr(budget.foodInr)} (${budget.foodPct}%)", color = ChampagneGlassTokens.HeadingDark)
                  Text("Travel: ${formatInr(budget.travelInr)} (${budget.travelPct}%) • Other: ${formatInr(budget.otherInr)} (${budget.otherPct}%)", color = ChampagneGlassTokens.MutedSlate)
                  LinearProgressIndicator(
                    progress = { (budget.lodgingPct / 100f).coerceIn(0f, 1f) },
                    color = ChampagneGlassTokens.GoldButtonEnd,
                    trackColor = ChampagneGlassTokens.GoldBorder,
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                  )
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
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                  onClick = {
                    val custom = TravelLeg(UUID.randomUUID().toString(), draft.origin, draft.destination, draft.transitMode, draft.travelClass, 50, 60, 500, isUserModified = true)
                    draft = draft.copy(travelLegs = draft.travelLegs + custom)
                  },
                ) { Text("+ Add Custom Travel Leg", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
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
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                  onClick = {
                    val custom = HotelStay(UUID.randomUUID().toString(), "Custom Stay (${draft.destination})", draft.lodgingCategory, draft.roomType, draft.roomCount, 1, draft.nightlyRateInr, draft.mealPlan, draft.destination, draft.destinationLat, draft.destinationLng, isUserModified = true)
                    draft = draft.copy(hotels = draft.hotels + custom)
                  },
                ) { Text("+ Add Custom Stay", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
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
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                  onClick = { showAddSpotDialog = true },
                ) { Text("+ Add Real Spot (Search)", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
              }
            }

            5 -> {
              items(draft.itinerary, key = { it.id }) { act ->
                OutlinedCard(
                  shape = RoundedCornerShape(16.dp),
                  colors = wizardCardColors(0.84f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Checkbox(
                      checked = act.isIncluded,
                      colors = androidx.compose.material3.CheckboxDefaults.colors(
                        checkedColor = ChampagneGlassTokens.GoldButtonEnd,
                        checkmarkColor = Color(0xFF0F172A),
                        uncheckedColor = ChampagneGlassTokens.GoldBorderStrong,
                      ),
                      onCheckedChange = { inc ->
                        draft = draft.copy(itinerary = draft.itinerary.map { if (it.id == act.id) it.copy(isIncluded = inc, isUserModified = true) else it })
                      },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                      Text("Day ${act.dayNumber} • ${act.timeSlot} — ${act.title}", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                      Text(act.category.displayName, style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
                    }
                    IconButton(onClick = { draft = draft.copy(itinerary = draft.itinerary.filterNot { it.id == act.id }) }) {
                      Icon(Icons.Default.Delete, null, tint = Color(0xFFC8261B))
                    }
                  }
                }
              }
              item {
                OutlinedButton(
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                  onClick = {
                    val custom = ItineraryActivity(UUID.randomUUID().toString(), 1, "05:00 PM", "Custom Group Meetup", ActivityCategory.REST, isUserModified = true)
                    draft = draft.copy(itinerary = draft.itinerary + custom)
                  },
                ) { Text("+ Add Custom Activity", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
              }
            }

            6 -> {
              items(draft.tips) { tip ->
                OutlinedCard(
                  shape = RoundedCornerShape(16.dp),
                  colors = wizardCardColors(0.84f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("• $tip", modifier = Modifier.weight(1f), color = ChampagneGlassTokens.HeadingDark)
                    IconButton(onClick = { draft = draft.copy(tips = draft.tips - tip) }) {
                      Icon(Icons.Default.Delete, null, tint = Color(0xFFC8261B))
                    }
                  }
                }
              }
              item {
                OutlinedButton(
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                  onClick = { draft = draft.copy(tips = draft.tips + "Keep emergency cash & offline maps downloaded.") },
                ) { Text("+ Add Custom Tip", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold) }
              }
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
      containerColor = Color(0xFFFDFBF7),
      titleContentColor = ChampagneGlassTokens.HeadingDark,
      textContentColor = ChampagneGlassTokens.MutedSlate,
      title = { Text("Discard Tour Draft?", fontWeight = FontWeight.Bold) },
      text = { Text("Unsaved changes in this 5-step wizard will be removed from local draft storage.") },
      confirmButton = {
        Button(
          onClick = {
            scope.launch { repository.clearWizardDraft() }
            showDiscardDialog = false
            onCancel()
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC8261B), contentColor = Color.White),
          shape = RoundedCornerShape(RiderRadii.pill),
        ) { Text("Discard", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardDialog = false }) { Text("Keep Editing", color = ChampagneGlassTokens.MutedSlate) }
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
      DateRangePicker(state = dateRangeState, modifier = Modifier.fillMaxWidth().height(480.dp))
    }
  }

  if (showAddMemberDialog) {
    var mName by remember { mutableStateOf("") }
    var mPhone by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddMemberDialog = false },
      containerColor = Color(0xFFFDFBF7),
      titleContentColor = ChampagneGlassTokens.HeadingDark,
      title = { Text("Add Companion", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = mName, onValueChange = { mName = it }, label = { Text("Member Name") }, colors = wizardFieldColors(), singleLine = true)
          OutlinedTextField(value = mPhone, onValueChange = { mPhone = it }, label = { Text("Phone Number") }, colors = wizardFieldColors(), singleLine = true)
        }
      },
      confirmButton = {
        Button(
          enabled = mName.isNotBlank(),
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldButtonEnd,
            contentColor = Color(0xFF0F172A),
          ),
          shape = RoundedCornerShape(RiderRadii.pill),
          onClick = {
            if (mName.isNotBlank()) {
              val m = TourMember("m_${UUID.randomUUID().toString().take(6)}", mName.trim(), mPhone.trim(), MemberRole.MEMBER, liveLinkToken = "trk_${UUID.randomUUID().toString().take(5)}")
              draft = draft.copy(members = draft.members + m)
              showAddMemberDialog = false
            }
          },
        ) { Text("Add", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showAddMemberDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showRefinementSheet) {
    var customPrompt by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = { showRefinementSheet = false },
      containerColor = Color(0xFFFDFBF7),
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
      Column(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding().imePadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("AI Prompt Refinement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
        Text("Quick chips or custom prompt — preserves your manually edited items.", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf("Lower Budget", "More Adventure", "Relaxed Pace", "Hidden Spots", "Luxury Upgrade")) { chip ->
            AssistChip(
              colors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
                containerColor = ChampagneGlassTokens.AmberPillBg,
                labelColor = ChampagneGlassTokens.HeadingDark,
              ),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              onClick = { customPrompt = chip },
              label = { Text(chip) },
            )
          }
        }
        OutlinedTextField(
          value = customPrompt,
          onValueChange = { customPrompt = it },
          label = { Text("Custom Refinement Prompt") },
          colors = wizardFieldColors(),
          modifier = Modifier.fillMaxWidth(),
        )
        Button(
          enabled = !isGeneratingPlan,
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldButtonEnd,
            contentColor = Color(0xFF0F172A),
          ),
          shape = RoundedCornerShape(RiderRadii.pill),
          onClick = {
            showRefinementSheet = false
            isGeneratingPlan = true
            aiJob?.cancel()
            aiJob = scope.launch {
              val (refined, info) = repository.generateTourPlanWithAi(draft, customPrompt)
              draft = refined
              aiStatusMessage = info
              isGeneratingPlan = false
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Apply Refinement", fontWeight = FontWeight.Bold) }
      }
    }
  }

  if (showAddSpotDialog) {
    var spotQuery by remember { mutableStateOf("") }
    var spotResults by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var isSearchingSpot by remember { mutableStateOf(false) }
    var selectedSpot by remember { mutableStateOf<PlaceSuggestion?>(null) }

    LaunchedEffect(spotQuery) {
      if (spotQuery.trim().length < 2) {
        spotResults = emptyList()
        return@LaunchedEffect
      }
      isSearchingSpot = true
      delay(300L)
      spotResults = repository.searchStaysOrSpotsNear(
        query = spotQuery,
        nearLat = draft.destinationLat,
        nearLng = draft.destinationLng,
        isHotel = false,
      )
      isSearchingSpot = false
    }

    AlertDialog(
      onDismissRequest = { showAddSpotDialog = false },
      containerColor = Color(0xFFFDFBF7),
      titleContentColor = ChampagneGlassTokens.HeadingDark,
      title = { Text("Add Sightseeing Stop", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          PlaceAutocompleteField(
            value = spotQuery,
            onValueChange = { spotQuery = it; selectedSpot = null },
            label = "Search real place near ${draft.destination}",
            suggestions = spotResults,
            isSearching = isSearchingSpot,
            onSelectSuggestion = { sg ->
              selectedSpot = sg
              spotQuery = sg.title
              spotResults = emptyList()
            },
          )
        }
      },
      confirmButton = {
        Button(
          enabled = spotQuery.isNotBlank(),
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldButtonEnd,
            contentColor = Color(0xFF0F172A),
          ),
          shape = RoundedCornerShape(RiderRadii.pill),
          onClick = {
            val sg = selectedSpot
            val spot = SightseeingSpot(
              id = UUID.randomUUID().toString(),
              name = sg?.title ?: spotQuery.trim(),
              description = sg?.subtitle ?: "Added near ${draft.destination}",
              rating = 4.5,
              ticketPriceInr = 0,
              assignedDay = 1,
              lat = sg?.lat ?: draft.destinationLat,
              lng = sg?.lng ?: draft.destinationLng,
              isUserModified = true,
            )
            draft = draft.copy(spots = draft.spots + spot)
            showAddSpotDialog = false
          },
        ) { Text("Add Stop", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showAddSpotDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

@Composable
private fun wizardFieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
  focusedBorderColor = ChampagneGlassTokens.GoldButtonEnd,
  unfocusedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
  focusedContainerColor = Color.White.copy(alpha = 0.85f),
  unfocusedContainerColor = Color.White.copy(alpha = 0.72f),
  focusedLabelColor = ChampagneGlassTokens.BronzeGold,
  unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
  focusedTextColor = ChampagneGlassTokens.HeadingDark,
  unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
  cursorColor = ChampagneGlassTokens.GoldButtonEnd,
)

@Composable
private fun wizardChipColors() = androidx.compose.material3.FilterChipDefaults.filterChipColors(
  containerColor = Color.White.copy(alpha = 0.78f),
  labelColor = ChampagneGlassTokens.HeadingDark,
  iconColor = ChampagneGlassTokens.MutedSlate,
  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
  selectedLabelColor = ChampagneGlassTokens.HeadingDark,
  selectedLeadingIconColor = ChampagneGlassTokens.BronzeGold,
)

@Composable
private fun wizardChipBorder(selected: Boolean) = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
  enabled = true,
  selected = selected,
  borderColor = ChampagneGlassTokens.GoldBorder,
  selectedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
  borderWidth = 1.dp,
  selectedBorderWidth = 1.5.dp,
)

@Composable
private fun wizardCardColors(alpha: Float = 0.84f) = CardDefaults.cardColors(
  containerColor = Color.White.copy(alpha = alpha),
  contentColor = ChampagneGlassTokens.HeadingDark,
)

@Composable
private fun PlaceAutocompleteField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  suggestions: List<PlaceSuggestion>,
  isSearching: Boolean,
  onSelectSuggestion: (PlaceSuggestion) -> Unit,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        colors = wizardFieldColors(),
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp)) },
        trailingIcon = {
          if (isSearching) {
            CircularProgressIndicator(color = ChampagneGlassTokens.GoldButtonEnd, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
          }
        },
        singleLine = true,
        modifier = Modifier.weight(1f),
      )
      if (trailingContent != null) trailingContent()
    }
    if (suggestions.isNotEmpty()) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          suggestions.take(5).forEachIndexed { idx, sg ->
            if (idx > 0) {
              HorizontalDivider(thickness = 0.5.dp, color = ChampagneGlassTokens.GoldBorder)
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectSuggestion(sg) }
                .padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(Icons.Default.LocationOn, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(sg.title, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sg.subtitle.isNotBlank()) {
                  Text(sg.subtitle, style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }
              BadgeChip(sg.source, ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
            }
          }
        }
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
      FilterChip(
        selected = item == selected,
        colors = wizardChipColors(),
        border = wizardChipBorder(item == selected),
        onClick = { onSelect(item) },
        label = { Text(labelOf(item)) },
      )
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
    Text(label, style = MaterialTheme.typography.bodyMedium, color = ChampagneGlassTokens.HeadingDark)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalIconButton(
        onClick = { if (value > min) onChange(value - 1) },
        colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
          containerColor = ChampagneGlassTokens.AmberPillBg,
          contentColor = ChampagneGlassTokens.BronzeGold,
        ),
      ) { Text("-", fontWeight = FontWeight.Bold) }
      Text("$value", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
      FilledTonalIconButton(
        onClick = { if (value < max) onChange(value + 1) },
        colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
          containerColor = ChampagneGlassTokens.AmberPillBg,
          contentColor = ChampagneGlassTokens.BronzeGold,
        ),
      ) { Text("+", fontWeight = FontWeight.Bold) }
    }
  }
}

@Composable
private fun MealCoverageCard(title: String, coveredByStay: Boolean, modifier: Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = if (coveredByStay) RiderEmerald.copy(alpha = 0.14f) else ChampagneGlassTokens.AmberPillBg,
    border = BorderStroke(1.dp, if (coveredByStay) RiderEmerald.copy(alpha = 0.35f) else ChampagneGlassTokens.GoldBorder),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Text(title, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
      Text(
        if (coveredByStay) "Covered by Hotel Plan" else "Separate Meal Budget",
        style = MaterialTheme.typography.labelSmall,
        color = if (coveredByStay) RiderEmerald else ChampagneGlassTokens.BronzeGold,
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
  OutlinedCard(
    shape = RoundedCornerShape(16.dp),
    colors = wizardCardColors(0.86f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Checkbox(
        checked = included,
        colors = androidx.compose.material3.CheckboxDefaults.colors(
          checkedColor = ChampagneGlassTokens.GoldButtonEnd,
          checkmarkColor = Color(0xFF0F172A),
          uncheckedColor = ChampagneGlassTokens.GoldBorderStrong,
        ),
        onCheckedChange = onToggleInclude,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      OutlinedTextField(
        value = priceText,
        onValueChange = {
          priceText = it
          it.toIntOrNull()?.let(onPriceChange)
        },
        label = { Text("₹") },
        colors = wizardFieldColors(),
        modifier = Modifier.width(88.dp),
        singleLine = true,
      )
      IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFC8261B)) }
    }
  }
}

@Composable
private fun RiderWizardChevronBar(
  activeStep: Int,
  stepLabels: List<String>,
  onStepSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val icons = listOf(
    Icons.Default.Info,
    Icons.Default.DateRange,
    Icons.Default.DirectionsBus,
    Icons.Default.Hotel,
    Icons.Default.AutoAwesome,
  )
  val n = stepLabels.size
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = Color.White.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
    shadowElevation = 3.dp,
    modifier = modifier.fillMaxWidth().height(38.dp),
  ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val totalWidth = constraints.maxWidth.toFloat()
      val height = constraints.maxHeight.toFloat()
      val segmentWidth = totalWidth / n

      Canvas(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(20.dp))) {
        val arrowOffset = 8.dp.toPx()
        for (i in 0 until n) {
          val xStart = i * segmentWidth
          val xEnd = (i + 1) * segmentWidth
          val isSelected = i == activeStep

          val path = Path().apply {
            if (i == 0) {
              moveTo(0f, 0f)
              lineTo(0f, height)
              lineTo(xEnd, height)
            } else {
              moveTo(xStart, 0f)
              lineTo(xStart + arrowOffset, height / 2f)
              lineTo(xStart, height)
              lineTo(xEnd, height)
            }
            if (i == n - 1) {
              lineTo(xEnd, 0f)
            } else {
              lineTo(xEnd + arrowOffset, height / 2f)
              lineTo(xEnd, 0f)
            }
            close()
          }

          if (isSelected) {
            drawPath(
              path = path,
              brush = Brush.horizontalGradient(
                listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706)),
              ),
            )
          } else if (i < activeStep) {
            drawPath(path = path, color = ChampagneGlassTokens.AmberPillBg)
          }

          if (i < n - 1 && i != activeStep && (i + 1) != activeStep) {
            val dividerPath = Path().apply {
              moveTo(xEnd, 0f)
              lineTo(xEnd + arrowOffset, height / 2f)
              lineTo(xEnd, height)
            }
            drawPath(
              path = dividerPath,
              color = ChampagneGlassTokens.GoldBorderStrong,
              style = Stroke(width = 1.2.dp.toPx()),
            )
          }
        }
      }

      Row(modifier = Modifier.fillMaxSize()) {
        stepLabels.forEachIndexed { index, title ->
          val isSelected = index == activeStep
          val isCompleted = index < activeStep
          val contentColor = when {
            isSelected -> Color(0xFF0F172A)
            isCompleted -> ChampagneGlassTokens.BronzeGold
            else -> ChampagneGlassTokens.MutedSlate
          }
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clickable { onStepSelected(index) },
            contentAlignment = Alignment.Center,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              Icon(
                imageVector = icons.getOrElse(index) { Icons.Default.Check },
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
