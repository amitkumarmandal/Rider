package com.rider.app.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.AccentTeal
import com.rider.app.ui.theme.ChampagneGlassTokens
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderCrimson
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderRadii
import com.rider.app.ui.theme.RiderSlate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class CalendarDayRole { HOLIDAY, WEEKEND, LEAVE, NORMAL }

private enum class CalendarViewMode(val label: String) {
  MONTH("Month"),
  YEAR("Year"),
}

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
  var viewMode by remember { mutableStateOf(CalendarViewMode.MONTH) }
  val showAllMonths = viewMode == CalendarViewMode.YEAR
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
      .mapValues { (_, list) -> list.distinctBy { it.name.trim().lowercase() } }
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

  val visibleHolidays = remember(regionHolidays, activeYear, selectedMonth, showAllMonths) {
    regionHolidays
      .mapNotNull { h -> runCatching { LocalDate.parse(h.dateIso) to h }.getOrNull() }
      .filter { (d, _) ->
        d.year == activeYear && (showAllMonths || d.monthValue == selectedMonth)
      }
      .distinctBy { (d, h) -> d to h.name.trim().lowercase() }
      .sortedBy { (d, _) -> d }
      .map { it.second }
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

  val monthRowState = rememberLazyListState()
  LaunchedEffect(selectedMonth) {
    monthRowState.animateScrollToItem((selectedMonth - 1).coerceIn(0, 11))
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Transparent),
  ) {
    // 1. FROSTED PEARL-WHITE & CHAMPAGNE-GOLD TOP CALENDAR CONTROL CARD
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = Color.White.copy(alpha = 0.86f),
      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
      shadowElevation = 5.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Top Row: Warm Champagne Location Chip + Month/Year Segmented Toggle
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFF5D49B).copy(alpha = 0.35f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
            modifier = Modifier
              .weight(1f, fill = false)
              .clip(RoundedCornerShape(999.dp))
              .clickable { showSettingsDialog = true },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Default.Place, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(15.dp))
              Text(
                text = "$regionName • ${schedule.label}",
                color = Color(0xFF0F172A),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Spacer(Modifier.width(8.dp))

          // Frosted-glass segmented toggle (Month | Year)
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFFF8FAFC).copy(alpha = 0.90f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          ) {
            Row(
              modifier = Modifier.padding(3.dp),
              horizontalArrangement = Arrangement.spacedBy(3.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              CalendarViewMode.entries.forEach { mode ->
                val isSelected = viewMode == mode
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                      if (isSelected) {
                        Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD99B38)))
                      } else {
                        SolidColor(Color.Transparent)
                      },
                    )
                    .clickable(role = Role.Tab) { viewMode = mode }
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = mode.label,
                    color = if (isSelected) Color(0xFF0F172A) else ChampagneGlassTokens.MutedSlate,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
            }
          }
        }

        // Horizontally Scrollable Month Selector Pills
        val monthShortNames = remember {
          listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        }
        LazyRow(
          state = monthRowState,
          contentPadding = PaddingValues(horizontal = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(monthShortNames.indices.toList()) { idx ->
            val monthNum = idx + 1
            val isSelected = monthNum == selectedMonth
            val pillShape = RoundedCornerShape(999.dp)
            Box(
              modifier = Modifier
                .then(
                  if (isSelected) {
                    Modifier.shadow(
                      elevation = 5.dp,
                      shape = pillShape,
                      ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f),
                      spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.45f),
                    )
                  } else {
                    Modifier
                  },
                )
                .clip(pillShape)
                .background(
                  if (isSelected) {
                    Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706)))
                  } else {
                    SolidColor(Color.White.copy(alpha = 0.90f))
                  },
                )
                .border(
                  width = 1.dp,
                  color = if (isSelected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
                  shape = pillShape,
                )
                .clickable(role = Role.Button) {
                  viewMode = CalendarViewMode.MONTH
                  selectYearMonth(activeYear, monthNum)
                }
                .padding(horizontal = 16.dp, vertical = 7.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = monthShortNames[idx],
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) Color(0xFF0F172A) else Color(0xFF334155),
              )
            }
          }
        }

        // Centered Period Navigation Row: <  January 2027  >
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              if (viewMode == CalendarViewMode.YEAR) {
                selectYearMonth(activeYear - 1, selectedMonth)
              } else {
                if (selectedMonth == 1) selectYearMonth(activeYear - 1, 12)
                else selectYearMonth(activeYear, selectedMonth - 1)
              }
            },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              Icons.Default.ChevronLeft,
              contentDescription = if (viewMode == CalendarViewMode.YEAR) "Previous Year" else "Previous Month",
              tint = ChampagneGlassTokens.BronzeGold,
              modifier = Modifier.size(22.dp),
            )
          }
          Spacer(Modifier.width(10.dp))
          Text(
            text = if (viewMode == CalendarViewMode.YEAR) {
              "$activeYear"
            } else {
              "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $activeYear"
            },
            fontSize = 16.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            letterSpacing = 0.2.sp,
            textAlign = TextAlign.Center,
          )
          Spacer(Modifier.width(10.dp))
          IconButton(
            onClick = {
              if (viewMode == CalendarViewMode.YEAR) {
                selectYearMonth(activeYear + 1, selectedMonth)
              } else {
                if (selectedMonth == 12) selectYearMonth(activeYear + 1, 1)
                else selectYearMonth(activeYear, selectedMonth + 1)
              }
            },
            modifier = Modifier.size(32.dp),
          ) {
            Icon(
              Icons.Default.ChevronRight,
              contentDescription = if (viewMode == CalendarViewMode.YEAR) "Next Year" else "Next Month",
              tint = ChampagneGlassTokens.BronzeGold,
              modifier = Modifier.size(22.dp),
            )
          }
        }
      }
    }

    if (isAnalyzing) {
      LinearProgressIndicator(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(CircleShape),
        color = ChampagneGlassTokens.GoldAccent,
        trackColor = ChampagneGlassTokens.AmberPillBg,
      )
    }

    // 2. SCROLLABLE CONTENT UNDERNEATH HEADER CARD
    LazyColumn(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f),
      contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // A. INTERACTIVE MONTH / YEAR GRID CARD
      item {
        val gridHolidayCount = remember(holidaysByDate, activeYear, selectedMonth, viewMode) {
          holidaysByDate.entries
            .filter { (d, _) -> d.year == activeYear && (viewMode == CalendarViewMode.YEAR || d.monthValue == selectedMonth) }
            .sumOf { it.value.size }
        }
        val gridTourCount = remember(toursByDate, activeYear, selectedMonth, viewMode) {
          toursByDate.entries
            .filter { (d, _) -> d.year == activeYear && (viewMode == CalendarViewMode.YEAR || d.monthValue == selectedMonth) }
            .flatMap { it.value }
            .distinctBy { it.id }
            .size
        }

        Surface(
          shape = RoundedCornerShape(22.dp),
          color = Color.White.copy(alpha = 0.86f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          shadowElevation = 5.dp,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.CalendarMonth, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                  Text(
                    text = if (viewMode == CalendarViewMode.YEAR) {
                      "$activeYear Year Grid"
                    } else {
                      "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} Grid"
                    },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                  )
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    CalendarMetaPill("$gridHolidayCount Holidays")
                    Text("•", color = ChampagneGlassTokens.BronzeGold, fontSize = 11.sp)
                    CalendarMetaPill("$gridTourCount Tours")
                    Text("•", color = ChampagneGlassTokens.BronzeGold, fontSize = 11.sp)
                    CalendarMetaPill(schedule.label)
                  }
                }
              }
              Icon(
                imageVector = if (showMonthGrid) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = "Toggle Calendar Grid",
                tint = ChampagneGlassTokens.BronzeGold,
              )
            }

            AnimatedVisibility(visible = showMonthGrid) {
              Column(modifier = Modifier.padding(top = 12.dp)) {
                if (viewMode == CalendarViewMode.YEAR) {
                  YearCalendarGrid(
                    year = activeYear,
                    selectedMonth = selectedMonth,
                    selectedDate = selectedDate,
                    today = today,
                    holidaysByDate = holidaysByDate,
                    toursByDate = toursByDate,
                    onSelectDate = { date ->
                      selectedDate = date
                      selectedMonth = date.monthValue
                    },
                    onSelectMonth = { month ->
                      viewMode = CalendarViewMode.MONTH
                      selectYearMonth(activeYear, month)
                    },
                  )
                } else {
                  // Weekday Header (Sun - Sat)
                  Row(modifier = Modifier.fillMaxWidth()) {
                    val weekdays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    weekdays.forEachIndexed { idx, label ->
                      val isWknd = idx == 0 || (schedule == WorkSchedule.FIVE_DAY && idx == 6)
                      Text(
                        text = label,
                        textAlign = TextAlign.Center,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isWknd) ChampagneGlassTokens.BronzeGold else ChampagneGlassTokens.MutedSlate,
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
                }

                Spacer(Modifier.height(10.dp))
                RiderDivider()
                Spacer(Modifier.height(8.dp))

                // Compact Color Legend
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CalendarLegendDot(color = Color(0xFFEF4444), label = "Holiday")
                  CalendarLegendDot(color = Color(0xFF059669), label = "Weekend")
                  CalendarLegendDot(color = Color(0xFFF59E0B), label = "Leave Bridge")
                  CalendarLegendDot(color = Color(0xFF0D9488), label = "Tour", isBar = true)
                }
              }
            }
          }
        }
      }

      // B. SELECTED DATE INFORMATION CARD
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

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color.White.copy(alpha = 0.86f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          shadowElevation = 4.dp,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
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
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Default.Event, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
                Text(
                  text = selectedDate.format(dateFormatter),
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF0F172A),
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (dateHolidays.isNotEmpty()) {
                  BadgeChip(
                    label = "Holiday",
                    containerColor = Color(0xFFFEE2E2),
                    contentColor = Color(0xFFDC2626),
                  )
                } else if (isBridgeDay) {
                  BadgeChip(
                    label = "Bridge Leave",
                    containerColor = Color(0xFFFEF3C7),
                    contentColor = Color(0xFFB45309),
                  )
                } else if (isOffDay) {
                  BadgeChip(
                    label = "Weekend Off",
                    containerColor = Color(0xFFECFDF5),
                    contentColor = Color(0xFF059669),
                  )
                }
              }
            }

            dateHolidays.forEach { holiday ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                  Text(
                    text = holiday.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626),
                  )
                  Text(
                    text = "${holiday.regionName} • ${if (holiday.isOptional) "Optional / Restricted Holiday" else "Regional Public Holiday"}",
                    fontSize = 11.5.sp,
                    color = ChampagneGlassTokens.MutedSlate,
                  )
                }
              }
            }

            if (matchingWindow != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (matchingWindow.leaveDaysRequired == 0) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                border = BorderStroke(
                  1.dp,
                  if (matchingWindow.leaveDaysRequired == 0) Color(0xFFA7F3D0) else ChampagneGlassTokens.GoldBorderStrong,
                ),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                  Text(
                    text = "${matchingWindow.title} (${matchingWindow.totalDays} Days)",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (matchingWindow.leaveDaysRequired == 0) Color(0xFF059669) else ChampagneGlassTokens.BronzeGold,
                  )
                  Text(
                    text = matchingWindow.explanation,
                    fontSize = 11.5.sp,
                    color = Color(0xFF1E293B),
                  )
                }
              }
            }

            if (dateTours.isNotEmpty()) {
              Text(
                text = "Scheduled Rider Tours (${dateTours.size})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = ChampagneGlassTokens.MutedSlate,
              )
              dateTours.forEach { tour ->
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color(0xFFF5D49B).copy(alpha = 0.25f),
                  border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenTourDetails(tour.id) },
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(Icons.Default.Explore, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = tour.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${tour.origin} → ${tour.destination} • ${tour.status.displayName}",
                        fontSize = 11.sp,
                        color = ChampagneGlassTokens.MutedSlate,
                      )
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
                  }
                }
              }
            } else if (dateHolidays.isEmpty() && matchingWindow == null) {
              Text(
                text = "No holidays, bridge windows, or Rider tours scheduled on this date.",
                fontSize = 12.sp,
                color = ChampagneGlassTokens.MutedSlate,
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
              Icon(Icons.Default.AutoAwesome, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(20.dp))
              Spacer(Modifier.width(7.dp))
              Text(
                text = "Tour Suggestion (${filteredWindows.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = Color(0xFF0F172A),
              )
            }

            // Glossy Metallic Amber-Gold Analyze Pill
            val analyzeShape = RoundedCornerShape(999.dp)
            Box(
              modifier = Modifier
                .shadow(
                  elevation = 4.dp,
                  shape = analyzeShape,
                  ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                  spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
                )
                .clip(analyzeShape)
                .background(
                  Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))),
                )
                .border(
                  width = 1.dp,
                  brush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color(0xFFB45309).copy(alpha = 0.45f))),
                  shape = analyzeShape,
                )
                .clickable(role = Role.Button) { triggerAnalyzePulse() }
                .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(Icons.Default.AutoAwesome, null, tint = Color(0xFF0F172A), modifier = Modifier.size(14.dp))
                Text(
                  text = "Analyze",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color(0xFF0F172A),
                )
              }
            }
          }
          Text(
            text = "From $departureCity • ${schedule.label} • " +
              if (showAllMonths) "Full $activeYear" else "${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)} $activeYear",
            fontSize = 12.sp,
            color = ChampagneGlassTokens.MutedSlate,
            modifier = Modifier.padding(top = 2.dp),
          )
        }
      }

      // D. TOUR SUGGESTION CARDS
      if (filteredWindows.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
          ) {
            RiderEmptyState(
              icon = Icons.Default.CalendarMonth,
              title = "No windows in ${Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH)}",
              subtitle = "Switch to Year View or adjust your location or work schedule in Settings.",
              ctaLabel = "Show Year View",
              onCtaClick = { viewMode = CalendarViewMode.YEAR },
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
          )
        }
      }

      // E. REGIONAL HOLIDAYS (SLEEK FROSTED PEARL-WHITE GLASS CARDS)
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
            fontSize = 16.sp,
            color = Color(0xFF0F172A),
          )
          Text(
            text = if (showAllMonths) "All $activeYear" else Month.of(selectedMonth).getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = ChampagneGlassTokens.BronzeGold,
          )
        }
      }

      if (visibleHolidays.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.86f),
            border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
          ) {
            Text(
              text = "No gazetted holidays listed for this period in $regionName.",
              fontSize = 12.5.sp,
              color = ChampagneGlassTokens.MutedSlate,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
      } else {
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            visibleHolidays.forEach { holiday ->
              val parsed = runCatching { LocalDate.parse(holiday.dateIso) }.getOrNull()
              val dayNum = parsed?.dayOfMonth?.toString() ?: holiday.dateIso.takeLast(2)
              val monthShort = parsed?.month?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)?.uppercase(Locale.ENGLISH) ?: ""
              val dowName = parsed?.dayOfWeek?.getDisplayName(TextStyle.SHORT, Locale.ENGLISH) ?: ""
              val isBridgeTrigger = dowName.equals("Thu", true) || dowName.equals("Tue", true)

              Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
                shadowElevation = 3.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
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
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  // Left 48x48 Champagne-Gold Date Tile
                  Box(
                    modifier = Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .background(
                        Brush.verticalGradient(
                          listOf(Color(0xFFFEF3C7), Color(0xFFF5D49B).copy(alpha = 0.72f)),
                        ),
                      )
                      .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Text(
                        text = dayNum,
                        color = Color(0xFF0F172A),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.5.sp,
                        lineHeight = 17.sp,
                      )
                      Text(
                        text = monthShort,
                        color = ChampagneGlassTokens.BronzeGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                      )
                    }
                  }

                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = holiday.name,
                      color = Color(0xFF0F172A),
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.5.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "$dowName • ${holiday.regionName}",
                      color = ChampagneGlassTokens.MutedSlate,
                      fontSize = 12.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }

                  if (isBridgeTrigger) {
                    Surface(
                      shape = RoundedCornerShape(999.dp),
                      color = Color(0xFFF5D49B).copy(alpha = 0.45f),
                      border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                      ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(12.dp))
                        Text("Bridge", color = ChampagneGlassTokens.BronzeGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
              isSelected -> Color(0xFFF5D49B).copy(alpha = 0.48f)
              isHoliday -> Color(0xFFEF4444).copy(alpha = 0.12f)
              isBridge -> Color(0xFFF59E0B).copy(alpha = 0.14f)
              isOffDay -> Color(0xFF10B981).copy(alpha = 0.10f)
              else -> Color.Transparent
            }
            val textColor = when {
              isSelected -> Color(0xFF0F172A)
              isHoliday -> Color(0xFFDC2626)
              isBridge -> Color(0xFFB45309)
              isOffDay -> Color(0xFF059669)
              else -> Color(0xFF0F172A)
            }
            val borderStroke = when {
              isSelected -> BorderStroke(1.5.dp, ChampagneGlassTokens.GoldAccent)
              isToday -> BorderStroke(1.dp, ChampagneGlassTokens.BronzeGold)
              isOffDay -> BorderStroke(0.8.dp, Color(0xFFA7F3D0))
              isBridge -> BorderStroke(0.8.dp, Color(0xFFFDE68A))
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
                  fontSize = 12.5.sp,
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
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEF4444)),
                    )
                  }
                  if (hasTour) {
                    Box(
                      modifier = Modifier
                        .width(12.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(AccentTeal),
                    )
                  }
                  if (isBridge && !isHoliday) {
                    Box(
                      modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF59E0B)),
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
            description = if (schedule.label.endsWith("Off", ignoreCase = true)) schedule.label else "${schedule.label} Off",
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
    color = Color.White.copy(alpha = 0.88f),
    border = BorderStroke(
      width = 1.dp,
      color = ChampagneGlassTokens.GoldBorderStrong,
    ),
    shadowElevation = 5.dp,
    shape = RoundedCornerShape(20.dp),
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
          fontSize = 15.sp,
          color = Color(0xFF0F172A),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Surface(
          color = Color(0xFFF5D49B).copy(alpha = 0.45f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorderStrong),
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(
            text = "${window.totalDays} Days • ${if (window.leaveDaysRequired == 0) "0 Leave" else "${window.leaveDaysRequired} Leave"}",
            color = ChampagneGlassTokens.BronzeGold,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      // Date Range Row
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.DateRange, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(
          text = "$startPretty  →  $endPretty",
          fontSize = 12.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF0F172A),
        )
      }

      // Leave Advice Banner
      Surface(
        color = if (!isBridge) Color(0xFFECFDF5) else Color(0xFFFEF3C7).copy(alpha = 0.55f),
        border = BorderStroke(
          0.75.dp,
          if (!isBridge) Color(0xFFA7F3D0) else ChampagneGlassTokens.GoldBorder,
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = window.explanation,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium,
          color = if (!isBridge) Color(0xFF059669) else Color(0xFF92400E),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
        )
      }

      // Day-wise Schedule Breakdown Table
      if (dayBreakdown.isNotEmpty()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFFFAF6EE).copy(alpha = 0.85f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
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

      // Ride Insight Box (Warm Champagne-Tinted Frosted Glass)
      if (selectedGetaway != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = Color(0xFFF5D49B).copy(alpha = 0.25f),
          border = BorderStroke(1.dp, ChampagneGlassTokens.GoldBorder),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = ChampagneGlassTokens.BronzeGold,
              modifier = Modifier.size(15.dp).padding(top = 1.dp),
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Ride Insight • ${selectedGetaway.city} (${selectedGetaway.theme.displayName})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = ChampagneGlassTokens.BronzeGold,
              )
              Spacer(Modifier.height(2.dp))
              Text(
                text = "${selectedGetaway.highlight}. ~${selectedGetaway.distanceKm} km from $departureCity; ideal for a ${window.totalDays}-day group tour (~${formatInr(selectedGetaway.estimatedBudgetInr)}/rider).",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = Color(0xFF334155),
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
          Icon(Icons.Default.Explore, null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(4.dp))
          Text(
            text = selectedDestinationCity,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF0F172A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val planShape = RoundedCornerShape(999.dp)
        val planInteraction = remember { MutableInteractionSource() }
        val planPressed by planInteraction.collectIsPressedAsState()
        val planScale by animateFloatAsState(if (planPressed) 0.97f else 1f, tween(120), label = "planTourScale")
        Box(
          modifier = Modifier
            .height(38.dp)
            .graphicsLayer { scaleX = planScale; scaleY = planScale }
            .shadow(
              elevation = 5.dp,
              shape = planShape,
              ambientColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
              spotColor = ChampagneGlassTokens.GoldAccent.copy(alpha = 0.35f),
            )
            .clip(planShape)
            .background(Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFF59E0B), Color(0xFFD97706))))
            .border(
              1.dp,
              Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.78f), Color(0xFFB45309).copy(alpha = 0.45f))),
              planShape,
            )
            .clickable(
              interactionSource = planInteraction,
              indication = null,
              role = Role.Button,
            ) { onPlanTour(selectedDestinationCity) }
            .padding(horizontal = 16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.TwoWheeler, null, tint = Color(0xFF0F172A), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Plan Tour →", color = Color(0xFF0F172A), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, softWrap = false)
          }
        }
      }
    }
  }
}

