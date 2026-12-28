package com.rider.app.ui.screens.tours

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.domain.TourPlanningEngine.matchesListCategory
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TourListCategory
import com.rider.app.core.model.TourStatus
import com.rider.app.core.platform.ShareIntents
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TourListScreen(
  repository: RiderRepository,
  onOpenTourDetails: (String) -> Unit,
  onOpenWizard: () -> Unit,
  onOpenSmartCalendar: () -> Unit,
) {
  val context = LocalContext.current
  val tours by repository.tours.collectAsState()
  val scope = rememberCoroutineScope()
  val screenWidthDp = LocalConfiguration.current.screenWidthDp
  val columnCount = when {
    screenWidthDp >= 900 -> 4
    screenWidthDp >= 600 -> 3
    else -> 2
  }

  var searchQuery by remember { mutableStateOf("") }
  var lifecycleFilter by remember { mutableStateOf<TourStatus?>(null) }
  var categoryFilter by remember { mutableStateOf(TourListCategory.ALL) }
  var isRefreshing by remember { mutableStateOf(false) }
  var deleteTarget by remember { mutableStateOf<Tour?>(null) }
  var shareTextTarget by remember { mutableStateOf<Tour?>(null) }

  val activeCount = tours.count { it.status == TourStatus.ACTIVE }
  val plannedCount = tours.count { it.status == TourStatus.PLANNING }
  val completedCount = tours.count { it.status == TourStatus.COMPLETED }
  val cancelledCount = tours.count { it.status == TourStatus.CANCELLED }

  val filteredTours = remember(tours, searchQuery, lifecycleFilter, categoryFilter) {
    tours.filter { tour ->
      val matchesQuery =
        searchQuery.isBlank() ||
          tour.title.contains(searchQuery, ignoreCase = true) ||
          tour.destination.contains(searchQuery, ignoreCase = true) ||
          tour.origin.contains(searchQuery, ignoreCase = true)
      val matchesStatus = lifecycleFilter == null || tour.status == lifecycleFilter
      val matchesCat = tour.matchesListCategory(categoryFilter)
      matchesQuery && matchesStatus && matchesCat
    }
  }

  Scaffold(
    floatingActionButton = {
      FloatingActionButton(
        onClick = onOpenWizard,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
      ) {
        Icon(Icons.Default.Add, contentDescription = "Create Tour")
      }
    },
  ) { innerPadding ->
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        scope.launch {
          isRefreshing = true
          delay(450L)
          isRefreshing = false
        }
      },
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        contentPadding = PaddingValues(RiderSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        modifier = Modifier.fillMaxSize(),
      ) {
        // Summary Card & Quick KPI Tiles
        item(span = { GridItemSpan(columnCount) }) {
          RiderHairlineCard(radius = RiderRadii.xl) {
            Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Total Trips: ${tours.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                  Text("Includes $cancelledCount cancelled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(
                  onClick = onOpenSmartCalendar,
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) {
                  Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Long Weekends")
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                KpiFilterTile("Active", activeCount, RiderEmerald, lifecycleFilter == TourStatus.ACTIVE, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.ACTIVE) null else TourStatus.ACTIVE
                }
                KpiFilterTile("Planned", plannedCount, RiderAmber, lifecycleFilter == TourStatus.PLANNING, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.PLANNING) null else TourStatus.PLANNING
                }
                KpiFilterTile("Done", completedCount, MaterialTheme.colorScheme.primary, lifecycleFilter == TourStatus.COMPLETED, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.COMPLETED) null else TourStatus.COMPLETED
                }
              }
            }
          }
        }

        // Real-time search + Dual Filter Bars
        item(span = { GridItemSpan(columnCount) }) {
          Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search tours") },
              trailingIcon = {
                if (searchQuery.isNotBlank()) {
                  IconButton(onClick = { searchQuery = "" }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                  }
                }
              },
              placeholder = { Text("Search title, origin, or destination...") },
              singleLine = true,
              shape = RoundedCornerShape(RiderRadii.md),
              modifier = Modifier.fillMaxWidth(),
            )
            val statusTabs = listOf<Pair<String, TourStatus?>>(
              "All" to null,
              "Active" to TourStatus.ACTIVE,
              "Planned" to TourStatus.PLANNING,
              "Completed" to TourStatus.COMPLETED,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(statusTabs) { (label, st) ->
                FilterChip(selected = lifecycleFilter == st, onClick = { lifecycleFilter = st }, label = { Text(label) })
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(TourListCategory.entries) { cat ->
                FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat.displayName) })
              }
            }
          }
        }

        if (filteredTours.isEmpty()) {
          item(span = { GridItemSpan(columnCount) }) {
            RiderEmptyState(
              icon = Icons.Default.SearchOff,
              title = "No matching tours found",
              subtitle = "Try clearing your search or category filters, or start a new tour in the 5-step Wizard.",
              ctaLabel = "Reset Filters",
              onCtaClick = {
                searchQuery = ""
                lifecycleFilter = null
                categoryFilter = TourListCategory.ALL
              },
            )
          }
        } else {
          items(filteredTours, key = { it.id }) { tour ->
            val budget = TourPlanningEngine.computeBudgetSummary(tour)
            RiderHairlineCard(
              onClick = { onOpenTourDetails(tour.id) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(88.dp)
                    .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex))))
                    .padding(RiderSpacing.sm),
                ) {
                  StatusPill(tour.status, modifier = Modifier.align(Alignment.TopStart))
                  Text(
                    tour.destination,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomStart),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Column(
                  modifier = Modifier.padding(RiderSpacing.sm),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Text(tour.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(tour.startDateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    "${tour.members.size.coerceAtLeast(tour.capacity)} pax • ${formatInr(budget.perPersonInr)}/pax",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                  ) {
                    IconButton(
                      onClick = { shareTextTarget = tour },
                      modifier = Modifier.size(34.dp),
                    ) { Icon(Icons.Default.Share, contentDescription = "Share ${tour.title}", modifier = Modifier.size(18.dp)) }
                    IconButton(
                      onClick = { deleteTarget = tour },
                      modifier = Modifier.size(34.dp),
                    ) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${tour.title}", modifier = Modifier.size(18.dp)) }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete \"${target.title}\"?") },
      text = { Text("This performs a soft delete and cleans up any linked personal expense logs.") },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              repository.softDeleteTour(target.id)
              deleteTarget = null
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson),
        ) { Text("Delete Tour") }
      },
      dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
    )
  }

  shareTextTarget?.let { tour ->
    val formatted = remember(tour) { ShareIntents.formatTourShareText(tour) }
    ModalBottomSheet(onDismissRequest = { shareTextTarget = null }) {
      Column(modifier = Modifier.padding(RiderSpacing.lg), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
        Text("Share ${tour.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        RiderHairlineCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)) {
          Text(formatted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(RiderSpacing.sm))
        }
        Button(
          onClick = {
            ShareIntents.shareFormattedToWhatsApp(context, formatted)
            shareTextTarget = null
          },
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Send via WhatsApp / Share Sheet") }
      }
    }
  }
}

@Composable
private fun KpiFilterTile(
  label: String,
  count: Int,
  accent: Color,
  selected: Boolean,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(RiderRadii.md))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(RiderRadii.md),
    color = if (selected) accent.copy(alpha = 0.22f) else accent.copy(alpha = 0.09f),
    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) accent else accent.copy(alpha = 0.25f)),
  ) {
    Column(modifier = Modifier.padding(RiderSpacing.sm), horizontalAlignment = Alignment.CenterHorizontally) {
      Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
      Text(label, style = MaterialTheme.typography.labelSmall)
    }
  }
}
