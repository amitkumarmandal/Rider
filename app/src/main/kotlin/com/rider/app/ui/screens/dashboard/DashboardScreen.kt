package com.rider.app.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.TourStatus
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale

@Composable
fun DashboardScreen(
  repository: RiderRepository,
  onOpenTourDetails: (String) -> Unit,
  onOpenLiveRide: (String) -> Unit,
  onOpenWizard: () -> Unit,
  onOpenCalendar: () -> Unit,
  onOpenChat: () -> Unit,
  onOpenMedia: (String?) -> Unit,
) {
  val currentUser by repository.currentUser.collectAsState()
  val taggedGroupTours by repository.taggedGroupTours.collectAsState()
  val tours by repository.tours.collectAsState()
  val mediaItems by repository.mediaItems.collectAsState()

  val today = remember { LocalDate.now() }
  val threeMonthsAgo = remember(today) { today.minusMonths(3) }
  val sixMonthsAhead = remember(today) { today.plusMonths(6) }

  val last3MonthsTours = remember(taggedGroupTours, threeMonthsAgo, today) {
    taggedGroupTours.filter { item ->
      runCatching {
        val d = LocalDate.parse(item.tour.startDateIso)
        !d.isBefore(threeMonthsAgo) && d.isBefore(today)
      }.getOrDefault(false)
    }
  }
  val upcoming6MonthsTours = remember(taggedGroupTours, sixMonthsAhead, today) {
    taggedGroupTours.filter { item ->
      item.tour.status != TourStatus.CANCELLED && runCatching {
        val d = LocalDate.parse(item.tour.startDateIso)
        !d.isBefore(today) && !d.isAfter(sixMonthsAhead)
      }.getOrDefault(false)
    }
  }
  val windowTours = remember(last3MonthsTours, upcoming6MonthsTours) {
    (upcoming6MonthsTours + last3MonthsTours).distinctBy { "${it.group.id}_${it.tour.id}" }
  }
  val activeTour = remember(taggedGroupTours) { taggedGroupTours.firstOrNull { it.tour.status == TourStatus.ACTIVE } }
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
      .background(Color.Transparent),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    if (currentUser == null && tours.isEmpty()) {
      item { RiderSkeletonCard(height = 110.dp) }
      item { RiderSkeletonCard(height = 150.dp) }
    } else {
      // 1. Metallic Champagne-Gold Tour Summary Card (Last 3M & Next 6M)
      item {
        val totalKm = windowTours.sumOf { it.tour.distanceKm }
        val avgPerPerson =
          if (windowTours.isEmpty()) 0
          else windowTours.sumOf { TourPlanningEngine.computeBudgetSummary(it.tour).perPersonInr } / windowTours.size

        val cardShape = RoundedCornerShape(22.dp)
        Surface(
          shape = cardShape,
          color = Color.Transparent,
          border = BorderStroke(1.2.dp, ChampagneGlassTokens.GoldBorderStrong),
          shadowElevation = 6.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(
                  listOf(
                    Color(0xFFFAF0D7),
                    Color(0xFFF3DCA4),
                    Color(0xFFE6C27A),
                  ),
                ),
              )
              .padding(14.dp),
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Tour Summary (Last 3M & Next 6M)",
                  color = Color(0xFF0F172A),
                  fontSize = 15.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "${windowTours.size} Tours",
                  color = Color(0xFF334155),
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SummaryMetricTile("Past 3M", "${last3MonthsTours.size}", Icons.Default.History, Modifier.weight(1f))
                SummaryMetricTile("Next 6M", "${upcoming6MonthsTours.size}", Icons.Default.CalendarMonth, Modifier.weight(1f))
                SummaryMetricTile("Distance", "%,d km".format(Locale.ENGLISH, totalKm), Icons.Default.Route, Modifier.weight(1f))
                SummaryMetricTile("Per Rider", formatInr(avgPerPerson), Icons.Default.Payments, Modifier.weight(1f))
              }
            }
          }
        }
      }

      // 2. Upcoming / Active Expedition Card
      if (nextUpcomingTour != null) {
        item {
          val tour = nextUpcomingTour.tour
          val grp = nextUpcomingTour.group
          val isLive = tour.status == TourStatus.ACTIVE
          val daysAway = runCatching {
            ChronoUnit.DAYS.between(today, LocalDate.parse(tour.startDateIso)).toInt()
          }.getOrDefault(0)
          val spotlightBadge = when {
            isLive -> "ACTIVE CONVOY"
            daysAway == 0 -> "STARTS TODAY"
            daysAway == 1 -> "STARTS TOMORROW"
            daysAway > 1 -> "IN $daysAway DAYS"
            else -> tour.status.displayName.uppercase()
          }

          Surface(
            onClick = {
              repository.switchActiveGroup(grp.id)
              onOpenTourDetails(tour.id)
            },
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.88f),
            border = BorderStroke(
              1.dp,
              if (isLive) RiderEmerald.copy(alpha = 0.55f) else ChampagneGlassTokens.GoldBorder,
            ),
            shadowElevation = 5.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLive) RiderEmerald else Color(0xFFF5D49B).copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, if (isLive) RiderEmerald else ChampagneGlassTokens.GoldBorderStrong),
                  ) {
                    Text(
                      text = spotlightBadge,
                      fontSize = 10.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isLive) Color.White else ChampagneGlassTokens.BronzeGold,
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.5.dp),
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFFAF6EE),
                    border = BorderStroke(0.75.dp, ChampagneGlassTokens.GoldBorder),
                  ) {
                    Text(
                      text = grp.name,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Medium,
                      color = ChampagneGlassTokens.BronzeGold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.5.dp),
                    )
                  }
                }
                Text(
                  text = tour.title,
                  fontSize = 16.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF0F172A),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${tour.origin} → ${tour.destination} • ${tour.startDateIso}",
                  fontSize = 12.5.sp,
                  color = ChampagneGlassTokens.MutedSlate,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(10.dp))
              if (isLive) {
                Button(
                  onClick = {
                    repository.switchActiveGroup(grp.id)
                    onOpenLiveRide(tour.id)
                  },
                  shape = RoundedCornerShape(999.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = RiderEmerald, contentColor = Color.White),
                ) {
                  Icon(Icons.Default.Navigation, null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(5.dp))
                  Text("Live Ride", fontWeight = FontWeight.Bold)
                }
              } else {
                GlossyGoldPillButton(
                  label = "Open",
                  onClick = {
                    repository.switchActiveGroup(grp.id)
                    onOpenTourDetails(tour.id)
                  },
                )
              }
            }
          }
        }
      }

      // 3. Tagged Group Tours
      item {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "Tagged Group Tours (${windowTours.size})",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
          )
          Text(
            text = "Tours across your assigned Rider Groups",
            fontSize = 12.5.sp,
            color = ChampagneGlassTokens.MutedSlate,
          )
        }
        Spacer(Modifier.height(10.dp))
        if (windowTours.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            RiderEmptyState(
              icon = Icons.Default.TwoWheeler,
              title = "No tours in the 9-month window",
              subtitle = "Open Create Tour from the left side menu or explore bridge windows in Smart Calendar.",
              ctaLabel = "Open Smart Calendar",
              onCtaClick = onOpenCalendar,
            )
          }
        } else {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            items(windowTours, key = { "${it.group.id}_${it.tour.id}" }) { item ->
              val tour = item.tour
              val grp = item.group
              val budget = TourPlanningEngine.computeBudgetSummary(tour)
              val cardModifier = if (windowTours.size == 1) {
                Modifier.fillParentMaxWidth()
              } else {
                Modifier.width(305.dp)
              }

              Surface(
                onClick = {
                  repository.switchActiveGroup(grp.id)
                  onOpenTourDetails(tour.id)
                },
                shape = RoundedCornerShape(20.dp),
                color = Color.White.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                shadowElevation = 5.dp,
                modifier = cardModifier,
              ) {
                Column(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  // Top Badges Row: Status (Planning) left + Distance (643 km) right
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFF5D49B).copy(alpha = 0.40f),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    ) {
                      Text(
                        text = tour.status.displayName,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ChampagneGlassTokens.BronzeGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                      )
                    }
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFF5D49B).copy(alpha = 0.35f),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                    ) {
                      Text(
                        text = "${tour.distanceKm} km",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF6B4F1D),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                      )
                    }
                  }

                  // Route & Group Row
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(Icons.Default.Route, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    Text(
                      text = "${tour.origin} → ${tour.destination}",
                      fontSize = 13.5.sp,
                      fontWeight = FontWeight.Medium,
                      color = Color(0xFF334155),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFFAF6EE),
                      border = BorderStroke(0.75.dp, ChampagneGlassTokens.GoldBorder),
                    ) {
                      Text(
                        text = grp.name,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ChampagneGlassTokens.BronzeGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      )
                    }
                  }

                  // Tour Title
                  Text(
                    text = tour.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )

                  // Bottom Date & Per-Rider Rate Row
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = tour.startDateIso,
                      fontSize = 12.5.sp,
                      color = ChampagneGlassTokens.MutedSlate,
                    )
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFF5D49B).copy(alpha = 0.40f),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    ) {
                      Text(
                        text = "${formatInr(budget.perPersonInr)}/p",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChampagneGlassTokens.BronzeGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      // 4. Tour Media Slideshow
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Tour Media Slideshow",
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            modifier = Modifier.weight(1f),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              onClick = { autoSlide = !autoSlide },
              shape = CircleShape,
              color = Color.White.copy(alpha = 0.88f),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
              shadowElevation = 2.dp,
              modifier = Modifier.size(30.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (autoSlide) Icons.Default.Pause else Icons.Default.PlayArrow,
                  contentDescription = if (autoSlide) "Pause slideshow" else "Play slideshow",
                  tint = ChampagneGlassTokens.BronzeGold,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            Text(
              text = "Gallery",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = ChampagneGlassTokens.BronzeGold,
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenMedia(selectedMediaTourId) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
            )
          }
        }

        if (tours.isNotEmpty()) {
          Spacer(Modifier.height(6.dp))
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
        }
        Spacer(Modifier.height(8.dp))

        if (slideItems.isEmpty()) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.White.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            RiderEmptyState(
              icon = Icons.Default.PhotoLibrary,
              title = "No shared media yet",
              subtitle = "Upload tour photos or videos in Media Hub to see them featured here.",
              ctaLabel = "Open Media Hub",
              onCtaClick = { onOpenMedia(selectedMediaTourId) },
            )
          }
        } else {
          HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().height(210.dp),
          ) { page ->
            val item = slideItems[page]
            val baseColor = Color(item.accentColorHex)
            Surface(
              onClick = { onOpenMedia(item.tourId) },
              shape = RoundedCornerShape(22.dp),
              border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
              shadowElevation = 4.dp,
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
                  .background(if (selected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryMetricTile(
  label: String,
  value: String,
  icon: ImageVector,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = Color.White.copy(alpha = 0.78f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.90f)),
    shadowElevation = 2.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(icon, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
      Text(
        text = value,
        color = Color(0xFF0F172A),
        fontSize = 14.5.sp,
        fontWeight = FontWeight.ExtraBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = label,
        color = ChampagneGlassTokens.MutedSlate,
        fontSize = 10.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun GlossyGoldPillButton(
  label: String,
  onClick: () -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(120), label = "dashOpenScale")
  val shape = RoundedCornerShape(999.dp)
  Box(
    modifier = Modifier
      .height(40.dp)
      .graphicsLayer { scaleX = scale; scaleY = scale }
      .shadow(
        elevation = 5.dp,
        shape = shape,
        ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
        spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
      )
      .clip(shape)
      .background(Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))))
      .border(
        1.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color(0xFFB45309).copy(alpha = 0.45f))),
        shape,
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button,
        onClick = onClick,
      )
      .padding(horizontal = 18.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = Color(0xFF0F172A),
      fontSize = 14.sp,
      fontWeight = FontWeight.Bold,
    )
  }
}
