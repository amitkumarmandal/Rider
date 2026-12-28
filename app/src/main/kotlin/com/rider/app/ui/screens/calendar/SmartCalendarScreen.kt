package com.rider.app.ui.screens.calendar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rider.app.core.domain.SmartCalendarEngine
import com.rider.app.core.domain.TourPlanningEngine
import com.rider.app.core.model.WindowType
import com.rider.app.core.model.WorkSchedule
import com.rider.app.data.RiderRepository
import com.rider.app.ui.components.BadgeChip
import com.rider.app.ui.components.formatInr
import com.rider.app.ui.theme.RiderAmber
import com.rider.app.ui.theme.RiderEmerald
import com.rider.app.ui.theme.RiderTeal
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
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text("Smart Calendar & Long-Weekend Finder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
      Text("Region holidays + office weekend & bridge-day optimizer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    // Config Card
    item {
      Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Region & Work Schedule", fontWeight = FontWeight.SemiBold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(regions) { (code, name) ->
              FilterChip(
                selected = selectedRegion == code,
                onClick = { selectedRegion = code },
                label = { Text(name) },
              )
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WorkSchedule.entries) { ws ->
              FilterChip(
                selected = schedule == ws,
                onClick = { schedule = ws },
                label = { Text(ws.label) },
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Paid Leave Quota: $paidLeaveQuota days", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilledTonalIconButton(onClick = { paidLeaveQuota = (paidLeaveQuota - 1).coerceAtLeast(0) }) { Text("-") }
              FilledTonalIconButton(onClick = { paidLeaveQuota = (paidLeaveQuota + 1).coerceAtMost(40) }) { Text("+") }
            }
          }
          Text("Departure City", style = MaterialTheme.typography.labelMedium)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Text("12-Month Scrubber ($currentYear)", fontWeight = FontWeight.SemiBold)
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

    // Smart Tour Windows
    item {
      Text("Best Tour Windows (${filteredWindows.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }

    items(filteredWindows, key = { it.id }) { win ->
      val isBridge = win.type == WindowType.BRIDGE_DAY
      ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            BadgeChip(
              label = if (isBridge) "BRIDGE DAY (+${win.leaveDaysRequired} LEAVE)" else "LONG WEEKEND (0 LEAVE)",
              containerColor = if (isBridge) RiderAmber.copy(alpha = 0.2f) else RiderEmerald.copy(alpha = 0.2f),
              contentColor = if (isBridge) RiderAmber else RiderEmerald,
            )
            Text("${win.totalDays} Days", fontWeight = FontWeight.Bold, color = RiderTeal)
          }
          Text(win.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
          Text(win.explanation, style = MaterialTheme.typography.bodySmall)
          Text("Recommended Getaways from $departureCity:", style = MaterialTheme.typography.labelMedium)
          var chosenDest by remember(win.id) { mutableStateOf(win.recommendedDestinations.firstOrNull()?.city ?: "Goa") }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(Icons.Default.FlightTakeoff, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Plan Tour for This Window ($chosenDest)")
          }
        }
      }
    }

    // Region Holiday List
    item {
      Text("Regional Holidays (${regionHolidays.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
    items(regionHolidays, key = { it.id }) { h ->
      val dow = runCatching { LocalDate.parse(h.dateIso).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH) }.getOrDefault("")
      OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.EventAvailable, null, tint = RiderTeal)
            Column {
              Text(h.name, fontWeight = FontWeight.SemiBold)
              Text("${h.dateIso} ($dow) • ${h.regionName}", style = MaterialTheme.typography.bodySmall)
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
