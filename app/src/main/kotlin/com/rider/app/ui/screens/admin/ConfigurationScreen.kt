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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.database.GoogleServicesJsonParser
import com.rider.app.core.database.LocalDbMigrationHelper
import com.rider.app.core.model.AiIntegrationConfig
import com.rider.app.core.model.AiProviderType
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.LocationProviderConfig
import com.rider.app.core.model.MediaStorageProviderType
import com.rider.app.core.model.ProvisioningStatus
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch

enum class ConfigurationTab(
  val title: String,
  val icon: ImageVector,
) {
  DATABASE("Database", Icons.Default.CloudQueue),
  STORAGE("Storage", Icons.Default.CloudSync),
  LOCATION("Location", Icons.Default.LocationOn),
  AI("AI", Icons.Default.AutoAwesome),
}

@Composable
fun ConfigurationScreen(
  repository: RiderRepository,
  initialTab: ConfigurationTab = ConfigurationTab.DATABASE,
) {
  var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
  LaunchedEffect(initialTab) {
    selectedTab = initialTab
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Glossy Pearl-White & Champagne-Gold 4-Tab Bar
    Surface(
      color = Color.White.copy(alpha = 0.84f),
      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .shadow(
          elevation = 6.dp,
          shape = RoundedCornerShape(18.dp),
          ambientColor = ChampagneGlassTokens.ShadowAmbient,
          spotColor = ChampagneGlassTokens.ShadowAmbient,
        ),
      shape = RoundedCornerShape(18.dp),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        ConfigurationTab.entries.forEach { tab ->
          val selected = selectedTab == tab
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(14.dp))
              .then(
                if (selected) {
                  Modifier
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
                      ChampagneGlassTokens.GoldBorderStrong,
                      RoundedCornerShape(14.dp),
                    )
                } else {
                  Modifier.background(Color.Transparent)
                },
              )
              .clickable(role = Role.Tab) { selectedTab = tab }
              .padding(vertical = 9.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.title,
                tint = if (selected) Color(0xFF0F172A) else ChampagneGlassTokens.MutedSlate,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = tab.title,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFF0F172A) else ChampagneGlassTokens.MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }

    when (selectedTab) {
      ConfigurationTab.DATABASE -> DatabaseConfigTab(repository)
      ConfigurationTab.STORAGE -> StorageConfigTab(repository)
      ConfigurationTab.LOCATION -> LocationConfigTab(repository)
      ConfigurationTab.AI -> AiConfigTab(repository)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatabaseConfigTab(repository: RiderRepository) {
  val activeGroup by repository.activeGroup.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val auditEntries by repository.provisioningAudit.collectAsState()
  val dbStats by repository.localDbStats.collectAsState()
  val scope = rememberCoroutineScope()

  val group = activeGroup
  val context = LocalContext.current
  val mainFirebaseReady = remember(group?.id) { repository.isMainAppFirebaseReady() }
  var projectId by remember(group?.id) { mutableStateOf(group?.firebaseProjectId ?: "rider-club-app") }
  var appId by remember(group?.id) { mutableStateOf(group?.firebaseAppId ?: "") }
  var apiKey by remember(group?.id) { mutableStateOf(group?.firebaseApiKey ?: "") }
  var storageBucket by remember(group?.id) { mutableStateOf(group?.firebaseStorageBucket ?: "") }
  var namedDbId by remember(group?.id) { mutableStateOf(group?.namedDatabaseId ?: "") }
  var realtimeUrl by remember(group?.id) { mutableStateOf(group?.realtimeDbUrl ?: "") }
  var selectedRegion by remember(group?.id) { mutableStateOf(group?.firebaseRegion ?: "asia-south1") }
  var showPasteJsonDialog by remember { mutableStateOf(false) }
  var showSetupGuide by remember { mutableStateOf(false) }
  var statusMsg by remember { mutableStateOf<String?>(null) }
  var errMsg by remember { mutableStateOf<String?>(null) }

  val jsonFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
      if (text.isNullOrBlank()) {
        errMsg = "Could not read selected google-services.json file."
      } else {
        GoogleServicesJsonParser.parse(text)
          .onSuccess { parsed ->
            projectId = parsed.projectId
            appId = parsed.appId
            apiKey = parsed.apiKey
            realtimeUrl = parsed.realtimeDbUrl
            storageBucket = parsed.storageBucket
            errMsg = null
            statusMsg = "Imported Firebase config for '${parsed.projectId}' from file."
          }
          .onFailure { errMsg = it.message }
      }
    }
  }

  val regions = listOf("asia-south1" to "Mumbai (asia-south1)", "asia-southeast1" to "Singapore", "us-central1" to "US Central")
  val canProvision = GroupPermissions.canInitiateDatabaseSetup(currentUser, group)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Application Database (Main)", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
            BadgeChip(
              label = if (mainFirebaseReady) "Connected" else "Setup Pending",
              containerColor = if (mainFirebaseReady) RiderEmerald.copy(alpha = 0.16f) else ChampagneGlassTokens.AmberPillBg,
              contentColor = if (mainFirebaseReady) RiderEmerald else ChampagneGlassTokens.BronzeGold,
            )
          }
          Text(
            if (mainFirebaseReady) {
              "Main App Firebase is connected for Users & Rider Groups."
            } else {
              "Download google-services.json from console.firebase.google.com into app/google-services.json and rebuild."
            },
            fontSize = 12.5.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )
          if (mainFirebaseReady) {
            ConfigPillButton(
              text = "Sync Main App DB",
              icon = Icons.Default.Sync,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = {
                scope.launch {
                  repository.syncMainAppDatabaseToFirebase()
                    .onSuccess { statusMsg = "Synced Users & Rider Groups to Main Application Firebase."; errMsg = null }
                    .onFailure { errMsg = it.message }
                }
              },
            )
          }
        }
      }
    }

    if (group == null) {
      item { RiderInlineError("No active group selected.") }
      return@LazyColumn
    }

    errMsg?.let { item { RiderInlineError(it) } }
    statusMsg?.let { msg -> item { ConfigStatusBanner(msg, isSuccess = true) } }

    item {
      val (bg, fg) = configProvisioningColors(group.status)
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(
                if (group.status == ProvisioningStatus.ACTIVE) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                contentDescription = null,
                tint = ChampagneGlassTokens.BronzeGold,
              )
              Column {
                Text(group.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text("Dynamic Group Firebase Setup", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
              }
            }
            BadgeChip(group.status.label, bg, fg)
          }

          Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier.weight(1f).clickable { showSetupGuide = !showSetupGuide },
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Default.HelpOutline, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
                  Text("Setup Instructions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                  Icon(
                    if (showSetupGuide) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    null,
                    tint = ChampagneGlassTokens.MutedSlate,
                    modifier = Modifier.size(18.dp),
                  )
                }
                ConfigPillButton(
                  text = "Create in Firebase",
                  icon = Icons.Default.OpenInNew,
                  containerColor = ChampagneGlassTokens.AmberPillBg,
                  contentColor = ChampagneGlassTokens.BronzeGold,
                  borderColor = ChampagneGlassTokens.GoldBorderStrong,
                  onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://console.firebase.google.com/"))
                    runCatching { context.startActivity(intent) }
                      .onFailure { errMsg = "Open https://console.firebase.google.com/ in your browser." }
                  },
                )
              }
              AnimatedVisibility(visible = showSetupGuide) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("1. Tap 'Create in Firebase' -> Add project -> enter your Group project name.", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
                  Text("2. Build -> Firestore Database -> Create database -> pick Mumbai (asia-south1).", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
                  Text("3. Project Settings -> Add Android app (com.rider.app) -> Download google-services.json.", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
                  Text("4. Import that .json below or paste it to connect this group's isolated DB.", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
                }
              }
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConfigPillButton(
              text = "Import .json",
              icon = Icons.Default.UploadFile,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = { jsonFilePicker.launch(arrayOf("application/json", "*/*")) },
              modifier = Modifier.weight(1f),
            )
            ConfigPillButton(
              text = "Paste JSON",
              icon = Icons.Default.ContentPaste,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = { showPasteJsonDialog = true },
              modifier = Modifier.weight(1f),
            )
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = projectId,
              onValueChange = { projectId = it },
              label = { Text("Project ID *") },
              singleLine = true,
              colors = configFieldColors(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = namedDbId,
              onValueChange = { namedDbId = it },
              label = { Text("Database ID") },
              placeholder = { Text("(default)") },
              singleLine = true,
              colors = configFieldColors(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
          }

          OutlinedTextField(
            value = appId,
            onValueChange = { appId = it },
            label = { Text("App ID (mobilesdk_app_id) *") },
            placeholder = { Text("1:1234567890:android:abcdef") },
            singleLine = true,
            colors = configFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = { Text("Web API Key (current_key) *") },
            singleLine = true,
            colors = configFieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = realtimeUrl,
              onValueChange = { realtimeUrl = it },
              label = { Text("Realtime URL (opt)") },
              singleLine = true,
              colors = configFieldColors(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = storageBucket,
              onValueChange = { storageBucket = it },
              label = { Text("Storage Bucket (opt)") },
              singleLine = true,
              colors = configFieldColors(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
          }

          Text("Target Region:", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(regions) { (code, label) ->
              val sel = selectedRegion == code
              FilterChip(
                selected = sel,
                onClick = { selectedRegion = code },
                colors = configChipColors(),
                border = configChipBorder(sel),
                label = { Text(label) },
              )
            }
          }

          ConfigGoldButton(
            text = when {
              !canProvision -> "Group Admin Required"
              appId.isNotBlank() && apiKey.isNotBlank() -> "Save & Connect Dynamic Firebase"
              else -> "Save Group DB Settings"
            },
            enabled = canProvision && group.status != ProvisioningStatus.DISABLED,
            onClick = {
              scope.launch {
                val res = repository.initiateGroupDatabaseProvisioning(
                  groupId = group.id,
                  region = selectedRegion,
                  firebaseProjectId = projectId,
                  namedDatabaseId = namedDbId,
                  realtimeDbUrl = realtimeUrl,
                  firebaseAppId = appId,
                  firebaseApiKey = apiKey,
                  firebaseStorageBucket = storageBucket,
                )
                res.onSuccess {
                  errMsg = null
                  statusMsg = it.provisioningMessage
                }.onFailure { errMsg = it.message }
              }
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Local Room Cache & Sync Outbox", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text("Group DB: rider_group_${group.id}.db", fontSize = 11.5.sp, color = ChampagneGlassTokens.MutedSlate)
            }
            BadgeChip(
              label = "${dbStats.pendingOutboxCount} Pending",
              containerColor = ChampagneGlassTokens.AmberPillBg,
              contentColor = ChampagneGlassTokens.BronzeGold,
            )
          }
          Text(
            "Tours: ${dbStats.toursCount} • Polls: ${dbStats.pollsCount} • Media: ${dbStats.mediaItemsCount} • Outbox: ${dbStats.pendingOutboxCount}/${dbStats.totalOutboxCount}",
            fontSize = 12.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConfigPillButton(
              text = "Export JSON",
              icon = Icons.Default.UploadFile,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = {
                scope.launch {
                  val file = repository.exportLocalDatabaseSnapshot()
                  LocalDbMigrationHelper.shareExportedJson(context, file)
                  statusMsg = "Exported snapshot: ${file.name}"
                  errMsg = null
                }
              },
              modifier = Modifier.weight(1f),
            )
            ConfigGoldButton(
              text = "Sync Outbox",
              onClick = {
                scope.launch {
                  repository.attemptFirebaseBackfill()
                    .onSuccess { n ->
                      statusMsg = "Synced $n queued document(s) to Firebase."
                      errMsg = null
                    }
                    .onFailure { errMsg = it.message ?: "Sync paused" }
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    val groupAudit = auditEntries.filter { it.groupId == group.id }
    item {
      Text(
        "Provisioning Audit Trail (${groupAudit.size})",
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = ChampagneGlassTokens.HeadingDark,
        modifier = Modifier.padding(top = 4.dp),
      )
    }
    if (groupAudit.isEmpty()) {
      item {
        RiderEmptyState(
          icon = Icons.Default.CloudQueue,
          title = "No provisioning activity yet",
          subtitle = "Initiate Firebase DB setup above to record audit entries.",
        )
      }
    } else {
      items(groupAudit, key = { it.id }) { entry ->
        val (bg, fg) = configProvisioningColors(entry.status)
        ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("${entry.action} • ${entry.actorName}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text(entry.detail, fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
            }
            Spacer(Modifier.width(8.dp))
            BadgeChip(entry.status.label, bg, fg)
          }
        }
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }

  if (showPasteJsonDialog) {
    var rawJson by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showPasteJsonDialog = false },
      containerColor = Color.White,
      title = { Text("Paste google-services.json", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        OutlinedTextField(
          value = rawJson,
          onValueChange = { rawJson = it },
          label = { Text("JSON Content from Firebase Console") },
          minLines = 6,
          maxLines = 10,
          colors = configFieldColors(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            GoogleServicesJsonParser.parse(rawJson)
              .onSuccess { parsed ->
                projectId = parsed.projectId
                appId = parsed.appId
                apiKey = parsed.apiKey
                realtimeUrl = parsed.realtimeDbUrl
                storageBucket = parsed.storageBucket
                errMsg = null
                statusMsg = "Imported Firebase config for '${parsed.projectId}'."
                showPasteJsonDialog = false
              }
              .onFailure { errMsg = it.message }
          },
        ) { Text("Import", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showPasteJsonDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }
}

@Composable
private fun StorageConfigTab(repository: RiderRepository) {
  val storageConfig by repository.storageConfig.collectAsState()
  val scope = rememberCoroutineScope()

  var activeProvider by remember(storageConfig) { mutableStateOf(storageConfig.activeProvider) }
  var ftpHost by remember(storageConfig) { mutableStateOf(storageConfig.ftpHost) }
  var ftpPort by remember(storageConfig) { mutableStateOf(storageConfig.ftpPort.toString()) }
  var ftpUseTls by remember(storageConfig) { mutableStateOf(storageConfig.ftpUseTls) }
  var ftpUsername by remember(storageConfig) { mutableStateOf(storageConfig.ftpUsername) }
  var ftpBasePath by remember(storageConfig) { mutableStateOf(storageConfig.ftpBasePath) }
  var gdriveEmail by remember(storageConfig) { mutableStateOf(storageConfig.googleDriveAccountEmail) }
  var gdriveFolderId by remember(storageConfig) { mutableStateOf(storageConfig.googleDriveRootFolderId) }
  var weTransferMsg by remember(storageConfig) { mutableStateOf(storageConfig.weTransferDefaultMessage) }
  var providerSecret by remember(activeProvider) { mutableStateOf("") }
  var showSecret by remember { mutableStateOf(false) }
  var statusBanner by remember { mutableStateOf<String?>(null) }
  var isSuccessBanner by remember { mutableStateOf(true) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Media Storage Setup", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text("Choose FTP/FTPS, Google Drive, or WeTransfer", fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
            }
            BadgeChip(
              label = if (storageConfig.lastConnectionSuccess) "Verified" else "Configured",
              containerColor = if (storageConfig.lastConnectionSuccess) RiderEmerald.copy(alpha = 0.16f) else ChampagneGlassTokens.AmberPillBg,
              contentColor = if (storageConfig.lastConnectionSuccess) RiderEmerald else ChampagneGlassTokens.BronzeGold,
            )
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MediaStorageProviderType.entries) { p ->
              val sel = activeProvider == p
              FilterChip(
                selected = sel,
                onClick = { activeProvider = p; statusBanner = null },
                colors = configChipColors(),
                border = configChipBorder(sel),
                label = { Text(p.displayName) },
              )
            }
          }

          statusBanner?.let { msg -> ConfigStatusBanner(msg, isSuccess = isSuccessBanner) }

          val hasSavedSecret = remember(activeProvider) { repository.hasStorageSecret(activeProvider) }

          when (activeProvider) {
            MediaStorageProviderType.FTP -> {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = ftpHost,
                  onValueChange = { ftpHost = it },
                  label = { Text("FTP / FTPS Host *") },
                  placeholder = { Text("files.riderclub.org") },
                  singleLine = true,
                  colors = configFieldColors(),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                  value = ftpPort,
                  onValueChange = { ftpPort = it.filter(Char::isDigit) },
                  label = { Text("Port") },
                  keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                  singleLine = true,
                  colors = configFieldColors(),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f),
                )
              }
              OutlinedTextField(
                value = ftpUsername,
                onValueChange = { ftpUsername = it },
                label = { Text("FTP Username") },
                singleLine = true,
                colors = configFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              SecretOutlinedField(
                value = providerSecret,
                onValueChange = { providerSecret = it },
                label = if (hasSavedSecret) "FTP Password (saved • enter to update)" else "FTP Password",
                visible = showSecret,
                onToggleVisible = { showSecret = !showSecret },
              )
              OutlinedTextField(
                value = ftpBasePath,
                onValueChange = { ftpBasePath = it },
                label = { Text("Remote Folder Path") },
                singleLine = true,
                colors = configFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              FilterChip(
                selected = ftpUseTls,
                onClick = { ftpUseTls = !ftpUseTls },
                colors = configChipColors(),
                border = configChipBorder(ftpUseTls),
                label = { Text("Enable Explicit FTPS (TLS)") },
              )
            }

            MediaStorageProviderType.GOOGLE_DRIVE -> {
              OutlinedTextField(
                value = gdriveEmail,
                onValueChange = { gdriveEmail = it },
                label = { Text("Google Account Email *") },
                placeholder = { Text("club-media@gmail.com") },
                singleLine = true,
                colors = configFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              OutlinedTextField(
                value = gdriveFolderId,
                onValueChange = { gdriveFolderId = it },
                label = { Text("Drive Root Folder ID *") },
                placeholder = { Text("1A2b3C4d5E6f_folder_id") },
                singleLine = true,
                colors = configFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              SecretOutlinedField(
                value = providerSecret,
                onValueChange = { providerSecret = it },
                label = if (hasSavedSecret) "OAuth Token / Service Secret (saved)" else "OAuth Token / Service Secret",
                visible = showSecret,
                onToggleVisible = { showSecret = !showSecret },
              )
            }

            MediaStorageProviderType.WETRANSFER -> {
              OutlinedTextField(
                value = weTransferMsg,
                onValueChange = { weTransferMsg = it },
                label = { Text("Default Bundle Note") },
                colors = configFieldColors(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
              SecretOutlinedField(
                value = providerSecret,
                onValueChange = { providerSecret = it },
                label = if (hasSavedSecret) "API Key / Webhook Secret (saved)" else "API Key / Webhook Secret (optional)",
                visible = showSecret,
                onToggleVisible = { showSecret = !showSecret },
              )
            }
          }

          Text(
            "Status: ${storageConfig.lastConnectionCheckMessage}",
            fontSize = 12.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigPillButton(
              text = "Test Connection",
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = {
                val cfg = storageConfig.copy(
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
                  val res = repository.testStorageConnection(cfg, providerSecret)
                  isSuccessBanner = res.isSuccess
                  statusBanner = res.getOrElse { "Test failed: ${it.message}" }
                }
              },
              modifier = Modifier.weight(1f),
            )
            ConfigGoldButton(
              text = "Save Setup",
              onClick = {
                val cfg = storageConfig.copy(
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
                  repository.saveStorageConfig(cfg, providerSecret)
                  isSuccessBanner = true
                  statusBanner = "Saved ${activeProvider.displayName} configuration securely."
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationConfigTab(repository: RiderRepository) {
  val locationConfig by repository.locationConfig.collectAsState()
  val scope = rememberCoroutineScope()

  var isTomTomEnabled by remember(locationConfig) { mutableStateOf(locationConfig.isTomTomEnabled) }
  var defaultCountrySet by remember(locationConfig) { mutableStateOf(locationConfig.defaultCountrySet) }
  var enableTrafficFlow by remember(locationConfig) { mutableStateOf(locationConfig.enableTrafficFlowOverlay) }
  var enableFuzzySearch by remember(locationConfig) { mutableStateOf(locationConfig.enableFuzzySearch) }
  var enableLiveRouting by remember(locationConfig) { mutableStateOf(locationConfig.enableLiveRouting) }
  var apiKey by remember { mutableStateOf("") }
  var showKey by remember { mutableStateOf(false) }
  var isTesting by remember { mutableStateOf(false) }
  var bannerMsg by remember { mutableStateOf<String?>(null) }
  var isSuccessBanner by remember { mutableStateOf(true) }

  val hasSavedKey = remember(locationConfig.updatedAtEpochMs) { repository.hasLocationApiKey() }
  val countryPresets = listOf("IN" to "India (IN)", "US" to "USA (US)", "GB" to "UK (GB)", "SG" to "Singapore (SG)", "" to "Global")

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(ChampagneGlassTokens.AmberPillBg)
                  .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, CircleShape),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.Traffic, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold)
              }
              Column {
                Text("TomTom Search & Traffic", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text("Geocoding v2 • Live Traffic Routing • Flow Tiles", fontSize = 11.5.sp, color = ChampagneGlassTokens.MutedSlate)
              }
            }
            Switch(
              checked = isTomTomEnabled,
              onCheckedChange = { isTomTomEnabled = it },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFFF59E0B),
              ),
            )
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BadgeChip("2.5K / DAY FREE", ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
            BadgeChip(
              label = if (locationConfig.lastCheckSuccess) "VERIFIED" else if (isTomTomEnabled || hasSavedKey) "ACTIVE" else "STANDBY",
              containerColor = if (locationConfig.lastCheckSuccess) RiderEmerald.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.8f),
              contentColor = if (locationConfig.lastCheckSuccess) RiderEmerald else ChampagneGlassTokens.MutedSlate,
            )
          }

          bannerMsg?.let { ConfigStatusBanner(it, isSuccessBanner) }

          SecretOutlinedField(
            value = apiKey,
            onValueChange = { apiKey = it },
            label = if (hasSavedKey) "TomTom API Key (saved • enter to update)" else "TomTom API Key *",
            visible = showKey,
            onToggleVisible = { showKey = !showKey },
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            MetricMiniBox(label = "Daily Used", value = "${locationConfig.dailyUsed}", modifier = Modifier.weight(1f))
            MetricMiniBox(label = "Free Limit", value = "${locationConfig.dailyLimit}/d", modifier = Modifier.weight(1f))
            MetricMiniBox(label = "Monthly Eq.", value = "~75K/mo", modifier = Modifier.weight(1f))
          }

          Text("Default Search Country", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            countryPresets.forEach { (code, label) ->
              val sel = defaultCountrySet == code
              FilterChip(
                selected = sel,
                onClick = { defaultCountrySet = code },
                colors = configChipColors(),
                border = configChipBorder(sel),
                label = { Text(label) },
              )
            }
          }

          ConfigToggleRow("Live Traffic Flow Overlay", "Render TomTom real-time traffic tiles on tour maps", enableTrafficFlow) {
            enableTrafficFlow = it
          }
          ConfigToggleRow("Fuzzy Search & Autocomplete", "Typeahead place & POI lookup for route stops", enableFuzzySearch) {
            enableFuzzySearch = it
          }
          ConfigToggleRow("Live Traffic Routing", "Compute ETA & delays using TomTom Routing v1", enableLiveRouting) {
            enableLiveRouting = it
          }

          Text(
            "Status: ${locationConfig.lastCheckMessage}",
            fontSize = 12.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigPillButton(
              text = if (isTesting) "Verifying..." else "Verify Key",
              icon = Icons.Default.Refresh,
              enabled = !isTesting,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = {
                isTesting = true
                val cfg = buildLocationCfg(
                  locationConfig,
                  isTomTomEnabled,
                  defaultCountrySet,
                  enableTrafficFlow,
                  enableFuzzySearch,
                  enableLiveRouting,
                )
                scope.launch {
                  val res = repository.testTomTomConnection(cfg, apiKey)
                  isTesting = false
                  isSuccessBanner = res.isSuccess
                  bannerMsg = res.getOrElse { it.message ?: "Verification failed" }
                }
              },
              modifier = Modifier.weight(1f),
            )
            ConfigGoldButton(
              text = "Save Location Config",
              enabled = !isTesting,
              onClick = {
                val cfg = buildLocationCfg(
                  locationConfig,
                  isTomTomEnabled,
                  defaultCountrySet,
                  enableTrafficFlow,
                  enableFuzzySearch,
                  enableLiveRouting,
                )
                scope.launch {
                  repository.saveLocationConfig(cfg, apiKey)
                  isSuccessBanner = true
                  bannerMsg = "Saved TomTom Search & Traffic configuration."
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Enabled TomTom Capabilities", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          listOf(
            "Geocoding API v2 (https://api.tomtom.com/search/2/geocode/...)",
            "Fuzzy Search & Typeahead Autocomplete",
            "Routing API v1 with Live Traffic & Travel Times",
            "Traffic Flow Map Tile Overlay",
          ).forEach { cap ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.CheckCircle, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(15.dp))
              Text(cap, fontSize = 12.sp, color = ChampagneGlassTokens.MutedSlate)
            }
          }
        }
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }
}

private fun buildLocationCfg(
  base: LocationProviderConfig,
  enabled: Boolean,
  country: String,
  traffic: Boolean,
  fuzzy: Boolean,
  routing: Boolean,
): LocationProviderConfig = base.copy(
  isTomTomEnabled = enabled,
  defaultCountrySet = country,
  enableTrafficFlowOverlay = traffic,
  enableFuzzySearch = fuzzy,
  enableLiveRouting = routing,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiConfigTab(repository: RiderRepository) {
  val aiConfig by repository.aiConfig.collectAsState()
  val scope = rememberCoroutineScope()

  var activeProvider by remember(aiConfig.activeProvider) { mutableStateOf(aiConfig.activeProvider) }
  var selectedProvider by remember { mutableStateOf(aiConfig.activeProvider) }
  var autoFallback by remember(aiConfig.autoFallbackEnabled) { mutableStateOf(aiConfig.autoFallbackEnabled) }

  val currentSettings = remember(aiConfig, selectedProvider) { aiConfig.settingsFor(selectedProvider) }
  var selectedModel by remember(selectedProvider, currentSettings.selectedModel) {
    mutableStateOf(currentSettings.selectedModel.ifBlank { selectedProvider.defaultModels.first() })
  }
  var customEndpoint by remember(selectedProvider, currentSettings.customEndpointUrl) {
    mutableStateOf(currentSettings.customEndpointUrl)
  }
  var apiKeyInput by remember(selectedProvider) { mutableStateOf("") }
  var showApiKey by remember { mutableStateOf(false) }
  var isVerifying by remember { mutableStateOf(false) }
  var bannerMsg by remember { mutableStateOf<String?>(null) }
  var isSuccessBanner by remember { mutableStateOf(true) }

  val hasSavedKey = remember(selectedProvider, aiConfig.updatedAtEpochMs) {
    repository.hasAiApiKey(selectedProvider)
  }
  val modelChoices = remember(selectedProvider, currentSettings.availableModels) {
    (selectedProvider.defaultModels + currentSettings.availableModels).distinct()
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("AI Providers & Models", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text("Primary: ${activeProvider.displayName}", fontSize = 12.sp, color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold)
            }
            val verifiedCount = AiProviderType.entries.count { aiConfig.settingsFor(it).isVerified }
            BadgeChip(
              label = "$verifiedCount/4 VERIFIED",
              containerColor = ChampagneGlassTokens.AmberPillBg,
              contentColor = ChampagneGlassTokens.BronzeGold,
            )
          }

          ConfigToggleRow(
            title = "Auto Model Fallback",
            subtitle = "Try alternate verified providers/models if rate-limited",
            checked = autoFallback,
            onCheckedChange = { autoFallback = it },
          )
        }
      }
    }

    item {
      Text(
        "Select Provider to Configure",
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Bold,
        color = ChampagneGlassTokens.HeadingDark,
        modifier = Modifier.padding(horizontal = 2.dp),
      )
    }

    item {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AiProviderType.entries.forEach { provider ->
          val isViewing = selectedProvider == provider
          val isPrimary = activeProvider == provider
          val pSettings = aiConfig.settingsFor(provider)
          val pHasKey = repository.hasAiApiKey(provider)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isViewing) Color(0xFFF5D49B).copy(alpha = 0.45f) else Color.White.copy(alpha = 0.82f),
            border = BorderStroke(
              width = if (isViewing) 1.5.dp else 1.dp,
              color = if (isViewing) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
            ),
            modifier = Modifier
              .fillMaxWidth(0.485f)
              .clip(RoundedCornerShape(16.dp))
              .clickable(role = Role.Tab) {
                selectedProvider = provider
                bannerMsg = null
              },
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                BadgeChip(provider.badge, ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
                if (isPrimary) {
                  Icon(Icons.Default.CheckCircle, contentDescription = "Primary", tint = RiderEmerald, modifier = Modifier.size(16.dp))
                }
              }
              Text(
                provider.displayName,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = ChampagneGlassTokens.HeadingDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                when {
                  pSettings.isVerified -> "Verified"
                  pHasKey -> "Key saved"
                  else -> "Not configured"
                },
                fontSize = 11.sp,
                color = if (pSettings.isVerified) RiderEmerald else ChampagneGlassTokens.MutedSlate,
              )
            }
          }
        }
      }
    }

    item {
      ConfigGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(selectedProvider.displayName, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
              Text(
                selectedProvider.endpointUrl,
                fontSize = 11.sp,
                color = ChampagneGlassTokens.MutedSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            if (activeProvider == selectedProvider) {
              BadgeChip("ACTIVE", RiderEmerald.copy(alpha = 0.16f), RiderEmerald)
            }
          }

          bannerMsg?.let { ConfigStatusBanner(it, isSuccessBanner) }

          SecretOutlinedField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = if (hasSavedKey) "${selectedProvider.displayName} API Key (saved)" else "${selectedProvider.displayName} API Key *",
            visible = showApiKey,
            onToggleVisible = { showApiKey = !showApiKey },
          )

          if (selectedProvider == AiProviderType.NVIDIA_NIM) {
            OutlinedTextField(
              value = customEndpoint,
              onValueChange = { customEndpoint = it },
              label = { Text("NIM Endpoint URL (optional override)") },
              placeholder = { Text(AiProviderType.NVIDIA_NIM.endpointUrl) },
              singleLine = true,
              colors = configFieldColors(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )
          }

          Text(
            "Default Model (${modelChoices.size} available)",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = ChampagneGlassTokens.HeadingDark,
          )
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 220.dp)
              .verticalScroll(rememberScrollState()),
          ) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              modelChoices.forEach { modelId ->
                val sel = selectedModel == modelId
                FilterChip(
                  selected = sel,
                  onClick = { selectedModel = modelId },
                  colors = configChipColors(),
                  border = configChipBorder(sel),
                  label = { Text(modelId.substringAfterLast('/'), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                )
              }
            }
          }

          Text(
            "Status: ${currentSettings.lastStatusMessage}",
            fontSize = 12.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ConfigPillButton(
              text = if (isVerifying) "Verifying..." else "Verify & Sync Models",
              icon = Icons.Default.Refresh,
              enabled = !isVerifying,
              containerColor = Color.White.copy(alpha = 0.85f),
              contentColor = ChampagneGlassTokens.HeadingDark,
              borderColor = ChampagneGlassTokens.GoldBorderStrong,
              onClick = {
                isVerifying = true
                val updatedMap = aiConfig.providers + (
                  selectedProvider to currentSettings.copy(
                    selectedModel = selectedModel,
                    customEndpointUrl = customEndpoint.trim(),
                  )
                )
                val draftCfg = aiConfig.copy(
                  activeProvider = activeProvider,
                  autoFallbackEnabled = autoFallback,
                  providers = updatedMap,
                )
                scope.launch {
                  val res = repository.verifyAiProvider(draftCfg, selectedProvider, apiKeyInput, customEndpoint)
                  isVerifying = false
                  isSuccessBanner = res.isSuccess
                  bannerMsg = res.getOrElse { it.message ?: "Verification failed" }
                }
              },
              modifier = Modifier.weight(1f),
            )
            ConfigGoldButton(
              text = "Save & Set Active",
              enabled = !isVerifying,
              onClick = {
                activeProvider = selectedProvider
                val updatedMap = aiConfig.providers + (
                  selectedProvider to currentSettings.copy(
                    selectedModel = selectedModel,
                    customEndpointUrl = customEndpoint.trim(),
                  )
                )
                val nextCfg = aiConfig.copy(
                  activeProvider = selectedProvider,
                  autoFallbackEnabled = autoFallback,
                  providers = updatedMap,
                )
                scope.launch {
                  repository.saveAiConfig(nextCfg, providerToUpdate = selectedProvider, apiKey = apiKeyInput)
                  isSuccessBanner = true
                  bannerMsg = "Saved ${selectedProvider.displayName} ($selectedModel) as primary AI provider."
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
    item { Spacer(Modifier.height(24.dp)) }
  }
}

@Composable
private fun SecretOutlinedField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  visible: Boolean,
  onToggleVisible: () -> Unit,
) {
  OutlinedTextField(
    value = value,
    onValueChange = onValueChange,
    label = { Text(label) },
    singleLine = true,
    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
    trailingIcon = {
      IconButton(onClick = onToggleVisible) {
        Icon(
          imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
          contentDescription = if (visible) "Hide key" else "Show key",
        )
      }
    },
    colors = configFieldColors(),
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun configFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = ChampagneGlassTokens.GoldAccent,
  unfocusedBorderColor = ChampagneGlassTokens.GoldBorder,
  focusedLabelColor = ChampagneGlassTokens.BronzeGold,
  unfocusedLabelColor = ChampagneGlassTokens.MutedSlate,
  focusedContainerColor = Color.White.copy(alpha = 0.86f),
  unfocusedContainerColor = Color.White.copy(alpha = 0.74f),
  focusedTextColor = ChampagneGlassTokens.HeadingDark,
  unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
)

@Composable
private fun configChipColors() = FilterChipDefaults.filterChipColors(
  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
  containerColor = Color.White.copy(alpha = 0.84f),
  labelColor = ChampagneGlassTokens.MutedSlate,
)

@Composable
private fun configChipBorder(selected: Boolean) = FilterChipDefaults.filterChipBorder(
  enabled = true,
  selected = selected,
  borderColor = ChampagneGlassTokens.GoldBorder,
  selectedBorderColor = ChampagneGlassTokens.GoldAccent,
)

@Composable
private fun ConfigToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
      Text(subtitle, fontSize = 11.5.sp, color = ChampagneGlassTokens.MutedSlate)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = Color(0xFFF59E0B),
      ),
    )
  }
}

@Composable
private fun MetricMiniBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Color.White.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold)
      Text(label, fontSize = 11.sp, color = ChampagneGlassTokens.MutedSlate, maxLines = 1)
    }
  }
}

