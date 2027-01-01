package com.rider.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.rider.app.ui.viewmodel.RiderViewModelFactory
import com.rider.app.ui.viewmodel.SessionViewModel
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.GroupRole
import com.rider.app.core.model.ProvisioningStatus
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.screens.admin.ConfigurationScreen
import com.rider.app.ui.screens.admin.ConfigurationTab
import com.rider.app.ui.screens.admin.PeopleScreen
import com.rider.app.ui.screens.admin.SuperAdminGroupsScreen
import com.rider.app.ui.screens.auth.AuthScreen
import com.rider.app.ui.screens.calendar.SmartCalendarScreen
import com.rider.app.ui.screens.chat.ChatScreen
import com.rider.app.ui.screens.dashboard.DashboardScreen
import com.rider.app.ui.screens.details.TourDetailsScreen
import com.rider.app.ui.screens.maps.RidingNavigationScreen
import com.rider.app.ui.screens.maps.TourMapScreen
import com.rider.app.ui.screens.media.MediaHubScreen
import com.rider.app.ui.screens.splash.MotoRideSplashScreen
import com.rider.app.ui.screens.tours.TourListScreen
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
  TOUR("Tour", "Tour", Icons.Default.TwoWheeler),
  CHAT("Chat", "Group Chat", Icons.Default.Forum),
  MEDIA("Media", "Media", Icons.Default.PhotoLibrary),
  ADMIN_FIREBASE_CONFIG("Configuration", "Group Configuration", Icons.Default.Tune),
  ADMIN_MEMBER_REGISTER("Member Register", "Admin • Member Register", Icons.Default.PersonAdd),
  ADMIN_STORAGE_SETUP("Storage Setup", "Group Configuration", Icons.Default.CloudSync),
  ADMIN_CONFIGURATION("Configuration", "Group Configuration", Icons.Default.Tune),
  ADMIN_LOCAL_DB("Local DB & Sync", "Admin • Local DB", Icons.Default.Storage),
  SUPER_ADMIN_GROUPS("Groups & Admins", "Rider Group", Icons.Default.Groups),
  SUPER_ADMIN_USER_REGISTRATION("User Registration", "User Registration", Icons.Default.PersonAdd),
}

