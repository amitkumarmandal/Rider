package com.rider.app.core.domain

import com.rider.app.core.model.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.*

data class CityMeta(
  val name: String,
  val state: String,
  val lat: Double,
  val lng: Double,
  val hasAirport: Boolean,
  val hasRail: Boolean,
  val primaryTheme: TourTheme,
  val tagline: String,
  val highlightSpots: List<String>,
)

data class BudgetBreakdown(
  val lodgingInr: Int,
  val foodInr: Int,
  val travelInr: Int,
  val otherInr: Int,
  val totalInr: Int,
  val perPersonInr: Int,
) {
  val lodgingPct: Int get() = if (totalInr == 0) 0 else ((lodgingInr * 100f) / totalInr).roundToInt()
  val foodPct: Int get() = if (totalInr == 0) 0 else ((foodInr * 100f) / totalInr).roundToInt()
  val travelPct: Int get() = if (totalInr == 0) 0 else ((travelInr * 100f) / totalInr).roundToInt()
  val otherPct: Int get() = if (totalInr == 0) 0 else (100 - lodgingPct - foodPct - travelPct).coerceAtLeast(0)
}

enum class PendingActionTarget {
  HOTEL,
  PACKING,
  MEMBERS,
  ITINERARY,
  BIKES,
}

data class PendingActionItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val isUrgent: Boolean,
  val target: PendingActionTarget,
)

