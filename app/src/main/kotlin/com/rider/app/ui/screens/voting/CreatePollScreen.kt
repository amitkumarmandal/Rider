package com.rider.app.ui.screens.voting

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.PollTourOption
import com.rider.app.core.model.PollVoteMode
import com.rider.app.core.model.TourPoll
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.RiderInlineError
import com.rider.app.ui.components.RiderSectionHeader
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSpacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.UUID

private data class DraftPollOption(
  val id: String = UUID.randomUUID().toString(),
  val title: String = "",
  val origin: String = "Kolkata",
  val destination: String = "",
  val spots: String = "",
  val days: String = "3",
  val distanceKm: String = "220",
  val costInr: String = "6500",
  val dates: String = "${LocalDate.now().plusDays(14)} → ${LocalDate.now().plusDays(16)}",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatePollScreen(
  repository: RiderRepository,
  onPollPublished: (pollTitle: String) -> Unit,
  onCancel: () -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val activeGroup by repository.activeGroup.collectAsState()
  val scope = rememberCoroutineScope()

  val defaultOrigin = activeGroup?.defaultLocation?.ifBlank { null } ?: currentUser?.homeCity ?: "Kolkata"

  var title by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var voteMode by remember { mutableStateOf(PollVoteMode.TOUR_CHOICE) }
  var deadlineDays by remember { mutableIntStateOf(7) }
  var allowMultiple by remember { mutableStateOf(false) }
  var allowVoteChanges by remember { mutableStateOf(true) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val options = remember {
    mutableStateListOf(
      DraftPollOption(
        title = "Digha Coastal Ride",
        origin = defaultOrigin,
        destination = "Digha",
        spots = "New Digha Beach, Mandarmani Coast",
        days = "3",
        distanceKm = "185",
        costInr = "5800",
      ),
      DraftPollOption(
        title = "Darjeeling Tea Hills Run",
        origin = defaultOrigin,
        destination = "Darjeeling",
        spots = "Tiger Hill, Batasia Loop",
        days = "4",
        distanceKm = "610",
        costInr = "11200",
      ),
    )
  }

  val presets = remember { listOf("Digha", "Darjeeling", "Goa", "Coorg", "Hampi", "Udaipur") }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    item {
      RiderSectionHeader(
        title = "Create Voting Poll",
        subtitle = "Set up candidate tours, rules & deadline. Published polls appear on the Vote page immediately.",
      )
    }

    validationError?.let { msg ->
      item { RiderInlineError(msg) }
    }

    // Card 1: Poll Basics & Voting Rules
    item {
      RiderHairlineCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          Text("1. Poll Details & Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          OutlinedTextField(
            value = title,
            onValueChange = { title = it; validationError = null },
            label = { Text("Poll Title *") },
            placeholder = { Text("e.g. Next Long Weekend Club Ride") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description / Notes") },
            placeholder = { Text("Pick your preferred route & budget") },
            modifier = Modifier.fillMaxWidth(),
          )

          Text("Vote Mode", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = voteMode == PollVoteMode.TOUR_CHOICE,
              onClick = { voteMode = PollVoteMode.TOUR_CHOICE },
              label = { Text("Tour Choice") },
            )
            FilterChip(
              selected = voteMode == PollVoteMode.YES_NO_MAYBE,
              onClick = { voteMode = PollVoteMode.YES_NO_MAYBE },
              label = { Text("Yes / No / Maybe") },
            )
          }

          Text("Poll Deadline", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 7, 14).forEach { d ->
              FilterChip(
                selected = deadlineDays == d,
                onClick = { deadlineDays = d },
                label = { Text("$d Days (${LocalDate.now().plusDays(d.toLong())})") },
              )
            }
          }

          RiderDivider()
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Single-Choice Enforcement", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(
                if (allowMultiple) "Members can pick multiple options" else "1 option per member (Strict)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(checked = !allowMultiple, onCheckedChange = { allowMultiple = !it })
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Allow Vote Changes Until Close", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text("Members can revise their vote before deadline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = allowVoteChanges, onCheckedChange = { allowVoteChanges = it })
          }
        }
      }
    }

    // Card 2: Candidate Tour Options Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("2. Candidate Tours (${options.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        FilledTonalButton(
          onClick = {
            options += DraftPollOption(origin = defaultOrigin)
          },
          shape = RoundedCornerShape(RiderRadii.pill),
        ) {
          Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Add Option")
        }
      }
    }

    itemsIndexed(options, key = { _, opt -> opt.id }) { idx, opt ->
      RiderHairlineCard {
        Column(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Option ${idx + 1}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryIndigo)
            if (options.size > 1) {
              IconButton(onClick = { options.removeAt(idx) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove option", tint = RiderCrimson)
              }
            }
          }

          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            presets.forEach { city ->
              val isChosen = opt.destination.equals(city, ignoreCase = true)
              FilterChip(
                selected = isChosen,
                onClick = {
                  val meta = TourPlanningEngine.findCity(city)
                  val originMeta = TourPlanningEngine.findCity(opt.origin)
                  val km = TourPlanningEngine.haversineKm(originMeta.lat, originMeta.lng, meta.lat, meta.lng).coerceAtLeast(120)
                  options[idx] = opt.copy(
                    title = "${meta.name} ${meta.primaryTheme.displayName} Ride",
                    destination = meta.name,
                    spots = meta.highlightSpots.joinToString(", "),
                    distanceKm = km.toString(),
                    costInr = ((opt.days.toIntOrNull() ?: 3) * 2400 + km * 6).toString(),
                  )
                },
                leadingIcon = if (isChosen) { { Icon(Icons.Default.Check, null, Modifier.size(14.dp)) } } else null,
                label = { Text(city) },
              )
            }
          }

          OutlinedTextField(
            value = opt.title,
            onValueChange = { options[idx] = opt.copy(title = it); validationError = null },
            label = { Text("Tour Title *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = opt.origin,
              onValueChange = { options[idx] = opt.copy(origin = it) },
              label = { Text("Origin") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = opt.destination,
              onValueChange = { options[idx] = opt.copy(destination = it) },
              label = { Text("Destination *") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
          OutlinedTextField(
            value = opt.spots,
            onValueChange = { options[idx] = opt.copy(spots = it) },
            label = { Text("Highlight Spots") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = opt.dates,
            onValueChange = { options[idx] = opt.copy(dates = it) },
            label = { Text("Proposed Dates") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = opt.days,
              onValueChange = { options[idx] = opt.copy(days = it) },
              label = { Text("Days") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = opt.distanceKm,
              onValueChange = { options[idx] = opt.copy(distanceKm = it) },
              label = { Text("Km") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = opt.costInr,
              onValueChange = { options[idx] = opt.copy(costInr = it) },
              label = { Text("₹ Est") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // Publish Footer
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = RiderSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        OutlinedButton(
          onClick = onCancel,
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.weight(1f),
        ) { Text("Cancel") }
        Button(
          onClick = {
            if (title.isBlank()) {
              validationError = "Please enter a poll title."
              return@Button
            }
            val parsedOpts = options.filter { it.title.isNotBlank() && it.destination.isNotBlank() }.map { o ->
              PollTourOption(
                id = o.id,
                title = o.title.trim(),
                origin = o.origin.trim().ifBlank { defaultOrigin },
                destination = o.destination.trim(),
                highlightSpots = o.spots.split(",").map { it.trim() }.filter { it.isNotBlank() },
                durationDays = o.days.toIntOrNull()?.coerceAtLeast(1) ?: 3,
                distanceKm = o.distanceKm.toIntOrNull()?.coerceAtLeast(20) ?: 250,
                estimatedCostInr = o.costInr.toIntOrNull()?.coerceAtLeast(500) ?: 6500,
                proposedDates = o.dates.trim(),
              )
            }
            if (parsedOpts.isEmpty()) {
              validationError = "Add at least one candidate tour with title & destination."
              return@Button
            }
            val newPoll = TourPoll(
              id = "poll_${UUID.randomUUID().toString().take(8)}",
              title = title.trim(),
              description = description.trim().ifBlank { "Vote for your preferred tour option and share comments below." },
              createdById = currentUser?.id ?: "u_admin",
              createdByName = currentUser?.name ?: "Admin",
              voteMode = voteMode,
              deadlineIso = LocalDate.now().plusDays(deadlineDays.toLong()).toString(),
              isClosed = false,
              allowMultipleChoices = allowMultiple,
              allowVoteChanges = allowVoteChanges,
              groupId = activeGroup?.id ?: "grp_kolkata",
              options = parsedOpts,
              createdAtEpochMs = System.currentTimeMillis(),
            )
            scope.launch {
              repository.createPoll(newPoll)
              onPollPublished(newPoll.title)
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.weight(1.6f),
        ) {
          Icon(Icons.Default.HowToVote, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Publish to Vote Page")
        }
      }
      Spacer(Modifier.height(RiderSpacing.sm))
    }
  }
}
