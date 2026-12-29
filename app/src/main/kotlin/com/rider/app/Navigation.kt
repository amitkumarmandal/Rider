package com.rider.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.GroupRole
import com.rider.app.core.model.ProvisioningStatus
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.screens.admin.AdminScreen
import com.rider.app.ui.screens.admin.GroupFirebaseConfigScreen
import com.rider.app.ui.screens.admin.SuperAdminGroupsScreen
import com.rider.app.ui.screens.auth.AuthScreen
import com.rider.app.ui.screens.calendar.SmartCalendarScreen
import com.rider.app.ui.screens.chat.ChatScreen
import com.rider.app.ui.screens.dashboard.DashboardScreen
import com.rider.app.ui.screens.details.TourDetailsScreen
import com.rider.app.ui.screens.maps.RidingNavigationScreen
import com.rider.app.ui.screens.maps.TourMapScreen
import com.rider.app.ui.screens.media.MediaHubScreen
import com.rider.app.ui.screens.settings.AppSettingsScreen
import com.rider.app.ui.screens.tours.TourListScreen
import com.rider.app.ui.screens.voting.CreatePollScreen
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
  CHAT("Chat", "Group Chat", Icons.Default.Forum),
  MEDIA("Media", "Media", Icons.Default.PhotoLibrary),
  APP_SETTINGS("App Settings", "App Settings", Icons.Default.Settings),
  ADMIN_FIREBASE_CONFIG("Firebase Configuration", "Admin • Firebase Config", Icons.Default.CloudQueue),
  ADMIN_MEMBER_REGISTER("Member Register", "Admin • Member Register", Icons.Default.PersonAdd),
  ADMIN_CREATE_POLL("Create Poll", "Admin • Create Poll", Icons.Default.AddChart),
  ADMIN_STORAGE_SETUP("Storage Setup", "Admin • Storage Setup", Icons.Default.CloudSync),
  ADMIN_LOCAL_DB("Local DB & Sync", "Admin • Local DB", Icons.Default.Storage),
  SUPER_ADMIN_GROUPS("Groups", "Super Admin • Groups", Icons.Default.Groups),
  SUPER_ADMIN_ADMINS("Administrators", "Super Admin • Administrators", Icons.Default.Security),
}