object TourPlanningEngine {
  val cityCatalog: List<CityMeta> = listOf(
    CityMeta("Pune", "Maharashtra", 18.5204, 73.8567, true, true, TourTheme.CITY, "Deccan Rider Hub", listOf("Sinhagad Fort", "Shaniwar Wada")),
    CityMeta("Mumbai", "Maharashtra", 19.0760, 72.8777, true, true, TourTheme.CITY, "Coastal Metropolis", listOf("Marine Drive", "Gateway of India")),
    CityMeta("Lonavala", "Maharashtra", 18.7557, 73.4091, false, true, TourTheme.MOUNTAIN, "Misty Sahyadri Ghats", listOf("Tiger's Leap", "Bhushi Dam", "Karla Caves")),
    CityMeta("Mahabaleshwar", "Maharashtra", 17.9307, 73.6477, false, false, TourTheme.MOUNTAIN, "Strawberry Valley & Passes", listOf("Arthur's Seat", "Venna Lake", "Pratapgad Fort")),
    CityMeta("Goa", "Goa", 15.2993, 74.1240, true, true, TourTheme.BEACH, "Konkan Coast & Ride Trails", listOf("Chapora Fort", "Dudhsagar Falls", "Palolem Beach")),
    CityMeta("Gokarna", "Karnataka", 14.5479, 74.3188, false, true, TourTheme.BEACH, "Cliffside Coves & Temples", listOf("Om Beach", "Mirjan Fort", "Kudle Beach")),
    CityMeta("Coorg", "Karnataka", 12.3375, 75.8069, false, false, TourTheme.WILDLIFE, "Coffee Estates & Mist", listOf("Abbey Falls", "Raja's Seat", "Dubare Elephant Camp")),
    CityMeta("Hampi", "Karnataka", 15.3350, 76.4600, false, true, TourTheme.HISTORIC, "Boulder Ruins & Heritage", listOf("Virupaksha Temple", "Vittala Temple", "Matanga Hill")),
    CityMeta("Bengaluru", "Karnataka", 12.9716, 77.5946, true, true, TourTheme.CITY, "Southern Tech & Ride Base", listOf("Nandi Hills", "Cubbon Park")),
    CityMeta("Munnar", "Kerala", 10.0889, 77.0595, false, false, TourTheme.MOUNTAIN, "Tea Gardens & Hairpin Bends", listOf("Top Station", "Eravikulam Park", "Mattupetty Dam")),
    CityMeta("Pondicherry", "Puducherry", 11.9416, 79.8083, true, true, TourTheme.BEACH, "French Quarter & Sunrise Coast", listOf("Promenade Beach", "Auroville", "Paradise Beach")),
    CityMeta("Udaipur", "Rajasthan", 24.5854, 73.7125, true, true, TourTheme.HISTORIC, "City of Lakes & Palaces", listOf("City Palace", "Lake Pichola", "Sajjangarh")),
    CityMeta("Jaipur", "Rajasthan", 26.9124, 75.7873, true, true, TourTheme.HISTORIC, "Pink City Forts & Rides", listOf("Amer Fort", "Nahargarh Fort", "Hawa Mahal")),
    CityMeta("Jaisalmer", "Rajasthan", 26.9157, 70.9083, true, true, TourTheme.CAMPING, "Thar Desert Dunes & Camps", listOf("Sam Sand Dunes", "Jaisalmer Fort", "Longewala")),
    CityMeta("Rann of Kutch", "Gujarat", 23.7337, 69.8597, false, false, TourTheme.CAMPING, "White Salt Desert Starlight", listOf("White Rann", "Kalo Dungar", "Dholavira")),
    CityMeta("Manali", "Himachal Pradesh", 32.2432, 77.1892, false, false, TourTheme.MOUNTAIN, "Himalayan Passes & Pine Trails", listOf("Atal Tunnel", "Solang Valley", "Sissu")),
    CityMeta("Spiti Valley", "Himachal Pradesh", 32.2461, 78.0349, false, false, TourTheme.ADVENTURE, "High-Altitude Cold Desert", listOf("Key Monastery", "Chandratal Lake", "Kaza")),
    CityMeta("Leh", "Ladakh", 34.1526, 77.5771, true, false, TourTheme.ADVENTURE, "Khardung La & Pangong Expedition", listOf("Pangong Tso", "Nubra Valley", "Magnetic Hill")),
    CityMeta("Rishikesh", "Uttarakhand", 30.0869, 78.2676, false, true, TourTheme.SPIRITUAL, "Ganga Rapids & Mountain Camps", listOf("Laxman Jhula", "Triveni Ghat", "Neer Garh Waterfall")),
    CityMeta("Varanasi", "Uttar Pradesh", 25.3176, 82.9739, true, true, TourTheme.SPIRITUAL, "Ancient Ghats & Heritage", listOf("Dashashwamedh Ghat", "Kashi Vishwanath", "Sarnath")),
    CityMeta("Darjeeling", "West Bengal", 27.0410, 88.2663, false, true, TourTheme.MOUNTAIN, "Kanchenjunga Dawn & Tea Hills", listOf("Tiger Hill", "Batasia Loop", "Happy Valley")),
    CityMeta("Kolkata", "West Bengal", 22.5726, 88.3639, true, true, TourTheme.CITY, "City of Joy & Eastern Hub", listOf("Victoria Memorial", "Howrah Bridge", "Prinsep Ghat")),
    CityMeta("Digha", "West Bengal", 21.6266, 87.5074, false, true, TourTheme.BEACH, "Bay of Bengal Coastal Highway", listOf("New Digha Beach", "Mandarmani Coast", "Shankarpur")),
    CityMeta("Shantiniketan", "West Bengal", 23.6776, 87.6853, false, true, TourTheme.HISTORIC, "Tagore's Heritage & Baul Folk", listOf("Visva-Bharati", "Sonajhuri Haat", "Kopai River")),
    CityMeta("Delhi", "Delhi", 28.6139, 77.2090, true, true, TourTheme.CITY, "Northern Gateway", listOf("India Gate", "Qutub Minar")),
  )

  fun findCityOrNull(query: String): CityMeta? {
    val trimmed = query.trim()
    if (trimmed.isBlank()) return null
    val base = trimmed.substringBefore(",").trim()
    return cityCatalog.firstOrNull { it.name.equals(trimmed, ignoreCase = true) || it.name.equals(base, ignoreCase = true) }
      ?: cityCatalog.firstOrNull { it.name.contains(base, ignoreCase = true) }
  }