@Composable
fun RiderNavigation(repository: RiderRepository) {
  val sessionVm: SessionViewModel = viewModel(factory = RiderViewModelFactory(repository))
  val isSessionReady by sessionVm.isSessionReady.collectAsStateWithLifecycle()
  val currentUser by sessionVm.currentUser.collectAsStateWithLifecycle()
  val savedDestName by sessionVm.savedDestination.collectAsStateWithLifecycle()

  val backStack = rememberNavBackStack(AuthRoute)
  var showSplash by remember { mutableStateOf(true) }
  var activeDestName by rememberSaveable { mutableStateOf(SideNavDestination.DASHBOARD.name) }
  val activeDest = remember(activeDestName) {
    SideNavDestination.entries.firstOrNull { it.name == activeDestName } ?: SideNavDestination.DASHBOARD
  }
  var mediaInitialTourId by rememberSaveable { mutableStateOf<String?>(null) }

  // Restore persisted login session & destination across app restarts
  LaunchedEffect(isSessionReady, currentUser?.id) {
    if (isSessionReady && currentUser != null && backStack.lastOrNull() == AuthRoute) {
      val restored = SideNavDestination.entries.firstOrNull { it.name == savedDestName } ?: SideNavDestination.DASHBOARD
      activeDestName = restored.name
      backStack.clear()
      backStack.add(HomeTabsRoute())
    }
  }

  Box(modifier = Modifier.fillMaxSize()) {
    if (isSessionReady) {
      NavDisplay(
    backStack = backStack,
    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
    entryProvider = entryProvider {
      entry<AuthRoute> {
        AuthScreen(
          repository = repository,
          onSignedIn = {
            if (backStack.lastOrNull() == AuthRoute) {
              backStack.clear()
              backStack.add(HomeTabsRoute())
            }
          },
        )
      }

      entry<HomeTabsRoute> {
        LeftPanelShell(
          repository = repository,
          activeDest = activeDest,
          onSelectDest = { dest ->
            activeDestName = dest.name
            sessionVm.saveDestination(dest.name)
          },
          mediaInitialTourId = mediaInitialTourId,
          onOpenAuth = {
            sessionVm.signOut()
            activeDestName = SideNavDestination.DASHBOARD.name
            mediaInitialTourId = null
            backStack.clear()
            backStack.add(AuthRoute)
          },
          onOpenTourDetails = { tourId -> backStack.add(TourDetailsRoute(tourId)) },
          onOpenLiveRide = { tourId -> backStack.add(LiveRideRoute(tourId)) },
          onOpenWizard = { o, d, s, e -> backStack.add(WizardRoute(o, d, s, e)) },
          onJumpMedia = { tourId ->
            mediaInitialTourId = tourId
            activeDestName = SideNavDestination.MEDIA.name
            sessionVm.saveDestination(SideNavDestination.MEDIA.name)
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

    if (showSplash) {
      MotoRideSplashScreen(
        isSessionReady = isSessionReady,
        onSplashFinished = { showSplash = false },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeftPanelShell(
  repository: RiderRepository,
  activeDest: SideNavDestination,
  onSelectDest: (SideNavDestination) -> Unit,
  mediaInitialTourId: String?,
  onOpenAuth: () -> Unit,
  onOpenTourDetails: (String) -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenWizard: (String?, String?, String?, String?) -> Unit,
  onJumpMedia: (String?) -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val users by repository.users.collectAsState()
  val tours by repository.tours.collectAsState()
  val groups by repository.groups.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val effectiveRole = GroupPermissions.effectiveRole(currentUser, activeGroup)
  var showNotificationsPopup by remember { mutableStateOf(false) }
  var showProfilePopup by remember { mutableStateOf(false) }
  var showChangePasswordDialog by remember { mutableStateOf(false) }
  var showGroupSwitcherSheet by remember { mutableStateOf(false) }
  var superAdminExpanded by remember { mutableStateOf(true) }

  val hasGroupAdminAccess = GroupPermissions.hasAnyGroupAdminAccess(currentUser, groups)
  val isSuperAdmin = currentUser?.isSuperAdmin == true
  val effectiveDest = when (activeDest) {
    SideNavDestination.ADMIN_CONFIGURATION,
    SideNavDestination.ADMIN_FIREBASE_CONFIG,
    SideNavDestination.ADMIN_MEMBER_REGISTER,
    SideNavDestination.ADMIN_STORAGE_SETUP,
    SideNavDestination.ADMIN_LOCAL_DB -> if (hasGroupAdminAccess) activeDest else SideNavDestination.DASHBOARD
    SideNavDestination.SUPER_ADMIN_GROUPS,
    SideNavDestination.SUPER_ADMIN_USER_REGISTRATION -> if (isSuperAdmin) activeDest else SideNavDestination.DASHBOARD
    else -> activeDest
  }
  LaunchedEffect(activeDest, effectiveDest) {
    if (activeDest != effectiveDest) {
      onSelectDest(effectiveDest)
    }
  }

  val pendingRegistrations = if (isSuperAdmin) {
    users.count { it.status == RegistrationStatus.PENDING }
  } else {
    val activeGroupUserIds = activeGroup?.let { it.memberIds + it.allAdminIds() }.orEmpty().toSet()
    users.count { it.id in activeGroupUserIds && it.status == RegistrationStatus.PENDING }
  }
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
            Text(
              "Rider",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = ChampagneGlassTokens.HeadingDark,
            )
            Text(
              "${currentUser?.name ?: "Guest"} • ${activeGroup?.defaultLocation ?: currentUser?.homeCity ?: "Kolkata"}",
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGlassTokens.MutedSlate,
            )
          }
          BadgeChip(
            label = effectiveRole.label.uppercase(),
            containerColor = ChampagneGlassTokens.AmberPillBg,
            contentColor = ChampagneGlassTokens.BronzeGold,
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
        selected = effectiveDest == SideNavDestination.DASHBOARD,
        onClick = { navigateAndClose(SideNavDestination.DASHBOARD) },
      )
      SideDrawerItem(
        label = "Calendar",
        icon = Icons.Default.CalendarMonth,
        selected = effectiveDest == SideNavDestination.CALENDAR,
        onClick = { navigateAndClose(SideNavDestination.CALENDAR) },
      )
      SideDrawerItem(
        label = "Tour",
        icon = Icons.Default.TwoWheeler,
        badgeText = tours.size.takeIf { it > 0 }?.toString(),
        selected = effectiveDest == SideNavDestination.TOUR,
        onClick = { navigateAndClose(SideNavDestination.TOUR) },
      )
      SideDrawerItem(
        label = "Group Chat",
        icon = Icons.Default.Forum,
        selected = effectiveDest == SideNavDestination.CHAT,
        onClick = { navigateAndClose(SideNavDestination.CHAT) },
      )
      SideDrawerItem(
        label = "Media",
        icon = Icons.Default.PhotoLibrary,
        selected = effectiveDest == SideNavDestination.MEDIA,
        onClick = { navigateAndClose(SideNavDestination.MEDIA) },
      )

      Spacer(Modifier.height(RiderSpacing.xs))
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))
      Spacer(Modifier.height(RiderSpacing.xs))

      // Expandable Group Admin Menu Section (only when assigned as Group Admin, or non-Super-Admin Admin/Leader)
      if (effectiveRole == GroupRole.GROUP_ADMIN || GroupPermissions.hasAnyGroupAdminAccess(currentUser, groups)) {
        val isAdminSectionSelected = effectiveDest in setOf(
          SideNavDestination.ADMIN_CONFIGURATION,
          SideNavDestination.ADMIN_FIREBASE_CONFIG,
          SideNavDestination.ADMIN_MEMBER_REGISTER,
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
                  BadgeChip("$pendingRegistrations", ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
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
          selected = false,
          onClick = { adminExpanded = !adminExpanded },
          colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = ChampagneGlassTokens.BronzeGold,
            unselectedTextColor = ChampagneGlassTokens.HeadingDark,
          ),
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
              label = "Configuration",
              icon = Icons.Default.Tune,
              selected = effectiveDest in setOf(
                SideNavDestination.ADMIN_CONFIGURATION,
                SideNavDestination.ADMIN_FIREBASE_CONFIG,
                SideNavDestination.ADMIN_STORAGE_SETUP,
              ),
              onClick = { navigateAndClose(SideNavDestination.ADMIN_CONFIGURATION) },
            )
            SideDrawerItem(
              label = "Member Register",
              icon = Icons.Default.PersonAdd,
              badgeText = pendingRegistrations.takeIf { it > 0 }?.toString(),
              selected = effectiveDest == SideNavDestination.ADMIN_MEMBER_REGISTER,
              onClick = { navigateAndClose(SideNavDestination.ADMIN_MEMBER_REGISTER) },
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
          colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent,
            unselectedIconColor = ChampagneGlassTokens.BronzeGold,
            unselectedTextColor = ChampagneGlassTokens.HeadingDark,
          ),
          modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
        )
        AnimatedVisibility(visible = superAdminExpanded) {
          Column(modifier = Modifier.padding(start = RiderSpacing.lg), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SideDrawerItem(
              label = "Groups & Admins",
              icon = Icons.Default.Groups,
              badgeText = groups.size.toString(),
              selected = effectiveDest == SideNavDestination.SUPER_ADMIN_GROUPS,
              onClick = { navigateAndClose(SideNavDestination.SUPER_ADMIN_GROUPS) },
            )
            SideDrawerItem(
              label = "User Registration",
              icon = Icons.Default.PersonAdd,
              badgeText = users.size.toString(),
              selected = effectiveDest == SideNavDestination.SUPER_ADMIN_USER_REGISTRATION,
              onClick = { navigateAndClose(SideNavDestination.SUPER_ADMIN_USER_REGISTRATION) },
            )
          }
        }
      }

      Spacer(Modifier.weight(1f, fill = true))
      RiderDivider(modifier = Modifier.padding(horizontal = RiderSpacing.md))

      // Footer Switch Profile Action
      NavigationDrawerItem(
        label = { Text("Switch Account / Profile", fontWeight = FontWeight.SemiBold) },
        icon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
        selected = false,
        colors = NavigationDrawerItemDefaults.colors(
          unselectedContainerColor = Color.Transparent,
          unselectedIconColor = ChampagneGlassTokens.BronzeGold,
          unselectedTextColor = ChampagneGlassTokens.HeadingDark,
        ),
        onClick = {
          if (!isWideScreen) scope.launch { drawerState.close() }
          onOpenAuth()
        },
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding).padding(vertical = RiderSpacing.xs),
      )
      Spacer(Modifier.navigationBarsPadding())
    }
  }

  val taggedGroups = groups.filter {
    currentUser?.isSuperAdmin == true ||
      currentUser?.id in it.memberIds ||
      currentUser?.id in it.allAdminIds()
  }
  val isGroupAdmin = GroupPermissions.isGroupAdmin(currentUser, activeGroup)
  val notificationCount = if (isGroupAdmin) pendingRegistrations else 0

  val scaffoldContent: @Composable () -> Unit = {
    Box(modifier = Modifier.fillMaxSize()) {
      com.rider.app.ui.theme.ChampagnePearlCanvas()
      Scaffold(
        containerColor = Color.Transparent,
        topBar = {
        Column {
          TopAppBar(
            title = {
              Column {
                if (effectiveDest == SideNavDestination.SUPER_ADMIN_GROUPS) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("Rider ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Group")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else if (effectiveDest == SideNavDestination.CHAT) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("Group ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Chat")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else if (effectiveDest in setOf(
                    SideNavDestination.ADMIN_CONFIGURATION,
                    SideNavDestination.ADMIN_FIREBASE_CONFIG,
                    SideNavDestination.ADMIN_STORAGE_SETUP,
                  )
                ) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("Group ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Configuration")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else if (effectiveDest == SideNavDestination.TOUR) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("Rider ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Tours")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else if (effectiveDest == SideNavDestination.ADMIN_MEMBER_REGISTER) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("Admin • ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Member Register")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else if (effectiveDest == SideNavDestination.SUPER_ADMIN_USER_REGISTRATION) {
                  Text(
                    text = androidx.compose.ui.text.buildAnnotatedString {
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.HeadingDark)) {
                        append("User ")
                      }
                      withStyle(androidx.compose.ui.text.SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
                        append("Registration")
                      }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                  )
                } else {
                  Text(
                    effectiveDest.topTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ChampagneGlassTokens.HeadingDark,
                  )
                }
                Text(
                  "${activeGroup?.name ?: "Rider"} • ${effectiveRole.label}",
                  style = MaterialTheme.typography.labelSmall,
                  color = ChampagneGlassTokens.MutedSlate,
                )
              }
            },
            navigationIcon = {
              if (!isWideScreen) {
                IconButton(
                  onClick = { scope.launch { drawerState.open() } },
                  modifier = Modifier
                    .padding(start = 6.dp)
                    .size(40.dp)
                    .shadow(4.dp, CircleShape, ambientColor = ChampagneGlassTokens.ShadowAmbient, spotColor = ChampagneGlassTokens.ShadowAmbient)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.90f))
                    .border(1.dp, ChampagneGlassTokens.GoldBorder, CircleShape),
                ) {
                  Icon(Icons.Default.Menu, contentDescription = "Open side menu", tint = ChampagneGlassTokens.HeadingDark)
                }
              }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White.copy(alpha = 0.86f)),
            actions = {
              if (taggedGroups.size > 1) {
                IconButton(
                  onClick = { showGroupSwitcherSheet = true },
                  modifier = Modifier
                    .padding(end = 8.dp)
                    .size(40.dp)
                    .shadow(4.dp, CircleShape, ambientColor = ChampagneGlassTokens.ShadowAmbient, spotColor = ChampagneGlassTokens.ShadowAmbient)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.90f))
                    .border(1.dp, ChampagneGlassTokens.GoldBorder, CircleShape),
                ) {
                  Icon(Icons.Default.Groups, contentDescription = "Switch Active Group", tint = ChampagneGlassTokens.HeadingDark)
                }
              }
              val notificationsActive = showNotificationsPopup
              IconButton(
                onClick = {
                  showProfilePopup = false
                  showNotificationsPopup = !showNotificationsPopup
                },
                modifier = Modifier
                  .padding(end = 8.dp)
                  .size(40.dp)
                  .shadow(
                    elevation = if (notificationsActive) 8.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = if (notificationsActive) ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f) else ChampagneGlassTokens.ShadowAmbient,
                    spotColor = if (notificationsActive) ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f) else ChampagneGlassTokens.ShadowAmbient,
                  )
                  .clip(CircleShape)
                  .background(
                    if (notificationsActive) Color(0xFFFEF7E8) else Color.White.copy(alpha = 0.90f),
                  )
                  .border(
                    width = if (notificationsActive) 1.5.dp else 1.dp,
                    color = if (notificationsActive) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
                    shape = CircleShape,
                  ),
              ) {
                BadgedBox(
                  badge = {
                    if (notificationCount > 0) {
                      Badge(containerColor = ChampagneGlassTokens.GoldAccent)
                    }
                  },
                ) {
                  Icon(
                    Icons.Default.Notifications,
                    contentDescription = "Notifications",
                    tint = if (notificationsActive) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.HeadingDark,
                  )
                }
              }
              val profileActive = showProfilePopup
              IconButton(
                onClick = {
                  showNotificationsPopup = false
                  showProfilePopup = !showProfilePopup
                },
                modifier = Modifier
                  .padding(end = 10.dp)
                  .size(40.dp)
                  .shadow(
                    elevation = if (profileActive) 8.dp else 4.dp,
                    shape = CircleShape,
                    ambientColor = if (profileActive) ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f) else ChampagneGlassTokens.ShadowAmbient,
                    spotColor = if (profileActive) ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f) else ChampagneGlassTokens.ShadowAmbient,
                  )
                  .clip(CircleShape)
                  .background(
                    if (profileActive) Color(0xFFFEF7E8) else Color.White.copy(alpha = 0.90f),
                  )
                  .border(
                    width = if (profileActive) 1.5.dp else 1.dp,
                    color = if (profileActive) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
                    shape = CircleShape,
                  ),
              ) {
                Icon(
                  Icons.Default.AccountCircle,
                  contentDescription = "Profile",
                  tint = if (profileActive) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.HeadingDark,
                )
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
          Triple(SideNavDestination.CHAT, "Chat", Icons.Default.Forum),
        )
        Surface(
          color = Color.White.copy(alpha = 0.90f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(thickness = 0.5.dp, color = ChampagneGlassTokens.GoldBorder)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              bottomTabs.forEach { (dest, label, icon) ->
                val isSelected = effectiveDest == dest
                val tintColor = if (isSelected) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                      interactionSource = remember { MutableInteractionSource() },
                      indication = null,
                      role = Role.Tab,
                    ) { onSelectDest(dest) },
                ) {
                  if (isSelected) {
                    Box(
                      modifier = Modifier
                        .align(Alignment.TopCenter)
                        .width(44.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                          Brush.horizontalGradient(
                            listOf(ChampagneGlassTokens.GoldBright, ChampagneGlassTokens.GoldButtonEnd),
                          ),
                        ),
                    )
                  }
                  Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                  ) {
                    Icon(
                      imageVector = icon,
                      contentDescription = label,
                      tint = tintColor,
                      modifier = Modifier.size(22.dp),
                    )
                    Text(
                      text = label,
                      fontSize = 11.5.sp,
                      color = tintColor,
                      maxLines = 1,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                  }
                }
              }
            }
          }
        }
      },
    ) { innerPadding ->
      AnimatedContent(
        targetState = effectiveDest,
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
            onOpenChat = { onSelectDest(SideNavDestination.CHAT) },
            onOpenMedia = onJumpMedia,
          )
          SideNavDestination.CALENDAR -> SmartCalendarScreen(
            repository = repository,
            onPlanTourFromWindow = { o, d, s, e ->
              if (GroupPermissions.isGroupAdmin(currentUser, activeGroup)) {
                onOpenWizard(o, d, s, e)
              }
            },
            onOpenTourDetails = onOpenTourDetails,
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
          SideNavDestination.ADMIN_CONFIGURATION,
          SideNavDestination.ADMIN_FIREBASE_CONFIG -> ConfigurationScreen(repository = repository, initialTab = ConfigurationTab.DATABASE)
          SideNavDestination.SUPER_ADMIN_GROUPS -> SuperAdminGroupsScreen(repository = repository, showAdministratorsFocus = true)
          SideNavDestination.SUPER_ADMIN_USER_REGISTRATION -> PeopleScreen(repository = repository, isSuperAdminMode = true)
          SideNavDestination.ADMIN_MEMBER_REGISTER -> PeopleScreen(repository = repository, isSuperAdminMode = false)
          SideNavDestination.ADMIN_STORAGE_SETUP -> ConfigurationScreen(repository = repository, initialTab = ConfigurationTab.STORAGE)
          SideNavDestination.ADMIN_LOCAL_DB -> ConfigurationScreen(repository = repository, initialTab = ConfigurationTab.DATABASE)
        }
      }
    }
    }
  }

  if (isWideScreen) {
    PermanentNavigationDrawer(
      drawerContent = {
        PermanentDrawerSheet(
          drawerContainerColor = ChampagneGlassTokens.BgTop,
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
          drawerContainerColor = ChampagneGlassTokens.BgTop,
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
    ModalBottomSheet(
      onDismissRequest = { showGroupSwitcherSheet = false },
      containerColor = ChampagneGlassTokens.BgTop,
      scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = RiderSpacing.lg, vertical = RiderSpacing.md),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        Text(
          "Select Active Rider Group",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = ChampagneGlassTokens.HeadingDark,
        )
        groups.filter {
          currentUser?.isSuperAdmin == true ||
            currentUser?.id in it.memberIds ||
            currentUser?.id in it.allAdminIds()
        }.forEach { grp ->
          val isCurrent = activeGroup?.id == grp.id
          NavigationDrawerItem(
            label = {
              Column {
                Text(grp.name, fontWeight = FontWeight.Bold)
                Text("${grp.defaultLocation} • ${grp.status.label}", style = MaterialTheme.typography.labelSmall)
              }
            },
            icon = { Icon(Icons.Default.Groups, contentDescription = null) },
            selected = isCurrent,
            colors = NavigationDrawerItemDefaults.colors(
              selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
              selectedIconColor = ChampagneGlassTokens.BronzeGold,
              selectedTextColor = ChampagneGlassTokens.BronzeGold,
            ),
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

  if (showNotificationsPopup) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val cardWidth = (configuration.screenWidthDp.dp * 0.76f).coerceIn(270.dp, 320.dp)
    val topAnchorOffset = WindowInsets.statusBars.getTop(density) + with(density) { 64.dp.roundToPx() }
    val easing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val popScale by animateFloatAsState(
      targetValue = if (animateIn) 1f else 0.92f,
      animationSpec = tween(durationMillis = 200, easing = easing),
      label = "notifPopoverScale",
    )
    val popAlpha by animateFloatAsState(
      targetValue = if (animateIn) 1f else 0f,
      animationSpec = tween(durationMillis = 180, easing = easing),
      label = "notifPopoverAlpha",
    )

    Popup(
      alignment = Alignment.TopStart,
      onDismissRequest = { showNotificationsPopup = false },
      properties = PopupProperties(focusable = true, clippingEnabled = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xFF0F172A).copy(alpha = 0.08f * popAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { showNotificationsPopup = false },
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(x = with(density) { (-16).dp.roundToPx() }, y = topAnchorOffset) }
            .width(cardWidth)
            .graphicsLayer {
              scaleX = popScale
              scaleY = popScale
              alpha = popAlpha
              transformOrigin = TransformOrigin(0.82f, 0f)
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) { /* consume clicks inside card */ },
        ) {
          val cardShape = RoundedCornerShape(22.dp)
          val borderGold = Color(0xFFD4AF6E).copy(alpha = 0.40f)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 7.dp)
              .shadow(
                elevation = 16.dp,
                shape = cardShape,
                ambientColor = Color(0xFF0F172A).copy(alpha = 0.14f),
                spotColor = Color(0xFF0F172A).copy(alpha = 0.14f),
              )
              .border(1.dp, borderGold, cardShape),
            shape = cardShape,
            color = Color.White.copy(alpha = 0.92f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(
                  Brush.verticalGradient(
                    listOf(
                      Color.White.copy(alpha = 0.94f),
                      Color(0xFFFAF6EE).copy(alpha = 0.94f),
                    ),
                  ),
                ),
            ) {
              // Header Row
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.92f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  shadowElevation = 3.dp,
                  modifier = Modifier.size(40.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Notifications,
                      contentDescription = null,
                      tint = ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Notifications",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                  )
                  Text(
                    text = if (notificationCount > 0) "$notificationCount unread" else "All caught up",
                    fontSize = 12.sp,
                    color = ChampagneGlassTokens.MutedSlate,
                  )
                }

                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.88f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { showNotificationsPopup = false },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Close,
                      contentDescription = "Close",
                      tint = Color(0xFF475569),
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }

              HorizontalDivider(
                thickness = 1.dp,
                color = Color(0xFFD4AF6E).copy(alpha = 0.22f),
              )

              // Body Area
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                if (notificationCount == 0) {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(64.dp)
                        .shadow(
                          elevation = 10.dp,
                          shape = CircleShape,
                          ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                          spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                        )
                        .clip(CircleShape)
                        .background(
                          Brush.radialGradient(
                            listOf(
                              Color(0xFFFEF3C7),
                              Color(0xFFF5D49B).copy(alpha = 0.55f),
                              Color.White.copy(alpha = 0.85f),
                            ),
                          ),
                        )
                        .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, CircleShape),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        Icons.Default.Notifications,
                        contentDescription = null,
                        tint = ChampagneGlassTokens.BronzeGold,
                        modifier = Modifier.size(32.dp),
                      )
                    }

                    Text(
                      text = "No new notifications",
                      fontSize = 15.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF0F172A),
                    )
                    Text(
                      text = "Polls, tour invites, and approvals\nappear here.",
                      fontSize = 13.sp,
                      color = ChampagneGlassTokens.MutedSlate,
                      textAlign = TextAlign.Center,
                    )
                  }
                } else {
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .heightIn(max = 280.dp)
                      .verticalScroll(rememberScrollState()),
                  ) {
                    if (isGroupAdmin && pendingRegistrations > 0) {
                      Row(
                        modifier = Modifier
                          .fillMaxWidth()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable {
                            showNotificationsPopup = false
                            onSelectDest(SideNavDestination.ADMIN_MEMBER_REGISTER)
                          }
                          .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Box(
                          modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ChampagneGlassTokens.AmberPillBg)
                            .border(1.dp, ChampagneGlassTokens.GoldBorder, CircleShape),
                          contentAlignment = Alignment.Center,
                        ) {
                          Icon(
                            Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = ChampagneGlassTokens.BronzeGold,
                            modifier = Modifier.size(18.dp),
                          )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = "Pending Member Approvals",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F172A),
                          )
                          Text(
                            text = "$pendingRegistrations member(s) awaiting review",
                            fontSize = 12.sp,
                            color = ChampagneGlassTokens.MutedSlate,
                          )
                        }
                        Box(
                          modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF59E0B)),
                        )
                      }
                    }
                  }
                }
              }
            }
          }

          // Top pointer caret aligned beneath Notification Bell center
          Canvas(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(end = 52.dp)
              .size(width = 12.dp, height = 8.dp),
          ) {
            val w = size.width
            val h = size.height
            val fillPath = Path().apply {
              moveTo(0f, h)
              lineTo(w / 2f, 0f)
              lineTo(w, h)
              close()
            }
            drawPath(path = fillPath, color = Color.White.copy(alpha = 0.94f))
            val strokePath = Path().apply {
              moveTo(0f, h)
              lineTo(w / 2f, 0f)
              lineTo(w, h)
            }
            drawPath(
              path = strokePath,
              color = borderGold,
              style = Stroke(width = 1.dp.toPx()),
            )
          }
        }
      }
    }
  }

  if (showProfilePopup) {
    val initials = (currentUser?.name ?: "R")
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
      .ifBlank { "R" }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val cardWidth = (configuration.screenWidthDp.dp * 0.76f).coerceIn(270.dp, 320.dp)
    val topAnchorOffset = WindowInsets.statusBars.getTop(density) + with(density) { 64.dp.roundToPx() }
    val easing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }
    val popScale by animateFloatAsState(
      targetValue = if (animateIn) 1f else 0.92f,
      animationSpec = tween(durationMillis = 200, easing = easing),
      label = "profilePopoverScale",
    )
    val popAlpha by animateFloatAsState(
      targetValue = if (animateIn) 1f else 0f,
      animationSpec = tween(durationMillis = 180, easing = easing),
      label = "profilePopoverAlpha",
    )

    Popup(
      alignment = Alignment.TopStart,
      onDismissRequest = { showProfilePopup = false },
      properties = PopupProperties(focusable = true, clippingEnabled = false),
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xFF0F172A).copy(alpha = 0.08f * popAlpha))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) { showProfilePopup = false },
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .offset { IntOffset(x = with(density) { (-16).dp.roundToPx() }, y = topAnchorOffset) }
            .width(cardWidth)
            .graphicsLayer {
              scaleX = popScale
              scaleY = popScale
              alpha = popAlpha
              transformOrigin = TransformOrigin(0.92f, 0f)
            }
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) { /* consume clicks inside card */ },
        ) {
          val cardShape = RoundedCornerShape(22.dp)
          val borderGold = Color(0xFFD4AF6E).copy(alpha = 0.40f)
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 7.dp)
              .shadow(
                elevation = 16.dp,
                shape = cardShape,
                ambientColor = Color(0xFF0F172A).copy(alpha = 0.14f),
                spotColor = Color(0xFF0F172A).copy(alpha = 0.14f),
              )
              .border(1.dp, borderGold, cardShape),
            shape = cardShape,
            color = Color.White.copy(alpha = 0.92f),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .background(
                  Brush.verticalGradient(
                    listOf(
                      Color.White.copy(alpha = 0.94f),
                      Color(0xFFFAF6EE).copy(alpha = 0.94f),
                    ),
                  ),
                )
                .padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              // Header row: Avatar + Name/Role + Close
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(48.dp)
                    .shadow(4.dp, CircleShape, ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.25f))
                    .clip(CircleShape)
                    .background(
                      Brush.verticalGradient(
                        listOf(Color(0xFF1E293B), Color(0xFF0F172A)),
                      ),
                    )
                    .border(2.dp, ChampagneGlassTokens.GoldAccent, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = initials,
                    color = ChampagneGlassTokens.GoldBright,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(
                    text = currentUser?.name ?: "Rider Profile",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFF5D49B).copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  ) {
                    Text(
                      text = effectiveRole.label.uppercase(),
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      letterSpacing = 0.5.sp,
                      color = ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                    )
                  }
                }

                Surface(
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.88f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  shadowElevation = 2.dp,
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { showProfilePopup = false },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Close,
                      contentDescription = "Close",
                      tint = Color(0xFF475569),
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }

              // Nested Details Sub-Card
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color(0xFFD4AF6E).copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                  ProfilePopupRow(Icons.Default.Phone, "Phone", currentUser?.phone ?: "-")
                  HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFD4AF6E).copy(alpha = 0.22f))
                  ProfilePopupRow(Icons.Default.Email, "Email", currentUser?.email?.ifBlank { "-" } ?: "-")
                  HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFD4AF6E).copy(alpha = 0.22f))
                  ProfilePopupRow(Icons.Default.LocationCity, "Home City", currentUser?.homeCity?.ifBlank { "Kolkata" } ?: "Kolkata")
                  HorizontalDivider(thickness = 0.5.dp, color = Color(0xFFD4AF6E).copy(alpha = 0.22f))
                  ProfilePopupRow(Icons.Default.Groups, "Active Group", activeGroup?.name ?: "None assigned")
                }
              }

              // Action Buttons (Stacked, 10dp gap)
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color.White.copy(alpha = 0.88f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button) {
                      showProfilePopup = false
                      showChangePasswordDialog = true
                    },
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Default.LockReset,
                      contentDescription = null,
                      tint = ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = "Change Password",
                      fontSize = 14.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = Color(0xFF0F172A),
                    )
                  }
                }

                val signOutInteraction = remember { MutableInteractionSource() }
                val signOutPressed by signOutInteraction.collectIsPressedAsState()
                val signOutScale by animateFloatAsState(
                  targetValue = if (signOutPressed) 0.97f else 1f,
                  animationSpec = tween(120),
                  label = "profileSignOutScale",
                )
                val ctaShape = RoundedCornerShape(999.dp)
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .graphicsLayer { scaleX = signOutScale; scaleY = signOutScale }
                    .shadow(
                      elevation = 5.dp,
                      shape = ctaShape,
                      ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                      spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                    )
                    .clip(ctaShape)
                    .background(
                      Brush.verticalGradient(
                        listOf(
                          Color(0xFFFFE082),
                          Color(0xFFF59E0B),
                          Color(0xFFD97706),
                        ),
                      ),
                    )
                    .border(
                      1.dp,
                      Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.75f), Color(0xFFB45309).copy(alpha = 0.45f)),
                      ),
                      ctaShape,
                    )
                    .clickable(
                      interactionSource = signOutInteraction,
                      indication = null,
                      role = Role.Button,
                    ) {
                      showProfilePopup = false
                      onOpenAuth()
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.Logout,
                      contentDescription = null,
                      tint = Color(0xFF0F172A),
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = "Sign Out",
                      fontSize = 14.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF0F172A),
                    )
                  }
                }
              }
            }
          }

          // Top-right pointer caret aligned beneath the Profile icon center
          Canvas(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(end = 10.dp)
              .size(width = 12.dp, height = 8.dp),
          ) {
            val w = size.width
            val h = size.height
            val fillPath = Path().apply {
              moveTo(0f, h)
              lineTo(w / 2f, 0f)
              lineTo(w, h)
              close()
            }
            drawPath(path = fillPath, color = Color.White.copy(alpha = 0.94f))
            val strokePath = Path().apply {
              moveTo(0f, h)
              lineTo(w / 2f, 0f)
              lineTo(w, h)
            }
            drawPath(
              path = strokePath,
              color = borderGold,
              style = Stroke(width = 1.dp.toPx()),
            )
          }
        }
      }
    }
  }

  if (showChangePasswordDialog) {
    val hostContext = androidx.compose.ui.platform.LocalContext.current
    val pwScope = rememberCoroutineScope()
    var currentPw by remember { mutableStateOf("") }
    var newPw by remember { mutableStateOf("") }
    var confirmPw by remember { mutableStateOf("") }
    var showCurrentPw by remember { mutableStateOf(false) }
    var showNewPw by remember { mutableStateOf(false) }
    var showConfirmPw by remember { mutableStateOf(false) }
    var pwError by remember { mutableStateOf<String?>(null) }
    var isSavingPw by remember { mutableStateOf(false) }

    AlertDialog(
      onDismissRequest = { if (!isSavingPw) showChangePasswordDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(24.dp),
      icon = {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(ChampagneGlassTokens.AmberPillBg)
            .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.LockReset, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold)
        }
      },
      title = {
        Text("Change Password", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            "Update login password for ${currentUser?.name ?: "your account"}.",
            style = MaterialTheme.typography.bodySmall,
            color = ChampagneGlassTokens.MutedSlate,
          )
          OutlinedTextField(
            value = currentPw,
            onValueChange = { currentPw = it; pwError = null },
            label = { Text("Current Password") },
            singleLine = true,
            visualTransformation = if (showCurrentPw) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showCurrentPw = !showCurrentPw }) {
                Icon(
                  if (showCurrentPw) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = null,
                )
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = newPw,
            onValueChange = { newPw = it; pwError = null },
            label = { Text("New Password") },
            singleLine = true,
            visualTransformation = if (showNewPw) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showNewPw = !showNewPw }) {
                Icon(
                  if (showNewPw) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = null,
                )
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = confirmPw,
            onValueChange = { confirmPw = it; pwError = null },
            label = { Text("Confirm New Password") },
            singleLine = true,
            visualTransformation = if (showConfirmPw) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
              IconButton(onClick = { showConfirmPw = !showConfirmPw }) {
                Icon(
                  if (showConfirmPw) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                  contentDescription = null,
                )
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
          if (!pwError.isNullOrBlank()) {
            Text(
              text = pwError.orEmpty(),
              color = Color(0xFFDC2626),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isSavingPw,
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = Color(0xFF0F172A),
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            if (newPw.isBlank()) {
              pwError = "New password cannot be blank."
              return@Button
            }
            if (newPw != confirmPw) {
              pwError = "New password and confirm password do not match."
              return@Button
            }
            isSavingPw = true
            pwScope.launch {
              val res = repository.changeCurrentUserPassword(currentPw, newPw)
              isSavingPw = false
              res.onSuccess {
                showChangePasswordDialog = false
                android.widget.Toast.makeText(
                  hostContext,
                  "Password updated successfully.",
                  android.widget.Toast.LENGTH_SHORT,
                ).show()
              }.onFailure { err ->
                pwError = err.message ?: "Unable to change password."
              }
            }
          },
        ) {
          if (isSavingPw) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF0F172A))
          } else {
            Text("Update", fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = {
        TextButton(
          enabled = !isSavingPw,
          onClick = { showChangePasswordDialog = false },
        ) {
          Text("Cancel", color = ChampagneGlassTokens.MutedSlate)
        }
      },
    )
  }
}

