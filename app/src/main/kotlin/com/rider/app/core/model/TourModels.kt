package com.rider.app.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TourTheme(val displayName: String) {
  BEACH("Beach"),
  MOUNTAIN("Mountain"),
  SPIRITUAL("Spiritual"),
  HISTORIC("Historic"),
  WILDLIFE("Wildlife"),
  ADVENTURE("Adventure"),
  CAMPING("Camping"),
  CITY("City"),
}

@Serializable
enum class TripStyle(val displayName: String) {
  ADVENTURE_RIDE("Adventure Ride"),
  WEEKEND_GETAWAY("Weekend Getaway"),
  FAMILY_VACATION("Family Vacation"),
  SOLO_EXPLORATION("Solo Exploration"),
  BUDGET_BACKPACKING("Budget Backpacking"),
  LUXURY_LEISURE("Luxury Leisure"),
  ROAD_TRIP("Road Trip"),
  CULTURAL_HERITAGE("Cultural & Heritage"),
}

@Serializable
enum class TourListCategory(val displayName: String) {
  ALL("All"),
  BEACH("Beach"),
  MOUNTAIN("Mountain"),
  CAMPING("Camping"),
  DESERT("Desert"),
  BIKE_RIDE("Bike Ride"),
  ROMANTIC("Romantic"),
  OTHER("Other"),
}

@Serializable
enum class TourStatus(val displayName: String) {
  DRAFT("Draft"),
  REGISTERED("Registered"),
  PLANNING("Planning"),
  READY("Ready"),
  ACTIVE("Active Ride"),
  COMPLETED("Completed"),
  CLOSED("Closed"),
  CANCELLED("Cancelled"),
}

@Serializable
enum class ParticipantAcceptanceStatus(val label: String) {
  INVITED("Invited"),
  ACCEPTED("Accepted"),
  DECLINED("Declined"),
}

@Serializable
enum class TransitMode(val displayName: String) {
  BIKE("Bike"),
  CAR("Car"),
  TRAIN("Train"),
  FLIGHT("Flight"),
  BUS("Bus"),
}

@Serializable
enum class LocalCommuteType(val displayName: String) {
  NONE("None"),
  AUTO_CAB("Auto / Cab"),
  METRO("Metro"),
  RENTAL_BIKE("Rental Bike"),
  WALKING_TOUR("Walking Tour"),
}

@Serializable
enum class LodgingCategory(val displayName: String, val defaultNightlyRateInr: Int) {
  HOMESTAY("Homestay", 2200),
  RESORT_HOTEL("Resort / Hotel", 4200),
  CAMP_TENT("Camp / Tent", 1600),
  LUXURY_HERITAGE("Luxury Heritage", 8500),
}

@Serializable
enum class BookingStatus(val displayName: String) {
  NOT_BOOKED("Not Booked Yet"),
  RESERVED("Reserved"),
  ALREADY_BOOKED("Already Booked"),
  CONFIRMED("Confirmed"),
  PENDING("Pending"),
  CANCELLED("Cancelled"),
}

@Serializable
enum class RoomType(val displayName: String) {
  AC_DELUXE("AC Deluxe"),
  STANDARD("Standard"),
  SUITE("Suite"),
  VILLA("Villa"),
  DORM("Dorm"),
  TENT("Tent"),
}

@Serializable
enum class MealPlan(val code: String, val displayName: String, val coversBreakfast: Boolean, val coversLunch: Boolean, val coversDinner: Boolean) {
  EP("EP", "EP (Room Only)", false, false, false),
  CP("CP", "CP (Breakfast Included)", true, false, false),
  MAP("MAP", "MAP (Breakfast + Dinner)", true, false, true),
  AP("AP", "AP (All Meals Included)", true, true, true),
}

@Serializable
enum class DietaryPreference(val displayName: String) {
  VEG("Veg"),
  NON_VEG("Non-Veg"),
  JAIN("Jain"),
  EGGETARIAN("Eggetarian"),
  VEGAN("Vegan"),
}

@Serializable
enum class DiningStyle(val displayName: String, val defaultMealDayBudgetInr: Int) {
  BUDGET_DHABA("Budget Street / Dhabas", 550),
  MID_RANGE_CAFE("Mid-Range Cafes", 1100),
  FINE_DINING("Fine Dining", 2200),
}