@Composable
private fun ConfigStatusBanner(message: String, isSuccess: Boolean) {
  Surface(
    shape = RoundedCornerShape(RiderRadii.md),
    color = if (isSuccess) RiderEmerald.copy(alpha = 0.14f) else ChampagneGlassTokens.DangerBg,
    border = BorderStroke(1.dp, if (isSuccess) RiderEmerald.copy(alpha = 0.45f) else ChampagneGlassTokens.DangerBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = message,
      modifier = Modifier.padding(RiderSpacing.sm),
      fontSize = 12.5.sp,
      color = if (isSuccess) RiderEmerald else ChampagneGlassTokens.DangerText,
      fontWeight = FontWeight.Medium,
    )
  }
}

private fun configProvisioningColors(status: ProvisioningStatus): Pair<Color, Color> = when (status) {
  ProvisioningStatus.PENDING -> ChampagneGlassTokens.AmberPillBg to ChampagneGlassTokens.BronzeGold
  ProvisioningStatus.CONFIGURING -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
  ProvisioningStatus.ACTIVE -> Color(0xFFDCFCE7) to Color(0xFF15803D)
  ProvisioningStatus.FAILED,
  ProvisioningStatus.DISABLED, -> ChampagneGlassTokens.DangerBg to ChampagneGlassTokens.DangerText
}