  fun findCity(query: String): CityMeta = findCityOrNull(query) ?: cityCatalog.first()

  fun searchCities(query: String): List<CityMeta> {
    if (query.isBlank()) return cityCatalog.take(8)
    return cityCatalog.filter {
      it.name.contains(query.trim(), ignoreCase = true) ||
        it.state.contains(query.trim(), ignoreCase = true)
    }
  }

  fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Int {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    // Apply 1.22 road-curvature factor for realistic Indian road routing
    return (r * c * 1.22).roundToInt().coerceAtLeast(15)
  }

  fun isTransitModeAvailable(mode: TransitMode, origin: String, destination: String): Pair<Boolean, String?> {
    val o = findCityOrNull(origin)
    val d = findCityOrNull(destination)
    if (o == null || d == null) return true to null
    return when (mode) {
      TransitMode.FLIGHT ->
        if (o.hasAirport && d.hasAirport) true to null
        else false to "No direct airport link between ${o.name} & ${d.name}"
      TransitMode.TRAIN ->
        if (o.hasRail && d.hasRail) true to null
        else false to "No direct railhead at ${if (!o.hasRail) o.name else d.name}"
      else -> true to null
    }
  }

  fun travelClassesForMode(mode: TransitMode): List<String> = when (mode) {
    TransitMode.BIKE -> listOf("Cruiser / Adventure", "Touring Group", "Sports Tourer")
    TransitMode.CAR -> listOf("SUV / 4x4", "Sedan / Hatchback", "Tempo Traveller")
    TransitMode.TRAIN -> listOf("3A AC", "2A AC", "1A First AC", "Vande Bharat CC", "Sleeper")
    TransitMode.FLIGHT -> listOf("Economy", "Premium Economy", "Business")
    TransitMode.BUS -> listOf("AC Sleeper", "Volvo Semi-Sleeper", "Non-AC Express")
  }

  fun estimateTransitDurationMinutes(distanceKm: Int, mode: TransitMode, pauseEveryKm: Int, restMinutes: Int): Int {
    val speedKmh = when (mode) {
      TransitMode.BIKE -> 52.0
      TransitMode.CAR -> 58.0
      TransitMode.TRAIN -> 68.0
      TransitMode.FLIGHT -> 620.0
      TransitMode.BUS -> 46.0
    }
    val baseMinutes = ((distanceKm / speedKmh) * 60).roundToInt()
    val overhead = when (mode) {
      TransitMode.BIKE -> {
        val stops = if (pauseEveryKm > 0) distanceKm / pauseEveryKm else 0
        stops * restMinutes
      }
      TransitMode.FLIGHT -> 150
      TransitMode.TRAIN -> 30
      else -> 20
    }
    return (baseMinutes + overhead).coerceAtLeast(45)
  }

  fun suggestInstantTitle(destination: String, theme: TourTheme, style: TripStyle): String {
    val dest = destination.ifBlank { "Mystery Getaway" }
    return when (style) {
      TripStyle.ADVENTURE_RIDE -> "$dest Throttle Expedition"
      TripStyle.WEEKEND_GETAWAY -> "$dest Weekend Escape"
      TripStyle.FAMILY_VACATION -> "$dest Family Retreat"
      TripStyle.ROAD_TRIP -> "$dest Highway Odyssey"
      TripStyle.CULTURAL_HERITAGE -> "$dest Heritage Trail"
      else -> "$dest ${theme.displayName} Tour"
    }
  }

  fun deduplicateTitle(candidateTitle: String, existingTitles: List<String>): String {
    val normalized = candidateTitle.trim().ifBlank { "Untitled Rider Tour" }
    val existingSet = existingTitles.map { it.trim().lowercase() }.toSet()
    if (normalized.lowercase() !in existingSet) return normalized
    var idx = 2
    while ("$normalized ($idx)".lowercase() in existingSet) {
      idx++
    }
    return "$normalized ($idx)"
  }

