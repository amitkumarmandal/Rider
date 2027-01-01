package com.rider.app.ui.screens.chat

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.domain.ChatModerationEngine
import com.rider.app.core.model.ChatMessage
import com.rider.app.core.model.ChatMessageType
import com.rider.app.core.model.ChatPollPayload
import com.rider.app.core.model.ChatPollRules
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
import com.rider.app.ui.theme.ChampagneGlassTokens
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
  val isGroupAdmin = GroupPermissions.isGroupAdmin(currentUser, group)
  val isMemberBlocked = currentUser?.id in moderation.blockedUserIds

  var selectedRoomId by remember { mutableStateOf("club_lounge") }
  var composerText by remember { mutableStateOf("") }
  var taggedUsers by remember { mutableStateOf<List<RiderUser>>(emptyList()) }
  var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
  var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var showModerationSheet by remember { mutableStateOf(false) }
  var showCreatePollSheet by remember { mutableStateOf(false) }
  var viewVotesMsgId by remember { mutableStateOf<String?>(null) }
  var votingLockMsgId by remember { mutableStateOf<String?>(null) }
  var savedDraftBeforeEdit by remember { mutableStateOf("") }
  val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH) }

  // Clear composer & reply state whenever active group changes (prevent cross-group leaks)
  LaunchedEffect(groupId) {
    selectedRoomId = "club_lounge"
    composerText = ""
    taggedUsers = emptyList()
    replyTarget = null
    editingMessage = null
    savedDraftBeforeEdit = ""
    viewVotesMsgId = null
    errorMsg = null
  }

  val rooms = remember(tours) {
    listOf("club_lounge" to "Club Lounge") + tours.distinctBy { it.id }.map { "tour_${it.id}" to it.destination }
  }
  val selectedRoomTitle = rooms.firstOrNull { it.first == selectedRoomId }?.second ?: "Club Lounge"

  val roomMessages = remember(allMessages, groupId, selectedRoomId) {
    ChatModerationEngine.filterMessagesForGroupAndRoom(allMessages, groupId, selectedRoomId)
  }
  val pinnedMessage = remember(roomMessages) { roomMessages.lastOrNull { it.isPinned } }

  val groupMemberIds = remember(group) {
    group?.let { (it.memberIds + it.allAdminIds()).toSet() }.orEmpty()
  }
  val groupUsers = remember(users, groupMemberIds, group) {
    if (group == null) users else users.filter { it.id in groupMemberIds || it.isSuperAdmin }
  }

  val mentionQuery = remember(composerText) {
    val idx = composerText.lastIndexOf('@')
    if (idx >= 0 && !composerText.substring(idx).contains(' ')) composerText.substring(idx + 1) else null
  }
  val mentionSuggestions = remember(mentionQuery, groupUsers) {
    if (mentionQuery == null) emptyList()
    else groupUsers.filter { it.name.contains(mentionQuery, ignoreCase = true) }.take(4)
  }

  val listState = rememberLazyListState()
  LaunchedEffect(roomMessages.size, selectedRoomId) {
    if (roomMessages.isNotEmpty()) {
      listState.animateScrollToItem(roomMessages.lastIndex)
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Compact Edge-to-Edge Frosted Room Sub-Header
    Surface(
      color = Color.White.copy(alpha = 0.78f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${group?.name ?: "Rider Club"} • $selectedRoomTitle",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (!moderation.chatEnabled) {
                  "Chat paused by Admin"
                } else {
                  "${roomMessages.size} message(s) • ${moderation.blockedKeywords.size} keyword rule(s)"
                },
                fontSize = 12.sp,
                color = ChampagneGlassTokens.MutedSlate,
              )
            }
            Spacer(Modifier.width(8.dp))
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFFF5D49B).copy(alpha = 0.50f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              ) {
                Text(
                  text = selectedRoomTitle,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = ChampagneGlassTokens.BronzeGold,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
              }
              if (isGroupAdmin) {
                Surface(
                  shape = CircleShape,
                  color = if (showModerationSheet) Color(0xFFF5D49B).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.85f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { showModerationSheet = true },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      Icons.Default.Shield,
                      contentDescription = "Moderate Chat",
                      tint = ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.size(15.dp),
                    )
                  }
                }
              }
            }
          }

          if (rooms.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(rooms, key = { it.first }) { (id, label) ->
                val selected = selectedRoomId == id
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = if (selected) Color(0xFFF5D49B).copy(alpha = 0.50f) else Color.White.copy(alpha = 0.72f),
                  border = BorderStroke(
                    1.dp,
                    if (selected) ChampagneGlassTokens.GoldAccent.copy(alpha = 0.65f) else ChampagneGlassTokens.GoldBorder,
                  ),
                  modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Tab) {
                      selectedRoomId = id
                      replyTarget = null
                      editingMessage = null
                    },
                ) {
                  Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                  )
                }
              }
            }
          }
        }
        HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
      }
    }

    // Pinned Announcement Banner
    pinnedMessage?.let { pinned ->
      Surface(
        color = ChampagneGlassTokens.AmberPillBg,
        border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.PushPin, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(15.dp))
          Text(
            text = "${pinned.senderName}: ${pinned.text}",
            style = MaterialTheme.typography.bodySmall,
            color = ChampagneGlassTokens.BronzeGold,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Message Feed
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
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
            currentUserId = currentUser?.id.orEmpty(),
            isMine = isMine,
            timeFmt = timeFmt,
            isGroupAdmin = isGroupAdmin,
            isSenderBlocked = msg.senderId in moderation.blockedUserIds,
            isViewerBlocked = isMemberBlocked,
            isVoteBusy = votingLockMsgId == msg.id,
            onVoteOption = { optionId ->
              if (votingLockMsgId == null && !isMemberBlocked) {
                votingLockMsgId = msg.id
                scope.launch {
                  repository.voteOnChatPoll(msg.id, optionId)
                    .onFailure { err -> errorMsg = err.message ?: "Unable to record vote." }
                  votingLockMsgId = null
                }
              }
            },
            onViewVotes = { viewVotesMsgId = msg.id },
            onClosePoll = {
              scope.launch {
                repository.closeChatPoll(msg.id)
                  .onFailure { err -> errorMsg = err.message ?: "Unable to close poll." }
              }
            },
            onReply = {
              replyTarget = msg
              if (editingMessage != null) {
                editingMessage = null
                composerText = savedDraftBeforeEdit
                savedDraftBeforeEdit = ""
              }
            },
            onEdit = {
              if (editingMessage == null) savedDraftBeforeEdit = composerText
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

    // Bottom Translucent Composer Dock
    Surface(
      color = Color.White.copy(alpha = 0.82f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 0.5.dp, color = ChampagneGlassTokens.GoldBorder)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
        errorMsg?.let { RiderInlineError(it) }

        if (isMemberBlocked) {
          Surface(
            shape = RoundedCornerShape(RiderRadii.sm),
            color = ChampagneGlassTokens.DangerBg,
            border = BorderStroke(1.dp, ChampagneGlassTokens.DangerBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              "You are currently blocked from sending chat messages by a Group Admin.",
              style = MaterialTheme.typography.bodySmall,
              color = ChampagneGlassTokens.DangerText,
              modifier = Modifier.padding(RiderSpacing.sm),
            )
          }
        } else {
          replyTarget?.let { r ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFFF5D49B).copy(alpha = 0.30f))
                .border(1.dp, ChampagneGlassTokens.GoldBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Replying to ${r.senderName}: ${r.text}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              IconButton(onClick = { replyTarget = null }, modifier = Modifier.size(20.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cancel reply", modifier = Modifier.size(14.dp), tint = ChampagneGlassTokens.MutedSlate)
              }
            }
          }

          editingMessage?.let {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ChampagneGlassTokens.AmberPillBg)
                .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("Editing your message", style = MaterialTheme.typography.labelSmall, color = ChampagneGlassTokens.BronzeGold, fontWeight = FontWeight.Bold)
              IconButton(
                onClick = {
                  editingMessage = null
                  composerText = savedDraftBeforeEdit
                  savedDraftBeforeEdit = ""
                },
                modifier = Modifier.size(20.dp),
              ) {
                Icon(Icons.Default.Close, contentDescription = "Cancel edit", modifier = Modifier.size(14.dp), tint = ChampagneGlassTokens.BronzeGold)
              }
            }
          }

          if (mentionSuggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(mentionSuggestions) { m ->
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Color.White.copy(alpha = 0.85f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                      val atIdx = composerText.lastIndexOf('@')
                      if (atIdx >= 0) {
                        composerText = composerText.substring(0, atIdx) + "@${m.name} "
                        taggedUsers = (taggedUsers + m).distinctBy { it.id }
                      }
                    },
                ) {
                  Text(
                    "@${m.name}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ChampagneGlassTokens.BronzeGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            val pollEnabled = editingMessage == null && !isMemberBlocked && (moderation.chatEnabled || isGroupAdmin)
            Surface(
              shape = CircleShape,
              color = Color.White.copy(alpha = if (pollEnabled) 0.92f else 0.45f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              shadowElevation = if (pollEnabled) 4.dp else 0.dp,
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(enabled = pollEnabled, role = Role.Button) { showCreatePollSheet = true },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  Icons.Default.Poll,
                  contentDescription = "Create Poll",
                  tint = if (pollEnabled) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate.copy(alpha = 0.5f),
                  modifier = Modifier.size(20.dp),
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.White.copy(alpha = 0.88f),
              border = BorderStroke(
                1.dp,
                if (composerText.isNotEmpty()) ChampagneGlassTokens.GoldBorderStrong else Color(0xFFD4AF6E).copy(alpha = 0.35f),
              ),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp, max = 120.dp),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (composerText.isEmpty()) {
                  Text(
                    text = "Message $selectedRoomTitle or @tag...",
                    color = Color(0xFF94A3B8),
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                BasicTextField(
                  value = composerText,
                  onValueChange = { next ->
                    composerText = next
                    taggedUsers = taggedUsers.filter { "@${it.name}" in next }
                    errorMsg = null
                  },
                  maxLines = 4,
                  textStyle = TextStyle(
                    color = Color(0xFF0F172A),
                    fontSize = 14.5.sp,
                  ),
                  cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                  modifier = Modifier.fillMaxWidth(),
                )
              }
            }

            val sendInteraction = remember { MutableInteractionSource() }
            val sendPressed by sendInteraction.collectIsPressedAsState()
            val sendScale by animateFloatAsState(
              targetValue = if (sendPressed) 0.94f else 1f,
              animationSpec = tween(120),
              label = "sendBtnScale",
            )
            val canSend = composerText.isNotBlank()
            Box(
              modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                  scaleX = sendScale
                  scaleY = sendScale
                  alpha = if (canSend) 1f else 0.72f
                }
                .shadow(
                  elevation = if (canSend) 6.dp else 2.dp,
                  shape = CircleShape,
                  ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.4f),
                  spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.4f),
                )
                .clip(CircleShape)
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
                  CircleShape,
                )
                .clickable(
                  interactionSource = sendInteraction,
                  indication = null,
                  role = Role.Button,
                ) {
                  val curEdit = editingMessage
                  if (curEdit != null) {
                    scope.launch {
                      repository.editOwnChatMessage(curEdit.id, composerText)
                        .onSuccess {
                          editingMessage = null
                          composerText = savedDraftBeforeEdit
                          savedDraftBeforeEdit = ""
                          errorMsg = null
                        }
                        .onFailure { errorMsg = it.message }
                    }
                  } else {
                    val activeTagged = taggedUsers.filter { "@${it.name}" in composerText }
                    scope.launch {
                      when (val res = repository.sendChatMessage(selectedRoomId, selectedRoomTitle, composerText, activeTagged, replyTarget)) {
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
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send",
                tint = Color.White,
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
        }
      }
    }
  }

  // CREATE IN-CHAT POLL BOTTOM SHEET
  if (showCreatePollSheet) {
    CreateChatPollBottomSheet(
      onDismiss = { showCreatePollSheet = false },
      onSubmit = { question, options, allowMultiple ->
        when (val res = repository.sendChatPoll(selectedRoomId, selectedRoomTitle, question, options, allowMultiple)) {
          is ChatSendResult.Sent -> {
            showCreatePollSheet = false
            errorMsg = null
            null
          }
          is ChatSendResult.Rejected -> res.reason
        }
      },
    )
  }

  // VIEW POLL VOTES BOTTOM SHEET (reactive to live vote updates)
  val liveVotesPoll = viewVotesMsgId?.let { id -> roomMessages.firstOrNull { it.id == id }?.pollPayload }
  liveVotesPoll?.let { poll ->
    val userNamesById = remember(users) { users.associate { it.id to it.name } }
    ModalBottomSheet(
      onDismissRequest = { viewVotesMsgId = null },
      containerColor = ChampagneGlassTokens.BgTop,
      scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = RiderSpacing.lg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        item {
          Text(
            "Poll Votes",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = ChampagneGlassTokens.HeadingDark,
          )
          Text(
            poll.question,
            style = MaterialTheme.typography.bodyMedium,
            color = ChampagneGlassTokens.MutedSlate,
          )
        }
        items(poll.options, key = { it.id }) { opt ->
          RiderHairlineCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  opt.text,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = ChampagneGlassTokens.HeadingDark,
                  modifier = Modifier.weight(1f),
                )
                BadgeChip("${opt.voterIds.size} vote(s)", ChampagneGlassTokens.AmberPillBg, ChampagneGlassTokens.BronzeGold)
              }
              if (opt.voterIds.isEmpty()) {
                Text("No votes yet", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
              } else {
                Text(
                  opt.voterIds.joinToString(", ") { uid -> userNamesById[uid] ?: "Rider" },
                  style = MaterialTheme.typography.bodySmall,
                  color = ChampagneGlassTokens.HeadingDark,
                )
              }
            }
          }
        }
      }
    }
  }

  // ADMIN CHAT MODERATION SHEET
  if (showModerationSheet && isGroupAdmin) {
    var keywordInput by remember { mutableStateOf("") }
    ModalBottomSheet(
      onDismissRequest = { showModerationSheet = false },
      containerColor = ChampagneGlassTokens.BgTop,
      scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
    ) {
      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = RiderSpacing.lg),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
      ) {
        item {
          Text(
            "Admin Chat Moderation",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = ChampagneGlassTokens.HeadingDark,
          )
          Text(
            "Control chat availability, blocked members & keyword rules.",
            style = MaterialTheme.typography.bodySmall,
            color = ChampagneGlassTokens.MutedSlate,
          )
        }

        item {
          RiderHairlineCard {
            Row(
              modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Enable Group Chat", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Text("Pause sends for non-admins when needed", style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.MutedSlate)
              }
              Switch(
                checked = moderation.chatEnabled,
                onCheckedChange = { enabled ->
                  scope.launch { repository.updateChatModeration(moderation.copy(chatEnabled = enabled)) }
                },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = Color.White,
                  checkedTrackColor = ChampagneGlassTokens.GoldAccent,
                  uncheckedThumbColor = Color.White,
                  uncheckedTrackColor = Color(0xFFCBD5E1),
                ),
              )
            }
          }
        }

        item {
          Text("Blocked Keyword Action", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            KeywordModerationAction.entries.forEach { action ->
              val selected = moderation.keywordAction == action
              FilterChip(
                selected = selected,
                onClick = { scope.launch { repository.updateChatModeration(moderation.copy(keywordAction = action)) } },
                label = { Text(action.label) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ChampagneGlassTokens.AmberPillBg,
                  selectedLabelColor = ChampagneGlassTokens.BronzeGold,
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.MutedSlate,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = selected,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
                ),
              )
            }
          }
        }

        item {
          Text("Blocked Keywords (${moderation.blockedKeywords.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          Spacer(Modifier.height(4.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = keywordInput,
              onValueChange = { keywordInput = it },
              placeholder = { Text("Add blocked word...") },
              singleLine = true,
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ChampagneGlassTokens.GoldAccent,
                unfocusedBorderColor = ChampagneGlassTokens.GoldBorderStrong,
                focusedContainerColor = ChampagneGlassTokens.CardBgStrong,
                unfocusedContainerColor = ChampagneGlassTokens.CardBgStrong,
                focusedTextColor = ChampagneGlassTokens.HeadingDark,
                unfocusedTextColor = ChampagneGlassTokens.HeadingDark,
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                if (keywordInput.isNotBlank()) {
                  scope.launch { repository.addBlockedChatKeyword(keywordInput); keywordInput = "" }
                }
              },
              colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = ChampagneGlassTokens.GoldAccent,
                contentColor = ChampagneGlassTokens.HeadingDark,
              ),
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
                colors = InputChipDefaults.inputChipColors(
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.HeadingDark,
                  trailingIconColor = ChampagneGlassTokens.BronzeGold,
                ),
                border = InputChipDefaults.inputChipBorder(
                  enabled = true,
                  selected = false,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                ),
              )
            }
          }
        }

        item {
          Text("Blocked Users (${moderation.blockedUserIds.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
          Spacer(Modifier.height(4.dp))
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            groupUsers.filter { it.id != currentUser?.id }.forEach { member ->
              val isBlocked = member.id in moderation.blockedUserIds
              FilterChip(
                selected = isBlocked,
                onClick = { scope.launch { repository.toggleBlockedChatUser(member.id) } },
                leadingIcon = if (isBlocked) { { Icon(Icons.Default.Block, null, Modifier.size(15.dp), tint = RiderCrimson) } } else null,
                label = { Text(if (isBlocked) "${member.name} (Blocked)" else member.name) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ChampagneGlassTokens.DangerBg,
                  selectedLabelColor = ChampagneGlassTokens.DangerText,
                  containerColor = ChampagneGlassTokens.CardBgStrong,
                  labelColor = ChampagneGlassTokens.HeadingDark,
                ),
                border = FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = isBlocked,
                  borderColor = ChampagneGlassTokens.GoldBorder,
                  selectedBorderColor = ChampagneGlassTokens.DangerBorder,
                ),
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatMessageBubble(
  msg: ChatMessage,
  currentUserId: String,
  isMine: Boolean,
  timeFmt: SimpleDateFormat,
  isGroupAdmin: Boolean,
  isSenderBlocked: Boolean,
  isViewerBlocked: Boolean,
  isVoteBusy: Boolean,
  onVoteOption: (String) -> Unit,
  onViewVotes: (ChatPollPayload) -> Unit,
  onClosePoll: () -> Unit,
  onReply: () -> Unit,
  onEdit: () -> Unit,
  onDelete: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleBlockSender: () -> Unit,
) {
  var showActions by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
  ) {
    val bubbleShape = RoundedCornerShape(18.dp)
    val bubbleBg = if (isMine) Color(0xFFF5E0B9).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.85f)
    val bubbleBorder = when {
      msg.isFlagged -> RiderAmber
      isMine -> Color(0xFFD4AF6E).copy(alpha = 0.55f)
      else -> Color(0xFFD4AF6E).copy(alpha = 0.30f)
    }
    Box(
      modifier = Modifier
        .widthIn(max = 310.dp)
        .shadow(
          elevation = 4.dp,
          shape = bubbleShape,
          ambientColor = ChampagneGlassTokens.ShadowAmbient,
          spotColor = ChampagneGlassTokens.ShadowAmbient,
        )
        .clip(bubbleShape)
        .background(bubbleBg)
        .border(1.dp, bubbleBorder, bubbleShape)
        .clickable { showActions = !showActions },
    ) {
      Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(24.dp)
              .clip(CircleShape)
              .background(if (isMine) Color(0xFFF5D49B).copy(alpha = 0.55f) else Color(0xFFF5D49B).copy(alpha = 0.35f))
              .border(
                1.dp,
                if (isMine) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
                CircleShape,
              ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = msg.senderName.take(1).uppercase(),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = if (isMine) Color(0xFF855F26) else ChampagneGlassTokens.BronzeGold,
            )
          }
          Text(
            text = msg.senderName,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
          )
          if (msg.senderRole != UserRole.MEMBER) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color(0xFFF5D49B).copy(alpha = 0.45f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            ) {
              Text(
                text = msg.senderRole.name,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                color = ChampagneGlassTokens.BronzeGold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
          if (msg.isPinned) {
            Icon(Icons.Default.PushPin, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(13.dp))
          }
        }

        msg.replyToPreview?.let { preview ->
          val quoteShape = RoundedCornerShape(10.dp)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(IntrinsicSize.Min)
              .clip(quoteShape)
              .background(Color.White.copy(alpha = 0.75f))
              .border(1.dp, Color(0xFFD4AF6E).copy(alpha = 0.28f), quoteShape),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .width(3.5.dp)
                .fillMaxHeight()
                .background(ChampagneGlassTokens.BronzeGold),
            )
            Text(
              text = preview,
              fontSize = 12.sp,
              color = Color(0xFF334155),
              modifier = Modifier.padding(10.dp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        val poll = msg.pollPayload
        if (msg.type == ChatMessageType.POLL && poll != null) {
          ChatPollMessageContent(
            poll = poll,
            currentUserId = currentUserId,
            canClose = !poll.isClosed && (poll.createdBy == currentUserId || isGroupAdmin),
            isVoteDisabled = isVoteBusy || isViewerBlocked,
            onVoteOption = onVoteOption,
            onViewVotes = { onViewVotes(poll) },
            onClosePoll = onClosePoll,
          )
        } else {
          Text(
            text = msg.text,
            fontSize = 15.sp,
            color = Color(0xFF1E293B),
          )
        }

        if (msg.mentionedUserNames.isNotEmpty()) {
          Text(
            "Tagged: ${msg.mentionedUserNames.joinToString(", ") { "@$it" }}",
            fontSize = 10.5.sp,
            color = ChampagneGlassTokens.BronzeGold,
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
            Text("edited • ", fontSize = 10.sp, color = if (isMine) Color(0xFF855F26) else Color(0xFF94A3B8))
          }
          Text(
            timeFmt.format(Date(msg.createdAtEpochMs)),
            fontSize = 11.sp,
            color = if (isMine) Color(0xFF855F26) else Color(0xFF94A3B8),
          )
        }

        if (showActions) {
          RiderDivider()
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            TextButton(
              onClick = { onReply(); showActions = false },
              contentPadding = PaddingValues(horizontal = 6.dp),
              colors = ButtonDefaults.textButtonColors(contentColor = ChampagneGlassTokens.BronzeGold),
            ) {
              Icon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(14.dp))
              Spacer(Modifier.width(3.dp))
              Text("Reply", fontSize = 11.sp)
            }
            if (isMine && msg.type != ChatMessageType.POLL) {
              TextButton(
                onClick = { onEdit(); showActions = false },
                contentPadding = PaddingValues(horizontal = 6.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = ChampagneGlassTokens.BronzeGold),
              ) {
                Icon(Icons.Default.Edit, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Edit", fontSize = 11.sp)
              }
            }
            if (isMine || isGroupAdmin) {
              TextButton(
                onClick = { onDelete(); showActions = false },
                contentPadding = PaddingValues(horizontal = 6.dp),
              ) {
                Icon(Icons.Default.DeleteOutline, null, tint = RiderCrimson, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Delete", fontSize = 11.sp, color = RiderCrimson)
              }
            }
            if (isGroupAdmin) {
              TextButton(
                onClick = { onTogglePin(); showActions = false },
                contentPadding = PaddingValues(horizontal = 6.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = ChampagneGlassTokens.BronzeGold),
              ) {
                Text(if (msg.isPinned) "Unpin" else "Pin", fontSize = 11.sp)
              }
              if (!isMine) {
                TextButton(
                  onClick = { onToggleBlockSender(); showActions = false },
                  contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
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

@Composable
private fun ChatPollMessageContent(
  poll: ChatPollPayload,
  currentUserId: String,
  canClose: Boolean,
  isVoteDisabled: Boolean,
  onVoteOption: (String) -> Unit,
  onViewVotes: () -> Unit,
  onClosePoll: () -> Unit,
) {
  val totalVotes = remember(poll) { poll.options.sumOf { it.voterIds.size } }
  val winners = remember(poll) { if (poll.isClosed) ChatPollRules.winningOptionIds(poll) else emptySet() }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (poll.isClosed) Icons.Default.Lock else Icons.Default.Poll,
        contentDescription = null,
        tint = if (poll.isClosed) RiderAmber else ChampagneGlassTokens.BronzeGold,
        modifier = Modifier.size(16.dp),
      )
      BadgeChip(
        label = if (poll.isClosed) "POLL CLOSED" else "POLL",
        containerColor = if (poll.isClosed) RiderAmber.copy(alpha = 0.14f) else ChampagneGlassTokens.AmberPillBg,
        contentColor = if (poll.isClosed) RiderAmber else ChampagneGlassTokens.BronzeGold,
      )
      Text(
        text = when {
          poll.isClosed -> "Final results"
          poll.allowMultipleVotes -> "Select one or more"
          else -> "Select one"
        },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Text(
      text = poll.question,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.Bold,
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      poll.options.forEach { opt ->
        val isSelected = currentUserId in opt.voterIds
        val isWinner = opt.id in winners
        val targetRatio = if (totalVotes > 0) opt.voterIds.size.toFloat() / totalVotes.toFloat() else 0f
        val animatedRatio by animateFloatAsState(
          targetValue = targetRatio,
          animationSpec = tween(durationMillis = 260),
          label = "pollProgress",
        )
        val pct = (targetRatio * 100f).toInt()
        val accent = when {
          isWinner -> Color(0xFF059669)
          isSelected -> ChampagneGlassTokens.BronzeGold
          else -> ChampagneGlassTokens.GoldBorderStrong
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
              width = if (isSelected || isWinner) 1.5.dp else 1.dp,
              color = if (isSelected || isWinner) accent else MaterialTheme.colorScheme.outlineVariant,
              shape = RoundedCornerShape(12.dp),
            )
            .clickable(enabled = !poll.isClosed && !isVoteDisabled) { onVoteOption(opt.id) },
        ) {
          if (animatedRatio > 0f) {
            Box(
              modifier = Modifier
                .fillMaxWidth(animatedRatio)
                .matchParentSize()
                .background(accent.copy(alpha = if (isSelected || isWinner) 0.20f else 0.12f)),
            )
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (isWinner) {
                Icon(Icons.Default.EmojiEvents, contentDescription = "Winner", tint = Color(0xFF059669), modifier = Modifier.size(16.dp))
              } else if (isSelected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Your vote", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
              }
              Text(
                text = opt.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected || isWinner) FontWeight.Bold else FontWeight.Medium,
              )
            }
            Spacer(Modifier.width(8.dp))
            Text(
              text = "${opt.voterIds.size} ($pct%)",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = if (isSelected || isWinner) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "$totalVotes vote${if (totalVotes == 1) "" else "s"}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = onViewVotes, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
          Text("View Votes", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (canClose) {
          TextButton(onClick = onClosePoll, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
            Text("Close Poll", fontSize = 12.sp, color = RiderAmber, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateChatPollBottomSheet(
  onDismiss: () -> Unit,
  onSubmit: suspend (question: String, options: List<String>, allowMultiple: Boolean) -> String?,
) {
  var question by remember { mutableStateOf("") }
  val options = remember { mutableStateListOf("", "") }
  var allowMultiple by remember { mutableStateOf(false) }
  var validationError by remember { mutableStateOf<String?>(null) }
  var isSubmitting by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val cleanQuestion = question.trim()
  val cleanOptions = options.map { it.trim() }
  val hasValidPoll = cleanQuestion.isNotEmpty() &&
    cleanOptions.size >= 2 &&
    cleanOptions.none { it.isBlank() } &&
    cleanOptions.map { it.lowercase() }.distinct().size == cleanOptions.size

  ModalBottomSheet(
    onDismissRequest = { if (!isSubmitting) onDismiss() },
    sheetState = sheetState,
    containerColor = Color.Transparent,
    scrimColor = Color(0xFF0F172A).copy(alpha = 0.30f),
    dragHandle = null,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 680.dp)
        .shadow(
          elevation = 18.dp,
          shape = sheetShape,
          ambientColor = Color(0xFF0F172A).copy(alpha = 0.10f),
          spotColor = Color(0xFF0F172A).copy(alpha = 0.10f),
        )
        .border(1.dp, ChampagneGlassTokens.GoldBorder, sheetShape),
      shape = sheetShape,
      color = Color(0xFFFCFBF8).copy(alpha = 0.94f),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.verticalGradient(
              listOf(
                Color.White.copy(alpha = 0.90f),
                Color(0xFFF7F1E5).copy(alpha = 0.90f),
              ),
            ),
          )
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 10.dp, bottom = 18.dp),
      ) {
        // Top Drag Handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .size(width = 36.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF94A3B8).copy(alpha = 0.45f)),
        )

        Spacer(Modifier.height(16.dp))

        // Header
        Text(
          text = buildAnnotatedString {
            withStyle(SpanStyle(color = Color(0xFF0F172A))) {
              append("Create ")
            }
            withStyle(SpanStyle(color = ChampagneGlassTokens.BronzeGold)) {
              append("Poll in Chat")
            }
          },
          fontSize = 21.sp,
          fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "Ask your group a question and collect live votes directly in this chat.",
          fontSize = 13.sp,
          color = ChampagneGlassTokens.MutedSlate,
        )

        Spacer(Modifier.height(14.dp))

        // Scrollable form body
        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          validationError?.let { RiderInlineError(it) }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color.White.copy(alpha = 0.82f),
              border = BorderStroke(
                1.dp,
                if (question.isNotEmpty()) ChampagneGlassTokens.GoldBorderStrong else Color(0xFFD4AF6E).copy(alpha = 0.45f),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart,
              ) {
                if (question.isEmpty()) {
                  Text(
                    text = "Poll Question *",
                    color = ChampagneGlassTokens.MutedSlate,
                    fontSize = 15.sp,
                  )
                }
                BasicTextField(
                  value = question,
                  onValueChange = { if (it.length <= 160) { question = it; validationError = null } },
                  maxLines = 3,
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
            Text(
              text = "${question.length}/160",
              fontSize = 12.sp,
              color = ChampagneGlassTokens.MutedSlate,
              modifier = Modifier.padding(start = 4.dp),
            )
          }

          Text(
            text = "Options (${options.size}/10)",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
          )

          options.forEachIndexed { idx, value ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = Color.White.copy(alpha = 0.82f),
              border = BorderStroke(
                1.dp,
                if (value.isNotEmpty()) ChampagneGlassTokens.GoldBorderStrong else Color(0xFFD4AF6E).copy(alpha = 0.45f),
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(start = 16.dp, end = if (options.size > 2) 6.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier.weight(1f),
                  contentAlignment = Alignment.CenterStart,
                ) {
                  if (value.isEmpty()) {
                    Text(
                      text = "Option ${idx + 1}",
                      color = ChampagneGlassTokens.MutedSlate,
                      fontSize = 15.sp,
                    )
                  }
                  BasicTextField(
                    value = value,
                    onValueChange = { next ->
                      if (next.length <= 80) {
                        options[idx] = next
                        validationError = null
                      }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                      color = Color(0xFF0F172A),
                      fontSize = 15.sp,
                    ),
                    cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                    modifier = Modifier.fillMaxWidth(),
                  )
                }
                if (options.size > 2) {
                  IconButton(
                    onClick = { options.removeAt(idx); validationError = null },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(
                      Icons.Default.Close,
                      contentDescription = "Remove option",
                      tint = ChampagneGlassTokens.MutedSlate,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }

          if (options.size < 10) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.White.copy(alpha = 0.78f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(999.dp))
                .clickable(enabled = !isSubmitting, role = Role.Button) { options.add("") },
            ) {
              Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  Icons.Default.Add,
                  contentDescription = null,
                  tint = Color(0xFF0F172A),
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "Add Option",
                  fontSize = 14.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color(0xFF0F172A),
                )
              }
            }
          }
        }

        Spacer(Modifier.height(14.dp))

        // Anchored Multiple Answers Toggle Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Allow multiple answers",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
          )
          Switch(
            checked = allowMultiple,
            onCheckedChange = { allowMultiple = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = Color(0xFFF59E0B),
              checkedBorderColor = Color.Transparent,
              uncheckedThumbColor = Color.White,
              uncheckedTrackColor = Color(0xFFCBD5E1),
              uncheckedBorderColor = Color.Transparent,
            ),
          )
        }

        Spacer(Modifier.height(14.dp))

        // Anchored Bottom Action Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color.White.copy(alpha = 0.80f),
            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
            modifier = Modifier
              .weight(1f)
              .height(50.dp)
              .clip(RoundedCornerShape(999.dp))
              .clickable(enabled = !isSubmitting, role = Role.Button) { onDismiss() },
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "Cancel",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color(0xFF334155),
              )
            }
          }

          val sendInteraction = remember { MutableInteractionSource() }
          val sendPressed by sendInteraction.collectIsPressedAsState()
          val sendScale by animateFloatAsState(
            targetValue = if (sendPressed) 0.97f else 1f,
            animationSpec = tween(120),
            label = "sendPollBtnScale",
          )
          val sendShape = RoundedCornerShape(999.dp)
          val canClickSend = hasValidPoll && !isSubmitting
          Box(
            modifier = Modifier
              .weight(1f)
              .height(50.dp)
              .graphicsLayer {
                scaleX = sendScale
                scaleY = sendScale
                alpha = if (canClickSend) 1f else 0.55f
              }
              .shadow(
                elevation = if (canClickSend) 6.dp else 0.dp,
                shape = sendShape,
                ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
              )
              .clip(sendShape)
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
                sendShape,
              )
              .clickable(
                interactionSource = sendInteraction,
                indication = null,
                enabled = !isSubmitting,
                role = Role.Button,
              ) {
                when {
                  cleanQuestion.isBlank() -> validationError = "Please enter a poll question."
                  cleanOptions.any { it.isBlank() } -> validationError = "Please fill in or remove empty options."
                  cleanOptions.map { it.lowercase() }.distinct().size != cleanOptions.size ->
                    validationError = "Poll options must be unique."
                  cleanOptions.size < 2 -> validationError = "At least 2 options are required."
                  else -> {
                    isSubmitting = true
                    validationError = null
                    scope.launch {
                      val err = onSubmit(cleanQuestion, cleanOptions, allowMultiple)
                      if (err != null) {
                        validationError = err
                        isSubmitting = false
                      }
                    }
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
                text = "Send Poll",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
              )
            }
          }
        }
      }
    }
  }
}
