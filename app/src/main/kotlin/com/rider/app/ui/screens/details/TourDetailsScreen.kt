package com.rider.app.ui.screens.details

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.rider.app.core.model.GroupPermissions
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
import com.rider.app.core.platform.HealthSeverity
import com.rider.app.core.platform.PlaceSuggestion
import com.rider.app.core.platform.ShareIntents
import com.rider.app.core.platform.TourHealthDiagnosticEngine
import com.rider.app.core.security.CryptoStore
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.FluidBlobButton
import com.rider.app.ui.components.FluidBlobTheme
import com.rider.app.ui.components.MilestoneRouteStrip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderPrimaryButton
import com.rider.app.ui.components.ScrollableCurveInfographicCard
import com.rider.app.ui.components.ScrollableCurveNode
import com.rider.app.ui.components.StatusPill
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.ChampagnePearlCanvas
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
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val canManageTour = com.rider.app.core.model.GroupPermissions.isGroupAdmin(currentUser, activeGroup)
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
  var showBudgetModal by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }

  val workbenchTabs = listOf(
    "Basic", "Travel", "Bikes", "Hotel", "Food",
    "Explore", "Tickets", "Itinerary", "Packing", "Members", "Analytics",
  )

  fun jumpToWorkbench(tabIndex: Int) {
    workbenchTabIdx = tabIndex
    isWorkbenchMode = true
  }

  val sheetFieldColors = detailsFieldColors()

  Box(modifier = Modifier.fillMaxSize()) {
    ChampagnePearlCanvas()
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        Column {
          TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White.copy(alpha = 0.88f)),
            title = {
              Text(
                text = if (isWorkbenchMode) "Edit • ${workbenchTabs[workbenchTabIdx]}" else "Tour Details",
                fontWeight = FontWeight.Bold,
                color = ChampagneGlassTokens.HeadingDark,
              )
            },
            navigationIcon = {
              IconButton(onClick = { if (isWorkbenchMode) isWorkbenchMode = false else onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChampagneGlassTokens.HeadingDark)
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
              IconButton(onClick = { showShareModal = true }) {
                Icon(Icons.Default.Share, contentDescription = "Share tour", tint = ChampagneGlassTokens.BronzeGold)
              }
              if (canManageTour) {
                Box {
                  IconButton(onClick = { showOverflowMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More tour actions")
                  }
                  DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                    DropdownMenuItem(
                      text = { Text(if (isWorkbenchMode) "View overview" else "Edit plan") },
                      leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                      onClick = {
                        showOverflowMenu = false
                        isWorkbenchMode = !isWorkbenchMode
                      },
                    )
                    DropdownMenuItem(
                      text = { Text("Delete tour", color = RiderCrimson) },
                      leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = RiderCrimson) },
                      onClick = {
                        showOverflowMenu = false
                        showDeleteConfirm = true
                      },
                    )
                  }
                }
              }
            },
          )
          HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
        }
      },
      bottomBar = {
        if (isWorkbenchMode) {
          Surface(color = Color.White.copy(alpha = 0.90f)) {
            Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
              HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  enabled = workbenchTabIdx > 0,
                  onClick = { workbenchTabIdx-- },
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) { Text("Previous", color = ChampagneGlassTokens.HeadingDark) }
                Text(
                  "${workbenchTabIdx + 1} / ${workbenchTabs.size}",
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = FontWeight.Bold,
                  color = ChampagneGlassTokens.BronzeGold,
                )
                Button(
                  onClick = {
                    if (workbenchTabIdx < workbenchTabs.lastIndex) workbenchTabIdx++
                    else isWorkbenchMode = false
                  },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGlassTokens.GoldButtonEnd,
                    contentColor = Color(0xFF0F172A),
                  ),
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) { Text(if (workbenchTabIdx < workbenchTabs.lastIndex) "Next" else "Done", fontWeight = FontWeight.Bold) }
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
      val tourReadOnly = TourLifecycleRules.isReadOnly(tour.status)

      if (!isWorkbenchMode) {
        HeroOverviewPage(
          tour = tour,
          isReadOnly = tourReadOnly,
          canManageTour = canManageTour,
          onStatusChange = { newStatus ->
            if (canManageTour) {
              scope.launch { repository.transitionTourStatus(tour.id, newStatus) }
            }
          },
          onJumpWorkbench = { tabIdx ->
            if (canManageTour) jumpToWorkbench(tabIdx)
          },
          onOpenShare = { showShareModal = true },
          onOpenHub = { showHubModal = true },
          onOpenLedger = { showLedgerModal = true },
          onOpenBudget = { showBudgetModal = true },
          onOpenLiveRide = { onOpenLiveRide(tour.id) },
          onOpenMap = { onOpenMap(tour.id) },
          onOpenDelete = { if (canManageTour) showDeleteConfirm = true },
        )
      } else {
        WorkbenchView(
          repository = repository,
          tour = tour,
          isReadOnly = tourReadOnly,
          canManageTour = canManageTour,
          tabs = workbenchTabs,
          selectedTab = workbenchTabIdx,
          onSelectTab = { workbenchTabIdx = it },
          onUpdateTour = { transform -> scope.launch { repository.updateTour(tour.id, transform) } },
          onSyncPersonalExpense = { tx -> scope.launch { repository.syncPersonalExpenseFromLedger(tour.id, tx) } },
          onOpenDirections = { lat, lng, name -> ShareIntents.openGoogleMapsDirections(context, lat, lng, name, tour.transitMode) },
          onOpenLedger = { showLedgerModal = true },
          onOpenBudget = { showBudgetModal = true },
        )
      }
    }
  }

  if (showShareModal) {
    TourShareDetailsSheet(tour = currentTour, onDismiss = { showShareModal = false })
  }
  if (showBudgetModal) {
    TourBudgetComparisonSheet(tour = currentTour, onDismiss = { showBudgetModal = false })
  }
  if (showLedgerModal) {
    TourLedgerSheet(
      tour = currentTour,
      isReadOnly = isReadOnly,
      viewerId = currentUser?.id,
      isGroupAdmin = canManageTour,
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
          repository.updateTour(currentTour.id) { it.copy(ledger = listOf(tx) + it.ledger) }
          if (tx.syncToPersonalExpense) repository.syncPersonalExpenseFromLedger(currentTour.id, tx)
        }
      },
      onDeleteTransaction = { txId ->
        scope.launch {
          repository.updateTour(currentTour.id) { it.copy(ledger = it.ledger.filterNot { tx -> tx.id == txId }) }
          repository.removePersonalExpenseForTx(txId)
        }
      },
      onDismiss = { showLedgerModal = false },
    )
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
  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Delete \"${currentTour.title}\"?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = { Text("Soft-deletes this tour and cleans up linked personal expense logs.", color = ChampagneGlassTokens.MutedSlate) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch {
              repository.softDeleteTour(currentTour.id)
              showDeleteConfirm = false
              onBack()
            }
          },
        ) { Text("Delete", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
  }
}