  fun computeDaysNights(startDateIso: String, endDateIso: String): Pair<Int, Int> {
    return runCatching {
      val start = LocalDate.parse(startDateIso)
      val end = LocalDate.parse(endDateIso)
      val days = (ChronoUnit.DAYS.between(start, end).toInt() + 1).coerceAtLeast(1)
      val nights = (days - 1).coerceAtLeast(0)
      days to nights
    }.getOrDefault(3 to 2)
  }

  fun Tour.matchesListCategory(category: TourListCategory): Boolean = when (category) {
    TourListCategory.ALL -> true
    TourListCategory.BEACH -> theme == TourTheme.BEACH
    TourListCategory.MOUNTAIN -> theme == TourTheme.MOUNTAIN
    TourListCategory.CAMPING -> theme == TourTheme.CAMPING
    TourListCategory.DESERT -> destination.contains("Kutch", true) || destination.contains("Jaisalmer", true)
    TourListCategory.BIKE_RIDE -> transitMode == TransitMode.BIKE || tripStyle == TripStyle.ADVENTURE_RIDE
    TourListCategory.ROMANTIC -> tripStyle == TripStyle.LUXURY_LEISURE
    TourListCategory.OTHER ->
      theme in setOf(TourTheme.SPIRITUAL, TourTheme.HISTORIC, TourTheme.WILDLIFE, TourTheme.ADVENTURE, TourTheme.CITY) &&
        transitMode != TransitMode.BIKE
  }

  fun computeBudgetSummary(tour: Tour): BudgetBreakdown {
    val pax = if (tour.members.isNotEmpty()) tour.members.size else tour.capacity.coerceAtLeast(1)
    val (_, nights) = computeDaysNights(tour.startDateIso, tour.endDateIso)

    val lodging =
      if (tour.hotels.isNotEmpty()) {
        tour.hotels.filter { it.isIncluded }.sumOf { it.nightlyRateInr * it.nights * it.roomCount }
      } else {
        tour.nightlyRateInr * nights.coerceAtLeast(1) * tour.roomCount.coerceAtLeast(1)
      }

    val food =
      if (tour.meals.isNotEmpty()) {
        tour.meals.filter { it.isIncluded && !it.coveredByHotelPlan }.sumOf { it.costInr * pax }
      } else {
        val (days, _) = computeDaysNights(tour.startDateIso, tour.endDateIso)
        tour.dailyMealBudgetPerPersonInr * days * pax
      }

    val travel =
      if (tour.travelLegs.isNotEmpty()) {
        tour.travelLegs.filter { it.isIncluded }.sumOf { it.fareInr }
      } else {
        val multiplier = if (tour.isRoundTrip) 2 else 1
        when (tour.transitMode) {
          TransitMode.BIKE -> (tour.distanceKm * 4 * tour.motorcycleCount.coerceAtLeast(1) * multiplier)
          TransitMode.CAR -> (tour.distanceKm * 12 * multiplier)
          TransitMode.FLIGHT -> (5500 * pax * multiplier)
          TransitMode.TRAIN -> (1400 * pax * multiplier)
          TransitMode.BUS -> (1100 * pax * multiplier)
        }
      }

    val spotTickets = tour.spots.filter { it.isIncluded }.sumOf { it.ticketPriceInr * pax }
    val miscLedger =
      tour.ledger
        .filter { it.type == LedgerEntryType.FUND_EXPENSE || it.type == LedgerEntryType.SELF_PAID }
        .filter { it.expenseCategory == ExpenseCategory.OTHER }
        .sumOf { it.amountInr }
    val other = spotTickets + miscLedger
    val total = (lodging + food + travel + other).coerceAtLeast(0)
    return BudgetBreakdown(
      lodgingInr = lodging,
      foodInr = food,
      travelInr = travel,
      otherInr = other,
      totalInr = total,
      perPersonInr = total / pax,
    )
  }

