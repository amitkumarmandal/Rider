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
import androidx.compose.ui.draw.shadow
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
import com.rider.app.core.model.GroupPermissions
import com.rider.app.core.model.GroupRole
import com.rider.app.core.model.Tour
import com.rider.app.core.model.TourListCategory
import com.rider.app.core.model.TourStatus
import com.rider.app.core.model.UserRole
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
  val activeGroup by repository.activeGroup.collectAsState()
  val canCreateTour = GroupPermissions.isGroupAdmin(currentUser, activeGroup)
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
      .background(Color.Transparent),
  ) {
    // Frosted Pearl-White Control Strip
    Surface(
      color = Color.White.copy(alpha = 0.78f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = RiderSpacing.md, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                .background(Color.White.copy(alpha = 0.88f))
                .border(1.dp, ChampagneGlassTokens.GoldBorder, RoundedCornerShape(23.dp))
                .padding(horizontal = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Default.Search, contentDescription = "Search", tint = ChampagneGlassTokens.MutedSlate, modifier = Modifier.size(18.dp))
              BasicTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                textStyle = LocalTextStyle.current.copy(color = ChampagneGlassTokens.HeadingDark, fontSize = 13.5.sp),
                singleLine = true,
                cursorBrush = SolidColor(ChampagneGlassTokens.GoldAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                  if (searchQuery.isEmpty()) Text("Search rides, destination...", color = ChampagneGlassTokens.MutedSlate, fontSize = 13.5.sp)
                  inner()
                },
              )
              if (searchQuery.isNotBlank()) {
                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear", tint = ChampagneGlassTokens.MutedSlate, modifier = Modifier.size(16.dp))
                }
              }
            }

            if (canCreateTour) {
              Box(
                modifier = Modifier
                  .size(46.dp)
                  .shadow(6.dp, CircleShape, ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f))
                  .clip(CircleShape)
                  .background(
                    Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))),
                  )
                  .border(1.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                  .clickable(onClick = onOpenWizard),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Default.Add, contentDescription = "Create Tour", tint = Color(0xFF0F172A), modifier = Modifier.size(22.dp))
              }
            }

            Box(
              modifier = Modifier
                .size(46.dp)
                .shadow(4.dp, CircleShape, ambientColor = ChampagneGlassTokens.ShadowAmbient)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.90f))
                .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, CircleShape)
                .clickable(onClick = onOpenSmartCalendar),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Default.CalendarMonth, contentDescription = "Smart Tour Calendar", tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(21.dp))
            }
          }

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
        HorizontalDivider(thickness = 0.75.dp, color = ChampagneGlassTokens.GoldBorder)
      }
    }

    PullToRefreshBox(
      isRefreshing = isRefreshing,
      onRefresh = {
        scope.launch {
          isRefreshing = true
          repository.attemptFirebaseBackfill()
          delay(250L)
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
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = ChampagneGlassTokens.CardFill,
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text("Total Trips: ${tours.size}", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = if (lifecycleFilter == TourStatus.CANCELLED) ChampagneGlassTokens.DangerBg else Color.Transparent,
                  border = if (lifecycleFilter == TourStatus.CANCELLED) BorderStroke(1.dp, ChampagneGlassTokens.DangerBorder) else null,
                  modifier = if (cancelledCount > 0) {
                    Modifier.clickable {
                      lifecycleFilter = if (lifecycleFilter == TourStatus.CANCELLED) null else TourStatus.CANCELLED
                    }
                  } else Modifier,
                ) {
                  Text(
                    text = "Includes $cancelledCount cancelled",
                    fontSize = 11.5.sp,
                    color = if (lifecycleFilter == TourStatus.CANCELLED) ChampagneGlassTokens.DangerText else ChampagneGlassTokens.MutedSlate,
                    fontWeight = if (lifecycleFilter == TourStatus.CANCELLED) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiFilterTile("Active", activeCount, ChampagneGlassTokens.BronzeGold, lifecycleFilter == TourStatus.ACTIVE, Modifier.weight(1f)) {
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
                onlyMyTours = false
              },
            )
          }
        } else {
          items(filteredTours, key = { it.id }) { tour ->
            EditorialTourCard(
              tour = tour,
              canDelete = canCreateTour,
              onClick = { onOpenTourDetails(tour.id) },
              onShareClick = { shareTextTarget = tour },
              onDeleteClick = { if (canCreateTour) deleteTarget = tour },
            )
          }
        }
      }
    }
  }

  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = Color.White,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Delete \"${target.title}\"?", fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark) },
      text = { Text("This performs a soft delete and cleans up any linked personal expense logs.", color = ChampagneGlassTokens.MutedSlate) },
      confirmButton = {
        Button(
          onClick = {
            scope.launch {
              repository.softDeleteTour(target.id)
              deleteTarget = null
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = RiderCrimson, contentColor = Color.White),
          shape = RoundedCornerShape(999.dp),
        ) { Text("Delete Tour", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = ChampagneGlassTokens.MutedSlate) } },
    )
  }

  shareTextTarget?.let { tour ->
    val formatted = remember(tour) { ShareIntents.formatTourShareText(tour) }
    ModalBottomSheet(
      onDismissRequest = { shareTextTarget = null },
      containerColor = ChampagneGlassTokens.BgTop,
      scrimColor = ChampagneGlassTokens.HeadingDark.copy(alpha = 0.30f),
    ) {
      Column(
        modifier = Modifier.navigationBarsPadding().padding(RiderSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
      ) {
        Text("Share ${tour.title}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.HeadingDark)
        RiderHairlineCard(containerColor = ChampagneGlassTokens.CardBgStrong, elevation = 0.dp) {
          Text(formatted, style = MaterialTheme.typography.bodySmall, color = ChampagneGlassTokens.HeadingDark, modifier = Modifier.padding(RiderSpacing.sm))
        }
        Button(
          onClick = {
            ShareIntents.shareFormattedToWhatsApp(context, formatted)
            shareTextTarget = null
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = ChampagneGlassTokens.GoldAccent,
            contentColor = ChampagneGlassTokens.HeadingDark,
          ),
          shape = RoundedCornerShape(RiderRadii.pill),
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Send via WhatsApp / Share Sheet", fontWeight = FontWeight.Bold) }
      }
    }
  }
}

@Composable
private fun EditorialTourCard(
  tour: Tour,
  canDelete: Boolean,
  onClick: () -> Unit,
  onShareClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val budget = TourPlanningEngine.computeBudgetSummary(tour)
  val (days, _) = TourPlanningEngine.computeDaysNights(tour.startDateIso, tour.endDateIso)
  val joinedCount = tour.members.size
  val capacityCount = tour.capacity.coerceAtLeast(joinedCount)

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

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(22.dp),
    color = Color.White.copy(alpha = 0.86f),
    border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
    shadowElevation = 6.dp,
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
          if (canDelete) {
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
          color = ChampagneGlassTokens.AmberPillBg,
          border = BorderStroke(0.5.dp, ChampagneGlassTokens.GoldBorder),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(13.dp))
            Text(formattedDateRange, fontSize = 11.5.sp, color = ChampagneGlassTokens.HeadingDark, fontWeight = FontWeight.SemiBold)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.85f),
            border = BorderStroke(0.75.dp, ChampagneGlassTokens.GoldBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(Icons.Default.People, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(12.dp))
              Text("$joinedCount/$capacityCount Riders", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ChampagneGlassTokens.HeadingDark)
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