@Serializable
enum class MealSlot(val displayName: String) {
  BREAKFAST("Breakfast"),
  LUNCH("Lunch"),
  TEA_SNACKS("Tea & Snacks"),
  DINNER("Dinner"),
}

@Serializable
enum class MemberRole(val displayName: String) {
  LEADER("Leader"),
  MEMBER("Member"),
}

@Serializable
enum class ConnectionTier(val label: String) {
  LIVE("Live"),
  DELAYED("Delayed"),
  PAUSED("Paused"),
  STOPPED("Stopped"),
  NO_FIX("No Fix"),
  NOT_OPENED("Not Opened"),
}

@Serializable
enum class ActivityCategory(val displayName: String) {
  SIGHTSEEING("Sightseeing"),
  MEAL("Meal"),
  TRAVEL("Travel"),
  REST("Rest"),
}

@Serializable
enum class LedgerEntryType(val displayName: String) {
  CONTRIBUTION("Contribution"),
  FUND_EXPENSE("Fund Paid"),
  SELF_PAID("Self Paid"),
  SETTLEMENT("Settlement"),
}

@Serializable
enum class ExpenseCategory(val displayName: String) {
  LODGING("Lodging"),
  FOOD("Food"),
  TRAVEL("Travel"),
  OTHER("Other"),
}

@Serializable
data class TourMember(
  val id: String,
  val name: String,
  val phone: String = "",
  val role: MemberRole = MemberRole.MEMBER,
  val initialFundContributionInr: Int = 0,
  val liveLinkToken: String = "",
  val liveLinkClaimed: Boolean = false,
  val dlNumber: String = "",
  val dlExpiryIso: String = "",
  val insurancePolicyNo: String = "",
  val insuranceExpiryIso: String = "",
  val pucExpiryIso: String = "",
  val acceptanceStatus: ParticipantAcceptanceStatus = ParticipantAcceptanceStatus.ACCEPTED,
  val isLocationOptedIn: Boolean = false,
)

object LiveRideTelemetryRules {
  const val STALE_THRESHOLD_MS = 60_000L

  fun isBeaconStale(
    updatedAtEpochMs: Long,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): Boolean {
    if (updatedAtEpochMs <= 0L) return true
    return (nowEpochMs - updatedAtEpochMs) > STALE_THRESHOLD_MS
  }

  fun filterOptedInParticipantBeacons(
    tour: Tour,
    beacons: List<LiveRiderBeacon>,
  ): List<LiveRiderBeacon> {
    if (TourLifecycleRules.isReadOnly(tour.status)) return emptyList()
    val eligibleIds = tour.members
      .filter { it.isLocationOptedIn && it.acceptanceStatus != ParticipantAcceptanceStatus.DECLINED }
      .map { it.id }
      .toSet()
    return beacons.filter { it.memberId in eligibleIds }
  }
}

object TourLifecycleRules {
  fun isReadOnly(status: TourStatus): Boolean =
    status == TourStatus.COMPLETED || status == TourStatus.CLOSED || status == TourStatus.CANCELLED

  fun canAddParticipant(tour: Tour, userId: String): Result<Unit> {
    if (isReadOnly(tour.status)) {
      return Result.failure(IllegalStateException("Cannot add participants to a ${tour.status.displayName} tour."))
    }
    if (tour.members.any { it.id == userId }) {
      return Result.failure(IllegalStateException("Member is already enrolled in this tour."))
    }
    if (tour.members.size >= tour.capacity) {
      return Result.failure(IllegalStateException("Tour capacity (${tour.capacity}) is full."))
    }
    return Result.success(Unit)
  }

  fun addParticipant(tour: Tour, member: TourMember): Result<Tour> {
    canAddParticipant(tour, member.id).onFailure { return Result.failure(it) }
    return Result.success(tour.copy(members = tour.members + member))
  }

  fun updateParticipantAcceptance(tour: Tour, memberId: String, status: ParticipantAcceptanceStatus): Tour {
    return tour.copy(
      members = tour.members.map { if (it.id == memberId) it.copy(acceptanceStatus = status) else it },
    )
  }
}

@Serializable
data class BikeAssignment(
  val id: String,
  val registrationNumber: String,
  val makeModel: String,
  val riderMemberId: String,
  val pillionMemberId: String? = null,
)

