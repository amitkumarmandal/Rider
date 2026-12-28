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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.rider.app.ui.components.StatusPill
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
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
      FloatingActionButton(onClick = onOpenWizard) {
        Icon(Icons.Default.Add, contentDescription = "Create Tour")
      }
    },
  ) { innerPadding ->
    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        scope.launch {
          isRefreshing = true
          delay(500L)
          isRefreshing = false
        }
      },
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
      ) {
        // Summary Card & Quick KPI Tiles
        item(span = { GridItemSpan(2) }) {
          Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text("Total Trips: ${tours.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                  Text("Includes $cancelledCount cancelled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = onOpenSmartCalendar) {
                  Icon(Icons.Default.CalendarMonth, null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Long Weekends")
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiFilterTile("Active", activeCount, RiderEmerald, lifecycleFilter == TourStatus.ACTIVE, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.ACTIVE) null else TourStatus.ACTIVE
                }
                KpiFilterTile("Planned", plannedCount, RiderAmber, lifecycleFilter == TourStatus.PLANNING, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.PLANNING) null else TourStatus.PLANNING
                }
                KpiFilterTile("Done", completedCount, RiderTeal, lifecycleFilter == TourStatus.COMPLETED, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.COMPLETED) null else TourStatus.COMPLETED
                }
              }
            }
          }
        }

        // Real-time search + Dual Filter Bars
        item(span = { GridItemSpan(2) }) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              leadingIcon = { Icon(Icons.Default.Search, null) },
              placeholder = { Text("Search title, origin, or destination...") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            // Lifecycle Tabs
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
            // Category Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(TourListCategory.entries) { cat ->
                FilterChip(selected = categoryFilter == cat, onClick = { categoryFilter = cat }, label = { Text(cat.displayName) })
              }
            }
          }
        }

        // 2-Column Tour Cards
        items(filteredTours, key = { it.id }) { tour ->
          val budget = TourPlanningEngine.computeBudgetSummary(tour)
          ElevatedCard(
            onClick = { onOpenTourDetails(tour.id) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(82.dp)
                  .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex))))
                  .padding(10.dp),
              ) {
                StatusPill(tour.status, modifier = Modifier.align(Alignment.TopStart))
                Text(
                  tour.destination,
                  color = Color.White,
                  fontWeight = FontWeight.ExtraBold,
                  modifier = Modifier.align(Alignment.BottomStart),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tour.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${tour.startDateIso}", style = MaterialTheme.typography.labelSmall)
                Text("${tour.members.size.coerceAtLeast(tour.capacity)} pax • ${formatInr(budget.perPersonInr)}/pax", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  IconButton(
                    onClick = { shareTextTarget = tour },
                    modifier = Modifier.size(32.dp),
                  ) { Icon(Icons.Default.Share, contentDescription = "Share", modifier = Modifier.size(18.dp)) }
                  IconButton(
                    onClick = { deleteTarget = tour },
                    modifier = Modifier.size(32.dp),
                  ) { Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(18.dp)) }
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
        ) { Text("Delete Tour") }
      },
      dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
    )
  }

  shareTextTarget?.let { tour ->
    val formatted = remember(tour) { ShareIntents.formatTourShareText(tour) }
    ModalBottomSheet(onDismissRequest = { shareTextTarget = null }) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Share ${tour.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(formatted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
        }
        Button(
          onClick = {
            ShareIntents.shareFormattedToWhatsApp(context, formatted)
            shareTextTarget = null
          },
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
    modifier = modifier.clickable(onClick = onClick),
    shape = RoundedCornerShape(12.dp),
    color = if (selected) accent.copy(alpha = 0.28f) else accent.copy(alpha = 0.12f),
  ) {
    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
      Text(label, style = MaterialTheme.typography.labelSmall)
    }
  }
}
