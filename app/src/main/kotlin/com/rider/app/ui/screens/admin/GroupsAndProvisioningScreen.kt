package com.rider.app.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.database.GoogleServicesJsonParser
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.ProvisioningStatus
import com.rider.app.core.model.RegistrationStatus
import com.rider.app.core.model.RiderGroup
import com.rider.app.core.model.RiderUser
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.ChampagnePearlCanvas
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.launch

@Composable
private fun provisioningColors(status: ProvisioningStatus) = when (status) {
  ProvisioningStatus.ACTIVE -> RiderEmerald.copy(alpha = 0.16f) to RiderEmerald
  ProvisioningStatus.PENDING -> RiderAmber.copy(alpha = 0.18f) to RiderAmber
  ProvisioningStatus.CONFIGURING -> PrimaryIndigo.copy(alpha = 0.16f) to PrimaryIndigo
  ProvisioningStatus.FAILED, ProvisioningStatus.DISABLED -> RiderCrimson.copy(alpha = 0.16f) to RiderCrimson
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminGroupsScreen(
  repository: RiderRepository,
  showAdministratorsFocus: Boolean = false,
) {
  val groups by repository.groups.collectAsState()
  val users by repository.users.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val scope = rememberCoroutineScope()

  var showCreateDialog by remember { mutableStateOf(false) }
  var assignTargetGroup by remember { mutableStateOf<RiderGroup?>(null) }
  var editTargetGroup by remember { mutableStateOf<RiderGroup?>(null) }
  var toggleDisableTargetGroup by remember { mutableStateOf<RiderGroup?>(null) }
  var deleteTargetGroup by remember { mutableStateOf<RiderGroup?>(null) }
  var removeAdminConfirm by remember { mutableStateOf<Triple<RiderGroup, String, String>?>(null) }
  var banner by remember { mutableStateOf<String?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val isSuperAdmin = GroupPermissions.canCreateOrDisableGroup(currentUser)

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(RiderSpacing.md),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
              text = if (showAdministratorsFocus) "Administrators & Oversight" else "Rider Groups (${groups.size})",
              color = ChampagneGlassTokens.HeadingDark,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = "Super Admin manages group lifecycle, assigned Group Admins & DB readiness",
              color = ChampagneGlassTokens.MutedSlate,
              fontSize = 12.5.sp,
              lineHeight = 17.sp,
            )
          }
          if (isSuperAdmin) {
            ChampagneGoldButton(
              text = "+ New Group",
              onClick = { showCreateDialog = true },
            )
          }
        }
      }

      if (!isSuperAdmin) {
        item {
          RiderInlineError("Super Admin role is required to create/disable groups or reassign Group Admins.")
        }
      }
      errorMsg?.let { item { RiderInlineError(it) } }
      banner?.let { msg ->
        item {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = ChampagneGlassTokens.AmberPillBg,
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(msg, modifier = Modifier.padding(12.dp), fontSize = 12.5.sp, color = ChampagneGlassTokens.HeadingDark)
          }
        }
      }

      if (showAdministratorsFocus) {
        item {
          val activeDbCount = groups.count { it.status == ProvisioningStatus.ACTIVE }
          val totalAdmins = groups.flatMap { it.allAdminIds() }.distinct().size
          val totalMembers = groups.flatMap { it.memberIds }.distinct().size
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            listOf(
              "Groups" to groups.size,
              "Active DBs" to activeDbCount,
              "Admins" to totalAdmins,
              "Members" to totalMembers,
            ).forEach { (label, num) ->
              ChampagneGlassCard(
                radius = 16.dp,
                modifier = Modifier.weight(1f),
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = "$num",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (num == 0) ChampagneGlassTokens.HeadingDark else ChampagneGlassTokens.BronzeGold,
                  )
                  Text(
                    text = label,
                    fontSize = 11.5.sp,
                    color = ChampagneGlassTokens.MutedSlate,
                    maxLines = 1,
                  )
                }
              }
            }
          }
        }
        item {
          ChampagneGlassCard(radius = 22.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(ChampagneGlassTokens.GoldBright, ChampagneGlassTokens.GoldButtonEnd))),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Default.Security, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text(
                  "Role Boundary Policy (V1.5)",
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  color = ChampagneGlassTokens.HeadingDark,
                )
              }
              Text(
                "• Super Admin: Creates/disables groups, adds or removes Group Admins (minimum 1 per group), oversees provisioning status.\n" +
                  "• Group Admin: Initiates own group Firebase DB setup, manages members, polls, tours, and chat moderation.\n" +
                  "• Member: Votes, chats, views tours & calendar.",
                fontSize = 12.5.sp,
                lineHeight = 18.5.sp,
                color = ChampagneGlassTokens.MutedSlate,
              )
            }
          }
        }
      }

      if (groups.isEmpty()) {
        item {
          ChampagneGlassCard(radius = 22.dp) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(RiderSpacing.lg),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
            ) {
              Text("No Rider Groups", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text(
                "All Rider Groups have been deleted. Tap '+ New Group' to create a new Rider Group.",
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneGlassTokens.MutedSlate,
              )
            }
          }
        }
      }

      items(groups, key = { it.id }) { group ->
        val isCurrent = activeGroup?.id == group.id
        val statusBg = when (group.status) {
          ProvisioningStatus.ACTIVE -> Color(0xFFECFDF5)
          ProvisioningStatus.PENDING -> ChampagneGlassTokens.AmberPillBg
          ProvisioningStatus.CONFIGURING -> Color(0xFFEEF2FF)
          ProvisioningStatus.FAILED, ProvisioningStatus.DISABLED -> ChampagneGlassTokens.DangerBg
        }
        val statusFg = when (group.status) {
          ProvisioningStatus.ACTIVE -> Color(0xFF059669)
          ProvisioningStatus.PENDING -> ChampagneGlassTokens.BronzeGold
          ProvisioningStatus.CONFIGURING -> PrimaryIndigo
          ProvisioningStatus.FAILED, ProvisioningStatus.DISABLED -> ChampagneGlassTokens.DangerText
        }
        val statusBorder = when (group.status) {
          ProvisioningStatus.ACTIVE -> Color(0xFFA7F3D0)
          ProvisioningStatus.PENDING -> ChampagneGlassTokens.GoldBorderStrong
          ProvisioningStatus.CONFIGURING -> Color(0xFFC7D2FE)
          ProvisioningStatus.FAILED, ProvisioningStatus.DISABLED -> ChampagneGlassTokens.DangerBorder
        }

        ChampagneGlassCard(radius = 22.dp) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Groups, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(24.dp))
                Column {
                  Text(group.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Text(
                    "${group.defaultLocation} • DB: ${group.namedDatabaseId}",
                    fontSize = 12.sp,
                    color = ChampagneGlassTokens.MutedSlate,
                  )
                }
              }
              Surface(
                shape = CircleShape,
                color = statusBg,
                border = BorderStroke(1.dp, statusBorder),
              ) {
                Text(
                  text = group.status.label,
                  fontSize = 11.5.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = statusFg,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
              }
            }

            if (group.description.isNotBlank()) {
              Text(
                group.description,
                fontSize = 12.5.sp,
                fontStyle = FontStyle.Italic,
                color = ChampagneGlassTokens.MutedSlate,
              )
            }
            val adminIds = group.allAdminIds()
            val adminNames = group.allAdminNames()
            Text(
              "Group Admins (${adminIds.size}) • Members: ${group.memberIds.size}",
              fontSize = 13.sp,
              fontWeight = FontWeight.Bold,
              color = ChampagneGlassTokens.HeadingDark,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              adminIds.forEachIndexed { idx, adminId ->
                val adminLabel = adminNames.getOrNull(idx) ?: adminId
                val canRemoveThis = isSuperAdmin && adminIds.size > 1
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = ChampagneGlassTokens.AmberPillBg,
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                  modifier = Modifier.clickable(enabled = isSuperAdmin) {
                    if (!canRemoveThis) {
                      errorMsg = "At least 1 Group Admin must remain in ${group.name}."
                    } else {
                      removeAdminConfirm = Triple(group, adminId, adminLabel)
                    }
                  },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(adminLabel, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                    if (isSuperAdmin) {
                      Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = if (canRemoveThis) "Remove $adminLabel" else "Minimum 1 admin required",
                        modifier = Modifier.size(14.dp),
                        tint = if (canRemoveThis) ChampagneGlassTokens.DangerText else ChampagneGlassTokens.MutedSlate,
                      )
                    }
                  }
                }
              }
            }

            // Row 1: Primary Management
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              ChampagnePillButton(
                text = if (isCurrent) "Active Group" else "Switch",
                enabled = !isCurrent,
                onClick = {
                  repository.switchActiveGroup(group.id)
                  banner = "Switched active group to ${group.name}"
                },
                containerColor = if (isCurrent) Color(0xFFE5E7EB).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.85f),
                contentColor = if (isCurrent) ChampagneGlassTokens.MutedSlate else ChampagneGlassTokens.HeadingDark,
                borderColor = ChampagneGlassTokens.GoldBorder,
              )
              if (isSuperAdmin) {
                ChampagnePillButton(
                  text = "Manage Admins",
                  icon = Icons.Default.AdminPanelSettings,
                  onClick = { assignTargetGroup = group },
                  containerColor = Color.White.copy(alpha = 0.92f),
                  contentColor = ChampagneGlassTokens.HeadingDark,
                  borderColor = ChampagneGlassTokens.GoldBorderStrong,
                )
              }
            }

            // Row 2: Lifecycle Controls
            if (isSuperAdmin) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ChampagnePillButton(
                  text = "Edit",
                  icon = Icons.Default.Edit,
                  onClick = { editTargetGroup = group },
                  containerColor = Color.White.copy(alpha = 0.88f),
                  contentColor = ChampagneGlassTokens.HeadingDark,
                  borderColor = Color(0xFFCBD5E1),
                  modifier = Modifier.weight(1f),
                )
                ChampagnePillButton(
                  text = if (group.status == ProvisioningStatus.DISABLED) "Enable" else "Disable",
                  onClick = { toggleDisableTargetGroup = group },
                  containerColor = Color.White.copy(alpha = 0.88f),
                  contentColor = ChampagneGlassTokens.HeadingDark,
                  borderColor = Color(0xFFCBD5E1),
                  modifier = Modifier.weight(1f),
                )
                ChampagnePillButton(
                  text = "Delete",
                  icon = Icons.Default.Delete,
                  onClick = { deleteTargetGroup = group },
                  containerColor = ChampagneGlassTokens.DangerBg,
                  contentColor = ChampagneGlassTokens.DangerText,
                  borderColor = ChampagneGlassTokens.DangerBorder,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
    }
  }

  toggleDisableTargetGroup?.let { target ->
    val isDisabling = target.status != ProvisioningStatus.DISABLED
    AlertDialog(
      onDismissRequest = { toggleDisableTargetGroup = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("${if (isDisabling) "Disable" else "Enable"} ${target.name}?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Text(
          if (isDisabling) "Members will not be able to access ${target.name} while disabled."
          else "Re-enable access to ${target.name} for all assigned members.",
        )
      },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              val res = repository.toggleGroupDisabled(target.id)
              res.onSuccess { banner = "Updated status for ${target.name}" }
                .onFailure { errorMsg = it.message }
              toggleDisableTargetGroup = null
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isDisabling) ChampagneGlassTokens.DangerText else ChampagneGlassTokens.BronzeGold,
            contentColor = Color.White,
          ),
        ) { Text(if (isDisabling) "Disable" else "Enable") }
      },
      dismissButton = { TextButton(onClick = { toggleDisableTargetGroup = null }) { Text("Cancel") } },
    )
  }

  if (showCreateDialog) {
    var gName by remember { mutableStateOf("") }
    var gDesc by remember { mutableStateOf("") }
    var gLoc by remember { mutableStateOf("Kolkata") }
    var isSubmitting by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    val eligibleAdmins = users.filter { it.status == RegistrationStatus.APPROVED }
    var selectedAdmins by remember(eligibleAdmins) { mutableStateOf(listOfNotNull(eligibleAdmins.firstOrNull())) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDirty = gName.isNotBlank() || gDesc.isNotBlank() || gLoc.trim() != "Kolkata"

    fun attemptDismiss() {
      if (isSubmitting) return
      if (isDirty) {
        showDiscardConfirm = true
      } else {
        showCreateDialog = false
      }
    }

    ModalBottomSheet(
      onDismissRequest = { attemptDismiss() },
      sheetState = sheetState,
      containerColor = Color.Transparent,
      scrimColor = Color(0xFF0F172A).copy(alpha = 0.35f),
      dragHandle = null,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
      val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 640.dp)
          .shadow(
            elevation = 20.dp,
            shape = sheetShape,
            ambientColor = Color(0xFF0F172A).copy(alpha = 0.12f),
            spotColor = Color(0xFF0F172A).copy(alpha = 0.12f),
          )
          .border(
            width = 1.dp,
            color = ChampagneGlassTokens.GoldBorder,
            shape = sheetShape,
          ),
        shape = sheetShape,
        color = Color(0xFFFCFBF8).copy(alpha = 0.94f),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.White.copy(alpha = 0.92f),
                  Color(0xFFF7F1E5).copy(alpha = 0.92f),
                ),
              ),
            )
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 24.dp),
        ) {
          // Top drag handle
          Box(
            modifier = Modifier
              .align(Alignment.CenterHorizontally)
              .size(width = 36.dp, height = 4.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(Color(0xFF94A3B8).copy(alpha = 0.45f))
              .semantics { contentDescription = "Drag handle to dismiss Create Rider Group sheet" },
          )

          Spacer(Modifier.height(22.dp))

          Text(
            text = "Create Rider Group",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
          )

          Spacer(Modifier.height(16.dp))

          // Group Name *
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.72f),
            border = BorderStroke(
              1.dp,
              if (gName.isNotBlank()) ChampagneGlassTokens.GoldBorderStrong else ChampagneGlassTokens.GoldBorder,
            ),
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                tint = Color(0xFF64748B),
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(12.dp))
              Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (gName.isEmpty()) {
                  Text(
                    text = "Group Name *",
                    color = Color(0xFF64748B),
                    fontSize = 15.sp,
                  )
                }
                BasicTextField(
                  value = gName,
                  onValueChange = { gName = it },
                  singleLine = true,
                  textStyle = TextStyle(
                    color = Color(0xFF0F172A),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                  cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }

          Spacer(Modifier.height(14.dp))

          // Description
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 96.dp, max = 140.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
              if (gDesc.isEmpty()) {
                Text(
                  text = "Description",
                  color = Color(0xFF64748B),
                  fontSize = 15.sp,
                )
              }
              BasicTextField(
                value = gDesc,
                onValueChange = { if (it.length <= 250) gDesc = it },
                textStyle = TextStyle(
                  color = Color(0xFF0F172A),
                  fontSize = 15.sp,
                ),
                cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(bottom = 16.dp),
              )
              Text(
                text = "${gDesc.length}/250",
                fontSize = 11.sp,
                color = Color(0xFF64748B),
                modifier = Modifier.align(Alignment.BottomEnd),
              )
            }
          }

          Spacer(Modifier.height(14.dp))

          // Default Location
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .height(56.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.White.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = Color(0xFFD97706),
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Default Location",
                  fontSize = 11.sp,
                  color = Color(0xFF64748B),
                )
                BasicTextField(
                  value = gLoc,
                  onValueChange = { gLoc = it },
                  singleLine = true,
                  textStyle = TextStyle(
                    color = Color(0xFF0F172A),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                  ),
                  cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }
          }

          Spacer(Modifier.height(16.dp))

          Text(
            text = "Assign Group Admins (${selectedAdmins.size} selected):",
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF1E293B),
          )

          Spacer(Modifier.height(10.dp))

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            eligibleAdmins.forEach { u ->
              val isChosen = selectedAdmins.any { it.id == u.id }
              val chipScale by animateFloatAsState(
                targetValue = if (isChosen) 1f else 0.98f,
                animationSpec = tween(150),
                label = "adminChipScale",
              )
              Surface(
                modifier = Modifier
                  .graphicsLayer { scaleX = chipScale; scaleY = chipScale }
                  .clip(RoundedCornerShape(999.dp))
                  .clickable(role = Role.Checkbox) {
                    selectedAdmins = if (isChosen && selectedAdmins.size > 1) {
                      selectedAdmins.filterNot { it.id == u.id }
                    } else {
                      (selectedAdmins + u).distinctBy { it.id }
                    }
                  },
                shape = RoundedCornerShape(999.dp),
                color = if (isChosen) Color(0xFFF7E5C0).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.72f),
                border = BorderStroke(
                  1.dp,
                  if (isChosen) ChampagneGlassTokens.GoldBorderStrong else Color(0xFFCBD5E1).copy(alpha = 0.75f),
                ),
                shadowElevation = if (isChosen) 2.dp else 0.dp,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (isChosen) {
                    Icon(
                      imageVector = Icons.Default.Check,
                      contentDescription = "Selected",
                      tint = Color(0xFF78350F),
                      modifier = Modifier.size(15.dp),
                    )
                  }
                  Text(
                    text = "${u.name} (${u.homeCity.ifBlank { "Kolkata" }})",
                    fontSize = 13.sp,
                    fontWeight = if (isChosen) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isChosen) Color(0xFF2B1D04) else Color(0xFF475569),
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(22.dp))

          // Bottom action row
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ChampagnePillButton(
              text = "Cancel",
              onClick = { attemptDismiss() },
              containerColor = Color.White.copy(alpha = 0.8f),
              contentColor = Color(0xFF475569),
              borderColor = Color(0xFFCBD5E1),
              enabled = !isSubmitting,
              modifier = Modifier
                .weight(1f)
                .height(50.dp),
            )

            val createInteraction = remember { MutableInteractionSource() }
            val createPressed by createInteraction.collectIsPressedAsState()
            val createScale by animateFloatAsState(
              targetValue = if (createPressed) 0.97f else 1f,
              animationSpec = tween(120),
              label = "createGroupBtnScale",
            )
            val canCreate = gName.isNotBlank() && selectedAdmins.isNotEmpty() && !isSubmitting
            val createShape = RoundedCornerShape(999.dp)
            Box(
              modifier = Modifier
                .weight(1f)
                .height(50.dp)
                .graphicsLayer {
                  scaleX = createScale
                  scaleY = createScale
                  alpha = if (canCreate) 1f else 0.55f
                }
                .shadow(
                  elevation = if (canCreate) 6.dp else 0.dp,
                  shape = createShape,
                  ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                  spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                )
                .clip(createShape)
                .background(
                  Brush.verticalGradient(
                    listOf(
                      Color(0xFFFBBF24),
                      Color(0xFFF59E0B),
                      Color(0xFFD97706),
                    ),
                  ),
                )
                .border(
                  1.dp,
                  Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.7f), Color(0xFFB45309).copy(alpha = 0.5f)),
                  ),
                  createShape,
                )
                .clickable(
                  interactionSource = createInteraction,
                  indication = null,
                  enabled = canCreate,
                  role = Role.Button,
                ) {
                  isSubmitting = true
                  scope.launch {
                    val res = repository.createGroup(gName.trim(), gDesc.trim(), gLoc.trim(), selectedAdmins)
                    res.onSuccess {
                      banner = "Created '${it.name}' (${it.namedDatabaseId}) with ${it.allAdminNames().size} admin(s)."
                      isSubmitting = false
                      showCreateDialog = false
                    }.onFailure {
                      isSubmitting = false
                      errorMsg = it.message
                    }
                  }
                },
              contentAlignment = Alignment.Center,
            ) {
              if (isSubmitting) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = Color(0xFF0F172A),
                )
              } else {
                Text(
                  text = "Create Group",
                  color = Color(0xFF0F172A),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }

    if (showDiscardConfirm) {
      AlertDialog(
        onDismissRequest = { showDiscardConfirm = false },
        containerColor = Color.White,
        shape = RoundedCornerShape(RiderRadii.lg),
        title = { Text("Discard changes?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
        text = { Text("You have unsaved group details. Discard and close?", color = ChampagneGlassTokens.MutedSlate) },
        confirmButton = {
          TextButton(
            onClick = {
              showDiscardConfirm = false
              showCreateDialog = false
            },
          ) {
            Text("Discard", color = ChampagneGlassTokens.DangerText, fontWeight = FontWeight.Bold)
          }
        },
        dismissButton = {
          TextButton(onClick = { showDiscardConfirm = false }) {
            Text("Keep Editing", color = ChampagneGlassTokens.MutedSlate)
          }
        },
      )
    }
  }

  removeAdminConfirm?.let { (grp, adminId, adminLabel) ->
    AlertDialog(
      onDismissRequest = { removeAdminConfirm = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Remove Group Admin?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Text("Remove $adminLabel from '${grp.name}' Group Admins?", color = ChampagneGlassTokens.MutedSlate)
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.DangerText, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch {
              repository.removeGroupAdmin(grp.id, adminId)
                .onSuccess {
                  errorMsg = null
                  banner = "Removed $adminLabel from ${grp.name} Group Admins."
                }
                .onFailure { errorMsg = it.message }
              removeAdminConfirm = null
            }
          },
        ) { Text("Remove", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(onClick = { removeAdminConfirm = null }) {
          Text("Cancel", color = ChampagneGlassTokens.MutedSlate)
        }
      },
    )
  }

  assignTargetGroup?.let { group ->
    val candidates = users.filter { it.status == RegistrationStatus.APPROVED }
    var searchAdminQuery by remember(group.id) { mutableStateOf("") }
    var chosenAdmins by remember(group.id) {
      val existing = candidates.filter { it.id in group.allAdminIds() }
      mutableStateOf(existing.ifEmpty { listOfNotNull(candidates.firstOrNull()) })
    }
    val filteredCandidates = remember(candidates, searchAdminQuery) {
      if (searchAdminQuery.isBlank()) candidates
      else candidates.filter {
        it.name.contains(searchAdminQuery, ignoreCase = true) ||
          it.phone.contains(searchAdminQuery, ignoreCase = true)
      }
    }
    val fieldColors = OutlinedTextFieldDefaults.colors(
      focusedBorderColor = ChampagneGlassTokens.GoldAccent,
      unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
      focusedLabelColor = ChampagneGlassTokens.BronzeGold,
      unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
      focusedContainerColor = Color.White,
      unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
      focusedTextColor = ChampagneGlassTokens.HeadingDark,
      unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
    )
    AlertDialog(
      onDismissRequest = { assignTargetGroup = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Manage Group Admins • ${group.name}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Select 1 or more Group Admins (${chosenAdmins.size} selected):", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
          OutlinedTextField(
            value = searchAdminQuery,
            onValueChange = { searchAdminQuery = it },
            label = { Text("Search riders") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 300.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            filteredCandidates.forEach { u: RiderUser ->
              val isChosen = chosenAdmins.any { it.id == u.id }
              FilterChip(
                selected = isChosen,
                onClick = {
                  chosenAdmins = if (isChosen && chosenAdmins.size > 1) {
                    chosenAdmins.filterNot { it.id == u.id }
                  } else {
                    (chosenAdmins + u).distinctBy { it.id }
                  }
                },
                leadingIcon = if (isChosen) { { Icon(Icons.Default.Check, null, modifier = Modifier.size(15.dp)) } } else null,
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                  selectedLeadingIconColor = ChampagneGlassTokens.BronzeGold,
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.HeadingDark,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = isChosen,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
                ),
                label = { Text("${u.name} (${u.homeCity.ifBlank { u.role.name }})") },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch {
              repository.updateGroupAdmins(group.id, chosenAdmins)
                .onSuccess { banner = "Updated ${chosenAdmins.size} Group Admin(s) for ${group.name}" }
                .onFailure { errorMsg = it.message }
              assignTargetGroup = null
            }
          },
        ) { Text("Save Admins", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { assignTargetGroup = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  editTargetGroup?.let { group ->
    var eName by remember(group.id) { mutableStateOf(group.name) }
    var eDesc by remember(group.id) { mutableStateOf(group.description) }
    var eLoc by remember(group.id) { mutableStateOf(group.defaultLocation) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
      focusedBorderColor = ChampagneGlassTokens.GoldAccent,
      unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
      focusedLabelColor = ChampagneGlassTokens.BronzeGold,
      unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
      focusedContainerColor = Color.White,
      unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
      focusedTextColor = ChampagneGlassTokens.HeadingDark,
      unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
    )
    AlertDialog(
      onDismissRequest = { editTargetGroup = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Edit Rider Group", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = eName, onValueChange = { eName = it }, label = { Text("Group Name *") }, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = eDesc, onValueChange = { eDesc = it }, label = { Text("Description") }, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = eLoc, onValueChange = { eLoc = it }, label = { Text("Default Location") }, colors = fieldColors, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch {
              repository.editGroup(group.id, eName, eDesc, eLoc)
                .onSuccess {
                  banner = "Updated group '${it.name}'."
                  errorMsg = null
                  editTargetGroup = null
                }
                .onFailure { errorMsg = it.message }
            }
          },
        ) { Text("Save Changes", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { editTargetGroup = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  deleteTargetGroup?.let { group ->
    AlertDialog(
      onDismissRequest = { deleteTargetGroup = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(RiderRadii.lg),
      title = { Text("Delete Rider Group?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = { Text("Delete '${group.name}'? Existing group members will no longer see this group.", color = ChampagneGlassTokens.MutedSlate) },
      confirmButton = {
        Button(
          colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.DangerText, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            scope.launch {
              repository.deleteGroup(group.id)
                .onSuccess {
                  banner = "Deleted group '${group.name}'."
                  errorMsg = null
                  deleteTargetGroup = null
                }
                .onFailure {
                  errorMsg = it.message
                  deleteTargetGroup = null
                }
            }
          },
        ) { Text("Delete", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { deleteTargetGroup = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

@Composable
private fun ChampagneGlassCard(
  radius: androidx.compose.ui.unit.Dp = 22.dp,
  modifier: Modifier = Modifier,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(radius),
    color = ChampagneGlassTokens.CardFill,
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    shadowElevation = 6.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(content = content)
  }
}

@Composable
private fun ChampagneGoldButton(
  text: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed) 0.98f else 1f, tween(120), label = "goldBtnScale")

  Box(
    modifier = Modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .shadow(8.dp, CircleShape, ambientColor = ChampagneGlassTokens.ShadowAmbient, spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f))
      .clip(CircleShape)
      .background(Brush.verticalGradient(listOf(ChampagneGlassTokens.GoldBright, ChampagneGlassTokens.GoldButtonEnd)))
      .border(1.dp, Color.White.copy(alpha = 0.70f), CircleShape)
      .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(text, color = ChampagneGlassTokens.HeadingDark, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun ChampagnePillButton(
  text: String,
  onClick: () -> Unit,
  containerColor: Color,
  contentColor: Color,
  borderColor: Color,
  enabled: Boolean = true,
  icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed && enabled) 0.98f else 1f, tween(120), label = "pillScale")

  Surface(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    shape = CircleShape,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (enabled) 2.dp else 0.dp,
    modifier = modifier.graphicsLayer {
      scaleX = scale
      scaleY = scale
    },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
      }
      Text(text, color = contentColor, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
  }
}