  fun computePendingActions(tour: Tour, today: LocalDate = LocalDate.now()): List<PendingActionItem> {
    if (tour.status == TourStatus.COMPLETED || tour.status == TourStatus.CANCELLED) return emptyList()
    val isUrgent =
      runCatching {
        val dep = LocalDate.parse(tour.startDateIso)
        val diff = ChronoUnit.DAYS.between(today, dep)
        diff in 0..3
      }.getOrDefault(false)

    val actions = mutableListOf<PendingActionItem>()
    if (tour.hotels.isEmpty() || tour.hotels.any { it.bookingStatus == BookingStatus.NOT_BOOKED }) {
      actions += PendingActionItem(
        id = "act_hotel",
        title = "Confirm Stay Booking",
        subtitle = "Hotel status is still pending / not booked",
        isUrgent = isUrgent,
        target = PendingActionTarget.HOTEL,
      )
    }
    val unpackedCount = tour.packingList.count { !it.isPacked }
    if (tour.packingList.isEmpty() || unpackedCount > 0) {
      actions += PendingActionItem(
        id = "act_packing",
        title = if (tour.packingList.isEmpty()) "Generate Packing Checklist" else "$unpackedCount Packing Items Unpacked",
        subtitle = "Review gear & essentials before roll-out",
        isUrgent = isUrgent,
        target = PendingActionTarget.PACKING,
      )
    }
    if (tour.members.size < 2) {
      actions += PendingActionItem(
        id = "act_members",
        title = "Add Tour Companions",
        subtitle = "Assign riders, co-travellers & trip leader",
        isUrgent = isUrgent,
        target = PendingActionTarget.MEMBERS,
      )
    }
    val (days, _) = computeDaysNights(tour.startDateIso, tour.endDateIso)
    val coveredDays = tour.itinerary.map { it.dayNumber }.toSet()
    if (coveredDays.size < days) {
      actions += PendingActionItem(
        id = "act_itinerary",
        title = "Missing Itinerary Days (${days - coveredDays.size})",
        subtitle = "Populate schedule for all $days tour days",
        isUrgent = isUrgent,
        target = PendingActionTarget.ITINERARY,
      )
    }
    if (tour.transitMode == TransitMode.BIKE && tour.bikeAssignments.isEmpty()) {
      actions += PendingActionItem(
        id = "act_bikes",
        title = "Assign Motorcycles & Riders",
        subtitle = "Add bike registration, rider & compliance docs",
        isUrgent = isUrgent,
        target = PendingActionTarget.BIKES,
      )
    }
    return actions
  }

