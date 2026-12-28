package com.rider.app.ui.screens.voting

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.model.*
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

@Composable
fun VotingScreen(
  repository: RiderRepository,
  initialShowCreateDialog: Boolean = false,
  onTourCreatedFromPoll: (String) -> Unit,
) {
  val polls by repository.polls.collectAsState()
  val users by repository.users.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()

  var showCreatePoll by remember { mutableStateOf(initialShowCreateDialog) }
  var banner by remember { mutableStateOf<String?>(null) }

  Column(modifier = Modifier.fillMaxSize()) {
    Surface(tonalElevation = 2.dp) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Tour Voting & Polls", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
          Text("Vote tour options, Yes/No, comment & @tag members", style = MaterialTheme.typography.bodySmall)
        }
        if (currentUser?.role == UserRole.ADMIN || currentUser?.role == UserRole.LEADER) {
          FilledTonalButton(onClick = { showCreatePoll = true }) {
            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Create Poll")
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
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      items(polls, key = { it.id }) { poll ->
        PollCard(
          poll = poll,
          users = users,
          currentUser = currentUser,
          onVote = { selectedOpts, resp, note ->
            scope.launch {
              repository.castVote(poll.id, selectedOpts, resp, note)
              banner = "Vote recorded for \"${poll.title}\""
            }
          },
          onAddComment = { text, tagged ->
            scope.launch {
              repository.addPollComment(poll.id, text, tagged)
              if (tagged.isNotEmpty()) {
                banner = "Tagged & notified: ${tagged.joinToString(", ") { it.name }}"
              }
            }
          },
          onConvertToTour = { optionId ->
            scope.launch {
              val created = repository.convertPollToTour(poll.id, optionId)
              if (created != null) {
                onTourCreatedFromPoll(created.id)
              }
            }
          },
        )
      }
    }
  }

  if (showCreatePoll) {
    CreatePollDialog(
      creator = currentUser,
      onDismiss = { showCreatePoll = false },
      onCreate = { newPoll ->
        scope.launch {
          repository.createPoll(newPoll)
          showCreatePoll = false
          banner = "Created poll: ${newPoll.title}"
        }
      },
    )
  }
}

