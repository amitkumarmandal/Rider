package com.rider.app.ui.screens.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.rider.app.core.database.LocalDbMigrationHelper
import com.rider.app.core.model.*
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch

@Composable
fun AdminScreen(
  repository: RiderRepository,
  initialSection: Int = 0,
  onOpenCreatePoll: () -> Unit,
  onOpenTourCreateWizard: () -> Unit,
  onOpenTourDetails: (String) -> Unit,
  onSwitchAccount: () -> Unit,
) {
  val users by repository.users.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val tours by repository.tours.collectAsState()
  val storageConfig by repository.storageConfig.collectAsState()
  val dbStats by repository.localDbStats.collectAsState()
  val syncOutbox by repository.syncOutbox.collectAsState()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var selectedSection by remember(initialSection) { mutableIntStateOf(initialSection) }
  var showAddUserDialog by remember { mutableStateOf(false) }

  var activeProvider by remember(storageConfig) { mutableStateOf(storageConfig.activeProvider) }
  var ftpHost by remember(storageConfig) { mutableStateOf(storageConfig.ftpHost) }
  var ftpPort by remember(storageConfig) { mutableStateOf(storageConfig.ftpPort.toString()) }
  var ftpUseTls by remember(storageConfig) { mutableStateOf(storageConfig.ftpUseTls) }
  var ftpUsername by remember(storageConfig) { mutableStateOf(storageConfig.ftpUsername) }
  var ftpBasePath by remember(storageConfig) { mutableStateOf(storageConfig.ftpBasePath) }
  var gdriveEmail by remember(storageConfig) { mutableStateOf(storageConfig.googleDriveAccountEmail) }
  var gdriveFolderId by remember(storageConfig) { mutableStateOf(storageConfig.googleDriveRootFolderId) }
  var weTransferMsg by remember(storageConfig) { mutableStateOf(storageConfig.weTransferDefaultMessage) }
  var providerSecret by remember { mutableStateOf("") }
  var testBanner by remember { mutableStateOf<String?>(null) }

  val sections = listOf("Member Reg", "Polls & Tours", "Storage Setup", "Local DB")

  Column(modifier = Modifier.fillMaxSize()) {
    Surface(color = MaterialTheme.colorScheme.surface) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.sm)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Admin Console", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
              "Signed in: ${currentUser?.name ?: "Admin"} (${currentUser?.role?.name ?: "ADMIN"})",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onSwitchAccount,
            shape = RoundedCornerShape(RiderRadii.pill),
          ) {
            Text("Switch Profile")
          }
        }
        Spacer(Modifier.height(RiderSpacing.xs))
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          sections.forEachIndexed { idx, title ->
            SegmentedButton(
              selected = selectedSection == idx,
              onClick = { selectedSection = idx },
              shape = SegmentedButtonDefaults.itemShape(idx, sections.size),
            ) {
              Text(title, maxLines = 1, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
      }
    }
    RiderDivider()

    when (selectedSection) {
      0 -> {
        LazyColumn(
          contentPadding = PaddingValues(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RiderSectionHeader(
                title = "Member Registration (${users.size})",
                subtitle = "${users.count { it.status == RegistrationStatus.PENDING }} pending approval",
                modifier = Modifier.weight(1f),
              )
              FilledTonalButton(
                onClick = { showAddUserDialog = true },
                shape = RoundedCornerShape(RiderRadii.pill),
              ) {
                Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Register")
              }
            }
          }
          items(users, key = { it.id }) { user ->
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(user.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${user.email} • ${user.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (user.defaultBikeModel.isNotBlank()) {
                      Text("Bike: ${user.defaultBikeModel} (${user.defaultBikeReg})", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                  BadgeChip(
                    label = user.status.name,
                    containerColor = when (user.status) {
                      RegistrationStatus.APPROVED -> RiderEmerald.copy(alpha = 0.16f)
                      RegistrationStatus.PENDING -> RiderAmber.copy(alpha = 0.18f)
                      RegistrationStatus.SUSPENDED -> RiderCrimson.copy(alpha = 0.18f)
                    },
                    contentColor = when (user.status) {
                      RegistrationStatus.APPROVED -> RiderEmerald
                      RegistrationStatus.PENDING -> RiderAmber
                      RegistrationStatus.SUSPENDED -> RiderCrimson
                    },
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                  UserRole.entries.forEach { role ->
                    FilterChip(
                      selected = user.role == role,
                      onClick = {
                        scope.launch { repository.updateUserStatusAndRole(user.id, user.status, role) }
                      },
                      label = { Text(role.name) },
                    )
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                  if (user.status != RegistrationStatus.APPROVED) {
                    Button(
                      onClick = { scope.launch { repository.updateUserStatusAndRole(user.id, RegistrationStatus.APPROVED, user.role) } },
                      shape = RoundedCornerShape(RiderRadii.pill),
                    ) { Text("Approve") }
                  }
                  if (user.status != RegistrationStatus.SUSPENDED) {
                    OutlinedButton(
                      onClick = { scope.launch { repository.updateUserStatusAndRole(user.id, RegistrationStatus.SUSPENDED, user.role) } },
                      shape = RoundedCornerShape(RiderRadii.pill),
                    ) { Text("Suspend") }
                  }
                }
              }
            }
          }
        }
      }

      1 -> {
        LazyColumn(
          contentPadding = PaddingValues(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          item {
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Create Voting Poll", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text("Launch a multi-tour poll with locations, spots, distance & estimates.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(RiderSpacing.xs))
                Button(onClick = onOpenCreatePoll, shape = RoundedCornerShape(RiderRadii.pill)) {
                  Icon(Icons.Default.HowToVote, null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Create Poll")
                }
              }
            }
          }
          item {
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("Tour Creation Wizard", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text("Launch the 5-step guided planner with bike specs, stays & AI plan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(RiderSpacing.xs))
                FilledTonalButton(onClick = onOpenTourCreateWizard, shape = RoundedCornerShape(RiderRadii.pill)) {
                  Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Create Tour")
                }
              }
            }
          }
          item {
            RiderSectionHeader(title = "Tour Registration & Official Roster (${tours.size})")
          }
          items(tours, key = { it.id }) { tour ->
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(tour.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${tour.origin} → ${tour.destination} • ${tour.startDateIso}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Enrolled: ${tour.members.size}/${tour.capacity} members", style = MaterialTheme.typography.labelSmall)
                  }
                  Switch(
                    checked = tour.isOfficialRegistered,
                    onCheckedChange = { reg ->
                      scope.launch { repository.updateTour(tour.id) { it.copy(isOfficialRegistered = reg) } }
                    },
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                  AssistChip(
                    onClick = { onOpenTourDetails(tour.id) },
                    label = { Text("Manage Roster") },
                  )
                  AssistChip(
                    onClick = {
                      scope.launch {
                        val folder = repository.createMediaFolder(tour, null)
                        testBanner = "Provisioned tour folder: ${folder.remotePath}"
                      }
                    },
                    label = { Text("Provision Media Folders") },
                  )
                }
              }
            }
          }
        }
      }

      2 -> {
        LazyColumn(
          contentPadding = PaddingValues(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          item {
            RiderSectionHeader(
              title = "Media Storage Setup",
              subtitle = "Configure FTP / FTPS, Google Drive, or WeTransfer endpoints",
            )
            Spacer(Modifier.height(RiderSpacing.xs))
            Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              MediaStorageProviderType.entries.forEach { type ->
                FilterChip(
                  selected = activeProvider == type,
                  onClick = { activeProvider = type },
                  label = { Text(type.name.replace('_', ' ')) },
                )
              }
            }
          }
          item {
            testBanner?.let { msg ->
              RiderHairlineCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)) {
                Text(msg, modifier = Modifier.padding(RiderSpacing.sm), style = MaterialTheme.typography.bodySmall)
              }
            }
          }
          item {
            RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
              Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
                when (activeProvider) {
                  MediaStorageProviderType.FTP -> {
                    Text("FTP / FTPS Server Configuration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = ftpHost, onValueChange = { ftpHost = it }, label = { Text("FTP Host (e.g. files.riderclub.in)") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                      OutlinedTextField(value = ftpPort, onValueChange = { ftpPort = it }, label = { Text("Port") }, modifier = Modifier.weight(1f))
                      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Checkbox(checked = ftpUseTls, onCheckedChange = { ftpUseTls = it })
                        Text("Use FTPS (TLS)")
                      }
                    }
                    OutlinedTextField(value = ftpUsername, onValueChange = { ftpUsername = it }, label = { Text("FTP Username") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                      value = providerSecret,
                      onValueChange = { providerSecret = it },
                      label = { Text("FTP Password (Android Keystore)") },
                      visualTransformation = PasswordVisualTransformation(),
                      modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(value = ftpBasePath, onValueChange = { ftpBasePath = it }, label = { Text("Base Folder Path") }, modifier = Modifier.fillMaxWidth())
                  }

                  MediaStorageProviderType.GOOGLE_DRIVE -> {
                    Text("Google Drive Storage Configuration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = gdriveEmail, onValueChange = { gdriveEmail = it }, label = { Text("Google Account Email") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = gdriveFolderId, onValueChange = { gdriveFolderId = it }, label = { Text("Root Drive Folder ID") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                      value = providerSecret,
                      onValueChange = { providerSecret = it },
                      label = { Text("OAuth Token / Service Credential") },
                      visualTransformation = PasswordVisualTransformation(),
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }

                  MediaStorageProviderType.WETRANSFER -> {
                    Text("WeTransfer Bundle & Link Sharing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                      "Note: WeTransfer links expire after 7 days and do not expose persistent folder trees. Rider pairs WeTransfer bundle links with tour metadata.",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(value = weTransferMsg, onValueChange = { weTransferMsg = it }, label = { Text("Default Transfer Message") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                      value = providerSecret,
                      onValueChange = { providerSecret = it },
                      label = { Text("WeTransfer Partner API Key (optional)") },
                      visualTransformation = PasswordVisualTransformation(),
                      modifier = Modifier.fillMaxWidth(),
                    )
                  }
                }

                Text(
                  "Last status: ${storageConfig.lastConnectionCheckMessage}",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (storageConfig.lastConnectionSuccess) RiderEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                  Button(
                    onClick = {
                      val newCfg = storageConfig.copy(
                        activeProvider = activeProvider,
                        ftpHost = ftpHost.trim(),
                        ftpPort = ftpPort.toIntOrNull() ?: 21,
                        ftpUseTls = ftpUseTls,
                        ftpUsername = ftpUsername.trim(),
                        ftpBasePath = ftpBasePath.trim().ifBlank { "/RiderMedia" },
                        googleDriveAccountEmail = gdriveEmail.trim(),
                        googleDriveRootFolderId = gdriveFolderId.trim(),
                        weTransferDefaultMessage = weTransferMsg.trim(),
                      )
                      scope.launch {
                        repository.saveStorageConfig(newCfg, providerSecret)
                        testBanner = "Saved ${activeProvider.displayName} configuration securely."
                      }
                    },
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("Save Setup") }

                  OutlinedButton(
                    onClick = {
                      val newCfg = storageConfig.copy(
                        activeProvider = activeProvider,
                        ftpHost = ftpHost.trim(),
                        ftpPort = ftpPort.toIntOrNull() ?: 21,
                        ftpUseTls = ftpUseTls,
                        ftpUsername = ftpUsername.trim(),
                        ftpBasePath = ftpBasePath.trim().ifBlank { "/RiderMedia" },
                        googleDriveAccountEmail = gdriveEmail.trim(),
                        googleDriveRootFolderId = gdriveFolderId.trim(),
                        weTransferDefaultMessage = weTransferMsg.trim(),
                      )
                      scope.launch {
                        val res = repository.testStorageConnection(newCfg, providerSecret)
                        testBanner = res.getOrElse { "Test failed: ${it.message}" }
                      }
                    },
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("Test Connection") }
                }
              }
            }
          }
        }
      }

      3 -> {
        LazyColumn(
          contentPadding = PaddingValues(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          item {
            RiderHairlineCard {
              Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    val activeGroup by repository.activeGroup.collectAsState()
                    Text("Multi-Database Local Room + Firebase", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Main DB: rider_app_main.db (Users & Groups)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                      "Group DB: rider_group_${activeGroup?.id ?: "default"}.db → ${activeGroup?.namedDatabaseId ?: "unmapped"}",
                      style = MaterialTheme.typography.labelSmall,
                      color = RiderEmerald,
                    )
                  }
                  BadgeChip(
                    label = if (repository.firebaseSyncPort.isFirebaseConnected) "FIREBASE LIVE" else "LOCAL MODE",
                    containerColor = if (repository.firebaseSyncPort.isFirebaseConnected) RiderEmerald.copy(0.18f) else RiderAmber.copy(0.18f),
                    contentColor = if (repository.firebaseSyncPort.isFirebaseConnected) RiderEmerald else RiderAmber,
                  )
                }
                testBanner?.let { msg ->
                  Surface(shape = RoundedCornerShape(RiderRadii.sm), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(msg, modifier = Modifier.padding(RiderSpacing.xs), style = MaterialTheme.typography.bodySmall)
                  }
                }
                Text("Users: ${dbStats.usersCount} • Tours: ${dbStats.toursCount} • Polls: ${dbStats.pollsCount} • Holidays: ${dbStats.holidaysCount}", style = MaterialTheme.typography.bodySmall)
                Text("Media Folders: ${dbStats.mediaFoldersCount} • Media Items: ${dbStats.mediaItemsCount}", style = MaterialTheme.typography.bodySmall)
                Text("Personal Expenses: ${dbStats.personalExpensesCount} • Saved Wizard Drafts: ${dbStats.draftCount}", style = MaterialTheme.typography.bodySmall)
                Text("Pending Firebase Sync Outbox: ${dbStats.pendingOutboxCount} / ${dbStats.totalOutboxCount}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

                Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                  Button(
                    onClick = {
                      scope.launch {
                        val file = repository.exportLocalDatabaseSnapshot()
                        LocalDbMigrationHelper.shareExportedJson(context, file)
                        testBanner = "Exported Firestore-ready JSON (${file.name})"
                      }
                    },
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("Export Firestore JSON") }
                  OutlinedButton(
                    onClick = {
                      scope.launch {
                        val res = repository.attemptFirebaseBackfill()
                        testBanner = res.fold(
                          onSuccess = { count -> "Synced $count local records to Firebase!" },
                          onFailure = { err -> err.message ?: "Firebase not connected yet." },
                        )
                      }
                    },
                    shape = RoundedCornerShape(RiderRadii.pill),
                  ) { Text("Sync to Firebase") }
                }
              }
            }
          }
          item {
            RiderSectionHeader(title = "Firebase Migration Outbox (${syncOutbox.size})")
          }
          items(syncOutbox, key = { it.outboxKey }) { entry ->
            RiderHairlineCard(radius = RiderRadii.md) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${entry.collectionName}/${entry.documentId}", style = MaterialTheme.typography.titleSmall)
                  Text("Op: ${entry.operation} • Payload ${entry.payloadJson.length} chars", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BadgeChip(entry.syncState, RiderAmber.copy(0.16f), RiderAmber)
              }
            }
          }
        }
      }
    }
  }

  if (showAddUserDialog) {
    var uName by remember { mutableStateOf("") }
    var uEmail by remember { mutableStateOf("") }
    var uPhone by remember { mutableStateOf("") }
    var uCity by remember { mutableStateOf("Pune") }
    var uBike by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showAddUserDialog = false },
      title = { Text("Register New Member") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
          OutlinedTextField(value = uName, onValueChange = { uName = it }, label = { Text("Name") })
          OutlinedTextField(value = uEmail, onValueChange = { uEmail = it }, label = { Text("Email") })
          OutlinedTextField(value = uPhone, onValueChange = { uPhone = it }, label = { Text("Phone") })
          OutlinedTextField(value = uCity, onValueChange = { uCity = it }, label = { Text("City") })
          OutlinedTextField(value = uBike, onValueChange = { uBike = it }, label = { Text("Bike Model") })
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (uName.isNotBlank() && uEmail.isNotBlank()) {
              scope.launch {
                val created = repository.registerUser(uName, uEmail, uPhone, uCity, uBike)
                repository.updateUserStatusAndRole(created.id, RegistrationStatus.APPROVED, UserRole.MEMBER)
                showAddUserDialog = false
              }
            }
          },
        ) { Text("Register & Approve") }
      },
      dismissButton = {
        TextButton(onClick = { showAddUserDialog = false }) { Text("Cancel") }
      },
    )
  }
}