  /**
   * Generates a complete structured tour plan (Travel, Hotels, Meals, Spots, Itinerary, Packing, Tips)
   * either via AI-style enriched generation or offline deterministic estimate, preserving any
   * existing [isUserModified] items when [refinePrompt] is provided.
   */
  fun generateOrRefinePlan(
    draft: Tour,
    useAiEnrichment: Boolean,
    refinePrompt: String? = null,
  ): Tour {
    val originMeta = findCityOrNull(draft.origin)
    val destMeta = findCityOrNull(draft.destination)
    val originName = draft.origin.trim().ifBlank { originMeta?.name ?: "Origin" }
    val destName = draft.destination.trim().ifBlank { destMeta?.name ?: "Destination" }
    val oLat = if (draft.originLat != 0.0) draft.originLat else (originMeta?.lat ?: 0.0)
    val oLng = if (draft.originLng != 0.0) draft.originLng else (originMeta?.lng ?: 0.0)
    val dLat = if (draft.destinationLat != 0.0) draft.destinationLat else (destMeta?.lat ?: 0.0)
    val dLng = if (draft.destinationLng != 0.0) draft.destinationLng else (destMeta?.lng ?: 0.0)

    val (days, nights) = computeDaysNights(draft.startDateIso, draft.endDateIso)
    val distance = when {
      draft.distanceKm > 0 -> draft.distanceKm
      (oLat != 0.0 || oLng != 0.0) && (dLat != 0.0 || dLng != 0.0) -> haversineKm(oLat, oLng, dLat, dLng)
      else -> 120
    }
    val transitMins = if (draft.estimatedTransitMinutes > 0) {
      draft.estimatedTransitMinutes
    } else {
      estimateTransitDurationMinutes(
        distanceKm = distance,
        mode = draft.transitMode,
        pauseEveryKm = draft.bikePauseEveryKm,
        restMinutes = draft.bikeRestMinutes,
      )
    }

    val budgetMultiplier =
      when {
        refinePrompt?.contains("budget", true) == true || refinePrompt?.contains("cheap", true) == true -> 0.78
        refinePrompt?.contains("luxury", true) == true -> 1.35
        else -> 1.0
      }

    // Preserve user-modified items during refinement
    val lockedLegs = draft.travelLegs.filter { it.isUserModified }
    val newLegs =
      if (lockedLegs.isNotEmpty()) lockedLegs
      else buildList {
        val baseFare =
          when (draft.transitMode) {
            TransitMode.BIKE -> (distance * 4 * draft.motorcycleCount.coerceAtLeast(1) * budgetMultiplier).roundToInt()
            TransitMode.CAR -> (distance * 12 * budgetMultiplier).roundToInt()
            TransitMode.FLIGHT -> (5200 * draft.capacity * budgetMultiplier).roundToInt()
            TransitMode.TRAIN -> (1350 * draft.capacity * budgetMultiplier).roundToInt()
            TransitMode.BUS -> (980 * draft.capacity * budgetMultiplier).roundToInt()
          }
        add(
          TravelLeg(
            id = UUID.randomUUID().toString(),
            from = originName,
            to = destName,
            mode = draft.transitMode,
            travelClass = draft.travelClass,
            distanceKm = distance,
            durationMinutes = transitMins,
            fareInr = baseFare,
            bookingStatus = BookingStatus.NOT_BOOKED,
          )
        )
        if (draft.isRoundTrip) {
          add(
            TravelLeg(
              id = UUID.randomUUID().toString(),
              from = destName,
              to = originName,
              mode = draft.transitMode,
              travelClass = draft.travelClass,
              distanceKm = distance,
              durationMinutes = transitMins,
              fareInr = baseFare,
              bookingStatus = BookingStatus.NOT_BOOKED,
            )
          )
        }
      }

    val lockedHotels = draft.hotels.filter { it.isUserModified }
    val newHotels =
      if (lockedHotels.isNotEmpty()) lockedHotels
      else listOf(
        HotelStay(
          id = UUID.randomUUID().toString(),
          hotelName = draft.preferredHotelName.ifBlank { "$destName ${draft.lodgingCategory.displayName}" },
          category = draft.lodgingCategory,
          roomType = draft.roomType,
          roomCount = draft.roomCount.coerceAtLeast(1),
          nights = nights.coerceAtLeast(1),
          nightlyRateInr = (draft.nightlyRateInr * budgetMultiplier).roundToInt(),
          mealPlan = draft.mealPlan,
          location = destName,
          lat = dLat,
          lng = dLng,
          bookingStatus = draft.lodgingBookingStatus,
        )
      )

    val lockedMeals = draft.meals.filter { it.isUserModified }
    val generatedMeals = buildList {
      val perMealBase = (draft.dailyMealBudgetPerPersonInr * budgetMultiplier).roundToInt()
      for (day in 1..days) {
        MealSlot.entries.forEach { slot ->
          val existingLocked = lockedMeals.firstOrNull { it.dayNumber == day && it.slot == slot }
          if (existingLocked != null) {
            add(existingLocked)
          } else {
            val covered = when (slot) {
              MealSlot.BREAKFAST -> draft.mealPlan.coversBreakfast
              MealSlot.LUNCH -> draft.mealPlan.coversLunch
              MealSlot.DINNER -> draft.mealPlan.coversDinner
              MealSlot.TEA_SNACKS -> false
            }
            val slotCost = when (slot) {
              MealSlot.BREAKFAST -> (perMealBase * 0.22).roundToInt()
              MealSlot.LUNCH -> (perMealBase * 0.33).roundToInt()
              MealSlot.TEA_SNACKS -> (perMealBase * 0.12).roundToInt()
              MealSlot.DINNER -> (perMealBase * 0.33).roundToInt()
            }
            add(
              MealItem(
                id = UUID.randomUUID().toString(),
                dayNumber = day,
                slot = slot,
                venueOrNotes = if (covered) "Included in ${draft.mealPlan.code} Stay Plan" else "${draft.diningStyle.displayName} (${draft.dietaryPreference.displayName})",
                costInr = if (covered) 0 else slotCost,
                coveredByHotelPlan = covered,
                lat = dLat + (day * 0.004),
                lng = dLng + (slot.ordinal * 0.004),
              )
            )
          }
        }
      }
    }

    val lockedSpots = draft.spots.filter { it.isUserModified }
    val generatedSpots =
      if (lockedSpots.isNotEmpty()) lockedSpots
      else if (destMeta != null) destMeta.highlightSpots.mapIndexed { idx, spotName ->
        SightseeingSpot(
          id = UUID.randomUUID().toString(),
          name = spotName,
          description = if (useAiEnrichment) "Curated ${destMeta.primaryTheme.displayName.lowercase()} highlight near $destName" else "Highlight near $destName",
          rating = 4.4 + (idx % 5) * 0.1,
          ticketPriceInr = if (idx == 0) 150 else 50,
          assignedDay = ((idx % days) + 1).coerceIn(1, days),
          lat = dLat + ((idx + 1) * 0.012),
          lng = dLng - ((idx + 1) * 0.010),
        )
      } else {
        listOf(
          SightseeingSpot(
            id = UUID.randomUUID().toString(),
            name = "$destName Town Center & Viewpoint",
            description = "Primary arrival landmark in $destName",
            rating = 4.5,
            ticketPriceInr = 0,
            assignedDay = 1,
            lat = dLat,
            lng = dLng,
          ),
        )
      }

    val lockedItinerary = draft.itinerary.filter { it.isUserModified }
    val generatedItinerary = buildList {
      addAll(lockedItinerary)
      for (day in 1..days) {
        if (lockedItinerary.any { it.dayNumber == day }) continue
        when (day) {
          1 -> {
            add(ItineraryActivity(UUID.randomUUID().toString(), 1, "06:00 AM", "Flag-off from $originName", ActivityCategory.TRAVEL, "${distance} km via ${draft.viaStops.ifEmpty { listOf("Main Highway") }.joinToString(" → ")}"))
            add(ItineraryActivity(UUID.randomUUID().toString(), 1, "01:30 PM", "Check-in & Lunch at $destName", ActivityCategory.MEAL))
            generatedSpots.firstOrNull()?.let { spot ->
              add(ItineraryActivity(UUID.randomUUID().toString(), 1, "04:30 PM", "Explore: ${spot.name}", ActivityCategory.SIGHTSEEING, spot.description, spot.id))
            }
          }
          days -> {
            add(ItineraryActivity(UUID.randomUUID().toString(), days, "08:00 AM", "Breakfast & Check-out", ActivityCategory.MEAL))
            add(ItineraryActivity(UUID.randomUUID().toString(), days, "10:00 AM", if (draft.isRoundTrip) "Return Journey to $originName" else "Local Exploration & Departure", ActivityCategory.TRAVEL))
          }
          else -> {
            val daySpots = generatedSpots.filter { it.assignedDay == day }.ifEmpty { listOfNotNull(generatedSpots.getOrNull(day % generatedSpots.size.coerceAtLeast(1))) }
            daySpots.forEachIndexed { idx, spot ->
              add(ItineraryActivity(UUID.randomUUID().toString(), day, if (idx == 0) "09:00 AM" else "04:00 PM", spot.name, ActivityCategory.SIGHTSEEING, spot.description, spot.id))
            }
            add(ItineraryActivity(UUID.randomUUID().toString(), day, "01:30 PM", "Local ${draft.diningStyle.displayName} Lunch", ActivityCategory.REST, "Mid-day regroup & hydration"))
          }
        }
      }
    }

    val narrative = buildString {
      append(if (useAiEnrichment) "[${draft.aiModelName}] " else "[Route Plan] ")
      append("$days-day / $nights-night ${draft.tripStyle.displayName} from $originName to $destName (${distance} km). ")
      if (draft.transitMode == TransitMode.BIKE) {
        append("Scheduled hydration & fuel stops every ${draft.bikePauseEveryKm} km (${draft.bikeRestMinutes} min rest). ")
      }
      if (!refinePrompt.isNullOrBlank()) {
        append("Refined with note: \"$refinePrompt\".")
      }
    }

    val tips = buildList {
      add("Carry valid ID proof and digital/physical copies of booking vouchers.")
      if (draft.transitMode == TransitMode.BIKE) {
        add("Check tyre pressure, chain lube, DL, RC, Insurance & PUC before departure.")
        add("Maintain staggered formation and keep Live Ride beacon active.")
      }
      if (useAiEnrichment) {
        add("Start early (05:30–06:00 AM) to beat highway congestion out of $originName.")
      }
    }

    val packing =
      if (draft.packingList.isNotEmpty()) draft.packingList
      else suggestPackingList(draft.transitMode, draft.theme)

    return draft.copy(
      origin = originName,
      destination = destName,
      originLat = oLat,
      originLng = oLng,
      destinationLat = dLat,
      destinationLng = dLng,
      distanceKm = distance,
      estimatedTransitMinutes = transitMins,
      overviewNarrative = narrative,
      tips = tips,
      travelLegs = newLegs,
      hotels = newHotels,
      meals = generatedMeals,
      spots = generatedSpots,
      itinerary = generatedItinerary,
      packingList = packing,
    )
  }