@Composable
private fun PollCard(
  poll: TourPoll,
  users: List<RiderUser>,
  currentUser: RiderUser?,
  onVote: (List<String>, VoteResponse, String) -> Unit,
  onAddComment: (String, List<RiderUser>) -> Unit,
  onConvertToTour: (String) -> Unit,
) {
  val existingVote = poll.votes.firstOrNull { it.userId == currentUser?.id }
  var selectedOptionIds by remember(poll.id, existingVote) {
    mutableStateOf(existingVote?.selectedOptionIds ?: listOfNotNull(poll.options.firstOrNull()?.id))
  }
  var response by remember(poll.id, existingVote) { mutableStateOf(existingVote?.response ?: VoteResponse.YES) }
  var voteNote by remember(poll.id, existingVote) { mutableStateOf(existingVote?.note ?: "") }
  var commentText by remember { mutableStateOf("") }
  var taggedUsers by remember { mutableStateOf<List<RiderUser>>(emptyList()) }

  val mentionQuery = remember(commentText) {
    val idx = commentText.lastIndexOf('@')
    if (idx >= 0 && !commentText.substring(idx).contains(' ')) commentText.substring(idx + 1) else null
  }
  val mentionSuggestions = remember(mentionQuery, users) {
    if (mentionQuery == null) emptyList()
    else users.filter { it.name.contains(mentionQuery, ignoreCase = true) }.take(4)
  }

  ElevatedCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(poll.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text("By ${poll.createdByName} • Deadline ${poll.deadlineIso}", style = MaterialTheme.typography.labelSmall)
        }
        BadgeChip(
          label = if (poll.isClosed) "CLOSED" else "${poll.votes.size} VOTES",
          containerColor = if (poll.isClosed) Color.Gray.copy(alpha = 0.2f) else RiderTeal.copy(alpha = 0.16f),
          contentColor = if (poll.isClosed) Color.DarkGray else RiderTeal,
        )
      }
      Text(poll.description, style = MaterialTheme.typography.bodySmall)

      // Tour Options
      poll.options.forEach { opt ->
        val votesForOpt = poll.votes.count { opt.id in it.selectedOptionIds }
        val pct = if (poll.votes.isEmpty()) 0f else votesForOpt.toFloat() / poll.votes.size
        val isChecked = opt.id in selectedOptionIds

        OutlinedCard(
          onClick = {
            if (!poll.isClosed) {
              selectedOptionIds =
                if (isChecked && selectedOptionIds.size > 1) selectedOptionIds - opt.id
                else (selectedOptionIds + opt.id).distinct()
            }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isChecked, onCheckedChange = null)
                Spacer(Modifier.width(6.dp))
                Column {
                  Text(opt.title, fontWeight = FontWeight.Bold)
                  Text("${opt.origin} → ${opt.destination} • ${opt.durationDays}D • ${opt.distanceKm} km", style = MaterialTheme.typography.bodySmall)
                }
              }
              Text(formatInr(opt.estimatedCostInr), fontWeight = FontWeight.Bold, color = RiderTeal)
            }
            Text("Spots: ${opt.highlightSpots.joinToString(", ")}", style = MaterialTheme.typography.labelSmall)
            Text("Dates: ${opt.proposedDates}", style = MaterialTheme.typography.labelSmall)
            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(6.dp))
            Text("$votesForOpt vote(s) (${(pct * 100).toInt()}%)", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      if (!poll.isClosed) {
        Text("Your Response", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          VoteResponse.entries.forEach { vr ->
            FilterChip(
              selected = response == vr,
              onClick = { response = vr },
              label = { Text(vr.label) },
            )
          }
        }
        OutlinedTextField(
          value = voteNote,
          onValueChange = { voteNote = it },
          label = { Text("Optional vote note") },
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(onClick = { onVote(selectedOptionIds, response, voteNote) }) {
            Text(if (existingVote == null) "Submit Vote" else "Update Vote")
          }
          if (currentUser?.role == UserRole.ADMIN && poll.options.isNotEmpty()) {
            val winnerId = poll.options.maxByOrNull { o -> poll.votes.count { o.id in it.selectedOptionIds } }?.id ?: poll.options.first().id
            OutlinedButton(onClick = { onConvertToTour(winnerId) }) {
              Text("Convert Winner to Tour")
            }
          }
        }
      }

      HorizontalDivider()

      // Comments + Member Tagging
      Text("Discussion & @Member Tags (${poll.comments.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      poll.comments.forEach { c ->
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              Text(c.authorName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
              if (c.mentionedUserNames.isNotEmpty()) {
                BadgeChip("Tagged: ${c.mentionedUserNames.joinToString(", ")}", RiderAmber.copy(alpha = 0.2f), RiderAmber)
              }
            }
            Text(c.text, style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      if (mentionSuggestions.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          mentionSuggestions.forEach { m ->
            AssistChip(
              onClick = {
                val atIdx = commentText.lastIndexOf('@')
                if (atIdx >= 0) {
                  commentText = commentText.substring(0, atIdx) + "@${m.name} "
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = commentText,
          onValueChange = { commentText = it },
          placeholder = { Text("Comment or type @name to tag...") },
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = {
            if (commentText.isNotBlank()) {
              onAddComment(commentText, taggedUsers)
              commentText = ""
              taggedUsers = emptyList()
            }
          },
        ) {
          Icon(Icons.Default.Send, contentDescription = "Post comment", tint = RiderEmerald)
        }
      }
    }
  }
}

@Composable
private fun CreatePollDialog(
  creator: RiderUser?,
  onDismiss: () -> Unit,
  onCreate: (TourPoll) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var voteMode by remember { mutableStateOf(PollVoteMode.TOUR_CHOICE) }

  var opt1Title by remember { mutableStateOf("Coorg Coffee & Mist Ride") }
  var opt1Dest by remember { mutableStateOf("Coorg") }
  var opt1Spots by remember { mutableStateOf("Abbey Falls, Raja's Seat") }
  var opt1Days by remember { mutableStateOf("3") }
  var opt1Km by remember { mutableStateOf("410") }
  var opt1Est by remember { mutableStateOf("7500") }

  var opt2Title by remember { mutableStateOf("Munnar Tea Valley Tour") }
  var opt2Dest by remember { mutableStateOf("Munnar") }
  var opt2Spots by remember { mutableStateOf("Top Station, Mattupetty Dam") }
  var opt2Days by remember { mutableStateOf("4") }
  var opt2Km by remember { mutableStateOf("560") }
  var opt2Est by remember { mutableStateOf("9200") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Tour Voting Poll") },
    text = {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 420.dp)) {
        item {
          OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Poll Title") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Poll Notes") }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PollVoteMode.entries.forEach { m ->
              FilterChip(selected = voteMode == m, onClick = { voteMode = m }, label = { Text(m.name) })
            }
          }
          Text("Option 1", fontWeight = FontWeight.Bold)
          OutlinedTextField(value = opt1Title, onValueChange = { opt1Title = it }, label = { Text("Tour Title") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = opt1Dest, onValueChange = { opt1Dest = it }, label = { Text("Destination") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = opt1Spots, onValueChange = { opt1Spots = it }, label = { Text("Highlight Spots") }, modifier = Modifier.fillMaxWidth())
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(value = opt1Days, onValueChange = { opt1Days = it }, label = { Text("Days") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = opt1Km, onValueChange = { opt1Km = it }, label = { Text("Km") }, modifier = Modifier.weight(1f))
            OutlinedTextField(value = opt1Est, onValueChange = { opt1Est = it }, label = { Text("₹ Est") }, modifier = Modifier.weight(1f))
          }
          Text("Option 2 (optional)", fontWeight = FontWeight.Bold)
          OutlinedTextField(value = opt2Title, onValueChange = { opt2Title = it }, label = { Text("Tour Title") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = opt2Dest, onValueChange = { opt2Dest = it }, label = { Text("Destination") }, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = opt2Spots, onValueChange = { opt2Spots = it }, label = { Text("Highlight Spots") }, modifier = Modifier.fillMaxWidth())
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val today = LocalDate.now()
          val opts = buildList {
            if (opt1Title.isNotBlank()) {
              add(PollTourOption(UUID.randomUUID().toString(), opt1Title, creator?.homeCity ?: "Pune", opt1Dest, opt1Spots.split(",").map { it.trim() }, opt1Days.toIntOrNull() ?: 3, opt1Km.toIntOrNull() ?: 400, opt1Est.toIntOrNull() ?: 7000, "${today.plusDays(15)} → ${today.plusDays(18)}"))
            }
            if (opt2Title.isNotBlank()) {
              add(PollTourOption(UUID.randomUUID().toString(), opt2Title, creator?.homeCity ?: "Pune", opt2Dest, opt2Spots.split(",").map { it.trim() }, opt2Days.toIntOrNull() ?: 4, opt2Km.toIntOrNull() ?: 520, opt2Est.toIntOrNull() ?: 9000, "${today.plusDays(15)} → ${today.plusDays(19)}"))
            }
          }
          if (opts.isNotEmpty()) {
            onCreate(
              TourPoll(
                id = "poll_${UUID.randomUUID().toString().take(8)}",
                title = title.ifBlank { "Club Ride Poll" },
                description = description.ifBlank { "Vote your preferred destination and comment below." },
                createdById = creator?.id ?: "u_admin",
                createdByName = creator?.name ?: "Admin",
                voteMode = voteMode,
                deadlineIso = today.plusDays(7).toString(),
                options = opts,
                createdAtEpochMs = System.currentTimeMillis(),
              )
            )
          }
        },
      ) { Text("Publish Poll") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
