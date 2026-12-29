package com.rider.app.ui.screens.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.domain.ChatModerationEngine
import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.ChatSendResult
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.KeywordModerationAction
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.UserRole
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
  repository: RiderRepository,
) {
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val tours by repository.tours.collectAsState()
  val users by repository.users.collectAsState()
  val allMessages by repository.chatMessages.collectAsState()
  val moderation by repository.chatModeration.collectAsState()
  val scope = rememberCoroutineScope()

  val group = activeGroup
  val groupId = group?.id ?: "grp_kolkata"
  val isGroupAdmin = GroupPermissions.canManageGroupContent(currentUser, group) || currentUser?.role == UserRole.ADMIN
  val isMemberBlocked = currentUser?.id in moderation.blockedUserIds

  var selectedRoomId by remember { mutableStateOf("club_lounge") }
  var composerText by remember { mutableStateOf("") }
  var taggedUsers by remember { mutableStateOf<List<RiderUser>>(emptyList()) }
  var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
  var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var showModerationSheet by remember { mutableStateOf(false) }

  // Clear composer & reply state whenever active group changes (prevent cross-group leaks)
  LaunchedEffect(groupId) {
    selectedRoomId = "club_lounge"
    composerText = ""
    taggedUsers = emptyList()
    replyTarget = null
    editingMessage = null
    errorMsg = null
  }

  val rooms = remember(tours) {
    listOf("club_lounge" to "Club Lounge") + tours.take(5).map { "tour_${it.id}" to it.destination }
  }
  val selectedRoomTitle = rooms.firstOrNull { it.first == selectedRoomId }?.second ?: "Club Lounge"

  val roomMessages = remember(allMessages, groupId, selectedRoomId) {
    ChatModerationEngine.filterMessagesForGroupAndRoom(allMessages, groupId, selectedRoomId)
  }
  val pinnedMessage = remember(roomMessages) { roomMessages.lastOrNull { it.isPinned } }

  val mentionQuery = remember(composerText) {
    val idx = composerText.lastIndexOf('@')
    if (idx >= 0 && !composerText.substring(idx).contains(' ')) composerText.substring(idx + 1) else null
  }
  val mentionSuggestions = remember(mentionQuery, users) {
    if (mentionQuery == null) emptyList()
    else users.filter { it.name.contains(mentionQuery, ignoreCase = true) }.take(4)
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Channel Strip + Admin Moderation Shield Button
    Surface(color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "${group?.name ?: "Rider Club"} • $selectedRoomTitle",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              if (!moderation.chatEnabled) "Chat paused by Admin"
              else "${roomMessages.size} message(s) • ${moderation.blockedKeywords.size} keyword rule(s)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (isGroupAdmin) {
            FilterChip(
              selected = showModerationSheet,
              onClick = { showModerationSheet = true },
              leadingIcon = { Icon(Icons.Default.Shield, null, modifier = Modifier.size(16.dp)) },
              label = { Text("Moderate") },
            )
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(rooms, key = { it.first }) { (id, label) ->
            FilterChip(
              selected = selectedRoomId == id,
              onClick = { selectedRoomId = id; replyTarget = null; editingMessage = null },
              label = { Text(label) },
            )
          }
        }
      }
    }
    RiderDivider()

    // Pinned Announcement Banner
    pinnedMessage?.let { pinned ->
      Surface(
        color = PrimaryIndigo.copy(alpha = 0.09f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = RiderSpacing.md, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.PushPin, null, tint = PrimaryIndigo, modifier = Modifier.size(15.dp))
          Text(
            text = "${pinned.senderName}: ${pinned.text}",
            style = MaterialTheme.typography.bodySmall,
            color = PrimaryIndigo,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
      }
      RiderDivider()
    }

    // Message Feed
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(RiderSpacing.md),
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
    ) {
      if (roomMessages.isEmpty()) {
        item {
          RiderEmptyState(
            icon = Icons.Default.Forum,
            title = "No messages in $selectedRoomTitle",
            subtitle = "Start the conversation with your riding group or @tag a member.",
          )
        }
      } else {
        items(roomMessages, key = { it.id }) { msg ->
          val isMine = msg.senderId == currentUser?.id
          ChatMessageBubble(
            msg = msg,
            isMine = isMine,
            isGroupAdmin = isGroupAdmin,
            isSenderBlocked = msg.senderId in moderation.blockedUserIds,
            onReply = { replyTarget = msg; editingMessage = null },
            onEdit = {
              editingMessage = msg
              composerText = msg.text
              replyTarget = null
            },
            onDelete = { scope.launch { repository.deleteChatMessage(msg.id) } },
            onTogglePin = { scope.launch { repository.togglePinChatMessage(msg.id) } },
            onToggleBlockSender = { scope.launch { repository.toggleBlockedChatUser(msg.senderId) } },
          )
        }
      }
    }

    // Bottom Composer Area
    RiderDivider()
    Surface(color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        errorMsg?.let { RiderInlineError(it) }

        if (isMemberBlocked) {
          Surface(
            shape = RoundedCornerShape(RiderRadii.sm),
            color = RiderCrimson.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              "You are currently blocked from sending chat messages by a Group Admin.",
              style = MaterialTheme.typography.bodySmall,
              color = RiderCrimson,
              modifier = Modifier.padding(RiderSpacing.sm),
            )
          }
        } else {
          replyTarget?.let { r ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(PrimaryIndigo.copy(alpha = 0.08f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Replying to ${r.senderName}: ${r.text}",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(20.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(14.dp))
              }
            }
          }

          editingMessage?.let {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(RiderAmber.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Editing your message", style = MaterialTheme.typography.labelSmall, color = RiderAmber, fontWeight = FontWeight.Bold)
              IconButton(
                onClick = { editingMessage = null; composerText = "" },
                modifier = Modifier.size(20.dp),
              ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel edit", modifier = Modifier.size(14.dp))
              }
            }
          }

          if (mentionSuggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(mentionSuggestions) { m ->
                AssistChip(
                  onClick = {
                    val atIdx = composerText.lastIndexOf('@')
                    if (atIdx >= 0) {
                      composerText = composerText.substring(0, atIdx) + "@${m.name} "
                      taggedUsers = (taggedUsers + m).distinctBy { it.id }
                    }
                  },
                  label = { Text("@${m.name}") },
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
          ) {
            OutlinedTextField(
              value = composerText,
              onValueChange = { composerText = it; errorMsg = null },
              placeholder = { Text("Message $selectedRoomTitle or @tag...") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                val curEdit = editingMessage
                if (curEdit != null) {
                  scope.launch {
                    repository.editOwnChatMessage(curEdit.id, composerText)
                      .onSuccess {
                        editingMessage = null
                        composerText = ""
                        errorMsg = null
                      }
                      .onFailure { errorMsg = it.message }
                  }
                } else {
                  scope.launch {
                    when (val res = repository.sendChatMessage(selectedRoomId, selectedRoomTitle, composerText, taggedUsers, replyTarget)) {
                      is ChatSendResult.Sent -> {
                        composerText = ""
                        taggedUsers = emptyList()
                        replyTarget = null
                        errorMsg = null
                      }
                      is ChatSendResult.Rejected -> errorMsg = res.reason
                    }
                  }
                }
              },
            ) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
          }
        }
      }
    }
  }

  // ADMIN CHAT MODERATION SHEET
  if (showModerationSheet && isGroupAdmin) {
    var keywordInput by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = { showModerationSheet = false }) {
      LazyColumn(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.lg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
      ) {
        item {
          Text("Admin Chat Moderation", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text("Control chat availability, blocked members & keyword rules.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
          RiderHairlineCard {
            Row(
              modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Enable Group Chat", fontWeight = FontWeight.Bold)
                Text("Pause sends for non-admins when needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Switch(
                checked = moderation.chatEnabled,
                onCheckedChange = { enabled ->
                  scope.launch { repository.updateChatModeration(moderation.copy(chatEnabled = enabled)) }
                },
              )
            }
          }
        }

        item {
          Text("Blocked Keyword Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeywordModerationAction.entries.forEach { action ->
              FilterChip(
                selected = moderation.keywordAction == action,
                onClick = { scope.launch { repository.updateChatModeration(moderation.copy(keywordAction = action)) } },
                label = { Text(action.label) },
              )
            }
          }
        }

        item {
          Text("Blocked Keywords (${moderation.blockedKeywords.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(4.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = keywordInput,
              onValueChange = { keywordInput = it },
              placeholder = { Text("Add blocked word...") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                if (keywordInput.isNotBlank()) {
                  scope.launch { repository.addBlockedChatKeyword(keywordInput); keywordInput = "" }
                }
              },
            ) { Icon(Icons.Default.Add, contentDescription = "Add keyword") }
          }
          Spacer(Modifier.height(6.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            moderation.blockedKeywords.forEach { kw ->
              InputChip(
                selected = false,
                onClick = { scope.launch { repository.removeBlockedChatKeyword(kw) } },
                label = { Text(kw) },
                trailingIcon = { Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp)) },
              )
            }
          }
        }

        item {
          Text("Blocked Users (${moderation.blockedUserIds.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          Spacer(Modifier.height(4.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            users.filter { it.id != currentUser?.id }.forEach { member ->
              val isBlocked = member.id in moderation.blockedUserIds
              FilterChip(
                selected = isBlocked,
                onClick = { scope.launch { repository.toggleBlockedChatUser(member.id) } },
                leadingIcon = if (isBlocked) { { Icon(Icons.Default.Block, null, Modifier.size(15.dp), tint = RiderCrimson) } } else null,
                label = { Text(if (isBlocked) "${member.name} (Blocked)" else member.name) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ChatMessageBubble(
  msg: ChatMessage,
  isMine: Boolean,
  isGroupAdmin: Boolean,
  isSenderBlocked: Boolean,
  onReply: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleBlockSender: () -> Unit,
) {
  val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH) }
  var showActions by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = if (isMine) PrimaryIndigo.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
      border = BorderStroke(
        1.dp,
        when {
          msg.isFlagged -> RiderAmber
          isMine -> PrimaryIndigo.copy(alpha = 0.35f)
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      ),
      modifier = Modifier
        .widthIn(max = 310.dp)
        .clickable { showActions = !showActions },
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(PrimaryIndigo.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
          ) {
            Text(msg.senderName.take(1).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryIndigo)
          }
          Text(msg.senderName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          if (msg.senderRole != UserRole.MEMBER) {
            BadgeChip(msg.senderRole.name, PrimaryIndigo.copy(alpha = 0.14f), PrimaryIndigo)
          }
          if (msg.isPinned) {
            Icon(Icons.Default.PushPin, null, tint = PrimaryIndigo, modifier = Modifier.size(13.dp))
          }
        }

        msg.replyToPreview?.let { preview ->
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(preview, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        Text(msg.text, style = MaterialTheme.typography.bodyMedium)

        if (msg.mentionedUserNames.isNotEmpty()) {
          Text(
            "Tagged: ${msg.mentionedUserNames.joinToString(", ") { "@$it" }}",
            fontSize = 10.5.sp,
            color = PrimaryIndigo,
            fontWeight = FontWeight.SemiBold,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (msg.isFlagged) {
            Text("Flagged • ", fontSize = 10.sp, color = RiderAmber, fontWeight = FontWeight.Bold)
          }
          if (msg.editedAtEpochMs != null) {
            Text("edited • ", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text(
            timeFmt.format(Date(msg.createdAtEpochMs)),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (showActions) {
          RiderDivider()
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { onReply(); showActions = false }, contentPadding = PaddingValues(horizontal = 6.dp)) {
              Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(3.dp))
              Text("Reply", fontSize = 11.sp)
            }
            if (isMine) {
              TextButton(onClick = { onEdit(); showActions = false }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Edit", fontSize = 11.sp)
              }
            }
            if (isMine || isGroupAdmin) {
              TextButton(onClick = { onDelete(); showActions = false }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Icon(Icons.Default.DeleteOutline, null, tint = RiderCrimson, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Delete", fontSize = 11.sp, color = RiderCrimson)
              }
            }
            if (isGroupAdmin) {
              TextButton(onClick = { onTogglePin(); showActions = false }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text(if (msg.isPinned) "Unpin" else "Pin", fontSize = 11.sp)
              }
              if (!isMine) {
                TextButton(onClick = { onToggleBlockSender(); showActions = false }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                  Text(if (isSenderBlocked) "Unblock" else "Block", fontSize = 11.sp, color = RiderCrimson)
                }
              }
            }
          }
        }
      }
    }
  }
}