  fun suggestPackingList(mode: TransitMode, theme: TourTheme): List<PackingItem> {
    val items = mutableListOf(
      "Documents" to "Government ID / Aadhaar / Passport",
      "Essentials" to "Power Bank (20,000 mAh) & Charging Cables",
      "Health" to "Personal Meds, ORS & First-Aid Kit",
      "Clothing" to "Quick-dry Tees & Rain Poncho",
    )
    if (mode == TransitMode.BIKE) {
      items += listOf(
        "Riding Gear" to "ECE/DOT Full-Face Helmet & Clear Visor",
        "Riding Gear" to "Armoured Riding Jacket & Knee Guards",
        "Riding Gear" to "Waterproof Riding Gloves & Boots",
        "Riding Gear" to "Bungee Cords, Tyre Puncture Kit & Portable Inflator",
        "Documents" to "Original DL, RC, Insurance & Active PUC",
      )
    }
    when (theme) {
      TourTheme.BEACH -> items += "Theme Gear" to "Sunscreen SPF 50, Sunglasses & Flip-flops"
      TourTheme.MOUNTAIN, TourTheme.ADVENTURE -> items += "Theme Gear" to "Thermal Layers, Fleece & Windcheater"
      TourTheme.CAMPING -> items += "Theme Gear" to "Headlamp, Sleeping Liner & Insect Repellent"
      else -> Unit
    }
    return items.map { (cat, name) ->
      PackingItem(
        id = UUID.randomUUID().toString(),
        category = cat,
        name = name,
        isPacked = false,
        isAiSuggested = true,
      )
    }
  }
}
