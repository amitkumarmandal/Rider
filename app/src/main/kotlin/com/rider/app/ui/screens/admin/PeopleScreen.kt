package com.rider.app.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rider.app.core.database.AppFirebaseBridge
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import androidx.compose.material3.ModalBottomSheet
import com.rider.app.ui.components.PersonRow
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderFormField
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.screens.auth.RegistrationFlowScreen
import com.rider.app.ui.screens.auth.fetchBitmapFromUrl
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderThemeTokens
import com.rider.app.ui.viewmodel.PeopleFilter
import com.rider.app.ui.viewmodel.PeopleSort
import com.rider.app.ui.viewmodel.PeopleViewModel
import com.rider.app.ui.viewmodel.RiderViewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PeopleScreen(
  repository: RiderRepository,
  isSuperAdminMode: Boolean = false,
  onOpenRegistrationFlow: (() -> Unit)? = null,
) {
  val vm: PeopleViewModel = viewModel(factory = RiderViewModelFactory(repository))
  val allUsers by vm.users.collectAsState()
  val groups by vm.groups.collectAsState()
  val currentUser by vm.currentUser.collectAsState()
  val activeGroup by vm.activeGroup.collectAsState()

  val searchQuery by vm.searchQuery.collectAsState()
  val statusFilter by vm.statusFilter.collectAsState()
  val sortOrder by vm.sortOrder.collectAsState()
  val selectedGroupFilterId by vm.selectedGroupFilterId.collectAsState()
  val selectedPendingIds by vm.selectedPendingIds.collectAsState()

  val colors = RiderThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  // Route-level permission check (S7)
  val canAccess = if (isSuperAdminMode) {
    currentUser?.isSuperAdmin == true
  } else {
    currentUser?.isSuperAdmin == true || GroupPermissions.hasAnyGroupAdminAccess(currentUser, groups)
  }
  if (!canAccess) {
    Box(modifier = Modifier.fillMaxSize().padding(RiderSpacing.lg), contentAlignment = Alignment.Center) {
      RiderEmptyState(
        icon = Icons.Default.AdminPanelSettings,
        title = "Admin access required",
        subtitle = "Only Group Admins or Super Admin can manage members.",
      )
    }
    return
  }

  var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = People, 1 = Admins (SuperAdmin)
  var showSortMenu by remember { mutableStateOf(false) }
  var addMemberOpen by remember { mutableStateOf(false) }
  var editingMemberTarget by remember { mutableStateOf<RiderUser?>(null) }
  var rejectTarget by remember { mutableStateOf<RiderUser?>(null) }
  var deleteUserTarget by remember { mutableStateOf<RiderUser?>(null) }
  var removeAdminConfirm by remember { mutableStateOf<Pair<RiderGroup, RiderUser>?>(null) }
  var showAddAdminDialog by remember { mutableStateOf(false) }

  fun showUndoSnackbar(message: String, previousSnapshot: RiderUser) {
    scope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      val res = snackbarHostState.showSnackbar(
        message = message,
        actionLabel = "Undo",
        duration = SnackbarDuration.Short,
      )
      if (res == SnackbarResult.ActionPerformed) {
        vm.undoUserChange(previousSnapshot)
      }
    }
  }

  fun showInfoSnackbar(message: String) {
    scope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
    }
  }

  // Group-scoped visibility: Group Admins see active group's members + pending requests; Super Admin sees all (or filtered group)
  val scopedUsers = remember(allUsers, groups, activeGroup, isSuperAdminMode, selectedGroupFilterId) {
    if (isSuperAdminMode) {
      if (selectedGroupFilterId.isBlank()) {
        allUsers
      } else {
        val grp = groups.firstOrNull { it.id == selectedGroupFilterId }
        if (grp == null) allUsers else {
          val ids = (grp.memberIds + grp.allAdminIds()).toSet()
          allUsers.filter { it.id in ids }
        }
      }
    } else {
      val grp = activeGroup
      if (grp == null) {
        emptyList()
      } else {
        val ids = (grp.memberIds + grp.allAdminIds()).toSet()
        allUsers.filter { it.id in ids }
      }
    }
  }

  val pendingUsers = remember(scopedUsers, searchQuery) {
    scopedUsers.filter { u ->
      u.status == RegistrationStatus.PENDING &&
        (searchQuery.isBlank() ||
          u.name.contains(searchQuery, true) ||
          u.phone.contains(searchQuery, true) ||
          u.homeCity.contains(searchQuery, true))
    }
  }

  val filteredMembers = remember(scopedUsers, searchQuery, statusFilter, sortOrder) {
    val base = scopedUsers.filter { u ->
      val matchesSearch = searchQuery.isBlank() ||
        u.name.contains(searchQuery, true) ||
        u.phone.contains(searchQuery, true) ||
        u.homeCity.contains(searchQuery, true) ||
        u.defaultBikeModel.contains(searchQuery, true)
      val matchesFilter = when (statusFilter) {
        PeopleFilter.ALL -> u.status != RegistrationStatus.PENDING
        PeopleFilter.PENDING -> u.status == RegistrationStatus.PENDING
        PeopleFilter.ADMINS -> u.role == UserRole.ADMIN || u.isSuperAdmin
        PeopleFilter.SUSPENDED -> u.status == RegistrationStatus.SUSPENDED || u.status == RegistrationStatus.REJECTED
      }
      matchesSearch && matchesFilter
    }
    when (sortOrder) {
      PeopleSort.NAME_ASC -> base.sortedBy { it.name.lowercase() }
      PeopleSort.ROLE -> base.sortedBy { it.role.ordinal }
      PeopleSort.STATUS -> base.sortedBy { it.status.ordinal }
    }
  }

  Scaffold(
    containerColor = Color.Transparent,
    contentWindowInsets = WindowInsets(0),
    snackbarHost = { SnackbarHost(snackbarHostState) },
    floatingActionButton = {
      if (activeTab == 0) {
        GlossyAmberActionPill(
          label = "Add member",
          icon = Icons.Default.PersonAdd,
          onClick = {
            if (onOpenRegistrationFlow != null) onOpenRegistrationFlow() else addMemberOpen = true
          },
        )
      } else if (isSuperAdminMode && activeTab == 1) {
        GlossyAmberActionPill(
          label = "Add admin",
          icon = Icons.Default.AdminPanelSettings,
          onClick = { showAddAdminDialog = true },
        )
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (isSuperAdminMode) {
        PrimaryTabRow(
          selectedTabIndex = activeTab,
          containerColor = Color.White.copy(alpha = 0.85f),
          contentColor = ChampagneGlassTokens.BronzeGold,
        ) {
          Tab(
            selected = activeTab == 0,
            onClick = { activeTab = 0 },
            text = { Text("People (${scopedUsers.size})", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark) },
          )
          Tab(
            selected = activeTab == 1,
            onClick = { activeTab = 1 },
            text = { Text("Admins", fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark) },
          )
        }
      }

      if (!AppFirebaseBridge.isMainAppFirebaseReady(context)) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = Color(0xFFFEF3C7).copy(alpha = 0.86f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Default.CloudOff, contentDescription = "Offline", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(17.dp))
            Text(
              "Offline / local mode — changes save locally and sync when Firebase is connected.",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFF78350F),
            )
          }
        }
      }

      if (activeTab == 1 && isSuperAdminMode) {
        AdminsTabContent(
          users = allUsers,
          groups = groups,
          onRemoveAdminFromGroup = { grp, admin ->
            removeAdminConfirm = grp to admin
          },
        )
      } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              contentPadding = PaddingValues(top = 14.dp, bottom = 92.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              item {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = if (isSuperAdminMode) "People" else "${activeGroup?.name ?: "Group"} • People",
                      fontSize = 18.sp,
                      fontWeight = FontWeight.Bold,
                      color = Color(0xFF0F172A),
                      modifier = Modifier.weight(1f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Box {
                      Surface(
                        onClick = { showSortMenu = true },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                        shadowElevation = 2.dp,
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                          Icon(
                            Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort riders",
                            tint = ChampagneGlassTokens.BronzeGold,
                            modifier = Modifier.size(16.dp),
                          )
                          Text(
                            text = sortOrder.label,
                            color = ChampagneGlassTokens.BronzeGold,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                          )
                        }
                      }
                      DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                        PeopleSort.entries.forEach { s ->
                          DropdownMenuItem(
                            text = { Text(s.label) },
                            onClick = {
                              vm.setSortOrder(s)
                              showSortMenu = false
                            },
                          )
                        }
                      }
                    }
                  }

                  // Frosted Search Bar
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Icon(
                        Icons.Default.Search,
                        contentDescription = null,
                        tint = ChampagneGlassTokens.MutedSlate,
                        modifier = Modifier.size(20.dp),
                      )
                      Spacer(Modifier.width(10.dp))
                      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (searchQuery.isEmpty()) {
                          Text(
                            "Search name, phone or city",
                            color = ChampagneGlassTokens.MutedSlate,
                            fontSize = 14.5.sp,
                          )
                        }
                        BasicTextField(
                          value = searchQuery,
                          onValueChange = { vm.setSearchQuery(it) },
                          singleLine = true,
                          textStyle = TextStyle(
                            color = Color(0xFF0F172A),
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                          ),
                          cursorBrush = SolidColor(ChampagneGlassTokens.BronzeGold),
                          modifier = Modifier.fillMaxWidth(),
                        )
                      }
                      if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { vm.setSearchQuery("") }, modifier = Modifier.size(28.dp)) {
                          Icon(Icons.Default.Close, contentDescription = "Clear", tint = ChampagneGlassTokens.MutedSlate, modifier = Modifier.size(16.dp))
                        }
                      }
                    }
                  }

                  val pendingCount = scopedUsers.count { it.status == RegistrationStatus.PENDING }
                  val adminCount = scopedUsers.count { it.role == UserRole.ADMIN || it.isSuperAdmin }
                  val suspendedCount = scopedUsers.count {
                    it.status == RegistrationStatus.SUSPENDED || it.status == RegistrationStatus.REJECTED
                  }

                  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                      MemberRegisterFilterChip(
                        label = "All ${scopedUsers.size}",
                        selected = statusFilter == PeopleFilter.ALL,
                        onClick = { vm.setStatusFilter(PeopleFilter.ALL) },
                      )
                    }
                    item {
                      MemberRegisterFilterChip(
                        label = "Pending $pendingCount",
                        selected = statusFilter == PeopleFilter.PENDING,
                        onClick = { vm.setStatusFilter(PeopleFilter.PENDING) },
                      )
                    }
                    item {
                      MemberRegisterFilterChip(
                        label = "Admins $adminCount",
                        selected = statusFilter == PeopleFilter.ADMINS,
                        onClick = { vm.setStatusFilter(PeopleFilter.ADMINS) },
                      )
                    }
                    item {
                      MemberRegisterFilterChip(
                        label = "Suspended $suspendedCount",
                        selected = statusFilter == PeopleFilter.SUSPENDED,
                        onClick = { vm.setStatusFilter(PeopleFilter.SUSPENDED) },
                      )
                    }
                  }

                  if (isSuperAdminMode && groups.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      item {
                        MemberRegisterFilterChip(
                          label = "All Groups",
                          selected = selectedGroupFilterId.isBlank(),
                          onClick = { vm.setGroupFilter("") },
                        )
                      }
                      items(groups, key = { it.id }) { g ->
                        MemberRegisterFilterChip(
                          label = g.name,
                          selected = selectedGroupFilterId == g.id,
                          onClick = { vm.setGroupFilter(g.id) },
                        )
                      }
                    }
                  }
                }
              }

              if (selectedPendingIds.isNotEmpty()) {
                item {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF5D49B).copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldAccent),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text("${selectedPendingIds.size} selected", fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { vm.clearPendingSelection() }) { Text("Clear", color = ChampagneGlassTokens.MutedSlate) }
                        Button(
                          onClick = {
                            val count = selectedPendingIds.size
                            vm.bulkApproveSelected()
                            showInfoSnackbar("Approved $count pending rider(s).")
                          },
                          colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGlassTokens.GoldAccent,
                            contentColor = Color(0xFF0F172A),
                          ),
                          shape = RoundedCornerShape(RiderRadii.pill),
                        ) {
                          Text("Approve All", fontWeight = FontWeight.Bold)
                        }
                      }
                    }
                  }
                }
              }

              if (pendingUsers.isNotEmpty() && (statusFilter == PeopleFilter.ALL || statusFilter == PeopleFilter.PENDING)) {
                item {
                  Text(
                    text = "Waiting for approval",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ChampagneGlassTokens.BronzeGold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                  )
                }
                items(pendingUsers, key = { "pending_${it.id}" }) { u ->
                  val isBulkSelected = u.id in selectedPendingIds
                  MemberGlassCard(
                    user = u,
                    roleLabel = "Pending",
                    selected = isBulkSelected,
                    onClick = {
                      if (selectedPendingIds.isNotEmpty()) {
                        vm.togglePendingSelection(u.id)
                      } else {
                        editingMemberTarget = u
                      }
                    },
                    onLongClick = { vm.togglePendingSelection(u.id) },
                    trailingContent = {
                      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                          onClick = { rejectTarget = u },
                          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                          border = BorderStroke(1.dp, ChampagneGlassTokens.DangerBorder),
                          shape = RoundedCornerShape(999.dp),
                        ) {
                          Text("Reject", color = ChampagneGlassTokens.DangerText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                          onClick = {
                            val prev = u
                            vm.approveUser(u)
                            showUndoSnackbar("Approved ${u.name}", prev)
                          },
                          colors = ButtonDefaults.buttonColors(
                            containerColor = ChampagneGlassTokens.GoldAccent,
                            contentColor = Color(0xFF0F172A),
                          ),
                          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                          shape = RoundedCornerShape(999.dp),
                        ) {
                          Text("Approve", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                      }
                    },
                  )
                }
              }

              if (statusFilter != PeopleFilter.PENDING) {
                item {
                  Text(
                    text = "Members",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp),
                  )
                }

                if (filteredMembers.isEmpty()) {
                  item {
                    Box(modifier = Modifier.padding(16.dp)) {
                      RiderEmptyState(
                        icon = Icons.Default.Group,
                        title = "No matching riders",
                        subtitle = "Try clearing the search or filter, or add a new member.",
                      )
                    }
                  }
                } else {
                  items(filteredMembers, key = { it.id }) { u ->
                    val roleText = when {
                      u.isSuperAdmin -> "Super Admin"
                      u.role == UserRole.ADMIN -> "Admin"
                      u.role == UserRole.LEADER -> "Leader"
                      else -> "Member"
                    }
                    MemberGlassCard(
                      user = u,
                      roleLabel = roleText,
                      selected = false,
                      onClick = { editingMemberTarget = u },
                    )
                  }
                }
              } else if (pendingUsers.isEmpty()) {
                item {
                  Box(modifier = Modifier.padding(16.dp)) {
                    RiderEmptyState(
                      icon = Icons.Default.Group,
                      title = "No pending requests",
                      subtitle = "All rider requests in this view have been reviewed.",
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

  // Reject dialog with reason
  rejectTarget?.let { target ->
    var reason by remember(target.id) { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { rejectTarget = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Decline ${target.name}?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
          Text("Optionally provide a reason shown to the rider:", color = ChampagneGlassTokens.MutedSlate)
          RiderFormField(
            value = reason,
            onValueChange = { reason = it },
            label = "Reason (optional)",
            imeAction = ImeAction.Done,
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val prev = target
            vm.rejectUser(target, reason, currentUser?.name ?: "Admin")
            rejectTarget = null
            showUndoSnackbar("Declined ${target.name}", prev)
          },
          colors = ButtonDefaults.buttonColors(containerColor = colors.dangerText, contentColor = Color.White),
          shape = RoundedCornerShape(RiderRadii.pill),
        ) {
          Text("Decline", fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = { TextButton(onClick = { rejectTarget = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  deleteUserTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteUserTarget = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Remove ${target.name}?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Text(
          "Remove ${target.name} (${target.phone}) from this group and delete their login access?",
          color = ChampagneGlassTokens.MutedSlate,
        )
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.DangerText, contentColor = Color.White),
          shape = RoundedCornerShape(RiderRadii.pill),
          onClick = {
            scope.launch {
              repository.deleteUser(target.id)
                .onSuccess {
                  showInfoSnackbar("Removed ${target.name}.")
                  deleteUserTarget = null
                }
                .onFailure {
                  showInfoSnackbar(it.message ?: "Unable to remove member.")
                  deleteUserTarget = null
                }
            }
          },
        ) { Text("Remove", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { deleteUserTarget = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  removeAdminConfirm?.let { (grp, admin) ->
    AlertDialog(
      onDismissRequest = { removeAdminConfirm = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Remove Group Admin?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Text("Remove ${admin.name} as a Group Admin of '${grp.name}'?", color = ChampagneGlassTokens.MutedSlate)
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.DangerText, contentColor = Color.White),
          shape = RoundedCornerShape(RiderRadii.pill),
          onClick = {
            scope.launch {
              repository.removeGroupAdmin(grp.id, admin.id)
                .onSuccess { showInfoSnackbar("Removed ${admin.name} from ${grp.name}.") }
                .onFailure { showInfoSnackbar(it.message ?: "Unable to remove admin.") }
              removeAdminConfirm = null
            }
          },
        ) { Text("Remove", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { removeAdminConfirm = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  // Bottom flip-up window for Member Registration (Add & Tap-to-Edit)
  if (addMemberOpen || editingMemberTarget != null) {
    val target = editingMemberTarget
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val flipRotation = remember(addMemberOpen, target?.id) { Animatable(18f) }
    androidx.compose.runtime.LaunchedEffect(addMemberOpen, target?.id) {
      flipRotation.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
      )
    }
    ModalBottomSheet(
      onDismissRequest = {
        addMemberOpen = false
        editingMemberTarget = null
      },
      sheetState = sheetState,
      dragHandle = null,
      containerColor = Color.Transparent,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      contentWindowInsets = { WindowInsets(0) },
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            rotationX = flipRotation.value
            cameraDistance = 14f * density
            transformOrigin = TransformOrigin(0.5f, 1f)
          },
      ) {
        RegistrationFlowScreen(
          repository = repository,
          editingUser = target,
          defaultGroupId = activeGroup?.id,
          onBack = {
            addMemberOpen = false
            editingMemberTarget = null
          },
          onDeleteMember = if (target != null && !target.isSuperAdmin && target.id != currentUser?.id) {
            {
              addMemberOpen = false
              editingMemberTarget = null
              deleteUserTarget = target
            }
          } else null,
          onDone = {
            val msg = if (target != null) "Member updated." else "Member registered."
            addMemberOpen = false
            editingMemberTarget = null
            showInfoSnackbar(msg)
          },
        )
      }
    }
  }

  // Super Admin "Add admin" picker (picks group -> searchable scrollable person list)
  if (showAddAdminDialog) {
    var pickedGroup by remember(groups) { mutableStateOf(groups.firstOrNull()) }
    var pickerQuery by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddAdminDialog = false },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Add Group Admin", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(
          modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
        ) {
          Text("1. Select Group", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEach { g ->
              val sel = pickedGroup?.id == g.id
              FilterChip(
                selected = sel,
                onClick = { pickedGroup = g },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.MutedSlate,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = sel,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                ),
                label = { Text(g.name) },
              )
            }
          }
          RiderDivider()
          Text("2. Select Approved Rider", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          RiderFormField(
            value = pickerQuery,
            onValueChange = { pickerQuery = it },
            label = "Search name or phone",
            imeAction = ImeAction.Search,
          )
          val candidates = allUsers.filter { u ->
            u.status == RegistrationStatus.APPROVED &&
              (pickerQuery.isBlank() || u.name.contains(pickerQuery, true) || u.phone.contains(pickerQuery, true))
          }
          candidates.forEach { candidate ->
            val alreadyAdmin = pickedGroup?.allAdminIds()?.contains(candidate.id) == true
            PersonRow(
              user = candidate,
              roleLabel = if (alreadyAdmin) "Already Admin" else candidate.role.name,
              subtitle = candidate.homeCity,
              onClick = {
                val grp = pickedGroup ?: return@PersonRow
                if (!alreadyAdmin) {
                  scope.launch {
                    repository.addGroupAdmin(grp.id, candidate)
                      .onSuccess {
                        showAddAdminDialog = false
                        showInfoSnackbar("Added ${candidate.name} as admin of ${grp.name}.")
                      }
                      .onFailure { showInfoSnackbar(it.message ?: "Unable to add admin.") }
                  }
                }
              },
            )
          }
        }
      },
      confirmButton = {},
      dismissButton = { TextButton(onClick = { showAddAdminDialog = false }) { Text("Close", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminsTabContent(
  users: List<RiderUser>,
  groups: List<RiderGroup>,
  onRemoveAdminFromGroup: (group: RiderGroup, admin: RiderUser) -> Unit,
) {
  val admins = remember(users, groups) {
    val adminIdsInGroups = groups.flatMap { it.allAdminIds() }.toSet()
    users.filter { it.role == UserRole.ADMIN || it.id in adminIdsInGroups }
  }
  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      RiderSectionHeader(
        title = "Group Admins (${admins.size})",
        subtitle = "Each admin is listed once with the groups they manage.",
      )
    }
    if (admins.isEmpty()) {
      item {
        RiderEmptyState(
          icon = Icons.Default.AdminPanelSettings,
          title = "No Group Admins",
          subtitle = "Tap 'Add admin' below to assign an approved rider to a group.",
        )
      }
    } else {
      items(admins, key = { it.id }) { admin ->
        val managedGroups = groups.filter { admin.id in it.allAdminIds() }
        val initials = remember(admin.name) {
          admin.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "A" }
        }
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color.White.copy(alpha = 0.86f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          shadowElevation = 4.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(CircleShape)
                  .background(Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))))
                  .border(2.dp, ChampagneGlassTokens.GoldAccent, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Text(initials, color = ChampagneGlassTokens.GoldBright, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(admin.name, fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text("${admin.phone} • ${admin.homeCity}", fontSize = 12.5.sp, color = ChampagneGlassTokens.MutedSlate)
              }
            }
            if (managedGroups.isEmpty()) {
              Text("Not assigned to any group", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
            } else {
              FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                managedGroups.forEach { g ->
                  FilterChip(
                    selected = true,
                    onClick = { onRemoveAdminFromGroup(g, admin) },
                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove from ${g.name}", modifier = Modifier.size(14.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                      selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                      selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                      selectedTrailingIconColor = ChampagneGlassTokens.DangerText,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                      enabled = true,
                      selected = true,
                      borderColor = ChampagneGlassTokens.GoldBorder,
                      selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                    ),
                    label = { Text(g.name, fontWeight = FontWeight.SemiBold) },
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

@Composable
private fun GlossyAmberActionPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.97f else 1f,
    animationSpec = tween(120),
    label = "memberFabScale",
  )
  val pillShape = RoundedCornerShape(999.dp)
  Box(
    modifier = Modifier
      .height(48.dp)
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .shadow(
        elevation = 10.dp,
        shape = pillShape,
        ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f),
        spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.55f),
      )
      .clip(pillShape)
      .background(
        Brush.verticalGradient(
          listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706)),
        ),
      )
      .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
          listOf(Color.White.copy(alpha = 0.78f), Color(0xFFB45309).copy(alpha = 0.45f)),
        ),
        shape = pillShape,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 20.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = Color(0xFF0F172A),
        modifier = Modifier.size(19.dp),
      )
      Text(
        text = label,
        color = Color(0xFF0F172A),
        fontSize = 14.5.sp,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun MemberRegisterFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val shape = RoundedCornerShape(12.dp)
  val borderColor = if (selected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder
  Surface(
    onClick = onClick,
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (selected) 3.dp else 1.dp,
  ) {
    Box(
      modifier = Modifier
        .background(
          if (selected) {
            Brush.verticalGradient(
              listOf(
                Color(0xFFFEF3C7).copy(alpha = 0.90f),
                Color(0xFFF5D49B).copy(alpha = 0.58f),
              ),
            )
          } else {
            SolidColor(Color.White.copy(alpha = 0.84f))
          },
        )
        .padding(horizontal = 13.dp, vertical = 7.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        color = if (selected) Color(0xFF855F26) else Color(0xFF334155),
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MemberGlassCard(
  user: RiderUser,
  roleLabel: String,
  selected: Boolean,
  onClick: () -> Unit,
  onLongClick: (() -> Unit)? = null,
  trailingContent: (@Composable () -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed) 0.985f else 1f,
    animationSpec = tween(120),
    label = "memberCardScale",
  )

  val initials = remember(user.name) {
    user.name.trim()
      .split(Regex("\\s+"))
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercase() }
      .ifBlank { "R" }
  }

  val photoBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = user.photoUrl) {
    val url = user.photoUrl.trim()
    value = if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
      withContext(Dispatchers.IO) { fetchBitmapFromUrl(url) }
    } else {
      null
    }
  }

  val cardShape = RoundedCornerShape(18.dp)
  val borderColor = if (selected) ChampagneGlassTokens.GoldAccent else Color(0xFFD4AF6E).copy(alpha = 0.32f)

  Surface(
    shape = cardShape,
    color = Color.White.copy(alpha = 0.86f),
    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    shadowElevation = 5.dp,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .clip(cardShape)
      .combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
        onLongClick = onLongClick,
      ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Circular Glossy Charcoal-Navy Avatar with Metallic Gold Ring (or Profile Photo)
      Box(
        modifier = Modifier
          .size(46.dp)
          .shadow(4.dp, CircleShape, ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.25f))
          .clip(CircleShape)
          .background(
            Brush.verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
          )
          .border(
            width = 2.dp,
            brush = Brush.linearGradient(
              listOf(ChampagneGlassTokens.GoldBright, ChampagneGlassTokens.GoldAccent, ChampagneGlassTokens.BronzeGold),
            ),
            shape = CircleShape,
          ),
        contentAlignment = Alignment.Center,
      ) {
        val loaded = photoBitmap
        if (loaded != null) {
          Image(
            bitmap = loaded,
            contentDescription = user.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape),
          )
        } else {
          Text(
            text = initials,
            color = ChampagneGlassTokens.GoldBright,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = user.name,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFF5D49B).copy(alpha = 0.45f),
            border = BorderStroke(0.75.dp, ChampagneGlassTokens.GoldBorder),
          ) {
            Text(
              text = roleLabel,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = ChampagneGlassTokens.BronzeGold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
          if (user.status == RegistrationStatus.SUSPENDED || user.status == RegistrationStatus.REJECTED) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = ChampagneGlassTokens.DangerBg,
              border = BorderStroke(0.75.dp, ChampagneGlassTokens.DangerBorder),
            ) {
              Text(
                text = user.status.name.lowercase().replaceFirstChar { it.uppercase() },
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = ChampagneGlassTokens.DangerText,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            tint = ChampagneGlassTokens.MutedSlate,
            modifier = Modifier.size(13.dp),
          )
          val cityAndBike = listOfNotNull(
            user.homeCity.ifBlank { "Kolkata" },
            user.defaultBikeModel.takeIf { it.isNotBlank() },
          ).joinToString(" • ")
          Text(
            text = cityAndBike,
            fontSize = 13.sp,
            color = ChampagneGlassTokens.MutedSlate,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (trailingContent != null) {
        trailingContent()
      } else {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = "Open details",
          tint = ChampagneGlassTokens.BronzeGold,
          modifier = Modifier.size(22.dp),
        )
      }
    }
  }
}
