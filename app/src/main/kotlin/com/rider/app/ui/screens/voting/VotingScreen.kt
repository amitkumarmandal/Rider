package com.rider.app.ui.screens.voting

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.GroupRole
import com.rider.app.core.model.RiderUser
import com.rider.app.core.model.TourPoll
import com.rider.app.core.model.UserRole
import com.rider.app.core.model.VoteResponse
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderMotion
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch

private enum class PollFilterTab(val label: String) {
  ALL("All"),
  OPEN("Open"),
  NEEDS_VOTE("Needs Vote"),
  CLOSED("Closed"),
}

@Composable
fun VotingScreen(
  repository: RiderRepository,
  justPublishedPollTitle: String? = null,
  onConsumePublishedBanner: () -> Unit = {},
  onOpenCreatePoll: () -> Unit = {},
  onTourCreatedFromPoll: (String) -> Unit,
) {
  val polls by repository.polls.collectAsState()
  val users by repository.users.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val scope = rememberCoroutineScope()

  val effectiveRole = GroupPermissions.effectiveRole(currentUser, activeGroup)
  val canManagePolls = effectiveRole == GroupRole.GROUP_ADMIN || currentUser?.role == UserRole.ADMIN

  var activeFilter by remember { mutableStateOf(PollFilterTab.ALL) }
  var banner by remember { mutableStateOf<String?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(justPublishedPollTitle) {
    if (!justPublishedPollTitle.isNullOrBlank()) {
      banner = "Published \"$justPublishedPollTitle\" — live for member voting below."
      activeFilter = PollFilterTab.ALL
      onConsumePublishedBanner()
    }
  }

  val sortedPolls = remember(polls) {
    polls.sortedByDescending { it.createdAtEpochMs }
  }

  val filteredPolls = remember(sortedPolls, activeFilter, currentUser) {
    when (activeFilter) {
      PollFilterTab.ALL -> sortedPolls
      PollFilterTab.OPEN -> sortedPolls.filter { !it.isClosed }
      PollFilterTab.NEEDS_VOTE -> sortedPolls.filter { p -> !p.isClosed && p.votes.none { it.userId == currentUser?.id } }
      PollFilterTab.CLOSED -> sortedPolls.filter { it.isClosed }
    }
  }

  Column(modifier = Modifier.fillMaxSize()) {
    // Clean Header & Filter Strip
    Surface(color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          RiderSectionHeader(
            title = "Tour Voting",
            subtitle = "Pick your preferred ride, vote & discuss",
            modifier = Modifier.weight(1f),
          )
          if (canManagePolls) {
            FilledTonalButton(
              onClick = onOpenCreatePoll,
              shape = RoundedCornerShape(RiderRadii.pill),
            ) {
              Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("New Poll")
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(PollFilterTab.entries) { tab ->
            val count = when (tab) {
              PollFilterTab.ALL -> sortedPolls.size
              PollFilterTab.OPEN -> sortedPolls.count { !it.isClosed }
              PollFilterTab.NEEDS_VOTE -> sortedPolls.count { p -> !p.isClosed && p.votes.none { it.userId == currentUser?.id } }
              PollFilterTab.CLOSED -> sortedPolls.count { it.isClosed }
            }
            FilterChip(
              selected = activeFilter == tab,
              onClick = { activeFilter = tab },
              label = { Text("${tab.label} ($count)") },
            )
          }
        }
      }
    }
    RiderDivider()

    errorMsg?.let { msg ->
      Box(modifier = Modifier.padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.xs)) {
        RiderInlineError(msg)
      }
    }

    banner?.let { msg ->
      Surface(
        shape = RoundedCornerShape(RiderRadii.md),
        color = RiderEmerald.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = RiderSpacing.xs),
      ) {
        Row(
          modifier = Modifier.padding(RiderSpacing.sm),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.CheckCircle, null, tint = RiderEmerald, modifier = Modifier.size(18.dp))
          Text(msg, style = MaterialTheme.typography.bodySmall, color = RiderEmerald, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(RiderSpacing.md),
      verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
    ) {
      if (filteredPolls.isEmpty()) {
        item {
          RiderEmptyState(
            icon = Icons.Default.HowToVote,
            title = "No polls in ${activeFilter.label}",
            subtitle = if (canManagePolls) "Create a tour poll from Admin → Create Poll or tap New Poll above." else "Check back when your Group Admin opens a new tour poll.",
            ctaLabel = if (canManagePolls) "Create Poll" else null,
            onCtaClick = if (canManagePolls) onOpenCreatePoll else null,
          )
        }
      } else {
        items(filteredPolls, key = { it.id }) { poll ->
          SimplePollCard(
            poll = poll,
            users = users,
            currentUser = currentUser,
            canManagePolls = canManagePolls,
            onVote = { selectedOpts, resp, note ->
              scope.launch {
                val res = repository.castVote(poll.id, selectedOpts, resp, note)
                res.onSuccess {
                  errorMsg = null
                  banner = "Vote saved for \"${poll.title}\""
                }.onFailure {
                  errorMsg = it.message
                }
              }
            },
            onClosePoll = {
              scope.launch {
                repository.closePoll(poll.id)
                banner = "Closed poll \"${poll.title}\""
              }
            },
            onAddComment = { text, tagged ->
              scope.launch {
                repository.addPollComment(poll.id, text, tagged)
                if (tagged.isNotEmpty()) {
                  banner = "Tagged: ${tagged.joinToString(", ") { it.name }}"
                }
              }
            },
            onConvertToTour = { optionId ->
              scope.launch {
                val created = repository.convertPollToTour(poll.id, optionId)
                if (created != null) onTourCreatedFromPoll(created.id)
              }
            },
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimplePollCard(
  poll: TourPoll,
  users: List<RiderUser>,
  currentUser: RiderUser?,
  canManagePolls: Boolean,
  onVote: (List<String>, VoteResponse, String) -> Unit,
  onClosePoll: () -> Unit,
  onAddComment: (String, List<RiderUser>) -> Unit,
  onConvertToTour: (String) -> Unit,
) {
  val existingVote = poll.votes.firstOrNull { it.userId == currentUser?.id }
  var selectedOptionIds by remember(poll.id, existingVote) {
    mutableStateOf(existingVote?.selectedOptionIds ?: listOfNotNull(poll.options.firstOrNull()?.id))
  }
  var response by remember(poll.id, existingVote) { mutableStateOf(existingVote?.response ?: VoteResponse.YES) }
  var voteNote by remember(poll.id, existingVote) { mutableStateOf(existingVote?.note ?: "") }
  var showNoteInput by remember(poll.id, existingVote) { mutableStateOf(!existingVote?.note.isNullOrBlank()) }
  var showDiscussion by remember(poll.id) { mutableStateOf(false) }

  var commentText by remember { mutableStateOf("") }
  var taggedUsers by remember { mutableStateOf<List<RiderUser>>(emptyList()) }

  val voteLockedForUser = poll.isClosed || (existingVote != null && !poll.allowVoteChanges)

  val mentionQuery = remember(commentText) {
    val idx = commentText.lastIndexOf('@')
    if (idx >= 0 && !commentText.substring(idx).contains(' ')) commentText.substring(idx + 1) else null
  }
  val mentionSuggestions = remember(mentionQuery, users) {
    if (mentionQuery == null) emptyList()
    else users.filter { it.name.contains(mentionQuery, ignoreCase = true) }.take(4)
  }

  RiderHairlineCard {
    Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
      // 1. Poll Header Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(poll.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          Text(
            "By ${poll.createdByName} • Ends ${poll.deadlineIso} • ${if (poll.allowMultipleChoices) "Multi-pick" else "Single choice"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.width(10.dp))
        BadgeChip(
          label = when {
            poll.isClosed -> "CLOSED"
            existingVote != null -> "VOTED • ${poll.votes.size}"
            else -> "${poll.votes.size} VOTES"
          },
          containerColor = when {
            poll.isClosed -> Color.Gray.copy(alpha = 0.2f)
            existingVote != null -> RiderEmerald.copy(alpha = 0.16f)
            else -> PrimaryIndigo.copy(alpha = 0.14f)
          },
          contentColor = when {
            poll.isClosed -> MaterialTheme.colorScheme.onSurfaceVariant
            existingVote != null -> RiderEmerald
            else -> PrimaryIndigo
          },
        )
      }

      if (poll.description.isNotBlank()) {
        Text(poll.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }

      // 2. Candidate Tour Options
      poll.options.forEach { opt ->
        val votesForOpt = poll.votes.count { opt.id in it.selectedOptionIds }
        val rawPct = if (poll.votes.isEmpty()) 0f else votesForOpt.toFloat() / poll.votes.size
        val animatedPct by animateFloatAsState(
          targetValue = rawPct,
          animationSpec = tween(RiderMotion.NormalMs, easing = RiderMotion.EaseOutExpo),
          label = "pollProgress",
        )
        val isChecked = opt.id in selectedOptionIds

        Surface(
          shape = RoundedCornerShape(RiderRadii.md),
          color = if (isChecked) PrimaryIndigo.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
          border = BorderStroke(
            width = if (isChecked) 1.5.dp else 1.dp,
            color = if (isChecked) PrimaryIndigo else MaterialTheme.colorScheme.outlineVariant,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !voteLockedForUser) {
              selectedOptionIds = if (poll.allowMultipleChoices) {
                if (isChecked && selectedOptionIds.size > 1) selectedOptionIds - opt.id
                else (selectedOptionIds + opt.id).distinct()
              } else {
                listOf(opt.id) // Strict single-choice
              }
            },
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (poll.allowMultipleChoices) {
                  Checkbox(checked = isChecked, onCheckedChange = null)
                } else {
                  Icon(
                    imageVector = if (isChecked) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isChecked) PrimaryIndigo else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                  )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                  Text(opt.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                  Text(
                    "${opt.origin} → ${opt.destination} • ${opt.durationDays}D • ${opt.distanceKm} km",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Spacer(Modifier.width(8.dp))
              BadgeChip(
                label = formatInr(opt.estimatedCostInr),
                containerColor = PrimaryIndigo.copy(alpha = 0.12f),
                contentColor = PrimaryIndigo,
              )
            }

            if (opt.highlightSpots.isNotEmpty()) {
              Text(
                "Spots: ${opt.highlightSpots.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              "Dates: ${opt.proposedDates}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              LinearProgressIndicator(
                progress = { animatedPct },
                modifier = Modifier.weight(1f).height(6.dp),
                color = if (isChecked) PrimaryIndigo else MaterialTheme.colorScheme.secondary,
              )
              Text(
                "$votesForOpt (${(rawPct * 100).toInt()}%)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      // 3. Streamlined Response & Submit Strip
      if (!poll.isClosed) {
        if (voteLockedForUser) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Lock, null, tint = RiderAmber, modifier = Modifier.size(16.dp))
            Text("Your vote is locked by poll settings.", style = MaterialTheme.typography.labelSmall, color = RiderAmber)
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Your Response", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            TextButton(
              onClick = { showNoteInput = !showNoteInput },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            ) {
              Text(if (showNoteInput) "Hide note" else "+ Add note", fontSize = 12.sp)
            }
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            VoteResponse.entries.forEach { vr ->
              val isSelected = response == vr
              FilterChip(
                selected = isSelected,
                onClick = { response = vr },
                leadingIcon = if (isSelected) {
                  { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                } else null,
                label = { Text(vr.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
              )
            }
          }

          AnimatedVisibility(visible = showNoteInput) {
            OutlinedTextField(
              value = voteNote,
              onValueChange = { voteNote = it },
              label = { Text("Optional vote note") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          Button(
            onClick = { onVote(selectedOptionIds, response, voteNote) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.HowToVote, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (existingVote == null) "Cast Vote" else "Update Vote")
          }
        }
      }

      if (canManagePolls && poll.options.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          val winnerId = poll.options.maxByOrNull { o -> poll.votes.count { o.id in it.selectedOptionIds } }?.id ?: poll.options.first().id
          OutlinedButton(
            onClick = { onConvertToTour(winnerId) },
            shape = RoundedCornerShape(RiderRadii.pill),
            modifier = Modifier.weight(1f),
          ) { Text("Convert Winner to Tour") }
          if (!poll.isClosed) {
            OutlinedButton(
              onClick = onClosePoll,
              shape = RoundedCornerShape(RiderRadii.pill),
            ) { Text("Close") }
          }
        }
      }

      RiderDivider()

      // 4. Collapsible Discussion & @Member Tags
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { showDiscussion = !showDiscussion }
          .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.Forum, null, tint = PrimaryIndigo, modifier = Modifier.size(16.dp))
          Text(
            "Discussion (${poll.comments.size}) • @Tag members",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Icon(
          imageVector = if (showDiscussion) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
          contentDescription = "Toggle discussion",
        )
      }

      AnimatedVisibility(visible = showDiscussion) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
          if (poll.comments.isEmpty()) {
            Text(
              "No comments yet. Type @name to tag a club rider.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            poll.comments.forEach { c ->
              Surface(
                shape = RoundedCornerShape(RiderRadii.md),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(RiderSpacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (c.mentionedUserNames.isNotEmpty()) {
                      BadgeChip("Tagged: ${c.mentionedUserNames.joinToString(", ")}", RiderAmber.copy(alpha = 0.16f), RiderAmber)
                    }
                  }
                  Text(c.text, style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }

          if (mentionSuggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(mentionSuggestions) { m ->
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
            horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
          ) {
            OutlinedTextField(
              value = commentText,
              onValueChange = { commentText = it },
              placeholder = { Text("Comment or @tag...") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            FilledIconButton(
              onClick = {
                if (commentText.isNotBlank()) {
                  onAddComment(commentText, taggedUsers)
                  commentText = ""
                  taggedUsers = emptyList()
                }
              },
            ) {
              Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post comment")
            }
          }
        }
      }
    }
  }
}
