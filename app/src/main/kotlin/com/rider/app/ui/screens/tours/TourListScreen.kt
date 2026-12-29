package com.rider.app.ui.screens.tours

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()
  val screenWidthDp = LocalConfiguration.current.screenWidthDp
  val columnCount = if (screenWidthDp >= 640) 2 else 1

  var searchQuery by remember { mutableStateOf("") }
  var lifecycleFilter by remember { mutableStateOf<TourStatus?>(null) }
  var categoryFilter by remember { mutableStateOf(TourListCategory.ALL) }
  var onlyMyTours by remember { mutableStateOf(false) }
  var isRefreshing by remember { mutableStateOf(false) }
  var deleteTarget by remember { mutableStateOf<Tour?>(null) }
  var shareTextTarget by remember { mutableStateOf<Tour?>(null) }

  val activeCount = tours.count { it.status == TourStatus.ACTIVE }
  val plannedCount = tours.count { it.status == TourStatus.PLANNING }
  val completedCount = tours.count { it.status == TourStatus.COMPLETED }
  val cancelledCount = tours.count { it.status == TourStatus.CANCELLED }

  val filteredTours = remember(tours, searchQuery, lifecycleFilter, categoryFilter, onlyMyTours, currentUser) {
    tours.filter { tour ->
      val matchesQuery =
        searchQuery.isBlank() ||
          tour.title.contains(searchQuery, ignoreCase = true) ||
          tour.destination.contains(searchQuery, ignoreCase = true) ||
          tour.origin.contains(searchQuery, ignoreCase = true)
      val matchesStatus = lifecycleFilter == null || tour.status == lifecycleFilter
      val matchesCat = tour.matchesListCategory(categoryFilter)
      val matchesMine = !onlyMyTours || (currentUser != null && tour.members.any { it.id == currentUser?.id })
      matchesQuery && matchesStatus && matchesCat && matchesMine
    }
  }

  val categoryChips = remember {
    listOf(
      TourListCategory.BEACH to Icons.Default.BeachAccess,
      TourListCategory.MOUNTAIN to Icons.Default.Landscape,
      TourListCategory.CAMPING to Icons.Default.Park,
      TourListCategory.DESERT to Icons.Default.WbSunny,
      TourListCategory.BIKE_RIDE to Icons.AutoMirrored.Filled.DirectionsBike,
      TourListCategory.ROMANTIC to Icons.Default.Favorite,
      TourListCategory.OTHER to Icons.Default.Explore,
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    // Top White Control Strip matching my-planner TourExploreTab
    Surface(
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Pill Search Bar + Circular Orange (+) + Circular Indigo Calendar
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .height(46.dp)
              .clip(RoundedCornerShape(23.dp))
              .background(MaterialTheme.colorScheme.background)
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(23.dp))
              .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Default.Search, contentDescription = "Search", tint = RiderSlate.s400, modifier = Modifier.size(18.dp))
            BasicTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              textStyle = LocalTextStyle.current.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 13.5.sp),
              singleLine = true,
              cursorBrush = SolidColor(PrimaryIndigo),
              modifier = Modifier.weight(1f),
              decorationBox = { inner ->
                if (searchQuery.isEmpty()) Text("Search here", color = RiderSlate.s400, fontSize = 13.5.sp)
                inner()
              },
            )
            if (searchQuery.isNotBlank()) {
              IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = RiderSlate.s400, modifier = Modifier.size(16.dp))
              }
            }
          }

          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(ActionOrange)
              .clickable(onClick = onOpenWizard),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Add, contentDescription = "Create Tour", tint = Color.White, modifier = Modifier.size(22.dp))
          }

          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(CircleShape)
              .background(PrimaryIndigo)
              .clickable(onClick = onOpenSmartCalendar),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = "Smart Tour Calendar", tint = Color.White, modifier = Modifier.size(22.dp))
          }
        }

        // Category Filter Row: All pinned + horizontal chips
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TourCategoryChip(
            label = "My Tours",
            icon = Icons.Default.Person,
            selected = onlyMyTours,
            onClick = { onlyMyTours = !onlyMyTours },
          )
          TourCategoryChip(
            label = "All",
            icon = Icons.Default.GridView,
            selected = categoryFilter == TourListCategory.ALL,
            onClick = { categoryFilter = TourListCategory.ALL },
          )
          LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(categoryChips, key = { it.first.name }) { (cat, icon) ->
              TourCategoryChip(
                label = cat.displayName,
                icon = icon,
                selected = categoryFilter == cat,
                onClick = { categoryFilter = cat },
              )
            }
          }
        }
      }
    }
    RiderDivider()

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        scope.launch {
          isRefreshing = true
          delay(450L)
          isRefreshing = false
        }
      },
      modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
      LazyVerticalGrid(
        columns = GridCells.Fixed(columnCount),
        contentPadding = PaddingValues(RiderSpacing.md),
        horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
        modifier = Modifier.fillMaxSize(),
      ) {
        // Summary KPI Strip
        item(span = { GridItemSpan(columnCount) }) {
          RiderHairlineCard(radius = RiderRadii.lg, elevation = 1.dp) {
            Column(modifier = Modifier.padding(RiderSpacing.sm), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Total Trips: ${tours.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("Includes $cancelledCount cancelled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
                KpiFilterTile("Active", activeCount, RiderAmber, lifecycleFilter == TourStatus.ACTIVE, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.ACTIVE) null else TourStatus.ACTIVE
                }
                KpiFilterTile("Planned", plannedCount, Color(0xFF0284C7), lifecycleFilter == TourStatus.PLANNING, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.PLANNING) null else TourStatus.PLANNING
                }
                KpiFilterTile("Done", completedCount, RiderEmerald, lifecycleFilter == TourStatus.COMPLETED, Modifier.weight(1f)) {
                  lifecycleFilter = if (lifecycleFilter == TourStatus.COMPLETED) null else TourStatus.COMPLETED
                }
              }
            }
          }
        }

        if (filteredTours.isEmpty()) {
          item(span = { GridItemSpan(columnCount) }) {
            RiderEmptyState(
              icon = Icons.Default.Place,
              title = "No destinations found",
              subtitle = "Try adjusting your search or category filter, or tap the + button to create a tour.",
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
            EditorialTourCard(
              tour = tour,
              onClick = { onOpenTourDetails(tour.id) },
              onShareClick = { shareTextTarget = tour },
              onDeleteClick = { deleteTarget = tour },
            )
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
        RiderHairlineCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), elevation = 0.dp) {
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
private fun EditorialTourCard(
  tour: Tour,
  onClick: () -> Unit,
  onShareClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val budget = TourPlanningEngine.computeBudgetSummary(tour)
  val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  val membersCount = tour.members.size.coerceAtLeast(tour.capacity)

  val countdownText = remember(tour.startDateIso, tour.endDateIso, tour.status) {
    when (tour.status) {
      TourStatus.COMPLETED -> "Finished"
      TourStatus.CANCELLED -> "Cancelled"
      else -> runCatching {
        val today = LocalDate.now()
        val start = LocalDate.parse(tour.startDateIso)
        val end = LocalDate.parse(tour.endDateIso)
        val diffStart = ChronoUnit.DAYS.between(today, start).toInt()
        val diffEnd = ChronoUnit.DAYS.between(today, end).toInt()
        when {
          diffStart > 1 -> "In $diffStart days"
          diffStart == 1 -> "Starts Tomorrow"
          diffStart == 0 -> "Starts Today"
          diffStart < 0 && diffEnd >= 0 -> "In Progress"
          else -> "Completed"
        }
      }.getOrNull()
    }
  }

  val formattedDateRange = remember(tour.startDateIso, tour.endDateIso, days) {
    runCatching {
      val fmt = DateTimeFormatter.ofPattern("d MMM")
      val s = LocalDate.parse(tour.startDateIso)
      val e = LocalDate.parse(tour.endDateIso)
      val range = if (s == e) s.format(fmt) else "${s.format(fmt)} - ${e.format(fmt)}"
      "$range • $days Days"
    }.getOrDefault("${tour.startDateIso} • $days Days")
  }

  RiderHairlineCard(
    onClick = onClick,
    radius = RiderRadii.xl,
    elevation = 3.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column {
      // Hero Banner matching my-planner TourCard
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(190.dp)
          .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex)))),
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, Color.Black.copy(alpha = 0.65f)),
              ),
            ),
        )

        // Top-Start: White Status Pill + Dark Countdown Badge
        Row(
          modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StatusPill(tour.status)
          if (!countdownText.isNullOrBlank()) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Text(countdownText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }

        // Top-End: Circular White Share & Delete Action Buttons
        Row(
          modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.92f))
              .clickable(onClick = onShareClick),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Share, contentDescription = "Share", tint = RiderSlate.s600, modifier = Modifier.size(16.dp))
          }
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.92f))
              .clickable(onClick = onDeleteClick),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = RiderCrimson, modifier = Modifier.size(16.dp))
          }
        }

        // Bottom-Start: Route Pin
        Row(
          modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 12.dp, end = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Place, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
          Text(
            text = "${tour.origin} → ${tour.destination}",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Details Footer
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = tour.title,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
            Text(formattedDateRange, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
              Text("$membersCount ${if (membersCount == 1) "Member" else "Members"}", fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFFECFDF5),
            border = BorderStroke(0.5.dp, Color(0xFFA7F3D0)),
          ) {
            Text(
              text = "${formatInr(budget.perPersonInr)}/p",
              fontSize = 11.sp,
              color = Color(0xFF047857),
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }

        if (tour.overviewNarrative.isNotBlank()) {
          Text(
            text = tour.overviewNarrative,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 17.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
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
    color = if (selected) accent.copy(alpha = 0.2f) else accent.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, if (selected) accent else accent.copy(alpha = 0.25f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("$count", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = accent)
      Spacer(Modifier.width(5.dp))
      Text(label, style = MaterialTheme.typography.labelSmall)
    }
  }
}
