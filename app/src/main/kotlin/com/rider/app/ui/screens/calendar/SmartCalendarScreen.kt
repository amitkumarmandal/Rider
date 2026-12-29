package com.rider.app.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rider.app.core.domain.SmartCalendarEngine
import com.rider.app.core.model.RegionalHoliday
import com.rider.app.core.model.SmartWindow
import com.rider.app.core.model.Tour
import com.rider.app.core.model.WindowType
import com.rider.app.core.model.WorkSchedule
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.RiderDivider
import com.rider.app.ui.components.RiderEmptyState
import com.rider.app.ui.components.RiderHairlineCard
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.AccentTeal
import com.rider.app.ui.theme.ActionOrange
import com.rider.app.ui.theme.PrimaryIndigo
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSlate
import com.rider.app.ui.theme.RiderSpacing
import com.rider.app.ui.theme.SecondaryViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private enum class CalendarDayRole { HOLIDAY, WEEKEND, LEAVE, NORMAL }

private data class DayScheduleEntry(
  val date: LocalDate,
  val dayLabel: String,
  val badgeText: String,
  val description: String,
  val role: CalendarDayRole,
)

@Composable
fun SmartCalendarScreen(
  repository: RiderRepository,
  onPlanTourFromWindow: (origin: String, destination: String, startIso: String, endIso: String) -> Unit,
  onOpenTourDetails: (String) -> Unit = {},
  onProposePollFromWindow: ((origin: String, destination: String, startIso: String, endIso: String) -> Unit)? = null,
) {
  val holidays by repository.holidays.collectAsState()
  val tours by repository.tours.collectAsState()
  val currentUser by repository.currentUser.collectAsState()
  val scope = rememberCoroutineScope()

  val regions = remember {
    listOf(
      "IN-WB" to "Kolkata (Default)",
      "IN-MH" to "Maharashtra",
      "IN-KA" to "Karnataka",
      "IN-DL" to "Delhi NCR",
      "IN-GJ" to "Gujarat",
      "IN-RJ" to "Rajasthan",
      "IN-ALL" to "Pan-India",
    )
  }

  var selectedRegion by remember { mutableStateOf("IN-WB") }
  var schedule by remember { mutableStateOf(WorkSchedule.FIVE_DAY) }
  var customOffDays by remember { mutableStateOf(setOf(DayOfWeek.SUNDAY)) }
  val departureCity = remember(selectedRegion) {
    when (selectedRegion) {
      "IN-WB", "IN-ALL" -> "Kolkata"
      "IN-MH" -> "Pune"
      "IN-KA" -> "Bengaluru"
      "IN-DL" -> "Delhi"
      "IN-GJ" -> "Mumbai"
      "IN-RJ" -> "Jaipur"
      else -> "Kolkata"
    }
  }

  val today = remember { LocalDate.now() }
  var activeYear by remember { mutableIntStateOf(today.year) }
  var selectedMonth by remember { mutableIntStateOf(today.monthValue) }
  var selectedDate by remember { mutableStateOf(today) }
  var showAllMonths by remember { mutableStateOf(false) }
  var showMonthGrid by remember { mutableStateOf(true) }
  var showSettingsDialog by remember { mutableStateOf(false) }
  var isAnalyzing by remember { mutableStateOf(false) }
  val selectedDestinations = remember { mutableStateMapOf<String, String>() }

  val regionName = remember(selectedRegion) {
    when (selectedRegion) {
      "IN-WB" -> "Kolkata"
      else -> regions.firstOrNull { it.first == selectedRegion }?.second ?: "Kolkata"
    }
  }

  val regionHolidays = remember(holidays, selectedRegion) {
    holidays.filter { it.regionCode == "IN-ALL" || it.regionCode == selectedRegion }
  }

  val holidaysByDate = remember(regionHolidays) {
    regionHolidays.mapNotNull { h ->
      runCatching { LocalDate.parse(h.dateIso) to h }.getOrNull()
    }.groupBy({ it.first }, { it.second })
  }

  val toursByDate = remember(tours) {
    val map = mutableMapOf<LocalDate, MutableList<Tour>>()
    for (tour in tours) {
      val s = runCatching { LocalDate.parse(tour.startDateIso) }.getOrNull() ?: continue
      val e = runCatching { LocalDate.parse(tour.endDateIso) }.getOrNull() ?: s
      var d = s
      while (!d.isAfter(e)) {
        map.getOrPut(d) { mutableListOf() }.add(tour)
        d = d.plusDays(1)
      }
    }
    map
  }

  val smartWindows = remember(holidays, selectedRegion, schedule, customOffDays, departureCity, activeYear) {
    SmartCalendarEngine.findSmartWindows(
      holidays = holidays,
      regionCode = selectedRegion,
      schedule = schedule,
      paidLeaveQuota = 2,
      departureCity = departureCity,
      year = activeYear,
      customOffDays = customOffDays,
    )
  }

  val bridgeLeaveDates = remember(smartWindows) {
    smartWindows
      .flatMap { it.suggestedLeaveDatesIso }
      .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
      .toSet()
  }

  val filteredWindows = remember(smartWindows, selectedMonth, showAllMonths) {
    if (showAllMonths) smartWindows
    else smartWindows.filter { win ->
      val start = runCatching { LocalDate.parse(win.startDateIso) }.getOrNull()
      val end = runCatching { LocalDate.parse(win.endDateIso) }.getOrNull()
      (start?.monthValue == selectedMonth) || (end?.monthValue == selectedMonth)
    }
  }

  val visibleHolidays = remember(regionHolidays, selectedMonth, showAllMonths) {
    regionHolidays
      .filter { h ->
        if (showAllMonths) true
        else runCatching { LocalDate.parse(h.dateIso).monthValue == selectedMonth }.getOrDefault(false)
      }
      .sortedBy { it.dateIso }
  }

  fun selectYearMonth(year: Int, month: Int) {
    activeYear = year
    selectedMonth = month.coerceIn(1, 12)
    val maxDay = YearMonth.of(activeYear, selectedMonth).lengthOfMonth()
    selectedDate = LocalDate.of(activeYear, selectedMonth, selectedDate.dayOfMonth.coerceIn(1, maxDay))
  }

  fun triggerAnalyzePulse() {
    scope.launch {
      isAnalyzing = true
      delay(450)
      isAnalyzing = false
    }
  }

  // Royal Blue -> Cyan Glassmorphic Brush Palette from my-planner TourSmartCalendarView
  val cardBaseGradient = remember {
    Brush.linearGradient(
      0.00f to Color(0xFF071E42),
      0.35f to Color(0xFF0A346C),
      0.70f to Color(0xFF0C4A94),
      1.00f to Color(0xFF0277BD),
      start = Offset(0f, 0f),
      end = Offset(1000f, 800f),
    )
  }
  val frostedSheen = remember {
    Brush.radialGradient(
      colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
      center = Offset(150f, 60f),
      radius = 380f,
    )
  }
  val electricCyanGlow = remember {
    Brush.horizontalGradient(
      0.00f to Color.Transparent,
      0.45f to Color.Transparent,
      0.85f to Color(0xFF0091EA).copy(alpha = 0.36f),
      1.00f to Color(0xFF00E5FF).copy(alpha = 0.32f),
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    // 1. FIXED GLASSMORPHIC TOP CALENDAR HEADER CARD (Signature my-planner Curve Dial)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
        .shadow(
          elevation = 10.dp,
          shape = RoundedCornerShape(26.dp),
          spotColor = Color(0xFF0066FF).copy(alpha = 0.36f),
        )
        .clip(RoundedCornerShape(26.dp))
        .background(cardBaseGradient)
        .border(
          width = 1.dp,
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = 0.50f),
              Color(0xFF60A5FA).copy(alpha = 0.35f),
              Color.White.copy(alpha = 0.15f),
            ),
          ),
          shape = RoundedCornerShape(26.dp),
        ),
    ) {
      Box(modifier = Modifier.matchParentSize().background(frostedSheen))
      Box(modifier = Modifier.matchParentSize().background(electricCyanGlow))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 10.dp),
      ) {
        // Top Utility Row: Active Region/Schedule Summary Pill + Circle Action Buttons
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(RiderRadii.pill),
            color = Color.White.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
            modifier = Modifier
              .weight(1f, fill = false)
              .clickable { showSettingsDialog = true },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Default.Place, null, tint = Color(0xFF7DD3FC), modifier = Modifier.size(14.dp))
              Text(
                text = "$regionName • ${schedule.label}",
                color = Color.White,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Spacer(Modifier.width(8.dp))

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            HeaderCircleIconButton(
              icon = Icons.Default.Today,
              contentDescription = "Jump to Today",
              onClick = {
                activeYear = today.year
                selectedMonth = today.monthValue
                selectedDate = today
                showAllMonths = false
              },
            )
            HeaderCircleIconButton(
              icon = Icons.Default.Refresh,
              contentDescription = "Refresh Windows",
              onClick = { triggerAnalyzePulse() },
            )
            HeaderCircleIconButton(
              icon = Icons.Default.Settings,
              contentDescription = "Calendar Settings",
              onClick = { showSettingsDialog = true },
            )
          }
        }

        // Interactive Curved 12-Month Track
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(84.dp),
        ) {
          CurvedMonthTrackLayout(
            selectedMonth = selectedMonth,
            onMonthSelected = { month ->
              showAllMonths = false
              selectYearMonth(activeYear, month)
            },
          )
        }

        // Year Switcher + Month Label + Scope Filter Pill
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = { selectYearMonth(activeYear - 1, selectedMonth) },
              modifier = Modifier.size(28.dp),
            ) {
              Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Year", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
            Text(
              text = "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $activeYear",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White,
              letterSpacing = 0.3.sp,
            )
            Spacer(Modifier.width(4.dp))
            IconButton(
              onClick = { selectYearMonth(activeYear + 1, selectedMonth) },
              modifier = Modifier.size(28.dp),
            ) {
              Icon(Icons.Default.ChevronRight, contentDescription = "Next Year", tint = Color.White, modifier = Modifier.size(18.dp))
            }
          }

          Surface(
            shape = RoundedCornerShape(RiderRadii.pill),
            color = if (showAllMonths) Color(0xFF00E5FF).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f),
            border = BorderStroke(
              1.dp,
              if (showAllMonths) Color(0xFF7DD3FC) else Color.White.copy(alpha = 0.32f),
            ),
            modifier = Modifier.clickable { showAllMonths = !showAllMonths },
          ) {
            Text(
              text = if (showAllMonths) "All 12M (${smartWindows.size})" else "Month (${filteredWindows.size})",
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    if (isAnalyzing) {
      LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(CircleShape),
        color = PrimaryIndigo,
      )
    }

    // 2. SCROLLABLE CONTENT UNDERNEATH HEADER CARD
    LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // A. INTERACTIVE MONTH GRID CARD
      item {
        val monthHolidayCount = remember(regionHolidays, activeYear, selectedMonth) {
          regionHolidays.count { h ->
            runCatching { LocalDate.parse(h.dateIso) }.getOrNull()?.let {
              it.year == activeYear && it.monthValue == selectedMonth
            } == true
          }
        }
        val monthTourCount = remember(toursByDate, activeYear, selectedMonth) {
          toursByDate.entries
            .filter { (d, _) -> d.year == activeYear && d.monthValue == selectedMonth }
            .flatMap { it.value }
            .distinctBy { it.id }
            .size
        }

        RiderHairlineCard(
          modifier = Modifier.padding(horizontal = 14.dp),
          radius = RiderRadii.lg,
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { showMonthGrid = !showMonthGrid },
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Default.CalendarMonth, null, tint = PrimaryIndigo, modifier = Modifier.size(18.dp))
                Column {
                  Text(
                    text = "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} Grid",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "$monthHolidayCount holiday(s) • $monthTourCount tour(s) • ${schedule.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Icon(
                imageVector = if (showMonthGrid) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = "Toggle Calendar Grid",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(visible = showMonthGrid) {
              Column(modifier = Modifier.padding(top = 10.dp)) {
                // Weekday Header (Sun - Sat)
                Row(modifier = Modifier.fillMaxWidth()) {
                  val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                  weekdays.forEachIndexed { idx, label ->
                    val isWknd = idx == 0 || (schedule == WorkSchedule.FIVE_DAY && idx == 6)
                    Text(
                      text = label,
                      textAlign = TextAlign.Center,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isWknd) RiderEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
                Spacer(Modifier.height(6.dp))

                MonthCalendarGrid(
                  year = activeYear,
                  month = selectedMonth,
                  today = today,
                  selectedDate = selectedDate,
                  schedule = schedule,
                  customOffDays = customOffDays,
                  holidaysByDate = holidaysByDate,
                  bridgeLeaveDates = bridgeLeaveDates,
                  toursByDate = toursByDate,
                  onSelectDate = { selectedDate = it },
                )

                Spacer(Modifier.height(10.dp))
                RiderDivider()
                Spacer(Modifier.height(8.dp))

                // Compact Color Legend
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CalendarLegendDot(color = RiderCrimson, label = "Holiday")
                  CalendarLegendDot(color = RiderEmerald, label = "Weekend")
                  CalendarLegendDot(color = RiderAmber, label = "Leave Bridge")
                  CalendarLegendDot(color = AccentTeal, label = "Tour", isBar = true)
                }
              }
            }
          }
        }
      }

      // B. SELECTED DATE INFORMATION CARD (Matches my-planner detail panel)
      item {
        val dateHolidays = holidaysByDate[selectedDate].orEmpty()
        val dateTours = toursByDate[selectedDate].orEmpty().distinctBy { it.id }
        val isBridgeDay = bridgeLeaveDates.contains(selectedDate)
        val isOffDay = SmartCalendarEngine.isScheduledOffDay(selectedDate, schedule, customOffDays)
        val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
        val matchingWindow = remember(smartWindows, selectedDate) {
          smartWindows.firstOrNull { win ->
            val s = runCatching { LocalDate.parse(win.startDateIso) }.getOrNull()
            val e = runCatching { LocalDate.parse(win.endDateIso) }.getOrNull()
            s != null && e != null && !selectedDate.isBefore(s) && !selectedDate.isAfter(e)
          }
        }

        RiderHairlineCard(
          modifier = Modifier.padding(horizontal = 14.dp),
          radius = RiderRadii.lg,
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Event, null, tint = PrimaryIndigo, modifier = Modifier.size(16.dp))
                Text(
                  text = selectedDate.format(dateFormatter),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (dateHolidays.isNotEmpty()) {
                  BadgeChip(
                    label = "Holiday",
                    containerColor = RiderCrimson.copy(alpha = 0.14f),
                    contentColor = RiderCrimson,
                  )
                } else if (isBridgeDay) {
                  BadgeChip(
                    label = "Bridge Leave",
                    containerColor = RiderAmber.copy(alpha = 0.16f),
                    contentColor = RiderAmber,
                  )
                } else if (isOffDay) {
                  BadgeChip(
                    label = "Weekend Off",
                    containerColor = RiderEmerald.copy(alpha = 0.14f),
                    contentColor = RiderEmerald,
                  )
                }
              }
            }

            dateHolidays.forEach { holiday ->
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = RiderCrimson.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, RiderCrimson.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Text(
                    text = holiday.name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = RiderCrimson,
                  )
                  Text(
                    text = "${holiday.regionName} • ${if (holiday.isOptional) "Optional / Restricted Holiday" else "Regional Public Holiday"}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            if (matchingWindow != null) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (matchingWindow.leaveDaysRequired == 0) RiderEmerald.copy(alpha = 0.09f) else RiderAmber.copy(alpha = 0.10f),
                border = BorderStroke(
                  1.dp,
                  if (matchingWindow.leaveDaysRequired == 0) RiderEmerald.copy(alpha = 0.25f) else RiderAmber.copy(alpha = 0.28f),
                ),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                  Text(
                    text = "${matchingWindow.title} (${matchingWindow.totalDays} Days)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (matchingWindow.leaveDaysRequired == 0) RiderEmerald else RiderAmber,
                  )
                  Text(
                    text = matchingWindow.explanation,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }

            if (dateTours.isNotEmpty()) {
              Text(
                text = "Scheduled Rider Tours (${dateTours.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              dateTours.forEach { tour ->
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = PrimaryIndigo.copy(alpha = 0.10f),
                  border = BorderStroke(1.dp, PrimaryIndigo.copy(alpha = 0.22f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenTourDetails(tour.id) },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(Icons.Default.Explore, null, tint = PrimaryIndigo, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = tour.title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryIndigo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${tour.origin} → ${tour.destination} • ${tour.status.displayName}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = PrimaryIndigo, modifier = Modifier.size(18.dp))
                  }
                }
              }
            } else if (dateHolidays.isEmpty() && matchingWindow == null) {
              Text(
                text = "No holidays, bridge windows, or Rider tours scheduled on this date.",
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // C. TOUR SUGGESTION SECTION HEADER
      item {
        Column(modifier = Modifier.padding(horizontal = 14.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.AutoAwesome, null, tint = ActionOrange, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Tour Suggestion (${filteredWindows.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
              )
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = Color(0xFFFFF7ED),
              border = BorderStroke(1.dp, Color(0xFFFED7AA)),
              modifier = Modifier.clickable { triggerAnalyzePulse() },
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Default.AutoAwesome, null, tint = ActionOrange, modifier = Modifier.size(12.dp))
                Text(
                  text = "Analyze",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFFC2410C),
                )
              }
            }
          }
          Text(
            text = "From $departureCity • ${schedule.label} • " +
              if (showAllMonths) "Full $activeYear" else "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $activeYear",
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
          )
        }
      }

      // D. TOUR SUGGESTION CARDS (Day-wise Schedule Breakdown + Destination Dropdown + Insight Box + Plan Tour ->)
      if (filteredWindows.isEmpty()) {
        item {
          RiderHairlineCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            radius = RiderRadii.lg,
          ) {
            RiderEmptyState(
              icon = Icons.Default.CalendarMonth,
              title = "No windows in ${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)}",
              subtitle = "Switch to All 12 Months or adjust your location or work schedule in Settings.",
              ctaLabel = "Show All 12 Months",
              onCtaClick = { showAllMonths = true },
            )
          }
        }
      } else {
        items(filteredWindows, key = { "${it.id}_${departureCity}_${schedule.name}" }) { win ->
          TourSuggestionWindowCard(
            window = win,
            departureCity = departureCity,
            schedule = schedule,
            customOffDays = customOffDays,
            holidaysByDate = holidaysByDate,
            selectedDestinationCity = selectedDestinations[win.id]
              ?: win.recommendedDestinations.firstOrNull()?.city
              ?: "Goa",
            onDestinationSelected = { city -> selectedDestinations[win.id] = city },
            onPlanTour = { dest ->
              onPlanTourFromWindow(departureCity, dest, win.startDateIso, win.endDateIso)
            },
            onProposePoll = onProposePollFromWindow?.let { cb ->
              { dest -> cb(departureCity, dest, win.startDateIso, win.endDateIso) }
            },
          )
        }
      }

      // E. REGIONAL HOLIDAYS STYLIZED CAPSULE PILLS (From my-planner TourSettingDialog)
      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "$regionName Holidays (${visibleHolidays.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
          Text(
            text = if (showAllMonths) "All Months" else Month.of(selectedMonth).getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryIndigo,
          )
        }
      }

      if (visibleHolidays.isEmpty()) {
        item {
          RiderHairlineCard(
            modifier = Modifier.padding(horizontal = 14.dp),
            radius = RiderRadii.md,
          ) {
            Text(
              text = "No gazetted holidays listed for this month in $regionName.",
              fontSize = 12.sp,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        item {
          val capsuleThemes = remember {
            listOf(
              Color(0xFFC0A24A) to Color(0xFFDFCA64),
              Color(0xFF6B8A90) to Color(0xFF93AEB4),
              Color(0xFF515F70) to Color(0xFF6B7B8F),
              Color(0xFFA75252) to Color(0xFFC66C6C),
            )
          }
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            visibleHolidays.forEachIndexed { idx, holiday ->
              val (capColor, bodyColor) = capsuleThemes[idx % capsuleThemes.size]
              val parsed = runCatching { LocalDate.parse(holiday.dateIso) }.getOrNull()
              val dayNum = parsed?.dayOfMonth?.toString() ?: holiday.dateIso.takeLast(2)
              val monthShort = parsed?.month?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)?.uppercase(Locale.ENGLISH) ?: ""
              val dowName = parsed?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) ?: ""
              val isBridgeTrigger = dowName.equals("Thu", true) || dowName.equals("Tue", true)

              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(50.dp)
                  .clip(CircleShape)
                  .background(bodyColor)
                  .clickable {
                    if (parsed != null) {
                      selectedYearMonthFromDate(
                        date = parsed,
                        onUpdate = { y, m, d ->
                          activeYear = y
                          selectedMonth = m
                          selectedDate = d
                        },
                      )
                    }
                  },
              ) {
                Row(
                  modifier = Modifier.fillMaxSize(),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  // Left Date Capsule Cap
                  Box(
                    modifier = Modifier
                      .width(72.dp)
                      .fillMaxSize()
                      .clip(CircleShape)
                      .background(capColor),
                    contentAlignment = Alignment.Center,
                  ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(
                        text = dayNum,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        lineHeight = 16.sp,
                      )
                      Text(
                        text = monthShort,
                        color = Color.White.copy(alpha = 0.92f),
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                      )
                    }
                  }

                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .padding(horizontal = 12.dp),
                  ) {
                    Text(
                      text = holiday.name,
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "$dowName • ${holiday.regionName}",
                      color = Color.White.copy(alpha = 0.90f),
                      fontSize = 10.5.sp,
                      maxLines = 1,
                    )
                  }

                  if (isBridgeTrigger) {
                    Surface(
                      shape = CircleShape,
                      color = Color.White.copy(alpha = 0.24f),
                      modifier = Modifier.padding(end = 10.dp),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                      ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Text("Bridge", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // TOUR CALENDAR SETTINGS MODAL DIALOG
  if (showSettingsDialog) {
    CalendarSettingsDialog(
      regions = regions,
      initialRegion = selectedRegion,
      initialSchedule = schedule,
      initialCustomOffDays = customOffDays,
      onAddOfficeOverride = { name, dateIso, regCode ->
        val regLabel = regions.firstOrNull { it.first == regCode }?.second ?: regCode
        scope.launch {
          repository.addOfficeOverrideHoliday(name, dateIso, regCode, regLabel)
        }
      },
      onDismiss = { showSettingsDialog = false },
      onApply = { reg, sched, offDays ->
        selectedRegion = reg
        schedule = sched
        customOffDays = offDays
        showSettingsDialog = false
        triggerAnalyzePulse()
      },
    )
  }
}

private inline fun selectedYearMonthFromDate(
  date: LocalDate,
  onUpdate: (year: Int, month: Int, selected: LocalDate) -> Unit,
) {
  onUpdate(date.year, date.monthValue, date)
}

@Composable
private fun MonthCalendarGrid(
  year: Int,
  month: Int,
  today: LocalDate,
  selectedDate: LocalDate,
  schedule: WorkSchedule,
  customOffDays: Set<DayOfWeek>,
  holidaysByDate: Map<LocalDate, List<RegionalHoliday>>,
  bridgeLeaveDates: Set<LocalDate>,
  toursByDate: Map<LocalDate, List<Tour>>,
  onSelectDate: (LocalDate) -> Unit,
) {
  val ym = remember(year, month) { YearMonth.of(year, month) }
  val firstDay = ym.atDay(1)
  // Sunday = 0 .. Saturday = 6
  val leadingEmpty = firstDay.dayOfWeek.value % 7
  val totalDays = ym.lengthOfMonth()
  val totalCells = ((leadingEmpty + totalDays + 6) / 7) * 7

  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    for (rowStart in 0 until totalCells step 7) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (col in 0 until 7) {
          val cellIndex = rowStart + col
          val dayNum = cellIndex - leadingEmpty + 1
          if (dayNum in 1..totalDays) {
            val date = ym.atDay(dayNum)
            val isSelected = date == selectedDate
            val isToday = date == today
            val isHoliday = holidaysByDate.containsKey(date)
            val isBridge = bridgeLeaveDates.contains(date)
            val isOffDay = SmartCalendarEngine.isScheduledOffDay(date, schedule, customOffDays)
            val hasTour = toursByDate.containsKey(date)

            val cellBg = when {
              isSelected -> PrimaryIndigo
              isHoliday -> RiderCrimson.copy(alpha = 0.13f)
              isBridge -> RiderAmber.copy(alpha = 0.16f)
              isOffDay -> RiderEmerald.copy(alpha = 0.10f)
              else -> Color.Transparent
            }
            val textColor = when {
              isSelected -> Color.White
              isHoliday -> RiderCrimson
              isBridge -> RiderAmber
              isOffDay -> RiderEmerald
              else -> MaterialTheme.colorScheme.onSurface
            }
            val borderStroke = when {
              isSelected -> null
              isToday -> BorderStroke(1.5.dp, PrimaryIndigo)
              isBridge -> BorderStroke(0.8.dp, RiderAmber.copy(alpha = 0.45f))
              else -> null
            }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = cellBg,
              border = borderStroke,
              modifier = Modifier
                .weight(1f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable { onSelectDate(date) },
            ) {
              Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
              ) {
                Spacer(Modifier.height(1.dp))
                Text(
                  text = dayNum.toString(),
                  fontSize = 12.sp,
                  fontWeight = if (isSelected || isToday || isHoliday) FontWeight.Bold else FontWeight.Medium,
                  color = textColor,
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(2.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.height(5.dp),
                ) {
                  if (isHoliday) {
                    Box(
                      modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else RiderCrimson),
                    )
                  }
                  if (hasTour) {
                    Box(
                      modifier = Modifier
                        .width(10.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color(0xFF7DD3FC) else AccentTeal),
                    )
                  }
                  if (isBridge && !isHoliday) {
                    Box(
                      modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color(0xFFFDE68A) else RiderAmber),
                    )
                  }
                }
              }
            }
          } else {
            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarLegendDot(color: Color, label: String, isBar: Boolean = false) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    if (isBar) {
      Box(modifier = Modifier.width(12.dp).height(4.dp).clip(CircleShape).background(color))
    } else {
      Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
    }
    Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
  }
}

@Composable
private fun TourSuggestionWindowCard(
  window: SmartWindow,
  departureCity: String,
  schedule: WorkSchedule,
  customOffDays: Set<DayOfWeek>,
  holidaysByDate: Map<LocalDate, List<RegionalHoliday>>,
  selectedDestinationCity: String,
  onDestinationSelected: (String) -> Unit,
  onPlanTour: (String) -> Unit,
  onProposePoll: ((String) -> Unit)? = null,
) {
  val isBridge = window.type == WindowType.BRIDGE_DAY
  val shortDateFmt = remember { DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH) }
  val dayRowFmt = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH) }

  val dayBreakdown = remember(window, holidaysByDate, schedule) {
    val start = runCatching { LocalDate.parse(window.startDateIso) }.getOrNull()
    val end = runCatching { LocalDate.parse(window.endDateIso) }.getOrNull()
    val leaveSet = window.suggestedLeaveDatesIso.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.toSet()
    val rows = mutableListOf<DayScheduleEntry>()
    if (start != null && end != null) {
      var d: LocalDate = start
      while (!d.isAfter(end)) {
        val hol = holidaysByDate[d]?.firstOrNull()
        val entry = when {
          hol != null -> DayScheduleEntry(
            date = d,
            dayLabel = d.format(dayRowFmt),
            badgeText = "HOLIDAY",
            description = hol.name,
            role = CalendarDayRole.HOLIDAY,
          )
          leaveSet.contains(d) -> DayScheduleEntry(
            date = d,
            dayLabel = d.format(dayRowFmt),
            badgeText = "LEAVE",
            description = "Apply 1 Paid Leave",
            role = CalendarDayRole.LEAVE,
          )
          SmartCalendarEngine.isScheduledOffDay(d, schedule, customOffDays) -> DayScheduleEntry(
            date = d,
            dayLabel = d.format(dayRowFmt),
            badgeText = "WEEKEND",
            description = "${schedule.label} Off",
            role = CalendarDayRole.WEEKEND,
          )
          else -> DayScheduleEntry(
            date = d,
            dayLabel = d.format(dayRowFmt),
            badgeText = "WORKDAY",
            description = "Regular Working Day",
            role = CalendarDayRole.NORMAL,
          )
        }
        rows += entry
        d = d.plusDays(1)
      }
    }
    rows
  }

  val startPretty = remember(window.startDateIso) {
    runCatching { LocalDate.parse(window.startDateIso).format(shortDateFmt) }.getOrDefault(window.startDateIso)
  }
  val endPretty = remember(window.endDateIso) {
    runCatching { LocalDate.parse(window.endDateIso).format(shortDateFmt) }.getOrDefault(window.endDateIso)
  }

  val selectedGetaway = remember(window.recommendedDestinations, selectedDestinationCity) {
    window.recommendedDestinations.firstOrNull { it.city == selectedDestinationCity }
      ?: window.recommendedDestinations.firstOrNull()
  }

  var isDestDropdownExpanded by remember { mutableStateOf(false) }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(
      width = 1.dp,
      color = if (!isBridge) RiderAmber.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
    ),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      // Top Title + Days/Leave Badge
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Text(
          text = window.title,
          fontWeight = FontWeight.Bold,
          fontSize = 14.5.sp,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Surface(
          color = if (!isBridge) Color(0xFFFEF3C7) else PrimaryIndigo.copy(alpha = 0.12f),
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            text = "${window.totalDays} Days • ${if (window.leaveDaysRequired == 0) "0 Leave" else "${window.leaveDaysRequired} Leave"}",
            color = if (!isBridge) Color(0xFFB45309) else PrimaryIndigo,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      // Date Range Row
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.DateRange, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(
          text = "$startPretty  →  $endPretty",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }

      // Leave Advice Banner
      Surface(
        color = if (!isBridge) RiderEmerald.copy(alpha = 0.10f) else RiderAmber.copy(alpha = 0.11f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = window.explanation,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = if (!isBridge) RiderEmerald else Color(0xFFB45309),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
      }

      // Day-wise Schedule Breakdown Table
      if (dayBreakdown.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Schedule Breakdown:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Text(
                text = "${dayBreakdown.size} Days (${window.leaveDaysRequired} Leave)",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (!isBridge) RiderEmerald else RiderAmber,
              )
            }

            dayBreakdown.forEach { entry ->
              val (badgeBg, badgeFg, badgeBorder) = when (entry.role) {
                CalendarDayRole.HOLIDAY -> Triple(Color(0xFFFEF2F2), RiderCrimson, Color(0xFFFECACA))
                CalendarDayRole.WEEKEND -> Triple(Color(0xFFECFDF5), RiderEmerald, Color(0xFFA7F3D0))
                CalendarDayRole.LEAVE -> Triple(Color(0xFFFFFBEB), RiderAmber, Color(0xFFFDE68A))
                CalendarDayRole.NORMAL -> Triple(RiderSlate.s100, RiderSlate.s600, RiderSlate.s300)
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Surface(
                  shape = RoundedCornerShape(5.dp),
                  color = badgeBg,
                  border = BorderStroke(0.8.dp, badgeBorder),
                ) {
                  Text(
                    text = entry.badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                  )
                }
                Spacer(Modifier.width(7.dp))
                Text(
                  text = entry.dayLabel,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  softWrap = false,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = entry.description,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.Medium,
                  color = badgeFg,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  textAlign = TextAlign.End,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }

      // Suggested Destination Dropdown Selector (Matches my-planner)
      if (window.recommendedDestinations.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Place, null, tint = AccentTeal, modifier = Modifier.size(13.dp))
              Spacer(Modifier.width(4.dp))
              Text(
                text = "Suggested Destination:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = "${window.recommendedDestinations.size} curated spots",
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              color = AccentTeal,
            )
          }

          Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                1.dp,
                if (isDestDropdownExpanded) AccentTeal else MaterialTheme.colorScheme.outlineVariant,
              ),
              modifier = Modifier
                .fillMaxWidth()
                .clickable { isDestDropdownExpanded = !isDestDropdownExpanded },
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(Icons.Default.Explore, null, tint = AccentTeal, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = selectedGetaway?.let {
                      "${it.city} • ${it.distanceKm} km • ${formatInr(it.estimatedBudgetInr)}"
                    } ?: selectedDestinationCity,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose destination", modifier = Modifier.size(20.dp))
              }
            }

            DropdownMenu(
              expanded = isDestDropdownExpanded,
              onDismissRequest = { isDestDropdownExpanded = false },
              modifier = Modifier.fillMaxWidth(0.84f),
            ) {
              window.recommendedDestinations.forEach { getaway ->
                val isSelected = getaway.city == selectedDestinationCity
                DropdownMenuItem(
                  text = {
                    Column {
                      Text(
                        text = "${getaway.city} (${getaway.theme.displayName})",
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) AccentTeal else MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = "${getaway.distanceKm} km from $departureCity • Est. ${formatInr(getaway.estimatedBudgetInr)}/person",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  },
                  leadingIcon = {
                    if (isSelected) {
                      Icon(Icons.Default.Check, null, tint = AccentTeal, modifier = Modifier.size(16.dp))
                    } else {
                      Spacer(Modifier.size(16.dp))
                    }
                  },
                  onClick = {
                    onDestinationSelected(getaway.city)
                    isDestDropdownExpanded = false
                  },
                )
              }
            }
          }
        }
      }

      // Dynamic Travel Insight Card (Matches my-planner violet card)
      if (selectedGetaway != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = SecondaryViolet.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, SecondaryViolet.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = PrimaryIndigo,
              modifier = Modifier.size(15.dp).padding(top = 1.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Ride Insight • ${selectedGetaway.city} (${selectedGetaway.theme.displayName})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = PrimaryIndigo,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "${selectedGetaway.highlight}. ~${selectedGetaway.distanceKm} km from $departureCity; ideal for a ${window.totalDays}-day group tour (~${formatInr(selectedGetaway.estimatedBudgetInr)}/rider).",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Bottom Footer Action Row
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Default.Explore, null, tint = AccentTeal, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text(
            text = selectedDestinationCity,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = AccentTeal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          if (onProposePoll != null) {
            androidx.compose.material3.OutlinedButton(
              onClick = { onProposePoll(selectedDestinationCity) },
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier.height(34.dp),
            ) {
              Text("Propose Poll", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
            }
          }
          Button(
            onClick = { onPlanTour(selectedDestinationCity) },
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo, contentColor = Color.White),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier.height(34.dp),
          ) {
            Icon(Icons.Default.FlightTakeoff, null, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text("Plan Tour →", fontSize = 12.sp, fontWeight = FontWeight.Bold, softWrap = false)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarSettingsDialog(
  regions: List<Pair<String, String>>,
  initialRegion: String,
  initialSchedule: WorkSchedule,
  initialCustomOffDays: Set<DayOfWeek>,
  onAddOfficeOverride: (name: String, dateIso: String, regionCode: String) -> Unit,
  onDismiss: () -> Unit,
  onApply: (regionCode: String, schedule: WorkSchedule, customOffDays: Set<DayOfWeek>) -> Unit,
) {
  var regionCode by remember { mutableStateOf(initialRegion) }
  var workSchedule by remember { mutableStateOf(initialSchedule) }
  var customOffs by remember { mutableStateOf(initialCustomOffDays) }
  var overrideName by remember { mutableStateOf("") }
  var overrideDate by remember { mutableStateOf(LocalDate.now().plusDays(14).toString()) }
  var overrideStatus by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Calendar & Tour Settings", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.Close, contentDescription = "Close")
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Location & Holiday Region (India)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            regions.forEach { (code, name) ->
              FilterChip(
                selected = regionCode == code,
                onClick = { regionCode = code },
                label = { Text(name, fontSize = 11.5.sp) },
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Office Weekly Off Preset", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            WorkSchedule.entries.forEach { ws ->
              FilterChip(
                selected = workSchedule == ws,
                onClick = { workSchedule = ws },
                label = { Text(ws.label, fontSize = 11.5.sp) },
              )
            }
          }
          if (workSchedule == WorkSchedule.CUSTOM) {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              DayOfWeek.entries.forEach { dow ->
                val checked = dow in customOffs
                FilterChip(
                  selected = checked,
                  onClick = {
                    customOffs = if (checked && customOffs.size > 1) customOffs - dow else customOffs + dow
                  },
                  label = { Text(dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), fontSize = 10.5.sp) },
                )
              }
            }
          }
        }

        RiderDivider()
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("Office Holiday Override", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          androidx.compose.material3.OutlinedTextField(
            value = overrideName,
            onValueChange = { overrideName = it; overrideStatus = null },
            label = { Text("Holiday Name") },
            placeholder = { Text("e.g. Company Foundation Day") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          androidx.compose.material3.OutlinedTextField(
            value = overrideDate,
            onValueChange = { overrideDate = it; overrideStatus = null },
            label = { Text("Date (yyyy-MM-dd)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          overrideStatus?.let {
            Text(it, fontSize = 11.sp, color = RiderEmerald, fontWeight = FontWeight.SemiBold)
          }
          androidx.compose.material3.OutlinedButton(
            onClick = {
              if (overrideName.isNotBlank() && overrideDate.trim().length == 10) {
                onAddOfficeOverride(overrideName, overrideDate, regionCode)
                overrideStatus = "Added '$overrideName' on $overrideDate"
                overrideName = ""
              }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("+ Add Office Holiday Override")
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onApply(regionCode, workSchedule, customOffs) },
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryIndigo),
      ) {
        Text("Apply & Scan")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

/**
 * CurvedMonthTrackLayout — Signature my-planner Interactive Curved Dial for 12 Months.
 */
@Composable
private fun CurvedMonthTrackLayout(
  selectedMonth: Int,
  onMonthSelected: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val coroutineScope = rememberCoroutineScope()
  val density = LocalDensity.current
  val monthNames = remember { listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec") }
  val selectedIndex = (selectedMonth - 1).coerceIn(0, 11)

  val itemSpacingDp = 64.dp
  val itemSpacingPx = with(density) { itemSpacingDp.toPx() }
  val scrollOffset = remember { Animatable(0f) }

  LaunchedEffect(selectedIndex, itemSpacingPx) {
    val targetOffset = -selectedIndex * itemSpacingPx
    scrollOffset.animateTo(
      targetValue = targetOffset,
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow,
      ),
    )
  }

  val minOffsetPx = -11 * itemSpacingPx
  val maxOffsetPx = 0f

  Box(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(itemSpacingPx) {
        detectHorizontalDragGestures(
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            coroutineScope.launch {
              val newOffset = (scrollOffset.value + dragAmount).coerceIn(minOffsetPx - 80f, maxOffsetPx + 80f)
              scrollOffset.snapTo(newOffset)
            }
          },
          onDragEnd = {
            val rawTargetIdx = (-scrollOffset.value / itemSpacingPx).roundToInt()
            onMonthSelected(rawTargetIdx.coerceIn(0, 11) + 1)
          },
        )
      }
      .drawBehind {
        val w = size.width
        val peakTopY = 16.dp.toPx()
        val curvature = 16.dp.toPx()
        val bandHeight = 48.dp.toPx()

        fun getTopY(x: Float): Float {
          val normX = (x - w / 2f) / (w / 2f)
          return peakTopY + normX * normX * curvature
        }

        val steps = 50
        val bandPath = Path().apply {
          moveTo(0f, getTopY(0f))
          for (i in 1..steps) {
            val x = w * (i.toFloat() / steps)
            lineTo(x, getTopY(x))
          }
          for (i in steps downTo 0) {
            val x = w * (i.toFloat() / steps)
            lineTo(x, getTopY(x) + bandHeight)
          }
          close()
        }
        drawPath(bandPath, color = Color.White.copy(alpha = 0.10f))

        val topLinePath = Path().apply {
          moveTo(0f, getTopY(0f))
          for (i in 1..steps) {
            val x = w * (i.toFloat() / steps)
            lineTo(x, getTopY(x))
          }
        }
        drawPath(topLinePath, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 1.2.dp.toPx()))

        val bottomLinePath = Path().apply {
          moveTo(0f, getTopY(0f) + bandHeight)
          for (i in 1..steps) {
            val x = w * (i.toFloat() / steps)
            lineTo(x, getTopY(x) + bandHeight)
          }
        }
        drawPath(bottomLinePath, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 1.2.dp.toPx()))
      },
  ) {
    Layout(
      content = {
        monthNames.forEachIndexed { idx, name ->
          val monthNum = idx + 1
          MonthNodeItem(
            monthName = name,
            isSelected = monthNum == selectedMonth,
            onClick = { onMonthSelected(monthNum) },
          )
        }
      },
    ) { measurables, constraints ->
      val w = constraints.maxWidth.toFloat()
      val peakTopYPx = 16.dp.toPx()
      val bandHeightPx = 48.dp.toPx()
      val curvaturePx = 16.dp.toPx()
      val bandCenterPeakY = peakTopYPx + (bandHeightPx / 2f)

      val placeables = measurables.map { it.measure(Constraints()) }
      layout(constraints.maxWidth, constraints.maxHeight) {
        placeables.forEachIndexed { idx, placeable ->
          val itemCenterX = (w / 2f) + (idx * itemSpacingPx) + scrollOffset.value
          val normX = ((itemCenterX - w / 2f) / (w / 2f)).coerceIn(-1.5f, 1.5f)
          val itemCenterY = bandCenterPeakY + (normX * normX * curvaturePx)
          val xPos = (itemCenterX - placeable.width / 2f).roundToInt()
          val yPos = (itemCenterY - placeable.height / 2f).roundToInt()
          placeable.placeRelative(x = xPos, y = yPos)
        }
      }
    }
  }
}

@Composable
private fun MonthNodeItem(
  monthName: String,
  isSelected: Boolean,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(width = 54.dp, height = 36.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
      ) { onClick() },
    contentAlignment = Alignment.Center,
  ) {
    if (isSelected) {
      Box(
        modifier = Modifier
          .size(width = 54.dp, height = 34.dp)
          .shadow(8.dp, RoundedCornerShape(16.dp), spotColor = Color(0xFF0077FF).copy(alpha = 0.55f))
          .clip(RoundedCornerShape(16.dp))
          .background(Brush.horizontalGradient(listOf(Color(0xFF0D52BE), Color(0xFF0284C7))))
          .border(1.2.dp, Color.White.copy(alpha = 0.90f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(text = monthName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
      }
    } else {
      Box(
        modifier = Modifier
          .size(width = 48.dp, height = 30.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(Color.White.copy(alpha = 0.12f))
          .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text(text = monthName, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Medium, fontSize = 12.sp)
      }
    }
  }
}

@Composable
private fun HeaderCircleIconButton(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(34.dp)
      .clip(CircleShape)
      .background(Color.White.copy(alpha = 0.18f))
      .border(1.dp, Color.White.copy(alpha = 0.40f), CircleShape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
      ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White,
      modifier = Modifier.size(17.dp),
    )
  }
}
