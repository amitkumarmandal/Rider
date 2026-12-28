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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.TourStatus
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.*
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
  val isCompactWidth = LocalConfiguration.current.screenWidthDp < 600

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
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.lg),
  ) {
    // Editorial Hero Banner aligned with my-planner Indigo/Violet gradient
    item {
      RiderHairlineCard(
        radius = RiderRadii.xl,
        borderColor = PrimaryIndigo.copy(alpha = 0.25f),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(PrimaryIndigo, SecondaryViolet)))
            .padding(RiderSpacing.lg),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  "Welcome back, ${currentUser?.name?.substringBefore(" ") ?: "Rider"}",
                  color = Color.White,
                  style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(RiderSpacing.xxs))
                Text(
                  "${currentUser?.homeCity ?: "Pune"} Hub • ${currentUser?.role?.name ?: "MEMBER"}",
                  color = Color.White.copy(alpha = 0.85f),
                  style = MaterialTheme.typography.bodySmall,
                )
              }
              Button(
                onClick = onOpenWizard,
                shape = RoundedCornerShape(RiderRadii.pill),
                colors = ButtonDefaults.buttonColors(containerColor = ActionOrange, contentColor = Color.White),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(RiderSpacing.xxs))
                Text("Plan Tour")
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              Surface(
                onClick = onOpenCalendar,
                shape = RoundedCornerShape(RiderRadii.pill),
                color = Color.White.copy(alpha = 0.14f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Default.CalendarMonth, null, tint = Color.White, modifier = Modifier.size(15.dp))
                  Text("Smart Calendar", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
              }
              Surface(
                onClick = onOpenVoting,
                shape = RoundedCornerShape(RiderRadii.pill),
                color = Color.White.copy(alpha = 0.14f),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Default.HowToVote, null, tint = Color.White, modifier = Modifier.size(15.dp))
                  Text("${polls.count { !it.isClosed }} Open Polls", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }
    }

    // Skeleton while initial seed loads
    if (currentUser == null && tours.isEmpty()) {
      item { RiderSkeletonCard(height = 96.dp) }
      item { RiderSkeletonCard(height = 140.dp) }
    } else {
      // Active Live Ride shortcut
      if (activeTour != null) {
        item {
          RiderHairlineCard(
            onClick = { onOpenLiveRide(activeTour.id) },
            containerColor = RiderEmerald.copy(alpha = 0.08f),
            borderColor = RiderEmerald.copy(alpha = 0.35f),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BadgeChip("LIVE CONVOY READY", RiderEmerald, Color.White)
                Text(activeTour.title, style = MaterialTheme.typography.titleMedium)
                Text(
                  "${activeTour.origin} → ${activeTour.destination} • ${activeTour.members.size} riders",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.width(RiderSpacing.sm))
              Button(
                onClick = { onOpenLiveRide(activeTour.id) },
                shape = RoundedCornerShape(RiderRadii.pill),
                colors = ButtonDefaults.buttonColors(containerColor = RiderEmerald),
              ) {
                Icon(Icons.Default.Navigation, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Live Ride")
              }
            }
          }
        }
      }

      // Last 3 & Upcoming 6 Month Tour Summary
      item {
        val totalKm = windowTours.sumOf { it.distanceKm }
        val totalEst = windowTours.sumOf { TourPlanningEngine.computeBudgetSummary(it).perPersonInr }
        RiderSectionHeader(
          title = "Tour Horizon",
          subtitle = "Last 3 months & next 6 months • Per-rider est. ${formatInr(totalEst)}",
        )
        Spacer(Modifier.height(RiderSpacing.sm))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
        ) {
          SummaryStatTile("Last 3M", "${last3MonthsTours.size} trips", Modifier.weight(1f), MaterialTheme.colorScheme.primary)
          SummaryStatTile("Next 6M", "${upcoming6MonthsTours.size} trips", Modifier.weight(1f), RiderAmber)
          SummaryStatTile("Distance", "$totalKm km", Modifier.weight(1f), RiderEmerald)
        }
      }

      // Horizontal tour cards in 9-month window
      item {
        if (windowTours.isEmpty()) {
          RiderEmptyState(
            icon = Icons.Default.TwoWheeler,
            title = "No tours in the 9-month window",
            subtitle = "Use Smart Calendar or the 5-step Wizard to schedule your next ride.",
            ctaLabel = "Create First Tour",
            onCtaClick = onOpenWizard,
          )
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            items(windowTours, key = { it.id }) { tour ->
              val budget = TourPlanningEngine.computeBudgetSummary(tour)
              RiderHairlineCard(
                onClick = { onOpenTourDetails(tour.id) },
                modifier = Modifier.width(if (isCompactWidth) 252.dp else 280.dp),
              ) {
                Column(
                  modifier = Modifier.padding(RiderSpacing.md),
                  verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    StatusPill(tour.status)
                    Text(
                      "${tour.distanceKm} km",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(tour.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(
                    "${tour.origin} → ${tour.destination}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  RiderDivider()
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(tour.startDateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${formatInr(budget.perPersonInr)}/pax", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                  }
                }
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
          RiderSectionHeader(title = "Tour Media Slideshow", modifier = Modifier.weight(1f))
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { autoSlide = !autoSlide }) {
              Icon(
                if (autoSlide) Icons.Default.PauseCircleOutline else Icons.Default.PlayCircleOutline,
                contentDescription = if (autoSlide) "Pause slideshow" else "Play slideshow",
              )
            }
            TextButton(onClick = { onOpenMedia(selectedMediaTourId) }) {
              Text("Gallery")
            }
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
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
        Spacer(Modifier.height(RiderSpacing.sm))

        if (slideItems.isEmpty()) {
          RiderEmptyState(
            icon = Icons.Default.PhotoLibrary,
            title = "No shared media yet",
            subtitle = "Upload tour photos or videos to see them featured in the dashboard slideshow.",
            ctaLabel = "Open Media Hub",
            onCtaClick = { onOpenMedia(selectedMediaTourId) },
          )
        } else {
          HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().height(216.dp),
          ) { page ->
            val item = slideItems[page]
            val baseColor = Color(item.accentColorHex)
            RiderHairlineCard(
              onClick = { onOpenMedia(item.tourId) },
              radius = RiderRadii.xl,
              modifier = Modifier.fillMaxSize(),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Brush.linearGradient(listOf(baseColor, Color(0xFF090D16))))
                  .padding(RiderSpacing.md),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  BadgeChip(item.tourTitle, Color.Black.copy(alpha = 0.5f), Color.White)
                  BadgeChip(
                    label = if (item.isVideo) "VIDEO" else "PHOTO",
                    containerColor = if (item.isVideo) RiderAmber else RiderEmerald,
                    contentColor = Color.White,
                  )
                }
                Icon(
                  imageVector = if (item.isVideo) Icons.Default.Videocam else Icons.Default.PhotoCamera,
                  contentDescription = null,
                  tint = Color.White.copy(alpha = 0.22f),
                  modifier = Modifier.size(68.dp).align(Alignment.Center),
                )
                Column(modifier = Modifier.align(Alignment.BottomStart), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(item.caption.ifBlank { item.fileName }, color = Color.White, style = MaterialTheme.typography.titleMedium)
                  Text(
                    "${item.locationLabel} • By ${item.memberName}",
                    color = Color.White.copy(alpha = 0.84f),
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
              }
            }
          }
          Spacer(Modifier.height(RiderSpacing.xs))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
          ) {
            repeat(slideItems.size) { idx ->
              val selected = pagerState.currentPage == idx
              Box(
                modifier = Modifier
                  .padding(horizontal = 3.dp)
                  .height(6.dp)
                  .width(if (selected) 18.dp else 6.dp)
                  .clip(CircleShape)
                  .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryStatTile(title: String, value: String, modifier: Modifier, accent: Color) {
  RiderHairlineCard(
    modifier = modifier,
    containerColor = MaterialTheme.colorScheme.surface,
    radius = RiderRadii.md,
  ) {
    Column(modifier = Modifier.padding(RiderSpacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(title, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.SemiBold)
      Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
  }
}