@Serializable
data class TravelLeg(
  val id: String,
  val from: String,
  val to: String,
  val mode: TransitMode,
  val travelClass: String = "",
  val distanceKm: Int = 0,
  val durationMinutes: Int = 0,
  val fareInr: Int = 0,
  val bookingStatus: BookingStatus = BookingStatus.NOT_BOOKED,
  val isIncluded: Boolean = true,
  val isUserModified: Boolean = false,
  val pnrNo: String = "",
  val seatBerthInfo: String = "",
  val startDayNum: Int = 1,
  val fromLat: Double = 0.0,
  val fromLng: Double = 0.0,
  val toLat: Double = 0.0,
  val toLng: Double = 0.0,
)

@Serializable
data class HotelStay(
  val id: String,
  val hotelName: String,
  val category: LodgingCategory = LodgingCategory.RESORT_HOTEL,
  val roomType: RoomType = RoomType.AC_DELUXE,
  val roomCount: Int = 1,
  val nights: Int = 1,
  val nightlyRateInr: Int = 4200,
  val mealPlan: MealPlan = MealPlan.CP,
  val location: String = "",
  val lat: Double = 0.0,
  val lng: Double = 0.0,
  val bookingStatus: BookingStatus = BookingStatus.NOT_BOOKED,
  val isIncluded: Boolean = true,
  val isUserModified: Boolean = false,
  val starRating: Int = 3,
  val bookingSource: String = "Direct",
  val bookingConfirmationNo: String = "",
)

@Serializable
data class MealItem(
  val id: String,
  val dayNumber: Int,
  val slot: MealSlot,
  val venueOrNotes: String,
  val costInr: Int,
  val coveredByHotelPlan: Boolean = false,
  val lat: Double = 0.0,
  val lng: Double = 0.0,
  val isIncluded: Boolean = true,
  val isUserModified: Boolean = false,
)

@Serializable
data class SightseeingSpot(
  val id: String,
  val name: String,
  val description: String = "",
  val rating: Double = 4.5,
  val ticketPriceInr: Int = 0,
  val assignedDay: Int = 1,
  val lat: Double = 0.0,
  val lng: Double = 0.0,
  val isIncluded: Boolean = true,
  val isUserModified: Boolean = false,
  val categoryIconKey: String = "landmark",
  val mapsUrl: String = "",
)

@Serializable
data class ItineraryActivity(
  val id: String,
  val dayNumber: Int,
  val timeSlot: String,
  val title: String,
  val category: ActivityCategory,
  val notes: String = "",
  val spotId: String? = null,
  val isCompleted: Boolean = false,
  val isIncluded: Boolean = true,
  val isUserModified: Boolean = false,
)

@Serializable
data class TicketBooking(
  val id: String,
  val mode: TransitMode,
  val carrier: String,
  val serviceNumber: String,
  val pnr: String,
  val travelClass: String,
  val boardingPoint: String,
  val gateOrPlatform: String,
  val eTicketUrl: String = "",
  val seatAllocations: List<String> = emptyList(),
)

@Serializable
data class PackingItem(
  val id: String,
  val category: String,
  val name: String,
  val isPacked: Boolean = false,
  val isAiSuggested: Boolean = false,
)

@Serializable
data class LedgerTransaction(
  val id: String,
  val title: String,
  val amountInr: Int,
  val type: LedgerEntryType,
  val expenseCategory: ExpenseCategory = ExpenseCategory.OTHER,
  val memberId: String,
  val targetMemberId: String? = null,
  val timestampEpochMs: Long,
  val syncToPersonalExpense: Boolean = false,
  val notes: String = "",
)

@Serializable
data class WebVisibilitySettings(
  val showTitle: Boolean = true,
  val showDuration: Boolean = true,
  val showDates: Boolean = true,
  val showTotalMembers: Boolean = true,
  val showTotalEstimate: Boolean = true,
  val showHost: Boolean = true,
  val showExpenseSplit: Boolean = false,
)

@Serializable
data class CloudShareConfig(
  val shareId: String = "",
  val liveSharingEnabled: Boolean = false,
  val expiryHours: Int? = 24,
  val expiresAtEpochMs: Long? = null,
  val webVisibility: WebVisibilitySettings = WebVisibilitySettings(),
)

@Serializable
data class LiveRiderBeacon(
  val memberId: String,
  val memberName: String,
  val lat: Double,
  val lng: Double,
  val headingDeg: Float = 0f,
  val speedKmh: Float = 0f,
  val accuracyMeters: Float = 8f,
  val batteryPercent: Int = 85,
  val source: String = "APP",
  val tier: ConnectionTier = ConnectionTier.LIVE,
  val distanceFromLeaderKm: Double = 0.0,
  val updatedAtEpochMs: Long = 0L,
)

