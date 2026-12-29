package com.rider.app.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
  var banner by remember { mutableStateOf<String?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  val isSuperAdmin = GroupPermissions.canCreateOrDisableGroup(currentUser)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        RiderSectionHeader(
          title = if (showAdministratorsFocus) "Administrators & Oversight" else "Rider Groups (${groups.size})",
          subtitle = "Super Admin manages group lifecycle, assigned Group Admins & DB readiness",
          modifier = Modifier.weight(1f),
        )
        if (isSuperAdmin && !showAdministratorsFocus) {
          FilledTonalButton(
            onClick = { showCreateDialog = true },
            shape = RoundedCornerShape(RiderRadii.pill),
          ) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("New Group")
          }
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
          shape = RoundedCornerShape(RiderRadii.md),
          color = PrimaryIndigo.copy(alpha = 0.10f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(msg, modifier = Modifier.padding(RiderSpacing.sm), style = MaterialTheme.typography.bodySmall, color = PrimaryIndigo)
        }
      }
    }

    if (showAdministratorsFocus) {
      item {
        RiderHairlineCard {
          Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Security, null, tint = PrimaryIndigo)
              Text("Role Boundary Policy (V1.5)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(
              "• Super Admin: Creates/disables groups, assigns Group Admins, oversees provisioning status.\n" +
                "• Group Admin: Initiates own group Firebase DB setup, manages members, polls, tours, and manual payments.\n" +
                "• Member: Votes, chats, views tours & own payment dues only.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    items(groups, key = { it.id }) { group ->
      val (bg, fg) = provisioningColors(group.status)
      val isCurrent = activeGroup?.id == group.id
      RiderHairlineCard {
        Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Groups, null, tint = PrimaryIndigo)
              Column {
                Text(group.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("${group.defaultLocation} • DB: ${group.namedDatabaseId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            BadgeChip(label = group.status.label, containerColor = bg, contentColor = fg)
          }

          Text(group.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            "Group Admins (${group.allAdminNames().size}): ${group.allAdminNames().joinToString(", ")} • Members: ${group.memberIds.size}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
          )

          Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            OutlinedButton(
              onClick = {
                repository.switchActiveGroup(group.id)
                banner = "Switched active group to ${group.name}"
              },
              enabled = !isCurrent,
              shape = RoundedCornerShape(RiderRadii.pill),
            ) {
              Text(if (isCurrent) "Active Group" else "Switch")
            }
            if (isSuperAdmin) {
              FilledTonalButton(
                onClick = { assignTargetGroup = group },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Icon(Icons.Default.AdminPanelSettings, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Manage Admins")
              }
              OutlinedButton(
                onClick = {
                  scope.launch {
                    val res = repository.toggleGroupDisabled(group.id)
                    res.onSuccess { banner = "Updated status for ${group.name}" }
                      .onFailure { errorMsg = it.message }
                  }
                },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Text(if (group.status == ProvisioningStatus.DISABLED) "Enable" else "Disable")
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    var gName by remember { mutableStateOf("") }
    var gDesc by remember { mutableStateOf("") }
    var gLoc by remember { mutableStateOf("Kolkata") }
    val eligibleAdmins = users.filter { it.status == RegistrationStatus.APPROVED }
    var selectedAdmins by remember(eligibleAdmins) { mutableStateOf(listOfNotNull(eligibleAdmins.firstOrNull())) }

    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text("Create Rider Group") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = gName, onValueChange = { gName = it }, label = { Text("Group Name *") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = gDesc, onValueChange = { gDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = gLoc, onValueChange = { gLoc = it }, label = { Text("Default Location") }, modifier = Modifier.fillMaxWidth())
          Text("Assign Group Admins (${selectedAdmins.size} selected):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
          eligibleAdmins.take(5).forEach { u ->
            val isChosen = selectedAdmins.any { it.id == u.id }
            FilterChip(
              selected = isChosen,
              onClick = {
                selectedAdmins = if (isChosen && selectedAdmins.size > 1) {
                  selectedAdmins.filterNot { it.id == u.id }
                } else {
                  (selectedAdmins + u).distinctBy { it.id }
                }
              },
              label = { Text("${u.name} (${u.homeCity})") },
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (gName.isNotBlank() && selectedAdmins.isNotEmpty()) {
              scope.launch {
                val res = repository.createGroup(gName, gDesc, gLoc, selectedAdmins)
                res.onSuccess {
                  banner = "Created '${it.name}' (${it.namedDatabaseId}) with ${it.allAdminNames().size} admin(s)."
                  showCreateDialog = false
                }.onFailure { errorMsg = it.message }
              }
            }
          },
        ) { Text("Create Group") }
      },
      dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
    )
  }

  assignTargetGroup?.let { group ->
    val candidates = users.filter { it.status == RegistrationStatus.APPROVED }
    var chosenAdmins by remember(group.id) {
      val existing = candidates.filter { it.id in group.allAdminIds() }
      mutableStateOf(existing.ifEmpty { listOfNotNull(candidates.firstOrNull()) })
    }
    AlertDialog(
      onDismissRequest = { assignTargetGroup = null },
      title = { Text("Manage Group Admins • ${group.name}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Select 1 or more Group Admins:", style = MaterialTheme.typography.bodySmall)
          candidates.forEach { u: RiderUser ->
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
              label = { Text("${u.name} (${u.role.name})") },
            )
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              repository.updateGroupAdmins(group.id, chosenAdmins)
                .onSuccess { banner = "Updated ${chosenAdmins.size} Group Admin(s) for ${group.name}" }
                .onFailure { errorMsg = it.message }
              assignTargetGroup = null
            }
          },
        ) { Text("Save Admins") }
      },
      dismissButton = { TextButton(onClick = { assignTargetGroup = null }) { Text("Cancel") } },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroupFirebaseConfigScreen(
  repository: RiderRepository,
) {
  val activeGroup by repository.activeGroup.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val auditEntries by repository.provisioningAudit.collectAsState()
  val scope = rememberCoroutineScope()

  val group = activeGroup
  var projectId by remember(group?.id) { mutableStateOf(group?.firebaseProjectId ?: "rider-club-app") }
  var namedDbId by remember(group?.id) { mutableStateOf(group?.namedDatabaseId ?: "") }
  var realtimeUrl by remember(group?.id) { mutableStateOf(group?.realtimeDbUrl ?: "") }
  var selectedRegion by remember(group?.id) { mutableStateOf(group?.firebaseRegion ?: "asia-south1") }
  var statusMsg by remember { mutableStateOf<String?>(null) }
  var errMsg by remember { mutableStateOf<String?>(null) }

  val regions = listOf("asia-south1" to "Mumbai (asia-south1)", "asia-southeast1" to "Singapore", "us-central1" to "US Central")
  val canProvision = GroupPermissions.canInitiateDatabaseSetup(currentUser, group)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    item {
      RiderSectionHeader(
        title = "Firebase Configuration",
        subtitle = "Privileged backend named-database provisioning & security rules status",
      )
    }

    if (group == null) {
      item { RiderInlineError("No active group selected.") }
      return@LazyColumn
    }

    errMsg?.let { item { RiderInlineError(it) } }
    statusMsg?.let { msg ->
      item {
        Surface(shape = RoundedCornerShape(RiderRadii.md), color = RiderEmerald.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
          Text(msg, modifier = Modifier.padding(RiderSpacing.sm), style = MaterialTheme.typography.bodySmall, color = RiderEmerald)
        }
      }
    }

    item {
      val (bg, fg) = provisioningColors(group.status)
      RiderHairlineCard {
        Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                if (group.status == ProvisioningStatus.ACTIVE) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                contentDescription = null,
                tint = PrimaryIndigo,
              )
              Column {
                Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  "Main DB: rider_app_main.db • Group DB: rider_group_${group.id}.db",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            BadgeChip(group.status.label, bg, fg)
          }

          Text(group.provisioningMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          RiderDivider()

          Text("Group Firebase Database Settings", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = projectId,
            onValueChange = { projectId = it },
            label = { Text("Firebase Project ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = namedDbId,
            onValueChange = { namedDbId = it },
            label = { Text("Group Named Firestore Database ID") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = realtimeUrl,
            onValueChange = { realtimeUrl = it },
            label = { Text("Realtime DB URL (Optional Live Ride)") },
            placeholder = { Text("https://${namedDbId.ifBlank { "rider-group" }}.firebaseio.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          Text("Target Firebase Region", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            regions.forEach { (code, label) ->
              FilterChip(
                selected = selectedRegion == code,
                onClick = { selectedRegion = code },
                label = { Text(label) },
              )
            }
          }

          Surface(
            shape = RoundedCornerShape(RiderRadii.sm),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(modifier = Modifier.padding(RiderSpacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.VerifiedUser, null, tint = RiderTeal, modifier = Modifier.size(18.dp))
              Text(
                "Security Guarantee: No service-account credentials are bundled in the Android APK. Provisioning triggers an idempotent backend job.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Button(
            onClick = {
              scope.launch {
                val res = repository.initiateGroupDatabaseProvisioning(
                  groupId = group.id,
                  region = selectedRegion,
                  firebaseProjectId = projectId,
                  namedDatabaseId = namedDbId,
                  realtimeDbUrl = realtimeUrl,
                )
                res.onSuccess {
                  statusMsg = "Saved & staged '${it.namedDatabaseId}' (${it.firebaseRegion}) for ${it.name}."
                  errMsg = null
                }.onFailure {
                  errMsg = it.message
                }
              }
            },
            enabled = canProvision && group.status != ProvisioningStatus.DISABLED,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              if (!canProvision) "Assigned Group Admin (${group.allAdminNames().joinToString(", ")}) Required"
              else if (group.status == ProvisioningStatus.ACTIVE) "Re-verify / Retry Provisioning"
              else "Initiate Group DB Provisioning",
            )
          }
        }
      }
    }

    val groupAudit = auditEntries.filter { it.groupId == group.id }
    item {
      RiderSectionHeader(title = "Provisioning Audit Trail (${groupAudit.size})")
    }
    if (groupAudit.isEmpty()) {
      item {
        Text(
          "No provisioning events recorded yet for ${group.name}.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(groupAudit, key = { it.id }) { entry ->
        val (bg, fg) = provisioningColors(entry.status)
        RiderHairlineCard(radius = RiderRadii.md) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${entry.action} • ${entry.actorName}", style = MaterialTheme.typography.titleSmall)
              Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            BadgeChip(entry.status.label, bg, fg)
          }
        }
      }
    }
  }
}