@Composable
private fun CalendarMetaPill(label: String) {
  Surface(
    shape = RoundedCornerShape(999.dp),
    color = Color(0xFFF5D49B).copy(alpha = 0.38f),
    border = BorderStroke(0.75.dp, ChampagneGlassTokens.GoldBorder),
  ) {
    Text(
      text = label,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.SemiBold,
      color = Color(0xFF6B4F1D),
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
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
  var showOverrideForm by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = Color.White,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(ChampagneGlassTokens.AmberPillBg)
              .border(1.dp, ChampagneGlassTokens.GoldBorderStrong, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Settings, contentDescription = null, tint = ChampagneGlassTokens.BronzeGold, modifier = Modifier.size(18.dp))
          }
          Column {
            Text("Calendar & Tour Settings", fontWeight = FontWeight.Bold, fontSize = 15.5.sp, color = Color(0xFF0F172A))
            Text(
              "Region & weekly off rules",
              style = MaterialTheme.typography.labelSmall,
              color = ChampagneGlassTokens.MutedSlate,
            )
          }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 1. Compact Location Strip
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Location & Region", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(regions, key = { it.first }) { (code, name) ->
              val selected = regionCode == code
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (selected) ChampagneGlassTokens.GoldAccent else Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, if (selected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder),
                modifier = Modifier.clickable { regionCode = code },
              ) {
                Text(
                  text = name,
                  fontSize = 11.5.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) Color(0xFF0F172A) else Color(0xFF334155),
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                )
              }
            }
          }
        }

        RiderDivider()

        // 2. Compact Weekly Off Preset
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Text("Weekly Off Preset", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            WorkSchedule.entries.forEach { ws ->
              val selected = workSchedule == ws
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) ChampagneGlassTokens.AmberPillBg else Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, if (selected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder),
                modifier = Modifier.clickable { workSchedule = ws },
              ) {
                Text(
                  text = ws.label,
                  fontSize = 11.5.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                  color = if (selected) ChampagneGlassTokens.BronzeGold else Color(0xFF0F172A),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
              }
            }
          }
          if (workSchedule == WorkSchedule.CUSTOM) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              DayOfWeek.entries.forEach { dow ->
                val checked = dow in customOffs
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (checked) RiderEmerald else Color(0xFFF1F5F9))
                    .clickable {
                      customOffs = if (checked && customOffs.size > 1) customOffs - dow else customOffs + dow
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = dow.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (checked) Color.White else ChampagneGlassTokens.MutedSlate,
                  )
                }
              }
            }
          }
        }

        RiderDivider()

        // 3. Collapsible Compact Office Holiday Override
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showOverrideForm = !showOverrideForm },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Office Holiday Override", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ChampagneGlassTokens.BronzeGold)
            Icon(
              imageVector = if (showOverrideForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
              contentDescription = null,
              tint = ChampagneGlassTokens.MutedSlate,
              modifier = Modifier.size(18.dp),
            )
          }
          AnimatedVisibility(visible = showOverrideForm) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.OutlinedTextField(
                  value = overrideName,
                  onValueChange = { overrideName = it; overrideStatus = null },
                  label = { Text("Holiday") },
                  placeholder = { Text("Foundation Day") },
                  singleLine = true,
                  modifier = Modifier.weight(1.2f),
                )
                androidx.compose.material3.OutlinedTextField(
                  value = overrideDate,
                  onValueChange = { overrideDate = it; overrideStatus = null },
                  label = { Text("yyyy-MM-dd") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
              }
              overrideStatus?.let {
                Text(it, fontSize = 11.sp, color = RiderEmerald, fontWeight = FontWeight.SemiBold)
              }
              androidx.compose.material3.FilledTonalButton(
                onClick = {
                  if (overrideName.isNotBlank() && overrideDate.trim().length == 10) {
                    onAddOfficeOverride(overrideName, overrideDate, regionCode)
                    overrideStatus = "Added '$overrideName' on $overrideDate"
                    overrideName = ""
                  }
                },
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(36.dp),
              ) {
                Text("+ Add Override", fontSize = 12.sp)
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onApply(regionCode, workSchedule, customOffs) },
        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGlassTokens.GoldAccent, contentColor = Color(0xFF0F172A)),
        shape = RoundedCornerShape(999.dp),
      ) {
        Text("Apply & Scan", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel", fontSize = 12.5.sp, color = ChampagneGlassTokens.MutedSlate) }
    },
  )
}

