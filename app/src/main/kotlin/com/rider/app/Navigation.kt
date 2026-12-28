package com.rider.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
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
import com.rider.app.ui.theme.RiderMotion

@Composable
fun RiderNavigation(repository: RiderRepository) {
  val backStack = rememberNavBackStack(HomeTabsRoute())
  var selectedTab by remember { mutableIntStateOf(0) }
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
        HomeTabsShell(
          repository = repository,
          selectedTab = selectedTab,
          onSelectTab = { selectedTab = it },
          mediaInitialTourId = mediaInitialTourId,
          openCreatePollOnVoting = openCreatePollOnVoting,
          onConsumeCreatePollFlag = { openCreatePollOnVoting = false },
          onOpenAdmin = { backStack.add(AdminRoute) },
          onOpenAuth = { backStack.add(AuthRoute) },
          onOpenTourDetails = { tourId -> backStack.add(TourDetailsRoute(tourId)) },
          onOpenLiveRide = { tourId -> backStack.add(LiveRideRoute(tourId)) },
          onOpenWizard = { o, d, s, e -> backStack.add(WizardRoute(o, d, s, e)) },
          onJumpMedia = { tourId ->
            mediaInitialTourId = tourId
            selectedTab = 4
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

      entry<AdminRoute> {
        Scaffold(
          topBar = {
            @OptIn(ExperimentalMaterial3Api::class)
            Column {
              TopAppBar(
                title = { Text("Rider Admin", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                  IconButton(onClick = { backStack.removeLastOrNull() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                  }
                },
              )
              RiderDivider()
            }
          },
        ) { pad ->
          Box(modifier = Modifier.padding(pad)) {
            AdminScreen(
              repository = repository,
              onOpenCreatePoll = {
                openCreatePollOnVoting = true
                selectedTab = 2
                backStack.removeLastOrNull()
              },
              onOpenTourDetails = { tourId -> backStack.add(TourDetailsRoute(tourId)) },
              onSwitchAccount = { backStack.add(AuthRoute) },
            )
          }
        }
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTabsShell(
  repository: RiderRepository,
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  mediaInitialTourId: String?,
  openCreatePollOnVoting: Boolean,
  onConsumeCreatePollFlag: () -> Unit,
  onOpenAdmin: () -> Unit,
  onOpenAuth: () -> Unit,
  onOpenTourDetails: (String) -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenWizard: (String?, String?, String?, String?) -> Unit,
  onJumpMedia: (String?) -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val tabs = listOf(
    "Dashboard" to Icons.Default.Dashboard,
    "Calendar" to Icons.Default.CalendarMonth,
    "Voting" to Icons.Default.HowToVote,
    "Tours" to Icons.Default.TwoWheeler,
    "Media" to Icons.Default.PhotoLibrary,
  )

  Scaffold(
    topBar = {
      Column {
        TopAppBar(
          title = {
            Column {
              Text(tabs[selectedTab].first, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
              Text(
                "Rider • ${currentUser?.name ?: "Guest"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          },
          colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
          actions = {
            if (currentUser?.role == UserRole.ADMIN) {
              IconButton(onClick = onOpenAdmin) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Console")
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
      Column {
        RiderDivider()
        NavigationBar(
          containerColor = MaterialTheme.colorScheme.surface,
          tonalElevation = 0.dp,
        ) {
          tabs.forEachIndexed { idx, (label, icon) ->
            NavigationBarItem(
              selected = selectedTab == idx,
              onClick = { onSelectTab(idx) },
              icon = { Icon(icon, contentDescription = label) },
              label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }
      }
    },
  ) { innerPadding ->
    AnimatedContent(
      targetState = selectedTab,
      transitionSpec = {
        fadeIn(tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo)) togetherWith
          fadeOut(tween(RiderMotion.FastMs, easing = RiderMotion.EaseOutExpo))
      },
      label = "homeTabTransition",
      modifier = Modifier.padding(innerPadding),
    ) { tab ->
      when (tab) {
        0 -> DashboardScreen(
          repository = repository,
          onOpenTourDetails = onOpenTourDetails,
          onOpenLiveRide = onOpenLiveRide,
          onOpenWizard = { onOpenWizard(null, null, null, null) },
          onOpenCalendar = { onSelectTab(1) },
          onOpenVoting = { onSelectTab(2) },
          onOpenMedia = onJumpMedia,
        )
        1 -> SmartCalendarScreen(
          repository = repository,
          onPlanTourFromWindow = { o, d, s, e -> onOpenWizard(o, d, s, e) },
        )
        2 -> {
          LaunchedEffect(openCreatePollOnVoting) {
            if (openCreatePollOnVoting) onConsumeCreatePollFlag()
          }
          VotingScreen(
            repository = repository,
            initialShowCreateDialog = openCreatePollOnVoting,
            onTourCreatedFromPoll = onOpenTourDetails,
          )
        }
        3 -> TourListScreen(
          repository = repository,
          onOpenTourDetails = onOpenTourDetails,
          onOpenWizard = { onOpenWizard(null, null, null, null) },
          onOpenSmartCalendar = { onSelectTab(1) },
        )
        4 -> MediaHubScreen(
          repository = repository,
          initialTourId = mediaInitialTourId,
        )
      }
    }
  }
}
