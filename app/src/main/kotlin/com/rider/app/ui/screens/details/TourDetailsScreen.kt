package com.rider.app.ui.screens.details

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.domain.PendingActionTarget
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.*
import com.rider.app.core.platform.ShareIntents
import com.rider.app.core.security.CryptoStore
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.FluidBlobButton
import com.rider.app.ui.components.FluidBlobTheme
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.ScrollableCurveInfographicCard
import com.rider.app.ui.components.ScrollableCurveNode
import com.rider.app.ui.components.StatusPill
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourDetailsScreen(
  repository: RiderRepository,
  initialTourId: String,
  onBack: () -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenMap: (String) -> Unit,
) {
  val tours by repository.tours.collectAsState()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  if (tours.isEmpty()) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  val startIdx = remember(initialTourId, tours) {
    tours.indexOfFirst { it.id == initialTourId }.coerceAtLeast(0)
  }
  val pagerState = rememberPagerState(initialPage = startIdx, pageCount = { tours.size })
  val currentTour = tours[pagerState.currentPage.coerceIn(0, tours.lastIndex)]
  val isReadOnly = TourLifecycleRules.isReadOnly(currentTour.status)

  var isWorkbenchMode by remember { mutableStateOf(false) }
  var workbenchTabIdx by remember { mutableIntStateOf(0) }
  var showShareModal by remember { mutableStateOf(false) }
  var showHubModal by remember { mutableStateOf(false) }
  var showLedgerModal by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val workbenchTabs = listOf(
    "Basic", "Travel", "Bikes", "Hotel", "Food",
    "Explore", "Tickets", "Itinerary", "Packing", "Members", "Analytics",
  )

  fun jumpToWorkbench(tabIndex: Int) {
    workbenchTabIdx = tabIndex
    isWorkbenchMode = true
  }

  Scaffold(
    topBar = {
      Column {
        TopAppBar(
          title = { Text(if (isWorkbenchMode) "Workbench • ${workbenchTabs[workbenchTabIdx]}" else "Tour Details", fontWeight = FontWeight.Bold) },
          navigationIcon = {
            IconButton(onClick = { if (isWorkbenchMode) isWorkbenchMode = false else onBack() }) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          },
          actions = {
            if (tours.size > 1) {
              IconButton(
                enabled = pagerState.currentPage > 0,
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
              ) { Icon(Icons.Default.ChevronLeft, contentDescription = "Previous tour") }
              IconButton(
                enabled = pagerState.currentPage < tours.lastIndex,
                onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
              ) { Icon(Icons.Default.ChevronRight, contentDescription = "Next tour") }
            }
          },
        )
        RiderDivider()
      }
    },
    bottomBar = {
      if (isWorkbenchMode) {
        Column {
          RiderDivider()
          Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.sm),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              OutlinedButton(
                enabled = workbenchTabIdx > 0,
                onClick = { workbenchTabIdx-- },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) { Text("Previous") }
              Text("${workbenchTabIdx + 1} / ${workbenchTabs.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.CenterVertically))
              Button(
                onClick = {
                  if (workbenchTabIdx < workbenchTabs.lastIndex) workbenchTabIdx++
                  else isWorkbenchMode = false
                },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) { Text(if (workbenchTabIdx < workbenchTabs.lastIndex) "Next" else "Done") }
            }
          }
        }
      }
    },
  ) { innerPadding ->
    HorizontalPager(
      state = pagerState,
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) { pageIndex ->
      val tour = tours[pageIndex]
      val tourReadOnly = tour.status == TourStatus.COMPLETED || tour.status == TourStatus.CANCELLED

      if (!isWorkbenchMode) {
        HeroOverviewPage(
          tour = tour,
          isReadOnly = tourReadOnly,
          onStatusChange = { newStatus ->
            scope.launch { repository.updateTour(tour.id) { it.copy(status = newStatus) } }
          },
          onJumpWorkbench = ::jumpToWorkbench,
          onOpenShare = { showShareModal = true },
          onOpenHub = { showHubModal = true },
          onOpenLiveRide = { onOpenLiveRide(tour.id) },
          onOpenMap = { onOpenMap(tour.id) },
          onOpenLedger = { showLedgerModal = true },
          onOpenDelete = { showDeleteConfirm = true },
        )
      } else {
        WorkbenchView(
          repository = repository,
          tour = tour,
          isReadOnly = tourReadOnly,
          tabs = workbenchTabs,
          selectedTab = workbenchTabIdx,
          onSelectTab = { workbenchTabIdx = it },
          onUpdateTour = { transform -> scope.launch { repository.updateTour(tour.id, transform) } },
          onOpenDirections = { lat, lng, name -> ShareIntents.openGoogleMapsDirections(context, lat, lng, name, tour.transitMode) },
        )
      }
    }
  }

  if (showShareModal) {
    TourShareDetailsSheet(tour = currentTour, onDismiss = { showShareModal = false })
  }
  if (showHubModal) {
    TourSharingHubSheet(
      tour = currentTour,
      onUpdateCloudShare = { cfg ->
        scope.launch { repository.updateTour(currentTour.id) { it.copy(cloudShare = cfg) } }
      },
      onUpdateMemberPhone = { memberId, phone ->
        scope.launch {
          repository.updateTour(currentTour.id) { t ->
            t.copy(members = t.members.map { if (it.id == memberId) it.copy(phone = phone) else it })
          }
        }
      },
      onDismiss = { showHubModal = false },
    )
  }
  if (showLedgerModal) {
    val currentUser by repository.currentUser.collectAsState()
    val activeGroup by repository.activeGroup.collectAsState()
    val isGroupAdmin = GroupPermissions.canManageGroupContent(currentUser, activeGroup) || currentUser?.role == UserRole.ADMIN
    TourLedgerSheet(
      tour = currentTour,
      isReadOnly = isReadOnly,
      viewerId = currentUser?.id,
      isGroupAdmin = isGroupAdmin,
      onSetParticipantDue = { memberId, memberName, amountDueInr, isWaived ->
        scope.launch { repository.setParticipantDue(currentTour.id, memberId, memberName, amountDueInr, isWaived) }
      },
      onRecordManualPayment = { memberId, memberName, amountInr, dateIso, method, notes ->
        scope.launch { repository.recordManualPayment(currentTour.id, memberId, memberName, amountInr, dateIso, method, notes) }
      },
      onVoidManualPayment = { paymentId, reason ->
        scope.launch { repository.voidManualPayment(currentTour.id, paymentId, reason) }
      },
      onAddTransaction = { tx ->
        scope.launch {
          if (tx.syncToPersonalExpense) repository.syncPersonalExpenseFromLedger(currentTour.id, tx)
          repository.updateTour(currentTour.id) { it.copy(ledger = listOf(tx) + it.ledger) }
        }
      },
      onDeleteTransaction = { txId ->
        scope.launch {
          repository.removePersonalExpenseForTx(txId)
          repository.updateTour(currentTour.id) { it.copy(ledger = it.ledger.filterNot { tx -> tx.id == txId }) }
        }
      },
      onDismiss = { showLedgerModal = false },
    )
  }
  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text("Delete \"${currentTour.title}\"?") },
      text = { Text("Soft-deletes this tour and cleans up linked personal expense logs.") },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              repository.softDeleteTour(currentTour.id)
              showDeleteConfirm = false
              onBack()
            }
          },
        ) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun HeroOverviewPage(
  tour: Tour,
  isReadOnly: Boolean,
  onStatusChange: (TourStatus) -> Unit,
  onJumpWorkbench: (Int) -> Unit,
  onOpenShare: () -> Unit,
  onOpenHub: () -> Unit,
  onOpenLiveRide: () -> Unit,
  onOpenMap: () -> Unit,
  onOpenLedger: () -> Unit,
  onOpenDelete: () -> Unit,
) {
  val (days, nights) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  val budget = TourPlanningEngine.computeBudgetSummary(tour)
  val pendingActions = remember(tour) { TourPlanningEngine.computePendingActions(tour) }
  val bookedTravel = tour.travelLegs.count { it.bookingStatus == BookingStatus.CONFIRMED || it.bookingStatus == BookingStatus.ALREADY_BOOKED }
  val bookedHotels = tour.hotels.count { it.bookingStatus == BookingStatus.CONFIRMED || it.bookingStatus == BookingStatus.ALREADY_BOOKED }

  val dip = 88.dp
  val inverseSwoopShape = remember {
    object : Shape {
      override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
          val dipPx = density.run { dip.toPx() }
          moveTo(0f, 0f)
          lineTo(size.width, 0f)
          lineTo(size.width, size.height - dipPx)
          cubicTo(
            size.width * 0.55f, size.height - dipPx,
            size.width * 0.45f, size.height,
            0f, size.height,
          )
          close()
        }
        return Outline.Generic(path)
      }
    }
  }

  val curveNodes = remember(tour, budget, bookedTravel, bookedHotels) {
    listOf(
      ScrollableCurveNode("Member", "${tour.members.size} of ${tour.capacity} Persons", Icons.Default.People, 9),
      ScrollableCurveNode("Total Est", formatInr(budget.totalInr), Icons.Default.AccountBalanceWallet, 10),
      ScrollableCurveNode("Person Est", formatInr(budget.perPersonInr), Icons.Default.Payments, 10),
      ScrollableCurveNode("Lodging", formatInr(budget.lodgingInr), Icons.Default.Hotel, 3),
      ScrollableCurveNode("Food", formatInr(budget.foodInr), Icons.Default.Restaurant, 4),
      ScrollableCurveNode("Travel", formatInr(budget.travelInr), Icons.Default.DirectionsCar, 1),
      ScrollableCurveNode("Other", formatInr(budget.otherInr), Icons.AutoMirrored.Filled.ReceiptLong, 10),
      ScrollableCurveNode("Travel Legs", "$bookedTravel of ${tour.travelLegs.size} Booked", Icons.Default.FlightTakeoff, 1),
      ScrollableCurveNode("Hotels", "$bookedHotels of ${tour.hotels.size} Booked", Icons.Default.KingBed, 3),
    )
  }

  LazyColumn(
    contentPadding = PaddingValues(bottom = RiderSpacing.xl),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    // Inverse S-Curve Swoop Hero Header + Floating FluidBlob Pebble Actions (matching my-planner)
    item {
      Box(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(290.dp),
        ) {
          Surface(
            modifier = Modifier.fillMaxSize().border(2.dp, Color(0xFFC0C0C0), inverseSwoopShape),
            shape = inverseSwoopShape,
            color = Color.Transparent,
          ) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex)))),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Brush.verticalGradient(listOf(Color.Black.copy(0.2f), Color.Black.copy(0.72f)))),
              )
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                BadgeChip("☀ ${tour.weatherSummary}", Color.Black.copy(0.45f), Color.White)
                StatusPill(tour.status)
              }
              Column(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .fillMaxWidth()
                  .padding(start = 16.dp, bottom = 34.dp, end = 24.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(tour.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.LocationOn, null, tint = Color.White.copy(0.9f), modifier = Modifier.size(16.dp))
                  Text("${tour.origin} → ${tour.destination}", color = Color.White.copy(0.92f), fontSize = 14.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.Schedule, null, tint = Color.White.copy(0.9f), modifier = Modifier.size(16.dp))
                  Text("${days}D | ${nights}N • ${tour.startDateIso} to ${tour.endDateIso}", color = Color.White.copy(0.92f), fontSize = 13.sp)
                }
                if (isReadOnly) {
                  BadgeChip("READ-ONLY LOCK (${tour.status.displayName})", Color.Black.copy(0.65f), Color.White)
                }
              }
            }
          }

          // Multi-stroke metallic swoop border
          Canvas(modifier = Modifier.fillMaxSize()) {
            val dipPx = dip.toPx()
            val curvePath = Path().apply {
              moveTo(size.width, size.height - dipPx)
              cubicTo(
                size.width * 0.55f, size.height - dipPx,
                size.width * 0.45f, size.height,
                0f, size.height,
              )
            }
            val topPath = Path().apply { addPath(curvePath, Offset(0f, -3.dp.toPx())) }
            val middlePath = Path().apply { addPath(curvePath, Offset(0f, 1.dp.toPx())) }
            drawPath(
              path = topPath,
              brush = Brush.horizontalGradient(
                0.0f to Color(0xFFB0B0B0),
                0.2f to Color(0xFFF5F5F5),
                0.5f to Color(0xFF808080),
                0.8f to Color(0xFFFFFFFF),
                1.0f to Color(0xFF9E9E9E),
              ),
              style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
            )
            drawPath(path = middlePath, color = Color(0xFF333333), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
          }
        }

        // Organic FluidBlobButton Pebble Strip anchored to the curve right edge
        Row(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = 204.dp, end = 10.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FluidBlobButton(Icons.Default.Share, "Share", FluidBlobTheme.WHATSAPP_GREEN, 42.dp, onOpenShare)
          FluidBlobButton(Icons.Default.Edit, "Workbench", FluidBlobTheme.BLUE_OCEAN, 42.dp) { onJumpWorkbench(0) }
          FluidBlobButton(Icons.Default.Navigation, "Live Ride", FluidBlobTheme.NAV_INDIGO, 42.dp, onOpenLiveRide)
          FluidBlobButton(Icons.Default.AccountBalanceWallet, "Ledger", FluidBlobTheme.SUNSET_EXPENSE, 42.dp, onOpenLedger)
          FluidBlobButton(Icons.Default.Delete, "Delete", FluidBlobTheme.CRIMSON_RED, 42.dp, onOpenDelete)
        }
      }
    }

    // Curved Hexagon Infographic Scroller (matching my-planner ScrollableCurveInfographicCard)
    item {
      ScrollableCurveInfographicCard(
        options = curveNodes,
        onNodeClick = { node -> node.targetTab?.let(onJumpWorkbench) },
        modifier = Modifier.padding(horizontal = RiderSpacing.xs),
      )
    }

    // Secondary Map & Cloud Hub + Status Switcher Card
    item {
      Column(modifier = Modifier.padding(horizontal = RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
        Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs), modifier = Modifier.fillMaxWidth()) {
          FilledTonalButton(
            onClick = onOpenMap,
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.Map, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Route Map")
          }
          FilledTonalButton(
            onClick = onOpenHub,
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Default.CloudDone, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Cloud Hub")
          }
        }

        RiderHairlineCard(radius = RiderRadii.lg, elevation = 1.dp) {
          Column(modifier = Modifier.padding(RiderSpacing.sm), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            Text("Tour Status", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(TourStatus.entries) { st ->
                FilterChip(
                  selected = tour.status == st,
                  onClick = { onStatusChange(st) },
                  label = { Text(st.displayName) },
                )
              }
            }
          }
        }
      }
    }

    // Pending Actions Card
    if (pendingActions.isNotEmpty()) {
      item {
        Column(modifier = Modifier.padding(horizontal = RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
          Text("Pending Actions (${pendingActions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          pendingActions.forEach { act ->
            RiderHairlineCard(
              onClick = {
                val targetTab = when (act.target) {
                  PendingActionTarget.HOTEL -> 3
                  PendingActionTarget.PACKING -> 8
                  PendingActionTarget.MEMBERS -> 9
                  PendingActionTarget.ITINERARY -> 7
                  PendingActionTarget.BIKES -> 2
                }
                onJumpWorkbench(targetTab)
              },
              radius = RiderRadii.md,
              elevation = 1.dp,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(act.title, fontWeight = FontWeight.Bold)
                  Text(act.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (act.isUrgent) {
                  BadgeChip("URGENT", RiderCrimson.copy(alpha = 0.18f), RiderCrimson)
                }
                Icon(Icons.Default.ChevronRight, null)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionBtn(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = color.copy(alpha = 0.14f),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(icon, null, tint = color)
      Spacer(Modifier.height(4.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
    }
  }
}

@Composable
private fun WorkbenchView(
  repository: RiderRepository,
  tour: Tour,
  isReadOnly: Boolean,
  tabs: List<String>,
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  onUpdateTour: ((Tour) -> Tour) -> Unit,
  onOpenDirections: (Double, Double, String) -> Unit,
) {
  val context = LocalContext.current
  val users by repository.users.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()
  var selectedItineraryDay by remember(tour.id) { mutableIntStateOf(1) }
  var selectedPackingFilter by remember { mutableStateOf("All") }
  var memberError by remember(tour.id) { mutableStateOf<String?>(null) }
  var showAddMemberPicker by remember { mutableStateOf(false) }

  Column(modifier = Modifier.fillMaxSize()) {
    LazyRow(
      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(tabs.indices.toList()) { idx ->
        val done = when (idx) {
          0 -> tour.title.isNotBlank()
          1 -> tour.travelLegs.isNotEmpty()
          2 -> tour.bikeAssignments.isNotEmpty() || tour.transitMode != TransitMode.BIKE
          3 -> tour.hotels.any { it.bookingStatus == BookingStatus.CONFIRMED }
          4 -> tour.meals.isNotEmpty()
          5 -> tour.spots.isNotEmpty()
          6 -> tour.tickets.isNotEmpty() || tour.transitMode == TransitMode.BIKE
          7 -> tour.itinerary.isNotEmpty()
          8 -> tour.packingList.isNotEmpty() && tour.packingList.all { it.isPacked }
          9 -> tour.members.size >= 2
          else -> true
        }
        FilterChip(
          selected = selectedTab == idx,
          onClick = { onSelectTab(idx) },
          label = { Text("${tabs[idx]}${if (done) " ✓" else ""}") },
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      when (selectedTab) {
        // 0: Basic (700ms debounce auto-save + shift itinerary dates)
        0 -> item {
          var titleText by remember(tour.id) { mutableStateOf(tour.title) }
          var destText by remember(tour.id) { mutableStateOf(tour.destination) }
          var guidelinesText by remember(tour.id) { mutableStateOf(tour.guidelines) }
          var showShiftPrompt by remember { mutableStateOf(false) }

          LaunchedEffect(titleText, destText, guidelinesText) {
            if (!isReadOnly && (titleText != tour.title || destText != tour.destination || guidelinesText != tour.guidelines)) {
              delay(700L)
              onUpdateTour { it.copy(title = titleText, destination = destText, guidelines = guidelinesText) }
            }
          }

          OutlinedTextField(value = titleText, onValueChange = { if (!isReadOnly) titleText = it }, label = { Text("Tour Title (Auto-saves 700ms)") }, modifier = Modifier.fillMaxWidth(), enabled = !isReadOnly)
          Spacer(Modifier.height(8.dp))
          OutlinedTextField(value = destText, onValueChange = { if (!isReadOnly) destText = it }, label = { Text("Destination") }, modifier = Modifier.fillMaxWidth(), enabled = !isReadOnly)
          Spacer(Modifier.height(8.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Dates: ${tour.startDateIso} → ${tour.endDateIso}", fontWeight = FontWeight.SemiBold)
            if (!isReadOnly) {
              OutlinedButton(onClick = { showShiftPrompt = true }) { Text("Shift +1 Day") }
            }
          }
          Spacer(Modifier.height(8.dp))
          OutlinedTextField(value = guidelinesText, onValueChange = { if (!isReadOnly) guidelinesText = it }, label = { Text("Ride / Tour Guidelines") }, modifier = Modifier.fillMaxWidth(), minLines = 3, enabled = !isReadOnly)

          if (showShiftPrompt) {
            AlertDialog(
              onDismissRequest = { showShiftPrompt = false },
              title = { Text("Shift Tour Dates by +1 Day?") },
              text = { Text("Optionally shift itinerary & hotel dates along with the new start date.") },
              confirmButton = {
                Button(onClick = {
                  val s = LocalDate.parse(tour.startDateIso).plusDays(1)
                  val e = LocalDate.parse(tour.endDateIso).plusDays(1)
                  onUpdateTour { it.copy(startDateIso = s.toString(), endDateIso = e.toString()) }
                  showShiftPrompt = false
                }) { Text("Shift Dates") }
              },
              dismissButton = { TextButton(onClick = { showShiftPrompt = false }) { Text("Cancel") } },
            )
          }
        }

        // 1: Travel
        1 -> {
          items(tour.travelLegs, key = { it.id }) { leg ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${leg.from} → ${leg.to}", fontWeight = FontWeight.Bold)
                Text("${leg.mode.displayName} (${leg.travelClass}) • ${leg.distanceKm} km • ${leg.durationMinutes / 60}h ${leg.durationMinutes % 60}m")
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("Fare: ${formatInr(leg.fareInr)}", color = RiderTeal, fontWeight = FontWeight.Bold)
                  AssistChip(
                    onClick = {
                      if (!isReadOnly) {
                        val next = if (leg.bookingStatus == BookingStatus.CONFIRMED) BookingStatus.NOT_BOOKED else BookingStatus.CONFIRMED
                        onUpdateTour { t -> t.copy(travelLegs = t.travelLegs.map { if (it.id == leg.id) it.copy(bookingStatus = next) else it }) }
                      }
                    },
                    label = { Text(leg.bookingStatus.displayName) },
                  )
                }
              }
            }
          }
        }

        // 2: Bikes (DL/Insurance/PUC compliance + masking)
        2 -> {
          items(tour.bikeAssignments, key = { it.id }) { bike ->
            val rider = tour.members.firstOrNull { it.id == bike.riderMemberId }
            val pillion = tour.members.firstOrNull { it.id == bike.pillionMemberId }
            var unmask by remember { mutableStateOf(false) }

            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("${bike.makeModel} • ${bike.registrationNumber}", fontWeight = FontWeight.Bold)
                  IconButton(onClick = { unmask = !unmask }, modifier = Modifier.size(24.dp)) {
                    Icon(if (unmask) Icons.Default.Visibility else Icons.Default.VisibilityOff, null)
                  }
                }
                Text("Rider: ${rider?.name ?: "Unassigned"} | Pillion: ${pillion?.name ?: "Solo"}")
                if (rider != null) {
                  Text(
                    "DL: ${if (unmask) rider.dlNumber else CryptoStore.maskSensitive(rider.dlNumber)} (Exp ${rider.dlExpiryIso.ifBlank { "N/A" }})",
                    style = MaterialTheme.typography.bodySmall,
                  )
                  Text(
                    "Policy: ${if (unmask) rider.insurancePolicyNo else CryptoStore.maskSensitive(rider.insurancePolicyNo)}",
                    style = MaterialTheme.typography.bodySmall,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ComplianceBadge("DL", rider.dlExpiryIso)
                    ComplianceBadge("Insurance", rider.insuranceExpiryIso)
                    ComplianceBadge("PUC", rider.pucExpiryIso)
                  }
                }
              }
            }
          }
        }

        // 3: Hotel
        3 -> {
          items(tour.hotels, key = { it.id }) { hotel ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(hotel.hotelName, fontWeight = FontWeight.Bold)
                  StatusBadgeText(hotel.bookingStatus)
                }
                Text("${hotel.roomType.displayName} • ${hotel.roomCount} rooms • ${hotel.nights} nights • ${hotel.mealPlan.code}")
                Text("Rate: ${formatInr(hotel.nightlyRateInr)}/night • Location: ${hotel.location}")
                if (!isReadOnly) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(BookingStatus.CONFIRMED, BookingStatus.PENDING, BookingStatus.NOT_BOOKED, BookingStatus.CANCELLED).forEach { st ->
                      FilterChip(
                        selected = hotel.bookingStatus == st,
                        onClick = {
                          onUpdateTour { t -> t.copy(hotels = t.hotels.map { if (it.id == hotel.id) it.copy(bookingStatus = st) else it }) }
                        },
                        label = { Text(st.displayName) },
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // 4: Food
        4 -> {
          val byDay = tour.meals.groupBy { it.dayNumber }
          byDay.forEach { (day, list) ->
            item { Text("Day $day Meals", fontWeight = FontWeight.Bold, color = RiderTeal) }
            items(list, key = { it.id }) { meal ->
              OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                  Column {
                    Text(meal.slot.displayName, fontWeight = FontWeight.SemiBold)
                    Text(meal.venueOrNotes, style = MaterialTheme.typography.bodySmall)
                  }
                  Text(if (meal.coveredByHotelPlan) "In Stay Plan" else formatInr(meal.costInr), fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        // 5: Explore
        5 -> {
          items(tour.spots, key = { it.id }) { spot ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(spot.name, fontWeight = FontWeight.Bold)
                  Text("★ ${spot.rating} • Ticket ${formatInr(spot.ticketPriceInr)}", color = RiderAmber, fontWeight = FontWeight.SemiBold)
                }
                Text(spot.description, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(onClick = { onOpenDirections(spot.lat, spot.lng, spot.name) }) {
                    Icon(Icons.Default.Directions, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Directions")
                  }
                  if (!isReadOnly) {
                    FilledTonalButton(
                      onClick = {
                        val added = ItineraryActivity(UUID.randomUUID().toString(), spot.assignedDay, "10:30 AM", "Explore: ${spot.name}", ActivityCategory.SIGHTSEEING, spot.description, spot.id)
                        onUpdateTour { it.copy(itinerary = it.itinerary + added) }
                      },
                    ) { Text("Add to Day ${spot.assignedDay}") }
                  }
                }
              }
            }
          }
        }

        // 6: Tickets
        6 -> {
          if (tour.tickets.isEmpty()) {
            item { Text("No transit tickets attached (Bike/Self-drive tour or not added yet).") }
          } else {
            items(tour.tickets, key = { it.id }) { tk ->
              OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("${tk.carrier} • ${tk.serviceNumber}", fontWeight = FontWeight.Bold)
                  Text("PNR: ${CryptoStore.maskSensitive(tk.pnr)} • Class: ${tk.travelClass}")
                  Text("Boarding: ${tk.boardingPoint} (${tk.gateOrPlatform})")
                  Text("Seats: ${tk.seatAllocations.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }
        }

        // 7: Itinerary
        7 -> {
          val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
          item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items((1..days).toList()) { d ->
                FilterChip(selected = selectedItineraryDay == d, onClick = { selectedItineraryDay = d }, label = { Text("Day $d") })
              }
            }
          }
          val dayActivities = tour.itinerary.filter { it.dayNumber == selectedItineraryDay }
          items(dayActivities, key = { it.id }) { act ->
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Checkbox(
                    checked = act.isCompleted,
                    enabled = !isReadOnly,
                    onCheckedChange = { done ->
                      onUpdateTour { t -> t.copy(itinerary = t.itinerary.map { if (it.id == act.id) it.copy(isCompleted = done) else it }) }
                    },
                  )
                  Column {
                    Text("${act.timeSlot} — ${act.title}", fontWeight = FontWeight.Bold)
                    Text("${act.category.displayName} ${act.notes}", style = MaterialTheme.typography.bodySmall)
                  }
                }
              }
            }
          }
        }

        // 8: Packing
        8 -> {
          val total = tour.packingList.size.coerceAtLeast(1)
          val packed = tour.packingList.count { it.isPacked }
          val pct = ((packed * 100f) / total).toInt()
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Packing Progress: $pct% ($packed/${tour.packingList.size})", fontWeight = FontWeight.Bold)
              if (!isReadOnly) {
                FilledTonalButton(onClick = {
                  val suggested = TourPlanningEngine.suggestPackingList(tour.transitMode, tour.theme)
                  val existingNames = tour.packingList.map { it.name.lowercase() }.toSet()
                  val merged = tour.packingList + suggested.filter { it.name.lowercase() !in existingNames }
                  onUpdateTour { it.copy(packingList = merged) }
                }) { Text("AI Suggest") }
              }
            }
            LinearProgressIndicator(progress = { packed.toFloat() / total }, modifier = Modifier.fillMaxWidth().height(8.dp))
            Spacer(Modifier.height(6.dp))
            val cats = listOf("All") + tour.packingList.map { it.category }.distinct()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(cats) { c ->
                FilterChip(selected = selectedPackingFilter == c, onClick = { selectedPackingFilter = c }, label = { Text(c) })
              }
            }
          }
          val visibleItems = tour.packingList.filter { selectedPackingFilter == "All" || it.category == selectedPackingFilter }
          items(visibleItems, key = { it.id }) { p ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !isReadOnly) {
                  onUpdateTour { t -> t.copy(packingList = t.packingList.map { if (it.id == p.id) it.copy(isPacked = !it.isPacked) else it }) }
                }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = p.isPacked,
                enabled = !isReadOnly,
                onCheckedChange = { chk ->
                  onUpdateTour { t -> t.copy(packingList = t.packingList.map { if (it.id == p.id) it.copy(isPacked = chk) else it }) }
                },
              )
              Column {
                Text(p.name, fontWeight = FontWeight.Medium)
                Text(p.category, style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }

        // 9: Members
        9 -> {
          val poolTotal = tour.members.sumOf { it.initialFundContributionInr }
          item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(0.45f))) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Enrolled: ${tour.members.size} / ${tour.capacity} riders", fontWeight = FontWeight.Bold)
                  Text("Initial Pool: ${formatInr(poolTotal)}", style = MaterialTheme.typography.bodySmall)
                }
                if (!isReadOnly) {
                  FilledTonalButton(onClick = { showAddMemberPicker = !showAddMemberPicker; memberError = null }) {
                    Text(if (showAddMemberPicker) "Done" else "+ Add Member")
                  }
                }
              }
            }
          }
          memberError?.let { err ->
            item {
              Text(err, color = RiderCrimson, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
          }
          if (showAddMemberPicker && !isReadOnly) {
            item {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(users, key = { it.id }) { candidate ->
                  val alreadyIn = tour.members.any { it.id == candidate.id }
                  AssistChip(
                    onClick = {
                      scope.launch {
                        val res = repository.addParticipantToTour(tour.id, candidate)
                        res.onSuccess {
                          memberError = null
                          showAddMemberPicker = false
                        }.onFailure { memberError = it.message }
                      }
                    },
                    label = { Text(if (alreadyIn) "${candidate.name} (In)" else "+ ${candidate.name}") },
                  )
                }
              }
            }
          }
          items(tour.members, key = { it.id }) { m ->
            val acceptColor = when (m.acceptanceStatus) {
              ParticipantAcceptanceStatus.ACCEPTED -> RiderEmerald
              ParticipantAcceptanceStatus.INVITED -> RiderAmber
              ParticipantAcceptanceStatus.DECLINED -> RiderCrimson
            }
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${m.name} [${m.role.displayName}]", fontWeight = FontWeight.Bold)
                    Text("Pool: ${formatInr(m.initialFundContributionInr)} • ${m.phone}", style = MaterialTheme.typography.bodySmall)
                  }
                  BadgeChip(m.acceptanceStatus.label, acceptColor.copy(alpha = 0.16f), acceptColor)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  TextButton(onClick = {
                    ShareIntents.shareFormattedToWhatsApp(context, "Live Link for ${m.name}: https://rider.app/live/${tour.cloudShare.shareId}?member=${m.liveLinkToken}")
                  }) { Text("Share Link") }
                  if (!isReadOnly && currentUser?.id == m.id && m.acceptanceStatus != ParticipantAcceptanceStatus.ACCEPTED) {
                    FilledTonalButton(onClick = {
                      scope.launch { repository.respondToTourInvite(tour.id, m.id, ParticipantAcceptanceStatus.ACCEPTED) }
                    }) { Text("Accept") }
                  }
                  if (!isReadOnly && currentUser?.id == m.id && m.acceptanceStatus != ParticipantAcceptanceStatus.DECLINED) {
                    OutlinedButton(onClick = {
                      scope.launch { repository.respondToTourInvite(tour.id, m.id, ParticipantAcceptanceStatus.DECLINED) }
                    }) { Text("Decline") }
                  }
                }
              }
            }
          }
        }

        // 10: Expense Analytics
        10 -> {
          val b = TourPlanningEngine.computeBudgetSummary(tour)
          item {
            Card(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Expense Analytics Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                AnalyticsBar("Travel", b.travelInr, b.travelPct, RiderTeal)
                AnalyticsBar("Hotel / Lodging", b.lodgingInr, b.lodgingPct, Color(0xFF7C3AED))
                AnalyticsBar("Food & Dining", b.foodInr, b.foodPct, RiderAmber)
                AnalyticsBar("Other / Spots", b.otherInr, b.otherPct, RiderEmerald)
                HorizontalDivider()
                Text("Total Tour Estimate: ${formatInr(b.totalInr)} (${formatInr(b.perPersonInr)}/person)", fontWeight = FontWeight.Bold)
                if (!isReadOnly) {
                  var miscTitle by remember { mutableStateOf("") }
                  var miscAmount by remember { mutableStateOf("") }
                  var syncPersonal by remember { mutableStateOf(false) }
                  HorizontalDivider()
                  Text("Add Custom Miscellaneous Expense", fontWeight = FontWeight.SemiBold)
                  OutlinedTextField(value = miscTitle, onValueChange = { miscTitle = it }, label = { Text("Item (e.g. Ferry / Permit)") }, modifier = Modifier.fillMaxWidth())
                  OutlinedTextField(value = miscAmount, onValueChange = { miscAmount = it }, label = { Text("Amount (₹)") }, modifier = Modifier.fillMaxWidth())
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = syncPersonal, onCheckedChange = { syncPersonal = it })
                    Text("Sync to Personal Expense")
                  }
                  Button(
                    onClick = {
                      val amt = miscAmount.toIntOrNull() ?: 0
                      if (amt > 0 && miscTitle.isNotBlank()) {
                        val tx = LedgerTransaction(
                          id = "tx_${UUID.randomUUID().toString().take(8)}",
                          title = miscTitle.trim(),
                          amountInr = amt,
                          type = LedgerEntryType.SELF_PAID,
                          expenseCategory = ExpenseCategory.OTHER,
                          memberId = tour.members.firstOrNull()?.id ?: "u_admin",
                          timestampEpochMs = System.currentTimeMillis(),
                          syncToPersonalExpense = syncPersonal,
                        )
                        onUpdateTour { it.copy(ledger = listOf(tx) + it.ledger) }
                        miscTitle = ""
                        miscAmount = ""
                      }
                    },
                  ) { Text("Add Expense") }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ComplianceBadge(label: String, expiryIso: String) {
  val status = runCatching {
    val exp = LocalDate.parse(expiryIso)
    val days = ChronoUnit.DAYS.between(LocalDate.now(), exp)
    when {
      days < 0 -> "EXPIRED" to RiderCrimson
      days <= 30 -> "SOON" to RiderAmber
      else -> "OK" to RiderEmerald
    }
  }.getOrDefault("N/A" to Color.Gray)

  BadgeChip("$label: ${status.first}", status.second.copy(alpha = 0.18f), status.second)
}

@Composable
private fun StatusBadgeText(status: BookingStatus) {
  val color = when (status) {
    BookingStatus.CONFIRMED, BookingStatus.ALREADY_BOOKED -> RiderEmerald
    BookingStatus.PENDING, BookingStatus.RESERVED -> RiderAmber
    BookingStatus.NOT_BOOKED -> Color.Gray
    BookingStatus.CANCELLED -> RiderCrimson
  }
  BadgeChip(status.displayName, color.copy(alpha = 0.18f), color)
}

@Composable
private fun AnalyticsBar(label: String, amountInr: Int, pct: Int, color: Color) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, fontWeight = FontWeight.Medium)
      Text("${formatInr(amountInr)} ($pct%)", fontWeight = FontWeight.Bold, color = color)
    }
    LinearProgressIndicator(
      progress = { (pct / 100f).coerceIn(0f, 1f) },
      color = color,
      modifier = Modifier.fillMaxWidth().height(8.dp),
    )
  }
}
