package com.rider.app.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.TourStatus
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Locale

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

  val greeting = remember {
    val hour = LocalTime.now().hour
    when {
      hour < 12 -> "Good morning"
      hour < 17 -> "Good afternoon"
      else -> "Good evening"
    }
  }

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
  val nextUpcomingTour = remember(upcoming6MonthsTours, activeTour) {
    activeTour ?: upcoming6MonthsTours.firstOrNull()
  }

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
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    // User-friendly Editorial Greeting & Quick Shortcuts (no "+ Plan Tour" button)
    item {
      RiderHairlineCard(radius = RiderRadii.xl, elevation = 1.dp) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
          verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                "$greeting, ${currentUser?.name?.substringBefore(" ") ?: "Rider"}",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                "${currentUser?.homeCity ?: "Pune"} Hub • ${currentUser?.defaultBikeModel?.ifBlank { "Club Member" } ?: "Club Member"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            BadgeChip(
              label = currentUser?.role?.name ?: "MEMBER",
              containerColor = PrimaryIndigo.copy(alpha = 0.12f),
              contentColor = PrimaryIndigo,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs),
          ) {
            DashboardQuickPill(
              icon = Icons.Default.CalendarMonth,
              label = "Holiday Windows",
              accent = PrimaryIndigo,
              modifier = Modifier.weight(1f),
              onClick = onOpenCalendar,
            )
            DashboardQuickPill(
              icon = Icons.Default.HowToVote,
              label = "${polls.count { !it.isClosed }} Active Polls",
              accent = ActionOrange,
              modifier = Modifier.weight(1f),
              onClick = onOpenVoting,
            )
          }
        }
      }
    }

    if (currentUser == null && tours.isEmpty()) {
      item { RiderSkeletonCard(height = 110.dp) }
      item { RiderSkeletonCard(height = 150.dp) }
    } else {
      // 4-Chip Gradient Summary Header (Last 3M & Next 6M) matching my-planner aesthetic
      item {
        val totalKm = windowTours.sumOf { it.distanceKm }
        val avgPerPerson =
          if (windowTours.isEmpty()) 0
          else windowTours.sumOf { TourPlanningEngine.computeBudgetSummary(it).perPersonInr } / windowTours.size

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(RiderRadii.xl))
            .background(Brush.horizontalGradient(listOf(PrimaryIndigo, SecondaryViolet)))
            .padding(RiderSpacing.md),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                "Tour Summary (Last 3M & Next 6M)",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
              )
              Text(
                "${windowTours.size} Tours",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.labelMedium,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              SummaryMetricChip("Past 3M", "${last3MonthsTours.size}", Icons.Default.History, Modifier.weight(1f))
              SummaryMetricChip("Next 6M", "${upcoming6MonthsTours.size}", Icons.Default.Upcoming, Modifier.weight(1f))
              SummaryMetricChip("Distance", "%,d km".format(Locale.ENGLISH, totalKm), Icons.Default.Route, Modifier.weight(1f))
              SummaryMetricChip("Avg/Pax", formatInr(avgPerPerson), Icons.Default.Payments, Modifier.weight(1f))
            }
          }
        }
      }

      // Active / Next Tour Spotlight
      if (nextUpcomingTour != null) {
        item {
          val isLive = nextUpcomingTour.status == TourStatus.ACTIVE
          val daysAway = runCatching {
            ChronoUnit.DAYS.between(today, LocalDate.parse(nextUpcomingTour.startDateIso)).toInt()
          }.getOrDefault(0)
          val spotlightBadge = when {
            isLive -> "ACTIVE CONVOY"
            daysAway == 0 -> "STARTS TODAY"
            daysAway == 1 -> "STARTS TOMORROW"
            daysAway > 1 -> "IN $daysAway DAYS"
            else -> nextUpcomingTour.status.displayName.uppercase()
          }

          RiderHairlineCard(
            onClick = { onOpenTourDetails(nextUpcomingTour.id) },
            containerColor = MaterialTheme.colorScheme.surface,
            borderColor = if (isLive) RiderEmerald.copy(alpha = 0.45f) else PrimaryIndigo.copy(alpha = 0.25f),
            elevation = 2.dp,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(RiderSpacing.md),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BadgeChip(
                  label = spotlightBadge,
                  containerColor = if (isLive) RiderEmerald else PrimaryIndigo.copy(alpha = 0.14f),
                  contentColor = if (isLive) Color.White else PrimaryIndigo,
                )
                Text(nextUpcomingTour.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  "${nextUpcomingTour.origin} → ${nextUpcomingTour.destination} • ${nextUpcomingTour.startDateIso}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.width(RiderSpacing.sm))
              if (isLive) {
                Button(
                  onClick = { onOpenLiveRide(nextUpcomingTour.id) },
                  shape = RoundedCornerShape(RiderRadii.pill),
                  colors = ButtonDefaults.buttonColors(containerColor = RiderEmerald),
                ) {
                  Icon(Icons.Default.Navigation, null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Live Ride")
                }
              } else {
                FilledTonalButton(
                  onClick = { onOpenTourDetails(nextUpcomingTour.id) },
                  shape = RoundedCornerShape(RiderRadii.pill),
                ) { Text("Open") }
              }
            }
          }
        }
      }

      // Upcoming & Recent Tours Carousel
      item {
        RiderSectionHeader(
          title = "Recent & Upcoming Tours",
          subtitle = "Tap a tour card to view itinerary, map & ledger",
        )
        Spacer(Modifier.height(RiderSpacing.xs))
        if (windowTours.isEmpty()) {
          RiderEmptyState(
            icon = Icons.Default.TwoWheeler,
            title = "No tours in the 9-month window",
            subtitle = "Open Create Tour from the left side menu or explore bridge windows in Smart Calendar.",
            ctaLabel = "Open Smart Calendar",
            onCtaClick = onOpenCalendar,
          )
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            items(windowTours, key = { it.id }) { tour ->
              val budget = TourPlanningEngine.computeBudgetSummary(tour)
              RiderHairlineCard(
                onClick = { onOpenTourDetails(tour.id) },
                elevation = 2.dp,
                modifier = Modifier.width(if (isCompactWidth) 254.dp else 280.dp),
              ) {
                Column {
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(76.dp)
                      .background(Brush.linearGradient(listOf(Color(tour.coverGradientStartHex), Color(tour.coverGradientEndHex))))
                      .padding(RiderSpacing.sm),
                  ) {
                    StatusPill(tour.status, modifier = Modifier.align(Alignment.TopStart))
                    Text(
                      "${tour.distanceKm} km",
                      color = Color.White,
                      style = MaterialTheme.typography.labelSmall,
                      modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                    Text(
                      "${tour.origin} → ${tour.destination}",
                      color = Color.White,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.SemiBold,
                      modifier = Modifier.align(Alignment.BottomStart),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Column(
                    modifier = Modifier.padding(RiderSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Text(tour.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(tour.startDateIso, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                      Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(0.5.dp, Color(0xFFA7F3D0)),
                      ) {
                        Text(
                          "${formatInr(budget.perPersonInr)}/p",
                          fontSize = 11.sp,
                          fontWeight = FontWeight.SemiBold,
                          color = Color(0xFF047857),
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                      }
                    }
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
        Spacer(Modifier.height(RiderSpacing.xs))

        if (slideItems.isEmpty()) {
          RiderEmptyState(
            icon = Icons.Default.PhotoLibrary,
            title = "No shared media yet",
            subtitle = "Upload tour photos or videos in Media Hub to see them featured here.",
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
              elevation = 3.dp,
              modifier = Modifier.fillMaxSize(),
            ) {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(Brush.linearGradient(listOf(baseColor, Color(0xFF0F172A))))
                  .padding(RiderSpacing.md),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  BadgeChip(item.tourTitle, Color.Black.copy(alpha = 0.5f), Color.White)
                  BadgeChip(
                    label = if (item.isVideo) "VIDEO" else "PHOTO",
                    containerColor = if (item.isVideo) ActionOrange else RiderEmerald,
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
                    color = Color.White.copy(alpha = 0.85f),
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
                  .background(if (selected) PrimaryIndigo else MaterialTheme.colorScheme.outlineVariant),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DashboardQuickPill(
  icon: ImageVector,
  label: String,
  accent: Color,
  modifier: Modifier,
  onClick: () -> Unit,
) {
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(RiderRadii.md))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(RiderRadii.md),
    color = accent.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.22f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = RiderSpacing.sm, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun SummaryMetricChip(
  label: String,
  value: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(Color.White.copy(alpha = 0.18f))
      .padding(horizontal = 4.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
    Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, maxLines = 1)
  }
}
