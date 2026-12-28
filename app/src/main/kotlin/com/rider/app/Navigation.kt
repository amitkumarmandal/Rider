package com.rider.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.screens.admin.AdminScreen
import com.rider.app.ui.screens.auth.AuthScreen
import com.rider.app.ui.screens.calendar.SmartCalendarScreen
import com.rider.app.ui.screens.dashboard.DashboardScreen
import com.rider.app.ui.screens.details.TourDetailsScreen
import com.rider.app.ui.screens.maps.RidingNavigationScreen
import com.rider.app.ui.screens.maps.TourMapScreen
import com.rider.app.ui.screens.media.MediaHubScreen
import com.rider.app.ui.screens.tours.TourListScreen
import com.rider.app.ui.screens.voting.VotingScreen
import com.rider.app.ui.screens.wizard.TourWizardScreen
import com.rider.app.ui.theme.*
import kotlinx.coroutines.launch

private enum class SideNavDestination(
  val label: String,
  val topTitle: String,
  val icon: ImageVector,
) {
  DASHBOARD("Dashboard", "Dashboard", Icons.Default.Dashboard),
  CALENDAR("Calendar", "Calendar", Icons.Default.CalendarMonth),
  VOTING("Voting", "Voting", Icons.Default.HowToVote),
  TOUR("Tour", "Tour", Icons.Default.TwoWheeler),
  MEDIA("Media", "Media", Icons.Default.PhotoLibrary),
  ADMIN_MEMBER_REGISTER("Member Register", "Admin • Member Register", Icons.Default.PersonAdd),
  ADMIN_CREATE_POLL("Create Poll", "Admin • Create Poll", Icons.Default.AddChart),
  ADMIN_STORAGE_SETUP("Storage Setup", "Admin • Storage Setup", Icons.Default.CloudSync),
  ADMIN_LOCAL_DB("Local DB & Sync", "Admin • Local DB", Icons.Default.Storage),
}