@Composable
private fun ConfigGlassCard(
  modifier: Modifier = Modifier,
  content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
  val shape = RoundedCornerShape(22.dp)
  Surface(
    shape = shape,
    color = ChampagneGlassTokens.CardFill,
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    shadowElevation = 6.dp,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      content = content,
    )
  }
}

@Composable
private fun ConfigGoldButton(
  text: String,
  onClick: () -> Unit,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed && enabled) 0.97f else 1f, tween(120), label = "configGoldBtnScale")

  Box(
    modifier = modifier
      .height(44.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (enabled) 1f else 0.55f
      }
      .shadow(
        elevation = if (enabled) 6.dp else 0.dp,
        shape = CircleShape,
        ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
        spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
      )
      .clip(CircleShape)
      .background(
        Brush.verticalGradient(
          listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706)),
        ),
      )
      .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      color = Color(0xFF0F172A),
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ConfigPillButton(
  text: String,
  onClick: () -> Unit,
  containerColor: Color,
  contentColor: Color,
  borderColor: Color,
  enabled: Boolean = true,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (isPressed && enabled) 0.97f else 1f, tween(120), label = "configPillBtnScale")

  Surface(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    shape = CircleShape,
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (enabled) 2.dp else 0.dp,
    modifier = modifier
      .height(44.dp)
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      },
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (icon != null) {
        Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
      }
      Text(
        text = text,
        color = contentColor,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