@Composable
private fun YearCalendarGrid(
  year: Int,
  selectedMonth: Int,
  selectedDate: LocalDate,
  today: LocalDate,
  holidaysByDate: Map<LocalDate, List<RegionalHoliday>>,
  toursByDate: Map<LocalDate, List<Tour>>,
  onSelectDate: (LocalDate) -> Unit,
  onSelectMonth: (Int) -> Unit,
) {
  val dayInitials = remember { listOf("S", "M", "T", "W", "T", "F", "S") }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    for (rowIdx in 0 until 4) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        for (colIdx in 0 until 3) {
          val month = rowIdx * 3 + colIdx + 1
          val ym = YearMonth.of(year, month)
          val daysInMonth = ym.lengthOfMonth()
          val firstOffset = ym.atDay(1).dayOfWeek.value % 7
          val isCurrentSelected = month == selectedMonth
          val monthHolidays = (1..daysInMonth).count { d -> holidaysByDate.containsKey(ym.atDay(d)) }
          val monthTours = (1..daysInMonth).any { d -> !toursByDate[ym.atDay(d)].isNullOrEmpty() }

          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.88f),
            border = BorderStroke(
              width = if (isCurrentSelected) 1.5.dp else 1.dp,
              color = if (isCurrentSelected) ChampagneGlassTokens.GoldAccent else ChampagneGlassTokens.GoldBorder,
            ),
            shadowElevation = if (isCurrentSelected) 3.dp else 1.dp,
            modifier = Modifier
              .weight(1f)
              .clickable { onSelectMonth(month) },
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().height(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = Month.of(month).getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.4.sp,
                  color = if (isCurrentSelected) ChampagneGlassTokens.BronzeGold else Color(0xFF0F172A),
                )
                Row(
                  horizontalArrangement = Arrangement.spacedBy(3.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (monthTours) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(AccentTeal))
                  }
                  if (monthHolidays > 0) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = Color(0xFFFEE2E2),
                    ) {
                      Text(
                        text = "$monthHolidays",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                      )
                    }
                  }
                }
              }

              // Weekday Initials Row (S M T W T F S)
              Row(modifier = Modifier.fillMaxWidth()) {
                dayInitials.forEach { ch ->
                  Text(
                    text = ch,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = ChampagneGlassTokens.MutedSlate,
                    modifier = Modifier.weight(1f),
                  )
                }
              }

              // Fixed 6 Week Rows -> uniform mini-month card height
              for (r in 0 until 6) {
                Row(modifier = Modifier.fillMaxWidth()) {
                  for (c in 0 until 7) {
                    val cellIdx = r * 7 + c
                    val dayNum = cellIdx - firstOffset + 1
                    if (dayNum in 1..daysInMonth) {
                      val date = ym.atDay(dayNum)
                      val isHol = holidaysByDate.containsKey(date)
                      val isTour = !toursByDate[date].isNullOrEmpty()
                      val isToday = date == today
                      val isDateSelected = date == selectedDate
                      Box(
                        modifier = Modifier
                          .weight(1f)
                          .height(16.dp)
                          .padding(1.dp)
                          .clip(RoundedCornerShape(4.dp))
                          .background(
                            when {
                              isHol -> Color(0xFFFEE2E2)
                              isDateSelected -> Color(0xFFF5D49B).copy(alpha = 0.55f)
                              isToday -> ChampagneGlassTokens.GoldAccent
                              isTour -> AccentTeal.copy(alpha = 0.18f)
                              else -> Color.Transparent
                            },
                          )
                          .clickable { onSelectDate(date) },
                        contentAlignment = Alignment.Center,
                      ) {
                        Text(
                          text = dayNum.toString(),
                          fontSize = 7.5.sp,
                          lineHeight = 9.sp,
                          softWrap = false,
                          maxLines = 1,
                          textAlign = TextAlign.Center,
                          style = LocalTextStyle.current.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                          ),
                          fontWeight = if (isHol || isToday || isDateSelected) FontWeight.Bold else FontWeight.Normal,
                          color = when {
                            isHol -> Color(0xFFDC2626)
                            isToday && !isDateSelected -> Color(0xFF0F172A)
                            isDateSelected -> ChampagneGlassTokens.BronzeGold
                            else -> Color(0xFF0F172A)
                          },
                        )
                      }
                    } else {
                      Box(modifier = Modifier.weight(1f).height(16.dp))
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