@Composable
private fun ProfilePopupRow(icon: ImageVector, label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(icon, contentDescription = null, tint = ChampagneGlassTokens.MutedSlate, modifier = Modifier.size(15.dp))
    Text(
      text = label,
      fontSize = 13.sp,
      color = ChampagneGlassTokens.MutedSlate,
      modifier = Modifier.width(82.dp),
    )
    Text(
      text = value,
      fontSize = 13.sp,
      fontWeight = FontWeight.Medium,
      color = Color(0xFF0F172A),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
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
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = label,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (!badgeText.isNullOrBlank()) {
          Spacer(Modifier.width(8.dp))
          BadgeChip(
            label = badgeText,
            containerColor = if (selected) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.AmberPillBg,
            contentColor = if (selected) Color.White else ChampagneGlassTokens.BronzeGold,
          )
        }
      }
    },
    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) },
    selected = selected,
    onClick = onClick,
    colors = NavigationDrawerItemDefaults.colors(
      selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
      selectedIconColor = ChampagneGlassTokens.BronzeGold,
      selectedTextColor = ChampagneGlassTokens.BronzeGold,
      unselectedContainerColor = Color.Transparent,
      unselectedIconColor = ChampagneGlassTokens.MutedSlate,
      unselectedTextColor = ChampagneGlassTokens.HeadingDark,
    ),
    shape = RoundedCornerShape(RiderRadii.sm),
    modifier = Modifier.padding(horizontal = 8.dp, vertical = 1.dp),
  )
}
