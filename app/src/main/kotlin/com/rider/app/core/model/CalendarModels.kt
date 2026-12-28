package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class WorkSchedule(val label: String) {
  FIVE_DAY("5-Day (Sat & Sun Off)"),
  SIX_DAY("6-Day (Sun Off)"),
  ALT_SATURDAY("Alt Saturday (2nd & 4th Off)"),
}

@Serializable
enum class WindowType {
  LONG_WEEKEND,
  BRIDGE_DAY,
}

@Serializable
data class RegionalHoliday(
  val id: String,
  val name: String,
  val dateIso: String,
  val regionCode: String,
  val regionName: String,
  val isOptional: Boolean = false,
)

@Serializable
data class SmartWindow(
  val id: String,
  val title: String,
  val type: WindowType,
  val startDateIso: String,
  val endDateIso: String,
  val totalDays: Int,
  val leaveDaysRequired: Int,
  val suggestedLeaveDatesIso: List<String>,
  val matchingHolidays: List<String>,
  val explanation: String,
  val recommendedDestinations: List<GetawaySuggestion>,
)

@Serializable
data class GetawaySuggestion(
  val city: String,
  val theme: TourTheme,
  val distanceKm: Int,
  val estimatedBudgetInr: Int,
  val highlight: String,
)