@Composable
private fun HeroOverviewPage(
  tour: Tour,
  isReadOnly: Boolean,
  canManageTour: Boolean,
  onStatusChange: (TourStatus) -> Unit,
  onJumpWorkbench: (Int) -> Unit,
  onOpenShare: () -> Unit,
  onOpenHub: () -> Unit,
  onOpenLedger: () -> Unit,
  onOpenBudget: () -> Unit,
  onOpenLiveRide: () -> Unit,
  onOpenMap: () -> Unit,
  onOpenDelete: () -> Unit,
) {
  val (days, nights) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  val budget = TourPlanningEngine.computeBudgetSummary(tour)
  val pendingActions = remember(tour) { TourPlanningEngine.computePendingActions(tour) }
  val healthIssues = remember(tour) { TourHealthDiagnosticEngine.checkTourHealth(tour) }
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
    // Clean Milestone Cover Card (no fixed-offset floating blobs that overlap large fonts)
    item {
      RiderHairlineCard(
        modifier = Modifier.padding(horizontal = RiderSpacing.md),
        radius = RiderRadii.lg,
      ) {
        Column {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex))))
              .padding(RiderSpacing.md),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                BadgeChip("☀ ${tour.weatherSummary}", Color.Black.copy(0.45f), Color.White)
                StatusPill(tour.status)
              }
              Text(tour.title, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.LocationOn, null, tint = Color.White.copy(0.9f), modifier = Modifier.size(16.dp))
                Text("${tour.origin} → ${tour.destination} • ${days}D | ${nights}N", color = Color.White.copy(0.92f), style = MaterialTheme.typography.bodySmall)
              }
              Text(
                "${tour.startDateIso} to ${tour.endDateIso}",
                color = Color.White.copy(0.86f),
                style = MaterialTheme.typography.labelMedium,
              )
              MilestoneRouteStrip(
                origin = tour.origin,
                viaStops = tour.viaStops,
                destination = tour.destination,
                onDarkSurface = true,
              )
              if (isReadOnly) {
                BadgeChip("READ-ONLY LOCK (${tour.status.displayName})", Color.Black.copy(0.65f), Color.White)
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
          ) {
            RiderPrimaryButton(
              text = if (tour.status == TourStatus.ACTIVE) "Start live ride" else "Live ride",
              icon = Icons.Default.Navigation,
              onClick = onOpenLiveRide,
              modifier = Modifier.weight(1f),
            )
            if (canManageTour) {
              OutlinedButton(
                onClick = { onJumpWorkbench(0) },
                shape = RoundedCornerShape(RiderRadii.pill),
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit plan")
              }
            }
          }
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

    // Secondary Map + Status Switcher Card (Admin only for status changes)
    item {
      Column(modifier = Modifier.padding(horizontal = RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
        FilledTonalButton(
          onClick = onOpenMap,
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(Icons.Default.Map, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Route Map")
        }

        // Quick Tools Strip (matching my-planner TourDetailsDialog 7-action dock)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          QuickActionBtn("Ledger", Icons.AutoMirrored.Filled.ReceiptLong, RiderTeal, Modifier.weight(1f), onOpenLedger)
          QuickActionBtn("Budget", Icons.Default.PieChart, ChampagneGlassTokens.BronzeGold, Modifier.weight(1f), onOpenBudget)
          QuickActionBtn("Live Hub", Icons.Default.ShareLocation, RiderEmerald, Modifier.weight(1f), onOpenHub)
          QuickActionBtn("Export", Icons.Default.PictureAsPdf, ChampagneGlassTokens.BronzeGold, Modifier.weight(1f), onOpenShare)
        }

        if (canManageTour) {
          RiderHairlineCard(radius = RiderRadii.lg, elevation = 1.dp) {
            Column(modifier = Modifier.padding(RiderSpacing.sm), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              Text("Tour Status", style = MaterialTheme.typography.labelLarge, color = ChampagneGlassTokens.HeadingDark, fontWeight = FontWeight.Bold)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TourStatus.entries) { st ->
                  val sel = tour.status == st
                  FilterChip(
                    selected = sel,
                    onClick = { onStatusChange(st) },
                    colors = detailsChipColors(),
                    border = detailsChipBorder(sel),
                    label = { Text(st.displayName) },
                  )
                }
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
          Text("Pending Actions (${pendingActions.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          pendingActions.forEach { act ->
            RiderHairlineCard(
              onClick = if (canManageTour) {
                {
                  val targetTab = when (act.target) {
                    PendingActionTarget.HOTEL -> 3
                    PendingActionTarget.PACKING -> 8
                    PendingActionTarget.MEMBERS -> 9
                    PendingActionTarget.ITINERARY -> 7
                    PendingActionTarget.BIKES -> 2
                  }
                  onJumpWorkbench(targetTab)
                }
              } else null,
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
                  Text(act.title, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text(act.subtitle, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                }
                if (act.isUrgent) {
                  BadgeChip("URGENT", RiderCrimson.copy(alpha = 0.18f), RiderCrimson)
                }
                if (canManageTour) {
                  Icon(Icons.Default.ChevronRight, null, tint = ChampagneGlassTokens.BronzeGold)
                }
              }
            }
          }
        }
      }
    }

    // Health Check Diagnostics Card (matching my-planner TourHealthAndSummaryHelper)
    if (healthIssues.isNotEmpty()) {
      item {
        Column(modifier = Modifier.padding(horizontal = RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
          Text("Tour Health Diagnostics (${healthIssues.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          healthIssues.forEach { issue ->
            val sevColor = when (issue.severity) {
              HealthSeverity.HIGH -> RiderCrimson
              HealthSeverity.MEDIUM -> RiderAmber
              HealthSeverity.INFO -> RiderTeal
            }
            RiderHairlineCard(
              onClick = { if (canManageTour) onJumpWorkbench(issue.targetTabIndex) },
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
                  Text(issue.title, fontWeight = FontWeight.Bold)
                  Text(issue.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                BadgeChip(issue.severity.name, sevColor.copy(alpha = 0.16f), sevColor)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionBtn(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  color: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = Color.White.copy(alpha = 0.85f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    shadowElevation = 2.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
      Spacer(Modifier.height(4.dp))
      Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, maxLines = 1)
    }
  }
}

@Composable
private fun WorkbenchView(
  repository: RiderRepository,
  tour: Tour,
  isReadOnly: Boolean,
  canManageTour: Boolean,
  tabs: List<String>,
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  onUpdateTour: ((Tour) -> Tour) -> Unit,
  onSyncPersonalExpense: (LedgerTransaction) -> Unit,
  onOpenDirections: (Double, Double, String) -> Unit,
  onOpenLedger: () -> Unit,
  onOpenBudget: () -> Unit,
) {
  val context = LocalContext.current
  val users by repository.users.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()
  val editLocked = isReadOnly || !canManageTour
  var selectedItineraryDay by remember(tour.id) { mutableIntStateOf(1) }
  var selectedPackingFilter by remember { mutableStateOf("All") }
  var memberError by remember(tour.id) { mutableStateOf<String?>(null) }
  var showAddMemberPicker by remember { mutableStateOf(false) }
  var showAddTravelDialog by remember { mutableStateOf(false) }
  var editingTravelLeg by remember { mutableStateOf<TravelLeg?>(null) }
  var showBikeDialog by remember { mutableStateOf(false) }
  var editingBike by remember { mutableStateOf<BikeAssignment?>(null) }
  var showAddHotelDialog by remember { mutableStateOf(false) }
  var editingHotel by remember { mutableStateOf<HotelStay?>(null) }
  var showAddMealDialog by remember { mutableStateOf(false) }
  var editingMeal by remember { mutableStateOf<MealItem?>(null) }
  var showAddSpotDialog by remember { mutableStateOf(false) }
  var editingSpot by remember { mutableStateOf<SightseeingSpot?>(null) }
  var showTicketDialog by remember { mutableStateOf(false) }
  var editingTicket by remember { mutableStateOf<TicketBooking?>(null) }
  var showAddItineraryDialog by remember { mutableStateOf(false) }
  var editingItinerary by remember { mutableStateOf<ItineraryActivity?>(null) }
  var showAddPackingDialog by remember { mutableStateOf(false) }
  var quickExpenseTarget by remember { mutableStateOf<ItineraryActivity?>(null) }
  var spotActionBanner by remember { mutableStateOf<String?>(null) }
  val fieldColors = detailsFieldColors()
  val chipColors = detailsChipColors()

  Column(modifier = Modifier.fillMaxSize()) {
    // Sleek Single-Row Workbench Pill Strip
    Surface(color = Color.White.copy(alpha = 0.78f), modifier = Modifier.fillMaxWidth()) {
      Column {
        LazyRow(
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(tabs.size) { idx ->
            val selected = selectedTab == idx
            Surface(
              onClick = { onSelectTab(idx) },
              shape = RoundedCornerShape(999.dp),
              color = if (selected) ChampagneGlassTokens.AmberPillBg else Color.White.copy(alpha = 0.85f),
              border = BorderStroke(
                1.dp,
                if (selected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
              ),
            ) {
              Text(
                text = tabs[idx],
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                maxLines = 1,
              )
            }
          }
        }
        HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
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
          var shiftDaysDelta by remember { mutableStateOf<Int?>(null) }

          LaunchedEffect(titleText, destText, guidelinesText) {
            if (!editLocked && (titleText != tour.title || destText != tour.destination || guidelinesText != tour.guidelines)) {
              delay(700L)
              onUpdateTour { it.copy(title = titleText, destination = destText, guidelines = guidelinesText) }
            }
          }

          RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = titleText,
                onValueChange = { if (!editLocked) titleText = it },
                label = { Text("Tour Title (Auto-saves 700ms)") },
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !editLocked,
              )
              OutlinedTextField(
                value = destText,
                onValueChange = { if (!editLocked) destText = it },
                label = { Text("Destination") },
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                enabled = !editLocked,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  "Dates: ${tour.startDateIso} → ${tour.endDateIso}",
                  fontWeight = FontWeight.SemiBold,
                  color = ChampagneGlassTokens.HeadingDark,
                  modifier = Modifier.weight(1f),
                )
                if (!editLocked) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                      onClick = { shiftDaysDelta = -1 },
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                      shape = RoundedCornerShape(999.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) { Text("-1 Day", color = ChampagneGlassTokens.BronzeGold) }
                    OutlinedButton(
                      onClick = { shiftDaysDelta = 1 },
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                      shape = RoundedCornerShape(999.dp),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) { Text("+1 Day", color = ChampagneGlassTokens.BronzeGold) }
                  }
                }
              }
              OutlinedTextField(
                value = guidelinesText,
                onValueChange = { if (!editLocked) guidelinesText = it },
                label = { Text("Ride / Tour Guidelines") },
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                enabled = !editLocked,
              )
            }
          }

          shiftDaysDelta?.let { delta ->
            val label = if (delta > 0) "+1 Day" else "-1 Day"
            AlertDialog(
              onDismissRequest = { shiftDaysDelta = null },
              containerColor = Color.White,
              shape = RoundedCornerShape(22.dp),
              title = { Text("Shift Tour Dates ($label)?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
              text = {
                Text(
                  "Updates tour start and end dates from ${tour.startDateIso}–${tour.endDateIso} by $label.",
                  color = ChampagneGlassTokens.MutedSlate,
                )
              },
              confirmButton = {
                Button(
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                  onClick = {
                    val s = LocalDate.parse(tour.startDateIso).plusDays(delta.toLong())
                    val e = LocalDate.parse(tour.endDateIso).plusDays(delta.toLong())
                    onUpdateTour { it.copy(startDateIso = s.toString(), endDateIso = e.toString()) }
                    shiftDaysDelta = null
                  },
                ) { Text("Shift Dates", fontWeight = FontWeight.Bold) }
              },
              dismissButton = { TextButton(onClick = { shiftDaysDelta = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
            )
          }
        }

        // 1: Travel
        1 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Transit Legs (${tour.travelLegs.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Button(
                  onClick = { editingTravelLeg = null; showAddTravelDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Add Leg", fontWeight = FontWeight.Bold) }
              }
            }
          }
          items(tour.travelLegs.size, key = { idx -> tour.travelLegs[idx].id }) { idx ->
            val leg = tour.travelLegs[idx]
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("${leg.from} → ${leg.to}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.weight(1f))
                  if (!editLocked) {
                    Row {
                      IconButton(onClick = {
                        editingTravelLeg = leg
                        showAddTravelDialog = true
                      }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Edit, "Edit", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                      }
                      if (idx > 0) {
                        IconButton(onClick = {
                          onUpdateTour { t ->
                            val mut = t.travelLegs.toMutableList()
                            mut[idx] = mut[idx - 1].also { mut[idx - 1] = mut[idx] }
                            t.copy(travelLegs = mut)
                          }
                        }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ArrowUpward, "Move Up", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp)) }
                      }
                      IconButton(onClick = {
                        onUpdateTour { t -> t.copy(travelLegs = t.travelLegs.filterNot { it.id == leg.id }) }
                      }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.DeleteOutline, "Delete", tint = RiderCrimson, modifier = Modifier.size(16.dp)) }
                    }
                  }
                }
                Text("${leg.mode.displayName} (${leg.travelClass}) • ${leg.distanceKm} km • ${leg.durationMinutes / 60}h ${leg.durationMinutes % 60}m", color = ChampagneGlassTokens.MutedSlate)
                if (leg.pnrNo.isNotBlank() || leg.seatBerthInfo.isNotBlank()) {
                  Text("PNR: ${leg.pnrNo.ifBlank { "-" }} • Seat: ${leg.seatBerthInfo.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("Fare: ${formatInr(leg.fareInr)}", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold)
                  AssistChip(
                    onClick = {
                      if (!editLocked) {
                        val next = if (leg.bookingStatus == BookingStatus.CONFIRMED) BookingStatus.NOT_BOOKED else BookingStatus.CONFIRMED
                        onUpdateTour { t -> t.copy(travelLegs = t.travelLegs.map { if (it.id == leg.id) it.copy(bookingStatus = next) else it }) }
                      }
                    },
                    label = { Text(leg.bookingStatus.displayName, color = ChampagneGlassTokens.HeadingDark) },
                  )
                }
              }
            }
          }
        }

        // 2: Bikes (DL/Insurance/PUC compliance + full CRUD)
        2 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Bike Assignments (${tour.bikeAssignments.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Button(
                  onClick = { editingBike = null; showBikeDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Add Bike", fontWeight = FontWeight.Bold) }
              }
            }
          }
          if (tour.bikeAssignments.isEmpty()) {
            item {
              Text("No motorcycle assignments yet. Add bikes to track riders and compliance.", color = ChampagneGlassTokens.MutedSlate, style = MaterialTheme.typography.bodySmall)
            }
          }
          items(tour.bikeAssignments, key = { it.id }) { bike ->
            val rider = tour.members.firstOrNull { it.id == bike.riderMemberId }
            val pillion = tour.members.firstOrNull { it.id == bike.pillionMemberId }
            var unmask by remember { mutableStateOf(false) }

            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("${bike.makeModel} • ${bike.registrationNumber}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.weight(1f))
                  Row {
                    IconButton(onClick = { unmask = !unmask }, modifier = Modifier.size(28.dp)) {
                      Icon(if (unmask) Icons.Default.Visibility else Icons.Default.VisibilityOff, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    }
                    if (!editLocked) {
                      IconButton(onClick = { editingBike = bike; showBikeDialog = true }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Edit, "Edit bike", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                      }
                      IconButton(onClick = {
                        onUpdateTour { t ->
                          val remaining = t.bikeAssignments.filterNot { it.id == bike.id }
                          t.copy(bikeAssignments = remaining, motorcycleCount = remaining.size.coerceAtLeast(1))
                        }
                      }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.DeleteOutline, "Delete bike", tint = RiderCrimson, modifier = Modifier.size(16.dp))
                      }
                    }
                  }
                }
                Text("Rider: ${rider?.name ?: "Unassigned"} | Pillion: ${pillion?.name ?: "Solo"}", color = ChampagneGlassTokens.MutedSlate)
                if (rider != null) {
                  Text(
                    "DL: ${if (unmask) rider.dlNumber else CryptoStore.maskSensitive(rider.dlNumber)} (Exp ${rider.dlExpiryIso.ifBlank { "N/A" }})",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGlassTokens.MutedSlate,
                  )
                  Text(
                    "Policy: ${if (unmask) rider.insurancePolicyNo else CryptoStore.maskSensitive(rider.insurancePolicyNo)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGlassTokens.MutedSlate,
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
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Hotels & Stays (${tour.hotels.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Button(
                  onClick = { editingHotel = null; showAddHotelDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Add Hotel", fontWeight = FontWeight.Bold) }
              }
            }
          }
          items(tour.hotels, key = { it.id }) { hotel ->
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Text("${hotel.hotelName} (${"★".repeat(hotel.starRating.coerceIn(1, 5))})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.weight(1f))
                  StatusBadgeText(hotel.bookingStatus)
                  if (!editLocked) {
                    IconButton(onClick = { editingHotel = hotel; showAddHotelDialog = true }, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.Edit, "Edit", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = {
                      onUpdateTour { t -> t.copy(hotels = t.hotels.filterNot { it.id == hotel.id }) }
                    }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.DeleteOutline, "Delete", tint = RiderCrimson, modifier = Modifier.size(16.dp)) }
                  }
                }
                Text("${hotel.roomType.displayName} • ${hotel.roomCount} rooms • ${hotel.nights} nights • ${hotel.mealPlan.code}", color = ChampagneGlassTokens.MutedSlate)
                Text("Rate: ${formatInr(hotel.nightlyRateInr)}/night • ${hotel.bookingSource} ${if (hotel.bookingConfirmationNo.isNotBlank()) "(${hotel.bookingConfirmationNo})" else ""}", color = ChampagneGlassTokens.HeadingDark)
                if (!editLocked) {
                  LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(BookingStatus.CONFIRMED, BookingStatus.PENDING, BookingStatus.NOT_BOOKED, BookingStatus.CANCELLED)) { st ->
                      val sel = hotel.bookingStatus == st
                      FilterChip(
                        selected = sel,
                        colors = chipColors,
                        border = detailsChipBorder(sel),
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
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Meals (${tour.meals.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Button(
                  onClick = { editingMeal = null; showAddMealDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Add Meal", fontWeight = FontWeight.Bold) }
              }
            }
          }
          val byDay = tour.meals.groupBy { it.dayNumber }.toSortedMap()
          byDay.forEach { (day, list) ->
            item { Text("Day $day Meals", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold) }
            items(list, key = { it.id }) { meal ->
              RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(meal.slot.displayName, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                    Text(meal.venueOrNotes, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                  }
                  Text(if (meal.coveredByHotelPlan) "In Stay Plan" else formatInr(meal.costInr), fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold)
                  if (!editLocked) {
                    IconButton(onClick = { editingMeal = meal; showAddMealDialog = true }, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.Edit, "Edit", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = {
                      onUpdateTour { t -> t.copy(meals = t.meals.filterNot { it.id == meal.id }) }
                    }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.DeleteOutline, "Delete", tint = RiderCrimson, modifier = Modifier.size(16.dp)) }
                  }
                }
              }
            }
          }
        }

        // 5: Explore
        5 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Sightseeing (${tour.spots.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(
                    onClick = {
                      scope.launch {
                        repository.optimizeTourSpots(tour).onSuccess {
                          spotActionBanner = "Optimized spot visit order (TSP / TomTom)."
                        }
                      }
                    },
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    shape = RoundedCornerShape(999.dp),
                  ) { Text("Optimize", color = ChampagneGlassTokens.BronzeGold) }
                  Button(
                    onClick = { editingSpot = null; showAddSpotDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                    shape = RoundedCornerShape(999.dp),
                  ) { Text("+ Add Spot", fontWeight = FontWeight.Bold) }
                }
              }
            }
          }
          spotActionBanner?.let { msg ->
            item {
              Surface(shape = RoundedCornerShape(10.dp), color = RiderEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
                Text(msg, style = MaterialTheme.typography.bodySmall, color = RiderEmerald, modifier = Modifier.padding(10.dp))
              }
            }
          }
          items(tour.spots.size, key = { idx -> tour.spots[idx].id }) { idx ->
            val spot = tour.spots[idx]
            val isPlanned = tour.itinerary.any { it.spotId == spot.id }
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Text(spot.name, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                    if (isPlanned) BadgeChip("P", RiderEmerald.copy(alpha = 0.18f), RiderEmerald)
                  }
                  Text("★ ${spot.rating} • ${formatInr(spot.ticketPriceInr)}", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold)
                }
                Text(spot.description, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(
                    onClick = { onOpenDirections(spot.lat, spot.lng, spot.name) },
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    shape = RoundedCornerShape(999.dp),
                  ) {
                    Icon(Icons.Default.Directions, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Directions", color = ChampagneGlassTokens.HeadingDark)
                  }
                  if (!editLocked) {
                    if (!isPlanned) {
                      OutlinedButton(
                        onClick = {
                          val added = ItineraryActivity(UUID.randomUUID().toString(), spot.assignedDay, "10:30 AM", "Explore: ${spot.name}", ActivityCategory.SIGHTSEEING, spot.description, spot.id)
                          onUpdateTour { it.copy(itinerary = it.itinerary + added) }
                        },
                        border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                        shape = RoundedCornerShape(999.dp),
                      ) { Text("+ Day ${spot.assignedDay}", color = ChampagneGlassTokens.BronzeGold) }
                    }
                    IconButton(onClick = { editingSpot = spot; showAddSpotDialog = true }, modifier = Modifier.size(28.dp)) {
                      Icon(Icons.Default.Edit, "Edit", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    }
                    if (idx > 0) {
                      IconButton(onClick = {
                        onUpdateTour { t ->
                          val mut = t.spots.toMutableList()
                          mut[idx] = mut[idx - 1].also { mut[idx - 1] = mut[idx] }
                          t.copy(spots = mut)
                        }
                      }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.ArrowUpward, "Move Up", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp)) }
                    }
                    IconButton(onClick = {
                      onUpdateTour { t -> t.copy(spots = t.spots.filterNot { it.id == spot.id }) }
                    }, modifier = Modifier.size(28.dp)) { Icon(Icons.Default.DeleteOutline, "Delete", tint = RiderCrimson, modifier = Modifier.size(16.dp)) }
                  }
                }
              }
            }
          }
        }

        // 6: Tickets
        6 -> {
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Transit Tickets (${tour.tickets.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              if (!editLocked) {
                Button(
                  onClick = { editingTicket = null; showTicketDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Add Ticket", fontWeight = FontWeight.Bold) }
              }
            }
          }
          if (tour.tickets.isEmpty()) {
            item { Text("No transit tickets attached (Bike/Self-drive tour or not added yet).", color = ChampagneGlassTokens.MutedSlate, style = MaterialTheme.typography.bodySmall) }
          } else {
            items(tour.tickets, key = { it.id }) { tk ->
              RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${tk.carrier} • ${tk.serviceNumber}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.weight(1f))
                    if (!editLocked) {
                      Row {
                        IconButton(onClick = { editingTicket = tk; showTicketDialog = true }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.Edit, "Edit ticket", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                          onUpdateTour { t -> t.copy(tickets = t.tickets.filterNot { it.id == tk.id }) }
                        }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.DeleteOutline, "Delete ticket", tint = RiderCrimson, modifier = Modifier.size(16.dp))
                        }
                      }
                    }
                  }
                  Text("PNR: ${CryptoStore.maskSensitive(tk.pnr)} • Class: ${tk.travelClass}", color = ChampagneGlassTokens.MutedSlate)
                  Text("Boarding: ${tk.boardingPoint} (${tk.gateOrPlatform})", color = ChampagneGlassTokens.MutedSlate)
                  Text("Seats: ${tk.seatAllocations.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.BronzeGold)
                }
              }
            }
          }
        }

        // 7: Itinerary
        7 -> {
          val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
          item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items((1..days).toList()) { d ->
                  val sel = selectedItineraryDay == d
                  FilterChip(
                    selected = sel,
                    colors = chipColors,
                    border = detailsChipBorder(sel),
                    onClick = { selectedItineraryDay = d },
                    label = { Text("Day $d") },
                  )
                }
              }
              if (!editLocked) {
                Button(
                  onClick = { editingItinerary = null; showAddItineraryDialog = true },
                  colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                  shape = RoundedCornerShape(999.dp),
                ) { Text("+ Activity", fontWeight = FontWeight.Bold) }
              }
            }
          }
          val dayActivities = tour.itinerary
            .filter { it.dayNumber == selectedItineraryDay }
            .sortedBy { parseTimeSlotMinutes(it.timeSlot) }
          items(dayActivities, key = { it.id }) { act ->
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                  Checkbox(
                    checked = act.isCompleted,
                    enabled = !editLocked,
                    colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
                    onCheckedChange = { done ->
                      onUpdateTour { t -> t.copy(itinerary = t.itinerary.map { if (it.id == act.id) it.copy(isCompleted = done) else it }) }
                    },
                  )
                  Column {
                    Text("${act.timeSlot} — ${act.title}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                    Text("${act.category.displayName} ${act.notes}".trim(), style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                  }
                }
                if (!editLocked) {
                  Row {
                    IconButton(onClick = { editingItinerary = act; showAddItineraryDialog = true }, modifier = Modifier.size(30.dp)) {
                      Icon(Icons.Default.Edit, contentDescription = "Edit", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = { quickExpenseTarget = act }, modifier = Modifier.size(30.dp)) {
                      Icon(Icons.Default.Payments, contentDescription = "Log ₹ Expense", tint = RiderTeal, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = {
                      onUpdateTour { t -> t.copy(itinerary = t.itinerary.filterNot { it.id == act.id }) }
                    }, modifier = Modifier.size(30.dp)) {
                      Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = RiderCrimson, modifier = Modifier.size(17.dp))
                    }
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
              Text("Packing Progress: $pct% ($packed/${tour.packingList.size})", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.weight(1f))
              if (!editLocked) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  OutlinedButton(
                    onClick = { showAddPackingDialog = true },
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    shape = RoundedCornerShape(999.dp),
                  ) { Text("+ Item", color = ChampagneGlassTokens.BronzeGold) }
                  Button(
                    onClick = {
                      val suggested = TourPlanningEngine.suggestPackingList(tour.transitMode, tour.theme)
                      val existingNames = tour.packingList.map { it.name.lowercase() }.toSet()
                      val merged = tour.packingList + suggested.filter { it.name.lowercase() !in existingNames }
                      onUpdateTour { it.copy(packingList = merged) }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                    shape = RoundedCornerShape(999.dp),
                  ) { Text("AI Suggest", fontWeight = FontWeight.Bold) }
                }
              }
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
              progress = { packed.toFloat() / total },
              color = ChampagneGlassTokens.GoldAccent,
              trackColor = ChampagneGlassTokens.GoldBorder.copy(alpha = 0.35f),
              modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Spacer(Modifier.height(6.dp))
            val cats = listOf("All") + tour.packingList.map { it.category }.distinct()
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(cats) { c ->
                val sel = selectedPackingFilter == c
                FilterChip(
                  selected = sel,
                  colors = chipColors,
                  border = detailsChipBorder(sel),
                  onClick = { selectedPackingFilter = c },
                  label = { Text(c) },
                )
              }
            }
          }
          val visibleItems = tour.packingList.filter { selectedPackingFilter == "All" || it.category == selectedPackingFilter }
          items(visibleItems, key = { it.id }) { p ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !editLocked) {
                  onUpdateTour { t -> t.copy(packingList = t.packingList.map { if (it.id == p.id) it.copy(isPacked = !it.isPacked) else it }) }
                }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = p.isPacked,
                enabled = !editLocked,
                colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
                onCheckedChange = { chk ->
                  onUpdateTour { t -> t.copy(packingList = t.packingList.map { if (it.id == p.id) it.copy(isPacked = chk) else it }) }
                },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.Medium, color = ChampagneGlassTokens.HeadingDark)
                Text(p.category, style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
              }
              if (!editLocked) {
                IconButton(
                  onClick = { onUpdateTour { t -> t.copy(packingList = t.packingList.filterNot { it.id == p.id }) } },
                  modifier = Modifier.size(28.dp),
                ) {
                  Icon(Icons.Default.DeleteOutline, "Remove packing item", tint = RiderCrimson, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }

        // 9: Members
        9 -> {
          val poolTotal = tour.members.sumOf { it.initialFundContributionInr }
          item {
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Enrolled: ${tour.members.size} / ${tour.capacity} riders", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text("Initial Pool: ${formatInr(poolTotal)}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                }
                if (!editLocked) {
                  Button(
                    onClick = { showAddMemberPicker = !showAddMemberPicker; memberError = null },
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                    shape = RoundedCornerShape(999.dp),
                  ) {
                    Text(if (showAddMemberPicker) "Done" else "+ Add Member", fontWeight = FontWeight.Bold)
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
          if (showAddMemberPicker && !editLocked) {
            item {
              val groupCandidates = remember(users, activeGroup) {
                val g = activeGroup
                if (g == null) users else {
                  val ids = (g.memberIds + g.allAdminIds()).toSet()
                  users.filter { it.id in ids }
                }
              }.filter { it.status == RegistrationStatus.APPROVED }
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(groupCandidates, key = { it.id }) { candidate ->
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
                    label = { Text(if (alreadyIn) "${candidate.name} (In)" else "+ ${candidate.name}", color = ChampagneGlassTokens.HeadingDark) },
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
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${m.name} [${m.role.displayName}]", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                    Text("Pool: ${formatInr(m.initialFundContributionInr)} • ${m.phone}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                  }
                  BadgeChip(m.acceptanceStatus.label, acceptColor.copy(alpha = 0.16f), acceptColor)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  TextButton(onClick = {
                    ShareIntents.shareFormattedToWhatsApp(context, "Live Link for ${m.name}: https://rider.app/live/${tour.cloudShare.shareId}?member=${m.liveLinkToken}")
                  }) { Text("Share Link", color = ChampagneGlassTokens.BronzeGold) }
                  if (!isReadOnly && currentUser?.id == m.id && m.acceptanceStatus != ParticipantAcceptanceStatus.ACCEPTED) {
                    Button(
                      colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                      shape = RoundedCornerShape(999.dp),
                      onClick = { scope.launch { repository.respondToTourInvite(tour.id, m.id, ParticipantAcceptanceStatus.ACCEPTED) } },
                    ) { Text("Accept", fontWeight = FontWeight.Bold) }
                  }
                  if (!isReadOnly && currentUser?.id == m.id && m.acceptanceStatus != ParticipantAcceptanceStatus.DECLINED) {
                    OutlinedButton(
                      border = BorderStroke(1.dp, ChampagneGlassTokens.DangerBorder),
                      shape = RoundedCornerShape(999.dp),
                      onClick = { scope.launch { repository.respondToTourInvite(tour.id, m.id, ParticipantAcceptanceStatus.DECLINED) } },
                    ) { Text("Decline", color = RiderCrimson) }
                  }
                  if (!editLocked && tour.members.size > 1 && m.id != currentUser?.id) {
                    IconButton(
                      onClick = {
                        onUpdateTour { t -> t.copy(members = t.members.filterNot { it.id == m.id }) }
                      },
                      modifier = Modifier.size(28.dp),
                    ) {
                      Icon(Icons.Default.DeleteOutline, "Remove member", tint = RiderCrimson, modifier = Modifier.size(16.dp))
                    }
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
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Expense Analytics Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = onOpenLedger,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f),
                  ) { Text("Accounts & Split", fontWeight = FontWeight.Bold) }
                  OutlinedButton(
                    onClick = onOpenBudget,
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.weight(1f),
                  ) { Text("Budget vs Actual", color = ChampagneGlassTokens.BronzeGold) }
                }
                AnalyticsBar("Travel", b.travelInr, b.travelPct, RiderTeal)
                AnalyticsBar("Hotel / Lodging", b.lodgingInr, b.lodgingPct, ChampagneGlassTokens.BronzeGold)
                AnalyticsBar("Food & Dining", b.foodInr, b.foodPct, RiderAmber)
                AnalyticsBar("Other / Spots", b.otherInr, b.otherPct, RiderEmerald)
                HorizontalDivider(color = ChampagneGlassTokens.GoldBorder)
                Text("Total Tour Estimate: ${formatInr(b.totalInr)} (${formatInr(b.perPersonInr)}/person)", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                if (!editLocked) {
                  var miscTitle by remember { mutableStateOf("") }
                  var miscAmount by remember { mutableStateOf("") }
                  var syncPersonal by remember { mutableStateOf(false) }
                  HorizontalDivider(color = ChampagneGlassTokens.GoldBorder)
                  Text("Add Custom Miscellaneous Expense", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                  OutlinedTextField(
                    value = miscTitle,
                    onValueChange = { miscTitle = it },
                    label = { Text("Item (e.g. Ferry / Permit)") },
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                  )
                  OutlinedTextField(
                    value = miscAmount,
                    onValueChange = { miscAmount = it.filter(Char::isDigit) },
                    label = { Text("Amount (₹)") },
                    colors = fieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                  )
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                      checked = syncPersonal,
                      colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
                      onCheckedChange = { syncPersonal = it },
                    )
                    Text("Sync to Personal Expense", color = ChampagneGlassTokens.HeadingDark)
                  }
                  Button(
                    enabled = miscTitle.isNotBlank() && (miscAmount.toIntOrNull() ?: 0) > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
                    shape = RoundedCornerShape(999.dp),
                    onClick = {
                      val amt = miscAmount.toIntOrNull() ?: 0
                      if (amt > 0 && miscTitle.isNotBlank()) {
                        val tx = LedgerTransaction(
                          id = "tx_${UUID.randomUUID().toString().take(8)}",
                          title = miscTitle.trim(),
                          amountInr = amt,
                          type = LedgerEntryType.SELF_PAID,
                          expenseCategory = ExpenseCategory.OTHER,
                          memberId = currentUser?.id ?: tour.members.firstOrNull()?.id ?: "u_admin",
                          timestampEpochMs = System.currentTimeMillis(),
                          syncToPersonalExpense = syncPersonal,
                        )
                        onUpdateTour { it.copy(ledger = listOf(tx) + it.ledger) }
                        if (syncPersonal) onSyncPersonalExpense(tx)
                        miscTitle = ""
                        miscAmount = ""
                      }
                    },
                  ) { Text("Add Expense", fontWeight = FontWeight.Bold) }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAddTravelDialog) {
    val existing = editingTravelLeg
    var fromTxt by remember(existing?.id) { mutableStateOf(existing?.from ?: tour.origin) }
    var toTxt by remember(existing?.id) { mutableStateOf(existing?.to ?: tour.destination) }
    var mode by remember(existing?.id) { mutableStateOf(existing?.mode ?: tour.transitMode) }
    var fareTxt by remember(existing?.id) { mutableStateOf((existing?.fareInr ?: 800).toString()) }
    var pnrTxt by remember(existing?.id) { mutableStateOf(existing?.pnrNo.orEmpty()) }
    AlertDialog(
      onDismissRequest = { showAddTravelDialog = false; editingTravelLeg = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Travel Leg" else "Edit Travel Leg", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = fromTxt, onValueChange = { fromTxt = it }, label = { Text("From") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = toTxt, onValueChange = { toTxt = it }, label = { Text("To") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(TransitMode.entries) { m -> FilterChip(selected = mode == m, colors = chipColors, onClick = { mode = m }, label = { Text(m.displayName) }) }
          }
          OutlinedTextField(value = fareTxt, onValueChange = { fareTxt = it.filter(Char::isDigit) }, label = { Text("Fare (₹)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = pnrTxt, onValueChange = { pnrTxt = it }, label = { Text("PNR / Ref (optional)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (fromTxt.isNotBlank() && toTxt.isNotBlank()) {
              if (existing == null) {
                val leg = TravelLeg(
                  id = "leg_${UUID.randomUUID().toString().take(8)}",
                  from = fromTxt.trim(),
                  to = toTxt.trim(),
                  mode = mode,
                  travelClass = TourPlanningEngine.travelClassesForMode(mode).first(),
                  fareInr = fareTxt.toIntOrNull() ?: 0,
                  pnrNo = pnrTxt.trim(),
                  isUserModified = true,
                )
                onUpdateTour { it.copy(travelLegs = it.travelLegs + leg) }
              } else {
                val updated = existing.copy(
                  from = fromTxt.trim(),
                  to = toTxt.trim(),
                  mode = mode,
                  fareInr = fareTxt.toIntOrNull() ?: existing.fareInr,
                  pnrNo = pnrTxt.trim(),
                  isUserModified = true,
                )
                onUpdateTour { it.copy(travelLegs = it.travelLegs.map { l -> if (l.id == existing.id) updated else l }) }
              }
              editingTravelLeg = null
              showAddTravelDialog = false
            }
          },
        ) { Text(if (existing == null) "Add" else "Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingTravelLeg = null; showAddTravelDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showBikeDialog) {
    val existing = editingBike
    var regNo by remember(existing?.id) { mutableStateOf(existing?.registrationNumber.orEmpty()) }
    var modelTxt by remember(existing?.id) { mutableStateOf(existing?.makeModel.orEmpty()) }
    var riderId by remember(existing?.id) { mutableStateOf(existing?.riderMemberId ?: tour.members.firstOrNull()?.id.orEmpty()) }
    var pillionId by remember(existing?.id) { mutableStateOf(existing?.pillionMemberId) }
    AlertDialog(
      onDismissRequest = { editingBike = null; showBikeDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Motorcycle" else "Edit Motorcycle", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = modelTxt, onValueChange = { modelTxt = it }, label = { Text("Bike Make & Model *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = regNo, onValueChange = { regNo = it.uppercase() }, label = { Text("Registration No.") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          Text("Rider", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(tour.members) { m ->
              FilterChip(selected = riderId == m.id, colors = chipColors, onClick = { riderId = m.id }, label = { Text(m.name) })
            }
          }
          Text("Pillion (optional)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { FilterChip(selected = pillionId == null, colors = chipColors, onClick = { pillionId = null }, label = { Text("Solo") }) }
            items(tour.members.filter { it.id != riderId }) { m ->
              FilterChip(selected = pillionId == m.id, colors = chipColors, onClick = { pillionId = m.id }, label = { Text(m.name) })
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = modelTxt.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val updated = BikeAssignment(
              id = existing?.id ?: "bk_${UUID.randomUUID().toString().take(8)}",
              registrationNumber = regNo.trim(),
              makeModel = modelTxt.trim(),
              riderMemberId = riderId,
              pillionMemberId = pillionId,
            )
            onUpdateTour { t ->
              val nextList = if (existing == null) t.bikeAssignments + updated else t.bikeAssignments.map { b -> if (b.id == existing.id) updated else b }
              t.copy(bikeAssignments = nextList, motorcycleCount = nextList.size.coerceAtLeast(1))
            }
            editingBike = null
            showBikeDialog = false
          },
        ) { Text(if (existing == null) "Add Bike" else "Save Bike", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingBike = null; showBikeDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showAddHotelDialog) {
    val existing = editingHotel
    var hName by remember(existing?.id) { mutableStateOf(existing?.hotelName.orEmpty()) }
    var hLoc by remember(existing?.id) { mutableStateOf(existing?.location ?: tour.destination) }
    var hRate by remember(existing?.id) { mutableStateOf((existing?.nightlyRateInr ?: tour.nightlyRateInr).toString()) }
    var hNights by remember(existing?.id) { mutableStateOf((existing?.nights ?: 1).toString()) }
    var hConf by remember(existing?.id) { mutableStateOf(existing?.bookingConfirmationNo.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editingHotel = null; showAddHotelDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Hotel / Stay" else "Edit Hotel / Stay", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = hName, onValueChange = { hName = it }, label = { Text("Hotel / Homestay Name *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = hLoc, onValueChange = { hLoc = it }, label = { Text("Location") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = hRate, onValueChange = { hRate = it.filter(Char::isDigit) }, label = { Text("Nightly Rate (₹)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = hNights, onValueChange = { hNights = it.filter(Char::isDigit) }, label = { Text("Nights") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = hConf, onValueChange = { hConf = it }, label = { Text("Confirmation / Voucher #") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (hName.isNotBlank()) {
              val stay = (existing ?: HotelStay(id = "ht_${UUID.randomUUID().toString().take(8)}", hotelName = "")).copy(
                hotelName = hName.trim(),
                location = hLoc.trim(),
                nights = (hNights.toIntOrNull() ?: 1).coerceAtLeast(1),
                nightlyRateInr = hRate.toIntOrNull() ?: tour.nightlyRateInr,
                bookingConfirmationNo = hConf.trim(),
                lat = existing?.lat?.takeIf { it != 0.0 } ?: tour.destinationLat,
                lng = existing?.lng?.takeIf { it != 0.0 } ?: tour.destinationLng,
                isUserModified = true,
              )
              onUpdateTour { t ->
                val next = if (existing == null) t.hotels + stay else t.hotels.map { h -> if (h.id == existing.id) stay else h }
                t.copy(hotels = next)
              }
              editingHotel = null
              showAddHotelDialog = false
            }
          },
        ) { Text(if (existing == null) "Add" else "Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingHotel = null; showAddHotelDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showAddMealDialog) {
    val existing = editingMeal
    var mDay by remember(existing?.id) { mutableStateOf((existing?.dayNumber ?: 1).toString()) }
    var mSlot by remember(existing?.id) { mutableStateOf(existing?.slot ?: MealSlot.LUNCH) }
    var mNotes by remember(existing?.id) { mutableStateOf(existing?.venueOrNotes.orEmpty()) }
    var mCost by remember(existing?.id) { mutableStateOf((existing?.costInr ?: 350).toString()) }
    AlertDialog(
      onDismissRequest = { editingMeal = null; showAddMealDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Meal Stop" else "Edit Meal Stop", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = mDay, onValueChange = { mDay = it.filter(Char::isDigit) }, label = { Text("Day #") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(MealSlot.entries) { sl -> FilterChip(selected = mSlot == sl, colors = chipColors, onClick = { mSlot = sl }, label = { Text(sl.displayName) }) }
          }
          OutlinedTextField(value = mNotes, onValueChange = { mNotes = it }, label = { Text("Restaurant / Highway Dhaba") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = mCost, onValueChange = { mCost = it.filter(Char::isDigit) }, label = { Text("Est. Cost / Rider (₹)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (mNotes.isNotBlank()) {
              val meal = (existing ?: MealItem(id = "ml_${UUID.randomUUID().toString().take(8)}", dayNumber = 1, slot = mSlot, venueOrNotes = "", costInr = 350)).copy(
                dayNumber = (mDay.toIntOrNull() ?: 1).coerceAtLeast(1),
                slot = mSlot,
                venueOrNotes = mNotes.trim(),
                costInr = mCost.toIntOrNull() ?: 350,
                isUserModified = true,
              )
              onUpdateTour { t ->
                val next = if (existing == null) t.meals + meal else t.meals.map { ml -> if (ml.id == existing.id) meal else ml }
                t.copy(meals = next)
              }
              editingMeal = null
              showAddMealDialog = false
            }
          },
        ) { Text(if (existing == null) "Add" else "Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingMeal = null; showAddMealDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showAddSpotDialog) {
    val existing = editingSpot
    var sName by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var sDesc by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var sMapsUrl by remember(existing?.id) { mutableStateOf(existing?.mapsUrl.orEmpty()) }
    var sLat by remember(existing?.id) { mutableDoubleStateOf(existing?.lat ?: tour.destinationLat) }
    var sLng by remember(existing?.id) { mutableDoubleStateOf(existing?.lng ?: tour.destinationLng) }
    var sDay by remember(existing?.id) { mutableStateOf((existing?.assignedDay ?: 1).toString()) }
    var sPrice by remember(existing?.id) { mutableStateOf((existing?.ticketPriceInr ?: 0).toString()) }
    var searchResults by remember { mutableStateOf<List<PlaceSuggestion>>(emptyList()) }
    var urlStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(sName) {
      if (sName.trim().length >= 3 && sName != existing?.name) {
        delay(350L)
        searchResults = repository.searchPlacesRemote(sName)
      } else {
        searchResults = emptyList()
      }
    }

    AlertDialog(
      onDismissRequest = { editingSpot = null; showAddSpotDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Sightseeing Spot" else "Edit Sightseeing Spot", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = sMapsUrl,
              onValueChange = { sMapsUrl = it },
              label = { Text("Paste Google Maps Link") },
              singleLine = true,
              colors = fieldColors,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = {
              scope.launch {
                repository.parseGoogleMapsUrl(sMapsUrl)
                  .onSuccess { pin ->
                    sName = pin.name
                    sLat = pin.lat
                    sLng = pin.lng
                    urlStatus = "Pinned ${pin.name}"
                  }
                  .onFailure { urlStatus = it.message }
              }
            }) { Text("Resolve", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold) }
          }
          urlStatus?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = RiderTeal) }
          OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("Spot Name (TomTom Search) *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          if (searchResults.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(searchResults) { sg ->
                AssistChip(onClick = { sName = sg.title; sLat = sg.lat; sLng = sg.lng; sDesc = sg.subtitle }, label = { Text("${sg.title} • ${sg.source}") })
              }
            }
          }
          OutlinedTextField(value = sDesc, onValueChange = { sDesc = it }, label = { Text("Highlights / Notes") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = sDay, onValueChange = { sDay = it.filter(Char::isDigit) }, label = { Text("Day") }, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = sPrice, onValueChange = { sPrice = it.filter(Char::isDigit) }, label = { Text("Ticket ₹") }, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
          }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (sName.isNotBlank()) {
              val sp = (existing ?: SightseeingSpot(id = "sp_${UUID.randomUUID().toString().take(8)}", name = "")).copy(
                name = sName.trim(),
                description = sDesc.trim(),
                ticketPriceInr = sPrice.toIntOrNull() ?: 0,
                assignedDay = (sDay.toIntOrNull() ?: 1).coerceAtLeast(1),
                lat = sLat,
                lng = sLng,
                mapsUrl = sMapsUrl.trim(),
                isUserModified = true,
              )
              onUpdateTour { t ->
                val next = if (existing == null) t.spots + sp else t.spots.map { item -> if (item.id == existing.id) sp else item }
                t.copy(spots = next)
              }
              editingSpot = null
              showAddSpotDialog = false
            }
          },
        ) { Text(if (existing == null) "Add Spot" else "Save Spot", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingSpot = null; showAddSpotDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showTicketDialog) {
    val existing = editingTicket
    var carrier by remember(existing?.id) { mutableStateOf(existing?.carrier.orEmpty()) }
    var serviceNo by remember(existing?.id) { mutableStateOf(existing?.serviceNumber.orEmpty()) }
    var pnr by remember(existing?.id) { mutableStateOf(existing?.pnr.orEmpty()) }
    var tClass by remember(existing?.id) { mutableStateOf(existing?.travelClass ?: tour.travelClass) }
    var boarding by remember(existing?.id) { mutableStateOf(existing?.boardingPoint ?: tour.origin) }
    var gate by remember(existing?.id) { mutableStateOf(existing?.gateOrPlatform.orEmpty()) }
    var seatsCsv by remember(existing?.id) { mutableStateOf(existing?.seatAllocations?.joinToString(", ").orEmpty()) }
    AlertDialog(
      onDismissRequest = { editingTicket = null; showTicketDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Transit Ticket" else "Edit Transit Ticket", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = carrier, onValueChange = { carrier = it }, label = { Text("Carrier / Operator *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = serviceNo, onValueChange = { serviceNo = it }, label = { Text("Flight / Train / Bus No.") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = pnr, onValueChange = { pnr = it.uppercase() }, label = { Text("PNR / Booking Ref") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = tClass, onValueChange = { tClass = it }, label = { Text("Class") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = boarding, onValueChange = { boarding = it }, label = { Text("Boarding Point") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = gate, onValueChange = { gate = it }, label = { Text("Gate / Platform") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = seatsCsv, onValueChange = { seatsCsv = it }, label = { Text("Seats (comma separated)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          enabled = carrier.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val tk = TicketBooking(
              id = existing?.id ?: "tk_${UUID.randomUUID().toString().take(8)}",
              mode = existing?.mode ?: tour.transitMode,
              carrier = carrier.trim(),
              serviceNumber = serviceNo.trim(),
              pnr = pnr.trim(),
              travelClass = tClass.trim(),
              boardingPoint = boarding.trim(),
              gateOrPlatform = gate.trim(),
              seatAllocations = seatsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
            )
            onUpdateTour { t ->
              val next = if (existing == null) t.tickets + tk else t.tickets.map { item -> if (item.id == existing.id) tk else item }
              t.copy(tickets = next)
            }
            editingTicket = null
            showTicketDialog = false
          },
        ) { Text(if (existing == null) "Add Ticket" else "Save Ticket", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingTicket = null; showTicketDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showAddItineraryDialog) {
    val existing = editingItinerary
    var aTime by remember(existing?.id) { mutableStateOf(existing?.timeSlot ?: "09:30 AM") }
    var aTitle by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var aCat by remember(existing?.id) { mutableStateOf(existing?.category ?: ActivityCategory.SIGHTSEEING) }
    var aNotes by remember(existing?.id) { mutableStateOf(existing?.notes.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editingItinerary = null; showAddItineraryDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text(if (existing == null) "Add Day $selectedItineraryDay Activity" else "Edit Day ${existing.dayNumber} Activity", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = aTime, onValueChange = { aTime = it }, label = { Text("Time Slot") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = aTitle, onValueChange = { aTitle = it }, label = { Text("Activity Title *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ActivityCategory.entries) { c -> FilterChip(selected = aCat == c, colors = chipColors, onClick = { aCat = c }, label = { Text(c.displayName) }) }
          }
          OutlinedTextField(value = aNotes, onValueChange = { aNotes = it }, label = { Text("Notes") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (aTitle.isNotBlank()) {
              val act = (existing ?: ItineraryActivity(id = "it_${UUID.randomUUID().toString().take(8)}", dayNumber = selectedItineraryDay, timeSlot = "", title = "", category = aCat)).copy(
                timeSlot = aTime.trim().ifBlank { "10:00 AM" },
                title = aTitle.trim(),
                category = aCat,
                notes = aNotes.trim(),
                isUserModified = true,
              )
              onUpdateTour { t ->
                val next = if (existing == null) t.itinerary + act else t.itinerary.map { item -> if (item.id == existing.id) act else item }
                t.copy(itinerary = next)
              }
              editingItinerary = null
              showAddItineraryDialog = false
            }
          },
        ) { Text(if (existing == null) "Add" else "Save", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editingItinerary = null; showAddItineraryDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showAddPackingDialog) {
    var pName by remember { mutableStateOf("") }
    var pCat by remember { mutableStateOf("Riding Gear") }
    AlertDialog(
      onDismissRequest = { showAddPackingDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Add Packing Item", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = pName, onValueChange = { pName = it }, label = { Text("Item Name *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          OutlinedTextField(value = pCat, onValueChange = { pCat = it }, label = { Text("Category") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
        }
      },
      confirmButton = {
        Button(
          enabled = pName.isNotBlank(),
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val item = PackingItem(
              id = "pk_${UUID.randomUUID().toString().take(8)}",
              name = pName.trim(),
              category = pCat.trim().ifBlank { "General" },
            )
            onUpdateTour { t -> t.copy(packingList = t.packingList + item) }
            showAddPackingDialog = false
          },
        ) { Text("Add Item", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showAddPackingDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  quickExpenseTarget?.let { targetAct ->
    var expAmt by remember { mutableStateOf("") }
    var expCat by remember { mutableStateOf(ExpenseCategory.OTHER) }
    var syncPersonal by remember { mutableStateOf(false) }
    AlertDialog(
      onDismissRequest = { quickExpenseTarget = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Log Expense: ${targetAct.title}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = expAmt, onValueChange = { expAmt = it.filter(Char::isDigit) }, label = { Text("Amount (₹)") }, colors = fieldColors, shape = RoundedCornerShape(14.dp))
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ExpenseCategory.entries) { c -> FilterChip(selected = expCat == c, colors = chipColors, onClick = { expCat = c }, label = { Text(c.displayName) }) }
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = syncPersonal,
              colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
              onCheckedChange = { syncPersonal = it },
            )
            Text("Sync to Personal Expense", color = ChampagneGlassTokens.HeadingDark)
          }
        }
      },
      confirmButton = {
        Button(
          enabled = (expAmt.toIntOrNull() ?: 0) > 0,
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = ChampagneGlassTokens.HeadingDark),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            val amt = expAmt.toIntOrNull() ?: 0
            if (amt > 0) {
              val tx = LedgerTransaction(
                id = "tx_${UUID.randomUUID().toString().take(8)}",
                title = targetAct.title,
                amountInr = amt,
                type = LedgerEntryType.FUND_EXPENSE,
                expenseCategory = expCat,
                memberId = currentUser?.id ?: tour.members.firstOrNull()?.id ?: "u_admin",
                timestampEpochMs = System.currentTimeMillis(),
                syncToPersonalExpense = syncPersonal,
              )
              onUpdateTour { it.copy(ledger = listOf(tx) + it.ledger) }
              if (syncPersonal) onSyncPersonalExpense(tx)
              quickExpenseTarget = null
            }
          },
        ) { Text("Save ₹", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { quickExpenseTarget = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

private fun parseTimeSlotMinutes(slot: String): Int {
  val m = Regex("""(\d{1,2}):(\d{2})\s*(AM|PM)?""", RegexOption.IGNORE_CASE).find(slot.trim())
    ?: return Int.MAX_VALUE
  val hRaw = m.groupValues[1].toIntOrNull() ?: return Int.MAX_VALUE
  val min = m.groupValues[2].toIntOrNull() ?: 0
  val amPm = m.groupValues[3].uppercase()
  val h24 = when {
    amPm == "PM" && hRaw < 12 -> hRaw + 12
    amPm == "AM" && hRaw == 12 -> 0
    else -> hRaw
  }
  return h24 * 60 + min
}

@Composable
private fun detailsFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = ChampagneGlassTokens.GoldAccent,
  unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
  focusedLabelColor = ChampagneGlassTokens.BronzeGold,
  unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
  focusedContainerColor = Color.White,
  unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
  focusedTextColor = ChampagneGlassTokens.HeadingDark,
  unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
)

@Composable
private fun detailsChipColors() = FilterChipDefaults.filterChipColors(
  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
  containerColor = ChampagneGlassTokens.CardBgStrong,
  labelColor = ChampagneGlassTokens.MutedSlate,
)

@Composable
private fun detailsChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
  enabled = true,
  selected = selected,
  borderColor = ChampagneGlassTokens.GoldBorder,
  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
)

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
