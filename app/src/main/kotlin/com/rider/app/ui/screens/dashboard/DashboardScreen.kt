package com.rider.app.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.TourStatus
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.StatusPill
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
import com.rider.app.ui.theme.RiderTealDark
import kotlinx.coroutines.delay
import java.time.LocalDate

@Composable
fun DashboardScreen(
  repository: RiderRepository,
  onOpenTourDetails: (String) -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenWizard: () -> Unit,
  onOpenCalendar: () -> Unit,
  onOpenVoting: () -> Unit,
  onOpenMedia: (String?) -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val tours by repository.tours.collectAsState()
  val polls by repository.polls.collectAsState()
  val mediaItems by repository.mediaItems.collectAsState()

  val today = remember { LocalDate.now() }
  val threeMonthsAgo = remember(today) { today.minusMonths(3) }
  val sixMonthsAhead = remember(today) { today.plusMonths(6) }

  val last3MonthsTours = remember(tours, threeMonthsAgo, today) {
    tours.filter { t ->
      runCatching {
        val d = LocalDate.parse(t.startDateIso)
        !d.isBefore(threeMonthsAgo) && d.isBefore(today)
      }.getOrDefault(false)
    }
  }
  val upcoming6MonthsTours = remember(tours, sixMonthsAhead, today) {
    tours.filter { t ->
      t.status != TourStatus.CANCELLED && runCatching {
        val d = LocalDate.parse(t.startDateIso)
        !d.isBefore(today) && !d.isAfter(sixMonthsAhead)
      }.getOrDefault(false)
    }
  }
  val windowTours = remember(last3MonthsTours, upcoming6MonthsTours) {
    (upcoming6MonthsTours + last3MonthsTours).distinctBy { it.id }
  }
  val activeTour = remember(tours) { tours.firstOrNull { it.status == TourStatus.ACTIVE } }

  // Tour-wise shared media slideshow filter
  var selectedMediaTourId by remember { mutableStateOf<String?>(null) }
  val slideItems = remember(mediaItems, selectedMediaTourId) {
    if (selectedMediaTourId == null) mediaItems else mediaItems.filter { it.tourId == selectedMediaTourId }
  }
  var autoSlide by remember { mutableStateOf(true) }
  val pagerState = rememberPagerState(pageCount = { slideItems.size.coerceAtLeast(1) })

  LaunchedEffect(autoSlide, slideItems.size) {
    if (autoSlide && slideItems.size > 1) {
      while (true) {
        delay(3500L)
        val next = (pagerState.currentPage + 1) % slideItems.size
        pagerState.animateScrollToPage(next)
      }
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Header greeting + Quick actions
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(RiderTealDark, RiderTeal)))
            .padding(18.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("Welcome back, ${currentUser?.name?.substringBefore(" ") ?: "Rider"}", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Home Hub: ${currentUser?.homeCity ?: "Pune"} • ${currentUser?.role?.name ?: "MEMBER"}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
              }
              FilledTonalButton(onClick = onOpenWizard) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Plan Tour")
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              AssistChip(
                onClick = onOpenCalendar,
                label = { Text("Smart Calendar", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.CalendarMonth, null, tint = Color.White, modifier = Modifier.size(16.dp)) },
              )
              AssistChip(
                onClick = onOpenVoting,
                label = { Text("${polls.count { !it.isClosed }} Open Polls", color = Color.White) },
                leadingIcon = { Icon(Icons.Default.HowToVote, null, tint = Color.White, modifier = Modifier.size(16.dp)) },
              )
            }
          }
        }
      }
    }

    // Active Live Ride shortcut
    if (activeTour != null) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = RiderEmerald.copy(alpha = 0.14f)),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              BadgeChip("ACTIVE TOUR", RiderEmerald, Color.White)
              Spacer(Modifier.height(4.dp))
              Text(activeTour.title, fontWeight = FontWeight.Bold)
              Text("${activeTour.origin} → ${activeTour.destination} • ${activeTour.members.size} riders", style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = { onOpenLiveRide(activeTour.id) }) {
              Icon(Icons.Default.Navigation, null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Live Ride")
            }
          }
        }
      }
    }

    // Last 3 & Upcoming 6 Month Tour Summary
    item {
      Text("Tour Summary (Last 3M & Next 6M)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      Spacer(Modifier.height(8.dp))
      val totalKm = windowTours.sumOf { it.distanceKm }
      val totalEst = windowTours.sumOf { TourPlanningEngine.computeBudgetSummary(it).perPersonInr }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SummaryStatTile("Last 3M", "${last3MonthsTours.size} tours", Modifier.weight(1f), RiderTeal)
        SummaryStatTile("Next 6M", "${upcoming6MonthsTours.size} tours", Modifier.weight(1f), RiderAmber)
        SummaryStatTile("Distance", "$totalKm km", Modifier.weight(1f), RiderEmerald)
      }
      Spacer(Modifier.height(8.dp))
      Text(
        "Est. combined per-rider budget across window: ${formatInr(totalEst)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Horizontal tour cards in 9-month window
    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(windowTours, key = { it.id }) { tour ->
          val budget = TourPlanningEngine.computeBudgetSummary(tour)
          ElevatedCard(
            onClick = { onOpenTourDetails(tour.id) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.width(240.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StatusPill(tour.status)
                Text("${tour.distanceKm} km", style = MaterialTheme.typography.labelSmall)
              }
              Text(tour.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text("${tour.origin} → ${tour.destination}", style = MaterialTheme.typography.bodySmall)
              Text("${tour.startDateIso} • ${formatInr(budget.perPersonInr)}/pax", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }

    // Tour-wise Shared Media Slideshow
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Tour Media Slideshow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { autoSlide = !autoSlide }) {
            Icon(if (autoSlide) Icons.Default.PauseCircle else Icons.Default.PlayCircle, contentDescription = "Toggle slideshow")
          }
          TextButton(onClick = { onOpenMedia(selectedMediaTourId) }) {
            Text("Open Media")
          }
        }
      }

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = selectedMediaTourId == null,
            onClick = { selectedMediaTourId = null },
            label = { Text("All Tours") },
          )
        }
        items(tours, key = { "mchip_${it.id}" }) { t ->
          FilterChip(
            selected = selectedMediaTourId == t.id,
            onClick = { selectedMediaTourId = t.id },
            label = { Text(t.destination) },
          )
        }
      }
      Spacer(Modifier.height(8.dp))

      if (slideItems.isEmpty()) {
        Card(modifier = Modifier.fillMaxWidth().height(160.dp)) {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No shared media for this tour yet. Tap Open Media to upload!")
          }
        }
      } else {
        HorizontalPager(
          state = pagerState,
          modifier = Modifier.fillMaxWidth().height(210.dp),
        ) { page ->
          val item = slideItems[page]
          val baseColor = Color(item.accentColorHex)
          Card(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
              .fillMaxSize()
              .clickable { onOpenMedia(item.tourId) },
          ) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(listOf(baseColor, Color(0xFF0F172A))))
                .padding(16.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                BadgeChip(item.tourTitle, Color.Black.copy(alpha = 0.45f), Color.White)
                BadgeChip(
                  label = if (item.isVideo) "VIDEO" else "PHOTO",
                  containerColor = if (item.isVideo) RiderAmber else RiderEmerald,
                  contentColor = Color.White,
                )
              }
              Icon(
                imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.PhotoCamera,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.25f),
                modifier = Modifier.size(72.dp).align(Alignment.Center),
              )
              Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(item.caption.ifBlank { item.fileName }, color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                  "📍 ${item.locationLabel} • By ${item.memberName} (${item.providerType.name})",
                  color = Color.White.copy(alpha = 0.85f),
                  style = MaterialTheme.typography.bodySmall,
                )
              }
            }
          }
        }
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          repeat(slideItems.size) { idx ->
            val selected = pagerState.currentPage == idx
            Box(
              modifier = Modifier
                .padding(horizontal = 3.dp)
                .size(if (selected) 8.dp else 6.dp)
                .clip(CircleShape)
                .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryStatTile(title: String, value: String, modifier: Modifier, accent: Color) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = 0.12f),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
      Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
  }
}