@Serializable
enum class RoadMarkerType(val label: String) {
  FUEL("Fuel"),
  CHAI("Chai Stop"),
  FOOD("Food"),
  PHOTO("Photo Spot"),
  HAZARD("Road Hazard"),
  REGROUP("Regroup Point"),
}

@Serializable
data class RoadMarker(
  val id: String,
  val type: RoadMarkerType,
  val title: String,
  val lat: Double,
  val lng: Double,
  val createdBy: String = "",
  val timestampEpochMs: Long = 0L,
)

@Serializable
data class ConvoyBroadcastAlert(
  val id: String,
  val senderName: String,
  val message: String,
  val timestampEpochMs: Long = 0L,
)

@Serializable
data class Tour(
  val id: String,
  val title: String,
  val origin: String,
  val destination: String,
  val originLat: Double = 18.5204,
  val originLng: Double = 73.8567,
  val destinationLat: Double = 15.2993,
  val destinationLng: Double = 74.1240,
  val theme: TourTheme = TourTheme.ADVENTURE,
  val tripStyle: TripStyle = TripStyle.ADVENTURE_RIDE,
  val status: TourStatus = TourStatus.PLANNING,
  val isOfficialRegistered: Boolean = false,
  val startDateIso: String,
  val endDateIso: String,
  val capacity: Int = 6,
  val roomCount: Int = 3,
  val transitMode: TransitMode = TransitMode.BIKE,
  val travelClass: String = "Standard",
  val boardingPoint: String = "",
  val viaStops: List<String> = emptyList(),
  val isRoundTrip: Boolean = true,
  val localCommute: LocalCommuteType = LocalCommuteType.NONE,
  val bikePauseEveryKm: Int = 80,
  val bikeRestMinutes: Int = 20,
  val motorcycleCount: Int = 3,
  val bikeAssignments: List<BikeAssignment> = emptyList(),
  val lodgingCategory: LodgingCategory = LodgingCategory.RESORT_HOTEL,
  val preferredHotelName: String = "",
  val lodgingBookingStatus: BookingStatus = BookingStatus.NOT_BOOKED,
  val roomType: RoomType = RoomType.AC_DELUXE,
  val mealPlan: MealPlan = MealPlan.CP,
  val nightlyRateInr: Int = 4200,
  val dietaryPreference: DietaryPreference = DietaryPreference.VEG,
  val diningStyle: DiningStyle = DiningStyle.MID_RANGE_CAFE,
  val dailyMealBudgetPerPersonInr: Int = 1100,
  val distanceKm: Int = 450,
  val estimatedTransitMinutes: Int = 540,
  val aiModelName: String = "Gemini 2.5 Flash",
  val backupModelFallback: Boolean = true,
  val overviewNarrative: String = "",
  val tips: List<String> = emptyList(),
  val guidelines: String = "Carry original DL, RC, Insurance, PUC & first-aid kit.",
  val weatherSummary: String = "26°C Clear",
  val coverGradientStartHex: Long = 0xFF0F4C5C,
  val coverGradientEndHex: Long = 0xFF1F7A8C,
  val members: List<TourMember> = emptyList(),
  val travelLegs: List<TravelLeg> = emptyList(),
  val hotels: List<HotelStay> = emptyList(),
  val meals: List<MealItem> = emptyList(),
  val spots: List<SightseeingSpot> = emptyList(),
  val itinerary: List<ItineraryActivity> = emptyList(),
  val tickets: List<TicketBooking> = emptyList(),
  val packingList: List<PackingItem> = emptyList(),
  val ledger: List<LedgerTransaction> = emptyList(),
  val participantDues: List<ParticipantDueConfig> = emptyList(),
  val manualPayments: List<ManualPaymentRecord> = emptyList(),
  val cloudShare: CloudShareConfig = CloudShareConfig(),
  val isDeleted: Boolean = false,
  val deletedAtEpochMs: Long? = null,
  val createdAtEpochMs: Long = 0L,
  val updatedAtEpochMs: Long = 0L,
  val coverImageUrl: String = "",
  val roadMarkers: List<RoadMarker> = emptyList(),
  val convoyAlerts: List<ConvoyBroadcastAlert> = emptyList(),
)
