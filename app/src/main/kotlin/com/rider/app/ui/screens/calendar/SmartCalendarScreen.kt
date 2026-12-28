package com.rider.app.ui.screens.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.SmartCalendarEngine
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.WindowType
import com.rider.app.core.model.WorkSchedule
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.*
import com.rider.app.ui.theme.*
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun SmartCalendarScreen(
  repository: RiderRepository,
  onPlanTourFromWindow: (origin: String, destination: String, startIso: String, endIso: String) -> Unit,
) {
  val holidays by repository.holidays.collectAsState()
  val currentUser by repository.currentUser.collectAsState()

  val regions = remember {
    listOf(
      "IN-MH" to "Maharashtra",
      "IN-KA" to "Karnataka",
      "IN-DL" to "Delhi NCR",
      "IN-GJ" to "Gujarat",
      "IN-RJ" to "Rajasthan",
      "IN-ALL" to "Pan-India",
    )
  }
  var selectedRegion by remember { mutableStateOf("IN-MH") }
  var schedule by remember { mutableStateOf(WorkSchedule.FIVE_DAY) }
  var paidLeaveQuota by remember { mutableIntStateOf(12) }
  var departureCity by remember(currentUser) { mutableStateOf(currentUser?.homeCity ?: "Pune") }
  val currentYear = remember { LocalDate.now().year }
  var selectedMonth by remember { mutableIntStateOf(LocalDate.now().monthValue) }
  var showAllMonths by remember { mutableStateOf(true) }

  val smartWindows = remember(holidays, selectedRegion, schedule, paidLeaveQuota, departureCity, currentYear) {
    SmartCalendarEngine.findSmartWindows(
      holidays = holidays,
      regionCode = selectedRegion,
      schedule = schedule,
      paidLeaveQuota = paidLeaveQuota,
      departureCity = departureCity,
      year = currentYear,
    )
  }

  val filteredWindows = remember(smartWindows, selectedMonth, showAllMonths) {
    if (showAllMonths) smartWindows
    else smartWindows.filter { LocalDate.parse(it.startDateIso).monthValue == selectedMonth }
  }

  val regionHolidays = remember(holidays, selectedRegion, selectedMonth, showAllMonths) {
    holidays
      .filter { it.regionCode == "IN-ALL" || it.regionCode == selectedRegion }
      .filter {
        if (showAllMonths) true
        else runCatching { LocalDate.parse(it.dateIso).monthValue == selectedMonth }.getOrDefault(true)
      }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(RiderSpacing.md),
    verticalArrangement = Arrangement.spacedBy(RiderSpacing.md),
  ) {
    item {
      RiderSectionHeader(
        title = "Smart Calendar & Bridge Finder",
        subtitle = "Region holidays paired with office weekends & optimal leave windows",
      )
    }

    // Config Card
    item {
      RiderHairlineCard {
        Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
          Text("Region & Work Schedule", style = MaterialTheme.typography.titleSmall)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            items(regions) { (code, name) ->
              FilterChip(selected = selectedRegion == code, onClick = { selectedRegion = code }, label = { Text(name) })
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            items(WorkSchedule.entries) { ws ->
              FilterChip(selected = schedule == ws, onClick = { schedule = ws }, label = { Text(ws.label) })
            }
          }
          RiderDivider()
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Paid Leave Quota", style = MaterialTheme.typography.titleSmall)
              Text("$paidLeaveQuota days available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              FilledTonalIconButton(onClick = { paidLeaveQuota = (paidLeaveQuota - 1).coerceAtLeast(0) }) { Text("-") }
              FilledTonalIconButton(onClick = { paidLeaveQuota = (paidLeaveQuota + 1).coerceAtMost(40) }) { Text("+") }
            }
          }
          Text("Departure City", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            items(TourPlanningEngine.cityCatalog.take(8)) { city ->
              FilterChip(
                selected = departureCity.equals(city.name, ignoreCase = true),
                onClick = { departureCity = city.name },
                label = { Text(city.name) },
              )
            }
          }
        }
      }
    }

    // 12-Month Horizontal Scrubber
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("12-Month Scrubber ($currentYear)", style = MaterialTheme.typography.titleSmall)
        FilterChip(
          selected = showAllMonths,
          onClick = { showAllMonths = !showAllMonths },
          label = { Text(if (showAllMonths) "Showing All" else "Month Filter") },
        )
      }
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items((1..12).toList()) { m ->
          val label = Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
          FilterChip(
            selected = !showAllMonths && selectedMonth == m,
            onClick = {
              selectedMonth = m
              showAllMonths = false
            },
            label = { Text(label) },
          )
        }
      }
    }

    item {
      RiderSectionHeader(title = "Recommended Tour Windows (${filteredWindows.size})")
    }

    if (filteredWindows.isEmpty()) {
      item {
        RiderEmptyState(
          icon = Icons.Default.CalendarMonth,
          title = "No windows in this month",
          subtitle = "Switch back to All Months or adjust your paid leave quota to reveal bridge-day getaways.",
          ctaLabel = "Show All 12 Months",
          onCtaClick = { showAllMonths = true },
        )
      }
    } else {
      items(filteredWindows, key = { it.id }) { win ->
        val isBridge = win.type == WindowType.BRIDGE_DAY
        RiderHairlineCard {
          Column(modifier = Modifier.padding(RiderSpacing.md), verticalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              BadgeChip(
                label = if (isBridge) "BRIDGE DAY (+${win.leaveDaysRequired} LEAVE)" else "LONG WEEKEND (0 LEAVE)",
                containerColor = if (isBridge) RiderAmber.copy(alpha = 0.14f) else RiderEmerald.copy(alpha = 0.14f),
                contentColor = if (isBridge) RiderAmber else RiderEmerald,
              )
              Text("${win.totalDays} Days", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(win.title, style = MaterialTheme.typography.titleMedium)
            Text(win.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Suggested Getaways from $departureCity", style = MaterialTheme.typography.labelMedium)
            var chosenDest by remember(win.id) { mutableStateOf(win.recommendedDestinations.firstOrNull()?.city ?: "Goa") }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(RiderSpacing.xs)) {
              items(win.recommendedDestinations) { g ->
                FilterChip(
                  selected = chosenDest == g.city,
                  onClick = { chosenDest = g.city },
                  label = { Text("${g.city} (${g.distanceKm} km • ${formatInr(g.estimatedBudgetInr)})") },
                )
              }
            }
            Button(
              onClick = { onPlanTourFromWindow(departureCity, chosenDest, win.startDateIso, win.endDateIso) },
              shape = RoundedCornerShape(RiderRadii.pill),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.FlightTakeoff, null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(RiderSpacing.xs))
              Text("Plan Tour for This Window ($chosenDest)")
            }
          }
        }
      }
    }

    item {
      RiderSectionHeader(title = "Regional Holidays (${regionHolidays.size})")
    }
    items(regionHolidays, key = { it.id }) { h ->
      val dow = runCatching { LocalDate.parse(h.dateIso).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) }.getOrDefault("")
      RiderHairlineCard(radius = RiderRadii.md) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(RiderSpacing.sm),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RiderSpacing.sm)) {
            Icon(Icons.Default.EventAvailable, null, tint = MaterialTheme.colorScheme.primary)
            Column {
              Text(h.name, style = MaterialTheme.typography.titleSmall)
              Text("${h.dateIso} ($dow) • ${h.regionName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          if (dow.equals("Thursday", true) || dow.equals("Tuesday", true)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "Bridge Opportunity", tint = RiderAmber)
          }
        }
      }
    }
  }
}