@Composable
fun RiderNavigation(repository: RiderRepository) {
  val backStack = rememberNavBackStack(HomeTabsRoute())
  var activeDest by remember { mutableStateOf(SideNavDestination.DASHBOARD) }
  var mediaInitialTourId by remember { mutableStateOf<String?>(null) }
  var justPublishedPollTitle by remember { mutableStateOf<String?>(null) }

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
          justPublishedPollTitle = justPublishedPollTitle,
          onConsumePublishedBanner = { justPublishedPollTitle = null },
          onPollPublished = { publishedTitle ->
            justPublishedPollTitle = publishedTitle
            activeDest = SideNavDestination.VOTING
          },
          onTriggerCreatePoll = {
            activeDest = SideNavDestination.ADMIN_CREATE_POLL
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
  justPublishedPollTitle: String?,
  onConsumePublishedBanner: () -> Unit,
  onPollPublished: (String) -> Unit,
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
  val appSettings by repository.appSettings.collectAsState()
  val groups by repository.groups.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val effectiveRole = GroupPermissions.effectiveRole(currentUser, activeGroup)
  var showNotificationsSheet by remember { mutableStateOf(false) }
  var showGroupSwitcherSheet by remember { mutableStateOf(false) }
  var superAdminExpanded by remember { mutableStateOf(true) }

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
          Image(
            painter = painterResource(id = R.drawable.rider_brand_logo),
            contentDescription = "Rider App Icon",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(52.dp)
              .clip(CircleShape),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(appSettings.appTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
              "${currentUser?.name ?: "Guest"} • ${appSettings.defaultHubCity}",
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
        label = "Group Chat",
        icon = Icons.Default.Forum,
        selected = activeDest == SideNavDestination.CHAT,
        onClick = { navigateAndClose(SideNavDestination.CHAT) },
      )
      SideDrawerItem(
        label = "Media",
        icon = Icons.Default.PhotoLibrary,
        selected = activeDest == SideNavDestination.MEDIA,
        onClick = { navigateAndClose(SideNavDestination.MEDIA) },
      )
      SideDrawerItem(
        label = "My Settings",
        icon = Icons.Default.Settings,
        selected = activeDest == SideNavDestination.APP_SETTINGS,
        onClick = { navigateAndClose(SideNavDestination.APP_SETTINGS) },
      )

      Spacer(Modifier.height(RiderSpacing.xs))
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))
      Spacer(Modifier.height(RiderSpacing.xs))

      // Expandable Group Admin Menu Section (role-scoped)
      if (effectiveRole == GroupRole.GROUP_ADMIN || currentUser?.role == UserRole.ADMIN || currentUser?.role == UserRole.LEADER) {
        val isAdminSectionSelected = activeDest in setOf(
          SideNavDestination.ADMIN_FIREBASE_CONFIG,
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
              label = "Firebase Configuration",
              icon = Icons.Default.CloudQueue,
              badgeText = activeGroup?.status?.label,
              selected = activeDest == SideNavDestination.ADMIN_FIREBASE_CONFIG,
              onClick = { navigateAndClose(SideNavDestination.ADMIN_FIREBASE_CONFIG) },
            )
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
              label = "Create Tour",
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
      }

      if (currentUser?.isSuperAdmin == true) {
        Spacer(Modifier.height(RiderSpacing.xs))
        NavigationDrawerItem(
          label = {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Super Admin", fontWeight = FontWeight.Bold)
              Icon(
                imageVector = if (superAdminExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          },
          icon = { Icon(Icons.Default.Security, contentDescription = null) },
          selected = false,
          onClick = { superAdminExpanded = !superAdminExpanded },
          modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
        AnimatedVisibility(visible = superAdminExpanded) {
          Column(modifier = Modifier.padding(start = RiderSpacing.lg), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SideDrawerItem(
              label = "Groups",
              icon = Icons.Default.Groups,
              badgeText = groups.size.toString(),
              selected = activeDest == SideNavDestination.SUPER_ADMIN_GROUPS,
              onClick = { navigateAndClose(SideNavDestination.SUPER_ADMIN_GROUPS) },
            )
            SideDrawerItem(
              label = "Administrators",
              icon = Icons.Default.AdminPanelSettings,
              selected = activeDest == SideNavDestination.SUPER_ADMIN_ADMINS,
              onClick = { navigateAndClose(SideNavDestination.SUPER_ADMIN_ADMINS) },
            )
          }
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

  val openPollsCount = polls.count { !it.isClosed }
  val notificationCount = openPollsCount + if (currentUser?.role == UserRole.ADMIN) pendingRegistrations else 0

  val scaffoldContent: @Composable () -> Unit = {
    Scaffold(
      topBar = {
        Column {
          TopAppBar(
            title = {
              Column {
                Text(activeDest.topTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                  "${activeGroup?.name ?: appSettings.appTitle} • ${effectiveRole.label}",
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
              IconButton(onClick = { showGroupSwitcherSheet = true }) {
                Icon(Icons.Default.Groups, contentDescription = "Switch Active Group")
              }
              IconButton(onClick = { showNotificationsSheet = true }) {
                BadgedBox(
                  badge = {
                    if (notificationCount > 0) {
                      Badge { Text(notificationCount.toString()) }
                    }
                  },
                ) {
                  Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                }
              }
              IconButton(onClick = onOpenAuth) {
                Icon(Icons.Default.AccountCircle, contentDescription = "Switch Profile")
              }
            },
          )
          RiderDivider()
        }
      },
      bottomBar = {
        val bottomTabs = listOf(
          Triple(SideNavDestination.DASHBOARD, "Home", Icons.Default.Home),
          Triple(SideNavDestination.CALENDAR, "Calendar", Icons.Default.CalendarMonth),
          Triple(SideNavDestination.TOUR, "Tours", Icons.Default.TwoWheeler),
          Triple(SideNavDestination.VOTING, "Polls", Icons.Default.HowToVote),
          Triple(SideNavDestination.CHAT, "Chat", Icons.Default.Forum),
        )
        Column {
          RiderDivider()
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            bottomTabs.forEach { (dest, label, icon) ->
              val isSelected = activeDest == dest || (dest == SideNavDestination.VOTING && activeDest == SideNavDestination.ADMIN_CREATE_POLL)
              NavigationBarItem(
                selected = isSelected,
                onClick = { onSelectDest(dest) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = PrimaryIndigo,
                  selectedTextColor = PrimaryIndigo,
                  indicatorColor = PrimaryIndigo.copy(alpha = 0.14f),
                ),
              )
            }
          }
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
            onOpenTourDetails = onOpenTourDetails,
            onProposePollFromWindow = if (effectiveRole == GroupRole.GROUP_ADMIN || currentUser?.role == UserRole.ADMIN) {
              { _, _, _, _ -> onTriggerCreatePoll() }
            } else null,
          )
          SideNavDestination.VOTING -> VotingScreen(
            repository = repository,
            justPublishedPollTitle = justPublishedPollTitle,
            onConsumePublishedBanner = onConsumePublishedBanner,
            onOpenCreatePoll = onTriggerCreatePoll,
            onTourCreatedFromPoll = onOpenTourDetails,
          )
          SideNavDestination.ADMIN_CREATE_POLL -> CreatePollScreen(
            repository = repository,
            onPollPublished = onPollPublished,
            onCancel = { onSelectDest(SideNavDestination.VOTING) },
          )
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
          SideNavDestination.CHAT -> ChatScreen(repository = repository)
          SideNavDestination.APP_SETTINGS -> AppSettingsScreen(repository = repository)
          SideNavDestination.ADMIN_FIREBASE_CONFIG -> GroupFirebaseConfigScreen(repository = repository)
          SideNavDestination.SUPER_ADMIN_GROUPS -> SuperAdminGroupsScreen(repository = repository, showAdministratorsFocus = false)
          SideNavDestination.SUPER_ADMIN_ADMINS -> SuperAdminGroupsScreen(repository = repository, showAdministratorsFocus = true)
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
  if (showGroupSwitcherSheet) {
    ModalBottomSheet(onDismissRequest = { showGroupSwitcherSheet = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = RiderSpacing.lg, vertical = RiderSpacing.md),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        Text("Select Active Rider Group", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        groups.filter { currentUser?.isSuperAdmin == true || currentUser?.id in it.memberIds }.forEach { grp ->
          val isCurrent = activeGroup?.id == grp.id
          NavigationDrawerItem(
            label = {
              Column {
                Text(grp.name, fontWeight = FontWeight.Bold)
                Text("${grp.defaultLocation} • ${grp.namedDatabaseId} • ${grp.status.label}", style = MaterialTheme.typography.labelSmall)
              }
            },
            icon = { Icon(Icons.Default.Groups, contentDescription = null) },
            selected = isCurrent,
            onClick = {
              repository.switchActiveGroup(grp.id)
              showGroupSwitcherSheet = false
            },
          )
        }
        Spacer(Modifier.height(RiderSpacing.md))
      }
    }
  }

  if (showNotificationsSheet) {
    ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = RiderSpacing.lg, vertical = RiderSpacing.md),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        Text("Notifications (${notificationCount})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (openPollsCount > 0) {
          Text("• $openPollsCount open voting poll(s) awaiting member votes.", style = MaterialTheme.typography.bodyMedium)
        }
        if (currentUser?.role == UserRole.ADMIN && pendingRegistrations > 0) {
          Text("• $pendingRegistrations pending member registration(s) in Admin.", style = MaterialTheme.typography.bodyMedium)
        }
        if (notificationCount == 0) {
          Text("You're all caught up! No pending alerts.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(RiderSpacing.md))
      }
    }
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
