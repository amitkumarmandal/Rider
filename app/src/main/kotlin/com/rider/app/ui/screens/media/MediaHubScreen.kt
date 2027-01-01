package com.rider.app.ui.screens.media

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.model.*
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.screens.auth.fetchBitmapFromUrl
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MediaHubScreen(
  repository: RiderRepository,
  initialTourId: String? = null,
) {
  val tours by repository.tours.collectAsState()
  val folders by repository.mediaFolders.collectAsState()
  val items by repository.mediaItems.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val storageConfig by repository.storageConfig.collectAsState()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val isGroupAdmin = GroupPermissions.isGroupAdmin(currentUser, activeGroup)
  var selectedTourId by remember(initialTourId) { mutableStateOf(initialTourId) }
  val selectedTour = remember(tours, selectedTourId) {
    tours.firstOrNull { it.id == selectedTourId } ?: tours.firstOrNull()
  }
  val tourFolders = remember(folders, selectedTour?.id) {
    folders.filter { selectedTour == null || it.tourId == selectedTour.id }
  }

  var selectedFolderId by remember(selectedTour?.id) { mutableStateOf<String?>(null) }
  LaunchedEffect(tourFolders) {
    if (selectedFolderId != null && tourFolders.none { it.id == selectedFolderId }) {
      selectedFolderId = tourFolders.firstOrNull()?.id
    }
  }
  var showUploadDialog by remember { mutableStateOf(false) }
  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var previewMedia by remember { mutableStateOf<MediaItem?>(null) }
  var banner by remember { mutableStateOf<String?>(null) }

  val visibleMedia = items.filter { item ->
    (selectedTour == null || item.tourId == selectedTour.id) &&
      (selectedFolderId == null || item.folderId == selectedFolderId)
  }

  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
    selectedLabelColor = ChampagneGlassTokens.BronzeGold,
    containerColor = ChampagneGlassTokens.CardBgStrong,
    labelColor = ChampagneGlassTokens.MutedSlate,
  )

  Column(modifier = Modifier.fillMaxSize()) {
    Surface(
      color = Color.White.copy(alpha = 0.84f),
      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Tour Media Hub",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = ChampagneGlassTokens.HeadingDark,
            )
            Text(
              "Backend: ${storageConfig.activeProvider.displayName}",
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGlassTokens.BronzeGold,
              fontWeight = FontWeight.SemiBold,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isGroupAdmin && selectedTour != null) {
              OutlinedButton(
                onClick = { showCreateFolderDialog = true },
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              ) {
                Text("+ Folder", color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.SemiBold)
              }
            }
            Button(
              enabled = selectedTour != null,
              onClick = { showUploadDialog = true },
              shape = RoundedCornerShape(999.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = ChampagneGlassTokens.GoldAccent,
                contentColor = ChampagneGlassTokens.HeadingDark,
              ),
            ) {
              Icon(Icons.Default.CloudUpload, null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Upload", fontWeight = FontWeight.Bold)
            }
          }
        }

        // Tour Selector Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(tours, key = { it.id }) { t ->
            val sel = selectedTour?.id == t.id
            FilterChip(
              selected = sel,
              onClick = {
                selectedTourId = t.id
                selectedFolderId = folders.firstOrNull { it.tourId == t.id }?.id
              },
              colors = chipColors,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = sel,
                borderColor = ChampagneGlassTokens.GoldBorder,
                selectedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
              ),
              label = { Text(t.destination, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
          }
        }

        // Member Folder Selector Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          item {
            val sel = selectedFolderId == null
            FilterChip(
              selected = sel,
              onClick = { selectedFolderId = null },
              colors = chipColors,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = sel,
                borderColor = ChampagneGlassTokens.GoldBorder,
                selectedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
              ),
              label = { Text("All Folders (${tourFolders.size})") },
            )
          }
          items(tourFolders, key = { it.id }) { f ->
            val sel = selectedFolderId == f.id
            FilterChip(
              selected = sel,
              onClick = { selectedFolderId = f.id },
              colors = chipColors,
              border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = sel,
                borderColor = ChampagneGlassTokens.GoldBorder,
                selectedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
              ),
              label = { Text("📁 ${f.memberName ?: "Shared"}") },
            )
          }
        }
      }
    }

    banner?.let { msg ->
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = ChampagneGlassTokens.AmberPillBg,
        border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      ) {
        Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.HeadingDark)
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
            title = if (selectedTour == null) "No tours in active group" else "No media in this folder yet",
            subtitle = if (selectedTour == null) "Create a tour first to organize trip media." else "Tap Upload to share photos or videos tagged to a specific tour location.",
            ctaLabel = if (selectedTour != null) "Upload Media" else null,
            onCtaClick = if (selectedTour != null) { { showUploadDialog = true } } else null,
          )
        }
      } else {
        items(visibleMedia, key = { it.id }) { media ->
          RiderHairlineCard(
            onClick = { previewMedia = media },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              MediaThumbnailBanner(
                media = media,
                modifier = Modifier.fillMaxWidth().height(150.dp),
              )
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(media.caption.ifBlank { "Shared by ${media.memberName}" }, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
                Text("📍 ${media.locationLabel} • By ${media.memberName}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
                Text(
                  "Provider: ${media.providerType.displayName} • ${media.remoteUrl.ifBlank { "Synced" }}",
                  style = MaterialTheme.typography.labelSmall,
                  color = ChampagneGlassTokens.MutedSlate,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showCreateFolderDialog && selectedTour != null && isGroupAdmin) {
    var pickedMember by remember { mutableStateOf<TourMember?>(selectedTour.members.firstOrNull()) }
    AlertDialog(
      onDismissRequest = { showCreateFolderDialog = false },
      containerColor = Color.White,
      title = { Text("Admin: Create Member Folder", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Tour: ${selectedTour.title}", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          Text("Select member subfolder (or Shared):", color = ChampagneGlassTokens.MutedSlate, style = MaterialTheme.typography.bodySmall)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
              FilterChip(selected = pickedMember == null, onClick = { pickedMember = null }, colors = chipColors, label = { Text("Shared All") })
            }
            items(selectedTour.members) { m ->
              FilterChip(selected = pickedMember?.id == m.id, onClick = { pickedMember = m }, colors = chipColors, label = { Text(m.name) })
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
              val f = repository.createMediaFolder(selectedTour, pickedMember)
              selectedFolderId = f.id
              banner = "Folder created: ${f.remotePath}"
              showCreateFolderDialog = false
            }
          },
        ) { Text("Create Folder", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  if (showUploadDialog && selectedTour != null) {
    var targetFolder by remember(selectedTour.id) { mutableStateOf(tourFolders.firstOrNull()) }
    var fileName by remember { mutableStateOf("ride_shot_${System.currentTimeMillis() % 1000}.jpg") }
    var localUri by remember { mutableStateOf("") }
    var locationTag by remember(selectedTour.id) { mutableStateOf(selectedTour.destination) }
    var caption by remember { mutableStateOf("") }
    var isVideo by remember { mutableStateOf(false) }
    var isUploading by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        runCatching {
          context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        localUri = uri.toString()
        fileName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { fileName } ?: fileName
        isVideo = fileName.endsWith(".mp4", true) || fileName.endsWith(".mov", true)
      }
    }

    AlertDialog(
      onDismissRequest = { if (!isUploading) showUploadDialog = false },
      containerColor = Color.White,
      title = { Text("Upload Media to Location", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { picker.launch(arrayOf("image/*", "video/*")) },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              if (localUri.isBlank()) "Pick Photo / Video from Device" else "Selected: $fileName",
              color = ChampagneGlassTokens.BronzeGold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedTextField(value = fileName, onValueChange = { fileName = it }, label = { Text("File Name *") }, singleLine = true)
          OutlinedTextField(value = locationTag, onValueChange = { locationTag = it }, label = { Text("Location (Spot / Pass) *") }, singleLine = true)
          OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") })
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = isVideo,
              onCheckedChange = { isVideo = it },
              colors = CheckboxDefaults.colors(checkedColor = ChampagneGlassTokens.GoldAccent),
            )
            Text("Video clip", color = ChampagneGlassTokens.HeadingDark)
          }
          if (tourFolders.isNotEmpty()) {
            Text("Destination Folder:", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.MutedSlate)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(tourFolders) { f ->
                FilterChip(
                  selected = targetFolder?.id == f.id,
                  onClick = { targetFolder = f },
                  colors = chipColors,
                  label = { Text(f.memberName ?: "Shared") },
                )
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          enabled = !isUploading && fileName.isNotBlank() && locationTag.isNotBlank(),
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
          onClick = {
            isUploading = true
            scope.launch {
              val folder = targetFolder ?: repository.createMediaFolder(selectedTour, null)
              val uploaded = repository.uploadMediaItem(selectedTour, folder, fileName.trim(), localUri, locationTag.trim(), caption.trim(), isVideo)
              banner = "Uploaded ${uploaded.fileName} to ${folder.remotePath} (${uploaded.uploadStatus.label})"
              isUploading = false
              showUploadDialog = false
            }
          },
        ) { Text(if (isUploading) "Uploading..." else "Upload Now", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        TextButton(enabled = !isUploading, onClick = { showUploadDialog = false }) {
          Text("Cancel", color = ChampagneGlassTokens.MutedSlate)
        }
      },
    )
  }

  previewMedia?.let { media ->
    AlertDialog(
      onDismissRequest = { previewMedia = null },
      containerColor = Color.White,
      title = { Text(media.fileName, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          MediaThumbnailBanner(
            media = media,
            modifier = Modifier
              .fillMaxWidth()
              .height(190.dp)
              .clip(RoundedCornerShape(14.dp)),
          )
          Text(media.caption.ifBlank { "Shared media item" }, fontWeight = FontWeight.SemiBold, color = ChampagneGlassTokens.HeadingDark)
          Text("Tour: ${media.tourTitle}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.HeadingDark)
          Text("Location: ${media.locationLabel}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
          Text("Uploaded by: ${media.memberName}", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
          Text("Storage: ${media.providerType.displayName} (${media.uploadStatus.label})", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.BronzeGold)
        }
      },
      confirmButton = {
        Button(
          onClick = { previewMedia = null },
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(999.dp),
        ) { Text("Close", fontWeight = FontWeight.Bold) }
      },
    )
  }
}

@Composable
private fun MediaThumbnailBanner(
  media: MediaItem,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = media.localUri, key2 = media.remoteUrl, key3 = media.isVideo) {
    value = if (media.isVideo) {
      null
    } else {
      withContext(Dispatchers.IO) {
        val local = media.localUri.trim()
        val fromUri = if (local.startsWith("content://") || local.startsWith("file://")) {
          runCatching {
            context.contentResolver.openInputStream(Uri.parse(local))?.use { stream ->
              BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
          }.getOrNull()
        } else null
        fromUri ?: media.remoteUrl.trim()
          .takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
          ?.let { fetchBitmapFromUrl(it) }
      }
    }
  }

  Box(
    modifier = modifier
      .background(Brush.linearGradient(listOf(Color(media.accentColorHex), Color(0xFF1E293B))))
      .padding(0.dp),
  ) {
    val bmp = bitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = media.fileName,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.55f)),
            ),
          ),
      )
    } else {
      Icon(
        imageVector = if (media.isVideo) Icons.Default.PlayCircle else Icons.Default.Image,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.45f),
        modifier = Modifier.size(52.dp).align(Alignment.Center),
      )
    }
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BadgeChip(if (media.isVideo) "VIDEO" else "PHOTO", if (media.isVideo) RiderAmber else RiderEmerald, Color.White)
        BadgeChip(media.uploadStatus.label, Color.Black.copy(0.55f), Color.White)
      }
      Text(
        media.fileName,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
