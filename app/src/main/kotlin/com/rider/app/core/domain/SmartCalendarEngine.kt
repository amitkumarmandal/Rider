package com.rider.app.core.domain

import com.rider.app.core.model.GetawaySuggestion
import com.rider.app.core.model.RegionalHoliday
import com.rider.app.core.model.SmartWindow
import com.rider.app.core.model.TourTheme
import com.rider.app.core.model.WindowType
import com.rider.app.core.model.WorkSchedule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object SmartCalendarEngine {
  private val shortDateFmt = DateTimeFormatter.ofPattern("dd MMM")

  fun isScheduledOffDay(
    date: LocalDate,
    schedule: WorkSchedule,
    customOffDays: Set<DayOfWeek> = emptySet(),
  ): Boolean {
    return when (schedule) {
      WorkSchedule.FIVE_DAY ->
        date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
      WorkSchedule.SIX_DAY -> date.dayOfWeek == DayOfWeek.SUNDAY
      WorkSchedule.ALT_SATURDAY -> {
        if (date.dayOfWeek == DayOfWeek.SUNDAY) return true
        if (date.dayOfWeek != DayOfWeek.SATURDAY) return false
        val weekOfMonth = ((date.dayOfMonth - 1) / 7) + 1
        weekOfMonth == 2 || weekOfMonth == 4
      }
      WorkSchedule.ODD_SATURDAY -> {
        if (date.dayOfWeek == DayOfWeek.SUNDAY) return true
        if (date.dayOfWeek != DayOfWeek.SATURDAY) return false
        val weekOfMonth = ((date.dayOfMonth - 1) / 7) + 1
        weekOfMonth == 1 || weekOfMonth == 3
      }
      WorkSchedule.CUSTOM -> date.dayOfWeek in customOffDays
    }
  }

  /**
   * Scans [year] for LONG_WEEKEND and BRIDGE_DAY opportunities given [holidays],
   * [officeOverrideHolidays], [schedule], [customOffDays], [paidLeaveQuota], and [departureCity].
   */
  fun findSmartWindows(
    holidays: List<RegionalHoliday>,
    regionCode: String,
    schedule: WorkSchedule,
    paidLeaveQuota: Int,
    departureCity: String,
    year: Int,
    customOffDays: Set<DayOfWeek> = emptySet(),
    officeOverrideHolidays: List<RegionalHoliday> = emptyList(),
  ): List<SmartWindow> {
    val regionHolidays =
      (holidays + officeOverrideHolidays)
        .filter { it.regionCode == "IN-ALL" || it.regionCode == regionCode }
        .distinctBy { it.dateIso to it.name }
    val holidayByDate =
      regionHolidays.mapNotNull { h ->
        runCatching { LocalDate.parse(h.dateIso) to h }.getOrNull()
      }.groupBy({ it.first }, { it.second })

    val start = LocalDate.of(year, 1, 1)
    val end = LocalDate.of(year, 12, 31)
    val totalDaysInYear = ChronoUnit.DAYS.between(start, end).toInt() + 1

    fun isFreeDay(d: LocalDate): Boolean =
      isScheduledOffDay(d, schedule, customOffDays) || holidayByDate.containsKey(d)

    val discovered = mutableListOf<SmartWindow>()
    val seenRanges = mutableSetOf<Pair<LocalDate, LocalDate>>()

    // Pass 1: Natural Long Weekends (3+ contiguous free days, 0 leave)
    var cursor = start
    while (!cursor.isAfter(end)) {
      if (isFreeDay(cursor)) {
        var blockEnd = cursor
        while (!blockEnd.plusDays(1).isAfter(end) && isFreeDay(blockEnd.plusDays(1))) {
          blockEnd = blockEnd.plusDays(1)
        }
        val length = ChronoUnit.DAYS.between(cursor, blockEnd).toInt() + 1
        val matched = collectHolidayNames(cursor, blockEnd, holidayByDate)
        if (length >= 3 && (matched.isNotEmpty() || length >= 3)) {
          val key = cursor to blockEnd
          if (seenRanges.add(key)) {
            discovered +=
              SmartWindow(
                id = "lw_${cursor}_${blockEnd}",
                title = "${matched.firstOrNull() ?: "Long Weekend"} Escape",
                type = WindowType.LONG_WEEKEND,
                startDateIso = cursor.toString(),
                endDateIso = blockEnd.toString(),
                totalDays = length,
                leaveDaysRequired = 0,
                suggestedLeaveDatesIso = emptyList(),
                matchingHolidays = matched,
                explanation =
                  "Zero leave needed! ${cursor.format(shortDateFmt)} – ${blockEnd.format(shortDateFmt)} gives $length consecutive off days.",
                recommendedDestinations = recommendGetaways(departureCity, length),
              )
          }
        }
        cursor = blockEnd.plusDays(1)
      } else {
        cursor = cursor.plusDays(1)
      }
    }

    // Pass 2: Bridge-Day Windows (1 to 2 working days bridged between free days/holidays)
    if (paidLeaveQuota > 0) {
      val maxBridgeLeaves = minOf(2, paidLeaveQuota)
      for (offset in 0 until totalDaysInYear) {
        val holidayDate = start.plusDays(offset.toLong())
        if (!holidayByDate.containsKey(holidayDate)) continue

        for (bridgeCount in 1..maxBridgeLeaves) {
          // Try extending forward and backward up to 9 days containing this holiday
          for (windowLen in 4..9) {
            for (shiftBack in 0 until windowLen) {
              val wStart = holidayDate.minusDays(shiftBack.toLong())
              val wEnd = wStart.plusDays((windowLen - 1).toLong())
              if (wStart.isBefore(start) || wEnd.isAfter(end)) continue
              // Trim outer edges so window starts & ends on free days
              if (!isFreeDay(wStart) || !isFreeDay(wEnd)) continue

              val workDays = mutableListOf<LocalDate>()
              var d = wStart
              while (!d.isAfter(wEnd)) {
                if (!isFreeDay(d)) workDays += d
                d = d.plusDays(1)
              }
              if (workDays.size == bridgeCount) {
                val key = wStart to wEnd
                if (seenRanges.add(key)) {
                  val matched = collectHolidayNames(wStart, wEnd, holidayByDate)
                  val leaveStr =
                    workDays.joinToString(", ") {
                      "${it.dayOfWeek.name.take(3).lowercase().replaceFirstChar(Char::uppercase)} (${it.format(shortDateFmt)})"
                    }
                  discovered +=
                    SmartWindow(
                      id = "bd_${wStart}_${wEnd}",
                      title = "${matched.firstOrNull() ?: "Holiday"} Bridge Plan",
                      type = WindowType.BRIDGE_DAY,
                      startDateIso = wStart.toString(),
                      endDateIso = wEnd.toString(),
                      totalDays = windowLen,
                      leaveDaysRequired = bridgeCount,
                      suggestedLeaveDatesIso = workDays.map { it.toString() },
                      matchingHolidays = matched,
                      explanation =
                        "Take $bridgeCount leave on $leaveStr + ${matched.joinToString(" & ")} & weekend for a $windowLen-day tour (${wStart.format(shortDateFmt)} – ${wEnd.format(shortDateFmt)}).",
                      recommendedDestinations = recommendGetaways(departureCity, windowLen),
                    )
                }
              }
            }
          }
        }
      }
    }

    // Deduplicate overlapping identical-start windows keeping the highest efficiency / longest span
    return discovered
      .sortedWith(
        compareBy<SmartWindow> { it.startDateIso }
          .thenBy { it.leaveDaysRequired }
          .thenByDescending { it.totalDays }
      )
  }

  private fun collectHolidayNames(
    start: LocalDate,
    end: LocalDate,
    holidayByDate: Map<LocalDate, List<RegionalHoliday>>,
  ): List<String> {
    val names = mutableListOf<String>()
    var d = start
    while (!d.isAfter(end)) {
      holidayByDate[d]?.forEach { names += it.name }
      d = d.plusDays(1)
    }
    return names.distinct()
  }

  fun recommendGetaways(departureCity: String, days: Int): List<GetawaySuggestion> {
    val origin = TourPlanningEngine.findCity(departureCity)
    val maxIdealKm =
      when {
        days <= 2 -> 260
        days == 3 -> 480
        days in 4..5 -> 750
        else -> 2500
      }
    return TourPlanningEngine.cityCatalog
      .filter { !it.name.equals(origin.name, ignoreCase = true) }
      .map { dest ->
        val km = TourPlanningEngine.haversineKm(origin.lat, origin.lng, dest.lat, dest.lng).coerceAtLeast(65)
        dest to km
      }
      .sortedBy { (dest, km) ->
        val penalty = if (km > maxIdealKm) (km - maxIdealKm) * 3 else 0
        penalty + kotlin.math.abs(km - (maxIdealKm * 0.55)).toInt() + dest.name.length
      }
      .take(4)
      .map { (dest, km) ->
        GetawaySuggestion(
          city = dest.name,
          theme = dest.primaryTheme,
          distanceKm = km,
          estimatedBudgetInr = (days * 2600) + (km * 6),
          highlight = dest.tagline,
        )
      }
  }
}
