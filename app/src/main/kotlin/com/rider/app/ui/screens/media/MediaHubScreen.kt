package com.rider.app.ui.screens.media

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.model.*
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.launch

@Composable
fun MediaHubScreen(
  repository: RiderRepository,
  initialTourId: String? = null,
) {
  val tours by repository.tours.collectAsState()
  val folders by repository.mediaFolders.collectAsState()
  val items by repository.mediaItems.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val storageConfig by repository.storageConfig.collectAsState()
  val scope = rememberCoroutineScope()

  var selectedTourId by remember(initialTourId, tours) {
    mutableStateOf(initialTourId ?: tours.firstOrNull()?.id)
  }
  val selectedTour = tours.firstOrNull { it.id == selectedTourId } ?: tours.firstOrNull()
  val tourFolders = folders.filter { selectedTour == null || it.tourId == selectedTour.id }

  var selectedFolderId by remember(tourFolders) { mutableStateOf(tourFolders.firstOrNull()?.id) }
  var showUploadDialog by remember { mutableStateOf(false) }
  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var previewMedia by remember { mutableStateOf<MediaItem?>(null) }
  var banner by remember { mutableStateOf<String?>(null) }

  val visibleMedia = items.filter { item ->
    (selectedTour == null || item.tourId == selectedTour.id) &&
      (selectedFolderId == null || item.folderId == selectedFolderId)
  }

  Column(modifier = Modifier.fillMaxSize()) {
    Surface(tonalElevation = 2.dp) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text("Tour Media Hub", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Backend: ${storageConfig.activeProvider.displayName}", style = MaterialTheme.typography.bodySmall, color = RiderTeal)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (currentUser?.role == UserRole.ADMIN) {
              OutlinedButton(onClick = { showCreateFolderDialog = true }) { Text("+ Folder") }
            }
            Button(onClick = { showUploadDialog = true }) {
              Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Upload")
            }
          }
        }

        // Tour Selector Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(tours, key = { it.id }) { t ->
            FilterChip(
              selected = selectedTour?.id == t.id,
              onClick = {
                selectedTourId = t.id
                selectedFolderId = folders.firstOrNull { it.tourId == t.id }?.id
              },
              label = { Text(t.destination) },
            )
          }
        }

        // Member Folder Selector Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item {
            FilterChip(
              selected = selectedFolderId == null,
              onClick = { selectedFolderId = null },
              label = { Text("All Folders (${tourFolders.size})") },
            )
          }
          items(tourFolders, key = { it.id }) { f ->
            FilterChip(
              selected = selectedFolderId == f.id,
              onClick = { selectedFolderId = f.id },
              label = { Text("📁 ${f.memberName ?: "Shared"}") },
            )
          }
        }
      }
    }

    banner?.let { msg ->
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
      }
    }

    LazyColumn(
      contentPadding = PaddingValues(RiderSpacing.md),
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
    ) {
      if (visibleMedia.isEmpty()) {
        item {
          RiderEmptyState(
            icon = Icons.Default.PhotoLibrary,
            title = "No media in this folder yet",
            subtitle = "Tap Upload to share photos or videos tagged to a specific tour location.",
            ctaLabel = "Upload Media",
            onCtaClick = { showUploadDialog = true },
          )
        }
      } else {
        items(visibleMedia, key = { it.id }) { media ->
          RiderHairlineCard(
            onClick = { previewMedia = media },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(120.dp)
                  .background(Brush.linearGradient(listOf(Color(media.accentColorHex), Color(0xFF0F172A))))
                  .padding(12.dp),
              ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  BadgeChip(if (media.isVideo) "VIDEO" else "PHOTO", if (media.isVideo) RiderAmber else RiderEmerald, Color.White)
                  BadgeChip(media.uploadStatus.label, Color.Black.copy(0.55f), Color.White)
                }
                Icon(
                  imageVector = if (media.isVideo) Icons.Default.Videocam else Icons.Default.Image,
                  contentDescription = null,
                  tint = Color.White.copy(alpha = 0.35f),
                  modifier = Modifier.size(48.dp).align(Alignment.Center),
                )
                Text(
                  media.fileName,
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.align(Alignment.BottomStart),
                )
              }
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(media.caption.ifBlank { "Shared by ${media.memberName}" }, fontWeight = FontWeight.SemiBold)
                Text("📍 ${media.locationLabel} • By ${media.memberName}", style = MaterialTheme.typography.bodySmall)
                Text("Provider: ${media.providerType.displayName} • ${media.remoteUrl.ifBlank { "Synced" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }
    }
  }

  if (showCreateFolderDialog && selectedTour != null) {
    var pickedMember by remember { mutableStateOf<TourMember?>(selectedTour.members.firstOrNull()) }
    AlertDialog(
      onDismissRequest = { showCreateFolderDialog = false },
      title = { Text("Admin: Create Member Folder") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Tour: ${selectedTour.title}", fontWeight = FontWeight.Bold)
          Text("Select member subfolder (or Shared):")
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(selected = pickedMember == null, onClick = { pickedMember = null }, label = { Text("Shared All") })
            }
            items(selectedTour.members) { m ->
              FilterChip(selected = pickedMember?.id == m.id, onClick = { pickedMember = m }, label = { Text(m.name) })
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              val f = repository.createMediaFolder(selectedTour, pickedMember)
              selectedFolderId = f.id
              banner = "Folder created: ${f.remotePath}"
              showCreateFolderDialog = false
            }
          },
        ) { Text("Create Folder") }
      },
      dismissButton = { TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") } },
    )
  }

  if (showUploadDialog && selectedTour != null) {
    var targetFolder by remember { mutableStateOf(tourFolders.firstOrNull()) }
    var fileName by remember { mutableStateOf("ride_shot_${System.currentTimeMillis() % 1000}.jpg") }
    var localUri by remember { mutableStateOf("") }
    var locationTag by remember { mutableStateOf(selectedTour.destination) }
    var caption by remember { mutableStateOf("") }
    var isVideo by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        localUri = uri.toString()
        fileName = uri.lastPathSegment?.substringAfterLast('/') ?: fileName
        isVideo = fileName.endsWith(".mp4", true) || fileName.endsWith(".mov", true)
      }
    }

    AlertDialog(
      onDismissRequest = { showUploadDialog = false },
      title = { Text("Upload Media to Specific Location") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = { picker.launch(arrayOf("image/*", "video/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (localUri.isBlank()) "Pick Photo / Video from Device" else "Selected: $fileName")
          }
          OutlinedTextField(value = fileName, onValueChange = { fileName = it }, label = { Text("File Name") })
          OutlinedTextField(value = locationTag, onValueChange = { locationTag = it }, label = { Text("Specific Location (Spot / Ghat / Pass)") })
          OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") })
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = isVideo, onCheckedChange = { isVideo = it })
            Text("Video clip")
          }
          if (tourFolders.isNotEmpty()) {
            Text("Destination Folder:", style = MaterialTheme.typography.labelSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(tourFolders) { f ->
                FilterChip(selected = targetFolder?.id == f.id, onClick = { targetFolder = f }, label = { Text(f.memberName ?: "Shared") })
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              val folder = targetFolder ?: repository.createMediaFolder(selectedTour, null)
              val uploaded = repository.uploadMediaItem(selectedTour, folder, fileName, localUri, locationTag, caption, isVideo)
              banner = "Uploaded ${uploaded.fileName} to ${folder.remotePath} (${uploaded.uploadStatus.label})"
              showUploadDialog = false
            }
          },
        ) { Text("Upload Now") }
      },
      dismissButton = { TextButton(onClick = { showUploadDialog = false }) { Text("Cancel") } },
    )
  }

  previewMedia?.let { media ->
    AlertDialog(
      onDismissRequest = { previewMedia = null },
      title = { Text(media.fileName, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(160.dp)
              .background(Brush.linearGradient(listOf(Color(media.accentColorHex), Color(0xFF0F172A))), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (media.isVideo) Icons.Default.PlayCircle else Icons.Default.Photo,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(56.dp),
            )
          }
          Text(media.caption.ifBlank { "Shared media item" }, fontWeight = FontWeight.SemiBold)
          Text("Tour: ${media.tourTitle}")
          Text("Location: ${media.locationLabel}")
          Text("Uploaded by: ${media.memberName}")
          Text("Storage: ${media.providerType.displayName} (${media.uploadStatus.label})")
        }
      },
      confirmButton = {
        TextButton(onClick = { previewMedia = null }) { Text("Close") }
      },
    )
  }
}