@Composable
fun RiderNavigation(repository: RiderRepository) {
  val backStack = rememberNavBackStack(HomeTabsRoute())
  var activeDest by remember { mutableStateOf(SideNavDestination.DASHBOARD) }
  var mediaInitialTourId by remember { mutableStateOf<String?>(null) }
  var openCreatePollOnVoting by remember { mutableStateOf(false) }

  NavDisplay(
    backStack = backStack,
    onBack = { backStack.removeLastOrNull() },
    entryProvider = entryProvider {
      entry<AuthRoute> {
        AuthScreen(
          repository = repository,
          onSignedIn = {
            backStack.clear()
            backStack.add(HomeTabsRoute())
          },
        )
      }

      entry<HomeTabsRoute> {
        LeftPanelShell(
          repository = repository,
          activeDest = activeDest,
          onSelectDest = { dest -> activeDest = dest },
          mediaInitialTourId = mediaInitialTourId,
          openCreatePollOnVoting = openCreatePollOnVoting,
          onConsumeCreatePollFlag = { openCreatePollOnVoting = false },
          onTriggerCreatePoll = {
            openCreatePollOnVoting = true
            activeDest = SideNavDestination.VOTING
          },
          onOpenAuth = { backStack.add(AuthRoute) },
          onOpenTourDetails = { tourId -> backStack.add(TourDetailsRoute(tourId)) },
          onOpenLiveRide = { tourId -> backStack.add(LiveRideRoute(tourId)) },
          onOpenWizard = { o, d, s, e -> backStack.add(WizardRoute(o, d, s, e)) },
          onJumpMedia = { tourId ->
            mediaInitialTourId = tourId
            activeDest = SideNavDestination.MEDIA
          },
        )
      }

      entry<WizardRoute> { key ->
        TourWizardScreen(
          repository = repository,
          prefillOrigin = key.prefillOrigin,
          prefillDestination = key.prefillDestination,
          prefillStartIso = key.prefillStartIso,
          prefillEndIso = key.prefillEndIso,
          onCancel = { backStack.removeLastOrNull() },
          onTourSaved = { tourId ->
            backStack.removeLastOrNull()
            backStack.add(TourDetailsRoute(tourId))
          },
        )
      }

      entry<TourDetailsRoute> { key ->
        TourDetailsScreen(
          repository = repository,
          initialTourId = key.tourId,
          onBack = { backStack.removeLastOrNull() },
          onOpenLiveRide = { id -> backStack.add(LiveRideRoute(id)) },
          onOpenMap = { id -> backStack.add(TourMapRoute(id)) },
        )
      }

      entry<TourMapRoute> { key ->
        TourMapScreen(
          repository = repository,
          tourId = key.tourId,
          onBack = { backStack.removeLastOrNull() },
        )
      }

      entry<LiveRideRoute> { key ->
        RidingNavigationScreen(
          repository = repository,
          tourId = key.tourId,
          onEndRide = { backStack.removeLastOrNull() },
        )
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeftPanelShell(
  repository: RiderRepository,
  activeDest: SideNavDestination,
  onSelectDest: (SideNavDestination) -> Unit,
  mediaInitialTourId: String?,
  openCreatePollOnVoting: Boolean,
  onConsumeCreatePollFlag: () -> Unit,
  onTriggerCreatePoll: () -> Unit,
  onOpenAuth: () -> Unit,
  onOpenTourDetails: (String) -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenWizard: (String?, String?, String?, String?) -> Unit,
  onJumpMedia: (String?) -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val users by repository.users.collectAsState()
  val tours by repository.tours.collectAsState()
  val polls by repository.polls.collectAsState()
  val dbStats by repository.localDbStats.collectAsState()

  val pendingRegistrations = users.count { it.status == RegistrationStatus.PENDING }
  val isWideScreen = LocalConfiguration.current.screenWidthDp >= 840
  val drawerState = rememberDrawerState(DrawerValue.Closed)
  val scope = rememberCoroutineScope()
  var adminExpanded by remember { mutableStateOf(true) }

  fun navigateAndClose(dest: SideNavDestination) {
    onSelectDest(dest)
    if (!isWideScreen) {
      scope.launch { drawerState.close() }
    }
  }

  val drawerSheetContent: @Composable () -> Unit = {
    val sheetModifier = Modifier
      .width(292.dp)
      .fillMaxHeight()
      .verticalScroll(rememberScrollState())

    Column(modifier = sheetModifier) {
      // Branded Side Panel Header matching my-planner AppDrawer
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.md),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(Brush.linearGradient(listOf(PrimaryIndigo, SecondaryViolet))),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.TwoWheeler, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
          }
          Column(modifier = Modifier.weight(1f)) {
            Text("Rider", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "${currentUser?.name ?: "Guest"} • ${currentUser?.homeCity ?: "Pune"}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          BadgeChip(
            label = currentUser?.role?.name ?: "MEMBER",
            containerColor = PrimaryIndigo.copy(alpha = 0.14f),
            contentColor = PrimaryIndigo,
          )
        }
      }
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))

      Spacer(Modifier.height(RiderSpacing.xs))

      // Primary Navigation Section
      Text(
        "MAIN MENU",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Black,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = RiderSpacing.lg, vertical = RiderSpacing.xs),
      )

      SideDrawerItem(
        label = "Dashboard",
        icon = Icons.Default.Dashboard,
        selected = activeDest == SideNavDestination.DASHBOARD,
        onClick = { navigateAndClose(SideNavDestination.DASHBOARD) },
      )
      SideDrawerItem(
        label = "Calendar",
        icon = Icons.Default.CalendarMonth,
        selected = activeDest == SideNavDestination.CALENDAR,
        onClick = { navigateAndClose(SideNavDestination.CALENDAR) },
      )
      SideDrawerItem(
        label = "Voting",
        icon = Icons.Default.HowToVote,
        badgeText = polls.count { !it.isClosed }.takeIf { it > 0 }?.toString(),
        selected = activeDest == SideNavDestination.VOTING,
        onClick = { navigateAndClose(SideNavDestination.VOTING) },
      )
      SideDrawerItem(
        label = "Tour",
        icon = Icons.Default.TwoWheeler,
        badgeText = tours.size.takeIf { it > 0 }?.toString(),
        selected = activeDest == SideNavDestination.TOUR,
        onClick = { navigateAndClose(SideNavDestination.TOUR) },
      )
      SideDrawerItem(
        label = "Media",
        icon = Icons.Default.PhotoLibrary,
        selected = activeDest == SideNavDestination.MEDIA,
        onClick = { navigateAndClose(SideNavDestination.MEDIA) },
      )

      Spacer(Modifier.height(RiderSpacing.xs))
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))
      Spacer(Modifier.height(RiderSpacing.xs))

      // Expandable Admin Menu Section with Sub-Menus
      val isAdminSectionSelected = activeDest in setOf(
        SideNavDestination.ADMIN_MEMBER_REGISTER,
        SideNavDestination.ADMIN_CREATE_POLL,
        SideNavDestination.ADMIN_STORAGE_SETUP,
        SideNavDestination.ADMIN_LOCAL_DB,
      )
      NavigationDrawerItem(
        label = {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Admin", fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              if (pendingRegistrations > 0) {
                BadgeChip("$pendingRegistrations", RiderAmber.copy(0.2f), RiderAmber)
              }
              Icon(
                imageVector = if (adminExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (adminExpanded) "Collapse Admin" else "Expand Admin",
                modifier = Modifier.size(18.dp),
              )
            }
          }
        },
        icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
        selected = isAdminSectionSelected && !adminExpanded,
        onClick = { adminExpanded = !adminExpanded },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
      )

      AnimatedVisibility(
        visible = adminExpanded,
        enter = expandVertically(tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo)) + fadeIn(),
        exit = shrinkVertically(tween(RiderMotion.FastMs)) + fadeOut(),
      ) {
        Column(
          modifier = Modifier.padding(start = RiderSpacing.lg),
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          SideDrawerItem(
            label = "Member Register",
            icon = Icons.Default.PersonAdd,
            badgeText = pendingRegistrations.takeIf { it > 0 }?.toString(),
            selected = activeDest == SideNavDestination.ADMIN_MEMBER_REGISTER,
            onClick = { navigateAndClose(SideNavDestination.ADMIN_MEMBER_REGISTER) },
          )
          SideDrawerItem(
            label = "Create Poll",
            icon = Icons.Default.AddChart,
            selected = activeDest == SideNavDestination.ADMIN_CREATE_POLL,
            onClick = {
              onTriggerCreatePoll()
              if (!isWideScreen) scope.launch { drawerState.close() }
            },
          )
          SideDrawerItem(
            label = "Tour Create",
            icon = Icons.Default.AddRoad,
            selected = false,
            onClick = {
              if (!isWideScreen) scope.launch { drawerState.close() }
              onOpenWizard(null, null, null, null)
            },
          )
          SideDrawerItem(
            label = "Storage Setup",
            icon = Icons.Default.CloudSync,
            selected = activeDest == SideNavDestination.ADMIN_STORAGE_SETUP,
            onClick = { navigateAndClose(SideNavDestination.ADMIN_STORAGE_SETUP) },
          )
          SideDrawerItem(
            label = "Local DB & Sync",
            icon = Icons.Default.Storage,
            badgeText = dbStats.pendingOutboxCount.takeIf { it > 0 }?.toString(),
            selected = activeDest == SideNavDestination.ADMIN_LOCAL_DB,
            onClick = { navigateAndClose(SideNavDestination.ADMIN_LOCAL_DB) },
          )
        }
      }

      Spacer(Modifier.weight(1f, fill = true))
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))

      // Footer Switch Profile Action
      NavigationDrawerItem(
        label = { Text("Switch Account / Profile") },
        icon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
        selected = false,
        onClick = {
          if (!isWideScreen) scope.launch { drawerState.close() }
          onOpenAuth()
        },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).padding(vertical = RiderSpacing.xs),
      )
      if (currentUser?.role != UserRole.ADMIN) {
        Text(
          "Tip: Switch to Admin profile to test approvals",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = RiderSpacing.lg, vertical = RiderSpacing.xs),
        )
      }
      Spacer(Modifier.navigationBarsPadding())
    }
  }

  val scaffoldContent: @Composable () -> Unit = {
    Scaffold(
      topBar = {
        Column {
          TopAppBar(
            title = {
              Column {
                Text(activeDest.topTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                  "Rider • ${currentUser?.name ?: "Guest"} (${currentUser?.role?.name ?: "MEMBER"})",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            },
            navigationIcon = {
              if (!isWideScreen) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                  Icon(Icons.Default.Menu, contentDescription = "Open side menu")
                }
              }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            actions = {
              FilledTonalIconButton(onClick = { onOpenWizard(null, null, null, null) }) {
                Icon(Icons.Default.Add, contentDescription = "Create Tour")
              }
              IconButton(onClick = onOpenAuth) {
                Icon(Icons.Default.AccountCircle, contentDescription = "Switch Profile")
              }
            },
          )
          RiderDivider()
        }
      },
    ) { innerPadding ->
      AnimatedContent(
        targetState = activeDest,
        transitionSpec = {
          fadeIn(tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo)) togetherWith
            fadeOut(tween(RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo))
        },
        label = "sideNavContent",
        modifier = Modifier.padding(innerPadding),
      ) { dest ->
        when (dest) {
          SideNavDestination.DASHBOARD -> DashboardScreen(
            repository = repository,
            onOpenTourDetails = onOpenTourDetails,
            onOpenLiveRide = onOpenLiveRide,
            onOpenWizard = { onOpenWizard(null, null, null, null) },
            onOpenCalendar = { onSelectDest(SideNavDestination.CALENDAR) },
            onOpenVoting = { onSelectDest(SideNavDestination.VOTING) },
            onOpenMedia = onJumpMedia,
          )
          SideNavDestination.CALENDAR -> SmartCalendarScreen(
            repository = repository,
            onPlanTourFromWindow = { o, d, s, e -> onOpenWizard(o, d, s, e) },
          )
          SideNavDestination.VOTING, SideNavDestination.ADMIN_CREATE_POLL -> {
            LaunchedEffect(openCreatePollOnVoting) {
              if (openCreatePollOnVoting) onConsumeCreatePollFlag()
            }
            VotingScreen(
              repository = repository,
              initialShowCreateDialog = openCreatePollOnVoting,
              onTourCreatedFromPoll = onOpenTourDetails,
            )
          }
          SideNavDestination.TOUR -> TourListScreen(
            repository = repository,
            onOpenTourDetails = onOpenTourDetails,
            onOpenWizard = { onOpenWizard(null, null, null, null) },
            onOpenSmartCalendar = { onSelectDest(SideNavDestination.CALENDAR) },
          )
          SideNavDestination.MEDIA -> MediaHubScreen(
            repository = repository,
            initialTourId = mediaInitialTourId,
          )
          SideNavDestination.ADMIN_MEMBER_REGISTER -> AdminScreen(
            repository = repository,
            initialSection = 0,
            onOpenCreatePoll = onTriggerCreatePoll,
            onOpenTourCreateWizard = { onOpenWizard(null, null, null, null) },
            onOpenTourDetails = onOpenTourDetails,
            onSwitchAccount = onOpenAuth,
          )
          SideNavDestination.ADMIN_STORAGE_SETUP -> AdminScreen(
            repository = repository,
            initialSection = 2,
            onOpenCreatePoll = onTriggerCreatePoll,
            onOpenTourCreateWizard = { onOpenWizard(null, null, null, null) },
            onOpenTourDetails = onOpenTourDetails,
            onSwitchAccount = onOpenAuth,
          )
          SideNavDestination.ADMIN_LOCAL_DB -> AdminScreen(
            repository = repository,
            initialSection = 3,
            onOpenCreatePoll = onTriggerCreatePoll,
            onOpenTourCreateWizard = { onOpenWizard(null, null, null, null) },
            onOpenTourDetails = onOpenTourDetails,
            onSwitchAccount = onOpenAuth,
          )
        }
      }
    }
  }

  if (isWideScreen) {
    PermanentNavigationDrawer(
      drawerContent = {
        PermanentDrawerSheet(
          drawerContainerColor = MaterialTheme.colorScheme.surface,
          modifier = Modifier.width(292.dp),
        ) {
          drawerSheetContent()
        }
      },
      content = scaffoldContent,
    )
  } else {
    ModalNavigationDrawer(
      drawerState = drawerState,
      drawerContent = {
        ModalDrawerSheet(
          drawerContainerColor = MaterialTheme.colorScheme.surface,
          drawerShape = RoundedCornerShape(topEnd = RiderRadii.xl, bottomEnd = RiderRadii.xl),
          modifier = Modifier.width(292.dp),
        ) {
          drawerSheetContent()
        }
      },
      content = scaffoldContent,
    )
  }
}

@Composable
private fun SideDrawerItem(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  badgeText: String? = null,
  onClick: () -> Unit,
) {
  NavigationDrawerItem(
    label = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(label, fontWeight = FontWeight.Bold)
        if (!badgeText.isNullOrBlank()) {
          BadgeChip(
            label = badgeText,
            containerColor = if (selected) PrimaryIndigo else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    icon = { Icon(icon, contentDescription = null) },
    selected = selected,
    onClick = onClick,
    colors = NavigationDrawerItemDefaults.colors(
      selectedContainerColor = PrimaryIndigo.copy(alpha = 0.15f),
      selectedIconColor = PrimaryIndigo,
      selectedTextColor = PrimaryIndigo,
      unselectedContainerColor = Color.Transparent,
      unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
      unselectedTextColor = MaterialTheme.colorScheme.onSurface,
    ),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
  )
}
